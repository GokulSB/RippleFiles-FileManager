package com.ripple.filemanager

import com.ripple.filemanager.data.smb.SmbConnection
import com.ripple.filemanager.data.ftp.FtpConnection
import com.ripple.filemanager.data.sftp.SftpConnection
import com.ripple.filemanager.data.core.TransferMode
import com.ripple.filemanager.data.core.ConflictResolution

enum class AuthReason { OPEN_FILE, LOCK_FILE, UNLOCK_FILE }

sealed class AppAction {
    // Navigation & View State
    data class SetLocation(val path: String, val folderName: String? = null) : AppAction()
    data class SwitchToStorage(val storageId: String, val defaultLocation: String) : AppAction()
    data class NavTabTapped(val id: String) : AppAction()
    object NavigateBackInDrive : AppAction()
    data class SetQuery(val query: String) : AppAction()
    data class SetFilter(val filter: String) : AppAction()
    object ToggleViewMode : AppAction()
    data class SetTrashScreenVisible(val visible: Boolean) : AppAction()
    data class SetCleanerScreenVisible(val visible: Boolean) : AppAction()
    data class SetShowSettingsScreen(val show: Boolean) : AppAction()
    data class SetShowThemingStudio(val show: Boolean) : AppAction()
    data class SetShowVaultScreen(val show: Boolean) : AppAction()
    data class SetVaultAlwaysShown(val alwaysShown: Boolean) : AppAction()
    data class SetVaultTemporarilyUnhidden(val unhidden: Boolean) : AppAction()
    object ClearRecoverableAuthIntent : AppAction()
    data class SetShowThemeSheet(val show: Boolean) : AppAction()
    data class SetShowBatchRenameDialog(val show: Boolean) : AppAction()
    data class SetSortMode(val mode: SortMode) : AppAction()
    data class ShowToast(val message: String) : AppAction()
    data class SetShowHiddenFiles(val show: Boolean) : AppAction()
    data class SetShowRecentFiles(val show: Boolean) : AppAction()
    data class SetHasSeenHideWarning(val seen: Boolean) : AppAction()
    data class ToggleHideFiles(val files: List<FileItem>) : AppAction()
    data class ResolveHideConflict(val resolution: com.ripple.filemanager.data.core.ConflictResolution) : AppAction()
    object DismissHideConflict : AppAction()
    
    // File Selection
    object ClearSelection : AppAction()
    data class ToggleSelection(val id: Int) : AppAction()
    data class SelectAll(val ids: Collection<Int>? = null) : AppAction()
    object SelectNone : AppAction()
    
    // File Operations
    data class OpenFileViewer(val id: Int) : AppAction()
    data class ViewFile(val file: FileItem) : AppAction()
    data class DownloadAndOpenFile(val file: FileItem) : AppAction()
    object ClearDownloadedCloudFileToOpen : AppAction()
    object CloseFileViewer : AppAction()
    object ClearUnlockedFileToOpen : AppAction()
    data class CreateFolder(val name: String) : AppAction()
    data class CreateFile(val name: String) : AppAction()
    data class TogglePin(val path: String) : AppAction()
    data class RequestAuth(val reason: AuthReason, val path: String, val fileId: Int? = null, val folderName: String? = null) : AppAction()
    data class AuthSuccess(val reason: AuthReason, val path: String, val fileId: Int? = null, val folderName: String? = null, val password: String? = null) : AppAction()
    object CancelAuth : AppAction()
    data class UpdateGlobalPassword(val oldPassword: String, val newPassword: String) : AppAction()
    data class SetBiometricEnabled(val enabled: Boolean) : AppAction()
    data class RenameFile(val path: String, val newName: String) : AppAction()
    data class BatchRenameFiles(
        val baseName: String, 
        val extension: String, 
        val padding: Int, 
        val startNumber: Int, 
        val isPrefix: Boolean, 
        val style: String
    ) : AppAction()
    data class BatchRenameMapped(val pathToNewName: List<Pair<String, String>>) : AppAction()
    object DeleteSelectedFiles : AppAction()
    data class LogRecentAction(val path: String, val action: String) : AppAction()
    object ClearRecentFiles : AppAction()
    data class RemoveRecentFile(val path: String) : AppAction()
    
    // Clipboard Operations
    data class SetClipboard(val action: String) : AppAction()
    object ClearClipboard : AppAction()
    data class PasteClipboard(val location: String) : AppAction()
    object TogglePastePause : AppAction()
    object CancelPaste : AppAction()
    
    // Extraction Operations
    data class ExtractZip(val sourcePath: String, val destPath: String) : AppAction()
    data class OpenArchive(val file: FileItem) : AppAction()
    object ClearArchiveFileToOpen : AppAction()
    object ToggleExtractPause : AppAction()
    object CancelExtract : AppAction()
    object ClearExtractResult : AppAction()
    
    // Haptics Settings
    data class ToggleHapticsMaster(val enabled: Boolean) : AppAction()
    data class ToggleHapticsOption(val key: String, val enabled: Boolean) : AppAction()
    
