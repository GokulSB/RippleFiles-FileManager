@file:OptIn(ExperimentalLayoutApi::class)

package com.ripple.filemanager.ui.expressive

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ripple.filemanager.StorageCardStyle
import com.ripple.filemanager.ui.theme.LocalAppFont
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Models
// ---------------------------------------------------------------------------

/** One slice of the usage bar. [fraction] is its share of TOTAL storage (0f..1f). */
data class StorageSegment(
    val label: String,
    val sizeLabel: String,
    val fraction: Float,
    val color: Color
)

data class StorageInfo(
    val freeGb: Float,
    val usedGb: Float,
    val totalGb: Float,
    val segments: List<StorageSegment>,
    val title: String = "Internal storage",
    val icon: ImageVector = Icons.Outlined.Storage,
    val accentColor: Color = ExpressiveTokens.PastelPeach,
    val showUsedAsPrimary: Boolean = false
) {
    val usedFraction: Float get() = if (totalGb > 0f) (usedGb / totalGb).coerceIn(0f, 1f) else 0f
    val percentUsed: Int get() = (usedFraction * 100).roundToInt().coerceIn(0, 100)
    val primaryGb: Float get() = if (showUsedAsPrimary) usedGb else freeGb
    val primaryChipLabel: String get() = if (showUsedAsPrimary) "GB used" else "GB free"
}

/** Sample data. */
val sampleStorage = StorageInfo(
    freeGb = 182.2f,
    usedGb = 73.8f,
    totalGb = 256.0f,
    segments = listOf(
        StorageSegment("Images", "0.4 GB", 0.002f, Color(0xFFFF9E85)),
        StorageSegment("Videos", "10.8 GB", 0.042f, Color(0xFFF4A7C3)),
        StorageSegment("Audio", "0.9 MB", 0.001f, Color(0xFFB79AEF)),
        StorageSegment("Docs", "3.3 MB", 0.001f, Color(0xFFA0CBF5)),
        StorageSegment("Apps", "1.4 GB", 0.005f, Color(0xFFB5DC9B)),
        StorageSegment("Downloads", "0.9 GB", 0.004f, Color(0xFF7FD9C7)),
        StorageSegment("Large", "12.6 GB", 0.049f, Color(0xFFF5D493))
    )
)

// ---------------------------------------------------------------------------
// Palette
// ---------------------------------------------------------------------------

private val Ink = ExpressiveTokens.OnPastel
private val InkSoft = Ink.copy(alpha = 0.78f)
private val PeachDeep = Color(0xFFB8604A)
private val StickerFill = Color(0xFFFFF3EE)

private fun Float.oneDecimal() = "%.1f".format(this)

// ---------------------------------------------------------------------------
// Shared building blocks
// ---------------------------------------------------------------------------

/** Circular progress with the percentage in the middle. */
@Composable
private fun StorageRing(
    fraction: Float,
    ringSize: Dp,
    fg: Color,
    track: Color,
    textColor: Color,
    percent: Int,
    stroke: Dp = 9.dp,
    modifier: Modifier = Modifier
) {
    Box(modifier.size(ringSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val topLeft = Offset(sw / 2, sw / 2)
            val arcSize = Size(size.width - sw, size.height - sw)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(sw))
            drawArc(
                fg, -90f, 360f * fraction.coerceIn(0f, 1f), false, topLeft, arcSize,
                style = Stroke(sw, cap = StrokeCap.Round)
            )
        }
        Text(
            "$percent%",
            color = textColor,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = LocalAppFont.current
        )
    }
}

/**
 * Horizontal usage bar. Segmented by category colors unless [solidFill] is given.
 * The used part is [StorageInfo.usedFraction] of the bar.
 */
@Composable
private fun UsageBar(
    info: StorageInfo,
    barHeight: Dp,
    track: Color,
    modifier: Modifier = Modifier,
    gap: Dp = 0.dp,
    solidFill: Color? = null,
    fallbackFill: Color = Ink,
    borderColor: Color? = null
) {
    val validSegments = info.segments.filter { it.fraction > 0f }
    Box(
        modifier
            .fillMaxWidth()
            .height(barHeight)
            .clip(CircleShape)
            .background(track)
            .then(if (borderColor != null) Modifier.border(2.dp, borderColor, CircleShape) else Modifier)
    ) {
        Row(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(info.usedFraction.coerceAtLeast(0.04f))
                .clip(CircleShape),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            if (solidFill != null || validSegments.isEmpty()) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(solidFill ?: fallbackFill)
                )
            } else {
                validSegments.forEach { seg ->
                    Box(
                        Modifier
                            .weight(seg.fraction)
                            .fillMaxHeight()
                            .background(seg.color)
                    )
                }
            }
        }
    }
}

