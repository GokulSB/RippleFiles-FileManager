package com.ripple.filemanager.ui.expressive

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.sync.withPermit
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.ripple.filemanager.FolderContainerStyle
import java.io.File
import java.util.Locale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.ripple.filemanager.ui.theme.OutfitFontFamily
import com.ripple.filemanager.ui.theme.LocalAppFont
import com.ripple.filemanager.FileItem
import com.ripple.filemanager.IconShapeType
import com.ripple.filemanager.haptics.LocalHaptics

// ═══════════════════════════════════════════════════════════════════════
// SECTION TITLE + CONTAINER
// ═══════════════════════════════════════════════════════════════════════

@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    color: Color = ExpressiveTheme.colors.text
) {
    Text(
        text = title,
        fontSize = 22.sp,
        fontWeight = FontWeight.Normal,
        fontFamily = LocalAppFont.current,
        color = color,
        modifier = modifier
    )
}

val LocalCornerRoundness = compositionLocalOf { 0.5f }
val LocalGridCardScale = compositionLocalOf { 1.0f }
val LocalFolderContainerStyle = compositionLocalOf { FolderContainerStyle.BLURRED }
val LocalSearchQuery = compositionLocalOf { "" }

fun highlightSearchMatches(
    text: String,
    query: String,
    highlightBg: Color
): androidx.compose.ui.text.AnnotatedString {
    if (query.isBlank()) return androidx.compose.ui.text.AnnotatedString(text)
    return androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        val lowerText = text.lowercase()
        val lowerQuery = query.trim().lowercase()
        if (lowerQuery.isEmpty()) return@buildAnnotatedString
        var startIndex = 0
        while (startIndex < lowerText.length) {
            val match = lowerText.indexOf(lowerQuery, startIndex)
            if (match < 0) break
            addStyle(
                style = androidx.compose.ui.text.SpanStyle(
                    background = highlightBg,
                    fontWeight = FontWeight.Bold
                ),
                start = match,
                end = match + lowerQuery.length
            )
            startIndex = match + lowerQuery.length
        }
    }
}

@Composable
fun dynamicRoundShape(
    baseRadiusDp: Float,
    maxRadiusDp: Float = baseRadiusDp * 2f
): RoundedCornerShape {
    val roundness = LocalCornerRoundness.current
    val radius = (baseRadiusDp * (roundness * 2f)).coerceIn(0f, maxRadiusDp)
    return RoundedCornerShape(radius.dp)
}

@Composable
fun SectionContainer(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = (34f * (LocalCornerRoundness.current * 2).coerceIn(0f, 2f)).dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = ExpressiveTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                8.dp,
                RoundedCornerShape(cornerRadius),
                ambientColor = colors.bg,
                spotColor = colors.shadow
            )
            .clip(RoundedCornerShape(cornerRadius))
            .background(colors.container)
            .border(
                1.dp,
                colors.line.copy(alpha = colors.lineAlpha),
                RoundedCornerShape(cornerRadius)
            )
            .padding(12.dp),
        content = content
    )
}

@Composable
fun InnerCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = (26f * (LocalCornerRoundness.current * 2).coerceIn(0f, 2f)).dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val colors = ExpressiveTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius))
            .background(colors.card)
            .padding(contentPadding),
        content = content
    )
}

fun getSearchBarShape(
    iconShape: IconShapeType = IconShapeType.COOKIE,
    cornerRoundness: Float = 0.5f
): androidx.compose.ui.graphics.Shape {
    val roundness = cornerRoundness.coerceIn(0f, 1f)
    val maxRadius = 28f
    val baseRadius = 16f
    val radius = (baseRadius * (roundness * 2f)).coerceIn(0f, maxRadius)
    return RoundedCornerShape(radius.dp)
}

// ═══════════════════════════════════════════════════════════════════════
// HEADERS
// ═══════════════════════════════════════════════════════════════════════

/**
 * Shared Expressive Screen Header used across Home, Browse, Cloud, Send, Bin, Settings, and About.
 * Features:
 * - Status-bar aware padding
 * - Left: 46dp 8-lobed cookie icon button (hamburger menu or back arrow)
 * - Center: Large expressive title (~42sp base, Outfit ExtraLight 200, letterSpacing -0.6sp) with adaptive font sizing (prevents truncation on long titles like "Send & Receive")
 *           + 15sp subtitle (Outfit Light 300) underneath
 * - Right: 46dp 8-lobed cookie icon button (trash or action) or custom action slot
 * - Optional 56dp search bar pill with AI sparkle button (38dp)
 */
