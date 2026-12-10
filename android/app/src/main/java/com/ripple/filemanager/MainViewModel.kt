package com.ripple.filemanager

import android.app.Application
import android.content.Intent
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import android.os.Environment
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.collections.immutable.ImmutableMap
import com.ripple.filemanager.data.smb.SmbConnection
import com.ripple.filemanager.data.share.IncomingSharePrompt
import com.ripple.filemanager.data.share.SharedIncomingFile
import android.media.MediaScannerConnection
import com.ripple.filemanager.data.core.ConflictResolution
import java.io.File
import kotlinx.collections.immutable.toPersistentList

enum class ThemeMode { SYSTEM, LIGHT, DARK, PURE_WHITE, PURE_BLACK }

enum class DarkSurfaceStyle { STANDARD, AMOLED }

enum class ConnectionStatus { Idle, Connecting, Connected, Error }

@androidx.compose.runtime.Immutable
data class SmbState(
    val savedConnections: ImmutableList<SmbConnection> = persistentListOf(),
    val activeConnectionId: String? = null,
    val currentPath: String = "",
    val connectionStatus: ConnectionStatus = ConnectionStatus.Idle,
    val error: SmbError? = null
)

@androidx.compose.runtime.Immutable
data class FtpState(
    val savedConnections: ImmutableList<com.ripple.filemanager.data.ftp.FtpConnection> = persistentListOf(),
    val activeConnectionId: String? = null,
    val currentPath: String = "",
    val connectionStatus: ConnectionStatus = ConnectionStatus.Idle,
    val error: FtpError? = null
)


@androidx.compose.runtime.Immutable
data class WebDavState(
    val savedConnections: kotlinx.collections.immutable.ImmutableList<com.ripple.filemanager.data.webdav.WebDavConnection> = kotlinx.collections.immutable.persistentListOf(),
    val activeConnectionId: String? = null,
    val currentPath: String = "",
    val connectionStatus: ConnectionStatus = ConnectionStatus.Idle,
    val error: WebDavError? = null
)

@androidx.compose.runtime.Immutable
data class SftpState(
    val savedConnections: ImmutableList<com.ripple.filemanager.data.sftp.SftpConnection> = persistentListOf(),
    val activeConnectionId: String? = null,
    val currentPath: String = "",
    val connectionStatus: ConnectionStatus = ConnectionStatus.Idle,
    val error: SftpError? = null
)

// --- Dual-pane support ---
// PaneState holds just the navigation-related slice of what AppState
// already tracks at the top level (location, files, folder stack, cache,
// selection). The LEFT pane keeps using the existing top-level AppState
// fields unchanged, so nothing about the current single-pane screen
// changes. This PaneState is only used for the RIGHT pane, which only
// exists once dual-pane mode is turned on.
enum class PaneSide { LEFT, RIGHT }

/** OFF = single-pane (today's normal screen). SIDE_BY_SIDE = two panes left
 * and right with a vertical divider. STACKED = two panes top and bottom
 * with a horizontal divider. The toggle button cycles through all three
 * in this order. */
enum class DualPaneMode { OFF, SIDE_BY_SIDE, STACKED }

@androidx.compose.runtime.Immutable
data class PaneState(
    val location: String = "home",
    val currentFolderName: String? = null,
    val folderStack: List<Pair<String, String>> = emptyList(),
    val files: ImmutableList<FileItem> = persistentListOf(),
    val folderCache: kotlinx.collections.immutable.PersistentMap<String, ImmutableList<FileItem>> = kotlinx.collections.immutable.persistentMapOf(),
    val isLoading: Boolean = false,
    val selectedFiles: ImmutableSet<Int> = persistentSetOf(),
    val errorMessage: String? = null
)


enum class NavTab { HOME, RECENT, PINNED, CLOUD }

@androidx.compose.runtime.Immutable
data class NavBarState(val selected: NavTab = NavTab.HOME)

enum class HapticEvent {
    FileOpen,
    CopyPaste,
    Delete,
    Cleaner,
    SettingsToggle,
    Fab,
    General,
}

@androidx.compose.runtime.Immutable
data class HapticsSettings(
    val masterEnabled: Boolean = true,
    val fileOpen: Boolean = true,
    val copyPaste: Boolean = true,
    val delete: Boolean = true,
    val cleaner: Boolean = true,
    val settings: Boolean = false,
    val fab: Boolean = true,
) {
    fun isEnabled(event: HapticEvent): Boolean {
        if (!masterEnabled) return false
        return when (event) {
            HapticEvent.FileOpen -> fileOpen
            HapticEvent.CopyPaste -> copyPaste
            HapticEvent.Delete -> delete
            HapticEvent.Cleaner -> cleaner
            HapticEvent.SettingsToggle -> settings
            HapticEvent.Fab -> fab
            HapticEvent.General -> true
        }
    }
}

data class ReceivedFilesPrompt(
    val peerAlias: String,
    val files: List<FileItem>
)

@androidx.compose.runtime.Immutable
data class MegaAccount(
    val email: String,
    val session: String
)

@androidx.compose.runtime.Immutable
data class StorageNavState(
    val lastLocation: String,
    val sortMode: SortMode = SortMode.ALPHABETICAL,
    val filter: String = "all",
    val folderStack: List<Pair<String, String>> = emptyList(),
    val folderName: String? = null
)

fun isCloudPath(path: String): Boolean {
    return path.startsWith("drive_id:") ||
           path.startsWith("mega_id:") ||
           path.startsWith("smb_") ||
           path.startsWith("ftp_") ||
           path.startsWith("sftp_") ||
           path.startsWith("webdav_") ||
           path.startsWith("nextcloud_") ||
           path.startsWith("dropbox_id:")
}

fun getStorageIdForLocation(
    location: String,
    sdCardPath: String? = null,
    activeDriveEmail: String? = null,
    activeMegaEmail: String? = null,
    otgStorages: List<com.ripple.filemanager.data.StorageUtils.ExternalStorageVolume> = emptyList()
): String {
    val otgMatch = com.ripple.filemanager.data.StorageUtils.findMatchingOtgVolume(location, otgStorages)
    if (otgMatch != null) return otgMatch.id
    return when {
        location == "home" || location == "send" || location == "cleaner" || location == "trash" || location == "settings" || location == "about" -> "internal"
        com.ripple.filemanager.data.StorageUtils.isSdCardLocation(location, sdCardPath) -> "sd"
        location.startsWith("drive:") -> {
            val email = location.removePrefix("drive:").substringBefore("/").ifBlank { activeDriveEmail }
            if (!email.isNullOrBlank()) "drive_$email" else "drive"
        }
        location == "drive" || location.startsWith("drive_id:") -> {
            if (!activeDriveEmail.isNullOrBlank()) "drive_$activeDriveEmail" else "drive"
        }
        location.startsWith("mega:") -> {
            val email = location.removePrefix("mega:").substringBefore("/").ifBlank { activeMegaEmail }
            if (!email.isNullOrBlank()) "mega_$email" else "mega"
        }
        location == "mega" || location.startsWith("mega_id:") -> {
            if (!activeMegaEmail.isNullOrBlank()) "mega_$activeMegaEmail" else "mega"
        }
        location.startsWith("dropbox") -> "dropbox"
        location.startsWith("smb_") -> location.substringBefore(":")
        location.startsWith("ftp_") -> location.substringBefore(":")
        location.startsWith("sftp_") -> location.substringBefore(":")
        location.startsWith("webdav_") || location.startsWith("nextcloud_") -> location.substringBefore(":")
        location.startsWith("/") -> "internal"
        else -> "internal"
    }
}

@androidx.compose.runtime.Immutable
data class PendingHideConflict(
    val file: FileItem,
    val targetName: String,
    val targetPath: String,
    val suggestedName: String,
    val remainingFiles: List<FileItem>,
    val isUnhide: Boolean,
    val successCount: Int
)

