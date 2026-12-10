package com.ripple.filemanager.ui.expressive

import android.content.Context
import android.os.Environment
import android.text.format.DateFormat
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import com.ripple.filemanager.AppAction
import com.ripple.filemanager.AppState
import com.ripple.filemanager.FileItem
import com.ripple.filemanager.R
import java.util.Date
import kotlin.math.cos
import kotlin.math.sin
import android.animation.ValueAnimator
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.ui.graphics.compositeOver
import com.ripple.filemanager.ui.formatSize
import com.ripple.filemanager.ui.theme.LocalAppFont
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private var hasPlayedStorageGaugeAnimationInSession = false

/**
 * Expressive Home Screen:
 * 1. Expressive Home Header (centered "Files", date line, menu & trash cookies, 56dp search pill with AI sparkle)
 * 2. Compact storage card (78dp 24-dot cookie gauge, free space, storage switcher, 8dp meter)
 * 3. Categories (SectionContainer with 4-column cookie tiles)
 * 4. Recent (SectionContainer with file rows, cookie icon, 3-dot menu)
 */
@Composable
fun ExpressiveHomeScreen(
    state: AppState,
    onAction: (AppAction) -> Unit,
    onMenuClick: () -> Unit,
    onTrashClick: () -> Unit,
    onOrganiseClick: () -> Unit,
    onFileClick: (FileItem) -> Unit,
    onFileMenuClick: (FileItem) -> Unit,
    onOpenNewConnection: () -> Unit = {},
    onSwipeToBrowse: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    SideEffect {
        com.ripple.filemanager.ui.TabSwitchLatencyTracker.onHomeCompose(state.recentFiles.size)
    }
    val colors = ExpressiveTheme.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    var showStorageSheet by remember { mutableStateOf(false) }
    var showClearRecentsConfirm by remember { mutableStateOf(false) }

    val currentOnSwipeToBrowse by androidx.compose.runtime.rememberUpdatedState(onSwipeToBrowse)
    val density = LocalDensity.current
    val swipeThreshold = with(density) { 60.dp.toPx() }
    var homeListCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var storageCardCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val swipeModifier = if (state.query.isEmpty() && onSwipeToBrowse != null) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val listCoords = homeListCoords
                val cardCoords = storageCardCoords
                val startedInStorageCard = if (listCoords?.isAttached == true && cardCoords?.isAttached == true) {
                    runCatching { listCoords.localBoundingBoxOf(cardCoords, clipBounds = false).contains(down.position) }.getOrDefault(false)
                } else {
                    false
                }
                if (startedInStorageCard) {
                    return@awaitEachGesture
                }
                var totalDragX = 0f
                var totalDragY = 0f
                var hasTriggered = false
                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull() ?: break
                    if (!change.pressed) break
                    val deltaX = change.position.x - change.previousPosition.x
                    val deltaY = change.position.y - change.previousPosition.y
                    totalDragX += deltaX
                    totalDragY += deltaY
                    // If vertical drag dominates, don't trigger horizontal swipe to browse
                    if (kotlin.math.abs(totalDragY) > kotlin.math.abs(totalDragX) * 1.5f && kotlin.math.abs(totalDragY) > 30f) {
                        break
                    }
                    // Swiping right is ignored on home
                    if (totalDragX > 20f) {
                        break
                    }
                    if (!hasTriggered && totalDragX <= -swipeThreshold && -totalDragX > kotlin.math.abs(totalDragY)) {
                        hasTriggered = true
                        currentOnSwipeToBrowse?.invoke()
                        break
                    }
                }
            }
        }
    } else Modifier

    val reduced = ExpressiveMotion.isReducedMotion()
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { homeListCoords = it }
            .then(swipeModifier)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(bottom = 130.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
    ) {
        // 1. Home Header
        item(key = "header") {
            ExpressiveHomeHeader(
                query = state.query,
                onQueryChange = { onAction(AppAction.SetQuery(it)) },
                onMenuClick = onMenuClick,
                onTrashClick = onTrashClick,
                onAiSearchClick = { onAction(AppAction.SetAiSearchSheetVisible(true)) }
            )
        }

        // 2. Compact Storage Card (shown when not searching)
        if (state.query.isEmpty()) {
            item(key = "storage_card") {
                ExpressiveStorageCard(
                    state = state,
                    onOpenStorageSwitcher = { showStorageSheet = true },
                    onAction = onAction,
                    modifier = Modifier
                        .onGloballyPositioned { storageCardCoords = it }
                        .animateItem(
                            fadeInSpec = if (reduced) snap() else ExpressiveMotion.FastTween,
                            fadeOutSpec = if (reduced) snap() else ExpressiveMotion.FadeTween,
                            placementSpec = if (reduced) snap() else ExpressiveMotion.IntOffsetSpringSpec
                        )
                )
            }

            // 3. Categories Grid
            if (state.homeCategoryLayout.any { it.visible }) {
                item(key = "categories") {
                    ExpressiveCategoriesSection(
                        state = state,
                        onAction = onAction,
                        modifier = Modifier.animateItem(
                            fadeInSpec = if (reduced) snap() else ExpressiveMotion.FastTween,
                            fadeOutSpec = if (reduced) snap() else ExpressiveMotion.FadeTween,
                            placementSpec = if (reduced) snap() else ExpressiveMotion.IntOffsetSpringSpec
                        )
                    )
                }
            }
        }

        // 4. Section Title (Search results vs Recent files)
        val showFilesSection = state.query.isNotEmpty() || state.showRecentFiles
        if (showFilesSection) {
        item(key = "files_title") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem(
                        placementSpec = if (reduced) snap() else ExpressiveMotion.IntOffsetSpringSpec
                    )
                    .padding(end = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.query.isNotEmpty()) "Search results (${state.files.size})" else "Recent files",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = LocalAppFont.current,
                    letterSpacing = (-0.5).sp,
                    color = colors.text
                )
                AnimatedVisibility(
                    visible = state.query.isEmpty() && state.recentFiles.isNotEmpty(),
                    enter = ExpressiveMotion.popEnter(reduced),
                    exit = ExpressiveMotion.popExit(reduced)
                ) {
                    val clearInteraction = remember { MutableInteractionSource() }
                    FilledTonalButton(
                        onClick = { showClearRecentsConfirm = true },
                        interactionSource = clearInteraction,
                        modifier = Modifier
                            .height(40.dp)
                            .pressScale(pressedScale = 0.94f, interactionSource = clearInteraction),
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.container,
                            contentColor = colors.accent
                        )
                    ) {
                        Text(
                            text = "Clear all",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = LocalAppFont.current,
                            color = colors.accent
                        )
                    }
                }
            }
        }

        if (state.aiSearchBadges.isNotEmpty()) {
            item(key = "ai_badges") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(
                            placementSpec = if (reduced) snap() else ExpressiveMotion.IntOffsetSpringSpec,
                            fadeInSpec = if (reduced) snap() else ExpressiveMotion.FastTween,
                            fadeOutSpec = if (reduced) snap() else ExpressiveMotion.FadeTween
                        )
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    state.aiSearchBadges.forEach { badge ->
                        ExpressiveChip(
                            label = badge,
                            selected = true,
                            icon = Icons.Default.AutoAwesome,
                            onClick = { onAction(AppAction.SetAiSearchSheetVisible(true)) }
                        )
                    }
                    ExpressiveChip(
                        label = "Clear AI",
                        selected = false,
                        icon = Icons.Default.Close,
                        onClick = { onAction(AppAction.ClearAiSearch) }
                    )
                }
            }
        }

        // 5. Section Container with rows
        item(key = "files_container") {
            val containerAnimMod = Modifier.animateItem(
                placementSpec = if (reduced) snap() else ExpressiveMotion.IntOffsetSpringSpec
            )
            val displayedFiles = if (state.query.isNotEmpty()) {
                state.files
            } else {
                val pool = state.recentFiles.filter {
                    (state.showHiddenFiles || !it.isHidden) &&
                    !com.ripple.filemanager.vault.VaultManager.isVaultFileOrPath(context, it.path)
                }
                pool.take(10)
            }

            if (displayedFiles.isEmpty()) {
                if (!state.hasStoragePermission && state.query.isEmpty()) {
                    SectionContainer {
                        InnerCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CookieIcon(
                                    icon = Icons.Outlined.FolderShared,
                                    bgColor = ExpressiveTokens.PastelCoral,
                                    size = 52.dp,
                                    lobes = 8
                                )
                                Text(
                                    text = stringResource(R.string.permission_dialog_title),
                                    fontSize = 16.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                    color = colors.text,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = stringResource(R.string.permission_dialog_message),
                                    fontSize = 13.sp,
                                    color = colors.muted,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = { onAction(AppAction.RequestStorageAccess) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.ink
                                    )
                                ) {
                                    Text(stringResource(R.string.permission_grant_access), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                } else {
                    SectionContainer {
                        InnerCard {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (state.query.isNotEmpty()) {
                                        stringResource(R.string.no_files_found_query, state.query)
                                    } else {
                                        stringResource(R.string.no_recent_files)
                                    },
                                    fontSize = 14.sp,
                                    color = colors.muted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = containerAnimMod.animateContentSize(
                        animationSpec = if (reduced) snap() else ExpressiveMotion.IntSizeSpringSpec
                    ),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    displayedFiles.forEachIndexed { index, file ->
                        key(file.id) {
                            ExpressiveRecentFileRow(
                                file = file,
                                isSelected = state.selectedFiles.contains(file.id),
                                onSelect = { onAction(AppAction.ToggleSelection(file.id)) },
                                onClick = { onFileClick(file) },
                                onMenuClick = { onFileMenuClick(file) },
                                onRemoveClick = if (state.query.isEmpty()) {
                                    { onAction(AppAction.RemoveRecentFile(file.path)) }
                                } else null,
                                containerShape = recentGroupShape(index, displayedFiles.size),
                                containerColor = colors.container
                            )
                        }
                    }
                }
            }
        }
        } else if (!state.hasStoragePermission && state.query.isEmpty()) {
            item(key = "storage_permission_prompt") {
                SectionContainer {
                    InnerCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CookieIcon(
                                icon = Icons.Outlined.FolderShared,
                                bgColor = ExpressiveTokens.PastelCoral,
                                size = 52.dp,
                                lobes = 8
                            )
                            Text(
                                text = stringResource(R.string.permission_dialog_title),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.text,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.permission_dialog_message),
                                fontSize = 13.sp,
                                color = colors.muted,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { onAction(AppAction.RequestStorageAccess) },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent,
                                    contentColor = colors.ink
                                )
                            ) {
                                Text(stringResource(R.string.permission_grant_access), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Clear Recent History Confirmation Sheet
    if (showClearRecentsConfirm) {
        ExpressiveConfirmationSheet(
            title = "Clear recent history",
            subtitle = "This will remove all files from your recently viewed history. Your original files will not be deleted.",
            confirmLabel = "Clear",
            cancelLabel = "Cancel",
            onConfirm = {
                showClearRecentsConfirm = false
                onAction(AppAction.ClearRecentFiles)
            },
            onDismissRequest = { showClearRecentsConfirm = false }
        )
    }

    // Storage Switcher Bottom Sheet
    if (showStorageSheet) {
        val currentStId = com.ripple.filemanager.getStorageIdForLocation(
            state.location,
            state.sdCardPath,
            state.googleDriveAccountEmail,
            state.megaAccountEmail,
            state.otgStorages
        )
        StorageSwitcherBottomSheet(
            state = state,
            currentStorageId = currentStId,
            onDismissRequest = { showStorageSheet = false },
            onSelectStorage = { stId, location ->
                onAction(AppAction.SwitchToStorage(stId, location))
                showStorageSheet = false
            },
            onAddConnection = {
                showStorageSheet = false
                onOpenNewConnection()
            },
            onLogoutStorage = { storage ->
                when {
                    storage.id == "drive" || storage.id.startsWith("drive_") -> {
                        val email = if (storage.id.startsWith("drive_")) storage.id.removePrefix("drive_") else state.googleDriveAccountEmail
                        onAction(AppAction.SetGoogleDriveAuthStatus(false, email))
                    }
                    storage.id == "mega" || storage.id.startsWith("mega_") -> {
                        val email = if (storage.id.startsWith("mega_")) storage.id.removePrefix("mega_") else state.megaAccountEmail
                        onAction(AppAction.SetMegaAuthStatus(false, email, null))
                    }
                    storage.id == "dropbox" -> {
                        onAction(AppAction.SetDropboxAuthStatus(false, null))
                    }
                    storage.id.startsWith("smb_") -> {
                        val smbId = storage.id.removePrefix("smb_")
                        onAction(AppAction.SmbAction.DeleteConnection(smbId))
                        onAction(AppAction.SmbAction.Disconnect(smbId))
                    }
                    storage.id.startsWith("ftp_") -> {
                        val ftpId = storage.id.removePrefix("ftp_")
                        onAction(AppAction.FtpAction.DeleteConnection(ftpId))
                        onAction(AppAction.FtpAction.Disconnect(ftpId))
                    }
                    storage.id.startsWith("sftp_") -> {
                        val sftpId = storage.id.removePrefix("sftp_")
                        onAction(AppAction.SftpAction.DeleteConnection(sftpId))
                        onAction(AppAction.SftpAction.Disconnect(sftpId))
                    }
                    storage.id.startsWith("webdav_") || storage.id.startsWith("nextcloud_") -> {
                        val webdavId = storage.id.substringAfter("_")
                        onAction(AppAction.WebDavAction.DeleteConnection(webdavId))
                        onAction(AppAction.WebDavAction.Disconnect(webdavId))
                    }
                }
                val internalRoot = Environment.getExternalStorageDirectory().absolutePath
                onAction(AppAction.SwitchToStorage("internal", internalRoot))
                showStorageSheet = false
            }
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════
// HOME HEADER
// ═══════════════════════════════════════════════════════════════════════

@Composable
fun ExpressiveHomeHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    onMenuClick: () -> Unit,
    onTrashClick: () -> Unit,
    onAiSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val currentDateStr = remember {
        DateFormat.format("EEEE, MMM d", Date()).toString()
    }
    val scale = (LocalCornerRoundness.current * 2).coerceIn(0f, 2f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeHeaderButton(
                icon = Icons.Default.Menu,
                description = "Open menu",
                shape = cornerShape(18f),
                tint = colors.text,
                onClick = onMenuClick
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name_brand),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = LocalAppFont.current,
                    letterSpacing = (-1).sp,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = currentDateStr,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = LocalAppFont.current,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            HomeHeaderButton(
                icon = Icons.Outlined.Delete,
                description = "Open trash",
                shape = roundShape(),
                tint = colors.accent,
                onClick = onTrashClick
            )
        }

        // Search bar following active SearchBarStyle and corner radius settings
        ExpressiveSearchBar(
            query = query,
            onQueryChange = onQueryChange,
            placeholder = stringResource(R.string.search_files_hint),
            onAiSearchClick = onAiSearchClick,
            height = 60.dp
        )
    }
}

@Composable
private fun HomeHeaderButton(
    icon: ImageVector,
    description: String,
    shape: Shape,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(52.dp)
            .pressScale(pressedScale = 0.92f, interactionSource = interactionSource)
            .clip(shape)
            .background(colors.container)
            .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════
// CONNECTED STORAGES
// ═══════════════════════════════════════════════════════════════════════

data class ConnectedStorageItem(
    val id: String,
    val name: String,
    val detail: String,
    val totalGb: Float,
    val freeGb: Float,
    val location: String,
    val icon: ImageVector,
    val category: String,
    val gaugeColor: Color
)

fun getConnectedStorages(state: AppState): List<ConnectedStorageItem> {
    val items = mutableListOf<ConnectedStorageItem>()
    val rootPath = Environment.getExternalStorageDirectory().absolutePath

    // 1. Internal storage (always present)
    items.add(
        ConnectedStorageItem(
            id = "internal",
            name = "Internal storage",
            detail = "%.1f GB free".format(state.storageFreeGb),
            totalGb = state.storageTotalGb.coerceAtLeast(1f),
            freeGb = state.storageFreeGb.coerceAtLeast(0f),
            location = rootPath,
            icon = Icons.Outlined.PhoneAndroid,
            category = "large",
            gaugeColor = ExpressiveTokens.PastelPeach
        )
    )

    // 2. SD Card (if present)
    val sdLoc = state.sdCardPath ?: "sd"
    if (state.sdCardStorageTotalGb > 0f || (state.sdCardPath != null && state.sdCardPath != "sd")) {
        items.add(
            ConnectedStorageItem(
                id = "sd",
                name = "SD Card",
                detail = "%.1f GB free".format(state.sdCardStorageFreeGb),
                totalGb = state.sdCardStorageTotalGb.coerceAtLeast(0.1f),
                freeGb = state.sdCardStorageFreeGb.coerceAtLeast(0f),
                location = sdLoc,
                icon = Icons.Outlined.SdCard,
                category = "large",
                gaugeColor = ExpressiveTokens.PastelSand
            )
        )
    }

    // 2b. USB OTG Drives (if present)
    state.otgStorages.forEach { otg ->
        items.add(
            ConnectedStorageItem(
                id = otg.id,
                name = otg.label,
                detail = "%.1f GB free".format(otg.freeGb),
                totalGb = otg.totalGb.coerceAtLeast(0.1f),
                freeGb = otg.freeGb.coerceAtLeast(0f),
                location = otg.path,
                icon = Icons.Outlined.Usb,
                category = "large",
                gaugeColor = ExpressiveTokens.PastelTeal
            )
        )
    }

    // 3. Google Drive (if authenticated)
    if (state.googleDriveAccounts.isNotEmpty()) {
        state.googleDriveAccounts.forEach { email ->
            val driveTotal = if (state.driveStorageTotalBytes > 0L) {
                state.driveStorageTotalBytes.toFloat() / (1024f * 1024f * 1024f)
            } else {
                15f
            }
            val driveFree = if (state.driveStorageTotalBytes > 0L) {
                state.driveStorageFreeBytes.toFloat() / (1024f * 1024f * 1024f)
            } else {
                15f
            }
            items.add(
                ConnectedStorageItem(
                    id = "drive_$email",
                    name = "Google Drive",
                    detail = email,
                    totalGb = driveTotal,
                    freeGb = driveFree,
                    location = "drive:$email",
                    icon = Icons.Outlined.Cloud,
                    category = "docs",
                    gaugeColor = ExpressiveTokens.PastelSky
                )
            )
        }
    } else if (state.isGoogleDriveAuthenticated) {
        val driveTotal = if (state.driveStorageTotalBytes > 0L) {
            state.driveStorageTotalBytes.toFloat() / (1024f * 1024f * 1024f)
        } else {
            15f
        }
        val driveFree = if (state.driveStorageTotalBytes > 0L) {
            state.driveStorageFreeBytes.toFloat() / (1024f * 1024f * 1024f)
        } else {
            15f
        }
        items.add(
            ConnectedStorageItem(
                id = "drive",
                name = "Google Drive",
                detail = state.googleDriveAccountEmail ?: "Connected",
                totalGb = driveTotal,
                freeGb = driveFree,
                location = "drive",
                icon = Icons.Outlined.Cloud,
                category = "docs",
                gaugeColor = ExpressiveTokens.PastelSky
            )
        )
    }

    // 4. Mega (if authenticated)
    if (state.megaAccounts.isNotEmpty()) {
        state.megaAccounts.forEach { acc ->
            items.add(
                ConnectedStorageItem(
                    id = "mega_${acc.email}",
                    name = "Mega",
                    detail = acc.email,
                    totalGb = 20f,
                    freeGb = 20f,
                    location = "mega:${acc.email}",
                    icon = Icons.Outlined.Cloud,
                    category = "archives",
                    gaugeColor = ExpressiveTokens.PastelRose
                )
            )
        }
    } else if (state.isMegaAuthenticated) {
        items.add(
            ConnectedStorageItem(
                id = "mega",
                name = "Mega",
                detail = state.megaAccountEmail ?: "Connected",
                totalGb = 20f,
                freeGb = 20f,
                location = "mega",
                icon = Icons.Outlined.Cloud,
                category = "archives",
                gaugeColor = ExpressiveTokens.PastelRose
            )
        )
    }

    // 5. Dropbox (if authenticated)
    if (state.isDropboxAuthenticated) {
        items.add(
            ConnectedStorageItem(
                id = "dropbox",
                name = "Dropbox",
                detail = state.dropboxAccountEmail ?: "Connected",
                totalGb = 2f,
                freeGb = 2f,
                location = "dropbox",
                icon = Icons.Outlined.Cloud,
                category = "videos",
                gaugeColor = ExpressiveTokens.PastelCoral
            )
        )
    }

    // 6. SMB (Home NAS / local shares)
    state.smbState.savedConnections.forEach { conn ->
        items.add(
            ConnectedStorageItem(
                id = "smb_${conn.id}",
                name = conn.displayName.ifBlank { conn.host },
                detail = "SMB · ${conn.host}",
                totalGb = 0f,
                freeGb = 0f,
                location = "smb_${conn.id}:/",
                icon = Icons.Outlined.Dns,
                category = "large",
                gaugeColor = ExpressiveTokens.PastelTeal
            )
        )
    }

    // 7. FTP
    state.ftpState.savedConnections.forEach { conn ->
        items.add(
            ConnectedStorageItem(
                id = "ftp_${conn.id}",
                name = conn.displayName.ifBlank { conn.host },
                detail = "FTP · ${conn.host}",
                totalGb = 0f,
                freeGb = 0f,
                location = "ftp_${conn.id}:/",
                icon = Icons.Outlined.FolderShared,
                category = "audio",
                gaugeColor = ExpressiveTokens.PastelLilac
            )
        )
    }

    // 8. SFTP
    state.sftpState.savedConnections.forEach { conn ->
        items.add(
            ConnectedStorageItem(
                id = "sftp_${conn.id}",
                name = conn.displayName.ifBlank { conn.host },
                detail = "SFTP · ${conn.host}",
                totalGb = 0f,
                freeGb = 0f,
                location = "sftp_${conn.id}:/",
                icon = Icons.Outlined.Security,
                category = "apps",
                gaugeColor = ExpressiveTokens.PastelSky
            )
        )
    }

    // 9. WebDAV / Nextcloud
    state.webDavState.savedConnections.forEach { conn ->
        val prefix = if (conn.isNextcloud) "nextcloud" else "webdav"
        items.add(
            ConnectedStorageItem(
                id = "${prefix}_${conn.id}",
                name = conn.displayName.ifBlank { if (conn.isNextcloud) "Nextcloud" else "WebDAV" },
                detail = if (conn.isNextcloud) "Nextcloud · ${conn.serverUrl}" else "WebDAV · ${conn.serverUrl}",
                totalGb = 0f,
                freeGb = 0f,
                location = "${prefix}_${conn.id}:/",
                icon = Icons.Outlined.CloudSync,
                category = "downloads",
                gaugeColor = ExpressiveTokens.PastelSand
            )
        )
    }

    return items
}

// ═══════════════════════════════════════════════════════════════════════
// COMPACT STORAGE CARD & CAROUSEL
// ═══════════════════════════════════════════════════════════════════════

@Composable
fun ExpressiveStorageCard(
    state: AppState,
    onOpenStorageSwitcher: () -> Unit,
    modifier: Modifier = Modifier,
    onAction: (AppAction) -> Unit = {}
) {
    val colors = ExpressiveTheme.colors
    val storages = remember(state) { getConnectedStorages(state) }
    val pagerState = rememberPagerState(pageCount = { storages.size })
    val coroutineScope = rememberCoroutineScope()
    val reduced = ExpressiveMotion.isReducedMotion()
    val animEnabled = !reduced && remember { ValueAnimator.getDurationScale() > 0f }

    // Auto-advance every 5 seconds when >1 storage and not being actively touched/dragged
    if (storages.size > 1 && animEnabled) {
        LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress) {
            if (!pagerState.isScrollInProgress) {
                delay(5000)
                val nextPage = (pagerState.currentPage + 1) % storages.size
                pagerState.animateScrollToPage(
                    page = nextPage,
                    animationSpec = if (reduced) androidx.compose.animation.core.snap() else ExpressiveMotion.SpringSpec
                )
            }
        }
    }

    val storageStyle = LocalStorageCardStyle.current
    val storageMetric = LocalStorageCardMetric.current
    val showUsedPrimary = storageMetric == com.ripple.filemanager.StorageCardMetric.USED
    val heroScale = (LocalCornerRoundness.current * 2).coerceIn(0f, 2f)
    val heroShape = RoundedCornerShape(
        topStart = (40f * cornerScale(0)).dp,
        topEnd = (40f * cornerScale(1)).dp,
        bottomEnd = (40f * cornerScale(2)).dp,
        bottomStart = (12f * cornerScale(3)).dp
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth()
            ) { pageIndex ->
                val storage = storages.getOrElse(pageIndex) { storages[0] }
                val totalGb = storage.totalGb.coerceAtLeast(0.1f)
                val freeGb = storage.freeGb.coerceAtLeast(0f)
                val usedGb = (totalGb - freeGb).coerceAtLeast(0f)
                val usedPercent = ((usedGb / totalGb) * 100).toInt().coerceIn(0, 100)

                val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction).let { kotlin.math.abs(it) }
                val cardModifier = if (reduced) {
                    Modifier
                } else {
                    Modifier.graphicsLayer {
                        val scale = 1f - (pageOffset * 0.05f).coerceIn(0f, 0.05f)
                        val alpha = 1f - (pageOffset * 0.35f).coerceIn(0f, 0.35f)
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
                }

                val cardInteraction = remember { MutableInteractionSource() }
                val onStorageClick = {
                    val stId = com.ripple.filemanager.getStorageIdForLocation(
                        storage.location,
                        state.sdCardPath,
                        state.googleDriveAccountEmail,
                        state.megaAccountEmail,
                        state.otgStorages
                    )
                    onAction(AppAction.SwitchToStorage(stId, storage.location))
                }

                AnimatedContent(
                    targetState = storageStyle,
                    transitionSpec = {
                        if (reduced) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn(ExpressiveMotion.FastTween) togetherWith fadeOut(ExpressiveMotion.FadeTween)
                        }
                    },
                    label = "home_storage_card_style"
                ) { activeStyle ->
                if (activeStyle != com.ripple.filemanager.StorageCardStyle.CLASSIC) {
                    val cleaner = if (storage.id == "internal") state.cleanerData else null
                    val rawTotalGb = storage.totalGb.coerceAtLeast(0f)
                    val rawFreeGb = storage.freeGb.coerceAtLeast(0f)
                    val rawUsedGb = (rawTotalGb - rawFreeGb).coerceAtLeast(0f)
                    val segments = if (cleaner != null && cleaner.totalStorageBytes > 0L) {
                        val totalBytesF = cleaner.totalStorageBytes.toFloat().coerceAtLeast(1f)
                        val categoryEntries = listOf(
                            Triple("Images", cleaner.images.totalSizeBytes, ExpressiveTokens.PastelCoral),
                            Triple("Videos", cleaner.videos.totalSizeBytes, ExpressiveTokens.PastelRose),
                            Triple("Audio", cleaner.audio.totalSizeBytes, ExpressiveTokens.PastelViolet),
                            Triple("Docs", cleaner.documents.totalSizeBytes, ExpressiveTokens.PastelSky),
                            Triple("Apps", cleaner.apps.totalSizeBytes, ExpressiveTokens.PastelSage),
                            Triple("Archives", cleaner.archives.totalSizeBytes, ExpressiveTokens.PastelLilac)
                        )
                        val knownBytes = categoryEntries.sumOf { it.second }
                        val usedTotalBytes = (cleaner.totalStorageBytes - cleaner.freeStorageBytes).coerceAtLeast(0L)
                        val otherBytes = (usedTotalBytes - knownBytes).coerceAtLeast(0L)
                        val combined = if (otherBytes > 0L) {
                            categoryEntries + Triple("Other", otherBytes, colors.accent.copy(alpha = 0.72f))
                        } else {
                            categoryEntries
                        }
                        combined.filter { it.second > 0L }.map { (label, bytes, segColor) ->
                            StorageSegment(
                                label = label,
                                sizeLabel = formatSize(bytes).replace(".00", ""),
                                fraction = (bytes.toFloat() / totalBytesF).coerceIn(0f, 1f),
                                color = segColor
                            )
                        }
                    } else {
                        emptyList()
                    }
                    val info = StorageInfo(
                        freeGb = rawFreeGb,
                        usedGb = rawUsedGb,
                        totalGb = rawTotalGb,
                        segments = segments,
                        title = storage.name,
                        icon = storage.icon,
                        accentColor = storage.gaugeColor,
                        showUsedAsPrimary = showUsedPrimary
                    )
                    StorageCard(
                        info = info,
                        style = activeStyle,
                        modifier = cardModifier,
                        onSwitcherClick = onOpenStorageSwitcher,
                        endInset = if (storages.size > 1) 36.dp else 0.dp,
                        onClick = onStorageClick
                    )
                } else {
                Box(
                    modifier = cardModifier
                        .fillMaxWidth()
                        .pressScale(pressedScale = 0.98f, interactionSource = cardInteraction)
                        .clip(heroShape)
                        .background(colors.card)
                        .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), heroShape)
                        .clickable(
                            interactionSource = cardInteraction,
                            indication = LocalIndication.current,
                            onClick = onStorageClick
                        )
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left: 104dp Cookie Gauge with 24 dots
                        StorageDotsGauge(
                            usedPercent = usedPercent,
                            gaugeColor = storage.gaugeColor,
                            modifier = Modifier.size(104.dp),
                            percentTextSize = 26.sp
                        )

                        Spacer(modifier = Modifier.width(16.dp))

                        // Right: Big thin free/used number + pill, tappable storage name line, 8dp meter
                        Column(modifier = Modifier.weight(1f)) {
                            val primaryValue = if (showUsedPrimary) usedGb else freeGb
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "%.1f".format(primaryValue),
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = LocalAppFont.current,
                                    style = TextStyle(fontFeatureSettings = "tnum", letterSpacing = (-1.2).sp),
                                    color = colors.text
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.sand)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (showUsedPrimary) "GB used" else stringResource(R.string.storage_gb_free),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = LocalAppFont.current,
                                        color = colors.ink
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // Tappable storage name line: "<storage name> · X of Y GB ▾"
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onOpenStorageSwitcher)
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (showUsedPrimary) {
                                        "${storage.name} · %.1f free of %.1f GB".format(freeGb, totalGb)
                                    } else {
                                        stringResource(
                                            R.string.used_of_storage,
                                            storage.name,
                                            "%.1f".format(usedGb),
                                            "%.1f".format(totalGb)
                                        )
                                    },
                                    fontSize = 12.sp,
                                    fontFamily = LocalAppFont.current,
                                    color = colors.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = stringResource(R.string.switch_storage),
                                    tint = colors.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            val cleaner = if (storage.id == "internal") state.cleanerData else null
                            if (cleaner != null && cleaner.totalStorageBytes > 0L) {
                                val totalBytesF = cleaner.totalStorageBytes.toFloat().coerceAtLeast(1f)
                                val segments = listOf(
                                    cleaner.images.totalSizeBytes to ExpressiveTokens.PastelLilac,
                                    cleaner.videos.totalSizeBytes to ExpressiveTokens.PastelPeach,
                                    cleaner.audio.totalSizeBytes to ExpressiveTokens.categoryPastel("audio"),
                                    cleaner.documents.totalSizeBytes to ExpressiveTokens.PastelSky,
                                    cleaner.apps.totalSizeBytes to ExpressiveTokens.PastelSage
                                ).filter { it.first > 0L }
                                val trackedBytes = segments.sumOf { it.first }
                                val usedTotalBytes = (cleaner.totalStorageBytes - cleaner.freeStorageBytes).coerceAtLeast(0L)
                                val otherBytes = (usedTotalBytes - trackedBytes).coerceAtLeast(0L)
                                val allSegments = if (otherBytes > 0L) {
                                    segments + (otherBytes to colors.accent.copy(alpha = 0.72f))
                                } else {
                                    segments
                                }
                                val freeWeight = (cleaner.freeStorageBytes / totalBytesF).coerceAtLeast(0.02f)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(12.dp)
                                        .clip(CircleShape)
                                        .background(colors.insetCard),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    allSegments.forEach { (bytes, segColor) ->
                                        val frac = (bytes / totalBytesF).coerceAtLeast(0.015f)
                                        Box(
                                            modifier = Modifier
                                                .weight(frac)
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(segColor)
                                        )
                                    }
                                    if (freeWeight > 0.01f) {
                                        Spacer(modifier = Modifier.weight(freeWeight))
                                    }
                                }
                            } else {
                                // M3 Expressive Wavy Storage Progress Meter
                                ExpressiveWavyLinearProgress(
                                    progress = (usedPercent / 100f).coerceIn(0.02f, 1f),
                                    activeColor = colors.accent,
                                    trackColor = colors.insetCard,
                                    strokeWidth = 6.dp,
                                    waveAmplitude = 3.dp,
                                    wavelength = 24.dp
                                )
                            }
                        }

                        // If user has >=1 connected cloud storages, add space for chevron button
                        if (storages.size > 1) {
                            Spacer(modifier = Modifier.width(36.dp))
                        }
                    }
                }
                }
                }
            }

            // If user has >=1 connected cloud storage, show subtle right chevron affordance on right edge
            if (storages.size > 1) {
                CookieIconButton(
                    onClick = {
                        coroutineScope.launch {
                            val next = (pagerState.currentPage + 1) % storages.size
                            pagerState.animateScrollToPage(
                                page = next,
                                animationSpec = if (reduced) androidx.compose.animation.core.snap() else ExpressiveMotion.SpringSpec
                            )
                        }
                    },
                    icon = Icons.Default.ChevronRight,
                    bgColor = colors.card,
                    iconTint = colors.muted,
                    description = "Next storage",
                    size = 32.dp,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp)
                )
            }
        }

        // Page indicator dots centered below card (if > 1 storage)
        if (storages.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                storages.indices.forEach { index ->
                    val isActive = index == pagerState.currentPage
                    val dotWidth by animateDpAsState(
                        targetValue = if (isActive) 14.dp else 6.dp,
                        animationSpec = if (reduced) androidx.compose.animation.core.snap() else ExpressiveMotion.DpSpringSpec,
                        label = "dot_width"
                    )
                    val dotColor by androidx.compose.animation.animateColorAsState(
                        targetValue = if (isActive) colors.accent else colors.muted.copy(alpha = 0.35f),
                        animationSpec = if (reduced) androidx.compose.animation.core.snap() else ExpressiveMotion.ColorTween,
                        label = "dot_color"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }
    }
}

