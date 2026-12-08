package com.ripple.filemanager.ui.expressive

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.ripple.filemanager.AppAction
import com.ripple.filemanager.AppState
import com.ripple.filemanager.FileItem
import com.ripple.filemanager.ui.formatSize
import com.ripple.filemanager.ui.getFolderAccent
import com.ripple.filemanager.ui.theme.LocalAppFont
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

private enum class CategorySortOption(val label: String, val shortLabel: String) {
    DATE_DESC("Date modified (Newest first)", "Newest"),
    DATE_ASC("Date modified (Oldest first)", "Oldest"),
    NAME_ASC("Name (A to Z)", "A – Z"),
    NAME_DESC("Name (Z to A)", "Z – A"),
    SIZE_DESC("File size (Largest first)", "Largest"),
    SIZE_ASC("File size (Smallest first)", "Smallest")
}

private data class MediaFolderBucket(
    val parentPath: String,
    val folderName: String,
    val pathHint: String,
    val files: List<FileItem>,
    val totalBytes: Long,
    val latestModified: Long,
    val previewFile: FileItem?
)

@Composable
fun ExpressiveCategoryDetailScreen(
    categoryKey: String,
    state: AppState,
    onAction: (AppAction) -> Unit,
    onBack: () -> Unit,
    onTrashClick: () -> Unit,
    onFileClick: (FileItem) -> Unit,
    onFileMenuClick: (FileItem) -> Unit,
    modifier: Modifier = Modifier,
    files: List<FileItem>? = null
) {
    val colors = ExpressiveTheme.colors
    val categoryTitle = remember(categoryKey) { getCategoryTitle(categoryKey) }
    val isMediaFolderCategory = remember(categoryKey) {
        categoryKey.lowercase(Locale.getDefault()) in setOf("image", "images", "video", "videos", "audio", "music")
    }

    val rawFiles = files ?: state.files

    var groupByFolder by rememberSaveable(categoryKey) { mutableStateOf(isMediaFolderCategory) }
    var selectedFolderPath by rememberSaveable(categoryKey) { mutableStateOf<String?>(null) }

    var searchQuery by rememberSaveable(categoryKey) { mutableStateOf("") }
    var sortOption by rememberSaveable(categoryKey) { mutableStateOf(CategorySortOption.DATE_DESC) }
    var sizeFilter by rememberSaveable(categoryKey) { mutableStateOf(FileSizeFilter.ALL) }
    var letterFilter by rememberSaveable(categoryKey) { mutableStateOf(FileLetterFilter.ALL) }
    var dateFilter by rememberSaveable(categoryKey) { mutableStateOf(FileDateFilter.ALL) }
    var selectedExtension by rememberSaveable(categoryKey) { mutableStateOf<String?>(null) }

    var showSortSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val scopedRawFiles = remember(rawFiles, isMediaFolderCategory, groupByFolder, selectedFolderPath) {
        if (isMediaFolderCategory && groupByFolder && selectedFolderPath != null) {
            rawFiles.filter { (File(it.path).parent ?: "") == selectedFolderPath }
        } else {
            rawFiles
        }
    }

    LaunchedEffect(selectedFolderPath, scopedRawFiles.size, rawFiles.size) {
        if (selectedFolderPath != null && rawFiles.isNotEmpty() && scopedRawFiles.isEmpty()) {
            selectedFolderPath = null
        }
    }

    BackHandler(enabled = isMediaFolderCategory && groupByFolder && selectedFolderPath != null) {
        selectedFolderPath = null
    }

    val effectiveBack: () -> Unit = {
        if (isMediaFolderCategory && groupByFolder && selectedFolderPath != null) {
            selectedFolderPath = null
        } else {
            onBack()
        }
    }

    val availableExtensions = remember(scopedRawFiles) {
        extractAvailableExtensions(scopedRawFiles)
    }

    val activeFilterCount = remember(sizeFilter, letterFilter, dateFilter, selectedExtension) {
        countActiveFileFilters(
            sizeFilter = sizeFilter,
            letterFilter = letterFilter,
            dateFilter = dateFilter,
            selectedExtension = selectedExtension
        )
    }
    val hasAnyFilter = searchQuery.isNotBlank() || activeFilterCount > 0

    val filteredAndSortedFiles = remember(
        scopedRawFiles,
        searchQuery,
        sortOption,
        sizeFilter,
        letterFilter,
        dateFilter,
        selectedExtension
    ) {
        val nowMs = System.currentTimeMillis()
        val queryTrimmed = searchQuery.trim()

        val filtered = scopedRawFiles.filter { file ->
            val matchesName = queryTrimmed.isEmpty() || file.name.contains(queryTrimmed, ignoreCase = true)
            matchesName && matchesAdvancedFileFilters(
                file = file,
                sizeFilter = sizeFilter,
                letterFilter = letterFilter,
                dateFilter = dateFilter,
                selectedExtension = selectedExtension,
                nowMs = nowMs
            )
        }

        when (sortOption) {
            CategorySortOption.DATE_DESC -> filtered.sortedByDescending { it.lastModified }
            CategorySortOption.DATE_ASC -> filtered.sortedBy { it.lastModified }
            CategorySortOption.NAME_ASC -> filtered.sortedBy { it.name.lowercase(Locale.getDefault()) }
            CategorySortOption.NAME_DESC -> filtered.sortedByDescending { it.name.lowercase(Locale.getDefault()) }
            CategorySortOption.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
            CategorySortOption.SIZE_ASC -> filtered.sortedBy { it.sizeBytes }
        }
    }

    val isShowingFolderGrid = isMediaFolderCategory && groupByFolder && selectedFolderPath == null

    val folderBuckets = remember(
        rawFiles,
        isShowingFolderGrid,
        searchQuery,
        sortOption,
        sizeFilter,
        letterFilter,
        dateFilter,
        selectedExtension
    ) {
        if (!isShowingFolderGrid) {
            emptyList()
        } else {
            val nowMs = System.currentTimeMillis()
            val queryTrimmed = searchQuery.trim()
            val advFiltered = rawFiles.filter { file ->
                matchesAdvancedFileFilters(
                    file = file,
                    sizeFilter = sizeFilter,
                    letterFilter = letterFilter,
                    dateFilter = dateFilter,
                    selectedExtension = selectedExtension,
                    nowMs = nowMs
                )
            }
            val byParent = advFiltered.groupBy { File(it.path).parent ?: "" }
            val buckets = byParent.mapNotNull { (parentPath, groupFiles) ->
                val folderName = File(parentPath).name.ifBlank { "Internal storage" }
                val parentOfParent = File(parentPath).parentFile?.name.orEmpty()
                val pathHint = when {
                    parentPath.startsWith("/storage/emulated/0/") -> {
                        val rel = parentPath.removePrefix("/storage/emulated/0/")
                        if (rel.contains('/')) rel.substringBeforeLast('/') else ""
                    }
                    parentOfParent.isNotEmpty() -> parentOfParent
                    else -> ""
                }
                val matchingFiles = if (queryTrimmed.isEmpty() || folderName.contains(queryTrimmed, ignoreCase = true) || pathHint.contains(queryTrimmed, ignoreCase = true)) {
                    groupFiles
                } else {
                    groupFiles.filter { it.name.contains(queryTrimmed, ignoreCase = true) }
                }
                if (matchingFiles.isEmpty()) {
                    null
                } else {
                    val newestFile = matchingFiles.maxByOrNull { it.lastModified }
                    MediaFolderBucket(
                        parentPath = parentPath,
                        folderName = folderName,
                        pathHint = pathHint,
                        files = matchingFiles,
                        totalBytes = matchingFiles.sumOf { it.sizeBytes },
                        latestModified = newestFile?.lastModified ?: 0L,
                        previewFile = newestFile
                    )
                }
            }
            when (sortOption) {
                CategorySortOption.DATE_DESC -> buckets.sortedByDescending { it.latestModified }
                CategorySortOption.DATE_ASC -> buckets.sortedBy { it.latestModified }
                CategorySortOption.NAME_ASC -> buckets.sortedBy { it.folderName.lowercase(Locale.getDefault()) }
                CategorySortOption.NAME_DESC -> buckets.sortedByDescending { it.folderName.lowercase(Locale.getDefault()) }
                CategorySortOption.SIZE_DESC -> buckets.sortedByDescending { it.totalBytes }
                CategorySortOption.SIZE_ASC -> buckets.sortedBy { it.totalBytes }
            }
        }
    }

    val totalBytes = remember(filteredAndSortedFiles, folderBuckets, isShowingFolderGrid) {
        if (isShowingFolderGrid) folderBuckets.sumOf { it.totalBytes } else filteredAndSortedFiles.sumOf { it.sizeBytes }
    }

    val headerTitle = remember(categoryTitle, selectedFolderPath, isMediaFolderCategory, groupByFolder) {
        if (isMediaFolderCategory && groupByFolder && selectedFolderPath != null) {
            File(selectedFolderPath!!).name.ifBlank { "Internal storage" }
        } else {
            categoryTitle
        }
    }

    val subtitle = remember(
        isShowingFolderGrid,
        folderBuckets,
        filteredAndSortedFiles.size,
        scopedRawFiles.size,
        totalBytes,
        hasAnyFilter,
        selectedFolderPath,
        categoryTitle
    ) {
        if (isShowingFolderGrid) {
            val fileCount = folderBuckets.sumOf { it.files.size }
            if (folderBuckets.isEmpty()) {
                if (hasAnyFilter && rawFiles.isNotEmpty()) "0 matching folders" else "0 folders"
            } else {
                val folderStr = if (folderBuckets.size == 1) "1 folder" else "${folderBuckets.size} folders"
                val fileStr = if (fileCount == 1) "1 item" else "$fileCount items"
                "$folderStr • $fileStr • ${formatSize(totalBytes)}"
            }
        } else {
            val prefix = if (isMediaFolderCategory && selectedFolderPath != null) "$categoryTitle • " else ""
            if (filteredAndSortedFiles.isEmpty()) {
                if (hasAnyFilter && scopedRawFiles.isNotEmpty()) "${prefix}0 of ${scopedRawFiles.size} files" else "${prefix}0 files"
            } else {
                val countStr = if (hasAnyFilter && filteredAndSortedFiles.size != scopedRawFiles.size) {
                    "${filteredAndSortedFiles.size} of ${scopedRawFiles.size} files"
                } else if (filteredAndSortedFiles.size == 1) {
                    "1 file"
                } else {
                    "${filteredAndSortedFiles.size} files"
                }
                "$prefix$countStr • ${formatSize(totalBytes)}"
            }
        }
    }

    val groupedFiles = remember(filteredAndSortedFiles, sortOption) {
        val map = linkedMapOf<String, MutableList<FileItem>>()
        for (file in filteredAndSortedFiles) {
            val group = when (sortOption) {
                CategorySortOption.DATE_DESC,
                CategorySortOption.DATE_ASC -> getDateGroupLabel(file.lastModified)
                CategorySortOption.NAME_ASC,
                CategorySortOption.NAME_DESC -> getAlphabeticalGroupLabel(file.name)
                CategorySortOption.SIZE_DESC,
                CategorySortOption.SIZE_ASC -> getSizeGroupLabel(file.sizeBytes)
            }
            map.getOrPut(group) { mutableListOf() }.add(file)
        }
        map
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // PageHeader with Back cookie, category/folder title, count+size subtitle, and right cookie buttons
            PageHeader(
                title = headerTitle,
                subtitle = subtitle,
                onBack = effectiveBack,
                actions = {
                    if (!isShowingFolderGrid) {
                        val allSelected = filteredAndSortedFiles.isNotEmpty() && filteredAndSortedFiles.all { state.selectedFiles.contains(it.id) }
                        CookieIconButton(
                            onClick = {
                                if (allSelected) {
                                    onAction(AppAction.SelectNone)
                                } else {
                                    onAction(AppAction.SelectAll(filteredAndSortedFiles.map { it.id }))
                                }
                            },
                            icon = if (allSelected) Icons.Default.Deselect else Icons.Default.SelectAll,
                            bgColor = colors.card,
                            description = if (allSelected) "Deselect all" else "Select all",
                            iconTint = colors.text,
                            size = 38.dp,
                            lobes = 8
                        )
                    }
                    CookieIconButton(
                        onClick = { onAction(AppAction.ToggleViewMode) },
                        icon = if (state.isListMode) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList,
                        bgColor = colors.card,
                        description = if (state.isListMode) "Switch to grid view" else "Switch to list view",
                        iconTint = colors.text,
                        size = 38.dp,
                        lobes = 8
                    )
                    CookieIconButton(
                        onClick = onTrashClick,
                        icon = Icons.Outlined.Delete,
                        bgColor = colors.card,
                        description = "Open bin",
                        iconTint = colors.text,
                        size = 38.dp,
                        lobes = 8
                    )
                }
            )

            // Search bar + Sort & Filter controls
            if (rawFiles.isNotEmpty()) {
                val categoryPlaceholder = if (isShowingFolderGrid) {
                    "Filter ${categoryTitle.lowercase()} folders or files..."
                } else {
                    "Filter ${headerTitle.lowercase()} by name..."
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExpressiveSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = categoryPlaceholder,
                        onAiSearchClick = null,
                        height = 46.dp,
                        baseContainerColor = colors.insetCard
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isMediaFolderCategory && selectedFolderPath == null) {
                            ExpressiveChip(
                                label = if (groupByFolder) "Folders" else "All files",
                                selected = groupByFolder,
                                icon = Icons.Outlined.Folder,
                                iconSize = 17.dp,
                                onClick = { groupByFolder = !groupByFolder }
                            )
                        }

                        ExpressiveChip(
                            label = sortOption.shortLabel,
                            selected = sortOption != CategorySortOption.DATE_DESC,
                            icon = androidx.compose.material.icons.Icons.AutoMirrored.Outlined.Sort,
                            iconSize = 17.dp,
                            onClick = { showSortSheet = true }
                        )

                        ExpressiveChip(
                            label = if (activeFilterCount > 0) "Filter ($activeFilterCount)" else "Filter",
                            selected = activeFilterCount > 0,
                            icon = Icons.Outlined.FilterList,
                            iconSize = 17.dp,
                            onClick = { showFilterSheet = true }
                        )

                        ShowHiddenFilesButton(
                            showHidden = state.showHiddenFiles,
                            onToggle = { onAction(AppAction.SetShowHiddenFiles(!state.showHiddenFiles)) },
                            size = 36.dp
                        )

                        ActiveFileFilterChipsContent(
                            sizeFilter = sizeFilter,
                            letterFilter = letterFilter,
                            dateFilter = dateFilter,
                            selectedExtension = selectedExtension,
                            onClearSize = { sizeFilter = FileSizeFilter.ALL },
                            onClearLetter = { letterFilter = FileLetterFilter.ALL },
                            onClearDate = { dateFilter = FileDateFilter.ALL },
                            onClearExtension = { selectedExtension = null },
                            onClearAll = if (hasAnyFilter) {
                                {
                                    searchQuery = ""
                                    sizeFilter = FileSizeFilter.ALL
                                    letterFilter = FileLetterFilter.ALL
                                    dateFilter = FileDateFilter.ALL
                                    selectedExtension = null
                                }
                            } else null
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val categoryReduced = ExpressiveMotion.isReducedMotion()
            AnimatedContent(
                targetState = if (isMediaFolderCategory && groupByFolder) (selectedFolderPath ?: "__folders__") else "__flat__",
                transitionSpec = {
                    if (categoryReduced) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        val goingIntoFolder = targetState != "__folders__" && initialState == "__folders__"
                        val easing = ExpressiveMotion.EmphasizedEasing
                        if (goingIntoFolder) {
                            (slideInHorizontally(tween(240, easing = easing)) { it / 3 } + fadeIn(ExpressiveMotion.FastTween))
                                .togetherWith(slideOutHorizontally(tween(220, easing = easing)) { -it / 5 } + fadeOut(ExpressiveMotion.FadeTween))
                        } else {
                            (slideInHorizontally(tween(240, easing = easing)) { -it / 5 } + fadeIn(ExpressiveMotion.FastTween))
                                .togetherWith(slideOutHorizontally(tween(220, easing = easing)) { it / 3 } + fadeOut(ExpressiveMotion.FadeTween))
                        }
                    }
                },
                label = "category_folder_nav",
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { _ ->
            if (state.isLoading && (if (isShowingFolderGrid) folderBuckets.isEmpty() else filteredAndSortedFiles.isEmpty())) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = colors.accent)
                }
            } else if (isShowingFolderGrid && folderBuckets.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SectionContainer(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 42.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = if (hasAnyFilter && rawFiles.isNotEmpty()) {
                                    "No folders match the active filters"
                                } else {
                                    getEmptyMessage(categoryKey)
                                },
                                fontSize = 16.sp,
                                fontFamily = LocalAppFont.current,
                                fontWeight = FontWeight.Normal,
                                color = colors.muted,
                                textAlign = TextAlign.Center
                            )
                            if (hasAnyFilter && rawFiles.isNotEmpty()) {
                                ExpressiveChip(
                                    label = "Reset filters",
                                    selected = true,
                                    onClick = {
                                        searchQuery = ""
                                        sizeFilter = FileSizeFilter.ALL
                                        letterFilter = FileLetterFilter.ALL
                                        dateFilter = FileDateFilter.ALL
                                        selectedExtension = null
                                    }
                                )
                            }
                        }
                    }
                }
            } else if (isShowingFolderGrid) {
                AnimatedContent(
                    targetState = state.isListMode,
                    transitionSpec = {
                        if (categoryReduced) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn(ExpressiveMotion.FastTween) togetherWith fadeOut(ExpressiveMotion.FadeTween)
                        }
                    },
                    label = "category_folders_list_grid_toggle",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) { listMode ->
                    if (listMode) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                        ) {
                            items(folderBuckets, key = { it.parentPath }) { bucket ->
                                MediaCategoryFolderRow(
                                    bucket = bucket,
                                    categoryKey = categoryKey,
                                    onClick = { selectedFolderPath = bucket.parentPath },
                                    modifier = Modifier.animateItem(
                                        placementSpec = if (categoryReduced) snap() else ExpressiveMotion.IntOffsetSpringSpec
                                    )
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
                            contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                        ) {
                            items(folderBuckets, key = { it.parentPath }) { bucket ->
                                MediaCategoryFolderCard(
                                    bucket = bucket,
                                    categoryKey = categoryKey,
                                    columns = columns,
                                    onClick = { selectedFolderPath = bucket.parentPath },
                                    modifier = Modifier.animateItem(
                                        placementSpec = if (categoryReduced) snap() else ExpressiveMotion.IntOffsetSpringSpec
                                    )
                                )
                            }
                        }
                    }
                }
            } else if (filteredAndSortedFiles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SectionContainer(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 42.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = if (hasAnyFilter && rawFiles.isNotEmpty()) {
                                    "No files match the active filters"
                                } else {
                                    getEmptyMessage(categoryKey)
                                },
                                fontSize = 16.sp,
                                fontFamily = LocalAppFont.current,
                                fontWeight = FontWeight.Normal,
                                color = colors.muted,
                                textAlign = TextAlign.Center
                            )
                            if (hasAnyFilter && rawFiles.isNotEmpty()) {
                                ExpressiveChip(
                                    label = "Reset filters",
                                    selected = true,
                                    onClick = {
                                        searchQuery = ""
                                        sizeFilter = FileSizeFilter.ALL
                                        letterFilter = FileLetterFilter.ALL
                                        dateFilter = FileDateFilter.ALL
                                        selectedExtension = null
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                ) {
                    groupedFiles.forEach { (groupLabel, filesInGroup) ->
                        item(key = "header_$groupLabel") {
                            Text(
                                text = groupLabel,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = LocalAppFont.current,
                                color = colors.muted,
                                modifier = Modifier
                                    .animateItem(placementSpec = ExpressiveMotion.IntOffsetSpringSpec)
                                    .padding(start = 4.dp, bottom = 4.dp)
                            )
                        }
                        item(key = "section_$groupLabel") {
                            SectionContainer(
                                modifier = Modifier.animateItem(placementSpec = ExpressiveMotion.IntOffsetSpringSpec)
                            ) {
                                val reduced = ExpressiveMotion.isReducedMotion()
                                androidx.compose.animation.AnimatedContent(
                                    targetState = state.isListMode,
                                    transitionSpec = {
                                        if (reduced) {
                                            androidx.compose.animation.fadeIn(androidx.compose.animation.core.snap()) togetherWith androidx.compose.animation.fadeOut(androidx.compose.animation.core.snap())
                                        } else {
                                            androidx.compose.animation.fadeIn(ExpressiveMotion.FastTween) togetherWith androidx.compose.animation.fadeOut(ExpressiveMotion.FadeTween)
                                        }
                                    },
                                    label = "category_list_grid_toggle"
                                ) { listMode ->
                                    if (listMode) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            filesInGroup.forEach { file ->
                                                CategoryFileRow(
                                                    file = file,
                                                    isSelected = state.selectedFiles.contains(file.id),
                                                    onSelect = { onAction(AppAction.ToggleSelection(file.id)) },
                                                    onClick = { onFileClick(file) },
                                                    onMenuClick = { onFileMenuClick(file) }
                                                )
                                            }
                                        }
                                    } else {
                                        val columns = state.gridColumns.coerceIn(2, 4)
                                        val rows = filesInGroup.chunked(columns)
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            rows.forEach { rowFiles ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    rowFiles.forEach { file ->
                                                        CategoryGridCard(
                                                            file = file,
                                                            isSelected = state.selectedFiles.contains(file.id),
                                                            columns = columns,
                                                            onSelect = { onAction(AppAction.ToggleSelection(file.id)) },
                                                            onClick = { onFileClick(file) },
                                                            onMenuClick = { onFileMenuClick(file) },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                    if (rowFiles.size < columns) {
                                                        repeat(columns - rowFiles.size) {
                                                            Spacer(modifier = Modifier.weight(1f))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (showSortSheet) {
        CategorySortBottomSheet(
            currentSort = sortOption,
            onDismiss = { showSortSheet = false },
            onSelectSort = {
                sortOption = it
                showSortSheet = false
            }
        )
    }

    if (showFilterSheet) {
        ExpressiveFileFilterBottomSheet(
            sizeFilter = sizeFilter,
            letterFilter = letterFilter,
            dateFilter = dateFilter,
            selectedExtension = selectedExtension,
            availableExtensions = availableExtensions,
            onSizeChange = { sizeFilter = it },
            onLetterChange = { letterFilter = it },
            onDateChange = { dateFilter = it },
            onExtensionChange = { selectedExtension = it },
            onResetAll = {
                sizeFilter = FileSizeFilter.ALL
                letterFilter = FileLetterFilter.ALL
                dateFilter = FileDateFilter.ALL
                selectedExtension = null
            },
            onDismiss = { showFilterSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategorySortBottomSheet(
    currentSort: CategorySortOption,
    onDismiss: () -> Unit,
    onSelectSort: (CategorySortOption) -> Unit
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
        ExpressiveSheetContent(title = "Sort by") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CategorySortOption.values().forEach { option ->
                    val isSelected = option == currentSort
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(if (isSelected) colors.card else Color.Transparent)
                            .clickable { onSelectSort(option) }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = option.label,
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontFamily = LocalAppFont.current,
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

private fun getAlphabeticalGroupLabel(name: String): String {
    val ch = name.firstOrNull()?.uppercaseChar() ?: return "#"
    return if (ch in 'A'..'Z') ch.toString() else "0–9 / Symbols"
}

private fun getSizeGroupLabel(bytes: Long): String {
    return when {
        bytes >= 100L * 1024L * 1024L -> "> 100 MB"
        bytes >= 10L * 1024L * 1024L -> "10 MB – 100 MB"
        bytes >= 1024L * 1024L -> "1 MB – 10 MB"
        bytes >= 100L * 1024L -> "100 KB – 1 MB"
        else -> "< 100 KB"
    }
}

@Composable
private fun CategoryFileRow(
    file: FileItem,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    ExpressiveTwoHalfListRow(
        file = file,
        isSelected = isSelected,
        onSelect = onSelect,
        onClick = onClick,
        onMenuClick = onMenuClick
    )
}

@Composable
private fun CategoryGridCard(
    file: FileItem,
    isSelected: Boolean,
    columns: Int,
    onSelect: () -> Unit,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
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

@Composable
private fun MediaCategoryFolderRow(
    bucket: MediaFolderBucket,
    categoryKey: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val folderAccent = getFolderAccent(bucket.folderName)
    val rowShape = dynamicRoundShape(22f)
    val interactionSource = remember { MutableInteractionSource() }
    val countLabel = if (bucket.files.size == 1) "1 item" else "${bucket.files.size} items"
    val metaLine = buildString {
        append(countLabel)
        append(" · ")
        append(formatSize(bucket.totalBytes))
        if (bucket.pathHint.isNotEmpty()) {
            append(" · ")
            append(bucket.pathHint)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(pressedScale = 0.985f, interactionSource = interactionSource)
            .clip(rowShape)
            .background(colors.card)
            .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), rowShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MediaFolderPreviewBox(
                bucket = bucket,
                categoryKey = categoryKey,
                folderAccent = folderAccent,
                modifier = Modifier
                    .width(66.dp)
                    .fillMaxHeight()
                    .defaultMinSize(minHeight = 62.dp)
            )
            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .fillMaxHeight()
                    .background(colors.line.copy(alpha = (colors.lineAlpha * 0.7f).coerceIn(0f, 1f)))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
            ) {
                Text(
                    text = bucket.folderName,
                    fontFamily = LocalAppFont.current,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = metaLine,
                    fontFamily = LocalAppFont.current,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = colors.muted,
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(20.dp)
            )
        }
    }
}

@Composable
private fun MediaCategoryFolderCard(
    bucket: MediaFolderBucket,
    categoryKey: String,
    columns: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val folderAccent = getFolderAccent(bucket.folderName)
    val sTS = cornerScale(0)
    val sTE = cornerScale(1)
    val sBE = cornerScale(2)
    val sBS = cornerScale(3)
    val bigBase = when {
        columns >= 4 -> 14f
        columns == 3 -> 22f
        else -> 30f
    }
    val cardShape = RoundedCornerShape(
        topStart = (bigBase * sTS).dp,
        topEnd = (bigBase * sTE).dp,
        bottomEnd = (bigBase * sBE).dp,
        bottomStart = (bigBase * sBS).dp
    )
    val sizeScale = LocalGridCardScale.current.coerceIn(0.70f, 1.35f)
    val topHeight = (when {
        columns >= 4 -> 58f
        columns == 3 -> 72f
        else -> 90f
    } * sizeScale).dp
    val bottomMinHeight = (when {
        columns >= 4 -> 46f
        columns == 3 -> 54f
        else -> 62f
    } * sizeScale).dp
    val titleFontSize = when {
        columns >= 4 -> 11.sp
        columns == 3 -> 12.sp
        else -> 13.5.sp
    }
    val metaFontSize = when {
        columns >= 4 -> 9.5.sp
        columns == 3 -> 10.sp
        else -> 11.sp
    }
    val countLabel = if (bucket.files.size == 1) "1 item" else "${bucket.files.size} items"
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(pressedScale = 0.97f, interactionSource = interactionSource)
            .clip(cardShape)
            .background(folderAccent)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            MediaFolderPreviewBox(
                bucket = bucket,
                categoryKey = categoryKey,
                folderAccent = folderAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topHeight)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = bottomMinHeight)
                    .padding(
                        horizontal = when {
                            columns >= 4 -> 8.dp
                            columns == 3 -> 10.dp
                            else -> 12.dp
                        },
                        vertical = when {
                            columns >= 4 -> 5.dp
                            columns == 3 -> 6.dp
                            else -> 8.dp
                        }
                    ),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
            ) {
                Text(
                    text = bucket.folderName,
                    fontFamily = LocalAppFont.current,
                    fontSize = titleFontSize,
                    lineHeight = if (columns >= 4) 14.sp else if (columns == 3) 15.sp else 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = ExpressiveTokens.OnPastel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$countLabel · ${formatSize(bucket.totalBytes)}",
                    fontFamily = LocalAppFont.current,
                    fontSize = metaFontSize,
                    color = ExpressiveTokens.OnPastel.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MediaFolderPreviewBox(
    bucket: MediaFolderBucket,
    categoryKey: String,
    folderAccent: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val preview = bucket.previewFile
    val isVisualCategory = categoryKey.lowercase(Locale.getDefault()) in setOf("image", "images", "video", "videos")
    val isVideo = categoryKey.lowercase(Locale.getDefault()) in setOf("video", "videos")
    var loadFailed by remember(preview?.path) { mutableStateOf(false) }

    Box(
        modifier = modifier.background(folderAccent),
        contentAlignment = Alignment.Center
    ) {
        if (isVisualCategory && preview != null && preview.path.isNotEmpty() && !loadFailed) {
            val request = remember(preview.path, isVideo) {
                ImageRequest.Builder(context)
                    .data(File(preview.path))
                    .apply {
                        if (isVideo) videoFrameMillis(1000L)
                    }
                    .listener(onError = { _, _ -> loadFailed = true })
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = bucket.folderName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle folder badge in bottom-start corner
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(5.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
        } else {
            CookieIcon(
                icon = if (isVideo) Icons.Outlined.VideoLibrary else if (isVisualCategory) Icons.Outlined.PhotoLibrary else Icons.Outlined.LibraryMusic,
                bgColor = ExpressiveTokens.OnPastel,
                iconTint = folderAccent,
                size = 38.dp,
                lobes = cookieLobesForName(bucket.folderName)
            )
        }
    }
}

private fun getCategoryTitle(categoryKey: String): String {
    return when (categoryKey.lowercase(Locale.getDefault())) {
        "image", "images" -> "Images"
        "video", "videos" -> "Videos"
        "audio" -> "Audio"
        "doc", "docs", "documents" -> "Documents"
        "apk", "app", "apps" -> "Apps"
        "download", "downloads" -> "Downloads"
        "archive", "archives" -> "Archives"
        "large", "largefiles", "other files", "other" -> "Other files"
        "duplicates", "duplicate" -> "Duplicates"
        "empty folders", "empty_folders" -> "Empty folders"
        else -> categoryKey.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }
}

private fun getEmptyMessage(categoryKey: String): String {
    return when (categoryKey.lowercase(Locale.getDefault())) {
        "image", "images" -> "No images found"
        "video", "videos" -> "No videos found"
        "audio" -> "No audio files found"
        "doc", "docs", "documents" -> "No documents found"
        "apk", "app", "apps" -> "No apps found"
        "download", "downloads" -> "No downloads found"
        "archive", "archives" -> "No archives found"
        "large", "largefiles", "other files", "other" -> "No other files found"
        "duplicates", "duplicate" -> "No duplicates found"
        "empty folders", "empty_folders" -> "No empty folders found"
        else -> "No files found"
    }
}

private fun getDateGroupLabel(timestamp: Long): String {
    if (timestamp <= 0L) return "Earlier"
    val calFile = Calendar.getInstance().apply { timeInMillis = timestamp }
    val calNow = Calendar.getInstance()

    val fileYear = calFile.get(Calendar.YEAR)
    val fileDay = calFile.get(Calendar.DAY_OF_YEAR)
    val nowYear = calNow.get(Calendar.YEAR)
    val nowDay = calNow.get(Calendar.DAY_OF_YEAR)

    if (fileYear == nowYear && fileDay == nowDay) {
        return "Today"
    }

    calNow.add(Calendar.DAY_OF_YEAR, -1)
    if (fileYear == calNow.get(Calendar.YEAR) && fileDay == calNow.get(Calendar.DAY_OF_YEAR)) {
        return "Yesterday"
    }

    return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestamp))
}

private fun fileTypeCategory(name: String): String {
    val ext = name.substringAfterLast('.', "").lowercase(Locale.getDefault())
    return when (ext) {
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic" -> "images"
        "mp4", "mkv", "mov", "webm", "avi" -> "videos"
        "mp3", "flac", "wav", "m4a", "ogg" -> "audio"
        "pdf", "doc", "docx", "txt", "xls", "xlsx", "ppt", "pptx" -> "docs"
        "apk", "xapk" -> "apps"
        "zip", "rar", "7z", "tar", "gz" -> "archives"
        else -> "large"
    }
}

private fun fileIconForCategory(type: String, ext: String): ImageVector {
    return when {
        type == "folder" -> Icons.Outlined.Folder
        ext in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic") -> Icons.Outlined.Image
        ext in setOf("mp4", "mkv", "mov", "webm", "avi") -> Icons.Outlined.VideoFile
        ext in setOf("mp3", "flac", "wav", "m4a", "ogg") -> Icons.Outlined.AudioFile
        ext in setOf("pdf", "doc", "docx", "txt", "xls", "xlsx", "ppt", "pptx") -> Icons.Outlined.Description
        ext in setOf("apk", "xapk") -> Icons.Outlined.Apps
        ext in setOf("zip", "rar", "7z", "tar", "gz") -> Icons.Outlined.Archive
        else -> Icons.AutoMirrored.Outlined.InsertDriveFile
    }
}
