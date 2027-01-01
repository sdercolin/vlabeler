package com.sdercolin.vlabeler.io

import com.sdercolin.vlabeler.model.Project
import com.sdercolin.vlabeler.util.equalsAsFileName
import java.io.File

/**
 * Sample files that appeared in the sample directory of a module and are not used by any entry yet.
 *
 * @property directory The sample directory.
 * @property moduleName The name of the module using the directory.
 * @property sampleFiles The new sample files.
 */
data class NewSamples(
    val directory: File,
    val moduleName: String,
    val sampleFiles: List<File>,
)

/**
 * Returns the existing sample directories of the project, with the names of the modules using each of them.
 */
fun Project.getSampleDirectoriesWithModuleNames(): Map<File, List<String>> = modules
    .groupBy({ it.getSampleDirectory(this).absoluteFile.normalize() }, { it.name })
    .filterKeys { it.isDirectory }

/**
 * Returns all sample files in the existing sample directories of the project.
 */
fun Project.listCurrentSampleFiles(): Set<File> = getSampleDirectoriesWithModuleNames().keys
    .flatMap { Sample.listSampleFiles(it) }
    .map { it.absoluteFile.normalize() }
    .toSet()

/**
 * Finds sample files that are neither in [knownSampleFiles] nor used by any entry of the module using their directory.
 *
 * Only non-continuous labelers with directories used by a single module are supported: in a continuous module, the
 * entries cover a single sample, so a new sample always belongs to a new module (which reloading the project
 * structure handles) instead of an existing one.
 */
fun Project.findNewSamples(knownSampleFiles: Set<File>): List<NewSamples> {
    if (labelerConf.continuous) return emptyList()
    return getSampleDirectoriesWithModuleNames().mapNotNull { (directory, moduleNames) ->
        val moduleName = moduleNames.singleOrNull() ?: return@mapNotNull null
        val usedSampleNames = modules.first { it.name == moduleName }.entries.map { it.sample }
        val newFiles = Sample.listSampleFiles(directory)
            .map { it.absoluteFile.normalize() }
            .filter { it !in knownSampleFiles }
            .filter { file -> usedSampleNames.none { it.equalsAsFileName(file.name) } }
            .sortedBy { it.name }
        NewSamples(directory, moduleName, newFiles).takeIf { newFiles.isNotEmpty() }
    }
}

/**
 * Merges newly found samples into the ones already waiting for the user's decision.
 */
fun List<NewSamples>.mergedWith(other: List<NewSamples>): List<NewSamples> =
    (this + other).groupBy { it.directory }.map { (directory, items) ->
        NewSamples(
            directory,
            items.first().moduleName,
            items.flatMap { it.sampleFiles }.distinct().sortedBy { it.name },
        )
    }