/** "182.2  [GB free]" (or used space) with the number and chip sharing a baseline. */
@Composable
private fun FreeSpaceRow(
    info: StorageInfo,
    numberColor: Color,
    numberSize: Int,
    chipBg: Color,
    chipText: Color,
    chipBorder: Color? = null
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = info.primaryGb.oneDecimal(),
            color = numberColor,
            fontSize = numberSize.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = LocalAppFont.current,
            letterSpacing = (-1).sp,
            modifier = Modifier.alignByBaseline()
        )
        val chipShape = RoundedCornerShape(12.dp)
        Text(
            text = info.primaryChipLabel,
            color = chipText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = LocalAppFont.current,
            modifier = Modifier
                .alignByBaseline()
                .clip(chipShape)
                .background(chipBg)
                .then(if (chipBorder != null) Modifier.border(2.dp, chipBorder, chipShape) else Modifier)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun SubLine(
    text: String,
    color: Color,
    onSwitcherClick: (() -> Unit)? = null
) {
    if (onSwitcherClick != null) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onSwitcherClick)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                color = color,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontFamily = LocalAppFont.current,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Switch storage",
                tint = color,
                modifier = Modifier.size(16.dp)
            )
        }
    } else {
        Text(
            text = text,
            color = color,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontFamily = LocalAppFont.current,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun StorageInfo.summary(): String = if (totalGb > 0f) {
    if (showUsedAsPrimary) {
        "$title · ${freeGb.oneDecimal()} free of ${totalGb.oneDecimal()} GB"
    } else {
        "$title · ${usedGb.oneDecimal()} of ${totalGb.oneDecimal()} GB"
    }
} else {
    title
}

// ---------------------------------------------------------------------------
// Style 1: Folder tab
// ---------------------------------------------------------------------------

@Composable
fun FolderTabStorageCard(
    info: StorageInfo,
    modifier: Modifier = Modifier,
    onSwitcherClick: (() -> Unit)? = null,
    endInset: Dp = 0.dp,
    onClick: () -> Unit
) {
    val cardBg = info.accentColor
    val shape = RoundedCornerShape(topStart = 6.dp, topEnd = 32.dp, bottomEnd = 32.dp, bottomStart = 32.dp)
    val interaction = remember { MutableInteractionSource() }
    Box(modifier.pressScale(pressedScale = 0.98f, interactionSource = interaction)) {
        Box(
            Modifier
                .align(Alignment.TopStart)
                .width(84.dp)
                .height(18.dp)
                .background(cardBg, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
        )
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 14.dp)
                .clip(shape)
                .background(cardBg)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    onClick = onClick
                )
                .padding(start = 18.dp, top = 18.dp, bottom = 18.dp, end = 18.dp + endInset)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Ink),
                    contentAlignment = Alignment.Center
                ) {
                    StorageRing(info.usedFraction, 70.dp, cardBg, Color(0xFF6B4338), cardBg, info.percentUsed)
                }
                Column {
                    FreeSpaceRow(info, Ink, 42, Ink, cardBg)
                    Spacer(Modifier.height(6.dp))
                    SubLine(info.summary(), InkSoft, onSwitcherClick)
                }
            }
            Spacer(Modifier.height(16.dp))
            UsageBar(info, 10.dp, Ink.copy(alpha = 0.25f), fallbackFill = Ink)
        }
    }
}

// ---------------------------------------------------------------------------
// Style 2: Blob badge
// ---------------------------------------------------------------------------

@Composable
fun BlobBadgeStorageCard(
    info: StorageInfo,
    modifier: Modifier = Modifier,
    onSwitcherClick: (() -> Unit)? = null,
    endInset: Dp = 0.dp,
    onClick: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val isLight = colors.bg.luminance() > 0.5f
    val blob = remember { CookieShape(lobes = 9, amplitude = 0.08f) }
    val badgeBg = info.accentColor
    val shape = RoundedCornerShape(34.dp)
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier
            .fillMaxWidth()
            .pressScale(pressedScale = 0.98f, interactionSource = interaction)
            .clip(shape)
            .background(colors.card)
            .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(start = 18.dp, top = 18.dp, bottom = 18.dp, end = 18.dp + endInset)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier
                    .size(92.dp)
                    .clip(blob)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "${info.percentUsed}%",
                    color = Ink,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = LocalAppFont.current
                )
            }
            Column {
                FreeSpaceRow(
                    info = info,
                    numberColor = if (isLight) colors.text else badgeBg,
                    numberSize = 42,
                    chipBg = colors.sand,
                    chipText = colors.ink
                )
                Spacer(Modifier.height(6.dp))
                SubLine(info.summary(), colors.muted, onSwitcherClick)
            }
        }
        Spacer(Modifier.height(16.dp))
        UsageBar(info, 12.dp, colors.insetCard, gap = 2.dp, fallbackFill = badgeBg)
    }
}

