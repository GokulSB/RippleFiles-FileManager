package com.ripple.filemanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lens
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ripple.filemanager.AppAction
import com.ripple.filemanager.AppState
import com.ripple.filemanager.CategoryCardStyle
import com.ripple.filemanager.FolderContainerStyle
import com.ripple.filemanager.HomeCategoryLayoutDefaults
import com.ripple.filemanager.HomeCategorySize
import com.ripple.filemanager.IconShapeType
import com.ripple.filemanager.SearchBarStyle
import com.ripple.filemanager.StorageCardMetric
import com.ripple.filemanager.StorageCardStyle
import com.ripple.filemanager.ui.expressive.CategoryCardStylePreview
import com.ripple.filemanager.ui.expressive.ExpressiveChip
import com.ripple.filemanager.ui.expressive.ExpressiveSlider
import com.ripple.filemanager.ui.expressive.ExpressiveStorageCard
import com.ripple.filemanager.ui.expressive.ExpressiveSwitch
import com.ripple.filemanager.ui.expressive.ExpressiveTheme
import com.ripple.filemanager.ui.expressive.ExpressiveTokens
import com.ripple.filemanager.ui.expressive.FolderContainerStylePreview
import com.ripple.filemanager.ui.expressive.FolderIconShape
import com.ripple.filemanager.ui.expressive.HomeCategoryLayoutGrid
import com.ripple.filemanager.ui.expressive.IconShapes
import com.ripple.filemanager.ui.expressive.InnerCard
import com.ripple.filemanager.ui.expressive.PageHeader
import com.ripple.filemanager.ui.expressive.SearchBarStylePreview
import com.ripple.filemanager.ui.expressive.SectionContainer
import com.ripple.filemanager.ui.expressive.StorageCardStylePreview
import com.ripple.filemanager.ui.expressive.cornerShape
import com.ripple.filemanager.ui.expressive.pressScale
import com.ripple.filemanager.ui.theme.LocalAppFont

