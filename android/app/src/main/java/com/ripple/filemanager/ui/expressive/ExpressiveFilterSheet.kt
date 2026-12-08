package com.ripple.filemanager.ui.expressive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ripple.filemanager.FileItem
import com.ripple.filemanager.R
import com.ripple.filemanager.ui.theme.LocalAppFont
import java.util.Calendar
import java.util.Locale

enum class FileSizeFilter(val label: String) {
    ALL("All sizes"),
    TINY("< 100 KB"),
    SMALL("100 KB – 1 MB"),
    MEDIUM("1 MB – 10 MB"),
    LARGE("10 MB – 100 MB"),
    HUGE("> 100 MB");

    fun matches(bytes: Long): Boolean = when (this) {
        ALL -> true
        TINY -> bytes < 100L * 1024L
        SMALL -> bytes in (100L * 1024L) until (1024L * 1024L)
        MEDIUM -> bytes in (1024L * 1024L) until (10L * 1024L * 1024L)
        LARGE -> bytes in (10L * 1024L * 1024L) until (100L * 1024L * 1024L)
        HUGE -> bytes >= 100L * 1024L * 1024L
    }
}

enum class FileLetterFilter(val label: String) {
    ALL("All names"),
    A_F("A – F"),
    G_L("G – L"),
    M_R("M – R"),
    S_Z("S – Z"),
    OTHER("0–9 & Symbols");

    fun matches(name: String): Boolean {
        if (this == ALL) return true
        val ch = name.firstOrNull()?.uppercaseChar() ?: return this == OTHER
        return when (this) {
            A_F -> ch in 'A'..'F'
            G_L -> ch in 'G'..'L'
            M_R -> ch in 'M'..'R'
            S_Z -> ch in 'S'..'Z'
            OTHER -> ch !in 'A'..'Z'
            ALL -> true
        }
    }
}

enum class FileDateFilter(val label: String) {
    ALL("Any time"),
    TODAY("Today"),
    WEEK("Last 7 days"),
    MONTH("Last 30 days"),
    OLDER("Older than 30 days");

    fun matches(timestamp: Long, nowMs: Long): Boolean {
        if (this == ALL) return true
        if (timestamp <= 0L) return this == OLDER
        val diff = nowMs - timestamp
        val dayMs = 24L * 60L * 60L * 1000L
        return when (this) {
            TODAY -> {
                val c1 = Calendar.getInstance().apply { timeInMillis = timestamp }
                val c2 = Calendar.getInstance().apply { timeInMillis = nowMs }
                c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) && c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
            }
            WEEK -> diff <= 7L * dayMs
            MONTH -> diff <= 30L * dayMs
            OLDER -> diff > 30L * dayMs
            ALL -> true
        }
    }
}

fun extractAvailableExtensions(files: List<FileItem>): List<Pair<String, Int>> {
    return files
        .mapNotNull { file ->
            if (file.type == "folder") return@mapNotNull null
            val ext = file.name.substringAfterLast('.', "").lowercase(Locale.getDefault())
            if (ext.isNotBlank() && ext.length <= 8) ext else null
        }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedByDescending { it.value }
        .map { it.key to it.value }
}

fun matchesFileCategoryFilter(file: FileItem, categoryFilter: String): Boolean {
    return when (categoryFilter.lowercase(Locale.getDefault())) {
        "all", "" -> true
        "folders", "folder" -> file.type == "folder"
        "image", "images" -> file.type == "image"
        "video", "videos" -> file.type == "video"
        "audio", "music" -> file.type == "audio"
        "doc", "docs" -> file.type == "doc" || file.kind == "doc"
        "apk", "apps" -> file.type == "apk"
        "archive", "archives" -> file.type == "archive" || file.kind == "archive"
        else -> true
    }
}

