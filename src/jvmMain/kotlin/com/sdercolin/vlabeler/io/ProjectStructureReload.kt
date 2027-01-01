package com.sdercolin.vlabeler.io

import com.sdercolin.vlabeler.model.Module
import com.sdercolin.vlabeler.model.Project
import com.sdercolin.vlabeler.model.projectOf
import com.sdercolin.vlabeler.util.resolve

/**
 * The result of re-running the project constructor of the labeler on an existing project. Only the structure of the
 * project (modules and their paths) is taken from it; contents of existing modules are kept.
 *
 * @property constructedModules The modules constructed from the current files, in the constructor's order.
 * @property addedModuleNames Names of the constructed modules that do not exist in the project.
 * @property missingModuleNames Names of the project's modules that are no longer constructed.
 * @property pathChangedModuleNames Names of the existing modules whose sample directory or raw label file changed.
 */
data class ProjectStructureReload(
    val constructedModules: List<Module>,
    val addedModuleNames: List<String>,
    val missingModuleNames: List<String>,
    val pathChangedModuleNames: List<String>,
) {
    val hasChanges: Boolean
        get() = addedModuleNames.isNotEmpty() || missingModuleNames.isNotEmpty() || pathChangedModuleNames.isNotEmpty()

    companion object {

        fun of(project: Project, constructed: Project): ProjectStructureReload {
            val existingModules = project.modules.associateBy { it.name }
            val constructedNames = constructed.modules.map { it.name }.toSet()
            return ProjectStructureReload(
                constructedModules = constructed.modules,
                addedModuleNames = constructed.modules.map { it.name }.filter { it !in existingModules },
                missingModuleNames = project.modules.map { it.name }.filter { it !in constructedNames },
                pathChangedModuleNames = constructed.modules.filter { module ->
                    val existing = existingModules[module.name] ?: return@filter false
                    existing.getSampleDirectory(project).normalize() != module.getSampleDirectory(constructed)
                        .normalize() ||
                        existing.getRawFile(project)?.normalize() != module.getRawFile(constructed)?.normalize()
                }.map { it.name },
            )
        }
    }
}

/**
 * Re-runs the project constructor with the parameters stored in the [project]. Should be called from IO threads.
 */
suspend fun loadProjectStructureReload(project: Project): Result<ProjectStructureReload> = runCatching {
    val constructed = projectOf(
        sampleDirectory = project.rootSampleDirectory.absolutePath,
        workingDirectory = project.workingDirectory.absolutePath,
        projectName = project.projectName,
        cacheDirectory = project.cacheDirectory.absolutePath,
        rawLabelerConf = project.originalLabelerConf,
        labelerParams = project.labelerParams.resolve(project.originalLabelerConf),
        plugin = null,
        pluginParams = null,
        inputFilePath = null,
        encoding = project.encoding,
        autoExport = project.autoExport,
    ).getOrThrow()
    ProjectStructureReload.of(project, constructed)
}

/**
 * Applies a [ProjectStructureReload]. Existing modules keep their contents and only take the new paths; added modules
 * are inserted as constructed; missing modules are kept at the end unless listed in [removedModuleNames].
 */
fun Project.applyStructureReload(reload: ProjectStructureReload, removedModuleNames: Set<String>): Project {
    val existingModules = modules.associateBy { it.name }
    val merged = reload.constructedModules.map { constructed ->
        existingModules[constructed.name]?.copy(
            sampleDirectoryPath = constructed.sampleDirectoryPath,
            rawFilePath = constructed.rawFilePath,
        ) ?: constructed
    } + modules.filter { it.name in reload.missingModuleNames && it.name !in removedModuleNames }
    val currentModuleName = currentModule.name
    return copy(
        modules = merged,
        currentModuleIndex = merged.indexOfFirst { it.name == currentModuleName }.coerceAtLeast(0),
    ).applyCurrentEntryFilter()
}