@Composable
fun ExpressiveScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    onSubtitleClick: (() -> Unit)? = null,
    subtitleChevron: Boolean = false,
    leftIcon: ImageVector = Icons.Default.Menu,
    onLeftClick: () -> Unit = {},
    leftDescription: String = "Open menu",
    rightIcon: ImageVector? = Icons.Outlined.Delete,
    onRightClick: () -> Unit = {},
    rightDescription: String = "Open trash",
    rightAction: (@Composable () -> Unit)? = null,
    showSearch: Boolean = false,
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    searchPlaceholder: String = "Search files & folders...",
    onAiSearchClick: (() -> Unit)? = null
) {
    val colors = ExpressiveTheme.colors
    val titleFontSize = when {
        rightAction != null -> when {
            title.length > 14 -> 17.sp
            title.length > 10 -> 19.sp
            title.length > 7 -> 21.sp
            else -> 23.sp
        }
        title.length > 16 -> 24.sp
        title.length > 12 -> 28.sp
        title.length > 8 -> 32.sp
        else -> 36.sp
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        // Top row: Left cookie, Centered Title + Subtitle, Right cookie / actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CookieIconButton(
                onClick = onLeftClick,
                icon = leftIcon,
                bgColor = colors.card,
                description = leftDescription,
                iconTint = colors.text,
                size = if (rightAction != null) 40.dp else 46.dp,
                lobes = 8
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    fontSize = titleFontSize,
                    fontWeight = if (rightAction != null) FontWeight.Normal else FontWeight.ExtraLight,
                    fontFamily = LocalAppFont.current,
                    color = colors.text,
                    letterSpacing = if (rightAction != null) (-0.4).sp else (-0.6).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                if (subtitle.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    if (onSubtitleClick != null) {
                        val subtitleChipShape = RoundedCornerShape((12f * (LocalCornerRoundness.current * 2)).coerceIn(0f, 24f).dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(subtitleChipShape)
                                .clickable(onClick = onSubtitleClick)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = subtitle,
                                fontSize = if (rightAction != null) 12.sp else 14.sp,
                                fontWeight = FontWeight.Normal,
                                fontFamily = LocalAppFont.current,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            if (subtitleChevron) {
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "Switch storage",
                                    tint = colors.muted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        Text(
                            text = subtitle,
                            fontSize = if (rightAction != null) 12.sp else 14.sp,
                            fontWeight = FontWeight.Normal,
                            fontFamily = LocalAppFont.current,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (rightAction != null) {
                rightAction()
            } else if (rightIcon != null) {
                CookieIconButton(
                    onClick = onRightClick,
                    icon = rightIcon,
                    bgColor = colors.card,
                    description = rightDescription,
                    iconTint = colors.text,
                    size = 46.dp,
                    lobes = 8
                )
            } else {
                Spacer(modifier = Modifier.size(46.dp))
            }
        }

        if (showSearch) {
            val iconShapeType = LocalIconShapeType.current
            val cornerRoundness = LocalCornerRoundness.current
            val searchBarShape = remember(iconShapeType, cornerRoundness) {
                getSearchBarShape(iconShapeType, cornerRoundness)
            }
            Spacer(modifier = Modifier.height(8.dp))

            // 56dp Search Pill with AI search sparkle cookie
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(searchBarShape)
                    .background(colors.insetCard)
                    .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), searchBarShape)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = colors.muted,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))

                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(
                        fontSize = 16.sp,
                        color = colors.text,
                        fontWeight = FontWeight.Normal,
                        fontFamily = LocalAppFont.current
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    singleLine = true,
                    decorationBox = { innerTextField ->
                        if (query.isEmpty()) {
                            Text(
                                text = searchPlaceholder,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Normal,
                                fontFamily = LocalAppFont.current,
                                color = colors.muted.copy(alpha = 0.7f)
                            )
                        }
                        innerTextField()
                    }
                )

                if (query.isNotEmpty()) {
                    CookieIconButton(
                        onClick = { onQueryChange("") },
                        icon = Icons.Default.Close,
                        bgColor = colors.card,
                        description = "Clear search",
                        iconTint = colors.text,
                        size = 32.dp,
                        lobes = 8
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }

                if (onAiSearchClick != null) {
                    CookieIconButton(
                        onClick = onAiSearchClick,
                        icon = Icons.Default.AutoAwesome,
                        bgColor = colors.card,
                        description = "AI Search / Organise",
                        iconTint = colors.text,
                        size = 38.dp,
                        lobes = 8
                    )
                }
            }
        }
    }
}

@Composable
fun ExpressiveHeader(
    title: String,
    subtitle: String = "",
    modifier: Modifier = Modifier,
    leftAction: (@Composable () -> Unit)? = null,
    rightAction: (@Composable () -> Unit)? = null
) {
    val colors = ExpressiveTheme.colors
    ExpressiveScreenHeader(
        title = title,
        subtitle = subtitle,
        modifier = modifier,
        leftIcon = Icons.Default.Menu,
        rightAction = rightAction,
        rightIcon = if (rightAction == null) Icons.Outlined.Delete else null,
        showSearch = false
    )
}

@Composable
fun PageHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    ExpressiveScreenHeader(
        title = title,
        subtitle = subtitle,
        modifier = modifier.padding(horizontal = 12.dp),
        leftIcon = Icons.AutoMirrored.Filled.ArrowBack,
        onLeftClick = onBack,
        leftDescription = "Back",
        rightIcon = null,
        rightAction = if (actions != null) {
            {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }
        } else null,
        showSearch = false
    )
}

/**
 * Quick toolbar toggle button to show or hide dot/hidden files without opening Settings.
 */
@Composable
fun ShowHiddenFilesButton(
    showHidden: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp
) {
    val colors = ExpressiveTheme.colors
    val haptics = LocalHaptics.current
    val bgColor by animateColorAsState(
        targetValue = if (showHidden) colors.accent else colors.card,
        animationSpec = tween(180),
        label = "hidden_files_bg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (showHidden) colors.ink else colors.text,
        animationSpec = tween(180),
        label = "hidden_files_tint"
    )
    CookieIconButton(
        onClick = {
            haptics.tap()
            onToggle()
        },
        icon = if (showHidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
        bgColor = bgColor,
        iconTint = iconTint,
        description = if (showHidden) "Hide hidden files" else "Show hidden files",
        modifier = modifier,
        size = size,
        lobes = 8
    )
}

// ═══════════════════════════════════════════════════════════════════════
// EXPRESSIVE SWITCH
// ═══════════════════════════════════════════════════════════════════════

@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = ExpressiveTheme.colors
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "switch_knob"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.accent else colors.insetCard,
        animationSpec = tween(200),
        label = "switch_track"
    )
    val knobColor = if (checked) colors.ink else colors.muted

    Box(
        modifier = modifier
            .width(58.dp)
            .height(34.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(17.dp))
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = { onCheckedChange(!checked) }
            )
            .padding(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .offset(x = thumbOffset)
                .clip(CircleShape)
                .background(knobColor)
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════
// EXPRESSIVE SLIDER
// ═══════════════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    enabled: Boolean = true
) {
    val colors = ExpressiveTheme.colors
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        modifier = modifier.height(38.dp),
        colors = SliderDefaults.colors(
            thumbColor = colors.accent,
            activeTrackColor = colors.accent,
            inactiveTrackColor = colors.insetCard
        ),
        track = { sliderState ->
            SliderDefaults.Track(
                sliderState = sliderState,
                thumbTrackGapSize = 0.dp,
                trackInsideCornerSize = 0.dp,
                drawStopIndicator = null,
                colors = SliderDefaults.colors(
                    activeTrackColor = colors.accent,
                    inactiveTrackColor = colors.insetCard
                )
            )
        }
    )
}

// ═══════════════════════════════════════════════════════════════════════
// EXPRESSIVE CHIP
// ═══════════════════════════════════════════════════════════════════════