    // Auth & Permissions
    object RequestStorageAccess : AppAction()
    data class SetGoogleDriveAuthStatus(val isAuthenticated: Boolean, val email: String?) : AppAction()
    data class SetDrivePickedIds(val ids: List<String>) : AppAction()
    data class SetMegaAuthStatus(val isAuthenticated: Boolean, val email: String?, val password: String? = null) : AppAction()
    data class SetShowMegaPopup(val show: Boolean) : AppAction()
    data class SetDropboxAuthStatus(val isAuthenticated: Boolean, val email: String?) : AppAction()
    data class AutoRequestAccess(val path: String) : AppAction()
    object RequestShizukuAccess : AppAction()
    
    // SMB
    sealed class SmbAction : AppAction() {
        data class AddConnection(val connection: SmbConnection, val password: String) : SmbAction()
        data class Connect(val connectionId: String) : SmbAction()
        data class Disconnect(val connectionId: String) : SmbAction()
        data class NavigateTo(val path: String) : SmbAction()
        data class DeleteConnection(val connectionId: String) : SmbAction()
        object ConnectSucceeded : SmbAction()
        data class ConnectFailed(val error: SmbError) : SmbAction()
    }

    // FTP
    sealed class FtpAction : AppAction() {
        data class AddConnection(val connection: com.ripple.filemanager.data.ftp.FtpConnection, val password: String) : FtpAction()
        data class Connect(val connectionId: String) : FtpAction()
        data class Disconnect(val connectionId: String) : FtpAction()
        data class NavigateTo(val path: String) : FtpAction()
        data class DeleteConnection(val connectionId: String) : FtpAction()
    }

    // SFTP
    sealed class SftpAction : AppAction() {
        data class AddConnection(val connection: com.ripple.filemanager.data.sftp.SftpConnection, val password: String) : SftpAction()
        data class Connect(val connectionId: String) : SftpAction()
        data class Disconnect(val connectionId: String) : SftpAction()
        data class NavigateTo(val path: String) : SftpAction()
        data class DeleteConnection(val connectionId: String) : SftpAction()
    }

    // WebDAV / Nextcloud
    sealed class WebDavAction : AppAction() {
        data class AddConnection(val connection: com.ripple.filemanager.data.webdav.WebDavConnection, val password: String) : WebDavAction()
        data class Connect(val connectionId: String) : WebDavAction()
        data class Disconnect(val connectionId: String) : WebDavAction()
        data class NavigateTo(val path: String) : WebDavAction()
        data class DeleteConnection(val connectionId: String) : WebDavAction()
    }
    
    // Music Player Actions
    data class PlayAudio(val file: FileItem) : AppAction()
    object ToggleAudioPlayback : AppAction()
    data class SeekAudio(val position: Long) : AppAction()
    object StopAudio : AppAction()
    object PlayNextAudio : AppAction()
    object PlayPreviousAudio : AppAction()
    data class SetShowFullScreenPlayer(val show: Boolean) : AppAction()
    data class SetMiniPlayerAutoCloseSeconds(val seconds: Int) : AppAction()
    
    // Theme & Customization
    data class SetThemeMode(val mode: ThemeMode) : AppAction()
    data class SetDarkSurfaceStyle(val style: DarkSurfaceStyle) : AppAction()
    data class SetLanguage(val tag: String) : AppAction()
    data class SetThemeHue(val hue: Float) : AppAction()
    data class SetThemeLightnessOffset(val offset: Float) : AppAction()
    data class SetDynamicSystemTheme(val dynamic: Boolean) : AppAction()
    data class SetIconShape(val shape: com.ripple.filemanager.IconShapeType) : AppAction()
    data class SetFontStyle(val style: String) : AppAction()
    data class ToggleTextDecoration(val decoration: String) : AppAction()
    data class SetMainTextScale(val scale: Float) : AppAction()
    data class SetSubTextScale(val scale: Float) : AppAction()
    data class SetInvertText(val invert: Boolean) : AppAction()
    data class SetCornerRoundness(val roundness: Float) : AppAction()
    data class SetCornerSettings(
        val enabled: Boolean,
        val topStart: Float,
        val topEnd: Float,
        val bottomEnd: Float,
        val bottomStart: Float
    ) : AppAction()
    data class SetAutoHideNavBar(val enabled: Boolean) : AppAction()
    data class SetUiScale(val scale: Float) : AppAction()
    data class SetFolderIconShape(val shape: com.ripple.filemanager.ui.expressive.FolderIconShape) : AppAction()
    data class SetGridColumns(val columns: Int) : AppAction()
    data class SetGridCardScale(val scale: Float) : AppAction()
    data class SetFolderContainerStyle(val style: com.ripple.filemanager.FolderContainerStyle) : AppAction()
    data class SetSearchBarStyle(val style: com.ripple.filemanager.SearchBarStyle) : AppAction()
    data class SetCategoryCardStyle(val style: com.ripple.filemanager.CategoryCardStyle) : AppAction()
    data class SetStorageCardStyle(val style: com.ripple.filemanager.StorageCardStyle) : AppAction()
    data class SetStorageCardMetric(val metric: com.ripple.filemanager.StorageCardMetric) : AppAction()
    data class SetHomeCategoryLayout(val layout: List<com.ripple.filemanager.HomeCategoryLayoutItem>) : AppAction()
    object ResetHomeCategoryLayout : AppAction()
    data class SetSearchAllStorage(val allStorage: Boolean) : AppAction()
    data class SetListMode(val isList: Boolean) : AppAction()
    data class SetCustomAppName(val name: String) : AppAction()
    data class SetLauncherPreset(val preset: com.ripple.filemanager.data.LauncherPreset) : AppAction()

