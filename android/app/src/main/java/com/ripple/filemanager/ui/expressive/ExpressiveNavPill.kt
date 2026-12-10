package com.ripple.filemanager.ui.expressive

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.ripple.filemanager.IconShapeType

enum class ExpressiveTab(val id: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Outlined.Home),
    BROWSE("browse", "Browse", Icons.Outlined.Folder),
    VAULT("vault", "Vault", Icons.Outlined.Lock),
    SEND("send", "Share", Icons.AutoMirrored.Outlined.Send)
}

/**
 * Compact Bottom-Right Thumb Cluster navigation pill (138x40dp) paired with
 * a 40dp circular Create (+) action button.
 * Morphs into [ExpressiveSelectionBar] when [isSelectionMode] is active.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ExpressiveNavShell(
    activeTab: ExpressiveTab,
    onTabSelected: (ExpressiveTab) -> Unit,
    onFabClick: () -> Unit,
    isSelectionMode: Boolean,
    selectedCount: Int,
    onClearSelection: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onMoveTo: (() -> Unit)? = null,
    onSelectAll: (() -> Unit)? = null,
    onSelectNone: (() -> Unit)? = null,
    onBatchRename: (() -> Unit)? = null,
    onArchive: (() -> Unit)? = null,
    isFabExpanded: Boolean = false,
    onToggleHide: (() -> Unit)? = null,
    isAllHidden: Boolean = false,
    isVaultVisible: Boolean = false,
    onFabLongClick: (() -> Unit)? = null,
    onSendClick: (() -> Unit)? = null,
    iconShape: IconShapeType = LocalIconShapeType.current
) {
    val reduced = ExpressiveMotion.isReducedMotion()
    AnimatedContent(
        targetState = isSelectionMode,
        transitionSpec = {
            if (reduced) {
                (fadeIn(snap()) togetherWith fadeOut(snap())).using(SizeTransform(clip = false))
            } else {
                (
                    fadeIn(tween(180)) + scaleIn(initialScale = 0.90f, animationSpec = ExpressiveMotion.SpatialDefault)
                ) togetherWith (
                    fadeOut(tween(140)) + scaleOut(targetScale = 0.90f, animationSpec = ExpressiveMotion.EffectsFast)
                ) using SizeTransform(clip = false) { _, _ -> ExpressiveMotion.IntSizeSpringSpec }
            }
        },
        label = "nav_selection_morph",
        modifier = modifier
    ) { selectionActive ->
        if (selectionActive) {
            Box(modifier = Modifier.navigationBarsPadding()) {
                ExpressiveSelectionBar(
                    selectedCount = selectedCount,
                    onClearSelection = onClearSelection,
                    onSelectAll = onSelectAll ?: {},
                    onSelectNone = onSelectNone ?: {},
                    onBatchRename = onBatchRename ?: {},
                    onArchive = onArchive,
                    onShare = onShare,
                    onCopy = onCopy,
                    onCut = onMove,
                    onDelete = onDelete,
                    onMoveTo = onMoveTo,
                    onToggleHide = onToggleHide,
                    isAllHidden = isAllHidden
                )
            }
        } else {
            val colors = ExpressiveTheme.colors
            val fabInteractionSource = remember { MutableInteractionSource() }
            val isFabPressed by fabInteractionSource.collectIsPressedAsState()

            val fabRotation by animateFloatAsState(
                targetValue = if (isFabExpanded) 45f else 0f,
                animationSpec = if (reduced) snap() else ExpressiveMotion.SpatialDefault,
                label = "fab_rotation"
            )
            val fabCornerFactor by animateFloatAsState(
                targetValue = if (isFabExpanded || isFabPressed) 0.65f else 1f,
                animationSpec = if (reduced) snap() else ExpressiveMotion.SpatialDefault,
                label = "fab_corner_factor"
            )

            val scaleTS = cornerScale(0)
            val scaleTE = cornerScale(1)
            val scaleBE = cornerScale(2)
            val scaleBS = cornerScale(3)

            val pillShape = RoundedCornerShape(
                topStart = (26f * scaleTS).dp,
                topEnd = (26f * scaleTE).dp,
                bottomEnd = (26f * scaleBE).dp,
                bottomStart = (26f * scaleBS).dp
            )
            val fabShape = RoundedCornerShape(
                topStart = (26f * scaleTS * fabCornerFactor).dp,
                topEnd = (26f * scaleTE * fabCornerFactor).dp,
                bottomEnd = (26f * scaleBE * fabCornerFactor).dp,
                bottomStart = (26f * scaleBS * fabCornerFactor).dp
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .width(180.dp)
                        .height(52.dp)
                        .shadow(
                            elevation = 6.dp,
                            shape = pillShape,
                            ambientColor = Color.Transparent,
                            spotColor = colors.shadow.copy(alpha = 0.28f)
                        )
                        .clip(pillShape)
                        .background(colors.container.copy(alpha = 0.90f))
                        .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), pillShape),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ThumbClusterNavItem(
                        filledIcon = Icons.Rounded.Home,
                        outlinedIcon = Icons.Outlined.Home,
                        label = "Home",
                        active = activeTab == ExpressiveTab.HOME,
                        itemShape = pillShape,
                        onClick = { onTabSelected(ExpressiveTab.HOME) }
                    )
                    ThumbClusterNavItem(
                        filledIcon = Icons.Rounded.Folder,
                        outlinedIcon = Icons.Outlined.Folder,
                        label = "Browse",
                        active = activeTab == ExpressiveTab.BROWSE,
                        itemShape = pillShape,
                        onClick = { onTabSelected(ExpressiveTab.BROWSE) }
                    )
                    ThumbClusterNavItem(
                        filledIcon = Icons.AutoMirrored.Rounded.Send,
                        outlinedIcon = Icons.AutoMirrored.Outlined.Send,
                        label = "Share",
                        active = activeTab == ExpressiveTab.SEND,
                        itemShape = pillShape,
                        onClick = {
                            if (onSendClick != null) {
                                onSendClick()
                            } else {
                                onTabSelected(ExpressiveTab.SEND)
                            }
                        }
                    )
                }

                // Matching 52dp circular Create (+) button
                val fabBreathing = if (!isFabExpanded && !isFabPressed) {
                    Modifier.expressiveIconMotion(
                        seedKey = "nav_fab_container",
                        pool = listOf(AmbientMotionStyle.PULSE_BREATHE, AmbientMotionStyle.FLOAT_BOB)
                    )
                } else {
                    Modifier
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .pressScale(pressedScale = 0.92f, interactionSource = fabInteractionSource)
                        .then(fabBreathing)
                        .shadow(
                            elevation = 6.dp,
                            shape = fabShape,
                            ambientColor = Color.Transparent,
                            spotColor = colors.shadow.copy(alpha = 0.28f)
                        )
                        .clip(fabShape)
                        .background(colors.accent)
                        .combinedClickable(
                            interactionSource = fabInteractionSource,
                            indication = null,
                            onClick = onFabClick,
                            onLongClick = onFabLongClick
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = if (isFabExpanded) "Close" else "Create",
                        tint = colors.ink,
                        modifier = Modifier
                            .size(25.dp)
                            .expressiveIconMotion("nav_fab", forcedStyle = AmbientMotionStyle.CIRCLE_SPIN)
                            .graphicsLayer { rotationZ = fabRotation }
                    )
                }
            }
        }
    }
}

@Composable
private fun ThumbClusterNavItem(
    filledIcon: ImageVector,
    outlinedIcon: ImageVector,
    label: String,
    active: Boolean,
    itemShape: RoundedCornerShape,
    onClick: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val reduced = ExpressiveMotion.isReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }

    val tint by animateColorAsState(
        targetValue = if (active) colors.accent else colors.muted,
        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "thumb_cluster_tint"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (active) 1.12f else 1f,
        animationSpec = if (reduced) snap() else ExpressiveMotion.SpatialDefault,
        label = "thumb_cluster_scale"
    )

    Box(
        modifier = Modifier
            .size(44.dp)
            .pressScale(pressedScale = 0.90f, interactionSource = interactionSource)
            .clip(itemShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (active) filledIcon else outlinedIcon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier
                .size(24.dp)
                .expressiveIconMotion(
                    seedKey = "nav_tab_$label",
                    pool = if (active) AmbientMotionStyle.entries else listOf(AmbientMotionStyle.FLOAT_BOB, AmbientMotionStyle.PULSE_BREATHE)
                )
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
        )
    }
}