/**
 * 78dp Cookie Gauge with 24 dots around perimeter.
 * Pop in sequentially on first load only (single session).
 */
@Composable
fun StorageDotsGauge(
    usedPercent: Int,
    modifier: Modifier = Modifier,
    gaugeColor: Color = ExpressiveTokens.PastelPeach,
    percentTextSize: TextUnit = 15.sp
) {
    val colors = ExpressiveTheme.colors
    val totalDots = 24
    val usedDots = ((usedPercent / 100f) * totalDots).toInt().coerceIn(0, totalDots)
    val peachShape = rememberIconShape(lobes = 10, amplitude = 0.08f)
    val reduced = ExpressiveMotion.isReducedMotion()

    // Sequential pop-in animation on first load (single session)
    val animFraction = remember {
        Animatable(if (hasPlayedStorageGaugeAnimationInSession || reduced) 1f else 0f)
    }
    LaunchedEffect(Unit) {
        if (!hasPlayedStorageGaugeAnimationInSession && !reduced) {
            hasPlayedStorageGaugeAnimationInSession = true
            animFraction.animateTo(1f, animationSpec = tween(600))
        }
    }

    Box(
        modifier = modifier
            .clip(peachShape)
            .background(gaugeColor),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val currentVisibleDots = (totalDots * animFraction.value).toInt()
            val dotSize = radius * 0.076f

            for (i in 0 until totalDots) {
                if (i > currentVisibleDots) continue

                // Start from top (-90 degrees) and go clockwise
                val angle = (-Math.PI / 2 + (i.toDouble() / totalDots) * 2 * Math.PI).toFloat()
                val dotRadius = radius * 0.82f
                val dx = center.x + dotRadius * cos(angle)
                val dy = center.y + dotRadius * sin(angle)

                val isUsed = i < usedDots
                val dotColor = if (isUsed) {
                    ExpressiveTokens.DarkInk
                } else {
                    ExpressiveTokens.DarkInk.copy(alpha = 0.28f)
                }

                drawCircle(
                    color = dotColor,
                    radius = dotSize,
                    center = Offset(dx, dy)
                )
            }
        }

        // Used percent in the center
        Text(
            text = "$usedPercent%",
            fontSize = percentTextSize,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            color = ExpressiveTokens.DarkInk
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════
// CATEGORIES SECTION
// ═══════════════════════════════════════════════════════════════════════

@Composable
fun ExpressiveCategoriesSection(
    state: AppState,
    onAction: (AppAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = remember {
        listOf(
            CategoryItem(R.string.cat_images, Icons.Outlined.Image, "images", "image"),
            CategoryItem(R.string.cat_videos, Icons.Outlined.VideoFile, "videos", "video"),
            CategoryItem(R.string.cat_audio, Icons.Outlined.AudioFile, "audio", "audio"),
            CategoryItem(R.string.cat_docs, Icons.Outlined.Description, "docs", "doc"),
            CategoryItem(R.string.cat_apps, Icons.Outlined.Apps, "apps", "apk"),
            CategoryItem(R.string.cat_downloads, Icons.Outlined.Download, "downloads", "download"),
            CategoryItem(R.string.cat_archives, Icons.Outlined.Archive, "archives", "archive"),
            CategoryItem(R.string.cat_large, Icons.Outlined.Storage, "large", "large")
        )
    }

    val cleaner = state.cleanerData
    val initialDownloadsCount = remember {
        try {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                .listFiles()?.count { !it.name.startsWith(".") } ?: 0
        } catch (e: Exception) { 0 }
    }

    fun getCategorySubtitle(filterKey: String): String {
        if (cleaner == null) {
            return if (filterKey == "download") "$initialDownloadsCount items" else "--"
        }
        val formatted = when (filterKey) {
            "image" -> com.ripple.filemanager.ui.formatSize(cleaner.images.totalSizeBytes)
            "video" -> com.ripple.filemanager.ui.formatSize(cleaner.videos.totalSizeBytes)
            "audio" -> com.ripple.filemanager.ui.formatSize(cleaner.audio.totalSizeBytes)
            "doc" -> com.ripple.filemanager.ui.formatSize(cleaner.documents.totalSizeBytes)
            "apk" -> com.ripple.filemanager.ui.formatSize(cleaner.apps.totalSizeBytes)
            "download" -> "${cleaner.downloadsCount.takeIf { it > 0 } ?: initialDownloadsCount} items"
            "archive" -> com.ripple.filemanager.ui.formatSize(cleaner.archives.totalSizeBytes)
            "large" -> com.ripple.filemanager.ui.formatSize(if (cleaner.largeFilesSizeBytes > 0L) cleaner.largeFilesSizeBytes else cleaner.otherBytes)
            else -> ""
        }
        return formatted.replace(".00", "")
    }

    fun getCategoryUsage(filterKey: String): Float {
        val totalBytes = cleaner?.totalStorageBytes?.takeIf { it > 0L }
            ?: (state.storageTotalGb.coerceAtLeast(1f).toDouble() * com.ripple.filemanager.data.StorageUtils.BYTES_PER_DECIMAL_GB).toLong()
        if (cleaner == null) return 0f
        val categoryBytes = when (filterKey) {
            "image" -> cleaner.images.totalSizeBytes
            "video" -> cleaner.videos.totalSizeBytes
            "audio" -> cleaner.audio.totalSizeBytes
            "doc" -> cleaner.documents.totalSizeBytes
            "apk" -> cleaner.apps.totalSizeBytes
            "download" -> cleaner.downloadsSizeBytes.takeIf { it > 0L } ?: cleaner.downloads.totalSizeBytes
            "archive" -> cleaner.archives.totalSizeBytes
            "large" -> if (cleaner.largeFilesSizeBytes > 0L) cleaner.largeFilesSizeBytes else cleaner.otherBytes
            else -> 0L
        }
        return computeCategoryUsageFraction(categoryBytes, totalBytes)
    }

    val categoryStyle = LocalCategoryCardStyle.current
    HomeCategoryLayoutGrid(
        layout = state.homeCategoryLayout,
        style = categoryStyle,
        subtitleFor = { filterKey -> getCategorySubtitle(filterKey) },
        usageFor = { filterKey -> getCategoryUsage(filterKey) },
        onCategoryClick = { filterKey -> onAction(AppAction.SetLocation("category/$filterKey")) },
        modifier = modifier
    )
}

/**
 * Shared ordered category grid used by both the Home screen and Theming Studio live preview.
 */
@Composable
fun HomeCategoryLayoutGrid(
    layout: List<com.ripple.filemanager.HomeCategoryLayoutItem>,
    style: com.ripple.filemanager.CategoryCardStyle,
    subtitleFor: (filterKey: String) -> String,
    usageFor: (filterKey: String) -> Float,
    onCategoryClick: (filterKey: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val allCategories = remember {
        mapOf(
            "images" to CategoryItem(R.string.cat_images, Icons.Outlined.Image, "images", "image"),
            "videos" to CategoryItem(R.string.cat_videos, Icons.Outlined.VideoFile, "videos", "video"),
            "audio" to CategoryItem(R.string.cat_audio, Icons.Outlined.AudioFile, "audio", "audio"),
            "docs" to CategoryItem(R.string.cat_docs, Icons.Outlined.Description, "docs", "doc"),
            "apps" to CategoryItem(R.string.cat_apps, Icons.Outlined.Apps, "apps", "apk"),
            "downloads" to CategoryItem(R.string.cat_downloads, Icons.Outlined.Download, "downloads", "download"),
            "archives" to CategoryItem(R.string.cat_archives, Icons.Outlined.Archive, "archives", "archive"),
            "large" to CategoryItem(R.string.cat_large, Icons.Outlined.Storage, "large", "large")
        )
    }

    val visibleLayout = remember(layout) {
        com.ripple.filemanager.HomeCategoryLayoutDefaults.normalize(layout).filter { it.visible }
    }
    if (visibleLayout.isEmpty()) return

    val reduced = ExpressiveMotion.isReducedMotion()
    AnimatedContent(
        targetState = style,
        transitionSpec = {
            if (reduced) {
                fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
                fadeIn(ExpressiveMotion.FastTween) togetherWith fadeOut(ExpressiveMotion.FadeTween)
            }
        },
        label = "home_category_card_style",
        modifier = modifier.fillMaxWidth()
    ) { activeStyle ->
        if (activeStyle == com.ripple.filemanager.CategoryCardStyle.CLASSIC) {
            val packedRows = remember(visibleLayout) {
                com.ripple.filemanager.HomeCategoryLayoutDefaults.packRows(visibleLayout)
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                packedRows.forEach { row ->
                    val isDefaultWidePair = row.size == 2 &&
                        row.all { it.id == "archives" || it.id == "large" } &&
                        row.all { it.size == com.ripple.filemanager.HomeCategorySize.LARGE }
                    val rowHeight = when {
                        isDefaultWidePair -> 76.dp
                        row.any { it.size == com.ripple.filemanager.HomeCategorySize.LARGE } -> 128.dp
                        else -> 112.dp
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEachIndexed { colIndex, layoutItem ->
                            val cat = allCategories[layoutItem.id] ?: return@forEachIndexed
                            val bentoSize = when {
                                isDefaultWidePair -> BentoSize.Wide
                                layoutItem.size == com.ripple.filemanager.HomeCategorySize.LARGE -> BentoSize.Large
                                else -> BentoSize.Small
                            }
                            CategoryBentoTile(
                                item = cat,
                                subtitle = subtitleFor(cat.filterKey),
                                onClick = { onCategoryClick(cat.filterKey) },
                                size = bentoSize,
                                slot = colIndex,
                                modifier = Modifier
                                    .weight(layoutItem.size.span.toFloat())
                                    .height(rowHeight)
                            )
                        }
                    }
                }
            }
        } else {
            val mappedItems = visibleLayout.mapNotNull { layoutItem ->
                val cat = allCategories[layoutItem.id] ?: return@mapNotNull null
                val tier = if (layoutItem.size == com.ripple.filemanager.HomeCategorySize.SMALL) {
                    CategoryTier.Small
                } else {
                    CategoryTier.Large
                }
                HomeCategoryItem(
                    id = cat.pastelKey,
                    name = stringResource(cat.titleRes),
                    sizeLabel = subtitleFor(cat.filterKey),
                    icon = cat.icon,
                    container = ExpressiveTokens.categoryPastel(cat.pastelKey),
                    accent = categoryAccentColor(cat.pastelKey),
                    usage = usageFor(cat.filterKey),
                    tier = tier,
                    filterKey = cat.filterKey
                )
            }
            CategoryGrid(
                items = mappedItems,
                style = activeStyle,
                modifier = Modifier.fillMaxWidth(),
                onItemClick = { clicked ->
                    onCategoryClick(clicked.filterKey)
                }
            )
        }
    }
}

private data class CategoryItem(
    @androidx.annotation.StringRes val titleRes: Int,
    val icon: ImageVector,
    val pastelKey: String,
    val filterKey: String
)

private fun handleCategoryClick(category: CategoryItem, onAction: (AppAction) -> Unit) {
    onAction(AppAction.SetLocation("category/${category.filterKey}"))
}

private enum class BentoSize { Large, Small, Wide }

/** Corner sizes (dp at default roundness) as topStart, topEnd, bottomEnd, bottomStart. */
private fun bentoCorners(size: BentoSize, slot: Int): FloatArray = when (size) {
    BentoSize.Large -> if (slot % 2 == 0) floatArrayOf(44f, 44f, 12f, 44f) else floatArrayOf(44f, 44f, 44f, 12f)
    BentoSize.Small -> when (slot % 4) {
        0 -> floatArrayOf(30f, 30f, 30f, 30f)
        1 -> floatArrayOf(50f, 50f, 14f, 50f)
        2 -> floatArrayOf(30f, 30f, 30f, 30f)
        else -> floatArrayOf(14f, 50f, 50f, 50f)
    }
    BentoSize.Wide -> floatArrayOf(38f, 38f, 38f, 38f)
}

@Composable
private fun pressedCorner(rest: Dp, pressed: Boolean): Dp {
    val reduced = ExpressiveMotion.isReducedMotion()
    val value by animateDpAsState(
        targetValue = if (pressed && !reduced) rest * 0.55f else rest,
        animationSpec = if (reduced) androidx.compose.animation.core.snap() else ExpressiveMotion.DpSpringSpec,
        label = "bento_corner"
    )
    return value
}

@Composable
private fun CategoryBentoTile(
    item: CategoryItem,
    subtitle: String,
    onClick: () -> Unit,
    size: BentoSize,
    slot: Int,
    modifier: Modifier = Modifier
) {
    val pastel = ExpressiveTokens.categoryPastel(item.pastelKey)
    val onPastel = ExpressiveTokens.OnPastel
    val scale = (LocalCornerRoundness.current * 2).coerceIn(0f, 2f)
    val corners = remember(size, slot) { bentoCorners(size, slot) }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val reduced = ExpressiveMotion.isReducedMotion()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.95f else 1f,
        animationSpec = if (reduced) androidx.compose.animation.core.snap() else ExpressiveMotion.SpatialFast,
        label = "bento_press_scale"
    )
    val tileShape = RoundedCornerShape(
        topStart = pressedCorner((corners[0] * cornerScale(0)).dp, pressed),
        topEnd = pressedCorner((corners[1] * cornerScale(1)).dp, pressed),
        bottomEnd = pressedCorner((corners[2] * cornerScale(2)).dp, pressed),
        bottomStart = pressedCorner((corners[3] * cornerScale(3)).dp, pressed)
    )

    val tileHeight = when (size) {
        BentoSize.Large -> 128.dp
        BentoSize.Small -> 112.dp
        BentoSize.Wide -> 76.dp
    }

    val base = modifier
        .height(tileHeight)
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
        .clip(tileShape)
        .background(pastel)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )

    when (size) {
        BentoSize.Large -> Column(
            modifier = base.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            BentoIconChip(item.icon, pastel, onPastel, 48.dp, roundShape())
            Column {
                Text(
                    text = stringResource(item.titleRes),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = LocalAppFont.current,
                    color = onPastel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LocalAppFont.current,
                        color = onPastel.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        BentoSize.Small -> Column(
            modifier = base.padding(horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = onPastel,
                modifier = Modifier
                    .size(28.dp)
                    .expressiveIconMotion("bento_${item.pastelKey}")
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(item.titleRes),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = LocalAppFont.current,
                color = onPastel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = LocalAppFont.current,
                    color = onPastel.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        BentoSize.Wide -> Row(
            modifier = base.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BentoIconChip(item.icon, pastel, onPastel, 44.dp, roundShape())
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(item.titleRes),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = LocalAppFont.current,
                    color = onPastel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LocalAppFont.current,
                        color = onPastel.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoIconChip(icon: ImageVector, tint: Color, background: Color, size: Dp, shape: Shape) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .size(size * 0.54f)
                .expressiveIconMotion("bento_chip_${icon.name}")
        )
    }
}

/** Connected-group shape: large outer corners, tight inner corners. */
@Composable
private fun recentGroupShape(index: Int, count: Int): RoundedCornerShape {
    val isFirst = index == 0
    val isLast = index == count - 1
    val outerTS = (28f * cornerScale(0)).dp
    val outerTE = (28f * cornerScale(1)).dp
    val outerBE = (28f * cornerScale(2)).dp
    val outerBS = (28f * cornerScale(3)).dp
    val inner = (8f * ((cornerScale(0) + cornerScale(1) + cornerScale(2) + cornerScale(3)) / 4f)).dp
    return RoundedCornerShape(
        topStart = if (isFirst) outerTS else inner,
        topEnd = if (isFirst) outerTE else inner,
        bottomEnd = if (isLast) outerBE else inner,
        bottomStart = if (isLast) outerBS else inner
    )
}

// ═══════════════════════════════════════════════════════════════════════
// RECENT FILE ROW
// ═══════════════════════════════════════════════════════════════════════

@Composable
fun ExpressiveRecentFileRow(
    file: FileItem,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
    onRemoveClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    containerShape: Shape? = null,
    containerColor: Color = Color.Transparent
) {
    val colors = ExpressiveTheme.colors
    val ext = file.name.substringAfterLast('.', "").lowercase()
    val category = when (ext) {
        "jpg", "jpeg", "png", "gif", "webp" -> "images"
        "mp4", "mkv", "mov", "webm" -> "videos"
        "mp3", "flac", "wav", "m4a", "ogg" -> "audio"
        "pdf", "doc", "docx", "txt" -> "docs"
        "apk" -> "apps"
        "zip", "rar", "7z", "tar" -> "archives"
        else -> "large"
    }
    val isFolder = file.type == "folder"
    val pastel = if (isFolder) {
        com.ripple.filemanager.ui.getFolderAccent(file.name)
    } else {
        ExpressiveTokens.categoryPastel(category)
    }
    val icon = if (isFolder) {
        Icons.Outlined.Folder
    } else {
        when (category) {
            "images" -> Icons.Outlined.Image
            "videos" -> Icons.Outlined.VideoFile
            "audio" -> Icons.Outlined.AudioFile
            "docs" -> Icons.Outlined.Description
            "apps" -> Icons.Outlined.Apps
            "archives" -> Icons.Outlined.Archive
            else -> Icons.AutoMirrored.Outlined.InsertDriveFile
        }
    }

    val roundness = LocalCornerRoundness.current
    val rowShape: Shape = containerShape ?: RoundedCornerShape((12f * (roundness * 2).coerceIn(0f, 2f)).dp)
    val reduced = ExpressiveMotion.isReducedMotion()
    val rowBg by androidx.compose.animation.animateColorAsState(
        targetValue = if (isSelected) {
            if (containerShape != null) colors.accent.copy(alpha = 0.18f).compositeOver(containerColor)
            else colors.card.copy(alpha = 0.6f)
        } else containerColor,
        animationSpec = if (reduced) androidx.compose.animation.core.snap() else ExpressiveMotion.ColorTween,
        label = "recent_row_bg"
    )

    val rowInteraction = remember { MutableInteractionSource() }
    @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(pressedScale = 0.985f, interactionSource = rowInteraction)
            .alpha(if (file.isHidden) 0.55f else 1f)
            .clip(rowShape)
            .background(rowBg)
            .then(
                if (containerShape != null) {
                    Modifier.border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) colors.accent else colors.line.copy(alpha = colors.lineAlpha),
                        shape = rowShape
                    )
                } else Modifier
            )
            .combinedClickable(
                interactionSource = rowInteraction,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onSelect
            )
            .padding(
                vertical = if (containerShape != null) 12.dp else 10.dp,
                horizontal = if (containerShape != null) 12.dp else 4.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // File thumbnail / icon (tap = toggle selection)
        Box(
            modifier = Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onSelect
                ),
            contentAlignment = Alignment.Center
        ) {
            ExpressiveFileThumbnail(
                file = file,
                isSelected = isSelected,
                size = if (containerShape != null) 48.dp else 42.dp,
                lobes = cookieLobesForName(file.name)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Name + "size · time"
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                fontSize = if (containerShape != null) 16.sp else 14.sp,
                lineHeight = 20.sp,
                fontWeight = if (containerShape != null) FontWeight.SemiBold else FontWeight.Medium,
                color = colors.text,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val metaStr = if (isFolder) {
                rememberFolderMeta(file)
            } else {
                formatFileMeta(file)
            }
            Text(
                text = metaStr,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                color = colors.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Remove from recents button (close icon)
        if (onRemoveClick != null) {
            IconButton(
                onClick = onRemoveClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove from recents",
                    tint = colors.muted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 3-dot menu button
        IconButton(
            onClick = onMenuClick,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Options",
                tint = colors.muted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
// STORAGE SWITCHER BOTTOM SHEET
// ═══════════════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageSwitcherBottomSheet(
    state: AppState,
    onDismissRequest: () -> Unit,
    onSelectStorage: (storageId: String, location: String) -> Unit,
    onAddConnection: () -> Unit,
    currentStorageId: String? = null,
    onLogoutStorage: ((ConnectedStorageItem) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState()
    val colors = ExpressiveTheme.colors
    var storageToDisconnect by remember { mutableStateOf<ConnectedStorageItem?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = colors.container,
        shape = RoundedCornerShape(topStart = (44f * cornerScale(0)).dp, topEnd = (44f * cornerScale(1)).dp)
    ) {
        ExpressiveSheetContent(title = stringResource(R.string.storage_locations)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val storages = remember(state) { getConnectedStorages(state) }
                storages.forEach { storage ->
                    val isSelected = currentStorageId != null && storage.id == currentStorageId
                    val isCloudOrNetwork = storage.id != "internal" && storage.id != "sd" && !storage.id.startsWith("otg_")
                    StorageSourceTile(
                        name = storage.name,
                        detail = storage.detail,
                        icon = storage.icon,
                        category = storage.category,
                        isSelected = isSelected,
                        onClick = { onSelectStorage(storage.id, storage.location) },
                        onDisconnectClick = if (isCloudOrNetwork && onLogoutStorage != null) {
                            { storageToDisconnect = storage }
                        } else null
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                val cloudStorages = remember(storages) {
                    storages.filter { it.id != "internal" && it.id != "sd" && !it.id.startsWith("otg_") }
                }
                val activeCloudStorage = remember(currentStorageId, cloudStorages) {
                    cloudStorages.find { it.id == currentStorageId } ?: cloudStorages.firstOrNull()
                }

                // Row with Add connection and Logout button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onAddConnection,
                        modifier = Modifier.weight(1f),
                        shape = cornerShape(20f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.ink
                        )
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.add_connection), fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }

                    if (onLogoutStorage != null && activeCloudStorage != null) {
                        val isCloud = activeCloudStorage.id in listOf("drive", "mega", "dropbox")
                        Button(
                            onClick = {
                                storageToDisconnect = activeCloudStorage
                            },
                            shape = cornerShape(20f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.card,
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = if (isCloud) stringResource(R.string.logout_action) else stringResource(R.string.disconnect_action),
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isCloud) stringResource(R.string.logout_action) else stringResource(R.string.disconnect_action),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }

    val itemToDisconnect = storageToDisconnect
    if (itemToDisconnect != null) {
        val isCloud = itemToDisconnect.id in listOf("drive", "mega", "dropbox")
        ExpressiveConfirmationSheet(
            title = if (isCloud) stringResource(R.string.logout_prompt, itemToDisconnect.name) else stringResource(R.string.disconnect_prompt, itemToDisconnect.name),
            subtitle = "You will be disconnected from ${itemToDisconnect.detail}.",
            confirmLabel = if (isCloud) stringResource(R.string.logout_action) else stringResource(R.string.disconnect_action),
            cancelLabel = stringResource(R.string.cancel),
            onConfirm = {
                onLogoutStorage?.invoke(itemToDisconnect)
                storageToDisconnect = null
                onDismissRequest()
            },
            onDismissRequest = {
                storageToDisconnect = null
            }
        )
    }
}

@Composable
private fun StorageSourceTile(
    name: String,
    detail: String,
    icon: ImageVector,
    category: String,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onDisconnectClick: (() -> Unit)? = null
) {
    val colors = ExpressiveTheme.colors
    val pastel = ExpressiveTokens.categoryPastel(category)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) colors.card.copy(alpha = 0.85f) else colors.card)
            .then(
                if (isSelected) Modifier.border(1.5.dp, colors.accent, RoundedCornerShape(16.dp))
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CookieIcon(
            icon = icon,
            bgColor = pastel,
            size = 44.dp,
            lobes = 8
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                fontSize = 15.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = colors.text
            )
            Text(
                text = detail,
                fontSize = 12.sp,
                color = colors.muted
            )
        }
        if (onDisconnectClick != null) {
            IconButton(
                onClick = onDisconnectClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                    contentDescription = "Disconnect",
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Active",
                tint = colors.accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