fun matchesAdvancedFileFilters(
    file: FileItem,
    categoryFilter: String = "all",
    sizeFilter: FileSizeFilter = FileSizeFilter.ALL,
    letterFilter: FileLetterFilter = FileLetterFilter.ALL,
    dateFilter: FileDateFilter = FileDateFilter.ALL,
    selectedExtension: String? = null,
    nowMs: Long = System.currentTimeMillis()
): Boolean {
    if (!matchesFileCategoryFilter(file, categoryFilter)) return false
    if (!letterFilter.matches(file.name)) return false
    if (!dateFilter.matches(file.lastModified, nowMs)) return false
    if (sizeFilter != FileSizeFilter.ALL) {
        if (file.type == "folder" || !sizeFilter.matches(file.sizeBytes)) return false
    }
    if (selectedExtension != null) {
        if (file.type == "folder") return false
        val ext = file.name.substringAfterLast('.', "")
        if (!ext.equals(selectedExtension, ignoreCase = true)) return false
    }
    return true
}

fun countActiveFileFilters(
    categoryFilter: String = "all",
    sizeFilter: FileSizeFilter = FileSizeFilter.ALL,
    letterFilter: FileLetterFilter = FileLetterFilter.ALL,
    dateFilter: FileDateFilter = FileDateFilter.ALL,
    selectedExtension: String? = null
): Int {
    var count = 0
    if (categoryFilter != "all" && categoryFilter.isNotBlank()) count++
    if (sizeFilter != FileSizeFilter.ALL) count++
    if (letterFilter != FileLetterFilter.ALL) count++
    if (dateFilter != FileDateFilter.ALL) count++
    if (selectedExtension != null) count++
    return count
}

@Composable
fun browseCategoryFilterLabel(categoryFilter: String): String = when (categoryFilter) {
    "folders" -> "Folders"
    "image", "images" -> stringResource(R.string.cat_images)
    "video", "videos" -> stringResource(R.string.cat_videos)
    "audio", "music" -> stringResource(R.string.cat_audio)
    "doc", "docs" -> stringResource(R.string.cat_docs)
    "apk", "apps" -> stringResource(R.string.cat_apps)
    "archive", "archives" -> stringResource(R.string.cat_archives)
    else -> stringResource(R.string.all_files)
}