@Composable
fun ExpressiveChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconSize: Dp = 20.dp,
    iconSpacing: Dp = 8.dp,
    shape: Shape? = null
) {
    val colors = ExpressiveTheme.colors
    val reduced = ExpressiveMotion.isReducedMotion()
    val roundness = LocalCornerRoundness.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val bgColor by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.card,
        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "chip_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) colors.ink else colors.text,
        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "chip_fg"
    )

    val maxR = (19f * (roundness * 2f).coerceIn(0f, 1.4f)).coerceIn(0f, 22f)
    val restingR = (14f * (roundness * 2f)).coerceIn(0f, maxR)
    val targetRadius = when {
        isPressed && !reduced -> (restingR * 0.55f).dp
        selected -> maxR.dp
        else -> restingR.dp
    }
    val cornerDp by animateDpAsState(
        targetValue = targetRadius,
        animationSpec = if (reduced) snap() else ExpressiveMotion.DpSpringSpec,
        label = "chip_corner"
    )
    val chipShape = shape ?: RoundedCornerShape(cornerDp)

    Row(
        modifier = modifier
            .height(38.dp)
            .pressScale(pressedScale = 0.95f, interactionSource = interactionSource)
            .clip(chipShape)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(iconSize)
            )
            Spacer(modifier = Modifier.width(iconSpacing))
        }
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontFamily = LocalAppFont.current,
            color = textColor,
            maxLines = 1
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════
// M3 EXPRESSIVE WAVY PROGRESS, CONNECTED GROUPS & SPLIT BUTTONS
// ═══════════════════════════════════════════════════════════════════════

/**
 * Material 3 Expressive wavy linear progress indicator with animated sine-wave active segment,
 * stop-dot indicator, and rounded remaining track.
 */
