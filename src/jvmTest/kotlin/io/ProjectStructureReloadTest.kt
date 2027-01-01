package io

import com.sdercolin.vlabeler.env.Log
import com.sdercolin.vlabeler.io.ProjectStructureReload
import com.sdercolin.vlabeler.io.applyStructureReload
import com.sdercolin.vlabeler.io.loadProjectStructureReload
import com.sdercolin.vlabeler.model.Project
import kotlinx.coroutines.runBlocking
import testutil.TestFixtures
import testutil.TestLabelers
import testutil.TestWav
import testutil.createTestProject
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProjectStructureReloadTest {

    private lateinit var tempDir: File
    private lateinit var sampleDir: File

    @BeforeTest
    fun setup() {
        Log.muted = true
        tempDir = createTempDirectory("vlabeler-test").toFile()
        sampleDir = TestFixtures.deploy(
            "utau-singer",
            tempDir.resolve("utau-singer"),
            wavFiles = listOf("C4/_a_ka.wav", "C4/_i_ki.wav", "A3/_a_ka.wav"),
        )
    }

    @AfterTest
    fun teardown() {
        Log.muted = false
        tempDir.deleteRecursively()
    }

    private fun createProject() = createTestProject(labeler = TestLabelers.utauSinger, sampleDirectory = sampleDir)

    private fun reload(project: Project): ProjectStructureReload =
        runBlocking { loadProjectStructureReload(project) }.getOrThrow()

    private fun Project.editC4FirstEntryName(name: String) = updateModule("C4") {
        copy(entries = entries.toMutableList().apply { this[0] = this[0].copy(name = name) })
    }

    private fun addD4Folder() {
        TestWav.write(sampleDir.resolve("D4/_u_ku.wav"))
        sampleDir.resolve("D4/oto.ini").writeText("_u_ku.wav=- u,10.0,100.0,-400.0,80.0,30.0\n")
    }

    @Test
    fun `no changes when files are unchanged`() {
        val reload = reload(createProject())
        assertFalse(reload.hasChanges)
    }

    @Test
    fun `new folder is added and existing contents are kept`() {
        val project = createProject().editC4FirstEntryName("edited")
            .let { it.copy(currentModuleIndex = it.modules.indexOfFirst { module -> module.name == "C4" }) }
        addD4Folder()

        val reload = reload(project)
        assertEquals(listOf("D4"), reload.addedModuleNames)
        assertEquals(emptyList(), reload.missingModuleNames)
        assertEquals(emptyList(), reload.pathChangedModuleNames)

        val applied = project.applyStructureReload(reload, removedModuleNames = emptySet()).validate()
        assertEquals(listOf("A3", "C4", "D4"), applied.modules.map { it.name }.sorted())
        assertEquals("edited", applied.modules.first { it.name == "C4" }.entries.first().name)
        assertEquals(listOf("- u"), applied.modules.first { it.name == "D4" }.entries.map { it.name })
        assertEquals("C4", applied.currentModule.name)
    }

    @Test
    fun `missing module is kept unless removed`() {
        val project = createProject().editC4FirstEntryName("edited")
        sampleDir.resolve("A3").deleteRecursively()

        val reload = reload(project)
        assertEquals(listOf("A3"), reload.missingModuleNames)

        val kept = project.applyStructureReload(reload, removedModuleNames = emptySet())
        assertEquals(listOf("C4", "A3"), kept.modules.map { it.name })
        assertEquals(project.modules.first { it.name == "A3" }, kept.modules.last())

        val removed = project.applyStructureReload(reload, removedModuleNames = setOf("A3"))
        assertEquals(listOf("C4"), removed.modules.map { it.name })
        assertEquals("edited", removed.modules.single().entries.first().name)
    }

    @Test
    fun `changed paths are updated while entries are kept`() {
        val original = createProject()
        val project = original.updateModule("C4") { copy(rawFilePath = "C4/old_oto.ini") }

        val reload = reload(project)
        assertEquals(listOf("C4"), reload.pathChangedModuleNames)
        assertTrue(reload.hasChanges)

        val applied = project.applyStructureReload(reload, removedModuleNames = emptySet())
        val c4 = applied.modules.first { it.name == "C4" }
        assertEquals(original.modules.first { it.name == "C4" }.rawFilePath, c4.rawFilePath)
        assertEquals(project.modules.first { it.name == "C4" }.entries, c4.entries)
    }
}