@Composable
fun ActiveFileFilterChipsContent(
    categoryFilter: String = "all",
    sizeFilter: FileSizeFilter,
    letterFilter: FileLetterFilter,
    dateFilter: FileDateFilter,
    selectedExtension: String?,
    onClearCategory: (() -> Unit)? = null,
    onClearSize: () -> Unit,
    onClearLetter: () -> Unit,
    onClearDate: () -> Unit,
    onClearExtension: () -> Unit,
    onClearAll: (() -> Unit)? = null
) {
    if (categoryFilter != "all" && onClearCategory != null) {
        ExpressiveChip(
            label = browseCategoryFilterLabel(categoryFilter),
            selected = true,
            icon = Icons.Outlined.FilterList,
            iconSize = 15.dp,
            onClick = onClearCategory
        )
    }

    if (sizeFilter != FileSizeFilter.ALL) {
        ExpressiveChip(
            label = sizeFilter.label,
            selected = true,
            icon = Icons.Outlined.Storage,
            iconSize = 15.dp,
            onClick = onClearSize
        )
    }

    if (letterFilter != FileLetterFilter.ALL) {
        ExpressiveChip(
            label = letterFilter.label,
            selected = true,
            icon = Icons.Outlined.SortByAlpha,
            iconSize = 15.dp,
            onClick = onClearLetter
        )
    }

    if (selectedExtension != null) {
        ExpressiveChip(
            label = ".${selectedExtension.uppercase()}",
            selected = true,
            onClick = onClearExtension
        )
    }

    if (dateFilter != FileDateFilter.ALL) {
        ExpressiveChip(
            label = dateFilter.label,
            selected = true,
            icon = Icons.Outlined.CalendarToday,
            iconSize = 15.dp,
            onClick = onClearDate
        )
    }

    if (onClearAll != null) {
        ExpressiveChip(
            label = "Clear all",
            selected = false,
            icon = Icons.Default.Close,
            iconSize = 16.dp,
            onClick = onClearAll
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpressiveFileFilterBottomSheet(
    sizeFilter: FileSizeFilter,
    letterFilter: FileLetterFilter,
    dateFilter: FileDateFilter,
    selectedExtension: String?,
    availableExtensions: List<Pair<String, Int>>,
    onSizeChange: (FileSizeFilter) -> Unit,
    onLetterChange: (FileLetterFilter) -> Unit,
    onDateChange: (FileDateFilter) -> Unit,
    onExtensionChange: (String?) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit,
    categoryFilter: String = "all",
    onCategoryChange: ((String) -> Unit)? = null
) {
    val colors = ExpressiveTheme.colors
    val roundness = LocalCornerRoundness.current
    val sheetRadius = (40f * (roundness * 2f).coerceIn(0f, 1.5f)).dp
    val btnShape = dynamicRoundShape(14f, 20f)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = null,
        containerColor = colors.container,
        shape = RoundedCornerShape(topStart = sheetRadius, topEnd = sheetRadius)
    ) {
        ExpressiveSheetContent(title = "Filter files") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Category filter (shown in Browse / Storage / Cloud)
                if (onCategoryChange != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Category",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = LocalAppFont.current,
                            color = colors.muted
                        )
                        val categoryOptions = listOf(
                            "all" to stringResource(R.string.all_files),
                            "folders" to "Folders",
                            "image" to stringResource(R.string.cat_images),
                            "video" to stringResource(R.string.cat_videos),
                            "audio" to stringResource(R.string.cat_audio),
                            "doc" to stringResource(R.string.cat_docs),
                            "apk" to stringResource(R.string.cat_apps),
                            "archive" to stringResource(R.string.cat_archives)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            categoryOptions.forEach { (key, label) ->
                                ExpressiveChip(
                                    label = label,
                                    selected = categoryFilter == key,
                                    onClick = { onCategoryChange(key) }
                                )
                            }
                        }
                    }
                }

                // Alphabetical naming filter
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Alphabetical Name",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FileLetterFilter.values().forEach { letter ->
                            ExpressiveChip(
                                label = letter.label,
                                selected = letter == letterFilter,
                                onClick = { onLetterChange(letter) }
                            )
                        }
                    }
                }

                // File Size filter
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "File Size",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FileSizeFilter.values().forEach { size ->
                            ExpressiveChip(
                                label = size.label,
                                selected = size == sizeFilter,
                                onClick = { onSizeChange(size) }
                            )
                        }
                    }
                }

                // Date Modified filter
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Date Modified",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FileDateFilter.values().forEach { date ->
                            ExpressiveChip(
                                label = date.label,
                                selected = date == dateFilter,
                                onClick = { onDateChange(date) }
                            )
                        }
                    }
                }

                // File format / Extension filter
                if (availableExtensions.size > 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "File Type",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = LocalAppFont.current,
                            color = colors.muted
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExpressiveChip(
                                label = "All types",
                                selected = selectedExtension == null,
                                onClick = { onExtensionChange(null) }
                            )
                            availableExtensions.take(16).forEach { (ext, count) ->
                                ExpressiveChip(
                                    label = ".${ext.uppercase()} ($count)",
                                    selected = selectedExtension.equals(ext, ignoreCase = true),
                                    onClick = {
                                        onExtensionChange(if (selectedExtension.equals(ext, ignoreCase = true)) null else ext)
                                    }
                                )
                            }
                        }
                    }
                }

                // Footer Reset / Done actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onResetAll,
                        shape = btnShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Reset all", fontFamily = LocalAppFont.current, color = colors.text)
                    }
                    Button(
                        onClick = onDismiss,
                        shape = btnShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.ink
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Apply", fontWeight = FontWeight.SemiBold, fontFamily = LocalAppFont.current)
                    }
                }
            }
        }
    }
}
