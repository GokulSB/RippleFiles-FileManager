package com.ripple.filemanager

import androidx.compose.runtime.Immutable

import android.content.Context
import android.os.Environment
import android.provider.DocumentsContract
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.isActive
import java.io.File
import java.io.InputStream
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.accounts.Account
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import org.json.JSONArray
import org.json.JSONObject

enum class SortMode { ALPHABETICAL, DATE, SIZE }

@Immutable
data class FileItem(
    val id: Int,
    val path: String,
    val name: String,
    val type: String,
    val kind: String,
    val size: String,
    val changed: String,
    val owner: String,
    val isPinned: Boolean = false,
    val isLocked: Boolean = false,
    val isEmptyFolder: Boolean = false,
    val sizeBytes: Long = 0,
    val lastModified: Long = 0,
    val originalPath: String? = null,
    val encodedTrashName: String? = null,
    val duration: String? = null,
    val thumbnailLink: String? = null,
    val folderItemCount: Int? = null
) {
    val isHidden: Boolean get() = name.startsWith(".")
}

fun suggestNonConflictingName(originalName: String, existingNames: Set<String>): String {
    val isHidden = originalName.startsWith(".")
    val rawName = if (isHidden) originalName.removePrefix(".") else originalName
    val dotIndex = rawName.lastIndexOf('.')
    val base = if (dotIndex > 0) rawName.substring(0, dotIndex) else rawName
    val ext = if (dotIndex > 0) rawName.substring(dotIndex) else ""
    val prefix = if (isHidden) "." else ""
    var counter = 1
    var candidate: String
    do {
        candidate = "$prefix$base ($counter)$ext"
        counter++
    } while (existingNames.contains(candidate))
    return candidate
}

data class FileDetails(
    val name: String,
    val path: String,
    val isFolder: Boolean,
    val size: String,
    val changed: String,
    val owner: String,
    val itemCount: Int? = null,
    val resolution: String? = null,
    val duration: String? = null,
    val format: String? = null
)

class FileRepository(private val context: Context) {
    private val videoDurationCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    private suspend fun listRestrictedFiles(location: String, dateFormat: java.text.SimpleDateFormat): List<FileItem>? {
        if (!location.contains("Android/data") && !location.contains("Android/obb") && !hasShizuku()) return null
        
        val items = mutableListOf<FileItem>()
        var idCounter = 10000

        // 1. Try Shizuku via direct newProcess (avoids binder timeouts and Shevery IPC crashes)
        if (hasShizuku()) {
            try {
                val m = rikka.shizuku.Shizuku::class.java.getDeclaredMethods().find { it.name == "newProcess" }
                m?.isAccessible = true
                val process = m?.invoke(null, arrayOf("sh", "-c", "ls -1Ap \"$location\" 2>/dev/null"), null, null) as? Process
                if (process == null) return emptyList()
                val reader = java.io.BufferedReader(java.io.InputStreamReader(process.inputStream))
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val p = line ?: continue
                    if (p.isEmpty()) continue
                    val isDir = p.endsWith("/")
                    val name = if (isDir) p.dropLast(1) else p
                    if (name == "." || name == "..") continue
                    
                    val fileTypeStr = if (isDir) "directory" else "file"
                    val sizeBytes = 0L
                    val lastModSec = 0L
                                
                    val type = when {
                        isDir -> "folder"
                        else -> {
                            val ext = name.substringAfterLast(".", "").lowercase(java.util.Locale.getDefault())
                            when (ext) {
                                "jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "heif", "svg" -> "image"
                                "mp4", "mkv", "avi", "mov", "webm" -> "video"
                                "mp3", "wav", "ogg", "flac", "m4a" -> "audio"
                                in com.ripple.filemanager.archive.ArchiveUtils.ARCHIVE_EXTENSIONS -> "archive"
                                "pdf", "doc", "docx", "txt", "json", "xls", "xlsx", "ppt", "pptx", "xml", "html", "htm", "md", "csv", "log" -> "doc"
                                "apk" -> "apk"
                                else -> "file"
                            }
                        }
                    }
                    val kind = when (type) {
                        "folder" -> "folder"
                        "image", "video", "audio" -> "media"
                        "archive" -> "archive"
                        "doc" -> "doc"
                        else -> "file"
                    }
                    val sizeStr = if (isDir) "" else formatSize(sizeBytes)
                    val changedStr = ""
                    val filePath = if (location.endsWith("/")) location + name else "$location/$name"
                    if (com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, filePath)) continue
                    
                    items.add(FileItem(
                        id = idCounter++,
                        path = filePath,
                        name = name,
                        type = type,
                        kind = kind,
                        size = sizeStr,
                        changed = changedStr,
                        owner = "Me",
                        isPinned = false,
                        isEmptyFolder = (isDir && sizeBytes == 0L),
                        sizeBytes = if (isDir) 0 else sizeBytes,
                        lastModified = lastModSec * 1000,
                        duration = null
                    ))
                }
                process.waitFor()
                if (items.isNotEmpty()) return items
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        return emptyList()
    }

