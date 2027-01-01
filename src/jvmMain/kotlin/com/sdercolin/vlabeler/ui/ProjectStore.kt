package com.sdercolin.vlabeler.ui

import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.sdercolin.vlabeler.env.Log
import com.sdercolin.vlabeler.exception.InvalidEditedProjectException
import com.sdercolin.vlabeler.exception.ProjectUpdateOnSampleException
import com.sdercolin.vlabeler.exception.PropertySetterRuntimeException
import com.sdercolin.vlabeler.exception.PropertySetterUnexpectedRuntimeException
import com.sdercolin.vlabeler.io.ModuleLabelReload
import com.sdercolin.vlabeler.io.NewSamples
import com.sdercolin.vlabeler.io.ProjectStructureReload
import com.sdercolin.vlabeler.io.Sample
import com.sdercolin.vlabeler.io.applyStructureReload
import com.sdercolin.vlabeler.io.autoSaveTemporaryProjectFile
import com.sdercolin.vlabeler.io.exportProject
import com.sdercolin.vlabeler.io.exportProjectModule
import com.sdercolin.vlabeler.io.findNewSamples
import com.sdercolin.vlabeler.io.getSampleDirectoriesWithModuleNames
import com.sdercolin.vlabeler.io.listCurrentSampleFiles
import com.sdercolin.vlabeler.io.loadProjectStructureReload
import com.sdercolin.vlabeler.io.reloadEntriesFromLabelFile
import com.sdercolin.vlabeler.io.saveProjectFile
import com.sdercolin.vlabeler.model.AppConf
import com.sdercolin.vlabeler.model.Entry
import com.sdercolin.vlabeler.model.Module
import com.sdercolin.vlabeler.model.Project
import com.sdercolin.vlabeler.model.ProjectHistory
import com.sdercolin.vlabeler.model.SampleInfo
import com.sdercolin.vlabeler.model.filter.EntryFilter
import com.sdercolin.vlabeler.ui.dialog.CommonConfirmationDialogAction
import com.sdercolin.vlabeler.ui.dialog.NewSamplesAction
import com.sdercolin.vlabeler.ui.dialog.ReloadLabelConfigs
import com.sdercolin.vlabeler.ui.dialog.ReloadLabelDialogArgs
import com.sdercolin.vlabeler.ui.editor.Edition
import com.sdercolin.vlabeler.ui.editor.IndexedEntry
import com.sdercolin.vlabeler.ui.editor.ScrollFitViewModel
import com.sdercolin.vlabeler.util.FileChangeDetection
import com.sdercolin.vlabeler.util.JavaScript
import com.sdercolin.vlabeler.util.RecordDir
import com.sdercolin.vlabeler.util.Resources
import com.sdercolin.vlabeler.util.calculateMD5
import com.sdercolin.vlabeler.util.equalsAsFileName
import com.sdercolin.vlabeler.util.execResource
import com.sdercolin.vlabeler.util.getChildren
import com.sdercolin.vlabeler.util.parseJson
import com.sdercolin.vlabeler.util.savedMutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.File

interface ProjectStore {

    fun initProjectStore(appState: AppState)

    val project: Project?
    val hasProject: Boolean
    fun requireProject(): Project
    val history: ProjectHistory
    fun newProject(newProject: Project)
    fun clearProject()
    fun editProject(editor: Project.() -> Project)
    fun updateProject(project: Project)
    fun updateProjectOnLoadedSample(sampleInfo: SampleInfo, moduleName: String)
    fun editEntries(editions: List<Edition>)
    fun editEntriesWithCascade(currentModuleEditions: List<Edition>, cascadeEditions: Map<String, List<Edition>>)
    fun cutEntry(index: Int, position: Float, rename: String?, newName: String, targetEntryIndex: Int?)
    fun cutEntryOnScreen(
        index: Int,
        position: Float,
        name: String,
        target: AppConf.ScissorsActions.Target,
        targetEntryIndex: Int?,
    )

    val canUndo: Boolean
    fun undo()
    val canRedo: Boolean
    fun redo()
    val canGoNextEntryOrSample: Boolean
    val canGoPreviousEntryOrSample: Boolean
    fun nextEntry()
    fun previousEntry()
    fun nextSample()
    fun previousSample()
    fun jumpToModuleAndEntry(moduleIndex: Int, entryIndex: Int)
    fun jumpToModuleByNameAndEntry(moduleName: String, entryIndex: Int)
    fun jumpToModuleByNameAndEntryName(moduleName: String, entryName: String)
    fun jumpToEntry(index: Int)
    fun jumpToEntry(moduleName: String, index: Int)
    fun renameEntry(index: Int, newName: String)
    fun updateEntryExtra(index: Int, extras: List<String?>)
    fun updateCurrentModuleExtra(extras: List<String?>)
    fun duplicateEntry(index: Int, newName: String)
    fun removeEntry(index: Int)
    fun createDefaultEntry(moduleName: String, sampleName: String)
    fun createDefaultEntries(moduleName: String, sampleNames: List<String>)
    val canMoveEntry: Boolean
    fun moveEntry(index: Int, targetIndex: Int)
    fun isOnlyEntry(): Boolean
    fun toggleMultipleEditMode(on: Boolean)
    fun changeSampleDirectory(directory: File)
    fun changeSampleDirectory(moduleName: String, directory: File)
    fun getAutoSavedProjectFile(): File?
    fun discardAutoSavedProjects()
    fun enableAutoSaveProject(
        autoSave: AppConf.AutoSave,
        unsavedChangesState: AppUnsavedChangesState,
    )

