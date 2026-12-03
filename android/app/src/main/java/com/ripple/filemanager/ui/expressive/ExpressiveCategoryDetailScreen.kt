package com.ripple.filemanager.ui.expressive

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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

    val rawFiles = files ?: state.files

    var searchQuery by rememberSaveable(categoryKey) { mutableStateOf("") }
    var sortOption by rememberSaveable(categoryKey) { mutableStateOf(CategorySortOption.DATE_DESC) }
    var sizeFilter by rememberSaveable(categoryKey) { mutableStateOf(FileSizeFilter.ALL) }
    var letterFilter by rememberSaveable(categoryKey) { mutableStateOf(FileLetterFilter.ALL) }
    var dateFilter by rememberSaveable(categoryKey) { mutableStateOf(FileDateFilter.ALL) }
    var selectedExtension by rememberSaveable(categoryKey) { mutableStateOf<String?>(null) }

    var showSortSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val availableExtensions = remember(rawFiles) {
        extractAvailableExtensions(rawFiles)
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
        rawFiles,
        searchQuery,
        sortOption,
        sizeFilter,
        letterFilter,
        dateFilter,
        selectedExtension
    ) {
        val nowMs = System.currentTimeMillis()
        val queryTrimmed = searchQuery.trim()

        val filtered = rawFiles.filter { file ->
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

    val totalBytes = remember(filteredAndSortedFiles) {
        filteredAndSortedFiles.sumOf { it.sizeBytes }
    }

    val subtitle = remember(filteredAndSortedFiles.size, rawFiles.size, totalBytes, hasAnyFilter) {
        if (filteredAndSortedFiles.isEmpty()) {
            if (hasAnyFilter && rawFiles.isNotEmpty()) "0 of ${rawFiles.size} files" else "0 files"
        } else {
            val countStr = if (hasAnyFilter && filteredAndSortedFiles.size != rawFiles.size) {
                "${filteredAndSortedFiles.size} of ${rawFiles.size} files"
            } else if (filteredAndSortedFiles.size == 1) {
                "1 file"
            } else {
                "${filteredAndSortedFiles.size} files"
            }
            "$countStr • ${formatSize(totalBytes)}"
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
            // PageHeader with Back cookie, category title, count+size subtitle, and 3 right cookie buttons
            PageHeader(
                title = categoryTitle,
                subtitle = subtitle,
                onBack = onBack,
                actions = {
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
                val searchBarShape = getSearchBarShape(LocalIconShapeType.current, LocalCornerRoundness.current)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(searchBarShape)
                            .background(colors.insetCard)
                            .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), searchBarShape)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = colors.muted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            textStyle = TextStyle(
                                fontSize = 14.sp,
                                color = colors.text,
                                fontFamily = LocalAppFont.current
                            ),
                            cursorBrush = SolidColor(colors.accent),
                            decorationBox = { innerTextField ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Filter ${categoryTitle.lowercase()} by name...",
                                        fontSize = 14.sp,
                                        fontFamily = LocalAppFont.current,
                                        color = colors.muted.copy(alpha = 0.7f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                innerTextField()
                            }
                        )
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    tint = colors.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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

            if (state.isLoading && filteredAndSortedFiles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = colors.accent)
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
                                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                            )
                        }
                        item(key = "section_$groupLabel") {
                            SectionContainer {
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
    val sheetRadius = (26f * (roundness * 2f).coerceIn(0f, 1.5f)).dp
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
