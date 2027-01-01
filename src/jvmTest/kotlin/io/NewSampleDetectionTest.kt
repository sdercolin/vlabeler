package io

import com.sdercolin.vlabeler.env.Log
import com.sdercolin.vlabeler.io.NewSamples
import com.sdercolin.vlabeler.io.findNewSamples
import com.sdercolin.vlabeler.io.getSampleDirectoriesWithModuleNames
import com.sdercolin.vlabeler.io.listCurrentSampleFiles
import com.sdercolin.vlabeler.io.mergedWith
import com.sdercolin.vlabeler.model.Project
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
import kotlin.test.assertTrue

class NewSampleDetectionTest {

    private lateinit var tempDir: File
    private lateinit var sampleDir: File
    private lateinit var project: Project

    @BeforeTest
    fun setup() {
        Log.muted = true
        tempDir = createTempDirectory("vlabeler-test").toFile()
        sampleDir = TestFixtures.deploy(
            "utau-singer",
            tempDir.resolve("utau-singer"),
            wavFiles = listOf("C4/_a_ka.wav", "C4/_i_ki.wav", "A3/_a_ka.wav"),
        )
        project = createTestProject(labeler = TestLabelers.utauSinger, sampleDirectory = sampleDir)
    }

    @AfterTest
    fun teardown() {
        Log.muted = false
        tempDir.deleteRecursively()
    }

    @Test
    fun `nothing is found when no file is added`() {
        assertEquals(
            emptyList(),
            project.findNewSamples(project.listCurrentSampleFiles()),
        )
    }

    @Test
    fun `added file is found in its module`() {
        val known = project.listCurrentSampleFiles()
        TestWav.write(sampleDir.resolve("C4/_u_ku.wav"))

        val found = project.findNewSamples(known).single()

        assertEquals("C4", found.moduleName)
        assertEquals(listOf("_u_ku.wav"), found.sampleFiles.map { it.name })
    }

    @Test
    fun `files used by entries or already known are not reported`() {
        // _i_ki.wav is used by C4 entries even though it is not in the known set
        val known = project.listCurrentSampleFiles().filterNot { it.name == "_i_ki.wav" }.toSet()
        assertEquals(emptyList(), project.findNewSamples(known))
    }

    @Test
    fun `directory shared by multiple modules is skipped`() {
        val shared = project.updateModule("A3") { copy(sampleDirectoryPath = "C4") }
        val known = shared.listCurrentSampleFiles()
        TestWav.write(sampleDir.resolve("C4/_u_ku.wav"))

        assertEquals(emptyList(), shared.findNewSamples(known))
    }

    @Test
    fun `labelers without allowNewSampleDetection are not supported`() {
        val known = project.listCurrentSampleFiles()
        TestWav.write(sampleDir.resolve("C4/_u_ku.wav"))
        val notAllowed = project.copy(labelerConf = project.labelerConf.copy(allowNewSampleDetection = false))

        assertEquals(emptyList(), notAllowed.findNewSamples(known))
    }

    @Test
    fun `bundled UTAU labelers allow new sample detection`() {
        assertTrue(TestLabelers.utauSinger.allowNewSampleDetection)
        assertTrue(TestLabelers.utauOto.allowNewSampleDetection)
    }

    @Test
    fun `missing sample directories are skipped`() {
        sampleDir.resolve("A3").deleteRecursively()
        assertEquals(listOf("C4"), project.getSampleDirectoriesWithModuleNames().values.flatten())
    }

    @Test
    fun `mergedWith combines samples of the same directory`() {
        val dir = sampleDir.resolve("C4")
        val a = NewSamples(dir, "C4", listOf(dir.resolve("b.wav")))
        val b = NewSamples(dir, "C4", listOf(dir.resolve("a.wav"), dir.resolve("b.wav")))
        val other = NewSamples(sampleDir.resolve("A3"), "A3", listOf(sampleDir.resolve("A3/c.wav")))

        val merged = listOf(a).mergedWith(listOf(b, other))

        assertEquals(2, merged.size)
        assertEquals(listOf("a.wav", "b.wav"), merged.first { it.directory == dir }.sampleFiles.map { it.name })
    }
}