@Composable
fun ExpressiveWavyLinearProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = ExpressiveTheme.colors.accent,
    trackColor: Color = ExpressiveTheme.colors.insetCard,
    strokeWidth: Dp = 4.dp,
    waveAmplitude: Dp = 2.6.dp,
    wavelength: Dp = 22.dp,
    animateWave: Boolean = true
) {
    val reduced = ExpressiveMotion.isReducedMotion()
    val clampedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsDefault,
        label = "wavy_progress"
    )

    val phase = if (animateWave && !reduced && clampedProgress > 0.01f && clampedProgress < 0.999f) {
        val infiniteTransition = rememberInfiniteTransition(label = "wavy_linear")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * kotlin.math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavy_phase"
        ).value
    } else {
        0f
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height((waveAmplitude * 2) + strokeWidth + 4.dp)
    ) {
        val centerY = size.height / 2f
        val strokePx = strokeWidth.toPx()
        val ampPx = if (clampedProgress > 0.02f) waveAmplitude.toPx() else 0f
        val lambdaPx = wavelength.toPx().coerceAtLeast(8f)
        val gapPx = 4.dp.toPx()
        val activeEndX = (size.width * clampedProgress).coerceIn(0f, size.width)

        // Inactive remaining track
        val trackStartX = (activeEndX + gapPx).coerceAtMost(size.width)
        if (trackStartX < size.width - strokePx * 0.5f) {
            drawLine(
                color = trackColor,
                start = Offset(trackStartX, centerY),
                end = Offset(size.width - strokePx * 0.5f, centerY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        // Stop dot at the end of track
        if (clampedProgress < 0.99f) {
            drawCircle(
                color = activeColor.copy(alpha = 0.72f),
                radius = strokePx * 0.48f,
                center = Offset(size.width - strokePx * 0.5f, centerY)
            )
        }

        // Active sinusoidal wave path
        if (activeEndX > strokePx * 0.5f) {
            val wavePath = Path()
            val startX = strokePx * 0.5f
            val span = (activeEndX - startX).coerceAtLeast(1f)
            val steps = (span / 2.5f).toInt().coerceIn(8, 240)
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = startX + span * t
                val envelope = if (t > 0.92f) ((1f - t) / 0.08f).coerceIn(0f, 1f) else 1f
                val angle = (x / lambdaPx) * (2.0 * kotlin.math.PI).toFloat() - phase
                val y = centerY + ampPx * envelope * kotlin.math.sin(angle.toDouble()).toFloat()
                if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }
            drawPath(
                path = wavePath,
                color = activeColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * Material 3 Expressive undulating wavy circular loading indicator.
 */
@Composable
fun ExpressiveWavyCircularProgress(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    color: Color = ExpressiveTheme.colors.accent,
    trackColor: Color = ExpressiveTheme.colors.insetCard,
    strokeWidth: Dp = 3.5.dp
) {
    val reduced = ExpressiveMotion.isReducedMotion()
    val rotation: Float
    val wavePhase: Float
    if (reduced) {
        rotation = 0f
        wavePhase = 0f
    } else {
        val transition = rememberInfiniteTransition(label = "wavy_circle")
        rotation = transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavy_circle_rot"
        ).value
        wavePhase = transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * kotlin.math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavy_circle_phase"
        ).value
    }

    Canvas(modifier = modifier.size(size)) {
        val strokePx = strokeWidth.toPx()
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val baseRadius = (this.size.minDimension - strokePx * 2f) / 2f - 2.dp.toPx()
        val amp = 1.6.dp.toPx()

        drawCircle(
            color = trackColor,
            radius = baseRadius,
            center = Offset(cx, cy),
            style = Stroke(width = strokePx)
        )

        val sweepDeg = 270f
        val startRad = Math.toRadians(rotation.toDouble())
        val sweepRad = Math.toRadians(sweepDeg.toDouble())
        val steps = 72
        val path = Path()
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val theta = startRad + sweepRad * t
            val r = baseRadius + amp * kotlin.math.sin(t * 7.0 * kotlin.math.PI + wavePhase).toFloat()
            val x = cx + (r * kotlin.math.cos(theta)).toFloat()
            val y = cy + (r * kotlin.math.sin(theta)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
    }
}

data class ConnectedButtonOption(
    val label: String,
    val icon: ImageVector? = null
)

/**
 * Material 3 Expressive connected button group with large outer corners,
 * tight inner adjacent corners, and spring-animated selection states.
 */
@Composable
fun ExpressiveConnectedButtonGroup(
    options: List<ConnectedButtonOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val reduced = ExpressiveMotion.isReducedMotion()
    val roundness = LocalCornerRoundness.current
    val outerCornerDp = (20f * (roundness * 2f).coerceIn(0f, 1.4f)).dp
    val innerCornerDp = (6f * (roundness * 2f).coerceIn(0f, 1.4f)).dp

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = index == selectedIndex
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()

            val leftRadius = if (index == 0 || isSelected) outerCornerDp else innerCornerDp
            val rightRadius = if (index == options.lastIndex || isSelected) outerCornerDp else innerCornerDp
            val startCorner by animateDpAsState(
                targetValue = if (isPressed && !reduced) (leftRadius * 0.65f) else leftRadius,
                animationSpec = if (reduced) snap() else ExpressiveMotion.DpSpringSpec,
                label = "conn_start_$index"
            )
            val endCorner by animateDpAsState(
                targetValue = if (isPressed && !reduced) (rightRadius * 0.65f) else rightRadius,
                animationSpec = if (reduced) snap() else ExpressiveMotion.DpSpringSpec,
                label = "conn_end_$index"
            )
            val shape = RoundedCornerShape(
                topStart = startCorner,
                bottomStart = startCorner,
                topEnd = endCorner,
                bottomEnd = endCorner
            )
            val bg by animateColorAsState(
                targetValue = if (isSelected) colors.accent else colors.card,
                animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
                label = "conn_bg_$index"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) colors.ink else colors.text,
                animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
                label = "conn_fg_$index"
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .pressScale(pressedScale = 0.96f, interactionSource = interactionSource)
                    .clip(shape)
                    .background(bg)
                    .border(
                        width = if (isSelected) 0.dp else 1.dp,
                        color = if (isSelected) Color.Transparent else colors.line.copy(alpha = colors.lineAlpha),
                        shape = shape
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelect(index) }
                    )
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (option.icon != null) {
                    Icon(
                        imageVector = option.icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = option.label,
                    fontSize = 13.5.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    fontFamily = LocalAppFont.current,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Material 3 Expressive asymmetric Split Button:
 * primary pill action on the left + compact connected menu trigger on the right.
 */
@Composable
fun ExpressiveSplitButton(
    label: String,
    icon: ImageVector? = null,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = ExpressiveTheme.colors.accent,
    contentColor: Color = ExpressiveTheme.colors.ink
) {
    val roundness = LocalCornerRoundness.current
    val outerR = (22f * (roundness * 2f).coerceIn(0f, 1.3f)).dp
    val innerR = (6f * (roundness * 2f).coerceIn(0f, 1.3f)).dp
    val primaryShape = RoundedCornerShape(topStart = outerR, bottomStart = outerR, topEnd = innerR, bottomEnd = innerR)
    val secondaryShape = RoundedCornerShape(topStart = innerR, bottomStart = innerR, topEnd = outerR, bottomEnd = outerR)
    val leftInteraction = remember { MutableInteractionSource() }
    val rightInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .height(44.dp)
                .pressScale(pressedScale = 0.96f, interactionSource = leftInteraction)
                .clip(primaryShape)
                .background(containerColor)
                .clickable(
                    interactionSource = leftInteraction,
                    indication = null,
                    onClick = onPrimaryClick
                )
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = LocalAppFont.current,
                color = contentColor,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 44.dp)
                .pressScale(pressedScale = 0.94f, interactionSource = rightInteraction)
                .clip(secondaryShape)
                .background(containerColor)
                .clickable(
                    interactionSource = rightInteraction,
                    indication = null,
                    onClick = onSecondaryClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "More options",
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Interactive Material 3 Expressive wavy audio scrubber: renders an animated wavy active track
 * while playing (flattening smoothly when paused) behind a touchable transparent Slider thumb.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveWavySeekBar(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    isPlaying: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val ampDp by animateDpAsState(
        targetValue = if (isPlaying) 2.8.dp else 0.4.dp,
        animationSpec = ExpressiveMotion.DpSpringSpec,
        label = "wavy_seek_amp"
    )

    Box(
        modifier = modifier.height(36.dp),
        contentAlignment = Alignment.Center
    ) {
        ExpressiveWavyLinearProgress(
            progress = fraction,
            activeColor = colors.accent,
            trackColor = colors.insetCard,
            strokeWidth = 4.dp,
            waveAmplitude = ampDp,
            wavelength = 22.dp,
            animateWave = isPlaying,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent
            ),
            thumb = {
                Box(
                    modifier = Modifier
                        .size(width = 6.dp, height = 22.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                )
            },
            track = {
                Spacer(modifier = Modifier.fillMaxWidth().height(4.dp))
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════
// BOTTOM SHEET CONTENT
// ═══════════════════════════════════════════════════════════════════════

@Composable
fun ExpressiveSheetContent(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = ExpressiveTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.container)
            .padding(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .padding(top = 10.dp, bottom = 8.dp)
                .width(40.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(colors.muted.copy(alpha = 0.4f))
        )
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = LocalAppFont.current,
            color = colors.text,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        content()
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt().coerceIn(0, units.size - 1)
    return String.format(java.util.Locale.US, "%.1f %s", bytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
}

// ---- Folder meta (item count + size) --------------------------------------
// The size of a folder requires walking its files on disk. That used to run
// directly inside composition (main thread) for every visible folder on every
// recomposition, which made Browse/Home stall. It now runs once per folder on
// a background thread, is cached, and is limited to a few concurrent walks.
data class FolderMetaStats(
    val filesCount: Int?,
    val foldersCount: Int?,
    val sizeBytes: Long,
    val countsLabel: String,
    val sizeLabel: String,
    val combinedLabel: String
)

private val folderStatsCache = android.util.LruCache<String, FolderMetaStats>(1024)
private val folderMetaPermits = kotlinx.coroutines.sync.Semaphore(3)

private fun buildFolderCountsLabel(filesCount: Int?, foldersCount: Int?, fallbackSize: String): String {
    if (filesCount == null && foldersCount == null) {
        return if (fallbackSize.isNotEmpty() && !fallbackSize.equals("folder", true)) fallbackSize else "Empty"
    }
    val f = filesCount ?: 0
    val d = foldersCount ?: 0
    return when {
        f > 0 && d > 0 -> {
            val fText = if (f == 1) "1 file" else "$f files"
            val dText = if (d == 1) "1 folder" else "$d folders"
            "$fText, $dText"
        }
        d > 0 -> if (d == 1) "1 folder" else "$d folders"
        f > 0 -> if (f == 1) "1 file" else "$f files"
        else -> "0 files"
    }
}

private fun quickFolderStats(file: FileItem): FolderMetaStats {
    if (file.size.contains("file") && file.size.contains("·")) {
        val parts = file.size.split("·", limit = 2).map { it.trim() }
        val countsLabel = parts.getOrElse(0) { file.size }
        val sizeLabel = parts.getOrElse(1) { "" }
        return FolderMetaStats(
            filesCount = file.folderItemCount,
            foldersCount = null,
            sizeBytes = file.sizeBytes,
            countsLabel = countsLabel,
            sizeLabel = sizeLabel,
            combinedLabel = file.size
        )
    }
    val count = file.folderItemCount
    val countsLabel = if (count != null) {
        if (count == 1) "1 file" else "$count files"
    } else if (file.size.isNotEmpty() && !file.size.equals("folder", true)) {
        file.size
    } else {
        "0 files"
    }
    val sizeLabel = if (file.sizeBytes > 0) formatFileSize(file.sizeBytes) else ""
    val combined = if (sizeLabel.isNotEmpty()) "$countsLabel · $sizeLabel" else countsLabel
    return FolderMetaStats(
        filesCount = count,
        foldersCount = null,
        sizeBytes = file.sizeBytes,
        countsLabel = countsLabel,
        sizeLabel = sizeLabel,
        combinedLabel = combined
    )
}

@androidx.compose.runtime.Composable
fun rememberFolderStats(file: FileItem): FolderMetaStats {
    val key = "${file.path}|${file.lastModified}|${file.sizeBytes}|${file.folderItemCount}|${file.size}"
    val state = androidx.compose.runtime.produceState(
        initialValue = folderStatsCache.get(key) ?: quickFolderStats(file),
        key
    ) {
        if (folderStatsCache.get(key) == null) {
            val computed = folderPermitsCompute(file)
            folderStatsCache.put(key, computed)
            value = computed
        }
    }
    return state.value
}

private suspend fun folderPermitsCompute(file: FileItem): FolderMetaStats =
    folderMetaPermits.withPermit {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            formatFolderStats(file)
        }
    }

@androidx.compose.runtime.Composable
fun rememberFolderMeta(file: FileItem): String = rememberFolderStats(file).combinedLabel

fun formatFolderStats(file: FileItem): FolderMetaStats {
    if (com.ripple.filemanager.isCloudPath(file.path)) {
        val count = file.folderItemCount
        val label = if (count != null) {
            if (count == 1) "1 item" else "$count items"
        } else if (file.changed.isNotEmpty() && file.changed != "Unknown") {
            file.changed
        } else {
            "Folder"
        }
        val sizeStr = if (file.sizeBytes > 0) formatFileSize(file.sizeBytes) else ""
        return FolderMetaStats(
            filesCount = count,
            foldersCount = null,
            sizeBytes = file.sizeBytes,
            countsLabel = label,
            sizeLabel = sizeStr,
            combinedLabel = if (sizeStr.isNotEmpty()) "$label · $sizeStr" else label
        )
    }
    if (file.size.contains("file") && file.size.contains("·")) {
        return quickFolderStats(file)
    }

    var filesCount: Int? = null
    var foldersCount: Int? = null
    try {
        val f = java.io.File(file.path)
        if (f.exists() && f.isDirectory) {
            val children = f.listFiles()?.filter { !it.name.startsWith(".") }
            if (children != null) {
                var dirs = 0
                var files = 0
                for (child in children) {
                    if (child.isDirectory) dirs++ else files++
                }
                filesCount = files
                foldersCount = dirs
            }
        }
    } catch (_: Exception) {}

    if (filesCount == null && file.folderItemCount != null) {
        filesCount = file.folderItemCount
    }

    val sizeBytes = if (file.sizeBytes > 0) file.sizeBytes else try {
        val f = java.io.File(file.path)
        if (f.exists() && f.isDirectory) {
            var sum = 0L
            f.walkTopDown().onEnter { !it.isHidden && !it.name.startsWith(".") && it.name != "Android" }.filter { it.isFile && !it.name.startsWith(".") }.take(5000).forEach { sum += it.length() }
            sum
        } else 0L
    } catch (_: Exception) { 0L }

    val countsLabel = buildFolderCountsLabel(filesCount, foldersCount, file.size)
    val sizeLabel = formatFileSize(sizeBytes)
    return FolderMetaStats(
        filesCount = filesCount,
        foldersCount = foldersCount,
        sizeBytes = sizeBytes,
        countsLabel = countsLabel,
        sizeLabel = sizeLabel,
        combinedLabel = "$countsLabel · $sizeLabel"
    )
}

fun formatFolderMeta(file: FileItem): String = formatFolderStats(file).combinedLabel

fun formatFileDateTime(file: FileItem): String {
    if (file.lastModified > 0) {
        val sdf = java.text.SimpleDateFormat("MMM d, yyyy · hh:mm a", java.util.Locale.getDefault())
        return sdf.format(java.util.Date(file.lastModified))
    }
    return file.changed
}

fun formatFileMeta(file: FileItem): String {
    val dateTime = formatFileDateTime(file)
    val rawSize = file.size
    val sizeStr = if (rawSize.isNotEmpty() && !rawSize.contains("file") && !rawSize.contains("item") && rawSize != "--" && rawSize != "Unknown") rawSize else if (file.sizeBytes > 0L) formatFileSize(file.sizeBytes) else ""
    return if (sizeStr.isNotEmpty() && dateTime.isNotEmpty()) {
        "$sizeStr · $dateTime"
    } else {
        sizeStr.ifEmpty { dateTime }
    }
}

@Composable
private fun BlurredFolderColorBackdrop(
    folderAccent: Color,
    cardColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    folderAccent.copy(alpha = 0.34f),
                    folderAccent.copy(alpha = 0.16f)
                )
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    folderAccent.copy(alpha = 0.68f),
                    folderAccent.copy(alpha = 0.28f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.38f, size.height * 0.44f),
                radius = size.maxDimension * 0.80f
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    folderAccent.copy(alpha = 0.46f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.80f, size.height * 0.28f),
                radius = size.maxDimension * 0.65f
            )
        )
        drawRect(
            brush = Brush.verticalGradient(
                0.72f to Color.Transparent,
                1.0f to cardColor.copy(alpha = 0.38f)
            )
        )
    }
}

@Composable
private fun FolderTabTopBackdrop(
    folderAccent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val tabWidth = size.width * 0.44f
        val slopeWidth = size.width * 0.11f
        val tabTop = 0f
        val bodyTop = size.height * 0.22f
        val path = Path().apply {
            moveTo(0f, size.height)
            lineTo(0f, tabTop)
            lineTo(tabWidth, tabTop)
            lineTo(tabWidth + slopeWidth, bodyTop)
            lineTo(size.width, bodyTop)
            lineTo(size.width, size.height)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(
                    folderAccent.copy(alpha = 0.46f),
                    folderAccent.copy(alpha = 0.24f)
                )
            )
        )
        drawLine(
            color = folderAccent.copy(alpha = 0.55f),
            start = Offset(0f, size.height - 1f),
            end = Offset(size.width, size.height - 1f),
            strokeWidth = 1.5f
        )
    }
}

@Composable
private fun FullGlowCardBackdrop(
    folderAccent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    folderAccent.copy(alpha = 0.30f),
                    folderAccent.copy(alpha = 0.10f)
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    folderAccent.copy(alpha = 0.34f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.24f, size.height * 0.28f),
                radius = size.maxDimension * 0.65f
            )
        )
    }
}

@Composable
private fun FolderStyleMediaArea(
    style: FolderContainerStyle,
    folderName: String,
    folderAccent: Color,
    folderIconSize: Dp,
    isGridMode: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val iconTint = lerp(folderAccent, colors.text, 0.36f)
    Box(modifier = modifier) {
        when (style) {
            FolderContainerStyle.BLURRED -> {
                BlurredFolderColorBackdrop(
                    folderAccent = folderAccent,
                    cardColor = colors.card,
                    modifier = Modifier.fillMaxSize()
                )
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = folderName,
                    tint = iconTint,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(folderIconSize)
                )
            }
            FolderContainerStyle.FROSTED_GLASS -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                folderAccent.copy(alpha = 0.26f),
                                folderAccent.copy(alpha = 0.06f)
                            )
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(folderIconSize + 18.dp)
                        .clip(CircleShape)
                        .background(colors.card.copy(alpha = 0.78f))
                        .border(1.dp, folderAccent.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = folderName,
                        tint = iconTint,
                        modifier = Modifier.size(folderIconSize)
                    )
                }
            }
            FolderContainerStyle.FOLDER_TAB -> {
                if (isGridMode) {
                    FolderTabTopBackdrop(
                        folderAccent = folderAccent,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(folderAccent.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .width(5.dp)
                                .fillMaxHeight()
                                .background(folderAccent.copy(alpha = 0.78f))
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = folderName,
                    tint = iconTint,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = if (isGridMode) 6.dp else 0.dp)
                        .size(folderIconSize)
                )
            }
            FolderContainerStyle.FULL_GLOW -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(folderIconSize * 2.3f)) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    folderAccent.copy(alpha = 0.45f),
                                    Color.Transparent
                                )
                            )
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = folderName,
                        tint = iconTint,
                        modifier = Modifier.size(folderIconSize)
                    )
                }
            }
            FolderContainerStyle.MINIMAL -> {
                val badgeShape = dynamicRoundShape(10f, 16f)
                val badgeSize = folderIconSize + 16.dp
                Box(
                    modifier = Modifier
                        .align(if (isGridMode) Alignment.CenterStart else Alignment.Center)
                        .padding(start = if (isGridMode) 12.dp else 0.dp)
                        .size(badgeSize)
                        .clip(badgeShape)
                        .background(folderAccent.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = folderName,
                        tint = iconTint,
                        modifier = Modifier.size(folderIconSize)
                    )
                }
            }
        }
    }
}

