package com.ripple.filemanager.data.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class ShareIntentResolverTest {

    @Test
    fun resolveFileProviderFile_mapsAllDeclaredRootsAndRejectsTraversal() {
        val tempRoot = createTempDirectory("share_resolver_test").toFile()
        try {
            val externalDir = File(tempRoot, "ext").apply { mkdirs() }
            val filesDir = File(tempRoot, "files").apply { mkdirs() }
            val cacheDir = File(tempRoot, "cache").apply { mkdirs() }
            val roots = FileProviderRoots(
                externalFilesRoot = externalDir,
                rootDir = tempRoot,
                internalFilesDir = filesDir,
                internalCacheDir = cacheDir
            )
            val pkg = "com.ripple.filemanager"

            val resolvedExt = ShareIntentResolver.resolveFileProviderFile(
                uriScheme = "content",
                uriAuthority = "$pkg.fileprovider",
                uriPath = "/external_files/Downloads/report.pdf",
                packageName = pkg,
                roots = roots
            )
            assertNotNull(resolvedExt)
            assertEquals(File(externalDir, "Downloads/report.pdf").canonicalPath, resolvedExt!!.canonicalPath)

            val resolvedFiles = ShareIntentResolver.resolveFileProviderFile(
                uriScheme = "content",
                uriAuthority = "$pkg.fileprovider",
                uriPath = "/internal_files/doc.txt",
                packageName = pkg,
                roots = roots
            )
            assertEquals(File(filesDir, "doc.txt").canonicalPath, resolvedFiles!!.canonicalPath)

            val resolvedDirect = ShareIntentResolver.resolveFileProviderFile(
                uriScheme = "file",
                uriAuthority = null,
                uriPath = File(externalDir, "photo.png").absolutePath,
                packageName = pkg,
                roots = roots
            )
            assertEquals(File(externalDir, "photo.png").absolutePath, resolvedDirect!!.absolutePath)

            assertNull(
                ShareIntentResolver.resolveFileProviderFile(
                    uriScheme = "content",
                    uriAuthority = "com.whatsapp.provider.media",
                    uriPath = "/item/123",
                    packageName = pkg,
                    roots = roots
                )
            )

            assertNull(
                ShareIntentResolver.resolveFileProviderFile(
                    uriScheme = "content",
                    uriAuthority = "$pkg.fileprovider",
                    uriPath = "/external_files/../files/secret.txt",
                    packageName = pkg,
                    roots = roots
                )
            )
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun expandSharedLocalFiles_expandsFoldersDeduplicatesAndFiltersExclusions() {
        val tempRoot = createTempDirectory("share_expand_test").toFile()
        try {
            val folder = File(tempRoot, "Project").apply { mkdirs() }
            val nested = File(folder, "sub").apply { mkdirs() }
            val f1 = File(folder, "a.txt").apply { writeText("hello") }
            val f2 = File(nested, "b.jpg").apply { writeText("img") }
            val vaultFile = File(folder, ".ripple_vault_secret").apply { writeText("secret") }
            val emptyFolder = File(tempRoot, "Empty").apply { mkdirs() }

            val expanded = ShareIntentResolver.expandSharedLocalFiles(
                targets = listOf(folder, f1, emptyFolder),
                isExcluded = { it.contains(".ripple_vault") }
            )

            assertTrue(expanded.hadEmptyDirectory)
            val resolvedPaths = expanded.files.map { it.canonicalPath }.toSet()
            assertEquals(setOf(f1.canonicalPath, f2.canonicalPath), resolvedPaths)
            assertFalse(resolvedPaths.contains(vaultFile.canonicalPath))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun sanitizeSharedFileName_cleansSeparatorsAndBlanks() {
        assertEquals("photo.png", ShareIntentResolver.sanitizeSharedFileName("folder/sub/photo.png"))
        assertEquals("shared_file", ShareIntentResolver.sanitizeSharedFileName(".."))
        assertEquals("shared_file", ShareIntentResolver.sanitizeSharedFileName("   "))
    }
}
