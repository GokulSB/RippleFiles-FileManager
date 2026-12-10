package com.ripple.filemanager.ui.expressive

import androidx.compose.animation.*
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ripple.filemanager.R
import com.ripple.filemanager.ui.theme.LocalAppFont

/**
 * Floating icon-only pill for multi-select file & folder operations.
 * Displays all available actions directly inside a compact floating capsule at the bottom.
 */
@Composable
fun ExpressiveSelectionBar(
    selectedCount: Int,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onSelectNone: () -> Unit,
    onBatchRename: () -> Unit,
    onArchive: (() -> Unit)? = null,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onMoveTo: (() -> Unit)? = null,
    onInstallApks: (() -> Unit)? = null,
    isSingleApk: Boolean = false,
    onPaste: (() -> Unit)? = null,
    onToggleHide: (() -> Unit)? = null,
    isAllHidden: Boolean = false
) {
    val colors = ExpressiveTheme.colors
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
    val shapeScale = (LocalCornerRoundness.current * 2).coerceIn(0f, 2f)
    val pillShape = cornerShape(36f)
    val badgeShape = RoundedCornerShape(
        topStart = (22f * cornerScale(0)).dp,
        topEnd = (22f * cornerScale(1)).dp,
        bottomEnd = (22f * cornerScale(2)).dp,
        bottomStart = (12f * cornerScale(3)).dp
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 14.dp,
                    shape = pillShape,
                    ambientColor = Color.Transparent,
                    spotColor = colors.shadow.copy(alpha = 0.3f)
                )
                .clip(pillShape)
                .background(colors.container)
                .heightIn(min = 72.dp)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Selected item count badge
            val reduced = ExpressiveMotion.isReducedMotion()
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                    .clip(badgeShape)
                    .background(colors.accent)
                    .animateContentSize(animationSpec = if (reduced) snap() else ExpressiveMotion.IntSizeSpringSpec)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = selectedCount,
                    transitionSpec = {
                        if (reduced) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            val up = targetState > initialState
                            (slideInVertically(ExpressiveMotion.IntOffsetSpringSpec) { if (up) it / 2 else -it / 2 } + fadeIn(ExpressiveMotion.FastTween))
                                .togetherWith(slideOutVertically(ExpressiveMotion.IntOffsetExitTween) { if (up) -it / 2 else it / 2 } + fadeOut(ExpressiveMotion.FadeTween))
                                .using(SizeTransform(clip = false))
                        }
                    },
                    label = "selection_count"
                ) { count ->
                    Text(
                        text = count.toString(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = LocalAppFont.current,
                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                        color = colors.ink,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))
            PillDivider()
            Spacer(modifier = Modifier.width(6.dp))

            // Scrollable row of icon-only actions
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Copy
                SelectionPillIconButton(
                    icon = Icons.Outlined.ContentCopy,
                    contentDescription = stringResource(R.string.copy_action),
                    onClick = { haptics.tap(); onCopy() }
                )

                // Cut
                SelectionPillIconButton(
                    icon = Icons.Outlined.ContentCut,
                    contentDescription = stringResource(R.string.cut_action),
                    onClick = { haptics.tap(); onCut() }
                )

                // Direct Move to folder
                if (onMoveTo != null) {
                    SelectionPillIconButton(
                        icon = Icons.AutoMirrored.Outlined.DriveFileMove,
                        contentDescription = "Move to",
                        onClick = { haptics.tap(); onMoveTo() }
                    )
                }

                // Paste (when clipboard has items)
                if (onPaste != null) {
                    SelectionPillIconButton(
                        icon = Icons.Outlined.ContentPaste,
                        contentDescription = "Paste",
                        isHighlight = true,
                        onClick = { haptics.tap(); onPaste() }
                    )
                }

                // Archive
                if (onArchive != null) {
                    SelectionPillIconButton(
                        icon = Icons.Outlined.FolderZip,
                        contentDescription = "Archive",
                        onClick = { haptics.tap(); onArchive() }
                    )
                }

                // Rename / Batch Rename
                SelectionPillIconButton(
                    icon = Icons.Outlined.Edit,
                    contentDescription = if (selectedCount == 1) "Rename" else stringResource(R.string.batch_rename),
                    onClick = { haptics.tap(); onBatchRename() }
                )

                // Delete (Destructive)
                SelectionPillIconButton(
                    icon = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.delete_label),
                    isDestructive = true,
                    onClick = { haptics.tap(); onDelete() }
                )

                // Hide / Unhide
                if (onToggleHide != null) {
                    SelectionPillIconButton(
                        icon = if (isAllHidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        contentDescription = if (isAllHidden) "Unhide" else "Hide",
                        onClick = { haptics.tap(); onToggleHide() }
                    )
                }

                // Share
                SelectionPillIconButton(
                    icon = Icons.Outlined.Share,
                    contentDescription = stringResource(R.string.share),
                    onClick = { haptics.tap(); onShare() }
                )

                // Select All
                SelectionPillIconButton(
                    icon = Icons.Outlined.SelectAll,
                    contentDescription = stringResource(R.string.select_all),
                    onClick = { haptics.tap(); onSelectAll() }
                )

                // Deselect / Select None
                SelectionPillIconButton(
                    icon = Icons.Default.Deselect,
                    contentDescription = stringResource(R.string.select_none),
                    onClick = { haptics.tap(); onSelectNone() }
                )

                // Install APK(s)
                if (onInstallApks != null) {
                    SelectionPillIconButton(
                        icon = if (isSingleApk) Icons.Default.Android else Icons.Default.Apps,
                        contentDescription = if (isSingleApk) "Install" else "Batch Install",
                        isHighlight = true,
                        onClick = { haptics.tap(); onInstallApks() }
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))
            PillDivider()
            Spacer(modifier = Modifier.width(6.dp))

            // Close / clear selection
            SelectionPillIconButton(
                icon = Icons.Default.Close,
                contentDescription = "Clear selection",
                isClose = true,
                onClick = { haptics.tap(); onClearSelection() }
            )
        }
    }
}

@Composable
private fun PillDivider() {
    val colors = ExpressiveTheme.colors
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(22.dp)
            .background(colors.line.copy(alpha = colors.lineAlpha))
    )
}

@Composable
private fun SelectionPillIconButton(
    icon: ImageVector,
    contentDescription: String,
    isDestructive: Boolean = false,
    isHighlight: Boolean = false,
    isClose: Boolean = false,
    onClick: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val reduced = ExpressiveMotion.isReducedMotion()
    val btnShape = roundShape()
    val interactionSource = remember { MutableInteractionSource() }

    val containerBg by animateColorAsState(
        targetValue = when {
            isClose -> colors.text
            isDestructive -> colors.accent.copy(alpha = 0.18f)
            isHighlight -> colors.accent
            else -> colors.card
        },
        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "sel_btn_bg"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isClose -> colors.bg
            isDestructive -> colors.accent
            isHighlight -> colors.ink
            else -> colors.text
        },
        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "sel_btn_tint"
    )

    Box(
        modifier = Modifier
            .size(44.dp)
            .pressScale(pressedScale = 0.90f, interactionSource = interactionSource)
            .clip(btnShape)
            .background(containerBg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier
                .size(22.dp)
                .expressiveIconMotion("sel_action_$contentDescription")
        )
    }
}