    suspend fun terminateAutoSaveProject()

    fun toggleEntryDone(index: Int)
    fun toggleCurrentEntryDone()
    fun toggleEntryStar(index: Int)
    fun toggleCurrentEntryStar()
    fun editEntryTag(index: Int, tag: String)
    fun editCurrentEntryTag(tag: String)
    fun setEntriesDone(indexes: List<Int>, done: Boolean)
    fun setEntriesStar(indexes: List<Int>, star: Boolean)
    fun editEntriesTag(indexes: List<Int>, tag: String)
    fun removeEntries(indexes: List<Int>)
    val canEditCurrentEntryExtra: Boolean
    val canEditCurrentModuleExtra: Boolean

    fun shouldShowModuleNavigation(): Boolean
    val canGoNextModule: Boolean
    val canGoPreviousModule: Boolean
    fun nextModule()
    fun previousModule()
    fun jumpToModule(index: Int, targetEntryIndex: Int? = null)

    fun hasRawLabelFileForCurrentModule(): Boolean
    fun shouldShowOverwriteExportAllModules(): Boolean
    fun canOverwriteExportAllModules(): Boolean
    fun overwriteExportCurrentModule()
    fun overwriteExportAllModules()

    fun openRootDirectory()
    fun openCurrentModuleDirectory()
    fun openProjectLocation()

    suspend fun setCurrentEntryProperty(propertyIndex: Int, value: Float)

    fun importEntries(moduleNameToEntries: List<Pair<String, List<Entry>>>, replace: Boolean)

    /**
     * Reloads the label file and updates the project with the new entries.
     *
     * @param file The new label file. If null, use the defined raw label file in the module.
     * @param skipConfirmation If true, skip the confirmation dialog and apply the new entries directly.
     */
    fun reloadLabelFile(file: File?, skipConfirmation: Boolean)

    /**
     * Reloads the label files of all modules that have a defined raw label file, and updates the project with the
     * new entries.
     *
     * @param skipConfirmation If true, skip the confirmation dialog and apply the new entries directly.
     */
    fun reloadAllLabelFiles(skipConfirmation: Boolean)
    fun canReloadAllLabelFiles(): Boolean
    fun applyAllReloadedEntries(reloads: List<ModuleLabelReload>, configs: ReloadLabelConfigs = ReloadLabelConfigs())
    fun autoReloadLabel(behavior: AppConf.AutoReload.Behavior, moduleName: String)
    suspend fun terminalAutoReloadLabel()

    /**
     * Re-runs the project constructor of the labeler to update the project structure (modules and their paths) from
     * the current files, after a confirmation dialog. Contents of existing modules are not changed.
     */
    fun reloadProjectStructure()
    fun canReloadProjectStructure(): Boolean
    fun applyProjectStructureReload(reload: ProjectStructureReload, removedModuleNames: Set<String>)

    /**
     * Watches the sample directories of the project and asks the user what to do with newly added sample files.
     * Sample files that exist when the watching starts are not reported.
     */
    fun startWatchingNewSamples()
    fun stopWatchingNewSamples()
    fun handleNewSamples(newSamples: List<NewSamples>, action: NewSamplesAction)

    suspend fun withExporting(onSuccess: suspend () -> File)
    fun updateEntryFilter(updater: EntryFilter.() -> EntryFilter?)
}