/**
 * Miniature preview tile for a [FolderContainerStyle], rendered inside Appearance settings.
 */
@Composable
fun FolderContainerStylePreview(
    style: FolderContainerStyle,
    accentColor: Color,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val cardShape = dynamicRoundShape(14f, 22f)
    val baseBg = when (style) {
        FolderContainerStyle.FROSTED_GLASS -> lerp(colors.card, accentColor, 0.10f)
        else -> colors.card
    }
    val borderColor = when {
        isSelected -> colors.accent
        style == FolderContainerStyle.FROSTED_GLASS -> accentColor.copy(alpha = 0.55f)
        else -> colors.line.copy(alpha = colors.lineAlpha)
    }

    Box(
        modifier = modifier
            .size(width = 74.dp, height = 78.dp)
            .clip(cardShape)
            .background(baseBg)
            .border(if (isSelected) 2.dp else 1.dp, borderColor, cardShape)
    ) {
        if (style == FolderContainerStyle.FULL_GLOW) {
            FullGlowCardBackdrop(accentColor, Modifier.fillMaxSize())
        }
        Column(modifier = Modifier.fillMaxSize()) {
            val topFractionHeight = if (style == FolderContainerStyle.MINIMAL) 36.dp else 40.dp
            FolderStyleMediaArea(
                style = style,
                folderName = style.label,
                folderAccent = accentColor,
                folderIconSize = 15.dp,
                isGridMode = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topFractionHeight)
            )
            if (style == FolderContainerStyle.BLURRED) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colors.line.copy(alpha = (colors.lineAlpha * 0.7f).coerceIn(0f, 1f))
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.text.copy(alpha = 0.55f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.50f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.muted.copy(alpha = 0.5f))
                )
            }
        }
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = colors.ink,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

