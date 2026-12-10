package com.ripple.filemanager.ui.expressive

import android.os.Environment
import android.text.format.DateFormat
import androidx.compose.animation.*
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ripple.filemanager.AppAction
import com.ripple.filemanager.AppState
import com.ripple.filemanager.FileItem
import com.ripple.filemanager.R
import com.ripple.filemanager.SortMode
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.filled.ArrowDropDown
import com.ripple.filemanager.ui.theme.LocalAppFont
import com.ripple.filemanager.ui.getFolderAccent
import kotlinx.coroutines.launch
import java.io.File
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext

/**
 * Expressive Browse Screen:
 * - Centered header
 * - Breadcrumb (current segment as accent pill)
 * - Chips row (Sort -> sheet, Filter, List/Grid toggle)
 * - SectionContainer with list rows or grid cards
 * - Folder cards keep per-folder colour + item-count pill
 */
sealed class BrowseStoragePage {
    data class Storage(val item: ConnectedStorageItem) : BrowseStoragePage()
    object ConnectPrompt : BrowseStoragePage()
}

internal fun isMatchingStorageId(pageStorageId: String, currentStorageId: String): Boolean {
    if (pageStorageId == currentStorageId) return true
    
    // Check Google Drive
    if (pageStorageId.startsWith("drive") && currentStorageId.startsWith("drive")) {
        val pageEmail = if (pageStorageId.startsWith("drive_")) pageStorageId.removePrefix("drive_") else null
        val currentEmail = if (currentStorageId.startsWith("drive_")) currentStorageId.removePrefix("drive_") else null
        if (pageEmail != null && currentEmail != null) {
            return pageEmail.equals(currentEmail, ignoreCase = true)
        }
        return true
    }
    
    // Check MEGA
    if (pageStorageId.startsWith("mega") && currentStorageId.startsWith("mega")) {
        val pageEmail = if (pageStorageId.startsWith("mega_")) pageStorageId.removePrefix("mega_") else null
        val currentEmail = if (currentStorageId.startsWith("mega_")) currentStorageId.removePrefix("mega_") else null
        if (pageEmail != null && currentEmail != null) {
            return pageEmail.equals(currentEmail, ignoreCase = true)
        }
        return true
    }
    
    return false
}