    private fun listMediaStoreFiles(
        folderPath: String,
        dateFormat: java.text.SimpleDateFormat
    ): List<FileItem>? {
        try {
            val normalizedPath = if (folderPath.endsWith("/")) folderPath else "$folderPath/"
            val uri = android.provider.MediaStore.Files.getContentUri("external")
            val projection = arrayOf(
                android.provider.MediaStore.MediaColumns.DATA,
                android.provider.MediaStore.MediaColumns.DISPLAY_NAME,
                android.provider.MediaStore.MediaColumns.SIZE,
                android.provider.MediaStore.MediaColumns.DATE_MODIFIED
            )
            val selection = "${android.provider.MediaStore.MediaColumns.DATA} LIKE ?"
            val selectionArgs = arrayOf("$normalizedPath%")
            val cursor = context.contentResolver.query(uri, projection, selection, selectionArgs, null)
            cursor?.use { c ->
                val dataIdx = c.getColumnIndex(android.provider.MediaStore.MediaColumns.DATA)
                val nameIdx = c.getColumnIndex(android.provider.MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndex(android.provider.MediaStore.MediaColumns.SIZE)
                val dateIdx = c.getColumnIndex(android.provider.MediaStore.MediaColumns.DATE_MODIFIED)

                val directChildren = mutableMapOf<String, FileItem>()
                var idCounter = 30000

                while (c.moveToNext()) {
                    val fullPath = if (dataIdx != -1) c.getString(dataIdx) else null ?: continue
                    if (!fullPath.startsWith(normalizedPath)) continue
                    val relPath = fullPath.substring(normalizedPath.length)
                    if (relPath.isEmpty()) continue

                    val isDir = relPath.contains("/")
                    val childName = if (isDir) relPath.substringBefore("/") else (if (nameIdx != -1) c.getString(nameIdx) ?: relPath else relPath)
                    val childPath = normalizedPath + childName

                    if (directChildren.containsKey(childName) || com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, childPath)) {
                        continue
                    }

                    val sizeBytes = if (isDir) 0L else (if (sizeIdx != -1) c.getLong(sizeIdx) else 0L)
                    val lastModSec = if (dateIdx != -1) c.getLong(dateIdx) else 0L

                    val type = when {
                        isDir -> "folder"
                        else -> {
                            val ext = childName.substringAfterLast(".", "").lowercase(Locale.getDefault())
                            when (ext) {
                                "jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "heif", "svg" -> "image"
                                "mp4", "mkv", "avi", "mov", "webm" -> "video"
                                "mp3", "wav", "ogg", "flac", "m4a" -> "audio"
                                in com.ripple.filemanager.archive.ArchiveUtils.ARCHIVE_EXTENSIONS -> "archive"
                                "pdf", "doc", "docx", "txt", "json", "xls", "xlsx", "ppt", "pptx", "xml", "html", "htm", "md", "csv", "log" -> "doc"
                                "apk" -> "apk"
                                else -> "file"
                            }
                        }
                    }
                    val kind = when (type) {
                        "folder" -> "folder"
                        "image", "video", "audio" -> "media"
                        "archive" -> "archive"
                        "doc" -> "doc"
                        else -> "file"
                    }
                    val sizeStr = if (isDir) "" else formatSize(sizeBytes)
                    val changedStr = if (lastModSec > 0) dateFormat.format(Date(lastModSec * 1000)) else ""

                    directChildren[childName] = FileItem(
                        id = idCounter++,
                        path = childPath,
                        name = childName,
                        type = type,
                        kind = kind,
                        size = sizeStr,
                        changed = changedStr,
                        owner = "Me",
                        isPinned = false,
                        isEmptyFolder = false,
                        sizeBytes = sizeBytes,
                        lastModified = lastModSec * 1000
                    )
                }

                if (directChildren.isNotEmpty()) {
                    return directChildren.values.sortedWith(
                        compareBy({ !it.type.equals("folder") }, { it.name.lowercase() })
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    private fun runShizukuCommand(cmd: String): Boolean {
        return try {
            val m = rikka.shizuku.Shizuku::class.java.getDeclaredMethods().find { it.name == "newProcess" }
            m?.isAccessible = true
            val process = m?.invoke(null, arrayOf("sh", "-c", cmd), null, null) as? Process
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                val completed = process?.waitFor(15, java.util.concurrent.TimeUnit.SECONDS) ?: false
                completed && (process?.exitValue() == 0)
            } else {
                process?.waitFor() == 0
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
    
    suspend fun deleteRestrictedPath(path: String): Boolean = withContext(Dispatchers.IO) {
        if (path.contains("Android/data") || path.contains("Android/obb")) {
            if (hasShizuku()) {
                return@withContext runShizukuCommand("rm -rf \"$path\"")
            }
        }
        val file = java.io.File(path)
        var deleted = file.deleteRecursively()
        if (!deleted && file.exists()) {
            try {
                val uri = android.provider.MediaStore.Files.getContentUri("external")
                context.contentResolver.delete(uri, "${android.provider.MediaStore.MediaColumns.DATA} = ?", arrayOf(path))
            } catch (e: Exception) {}
            if (hasShizuku()) {
                deleted = runShizukuCommand("rm -rf \"$path\"")
            }
        }
        try {
            android.media.MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
        } catch (e: Exception) {}
        deleted || !file.exists()
    }

        fun runShizukuCommandWithOutput(cmd: String): Pair<Boolean, String> {
        return try {
            val m = rikka.shizuku.Shizuku::class.java.getDeclaredMethods().find { it.name == "newProcess" }
            m?.isAccessible = true
            val process = m?.invoke(null, arrayOf("sh", "-c", cmd), null, null) as? Process
            
            if (process == null) return Pair(false, "Process is null")
            
            val reader = java.io.BufferedReader(java.io.InputStreamReader(process.inputStream))
            val errReader = java.io.BufferedReader(java.io.InputStreamReader(process.errorStream))
            
            var output = ""
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                output += line + "\\n"
            }
            while (errReader.readLine().also { line = it } != null) {
                output += line + "\\n"
            }
            
            val exitCode = process.waitFor()
            Pair(exitCode == 0, output)
        } catch (e: Exception) {
            Pair(false, e.message ?: "Unknown error")
        }
    }
    
            fun uninstallApkSilent(packageName: String): Pair<Boolean, String> {
        if (!hasShizuku()) return Pair(false, "No Shizuku")
        return runShizukuCommandWithOutput("cmd package uninstall $packageName")
    }

    fun getPackageNameFromApk(path: String): String? {
        val pm = context.packageManager
        val pi = pm.getPackageArchiveInfo(path, 0)
        return pi?.packageName
    }

    fun installApkSilent(path: String, downgrade: Boolean): Pair<Boolean, String> {
        if (!hasShizuku()) return Pair(false, "No Shizuku")
        
        // We use 'cmd package install' with a piped stream (-S) from 'cat'.
        // 1. 'cat' runs as shell, which can read the FUSE filesystem (avoiding SELinux denials).
        // 2. 'cmd package install' is much faster than 'pm install' because it doesn't spin up a Dalvik VM.
        // 3. We avoid writing the APK to a temporary /data/local/tmp file, cutting disk I/O in half!
        
        val file = java.io.File(path)
        val size = file.length()
        
        if (size == 0L) {
            return Pair(false, "File not found or empty")
        }
        
        val cmd = if (downgrade) {
            "cat \"$path\" | cmd package install -r -d -S $size"
        } else {
            "cat \"$path\" | cmd package install -r -S $size"
        }
        
        return runShizukuCommandWithOutput(cmd)
    }

    // Shizuku calls cross a process boundary (binder). This used to run on every
    // single state update, so the answer is cached briefly instead.
    @Volatile private var shizukuCachedValue: Boolean = false
    @Volatile private var shizukuCachedAt: Long = 0L

    fun invalidateShizukuCache() {
        shizukuCachedAt = 0L
    }

    fun hasShizuku(): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        if (shizukuCachedAt != 0L && now - shizukuCachedAt < 2000L) return shizukuCachedValue
        val result = try {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
        shizukuCachedValue = result
        shizukuCachedAt = now
        return result
    }

    private val prefs = context.getSharedPreferences("sift_prefs", Context.MODE_PRIVATE)
    private var googleAccountEmail: String? = null
    private val driveServices = java.util.concurrent.ConcurrentHashMap<String, Drive>()
    
    val currentGoogleAccountEmail: String?
        get() = googleAccountEmail ?: prefs.getString("google_drive_email", null)

    fun getGoogleAccounts(): List<String> {
        val set = prefs.getStringSet("google_drive_accounts", null)
        if (!set.isNullOrEmpty()) {
            return set.toList()
        }
        val single = prefs.getString("google_drive_email", null)
        return if (single != null) listOf(single) else emptyList()
    }

    fun setActiveGoogleAccount(email: String) {
        googleAccountEmail = email
        prefs.edit().putString("google_drive_email", email).apply()
    }

    fun getDriveService(email: String? = null): Drive? {
        val targetEmail = email ?: currentGoogleAccountEmail ?: getGoogleAccounts().firstOrNull() ?: return null
        return driveServices.getOrPut(targetEmail) {
            val credential = GoogleAccountCredential.usingOAuth2(
                context, listOf(DriveScopes.DRIVE_FILE, DriveScopes.DRIVE)
            )
            credential.selectedAccount = Account(targetEmail, "com.google")
            Drive.Builder(
                NetHttpTransport(),
                GsonFactory.getDefaultInstance(),
                credential
            ).setApplicationName("Ripple Files").build()
        }
    }

    val driveService: Drive?
        get() = getDriveService()

    init {
        val accounts = getGoogleAccounts()
        for (acc in accounts) {
            try {
                getDriveService(acc)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun setGoogleAccount(email: String?) {
        googleAccountEmail = email
        val currentSet = getGoogleAccounts().toMutableSet()
        if (email != null) {
            currentSet.add(email)
            prefs.edit()
                .putStringSet("google_drive_accounts", currentSet)
                .putString("google_drive_email", email)
                .apply()
            getDriveService(email)
        } else {
            prefs.edit().remove("google_drive_email").apply()
        }
    }

    fun removeGoogleAccount(email: String) {
        val currentSet = getGoogleAccounts().toMutableSet()
        currentSet.remove(email)
        driveServices.remove(email)
        val nextEmail = currentSet.firstOrNull()
        googleAccountEmail = nextEmail
        val editor = prefs.edit().putStringSet("google_drive_accounts", currentSet)
        if (nextEmail != null) {
            editor.putString("google_drive_email", nextEmail)
        } else {
            editor.remove("google_drive_email")
        }
        editor.apply()
    }

    fun getPinnedFiles(): Set<String> {
        return prefs.getStringSet("pinned_files", emptySet()) ?: emptySet()
    }

    fun togglePin(path: String) {
        val current = getPinnedFiles().toMutableSet()
        if (current.contains(path)) current.remove(path) else current.add(path)
        prefs.edit().putStringSet("pinned_files", current).apply()
    }

    fun getLockedFiles(): Set<String> = prefs.getStringSet("locked_files", emptySet()) ?: emptySet()
    
    fun setLocked(path: String, locked: Boolean) {
        val current = getLockedFiles().toMutableSet()
        if (locked) current.add(path) else current.remove(path)
        prefs.edit().putStringSet("locked_files", current).apply()
    }
    
    fun getGlobalPasswordHash(): String = prefs.getString("lock_password_hash", null) ?: hashPassword("0000")
    fun setGlobalPasswordHash(hash: String?) = prefs.edit().putString("lock_password_hash", hash).apply()
    fun isBiometricEnabled(): Boolean = prefs.getBoolean("lock_biometric_enabled", false)
    fun setBiometricEnabled(enabled: Boolean) = prefs.edit().putBoolean("lock_biometric_enabled", enabled).apply()
    fun isVaultAlwaysShown(): Boolean = prefs.getBoolean("vault_always_shown", true)
    fun setVaultAlwaysShown(alwaysShown: Boolean) = prefs.edit().putBoolean("vault_always_shown", alwaysShown).apply()
    
    fun hashPassword(password: String): String {
        val bytes = java.security.MessageDigest.getInstance("SHA-256").digest(password.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }


    fun logRecentAction(path: String, action: String) {
        if (!path.startsWith("/") || com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, path)) return
        try {
            val historyStr = prefs.getString("recent_actions", "[]")
            val history = JSONArray(historyStr)
            val newAction = JSONObject().apply {
                put("path", path)
                put("action", action)
                put("timestamp", System.currentTimeMillis())
            }
            
            val newHistory = JSONArray()
            newHistory.put(newAction)
            
            var addedCount = 1
            for (i in 0 until history.length()) {
                if (addedCount >= 30) break
                val item = history.getJSONObject(i)
                if (item.getString("path") != path) {
                    newHistory.put(item)
                    addedCount++
                }
            }
            prefs.edit().putString("recent_actions", newHistory.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun clearRecentActions() {
        try {
            prefs.edit().putString("recent_actions", "[]").apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun removeRecentAction(path: String) {
        try {
            val historyStr = prefs.getString("recent_actions", "[]") ?: "[]"
            val history = JSONArray(historyStr)
            val updated = JSONArray()
            for (i in 0 until history.length()) {
                val item = history.getJSONObject(i)
                val itemPath = item.optString("path", "")
                if (itemPath.isNotEmpty() && itemPath != path) {
                    updated.put(item)
                }
            }
            prefs.edit().putString("recent_actions", updated.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun createFolder(parentPath: String, name: String): Boolean = withContext(Dispatchers.IO) {
        if (parentPath == "recent" || parentPath == "pinned") return@withContext false
        if (parentPath.startsWith("drive_id:") || parentPath == "drive" || parentPath.startsWith("drive:")) {
            val email = if (parentPath.startsWith("drive:")) parentPath.removePrefix("drive:").substringBefore("/") else currentGoogleAccountEmail
            val service = getDriveService(email) ?: return@withContext false
            return@withContext try {
                val folder = com.google.api.services.drive.model.File().apply {
                    this.name = name
                    this.mimeType = "application/vnd.google-apps.folder"
                    if (parentPath.startsWith("drive_id:")) {
                        val parentId = parentPath.removePrefix("drive_id:")
                        this.parents = listOf(parentId)
                    }
                }
                service.files().create(folder).setSupportsAllDrives(true).execute()
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
        val actualPath = when {
            parentPath == "home" -> Environment.getExternalStorageDirectory().absolutePath
            parentPath == "sd" || parentPath == "sd/" -> com.ripple.filemanager.data.StorageUtils.getSdCardPath(context) ?: parentPath
            else -> parentPath
        }
        if (actualPath.contains("Android/data") || actualPath.contains("Android/obb")) {
            if (hasShizuku()) {
                val fullPath = if (actualPath.endsWith("/")) actualPath + name else "$actualPath/$name"
                return@withContext runShizukuCommand("mkdir -p \"$fullPath\"")
            }
        }
        val newFolder = File(actualPath, name)
        if (!newFolder.exists()) {
            return@withContext newFolder.mkdirs()
        }
        return@withContext false
    }

    suspend fun createFile(parentPath: String, name: String): Boolean = withContext(Dispatchers.IO) {
        if (parentPath == "recent" || parentPath == "pinned") return@withContext false
        if (parentPath.startsWith("drive_id:") || parentPath == "drive" || parentPath.startsWith("drive:")) {
            val email = if (parentPath.startsWith("drive:")) parentPath.removePrefix("drive:").substringBefore("/") else currentGoogleAccountEmail
            val service = getDriveService(email) ?: return@withContext false
            return@withContext try {
                val file = com.google.api.services.drive.model.File().apply {
                    this.name = name
                    if (parentPath.startsWith("drive_id:")) {
                        val parentId = parentPath.removePrefix("drive_id:")
                        this.parents = listOf(parentId)
                    }
                }
                service.files().create(file).setSupportsAllDrives(true).execute()
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
        val actualPath = when {
            parentPath == "home" -> Environment.getExternalStorageDirectory().absolutePath
            parentPath == "sd" || parentPath == "sd/" -> com.ripple.filemanager.data.StorageUtils.getSdCardPath(context) ?: parentPath
            else -> parentPath
        }
        val newFile = File(actualPath, name)
        if (!newFile.exists()) {
            return@withContext try {
                newFile.createNewFile()
            } catch (e: Exception) {
                false
            }
        }
        return@withContext false
    }

    suspend fun getFiles(location: String): List<FileItem> = withContext(Dispatchers.IO) {
        val pinned = getPinnedFiles()
        val locked = getLockedFiles()
        
        if (location == "drive" || location.startsWith("drive:") || location.startsWith("drive_id:")) {
            val email = if (location.startsWith("drive:")) location.removePrefix("drive:").substringBefore("/") else currentGoogleAccountEmail
            val service = getDriveService(email)
            if (service != null) {
                return@withContext fetchDriveFiles(pinned, location, service)
            } else {
                return@withContext emptyList()
            }
        }
        
        val files = if (location == "pinned") {
            pinned.mapNotNull { path ->
                if (path.startsWith("drive_id:") || com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, path)) null else {
                    val f = File(path)
                    if (f.exists()) f else null
                }
            }.toTypedArray()
        } else if (location == "recent") {
            emptyArray<File>() // handled differently below
        } else {
            val resolvedLocation = if (location == "sd" || location == "sd/" || location == "sd:") {
                com.ripple.filemanager.data.StorageUtils.getSdCardPath(context) ?: location
            } else {
                location
            }
            val dateFormatForRestricted = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
            if (resolvedLocation.contains("Android/data") || resolvedLocation.contains("Android/obb")) {
                val restrictedItems = listRestrictedFiles(resolvedLocation, dateFormatForRestricted)
                if (restrictedItems != null) return@withContext restrictedItems
            }
            val rootDir = when (resolvedLocation) {
                "home" -> Environment.getExternalStorageDirectory()
                else -> File(resolvedLocation)
            }
            var rawFiles = rootDir.listFiles()
            if (rawFiles == null && resolvedLocation.startsWith("/mnt/media_rw/")) {
                val alt = File(resolvedLocation.replace("/mnt/media_rw/", "/storage/"))
                rawFiles = alt.listFiles()
            }
            if (rawFiles == null && resolvedLocation.startsWith("/storage/")) {
                val alt = File(resolvedLocation.replace("/storage/", "/mnt/media_rw/"))
                rawFiles = alt.listFiles()
            }
            if (rawFiles == null && hasShizuku()) {
                val shizukuItems = listRestrictedFiles(resolvedLocation, dateFormatForRestricted)
                if (!shizukuItems.isNullOrEmpty()) return@withContext shizukuItems
            }
            if (rawFiles == null) {
                val mediaStoreItems = listMediaStoreFiles(resolvedLocation, dateFormatForRestricted)
                if (!mediaStoreItems.isNullOrEmpty()) return@withContext mediaStoreItems
            }
            rawFiles ?: run {
                android.util.Log.e("RippleStorage", "listFiles() returned null for '$resolvedLocation'. Storage access may not be granted.")
                throw java.io.IOException(context.getString(R.string.storage_access_denied_or_error))
            }
        }

        val items = mutableListOf<FileItem>()
        var idCounter = 1

        val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

        if (location == "recent") {
            try {
                val historyStr = prefs.getString("recent_actions", "[]")
                val history = JSONArray(historyStr)
                for (i in 0 until history.length()) {
                    val item = history.getJSONObject(i)
                    val path = item.getString("path")
                    if (com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, path)) continue
                    val action = item.getString("action")
                    val timestamp = item.getLong("timestamp")
                    
                    val file = File(path)
                    if (!file.exists() && !path.startsWith("drive_id:")) continue
                    val name = if (file.exists()) file.name else path.substringAfterLast("/")
                    val isFolder = file.exists() && file.isDirectory
                    val ext = file.extension.lowercase(Locale.getDefault())

                    val type = when {
                        isFolder -> "folder"
                        ext in listOf("jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "heif", "svg") -> "image"
                        ext in listOf("mp4", "mkv", "avi", "mov", "webm") -> "video"
                        ext in listOf("mp3", "wav", "ogg", "flac", "m4a") -> "audio"
                        com.ripple.filemanager.archive.ArchiveUtils.isArchiveExtension(ext) -> "archive"
                        ext in listOf("pdf", "doc", "docx", "txt", "json", "xls", "xlsx", "ppt", "pptx") -> "doc"
                        ext == "apk" -> "apk"
                        else -> "file"
                    }
                    val kind = when (type) {
                        "folder" -> "folder"
                        "image", "video", "audio" -> "media"
                        "archive" -> "archive"
                        "doc" -> "doc"
                        else -> "file"
                    }
                    
                    // Display relative time for timestamp, e.g. "Just now", "2 mins ago"
                    val diff = System.currentTimeMillis() - timestamp
                    val timeStr = when {
                        diff < 60_000 -> "Just now"
                        diff < 3600_000 -> "${diff / 60_000} mins ago"
                        diff < 86400_000 -> "${diff / 3600_000} hours ago"
                        else -> "${diff / 86400_000} days ago"
                    }
                    
                    val displayAction = action.replace("Explored", "Visited")
                    
                    var durationStr: String? = null
                    if (type == "video" && file.exists()) {
                        try {
                            val retriever = android.media.MediaMetadataRetriever()
                            retriever.setDataSource(file.absolutePath)
                            val timeMillis = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                            if (timeMillis != null) {
                                val secs = (timeMillis / 1000) % 60
                                val mins = (timeMillis / (1000 * 60)) % 60
                                val hours = timeMillis / (1000 * 60 * 60)
                                durationStr = if (hours > 0) String.format("%02d:%02d:%02d", hours, mins, secs)
                                              else String.format("%02d:%02d", mins, secs)
                            }
                            retriever.release()
                        } catch(e: Exception) {}
                    }
                    
                    items.add(
                        FileItem(
                            id = idCounter++,
                            path = path,
                            name = name,
                            type = type,
                            kind = kind,
                            size = displayAction,
                            changed = timeStr,
                            owner = "Me",
                            isPinned = pinned.contains(path),
                            isLocked = locked.contains(path),
                            isEmptyFolder = false,
                            sizeBytes = 0,
                            lastModified = timestamp,
                            duration = durationStr
                        )
                    )
                }

                if (items.isEmpty()) {
                    val fallbackDirs = listOfNotNull(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                        Environment.getExternalStorageDirectory()
                    )
                    val candidateFiles = mutableListOf<File>()
                    for (dir in fallbackDirs) {
                        if (dir.exists() && dir.canRead()) {
                            dir.listFiles()?.let { candidateFiles.addAll(it) }
                        }
                    }
                    val sorted = candidateFiles
                        .filter { !it.name.startsWith(".") && it.exists() }
                        .distinctBy { it.absolutePath }
                        .sortedByDescending { it.lastModified() }
                        .take(15)

                    for (file in sorted) {
                        items.add(fileToItem(file, idCounter++, pinned, locked, dateFormat))
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            return@withContext items
        }

        for (file in files) {
            if (com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, file.absolutePath)) continue
            items.add(fileToItem(file, idCounter++, pinned, locked, dateFormat))
        }

        items.sortedWith(compareBy({ !it.isPinned }, { !it.type.equals("folder") }, { it.name.lowercase() }))
    }

    private fun fileToItem(file: File, id: Int, pinned: Set<String>, locked: Set<String>, dateFormat: SimpleDateFormat): FileItem {
        val isFolder = file.isDirectory
        val ext = file.extension.lowercase(Locale.getDefault())

        val type = when {
            isFolder -> "folder"
            ext in listOf("jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "heif", "svg") -> "image"
            ext in listOf("mp4", "mkv", "avi", "mov", "webm") -> "video"
            ext in listOf("mp3", "wav", "ogg", "flac", "m4a") -> "audio"
            com.ripple.filemanager.archive.ArchiveUtils.isArchiveExtension(ext) -> "archive"
            ext in listOf("pdf", "doc", "docx", "txt", "json", "xls", "xlsx", "ppt", "pptx", "xml", "html", "htm", "md", "csv", "log") -> "doc"
            ext == "apk" -> "apk"
            else -> "file"
        }

        val kind = when (type) {
            "folder" -> "folder"
            "image", "video", "audio" -> "media"
            "archive" -> "archive"
            "doc" -> "doc"
            else -> "file"
        }

        val count = if (isFolder) {
            file.list()?.count { !it.startsWith(".") } ?: 0
        } else 0
        
        val sizeStr = if (isFolder) {
            if (count == 1) "1 item" else "$count items"
        } else {
            formatSize(file.length())
        }

        val changedStr = dateFormat.format(Date(file.lastModified()))
        
        val durationStr: String? = if (type == "video") videoDurationCache[file.absolutePath] else null

        return FileItem(
            id = id,
            path = file.absolutePath,
            name = file.name,
            type = type,
            kind = kind,
            size = sizeStr,
            changed = changedStr,
            owner = "Me",
            isPinned = pinned.contains(file.absolutePath),
            isLocked = locked.contains(file.absolutePath),
            isEmptyFolder = isFolder && count == 0,
            sizeBytes = if (isFolder) 0L else file.length(),
            lastModified = file.lastModified(),
            duration = durationStr,
            folderItemCount = if (isFolder) count else null
        )
    }

    suspend fun searchLocalFiles(baseLocation: String, query: String, showHidden: Boolean = false): List<FileItem> = withContext(Dispatchers.IO) {
        if (baseLocation == "mega" || baseLocation.startsWith("mega_id:") || baseLocation.startsWith("smb_") || baseLocation.startsWith("ftp_") || baseLocation.startsWith("sftp_") || baseLocation == "drive" || baseLocation.startsWith("drive_id:") || baseLocation == "recent" || baseLocation == "pinned") {
            return@withContext emptyList()
        }

        val pinned = getPinnedFiles()
        val locked = getLockedFiles()
        val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        
        val rootPath = if (baseLocation == "home") Environment.getExternalStorageDirectory().absolutePath else baseLocation
        val rootDir = File(rootPath)
        val extStorageRoot = Environment.getExternalStorageDirectory().absolutePath
        
        val stack = java.util.Stack<File>()
        stack.push(rootDir)
        
        val results = mutableListOf<FileItem>()
        var idCounter = 1

        while (stack.isNotEmpty() && isActive) {
            val dir = stack.pop()
            val children = dir.listFiles() ?: continue
            
            for (child in children) {
                if (!isActive) break
                if (!showHidden && child.name.startsWith(".")) continue
                
                // Exclude Android folder at the root of internal storage
                if (child.name == "Android" && child.parentFile?.absolutePath == extStorageRoot) {
                    continue
                }
                
                if (com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, child.absolutePath)) continue

                if (child.name.contains(query, ignoreCase = true)) {
                    results.add(fileToItem(child, idCounter++, pinned, locked, dateFormat))
                }
                
                if (child.isDirectory && (showHidden || !child.name.startsWith("."))) {
                    stack.push(child)
                }
            }
        }
        
        results
    }

    suspend fun aiSearchLocalFiles(
        baseLocation: String,
        parsed: com.ripple.filemanager.data.ai.ParsedAiQuery,
        showHidden: Boolean = false
    ): List<FileItem> = withContext(Dispatchers.IO) {
        if (baseLocation == "mega" || baseLocation.startsWith("mega_id:") ||
            baseLocation.startsWith("smb_") || baseLocation.startsWith("ftp_") ||
            baseLocation.startsWith("sftp_") || baseLocation == "drive" ||
            baseLocation.startsWith("drive_id:") || baseLocation == "recent" ||
            baseLocation == "pinned"
        ) {
            return@withContext emptyList()
        }

        val pinned = getPinnedFiles()
        val locked = getLockedFiles()
        val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        val extStorageRoot = Environment.getExternalStorageDirectory().absolutePath
        val rootPath = if (baseLocation == "home" || parsed.searchAllStorage) extStorageRoot else baseLocation
        val rootDir = File(rootPath)
        if (!rootDir.exists()) return@withContext emptyList()

        val stack = java.util.Stack<File>()
        stack.push(rootDir)

        val scored = mutableListOf<Pair<FileItem, Int>>()
        var idCounter = 1
        val allowHidden = showHidden || parsed.includeHidden

        while (stack.isNotEmpty() && isActive) {
            val dir = stack.pop()
            val children = dir.listFiles() ?: continue

            for (child in children) {
                if (!isActive) break
                val childHidden = child.name.startsWith(".")
                if (!allowHidden && childHidden) continue
                if (child.name == "Android" && child.parentFile?.absolutePath == extStorageRoot) continue
                if (com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, child.absolutePath)) continue

                val isDir = child.isDirectory
                val isLock = locked.contains(child.absolutePath)
                val isPin = pinned.contains(child.absolutePath)
                val sizeVal = if (isDir) 0L else child.length()

                val score = com.ripple.filemanager.data.ai.OnDeviceAiSearchEngine.scoreCandidate(
                    name = child.name,
                    path = child.absolutePath,
                    isDirectory = isDir,
                    isHidden = childHidden,
                    sizeBytes = sizeVal,
                    lastModifiedMs = child.lastModified(),
                    isLocked = isLock,
                    isPinned = isPin,
                    parsed = parsed,
                    showHiddenSetting = showHidden
                )
                if (score > 0) {
                    scored.add(fileToItem(child, idCounter++, pinned, locked, dateFormat) to score)
                }

                if (isDir && (allowHidden || !childHidden)) {
                    stack.push(child)
                }
            }
        }

        scored.sortedWith(
            compareByDescending<Pair<FileItem, Int>> { it.second }
                .thenByDescending { it.first.lastModified }
                .thenBy { it.first.name.lowercase(Locale.getDefault()) }
        ).map { it.first }
    }

    /**
     * Resolves a spoken/typed folder name (e.g. "download", "downloads", "dcim", "camera",
     * "screenshots", or a user-created directory) to a local directory if present.
     */
    suspend fun resolveDirectoryByName(
        folderQuery: String,
        currentLocation: String
    ): File? = withContext(Dispatchers.IO) {
        val raw = folderQuery.trim()
        if (raw.isEmpty()) return@withContext null
        val lower = raw.lowercase(Locale.getDefault())
        val extRoot = Environment.getExternalStorageDirectory()

        fun firstExisting(vararg candidates: File): File? =
            candidates.firstOrNull { it.exists() && it.isDirectory }

        val canonicalMatch: File? = when {
            lower in setOf("download", "downloads", "donwload", "donwloads", "dwnload", "dl") ->
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            lower == "dcim" ->
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
            lower == "camera" ->
                firstExisting(
                    File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "Camera"),
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
                )
            lower in setOf("document", "documents", "doc", "docs") ->
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            lower in setOf("picture", "pictures", "pic", "pics", "photo", "photos", "image", "images") ->
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            lower in setOf("screenshot", "screenshots") ->
                firstExisting(
                    File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Screenshots"),
                    File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "Screenshots")
                )
            lower in setOf("movie", "movies", "video", "videos") ->
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            lower in setOf("music", "audio", "songs") ->
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
            lower in setOf("audiobook", "audiobooks") ->
                firstExisting(File(extRoot, "Audiobooks"))
            lower in setOf("whatsapp") ->
                firstExisting(
                    File(extRoot, "Android/media/com.whatsapp/WhatsApp"),
                    File(extRoot, "WhatsApp")
                )
            lower in setOf("telegram") ->
                firstExisting(
                    File(extRoot, "Android/media/org.telegram.messenger/Telegram"),
                    File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Telegram"),
                    File(extRoot, "Telegram")
                )
            lower in setOf("archive", "archives") ->
                firstExisting(
                    File(extRoot, "Archives"),
                    File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Archives")
                )
            lower in setOf("root", "internal", "internal storage", "storage") ->
                extRoot
            else -> null
        }
        if (canonicalMatch != null && canonicalMatch.exists() && canonicalMatch.isDirectory) {
            return@withContext canonicalMatch
        }

        // Check direct child of currentLocation (if local) and extRoot
        val searchRoots = buildList {
            if (currentLocation.startsWith("/")) {
                val cur = File(currentLocation)
                if (cur.exists() && cur.isDirectory) add(cur)
            }
            add(extRoot)
        }.distinctBy { it.absolutePath }

        for (root in searchRoots) {
            root.listFiles()?.firstOrNull {
                it.isDirectory && it.name.equals(raw, ignoreCase = true)
            }?.let { return@withContext it }
        }

        // Bounded BFS up to depth 3 across extRoot (skipping Android/Vault hidden folders)
        val queue = ArrayDeque<Pair<File, Int>>()
        queue.addLast(extRoot to 0)
        var fuzzyFallback: File? = null
        var visited = 0
        while (queue.isNotEmpty() && visited < 400 && isActive) {
            val (dir, depth) = queue.removeFirst()
            if (depth >= 3) continue
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (!child.isDirectory || child.name.startsWith(".")) continue
                if (child.name == "Android" && dir.absolutePath == extRoot.absolutePath) continue
                if (com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, child.absolutePath)) continue
                visited++
                if (child.name.equals(raw, ignoreCase = true)) {
                    return@withContext child
                }
                if (fuzzyFallback == null &&
                    com.ripple.filemanager.data.ai.OnDeviceAiSearchEngine.isDirectoryNameFuzzyMatch(raw, child.name)
                ) {
                    fuzzyFallback = child
                }
                queue.addLast(child to (depth + 1))
            }
        }
        fuzzyFallback
    }

    suspend fun resolveOrCreateMoveDestination(
        destName: String,
        sourceDir: File,
        currentLocation: String
    ): File = withContext(Dispatchers.IO) {
        val clean = destName.trim().ifEmpty { "Moved" }
        // Check inside sourceDir first if user asked for a subfolder by exact name
        sourceDir.listFiles()?.firstOrNull {
            it.isDirectory && it.name.equals(clean, ignoreCase = true)
        }?.let { return@withContext it }

        resolveDirectoryByName(clean, currentLocation)?.let { return@withContext it }

        val extRoot = Environment.getExternalStorageDirectory()
        val formattedName = clean.split(Regex("""\s+""")).joinToString(" ") { part ->
            part.replaceFirstChar { c -> if (c.isLowerCase()) c.titlecase(Locale.getDefault()) else c.toString() }
        }
        val target = File(extRoot, formattedName)
        if (!target.exists()) {
            target.mkdirs()
        }
        target
    }

    suspend fun getFileDetails(path: String): FileDetails = withContext(Dispatchers.IO) {
        val file = File(path)
        val isFolder = file.isDirectory
        val ext = file.extension.lowercase(Locale.getDefault())
        val dateFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
        
        var itemCount: Int? = null
        var totalSize = file.length()
        var resolution: String? = null
        var duration: String? = null
        val format = ext.uppercase(Locale.getDefault()).takeIf { it.isNotEmpty() }

        if (isFolder) {
            var filesCount = 0
            fun calculateDirSize(dir: File): Long {
                var size = 0L
                val children = dir.listFiles()
                if (children != null) {
                    for (child in children) {
                        if (child.isFile) {
                            size += child.length()
                            filesCount++
                        } else {
                            size += calculateDirSize(child)
                            filesCount++
                        }
                    }
                }
                return size
            }
            totalSize = calculateDirSize(file)
            itemCount = filesCount
        } else {
            if (ext in listOf("jpg", "jpeg", "png", "webp", "bmp")) {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, options)
                if (options.outWidth > 0 && options.outHeight > 0) {
                    resolution = "${options.outWidth} x ${options.outHeight}"
                }
            } else if (ext in listOf("mp4", "mkv", "avi", "mov", "mp3", "wav", "m4a", "ogg")) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(path)
                    val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    if (width != null && height != null) {
                        resolution = "$width x $height"
                    }
                    val timeMillis = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                    if (timeMillis != null) {
                        val secs = (timeMillis / 1000) % 60
                        val mins = (timeMillis / (1000 * 60)) % 60
                        val hours = timeMillis / (1000 * 60 * 60)
                        duration = if (hours > 0) String.format("%02d:%02d:%02d", hours, mins, secs)
                                   else String.format("%02d:%02d", mins, secs)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    try { retriever.release() } catch (e: Exception) {}
                }
            }
        }

        FileDetails(
            name = file.name,
            path = file.absolutePath,
            isFolder = isFolder,
            size = formatSize(totalSize),
            changed = dateFormat.format(Date(file.lastModified())),
            owner = "Me",
            itemCount = itemCount,
            resolution = resolution,
            duration = duration,
            format = format
        )
    }

    private fun formatSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var digitGroups = 0
        while (value >= 1024 && digitGroups < units.size - 1) {
            value /= 1024.0
            digitGroups++
        }
        return String.format(java.util.Locale.US, "%.2f %s", value, units[digitGroups])
    }

    private fun calculateTotalSize(paths: List<String>): Long {
        var total = 0L
        paths.forEach { path ->
            val file = File(path)
            if (file.exists()) {
                if (file.isDirectory) {
                    file.walkTopDown().forEach { if (it.isFile) total += it.length() }
                } else {
                    total += file.length()
                }
            }
        }
        return total
    }

    private suspend fun copyRecursivelyWithProgress(
        source: File,
        dest: File,
        onProgress: (Long) -> Unit,
        checkPause: suspend () -> Unit
    ) {
        if (source.isDirectory) {
            dest.mkdirs()
            source.listFiles()?.forEach { child ->
                copyRecursivelyWithProgress(child, File(dest, child.name), onProgress, checkPause)
            }
        } else {
            source.inputStream().use { input ->
                dest.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } >= 0) {
                        checkPause()
                        output.write(buffer, 0, bytesRead)
                        onProgress(bytesRead.toLong())
                    }
                }
            }
        }
    }

    suspend fun copyFiles(
        sourcePaths: List<String>, 
        destDir: String, 
        onProgress: (Float) -> Unit = {},
        checkPause: suspend () -> Unit = {}
    ) = withContext(Dispatchers.IO) {
        val destIsDrive = destDir == "drive" || destDir.startsWith("drive_id:")
        val destParentId = if (destDir == "drive") "root" else destDir.removePrefix("drive_id:")

        val totalBytes = calculateTotalSize(sourcePaths)
        var copiedBytes = 0L
        
        val dest = if (!destIsDrive) {
            when (destDir) {
                "home" -> Environment.getExternalStorageDirectory()
                "recent" -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                else -> File(destDir)
            }
        } else null

        val isDestRestricted = if (destIsDrive) false else destDir.contains("Android/data") || destDir.contains("Android/obb")
        val createdFiles = mutableListOf<String>()

        try {
            sourcePaths.forEach { path ->
                val sourceIsDrive = path.startsWith("drive_id:")
                val sourceId = if (sourceIsDrive) path.removePrefix("drive_id:") else ""
                val sourceName = path.substringAfterLast("/")
                
                checkPause()

                if (sourceIsDrive && destIsDrive) {
                    if (driveService != null) {
                        val newFile = com.google.api.services.drive.model.File()
                        newFile.parents = listOf(destParentId)
                        driveService!!.files().copy(sourceId, newFile).execute()
                        createdFiles.add("drive_id:$sourceId")
                    }
                } else if (sourceIsDrive && !destIsDrive) {
                    if (driveService != null) {
                        val driveFile = driveService!!.files().get(sourceId).setSupportsAllDrives(true).setFields("name, size, mimeType").execute()
                        val actualName = driveFile.name ?: sourceName.replace(":", "_")
                        val size = driveFile.size ?: 0L
                        val destPath = File(dest, actualName).absolutePath
                        val isGoogleDoc = driveFile.mimeType?.startsWith("application/vnd.google-apps.") == true
                        
                        if (isDestRestricted && hasShizuku()) {
                            val tempFile = File(context.cacheDir, actualName)
                            if (size == 0L || isGoogleDoc) {
                                tempFile.createNewFile()
                            } else {
                                val outputStream = java.io.FileOutputStream(tempFile)
                                driveService!!.files().get(sourceId).setSupportsAllDrives(true).executeMediaAndDownloadTo(outputStream)
                                outputStream.close()
                            }
                            val success = runShizukuCommand("cp \"${tempFile.absolutePath}\" \"$destPath\"")
                            tempFile.delete()
                            if (success) createdFiles.add(destPath)
                        } else {
                            val outputFile = File(destPath)
                            if (size == 0L || isGoogleDoc) {
                                outputFile.createNewFile()
                            } else {
                                val outputStream = java.io.FileOutputStream(outputFile)
                                driveService!!.files().get(sourceId).setSupportsAllDrives(true).executeMediaAndDownloadTo(outputStream)
                                outputStream.close()
                            }
                            createdFiles.add(destPath)
                        }
                    }
                } else if (!sourceIsDrive && destIsDrive) {
                    if (driveService != null) {
                        val sourceFile = File(path)
                        if (sourceFile.exists()) {
                            val fileContent = com.google.api.client.http.FileContent("application/octet-stream", sourceFile)
                            val driveFile = com.google.api.services.drive.model.File()
                            driveFile.name = sourceName
                            driveFile.parents = listOf(destParentId)
                            driveService!!.files().create(driveFile, fileContent).execute()
                            createdFiles.add(path)
                        }
                    }
                } else {
                    val isSourceRestricted = path.contains("Android/data") || path.contains("Android/obb")
                    val destPath = File(dest, sourceName).absolutePath

                    if ((isSourceRestricted || isDestRestricted) && hasShizuku()) {
                        val success = runShizukuCommand("cp -r \"$path\" \"$destPath\"")
                        if (success) createdFiles.add(destPath)
                    } else {
                        val sourceFile = File(path)
                        if (sourceFile.exists()) {
                            val targetFile = File(destPath)
                            createdFiles.add(destPath)
                            copyRecursivelyWithProgress(sourceFile, targetFile, { bytesRead ->
                                copiedBytes += bytesRead
                                if (totalBytes > 0) {
                                    onProgress(copiedBytes.toFloat() / totalBytes.toFloat())
                                }
                            }, checkPause)
                        }
                    }
                }
            }
            onProgress(1f)
        } catch (e: kotlinx.coroutines.CancellationException) {
            createdFiles.forEach { path ->
                if (!path.startsWith("drive_id:")) {
                    if (isDestRestricted && hasShizuku()) {
                        runShizukuCommand("rm -rf \"$path\"")
                    } else {
                        File(path).deleteRecursively()
                    }
                }
            }
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun moveFiles(
        sourcePaths: List<String>, 
        destDir: String, 
        onProgress: (Float) -> Unit = {},
        checkPause: suspend () -> Unit = {}
    ) = withContext(Dispatchers.IO) {
        val destIsDrive = destDir == "drive" || destDir.startsWith("drive_id:")
        val destParentId = if (destDir == "drive") "root" else destDir.removePrefix("drive_id:")

        val totalBytes = calculateTotalSize(sourcePaths)
        var copiedBytes = 0L
        
        val dest = if (!destIsDrive) {
            when (destDir) {
                "home" -> Environment.getExternalStorageDirectory()
                "recent" -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                else -> File(destDir)
            }
        } else null

        val isDestRestricted = if (destIsDrive) false else destDir.contains("Android/data") || destDir.contains("Android/obb")
        val createdFiles = mutableListOf<String>()

        try {
            sourcePaths.forEach { path ->
                val sourceIsDrive = path.startsWith("drive_id:")
                val sourceId = if (sourceIsDrive) path.removePrefix("drive_id:") else ""
                val sourceName = path.substringAfterLast("/")
                
                checkPause()

                if (sourceIsDrive && destIsDrive) {
                    if (driveService != null) {
                        val file = driveService!!.files().get(sourceId).setFields("parents").execute()
                        val previousParents = file.parents?.joinToString(",")
                        driveService!!.files().update(sourceId, null)
                            .setAddParents(destParentId)
                            .setRemoveParents(previousParents)
                            .setFields("id, parents")
                            .execute()
                    }
                } else if (sourceIsDrive && !destIsDrive) {
                    if (driveService != null) {
                        val driveFile = driveService!!.files().get(sourceId).setSupportsAllDrives(true).setFields("name, size, mimeType").execute()
                        val actualName = driveFile.name ?: sourceName.replace(":", "_")
                        val size = driveFile.size ?: 0L
                        val destPath = File(dest, actualName).absolutePath
                        val isGoogleDoc = driveFile.mimeType?.startsWith("application/vnd.google-apps.") == true
                        
                        if (isDestRestricted && hasShizuku()) {
                            val tempFile = File(context.cacheDir, actualName)
                            if (size == 0L || isGoogleDoc) {
                                tempFile.createNewFile()
                            } else {
                                val outputStream = java.io.FileOutputStream(tempFile)
                                driveService!!.files().get(sourceId).setSupportsAllDrives(true).executeMediaAndDownloadTo(outputStream)
                                outputStream.close()
                            }
                            val success = runShizukuCommand("cp \"${tempFile.absolutePath}\" \"$destPath\"")
                            tempFile.delete()
                            if (success) {
                                driveService!!.files().delete(sourceId).setSupportsAllDrives(true).execute()
                                createdFiles.add(destPath)
                            }
                        } else {
                            val outputFile = File(destPath)
                            if (size == 0L || isGoogleDoc) {
                                outputFile.createNewFile()
                            } else {
                                val outputStream = java.io.FileOutputStream(outputFile)
                                driveService!!.files().get(sourceId).setSupportsAllDrives(true).executeMediaAndDownloadTo(outputStream)
                                outputStream.close()
                            }
                            driveService!!.files().delete(sourceId).setSupportsAllDrives(true).execute()
                            createdFiles.add(destPath)
                        }
                    }
                } else if (!sourceIsDrive && destIsDrive) {
                    if (driveService != null) {
                        val sourceFile = File(path)
                        if (sourceFile.exists()) {
                            val fileContent = com.google.api.client.http.FileContent("application/octet-stream", sourceFile)
                            val driveFile = com.google.api.services.drive.model.File()
                            driveFile.name = sourceName
                            driveFile.parents = listOf(destParentId)
                            driveService!!.files().create(driveFile, fileContent).execute()
                            sourceFile.deleteRecursively()
                            createdFiles.add(path)
                        }
                    }
                } else {
                    val isSourceRestricted = path.contains("Android/data") || path.contains("Android/obb")
                    val destPath = File(dest, sourceName).absolutePath

                    if ((isSourceRestricted || isDestRestricted) && hasShizuku()) {
                        val success = runShizukuCommand("mv \"$path\" \"$destPath\"")
                        if (success) createdFiles.add(destPath)
                    } else {
                        val sourceFile = File(path)
                        if (sourceFile.exists()) {
                            val targetFile = File(destPath)
                            if (sourceFile.renameTo(targetFile)) {
                                createdFiles.add(destPath)
                                copiedBytes += sourceFile.length()
                                if (totalBytes > 0) {
                                    onProgress(copiedBytes.toFloat() / totalBytes.toFloat())
                                }
                            } else {
                                createdFiles.add(destPath)
                                copyRecursivelyWithProgress(sourceFile, targetFile, { bytesRead ->
                                    copiedBytes += bytesRead
                                    if (totalBytes > 0) {
                                        onProgress(copiedBytes.toFloat() / totalBytes.toFloat())
                                    }
                                }, checkPause)
                                sourceFile.deleteRecursively()
                            }
                        }
                    }
                }
            }
            onProgress(1f)
        } catch (e: kotlinx.coroutines.CancellationException) {
            createdFiles.forEach { path ->
                if (!path.startsWith("drive_id:")) {
                    if (isDestRestricted && hasShizuku()) {
                        runShizukuCommand("rm -rf \"$path\"")
                    } else {
                        File(path).deleteRecursively()
                    }
                }
            }
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun renameFile(path: String, newName: String): Boolean = withContext(Dispatchers.IO) {
        if (path.startsWith("drive_id:")) {
            val fileId = path.removePrefix("drive_id:")
            try {
                val driveFile = com.google.api.services.drive.model.File().apply {
                    name = newName
                }
                driveService?.files()?.update(fileId, driveFile)?.execute()
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        } else {
            if (path.contains("Android/data") || path.contains("Android/obb")) {
                if (hasShizuku()) {
                    val file = File(path)
                    val parent = file.parentFile?.absolutePath ?: path.substringBeforeLast("/")
                    val targetPath = if (parent.endsWith("/")) parent + newName else "$parent/$newName"
                    return@withContext runShizukuCommand("mv \"$path\" \"$targetPath\"")
                }
            }
            val file = File(path)
            if (file.exists()) {
                val newFile = File(file.parentFile, newName)
                file.renameTo(newFile)
            } else {
                false
            }
        }
    }
    var currentDrivePickedIds: Set<String>? = null

    private suspend fun fetchDriveFiles(pinned: Set<String>, location: String, targetService: Drive? = null): List<FileItem> = withContext(Dispatchers.IO) {
        val locked = getLockedFiles()
        val query = if (location == "drive" || location.startsWith("drive:")) {
            "trashed = false and 'root' in parents"
        } else {
            val folderId = location.removePrefix("drive_id:")
            "trashed = false and '$folderId' in parents"
        }
        
        val service = targetService ?: driveService ?: return@withContext emptyList()
        var driveFiles = try {
            val result = service.files().list()
                .setSpaces("drive")
                .setQ(query)
                .setSupportsAllDrives(true)
                .setIncludeItemsFromAllDrives(true)
                .setFields("nextPageToken, files(id, name, mimeType, size, modifiedTime, owners, thumbnailLink)")
                .execute()
            result.files ?: emptyList()
        } catch (e: Exception) {
            if (location == "drive" || location.startsWith("drive:")) {
                try {
                    val fallback = service.files().list()
                        .setSpaces("drive")
                        .setQ("trashed = false")
                        .setSupportsAllDrives(true)
                        .setIncludeItemsFromAllDrives(true)
                        .setFields("nextPageToken, files(id, name, mimeType, size, modifiedTime, owners, thumbnailLink)")
                        .execute()
                    fallback.files ?: emptyList()
                } catch (fallbackEx: Exception) {
                    throw fallbackEx
                }
            } else {
                throw e
            }
        }

        if (driveFiles.isEmpty() && (location == "drive" || location.startsWith("drive:"))) {
            try {
                val fallback = service.files().list()
                    .setSpaces("drive")
                    .setQ("trashed = false")
                    .setSupportsAllDrives(true)
                    .setIncludeItemsFromAllDrives(true)
                    .setFields("nextPageToken, files(id, name, mimeType, size, modifiedTime, owners, thumbnailLink)")
                    .execute()
                driveFiles = fallback.files ?: emptyList()
            } catch (e: Exception) {
                // Ignore fallback error
            }
        }

        if ((location == "drive" || location.startsWith("drive:")) && !currentDrivePickedIds.isNullOrEmpty()) {
            driveFiles = driveFiles.filter { it.id in currentDrivePickedIds!! }
        }
            val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
            
            val items = mutableListOf<FileItem>()
            var idCounter = 1000
            
            for (file in driveFiles) {
                val isFolder = file.mimeType == "application/vnd.google-apps.folder"
                val name = file.name ?: "Unknown"
                val ext = name.substringAfterLast('.', "").lowercase(Locale.getDefault())
                
                val type = when {
                    isFolder -> "folder"
                    file.mimeType?.startsWith("image/") == true -> "image"
                    file.mimeType?.startsWith("video/") == true -> "video"
                    file.mimeType?.startsWith("audio/") == true -> "audio"
                    file.mimeType?.contains("pdf") == true -> "doc"
                    file.mimeType?.contains("document") == true -> "doc"
                    ext in listOf("jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "heif", "svg") -> "image"
                    ext in listOf("mp4", "mkv", "avi", "mov", "webm") -> "video"
                    ext in listOf("mp3", "wav", "ogg", "flac", "m4a") -> "audio"
                    com.ripple.filemanager.archive.ArchiveUtils.isArchiveExtension(ext) -> "archive"
                    ext in listOf("pdf", "doc", "docx", "txt", "json", "xls", "xlsx", "ppt", "pptx") -> "doc"
                    ext == "apk" -> "apk"
                    else -> "file"
                }

                val kind = when (type) {
                    "folder" -> "folder"
                    "image", "video", "audio" -> "media"
                    "archive" -> "archive"
                    "doc" -> "doc"
                    else -> "file"
                }
                
                val sizeStr = if (isFolder) {
                    "--"
                } else {
                    file.getSize()?.toLong()?.let { formatSize(it) } ?: "Unknown"
                }
                
                val changedStr = file.modifiedTime?.value?.let { dateFormat.format(Date(it)) } ?: "Unknown"
                
                items.add(
                    FileItem(
                        id = idCounter++,
                        path = "drive_id:${file.id}",
                        name = name,
                        type = type,
                        kind = kind,
                        size = sizeStr,
                        changed = changedStr,
                        owner = file.owners?.firstOrNull()?.displayName ?: "Me",
                        isPinned = pinned.contains("drive_id:${file.id}"),
                        isLocked = locked.contains("drive_id:${file.id}"),
                        isEmptyFolder = isFolder,
                        sizeBytes = file.getSize()?.toLong() ?: 0L,
                        lastModified = file.modifiedTime?.value ?: 0L,
                        thumbnailLink = file.thumbnailLink
                    )
                )
            }
            return@withContext items
    }



    suspend fun deleteDriveFile(fileId: String): String? = withContext(Dispatchers.IO) {
        if (driveService == null) return@withContext "Drive service not initialized"
        try {
            val file = com.google.api.services.drive.model.File().setTrashed(true)
            driveService!!.files().update(fileId, file).setSupportsAllDrives(true).execute()
            null
        } catch (e: Exception) {
            e.printStackTrace()
            try {
                driveService!!.files().delete(fileId).setSupportsAllDrives(true).execute()
                null
            } catch (e2: Exception) {
                e2.printStackTrace()
                e2.message ?: "Unknown error"
            }
        }
    }

    // Added for FileSource/dual-pane support: pulls the download/upload
    // logic that already existed inside copyFiles() into standalone,
    // reusable methods so DriveFileSource can call them directly.
    suspend fun downloadDriveFileToLocal(fileId: String, destination: File, email: String? = null): Result<File> = withContext(Dispatchers.IO) {
        val service = getDriveService(email) ?: return@withContext Result.failure(IllegalStateException("Drive not connected"))
        try {
            val driveFile = service.files().get(fileId)
                .setSupportsAllDrives(true)
                .setFields("name, size, mimeType")
                .execute()
            val isGoogleDoc = driveFile.mimeType?.startsWith("application/vnd.google-apps.") == true
            val mimeType = driveFile.mimeType ?: ""

            if (mimeType == "application/vnd.google-apps.folder") {
                return@withContext Result.failure(IllegalStateException("Cannot download folder as file"))
            }

            if (destination.exists() && destination.length() == 0L) {
                destination.delete()
            }

            if (isGoogleDoc) {
                val exportMimeType = when (driveFile.mimeType) {
                    "application/vnd.google-apps.drawing" -> "image/png"
                    else -> "application/pdf"
                }
                java.io.FileOutputStream(destination).use { out ->
                    service.files().export(fileId, exportMimeType).executeMediaAndDownloadTo(out)
                }
            } else {
                java.io.FileOutputStream(destination).use { out ->
                    service.files().get(fileId).setSupportsAllDrives(true).executeMediaAndDownloadTo(out)
                }
            }
            Result.success(destination)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadLocalFileToDrive(localFile: File, destParentLocation: String, email: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val service = getDriveService(email) ?: return@withContext Result.failure(IllegalStateException("Drive not connected"))
        try {
            val destParentId = if (destParentLocation == "drive" || destParentLocation.startsWith("drive:")) "root" else destParentLocation.removePrefix("drive_id:")
            val fileContent = com.google.api.client.http.FileContent("application/octet-stream", localFile)
            val driveFile = com.google.api.services.drive.model.File()
            driveFile.name = localFile.name
            driveFile.parents = listOf(destParentId)
            service.files().create(driveFile, fileContent).setSupportsAllDrives(true).execute()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getDriveStorageQuota(email: String? = null): Pair<Long, Long>? = withContext(Dispatchers.IO) {
        val service = getDriveService(email) ?: return@withContext null
        try {
            val about = service.about().get().setFields("storageQuota").execute()
            val quota = about.storageQuota
            val limit = quota.limit ?: 0L
            val usage = quota.usage ?: 0L
            return@withContext Pair(usage, limit)
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext null
        }
    }

    suspend fun downloadDriveFile(fileId: String, fileName: String, email: String? = null): File? = withContext(Dispatchers.IO) {
        val service = getDriveService(email) ?: return@withContext null
        try {
            val cacheDir = File(context.cacheDir, "cloud_cache")
            if (!cacheDir.exists()) {
                cacheDir.mkdirs()
            }
            val outputFile = File(cacheDir, fileName)
            if (outputFile.exists() && outputFile.length() == 0L) {
                outputFile.delete()
            }
            
            // First check if the file is a google docs file (which has no direct media stream)
            val driveFile = service.files().get(fileId)
                .setSupportsAllDrives(true)
                .setFields("id, name, size, mimeType")
                .execute()
            val mimeType = driveFile.mimeType ?: ""

            if (mimeType.startsWith("application/vnd.google-apps.")) {
                if (mimeType == "application/vnd.google-apps.folder") {
                    return@withContext null // Never download a folder as a file
                }
                val exportMimeType = when (mimeType) {
                    "application/vnd.google-apps.spreadsheet" -> "application/pdf"
                    "application/vnd.google-apps.presentation" -> "application/pdf"
                    "application/vnd.google-apps.drawing" -> "image/png"
                    else -> "application/pdf"
                }
                val exportFile = if (outputFile.name.endsWith(".pdf", ignoreCase = true) || (exportMimeType == "image/png" && outputFile.name.endsWith(".png", ignoreCase = true))) {
                    outputFile
                } else {
                    val base = outputFile.nameWithoutExtension
                    val targetExt = if (exportMimeType == "image/png") ".png" else ".pdf"
                    File(cacheDir, "$base$targetExt")
                }
                if (exportFile.exists() && exportFile.length() == 0L) {
                    exportFile.delete()
                }
                java.io.FileOutputStream(exportFile).use { out ->
                    service.files().export(fileId, exportMimeType).executeMediaAndDownloadTo(out)
                }
                return@withContext exportFile
            }

            java.io.FileOutputStream(outputFile).use { out ->
                service.files().get(fileId)
                    .setSupportsAllDrives(true)
                    .executeMediaAndDownloadTo(out)
            }
            return@withContext outputFile
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext null
        }
    }

    suspend fun scanDeviceForCleaner(): CleanerData = withContext(Dispatchers.IO) {
        val rootDir = Environment.getExternalStorageDirectory()
        val docFiles = mutableListOf<FileItem>()
        val imgFiles = mutableListOf<FileItem>()
        val vidFiles = mutableListOf<FileItem>()
        val audioFiles = mutableListOf<FileItem>()
        val appFiles = mutableListOf<FileItem>()
        val archiveFiles = mutableListOf<FileItem>()
        val largeFiles = mutableListOf<FileItem>()
        val emptyFolderFiles = mutableListOf<FileItem>()
        val allFilesBySize = mutableMapOf<Long, MutableList<FileItem>>()
        
        var docsSize = 0L
        var imgSize = 0L
        var vidSize = 0L
        var audioSize = 0L
        var appSize = 0L
        var archiveSize = 0L
        var largeFilesSize = 0L
        
        val docExts = setOf("pdf", "doc", "docx", "txt", "json", "xls", "xlsx", "ppt", "pptx", "csv")
        val imgExts = setOf("jpg", "jpeg", "png", "gif", "bmp", "webp", "heic")
        val vidExts = setOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "webm")
        val audioExts = setOf("mp3", "wav", "flac", "ogg", "m4a", "aac")
        val appExts = setOf("apk", "xapk", "aab")
        val archiveExts = com.ripple.filemanager.archive.ArchiveUtils.ARCHIVE_EXTENSIONS
        
        val pinned = getPinnedFiles()
        val locked = getLockedFiles()
        var idCounter = 100000

        try {
            rootDir.walkTopDown().onEnter { dir ->
                val path = dir.absolutePath
                val name = dir.name
                !path.contains("/Android/data") &&
                !path.contains("/Android/obb") &&
                !name.startsWith(".ripple_trash") &&
                !path.contains("/.ripple_trash") &&
                !com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, path) &&
                (!name.startsWith(".") || dir == rootDir)
            }.forEach { file ->
                if (file.name.startsWith(".")) return@forEach
                if (file.absolutePath.contains("/.ripple_trash")) return@forEach
                if (com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, file.absolutePath)) return@forEach

                
                if (file.isDirectory) {
                    val children = file.list()
                    if (children != null && children.isEmpty()) {
                        val modified = file.lastModified()
                        emptyFolderFiles.add(
                            FileItem(
                                id = idCounter++,
                                path = file.absolutePath,
                                name = file.name,
                                type = "folder",
                                kind = "folder",
                                size = "--",
                                changed = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(modified)),
                                owner = "Me",
                                isPinned = pinned.contains(file.absolutePath),
                                isLocked = locked.contains(file.absolutePath),
                                isEmptyFolder = true,
                                sizeBytes = 0L,
                                lastModified = modified
                            )
                        )
                    }
                } else {
                    val size = file.length()
                    val ext = file.extension.lowercase(Locale.getDefault())
                    val modified = file.lastModified()
                    val changedStr = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(modified))
                    
                    var durationStr: String? = null
                    
                    val typeStr = when {
                        ext in setOf("jpg", "jpeg", "png", "gif", "bmp", "webp", "heic") -> "image"
                        ext in setOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "3gp", "ts", "m2ts", "ogv", "vob", "mpg", "mpeg") -> "video"
                        ext in setOf("mp3", "wav", "flac", "ogg", "m4a", "aac", "opus", "ape", "wma", "mpc", "wv", "tta", "dsf", "dff", "dts", "ac3", "mka") -> "audio"
                        ext in setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz") -> "archive"
                        ext in setOf("pdf", "doc", "docx", "txt", "json", "xls", "xlsx", "ppt", "pptx", "csv") -> "doc"
                        ext in setOf("apk", "xapk", "aab") -> "apk"
                        else -> "file"
                    }
                    val item = FileItem(
                        id = idCounter++,
                        path = file.absolutePath,
                        name = file.name,
                        type = typeStr,
                        kind = "file",
                        size = formatSize(size),
                        changed = changedStr,
                        owner = "Me",
                        isPinned = pinned.contains(file.absolutePath),
                        isLocked = locked.contains(file.absolutePath),
                        isEmptyFolder = false,
                        sizeBytes = size,
                        lastModified = modified,
                        duration = durationStr
                    )
                    
                    if (ext in docExts) {
                        docFiles.add(item)
                        docsSize += size
                    } else if (ext in imgExts) {
                        imgFiles.add(item)
                        imgSize += size
                    } else if (ext in vidExts) {
                        vidFiles.add(item)
                        vidSize += size
                    } else if (ext in audioExts) {
                        audioFiles.add(item)
                        audioSize += size
                    } else if (ext in appExts) {
                        appFiles.add(item)
                        appSize += size
                    } else if (ext in archiveExts) {
                        archiveFiles.add(item)
                        archiveSize += size
                    }
                    
                    if (size >= 50L * 1024L * 1024L) {
                        largeFiles.add(item)
                        largeFilesSize += size
                    }
                    
                    if (size > 1024L) { // Only consider files larger than 1KB for duplicates
                        allFilesBySize.getOrPut(size) { mutableListOf() }.add(item)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val downloadFilesList = downloadDir.listFiles()?.filter { !it.name.startsWith(".") } ?: emptyList()
        val downloadsCount = downloadFilesList.size
        val downloadsSize = downloadFilesList.sumOf { if (it.isFile) it.length() else 0L }
        val downloadFiles = downloadFilesList.map { f ->
            val size = if (f.isFile) f.length() else 0L
            val modified = f.lastModified()
            val isDir = f.isDirectory
            val ext = f.extension.lowercase(Locale.getDefault())
            val typeStr = when {
                ext in setOf("jpg", "jpeg", "png", "gif", "bmp", "webp", "heic") -> "image"
                ext in setOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "3gp", "ts", "m2ts", "ogv", "vob", "mpg", "mpeg") -> "video"
                ext in setOf("mp3", "wav", "flac", "ogg", "m4a", "aac", "opus", "ape", "wma", "mpc", "wv", "tta", "dsf", "dff", "dts", "ac3", "mka") -> "audio"
                com.ripple.filemanager.archive.ArchiveUtils.isArchiveExtension(ext) -> "archive"
                ext in setOf("pdf", "doc", "docx", "txt", "json", "xls", "xlsx", "ppt", "pptx", "csv") -> "doc"
                ext in setOf("apk", "xapk", "aab") -> "apk"
                else -> "file"
            }
            FileItem(
                id = idCounter++,
                path = f.absolutePath,
                name = f.name,
                type = if (isDir) "folder" else typeStr,
                kind = if (isDir) "folder" else "file",
                size = if (isDir) "--" else formatSize(size),
                changed = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(modified)),
                owner = "Me",
                isPinned = pinned.contains(f.absolutePath),
                isLocked = locked.contains(f.absolutePath),
                isEmptyFolder = isDir && (f.list()?.isEmpty() == true),
                sizeBytes = size,
                lastModified = modified
            )
        }.sortedByDescending { it.lastModified }

        val stat = android.os.StatFs(Environment.getDataDirectory().absolutePath)
        val totalStorageBytes = stat.totalBytes
        val freeStorageBytes = stat.availableBytes
        val usedStorageBytes = totalStorageBytes - freeStorageBytes

        // Calculate other bytes by subtracting known categories from the actual used space
        val knownScannedBytes = docsSize + imgSize + vidSize + audioSize + appSize + archiveSize
        val otherBytes = java.lang.Math.max(0L, usedStorageBytes - knownScannedBytes)
        
        // Find duplicates
        val duplicateFiles = mutableListOf<FileItem>()
        var duplicateSize = 0L
        for ((size, files) in allFilesBySize) {
            if (files.size > 1) {
                // Potential duplicates based on size. Compute full file hash.
                val filesByHash = mutableMapOf<String, MutableList<FileItem>>()
                for (fileItem in files) {
                    try {
                        val digest = java.security.MessageDigest.getInstance("SHA-256")
                        val file = java.io.File(fileItem.path)
                        file.inputStream().use { input ->
                            val buffer = ByteArray(8192)
                            var read: Int
                            var totalRead = 0
                            while (input.read(buffer).also { read = it } != -1) {
                                digest.update(buffer, 0, read)
                                totalRead += read
                                if (totalRead >= 16384) break // Hash only first 16KB for extreme speedup
                            }
                        }
                        val hash = digest.digest().joinToString("") { "%02x".format(it) }
                        filesByHash.getOrPut(hash) { mutableListOf() }.add(fileItem)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                
                // Add exact duplicates to the list (excluding the original)
                for ((_, hashFiles) in filesByHash) {
                    if (hashFiles.size > 1) {
                        // Function to check if a file can be deleted
                        fun canDelete(path: String): Boolean {
                            if (File(path).canWrite()) return true
                            if (hasShizuku() && (path.contains("Android/data") || path.contains("Android/obb"))) return true
                            return false
                        }

                        // Sort by deleteability (false first, so undeletable becomes original) and then by modified time
                        val sorted = hashFiles.sortedWith(compareBy({ canDelete(it.path) }, { it.lastModified }))
                        
                        // Keep the rest as extras, but only if they are actually deletable
                        val extras = sorted.drop(1).filter { canDelete(it.path) }
                        if (extras.isNotEmpty()) {
                            duplicateFiles.addAll(extras)
                            duplicateSize += size * extras.size
                        }
                    }
                }
            }
        }
        
        return@withContext CleanerData(
            documents = CleanerCategoryData("Documents", docFiles.sortedByDescending { it.sizeBytes }.toImmutableList(), docsSize),
            images = CleanerCategoryData("Images", imgFiles.sortedByDescending { it.sizeBytes }.toImmutableList(), imgSize),
            videos = CleanerCategoryData("Videos", vidFiles.sortedByDescending { it.sizeBytes }.toImmutableList(), vidSize),
            audio = CleanerCategoryData("Audio", audioFiles.sortedByDescending { it.sizeBytes }.toImmutableList(), audioSize),
            apps = CleanerCategoryData("Apps", appFiles.sortedByDescending { it.sizeBytes }.toImmutableList(), appSize),
            emptyFolders = CleanerCategoryData("Empty folders", emptyFolderFiles.toImmutableList(), 0L),
            duplicates = CleanerCategoryData("Duplicates", duplicateFiles.sortedByDescending { it.sizeBytes }.toImmutableList(), duplicateSize),
            otherBytes = otherBytes,
            totalStorageBytes = totalStorageBytes,
            freeStorageBytes = freeStorageBytes,
            archives = CleanerCategoryData("Archives", archiveFiles.sortedByDescending { it.sizeBytes }.toImmutableList(), archiveSize),
            downloadsCount = downloadsCount,
            downloadsSizeBytes = downloadsSize,
            largeFilesSizeBytes = largeFilesSize,
            downloads = CleanerCategoryData("Downloads", downloadFiles.toImmutableList(), downloadsSize),
            large = CleanerCategoryData("Large", largeFiles.sortedByDescending { it.sizeBytes }.toImmutableList(), largeFilesSize)
        )
    }

    val trashDir = File(Environment.getExternalStorageDirectory(), ".ripple_trash")

suspend fun moveToTrash(paths: List<String>) = withContext(Dispatchers.IO) {
        if (!trashDir.exists()) trashDir.mkdirs()
        
        val noMedia = File(trashDir, ".nomedia")
        if (!noMedia.exists()) noMedia.createNewFile()

        val registryFile = File(trashDir, "trash_registry.json")
        val registry = if (registryFile.exists()) {
            JSONArray(registryFile.readText())
        } else {
            JSONArray()
        }

        paths.forEach { path ->
            try {
                val sourceFile = File(path)
                val encodedName = android.util.Base64.encodeToString(path.toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)
                val destFile = File(trashDir, encodedName)
                
                var success = false
                val isRestricted = path.contains("Android/data") || path.contains("Android/obb")
                
                  if (isRestricted && hasShizuku()) {
                      success = runShizukuCommand("cp -r \"$path\" \"${destFile.absolutePath}\"")
                      if (success) runShizukuCommand("rm -rf \"$path\"")
                  } else {
                    if (sourceFile.exists()) {
                        success = sourceFile.renameTo(destFile) || (sourceFile.copyRecursively(destFile, overwrite = true) && sourceFile.deleteRecursively())
                        if (!success && destFile.exists() && sourceFile.exists()) {
                            // If copied to trash but source couldn't be deleted by File API, try fallbacks
                            try {
                                val uri = android.provider.MediaStore.Files.getContentUri("external")
                                context.contentResolver.delete(uri, "${android.provider.MediaStore.MediaColumns.DATA} = ?", arrayOf(path))
                            } catch (e: Exception) {}
                            if (hasShizuku() && sourceFile.exists()) {
                                runShizukuCommand("rm -rf \"$path\"")
                            }
                            success = !sourceFile.exists()
                            if (!success && destFile.exists()) {
                                destFile.deleteRecursively()
                            }
                        }
                    }
                }

                if (success) {
                    try {
                        val uri = android.provider.MediaStore.Files.getContentUri("external")
                        context.contentResolver.delete(uri, "${android.provider.MediaStore.MediaColumns.DATA} = ?", arrayOf(path))
                    } catch (e: Exception) {}
                    for (j in registry.length() - 1 downTo 0) {
                        val existing = registry.optJSONObject(j)
                        if (existing?.optString("encodedName") == encodedName) {
                            registry.remove(j)
                        }
                    }
                    val entry = JSONObject().apply {
                        put("encodedName", encodedName)
                        put("originalPath", path)
                        put("deletedAt", System.currentTimeMillis())
                        put("originalName", sourceFile.name)
                        put("isDirectory", sourceFile.isDirectory)
                    }
                    registry.put(entry)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        registryFile.writeText(registry.toString())
        try {
            android.media.MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null)
        } catch (e: Exception) {}
    }

    suspend fun restoreFromTrash(encodedNames: List<String>) = withContext(Dispatchers.IO) {
        if (!trashDir.exists()) return@withContext
        val registryFile = File(trashDir, "trash_registry.json")
        if (!registryFile.exists()) return@withContext
        
        val registry = JSONArray(registryFile.readText())
        val newRegistry = JSONArray()
        
        for (i in 0 until registry.length()) {
            val entry = registry.getJSONObject(i)
            val encName = entry.getString("encodedName")
            if (encodedNames.contains(encName)) {
                val originalPath = entry.getString("originalPath")
                val trashFile = File(trashDir, encName)
                if (trashFile.exists()) {
                    val destFile = File(originalPath)
                    destFile.parentFile?.mkdirs()
                    if (!trashFile.renameTo(destFile)) {
                        trashFile.copyRecursively(destFile, overwrite = true)
                        trashFile.deleteRecursively()
                    }
                }
            } else {
                newRegistry.put(entry)
            }
        }
        registryFile.writeText(newRegistry.toString())
    }

    suspend fun permanentlyDeleteTrash(encodedNames: List<String>) = withContext(Dispatchers.IO) {
        if (!trashDir.exists()) return@withContext
        val registryFile = File(trashDir, "trash_registry.json")
        if (!registryFile.exists()) return@withContext
        
        val registry = JSONArray(registryFile.readText())
        val newRegistry = JSONArray()
        
        for (i in 0 until registry.length()) {
            val entry = registry.getJSONObject(i)
            val encName = entry.getString("encodedName")
            if (encodedNames.contains(encName)) {
                val trashFile = File(trashDir, encName)
                if (trashFile.exists()) {
                    trashFile.deleteRecursively()
                }
            } else {
                newRegistry.put(entry)
            }
        }
        registryFile.writeText(newRegistry.toString())
    }

    suspend fun getTrashFiles(expiryTimeMs: Long = 7L * 24 * 60 * 60 * 1000L): List<FileItem> = withContext(Dispatchers.IO) {
        val trashFiles = mutableListOf<FileItem>()
        if (!trashDir.exists()) return@withContext emptyList()
        
        val registryFile = File(trashDir, "trash_registry.json")
        if (!registryFile.exists()) return@withContext emptyList()
        
        val registry = JSONArray(registryFile.readText())
        val dateFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
        val currentTime = System.currentTimeMillis()
        
        val newRegistry = JSONArray()
        val seenEncodedNames = mutableSetOf<String>()
        val usedIds = mutableSetOf<Int>()
        
        for (i in 0 until registry.length()) {
            val entry = registry.getJSONObject(i)
            val encName = entry.getString("encodedName")
            if (!seenEncodedNames.add(encName)) {
                continue
            }

            val deletedAt = entry.getLong("deletedAt")
            val originalName = entry.getString("originalName")
            val isDirectory = entry.getBoolean("isDirectory")
            val originalPath = entry.getString("originalPath")
            
            val trashFile = File(trashDir, encName)
            if (trashFile.exists()) {
                if (currentTime - deletedAt > expiryTimeMs) {
                    trashFile.deleteRecursively()
                } else {
                    newRegistry.put(entry)
                    val daysLeft = ((expiryTimeMs - (currentTime - deletedAt)) / (1000 * 60 * 60 * 24)).toInt()
                    val ext = if (isDirectory) "" else originalName.substringAfterLast(".", "")
                    val type = if (isDirectory) {
                        "folder"
                    } else {
                        when {
                            ext in listOf("jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "heif", "svg") -> "image"
                            ext in listOf("mp4", "mkv", "avi", "mov", "webm") -> "video"
                            ext in listOf("mp3", "wav", "ogg", "flac", "m4a") -> "audio"
                            com.ripple.filemanager.archive.ArchiveUtils.isArchiveExtension(ext) -> "archive"
                            ext in listOf("pdf", "doc", "docx", "txt", "json", "xls", "xlsx", "ppt", "pptx") -> "doc"
                            ext == "apk" -> "apk"
                            else -> "file"
                        }
                    }
                    
                    val sizeStr = if (isDirectory) "" else formatSize(trashFile.length())
                    val changedStr = dateFormat.format(Date(deletedAt))
                    
                    var uniqueId = encName.hashCode()
                    while (usedIds.contains(uniqueId)) {
                        uniqueId++
                    }
                    usedIds.add(uniqueId)
                    
                    trashFiles.add(
                        FileItem(
                            id = uniqueId,
                            path = trashFile.absolutePath,
                            name = originalName,
                            type = type,
                            kind = type,
                            size = sizeStr,
                            changed = changedStr,
                            owner = "me",
                            isPinned = false,
                            isEmptyFolder = isDirectory && trashFile.list()?.isEmpty() == true,
                            sizeBytes = trashFile.length(),
                            lastModified = deletedAt,
                            originalPath = originalPath,
                            encodedTrashName = encName
                        )
                    )
                }
            }
        }
        
        if (newRegistry.length() != registry.length()) {
            registryFile.writeText(newRegistry.toString())
        }
        
        return@withContext trashFiles
    }

    suspend fun getCategoryFiles(categoryKey: String, cleanerData: CleanerData?): List<FileItem> = withContext(Dispatchers.IO) {
        val cached = when (categoryKey.lowercase(Locale.getDefault())) {
            "image", "images" -> cleanerData?.images?.files
            "video", "videos" -> cleanerData?.videos?.files
            "audio", "music" -> cleanerData?.audio?.files
            "doc", "docs", "documents" -> cleanerData?.documents?.files
            "apk", "app", "apps" -> cleanerData?.apps?.files
            "archive", "archives" -> cleanerData?.archives?.files
            "download", "downloads" -> cleanerData?.downloads?.files
            "large", "largefiles", "large files", "other files", "other" -> cleanerData?.large?.files
            "duplicates", "duplicate" -> cleanerData?.duplicates?.files
            "empty folders", "empty_folders" -> cleanerData?.emptyFolders?.files
            else -> null
        }
        if (cached != null) {
            val existing = cached.filter { java.io.File(it.path).exists() && !com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, it.path) }
            return@withContext existing
        }

        if (categoryKey.equals("download", ignoreCase = true) || categoryKey.equals("downloads", ignoreCase = true)) {
            val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val downloadFilesList = downloadDir.listFiles()?.filter { !it.name.startsWith(".") && !com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, it.absolutePath) } ?: emptyList()
            val pinned = getPinnedFiles()
            val locked = getLockedFiles()
            var idCounter = 300000
            val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
            return@withContext downloadFilesList.map { f ->
                val size = if (f.isFile) f.length() else 0L
                val modified = f.lastModified()
                val isDir = f.isDirectory
                val ext = f.extension.lowercase(Locale.getDefault())
                val typeStr = when {
                    ext in setOf("jpg", "jpeg", "png", "gif", "bmp", "webp", "heic") -> "image"
                    ext in setOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "3gp", "ts", "m2ts", "ogv", "vob", "mpg", "mpeg") -> "video"
                    ext in setOf("mp3", "wav", "flac", "ogg", "m4a", "aac", "opus", "ape", "wma", "mpc", "wv", "tta", "dsf", "dff", "dts", "ac3", "mka") -> "audio"
                    com.ripple.filemanager.archive.ArchiveUtils.isArchiveExtension(ext) -> "archive"
                    ext in setOf("pdf", "doc", "docx", "txt", "json", "xls", "xlsx", "ppt", "pptx", "csv") -> "doc"
                    ext in setOf("apk", "xapk", "aab") -> "apk"
                    else -> "file"
                }
                FileItem(
                    id = idCounter++,
                    path = f.absolutePath,
                    name = f.name,
                    type = if (isDir) "folder" else typeStr,
                    kind = if (isDir) "folder" else "file",
                    size = if (isDir) "--" else formatSize(size),
                    changed = dateFormat.format(Date(modified)),
                    owner = "Me",
                    isPinned = pinned.contains(f.absolutePath),
                    isLocked = locked.contains(f.absolutePath),
                    isEmptyFolder = isDir && (f.list()?.isEmpty() == true),
                    sizeBytes = size,
                    lastModified = modified
                )
            }.sortedByDescending { it.lastModified }
        }

        if (cleanerData != null) {
            val nonNullCached: List<FileItem> = cached ?: emptyList()
            return@withContext nonNullCached.filter { file: FileItem -> java.io.File(file.path).exists() && !com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, file.path) }
        }

        val scanned = scanDeviceForCleaner()
        val result = when (categoryKey.lowercase(Locale.getDefault())) {
            "image", "images" -> scanned.images.files
            "video", "videos" -> scanned.videos.files
            "audio", "music" -> scanned.audio.files
            "doc", "docs", "documents" -> scanned.documents.files
            "apk", "app", "apps" -> scanned.apps.files
            "archive", "archives" -> scanned.archives.files
            "download", "downloads" -> scanned.downloads.files
            "large", "largefiles", "large files", "other files", "other" -> scanned.large.files
            "duplicates", "duplicate" -> scanned.duplicates.files
            "empty folders", "empty_folders" -> scanned.emptyFolders.files
            else -> emptyList()
        }
        return@withContext result.filter { file: FileItem -> java.io.File(file.path).exists() && !com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, file.path) }
    }
}

data class CleanerCategoryData(
    val categoryName: String,
    val files: ImmutableList<FileItem>,
    val totalSizeBytes: Long
)

data class CleanerData(
    val documents: CleanerCategoryData,
    val images: CleanerCategoryData,
    val videos: CleanerCategoryData,
    val audio: CleanerCategoryData,
    val apps: CleanerCategoryData,
    val emptyFolders: CleanerCategoryData,
    val duplicates: CleanerCategoryData,
    val otherBytes: Long,
    val totalStorageBytes: Long,
    val freeStorageBytes: Long,
    val archives: CleanerCategoryData = CleanerCategoryData("Archives", kotlinx.collections.immutable.persistentListOf(), 0L),
    val downloadsCount: Int = 0,
    val downloadsSizeBytes: Long = 0L,
    val largeFilesSizeBytes: Long = 0L,
    val downloads: CleanerCategoryData = CleanerCategoryData("Downloads", kotlinx.collections.immutable.persistentListOf(), 0L),
    val large: CleanerCategoryData = CleanerCategoryData("Large", kotlinx.collections.immutable.persistentListOf(), 0L)
)

fun CleanerData.removePaths(deletedPaths: Set<String>): CleanerData {
    if (deletedPaths.isEmpty()) return this
    fun filterCategory(cat: CleanerCategoryData): CleanerCategoryData {
        val remaining = cat.files.filterNot { it.path in deletedPaths }
        return cat.copy(
            files = remaining.toImmutableList(),
            totalSizeBytes = remaining.sumOf { it.sizeBytes }
        )
    }
    val newDocs = filterCategory(documents)
    val newImgs = filterCategory(images)
    val newVids = filterCategory(videos)
    val newAudio = filterCategory(audio)
    val newApps = filterCategory(apps)
    val newEmpty = filterCategory(emptyFolders)
    val newDups = filterCategory(duplicates)
    val newArch = filterCategory(archives)
    val newDown = filterCategory(downloads)
    val newLarge = filterCategory(large)

    val allOldFiles = (documents.files + images.files + videos.files + audio.files + apps.files + archives.files + downloads.files + large.files + duplicates.files).distinctBy { it.path }
    val freedBytes = allOldFiles.filter { it.path in deletedPaths }.sumOf { it.sizeBytes }
    val newFree = (freeStorageBytes + freedBytes).coerceAtMost(totalStorageBytes)
    val newOther = (otherBytes - freedBytes).coerceAtLeast(0L)

    return copy(
        documents = newDocs,
        images = newImgs,
        videos = newVids,
        audio = newAudio,
        apps = newApps,
        emptyFolders = newEmpty,
        duplicates = newDups,
        archives = newArch,
        downloads = newDown,
        large = newLarge,
        downloadsCount = newDown.files.size,
        downloadsSizeBytes = newDown.totalSizeBytes,
        largeFilesSizeBytes = newLarge.totalSizeBytes,
        freeStorageBytes = newFree,
        otherBytes = newOther
    )
}