@Composable
private fun CardTopOrLeftMediaArea(
    file: FileItem,
    isSelected: Boolean,
    folderIconSize: Dp,
    fileFallbackIconSize: Dp,
    playBadgeSize: Dp,
    selectedBadgeSize: Dp,
    selectedBadgePadding: Dp,
    apkIconPadding: Dp,
    folderStyle: FolderContainerStyle = LocalFolderContainerStyle.current,
    isGridMode: Boolean = true,
    modifier: Modifier = Modifier,
    onFullBleedThumbnailChanged: (Boolean) -> Unit = {}
) {
    val colors = ExpressiveTheme.colors
    val isFolder = file.type == "folder"
    val ext = remember(file.name) {
        file.name.substringAfterLast('.', "").lowercase(Locale.getDefault())
    }
    val isApk = ext in setOf("apk", "xapk", "apks")
    val canShowThumbnail = remember(file.type, file.name, file.path, file.thumbnailLink) {
        !isFolder && hasThumbnail(file)
    }
    var thumbnailLoadFailed by remember(file.path, file.thumbnailLink) { mutableStateOf(false) }
    val hasActiveThumbnail = canShowThumbnail && !thumbnailLoadFailed

    LaunchedEffect(hasActiveThumbnail, isApk) {
        onFullBleedThumbnailChanged(hasActiveThumbnail && !isApk)
    }

    val mediaContainerBg = when {
        isFolder && (folderStyle == FolderContainerStyle.FULL_GLOW || folderStyle == FolderContainerStyle.MINIMAL || folderStyle == FolderContainerStyle.FROSTED_GLASS) -> Color.Transparent
        isFolder -> colors.insetCard.copy(alpha = 0.4f)
        else -> colors.insetCard
    }

    Box(
        modifier = modifier.background(mediaContainerBg)
    ) {
        if (isFolder) {
            val folderAccent = com.ripple.filemanager.ui.getFolderAccent(file.name)
            FolderStyleMediaArea(
                style = folderStyle,
                folderName = file.name,
                folderAccent = folderAccent,
                folderIconSize = folderIconSize,
                isGridMode = isGridMode,
                modifier = Modifier.fillMaxSize()
            )
        } else if (hasActiveThumbnail) {
            val context = LocalContext.current
            val isVideo = file.type == "video" || ext in setOf("mp4", "mkv", "mov", "webm", "avi", "3gp", "ts", "m4v")
            val model = remember(file.path, file.thumbnailLink) {
                when {
                    file.thumbnailLink != null -> file.thumbnailLink
                    file.path.isNotEmpty() -> File(file.path)
                    else -> null
                }
            }
            if (model != null) {
                val request = remember(model) {
                    ImageRequest.Builder(context)
                        .data(model)
                        .apply {
                            if (isVideo) videoFrameMillis(1000L)
                        }
                        .listener(onError = { _, _ -> thumbnailLoadFailed = true })
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = file.name,
                    contentScale = if (isApk) ContentScale.Fit else ContentScale.Crop,
                    modifier = if (isApk) Modifier.fillMaxSize().padding(apkIconPadding) else Modifier.fillMaxSize()
                )
                if (isVideo) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(playBadgeSize)
                            .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(playBadgeSize * 0.6f)
                        )
                    }
                }
            } else {
                thumbnailLoadFailed = true
            }
        }

        if (!isFolder && !hasActiveThumbnail) {
            val pastel = remember(file.name) {
                ExpressiveTokens.categoryPastel(fileCategoryForName(file.name))
            }
            CookieIcon(
                icon = fileIconForFile(file.type, ext),
                bgColor = pastel,
                iconTint = ExpressiveTokens.OnPastel,
                size = fileFallbackIconSize,
                lobes = cookieLobesForName(file.name),
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(selectedBadgePadding)
                    .size(selectedBadgeSize)
                    .clip(CircleShape)
                    .background(colors.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = colors.ink,
                    modifier = Modifier.size(selectedBadgeSize * 0.65f)
                )
            }
        }
    }
}

