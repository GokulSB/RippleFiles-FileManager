package com.ripple.filemanager.data.share

import java.io.File

/**
 * Mirrors the FileProvider `<paths>` entries declared in `res/xml/file_paths.xml`.
 */
data class FileProviderRoots(
    val externalFilesRoot: File?,
    val rootDir: File = File("/"),
    val internalFilesDir: File? = null,
    val internalCacheDir: File? = null,
    val externalAppFilesDir: File? = null,
    val externalCacheDir: File? = null,
    val externalMediaDir: File? = null
)

data class ExpandedLocalShare(
    val files: List<File>,
    val hadEmptyDirectory: Boolean
)

/**
 * Pure Kotlin helpers for resolving incoming share URIs to local files/folders
 * and expanding shared directories into individual sendable files.
 */
object ShareIntentResolver {

    fun resolveFileProviderFile(
        uriScheme: String?,
        uriAuthority: String?,
        uriPath: String?,
        packageName: String,
        roots: FileProviderRoots
    ): File? {
        if (uriPath.isNullOrBlank()) return null

        if (uriScheme.equals("file", ignoreCase = true)) {
            return File(uriPath)
        }

        val expectedAuthority = "$packageName.fileprovider"
        if (!uriScheme.equals("content", ignoreCase = true) ||
            !uriAuthority.equals(expectedAuthority, ignoreCase = false)
        ) {
            return null
        }

        val trimmed = uriPath.trimStart('/')
        if (trimmed.isEmpty()) return null

        val slashIdx = trimmed.indexOf('/')
        val rootName = if (slashIdx == -1) trimmed else trimmed.substring(0, slashIdx)
        val relativePath = if (slashIdx == -1) "" else trimmed.substring(slashIdx + 1)

        val baseDir = when (rootName) {
            "external_files" -> roots.externalFilesRoot
            "root" -> roots.rootDir
            "internal_files" -> roots.internalFilesDir
            "internal_cache" -> roots.internalCacheDir
            "external_app_files" -> roots.externalAppFilesDir
            "external_cache" -> roots.externalCacheDir
            "external_media" -> roots.externalMediaDir
            else -> null
        } ?: return null

        if (relativePath.isEmpty()) return baseDir

        val resolved = File(baseDir, relativePath)
        return try {
            val baseCanon = baseDir.canonicalPath
            val resolvedCanon = resolved.canonicalPath
            val prefix = if (baseCanon.endsWith(File.separator)) baseCanon else "$baseCanon${File.separator}"
            if (resolvedCanon == baseCanon || resolvedCanon.startsWith(prefix)) {
                resolved
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun expandSharedLocalFiles(
        targets: List<File>,
        isExcluded: (String) -> Boolean = { false }
    ): ExpandedLocalShare {
        val collected = ArrayList<File>()
        val seenKeys = HashSet<String>()
        var hadEmptyDirectory = false

        fun addIfUnique(file: File): Boolean {
            if (!file.isFile || isExcluded(file.absolutePath)) return false
            val key = try {
                file.canonicalPath
            } catch (_: Exception) {
                file.absolutePath
            }
            return if (seenKeys.add(key)) {
                collected.add(file)
                true
            } else {
                false
            }
        }

        for (target in targets) {
            if (!target.exists() || isExcluded(target.absolutePath)) continue
            if (target.isFile) {
                addIfUnique(target)
            } else if (target.isDirectory) {
                var addedFromDir = false
                target.walkTopDown()
                    .onEnter { dir -> !isExcluded(dir.absolutePath) }
                    .forEach { entry ->
                        if (entry.isFile && addIfUnique(entry)) {
                            addedFromDir = true
                        }
                    }
                if (!addedFromDir) {
                    hadEmptyDirectory = true
                }
            }
        }

        return ExpandedLocalShare(
            files = collected,
            hadEmptyDirectory = hadEmptyDirectory
        )
    }

    fun sanitizeSharedFileName(rawName: String?, fallback: String = "shared_file"): String {
        val cleaned = rawName
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.replace('\u0000', '_')
            ?.trim()
            .orEmpty()
        return if (cleaned.isBlank() || cleaned == "." || cleaned == "..") fallback else cleaned
    }
}