class ProjectStoreImpl(
    private val scope: CoroutineScope,
    private val appConf: State<AppConf>,
    private val screenState: AppScreenState,
    private val scrollFitViewModel: ScrollFitViewModel,
    private val errorState: AppErrorState,
    private val progressState: AppProgressState,
) : ProjectStore {

    private var dialogState: AppDialogState? = null

    override fun initProjectStore(appState: AppState) {
        dialogState = appState
    }

    override var project: Project? by savedMutableStateOf(null) {
        if (it != null) screenState.editor?.updateProject(it)
    }

    override val hasProject get() = project != null
    override fun requireProject(): Project = requireNotNull(project)

    override val history: ProjectHistory = ProjectHistory(appConf)

    override fun newProject(newProject: Project) {
        project?.let { discardAutoSavedProject(it) }
        val validatedProject = newProject.validate()
        project = validatedProject
        history.new(validatedProject)
    }

    override fun clearProject() {
        project?.let { discardAutoSavedProject(it) }
        project = null
        history.clear()
    }

    override fun editProject(editor: Project.() -> Project) {
        val edited = runCatching { requireProject().editor().validate() }.getOrElse {
            errorState.showError(InvalidEditedProjectException(it))
            return
        }
        project = edited
        history.push(edited)
    }

    private fun editCurrentProjectModule(editor: Module.() -> Module) {
        editProject { updateCurrentModule { editor() } }
    }

    private fun editProjectModule(moduleName: String, editor: Module.() -> Module) {
        editProject { updateModule(moduleName) { editor() } }
    }

    override fun updateProject(project: Project) {
        val updated = runCatching { project.validate() }
            .getOrElse {
                errorState.showError(InvalidEditedProjectException(it))
                return
            }
        if (updated == requireProject()) return
        this.project = updated
        history.push(updated)
    }

    override fun updateProjectOnLoadedSample(sampleInfo: SampleInfo, moduleName: String) {
        val updated = runCatching {
            requireProject()
                .updateModule(moduleName) { updateOnLoadedSample(sampleInfo) }
                .validate()
        }
            .getOrElse {
                errorState.showError(ProjectUpdateOnSampleException(it), AppErrorState.ErrorPendingAction.Exit)
                return
            }
        if (updated == requireProject()) return
        project = updated
        history.replaceTop(updated)
    }

    override fun editEntries(editions: List<Edition>) {
        val previousProject = requireProject()
        editProject {
            val editedEntries = editions.toSortedIndexedEntries()
            updateCurrentModule {
                updateEntries(editedEntries, labelerConf)
                    .takePostEditAction(
                        editions,
                        appConf.value.editor,
                        AppConf.PostEditAction.Type.Done,
                        labelerConf,
                    )
                    .takePostEditAction(
                        editions,
                        appConf.value.editor,
                        AppConf.PostEditAction.Type.Next,
                        labelerConf,
                    )
            }
        }
        val entrySwitched = previousProject.currentModuleIndex == project?.currentModuleIndex &&
            previousProject.currentModule.currentIndex != project?.currentModule?.currentIndex
        if (entrySwitched) {
            scrollIfNeededWhenSwitchedEntry(previousProject)
        }
    }

    override fun editEntriesWithCascade(
        currentModuleEditions: List<Edition>,
        cascadeEditions: Map<String, List<Edition>>,
    ) {
        val previousProject = requireProject()
        editProject {
            var result = this

            val editedEntries = currentModuleEditions.toSortedIndexedEntries()
            result = result.updateCurrentModule {
                updateEntries(editedEntries, labelerConf)
                    .takePostEditAction(
                        currentModuleEditions,
                        appConf.value.editor,
                        AppConf.PostEditAction.Type.Done,
                        labelerConf,
                    )
                    .takePostEditAction(
                        currentModuleEditions,
                        appConf.value.editor,
                        AppConf.PostEditAction.Type.Next,
                        labelerConf,
                    )
            }

            for ((moduleName, editions) in cascadeEditions) {
                val cascadeEntries = editions.toSortedIndexedEntries()
                result = result.updateModule(moduleName) {
                    updateEntries(cascadeEntries, labelerConf)
                }
            }

            result
        }
        val entrySwitched = previousProject.currentModuleIndex == project?.currentModuleIndex &&
            previousProject.currentModule.currentIndex != project?.currentModule?.currentIndex
        if (entrySwitched) {
            scrollIfNeededWhenSwitchedEntry(previousProject)
        }
    }

    override fun cutEntry(index: Int, position: Float, rename: String?, newName: String, targetEntryIndex: Int?) {
        val autoScrollConf = appConf.value.editor.autoScroll
        if (autoScrollConf.onSwitched ||
            (autoScrollConf.onSwitchedInMultipleEditMode && targetEntryIndex != project?.currentModule?.currentIndex)
        ) {
            scrollFitViewModel.setMode(ScrollFitViewModel.Mode.FORWARD)
            scrollFitViewModel.emitNext()
        }
        editCurrentProjectModule { cutEntry(index, position, rename, newName, targetEntryIndex) }
    }

    override fun cutEntryOnScreen(
        index: Int,
        position: Float,
        name: String,
        target: AppConf.ScissorsActions.Target,
        targetEntryIndex: Int?,
    ) {
        val autoScrollConf = appConf.value.editor.autoScroll
        if (autoScrollConf.onSwitched ||
            (autoScrollConf.onSwitchedInMultipleEditMode && targetEntryIndex != project?.currentModule?.currentIndex)
        ) {
            scrollFitViewModel.setMode(ScrollFitViewModel.Mode.FORWARD)
            scrollFitViewModel.emitNext()
        }
        editCurrentProjectModule {
            val rename = if (target != AppConf.ScissorsActions.Target.Former) null else name
            val newName = if (target != AppConf.ScissorsActions.Target.Former) name else entries[index].name
            cutEntry(index, position, rename, newName, targetEntryIndex)
        }
    }

    override val canUndo get() = history.canUndo
    override fun undo() {
        history.undo()
        project = history.current.withCurrentIndexesKept()
    }

    /**
     * When index changes are squashed in the history, a restored snapshot carries the indexes from when it was
     * pushed, which may be stale. Keep the indexes of the current project instead, so that undo/redo does not move
     * the cursor.
     */
    private fun Project.withCurrentIndexesKept(): Project {
        if (!appConf.value.history.squashIndex) return this
        val current = project ?: return this
        // Match modules between the restored snapshot and the current project by name, so that module management
        // operations (add/remove/rename, possibly reordering the list) do not associate unrelated modules.
        // Modules that exist on only one side (e.g. the renamed ones) are paired by their order of appearance.
        val currentNames = current.modules.mapTo(mutableSetOf()) { it.name }
        val restoredNames = modules.mapTo(mutableSetOf()) { it.name }
        val pairedByOrder = modules.filter { it.name !in currentNames }
            .zip(current.modules.filter { it.name !in restoredNames })
            .associate { (restored, currentModule) -> restored.name to currentModule }
        fun findMatchingModule(module: Module): Module? =
            current.modules.firstOrNull { it.name == module.name } ?: pairedByOrder[module.name]
        val currentModuleName = current.currentModule.name
        val newCurrentModuleIndex = modules
            .indexOfFirst { findMatchingModule(it)?.name == currentModuleName }
            .takeIf { it >= 0 }
            ?: currentModuleIndex.coerceIn(0, modules.lastIndex)
        return copy(
            currentModuleIndex = newCurrentModuleIndex,
            modules = modules.map { module ->
                val currentModule = findMatchingModule(module) ?: return@map module
                module.copy(currentIndex = currentModule.currentIndex.coerceIn(0, module.entries.lastIndex))
            },
        )
    }

    override val canRedo get() = history.canRedo
    override fun redo() {
        history.redo()
        project = history.current.withCurrentIndexesKept()
    }

    override val canGoNextEntryOrSample: Boolean
        get() = project?.currentModule?.run { currentIndex < entryCount - 1 } == true

    override val canGoPreviousEntryOrSample: Boolean
        get() = project?.currentModule?.run { currentIndex > 0 } == true

    private fun scrollIfNeededWhenSwitchedEntry(previousProject: Project?) {
        val autoScrollConf = appConf.value.editor.autoScroll
        if (autoScrollConf.onSwitched ||
            (autoScrollConf.onLoadedNewSample && requireProject().hasSwitchedSample(previousProject)) ||
            (autoScrollConf.onSwitchedInMultipleEditMode && requireProject().multipleEditMode)
        ) {
            scrollFitViewModel.emitNext()
        }
    }

    override fun nextEntry() {
        val previousProject = project
        editCurrentProjectModule { nextEntry() }
        scrollIfNeededWhenSwitchedEntry(previousProject)
    }

    override fun previousEntry() {
        val previousProject = project
        editCurrentProjectModule { previousEntry() }
        scrollIfNeededWhenSwitchedEntry(previousProject)
    }

    private fun scrollIfNeededWhenSwitchedSample() {
        val autoScrollConf = appConf.value.editor.autoScroll
        if (autoScrollConf.onLoadedNewSample || autoScrollConf.onSwitched ||
            (autoScrollConf.onSwitchedInMultipleEditMode && requireProject().multipleEditMode)
        ) {
            scrollFitViewModel.emitNext()
        }
    }

    override fun nextSample() {
        editCurrentProjectModule { nextSample() }
        scrollIfNeededWhenSwitchedSample()
    }

    override fun previousSample() {
        editCurrentProjectModule { previousSample() }
        scrollIfNeededWhenSwitchedSample()
    }

    override fun jumpToModuleAndEntry(moduleIndex: Int, entryIndex: Int) {
        editProject {
            copy(currentModuleIndex = moduleIndex)
                .updateCurrentModule {
                    val newFiltered = if (entryIndex !in filteredEntryIndexes) {
                        (filteredEntryIndexes + entryIndex).sorted()
                    } else {
                        filteredEntryIndexes
                    }
                    copy(currentIndex = entryIndex, filteredEntryIndexes = newFiltered)
                }
        }
        if (appConf.value.editor.autoScroll.let { it.onJumpedToEntry || it.onSwitched }) {
            scrollFitViewModel.emitNext()
        }
    }

    private fun findModuleIndexByName(moduleName: String): Int? {
        val moduleIndex = project?.modules?.indexOfFirst { it.name == moduleName }?.takeIf { it >= 0 }
        if (moduleIndex == null) {
            Log.error("Module not found: $moduleName")
            return null
        }
        return moduleIndex
    }

    override fun jumpToModuleByNameAndEntry(moduleName: String, entryIndex: Int) {
        val moduleIndex = findModuleIndexByName(moduleName) ?: return
        jumpToModuleAndEntry(moduleIndex, entryIndex)
    }

    override fun jumpToModuleByNameAndEntryName(moduleName: String, entryName: String) {
        val moduleIndex = findModuleIndexByName(moduleName) ?: return
        val entryIndex = project?.modules?.get(moduleIndex)?.entries
            ?.indexOfFirst { it.name == entryName }?.takeIf { it >= 0 }
        if (entryIndex == null) {
            Log.error("Entry not found in module $moduleName: $entryName")
            return
        }
        jumpToModuleAndEntry(moduleIndex, entryIndex)
    }

    override fun jumpToEntry(index: Int) {
        jumpToEntry(requireProject().currentModule.name, index)
    }

    override fun jumpToEntry(moduleName: String, index: Int) {
        editProjectModule(moduleName) {
            copy(currentIndex = index)
        }
        if (appConf.value.editor.autoScroll.let { it.onJumpedToEntry || it.onSwitched }) {
            scrollFitViewModel.emitNext()
        }
    }

    override fun renameEntry(index: Int, newName: String) = editProject {
        updateCurrentModule {
            renameEntry(index, newName, labelerConf)
        }
    }

    override fun updateEntryExtra(index: Int, extras: List<String?>) = editProject {
        updateCurrentModule {
            updateEntryExtra(index, extras, labelerConf)
        }
    }

    override fun updateCurrentModuleExtra(extras: List<String?>) = editProject {
        val extrasMap = extras.mapIndexedNotNull { index, value ->
            if (value != null) {
                val key = labelerConf.moduleExtraFields[index].name
                key to value
            } else null
        }.toMap()
        updateCurrentModule {
            copy(extras = extrasMap)
        }
    }

    override fun duplicateEntry(index: Int, newName: String) = editProject {
        updateCurrentModule {
            duplicateEntry(index, newName, labelerConf).copy(currentIndex = index + 1)
        }
    }

    override fun removeEntry(index: Int) {
        val previousProject = requireProject()

        editProject { updateCurrentModule { removeEntry(index, labelerConf) } }
        val autoScrollConf = appConf.value.editor.autoScroll
        if ((requireProject().hasSwitchedSample(previousProject) && autoScrollConf.onLoadedNewSample) ||
            autoScrollConf.onSwitched
        ) {
            scrollFitViewModel.emitNext()
        }
    }

    override fun createDefaultEntry(moduleName: String, sampleName: String) {
        createDefaultEntries(moduleName, listOf(sampleName))
    }

    override fun createDefaultEntries(moduleName: String, sampleNames: List<String>) {
        val project = requireProject()
        val newEntries = sampleNames.map {
            Entry.fromDefaultValues(it, project.labelerConf)
        }
        editProjectModule(moduleName) { copy(entries = entries + newEntries) }
    }

    override val canMoveEntry: Boolean
        get() = requireProject().labelerConf.continuous.not() && requireProject().currentModule.entries.size > 1

    override fun moveEntry(index: Int, targetIndex: Int) {
        editCurrentProjectModule {
            val list = entries.toMutableList()
            val moved = list.removeAt(index)
            list.add(targetIndex, moved)
            val newCurrentIndex = if (currentIndex == index) targetIndex else currentIndex
            copy(entries = list, currentIndex = newCurrentIndex)
        }
    }

    override fun isOnlyEntry(): Boolean {
        val project = requireProject()
        return project.currentModule.entries.count { it.sample.equalsAsFileName(project.currentSampleName) } == 1
    }

    override fun toggleMultipleEditMode(on: Boolean) = editProject { copy(multipleEditMode = on) }

    override fun changeSampleDirectory(directory: File) {
        changeSampleDirectory(requireProject().currentModule.name, directory)
    }

    override fun changeSampleDirectory(moduleName: String, directory: File) {
        val project = requireProject()
        if (project.modules.size == 1 &&
            project.modules.first().getSampleDirectory(project).absolutePath == project.rootSampleDirectory.absolutePath
        ) {
            // If the project has only one module and the module is the root directory,
            // change the root directory.
            editProject {
                val currentWorkingDirectory = workingDirectory.absolutePath
                val currentCacheDirectory = cacheDirectory.absolutePath
                copy(
                    rootSampleDirectoryPath = directory.absolutePath,
                    workingDirectoryPath = currentWorkingDirectory,
                    cacheDirectoryPath = currentCacheDirectory,
                    modules = modules.map { it.copy(sampleDirectoryPath = "") },
                ).makeRelativePathsIfPossible()
            }
        } else {
            editProjectModule(moduleName) {
                val root = requireProject().rootSampleDirectory
                copy(sampleDirectoryPath = directory.relativeTo(root).path)
            }
        }
    }

    private fun listAutoSavedProjectFiles() = RecordDir.getChildren()
        .filter { it.extension == Project.PROJECT_FILE_EXTENSION && it.name.startsWith("_") }

    override fun getAutoSavedProjectFile(): File? = listAutoSavedProjectFiles().firstOrNull()

    override fun discardAutoSavedProjects() {
        listAutoSavedProjectFiles().forEach { discardAutoSavedProjectFile(it) }
    }

    override suspend fun terminateAutoSaveProject() {
        autoSaveJob?.cancelAndJoin()
        autoSaveJob = null
    }

    private fun discardAutoSavedProject(project: Project) {
        val file = RecordDir.resolve("_" + project.projectFile.name).takeIf { it.exists() } ?: return
        discardAutoSavedProjectFile(file)
    }

    private fun discardAutoSavedProjectFile(file: File) {
        Log.debug("Discarding auto saved project: ${file.absolutePath}")
        file.delete()
    }

    private var autoSaveJob: Job? = null
    private var savedTemporaryProject: Project? = null

    override fun enableAutoSaveProject(
        autoSave: AppConf.AutoSave,
        unsavedChangesState: AppUnsavedChangesState,
    ) {
        autoSaveJob?.cancel()
        autoSaveJob = null
        if (autoSave.target == AppConf.AutoSave.Target.None || autoSave.intervalSec <= 0) return
        autoSaveJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(autoSave.intervalSec * 1000L)
                val project = project ?: continue
                when (autoSave.target) {
                    AppConf.AutoSave.Target.Project -> if (unsavedChangesState.hasUnsavedChanges) {
                        saveProjectFile(
                            project,
                            allowAutoExport = true,
                            maxBackupFileCount = autoSave.permanentBackupMaxCount,
                        )
                        unsavedChangesState.projectSaved()
                    }
                    AppConf.AutoSave.Target.Record ->
                        if (unsavedChangesState.hasUnsavedChanges && savedTemporaryProject != project) {
                            autoSaveTemporaryProjectFile(
                                project,
                                maxBackupFileCount = autoSave.permanentBackupMaxCount,
                            )
                            savedTemporaryProject = project
                        }
                    else -> Unit
                }
            }
        }
    }

    override fun toggleEntryDone(index: Int) {
        editCurrentProjectModule { toggleEntryDone(index) }
    }

    override fun toggleCurrentEntryDone() {
        editCurrentProjectModule { toggleEntryDone(currentIndex) }
    }

    override fun toggleEntryStar(index: Int) {
        editCurrentProjectModule { toggleEntryStar(index) }
    }

    override fun toggleCurrentEntryStar() {
        editCurrentProjectModule { toggleEntryStar(currentIndex) }
    }

    override fun editEntryTag(index: Int, tag: String) {
        editCurrentProjectModule { editEntryTag(index, tag) }
    }

    override fun editCurrentEntryTag(tag: String) {
        editCurrentProjectModule { editEntryTag(currentIndex, tag) }
    }

    override fun setEntriesDone(indexes: List<Int>, done: Boolean) {
        editCurrentProjectModule { setEntriesDone(indexes, done) }
    }

    override fun setEntriesStar(indexes: List<Int>, star: Boolean) {
        editCurrentProjectModule { setEntriesStar(indexes, star) }
    }

    override fun editEntriesTag(indexes: List<Int>, tag: String) {
        editCurrentProjectModule { editEntriesTag(indexes, tag) }
    }

    override fun removeEntries(indexes: List<Int>) {
        val previousProject = requireProject()
        editProject { updateCurrentModule { removeEntries(indexes, labelerConf) } }
        val autoScrollConf = appConf.value.editor.autoScroll
        if ((requireProject().hasSwitchedSample(previousProject) && autoScrollConf.onLoadedNewSample) ||
            autoScrollConf.onSwitched
        ) {
            scrollFitViewModel.emitNext()
        }
    }

    override val canEditCurrentEntryExtra: Boolean
        get() = project?.labelerConf?.extraFields?.any { it.isVisible } == true

    override val canEditCurrentModuleExtra: Boolean
        get() = project?.labelerConf?.moduleExtraFields?.any { it.isVisible } == true

    override fun shouldShowModuleNavigation(): Boolean {
        val project = project ?: return false
        return project.modules.size > 1
    }

    override val canGoNextModule: Boolean
        get() = project?.let { it.currentModuleIndex < it.modules.size - 1 } ?: false

    override val canGoPreviousModule: Boolean
        get() = project?.let { it.currentModuleIndex > 0 } ?: false

    override fun nextModule() {
        val project = requireProject()
        val nextIndex = (project.currentModuleIndex + 1).coerceAtMost(project.modules.lastIndex)
        jumpToModule(nextIndex)
    }

    override fun previousModule() {
        val project = requireProject()
        val previousIndex = (project.currentModuleIndex - 1).coerceAtLeast(0)
        jumpToModule(previousIndex)
    }

    override fun jumpToModule(index: Int, targetEntryIndex: Int?) {
        val previousProject = requireProject()
        if (index == previousProject.currentModuleIndex &&
            (targetEntryIndex == null || targetEntryIndex == previousProject.currentModule.currentIndex)
        ) return
        val targetModule = previousProject.modules[index]
        editProject { copy(currentModuleIndex = index) }
        if (targetEntryIndex != null) {
            editCurrentProjectModule { copy(currentIndex = targetEntryIndex) }
        }
        val isParallelSwitch = targetModule.isParallelTo(previousProject.currentModule) &&
            project?.currentSampleFile == previousProject.currentSampleFile
        if (!isParallelSwitch || targetEntryIndex != null) {
            scrollIfNeededWhenSwitchedEntry(previousProject)
        }
    }

    override fun hasRawLabelFileForCurrentModule(): Boolean {
        val project = project ?: return false
        val module = project.currentModule
        return module.rawFilePath != null
    }

    override fun shouldShowOverwriteExportAllModules(): Boolean {
        val project = project ?: return false
        return project.modules.size > 1
    }

    override fun canOverwriteExportAllModules(): Boolean {
        val project = project ?: return false
        return project.modules.any { it.rawFilePath != null }
    }

    override fun overwriteExportCurrentModule() {
        scope.launch(Dispatchers.IO) {
            try {
                progressState.showProgress()
                val project = requireProject()
                val targetFile = requireNotNull(project.currentModule.getRawFile(project))
                exportProjectModule(project, project.currentModuleIndex, targetFile)
            } catch (e: Exception) {
                Log.error(e)
                errorState.showError(e)
            } finally {
                progressState.hideProgress()
            }
        }
    }

    override fun overwriteExportAllModules() {
        scope.launch(Dispatchers.IO) {
            try {
                progressState.showProgress()
                val project = requireProject()
                exportProject(project)
            } catch (e: Exception) {
                Log.error(e)
                errorState.showError(e)
            } finally {
                progressState.hideProgress()
            }
        }
    }

    private fun openDirectory(directory: File) {
        if (directory.exists() && directory.isDirectory) {
            Desktop.getDesktop().open(directory)
        }
    }

    override fun openRootDirectory() {
        val project = project ?: return
        openDirectory(project.rootSampleDirectory)
    }

    override fun openCurrentModuleDirectory() {
        val project = project ?: return
        openDirectory(project.currentModule.getSampleDirectory(project))
    }

    override fun openProjectLocation() {
        val project = project ?: return
        openDirectory(project.projectFile.parentFile)
    }

    override suspend fun setCurrentEntryProperty(propertyIndex: Int, value: Float) {
        runCatching {
            val project = requireProject()
            val property = project.labelerConf.properties[propertyIndex]
            val setter = requireNotNull(property.valueSetter)
            val js = JavaScript()
            try {
                js.execResource(Resources.expectedErrorJs)
                js.setJson("entry", project.currentModule.currentEntry)
                js.set("value", value)
                js.eval(setter.getScripts(project.labelerConf.directory))
                val updatedEntry = js.getJson("entry") as? Entry
                if (updatedEntry != null) {
                    editCurrentProjectModule { updateCurrentEntry(updatedEntry, project.labelerConf) }
                }
                js.close()
            } catch (e: Exception) {
                val expected = js.getOrNull("expectedError") ?: false
                js.close()
                if (expected) {
                    throw PropertySetterRuntimeException(e, e.message?.parseJson())
                } else {
                    throw PropertySetterUnexpectedRuntimeException(e)
                }
            }
        }.onFailure {
            errorState.showError(it)
        }
    }

    override fun importEntries(moduleNameToEntries: List<Pair<String, List<Entry>>>, replace: Boolean) {
        editProject {
            moduleNameToEntries.fold(this) { acc, (moduleName, entries) ->
                acc.updateModule(moduleName) {
                    val newEntries = if (replace) {
                        entries
                    } else {
                        this.entries + entries
                    }
                    val currentEntryIndex = this.currentIndex.coerceAtMost(newEntries.lastIndex)
                    copy(entries = newEntries, currentIndex = currentEntryIndex)
                }
            }
        }
    }

    override fun reloadLabelFile(file: File?, skipConfirmation: Boolean) {
        val project = project ?: return
        val labelFile = file ?: project.currentModule.getRawFile(project) ?: return
        scope.launch {
            progressState.showProgress()
            val result = withContext(Dispatchers.IO) { reloadEntriesFromLabelFile(project, labelFile) }
                .getOrElse {
                    errorState.showError(it, null)
                    progressState.hideProgress()
                    return@launch
                }
            progressState.hideProgress()
            if (skipConfirmation) {
                editProject { applyReloadedEntries(result.first, result.second) }
            } else {
                dialogState?.openReloadLabelDialog(
                    ReloadLabelDialogArgs(
                        listOf(ModuleLabelReload(project.currentModule.name, result.first, result.second)),
                    ),
                )
            }
        }
    }

    override fun reloadAllLabelFiles(skipConfirmation: Boolean) {
        val project = project ?: return
        val modulesWithFiles = project.modules.mapNotNull { module ->
            module.getRawFile(project)?.takeIf { it.exists() }?.let { module to it }
        }
        if (modulesWithFiles.isEmpty()) return
        scope.launch {
            progressState.showProgress()
            val results = withContext(Dispatchers.IO) {
                modulesWithFiles.map { (module, file) ->
                    reloadEntriesFromLabelFile(project, module, file)
                        .map { ModuleLabelReload(module.name, it.first, it.second) }
                }
            }
            progressState.hideProgress()
            val reloads = results.map { result ->
                result.getOrElse {
                    errorState.showError(it, null)
                    return@launch
                }
            }
            if (skipConfirmation) {
                applyAllReloadedEntries(reloads)
            } else {
                dialogState?.openReloadLabelDialog(ReloadLabelDialogArgs(reloads))
            }
        }
    }

    override fun canReloadAllLabelFiles(): Boolean {
        val project = project ?: return false
        return project.modules.size > 1 && project.modules.any { it.getRawFile(project) != null }
    }

    override fun applyAllReloadedEntries(reloads: List<ModuleLabelReload>, configs: ReloadLabelConfigs) {
        editProject {
            reloads.fold(this) { acc, reload ->
                acc.applyReloadedEntries(reload.moduleName, reload.entries, reload.diff, configs)
            }
        }
    }

    override fun reloadProjectStructure() {
        val project = project ?: return
        scope.launch {
            progressState.showProgress()
            val reload = withContext(Dispatchers.IO) { loadProjectStructureReload(project) }
                .getOrElse {
                    errorState.showError(it, null)
                    progressState.hideProgress()
                    return@launch
                }
            progressState.hideProgress()
            dialogState?.openReloadProjectStructureDialog(reload)
        }
    }

    override fun canReloadProjectStructure(): Boolean = project?.labelerConf?.isSelfConstructed == true

    override fun applyProjectStructureReload(reload: ProjectStructureReload, removedModuleNames: Set<String>) {
        editProject { applyStructureReload(reload, removedModuleNames) }
    }

    private var newSampleWatchers: List<FileChangeDetection> = listOf()
    private var knownSampleFiles: Set<File> = setOf()
    private var isWatchingNewSamplesDisabledInSession = false

    override fun startWatchingNewSamples() {
        stopWatchingNewSamples()
        val project = project ?: return
        if (!appConf.value.autoReload.watchNewSamples || isWatchingNewSamplesDisabledInSession) return
        if (!project.labelerConf.allowNewSampleDetection) return
        knownSampleFiles = project.listCurrentSampleFiles()
        newSampleWatchers = project.getSampleDirectoriesWithModuleNames().keys.map { directory ->
            FileChangeDetection(
                directory = directory,
                filter = { it.extension in Sample.acceptableSampleFileExtensions },
                callback = { _, _ ->
                    // wait for the rest of a batch (e.g. copying a folder) so that it is reported in one dialog
                    delay(NEW_SAMPLE_DETECTION_DELAY_MS)
                    detectNewSamples()
                },
            ).apply { startIn(scope) }
        }
    }

    private suspend fun detectNewSamples() {
        val project = project ?: return
        val found = withContext(Dispatchers.IO) { project.findNewSamples(knownSampleFiles) }
        if (found.isEmpty()) return
        knownSampleFiles = knownSampleFiles + found.flatMap { it.sampleFiles }
        dialogState?.openNewSamplesDialog(found)
    }

    override fun stopWatchingNewSamples() {
        newSampleWatchers.forEach { it.dispose() }
        newSampleWatchers = listOf()
    }

    override fun handleNewSamples(newSamples: List<NewSamples>, action: NewSamplesAction) {
        when (action) {
            // the project may have changed while the dialog was shown, so skip modules that are gone and samples that
            // got entries in the meantime
            NewSamplesAction.Add -> editProject {
                newSamples.fold(this) { project, samples ->
                    val module = project.modules.find { it.name == samples.moduleName } ?: return@fold project
                    val sampleNames = samples.sampleFiles.map { it.name }
                        .filter { name -> module.entries.none { it.sample.equalsAsFileName(name) } }
                    if (sampleNames.isEmpty()) return@fold project
                    project.updateModule(module.name) {
                        copy(entries = entries + sampleNames.map { Entry.fromDefaultValues(it, project.labelerConf) })
                    }
                }
            }
            NewSamplesAction.Ignore -> Unit
            NewSamplesAction.IgnoreInSession -> {
                isWatchingNewSamplesDisabledInSession = true
                stopWatchingNewSamples()
            }
        }
    }

    private var fileChangeDetection: FileChangeDetection? = null
    private var isExporting: Boolean = false
    private var cachedFileHashMap = mutableMapOf<String, String>()

    override fun autoReloadLabel(behavior: AppConf.AutoReload.Behavior, moduleName: String) {
        fileChangeDetection?.let {
            Log.debug("Auto reload label file cancelled")
            it.dispose()
        }
        fileChangeDetection = null
        if (behavior == AppConf.AutoReload.Behavior.Disabled) return
        val labelFile = requireProject().modules.find { it.name == moduleName }?.getRawFile(requireProject()) ?: return
        val directory = labelFile.parentFile ?: return
        Log.debug("Auto reload label file enabled: $labelFile, behavior: $behavior")
        fileChangeDetection = FileChangeDetection(
            directory = directory,
            filter = {
                if (it.absolutePath != labelFile.absolutePath || isExporting) {
                    false
                } else {
                    val hash = calculateMD5(it)
                    val savedHash = cachedFileHashMap[it.absolutePath]
                    if (hash == savedHash) {
                        false
                    } else {
                        cachedFileHashMap[it.absolutePath] = hash
                        true
                    }
                }
            },
            callback = { changed, _ ->
                val isAllowed = if (behavior == AppConf.AutoReload.Behavior.Auto) {
                    true
                } else {
                    val result = dialogState?.awaitEmbeddedDialog(
                        CommonConfirmationDialogAction.LabelFileChangeDetected,
                    )
                    result != null
                }
                if (!isAllowed) return@FileChangeDetection
                if (changed.isNotEmpty()) {
                    val skipConfirmation = behavior == AppConf.AutoReload.Behavior.Auto ||
                        behavior == AppConf.AutoReload.Behavior.Ask
                    reloadLabelFile(changed.first(), skipConfirmation = skipConfirmation)
                }
            },
        ).apply { startIn(scope) }
    }

    override suspend fun withExporting(onSuccess: suspend () -> File) {
        isExporting = true
        try {
            val file = onSuccess()
            val hash = calculateMD5(file)
            cachedFileHashMap[file.absolutePath] = hash
        } finally {
            isExporting = false
        }
    }

    override suspend fun terminalAutoReloadLabel() {
        fileChangeDetection?.awaitDispose()
        fileChangeDetection = null
    }

    override fun updateEntryFilter(updater: EntryFilter.() -> EntryFilter?) {
        editProject {
            val current = entryFilter ?: EntryFilter()
            val updated = current.updater() ?: return@editProject this
            updateEntryFilter(updated)
        }
    }
}

private fun List<Edition>.toSortedIndexedEntries(): List<IndexedEntry> =
    associate { it.index to it.toIndexedEntry() }
        .values.sortedBy { it.index }

private const val NEW_SAMPLE_DETECTION_DELAY_MS = 1000L