/**
 * Unified compact two-half grid card used for both folders and files across Browse, Cloud, and Categories.
 * - Top half: for folders, a soft blurred accent-color wash with a compact folder icon;
 *   for files, the file thumbnail (or file type icon fallback) filling the top area.
 * - Bottom half: name, item counts/size, and size/date metadata.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpressiveTwoHalfGridCard(
    file: FileItem,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
    columns: Int = 2,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val isFolder = file.type == "folder"
    val folderStyle = LocalFolderContainerStyle.current
    val activeQuery = LocalSearchQuery.current
    val folderAccent = if (isFolder) com.ripple.filemanager.ui.getFolderAccent(file.name) else colors.accent
    val sizeScale = LocalGridCardScale.current.coerceIn(0.70f, 1.35f)
    val baseRadius = when {
        columns >= 4 -> 16f
        columns == 3 -> 22f
        else -> 28f
    }
    val cardShape = dynamicRoundShape(baseRadius)

    val topHeight = (when {
        isFolder && folderStyle == FolderContainerStyle.MINIMAL -> when {
            columns >= 4 -> 42f
            columns == 3 -> 48f
            else -> 54f
        }
        columns >= 4 -> 52f
        columns == 3 -> 62f
        else -> 72f
    } * sizeScale).dp
    val bottomMinHeight = (when {
        columns >= 4 -> 48f
        columns == 3 -> 56f
        else -> 64f
    } * sizeScale).dp
    val folderIconSize = (when {
        columns >= 4 -> 14f
        columns == 3 -> 16f
        else -> 18f
    } * sizeScale).dp
    val fileFallbackIconSize = (when {
        columns >= 4 -> 26f
        columns == 3 -> 32f
        else -> 38f
    } * sizeScale).dp
    val bottomPadH = when {
        columns >= 4 -> 8.dp
        columns == 3 -> 10.dp
        else -> 12.dp
    }
    val bottomPadV = when {
        columns >= 4 -> 5.dp
        columns == 3 -> 6.dp
        else -> 8.dp
    }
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

    var hasFullBleedThumbnail by remember(file.path, file.thumbnailLink) { mutableStateOf(false) }

    val cardBg = when {
        isFolder && folderStyle == FolderContainerStyle.FROSTED_GLASS -> lerp(colors.card, folderAccent, 0.08f)
        else -> colors.card
    }
    val cardBorderColor = when {
        isSelected -> colors.accent
        isFolder && folderStyle == FolderContainerStyle.FROSTED_GLASS -> folderAccent.copy(alpha = 0.55f)
        else -> colors.line.copy(alpha = colors.lineAlpha)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (file.isHidden) 0.55f else 1f)
            .clip(cardShape)
            .background(cardBg)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = cardBorderColor,
                shape = cardShape
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onSelect
            )
    ) {
        if (isFolder && folderStyle == FolderContainerStyle.FULL_GLOW) {
            FullGlowCardBackdrop(
                folderAccent = folderAccent,
                modifier = Modifier.matchParentSize()
            )
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topHeight)
            ) {
                CardTopOrLeftMediaArea(
                    file = file,
                    isSelected = isSelected,
                    folderIconSize = folderIconSize,
                    fileFallbackIconSize = fileFallbackIconSize,
                    playBadgeSize = if (columns >= 4) 22.dp else 28.dp,
                    selectedBadgeSize = if (columns >= 4) 18.dp else 22.dp,
                    selectedBadgePadding = if (columns >= 4) 5.dp else 7.dp,
                    apkIconPadding = if (columns >= 4) 7.dp else 10.dp,
                    folderStyle = folderStyle,
                    isGridMode = true,
                    modifier = Modifier.fillMaxSize(),
                    onFullBleedThumbnailChanged = { hasFullBleedThumbnail = it }
                )

                if (hasFullBleedThumbnail) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(if (columns >= 4) 4.dp else 6.dp)
                            .size(if (columns >= 4) 22.dp else 26.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.42f))
                            .clickable(onClick = onMenuClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Menu",
                            tint = Color.White,
                            modifier = Modifier.size(if (columns >= 4) 13.dp else 15.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = onMenuClick,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(if (columns >= 4) 2.dp else 4.dp)
                            .size(if (columns >= 4) 22.dp else 28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Menu",
                            tint = colors.text.copy(alpha = 0.72f),
                            modifier = Modifier.size(if (columns >= 4) 14.dp else 16.dp)
                        )
                    }
                }
            }

            if (!isFolder || folderStyle == FolderContainerStyle.BLURRED) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colors.line.copy(alpha = (colors.lineAlpha * 0.7f).coerceIn(0f, 1f))
                )
            }

            // Bottom half: name, item counts/size, and size/date
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = bottomMinHeight)
                    .padding(horizontal = bottomPadH, vertical = bottomPadV),
                verticalArrangement = Arrangement.spacedBy(
                    if (columns >= 4) 1.5.dp else 3.dp,
                    Alignment.CenterVertically
                )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val highlightedTitle = remember(file.name, activeQuery, colors.accent) {
                        highlightSearchMatches(file.name, activeQuery, colors.accent.copy(alpha = 0.28f))
                    }
                    Text(
                        text = highlightedTitle,
                        fontFamily = LocalAppFont.current,
                        fontSize = titleFontSize,
                        lineHeight = if (columns >= 4) 14.sp else if (columns == 3) 15.sp else 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.text,
                        maxLines = if (columns >= 4) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (file.isLocked) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Locked",
                            tint = colors.accent,
                            modifier = Modifier.size(if (columns >= 4) 10.dp else 12.dp)
                        )
                    }
                }

                if (isFolder) {
                    val stats = rememberFolderStats(file)
                    Text(
                        text = stats.countsLabel,
                        fontFamily = LocalAppFont.current,
                        fontSize = metaFontSize,
                        lineHeight = if (columns >= 4) 12.sp else 13.sp,
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (stats.sizeLabel.isNotEmpty()) {
                        Text(
                            text = stats.sizeLabel,
                            fontFamily = LocalAppFont.current,
                            fontSize = metaFontSize,
                            lineHeight = if (columns >= 4) 12.sp else 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.muted.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    val sizeLabel = remember(file.size, file.sizeBytes) {
                        val raw = file.size
                        when {
                            raw.isNotEmpty() && !raw.contains("file") && !raw.contains("item") && raw != "--" && raw != "Unknown" -> raw
                            file.sizeBytes > 0L -> formatFileSize(file.sizeBytes)
                            else -> ""
                        }
                    }
                    val dateLabel = remember(file.lastModified, file.changed) {
                        formatFileDateTime(file)
                    }
                    if (sizeLabel.isNotEmpty()) {
                        Text(
                            text = sizeLabel,
                            fontFamily = LocalAppFont.current,
                            fontSize = metaFontSize,
                            lineHeight = if (columns >= 4) 12.sp else 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (dateLabel.isNotEmpty()) {
                        Text(
                            text = dateLabel,
                            fontFamily = LocalAppFont.current,
                            fontSize = metaFontSize,
                            lineHeight = if (columns >= 4) 12.sp else 13.sp,
                            color = colors.muted.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Shared split list row card with a slightly cut left section:
 * - For folders: blurred accent color backdrop with a small folder icon inside, divider,
 *   and folder name + item counts & size details on the right.
 * - For files: full-bleed thumbnail (or file type icon fallback) on the cut left section,
 *   divider, and file name + size & date details on the right.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpressiveTwoHalfListRow(
    file: FileItem,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val isFolder = file.type == "folder"
    val folderStyle = LocalFolderContainerStyle.current
    val activeQuery = LocalSearchQuery.current
    val folderAccent = if (isFolder) com.ripple.filemanager.ui.getFolderAccent(file.name) else colors.accent
    val rowShape = dynamicRoundShape(22f)

    val rowBg = when {
        isSelected -> colors.accent.copy(alpha = 0.14f)
        isFolder && folderStyle == FolderContainerStyle.FROSTED_GLASS -> lerp(colors.card, folderAccent, 0.08f)
        else -> colors.card
    }
    val rowBorderColor = when {
        isSelected -> colors.accent
        isFolder && folderStyle == FolderContainerStyle.FROSTED_GLASS -> folderAccent.copy(alpha = 0.55f)
        else -> colors.line.copy(alpha = colors.lineAlpha)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (file.isHidden) 0.55f else 1f)
            .clip(rowShape)
            .background(rowBg)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = rowBorderColor,
                shape = rowShape
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onSelect
            )
    ) {
        if (isFolder && folderStyle == FolderContainerStyle.FULL_GLOW) {
            FullGlowCardBackdrop(
                folderAccent = folderAccent,
                modifier = Modifier.matchParentSize()
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Cut left section with blurred folder accent + small folder icon (or file thumbnail)
            Box(
                modifier = Modifier
                    .width(62.dp)
                    .fillMaxHeight()
                    .defaultMinSize(minHeight = 60.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSelect
                    )
            ) {
                CardTopOrLeftMediaArea(
                    file = file,
                    isSelected = isSelected,
                    folderIconSize = 15.dp,
                    fileFallbackIconSize = 28.dp,
                    playBadgeSize = 20.dp,
                    selectedBadgeSize = 18.dp,
                    selectedBadgePadding = 6.dp,
                    apkIconPadding = 8.dp,
                    folderStyle = folderStyle,
                    isGridMode = false,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (!isFolder || folderStyle == FolderContainerStyle.BLURRED || folderStyle == FolderContainerStyle.FOLDER_TAB) {
                // Hairline cutting the left section cleanly from right details
                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .fillMaxHeight()
                        .background(colors.line.copy(alpha = (colors.lineAlpha * 0.7f).coerceIn(0f, 1f)))
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, top = 9.dp, bottom = 9.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val highlightedName = remember(file.name, activeQuery, colors.accent) {
                        highlightSearchMatches(file.name, activeQuery, colors.accent.copy(alpha = 0.28f))
                    }
                    Text(
                        text = highlightedName,
                        fontFamily = LocalAppFont.current,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (file.isLocked) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Locked",
                            tint = colors.accent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                if (isFolder) {
                    val stats = rememberFolderStats(file)
                    val folderLine = if (stats.sizeLabel.isNotEmpty()) {
                        "${stats.countsLabel} · ${stats.sizeLabel}"
                    } else {
                        stats.countsLabel
                    }
                    Text(
                        text = folderLine,
                        fontFamily = LocalAppFont.current,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        color = colors.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    val meta = formatFileMeta(file)
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            fontFamily = LocalAppFont.current,
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            color = colors.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            IconButton(onClick = onMenuClick) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Menu",
                    tint = colors.muted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun ExpressiveFolderGridCard(
    file: FileItem,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
    columns: Int = 2,
    modifier: Modifier = Modifier
) = ExpressiveTwoHalfGridCard(
    file = file,
    isSelected = isSelected,
    onSelect = onSelect,
    onClick = onClick,
    onMenuClick = onMenuClick,
    columns = columns,
    modifier = modifier
)