    // Cleaner Screen
    data class SetCleanerCategory(val category: String?) : AppAction()
    data class SelectAllCleanerFiles(val ids: List<Int>) : AppAction()
    object ClearCleanerSelection : AppAction()
    object DeleteSelectedCleanerFiles : AppAction()
    data class ToggleCleanerSelection(val id: Int) : AppAction()

    // General
    object Reload : AppAction()
    data class SetErrorMessage(val message: String?) : AppAction()
    data class LoadFileDetails(val path: String, val onLoaded: (FileDetails) -> Unit) : AppAction()
    
    // Bottom Navigation
    data class SelectNavTab(val tab: com.ripple.filemanager.NavTab) : AppAction()

    // Trash Screen Operations
    object RefreshTrash : AppAction()
    data class RestoreTrashFiles(val files: List<String>) : AppAction()
    data class PermanentlyDeleteTrashFiles(val files: List<String>) : AppAction()
    data class SetRecycleBinSettings(val enabled: Boolean, val retentionValue: Int, val retentionUnit: String) : AppAction()
    
    // File Organiser & On-Device AI Search
    data class SilentInstallApk(val path: String, val downgrade: Boolean, val forceUninstall: Boolean = false) : AppAction()
    data class BatchInstallApks(val paths: List<String>, val downgrade: Boolean, val silent: Boolean, val forceUninstall: Boolean = false) : AppAction()
    data class SetOrganiserPath(val category: String, val path: String) : AppAction()
    object OrganiseDownloads : AppAction()
    object ConfirmOrganiseDownloads : AppAction()
    object CancelOrganiseDownloads : AppAction()
    data class SetAiSearchSheetVisible(val visible: Boolean) : AppAction()
    data class RunAiSearch(val prompt: String) : AppAction()
    object ClearAiSearch : AppAction()
    
    // Viewers
    data class SetViewerPreference(val category: String, val preference: String) : AppAction()

    // Dual Pane
    object CycleDualPaneMode : AppAction()
    data class SetActivePane(val side: PaneSide) : AppAction()
    data class SetLocationForPane(val path: String, val folderName: String? = null) : AppAction()
    data class NavigateBackInPane(val side: PaneSide) : AppAction()
    data class TransferFileBetweenPanes(
        val sourceSide: PaneSide,
        val file: FileItem,
        val destinationSide: PaneSide,
        val mode: TransferMode,
        val conflictResolution: ConflictResolution? = null
    ) : AppAction()

    // Nearby Share (LocalSend Protocol v2)
    sealed class NearbyShareAction : AppAction() {
        data class ToggleReceive(val enabled: Boolean) : NearbyShareAction()
        data class StageFiles(val files: List<FileItem>) : NearbyShareAction()
        data class RemoveStagedFile(val file: FileItem) : NearbyShareAction()
        object ClearStagedFiles : NearbyShareAction()
        data class SendToPeer(val peer: com.ripple.filemanager.localsend.NearbyPeer) : NearbyShareAction()
        data class AcceptIncoming(val sessionId: String) : NearbyShareAction()
        data class DeclineIncoming(val sessionId: String) : NearbyShareAction()
        object CancelTransfer : NearbyShareAction()
        object DismissTransfer : NearbyShareAction()
        object DismissReceivedFilesPrompt : NearbyShareAction()
        data class SetDeviceName(val name: String) : NearbyShareAction()
        data class SetReceivePath(val path: String) : NearbyShareAction()
        data class SetAskBeforeReceiving(val ask: Boolean) : NearbyShareAction()
    }

    // Incoming System Shares
    data class SaveIncomingShare(val destinationPath: String) : AppAction()
    object DismissIncomingShare : AppAction()
    data class UpdateIncomingShareDestination(val destinationPath: String) : AppAction()

    // First-run Onboarding & Global Animations
    object CompleteOnboarding : AppAction()
    object ReopenOnboarding : AppAction()
    data class SetAnimationsEnabled(val enabled: Boolean) : AppAction()
}

enum class SmbError { AUTH_FAILED, HOST_UNREACHABLE, TIMEOUT, SHARE_NOT_FOUND, UNKNOWN }
enum class FtpError { AUTH_FAILED, HOST_UNREACHABLE, TIMEOUT, UNKNOWN }
enum class SftpError { AUTH_FAILED, HOST_UNREACHABLE, TIMEOUT, HOST_KEY_MISMATCH, UNKNOWN }
enum class WebDavError { AUTH_FAILED, NOT_FOUND, HOST_UNREACHABLE, UNKNOWN }