@Composable
fun ThemingStudioScreen(
    state: AppState,
    onAction: (AppAction) -> Unit,
    onBack: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val haptics = com.ripple.filemanager.haptics.rememberHapticsController { state.haptics }
    val hapticAction: (AppAction) -> Unit = remember(onAction, haptics) {
        { action ->
            haptics.settingsToggle()
            onAction(action)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        PageHeader(
            title = "Theming Studio",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(
                bottom = 40.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            )
        ) {
            // 1. Shapes, Typography & Scale
            item(key = "studio_shapes_typography") {
                SectionContainer {
                    InnerCard(cornerRadius = 24.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            StudioSectionHeader(
                                title = "Shapes & Typography",
                                subtitle = "Icon geometry, corners, font family & UI scale"
                            )

                            // Icon shape
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Icon shape", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.text)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconShapeType.selectableShapes.forEach { shapeType ->
                                        val isSelected = state.iconShapeSetting == shapeType
                                        val previewShape = IconShapes.canonical(shapeType)
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                hapticAction(AppAction.SetIconShape(shapeType))
                                            }
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(previewShape)
                                                    .background(colors.accent)
                                                    .then(
                                                        if (isSelected) Modifier.border(2.dp, colors.text, previewShape)
                                                        else Modifier
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isSelected) {
                                                    Icon(Icons.Default.Check, contentDescription = "Selected", tint = colors.ink, modifier = Modifier.size(18.dp))
                                                } else if (shapeType == IconShapeType.AUTO) {
                                                    Icon(Icons.Outlined.Casino, contentDescription = "Auto", tint = colors.ink.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            Text(
                                                text = shapeType.label,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                fontFamily = LocalAppFont.current,
                                                color = if (isSelected) colors.text else colors.muted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                if (state.iconShapeSetting == IconShapeType.AUTO) {
                                    Text(
                                        text = "Changes each time you open the app",
                                        fontSize = 12.sp,
                                        fontFamily = LocalAppFont.current,
                                        color = colors.muted
                                    )
                                }
                            }

                            // Font style
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Font style", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.text)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("Outfit", "System", "Skyline Ledger", "Roboto", "Google Sans", "Poppins").forEach { style ->
                                        ExpressiveChip(
                                            label = style,
                                            selected = state.fontStyle == style,
                                            onClick = { hapticAction(AppAction.SetFontStyle(style)) }
                                        )
                                    }
                                }
                            }

                            // Invert text color
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Invert text color", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.text)
                                    Text("Text on accent surfaces", fontSize = 12.sp, color = colors.muted)
                                }
                                ExpressiveSwitch(
                                    checked = state.invertText,
                                    onCheckedChange = { hapticAction(AppAction.SetInvertText(it)) }
                                )
                            }

                            // Corner roundness slider
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Corner roundness", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.text)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CropSquare, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    ExpressiveSlider(
                                        value = state.cornerRoundness,
                                        onValueChange = { onAction(AppAction.SetCornerRoundness(it)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(Icons.Default.Lens, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
                                }
                            }

                            // Custom per-corner radius
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Custom corner radius", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.text)
                                        Text("Adjust each corner separately", fontSize = 12.sp, color = colors.muted)
                                    }
                                    ExpressiveSwitch(
                                        checked = state.cornerCustomEnabled,
                                        onCheckedChange = {
                                            hapticAction(
                                                AppAction.SetCornerSettings(
                                                    it,
                                                    state.cornerTopStart,
                                                    state.cornerTopEnd,
                                                    state.cornerBottomEnd,
                                                    state.cornerBottomStart
                                                )
                                            )
                                        }
                                    )
                                }
                                if (state.cornerCustomEnabled) {
                                    Text("Top left", fontSize = 12.sp, color = colors.muted)
                                    ExpressiveSlider(
                                        value = state.cornerTopStart,
                                        onValueChange = {
                                            onAction(AppAction.SetCornerSettings(true, it, state.cornerTopEnd, state.cornerBottomEnd, state.cornerBottomStart))
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text("Top right", fontSize = 12.sp, color = colors.muted)
                                    ExpressiveSlider(
                                        value = state.cornerTopEnd,
                                        onValueChange = {
                                            onAction(AppAction.SetCornerSettings(true, state.cornerTopStart, it, state.cornerBottomEnd, state.cornerBottomStart))
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text("Bottom right", fontSize = 12.sp, color = colors.muted)
                                    ExpressiveSlider(
                                        value = state.cornerBottomEnd,
                                        onValueChange = {
                                            onAction(AppAction.SetCornerSettings(true, state.cornerTopStart, state.cornerTopEnd, it, state.cornerBottomStart))
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text("Bottom left", fontSize = 12.sp, color = colors.muted)
                                    ExpressiveSlider(
                                        value = state.cornerBottomStart,
                                        onValueChange = {
                                            onAction(AppAction.SetCornerSettings(true, state.cornerTopStart, state.cornerTopEnd, state.cornerBottomEnd, it))
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            // App scale (overall DPI)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("App scale (DPI)", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.text)
                                        Text("Make everything smaller or larger. 100% is the default.", fontSize = 12.sp, color = colors.muted)
                                    }
                                    Text(
                                        text = "${kotlin.math.round(state.uiScale * 100).toInt()}%",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.text
                                    )
                                }
                                ExpressiveSlider(
                                    value = state.uiScale,
                                    onValueChange = {
                                        val stepped = (kotlin.math.round(it * 20f) / 20f).coerceIn(0.8f, 1.3f)
                                        if (stepped != state.uiScale) onAction(AppAction.SetUiScale(stepped))
                                    },
                                    valueRange = 0.8f..1.3f,
                                    steps = 9,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (state.uiScale != 1.0f) {
                                    TextButton(onClick = { hapticAction(AppAction.SetUiScale(1.0f)) }) {
                                        Text("Reset to 100%", color = colors.accent, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Browse & Search Styles
            item(key = "studio_browse_search_styles") {
                SectionContainer {
                    InnerCard(cornerRadius = 24.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            StudioSectionHeader(
                                title = "Browse & Search Styles",
                                subtitle = "Folder cards, folder icons & search bar"
                            )

                            // Folder container style
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Folder container style", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.text)
                                Text("Changes how folder cards appear in Browse and Cloud", fontSize = 12.sp, color = colors.muted)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FolderContainerStyle.entries.forEach { style ->
                                        val isSelected = state.folderContainerStyle == style
                                        val styleInteraction = remember { MutableInteractionSource() }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .pressScale(pressedScale = 0.94f, interactionSource = styleInteraction)
                                                .clickable(interactionSource = styleInteraction, indication = null) {
                                                    hapticAction(AppAction.SetFolderContainerStyle(style))
                                                }
                                        ) {
                                            FolderContainerStylePreview(
                                                style = style,
                                                accentColor = if (style == FolderContainerStyle.DARK_TINTED) {
                                                    getFolderAccent("Download")
                                                } else {
                                                    colors.accent
                                                },
                                                isSelected = isSelected
                                            )
                                            Text(
                                                text = style.label,
                                                fontSize = 11.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                fontFamily = LocalAppFont.current,
                                                color = if (isSelected) colors.text else colors.muted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            // Folder icon shape
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Folder icon shape", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.text)
                                Text("Changes the folder icon on Browse and Cloud pages", fontSize = 12.sp, color = colors.muted)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FolderIconShape.values().forEach { option ->
                                        ExpressiveChip(
                                            label = option.label,
                                            selected = state.folderIconShape == option,
                                            onClick = { hapticAction(AppAction.SetFolderIconShape(option)) }
                                        )
                                    }
                                }
                            }

                            // Search bar style
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Search bar style", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.text)
                                Text("Choose how the search bar looks across Home and Browse", fontSize = 12.sp, color = colors.muted)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SearchBarStyle.entries.forEach { style ->
                                        val isSelected = state.searchBarStyle == style
                                        val searchStyleInteraction = remember { MutableInteractionSource() }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .pressScale(pressedScale = 0.94f, interactionSource = searchStyleInteraction)
                                                .clickable(interactionSource = searchStyleInteraction, indication = null) {
                                                    hapticAction(AppAction.SetSearchBarStyle(style))
                                                }
                                        ) {
                                            SearchBarStylePreview(style = style, isSelected = isSelected)
                                            Text(
                                                text = style.label,
                                                fontSize = 11.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                fontFamily = LocalAppFont.current,
                                                color = if (isSelected) colors.text else colors.muted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Home Storage Card Style & Primary Metric
            item(key = "studio_storage_card") {
                SectionContainer {
                    InnerCard(cornerRadius = 24.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            StudioSectionHeader(
                                title = "Storage Card",
                                subtitle = "Style and primary space readout across all themes"
                            )

                            // Live Storage card preview
                            ExpressiveStorageCard(
                                state = state,
                                onOpenStorageSwitcher = {},
                                onAction = {}
                            )

                            // Storage card style picker
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Storage card style", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.text)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StorageCardStyle.entries.forEach { style ->
                                        val isSelected = state.storageCardStyle == style
                                        val interaction = remember { MutableInteractionSource() }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .pressScale(pressedScale = 0.94f, interactionSource = interaction)
                                                .clickable(interactionSource = interaction, indication = null) {
                                                    hapticAction(AppAction.SetStorageCardStyle(style))
                                                }
                                        ) {
                                            StorageCardStylePreview(style = style, isSelected = isSelected)
                                            Text(
                                                text = style.label,
                                                fontSize = 11.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                fontFamily = LocalAppFont.current,
                                                color = if (isSelected) colors.text else colors.muted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            // Free vs Used big text toggle
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Primary big text", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.text)
                                Text("Show free space or used space as the big number in all storage card styles", fontSize = 12.sp, color = colors.muted)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StorageCardMetric.entries.forEach { metric ->
                                        ExpressiveChip(
                                            label = metric.label,
                                            selected = state.storageCardMetric == metric,
                                            onClick = { hapticAction(AppAction.SetStorageCardMetric(metric)) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Home Category Cards: Style, Live Preview & Arrangement
            item(key = "studio_category_cards") {
                SectionContainer {
                    InnerCard(cornerRadius = 24.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            StudioSectionHeader(
                                title = "Category Cards & Layout",
                                subtitle = "Pick a card style, reorder, resize or hide Home categories"
                            )

                            // Category card style picker
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Category card style", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.text)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryCardStyle.entries.forEach { style ->
                                        val isSelected = state.categoryCardStyle == style
                                        val interaction = remember { MutableInteractionSource() }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .pressScale(pressedScale = 0.94f, interactionSource = interaction)
                                                .clickable(interactionSource = interaction, indication = null) {
                                                    hapticAction(AppAction.SetCategoryCardStyle(style))
                                                }
                                        ) {
                                            CategoryCardStylePreview(style = style, isSelected = isSelected)
                                            Text(
                                                text = style.label,
                                                fontSize = 11.sp,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                fontFamily = LocalAppFont.current,
                                                color = if (isSelected) colors.text else colors.muted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            // Live preview of arranged category cards
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Live Home preview", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.text)
                                    if (state.homeCategoryLayout != HomeCategoryLayoutDefaults.defaultItems) {
                                        TextButton(onClick = { hapticAction(AppAction.ResetHomeCategoryLayout) }) {
                                            Text("Reset layout", color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(cornerShape(20f))
                                        .background(colors.bg)
                                        .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), cornerShape(20f))
                                        .padding(10.dp)
                                ) {
                                    if (state.homeCategoryLayout.none { it.visible }) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text("All category cards are hidden", fontSize = 13.sp, color = colors.muted)
                                            TextButton(onClick = { hapticAction(AppAction.ResetHomeCategoryLayout) }) {
                                                Text("Show all", color = colors.accent, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    } else {
                                        HomeCategoryLayoutGrid(
                                            layout = state.homeCategoryLayout,
                                            style = state.categoryCardStyle,
                                            subtitleFor = { key -> previewCategorySubtitle(key) },
                                            usageFor = { key -> previewCategoryUsage(key) },
                                            onCategoryClick = {}
                                        )
                                    }
                                }
                            }

                            // Arrangement controls per card
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Arrange, resize & hide", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.text)
                                val currentLayout = state.homeCategoryLayout
                                currentLayout.forEachIndexed { index, item ->
                                    val rowShape = RoundedCornerShape(16.dp)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(rowShape)
                                            .background(colors.insetCard)
                                            .alpha(if (item.visible) 1f else 0.55f)
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(ExpressiveTokens.categoryPastel(item.id)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = studioCategoryIcon(item.id),
                                                contentDescription = null,
                                                tint = ExpressiveTokens.OnPastel,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = HomeCategoryLayoutDefaults.displayTitle(item.id),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = LocalAppFont.current,
                                                color = colors.text,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = if (item.visible) item.size.label else "Hidden",
                                                fontSize = 11.sp,
                                                color = colors.muted
                                            )
                                        }

                                        // Small / Large size toggle
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colors.card)
                                                .padding(2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            HomeCategorySize.entries.forEach { sizeOption ->
                                                val selected = item.size == sizeOption
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(if (selected) colors.accent else colors.card)
                                                        .clickable {
                                                            if (item.size != sizeOption) {
                                                                val updated = currentLayout.toMutableList()
                                                                updated[index] = item.copy(size = sizeOption)
                                                                hapticAction(AppAction.SetHomeCategoryLayout(updated))
                                                            }
                                                        }
                                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        text = sizeOption.label,
                                                        fontSize = 11.sp,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (selected) colors.ink else colors.muted
                                                    )
                                                }
                                            }
                                        }

                                        // Move Up
                                        IconButton(
                                            onClick = {
                                                if (index > 0) {
                                                    val updated = currentLayout.toMutableList()
                                                    val prev = updated[index - 1]
                                                    updated[index - 1] = item
                                                    updated[index] = prev
                                                    hapticAction(AppAction.SetHomeCategoryLayout(updated))
                                                }
                                            },
                                            enabled = index > 0,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.KeyboardArrowUp,
                                                contentDescription = "Move up",
                                                tint = if (index > 0) colors.text else colors.muted.copy(alpha = 0.3f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        // Move Down
                                        IconButton(
                                            onClick = {
                                                if (index < currentLayout.lastIndex) {
                                                    val updated = currentLayout.toMutableList()
                                                    val next = updated[index + 1]
                                                    updated[index + 1] = item
                                                    updated[index] = next
                                                    hapticAction(AppAction.SetHomeCategoryLayout(updated))
                                                }
                                            },
                                            enabled = index < currentLayout.lastIndex,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.KeyboardArrowDown,
                                                contentDescription = "Move down",
                                                tint = if (index < currentLayout.lastIndex) colors.text else colors.muted.copy(alpha = 0.3f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        // Show / Hide
                                        IconButton(
                                            onClick = {
                                                val updated = currentLayout.toMutableList()
                                                updated[index] = item.copy(visible = !item.visible)
                                                hapticAction(AppAction.SetHomeCategoryLayout(updated))
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (item.visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                                contentDescription = if (item.visible) "Hide card" else "Show card",
                                                tint = if (item.visible) colors.accent else colors.muted,
                                                modifier = Modifier.size(18.dp)
                                            )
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

@Composable
private fun StudioSectionHeader(title: String, subtitle: String) {
    val colors = ExpressiveTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = LocalAppFont.current,
            color = colors.text
        )
        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = colors.muted
        )
    }
}

private fun studioCategoryIcon(id: String): ImageVector = when (id) {
    "images" -> Icons.Outlined.Image
    "videos" -> Icons.Outlined.VideoFile
    "audio" -> Icons.Outlined.AudioFile
    "docs" -> Icons.Outlined.Description
    "apps" -> Icons.Outlined.Apps
    "downloads" -> Icons.Outlined.Download
    "archives" -> Icons.Outlined.Archive
    else -> Icons.Outlined.Storage
}

private fun previewCategorySubtitle(filterKey: String): String = when (filterKey) {
    "image" -> "415 MB"
    "video" -> "10.8 GB"
    "audio" -> "128 MB"
    "doc" -> "64 MB"
    "apk" -> "1.4 GB"
    "download" -> "24 items"
    "archive" -> "820 MB"
    else -> "12.6 GB"
}

private fun previewCategoryUsage(filterKey: String): Float = when (filterKey) {
    "image" -> 0.16f
    "video" -> 0.42f
    "audio" -> 0.08f
    "doc" -> 0.06f
    "apk" -> 0.18f
    "download" -> 0.12f
    "archive" -> 0.14f
    else -> 0.52f
}