// ---------------------------------------------------------------------------
// Style 3: Giant watermark icon
// ---------------------------------------------------------------------------

@Composable
fun WatermarkStorageCard(
    info: StorageInfo,
    modifier: Modifier = Modifier,
    onSwitcherClick: (() -> Unit)? = null,
    endInset: Dp = 0.dp,
    onClick: () -> Unit
) {
    val cardBg = info.accentColor
    val shape = RoundedCornerShape(topStart = 34.dp, topEnd = 12.dp, bottomEnd = 34.dp, bottomStart = 12.dp)
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .fillMaxWidth()
            .pressScale(pressedScale = 0.98f, interactionSource = interaction)
            .clip(shape)
            .background(cardBg)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            )
    ) {
        Icon(
            imageVector = info.icon,
            contentDescription = null,
            tint = Ink.copy(alpha = 0.14f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 18.dp, y = 26.dp)
                .size(170.dp)
        )
        Column(Modifier.padding(start = 18.dp, top = 18.dp, bottom = 18.dp, end = 18.dp + endInset)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SubLine(info.title, Ink, onSwitcherClick)
                Text(
                    "${info.percentUsed}% used",
                    color = cardBg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = LocalAppFont.current,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    info.primaryGb.oneDecimal(),
                    color = Ink,
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = LocalAppFont.current,
                    letterSpacing = (-1).sp,
                    modifier = Modifier.alignByBaseline()
                )
                Text(
                    info.primaryChipLabel,
                    color = Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = LocalAppFont.current,
                    modifier = Modifier.alignByBaseline()
                )
            }
            Spacer(Modifier.height(4.dp))
            SubLine(
                if (info.totalGb > 0f) {
                    if (info.showUsedAsPrimary) {
                        "${info.freeGb.oneDecimal()} of ${info.totalGb.oneDecimal()} GB free"
                    } else {
                        "${info.usedGb.oneDecimal()} of ${info.totalGb.oneDecimal()} GB used"
                    }
                } else info.title,
                InkSoft
            )
            Spacer(Modifier.height(14.dp))
            UsageBar(
                info, 8.dp, Ink.copy(alpha = 0.22f),
                modifier = Modifier.fillMaxWidth(0.75f),
                solidFill = Ink
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Style 4: Usage meter with legend
// ---------------------------------------------------------------------------

@Composable
fun UsageMeterStorageCard(
    info: StorageInfo,
    modifier: Modifier = Modifier,
    onSwitcherClick: (() -> Unit)? = null,
    endInset: Dp = 0.dp,
    onClick: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val isLight = colors.bg.luminance() > 0.5f
    val accent = info.accentColor
    val borderAccent = if (isLight) PeachDeep.copy(alpha = 0.45f) else PeachDeep
    val shape = RoundedCornerShape(26.dp)
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier
            .fillMaxWidth()
            .pressScale(pressedScale = 0.98f, interactionSource = interaction)
            .clip(shape)
            .background(colors.card)
            .border(1.dp, borderAccent, shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(start = 18.dp, top = 18.dp, bottom = 18.dp, end = 18.dp + endInset)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SubLine(info.title, colors.muted, onSwitcherClick)
            Text(
                "${info.percentUsed}% used",
                color = Ink,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = LocalAppFont.current,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                info.primaryGb.oneDecimal(),
                color = if (isLight) colors.text else accent,
                fontSize = 44.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = LocalAppFont.current,
                letterSpacing = (-1).sp,
                modifier = Modifier.alignByBaseline()
            )
            Text(
                if (info.totalGb > 0f) {
                    if (info.showUsedAsPrimary) {
                        "GB used of ${info.totalGb.oneDecimal()}"
                    } else {
                        "GB free of ${info.totalGb.oneDecimal()}"
                    }
                } else info.primaryChipLabel,
                color = if (isLight) colors.muted else colors.text.copy(alpha = 0.85f),
                fontSize = 16.sp,
                fontFamily = LocalAppFont.current,
                modifier = Modifier.alignByBaseline()
            )
        }
        Spacer(Modifier.height(14.dp))
        UsageBar(info, 20.dp, colors.insetCard, gap = 2.dp, fallbackFill = accent)
        val topSegments = info.segments.filter { it.fraction > 0f }.sortedByDescending { it.fraction }.take(4)
        if (topSegments.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                topSegments.forEach { seg ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(seg.color))
                        Text(
                            "${seg.label} ${seg.sizeLabel}",
                            color = if (isLight) colors.text.copy(alpha = 0.85f) else colors.text,
                            fontSize = 11.sp,
                            fontFamily = LocalAppFont.current
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Style 5: Sticker with hard offset shadow
// ---------------------------------------------------------------------------

@Composable
fun StickerStorageCard(
    info: StorageInfo,
    modifier: Modifier = Modifier,
    onSwitcherClick: (() -> Unit)? = null,
    endInset: Dp = 0.dp,
    onClick: () -> Unit
) {
    val cardBg = info.accentColor
    val shape = RoundedCornerShape(26.dp)
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .pressScale(pressedScale = 0.97f, interactionSource = interaction)
            .graphicsLayer { rotationZ = -1f }
            .padding(end = 6.dp, bottom = 6.dp)
    ) {
        Box(
            Modifier
                .matchParentSize()
                .offset(6.dp, 6.dp)
                .background(PeachDeep, shape)
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(cardBg)
                .border(2.dp, Ink, shape)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    onClick = onClick
                )
                .padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 16.dp + endInset)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                val chip = RoundedCornerShape(22.dp)
                Box(
                    Modifier
                        .size(90.dp)
                        .clip(chip)
                        .background(StickerFill)
                        .border(2.dp, Ink, chip),
                    contentAlignment = Alignment.Center
                ) {
                    StorageRing(info.usedFraction, 70.dp, Ink, Color(0xFFE9D3CB), Ink, info.percentUsed)
                }
                Column {
                    FreeSpaceRow(info, Ink, 42, StickerFill, Ink, chipBorder = Ink)
                    Spacer(Modifier.height(6.dp))
                    SubLine(info.summary(), InkSoft, onSwitcherClick)
                }
            }
            Spacer(Modifier.height(14.dp))
            UsageBar(info, 14.dp, StickerFill, fallbackFill = Ink, borderColor = Ink)
        }
    }
}

// ---------------------------------------------------------------------------
// Dispatcher + picker + Settings preview
// ---------------------------------------------------------------------------

@Composable
fun StorageCard(
    info: StorageInfo,
    style: StorageCardStyle,
    modifier: Modifier = Modifier,
    onSwitcherClick: (() -> Unit)? = null,
    endInset: Dp = 0.dp,
    onClick: () -> Unit
) = when (style) {
    StorageCardStyle.CLASSIC -> FolderTabStorageCard(info, modifier, onSwitcherClick, endInset, onClick)
    StorageCardStyle.FOLDER_TAB -> FolderTabStorageCard(info, modifier, onSwitcherClick, endInset, onClick)
    StorageCardStyle.BLOB_BADGE -> BlobBadgeStorageCard(info, modifier, onSwitcherClick, endInset, onClick)
    StorageCardStyle.WATERMARK -> WatermarkStorageCard(info, modifier, onSwitcherClick, endInset, onClick)
    StorageCardStyle.USAGE_METER -> UsageMeterStorageCard(info, modifier, onSwitcherClick, endInset, onClick)
    StorageCardStyle.STICKER -> StickerStorageCard(info, modifier, onSwitcherClick, endInset, onClick)
}

@Composable
fun StorageStylePicker(
    selected: StorageCardStyle,
    onSelect: (StorageCardStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StorageCardStyle.entries.forEach { style ->
            FilterChip(
                selected = style == selected,
                onClick = { onSelect(style) },
                label = { Text(style.label, fontFamily = LocalAppFont.current) }
            )
        }
    }
}

/**
 * Miniature preview card for [StorageCardStyle], rendered inside Appearance settings.
 */
@Composable
fun StorageCardStylePreview(
    style: StorageCardStyle,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val isLight = colors.bg.luminance() > 0.5f
    val previewReduced = ExpressiveMotion.isReducedMotion()
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) colors.accent else colors.line.copy(alpha = colors.lineAlpha),
        animationSpec = if (previewReduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "storage_preview_border_color"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 1.dp,
        animationSpec = if (previewReduced) snap() else ExpressiveMotion.DpSpringSpec,
        label = "storage_preview_border_width"
    )

    val peach = ExpressiveTokens.PastelPeach
    val ink = ExpressiveTokens.OnPastel
    val outerShape = cornerShape(18f)

    Box(
        modifier = modifier
            .size(width = 112.dp, height = 76.dp)
            .clip(outerShape)
            .background(colors.bg)
            .border(borderWidth, borderColor, outerShape)
            .padding(7.dp),
        contentAlignment = Alignment.Center
    ) {
        when (style) {
            StorageCardStyle.CLASSIC -> {
                val cardShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 6.dp)
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(cardShape)
                        .background(colors.card)
                        .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), cardShape)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(remember { CookieShape(lobes = 10, amplitude = 0.08f) })
                            .background(peach),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("28%", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = ink)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("182.2", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.text, maxLines = 1)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(colors.insetCard)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(0.35f)
                                    .background(colors.accent, CircleShape)
                            )
                        }
                    }
                }
            }

            StorageCardStyle.FOLDER_TAB -> {
                val bodyShape = RoundedCornerShape(topStart = 3.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp)
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .width(34.dp)
                            .height(8.dp)
                            .background(peach, RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 5.dp)
                            .clip(bodyShape)
                            .background(peach)
                            .padding(7.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ink),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("28%", fontSize = 7.sp, fontWeight = FontWeight.Bold, color = peach)
                            }
                            Text("182.2", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ink, maxLines = 1)
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(ink.copy(alpha = 0.25f))
                        ) {
                            Box(
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(0.35f)
                                    .background(ink, CircleShape)
                            )
                        }
                    }
                }
            }

            StorageCardStyle.BLOB_BADGE -> {
                val cardShape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(cardShape)
                        .background(colors.card)
                        .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), cardShape)
                        .padding(7.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(remember { CookieShape(lobes = 9, amplitude = 0.08f) })
                                .background(peach),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("28%", fontSize = 7.sp, fontWeight = FontWeight.Bold, color = ink)
                        }
                        Text(
                            "182.2",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isLight) colors.text else peach,
                            maxLines = 1
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(colors.insetCard)
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(0.35f)
                                .background(peach, CircleShape)
                        )
                    }
                }
            }

            StorageCardStyle.WATERMARK -> {
                val cardShape = RoundedCornerShape(topStart = 16.dp, topEnd = 6.dp, bottomEnd = 16.dp, bottomStart = 6.dp)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(cardShape)
                        .background(peach)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Storage,
                        contentDescription = null,
                        tint = ink.copy(alpha = 0.16f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 6.dp, y = 8.dp)
                            .size(44.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("182.2 GB", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ink, maxLines = 1)
                        Box(
                            Modifier
                                .fillMaxWidth(0.72f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(ink.copy(alpha = 0.22f))
                        ) {
                            Box(
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(0.4f)
                                    .background(ink, CircleShape)
                            )
                        }
                    }
                }
            }

            StorageCardStyle.USAGE_METER -> {
                val cardShape = RoundedCornerShape(13.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(cardShape)
                        .background(colors.card)
                        .border(1.dp, if (isLight) PeachDeep.copy(alpha = 0.45f) else PeachDeep, cardShape)
                        .padding(7.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "182.2",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isLight) colors.text else peach,
                            maxLines = 1
                        )
                        Text(
                            "28%",
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold,
                            color = ink,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(peach)
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(colors.insetCard)
                    ) {
                        Row(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(0.45f)
                        ) {
                            Box(Modifier.weight(1f).fillMaxHeight().background(ExpressiveTokens.PastelCoral))
                            Box(Modifier.weight(1f).fillMaxHeight().background(ExpressiveTokens.PastelRose))
                            Box(Modifier.weight(1f).fillMaxHeight().background(ExpressiveTokens.PastelSky))
                        }
                    }
                }
            }

            StorageCardStyle.STICKER -> {
                val cardShape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = -1f }
                        .padding(end = 3.dp, bottom = 3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset(3.dp, 3.dp)
                            .background(PeachDeep, cardShape)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(cardShape)
                            .background(peach)
                            .border(1.5.dp, ink, cardShape)
                            .padding(7.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(StickerFill)
                                    .border(1.dp, ink, RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("28%", fontSize = 6.5.sp, fontWeight = FontWeight.Bold, color = ink)
                            }
                            Text("182.2", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ink, maxLines = 1)
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(StickerFill)
                                .border(1.dp, ink, CircleShape)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(0.35f)
                                    .background(ink, CircleShape)
                            )
                        }
                    }
                }
            }
        }
    }
}