@Composable
fun ExpressiveBrowseScreen(
    state: AppState,
    onAction: (AppAction) -> Unit,
    onFileClick: (FileItem) -> Unit,
    onFileMenuClick: (FileItem) -> Unit,
    onMenuClick: () -> Unit = {},
    onTrashClick: () -> Unit = { onAction(AppAction.SetTrashScreenVisible(true)) },
    onOrganiseClick: () -> Unit = { onAction(AppAction.OrganiseDownloads) },
    onOpenNewConnection: () -> Unit = {},
    onConnectGoogleDrive: () -> Unit = {},
    onLaunchDrivePicker: (() -> Unit)? = null,
    onResolveAuthIntent: (() -> Unit)? = null,
    onConnectMega: () -> Unit = {},
    onConnectDropbox: () -> Unit = {},
    onConnectNextcloud: () -> Unit = {},
    onConnectWebDav: () -> Unit = {},
    onConnectSftp: () -> Unit = {},
    onConnectFtp: () -> Unit = {},
    onConnectSmb: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    SideEffect {
        com.ripple.filemanager.ui.TabSwitchLatencyTracker.onBrowseCompose(state.location, state.files.size, state.isLoading)
    }
    val colors = ExpressiveTheme.colors
    val coroutineScope = rememberCoroutineScope()
    var showSortSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showStorageSheet by remember { mutableStateOf(false) }
    var searchQuickFilter by remember { mutableStateOf("all") } // all, folders, large, today
    var browseCategoryFilter by remember { mutableStateOf("all") }
    var sizeFilter by remember { mutableStateOf(FileSizeFilter.ALL) }
    var letterFilter by remember { mutableStateOf(FileLetterFilter.ALL) }
    var dateFilter by remember { mutableStateOf(FileDateFilter.ALL) }
    var selectedExtension by remember(state.location) { mutableStateOf<String?>(null) }

    val availableExtensions = remember(state.files) {
        extractAvailableExtensions(state.files)
    }
    val activeFilterCount = remember(browseCategoryFilter, sizeFilter, letterFilter, dateFilter, selectedExtension) {
        countActiveFileFilters(
            categoryFilter = browseCategoryFilter,
            sizeFilter = sizeFilter,
            letterFilter = letterFilter,
            dateFilter = dateFilter,
            selectedExtension = selectedExtension
        )
    }
    val resetBrowseFilters: () -> Unit = {
        browseCategoryFilter = "all"
        sizeFilter = FileSizeFilter.ALL
        letterFilter = FileLetterFilter.ALL
        dateFilter = FileDateFilter.ALL
        selectedExtension = null
        if (state.filter != "all") onAction(AppAction.SetFilter("all"))
    }

    val rootPath = Environment.getExternalStorageDirectory().absolutePath

    // 1. All connected storages
    val connectedStorages = remember(state) { getConnectedStorages(state) }
    val hasCloudStorages = remember(connectedStorages) {
        connectedStorages.any { it.id != "internal" && it.id != "sd" }
    }

    // 2. Ordered list of pages: Internal -> SD -> Cloud/Network -> ConnectPrompt (when no cloud connected)
    val pages = remember(connectedStorages, hasCloudStorages) {
        val list = connectedStorages.map { BrowseStoragePage.Storage(it) }.toMutableList<BrowseStoragePage>()
        if (!hasCloudStorages) {
            list.add(BrowseStoragePage.ConnectPrompt)
        }
        list
    }

    // 3. Current active storage ID based on state.location
    val currentStorageId = remember(state.location, state.sdCardPath, state.otgStorages, state.googleDriveAccountEmail, state.megaAccountEmail) {
        com.ripple.filemanager.getStorageIdForLocation(
            state.location,
            state.sdCardPath,
            state.googleDriveAccountEmail,
            state.megaAccountEmail,
            state.otgStorages
        )
    }

    val initialPageIndex = remember(pages) {
        val idx = pages.indexOfFirst { it is BrowseStoragePage.Storage && isMatchingStorageId(it.item.id, currentStorageId) }
        if (idx >= 0) idx else 0
    }

    val pagerState = rememberPagerState(
        initialPage = initialPageIndex,
        pageCount = { pages.size }
    )

    val activeStorageItem = remember(currentStorageId, connectedStorages) {
        connectedStorages.find { isMatchingStorageId(it.id, currentStorageId) } ?: connectedStorages.firstOrNull()
    }

    // 4. Sync pager with currentStorageId (from dropdown / external navigation)
    LaunchedEffect(currentStorageId) {
        val targetIndex = pages.indexOfFirst { it is BrowseStoragePage.Storage && isMatchingStorageId(it.item.id, currentStorageId) }
        if (targetIndex >= 0 && targetIndex != pagerState.currentPage && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(targetIndex)
        }
    }

    // 5. Sync currentStorageId with pager swipe
    LaunchedEffect(pagerState.currentPage) {
        val page = pages.getOrNull(pagerState.currentPage)
        if (page is BrowseStoragePage.Storage) {
            val isSameStorage = isMatchingStorageId(page.item.id, currentStorageId)
            if (!isSameStorage) {
                onAction(AppAction.SwitchToStorage(page.item.id, page.item.location))
            }
        }
    }

    // 6. Root detection and Back navigation
    val currentPageObj = pages.getOrNull(pagerState.currentPage)
    val isAtRoot = remember(state.location, currentStorageId, state.sdCardPath, state.otgStorages, state.driveFolderStack, currentPageObj) {
        when (currentPageObj) {
            is BrowseStoragePage.ConnectPrompt -> true
            is BrowseStoragePage.Storage -> {
                when {
                    currentStorageId == "internal" -> state.location == rootPath || state.location == "home" || !state.location.contains("/")
                    currentStorageId == "sd" -> {
                        val sdRoot = state.sdCardPath ?: "sd"
                        state.location == sdRoot || state.location == "sd"
                    }
                    currentStorageId.startsWith("otg_") -> {
                        val otgRoot = currentStorageId.removePrefix("otg_")
                        state.location == otgRoot
                    }
                    currentStorageId.startsWith("drive") -> state.location == "drive" || state.location.startsWith("drive:") || state.driveFolderStack.isEmpty()
                    currentStorageId.startsWith("mega") -> state.location == "mega" || state.location.startsWith("mega:") || state.driveFolderStack.isEmpty()
                    currentStorageId == "dropbox" -> state.location == "dropbox" || state.driveFolderStack.isEmpty()
                    else -> state.location.endsWith(":/") || state.driveFolderStack.isEmpty()
                }
            }
            null -> true
        }
    }

    fun navigateUp() {
        if (state.location.startsWith("/")) {
            val parent = java.io.File(state.location).parent
            val minRoot = when {
                currentStorageId == "sd" && state.sdCardPath != null -> state.sdCardPath!!
                currentStorageId.startsWith("otg_") -> currentStorageId.removePrefix("otg_")
                else -> rootPath
            }
            if (parent != null && parent.length >= minRoot.length) {
                onAction(AppAction.SetLocation(parent))
            } else {
                onAction(AppAction.SetLocation(minRoot))
            }
        } else if (state.driveFolderStack.isNotEmpty()) {
            onAction(AppAction.NavigateBackInDrive)
        } else {
            onAction(AppAction.SetLocation("home"))
        }
    }

    BackHandler(enabled = true) {
        if (!isAtRoot) {
            navigateUp()
        } else {
            onAction(AppAction.SetLocation("home"))
        }
    }

    // Header Subtitle: active storage name with chevron
    val headerSubtitle = when (currentPageObj) {
        is BrowseStoragePage.ConnectPrompt -> "Connect storage"
        is BrowseStoragePage.Storage -> {
            val item = currentPageObj.item
            if (item.id != "internal" && item.id != "sd" && !item.id.startsWith("otg_") && item.detail.isNotBlank() && !item.detail.endsWith("free")) {
                "${item.name} · ${item.detail}"
            } else {
                item.name
            }
        }
        null -> activeStorageItem?.name ?: "Internal storage"
    }

    val currentStorageRoot = when {
        currentStorageId == "internal" -> rootPath
        currentStorageId == "sd" -> state.sdCardPath ?: "sd"
        currentStorageId.startsWith("otg_") -> currentStorageId.removePrefix("otg_")
        else -> activeStorageItem?.location ?: rootPath
    }

    val density = LocalDensity.current
    val swipeThreshold = with(density) { 60.dp.toPx() }
    val currentOnAction by androidx.compose.runtime.rememberUpdatedState(onAction)
    val swipeToHomeModifier = if (state.query.isEmpty() && pagerState.currentPage == 0) {
        Modifier.pointerInput(pagerState.currentPage) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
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
                    // If vertical drag dominates, don't trigger horizontal swipe
                    if (kotlin.math.abs(totalDragY) > kotlin.math.abs(totalDragX) * 1.5f && kotlin.math.abs(totalDragY) > 30f) {
                        break
                    }
                    // Swiping left is for paging to next storage (SD/Drive)
                    if (totalDragX < -20f) {
                        break
                    }
                    if (!hasTriggered && totalDragX >= swipeThreshold && totalDragX > kotlin.math.abs(totalDragY)) {
                        hasTriggered = true
                        currentOnAction(AppAction.SetLocation("home"))
                        break
                    }
                }
            }
        }
    } else Modifier

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(swipeToHomeModifier)
            .padding(horizontal = 16.dp)
    ) {
        // 1. Expressive Screen Header with storage switcher subtitle
        ExpressiveScreenHeader(
            title = stringResource(R.string.nav_browse),
            subtitle = headerSubtitle,
            onSubtitleClick = { showStorageSheet = true },
            subtitleChevron = true,
            leftIcon = if (isAtRoot) Icons.Default.Menu else Icons.AutoMirrored.Filled.ArrowBack,
            onLeftClick = if (isAtRoot) onMenuClick else { { navigateUp() } },
            leftDescription = if (isAtRoot) "Open menu" else "Back",
            rightIcon = Icons.Outlined.Delete,
            onRightClick = onTrashClick,
            rightDescription = "Open trash",
            showSearch = currentPageObj !is BrowseStoragePage.ConnectPrompt,
            query = state.query,
            onQueryChange = { onAction(AppAction.SetQuery(it)) },
            searchPlaceholder = stringResource(R.string.search_files_hint),
            onAiSearchClick = { onAction(AppAction.SetAiSearchSheetVisible(true)) }
        )

        // 3. Breadcrumbs (independent horizontal scroll, placed above pager to avoid conflict)
        if (currentPageObj !is BrowseStoragePage.ConnectPrompt) {
            Spacer(modifier = Modifier.height(14.dp))
            val currentStoragePageItem = (currentPageObj as? BrowseStoragePage.Storage)?.item ?: activeStorageItem
            val breadcrumbStorageName = when {
                currentStoragePageItem == null -> "Storage"
                currentStoragePageItem.id.startsWith("drive_") -> {
                    val email = currentStoragePageItem.id.removePrefix("drive_")
                    if (state.googleDriveAccounts.size > 1) email else "Google Drive"
                }
                currentStoragePageItem.id.startsWith("mega_") -> {
                    val email = currentStoragePageItem.id.removePrefix("mega_")
                    if (state.megaAccounts.size > 1) email else "Mega"
                }
                else -> currentStoragePageItem.name
            }

            BrowseBreadcrumbs(
                currentLocation = state.location,
                rootPath = currentStorageRoot,
                driveFolderStack = state.driveFolderStack,
                currentFolderName = state.currentFolderName,
                storageName = breadcrumbStorageName,
                onNavigate = { onAction(AppAction.SetLocation(it)) }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 4. Controls row: Connected Sort | Filter + List/Grid toggle
            val toolbarRoundness = LocalCornerRoundness.current
            val outerChipR = (19f * (toolbarRoundness * 2f).coerceIn(0f, 1.3f)).dp
            val innerChipR = (6f * (toolbarRoundness * 2f).coerceIn(0f, 1.3f)).dp
            val sortConnectedShape = RoundedCornerShape(
                topStart = outerChipR,
                bottomStart = outerChipR,
                topEnd = innerChipR,
                bottomEnd = innerChipR
            )
            val filterConnectedShape = RoundedCornerShape(
                topStart = innerChipR,
                bottomStart = innerChipR,
                topEnd = outerChipR,
                bottomEnd = outerChipR
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExpressiveChip(
                            label = when (state.sortMode) {
                                SortMode.ALPHABETICAL -> stringResource(R.string.sort_name)
                                SortMode.DATE -> stringResource(R.string.sort_date_modified)
                                SortMode.SIZE -> stringResource(R.string.sort_size_label)
                            },
                            selected = state.sortMode != SortMode.ALPHABETICAL,
                            icon = androidx.compose.material.icons.Icons.AutoMirrored.Outlined.Sort,
                            shape = sortConnectedShape,
                            onClick = { showSortSheet = true }
                        )

                        ExpressiveChip(
                            label = when {
                                activeFilterCount > 1 -> "${stringResource(R.string.filter_label)} ($activeFilterCount)"
                                browseCategoryFilter != "all" -> browseCategoryFilterLabel(browseCategoryFilter)
                                activeFilterCount == 1 -> "${stringResource(R.string.filter_label)} (1)"
                                else -> stringResource(R.string.filter_label)
                            },
                            selected = activeFilterCount > 0,
                            icon = Icons.Outlined.FilterList,
                            shape = filterConnectedShape,
                            onClick = { showFilterSheet = true }
                        )
                    }

                    CookieIconButton(
                        onClick = onOrganiseClick,
                        icon = Icons.Outlined.AutoFixHigh,
                        bgColor = if (state.organiseProgress != null) colors.accent else colors.card,
                        description = "Organise Downloads",
                        iconTint = if (state.organiseProgress != null) colors.ink else colors.text,
                        size = 38.dp,
                        iconSize = 19.dp,
                        lobes = 8,
                        shape = roundShape(),
                        iconModifier = Modifier.expressiveIconMotion(
                            seedKey = "browse_organise_wand",
                            pool = listOf(
                                AmbientMotionStyle.TWINKLE_POP,
                                AmbientMotionStyle.GENTLE_WIGGLE,
                                AmbientMotionStyle.CIRCLE_SPIN
                            )
                        )
                    )
                }

                ShowHiddenFilesButton(
                    showHidden = state.showHiddenFiles,
                    onToggle = { onAction(AppAction.SetShowHiddenFiles(!state.showHiddenFiles)) }
                )

                val viewToggleShape = dynamicRoundShape(12f, 19f)
                val viewToggleReduced = ExpressiveMotion.isReducedMotion()
                val viewToggleInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = { onAction(AppAction.ToggleViewMode) },
                    interactionSource = viewToggleInteraction,
                    modifier = Modifier
                        .size(38.dp)
                        .pressScale(pressedScale = 0.90f, interactionSource = viewToggleInteraction)
                        .clip(viewToggleShape)
                        .background(colors.card)
                        .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), viewToggleShape)
                ) {
                    AnimatedContent(
                        targetState = if (state.isListMode) 0 else state.gridColumns,
                        transitionSpec = {
                            if (viewToggleReduced) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                ExpressiveMotion.popEnter(false) togetherWith ExpressiveMotion.popExit(false)
                            }
                        },
                        label = "browse_view_toggle_icon"
                    ) { mode ->
                        if (mode == 0) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Filled.ViewList,
                                contentDescription = "List view. Tap for 2 column grid",
                                tint = colors.text,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text(
                                text = "${mode}\u00D7",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.text
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val filterBarReduced = ExpressiveMotion.isReducedMotion()
            AnimatedVisibility(
                visible = activeFilterCount > 0,
                enter = ExpressiveMotion.expandFadeEnter(filterBarReduced),
                exit = ExpressiveMotion.shrinkFadeExit(filterBarReduced)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ActiveFileFilterChipsContent(
                        categoryFilter = browseCategoryFilter,
                        sizeFilter = sizeFilter,
                        letterFilter = letterFilter,
                        dateFilter = dateFilter,
                        selectedExtension = selectedExtension,
                        onClearCategory = { browseCategoryFilter = "all" },
                        onClearSize = { sizeFilter = FileSizeFilter.ALL },
                        onClearLetter = { letterFilter = FileLetterFilter.ALL },
                        onClearDate = { dateFilter = FileDateFilter.ALL },
                        onClearExtension = { selectedExtension = null },
                        onClearAll = resetBrowseFilters
                    )
                }
            }

            AnimatedVisibility(
                visible = state.aiSearchBadges.isNotEmpty(),
                enter = ExpressiveMotion.expandFadeEnter(filterBarReduced),
                exit = ExpressiveMotion.shrinkFadeExit(filterBarReduced)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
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

            AnimatedVisibility(
                visible = state.query.isNotBlank() && state.aiSearchBadges.isEmpty(),
                enter = ExpressiveMotion.expandFadeEnter(filterBarReduced),
                exit = ExpressiveMotion.shrinkFadeExit(filterBarReduced)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        "all" to "All matches",
                        "folders" to "Folders only",
                        "large" to "> 50 MB",
                        "today" to "Modified today"
                    ).forEach { (key, label) ->
                        ExpressiveChip(
                            label = label,
                            selected = searchQuickFilter == key,
                            onClick = { searchQuickFilter = key }
                        )
                    }
                }
            }
            if (state.query.isBlank() && searchQuickFilter != "all") {
                LaunchedEffect(Unit) { searchQuickFilter = "all" }
            }

            // 4.5 Storage page indicator dots (when >1 storage available)
            if (pages.size > 1) {
                val reduced = ExpressiveMotion.isReducedMotion()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pages.indices.forEach { index ->
                        val isActive = index == pagerState.currentPage
                        val dotWidth by animateDpAsState(
                            targetValue = if (isActive) 18.dp else 6.dp,
                            animationSpec = if (reduced) androidx.compose.animation.core.snap() else ExpressiveMotion.DpSpringSpec,
                            label = "browse_dot_w"
                        )
                        val dotColor by androidx.compose.animation.animateColorAsState(
                            targetValue = if (isActive) colors.accent else colors.muted.copy(alpha = 0.35f),
                            animationSpec = if (reduced) androidx.compose.animation.core.snap() else ExpressiveMotion.ColorTween,
                            label = "browse_dot_c"
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(5.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(dotColor)
                                .clickable {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(index)
                                    }
                                }
                        )
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
        }

        // 5. HorizontalPager for swiping between storages
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { pageIndex ->
            val page = pages[pageIndex]
            when (page) {
                is BrowseStoragePage.ConnectPrompt -> {
                    ConnectCloudPromptContent(
                        onConnectGoogleDrive = onConnectGoogleDrive,
                        onConnectMega = onConnectMega,
                        onConnectDropbox = onConnectDropbox,
                        onConnectNextcloud = onConnectNextcloud,
                        onConnectWebDav = onConnectWebDav,
                        onConnectSftp = onConnectSftp,
                        onConnectFtp = onConnectFtp,
                        onConnectSmb = onConnectSmb
                    )
                }
                is BrowseStoragePage.Storage -> {
                    val isMatchingStorage = isMatchingStorageId(page.item.id, currentStorageId)
                    val isLocal = currentStorageId == "internal" || currentStorageId == "sd"
                    val isDriveAuth = currentStorageId.startsWith("drive") && state.recoverableAuthIntent != null

                    SectionContainer(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (isMatchingStorage) {
                            val folderAnimReduced = ExpressiveMotion.isReducedMotion()
                            AnimatedContent(
                                targetState = state.location,
                                transitionSpec = {
                                    if (folderAnimReduced) {
                                        fadeIn(snap()) togetherWith fadeOut(snap())
                                    } else {
                                        val isDeeper = (targetState.startsWith(initialState) && targetState.length > initialState.length) ||
                                            (!initialState.startsWith(targetState) && targetState.length > initialState.length)
                                        val easing = ExpressiveMotion.EmphasizedEasing
                                        if (isDeeper) {
                                            (slideInHorizontally(tween(220, easing = easing)) { it / 4 } + fadeIn(tween(180)))
                                                .togetherWith(slideOutHorizontally(tween(200, easing = easing)) { -it / 6 } + fadeOut(tween(140)))
                                        } else {
                                            (slideInHorizontally(tween(220, easing = easing)) { -it / 5 } + fadeIn(tween(180)))
                                                .togetherWith(slideOutHorizontally(tween(200, easing = easing)) { it / 4 } + fadeOut(tween(140)))
                                        }
                                    }
                                },
                                label = "browse_folder_transition",
                                modifier = Modifier.fillMaxSize()
                            ) { _ ->
                            if (state.isLoading) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    com.ripple.filemanager.ui.ExpressiveCircularLoader(
                                        size = 46.dp,
                                        color = colors.accent
                                    )
                                }
                            } else if (!state.hasStoragePermission && state.files.isEmpty() && isLocal) {
                                StoragePermissionCard(
                                    onGrantAccess = { onAction(AppAction.RequestStorageAccess) }
                                )
                            } else if (state.errorMessage != null && state.files.isEmpty()) {
                                StorageErrorCard(
                                    message = state.errorMessage,
                                    onRetry = { onAction(AppAction.Reload) },
                                    actionLabel = if (isDriveAuth) stringResource(R.string.grant_permission) else if (isLocal && !state.hasStoragePermission) stringResource(R.string.permission_grant_access) else null,
                                    onGrantAccess = when {
                                        isDriveAuth -> {
                                            { onResolveAuthIntent?.invoke() }
                                        }
                                        isLocal && !state.hasStoragePermission -> {
                                            { onAction(AppAction.RequestStorageAccess) }
                                        }
                                        else -> null
                                    }
                                )
                            } else if ((state.location.contains("Android/data") || state.location.contains("Android/obb")) && !state.hasShizuku) {
                                ShizukuRestrictedAccessCard(
                                    location = state.location,
                                    onAction = onAction
                                )
                            } else if (state.files.isEmpty()) {
                                InnerCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = stringResource(R.string.this_folder_empty),
                                            fontSize = 15.sp,
                                            color = colors.muted,
                                            textAlign = TextAlign.Center
                                        )
                                        if (currentStorageId.startsWith("drive") && onLaunchDrivePicker != null) {
                                            Spacer(modifier = Modifier.height(14.dp))
                                            Button(
                                                onClick = onLaunchDrivePicker,
                                                shape = cornerShape(24f),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = colors.accent,
                                                    contentColor = colors.ink
                                                )
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Cloud,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = stringResource(R.string.select_files_from_drive),
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 14.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                val displayedFiles = remember(
                                    state.files,
                                    state.query,
                                    searchQuickFilter,
                                    browseCategoryFilter,
                                    sizeFilter,
                                    letterFilter,
                                    dateFilter,
                                    selectedExtension
                                ) {
                                    val nowMs = System.currentTimeMillis()
                                    val dayStart = nowMs - 24L * 60L * 60L * 1000L
                                    state.files.filter { f ->
                                        val matchesQuick = if (state.query.isBlank() || searchQuickFilter == "all") {
                                            true
                                        } else {
                                            when (searchQuickFilter) {
                                                "folders" -> f.type == "folder"
                                                "large" -> f.sizeBytes >= 50L * 1024L * 1024L
                                                "today" -> f.lastModified >= dayStart
                                                else -> true
                                            }
                                        }
                                        matchesQuick && matchesAdvancedFileFilters(
                                            file = f,
                                            categoryFilter = browseCategoryFilter,
                                            sizeFilter = sizeFilter,
                                            letterFilter = letterFilter,
                                            dateFilter = dateFilter,
                                            selectedExtension = selectedExtension,
                                            nowMs = nowMs
                                        )
                                    }
                                }
                                if (displayedFiles.isEmpty()) {
                                    InnerCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(32.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text(
                                                text = "No files match the active filters",
                                                fontSize = 15.sp,
                                                color = colors.muted,
                                                textAlign = TextAlign.Center
                                            )
                                            ExpressiveChip(
                                                label = "Reset filters",
                                                selected = true,
                                                onClick = resetBrowseFilters
                                            )
                                        }
                                    }
                                } else {
                                val reduced = ExpressiveMotion.isReducedMotion()
                                CompositionLocalProvider(LocalSearchQuery provides state.query) {
                                    androidx.compose.animation.AnimatedContent(
                                        targetState = state.isListMode,
                                        transitionSpec = {
                                            if (reduced) {
                                                androidx.compose.animation.fadeIn(androidx.compose.animation.core.snap()) togetherWith androidx.compose.animation.fadeOut(androidx.compose.animation.core.snap())
                                            } else {
                                                androidx.compose.animation.fadeIn(ExpressiveMotion.FastTween) togetherWith androidx.compose.animation.fadeOut(ExpressiveMotion.FadeTween)
                                            }
                                        },
                                        label = "browse_list_grid_toggle",
                                        modifier = Modifier.fillMaxSize()
                                    ) { listMode ->
                                        if (listMode) {
                                            LazyColumn(
                                                modifier = Modifier.fillMaxSize(),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                contentPadding = PaddingValues(bottom = 130.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                                            ) {
                                                items(displayedFiles, key = { it.id }) { file ->
                                                    BrowseListRow(
                                                        file = file,
                                                        isSelected = state.selectedFiles.contains(file.id),
                                                        onSelect = { onAction(AppAction.ToggleSelection(file.id)) },
                                                        onClick = { onFileClick(file) },
                                                        onMenuClick = { onFileMenuClick(file) },
                                                        modifier = Modifier.animateItem(placementSpec = ExpressiveMotion.IntOffsetSpringSpec)
                                                    )
                                                }
                                            }
                                        } else {
                                            val columns = state.gridColumns.coerceIn(2, 4)
                                            LazyVerticalGrid(
                                                columns = GridCells.Fixed(columns),
                                                modifier = Modifier.fillMaxSize(),
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                contentPadding = PaddingValues(bottom = 130.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                                            ) {
                                                items(displayedFiles, key = { it.id }) { file ->
                                                    BrowseGridCard(
                                                        file = file,
                                                        isSelected = state.selectedFiles.contains(file.id),
                                                        onSelect = { onAction(AppAction.ToggleSelection(file.id)) },
                                                        onClick = { onFileClick(file) },
                                                        onMenuClick = { onFileMenuClick(file) },
                                                        columns = columns,
                                                        modifier = Modifier.animateItem(placementSpec = ExpressiveMotion.IntOffsetSpringSpec)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                }
                            }
                            }
                        } else {
                            // Non-matching page (adjacent page while swiping)
                            val targetLocation = state.storageStates[page.item.id]?.lastLocation ?: page.item.location
                            val cachedFiles = state.folderCache[targetLocation]
                            if (cachedFiles != null && cachedFiles.isNotEmpty()) {
                                if (state.isListMode) {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 130.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                                    ) {
                                        items(cachedFiles, key = { it.id }) { file ->
                                            BrowseListRow(
                                                file = file,
                                                isSelected = false,
                                                onSelect = {},
                                                onClick = { onFileClick(file) },
                                                onMenuClick = { onFileMenuClick(file) }
                                            )
                                        }
                                    }
                                } else {
                                    val columns = state.gridColumns.coerceIn(2, 4)
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(columns),
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        contentPadding = PaddingValues(bottom = 130.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                                    ) {
                                        items(cachedFiles, key = { it.id }) { file ->
                                            BrowseGridCard(
                                                file = file,
                                                isSelected = false,
                                                onSelect = {},
                                                onClick = { onFileClick(file) },
                                                onMenuClick = { onFileMenuClick(file) },
                                                columns = columns
                                            )
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(48.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    CookieIcon(
                                        icon = page.item.icon,
                                        bgColor = page.item.gaugeColor,
                                        size = 52.dp,
                                        lobes = 8
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = page.item.name,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.text
                                    )
                                    if (page.item.detail.isNotBlank() && !page.item.detail.endsWith("free")) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = page.item.detail,
                                            fontSize = 13.sp,
                                            color = colors.muted
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(20.dp))
                                    com.ripple.filemanager.ui.ExpressiveCircularLoader(
                                        size = 36.dp,
                                        color = colors.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Storage Switcher Bottom Sheet
    if (showStorageSheet) {
        StorageSwitcherBottomSheet(
            state = state,
            currentStorageId = currentStorageId,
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

    // Sort Bottom Sheet
    if (showSortSheet) {
        SortBottomSheet(
            currentMode = state.sortMode,
            onDismiss = { showSortSheet = false },
            onSelectMode = {
                onAction(AppAction.SetSortMode(it))
                showSortSheet = false
            }
        )
    }

    // Filter Bottom Sheet
    if (showFilterSheet) {
        ExpressiveFileFilterBottomSheet(
            sizeFilter = sizeFilter,
            letterFilter = letterFilter,
            dateFilter = dateFilter,
            selectedExtension = selectedExtension,
            availableExtensions = availableExtensions,
            categoryFilter = browseCategoryFilter,
            onCategoryChange = { browseCategoryFilter = it },
            onSizeChange = { sizeFilter = it },
            onLetterChange = { letterFilter = it },
            onDateChange = { dateFilter = it },
            onExtensionChange = { selectedExtension = it },
            onResetAll = resetBrowseFilters,
            onDismiss = { showFilterSheet = false }
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════
// BREADCRUMBS
// ═══════════════════════════════════════════════════════════════════════

@Composable
internal fun BrowseBreadcrumbs(
    currentLocation: String,
    rootPath: String,
    driveFolderStack: List<Pair<String, String>> = emptyList(),
    currentFolderName: String? = null,
    storageName: String = "Storage",
    onNavigate: (String) -> Unit
) {
    val colors = ExpressiveTheme.colors
    val scrollState = rememberScrollState()
    val crumbShape = dynamicRoundShape(12f, 16f)
    val reduced = ExpressiveMotion.isReducedMotion()

    LaunchedEffect(currentLocation, driveFolderStack.size, currentFolderName) {
        if (reduced) {
            scrollState.scrollTo(scrollState.maxValue)
        } else {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val isLocalPath = currentLocation.startsWith("/")
        val isRoot = if (isLocalPath) {
            currentLocation == rootPath || currentLocation.length <= rootPath.length
        } else {
            driveFolderStack.isEmpty() && (currentLocation == rootPath || currentLocation == "drive" || currentLocation == "mega" || currentLocation == "dropbox" || currentLocation.endsWith(":/"))
        }

        val rootBg by animateColorAsState(
            targetValue = if (isRoot) colors.accent else colors.card,
            animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
            label = "crumb_root_bg"
        )
        val rootText by animateColorAsState(
            targetValue = if (isRoot) colors.ink else colors.text,
            animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
            label = "crumb_root_text"
        )
        val rootInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .pressScale(pressedScale = 0.94f, interactionSource = rootInteraction)
                .clip(crumbShape)
                .background(rootBg)
                .border(
                    width = if (isRoot) 0.dp else 1.dp,
                    color = if (isRoot) Color.Transparent else colors.line.copy(alpha = colors.lineAlpha),
                    shape = crumbShape
                )
                .clickable(
                    interactionSource = rootInteraction,
                    indication = LocalIndication.current
                ) { onNavigate(rootPath) }
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = storageName,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = rootText
            )
        }

        if (isLocalPath) {
            // Local path segments
            if (currentLocation.startsWith(rootPath) && currentLocation.length > rootPath.length) {
                val relative = currentLocation.removePrefix(rootPath).removePrefix("/")
                val segments = relative.split("/").filter { it.isNotEmpty() }
                var accumulated = rootPath

                segments.forEachIndexed { index, seg ->
                    Text("/", color = colors.muted, fontSize = 12.sp)
                    accumulated = "$accumulated/$seg"
                    val target = accumulated
                    val isLast = index == segments.size - 1
                    val segBg by animateColorAsState(
                        targetValue = if (isLast) colors.accent else colors.card,
                        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
                        label = "crumb_seg_bg_$index"
                    )
                    val segText by animateColorAsState(
                        targetValue = if (isLast) colors.ink else colors.text,
                        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
                        label = "crumb_seg_text_$index"
                    )
                    val segInteraction = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .pressScale(pressedScale = 0.94f, interactionSource = segInteraction)
                            .clip(crumbShape)
                            .background(segBg)
                            .border(
                                width = if (isLast) 0.dp else 1.dp,
                                color = if (isLast) Color.Transparent else colors.line.copy(alpha = colors.lineAlpha),
                                shape = crumbShape
                            )
                            .clickable(
                                interactionSource = segInteraction,
                                indication = LocalIndication.current
                            ) { onNavigate(target) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = seg,
                            fontSize = 12.sp,
                            fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                            color = segText
                        )
                    }
                }
            }
        } else {
            // Cloud folder stack segments
            driveFolderStack.forEach { (stackLoc, stackName) ->
                Text("/", color = colors.muted, fontSize = 12.sp)
                Box(
                    modifier = Modifier
                        .clip(crumbShape)
                        .background(colors.card)
                        .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), crumbShape)
                        .clickable { onNavigate(stackLoc) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stackName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        color = colors.text
                    )
                }
            }
            if (currentFolderName != null && !isRoot) {
                Text("/", color = colors.muted, fontSize = 12.sp)
                Box(
                    modifier = Modifier
                        .clip(crumbShape)
                        .background(colors.accent)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = currentFolderName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.ink
                    )
                }
            }
        }
    }
}


@Composable
private fun StoragePermissionCard(
    onGrantAccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    InnerCard(modifier = modifier.fillMaxWidth()) {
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
                onClick = onGrantAccess,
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

@Composable
private fun StorageErrorCard(
    message: String,
    onRetry: () -> Unit,
    actionLabel: String? = null,
    onGrantAccess: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    InnerCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CookieIcon(
                icon = Icons.Outlined.CloudOff,
                bgColor = ExpressiveTokens.PastelCoral,
                size = 52.dp,
                lobes = 8
            )
            Text(
                text = stringResource(R.string.failed_to_load_files),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.text,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                fontSize = 13.sp,
                color = colors.muted,
                textAlign = TextAlign.Center
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onGrantAccess != null) {
                    Button(
                        onClick = onGrantAccess,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.ink
                        )
                    ) {
                        Text(actionLabel ?: stringResource(R.string.permission_grant_access), fontWeight = FontWeight.SemiBold)
                    }
                }
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (onGrantAccess != null) colors.card else colors.accent,
                        contentColor = if (onGrantAccess != null) colors.text else colors.ink
                    )
                ) {
                    Text(stringResource(R.string.retry), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ShizukuRestrictedAccessCard(
    location: String,
    onAction: (AppAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val context = LocalContext.current
    var isShizukuRunning by remember { mutableStateOf(false) }

    val isShizukuInstalled = remember(context) {
        try {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0) != null
        } catch (e: Exception) {
            false
        }
    }

    LaunchedEffect(location) {
        while (true) {
            val running = try { rikka.shizuku.Shizuku.pingBinder() } catch (e: Exception) { false }
            isShizukuRunning = running
            if (running) {
                val hasPerm = try {
                    rikka.shizuku.Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
                } catch (e: Exception) {
                    false
                }
                if (hasPerm) {
                    onAction(AppAction.Reload)
                    break
                }
            }
            kotlinx.coroutines.delay(2000)
        }
    }

    InnerCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CookieIcon(
                icon = Icons.Outlined.Lock,
                bgColor = ExpressiveTokens.PastelCoral,
                size = 56.dp,
                lobes = 8
            )

            Text(
                text = stringResource(R.string.access_restricted_title),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.text,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.access_restricted_desc),
                fontSize = 13.sp,
                color = colors.muted,
                textAlign = TextAlign.Center
            )

            val statusText = when {
                isShizukuRunning -> stringResource(R.string.shizuku_running_desc)
                isShizukuInstalled -> stringResource(R.string.shizuku_not_running_desc)
                else -> stringResource(R.string.shizuku_not_installed_desc)
            }

            Text(
                text = statusText,
                fontSize = 12.sp,
                color = colors.text.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            when {
                isShizukuRunning -> {
                    Button(
                        onClick = { onAction(AppAction.RequestShizukuAccess) },
                        shape = cornerShape(20f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.ink
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.grant_access_action),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                isShizukuInstalled -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                val launchIntent = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                                if (launchIntent != null) {
                                    context.startActivity(launchIntent)
                                }
                            },
                            shape = cornerShape(20f),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.ink
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Launch,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.open_shizuku_action),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        OutlinedButton(
                            onClick = { onAction(AppAction.Reload) },
                            shape = cornerShape(20f),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.check_again_action),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                else -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                val playIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=moe.shizuku.privileged.api")).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                try {
                                    context.startActivity(playIntent)
                                } catch (e: Exception) {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api")).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    })
                                }
                            },
                            shape = cornerShape(20f),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.ink
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.install_shizuku_action),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        OutlinedButton(
                            onClick = { onAction(AppAction.RequestShizukuAccess) },
                            shape = cornerShape(20f),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.grant_access_action),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class BrowseAddStorageOption(
    val name: String,
    val icon: ImageVector,
    val pastelKey: String,
    val onClick: () -> Unit
)

@Composable
private fun BrowseAddStorageTile(
    option: BrowseAddStorageOption,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val pastel = ExpressiveTokens.categoryPastel(option.pastelKey)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = option.onClick
            )
            .padding(4.dp)
    ) {
        CookieIcon(
            icon = option.icon,
            bgColor = pastel,
            size = 52.dp,
            lobes = cookieLobesForName(option.name)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = option.name,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = LocalAppFont.current,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ConnectCloudPromptContent(
    onConnectGoogleDrive: () -> Unit,
    onConnectMega: () -> Unit,
    onConnectDropbox: () -> Unit,
    onConnectNextcloud: () -> Unit,
    onConnectWebDav: () -> Unit,
    onConnectSftp: () -> Unit,
    onConnectFtp: () -> Unit,
    onConnectSmb: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    LazyColumn(
        modifier = modifier
            .fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 130.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
    ) {
        item {
            SectionContainer {
                InnerCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CookieIcon(
                            icon = Icons.Outlined.Cloud,
                            bgColor = ExpressiveTokens.PastelSky,
                            size = 76.dp,
                            lobes = 10
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.connect_cloud_storage),
                            fontSize = 22.sp,
                            letterSpacing = (-0.4).sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.text,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.connect_cloud_desc),
                            fontSize = 14.sp,
                            color = colors.muted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        item {
            SectionTitle(title = stringResource(R.string.cloud_network_drives))
        }

        item {
            SectionContainer {
                val providers = listOf(
                    BrowseAddStorageOption("Google", Icons.Outlined.Cloud, "images", onConnectGoogleDrive),
                    BrowseAddStorageOption("Mega", Icons.Outlined.Cloud, "archives", onConnectMega),
                    BrowseAddStorageOption("Dropbox", Icons.Outlined.Cloud, "videos", onConnectDropbox),
                    BrowseAddStorageOption("SMB (NAS)", Icons.Outlined.Dns, "large", onConnectSmb),
                    BrowseAddStorageOption("Nextcloud", Icons.Outlined.CloudSync, "downloads", onConnectNextcloud),
                    BrowseAddStorageOption("WebDAV", Icons.Outlined.Http, "docs", onConnectWebDav),
                    BrowseAddStorageOption("SFTP", Icons.Outlined.Security, "apps", onConnectSftp),
                    BrowseAddStorageOption("FTP", Icons.Outlined.FolderShared, "audio", onConnectFtp)
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Two large tiles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        providers.take(2).forEachIndexed { i, p ->
                            ProviderBentoTile(p, ProviderTileSize.Large, i, Modifier.weight(1f))
                        }
                    }
                    // Four compact tiles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        providers.drop(2).take(4).forEachIndexed { i, p ->
                            ProviderBentoTile(p, ProviderTileSize.Small, i, Modifier.weight(1f))
                        }
                    }
                    // Two wide tiles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        providers.drop(6).take(2).forEachIndexed { i, p ->
                            ProviderBentoTile(p, ProviderTileSize.Wide, i, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

private enum class ProviderTileSize { Large, Small, Wide }

@Composable
private fun ProviderBentoTile(
    option: BrowseAddStorageOption,
    size: ProviderTileSize,
    slot: Int,
    modifier: Modifier = Modifier
) {
    val pastel = ExpressiveTokens.categoryPastel(option.pastelKey)
    val onPastel = ExpressiveTokens.OnPastel
    val sTS = cornerScale(0)
    val sTE = cornerScale(1)
    val sBE = cornerScale(2)
    val sBS = cornerScale(3)
    val big = when (size) { ProviderTileSize.Wide -> 38f; ProviderTileSize.Large -> 44f; else -> 30f }
    val tight = when (size) { ProviderTileSize.Wide -> 38f; ProviderTileSize.Large -> 12f; else -> 14f }
    val shape = when {
        size == ProviderTileSize.Wide -> RoundedCornerShape(
            topStart = (38f * sTS).dp, topEnd = (38f * sTE).dp, bottomEnd = (38f * sBE).dp, bottomStart = (38f * sBS).dp
        )
        slot % 2 == 0 -> RoundedCornerShape(
            topStart = (big * sTS).dp, topEnd = (big * sTE).dp,
            bottomEnd = (tight * sBE).dp, bottomStart = (big * sBS).dp
        )
        else -> RoundedCornerShape(
            topStart = (big * sTS).dp, topEnd = (big * sTE).dp,
            bottomEnd = (big * sBE).dp, bottomStart = (tight * sBS).dp
        )
    }
    val height = when (size) {
        ProviderTileSize.Large -> 120.dp
        ProviderTileSize.Small -> 104.dp
        ProviderTileSize.Wide -> 76.dp
    }
    val interactionSource = remember { MutableInteractionSource() }
    val base = modifier
        .height(height)
        .pressScale(pressedScale = 0.95f, interactionSource = interactionSource)
        .clip(shape)
        .background(pastel)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = option.onClick
        )

    when (size) {
        ProviderTileSize.Large -> Column(
            modifier = base.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier.size(48.dp).clip(roundShape()).background(onPastel),
                contentAlignment = Alignment.Center
            ) {
                Icon(option.icon, contentDescription = null, tint = pastel, modifier = Modifier.size(26.dp))
            }
            Text(
                text = option.name,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = onPastel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        ProviderTileSize.Small -> Column(
            modifier = base.padding(horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(option.icon, contentDescription = null, tint = onPastel, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = option.name,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = onPastel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        ProviderTileSize.Wide -> Row(
            modifier = base.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(44.dp).clip(roundShape()).background(onPastel),
                contentAlignment = Alignment.Center
            ) {
                Icon(option.icon, contentDescription = null, tint = pastel, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = option.name,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = onPastel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
// LIST ROW & GRID CARD
// ═══════════════════════════════════════════════════════════════════════

@Composable
internal fun BrowseListRow(
    file: FileItem,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ExpressiveTwoHalfListRow(
        file = file,
        isSelected = isSelected,
        onSelect = onSelect,
        onClick = onClick,
        onMenuClick = onMenuClick,
        modifier = modifier
    )
}

@Composable
internal fun BrowseGridCard(
    file: FileItem,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
    columns: Int = 2,
    modifier: Modifier = Modifier
) {
    ExpressiveTwoHalfGridCard(
        file = file,
        isSelected = isSelected,
        onSelect = onSelect,
        onClick = onClick,
        onMenuClick = onMenuClick,
        columns = columns,
        modifier = modifier
    )
}

private fun fileTypeCategory(name: String): String {
    val ext = name.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "jpg", "jpeg", "png", "gif", "webp" -> "images"
        "mp4", "mkv", "mov", "webm" -> "videos"
        "mp3", "flac", "wav", "m4a", "ogg" -> "audio"
        "pdf", "doc", "docx", "txt" -> "docs"
        "apk" -> "apps"
        "zip", "rar", "7z", "tar" -> "archives"
        else -> "large"
    }
}

// ═══════════════════════════════════════════════════════════════════════
// SORT & FILTER BOTTOM SHEETS
// ═══════════════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SortBottomSheet(
    currentMode: SortMode,
    onDismiss: () -> Unit,
    onSelectMode: (SortMode) -> Unit
) {
    val colors = ExpressiveTheme.colors
    val roundness = LocalCornerRoundness.current
    val sheetRadius = (40f * (roundness * 2f).coerceIn(0f, 1.5f)).dp
    val rowShape = dynamicRoundShape(12f, 18f)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = null,
        containerColor = colors.container,
        shape = RoundedCornerShape(topStart = sheetRadius, topEnd = sheetRadius)
    ) {
        ExpressiveSheetContent(title = stringResource(R.string.sort_by)) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                listOf(
                    SortMode.ALPHABETICAL to stringResource(R.string.sort_name),
                    SortMode.DATE to stringResource(R.string.sort_date_modified),
                    SortMode.SIZE to stringResource(R.string.sort_size_label)
                ).forEach { (mode, label) ->
                    val isSelected = mode == currentMode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(if (isSelected) colors.card else Color.Transparent)
                            .clickable { onSelectMode(mode) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = colors.text,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = colors.accent)
                        }
                    }
                }
            }
        }
    }
}