@androidx.compose.runtime.Immutable
data class AppState(
    val navBarState: NavBarState = NavBarState(),
    val hasStoragePermission: Boolean = true,
    val hasShizuku: Boolean = false,
    val smbState: SmbState = SmbState(),
    val ftpState: FtpState = FtpState(),
    val sftpState: SftpState = SftpState(),
    val webDavState: WebDavState = WebDavState(),
    val location: String = "home",
    val currentFolderName: String? = null,
    val driveFolderStack: List<Pair<String, String>> = emptyList(),
    val filter: String = "all",
    val query: String = "",
    val isListMode: Boolean = false,
    val isSelectionMode: Boolean = false,
    val selectedFiles: ImmutableSet<Int> = persistentSetOf(),
    val sortMode: SortMode = SortMode.ALPHABETICAL,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val darkSurfaceStyle: DarkSurfaceStyle = DarkSurfaceStyle.STANDARD,
    val themeHue: Float = 14f,
    val themeLightnessOffset: Float = 0f,
    val showThemeSheet: Boolean = false,
    val showSettingsScreen: Boolean = false,
    val showThemingStudio: Boolean = false,
    val showVaultScreen: Boolean = false,
    val isVaultAlwaysShown: Boolean = true,
    val isVaultTemporarilyUnhidden: Boolean = false,
    val useDynamicSystemTheme: Boolean = true,
    val showHiddenFiles: Boolean = false,
    val showRecentFiles: Boolean = true,
    val hasSeenHideWarning: Boolean = false,
    val hasSeenOnboarding: Boolean = false,
    val pendingHideConflict: PendingHideConflict? = null,
    val isGoogleDriveAuthenticated: Boolean = false,
    val googleDriveAccountEmail: String? = null,
    val googleDriveAccounts: ImmutableList<String> = persistentListOf(),
    val isMegaAuthenticated: Boolean = false,
    val megaAccountEmail: String? = null,
    val megaAccounts: ImmutableList<MegaAccount> = persistentListOf(),
    val megaLoginError: String? = null,
    val showMegaPopup: Boolean = false,
    val isDropboxAuthenticated: Boolean = false,
    val dropboxAccountEmail: String? = null,
    val files: ImmutableList<FileItem> = persistentListOf(),
    val recentFiles: ImmutableList<FileItem> = persistentListOf(),
    val lastBrowseLocation: String = android.os.Environment.getExternalStorageDirectory().absolutePath,
    val folderCache: kotlinx.collections.immutable.PersistentMap<String, ImmutableList<FileItem>> = kotlinx.collections.immutable.persistentMapOf(),
    val isLoading: Boolean = false,
    val viewingFile: FileItem? = null,
    val downloadedCloudFileToOpen: FileItem? = null,
    val archiveFileToOpen: FileItem? = null,
    val storageFreeGb: Float = 0f,
    val storageTotalGb: Float = 0f,
    val sdCardStorageFreeGb: Float = 0f,
    val sdCardStorageTotalGb: Float = 0f,
    val sdCardPath: String? = null,
    val otgStorages: ImmutableList<com.ripple.filemanager.data.StorageUtils.ExternalStorageVolume> = persistentListOf(),
    val storageStates: kotlinx.collections.immutable.PersistentMap<String, StorageNavState> = kotlinx.collections.immutable.persistentMapOf(),
    val driveStorageFreeBytes: Long = 0L,
    val driveStorageTotalBytes: Long = 0L,
    val clipboardPaths: ImmutableList<String> = persistentListOf(),
    val clipboardAction: String? = null,
    val pasteProgress: Float? = null,
    val isPasteComplete: Boolean = false,
    val isPastePaused: Boolean = false,
    val errorMessage: String? = null,
    val recoverableAuthIntent: android.content.Intent? = null,
    val isDownloading: Boolean = false,
    val showBatchRenameDialog: Boolean = false,
    val iconShapeSetting: IconShapeType = IconShapeType.COOKIE,
    val activeIconShape: IconShapeType = IconShapeType.COOKIE,
    val customAppName: String = "Ripple Files",
    val launcherPreset: com.ripple.filemanager.data.LauncherPreset = com.ripple.filemanager.data.LauncherPreset.DEFAULT,
    val currentLanguage: String = "device_default",
    val fontStyle: String = "Outfit",
    val textDecorations: ImmutableSet<String> = persistentSetOf(),
    val mainTextScale: Float = 1.0f,
    val subTextScale: Float = 1.0f,
    val invertText: Boolean = false,
    val gridColumns: Int = 2,
    val gridCardScale: Float = 1.0f,
    val folderContainerStyle: FolderContainerStyle = FolderContainerStyle.TONAL_SURFACE,
    val searchBarStyle: SearchBarStyle = SearchBarStyle.CLASSIC,
    val categoryCardStyle: CategoryCardStyle = CategoryCardStyle.CLASSIC,
    val storageCardStyle: StorageCardStyle = StorageCardStyle.CLASSIC,
    val storageCardMetric: StorageCardMetric = StorageCardMetric.FREE,
    val homeCategoryLayout: ImmutableList<HomeCategoryLayoutItem> = HomeCategoryLayoutDefaults.defaultItems.toImmutableList(),
    val searchAllStorage: Boolean = false,
    val cornerRoundness: Float = 0.5f,
    val cornerCustomEnabled: Boolean = false,
    val cornerTopStart: Float = 0.5f,
    val cornerTopEnd: Float = 0.5f,
    val cornerBottomEnd: Float = 0.5f,
    val cornerBottomStart: Float = 0.5f,
    val autoHideNavBar: Boolean = true,
    val uiScale: Float = 1.0f,
    val animationsEnabled: Boolean = true,
    val folderIconShape: com.ripple.filemanager.ui.expressive.FolderIconShape = com.ripple.filemanager.ui.expressive.FolderIconShape.MATCH_ICON,
    val showCleanerScreen: Boolean = false,
    val authRequestReason: AuthReason? = null,
    val authRequestPath: String? = null,
    val authRequestFileId: Int? = null,
    val authRequestFolderName: String? = null,
    val authErrorMessage: String? = null,
    val securitySettingsErrorMessage: String? = null,
    val showTrashScreen: Boolean = false,
    val trashFiles: ImmutableList<FileItem> = persistentListOf(),
    val trashIsLoading: Boolean = false,
    val cleanerLoading: Boolean = false,
    val cleanerData: CleanerData? = null,
    val currentCleanerCategory: String? = null,
    val cleanerSelectedFiles: ImmutableSet<Int> = persistentSetOf(),
    
    val navTapCounters: kotlinx.collections.immutable.ImmutableMap<String, Int> = kotlinx.collections.immutable.persistentMapOf(),
    
    // Music Player State
    val currentAudioFile: FileItem? = null,
    val isAudioPlaying: Boolean = false,
    val audioPlaybackPosition: Long = 0L,
    val audioDuration: Long = 0L,
    val showFullScreenPlayer: Boolean = false,
    val audioTitle: String = "",
    val audioArtist: String = "",
    val audioArtworkData: ByteArray? = null,
    val miniPlayerAutoCloseSeconds: Int = 0,

    val isRecycleBinEnabled: Boolean = true,
    val recycleBinRetentionValue: Int = 7,
    val recycleBinRetentionUnit: String = "Days",
    
    // File Organiser
    val orgDestDocs: String = "",
    val orgDestImages: String = "",
    val orgDestArchives: String = "",
    val orgDestApks: String = "",
    val orgDestMusic: String = "",
    val orgDestVideos: String = "",
    val organiseProgress: Float? = null,
    val organisePendingFiles: List<FileItem> = emptyList(),
    val showAiSearchSheet: Boolean = false,
    val aiSearchBadges: ImmutableList<String> = persistentListOf(),

    val extractProgress: Float? = null,
    val isExtractPaused: Boolean = false,
    val extractResultPath: String? = null,
    
    // Viewers
    val viewerTextPdf: String = "In-app",
    val viewerMusic: String = "In-app",
    val viewerImage: String = "In-app",
    val viewerVideo: String = "In-app",
    val pasteLoadingCount: Int? = null,
    val unlockedFileToOpen: FileItem? = null,
    val haptics: HapticsSettings = HapticsSettings(),

    // Dual-pane support: the LEFT pane is represented by the existing
    // fields above (location, files, driveFolderStack, folderCache,
    // isLoading, selectedFiles) — unchanged. The RIGHT pane only exists
    // once dualPaneMode is not OFF, and lives entirely in secondPaneState.
    val dualPaneMode: DualPaneMode = DualPaneMode.OFF,
    val activePaneSide: PaneSide = PaneSide.LEFT,
    val secondPaneState: PaneState = PaneState(),

    // Nearby Share (LocalSend Protocol v2)
    val nearbyPeers: kotlinx.collections.immutable.ImmutableList<com.ripple.filemanager.localsend.NearbyPeer> = kotlinx.collections.immutable.persistentListOf(),
    val isNearbyReceiving: Boolean = false,
    val activeNearbyTransfer: com.ripple.filemanager.localsend.TransferSession? = null,
    val incomingNearbyRequest: com.ripple.filemanager.localsend.IncomingTransferRequest? = null,
    val stagedNearbyFiles: kotlinx.collections.immutable.ImmutableList<FileItem> = kotlinx.collections.immutable.persistentListOf(),
    val nearbyDeviceName: String = "",
    val nearbyReceivePath: String = "",
    val nearbyAskBeforeReceiving: Boolean = true,
    val receivedFilesPrompt: ReceivedFilesPrompt? = null,
    val incomingSharePrompt: com.ripple.filemanager.data.share.IncomingSharePrompt? = null
) {
    val isVaultVisible: Boolean get() = isVaultAlwaysShown || isVaultTemporarilyUnhidden
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    // Playback position ticks twice a second while music plays. It lives in its own
    // flow so it only redraws the music player, not the whole app.
    private val _audioPosition = MutableStateFlow(0L)
    val audioPosition: StateFlow<Long> = _audioPosition.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>()
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    fun showToast(message: String) {
        viewModelScope.launch {
            _snackbarMessage.emit(message)
        }
    }

    private val repository = FileRepository(application)
    private var rawFiles: List<FileItem> = emptyList()
    private var loadJob: kotlinx.coroutines.Job? = null
    private var searchJob: kotlinx.coroutines.Job? = null

    private val prefs = application.getSharedPreferences("sift_prefs", android.content.Context.MODE_PRIVATE)

    fun getMegaClient(email: String? = null): nz.mega.sdk.MegaClient {
        val targetEmail = email 
            ?: _state.value.megaAccountEmail 
            ?: _state.value.megaAccounts.firstOrNull()?.email 
            ?: "default"
        return nz.mega.sdk.MegaClient.getInstance(getApplication(), targetEmail)
    }
    private val megaClient get() = getMegaClient()

    private fun loadSavedMegaAccounts(): List<MegaAccount> {
        val json = prefs.getString("mega_accounts", null)
        if (!json.isNullOrBlank()) {
            try {
                val type = object : com.google.gson.reflect.TypeToken<List<MegaAccount>>() {}.type
                val list: List<MegaAccount>? = com.google.gson.Gson().fromJson(json, type)
                if (!list.isNullOrEmpty()) return list
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        val legacySession = prefs.getString("mega_session", null)
        val legacyEmail = prefs.getString("mega_email", null)
        if (legacySession != null && legacyEmail != null) {
            val list = listOf(MegaAccount(legacyEmail, legacySession))
            saveMegaAccounts(list)
            return list
        }
        return emptyList()
    }

    private fun saveMegaAccounts(accounts: List<MegaAccount>) {
        val json = com.google.gson.Gson().toJson(accounts)
        prefs.edit().putString("mega_accounts", json).apply()
        if (accounts.isEmpty()) {
            prefs.edit().remove("mega_session").remove("mega_email").apply()
        } else {
            prefs.edit().putString("mega_session", accounts[0].session).putString("mega_email", accounts[0].email).apply()
        }
    }

    private val smbStore by lazy { com.ripple.filemanager.data.smb.SmbStore(application) }
    private val smbProvider = com.ripple.filemanager.data.smb.SmbStorageProvider()
    var activeSmbFileSource: com.ripple.filemanager.data.smb.SmbFileSource? = null
        private set

    private val ftpStore by lazy { com.ripple.filemanager.data.ftp.FtpStore(application) }
    private val ftpProvider = com.ripple.filemanager.data.ftp.FtpStorageProvider()

    private val sftpStore by lazy { com.ripple.filemanager.data.sftp.SftpStore(application) }
    private val sftpProvider = com.ripple.filemanager.data.sftp.SftpStorageProvider()

    private val webDavStore by lazy { com.ripple.filemanager.data.webdav.WebDavStore(application) }
    private val webDavProvider = com.ripple.filemanager.data.webdav.WebDavStorageProvider()

    init {
        val savedTheme = if (prefs.contains("theme_mode")) prefs.getString("theme_mode", "SYSTEM") else (prefs.getString("themeMode", "SYSTEM") ?: "SYSTEM")
        val savedLanguage = prefs.getString("app_language", "device_default") ?: "device_default"
        val savedDarkSurfaceStyle = prefs.getString("dark_surface_style", "STANDARD") ?: "STANDARD"
        val rawHue = if (prefs.contains("theme_hue")) prefs.getFloat("theme_hue", 14f) else prefs.getFloat("themeHue", 14f)
        val savedHue = if (rawHue == 262f && !prefs.contains("theme_hue_explicit")) 14f else rawHue
        val savedThemeLightness = prefs.getFloat("theme_lightness", 0f)
        val savedDynamic = when {
            prefs.contains("theme_dynamic_explicit") -> prefs.getBoolean("theme_dynamic", true)
            prefs.contains("theme_hue_explicit") -> false
            else -> true
        }
        val savedIconShape = prefs.getString("icon_shape", "COOKIE") ?: "COOKIE"
        val shapeSetting = IconShapeType.fromString(savedIconShape)
        val resolvedActiveShape = if (shapeSetting == IconShapeType.AUTO) {
            com.ripple.filemanager.ui.expressive.AutoIconShapeSession.refresh(getApplication())
        } else {
            shapeSetting
        }
        val savedFontStyle = prefs.getString("font_style", "Outfit") ?: "Outfit"
        val savedDecorations = prefs.getStringSet("text_decorations", emptySet()) ?: emptySet()
        val savedMainScale = prefs.getFloat("main_text_scale", 1.0f)
        val savedSubScale = prefs.getFloat("sub_text_scale", 1.0f)
        val savedInvertText = prefs.getBoolean("invert_text", false)
        val savedGridColumns = prefs.getInt("grid_columns", 2)
        val savedGridCardScale = prefs.getFloat("grid_card_scale", 1.0f).coerceIn(0.70f, 1.35f)
        val savedFolderContainerStyle = FolderContainerStyle.fromString(prefs.getString("folder_container_style", null))
        val savedSearchBarStyle = SearchBarStyle.fromString(prefs.getString("search_bar_style", null))
        val savedCategoryCardStyle = CategoryCardStyle.fromString(prefs.getString("category_card_style", null))
        val savedStorageCardStyle = StorageCardStyle.fromString(prefs.getString("storage_card_style", null))
        val savedStorageCardMetric = StorageCardMetric.fromString(prefs.getString("storage_card_metric", null))
        val savedHomeCategoryLayout = HomeCategoryLayoutDefaults.parse(prefs.getString("home_category_layout", null)).toImmutableList()
        val savedCornerRoundness = prefs.getFloat("corner_roundness", 0.5f)
        val savedCornerCustom = prefs.getBoolean("corner_custom_enabled", false)
        val savedCornerTopStart = prefs.getFloat("corner_top_start", savedCornerRoundness)
        val savedCornerTopEnd = prefs.getFloat("corner_top_end", savedCornerRoundness)
        val savedCornerBottomEnd = prefs.getFloat("corner_bottom_end", savedCornerRoundness)
        val savedCornerBottomStart = prefs.getFloat("corner_bottom_start", savedCornerRoundness)
        val savedAutoHideNavBar = prefs.getBoolean("auto_hide_nav_bar", true)
        val savedUiScale = prefs.getFloat("ui_scale", 1.0f).coerceIn(0.8f, 1.3f)
        val savedAnimationsEnabled = prefs.getBoolean("animations_enabled", true)
        val savedFolderIconShape = runCatching {
            com.ripple.filemanager.ui.expressive.FolderIconShape.valueOf(
                prefs.getString("folder_icon_shape", com.ripple.filemanager.ui.expressive.FolderIconShape.MATCH_ICON.name)
                    ?: com.ripple.filemanager.ui.expressive.FolderIconShape.MATCH_ICON.name
            )
        }.getOrDefault(com.ripple.filemanager.ui.expressive.FolderIconShape.MATCH_ICON)
        val savedIsListMode = prefs.getBoolean("is_list_mode", false)
        
        val hapticsMaster = prefs.getBoolean("haptics_master", true)
        val hapticsFileOpen = prefs.getBoolean("haptics_file_open", true)
        val hapticsCopyPaste = prefs.getBoolean("haptics_copy_paste", true)
        val hapticsDelete = prefs.getBoolean("haptics_delete", true)
        val hapticsCleaner = prefs.getBoolean("haptics_cleaner", true)
        val hapticsSettings = prefs.getBoolean("haptics_settings", true)
        val hapticsFab = prefs.getBoolean("haptics_fab", true)
        
        val downloadPath = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).path
        val defaultDocs = "$downloadPath/Docs"
        val defaultImages = "$downloadPath/Images"
        val defaultArchives = "$downloadPath/Archives"
        val defaultApks = "$downloadPath/Apk"
        val defaultMusic = "$downloadPath/Music"
        val defaultVideos = "$downloadPath/Videos"
        
        val savedDocs = prefs.getString("org_dest_docs", defaultDocs) ?: defaultDocs
        val savedImages = prefs.getString("org_dest_images", defaultImages) ?: defaultImages
        val savedArchives = prefs.getString("org_dest_archives", defaultArchives) ?: defaultArchives
        val savedApks = prefs.getString("org_dest_apks", defaultApks) ?: defaultApks
        val savedMusic = prefs.getString("org_dest_music", defaultMusic) ?: defaultMusic
        val savedVideos = prefs.getString("org_dest_videos", defaultVideos) ?: defaultVideos

        val defaultDeviceName = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"
        val savedDeviceName = prefs.getString("device_name", defaultDeviceName) ?: defaultDeviceName
        val defaultReceivePath = "$downloadPath/RippleReceived"
        val savedReceivePath = prefs.getString("nearby_receive_path", defaultReceivePath) ?: defaultReceivePath
        val savedAskBeforeReceiving = prefs.getBoolean("nearby_ask_before_receiving", true)
        val savedMiniPlayerAutoClose = prefs.getInt("mini_player_auto_close_seconds", 0)
        val savedCustomAppName = prefs.getString("custom_app_name", "Ripple Files")?.takeIf { it.isNotBlank() } ?: "Ripple Files"
        val savedLauncherPreset = com.ripple.filemanager.data.LauncherPreset.fromId(prefs.getString("launcher_preset", com.ripple.filemanager.data.LauncherPreset.DEFAULT.id))
        val savedVaultAlwaysShown = prefs.getBoolean("vault_always_shown", true)

        _state.update { it.copy(
            hasShizuku = false, 
            isLoading = true,
            isVaultAlwaysShown = savedVaultAlwaysShown,
            themeMode = try { ThemeMode.valueOf(savedTheme ?: "SYSTEM") } catch(e: Exception) { ThemeMode.SYSTEM },
            darkSurfaceStyle = try { DarkSurfaceStyle.valueOf(savedDarkSurfaceStyle) } catch(e: Exception) { DarkSurfaceStyle.STANDARD },
            currentLanguage = savedLanguage,
            themeHue = savedHue,
            themeLightnessOffset = savedThemeLightness,
            useDynamicSystemTheme = savedDynamic,
            showHiddenFiles = prefs.getBoolean("show_hidden_files", false),
            showRecentFiles = prefs.getBoolean("show_recent_files", true),
            hasSeenHideWarning = prefs.getBoolean("has_seen_hide_warning", false),
            hasSeenOnboarding = prefs.getBoolean("has_seen_onboarding", false),
            iconShapeSetting = shapeSetting,
            activeIconShape = resolvedActiveShape,
            fontStyle = savedFontStyle,
            textDecorations = savedDecorations.toImmutableSet(),
            mainTextScale = savedMainScale,
            subTextScale = savedSubScale,
            invertText = savedInvertText,
            isListMode = savedIsListMode,
            gridColumns = savedGridColumns,
            gridCardScale = savedGridCardScale,
            folderContainerStyle = savedFolderContainerStyle,
            searchBarStyle = savedSearchBarStyle,
            categoryCardStyle = savedCategoryCardStyle,
            storageCardStyle = savedStorageCardStyle,
            storageCardMetric = savedStorageCardMetric,
            homeCategoryLayout = savedHomeCategoryLayout,
            cornerRoundness = savedCornerRoundness,
            cornerCustomEnabled = savedCornerCustom,
            cornerTopStart = savedCornerTopStart,
            cornerTopEnd = savedCornerTopEnd,
            cornerBottomEnd = savedCornerBottomEnd,
            cornerBottomStart = savedCornerBottomStart,
            autoHideNavBar = savedAutoHideNavBar,
            uiScale = savedUiScale,
            animationsEnabled = savedAnimationsEnabled,
            folderIconShape = savedFolderIconShape,
            customAppName = savedCustomAppName,
            launcherPreset = savedLauncherPreset,
            miniPlayerAutoCloseSeconds = savedMiniPlayerAutoClose,
            isRecycleBinEnabled = prefs.getBoolean("recycle_bin_enabled", true),
            recycleBinRetentionValue = prefs.getInt("recycle_bin_retention_value", 7),
            recycleBinRetentionUnit = prefs.getString("recycle_bin_retention_unit", "Days") ?: "Days",
            orgDestDocs = savedDocs,
            orgDestImages = savedImages,
            orgDestArchives = savedArchives,
            orgDestApks = savedApks,
            orgDestMusic = savedMusic,
            orgDestVideos = savedVideos,
            viewerTextPdf = prefs.getString("viewer_text_pdf", "In-app") ?: "In-app",
            viewerMusic = prefs.getString("viewer_music", "In-app") ?: "In-app",
            viewerImage = prefs.getString("viewer_image", "In-app") ?: "In-app",
            viewerVideo = prefs.getString("viewer_video", "In-app") ?: "In-app",
            nearbyDeviceName = savedDeviceName,
            nearbyReceivePath = savedReceivePath,
            nearbyAskBeforeReceiving = savedAskBeforeReceiving,
            haptics = HapticsSettings(
                masterEnabled = hapticsMaster,
                fileOpen = hapticsFileOpen,
                copyPaste = hapticsCopyPaste,
                delete = hapticsDelete,
                cleaner = hapticsCleaner,
                settings = hapticsSettings,
                fab = hapticsFab
            )
        ) }
        
        val savedSmbConnectionId = prefs.getString("active_smb_connection", null)
        val savedConnectionsList = smbStore.getConnections()
        val validSmbConnection = if (savedSmbConnectionId != null && savedConnectionsList.any { it.id == savedSmbConnectionId }) savedSmbConnectionId else null
        if (validSmbConnection != null) {
            activeSmbFileSource = com.ripple.filemanager.data.smb.SmbFileSource(smbProvider, validSmbConnection)
        }
        
        _state.update { it.copy(smbState = it.smbState.copy(
            savedConnections = savedConnectionsList,
            activeConnectionId = validSmbConnection,
            connectionStatus = if (validSmbConnection != null) ConnectionStatus.Connected else ConnectionStatus.Idle
        )) }

        val savedFtpConnectionId = prefs.getString("active_ftp_connection", null)
        val savedFtpList = ftpStore.getConnections()
        val validFtpConnection = if (savedFtpConnectionId != null && savedFtpList.any { it.id == savedFtpConnectionId }) savedFtpConnectionId else null

        _state.update { it.copy(ftpState = it.ftpState.copy(
            savedConnections = savedFtpList,
            activeConnectionId = validFtpConnection,
            connectionStatus = if (validFtpConnection != null) ConnectionStatus.Connected else ConnectionStatus.Idle
        )) }

        
        val savedWebDavConnectionId = prefs.getString("active_webdav_connection", null)
        val savedWebDavList = webDavStore.getConnections()
        val validWebDavConnection = if (savedWebDavConnectionId != null && savedWebDavList.any { it.id == savedWebDavConnectionId }) savedWebDavConnectionId else null

        _state.update { it.copy(webDavState = it.webDavState.copy(
            savedConnections = savedWebDavList,
            activeConnectionId = validWebDavConnection,
            connectionStatus = if (validWebDavConnection != null) ConnectionStatus.Connected else ConnectionStatus.Idle
        )) }

        val savedSftpConnectionId = prefs.getString("active_sftp_connection", null)
        val savedSftpList = sftpStore.getConnections()
        val validSftpConnection = if (savedSftpConnectionId != null && savedSftpList.any { it.id == savedSftpConnectionId }) savedSftpConnectionId else null

        _state.update { it.copy(sftpState = it.sftpState.copy(
            savedConnections = savedSftpList,
            activeConnectionId = validSftpConnection,
            connectionStatus = if (validSftpConnection != null) ConnectionStatus.Connected else ConnectionStatus.Idle
        )) }

        viewModelScope.launch(Dispatchers.IO) {
            val hasShizuku = repository.hasShizuku()
            _state.update { it.copy(hasShizuku = hasShizuku) }
            val gDriveAccounts = repository.getGoogleAccounts()
            val activeEmail = repository.currentGoogleAccountEmail ?: gDriveAccounts.firstOrNull()
            if (gDriveAccounts.isNotEmpty()) {
                _state.update {
                    it.copy(
                        isGoogleDriveAuthenticated = true,
                        googleDriveAccountEmail = activeEmail,
                        googleDriveAccounts = gDriveAccounts.toPersistentList()
                    )
                }
                fetchDriveStorageQuota()
            }
            
            val savedMega = loadSavedMegaAccounts()
            if (savedMega.isNotEmpty()) {
                _state.update {
                    it.copy(
                        isMegaAuthenticated = true,
                        megaAccountEmail = savedMega.firstOrNull()?.email,
                        megaAccounts = savedMega.toPersistentList()
                    )
                }
                for (acc in savedMega) {
                    try {
                        val client = getMegaClient(acc.email)
                        val success = client.fastLogin(acc.session)
                        if (success) {
                            client.fetchNodes()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
            
            updateStorageStats()
        }

        // Observe NearbyShareRepository flows
        viewModelScope.launch {
            com.ripple.filemanager.localsend.NearbyShareRepository.peers.collect { peers ->
                _state.update { it.copy(nearbyPeers = peers.toImmutableList()) }
            }
        }
        viewModelScope.launch {
            com.ripple.filemanager.localsend.NearbyShareRepository.isReceiving.collect { receiving ->
                _state.update { it.copy(isNearbyReceiving = receiving) }
            }
        }
        viewModelScope.launch {
            com.ripple.filemanager.localsend.NearbyShareRepository.activeTransfer.collect { transfer ->
                _state.update { it.copy(activeNearbyTransfer = transfer) }
            }
        }
        viewModelScope.launch {
            com.ripple.filemanager.localsend.NearbyShareRepository.incomingRequest.collect { req ->
                _state.update { it.copy(incomingNearbyRequest = req) }
            }
        }
        viewModelScope.launch {
            com.ripple.filemanager.localsend.NearbyShareRepository.stagedFiles.collect { files ->
                _state.update { it.copy(stagedNearbyFiles = files.toImmutableList()) }
            }
        }
        viewModelScope.launch {
            com.ripple.filemanager.localsend.NearbyShareRepository.events.collect { event ->
                when (event) {
                    is com.ripple.filemanager.localsend.NearbyShareEvent.Success -> showToast(event.message)
                    is com.ripple.filemanager.localsend.NearbyShareEvent.Error -> showToast(event.message)
                    is com.ripple.filemanager.localsend.NearbyShareEvent.FilesReceived -> {
                        val fileItems = event.files.map { fileToFileItem(it) }
                        loadRecentFiles()
                        _state.update {
                            it.copy(
                                receivedFilesPrompt = ReceivedFilesPrompt(
                                    peerAlias = event.peerAlias,
                                    files = fileItems
                                )
                            )
                        }
                    }
                }
            }
        }

        // Migration: Ensure any legacy service instance holding port 53317 is cleanly stopped
        try {
            val prefs = getApplication<Application>().getSharedPreferences("sift_prefs", android.content.Context.MODE_PRIVATE)
            if (!prefs.getBoolean("nearby_migrated_to_port_53318", false)) {
                prefs.edit().putBoolean("nearby_migrated_to_port_53318", true).apply()
                com.ripple.filemanager.localsend.NearbyShareService.stop(getApplication())
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val hasAccess = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            androidx.core.content.ContextCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
        _state.update { it.copy(hasStoragePermission = hasAccess) }

        loadFiles("home")
        loadRecentFiles()
        viewModelScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(1000L)
            scanDeviceForCleaner(showLoading = false)
        }
    }

    fun loadRecentFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val recent = repository.getFiles("recent")
                val filtered = recent.filter {
                    (_state.value.showHiddenFiles || !it.isHidden) &&
                    !com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(getApplication(), it.path)
                }
                _state.update { it.copy(recentFiles = filtered.toImmutableList()) }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun logRecentAction(path: String, action: String) {
        if (com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(getApplication(), path)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.logRecentAction(path, action)
                val recent = repository.getFiles("recent")
                val filtered = recent.filter {
                    (_state.value.showHiddenFiles || !it.isHidden) &&
                    !com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(getApplication(), it.path)
                }
                _state.update { it.copy(recentFiles = filtered.toImmutableList()) }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun clearRecentFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearRecentActions()
            _state.update { it.copy(recentFiles = persistentListOf()) }
        }
    }

    fun removeRecentFile(path: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.removeRecentAction(path)
            _state.update { state ->
                state.copy(recentFiles = state.recentFiles.filter { it.path != path }.toImmutableList())
            }
        }
    }

    private fun updateStorageStats() {
        try {
            val (gbTotal, gbFree) = com.ripple.filemanager.data.StorageUtils.getInternalStorageGb(getApplication())

            val externalVolumes = com.ripple.filemanager.data.StorageUtils.getExternalVolumes(getApplication())
            val sdVolume = externalVolumes.firstOrNull { !it.isOtg }
            val otgVolumes = externalVolumes.filter { it.isOtg }.toImmutableList()

            _state.update { it.copy(
                storageTotalGb = gbTotal,
                storageFreeGb = gbFree,
                sdCardStorageTotalGb = sdVolume?.totalGb ?: 0f,
                sdCardStorageFreeGb = sdVolume?.freeGb ?: 0f,
                sdCardPath = sdVolume?.path,
                otgStorages = otgVolumes
            ) }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun updateStorageAccessState(hasAccess: Boolean) {
        _state.update { it.copy(hasStoragePermission = hasAccess) }
    }

    fun reload() {
        updateStorageStats()
        viewModelScope.launch(Dispatchers.IO) {
            repository.invalidateShizukuCache()
            val hasShizuku = repository.hasShizuku()
            _state.update { it.copy(hasShizuku = hasShizuku) }
            com.ripple.filemanager.vault.VaultManager.purgeVaultSourceFiles(getApplication())
        }
        _state.update { it.copy(folderCache = kotlinx.collections.immutable.persistentMapOf()) }
        loadFiles(_state.value.location)
        loadRecentFiles()
    }

    fun refreshShizukuStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.invalidateShizukuCache()
            val hasShizuku = repository.hasShizuku()
            _state.update { it.copy(hasShizuku = hasShizuku) }
        }
    }

    fun togglePin(path: String) {
        repository.togglePin(path)
        reload()
    }

    suspend fun getFileDetails(path: String): FileDetails {
        return repository.getFileDetails(path)
    }

    // Extracted from loadFiles() so both the left pane (loadFiles) and the
    // right pane (loadFilesForPane) can fetch files the same way, without
    // duplicating this prefix-checking chain. Behavior is unchanged from
    // before — this is a pure reorganization, not new logic.
    private suspend fun fetchFilesForLocation(location: String): List<FileItem> {
        return if (location == "mega" || location.startsWith("mega:") || location.startsWith("mega_id:")) {
            val email = if (location.startsWith("mega:")) location.removePrefix("mega:").substringBefore("/") else _state.value.megaAccountEmail
            val client = getMegaClient(email)
            if (location.startsWith("mega_id:")) {
                client.getChildren(location.removePrefix("mega_id:"))
            } else {
                client.getChildren(null)
            }
        } else if (location == "drive" || location.startsWith("drive:") || location.startsWith("drive_id:")) {
            val email = if (location.startsWith("drive:")) location.removePrefix("drive:").substringBefore("/") else _state.value.googleDriveAccountEmail
            if (email != null) {
                repository.setActiveGoogleAccount(email)
            }
            repository.getFiles(location)
        } else if (location.startsWith("smb_")) {
            val connectionId = location.substringAfter("smb_").substringBefore(":")
            var res = smbProvider.listFiles(location, connectionId)
            if (res.isFailure) {
                val connection = smbStore.getConnections().find { it.id == connectionId } ?: throw Exception("Connection not found")
                val password = smbStore.getPassword(connectionId).orEmpty()
                smbProvider.connect(connection, password).getOrThrow()
                res = smbProvider.listFiles(location, connectionId)
            }
            res.getOrThrow()
        } else if (location.startsWith("ftp_")) {
            val connectionId = location.substringAfter("ftp_").substringBefore(":")
            var res = ftpProvider.listFiles(location, connectionId)
            if (res.isFailure) {
                val connection = ftpStore.getConnections().find { it.id == connectionId } ?: throw Exception("Connection not found")
                val password = ftpStore.getPassword(connectionId) ?: throw Exception("Password not found")
                ftpProvider.connect(connection, password).getOrThrow()
                res = ftpProvider.listFiles(location, connectionId)
            }
            res.getOrThrow()
        } else if (location.startsWith("sftp_")) {
            val connectionId = location.substringAfter("sftp_").substringBefore(":")
            var res = sftpProvider.listFiles(location, connectionId)
            if (res.isFailure) {
                val connection = sftpStore.getConnections().find { it.id == connectionId } ?: throw Exception("Connection not found")
                val password = sftpStore.getPassword(connectionId) ?: throw Exception("Password not found")
                sftpProvider.connect(connection, password).getOrThrow()
                res = sftpProvider.listFiles(location, connectionId)
            }
            res.getOrThrow()
        } else if (location.startsWith("webdav_") || location.startsWith("nextcloud_")) {
            val prefix = if (location.startsWith("nextcloud_")) "nextcloud_" else "webdav_"
            val connectionId = location.removePrefix(prefix).substringBefore(":")
            var res = webDavProvider.listFiles(location, connectionId)
            if (res.isFailure) {
                val connection = webDavStore.getConnections().find { it.id == connectionId } ?: throw Exception("Connection not found")
                val password = webDavStore.getPassword(connectionId) ?: throw Exception("Password not found")
                webDavProvider.connect(connection, password).getOrThrow()
                res = webDavProvider.listFiles(location, connectionId)
            }
            res.getOrThrow()
        } else if (location.startsWith("category/")) {
            val categoryKey = location.removePrefix("category/")
            repository.getCategoryFiles(categoryKey, _state.value.cleanerData)
        } else {
            repository.getFiles(location)
        }
    }

    private var activeFolderObserver: android.os.FileObserver? = null
    private var watchedLocationPath: String? = null
    private var folderObserverDebounceJob: kotlinx.coroutines.Job? = null

    private fun watchLocalFolder(location: String) {
        val isLocalDir = location.startsWith("/") && java.io.File(location).isDirectory
        if (!isLocalDir) {
            if (watchedLocationPath != null) {
                activeFolderObserver?.stopWatching()
                activeFolderObserver = null
                watchedLocationPath = null
            }
            return
        }
        if (location == watchedLocationPath && activeFolderObserver != null) return

        activeFolderObserver?.stopWatching()
        watchedLocationPath = location
        val mask = android.os.FileObserver.CREATE or
            android.os.FileObserver.DELETE or
            android.os.FileObserver.MOVED_FROM or
            android.os.FileObserver.MOVED_TO or
            android.os.FileObserver.CLOSE_WRITE

        val onFsEvent: () -> Unit = {
            folderObserverDebounceJob?.cancel()
            folderObserverDebounceJob = viewModelScope.launch(Dispatchers.IO) {
                kotlinx.coroutines.delay(500L)
                val st = _state.value
                if (st.location == location && !st.isSelectionMode && st.query.isEmpty()) {
                    loadFiles(location)
                }
            }
        }

        val observer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            object : android.os.FileObserver(java.io.File(location), mask) {
                override fun onEvent(event: Int, path: String?) {
                    onFsEvent()
                }
            }
        } else {
            @Suppress("DEPRECATION")
            object : android.os.FileObserver(location, mask) {
                override fun onEvent(event: Int, path: String?) {
                    onFsEvent()
                }
            }
        }
        try {
            observer.startWatching()
            activeFolderObserver = observer
        } catch (_: Exception) {
            activeFolderObserver = null
            watchedLocationPath = null
        }
    }

    private fun loadFiles(location: String) {
        if (location == "send") {
            watchLocalFolder("")
            _state.update { it.copy(isLoading = false, files = persistentListOf(), location = location) }
            return
        }
        watchLocalFolder(location)
        loadJob?.cancel()
        loadJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val startMs = android.os.SystemClock.elapsedRealtime()
            com.ripple.filemanager.ui.TabSwitchLatencyTracker.onDataFetchStart(location)
            try {
                val fetched = fetchFilesForLocation(location)
                rawFiles = fetched
                
                val st = _state.value
                val filtered = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    applyFiltersAndSort(fetched, st)
                }
                val durationMs = android.os.SystemClock.elapsedRealtime() - startMs
                com.ripple.filemanager.ui.TabSwitchLatencyTracker.onDataFetchEnd(location, fetched.size, durationMs)
                
                _state.update { 
                    val newFiles = filtered.toImmutableList()
                    val rootPath = Environment.getExternalStorageDirectory().absolutePath
                    val newCache = if (it.query.isEmpty()) {
                        var c = it.folderCache.put(location, newFiles)
                        if (location == "home") {
                            c = c.put(rootPath, newFiles)
                        }
                        c
                    } else it.folderCache
                    it.copy(isLoading = false, files = newFiles, folderCache = newCache)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException) {
                e.printStackTrace()
                rawFiles = emptyList()
                _state.update { it.copy(files = persistentListOf(), isLoading = false, recoverableAuthIntent = e.intent, errorMessage = "Authentication required. Please grant permission.") }
            } catch (e: Exception) {
                e.printStackTrace()
                rawFiles = emptyList()
                _state.update { it.copy(files = persistentListOf(), isLoading = false, errorMessage = e.message ?: e.toString()) }
            }
        }
    }

    // --- Dual-pane: right pane equivalents of loadFiles/setLocation/navigateBackInDrive ---
    // These mirror the left-pane functions above but read/write secondPaneState
    // instead of the top-level AppState fields, and use a separate job so
    // loading in one pane never cancels loading in the other.
    private var secondPaneLoadJob: kotlinx.coroutines.Job? = null

    fun cycleDualPaneMode() {
        val current = _state.value.dualPaneMode
        val next = when (current) {
            DualPaneMode.OFF -> DualPaneMode.SIDE_BY_SIDE
            DualPaneMode.SIDE_BY_SIDE -> DualPaneMode.STACKED
            DualPaneMode.STACKED -> DualPaneMode.OFF
        }
        _state.update { it.copy(dualPaneMode = next) }
        if (next != DualPaneMode.OFF && _state.value.secondPaneState.files.isEmpty()) {
            loadFilesForPane("home")
        }
    }

    fun setActivePane(side: PaneSide) {
        _state.update { it.copy(activePaneSide = side) }
    }

    private fun loadFilesForPane(location: String) {
        secondPaneLoadJob?.cancel()
        _state.update { it.copy(secondPaneState = it.secondPaneState.copy(isLoading = true, location = location, errorMessage = null)) }
        secondPaneLoadJob = viewModelScope.launch {
            try {
                val fetched = fetchFilesForLocation(location)
                _state.update {
                    val newFiles = fetched.toImmutableList()
                    val newCache = it.secondPaneState.folderCache.put(location, newFiles)
                    it.copy(secondPaneState = it.secondPaneState.copy(isLoading = false, files = newFiles, folderCache = newCache))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                _state.update { it.copy(secondPaneState = it.secondPaneState.copy(files = persistentListOf(), isLoading = false, errorMessage = e.message ?: e.toString())) }
            }
        }
    }

    fun setLocationForPane(location: String, folderName: String? = null) {
        val current = _state.value.secondPaneState
        val enteringCloudSubfolder = location.startsWith("drive_id:") || location.startsWith("mega_id:") || location.startsWith("smb_") || location.startsWith("ftp_") || location.startsWith("sftp_") || location.startsWith("webdav_") || location.startsWith("nextcloud_")
        val wasInCloud = current.location == "drive" || current.location == "mega" || current.location.startsWith("drive_id:") || current.location.startsWith("mega_id:") || current.location.startsWith("smb_") || current.location.startsWith("ftp_") || current.location.startsWith("sftp_") || current.location.startsWith("webdav_") || current.location.startsWith("nextcloud_")

        val newStack = when {
            enteringCloudSubfolder && wasInCloud ->
                current.folderStack + (current.location to (current.currentFolderName ?: "Cloud"))
            location == "drive" || location == "mega" || (location.startsWith("smb_") && location.endsWith(":/")) || (location.startsWith("ftp_") && location.endsWith(":/")) || (location.startsWith("sftp_") && location.endsWith(":/")) || (location.startsWith("webdav_") && location.endsWith(":/")) || (location.startsWith("nextcloud_") && location.endsWith(":/")) -> emptyList()
            else -> current.folderStack
        }

        val cachedFiles = (current.folderCache[location] ?: persistentListOf())
            .filter { !com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(getApplication(), it.path) }
            .toImmutableList()
        _state.update { it.copy(secondPaneState = current.copy(location = location, currentFolderName = folderName, folderStack = newStack, isLoading = true, files = cachedFiles)) }
        loadFilesForPane(location)
    }

    fun navigateBackInPane(side: PaneSide) {
        if (side == PaneSide.LEFT) {
            navigateBackInDrive()
            return
        }
        val current = _state.value.secondPaneState
        if (current.folderStack.isNotEmpty()) {
            val (prevLocation, prevName) = current.folderStack.last()
            val cachedFiles = (current.folderCache[prevLocation] ?: persistentListOf())
                .filter { !com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(getApplication(), it.path) }
                .toImmutableList()
            _state.update { it.copy(secondPaneState = current.copy(location = prevLocation, currentFolderName = prevName, folderStack = current.folderStack.dropLast(1), isLoading = true, files = cachedFiles)) }
            loadFilesForPane(prevLocation)
        } else {
            setLocationForPane("home")
        }
    }

    // --- Dual-pane: cross-storage file transfer engine ---
    // This is where the FileSource interface (built in step 1) earns its
    // keep: any pane can copy a file to any other pane, regardless of what
    // kind of storage each side is, by staging through a local temp file.
    //
    // TransferMode and ConflictResolution live in data/core/TransferTypes.kt
    // (shared with the UI) rather than nested here, so the dual-pane screen
    // can reference them without depending on this whole ViewModel class.

    sealed class TransferOutcome {
        object Success : TransferOutcome()
        data class Failed(val message: String) : TransferOutcome()
        object UnsupportedFolderTransfer : TransferOutcome()
    }

    /** Builds the right FileSource adapter for a given location string, reusing
     * the same provider instances already used elsewhere in this ViewModel. */
    private fun resolveFileSource(location: String): com.ripple.filemanager.data.core.FileSource? {
        return when {
            location == "home" || location.startsWith("/") ->
                com.ripple.filemanager.data.local.LocalFileSource(repository)
            location == "drive" || location.startsWith("drive:") || location.startsWith("drive_id:") ->
                com.ripple.filemanager.data.drive.DriveFileSource(repository)
            location == "mega" || location.startsWith("mega:") || location.startsWith("mega_id:") -> {
                val email = if (location.startsWith("mega:")) location.removePrefix("mega:").substringBefore("/") else _state.value.megaAccountEmail
                nz.mega.sdk.MegaFileSource(getMegaClient(email))
            }
            location.startsWith("smb_") -> {
                val connectionId = location.substringAfter("smb_").substringBefore(":")
                com.ripple.filemanager.data.smb.SmbFileSource(smbProvider, connectionId)
            }
            location.startsWith("ftp_") -> {
                val connectionId = location.substringAfter("ftp_").substringBefore(":")
                com.ripple.filemanager.data.ftp.FtpFileSource(ftpProvider, connectionId)
            }
            location.startsWith("sftp_") -> {
                val connectionId = location.substringAfter("sftp_").substringBefore(":")
                com.ripple.filemanager.data.sftp.SftpFileSource(sftpProvider, connectionId)
            }
            location.startsWith("webdav_") || location.startsWith("nextcloud_") -> {
                val isNextcloud = location.startsWith("nextcloud_")
                val prefix = if (isNextcloud) "nextcloud_" else "webdav_"
                val connectionId = location.removePrefix(prefix).substringBefore(":")
                com.ripple.filemanager.data.webdav.WebDavFileSource(webDavProvider, connectionId, isNextcloud)
            }
            else -> null
        }
    }

    /**
     * Transfers `file` (currently shown in `sourceLocation`) into the folder
     * currently open at `destinationFolderLocation` — i.e. drag a file from
     * one pane and drop it into whatever folder the other pane is showing.
     *
     * Folders can only be transferred when BOTH sides are Local — none of
     * the network/cloud providers have recursive folder copy, only
     * single-file transfers, so cross-storage folder drags are refused
     * cleanly instead of silently doing something broken.
     *
     * conflictResolution is null when the caller already checked there's no
     * naming conflict at the destination. Pass ConflictResolution.Rename to
     * upload under a different name instead of the original.
     */
    fun transferFileBetweenPanes(
        file: FileItem,
        sourceLocation: String,
        destinationFolderLocation: String,
        mode: com.ripple.filemanager.data.core.TransferMode = com.ripple.filemanager.data.core.TransferMode.COPY,
        conflictResolution: com.ripple.filemanager.data.core.ConflictResolution? = null,
        onOutcome: (TransferOutcome) -> Unit
    ) {
        val bothLocal = sourceLocation.let { it == "home" || it.startsWith("/") } &&
            destinationFolderLocation.let { it == "home" || it.startsWith("/") }
        if (file.type == "folder" && !bothLocal) {
            onOutcome(TransferOutcome.UnsupportedFolderTransfer)
            return
        }

        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                try {
                    val sourceFs = resolveFileSource(sourceLocation)
                        ?: return@withContext TransferOutcome.Failed("Unsupported source location")
                    val destFs = resolveFileSource(destinationFolderLocation)
                        ?: return@withContext TransferOutcome.Failed("Unsupported destination location")

                    // Use a uniquely-named subfolder for staging, so the temp
                    // file itself can keep the ORIGINAL filename (adapters
                    // upload using the local file's own .name, so anything
                    // added to that name would leak into the uploaded copy).
                    val transferDir = java.io.File(getApplication<Application>().cacheDir, "transfer_${System.currentTimeMillis()}_${(0..9999).random()}")
                    transferDir.mkdirs()
                    val tempFile = java.io.File(transferDir, file.name)

                    val downloadResult = sourceFs.downloadToLocal(file.path, tempFile)
                    if (downloadResult.isFailure) {
                        transferDir.deleteRecursively()
                        return@withContext TransferOutcome.Failed(downloadResult.exceptionOrNull()?.message ?: "Download failed")
                    }

                    // If renaming to resolve a conflict, upload a copy of the
                    // temp file under the new name instead of the original.
                    val uploadSourceFile = when (conflictResolution) {
                        is com.ripple.filemanager.data.core.ConflictResolution.Rename -> {
                            val renamed = java.io.File(tempFile.parentFile, conflictResolution.newName)
                            tempFile.copyRecursively(renamed, overwrite = true)
                            tempFile.deleteRecursively()
                            renamed
                        }
                        else -> tempFile
                    }

                    // Drive and MEGA have no true "replace this file" operation —
                    // uploading just creates a new item alongside the old one.
                    // For Overwrite there, find the existing item by name and
                    // delete it first so the result actually looks replaced.
                    // Path-based providers (SMB/FTP/SFTP/WebDAV/Local) already
                    // overwrite in place on upload, so this is a no-op for them.
                    if (conflictResolution is com.ripple.filemanager.data.core.ConflictResolution.Overwrite) {
                        val isPathless = destinationFolderLocation == "drive" || destinationFolderLocation.startsWith("drive:") || destinationFolderLocation.startsWith("drive_id:") ||
                            destinationFolderLocation == "mega" || destinationFolderLocation.startsWith("mega:") || destinationFolderLocation.startsWith("mega_id:")
                        if (isPathless) {
                            val existingMatch = destFs.listFiles(destinationFolderLocation)
                                .getOrNull()
                                ?.find { it.name == file.name }
                            if (existingMatch != null) {
                                val deleteResult = destFs.delete(existingMatch.path, existingMatch.type == "folder")
                                if (deleteResult.isFailure) {
                                    transferDir.deleteRecursively()
                                    return@withContext TransferOutcome.Failed(
                                        "Couldn't remove the existing file before overwriting: ${deleteResult.exceptionOrNull()?.message}"
                                    )
                                }
                            }
                        }
                    }

                    val uploadResult = destFs.uploadFromLocal(uploadSourceFile, destinationFolderLocation)
                    transferDir.deleteRecursively()

                    if (uploadResult.isFailure) {
                        return@withContext TransferOutcome.Failed(uploadResult.exceptionOrNull()?.message ?: "Upload failed")
                    }

                    if (mode == com.ripple.filemanager.data.core.TransferMode.MOVE) {
                        sourceFs.delete(file.path, file.type == "folder")
                    }

                    TransferOutcome.Success
                } catch (e: Exception) {
                    TransferOutcome.Failed(e.message ?: e.toString())
                }
            }
            onOutcome(outcome)
            // Refresh both panes so the moved/copied file shows up (or disappears).
            loadFiles(_state.value.location)
            loadFilesForPane(_state.value.secondPaneState.location)
        }
    }

    fun clearRecoverableAuthIntent() {
        _state.update { it.copy(recoverableAuthIntent = null) }
    }

    fun navTabTapped(id: String) {
        val tapCount = _state.value.navTapCounters[id] ?: 0
        val map = _state.value.navTapCounters as kotlinx.collections.immutable.PersistentMap
        _state.update { it.copy(navTapCounters = map.put(id, tapCount + 1)) }
    }
    
    fun selectNavTab(tab: NavTab) {
        _state.update { it.copy(navBarState = NavBarState(selected = tab)) }
        if (tab == NavTab.CLOUD) {
            val st = _state.value
            if (st.smbState.activeConnectionId != null) {
                setLocation("smb_${st.smbState.activeConnectionId}:/")
            } else if (st.ftpState.activeConnectionId != null) {
                setLocation("ftp_${st.ftpState.activeConnectionId}:/")
            } else if (st.sftpState.activeConnectionId != null) {
                setLocation("sftp_${st.sftpState.activeConnectionId}:/")
                        } else if (st.webDavState.activeConnectionId != null) {
                val conn = st.webDavState.savedConnections.find { it.id == st.webDavState.activeConnectionId }
                val prefix = if (conn?.isNextcloud == true) "nextcloud" else "webdav"
                setLocation("${prefix}_${st.webDavState.activeConnectionId}:/")
            } else if (st.isGoogleDriveAuthenticated) {
                setLocation("drive")
            } else if (st.isMegaAuthenticated) {
                setLocation("mega")
            } else if (st.isDropboxAuthenticated) {
                setLocation("dropbox")
            } else {
                setLocation(android.os.Environment.getExternalStorageDirectory().absolutePath)
            }
        } else {
            val targetLocation = when (tab) {
                NavTab.HOME -> "home"
                NavTab.RECENT -> "recent"
                NavTab.PINNED -> "pinned"
                else -> "home"
            }
            setLocation(targetLocation)
        }
    }

    fun setLocation(location: String, folderName: String? = null) {
        val current = _state.value
        val realSd = current.sdCardPath ?: com.ripple.filemanager.data.StorageUtils.getSdCardPath(getApplication())
        val effectiveLocation = if ((location == "sd" || location == "sd/" || location == "sd:") && realSd != null) realSd else location
        val enteringCloudSubfolder = effectiveLocation.startsWith("drive_id:") || effectiveLocation.startsWith("mega_id:") || effectiveLocation.startsWith("dropbox_id:") || effectiveLocation.startsWith("smb_") || effectiveLocation.startsWith("ftp_") || effectiveLocation.startsWith("sftp_") || effectiveLocation.startsWith("webdav_") || effectiveLocation.startsWith("nextcloud_")
        val wasInCloud = current.location == "drive" || current.location.startsWith("drive:") || current.location == "mega" || current.location.startsWith("mega:") || current.location == "dropbox" || current.location.startsWith("drive_id:") || current.location.startsWith("mega_id:") || current.location.startsWith("dropbox_id:") || current.location.startsWith("smb_") || current.location.startsWith("ftp_") || current.location.startsWith("sftp_") || current.location.startsWith("webdav_") || current.location.startsWith("nextcloud_")

        val newStack = when {
            enteringCloudSubfolder && wasInCloud ->
                current.driveFolderStack + (current.location to (current.currentFolderName ?: "Cloud"))
            effectiveLocation == "drive" || effectiveLocation.startsWith("drive:") || effectiveLocation == "mega" || effectiveLocation.startsWith("mega:") || effectiveLocation == "dropbox" || (effectiveLocation.startsWith("smb_") && effectiveLocation.endsWith(":/")) || (effectiveLocation.startsWith("ftp_") && effectiveLocation.endsWith(":/")) || (effectiveLocation.startsWith("sftp_") && effectiveLocation.endsWith(":/")) || (effectiveLocation.startsWith("webdav_") && effectiveLocation.endsWith(":/")) || (effectiveLocation.startsWith("nextcloud_") && effectiveLocation.endsWith(":/")) -> emptyList()
            else -> current.driveFolderStack
        }

        val cachedFiles = (current.folderCache[effectiveLocation] ?: kotlinx.collections.immutable.persistentListOf())
            .filter { !com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(getApplication(), it.path) }
            .toImmutableList()
        val resetFilter = if (effectiveLocation.startsWith("/")) "all" else current.filter
        val newBrowseLoc = if (effectiveLocation.startsWith("/") && effectiveLocation != "home") effectiveLocation else current.lastBrowseLocation

        val stId = getStorageIdForLocation(
            effectiveLocation,
            current.sdCardPath ?: realSd,
            current.googleDriveAccountEmail,
            current.megaAccountEmail,
            current.otgStorages
        )
        val isNavigableStorage = effectiveLocation.startsWith("/") || effectiveLocation.startsWith("drive") || effectiveLocation.startsWith("mega") || effectiveLocation.startsWith("dropbox") || effectiveLocation.startsWith("smb_") || effectiveLocation.startsWith("ftp_") || effectiveLocation.startsWith("sftp_") || effectiveLocation.startsWith("webdav_") || effectiveLocation.startsWith("nextcloud_") || effectiveLocation == "sd"
        val updatedStorageStates = if (isNavigableStorage) {
            val existing = current.storageStates[stId] ?: StorageNavState(
                lastLocation = effectiveLocation,
                sortMode = current.sortMode,
                filter = current.filter,
                folderStack = newStack,
                folderName = folderName
            )
            current.storageStates.put(stId, existing.copy(
                lastLocation = effectiveLocation,
                folderStack = newStack,
                folderName = folderName
            ))
        } else {
            current.storageStates
        }

        com.ripple.filemanager.ui.TabSwitchLatencyTracker.onViewModelSetLocation(
            location = effectiveLocation,
            hasCache = cachedFiles.isNotEmpty(),
            cachedCount = cachedFiles.size
        )

        _state.update { 
            it.copy(
                location = effectiveLocation, 
                currentFolderName = folderName, 
                driveFolderStack = newStack, 
                isLoading = cachedFiles.isEmpty(), 
                files = if (cachedFiles.isNotEmpty()) cachedFiles else it.files,
                lastBrowseLocation = newBrowseLoc,
                filter = resetFilter,
                errorMessage = null,
                storageStates = updatedStorageStates,
                sdCardPath = it.sdCardPath ?: realSd
            ) 
        }
        if (effectiveLocation == "send") {
            if (!_state.value.isNearbyReceiving) {
                com.ripple.filemanager.localsend.NearbyShareRepository.startService(getApplication())
            }
        }
        if (effectiveLocation.startsWith("/")) {
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                repository.logRecentAction(effectiveLocation, "Visited")
            }
        }
        loadFiles(effectiveLocation)
        if (effectiveLocation == "home") {
            loadRecentFiles()
        }
    }

    fun navigateBackInDrive() {
        val stack = _state.value.driveFolderStack
        if (stack.isNotEmpty()) {
            val (prevLocation, prevName) = stack.last()
            val cachedFiles = (_state.value.folderCache[prevLocation] ?: kotlinx.collections.immutable.persistentListOf())
                .filter { !com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(getApplication(), it.path) }
                .toImmutableList()
            _state.update { it.copy(location = prevLocation, currentFolderName = prevName, driveFolderStack = stack.dropLast(1), isLoading = true, files = cachedFiles) }
            loadFiles(prevLocation)
        } else {
            setLocation("home")
        }
    }

    fun switchToStorage(storageId: String, defaultLocation: String) {
        if (storageId.startsWith("drive_")) {
            val email = storageId.removePrefix("drive_")
            repository.setActiveGoogleAccount(email)
            _state.update { it.copy(googleDriveAccountEmail = email) }
        } else if (storageId.startsWith("mega_")) {
            val email = storageId.removePrefix("mega_")
            _state.update { it.copy(megaAccountEmail = email) }
        }
        val navState = _state.value.storageStates[storageId]
        var targetLocation = navState?.lastLocation ?: defaultLocation
        if (storageId.startsWith("drive_") && targetLocation == "drive") {
            val email = storageId.removePrefix("drive_")
            targetLocation = "drive:$email"
        } else if (storageId.startsWith("mega_") && targetLocation == "mega") {
            val email = storageId.removePrefix("mega_")
            targetLocation = "mega:$email"
        }
        if (storageId == "sd") {
            val resolvedSd = _state.value.sdCardPath ?: com.ripple.filemanager.data.StorageUtils.getSdCardPath(getApplication())
            if (resolvedSd != null && (targetLocation == "sd" || targetLocation == "sd/" || targetLocation == "sd:")) {
                targetLocation = resolvedSd
            }
        }
        val targetSort = navState?.sortMode ?: SortMode.ALPHABETICAL
        val targetFilter = navState?.filter ?: "all"
        val targetStack = navState?.folderStack ?: emptyList()
        val targetFolderName = navState?.folderName
        _state.update { 
            it.copy(
                sortMode = targetSort, 
                filter = targetFilter,
                driveFolderStack = targetStack,
                currentFolderName = targetFolderName
            ) 
        }
        setLocation(targetLocation, targetFolderName)
    }

    fun setFilter(filter: String) {
        val stId = getStorageIdForLocation(
            _state.value.location,
            _state.value.sdCardPath,
            _state.value.googleDriveAccountEmail,
            _state.value.megaAccountEmail,
            _state.value.otgStorages
        )
        val existing = _state.value.storageStates[stId] ?: StorageNavState(lastLocation = _state.value.location, sortMode = _state.value.sortMode, filter = filter)
        val updatedStates = _state.value.storageStates.put(stId, existing.copy(filter = filter))
        _state.update { it.copy(filter = filter, selectedFiles = persistentSetOf(), storageStates = updatedStates) }
        updateFilteredFiles()
    }

    fun silentInstallApk(path: String, downgrade: Boolean, forceUninstall: Boolean = false) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            if (forceUninstall) {
                _snackbarMessage.emit("Uninstalling previous version...")
                val pkgName = repository.getPackageNameFromApk(path)
                if (pkgName != null) {
                    repository.uninstallApkSilent(pkgName)
                }
            }
            _snackbarMessage.emit("Installing app in background...")
            val (success, output) = repository.installApkSilent(path, downgrade)
            if (success) {
                _snackbarMessage.emit("Successfully installed app")
            } else {
                _snackbarMessage.emit("Failed to install app silently")
            }
        }
    }

    fun batchInstallApks(paths: List<String>, downgrade: Boolean, silent: Boolean, forceUninstall: Boolean = false) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            if (silent || downgrade) {
                _snackbarMessage.emit("Starting batch installation...")
                var successCount = 0
                for (path in paths) {
                    if (forceUninstall) {
                        val pkgName = repository.getPackageNameFromApk(path)
                        if (pkgName != null) {
                            repository.uninstallApkSilent(pkgName)
                        }
                    }
                    val (success, _) = repository.installApkSilent(path, downgrade)
                    if (success) successCount++
                }
                _snackbarMessage.emit("Successfully installed $successCount of ${paths.size} apps")
            } else {
                _snackbarMessage.emit("Batch install needs Shizuku for automation — use Silent mode instead.")
            }
        }
    }

    fun setSortMode(mode: SortMode) {
        val stId = getStorageIdForLocation(
            _state.value.location,
            _state.value.sdCardPath,
            otgStorages = _state.value.otgStorages
        )
        val existing = _state.value.storageStates[stId] ?: StorageNavState(lastLocation = _state.value.location, sortMode = mode, filter = _state.value.filter)
        val updatedStates = _state.value.storageStates.put(stId, existing.copy(sortMode = mode))
        _state.update { it.copy(sortMode = mode, storageStates = updatedStates) }
        updateFilteredFiles()
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query, aiSearchBadges = persistentListOf()) }
        searchJob?.cancel()
        
        if (query.isEmpty()) {
            updateFilteredFiles()
        } else {
            _state.update { it.copy(isLoading = true, files = kotlinx.collections.immutable.persistentListOf()) }
            searchJob = viewModelScope.launch(Dispatchers.Default) {
                val st = _state.value
                val isLocal = !(st.location == "mega" || st.location.startsWith("mega:") || st.location.startsWith("mega_id:") || st.location.startsWith("smb_") || st.location.startsWith("ftp_") || st.location.startsWith("sftp_") || st.location.startsWith("webdav_") || st.location.startsWith("nextcloud_") || st.location == "drive" || st.location.startsWith("drive:") || st.location.startsWith("drive_id:") || st.location == "recent" || st.location == "pinned")
                
                val results = if (isLocal) {
                    val searchRoot = if (st.searchAllStorage) "home" else st.location
                    repository.searchLocalFiles(searchRoot, query, st.showHiddenFiles)
                } else {
                    rawFiles.filter { it.name.contains(query, ignoreCase = true) && (st.showHiddenFiles || !it.isHidden) }
                }
                
                val filtered = applyFiltersAndSort(results, st)
                _state.update { it.copy(isLoading = false, files = filtered.toImmutableList()) }
            }
        }
    }

    // Cycles: list -> 2 columns -> 3 columns -> 4 columns -> list
    fun toggleViewMode() {
        val current = _state.value
        when {
            current.isListMode -> {
                prefs.edit().putBoolean("is_list_mode", false).putInt("grid_columns", 2).apply()
                _state.update { it.copy(isListMode = false, gridColumns = 2) }
            }
            current.gridColumns < 4 -> {
                val next = current.gridColumns.coerceAtLeast(1) + 1
                prefs.edit().putInt("grid_columns", next).apply()
                _state.update { it.copy(gridColumns = next) }
            }
            else -> {
                prefs.edit().putBoolean("is_list_mode", true).apply()
                _state.update { it.copy(isListMode = true) }
            }
        }
    }

    fun setListMode(isList: Boolean) {
        prefs.edit().putBoolean("is_list_mode", isList).apply()
        _state.update { it.copy(isListMode = isList) }
    }

    fun setCustomAppName(name: String) {
        prefs.edit().putString("custom_app_name", name).apply()
        _state.update { it.copy(customAppName = name) }
    }

    fun setLauncherPreset(preset: com.ripple.filemanager.data.LauncherPreset) {
        prefs.edit().putString("launcher_preset", preset.id).apply()
        _state.update { it.copy(launcherPreset = preset) }
        com.ripple.filemanager.data.LauncherPreset.applyPreset(getApplication(), preset)
    }


    private fun updateFilteredFiles() {
        viewModelScope.launch(Dispatchers.Default) {
            val st = _state.value
            val filtered = applyFiltersAndSort(rawFiles, st)
            _state.update { 
                val newFiles = filtered.toImmutableList()
                val newCache = if (it.query.isEmpty()) it.folderCache.put(it.location, newFiles) else it.folderCache
                it.copy(files = newFiles, folderCache = newCache) 
            }
        }
    }

    private fun applyFiltersAndSort(raw: List<FileItem>, st: AppState): List<FileItem> {
        return raw.filter {
            if (com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(getApplication(), it.path)) return@filter false
            val hiddenMatch = st.showHiddenFiles || !it.isHidden
            val filterMatch = st.location.startsWith("category/") || st.filter == "all" ||
                (st.filter == "folders" && it.type == "folder") ||
                ((st.filter == "image" || st.filter == "images") && it.type == "image") ||
                ((st.filter == "video" || st.filter == "videos") && it.type == "video") ||
                ((st.filter == "music" || st.filter == "audio") && it.type == "audio") ||
                (st.filter == "apk" && it.type == "apk") ||
                ((st.filter == "archive" || st.filter == "archives") && (it.type == "archive" || it.kind == "archive")) ||
                (st.filter == "media" && (it.type == "image" || it.type == "video" || it.type == "audio")) ||
                ((st.filter == "doc" || st.filter == "docs") && (it.type == "doc" || it.kind == "doc"))
            val searchMatch = it.name.contains(st.query, ignoreCase = true)
            hiddenMatch && filterMatch && searchMatch
        }.sortedWith(
            when (st.sortMode) {
                SortMode.ALPHABETICAL -> compareBy<FileItem> { it.type != "folder" }.thenBy { it.name.lowercase() }
                SortMode.DATE -> compareBy<FileItem> { it.type != "folder" }.thenByDescending { it.lastModified }
                SortMode.SIZE -> compareBy<FileItem> { it.type != "folder" }.thenByDescending { it.sizeBytes }
            }
        )
    }

    fun toggleSelection(fileId: Int) {
        val current = _state.value.selectedFiles
        val newSelection = if (current.contains(fileId)) current.minus(fileId).toImmutableSet() else current.plus(fileId).toImmutableSet()
        _state.update { it.copy(selectedFiles = newSelection, isSelectionMode = newSelection.isNotEmpty()) }
    }

    // Trash methods
    fun setTrashScreenVisible(visible: Boolean) {
        _state.update { it.copy(showTrashScreen = visible) }
        if (visible) {
            loadTrashFiles()
        }
    }

    // Cleaner methods
    fun setCleanerScreenVisible(visible: Boolean) {
        _state.update { it.copy(showCleanerScreen = visible) }
        if (visible && _state.value.cleanerData == null) {
            scanDeviceForCleaner()
        }
    }

    fun scanDeviceForCleaner(showLoading: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            if (showLoading) {
                _state.update { it.copy(cleanerLoading = true) }
            }
            val data = repository.scanDeviceForCleaner()
            _state.update { it.copy(cleanerData = data, cleanerLoading = false) }
        }
    }

    fun setCleanerCategory(category: String?) {
        _state.update { it.copy(currentCleanerCategory = category, cleanerSelectedFiles = persistentSetOf()) }
    }

    fun selectAllCleanerFiles(fileIds: List<Int>) {
        _state.update { it.copy(cleanerSelectedFiles = fileIds.toImmutableSet()) }
    }

    fun clearCleanerSelection() {
        _state.update { it.copy(cleanerSelectedFiles = persistentSetOf()) }
    }

    fun toggleCleanerSelection(fileId: Int) {
        val current = _state.value.cleanerSelectedFiles
        val newSelection = if (current.contains(fileId)) current.minus(fileId).toImmutableSet() else current.plus(fileId).toImmutableSet()
        _state.update { it.copy(cleanerSelectedFiles = newSelection) }
    }



    private val _safRequestEvent = kotlinx.coroutines.flow.MutableSharedFlow<String>()
    val safRequestEvent: kotlinx.coroutines.flow.SharedFlow<String> = _safRequestEvent

    fun requestSafAccess(path: String) {
        viewModelScope.launch {
            _safRequestEvent.emit(path)
        }
    }

    fun requestRootAccess() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            com.topjohnwu.superuser.Shell.getShell()
            reload()
        }
    }

    
    fun autoRequestAccess(path: String) {
        try {
            if (rikka.shizuku.Shizuku.pingBinder()) {
                if (rikka.shizuku.Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    rikka.shizuku.Shizuku.requestPermission(0)
                    return
                }
            }
        } catch (e: Exception) {}
    }

    fun requestShizukuAccess() {
        try {
            if (rikka.shizuku.Shizuku.pingBinder()) {
                if (rikka.shizuku.Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    rikka.shizuku.Shizuku.requestPermission(0)
                } else {
                    reload()
                }
            } else {
                throw IllegalStateException("Shizuku binder hasn't been received. Please make sure the service is running.")
            }
        } catch (e: Exception) {
            e.printStackTrace()
            throw e
        }
    }

    fun hasRestrictedAccess(path: String): Boolean {
        if (!path.contains("Android/data") && !path.contains("Android/obb")) return true
        return repository.hasShizuku()
    }

    fun deleteSelectedCleanerFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val selected = _state.value.cleanerSelectedFiles
            val currentCategory = _state.value.currentCleanerCategory?.lowercase(java.util.Locale.getDefault())
            val data = _state.value.cleanerData ?: return@launch
            
            val filesFromCategory = when(currentCategory) {
                "documents", "docs", "doc" -> data.documents.files
                "images", "image" -> data.images.files
                "videos", "video" -> data.videos.files
                "audio", "music" -> data.audio.files
                "apps", "app", "apk" -> data.apps.files
                "empty folders", "empty_folders" -> data.emptyFolders.files
                "duplicates", "duplicate" -> data.duplicates.files
                "archives", "archive" -> data.archives.files
                "downloads", "download" -> data.downloads.files
                "large", "large files", "largefiles", "other files", "other" -> data.large.files
                else -> emptyList()
            }
            val allCleanerFiles = listOf(
                data.documents, data.images, data.videos, data.audio,
                data.apps, data.archives, data.downloads, data.large,
                data.duplicates, data.emptyFolders
            ).flatMap { it.files }
            
            val candidateFiles = if (filesFromCategory.isNotEmpty()) filesFromCategory else allCleanerFiles
            val filesToDelete = candidateFiles.filter { it.id in selected }
            
            val pathsToTrash = mutableListOf<String>()
            val pathsToDeletePermanently = mutableListOf<String>()
            val isTrashEnabled = _state.value.isRecycleBinEnabled
            
            filesToDelete.forEach { fileItem ->
                val isDir = fileItem.type == "folder" || fileItem.kind == "folder" || java.io.File(fileItem.path).isDirectory
                if (isDir || !isTrashEnabled || currentCategory in setOf("empty folders", "empty_folders")) {
                    pathsToDeletePermanently.add(fileItem.path)
                } else {
                    pathsToTrash.add(fileItem.path)
                }
            }
            
            if (pathsToTrash.isNotEmpty()) {
                repository.moveToTrash(pathsToTrash)
            }
            if (pathsToDeletePermanently.isNotEmpty()) {
                pathsToDeletePermanently.forEach { path ->
                    try {
                        repository.deleteRestrictedPath(path)
                    } catch (e: Exception) {}
                }
            }
            
            val deletedPaths = (pathsToTrash + pathsToDeletePermanently).toSet()
            _state.update { current ->
                val updatedCleaner = current.cleanerData?.removePaths(deletedPaths)
                val updatedFiles = current.files.filterNot { it.path in deletedPaths }.toImmutableList()
                val updatedCache = current.folderCache.mapValues { (_, fileList) ->
                    fileList.filterNot { it.path in deletedPaths }.toImmutableList()
                }.toPersistentMap()
                current.copy(
                    files = updatedFiles,
                    cleanerData = updatedCleaner,
                    folderCache = updatedCache,
                    cleanerSelectedFiles = persistentSetOf()
                )
            }
            
            loadFiles(_state.value.location)
            updateStorageStats()
            if (deletedPaths.isNotEmpty()) {
                scanDeviceForCleaner(showLoading = false)
            }
        }
    }

    fun clearSelection() {
        _state.update { it.copy(selectedFiles = persistentSetOf(), isSelectionMode = false) }
    }

    fun selectAll(ids: Collection<Int>? = null) {
        val targetIds = (ids ?: _state.value.files.map { it.id }).toImmutableSet()
        _state.update { 
            it.copy(
                selectedFiles = targetIds,
                isSelectionMode = targetIds.isNotEmpty()
            ) 
        }
    }

    fun selectNone() {
        _state.update { 
            it.copy(
                selectedFiles = persistentSetOf(),
                isSelectionMode = false
            ) 
        }
    }

    fun deleteSelectedFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val selected = _state.value.selectedFiles
            val allFiles = (_state.value.files + (_state.value.cleanerData?.let { cd ->
                cd.documents.files + cd.images.files + cd.videos.files +
                cd.audio.files + cd.apps.files + cd.archives.files +
                cd.downloads.files + cd.large.files + cd.duplicates.files + cd.emptyFolders.files
            } ?: emptyList())).distinctBy { it.id }

            val pathsToTrash = mutableListOf<String>()
            val pathsToDeletePermanently = mutableListOf<String>()
            val isTrashEnabled = _state.value.isRecycleBinEnabled
            
            var driveError: String? = null
            
            selected.forEach { id ->
                val fileItem = allFiles.find { it.id == id }
                if (fileItem != null) {
                    if (fileItem.path.startsWith("drive_id:") || _state.value.location == "drive") {
                        val fileId = if (fileItem.path.startsWith("drive_id:")) fileItem.path.removePrefix("drive_id:") else fileItem.id.toString()
                        val err = repository.deleteDriveFile(fileId)
                        if (err != null) {
                            driveError = err
                        }
                    } else {
                        val isDir = fileItem.type == "folder" || fileItem.kind == "folder" || java.io.File(fileItem.path).isDirectory
                        if (isDir || !isTrashEnabled) {
                            pathsToDeletePermanently.add(fileItem.path)
                        } else {
                            pathsToTrash.add(fileItem.path)
                        }
                    }
                }
            }
            
            if (pathsToTrash.isNotEmpty()) {
                repository.moveToTrash(pathsToTrash)
                val retentionValue = _state.value.recycleBinRetentionValue
                val retentionUnit = _state.value.recycleBinRetentionUnit
                _snackbarMessage.emit("Moved to recycle bin and will delete within $retentionValue $retentionUnit")
            }
            if (pathsToDeletePermanently.isNotEmpty()) {
                // Not in trash, permanent delete
                pathsToDeletePermanently.forEach { path ->
                    repository.deleteRestrictedPath(path)
                }
            }
            if (driveError != null) {
                _snackbarMessage.emit("Failed to delete some Google Drive files: $driveError")
            }
            
            val deletedPaths = (pathsToTrash + pathsToDeletePermanently).toSet()
            _state.update { current ->
                val updatedCleaner = current.cleanerData?.removePaths(deletedPaths)
                val updatedFiles = current.files.filterNot { it.path in deletedPaths }.toImmutableList()
                val updatedCache = current.folderCache.mapValues { (_, fileList) ->
                    fileList.filterNot { it.path in deletedPaths }.toImmutableList()
                }.toPersistentMap()
                current.copy(
                    files = updatedFiles,
                    cleanerData = updatedCleaner,
                    folderCache = updatedCache,
                    selectedFiles = persistentSetOf(),
                    isSelectionMode = false
                )
            }
            loadFiles(_state.value.location)
            updateStorageStats()
            if (deletedPaths.isNotEmpty()) {
                scanDeviceForCleaner(showLoading = false)
            }
        }
    }

    fun setRecycleBinSettings(enabled: Boolean, retentionValue: Int, retentionUnit: String) {
        prefs.edit().apply {
            putBoolean("recycle_bin_enabled", enabled)
            putInt("recycle_bin_retention_value", retentionValue)
            putString("recycle_bin_retention_unit", retentionUnit)
            apply()
        }
        _state.update { it.copy(isRecycleBinEnabled = enabled, recycleBinRetentionValue = retentionValue, recycleBinRetentionUnit = retentionUnit) }
    }

    fun setOrganiserPath(category: String, path: String) {
        val key = when(category) {
            "Docs" -> "org_dest_docs"
            "Images" -> "org_dest_images"
            "Archives" -> "org_dest_archives"
            "Apks" -> "org_dest_apks"
            "Music" -> "org_dest_music"
            "Videos" -> "org_dest_videos"
            else -> return
        }
        prefs.edit().putString(key, path).apply()
        _state.update {
            when(category) {
                "Docs" -> it.copy(orgDestDocs = path)
                "Images" -> it.copy(orgDestImages = path)
                "Archives" -> it.copy(orgDestArchives = path)
                "Apks" -> it.copy(orgDestApks = path)
                "Music" -> it.copy(orgDestMusic = path)
                "Videos" -> it.copy(orgDestVideos = path)
                else -> it
            }
        }
    }

    fun setViewerPreference(category: String, preference: String) {
        val key = when (category) {
            "Text/PDF" -> "viewer_text_pdf"
            "Music" -> "viewer_music"
            "Image" -> "viewer_image"
            "Video" -> "viewer_video"
            else -> return
        }
        prefs.edit().putString(key, preference).apply()
        _state.update {
            when (category) {
                "Text/PDF" -> it.copy(viewerTextPdf = preference)
                "Music" -> it.copy(viewerMusic = preference)
                "Image" -> it.copy(viewerImage = preference)
                "Video" -> it.copy(viewerVideo = preference)
                else -> it
            }
        }
    }

    fun setAiSearchSheetVisible(visible: Boolean) {
        _state.update { it.copy(showAiSearchSheet = visible) }
    }

    fun clearAiSearch() {
        searchJob?.cancel()
        _state.update { it.copy(query = "", aiSearchBadges = persistentListOf()) }
        updateFilteredFiles()
    }

    fun runAiSearch(prompt: String) {
        val cleaned = prompt.trim()
        if (cleaned.isEmpty()) {
            setAiSearchSheetVisible(false)
            clearAiSearch()
            return
        }
        val intent = com.ripple.filemanager.data.ai.OnDeviceAiSearchEngine.parseCommand(cleaned)
        searchJob?.cancel()
        setAiSearchSheetVisible(false)

        when (intent) {
            is com.ripple.filemanager.data.ai.AiCommandIntent.OrganiseDownloads -> {
                organiseDownloads()
            }

            is com.ripple.filemanager.data.ai.AiCommandIntent.NavigateToSection -> {
                _state.update { it.copy(query = "", aiSearchBadges = persistentListOf()) }
                when (intent.sectionKey) {
                    "home", "send" -> setLocation(intent.sectionKey)
                    "trash" -> setTrashScreenVisible(true)
                    "cleaner" -> setCleanerScreenVisible(true)
                    "browse" -> {
                        val root = Environment.getExternalStorageDirectory().absolutePath
                        setLocation(root, "Internal storage")
                    }
                }
                viewModelScope.launch { _snackbarMessage.emit("Opened ${intent.displayLabel}") }
            }

            is com.ripple.filemanager.data.ai.AiCommandIntent.NavigateToFolder -> {
                val currentLoc = _state.value.location
                viewModelScope.launch(Dispatchers.IO) {
                    val targetDir = repository.resolveDirectoryByName(intent.targetName, currentLoc)
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        if (targetDir != null && targetDir.isDirectory) {
                            _state.update { it.copy(query = "", aiSearchBadges = persistentListOf()) }
                            setLocation(targetDir.absolutePath, targetDir.name)
                            viewModelScope.launch { _snackbarMessage.emit("Opened ${targetDir.name}") }
                        } else {
                            viewModelScope.launch { _snackbarMessage.emit("Could not find folder \"${intent.targetName}\"") }
                        }
                    }
                }
            }

            is com.ripple.filemanager.data.ai.AiCommandIntent.MoveFiles -> {
                val st = _state.value
                viewModelScope.launch(Dispatchers.IO) {
                    val sourceDir = if (intent.sourceName != null) {
                        repository.resolveDirectoryByName(intent.sourceName, st.location)
                    } else if (st.location.startsWith("/")) {
                        java.io.File(st.location).takeIf { it.exists() && it.isDirectory }
                    } else {
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    }

                    if (sourceDir == null || !sourceDir.exists() || !sourceDir.isDirectory) {
                        _snackbarMessage.emit("Could not find source folder \"${intent.sourceName ?: st.location}\"")
                        return@launch
                    }

                    val candidates = sourceDir.listFiles()
                        ?.filter { it.isFile && !it.name.startsWith(".") }
                        .orEmpty()
                    val matched = if (intent.fileFilterQuery == null) {
                        candidates
                    } else {
                        candidates.filter { f ->
                            com.ripple.filemanager.data.ai.OnDeviceAiSearchEngine.scoreCandidate(
                                name = f.name,
                                path = f.absolutePath,
                                isDirectory = false,
                                isHidden = false,
                                sizeBytes = f.length(),
                                lastModifiedMs = f.lastModified(),
                                parsed = intent.fileFilterQuery,
                                showHiddenSetting = st.showHiddenFiles
                            ) > 0
                        }
                    }

                    if (matched.isEmpty()) {
                        _snackbarMessage.emit("No matching files in ${sourceDir.name} to move")
                        return@launch
                    }

                    val destDir = repository.resolveOrCreateMoveDestination(
                        destName = intent.destinationName,
                        sourceDir = sourceDir,
                        currentLocation = st.location
                    )
                    val destCanonical = runCatching { destDir.canonicalPath }.getOrDefault(destDir.absolutePath)
                    val pathsToMove = matched.mapNotNull { file ->
                        val parentCanon = runCatching { file.parentFile?.canonicalPath }.getOrNull()
                        if (parentCanon == destCanonical) null else file.absolutePath
                    }

                    if (pathsToMove.isEmpty()) {
                        _snackbarMessage.emit("Files are already in ${destDir.name}")
                        return@launch
                    }

                    try {
                        repository.moveFiles(
                            sourcePaths = pathsToMove,
                            destDir = destDir.absolutePath,
                            onProgress = {},
                            checkPause = {}
                        )
                        _snackbarMessage.emit("Moved ${pathsToMove.size} file(s) from ${sourceDir.name} to ${destDir.name}")
                        kotlinx.coroutines.withContext(Dispatchers.Main) {
                            _state.update { it.copy(query = "", aiSearchBadges = persistentListOf()) }
                            if (st.location.startsWith("/")) {
                                loadFiles(st.location)
                            } else {
                                updateStorageStats()
                            }
                        }
                    } catch (e: Exception) {
                        _snackbarMessage.emit("Could not move files to ${destDir.name}: ${e.message ?: "Error"}")
                    }
                }
            }

            is com.ripple.filemanager.data.ai.AiCommandIntent.SearchFiles -> {
                val parsed = intent.query
                _state.update {
                    it.copy(
                        query = cleaned,
                        aiSearchBadges = parsed.intentBadges.toImmutableList(),
                        isLoading = true,
                        files = kotlinx.collections.immutable.persistentListOf()
                    )
                }
                searchJob = viewModelScope.launch(Dispatchers.Default) {
                    val st = _state.value
                    val isLocal = !(st.location == "mega" || st.location.startsWith("mega:") || st.location.startsWith("mega_id:") ||
                        st.location.startsWith("smb_") || st.location.startsWith("ftp_") || st.location.startsWith("sftp_") ||
                        st.location.startsWith("webdav_") || st.location.startsWith("nextcloud_") || st.location == "drive" ||
                        st.location.startsWith("drive:") || st.location.startsWith("drive_id:") || st.location == "recent" || st.location == "pinned")

                    val effectiveParsed = if (st.searchAllStorage) parsed.copy(searchAllStorage = true) else parsed
                    val results = if (isLocal) {
                        val root = if (effectiveParsed.searchAllStorage) "home" else st.location
                        repository.aiSearchLocalFiles(root, effectiveParsed, st.showHiddenFiles)
                    } else {
                        com.ripple.filemanager.data.ai.OnDeviceAiSearchEngine.filterAndRank(
                            items = rawFiles,
                            parsed = effectiveParsed,
                            showHiddenSetting = st.showHiddenFiles
                        )
                    }
                    _state.update { it.copy(isLoading = false, files = results.toImmutableList()) }
                }
            }
        }
    }

    fun organiseDownloads() {
        val currentPath = _state.value.location
        val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val isDownloadLocation = currentPath.lowercase(java.util.Locale.getDefault()).endsWith("download") ||
                currentPath.equals(downloadDir.path, ignoreCase = true)

        val filesToOrganise = if (isDownloadLocation) {
            _state.value.files.filter { !it.isEmptyFolder && it.type != "folder" }
        } else {
            val list = downloadDir.listFiles()?.filter { it.isFile && !it.name.startsWith(".") } ?: emptyList()
            val dateFormat = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
            list.map { f ->
                val ext = f.extension.lowercase(java.util.Locale.getDefault())
                val type = when {
                    ext in setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "zst", "tgz", "tbz2", "txz", "iso", "cab", "lz4", "lz5", "lzh", "lha", "z", "taz") -> "archive"
                    ext in setOf("pdf", "doc", "docx", "txt", "json", "xls", "xlsx", "ppt", "pptx", "html", "htm", "csv") -> "doc"
                    ext in setOf("jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "heif", "svg") -> "image"
                    ext in setOf("apk", "apks", "apkm", "xapk") -> "apk"
                    ext in setOf("mp3", "wav", "ogg", "flac", "m4a", "opus", "aac", "ape", "wma", "mpc", "wv", "tta", "dsf", "dff", "dts", "ac3", "mka") -> "audio"
                    ext in setOf("mp4", "mkv", "avi", "mov", "webm", "wmv", "flv", "3gp", "ts", "m2ts", "ogv", "vob", "mpg", "mpeg") -> "video"
                    else -> "file"
                }
                FileItem(
                    id = f.hashCode(),
                    path = f.absolutePath,
                    name = f.name,
                    type = type,
                    kind = "file",
                    size = android.text.format.Formatter.formatFileSize(getApplication(), f.length()),
                    changed = dateFormat.format(java.util.Date(f.lastModified())),
                    owner = "",
                    sizeBytes = f.length(),
                    lastModified = f.lastModified()
                )
            }
        }

        if (filesToOrganise.isEmpty()) {
            viewModelScope.launch { _snackbarMessage.emit("No files to organise") }
            return
        }

        // Just populate the pending files state to show the UI
        _state.update { it.copy(organisePendingFiles = filesToOrganise) }
    }

    fun cancelOrganiseDownloads() {
        _state.update { it.copy(organisePendingFiles = emptyList()) }
    }

    fun confirmOrganiseDownloads() {
        val filesToOrganise = _state.value.organisePendingFiles
        if (filesToOrganise.isEmpty()) return

        val currentPath = _state.value.location

        _state.update { it.copy(organisePendingFiles = emptyList(), organiseProgress = 0f) }

        viewModelScope.launch(Dispatchers.IO) {
            val downloadPath = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).path
            val docsDest = _state.value.orgDestDocs.ifBlank { "$downloadPath/Docs" }
            val imagesDest = _state.value.orgDestImages.ifBlank { "$downloadPath/Images" }
            val archivesDest = _state.value.orgDestArchives.ifBlank { "$downloadPath/Archives" }
            val apksDest = _state.value.orgDestApks.ifBlank { "$downloadPath/Apk" }
            val musicDest = _state.value.orgDestMusic.ifBlank { "$downloadPath/Music" }
            val videosDest = _state.value.orgDestVideos.ifBlank { "$downloadPath/Videos" }

            val docsFiles = mutableListOf<String>()
            val imagesFiles = mutableListOf<String>()
            val archivesFiles = mutableListOf<String>()
            val apksFiles = mutableListOf<String>()
            val musicFiles = mutableListOf<String>()
            val videosFiles = mutableListOf<String>()

            for (file in filesToOrganise) {
                val ext = file.name.substringAfterLast('.', "").lowercase(java.util.Locale.getDefault())
                when (ext) {
                    "pdf", "doc", "docx", "txt", "json", "xls", "xlsx", "ppt", "pptx", "html", "htm", "csv" -> docsFiles.add(file.path)
                    "jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "heif", "svg" -> imagesFiles.add(file.path)
                    "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "zst", "tgz", "tbz2", "txz", "iso", "cab", "lz4", "lz5", "lzh", "lha", "z", "taz" -> archivesFiles.add(file.path)
                    "apk", "apks", "apkm", "xapk" -> apksFiles.add(file.path)
                    "mp3", "wav", "ogg", "flac", "m4a", "opus", "aac" -> musicFiles.add(file.path)
                    "mp4", "mkv", "avi", "mov", "webm", "wmv", "flv" -> videosFiles.add(file.path)
                }
            }

            val totalOps = docsFiles.size + imagesFiles.size + archivesFiles.size + apksFiles.size + musicFiles.size + videosFiles.size
            if (totalOps == 0) {
                _state.update { it.copy(organiseProgress = null) }
                _snackbarMessage.emit("No matching files found to organise")
                return@launch
            }

            var completedOps = 0

            suspend fun moveGroup(paths: List<String>, dest: String) {
                val eligiblePaths = paths.filter {
                    try {
                        val parent = java.io.File(it).parentFile
                        parent != null && parent.canonicalPath != java.io.File(dest).canonicalPath
                    } catch (_: Exception) {
                        true
                    }
                }
                if (eligiblePaths.isEmpty()) return
                val destDir = java.io.File(dest)
                if (!destDir.exists()) {
                    destDir.mkdirs()
                }
                repository.moveFiles(
                    sourcePaths = eligiblePaths,
                    destDir = dest,
                    onProgress = { /* We can ignore individual progress for simplicity and just increment completedOps */ },
                    checkPause = {}
                )
                completedOps += paths.size
                _state.update { it.copy(organiseProgress = completedOps.toFloat() / totalOps.toFloat()) }
            }

            try {
                moveGroup(docsFiles, docsDest)
                moveGroup(imagesFiles, imagesDest)
                moveGroup(archivesFiles, archivesDest)
                moveGroup(apksFiles, apksDest)
                moveGroup(musicFiles, musicDest)
                moveGroup(videosFiles, videosDest)
                
                _snackbarMessage.emit("Files successfully organised")
                _state.update { it.copy(organiseProgress = null) }
                loadFiles(currentPath)
            } catch (e: Exception) {
                e.printStackTrace()
                _snackbarMessage.emit("Error organising files: ${e.message}")
                _state.update { it.copy(organiseProgress = null) }
                loadFiles(currentPath)
            }
        }
    }

    fun loadTrashFiles() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _state.update { it.copy(trashIsLoading = true) }
            val value = _state.value.recycleBinRetentionValue
            val unit = _state.value.recycleBinRetentionUnit
            val multiplier = when (unit.lowercase()) {
                "seconds", "second" -> 1000L
                "minutes", "minute" -> 60L * 1000L
                "hours", "hour" -> 60L * 60L * 1000L
                "days", "day" -> 24L * 60L * 60L * 1000L
                "weeks", "week" -> 7L * 24L * 60L * 60L * 1000L
                "months", "month" -> 30L * 24L * 60L * 60L * 1000L
                "years", "year" -> 365L * 24L * 60L * 60L * 1000L
                else -> 7L * 24L * 60L * 60L * 1000L
            }
            val expiryMs = value * multiplier
            val files = repository.getTrashFiles(expiryMs).distinctBy { it.encodedTrashName ?: "${it.path}_${it.id}" }
            _state.update { it.copy(trashFiles = files.toImmutableList(), trashIsLoading = false) }
        }
    }

    fun restoreTrashFiles(encodedNames: List<String>) {
        viewModelScope.launch {
            repository.restoreFromTrash(encodedNames)
            loadTrashFiles()
        }
    }

    fun permanentlyDeleteTrashFiles(encodedNames: List<String>) {
        viewModelScope.launch {
            repository.permanentlyDeleteTrash(encodedNames)
            loadTrashFiles()
        }
    }

    fun renameFile(path: String, newName: String) {
        viewModelScope.launch {
            val success = repository.renameFile(path, newName)
            if (success) {
                val oldName = java.io.File(path).name
                val newPath = java.io.File(path).parentFile?.absolutePath + "/" + newName
                repository.logRecentAction(newPath, "Renamed from $oldName")
                setLocation(_state.value.location) // Refresh the list
            } else {
                setErrorMessage("Failed to rename file")
            }
        }
    }

    fun setShowHiddenFiles(show: Boolean) {
        prefs.edit().putBoolean("show_hidden_files", show).apply()
        _state.update { it.copy(showHiddenFiles = show, folderCache = persistentMapOf()) }
        updateFilteredFiles()
        loadRecentFiles()
        if (_state.value.location != "send") {
            loadFiles(_state.value.location)
        }
    }

    fun setShowRecentFiles(show: Boolean) {
        prefs.edit().putBoolean("show_recent_files", show).apply()
        _state.update { it.copy(showRecentFiles = show) }
    }

    fun setHasSeenHideWarning(seen: Boolean) {
        prefs.edit().putBoolean("has_seen_hide_warning", seen).apply()
        _state.update { it.copy(hasSeenHideWarning = seen) }
    }

    fun toggleHideFiles(files: List<FileItem>) {
        if (files.isEmpty()) return
        val isUnhide = files.all { it.name.startsWith(".") }
        viewModelScope.launch(Dispatchers.IO) {
            processNextHide(files, isUnhide, 0)
        }
    }

    private suspend fun processNextHide(
        queue: List<FileItem>,
        isUnhide: Boolean,
        successCount: Int
    ) {
        if (queue.isEmpty()) {
            withContext(Dispatchers.Main) {
                if (successCount > 0) {
                    val msg = if (isUnhide) {
                        "$successCount item${if (successCount > 1) "s" else ""} unhidden"
                    } else {
                        "$successCount item${if (successCount > 1) "s" else ""} hidden"
                    }
                    showToast(msg)
                    loadFiles(_state.value.location)
                    loadRecentFiles()
                    clearSelection()
                }
            }
            return
        }

        val fileItem = queue.first()
        val remaining = queue.drop(1)
        val oldFile = java.io.File(fileItem.path)
        val parent = oldFile.parentFile
        if (parent == null || !oldFile.exists()) {
            processNextHide(remaining, isUnhide, successCount)
            return
        }

        val targetName = if (isUnhide) fileItem.name.removePrefix(".") else ".${fileItem.name}"
        val targetFile = java.io.File(parent, targetName)

        if (targetFile.exists()) {
            val existingNames = parent.list()?.toSet() ?: emptySet()
            val suggested = suggestNonConflictingName(targetName, existingNames)
            _state.update {
                it.copy(
                    pendingHideConflict = PendingHideConflict(
                        file = fileItem,
                        targetName = targetName,
                        targetPath = targetFile.absolutePath,
                        suggestedName = suggested,
                        remainingFiles = remaining,
                        isUnhide = isUnhide,
                        successCount = successCount
                    )
                )
            }
        } else {
            val ok = oldFile.renameTo(targetFile)
            if (ok) {
                rescanMediaStore(oldFile.absolutePath, targetFile.absolutePath, targetFile.isDirectory)
                processNextHide(remaining, isUnhide, successCount + 1)
            } else {
                processNextHide(remaining, isUnhide, successCount)
            }
        }
    }

    fun resolveHideConflict(resolution: ConflictResolution) {
        val conflict = _state.value.pendingHideConflict ?: return
        _state.update { it.copy(pendingHideConflict = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val oldFile = java.io.File(conflict.file.path)
            val parent = oldFile.parentFile
            if (parent != null && oldFile.exists()) {
                when (resolution) {
                    is ConflictResolution.Overwrite -> {
                        val targetFile = java.io.File(conflict.targetPath)
                        targetFile.deleteRecursively()
                        val ok = oldFile.renameTo(targetFile)
                        if (ok) {
                            rescanMediaStore(oldFile.absolutePath, targetFile.absolutePath, targetFile.isDirectory)
                            processNextHide(conflict.remainingFiles, conflict.isUnhide, conflict.successCount + 1)
                        } else {
                            processNextHide(conflict.remainingFiles, conflict.isUnhide, conflict.successCount)
                        }
                    }
                    is ConflictResolution.Rename -> {
                        val targetFile = java.io.File(parent, resolution.newName)
                        val ok = oldFile.renameTo(targetFile)
                        if (ok) {
                            rescanMediaStore(oldFile.absolutePath, targetFile.absolutePath, targetFile.isDirectory)
                            processNextHide(conflict.remainingFiles, conflict.isUnhide, conflict.successCount + 1)
                        } else {
                            processNextHide(conflict.remainingFiles, conflict.isUnhide, conflict.successCount)
                        }
                    }
                }
            } else {
                processNextHide(conflict.remainingFiles, conflict.isUnhide, conflict.successCount)
            }
        }
    }

    fun dismissHideConflict(skipCurrent: Boolean = true) {
        val conflict = _state.value.pendingHideConflict ?: return
        _state.update { it.copy(pendingHideConflict = null) }
        if (skipCurrent && conflict.remainingFiles.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                processNextHide(conflict.remainingFiles, conflict.isUnhide, conflict.successCount)
            }
        } else if (conflict.successCount > 0) {
            viewModelScope.launch(Dispatchers.Main) {
                val msg = if (conflict.isUnhide) {
                    "${conflict.successCount} item${if (conflict.successCount > 1) "s" else ""} unhidden"
                } else {
                    "${conflict.successCount} item${if (conflict.successCount > 1) "s" else ""} hidden"
                }
                showToast(msg)
                loadFiles(_state.value.location)
                loadRecentFiles()
                clearSelection()
            }
        }
    }

    private fun rescanMediaStore(oldPath: String, targetPath: String, isDirectory: Boolean) {
        try {
            val app = getApplication<Application>()
            val pathsToScan = mutableListOf(oldPath, targetPath)
            if (isDirectory) {
                val targetDir = java.io.File(targetPath)
                if (targetDir.exists()) {
                    targetDir.walkTopDown().maxDepth(5).forEach { pathsToScan.add(it.absolutePath) }
                }
            }
            MediaScannerConnection.scanFile(app, pathsToScan.toTypedArray(), null, null)

            val uri = android.provider.MediaStore.Files.getContentUri("external")
            val where = "${android.provider.MediaStore.MediaColumns.DATA} = ? OR ${android.provider.MediaStore.MediaColumns.DATA} LIKE ?"
            val args = arrayOf(oldPath, "$oldPath/%")
            app.contentResolver.delete(uri, where, args)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun setShowBatchRenameDialog(show: Boolean) {
        _state.update { it.copy(showBatchRenameDialog = show) }
    }

    fun setIconShape(shape: IconShapeType) {
        prefs.edit()
            .putString("icon_shape", shape.name)
            .putString("folder_icon_shape", com.ripple.filemanager.ui.expressive.FolderIconShape.MATCH_ICON.name)
            .apply()
        val resolvedActiveShape = if (shape == IconShapeType.AUTO) {
            com.ripple.filemanager.ui.expressive.AutoIconShapeSession.refresh(getApplication())
        } else {
            shape
        }
        _state.update {
            it.copy(
                iconShapeSetting = shape,
                activeIconShape = resolvedActiveShape,
                folderIconShape = com.ripple.filemanager.ui.expressive.FolderIconShape.MATCH_ICON
            )
        }
    }

    fun onAppLaunch() {
        if (_state.value.iconShapeSetting == IconShapeType.AUTO) {
            val newShape = com.ripple.filemanager.ui.expressive.AutoIconShapeSession.refresh(getApplication())
            _state.update { it.copy(activeIconShape = newShape) }
        }
    }

    fun setFontStyle(style: String) {
        prefs.edit().putString("font_style", style).apply()
        _state.update { it.copy(fontStyle = style) }
    }

    fun toggleTextDecoration(decoration: String) {
        _state.update { state ->
            val newDecorations = if (state.textDecorations.contains(decoration)) {
                state.textDecorations.minus(decoration).toImmutableSet()
            } else {
                state.textDecorations.plus(decoration).toImmutableSet()
            }
            prefs.edit().putStringSet("text_decorations", newDecorations).apply()
            state.copy(textDecorations = newDecorations)
        }
    }

    fun setMainTextScale(scale: Float) {
        prefs.edit().putFloat("main_text_scale", scale).apply()
        _state.update { it.copy(mainTextScale = scale) }
    }

    fun setSubTextScale(scale: Float) {
        prefs.edit().putFloat("sub_text_scale", scale).apply()
        _state.update { it.copy(subTextScale = scale) }
    }

    fun setInvertText(invert: Boolean) {
        prefs.edit().putBoolean("invert_text", invert).apply()
        _state.update { it.copy(invertText = invert) }
    }

    fun setGridColumns(columns: Int) {
        prefs.edit().putInt("grid_columns", columns).apply()
        _state.update { it.copy(gridColumns = columns) }
    }

    fun setGridCardScale(scale: Float) {
        val clamped = scale.coerceIn(0.70f, 1.35f)
        prefs.edit().putFloat("grid_card_scale", clamped).apply()
        _state.update { it.copy(gridCardScale = clamped) }
    }

    fun setFolderContainerStyle(style: FolderContainerStyle) {
        prefs.edit().putString("folder_container_style", style.name).apply()
        _state.update { it.copy(folderContainerStyle = style) }
    }

    fun setSearchBarStyle(style: SearchBarStyle) {
        prefs.edit().putString("search_bar_style", style.name).apply()
        _state.update { it.copy(searchBarStyle = style) }
    }

    fun setCategoryCardStyle(style: CategoryCardStyle) {
        prefs.edit().putString("category_card_style", style.name).apply()
        _state.update { it.copy(categoryCardStyle = style) }
    }

    fun setStorageCardStyle(style: StorageCardStyle) {
        prefs.edit().putString("storage_card_style", style.name).apply()
        _state.update { it.copy(storageCardStyle = style) }
    }

    fun setStorageCardMetric(metric: StorageCardMetric) {
        prefs.edit().putString("storage_card_metric", metric.name).apply()
        _state.update { it.copy(storageCardMetric = metric) }
    }

    fun setHomeCategoryLayout(layout: List<HomeCategoryLayoutItem>) {
        val normalized = HomeCategoryLayoutDefaults.normalize(layout)
        prefs.edit().putString("home_category_layout", HomeCategoryLayoutDefaults.serialize(normalized)).apply()
        _state.update { it.copy(homeCategoryLayout = normalized.toImmutableList()) }
    }

    fun resetHomeCategoryLayout() {
        prefs.edit().remove("home_category_layout").apply()
        _state.update { it.copy(homeCategoryLayout = HomeCategoryLayoutDefaults.defaultItems.toImmutableList()) }
    }

    fun setSearchAllStorage(allStorage: Boolean) {
        if (_state.value.searchAllStorage == allStorage) return
        _state.update { it.copy(searchAllStorage = allStorage) }
        val q = _state.value.query
        if (q.isNotEmpty()) {
            setQuery(q)
        }
    }

    fun setCornerRoundness(value: Float) {
        prefs.edit().putFloat("corner_roundness", value).apply()
        _state.update { it.copy(cornerRoundness = value) }
    }

    fun setCornerSettings(enabled: Boolean, topStart: Float, topEnd: Float, bottomEnd: Float, bottomStart: Float) {
        prefs.edit()
            .putBoolean("corner_custom_enabled", enabled)
            .putFloat("corner_top_start", topStart)
            .putFloat("corner_top_end", topEnd)
            .putFloat("corner_bottom_end", bottomEnd)
            .putFloat("corner_bottom_start", bottomStart)
            .apply()
        _state.update {
            it.copy(
                cornerCustomEnabled = enabled,
                cornerTopStart = topStart,
                cornerTopEnd = topEnd,
                cornerBottomEnd = bottomEnd,
                cornerBottomStart = bottomStart
            )
        }
    }

    fun setUiScale(scale: Float) {
        val clamped = scale.coerceIn(0.8f, 1.3f)
        prefs.edit().putFloat("ui_scale", clamped).apply()
        _state.update { it.copy(uiScale = clamped) }
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("animations_enabled", enabled).apply()
        _state.update { it.copy(animationsEnabled = enabled) }
    }

    fun setFolderIconShape(shape: com.ripple.filemanager.ui.expressive.FolderIconShape) {
        prefs.edit().putString("folder_icon_shape", shape.name).apply()
        _state.update { it.copy(folderIconShape = shape) }
    }

    fun setAutoHideNavBar(enabled: Boolean) {
        prefs.edit().putBoolean("auto_hide_nav_bar", enabled).apply()
        _state.update { it.copy(autoHideNavBar = enabled) }
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            val currentPath = _state.value.location
            val success = repository.createFolder(currentPath, name)
            if (success) {
                loadFiles(currentPath)
            }
        }
    }

    fun createFile(name: String) {
        viewModelScope.launch {
            val currentPath = _state.value.location
            val success = repository.createFile(currentPath, name)
            if (success) {
                loadFiles(currentPath)
            }
        }
    }

    fun batchRenameFiles(baseName: String, extension: String, padding: Int, startNumber: Int, isPrefix: Boolean, numberingStyle: String) {
        viewModelScope.launch {
            val selectedItems = _state.value.files.filter { _state.value.selectedFiles.contains(it.id) }.sortedBy { it.name }
            var currentNumber = startNumber
            var anyFailed = false

            for (file in selectedItems) {
                val numString = currentNumber.toString()
                val paddedNumStr = if (padding > numString.length) {
                    "0".repeat(padding - numString.length) + numString
                } else {
                    numString
                }
                
                val numberStr = when (numberingStyle) {
                    "None" -> ""
                    "(1)" -> "($paddedNumStr)"
                    "0001" -> paddedNumStr
                    else -> paddedNumStr
                }
                
                val newNameBuilder = StringBuilder()
                if (numberingStyle != "None") {
                    if (isPrefix) {
                        newNameBuilder.append(numberStr)
                        if (numberingStyle == "0001") newNameBuilder.append("_") else newNameBuilder.append(" ")
                    }
                }
                newNameBuilder.append(baseName)
                if (numberingStyle != "None") {
                    if (!isPrefix) {
                        if (numberingStyle == "0001") newNameBuilder.append("_") else newNameBuilder.append(" ")
                        newNameBuilder.append(numberStr)
                    }
                }
                if (extension.isNotEmpty()) {
                    newNameBuilder.append(".").append(extension.removePrefix("."))
                }
                
                val success = repository.renameFile(file.path, newNameBuilder.toString().trim())
                if (success) {
                    val newPath = java.io.File(file.path).parentFile?.absolutePath + "/" + newNameBuilder.toString().trim()
                    repository.logRecentAction(newPath, "Renamed from ${file.name}")
                } else {
                    anyFailed = true
                }
                currentNumber++
            }
            
            clearSelection()
            setShowBatchRenameDialog(false)
            setLocation(_state.value.location)
            if (anyFailed) {
                setErrorMessage("Failed to rename some files")
            }
        }
    }

    fun batchRenameMapped(pathToNewName: List<Pair<String, String>>) {
        viewModelScope.launch {
            var anyFailed = false
            for ((path, newName) in pathToNewName) {
                val trimmed = newName.trim()
                if (trimmed.isEmpty()) continue
                val fileName = java.io.File(path).name
                if (trimmed == fileName) continue
                val success = repository.renameFile(path, trimmed)
                if (success) {
                    val newPath = java.io.File(path).parentFile?.absolutePath + "/" + trimmed
                    repository.logRecentAction(newPath, "Renamed from $fileName")
                } else {
                    anyFailed = true
                }
            }
            clearSelection()
            setShowBatchRenameDialog(false)
            setLocation(_state.value.location)
            if (anyFailed) {
                setErrorMessage("Failed to rename some files")
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).putString("themeMode", mode.name).apply()
        _state.update { it.copy(themeMode = mode) }
    }

    fun setDarkSurfaceStyle(style: DarkSurfaceStyle) {
        prefs.edit().putString("dark_surface_style", style.name).apply()
        _state.update { it.copy(darkSurfaceStyle = style) }
    }

    fun setLanguage(tag: String) {
        prefs.edit().putString("app_language", tag).apply()
        _state.update { it.copy(currentLanguage = tag) }
        try {
            if (tag == "device_default" || tag.isBlank()) {
                androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(androidx.core.os.LocaleListCompat.getEmptyLocaleList())
            } else {
                androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(androidx.core.os.LocaleListCompat.forLanguageTags(tag))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun setDynamicSystemTheme(useDynamic: Boolean) {
        prefs.edit().putBoolean("theme_dynamic", useDynamic).putBoolean("useDynamicSystemTheme", useDynamic).putBoolean("theme_dynamic_explicit", true).apply()
        _state.update { it.copy(useDynamicSystemTheme = useDynamic) }
    }

    fun setThemeHue(hue: Float) {
        prefs.edit()
            .putFloat("theme_hue", hue)
            .putFloat("themeHue", hue)
            .putBoolean("theme_hue_explicit", true)
            .putBoolean("theme_dynamic", false)
            .putBoolean("useDynamicSystemTheme", false)
            .putBoolean("theme_dynamic_explicit", true)
            .apply()
        _state.update { it.copy(themeHue = hue, useDynamicSystemTheme = false) }
    }

    fun setThemeLightnessOffset(offset: Float) {
        prefs.edit().putFloat("theme_lightness", offset).apply()
        _state.update { it.copy(themeLightnessOffset = offset) }
    }

    fun setGoogleDriveAuthStatus(isAuthenticated: Boolean, email: String?) {
        _state.update { it.copy(isGoogleDriveAuthenticated = isAuthenticated, googleDriveAccountEmail = email, errorMessage = null) }
    }

    fun setMegaAuthStatus(isAuthenticated: Boolean, email: String?, password: String? = null) {
        if (isAuthenticated && email != null && password != null) {
            _state.update { it.copy(megaLoginError = null) }
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val client = getMegaClient(email)
                    val success = client.login(email, password)
                    if (success) {
                        val session = client.dumpSession()
                        if (session != null) {
                            val newAcc = MegaAccount(email, session)
                            val currentList = _state.value.megaAccounts.filter { it.email != email }
                            val updatedList = currentList + newAcc
                            saveMegaAccounts(updatedList)
                            client.fetchNodes()
                            _state.update {
                                it.copy(
                                    isMegaAuthenticated = true,
                                    megaAccountEmail = email,
                                    megaAccounts = updatedList.toPersistentList(),
                                    megaLoginError = null,
                                    showMegaPopup = false
                                )
                            }
                            if (_state.value.location == "mega" || _state.value.location.startsWith("mega:")) {
                                loadFiles("mega:$email")
                            }
                        }
                    } else {
                        _state.update { it.copy(megaLoginError = "Invalid email or password.") }
                    }
                } catch (e: Exception) {
                    _state.update { it.copy(megaLoginError = "Mega Login Failed: ${e.message}") }
                }
            }
        } else if (!isAuthenticated) {
            val targetEmail = email ?: _state.value.megaAccountEmail
            val updatedList = _state.value.megaAccounts.filter { it.email != targetEmail }
            saveMegaAccounts(updatedList)
            if (targetEmail != null) {
                viewModelScope.launch(Dispatchers.IO) {
                    try {
                        getMegaClient(targetEmail).localLogout()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
            _state.update {
                it.copy(
                    isMegaAuthenticated = updatedList.isNotEmpty(),
                    megaAccountEmail = updatedList.firstOrNull()?.email,
                    megaAccounts = updatedList.toPersistentList(),
                    megaLoginError = null,
                    showMegaPopup = false
                )
            }
        }
    }

    fun setShowMegaPopup(show: Boolean) {
        _state.update { it.copy(showMegaPopup = show, megaLoginError = null) }
    }

    fun setDropboxAuthStatus(isAuthenticated: Boolean, email: String?) {
        _state.update { it.copy(isDropboxAuthenticated = isAuthenticated, dropboxAccountEmail = email, errorMessage = null) }
    }

    fun setDrivePickedIds(ids: List<String>) {
        repository.currentDrivePickedIds = ids.toSet()
    }

    fun updateGoogleDriveAuthStatus(isAuthenticated: Boolean, email: String?) {
        if (isAuthenticated && email != null) {
            repository.setGoogleAccount(email)
            val updatedAccounts = repository.getGoogleAccounts().toPersistentList()
            _state.update {
                it.copy(
                    isGoogleDriveAuthenticated = true,
                    googleDriveAccountEmail = email,
                    googleDriveAccounts = updatedAccounts,
                    errorMessage = null
                )
            }
            fetchDriveStorageQuota()
        } else if (!isAuthenticated) {
            if (email != null) {
                repository.removeGoogleAccount(email)
            } else {
                repository.setGoogleAccount(null)
            }
            val updatedAccounts = repository.getGoogleAccounts().toPersistentList()
            val nextEmail = repository.currentGoogleAccountEmail ?: updatedAccounts.firstOrNull()
            _state.update {
                it.copy(
                    isGoogleDriveAuthenticated = updatedAccounts.isNotEmpty(),
                    googleDriveAccountEmail = nextEmail,
                    googleDriveAccounts = updatedAccounts,
                    errorMessage = null
                )
            }
            if (updatedAccounts.isNotEmpty()) {
                fetchDriveStorageQuota()
            }
        }
    }

    private fun fetchDriveStorageQuota() {
        viewModelScope.launch {
            val quota = repository.getDriveStorageQuota()
            if (quota != null) {
                val freeBytes = quota.second - quota.first
                _state.update { it.copy(driveStorageTotalBytes = quota.second, driveStorageFreeBytes = freeBytes) }
            }
        }
    }
    
    fun setErrorMessage(msg: String?) {
        _state.update { it.copy(errorMessage = msg) }
    }


    fun setShowSettingsScreen(show: Boolean) {
        _state.update {
            it.copy(
                showSettingsScreen = show,
                showThemingStudio = if (!show) false else it.showThemingStudio
            )
        }
    }

    fun setShowThemingStudio(show: Boolean) {
        _state.update { it.copy(showThemingStudio = show) }
    }
    fun setShowVaultScreen(show: Boolean) {
        _state.update { it.copy(showVaultScreen = show) }
    }
    fun setVaultAlwaysShown(alwaysShown: Boolean) {
        prefs.edit().putBoolean("vault_always_shown", alwaysShown).apply()
        repository.setVaultAlwaysShown(alwaysShown)
        _state.update { it.copy(isVaultAlwaysShown = alwaysShown) }
    }
    fun setVaultTemporarilyUnhidden(unhidden: Boolean) {
        _state.update { it.copy(isVaultTemporarilyUnhidden = unhidden) }
    }
    fun onPhoneLocked() {
        _state.update {
            it.copy(
                isVaultTemporarilyUnhidden = false,
                showVaultScreen = false
            )
        }
    }
    fun setShowThemeSheet(show: Boolean) {
        _state.update { it.copy(showThemeSheet = show) }
    }

    fun clearDownloadedCloudFileToOpen() {
        _state.update { it.copy(downloadedCloudFileToOpen = null) }
    }

    fun downloadAndOpenFile(file: FileItem) {
        if (file.type == "folder") {
            setLocation(file.path, file.name)
            return
        }
        if (_state.value.isDownloading) return
        _state.update { it.copy(isDownloading = true) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val cacheDir = File(getApplication<Application>().cacheDir, "cloud_cache")
                if (!cacheDir.exists()) cacheDir.mkdirs()
                val rawName = file.name
                val safeName = rawName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val targetFile = File(cacheDir, "${file.id.toLong() and 0xFFFFFFFFL}_$safeName")
                if (targetFile.exists() && targetFile.length() == 0L) {
                    targetFile.delete()
                }

                var success = false
                var exportedDocFile: File? = null

                when {
                    file.path.startsWith("drive_id:") -> {
                        val driveId = file.path.removePrefix("drive_id:")
                        val downloaded = repository.downloadDriveFile(driveId, targetFile.name, _state.value.googleDriveAccountEmail)
                        if (downloaded != null && downloaded.exists() && downloaded.length() > 0L) {
                            success = true
                            exportedDocFile = downloaded
                        }
                    }
                    file.path.startsWith("mega_id:") -> {
                        val handle = file.path.removePrefix("mega_id:")
                        val client = getMegaClient(_state.value.megaAccountEmail)
                        success = client.downloadFile(handle, targetFile.absolutePath)
                    }
                    file.path.startsWith("smb_") -> {
                        val connectionId = file.path.removePrefix("smb_").substringBefore(":")
                        if (smbProvider.currentConnectionId != connectionId) {
                            val connection = smbStore.getConnections().find { it.id == connectionId }
                            val password = smbStore.getPassword(connectionId)
                            if (connection != null && password != null) {
                                smbProvider.connect(connection, password)
                            }
                        }
                        val res = smbProvider.download(file.path, targetFile)
                        success = res.isSuccess
                    }
                    file.path.startsWith("ftp_") -> {
                        val connectionId = file.path.removePrefix("ftp_").substringBefore(":")
                        if (ftpProvider.currentConnectionId != connectionId) {
                            val connection = ftpStore.getConnections().find { it.id == connectionId }
                            val password = ftpStore.getPassword(connectionId)
                            if (connection != null && password != null) {
                                ftpProvider.connect(connection, password)
                            }
                        }
                        val res = ftpProvider.download(file.path, targetFile)
                        success = res.isSuccess
                    }
                    file.path.startsWith("sftp_") -> {
                        val connectionId = file.path.removePrefix("sftp_").substringBefore(":")
                        if (sftpProvider.currentConnectionId != connectionId) {
                            val connection = sftpStore.getConnections().find { it.id == connectionId }
                            val password = sftpStore.getPassword(connectionId)
                            if (connection != null && password != null) {
                                sftpProvider.connect(connection, password)
                            }
                        }
                        val res = sftpProvider.download(file.path, targetFile)
                        success = res.isSuccess
                    }
                    file.path.startsWith("webdav_") || file.path.startsWith("nextcloud_") -> {
                        val prefix = if (file.path.startsWith("nextcloud_")) "nextcloud_" else "webdav_"
                        val connectionId = file.path.removePrefix(prefix).substringBefore(":")
                        if (webDavProvider.currentConnectionId != connectionId) {
                            val connection = webDavStore.getConnections().find { it.id == connectionId }
                            val password = webDavStore.getPassword(connectionId)
                            if (connection != null && password != null) {
                                webDavProvider.connect(connection, password)
                            }
                        }
                        val res = webDavProvider.download(file.path, targetFile)
                        success = res.isSuccess
                    }
                }

                withContext(Dispatchers.Main) {
                    _state.update { it.copy(isDownloading = false) }
                    if (success) {
                        val finalFile = exportedDocFile ?: targetFile
                        val finalType = if (finalFile.name.endsWith(".pdf", true)) "document" else file.type
                        val localFileItem = file.copy(
                            path = finalFile.absolutePath,
                            name = finalFile.name,
                            type = finalType,
                            sizeBytes = finalFile.length()
                        )
                        _state.update { it.copy(downloadedCloudFileToOpen = localFileItem) }
                    } else {
                        showToast("Failed to load file: ${file.name}")
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _state.update { it.copy(isDownloading = false) }
                    showToast("Error opening cloud file: ${e.message}")
                }
            }
        }
    }

    fun openFileViewer(id: Int) {
        val file = _state.value.files.find { it.id == id } ?: _state.value.recentFiles.find { it.id == id }
        if (file != null) {
            viewFile(file)
        }
    }

    fun closeFileViewer() {
        _state.update { it.copy(viewingFile = null) }
    }

    fun openArchiveFile(file: FileItem) {
        _state.update { it.copy(archiveFileToOpen = file) }
    }

    fun clearArchiveFileToOpen() {
        _state.update { it.copy(archiveFileToOpen = null) }
    }

    fun viewFile(file: FileItem) {
        if (com.ripple.filemanager.archive.ArchiveUtils.isArchiveFile(file)) {
            openArchiveFile(file)
            return
        }
        if (isCloudPath(file.path)) {
            val cloudCacheDir = File(getApplication<Application>().cacheDir, "cloud_cache")
            val safeName = file.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val localCached = File(cloudCacheDir, "${file.id.toLong() and 0xFFFFFFFFL}_$safeName")
            if (localCached.exists() && localCached.length() > 0L) {
                val finalType = if (localCached.name.endsWith(".pdf", true)) "document" else file.type
                val localFile = file.copy(path = localCached.absolutePath, type = finalType)
                repository.logRecentAction(localFile.path, "Opened")
                loadRecentFiles()
                _state.update { it.copy(viewingFile = localFile) }
                return
            }
            downloadAndOpenFile(file)
            return
        }
        repository.logRecentAction(file.path, "Opened")
        loadRecentFiles()
        _state.update { it.copy(viewingFile = file) }
    }

    fun dismissReceivedFilesPrompt() {
        _state.update { it.copy(receivedFilesPrompt = null) }
    }

    fun completeOnboarding() {
        prefs.edit().putBoolean("has_seen_onboarding", true).apply()
        _state.update { it.copy(hasSeenOnboarding = true) }
        reload()
        if (_state.value.hasStoragePermission) {
            scanDeviceForCleaner(showLoading = false)
        }
    }

    fun reopenOnboarding() {
        _state.update { it.copy(hasSeenOnboarding = false, showSettingsScreen = false) }
    }

    fun handleIncomingShare(uris: List<android.net.Uri>, mimeType: String?) {
        if (uris.isEmpty()) return
        prefs.edit().putBoolean("has_seen_onboarding", true).apply()
        viewModelScope.launch(Dispatchers.IO) {
            val context = getApplication<Application>()
            val roots = com.ripple.filemanager.data.share.FileProviderRoots(
                externalFilesRoot = Environment.getExternalStorageDirectory(),
                rootDir = java.io.File("/"),
                internalFilesDir = context.filesDir,
                internalCacheDir = context.cacheDir,
                externalAppFilesDir = context.getExternalFilesDir(null),
                externalCacheDir = context.externalCacheDir,
                externalMediaDir = context.externalMediaDirs.firstOrNull { it != null }
            )

            val stagingDir = java.io.File(context.cacheDir, "send_staging")
            val stagedItems = ArrayList<FileItem>()
            val seenPaths = HashSet<String>()
            var hadEmptyDirectory = false

            for (uri in uris) {
                val localTarget = com.ripple.filemanager.data.share.ShareIntentResolver.resolveFileProviderFile(
                    uriScheme = uri.scheme,
                    uriAuthority = uri.authority,
                    uriPath = uri.path,
                    packageName = context.packageName,
                    roots = roots
                )

                if (localTarget != null && localTarget.exists()) {
                    val expanded = com.ripple.filemanager.data.share.ShareIntentResolver.expandSharedLocalFiles(
                        targets = listOf(localTarget),
                        isExcluded = { path -> com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, path) }
                    )
                    if (expanded.hadEmptyDirectory) {
                        hadEmptyDirectory = true
                    }
                    for (file in expanded.files) {
                        if (seenPaths.add(file.absolutePath)) {
                            stagedItems.add(fileToFileItem(file))
                        }
                    }
                    continue
                }

                try {
                    val parsed = SharedIncomingFile.fromUri(context, uri, mimeType)
                    val safeName = com.ripple.filemanager.data.share.ShareIntentResolver.sanitizeSharedFileName(parsed.name)
                    stagingDir.mkdirs()
                    val stagedFile = java.io.File(stagingDir, "${System.currentTimeMillis()}_$safeName")
                    val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                        stagedFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                        true
                    } ?: false

                    if (copied && stagedFile.exists()) {
                        val item = fileToFileItem(stagedFile).copy(name = parsed.name)
                        if (seenPaths.add(item.path)) {
                            stagedItems.add(item)
                        }
                    } else {
                        stagedFile.delete()
                    }
                } catch (e: Exception) {
                    android.util.Log.e("MainViewModel", "Failed to stage incoming share URI $uri", e)
                }
            }

            if (stagedItems.isEmpty()) {
                withContext(Dispatchers.Main) {
                    showToast(
                        if (hadEmptyDirectory) "Selected folder has no files to send"
                        else "No readable files in shared content"
                    )
                }
                return@launch
            }

            com.ripple.filemanager.localsend.NearbyShareRepository.clearStagedFiles()
            com.ripple.filemanager.localsend.NearbyShareRepository.stageFiles(stagedItems)

            withContext(Dispatchers.Main) {
                _state.update {
                    it.copy(
                        hasSeenOnboarding = true,
                        viewingFile = null,
                        incomingSharePrompt = null,
                        archiveFileToOpen = null,
                        isSelectionMode = false,
                        selectedFiles = persistentSetOf(),
                        showVaultScreen = false,
                        showTrashScreen = false,
                        showCleanerScreen = false,
                        showSettingsScreen = false,
                        showThemeSheet = false,
                        showAiSearchSheet = false,
                        stagedNearbyFiles = stagedItems.toImmutableList()
                    )
                }
                setLocation("send")
            }
        }
    }

    fun updateIncomingShareDestination(destinationPath: String) {
        _state.update {
            it.copy(
                incomingSharePrompt = it.incomingSharePrompt?.copy(selectedDestination = destinationPath)
            )
        }
    }

    fun dismissIncomingShare() {
        _state.update { it.copy(incomingSharePrompt = null) }
    }

    fun saveIncomingShare(destinationPath: String) {
        val prompt = _state.value.incomingSharePrompt ?: return
        if (prompt.isSaving) return

        _state.update {
            it.copy(incomingSharePrompt = prompt.copy(isSaving = true))
        }

        viewModelScope.launch(Dispatchers.IO) {
            val context = getApplication<Application>()
            val destDir = java.io.File(destinationPath)
            if (!destDir.exists()) {
                destDir.mkdirs()
            }

            val savedFiles = mutableListOf<java.io.File>()
            var errorCount = 0

            for (file in prompt.files) {
                try {
                    var targetFile = java.io.File(destDir, file.name)
                    if (targetFile.exists()) {
                        val nameWithoutExt = file.name.substringBeforeLast('.', file.name)
                        val ext = if (file.name.contains('.')) "." + file.name.substringAfterLast('.') else ""
                        var counter = 1
                        while (java.io.File(destDir, "$nameWithoutExt ($counter)$ext").exists()) {
                            counter++
                        }
                        targetFile = java.io.File(destDir, "$nameWithoutExt ($counter)$ext")
                    }

                    val inputStream = context.contentResolver.openInputStream(file.uri)
                        ?: throw java.lang.IllegalStateException("Could not open input stream for ${file.name}")

                    inputStream.use { input ->
                        targetFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }

                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(targetFile.absolutePath),
                        arrayOf(file.mimeType ?: "*/*"),
                        null
                    )
                    savedFiles.add(targetFile)
                } catch (e: SecurityException) {
                    android.util.Log.e("MainViewModel", "SecurityException saving file ${file.name}", e)
                    errorCount++
                } catch (e: Exception) {
                    android.util.Log.e("MainViewModel", "Error saving file ${file.name}", e)
                    errorCount++
                }
            }

            withContext(Dispatchers.Main) {
                _state.update { it.copy(incomingSharePrompt = null) }

                if (savedFiles.isNotEmpty()) {
                    val folderName = destDir.name.ifEmpty { "Storage" }
                    val msg = if (savedFiles.size == 1) {
                        "Saved ${savedFiles.first().name} to $folderName"
                    } else if (errorCount > 0) {
                        "Saved ${savedFiles.size} of ${prompt.files.size} files to $folderName"
                    } else {
                        "Saved ${savedFiles.size} files to $folderName"
                    }
                    showToast(msg)

                    navTabTapped("browse")
                    setLocation(destDir.absolutePath, folderName)
                    reload()
                } else {
                    showToast("Failed to save incoming files. Permission or IO error.")
                }
            }
        }
    }

    fun handleOpenFileFromIntent(uri: android.net.Uri, intentMimeType: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            val context = getApplication<Application>()
            try {
                val resolvedMime = try {
                    context.contentResolver.getType(uri) ?: intentMimeType ?: "*/*"
                } catch (e: Exception) {
                    intentMimeType ?: "*/*"
                }

                if (uri.scheme == "file") {
                    val path = uri.path
                    if (!path.isNullOrBlank()) {
                        val f = java.io.File(path)
                        if (f.exists()) {
                            val item = fileToFileItem(f)
                            openFileItemDirectly(item, resolvedMime)
                            return@launch
                        }
                    }
                }

                var displayName: String? = null
                var sizeBytes: Long = 0L

                if (uri.scheme == "content") {
                    try {
                        context.contentResolver.query(
                            uri,
                            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE),
                            null,
                            null,
                            null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val nIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                                if (nIdx != -1 && !cursor.isNull(nIdx)) {
                                    displayName = cursor.getString(nIdx)
                                }
                                val sIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                                if (sIdx != -1 && !cursor.isNull(sIdx)) {
                                    sizeBytes = cursor.getLong(sIdx)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        android.util.Log.w("MainViewModel", "Could not query OpenableColumns for $uri", e)
                    }
                }

                if (displayName.isNullOrBlank()) {
                    val lastSeg = uri.lastPathSegment?.substringAfterLast('/') ?: "external_file"
                    val extFromMime = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(resolvedMime)
                    displayName = if (!lastSeg.contains('.') && !extFromMime.isNullOrBlank()) {
                        "$lastSeg.$extFromMime"
                    } else {
                        lastSeg
                    }
                }

                val cacheDir = java.io.File(context.cacheDir, "external_view").apply { mkdirs() }
                try {
                    val existing = cacheDir.listFiles()
                    if (existing != null && existing.size > 20) {
                        existing.sortedBy { it.lastModified() }.take(10).forEach { it.delete() }
                    }
                } catch (e: Exception) {}

                val localFileName = displayName?.takeIf { it.isNotBlank() } ?: "external_file"
                val localFile = java.io.File(cacheDir, localFileName)
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: throw java.lang.IllegalStateException("Could not open stream for $localFileName")

                inputStream.use { input ->
                    localFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                val item = fileToFileItem(localFile)
                openFileItemDirectly(item, resolvedMime)
            } catch (e: SecurityException) {
                android.util.Log.e("MainViewModel", "SecurityException opening file from intent: $uri", e)
                withContext(Dispatchers.Main) {
                    showToast("Permission denied opening shared file")
                }
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Error opening file from intent: $uri", e)
                withContext(Dispatchers.Main) {
                    showToast("Unable to open file: ${e.localizedMessage ?: "Unknown error"}")
                }
            }
        }
    }

    private suspend fun openFileItemDirectly(file: FileItem, mimeType: String) {
        withContext(Dispatchers.Main) {
            val lowerMime = mimeType.lowercase(java.util.Locale.getDefault())
            val isArchiveMime = lowerMime.contains("zip") || lowerMime.contains("tar") || lowerMime.contains("7z") ||
                    lowerMime.contains("rar") || lowerMime.contains("compressed") || lowerMime.contains("archive") ||
                    lowerMime == "application/x-iso9660-image" || lowerMime == "application/zstd" || lowerMime == "application/x-7z-compressed"
            if (file.type == "audio" || mimeType.startsWith("audio/")) {
                playAudio(file)
                setShowFullScreenPlayer(true)
            } else if (file.type == "video" || mimeType.startsWith("video/") || file.name.substringAfterLast('.', "").lowercase(java.util.Locale.getDefault()) in setOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "3gp", "ts", "m2ts", "ogv", "vob", "mpg", "mpeg")) {
                if (_state.value.viewerVideo.equals("External", ignoreCase = true) || _state.value.viewerVideo.equals("Device default", ignoreCase = true)) {
                    val context = getApplication<Application>()
                    com.ripple.filemanager.ui.openFileInExternalApp(context, file, "video/*")
                } else {
                    val context = getApplication<Application>()
                    val intent = Intent(context, com.ripple.filemanager.video.VideoPlayerActivity::class.java).apply {
                        putExtra(com.ripple.filemanager.video.VideoPlayerActivity.EXTRA_VIDEO_PATH, file.path)
                        putExtra(com.ripple.filemanager.video.VideoPlayerActivity.EXTRA_VIDEO_TITLE, file.name)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            } else if (com.ripple.filemanager.archive.ArchiveUtils.isArchiveFile(file) || isArchiveMime) {
                openArchiveFile(file)
            } else {
                viewFile(file)
            }
        }
    }

    fun fileToFileItem(file: java.io.File): FileItem {
        val ext = file.extension.lowercase(java.util.Locale.getDefault())
        val typeStr = when {
            ext in setOf("jpg", "jpeg", "png", "gif", "bmp", "webp", "heic") -> "image"
            ext in setOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "3gp", "ts", "m2ts", "ogv", "vob", "mpg", "mpeg") -> "video"
            ext in setOf("mp3", "wav", "flac", "ogg", "m4a", "aac", "opus", "ape", "wma", "mpc", "wv", "tta", "dsf", "dff", "dts", "ac3", "mka") -> "audio"
            com.ripple.filemanager.archive.ArchiveUtils.isArchiveExtension(ext) -> "archive"
            ext in setOf("pdf", "doc", "docx", "txt", "json", "xls", "xlsx", "ppt", "pptx", "csv") -> "doc"
            ext in setOf("apk", "xapk", "aab") -> "apk"
            else -> "file"
        }
        val sizeBytes = file.length()
        val sizeStr = android.text.format.Formatter.formatFileSize(getApplication(), sizeBytes)
        val changedStr = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault()).format(java.util.Date(file.lastModified()))
        return FileItem(
            id = (file.absolutePath.hashCode() and 0x7FFFFFFF),
            path = file.absolutePath,
            name = file.name,
            type = typeStr,
            kind = if (file.isDirectory) "folder" else "file",
            size = sizeStr,
            changed = changedStr,
            owner = "Me",
            sizeBytes = sizeBytes,
            lastModified = file.lastModified()
        )
    }

    fun clearUnlockedFileToOpen() {
        _state.update { it.copy(unlockedFileToOpen = null) }
    }

    fun setClipboard(action: String) {
        val selectedIds = _state.value.selectedFiles
        val paths = _state.value.files.filter { it.id in selectedIds }.map { it.path }
        _state.update { it.copy(clipboardPaths = paths.toImmutableList(), 
            clipboardAction = action, 
            selectedFiles = persistentSetOf(),
            isSelectionMode = false
        ) }
    }

    fun clearClipboard() {
        _state.update { it.copy(clipboardPaths = persistentListOf(), clipboardAction = null) }
    }

    private var pasteJob: kotlinx.coroutines.Job? = null
    private var pasteCancelled = false

    fun pasteClipboard(destLocation: String) {
        val paths = _state.value.clipboardPaths
        val action = _state.value.clipboardAction
        
        if (paths.isNotEmpty() && action != null) {
            pasteJob?.cancel()
            pasteCancelled = false
            
            pasteJob = viewModelScope.launch {
                _state.update { it.copy(isLoading = true, pasteProgress = 0f, isPasteComplete = false, isPastePaused = false) }
                
                val onProgress = { progress: Float ->
                    _state.update { it.copy(pasteProgress = progress) }
                }
                
                val checkPause = suspend {
                    while (_state.value.isPastePaused && !pasteCancelled) {
                        kotlinx.coroutines.delay(100)
                    }
                    if (pasteCancelled) {
                        throw kotlinx.coroutines.CancellationException("Paste cancelled")
                    }
                }

                try {
                    if (action == "copy") {
                        repository.copyFiles(paths, destLocation, onProgress, checkPause)
                    } else if (action == "cut") {
                        repository.moveFiles(paths, destLocation, onProgress, checkPause)
                    }
                    
                    // Force the progress to 100% and hold it briefly so the UI animation has time to play
                    _state.update { it.copy(pasteProgress = 1f) }
                    kotlinx.coroutines.delay(600)
                    
                    _state.update { it.copy(isLoading = false, isPasteComplete = true, pasteProgress = null, pasteLoadingCount = paths.size) }
                    
                    kotlinx.coroutines.delay(2000)
                    
                    clearClipboard()
                    _state.update { it.copy(isPasteComplete = false, pasteLoadingCount = null) }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    _state.update { it.copy(isLoading = false, isPasteComplete = false, pasteProgress = null, isPastePaused = false) }
                } catch (e: Exception) {
                    _state.update { it.copy(isLoading = false, isPasteComplete = false, pasteProgress = null, isPastePaused = false, errorMessage = "Paste failed: ${e.message}") }
                } finally {
                    reload()
                }
            }
        }
    }

    fun togglePastePause() {
        _state.update { it.copy(isPastePaused = !it.isPastePaused) }
    }

    fun cancelPaste() {
        pasteCancelled = true
    }


    private var extractJob: kotlinx.coroutines.Job? = null
    private var extractCancelled = false

    fun extractZip(sourcePath: String, destDirPath: String) {
        extractJob?.cancel()
        extractCancelled = false
        _state.update { it.copy(extractProgress = 0f, isExtractPaused = false) }

        extractJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val zipFile = java.util.zip.ZipFile(sourcePath)
                val entries = zipFile.entries().toList()
                val totalBytes = entries.sumOf { it.size }
                var extractedBytes = 0L

                val folderName = java.io.File(sourcePath).name.substringBeforeLast(".")
                val targetDir = java.io.File(destDirPath, folderName)
                if (!targetDir.exists()) {
                    targetDir.mkdirs()
                }

                for (entry in entries) {
                    while (_state.value.isExtractPaused && !extractCancelled) {
                        kotlinx.coroutines.delay(100)
                    }
                    if (extractCancelled) break

                    val entryFile = java.io.File(targetDir, entry.name)
                    if (entry.isDirectory) {
                        entryFile.mkdirs()
                    } else {
                        entryFile.parentFile?.mkdirs()
                        zipFile.getInputStream(entry).use { input ->
                            entryFile.outputStream().use { output ->
                                val buffer = ByteArray(8192)
                                var read: Int
                                while (input.read(buffer).also { read = it } != -1) {
                                    while (_state.value.isExtractPaused && !extractCancelled) {
                                        kotlinx.coroutines.delay(100)
                                    }
                                    if (extractCancelled) break
                                    
                                    output.write(buffer, 0, read)
                                    extractedBytes += read
                                    if (totalBytes > 0) {
                                        _state.update { it.copy(extractProgress = extractedBytes.toFloat() / totalBytes) }
                                    }
                                }
                            }
                        }
                    }
                }
                zipFile.close()

                if (extractCancelled) {
                    targetDir.deleteRecursively()
                } else {
                    _state.update { it.copy(extractResultPath = targetDir.absolutePath) }
                }
            } catch (e: Exception) {
                _state.update { it.copy(errorMessage = "Extraction failed: ${e.message}") }
            } finally {
                _state.update { it.copy(extractProgress = null, isExtractPaused = false) }
                if (!extractCancelled) {
                    reload()
                }
                extractJob = null
            }
        }
    }

    fun clearExtractResult() {
        _state.update { it.copy(extractResultPath = null) }
    }

    fun toggleExtractPause() {
        _state.update { it.copy(isExtractPaused = !it.isExtractPaused) }
    }

    fun cancelExtract() {
        extractCancelled = true
    }
    // Music Player Implementation
    private var exoPlayer: androidx.media3.exoplayer.ExoPlayer? = null
    private var musicJob: kotlinx.coroutines.Job? = null
    private var closePlayerJob: kotlinx.coroutines.Job? = null
    private var vlcLibVlc: org.videolan.libvlc.LibVLC? = null
    private var vlcAudioPlayer: org.videolan.libvlc.MediaPlayer? = null
    private var isVlcAudioActive = false
    private val exoticAudioExtensions = setOf(
        "ape", "wma", "mpc", "wv", "tta", "dsd", "dsf", "dff", "dts", "ac3", "mka", "tak", "ofr", "ofs"
    )

    private fun handleVlcAudioEvent(event: org.videolan.libvlc.MediaPlayer.Event) {
        when (event.type) {
            org.videolan.libvlc.MediaPlayer.Event.Playing -> {
                _state.update { it.copy(isAudioPlaying = true) }
                closePlayerJob?.cancel()
                val len = vlcAudioPlayer?.length ?: 0L
                if (len > 0L) {
                    _state.update { it.copy(audioDuration = len) }
                }
            }
            org.videolan.libvlc.MediaPlayer.Event.Paused -> {
                _state.update { it.copy(isAudioPlaying = false) }
                closePlayerJob?.cancel()
                val timeoutSec = _state.value.miniPlayerAutoCloseSeconds
                if (timeoutSec > 0) {
                    closePlayerJob = viewModelScope.launch {
                        kotlinx.coroutines.delay(timeoutSec * 1000L)
                        stopAudio()
                    }
                }
            }
            org.videolan.libvlc.MediaPlayer.Event.EndReached -> {
                _state.update { it.copy(isAudioPlaying = false) }
                _audioPosition.value = 0L
            }
            org.videolan.libvlc.MediaPlayer.Event.TimeChanged -> {
                _audioPosition.value = event.timeChanged
            }
            org.videolan.libvlc.MediaPlayer.Event.LengthChanged -> {
                if (event.lengthChanged > 0L) {
                    _state.update { it.copy(audioDuration = event.lengthChanged) }
                }
            }
            org.videolan.libvlc.MediaPlayer.Event.EncounteredError -> {
                _state.update { it.copy(isAudioPlaying = false) }
                viewModelScope.launch(Dispatchers.Main) {
                    showToast("Unable to play exotic audio format")
                }
            }
        }
    }

    private fun playWithVlcAudio(file: FileItem) {
        isVlcAudioActive = true
        try {
            exoPlayer?.pause()
        } catch (_: Exception) {}

        val uri = if (file.path.startsWith("drive_id:") || file.path.startsWith("content://")) {
            android.net.Uri.parse(file.path)
        } else {
            android.net.Uri.fromFile(java.io.File(file.path))
        }

        _state.update {
            it.copy(
                currentAudioFile = file,
                audioTitle = file.name,
                audioArtist = "libVLC Audio Engine",
                audioArtworkData = null
            )
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (vlcLibVlc == null) {
                    val options = arrayListOf("--audio-time-stretch", "--no-video")
                    vlcLibVlc = org.videolan.libvlc.LibVLC(getApplication(), options)
                }
                if (vlcAudioPlayer == null) {
                    vlcAudioPlayer = org.videolan.libvlc.MediaPlayer(vlcLibVlc!!).apply {
                        setEventListener { event ->
                            handleVlcAudioEvent(event)
                        }
                    }
                }

                val media = if (uri.scheme == "file" && uri.path != null) {
                    org.videolan.libvlc.Media(vlcLibVlc!!, uri.path!!)
                } else if (uri.scheme == "content") {
                    try {
                        val pfd = getApplication<Application>().contentResolver.openFileDescriptor(uri, "r")
                        if (pfd != null) {
                            org.videolan.libvlc.Media(vlcLibVlc!!, pfd.fileDescriptor)
                        } else {
                            org.videolan.libvlc.Media(vlcLibVlc!!, uri)
                        }
                    } catch (_: Exception) {
                        org.videolan.libvlc.Media(vlcLibVlc!!, uri)
                    }
                } else {
                    org.videolan.libvlc.Media(vlcLibVlc!!, uri)
                }

                vlcAudioPlayer?.media = media
                vlcAudioPlayer?.play()
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Error starting VLC audio playback", e)
                withContext(Dispatchers.Main) {
                    isVlcAudioActive = false
                    showToast("Unable to play audio format")
                }
            }
        }

        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val retriever = android.media.MediaMetadataRetriever()
                if (file.path.startsWith("content://")) {
                    retriever.setDataSource(getApplication(), uri)
                } else if (!file.path.startsWith("drive_id:")) {
                    retriever.setDataSource(file.path)
                } else {
                    return@launch
                }
                val title = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE)
                val artist = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST)
                val art = retriever.embeddedPicture
                retriever.release()

                _state.update {
                    it.copy(
                        audioTitle = title ?: it.audioTitle,
                        audioArtist = artist ?: it.audioArtist,
                        audioArtworkData = art ?: it.audioArtworkData
                    )
                }
            } catch (_: Exception) {}
        }
    }
    
    fun playAudio(file: FileItem) {
        if (isCloudPath(file.path)) {
            val cloudCacheDir = File(getApplication<Application>().cacheDir, "cloud_cache")
            val safeName = file.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val localCached = File(cloudCacheDir, "${file.id.toLong() and 0xFFFFFFFFL}_$safeName")
            if (localCached.exists() && localCached.length() > 0L) {
                playAudio(file.copy(path = localCached.absolutePath))
                return
            }
            downloadAndOpenFile(file)
            return
        }

        val ext = file.name.substringAfterLast('.', "").lowercase()
        if (ext in exoticAudioExtensions) {
            playWithVlcAudio(file)
            return
        }

        if (isVlcAudioActive) {
            vlcAudioPlayer?.stop()
            isVlcAudioActive = false
        }

        if (exoPlayer == null) {
            exoPlayer = androidx.media3.exoplayer.ExoPlayer.Builder(getApplication()).build().apply {
                addListener(object : androidx.media3.common.Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.update { it.copy(isAudioPlaying = isPlaying) }
                        if (isPlaying) {
                            closePlayerJob?.cancel()
                        } else {
                            closePlayerJob?.cancel()
                            val timeoutSec = _state.value.miniPlayerAutoCloseSeconds
                            if (timeoutSec > 0) {
                                closePlayerJob = viewModelScope.launch {
                                    kotlinx.coroutines.delay(timeoutSec * 1000L)
                                    stopAudio()
                                }
                            }
                        }
                    }
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == androidx.media3.common.Player.STATE_READY) {
                            _state.update { it.copy(audioDuration = duration.coerceAtLeast(0L)) }
                        } else if (playbackState == androidx.media3.common.Player.STATE_ENDED) {
                            _audioPosition.value = 0L
                            _state.update { it.copy(isAudioPlaying = false) }
                            seekTo(0)
                        }
                    }
                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        android.util.Log.w("MainViewModel", "ExoPlayer failed, falling back to libVLC audio: ${error.message}")
                        playWithVlcAudio(file)
                    }
                    override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) {
                        _state.update {
                            it.copy(
                                audioTitle = mediaMetadata.title?.toString() ?: it.audioTitle,
                                audioArtist = mediaMetadata.artist?.toString() ?: it.audioArtist,
                                audioArtworkData = mediaMetadata.artworkData ?: it.audioArtworkData
                            )
                        }
                    }
                })
            }
            musicJob = viewModelScope.launch {
                while(true) {
                    val p = exoPlayer
                    if (!isVlcAudioActive && p != null && p.isPlaying) {
                        _audioPosition.value = p.currentPosition
                    }
                    kotlinx.coroutines.delay(500)
                }
            }
        }
        
        val uri = if (file.path.startsWith("drive_id:")) {
            android.net.Uri.parse(file.path)
        } else if (file.path.startsWith("content://")) {
            android.net.Uri.parse(file.path)
        } else {
            android.net.Uri.fromFile(java.io.File(file.path))
        }

        val mediaItem = androidx.media3.common.MediaItem.fromUri(uri)
        exoPlayer?.setMediaItem(mediaItem)
        exoPlayer?.prepare()
        exoPlayer?.play()
        
        _state.update { 
            it.copy(
                currentAudioFile = file,
                audioTitle = file.name,
                audioArtist = "Unknown Artist",
                audioArtworkData = null
            ) 
        }
        
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val retriever = android.media.MediaMetadataRetriever()
                if (file.path.startsWith("content://")) {
                    retriever.setDataSource(getApplication(), uri)
                } else if (!file.path.startsWith("drive_id:")) {
                    retriever.setDataSource(file.path)
                } else {
                    return@launch
                }
                val title = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE)
                val artist = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST)
                val art = retriever.embeddedPicture
                retriever.release()
                
                _state.update {
                    it.copy(
                        audioTitle = title ?: it.audioTitle,
                        audioArtist = artist ?: it.audioArtist,
                        audioArtworkData = art ?: it.audioArtworkData
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    fun toggleAudioPlayback() {
        if (isVlcAudioActive) {
            val player = vlcAudioPlayer ?: return
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    if (player.isPlaying) player.pause() else player.play()
                } catch (_: Exception) {}
            }
        } else {
            exoPlayer?.let {
                if (it.isPlaying) it.pause() else it.play()
            }
        }
    }
    
    fun seekAudio(position: Long) {
        _audioPosition.value = position
        if (isVlcAudioActive) {
            val player = vlcAudioPlayer ?: return
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    player.time = position
                } catch (_: Exception) {}
            }
        } else {
            exoPlayer?.seekTo(position)
        }
    }
    
    fun stopAudio() {
        if (isVlcAudioActive) {
            val player = vlcAudioPlayer
            isVlcAudioActive = false
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    player?.stop()
                } catch (_: Exception) {}
            }
        }
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        _audioPosition.value = 0L
        _state.update { 
            it.copy(
                currentAudioFile = null,
                isAudioPlaying = false,
                audioPlaybackPosition = 0L,
                audioDuration = 0L,
                showFullScreenPlayer = false,
                audioArtworkData = null
            )
        }
    }
    
    fun setMiniPlayerAutoCloseSeconds(seconds: Int) {
        prefs.edit().putInt("mini_player_auto_close_seconds", seconds).apply()
        _state.update { it.copy(miniPlayerAutoCloseSeconds = seconds) }
        closePlayerJob?.cancel()
        if (!_state.value.isAudioPlaying && _state.value.currentAudioFile != null) {
            if (seconds > 0) {
                closePlayerJob = viewModelScope.launch {
                    kotlinx.coroutines.delay(seconds * 1000L)
                    stopAudio()
                }
            }
        }
    }
    
    fun playNextAudio() {
        val current = _state.value.currentAudioFile ?: return
        val audioFiles = _state.value.files.filter { 
            val ext = it.name.substringAfterLast('.', "").lowercase()
            ext in listOf("mp3", "opus", "wav", "ogg", "flac", "m4a", "aac", "ape", "wma", "mpc", "wv", "tta", "dsf", "dff", "dts", "ac3", "mka")
        }
        val idx = audioFiles.indexOfFirst { it.id == current.id }
        if (idx != -1 && idx < audioFiles.size - 1) {
            playAudio(audioFiles[idx + 1])
        } else if (audioFiles.isNotEmpty()) {
            playAudio(audioFiles[0])
        }
    }

    fun playPreviousAudio() {
        val current = _state.value.currentAudioFile ?: return
        val audioFiles = _state.value.files.filter { 
            val ext = it.name.substringAfterLast('.', "").lowercase()
            ext in listOf("mp3", "opus", "wav", "ogg", "flac", "m4a", "aac", "ape", "wma", "mpc", "wv", "tta", "dsf", "dff", "dts", "ac3", "mka")
        }
        val idx = audioFiles.indexOfFirst { it.id == current.id }
        if (idx > 0) {
            playAudio(audioFiles[idx - 1])
        } else if (audioFiles.isNotEmpty()) {
            playAudio(audioFiles[audioFiles.size - 1])
        }
    }
    
    fun setShowFullScreenPlayer(show: Boolean) {
        _state.update { it.copy(showFullScreenPlayer = show) }
    }
    
    fun requestAuth(reason: AuthReason, path: String, fileId: Int?, folderName: String?) {
        _state.update { 
            it.copy(
                authRequestReason = reason, 
                authRequestPath = path, 
                authRequestFileId = fileId, 
                authRequestFolderName = folderName 
            ) 
        }
    }

    fun cancelAuth() {
        _state.update { 
            it.copy(
                authRequestReason = null, 
                authRequestPath = null, 
                authRequestFileId = null, 
                authRequestFolderName = null,
                authErrorMessage = null
            ) 
        }
    }

    fun authSuccess(reason: AuthReason, path: String, fileId: Int?, folderName: String?, password: String?) {
        viewModelScope.launch {
            if (password != null) {
                val currentHash = repository.getGlobalPasswordHash()
                if (currentHash != repository.hashPassword(password)) {
                    _state.value = _state.value.copy(authErrorMessage = "Wrong password, try again or reset from settings")
                    return@launch
                }
            }
            
            when (reason) {
                AuthReason.LOCK_FILE -> {
                    repository.setLocked(path, true)
                    loadFiles(_state.value.location)
                    _snackbarMessage.emit("Item locked successfully")
                }
                AuthReason.UNLOCK_FILE -> {
                    repository.setLocked(path, false)
                    loadFiles(_state.value.location)
                    _snackbarMessage.emit("Item unlocked successfully")
                }
                AuthReason.OPEN_FILE -> {
                    val file = if (fileId != null) _state.value.files.find { it.id == fileId } else null
                    val isFolder = (file?.type == "folder") || try { java.io.File(path).isDirectory } catch (_: Exception) { false }
                    if (isFolder) {
                        setLocation(path, folderName ?: file?.name ?: try { java.io.File(path).name } catch (_: Exception) { "" })
                    } else if (file != null) {
                        _state.update { it.copy(unlockedFileToOpen = file) }
                    } else {
                        val f = java.io.File(path)
                        if (f.exists()) {
                            val constructed = com.ripple.filemanager.FileItem(
                                id = path.hashCode(),
                                path = path,
                                name = folderName ?: f.name,
                                type = if (f.isDirectory) "folder" else "file",
                                kind = if (f.isDirectory) "folder" else "file",
                                size = if (f.isDirectory) "" else android.text.format.Formatter.formatFileSize(getApplication(), f.length()),
                                changed = "",
                                owner = ""
                            )
                            if (f.isDirectory) {
                                setLocation(path, constructed.name)
                            } else {
                                _state.update { it.copy(unlockedFileToOpen = constructed) }
                            }
                        } else if (folderName != null) {
                            setLocation(path, folderName)
                        }
                    }
                }
            }
            cancelAuth()
        }
    }

    fun updateGlobalPassword(oldPassword: String, newPassword: String) {
        viewModelScope.launch {
            val currentHash = repository.getGlobalPasswordHash()
            if (currentHash == repository.hashPassword(oldPassword)) {
                repository.setGlobalPasswordHash(repository.hashPassword(newPassword))
                _state.value = _state.value.copy(securitySettingsErrorMessage = null)
                _snackbarMessage.emit("Password updated successfully")
            } else {
                _state.value = _state.value.copy(securitySettingsErrorMessage = "Old password is wrong")
            }
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        repository.setBiometricEnabled(enabled)
    }
    
    fun toggleHapticsMaster(enabled: Boolean) {
        prefs.edit().putBoolean("haptics_master", enabled).apply()
        _state.update { it.copy(haptics = it.haptics.copy(masterEnabled = enabled)) }
    }

    fun toggleHapticsOption(key: String, enabled: Boolean) {
        prefs.edit().putBoolean(key, enabled).apply()
        _state.update { 
            val haptics = it.haptics
            val updated = when (key) {
                "haptics_file_open" -> haptics.copy(fileOpen = enabled)
                "haptics_copy_paste" -> haptics.copy(copyPaste = enabled)
                "haptics_delete" -> haptics.copy(delete = enabled)
                "haptics_cleaner" -> haptics.copy(cleaner = enabled)
                "haptics_settings" -> haptics.copy(settings = enabled)
                "haptics_fab" -> haptics.copy(fab = enabled)
                else -> haptics
            }
            it.copy(haptics = updated)
        }
    }

    fun handleSmbAction(action: AppAction.SmbAction) {
        when (action) {
            is AppAction.SmbAction.AddConnection -> {
                smbStore.saveConnection(action.connection, action.password)
                _state.update { it.copy(smbState = it.smbState.copy(savedConnections = smbStore.getConnections())) }
            }
            is AppAction.SmbAction.DeleteConnection -> {
                smbStore.deleteConnection(action.connectionId)
                _state.update { it.copy(smbState = it.smbState.copy(savedConnections = smbStore.getConnections())) }
                if (_state.value.smbState.activeConnectionId == action.connectionId) {
                    handleSmbAction(AppAction.SmbAction.Disconnect(action.connectionId))
                }
            }
            is AppAction.SmbAction.Connect -> {
                val connection = smbStore.getConnections().find { it.id == action.connectionId } ?: return
                val password = smbStore.getPassword(action.connectionId).orEmpty()
                
                _state.update { it.copy(smbState = it.smbState.copy(connectionStatus = ConnectionStatus.Connecting, error = null)) }
                
                viewModelScope.launch {
                    val result = smbProvider.connect(connection, password)
                    if (result.isSuccess) {
                        activeSmbFileSource = com.ripple.filemanager.data.smb.SmbFileSource(smbProvider, action.connectionId)
                        _state.update { it.copy(
                            smbState = it.smbState.copy(
                                activeConnectionId = action.connectionId,
                                connectionStatus = ConnectionStatus.Connected,
                                error = null
                            )
                        )}
                        prefs.edit().putString("active_smb_connection", action.connectionId).apply()
                        setLocation("smb_${action.connectionId}:/")
                    } else {
                        val e = result.exceptionOrNull()
                        val smbError = when (e) {
                            is java.net.UnknownHostException, is java.net.ConnectException -> SmbError.HOST_UNREACHABLE
                            is java.net.SocketTimeoutException, is java.util.concurrent.TimeoutException -> SmbError.TIMEOUT
                            else -> {
                                val msg = e?.message ?: ""
                                if (msg.contains("LOGON_FAILURE") || msg.contains("Access denied") || msg.contains("Authentication")) SmbError.AUTH_FAILED
                                else if (msg.contains("BAD_NETWORK_NAME") || msg.contains("not found")) SmbError.SHARE_NOT_FOUND
                                else SmbError.UNKNOWN
                            }
                        }
                        _state.update { it.copy(smbState = it.smbState.copy(connectionStatus = ConnectionStatus.Error, error = smbError)) }
                        _snackbarMessage.emit("SMB Error: $smbError")
                    }
                }
            }

            is AppAction.SmbAction.Disconnect -> {
                viewModelScope.launch {
                    activeSmbFileSource = null
                    smbProvider.disconnect()
                    _state.update { it.copy(smbState = it.smbState.copy(
                        activeConnectionId = null,
                        connectionStatus = ConnectionStatus.Idle,
                        error = null,
                        currentPath = ""
                    ))}
                    prefs.edit().remove("active_smb_connection").apply()
                    
                    val st = _state.value
                    if (st.isGoogleDriveAuthenticated) {
                        setLocation("drive")
                    } else if (st.isMegaAuthenticated) {
                        setLocation("mega")
                    } else if (st.isDropboxAuthenticated) {
                        setLocation("dropbox")
                    } else {
                        setLocation(android.os.Environment.getExternalStorageDirectory().absolutePath)
                    }
                }
            }
            is AppAction.SmbAction.NavigateTo -> {
                setLocation(action.path)
            }
            is AppAction.SmbAction.ConnectSucceeded -> {}
            is AppAction.SmbAction.ConnectFailed -> {}
        }
    }

    fun handleFtpAction(action: AppAction.FtpAction) {
        when (action) {
            is AppAction.FtpAction.AddConnection -> {
                ftpStore.saveConnection(action.connection, action.password)
                _state.update { it.copy(ftpState = it.ftpState.copy(savedConnections = ftpStore.getConnections())) }
            }
            is AppAction.FtpAction.DeleteConnection -> {
                ftpStore.deleteConnection(action.connectionId)
                _state.update { it.copy(ftpState = it.ftpState.copy(savedConnections = ftpStore.getConnections())) }
                if (_state.value.ftpState.activeConnectionId == action.connectionId) {
                    handleFtpAction(AppAction.FtpAction.Disconnect(action.connectionId))
                }
            }
            is AppAction.FtpAction.Connect -> {
                val connection = ftpStore.getConnections().find { it.id == action.connectionId } ?: return
                val password = ftpStore.getPassword(action.connectionId) ?: return

                _state.update { it.copy(ftpState = it.ftpState.copy(connectionStatus = ConnectionStatus.Connecting, error = null)) }

                viewModelScope.launch {
                    val result = ftpProvider.connect(connection, password)
                    if (result.isSuccess) {
                        _state.update { it.copy(
                            ftpState = it.ftpState.copy(
                                activeConnectionId = action.connectionId,
                                connectionStatus = ConnectionStatus.Connected,
                                error = null
                            )
                        )}
                        prefs.edit().putString("active_ftp_connection", action.connectionId).apply()
                        setLocation("ftp_${action.connectionId}:/")
                    } else {
                        val e = result.exceptionOrNull()
                        val ftpError = when (e) {
                            is java.net.UnknownHostException, is java.net.ConnectException -> FtpError.HOST_UNREACHABLE
                            is java.net.SocketTimeoutException, is java.util.concurrent.TimeoutException -> FtpError.TIMEOUT
                            else -> {
                                val msg = e?.message ?: ""
                                if (msg.contains("Authentication") || msg.contains("Login") || msg.contains("530")) FtpError.AUTH_FAILED
                                else FtpError.UNKNOWN
                            }
                        }
                        _state.update { it.copy(ftpState = it.ftpState.copy(connectionStatus = ConnectionStatus.Error, error = ftpError)) }
                        _snackbarMessage.emit("FTP Error: $ftpError")
                    }
                }
            }
            is AppAction.FtpAction.Disconnect -> {
                viewModelScope.launch {
                    ftpProvider.disconnect()
                    _state.update { it.copy(ftpState = it.ftpState.copy(
                        activeConnectionId = null,
                        connectionStatus = ConnectionStatus.Idle,
                        error = null,
                        currentPath = ""
                    ))}
                    prefs.edit().remove("active_ftp_connection").apply()

                    val st = _state.value
                    if (st.isGoogleDriveAuthenticated) {
                        setLocation("drive")
                    } else if (st.isMegaAuthenticated) {
                        setLocation("mega")
                    } else if (st.isDropboxAuthenticated) {
                        setLocation("dropbox")
                    } else {
                        setLocation(android.os.Environment.getExternalStorageDirectory().absolutePath)
                    }
                }
            }
            is AppAction.FtpAction.NavigateTo -> {
                setLocation(action.path)
            }
        }
    }

    
    fun handleWebDavAction(action: AppAction.WebDavAction) {
        when (action) {
            is AppAction.WebDavAction.AddConnection -> {
                webDavStore.saveConnection(action.connection, action.password)
                _state.update { it.copy(webDavState = it.webDavState.copy(savedConnections = webDavStore.getConnections())) }
            }
            is AppAction.WebDavAction.DeleteConnection -> {
                webDavStore.deleteConnection(action.connectionId)
                _state.update { it.copy(webDavState = it.webDavState.copy(savedConnections = webDavStore.getConnections())) }
                if (_state.value.webDavState.activeConnectionId == action.connectionId) {
                    handleWebDavAction(AppAction.WebDavAction.Disconnect(action.connectionId))
                }
            }
            is AppAction.WebDavAction.Connect -> {
                val connection = webDavStore.getConnections().find { it.id == action.connectionId } ?: return
                
                val password = webDavStore.getPassword(action.connectionId) ?: return
                
                _state.update { it.copy(webDavState = it.webDavState.copy(connectionStatus = ConnectionStatus.Connecting, error = null)) }

                viewModelScope.launch {
                    val result = webDavProvider.connect(connection, password)
                    if (result.isSuccess) {
                        _state.update { it.copy(
                            webDavState = it.webDavState.copy(
                                activeConnectionId = action.connectionId,
                                connectionStatus = ConnectionStatus.Connected,
                                error = null
                            )
                        )}
                        prefs.edit().putString("active_webdav_connection", action.connectionId).apply()
                        val prefix = if (connection.isNextcloud) "nextcloud" else "webdav"
                        setLocation("${prefix}_${action.connectionId}:/")
                    } else {
                        val e = result.exceptionOrNull()
                        val err = when (e) {
                            is java.net.UnknownHostException, is java.net.ConnectException -> WebDavError.HOST_UNREACHABLE
                            is com.ripple.filemanager.data.webdav.WebDavException.AuthFailed -> WebDavError.AUTH_FAILED
                            is com.ripple.filemanager.data.webdav.WebDavException.NotFound -> WebDavError.NOT_FOUND
                            else -> WebDavError.UNKNOWN
                        }
                        _state.update { it.copy(webDavState = it.webDavState.copy(connectionStatus = ConnectionStatus.Error, error = err)) }
                        _snackbarMessage.emit("WebDAV Error: $err")
                    }
                }
            }
            is AppAction.WebDavAction.Disconnect -> {
                viewModelScope.launch {
                    webDavProvider.disconnect()
                    _state.update { it.copy(webDavState = it.webDavState.copy(
                        activeConnectionId = null,
                        connectionStatus = ConnectionStatus.Idle,
                        error = null,
                        currentPath = ""
                    ))}
                    prefs.edit().remove("active_webdav_connection").apply()

                    val st = _state.value
                    if (st.isGoogleDriveAuthenticated) {
                        setLocation("drive")
                    } else if (st.isMegaAuthenticated) {
                        setLocation("mega")
                    } else if (st.isDropboxAuthenticated) {
                        setLocation("dropbox")
                    } else {
                        setLocation(android.os.Environment.getExternalStorageDirectory().absolutePath)
                    }
                }
            }
            is AppAction.WebDavAction.NavigateTo -> {
                setLocation(action.path)
            }
        }
    }

    fun handleSftpAction(action: AppAction.SftpAction) {
        when (action) {
            is AppAction.SftpAction.AddConnection -> {
                sftpStore.saveConnection(action.connection, action.password)
                _state.update { it.copy(sftpState = it.sftpState.copy(savedConnections = sftpStore.getConnections())) }
            }
            is AppAction.SftpAction.DeleteConnection -> {
                sftpStore.deleteConnection(action.connectionId)
                _state.update { it.copy(sftpState = it.sftpState.copy(savedConnections = sftpStore.getConnections())) }
                if (_state.value.sftpState.activeConnectionId == action.connectionId) {
                    handleSftpAction(AppAction.SftpAction.Disconnect(action.connectionId))
                }
            }
            is AppAction.SftpAction.Connect -> {
                val connection = sftpStore.getConnections().find { it.id == action.connectionId } ?: return
                val password = sftpStore.getPassword(action.connectionId) ?: return

                _state.update { it.copy(sftpState = it.sftpState.copy(connectionStatus = ConnectionStatus.Connecting, error = null)) }

                viewModelScope.launch {
                    val result = sftpProvider.connect(connection, password)
                    if (result.isSuccess) {
                        // Pin host key on first successful connect
                        val observed = result.getOrNull()?.observedFingerprint
                        if (connection.hostKeyFingerprint == null && !observed.isNullOrBlank()) {
                            sftpStore.updateHostKeyFingerprint(action.connectionId, observed)
                        }

                        _state.update { it.copy(
                            sftpState = it.sftpState.copy(
                                activeConnectionId = action.connectionId,
                                connectionStatus = ConnectionStatus.Connected,
                                error = null
                            )
                        )}
                        prefs.edit().putString("active_sftp_connection", action.connectionId).apply()
                        setLocation("sftp_${action.connectionId}:/")
                    } else {
                        val e = result.exceptionOrNull()
                        val sftpError = when (e) {
                            is java.net.UnknownHostException, is java.net.ConnectException -> SftpError.HOST_UNREACHABLE
                            is java.net.SocketTimeoutException, is java.util.concurrent.TimeoutException -> SftpError.TIMEOUT
                            else -> {
                                val msg = e?.message ?: ""
                                if (msg.contains("Auth") || msg.contains("password") || msg.contains("publickey")) SftpError.AUTH_FAILED
                                else if (msg.contains("HostKeyChanged") || msg.contains("fingerprint")) SftpError.HOST_KEY_MISMATCH
                                else SftpError.UNKNOWN
                            }
                        }
                        _state.update { it.copy(sftpState = it.sftpState.copy(connectionStatus = ConnectionStatus.Error, error = sftpError)) }
                        _snackbarMessage.emit("SFTP Error: $sftpError")
                    }
                }
            }
            is AppAction.SftpAction.Disconnect -> {
                viewModelScope.launch {
                    sftpProvider.disconnect()
                    _state.update { it.copy(sftpState = it.sftpState.copy(
                        activeConnectionId = null,
                        connectionStatus = ConnectionStatus.Idle,
                        error = null,
                        currentPath = ""
                    ))}
                    prefs.edit().remove("active_sftp_connection").apply()

                    val st = _state.value
                    if (st.isGoogleDriveAuthenticated) {
                        setLocation("drive")
                    } else if (st.isMegaAuthenticated) {
                        setLocation("mega")
                    } else if (st.isDropboxAuthenticated) {
                        setLocation("dropbox")
                    } else {
                        setLocation(android.os.Environment.getExternalStorageDirectory().absolutePath)
                    }
                }
            }
            is AppAction.SftpAction.NavigateTo -> {
                setLocation(action.path)
            }
        }
    }

    fun handleNearbyShareAction(action: AppAction.NearbyShareAction) {
        when (action) {
            is AppAction.NearbyShareAction.ToggleReceive -> {
                com.ripple.filemanager.localsend.NearbyShareRepository.toggleReceiving(getApplication(), action.enabled)
            }
            is AppAction.NearbyShareAction.StageFiles -> {
                com.ripple.filemanager.localsend.NearbyShareRepository.stageFiles(action.files)
            }
            is AppAction.NearbyShareAction.RemoveStagedFile -> {
                com.ripple.filemanager.localsend.NearbyShareRepository.removeStagedFile(action.file)
            }
            is AppAction.NearbyShareAction.ClearStagedFiles -> {
                com.ripple.filemanager.localsend.NearbyShareRepository.clearStagedFiles()
            }
            is AppAction.NearbyShareAction.SendToPeer -> {
                com.ripple.filemanager.localsend.NearbyShareRepository.sendStagedFiles(getApplication(), action.peer)
            }
            is AppAction.NearbyShareAction.AcceptIncoming -> {
                com.ripple.filemanager.localsend.NearbyShareRepository.acceptIncomingRequest(action.sessionId)
            }
            is AppAction.NearbyShareAction.DeclineIncoming -> {
                com.ripple.filemanager.localsend.NearbyShareRepository.declineIncomingRequest(action.sessionId)
            }
            is AppAction.NearbyShareAction.CancelTransfer -> {
                com.ripple.filemanager.localsend.NearbyShareRepository.cancelActiveTransfer()
            }
            is AppAction.NearbyShareAction.DismissTransfer -> {
                com.ripple.filemanager.localsend.NearbyShareRepository.dismissTransferCard()
            }
            is AppAction.NearbyShareAction.DismissReceivedFilesPrompt -> {
                dismissReceivedFilesPrompt()
            }
            is AppAction.NearbyShareAction.SetDeviceName -> {
                prefs.edit().putString("device_name", action.name).apply()
                _state.update { it.copy(nearbyDeviceName = action.name) }
                com.ripple.filemanager.localsend.NearbyShareRepository.broadcastAnnouncement()
            }
            is AppAction.NearbyShareAction.SetReceivePath -> {
                prefs.edit().putString("nearby_receive_path", action.path).apply()
                _state.update { it.copy(nearbyReceivePath = action.path) }
            }
            is AppAction.NearbyShareAction.SetAskBeforeReceiving -> {
                prefs.edit().putBoolean("nearby_ask_before_receiving", action.ask).apply()
                _state.update { it.copy(nearbyAskBeforeReceiving = action.ask) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        folderObserverDebounceJob?.cancel()
        activeFolderObserver?.stopWatching()
        activeFolderObserver = null
        musicJob?.cancel()
        exoPlayer?.release()
        exoPlayer = null
        try {
            val player = vlcAudioPlayer
            val vlc = vlcLibVlc
            vlcAudioPlayer = null
            vlcLibVlc = null
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                try {
                    player?.stop()
                    player?.release()
                } catch (_: Exception) {}
                try {
                    vlc?.release()
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {}
        ftpProvider.disconnect()
        sftpProvider.disconnect()
    }
}
