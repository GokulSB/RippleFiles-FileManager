package com.ripple.filemanager.ui.expressive

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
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
import androidx.compose.material.icons.outlined.Mic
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.ripple.filemanager.CategoryCardStyle
import com.ripple.filemanager.StorageCardMetric
import com.ripple.filemanager.StorageCardStyle
import com.ripple.filemanager.FolderContainerStyle
import com.ripple.filemanager.SearchBarStyle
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
        fontSize = 26.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = LocalAppFont.current,
        letterSpacing = (-0.5).sp,
        color = color,
        modifier = modifier.expressiveTitleMotion("section_$title")
    )
}

val LocalCornerRoundness = compositionLocalOf { 0.5f }

/** Optional per-corner radius settings (each value 0..1, 0.5 = default). */
data class CornerSettings(
    val custom: Boolean = false,
    val topStart: Float = 0.5f,
    val topEnd: Float = 0.5f,
    val bottomEnd: Float = 0.5f,
    val bottomStart: Float = 0.5f
)

val LocalCornerSettings = compositionLocalOf { CornerSettings() }

/** Selectable shape for folder icons (Browse and Cloud pages). */
enum class FolderIconShape(val label: String) {
    MATCH_ICON("Match icon"),
    RANDOM("Random"),
    SPHERE("Sphere"),
    ROUNDED_SQUARE("Rounded square"),
    SQUIRCLE("Squircle"),
    PETAL("Petal"),
    COOKIE("Cookie")
}

val LocalFolderIconShape = compositionLocalOf { FolderIconShape.MATCH_ICON }

/** Shape for a folder's icon chip, following the folder icon shape or global icon shape setting. */
@Composable
fun folderIconShape(name: String): androidx.compose.ui.graphics.Shape {
    val setting = LocalFolderIconShape.current
    val resolved = if (setting == FolderIconShape.RANDOM) {
        val options = listOf(
            FolderIconShape.SPHERE,
            FolderIconShape.ROUNDED_SQUARE,
            FolderIconShape.PETAL,
            FolderIconShape.COOKIE,
            FolderIconShape.SQUIRCLE
        )
        options[(name.hashCode() and 0x7fffffff) % options.size]
    } else setting
    return when (resolved) {
        FolderIconShape.MATCH_ICON -> rememberIconShape(
            lobes = cookieLobesForName(name),
            cornerRoundness = LocalCornerRoundness.current
        )
        FolderIconShape.SPHERE, FolderIconShape.RANDOM -> roundShape()
        FolderIconShape.ROUNDED_SQUARE -> RoundedCornerShape(
            topStart = (14f * cornerScale(0)).dp,
            topEnd = (14f * cornerScale(1)).dp,
            bottomEnd = (14f * cornerScale(2)).dp,
            bottomStart = (14f * cornerScale(3)).dp
        )
        FolderIconShape.SQUIRCLE -> RoundedCornerShape(percent = 32)
        FolderIconShape.PETAL -> RoundedCornerShape(
            topStartPercent = 50,
            topEndPercent = 10,
            bottomEndPercent = 50,
            bottomStartPercent = 10
        )
        FolderIconShape.COOKIE -> rememberIconShape(
            type = com.ripple.filemanager.IconShapeType.COOKIE,
            lobes = cookieLobesForName(name),
            cornerRoundness = LocalCornerRoundness.current
        )
    }
}

/**
 * Scale multiplier (0..2, 1 = default) for one corner: 0 = top-start, 1 = top-end,
 * 2 = bottom-end, 3 = bottom-start. Follows the global roundness unless custom corners are on.
 */
@Composable
fun cornerScale(corner: Int): Float {
    val settings = LocalCornerSettings.current
    val value = if (settings.custom) {
        when (corner) {
            0 -> settings.topStart
            1 -> settings.topEnd
            2 -> settings.bottomEnd
            else -> settings.bottomStart
        }
    } else {
        LocalCornerRoundness.current
    }
    return (value * 2).coerceIn(0f, 2f)
}

/** Pill / circle shape that follows the corner radius settings (square at 0, full circle at default and above). */
@Composable
fun roundShape(): androidx.compose.ui.graphics.Shape {
    fun pct(scale: Float) = (50f * scale.coerceIn(0f, 1f)).toInt()
    return RoundedCornerShape(
        topStartPercent = pct(cornerScale(0)),
        topEndPercent = pct(cornerScale(1)),
        bottomEndPercent = pct(cornerScale(2)),
        bottomStartPercent = pct(cornerScale(3))
    )
}
val LocalGridCardScale = compositionLocalOf { 1.0f }
val LocalFolderContainerStyle = compositionLocalOf { FolderContainerStyle.TONAL_SURFACE }
val LocalSearchBarStyle = compositionLocalOf { SearchBarStyle.CLASSIC }
val LocalCategoryCardStyle = compositionLocalOf { CategoryCardStyle.CLASSIC }
val LocalStorageCardStyle = compositionLocalOf { StorageCardStyle.CLASSIC }
val LocalStorageCardMetric = compositionLocalOf { StorageCardMetric.FREE }
val LocalSearchAllStorage = compositionLocalOf { false }
val LocalOnToggleSearchScope = compositionLocalOf<((Boolean) -> Unit)?> { null }
val LocalOnAiCommand = compositionLocalOf<((String) -> Unit)?> { null }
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
    val ts = cornerScale(0)
    val te = cornerScale(1)
    val be = cornerScale(2)
    val bs = cornerScale(3)
    return RoundedCornerShape(
        topStart = (baseRadiusDp * ts).coerceIn(0f, maxRadiusDp).dp,
        topEnd = (baseRadiusDp * te).coerceIn(0f, maxRadiusDp).dp,
        bottomEnd = (baseRadiusDp * be).coerceIn(0f, maxRadiusDp).dp,
        bottomStart = (baseRadiusDp * bs).coerceIn(0f, maxRadiusDp).dp
    )
}

/** Rounded rectangle whose four corners each follow their own corner radius setting. */
@Composable
fun cornerShape(baseDp: Float): RoundedCornerShape = RoundedCornerShape(
    topStart = (baseDp * cornerScale(0)).dp,
    topEnd = (baseDp * cornerScale(1)).dp,
    bottomEnd = (baseDp * cornerScale(2)).dp,
    bottomStart = (baseDp * cornerScale(3)).dp
)

/**
 * Expressive group wrapper. The old heavy outer container was removed; cards now sit
 * directly on the screen background and carry the expressive shape themselves.
 * [cornerRadius] is kept for source compatibility.
 */
@Composable
fun SectionContainer(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = (34f * (LocalCornerRoundness.current * 2).coerceIn(0f, 2f)).dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        content = content
    )
}

/**
 * Expressive card. With no explicit [cornerRadius] it uses the asymmetric
 * expressive shape (large corners, one tight corner). An explicit radius stays uniform.
 */
@Composable
fun InnerCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = Dp.Unspecified,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    shape: androidx.compose.ui.graphics.Shape? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = ExpressiveTheme.colors
    val scale = (LocalCornerRoundness.current * 2).coerceIn(0f, 2f)
    val cardShape: androidx.compose.ui.graphics.Shape = if (shape != null) shape else if (cornerRadius == Dp.Unspecified) {
        RoundedCornerShape(
            topStart = (36f * cornerScale(0)).dp,
            topEnd = (36f * cornerScale(1)).dp,
            bottomEnd = (36f * cornerScale(2)).dp,
            bottomStart = (12f * cornerScale(3)).dp
        )
    } else {
        RoundedCornerShape(cornerRadius)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.card)
            .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), cardShape)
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

@Composable
private fun searchBarShapeForStyle(style: SearchBarStyle): Shape = when (style) {
    SearchBarStyle.SQUIRCLE_SCOPE -> cornerShape(18f)
    SearchBarStyle.CLASSIC,
    SearchBarStyle.SPLIT_AI_ORB,
    SearchBarStyle.FROSTED_GLOW,
    SearchBarStyle.DUAL_ACTION_ASK_AI -> cornerShape(30f)
}

/**
 * Unified expressive search bar supporting all 5 [SearchBarStyle] variants.
 * Every bar container and inner button/pill follows global & custom corner radius settings.
 */
@Composable
fun ExpressiveSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onAiSearchClick: (() -> Unit)? = null,
    style: SearchBarStyle = LocalSearchBarStyle.current,
    height: Dp = 58.dp,
    baseContainerColor: Color? = null
) {
    val colors = ExpressiveTheme.colors
    val isLight = colors.bg.luminance() > 0.5f
    val surfaceColor = baseContainerColor ?: colors.container
    val outerShape = searchBarShapeForStyle(style)
    val searchAllStorage = LocalSearchAllStorage.current
    val onToggleScope = LocalOnToggleSearchScope.current
    val onRunAiCommand = LocalOnAiCommand.current
    val reduced = ExpressiveMotion.isReducedMotion()
    val context = LocalContext.current

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                if (onRunAiCommand != null) {
                    onRunAiCommand(spoken)
                } else {
                    onQueryChange(spoken)
                }
            }
        }
    }

    fun launchVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, placeholder)
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Voice search is not available on this device", Toast.LENGTH_SHORT).show()
        }
    }

    @Composable
    fun RowScope.SearchFieldAndClear(
        fontSize: androidx.compose.ui.unit.TextUnit = 15.sp,
        fontWeight: FontWeight = FontWeight.Medium
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f),
            textStyle = TextStyle(
                fontSize = fontSize,
                color = colors.text,
                fontWeight = fontWeight,
                fontFamily = LocalAppFont.current
            ),
            cursorBrush = SolidColor(colors.accent),
            singleLine = true,
            decorationBox = { innerTextField ->
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = fontSize,
                        fontWeight = fontWeight,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                innerTextField()
            }
        )

        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = ExpressiveMotion.popEnter(reduced),
            exit = ExpressiveMotion.popExit(reduced)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val clearInteraction = remember { MutableInteractionSource() }
                val clearShape = roundShape()
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .pressScale(pressedScale = 0.90f, interactionSource = clearInteraction)
                        .clip(clearShape)
                        .background(colors.card)
                        .clickable(
                            interactionSource = clearInteraction,
                            indication = LocalIndication.current
                        ) { onQueryChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear search",
                        tint = colors.text,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
        }
    }

    @Composable
    fun VoiceActionButton(
        tint: Color = colors.muted,
        buttonSize: Dp = 32.dp,
        iconSize: Dp = 18.dp
    ) {
        IconButton(
            onClick = { launchVoiceSearch() },
            modifier = Modifier.size(buttonSize)
        ) {
            Icon(
                imageVector = Icons.Outlined.Mic,
                contentDescription = "Voice AI search",
                tint = tint,
                modifier = Modifier
                    .size(iconSize)
                    .expressiveIconMotion("search_mic_${style.name}")
            )
        }
    }

    when (style) {
        SearchBarStyle.CLASSIC -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(outerShape)
                    .background(surfaceColor)
                    .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), outerShape)
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = colors.muted,
                    modifier = Modifier
                        .size(21.dp)
                        .expressiveIconMotion("search_glass_${style.name}")
                )
                Spacer(modifier = Modifier.width(10.dp))
                SearchFieldAndClear()
                VoiceActionButton(tint = colors.muted)
                Spacer(modifier = Modifier.width(4.dp))
                if (onAiSearchClick != null) {
                    val aiSize = (height - 10.dp).coerceAtLeast(36.dp)
                    val aiInteraction = remember { MutableInteractionSource() }
                    val aiShape = roundShape()
                    Box(
                        modifier = Modifier
                            .size(aiSize)
                            .pressScale(pressedScale = 0.92f, interactionSource = aiInteraction)
                            .clip(aiShape)
                            .background(colors.accent)
                            .clickable(
                                interactionSource = aiInteraction,
                                indication = LocalIndication.current,
                                onClick = onAiSearchClick
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Search",
                            tint = colors.ink,
                            modifier = Modifier
                                .size(22.dp)
                                .expressiveIconMotion("search_ai_${style.name}")
                        )
                    }
                }
            }
        }

        SearchBarStyle.SPLIT_AI_ORB -> {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(height)
                        .clip(outerShape)
                        .background(surfaceColor)
                        .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), outerShape)
                        .padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = colors.muted,
                        modifier = Modifier
                            .size(20.dp)
                            .expressiveIconMotion("search_glass_${style.name}")
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    SearchFieldAndClear()
                    VoiceActionButton(tint = colors.muted)
                }
                if (onAiSearchClick != null) {
                    val orbShape = roundShape()
                    val orbInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(height)
                            .pressScale(pressedScale = 0.92f, interactionSource = orbInteraction)
                            .clip(orbShape)
                            .background(colors.accent)
                            .clickable(
                                interactionSource = orbInteraction,
                                indication = LocalIndication.current,
                                onClick = onAiSearchClick
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Smart Search",
                            tint = colors.ink,
                            modifier = Modifier
                                .size(22.dp)
                                .expressiveIconMotion("search_ai_${style.name}")
                        )
                    }
                }
            }
        }

        SearchBarStyle.SQUIRCLE_SCOPE -> {
            val borderColor = lerp(colors.line, colors.accent, 0.25f)
                .copy(alpha = (colors.lineAlpha * 1.4f).coerceIn(0.14f, 0.30f))
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(outerShape)
                    .background(surfaceColor)
                    .border(1.dp, borderColor, outerShape)
                    .padding(start = 14.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = colors.muted,
                    modifier = Modifier
                        .size(20.dp)
                        .expressiveIconMotion("search_glass_${style.name}")
                )
                Spacer(modifier = Modifier.width(8.dp))
                SearchFieldAndClear(fontSize = 14.sp)
                VoiceActionButton(tint = colors.muted, buttonSize = 28.dp, iconSize = 17.dp)
                Spacer(modifier = Modifier.width(4.dp))

                if (onToggleScope != null) {
                    val scopeShape = cornerShape(10f)
                    val scopeBg = if (searchAllStorage) {
                        colors.accent
                    } else {
                        lerp(colors.card, colors.accent, if (isLight) 0.18f else 0.24f)
                    }
                    val scopeFg = if (searchAllStorage) {
                        colors.ink
                    } else if (isLight) {
                        ExpressiveTokens.OnPastel
                    } else {
                        colors.accent
                    }
                    val scopeInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .pressScale(pressedScale = 0.93f, interactionSource = scopeInteraction)
                            .clip(scopeShape)
                            .background(scopeBg)
                            .clickable(
                                interactionSource = scopeInteraction,
                                indication = LocalIndication.current
                            ) { onToggleScope(!searchAllStorage) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (searchAllStorage) "All" else "Folder",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = LocalAppFont.current,
                            color = scopeFg,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                if (onAiSearchClick != null) {
                    val aiShape = cornerShape(12f)
                    val aiSize = (height - 14.dp).coerceAtLeast(34.dp)
                    val aiInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(aiSize)
                            .pressScale(pressedScale = 0.92f, interactionSource = aiInteraction)
                            .clip(aiShape)
                            .background(colors.accent)
                            .clickable(
                                interactionSource = aiInteraction,
                                indication = LocalIndication.current,
                                onClick = onAiSearchClick
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Search",
                            tint = colors.ink,
                            modifier = Modifier
                                .size(19.dp)
                                .expressiveIconMotion("search_ai_${style.name}")
                        )
                    }
                }
            }
        }

        SearchBarStyle.FROSTED_GLOW -> {
            val glassBg = lerp(surfaceColor, colors.card, 0.30f).copy(alpha = if (isLight) 0.80f else 0.78f)
            val glassBorder = lerp(colors.line, colors.accent, 0.42f).copy(alpha = if (isLight) 0.22f else 0.26f)
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(outerShape)
                    .background(glassBg)
                    .border(1.dp, glassBorder, outerShape)
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier
                        .size(20.dp)
                        .expressiveIconMotion("search_glass_${style.name}")
                )
                Spacer(modifier = Modifier.width(10.dp))
                SearchFieldAndClear()
                VoiceActionButton(tint = colors.accent.copy(alpha = 0.85f))
                Spacer(modifier = Modifier.width(4.dp))
                if (onAiSearchClick != null) {
                    val ringSize = (height - 12.dp).coerceAtLeast(36.dp)
                    val ringShape = cornerShape(15f)
                    val innerShape = cornerShape(13.5f)
                    val ringBrush = Brush.linearGradient(
                        colors = listOf(colors.accent, lerp(colors.accent, colors.ink, 0.45f))
                    )
                    val innerBg = if (isLight) colors.bg else lerp(colors.bg, colors.card, 0.55f)
                    val aiInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(ringSize)
                            .pressScale(pressedScale = 0.92f, interactionSource = aiInteraction)
                            .clip(ringShape)
                            .background(ringBrush)
                            .clickable(
                                interactionSource = aiInteraction,
                                indication = LocalIndication.current,
                                onClick = onAiSearchClick
                            )
                            .padding(1.5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(innerShape)
                                .background(innerBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Frosted AI Assistant",
                                tint = colors.accent,
                                modifier = Modifier
                                    .size(19.dp)
                                    .expressiveIconMotion("search_ai_${style.name}")
                            )
                        }
                    }
                }
            }
        }

        SearchBarStyle.DUAL_ACTION_ASK_AI -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(outerShape)
                    .background(surfaceColor)
                    .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), outerShape)
                    .padding(start = 14.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = colors.muted,
                    modifier = Modifier
                        .size(20.dp)
                        .expressiveIconMotion("search_glass_${style.name}")
                )
                Spacer(modifier = Modifier.width(8.dp))
                SearchFieldAndClear(fontSize = 14.sp)

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(20.dp)
                        .background(colors.line.copy(alpha = 0.22f))
                )
                Spacer(modifier = Modifier.width(2.dp))
                VoiceActionButton(tint = colors.muted, buttonSize = 34.dp, iconSize = 18.dp)

                if (onAiSearchClick != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    val askShape = cornerShape(20f)
                    val askInteraction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .height((height - 14.dp).coerceAtLeast(34.dp))
                            .pressScale(pressedScale = 0.93f, interactionSource = askInteraction)
                            .clip(askShape)
                            .background(colors.accent)
                            .clickable(
                                interactionSource = askInteraction,
                                indication = LocalIndication.current,
                                onClick = onAiSearchClick
                            )
                            .padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = colors.ink,
                            modifier = Modifier
                                .size(15.dp)
                                .expressiveIconMotion("search_ai_${style.name}")
                        )
                        Text(
                            text = "Ask AI",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = LocalAppFont.current,
                            color = colors.ink,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Miniature preview card for [SearchBarStyle], rendered inside Appearance settings.
 * Mirrors the active theme and live corner radius settings.
 */
@Composable
fun SearchBarStylePreview(
    style: SearchBarStyle,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val isLight = colors.bg.luminance() > 0.5f
    val cardShape = cornerShape(18f)
    val barShape = when (style) {
        SearchBarStyle.SQUIRCLE_SCOPE -> cornerShape(10f)
        else -> cornerShape(16f)
    }
    val barHeight = 30.dp
    val previewReduced = ExpressiveMotion.isReducedMotion()
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) colors.accent else colors.line.copy(alpha = colors.lineAlpha),
        animationSpec = if (previewReduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "search_preview_border_color"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 1.dp,
        animationSpec = if (previewReduced) snap() else ExpressiveMotion.DpSpringSpec,
        label = "search_preview_border_width"
    )

    Box(
        modifier = modifier
            .size(width = 166.dp, height = 66.dp)
            .clip(cardShape)
            .background(colors.bg)
            .border(borderWidth, borderColor, cardShape)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        when (style) {
            SearchBarStyle.CLASSIC -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .clip(barShape)
                        .background(colors.container)
                        .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), barShape)
                        .padding(start = 8.dp, end = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Search, null, tint = colors.muted, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(colors.muted.copy(alpha = 0.38f)))
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.Outlined.Mic, null, tint = colors.muted, modifier = Modifier.size(11.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(roundShape())
                            .background(colors.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AutoAwesome, null, tint = colors.ink, modifier = Modifier.size(12.dp))
                    }
                }
            }

            SearchBarStyle.SPLIT_AI_ORB -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(barHeight)
                            .clip(barShape)
                            .background(colors.container)
                            .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), barShape)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Search, null, tint = colors.muted, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(colors.muted.copy(alpha = 0.38f)))
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Outlined.Mic, null, tint = colors.muted, modifier = Modifier.size(11.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(barHeight)
                            .clip(roundShape())
                            .background(colors.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AutoAwesome, null, tint = colors.ink, modifier = Modifier.size(13.dp))
                    }
                }
            }

            SearchBarStyle.SQUIRCLE_SCOPE -> {
                val scopeShape = cornerShape(6f)
                val aiShape = cornerShape(7f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .clip(barShape)
                        .background(colors.container)
                        .border(1.dp, lerp(colors.line, colors.accent, 0.25f).copy(alpha = 0.24f), barShape)
                        .padding(start = 7.dp, end = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Search, null, tint = colors.muted, modifier = Modifier.size(11.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(colors.muted.copy(alpha = 0.35f)))
                    Spacer(modifier = Modifier.width(3.dp))
                    Icon(Icons.Outlined.Mic, null, tint = colors.muted, modifier = Modifier.size(10.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Box(
                        modifier = Modifier
                            .clip(scopeShape)
                            .background(lerp(colors.card, colors.accent, 0.22f))
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text("Folder", fontSize = 7.sp, fontWeight = FontWeight.SemiBold, color = if (isLight) ExpressiveTokens.OnPastel else colors.accent)
                    }
                    Spacer(modifier = Modifier.width(3.dp))
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(aiShape)
                            .background(colors.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AutoAwesome, null, tint = colors.ink, modifier = Modifier.size(11.dp))
                    }
                }
            }

            SearchBarStyle.FROSTED_GLOW -> {
                val glassBg = lerp(colors.container, colors.card, 0.30f).copy(alpha = 0.78f)
                val glassBorder = lerp(colors.line, colors.accent, 0.42f).copy(alpha = 0.28f)
                val ringShape = cornerShape(8f)
                val innerShape = cornerShape(7f)
                val ringBrush = Brush.linearGradient(listOf(colors.accent, lerp(colors.accent, colors.ink, 0.45f)))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .clip(barShape)
                        .background(glassBg)
                        .border(1.dp, glassBorder, barShape)
                        .padding(start = 8.dp, end = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Search, null, tint = colors.accent, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(colors.muted.copy(alpha = 0.38f)))
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.Outlined.Mic, null, tint = colors.accent.copy(alpha = 0.85f), modifier = Modifier.size(11.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(ringShape)
                            .background(ringBrush)
                            .padding(1.5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(innerShape)
                                .background(if (isLight) colors.bg else lerp(colors.bg, colors.card, 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AutoAwesome, null, tint = colors.accent, modifier = Modifier.size(11.dp))
                        }
                    }
                }
            }

            SearchBarStyle.DUAL_ACTION_ASK_AI -> {
                val askShape = cornerShape(12f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .clip(barShape)
                        .background(colors.container)
                        .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), barShape)
                        .padding(start = 7.dp, end = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Search, null, tint = colors.muted, modifier = Modifier.size(11.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(colors.muted.copy(alpha = 0.35f)))
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(Modifier.width(1.dp).height(12.dp).background(colors.line.copy(alpha = 0.22f)))
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.Outlined.Mic, null, tint = colors.muted, modifier = Modifier.size(11.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Row(
                        modifier = Modifier
                            .height(22.dp)
                            .clip(askShape)
                            .background(colors.accent)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, null, tint = colors.ink, modifier = Modifier.size(9.dp))
                        Text("Ask AI", fontSize = 7.5.sp, fontWeight = FontWeight.Bold, color = colors.ink)
                    }
                }
            }
        }

        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Check, "Selected", tint = colors.ink, modifier = Modifier.size(9.dp))
            }
        }
    }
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
        else -> 34.sp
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
            val headerScale = (LocalCornerRoundness.current * 2).coerceIn(0f, 2f)
            CookieIconButton(
                onClick = onLeftClick,
                icon = leftIcon,
                bgColor = colors.container,
                description = leftDescription,
                iconTint = colors.text,
                size = if (rightAction != null) 44.dp else 52.dp,
                lobes = 8,
                shape = cornerShape(18f),
                iconModifier = Modifier.expressiveIconMotion("header_left_$title")
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = title,
                    fontSize = titleFontSize,
                    fontWeight = if (rightAction != null) FontWeight.SemiBold else FontWeight.Bold,
                    fontFamily = LocalAppFont.current,
                    color = colors.text,
                    letterSpacing = if (rightAction != null) (-0.4).sp else (-1).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.expressiveTitleMotion("header_title_$title")
                )
                if (subtitle.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    if (onSubtitleClick != null) {
                        val subtitleChipShape = RoundedCornerShape((12f * (LocalCornerRoundness.current * 2)).coerceIn(0f, 24f).dp)
                        val subtitleInteraction = remember { MutableInteractionSource() }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .pressScale(pressedScale = 0.96f, interactionSource = subtitleInteraction)
                                .clip(subtitleChipShape)
                                .clickable(
                                    interactionSource = subtitleInteraction,
                                    indication = LocalIndication.current,
                                    onClick = onSubtitleClick
                                )
                                .padding(end = 6.dp, top = 2.dp, bottom = 2.dp)
                        ) {
                            Text(
                                text = subtitle,
                                fontSize = if (rightAction != null) 12.sp else 14.sp,
                                fontWeight = FontWeight.Normal,
                                fontFamily = LocalAppFont.current,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Start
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
                            textAlign = TextAlign.Start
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
                    bgColor = colors.container,
                    description = rightDescription,
                    iconTint = colors.accent,
                    size = 52.dp,
                    lobes = 8,
                    shape = roundShape(),
                    iconModifier = Modifier.expressiveIconMotion(
                        seedKey = "header_right_${rightDescription}_$title",
                        pool = listOf(
                            AmbientMotionStyle.GENTLE_WIGGLE,
                            AmbientMotionStyle.SQUARE_BOUNCE,
                            AmbientMotionStyle.PULSE_BREATHE,
                            AmbientMotionStyle.CIRCLE_SPIN
                        )
                    )
                )
            } else {
                Spacer(modifier = Modifier.size(52.dp))
            }
        }

        if (showSearch) {
            Spacer(modifier = Modifier.height(8.dp))
            ExpressiveSearchBar(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = searchPlaceholder,
                onAiSearchClick = onAiSearchClick,
                height = 60.dp
            )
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
    val reduced = ExpressiveMotion.isReducedMotion()
    val bgColor by animateColorAsState(
        targetValue = if (showHidden) colors.accent else colors.card,
        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "hidden_files_bg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (showHidden) colors.ink else colors.text,
        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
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
        iconModifier = Modifier.expressiveIconMotion("toolbar_hidden_eye"),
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
    val reduced = ExpressiveMotion.isReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 0.dp,
        animationSpec = if (reduced) snap() else ExpressiveMotion.DpSpringSpec,
        label = "switch_knob"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.accent else colors.insetCard,
        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "switch_track"
    )
    val knobColor by animateColorAsState(
        targetValue = if (checked) colors.ink else colors.muted,
        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "switch_knob_color"
    )

    val trackShape = RoundedCornerShape(17.dp)
    Box(
        modifier = modifier
            .width(58.dp)
            .height(34.dp)
            .pressScale(pressedScale = 0.94f, interactionSource = interactionSource)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(trackShape)
            .background(trackColor)
            .border(
                width = if (checked) 0.dp else 1.dp,
                color = if (checked) Color.Transparent else colors.line.copy(alpha = (colors.lineAlpha * 1.4f).coerceIn(0f, 0.45f)),
                shape = trackShape
            )
            .clickable(
                interactionSource = interactionSource,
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
        targetValue = if (selected) colors.accent else colors.container,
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
            .height(40.dp)
            .pressScale(pressedScale = 0.95f, interactionSource = interactionSource)
            .clip(chipShape)
            .background(bgColor)
            .border(
                width = if (selected) 0.dp else 1.dp,
                color = if (selected) Color.Transparent else colors.line.copy(alpha = colors.lineAlpha),
                shape = chipShape
            )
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

/**
 * Custom notched folder silhouette with a top-left folder tab ear and smooth diagonal slope.
 */
private class FolderTabOutlineShape(
    private val topStartDp: Float = 16f,
    private val topEndDp: Float = 22f,
    private val bottomEndDp: Float = 22f,
    private val bottomStartDp: Float = 22f,
    private val tabHeightDp: Float = 11f,
    private val tabWidthFraction: Float = 0.46f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        if (size.width <= 0f || size.height <= 0f) {
            return Outline.Rectangle(androidx.compose.ui.geometry.Rect.Zero)
        }
        val d = density.density
        val w = size.width
        val h = size.height
        val th = (tabHeightDp * d).coerceIn(0f, h * 0.22f)
        val rTS = (topStartDp * d).coerceIn(0f, minOf(w * 0.24f, h * 0.35f))
        val rTE = (topEndDp * d).coerceIn(0f, minOf(w * 0.28f, (h - th) * 0.45f))
        val rBE = (bottomEndDp * d).coerceIn(0f, minOf(w * 0.45f, (h - th) * 0.45f))
        val rBS = (bottomStartDp * d).coerceIn(0f, minOf(w * 0.45f, (h - th) * 0.45f))

        val tabEnd = (w * tabWidthFraction).coerceAtLeast(rTS + 8f * d).coerceAtMost(w - rTE - 14f * d)
        val slopeEnd = (tabEnd + th * 1.15f).coerceAtMost(w - rTE - 2f * d)
        val earR = (4f * d).coerceAtMost(((tabEnd - rTS) * 0.4f).coerceAtLeast(0f))

        val path = Path().apply {
            moveTo(0f, rTS)
            quadraticTo(0f, 0f, rTS, 0f)
            lineTo((tabEnd - earR).coerceAtLeast(rTS), 0f)
            quadraticTo(tabEnd, 0f, tabEnd + earR * 0.55f, th * 0.36f)
            lineTo((slopeEnd - earR * 0.55f).coerceAtLeast(tabEnd), th * 0.72f)
            quadraticTo(slopeEnd, th, (slopeEnd + earR).coerceAtMost(w - rTE), th)
            lineTo(w - rTE, th)
            quadraticTo(w, th, w, th + rTE)
            lineTo(w, h - rBE)
            quadraticTo(w, h, w - rBE, h)
            lineTo(rBS, h)
            quadraticTo(0f, h, 0f, h - rBS)
            close()
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is FolderTabOutlineShape) return false
        return topStartDp == other.topStartDp &&
            topEndDp == other.topEndDp &&
            bottomEndDp == other.bottomEndDp &&
            bottomStartDp == other.bottomStartDp &&
            tabHeightDp == other.tabHeightDp &&
            tabWidthFraction == other.tabWidthFraction
    }

    override fun hashCode(): Int {
        var result = topStartDp.hashCode()
        result = 31 * result + topEndDp.hashCode()
        result = 31 * result + bottomEndDp.hashCode()
        result = 31 * result + bottomStartDp.hashCode()
        result = 31 * result + tabHeightDp.hashCode()
        result = 31 * result + tabWidthFraction.hashCode()
        return result
    }
}

@Immutable
private data class FolderCardVisuals(
    val cardBrush: Brush,
    val headerBrush: Brush? = null,
    val splitDividerColor: Color = Color.Transparent,
    val borderColor: Color,
    val badgeBg: Color,
    val badgeBorder: Color,
    val iconTint: Color,
    val titleColor: Color,
    val metaColor: Color,
    val sizeColor: Color,
    val useSizePill: Boolean = false,
    val sizePillBg: Color = Color.Transparent,
    val sizePillBorder: Color = Color.Transparent,
    val gaugeBrush: Brush? = null,
    val gaugeEdgeColor: Color = Color.Transparent,
    val isStackedPaper: Boolean = false,
    val backSheetColor: Color = Color.Transparent,
    val midSheetColor: Color = Color.Transparent
)

private fun folderCapacityFraction(sizeBytes: Long): Float {
    if (sizeBytes <= 0L) return 0f
    return ((kotlin.math.log10(sizeBytes.toDouble()) - 3.5) / 7.2).toFloat().coerceIn(0.08f, 0.90f)
}

private fun isFolderNonEmpty(file: FileItem, stats: FolderMetaStats): Boolean =
    (stats.filesCount ?: 0) + (stats.foldersCount ?: 0) > 0 ||
        stats.sizeBytes > 0L ||
        (file.folderItemCount ?: 0) > 0

@Composable
private fun rememberFolderCardVisuals(
    style: FolderContainerStyle,
    folderAccent: Color,
    isSelected: Boolean,
    hasStorageContent: Boolean = true
): FolderCardVisuals {
    val colors = ExpressiveTheme.colors
    val isLight = colors.bg.luminance() > 0.5f

    return when (style) {
        FolderContainerStyle.TONAL_SURFACE -> {
            val border = if (isSelected) colors.accent else colors.line.copy(alpha = colors.lineAlpha)
            FolderCardVisuals(
                cardBrush = SolidColor(colors.card),
                borderColor = border,
                badgeBg = if (isLight) folderAccent else folderAccent.copy(alpha = 0.20f),
                badgeBorder = Color.Transparent,
                iconTint = if (isLight) ExpressiveTokens.OnPastel else folderAccent,
                titleColor = colors.text,
                metaColor = colors.muted,
                sizeColor = colors.muted.copy(alpha = 0.85f)
            )
        }
        FolderContainerStyle.FOLDER_TAB -> {
            val topBg = lerp(colors.card, colors.accent, if (isLight) 0.14f else 0.12f)
            val bottomBg = lerp(colors.card, colors.bg, if (isLight) 0.04f else 0.12f)
            val border = if (isSelected) {
                colors.accent
            } else {
                lerp(colors.line, colors.accent, 0.35f).copy(alpha = if (isLight) 0.22f else 0.24f)
            }
            FolderCardVisuals(
                cardBrush = Brush.verticalGradient(listOf(topBg, bottomBg)),
                borderColor = border,
                badgeBg = if (isLight) colors.accent else lerp(colors.card, colors.accent, 0.28f),
                badgeBorder = Color.Transparent,
                iconTint = if (isLight) colors.ink else colors.accent,
                titleColor = colors.text,
                metaColor = colors.muted,
                sizeColor = lerp(colors.muted, colors.accent, 0.55f)
            )
        }
        FolderContainerStyle.FROSTED_GLASS -> {
            val topGlass = lerp(colors.container, colors.card, 0.45f).copy(alpha = if (isLight) 0.72f else 0.58f)
            val bottomGlass = lerp(colors.bg, colors.card, 0.38f).copy(alpha = if (isLight) 0.66f else 0.50f)
            val border = if (isSelected) {
                colors.accent
            } else {
                lerp(colors.line, colors.accent, 0.35f).copy(alpha = if (isLight) 0.24f else 0.22f)
            }
            FolderCardVisuals(
                cardBrush = Brush.verticalGradient(listOf(topGlass, bottomGlass)),
                borderColor = border,
                badgeBg = if (isLight) colors.accent.copy(alpha = 0.22f) else folderAccent.copy(alpha = 0.16f),
                badgeBorder = colors.line.copy(alpha = if (isLight) 0.14f else 0.12f),
                iconTint = if (isLight) ExpressiveTokens.OnPastel else folderAccent,
                titleColor = colors.text,
                metaColor = colors.muted,
                sizeColor = colors.text.copy(alpha = 0.90f),
                useSizePill = true,
                sizePillBg = if (isLight) colors.insetCard.copy(alpha = 0.78f) else colors.bg.copy(alpha = 0.65f)
            )
        }
        FolderContainerStyle.DARK_TINTED -> {
            if (isLight) {
                FolderCardVisuals(
                    cardBrush = SolidColor(folderAccent),
                    borderColor = if (isSelected) colors.accent else ExpressiveTokens.OnPastel.copy(alpha = 0.10f),
                    badgeBg = ExpressiveTokens.OnPastel,
                    badgeBorder = Color.Transparent,
                    iconTint = folderAccent,
                    titleColor = ExpressiveTokens.OnPastel,
                    metaColor = ExpressiveTokens.OnPastel.copy(alpha = 0.78f),
                    sizeColor = ExpressiveTokens.OnPastel.copy(alpha = 0.78f)
                )
            } else {
                val tintedBg = lerp(colors.bg, folderAccent, if (colors.isPureBlack) 0.15f else 0.17f)
                val border = if (isSelected) colors.accent else folderAccent.copy(alpha = 0.26f)
                FolderCardVisuals(
                    cardBrush = SolidColor(tintedBg),
                    borderColor = border,
                    badgeBg = folderAccent.copy(alpha = 0.19f),
                    badgeBorder = Color.Transparent,
                    iconTint = folderAccent,
                    titleColor = colors.text,
                    metaColor = lerp(colors.muted, folderAccent, 0.45f),
                    sizeColor = lerp(colors.muted, folderAccent, 0.45f)
                )
            }
        }
        FolderContainerStyle.SPLIT_HEADER -> {
            val headerBg = if (isLight) {
                lerp(colors.container, colors.accent, 0.10f)
            } else {
                lerp(colors.card, colors.accent, 0.11f)
            }
            val bodyBg = if (isLight) {
                lerp(colors.bg, colors.container, 0.42f)
            } else {
                lerp(colors.bg, colors.card, 0.45f)
            }
            val border = if (isSelected) {
                colors.accent
            } else {
                lerp(colors.line, colors.accent, 0.30f).copy(alpha = if (isLight) 0.20f else 0.22f)
            }
            FolderCardVisuals(
                cardBrush = SolidColor(bodyBg),
                headerBrush = SolidColor(headerBg),
                splitDividerColor = lerp(colors.line, colors.accent, 0.25f).copy(alpha = 0.20f),
                borderColor = border,
                badgeBg = if (isLight) colors.accent else lerp(colors.card, colors.accent, 0.28f),
                badgeBorder = Color.Transparent,
                iconTint = if (isLight) colors.ink else colors.accent,
                titleColor = colors.text,
                metaColor = colors.muted,
                sizeColor = lerp(colors.muted, colors.accent, 0.55f)
            )
        }
        FolderContainerStyle.STORAGE_GAUGE -> {
            val border = if (isSelected) {
                colors.accent
            } else {
                lerp(colors.line, colors.accent, 0.35f).copy(alpha = if (isLight) 0.20f else 0.20f)
            }
            val gaugeBrush = Brush.horizontalGradient(
                colors = if (isLight) {
                    listOf(colors.accent.copy(alpha = 0.36f), colors.accent.copy(alpha = 0.16f))
                } else {
                    listOf(colors.accent.copy(alpha = 0.24f), colors.accent.copy(alpha = 0.10f))
                }
            )
            FolderCardVisuals(
                cardBrush = SolidColor(colors.card),
                borderColor = border,
                badgeBg = if (isLight) colors.accent else lerp(colors.card, colors.accent, 0.28f),
                badgeBorder = Color.Transparent,
                iconTint = if (isLight) colors.ink else colors.accent,
                titleColor = colors.text,
                metaColor = colors.muted,
                sizeColor = if (hasStorageContent) colors.ink else colors.muted,
                useSizePill = true,
                sizePillBg = if (hasStorageContent) colors.accent else colors.line.copy(alpha = 0.12f),
                gaugeBrush = gaugeBrush,
                gaugeEdgeColor = colors.accent.copy(alpha = 0.28f)
            )
        }
        FolderContainerStyle.STACKED_PAPER -> {
            val border = if (isSelected) {
                colors.accent
            } else {
                lerp(colors.line, colors.accent, 0.35f).copy(alpha = if (isLight) 0.22f else 0.22f)
            }
            val activeBadgeBg = if (isLight) colors.accent else lerp(colors.card, colors.accent, 0.28f)
            val emptyBadgeBg = colors.insetCard
            FolderCardVisuals(
                cardBrush = SolidColor(colors.card),
                borderColor = border,
                badgeBg = if (hasStorageContent) activeBadgeBg else emptyBadgeBg,
                badgeBorder = Color.Transparent,
                iconTint = if (hasStorageContent) {
                    if (isLight) colors.ink else colors.accent
                } else {
                    colors.muted
                },
                titleColor = colors.text,
                metaColor = colors.muted,
                sizeColor = lerp(colors.muted, colors.accent, 0.50f),
                isStackedPaper = true,
                backSheetColor = lerp(colors.card, colors.accent, if (isLight) 0.26f else 0.22f),
                midSheetColor = lerp(colors.card, colors.accent, if (isLight) 0.44f else 0.36f)
            )
        }
        FolderContainerStyle.SQUIRCLE_MATRIX -> {
            val baseBg = lerp(colors.bg, colors.card, if (isLight) 0.55f else 0.65f)
            val accentBorder = lerp(colors.line, colors.accent, 0.45f).copy(alpha = if (isLight) 0.22f else 0.24f)
            FolderCardVisuals(
                cardBrush = SolidColor(baseBg),
                borderColor = if (isSelected) colors.accent else accentBorder,
                badgeBg = if (isLight) colors.accent else lerp(colors.card, colors.accent, 0.30f),
                badgeBorder = Color.Transparent,
                iconTint = if (isLight) colors.ink else colors.accent,
                titleColor = colors.text,
                metaColor = colors.muted,
                sizeColor = if (isLight) ExpressiveTokens.OnPastel else colors.accent,
                useSizePill = true,
                sizePillBg = lerp(colors.card, colors.accent, if (isLight) 0.14f else 0.12f),
                sizePillBorder = accentBorder
            )
        }
    }
}

@Composable
private fun StackedPaperFolderShell(
    isStacked: Boolean,
    showSheets: Boolean,
    backColor: Color,
    midColor: Color,
    topPadding: Dp = 8.dp,
    sheetCornerDp: Dp = 12.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (!isStacked) {
        Box(modifier = modifier) { content() }
        return
    }
    Box(modifier = modifier.fillMaxWidth()) {
        if (showSheets) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(topStart = sheetCornerDp, topEnd = sheetCornerDp))
                    .background(backColor)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = 4.dp, start = 6.dp, end = 6.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(topStart = sheetCornerDp + 2.dp, topEnd = sheetCornerDp + 2.dp))
                    .background(midColor)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = topPadding)
        ) {
            content()
        }
    }
}

@Composable
private fun BoxScope.StorageGaugeBackdrop(
    fillFraction: Float,
    brush: Brush,
    edgeColor: Color
) {
    if (fillFraction <= 0f) return
    Box(modifier = Modifier.matchParentSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(fillFraction.coerceIn(0.05f, 0.95f))
                .background(brush)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(edgeColor)
            )
        }
    }
}

@Composable
private fun folderCardShape(
    style: FolderContainerStyle,
    topStartDp: Float,
    topEndDp: Float,
    bottomEndDp: Float,
    bottomStartDp: Float,
    tabHeightDp: Float = 11f,
    tabWidthFraction: Float = 0.48f
): Shape {
    val sTS = cornerScale(0)
    val sTE = cornerScale(1)
    val sBE = cornerScale(2)
    val sBS = cornerScale(3)
    return if (style == FolderContainerStyle.FOLDER_TAB) {
        FolderTabOutlineShape(
            topStartDp = (topStartDp * 0.65f) * sTS,
            topEndDp = topEndDp * sTE,
            bottomEndDp = bottomEndDp * sBE,
            bottomStartDp = bottomStartDp * sBS,
            tabHeightDp = tabHeightDp,
            tabWidthFraction = tabWidthFraction
        )
    } else {
        RoundedCornerShape(
            topStart = (topStartDp * sTS).dp,
            topEnd = (topEndDp * sTE).dp,
            bottomEnd = (bottomEndDp * sBE).dp,
            bottomStart = (bottomStartDp * sBS).dp
        )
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
    val visuals = rememberFolderCardVisuals(
        style = style,
        folderAccent = accentColor,
        isSelected = isSelected,
        hasStorageContent = true
    )
    val cardCorner = if (style == FolderContainerStyle.SQUIRCLE_MATRIX) 24f else 18f
    val cardShape = folderCardShape(
        style = style,
        topStartDp = if (style == FolderContainerStyle.FOLDER_TAB) 14f else cardCorner,
        topEndDp = cardCorner,
        bottomEndDp = cardCorner,
        bottomStartDp = cardCorner,
        tabHeightDp = 9f,
        tabWidthFraction = 0.50f
    )
    val iconBadgeShape = folderIconShape(style.label)
    val iconBoxSize = if (style == FolderContainerStyle.SQUIRCLE_MATRIX) 30.dp else 25.dp

    val previewReduced = ExpressiveMotion.isReducedMotion()
    val previewBorderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 1.dp,
        animationSpec = if (previewReduced) snap() else ExpressiveMotion.DpSpringSpec,
        label = "folder_preview_border_width"
    )
    val previewBorderColor by animateColorAsState(
        targetValue = visuals.borderColor,
        animationSpec = if (previewReduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "folder_preview_border_color"
    )

    StackedPaperFolderShell(
        isStacked = visuals.isStackedPaper,
        showSheets = true,
        backColor = visuals.backSheetColor,
        midColor = visuals.midSheetColor,
        topPadding = 7.dp,
        sheetCornerDp = 10.dp,
        modifier = modifier.size(width = 84.dp, height = 92.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(cardShape)
                .background(visuals.cardBrush)
                .border(previewBorderWidth, previewBorderColor, cardShape)
        ) {
            if (visuals.gaugeBrush != null) {
                StorageGaugeBackdrop(
                    fillFraction = 0.65f,
                    brush = visuals.gaugeBrush,
                    edgeColor = visuals.gaugeEdgeColor
                )
            }

            if (visuals.headerBrush != null) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(visuals.headerBrush)
                            .padding(horizontal = 9.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(iconBoxSize)
                                .clip(iconBadgeShape)
                                .background(visuals.badgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = visuals.iconTint,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = colors.ink,
                                    modifier = Modifier.size(9.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = visuals.splitDividerColor)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Bottom)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.78f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(visuals.titleColor.copy(alpha = 0.80f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.52f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(visuals.metaColor.copy(alpha = 0.58f))
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 9.dp,
                            end = 9.dp,
                            top = if (style == FolderContainerStyle.FOLDER_TAB) 15.dp else 9.dp,
                            bottom = 8.dp
                        ),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(iconBoxSize)
                                .clip(iconBadgeShape)
                                .background(visuals.badgeBg)
                                .then(
                                    if (visuals.badgeBorder != Color.Transparent) {
                                        Modifier.border(0.75.dp, visuals.badgeBorder, iconBadgeShape)
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = visuals.iconTint,
                                modifier = Modifier.size(if (style == FolderContainerStyle.SQUIRCLE_MATRIX) 16.dp else 14.dp)
                            )
                        }

                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = colors.ink,
                                    modifier = Modifier.size(9.dp)
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.5.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.78f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(visuals.titleColor.copy(alpha = 0.80f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.52f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(visuals.metaColor.copy(alpha = 0.58f))
                        )
                        if (visuals.useSizePill) {
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(visuals.sizePillBg)
                                    .then(
                                        if (visuals.sizePillBorder != Color.Transparent) {
                                            Modifier.border(0.75.dp, visuals.sizePillBorder, CircleShape)
                                        } else Modifier
                                    )
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.75f)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(visuals.sizeColor.copy(alpha = 0.78f))
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.36f)
                                    .height(3.5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(visuals.sizeColor.copy(alpha = 0.55f))
                            )
                        }
                    }
                }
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
    modifier: Modifier = Modifier,
    onFullBleedThumbnailChanged: (Boolean) -> Unit = {}
) {
    val colors = ExpressiveTheme.colors
    val ext = remember(file.name) {
        file.name.substringAfterLast('.', "").lowercase(Locale.getDefault())
    }
    val isApk = ext in setOf("apk", "xapk", "apks")
    val canShowThumbnail = remember(file.type, file.name, file.path, file.thumbnailLink) {
        hasThumbnail(file)
    }
    var thumbnailLoadFailed by remember(file.path, file.thumbnailLink) { mutableStateOf(false) }
    val hasActiveThumbnail = canShowThumbnail && !thumbnailLoadFailed

    LaunchedEffect(hasActiveThumbnail, isApk) {
        onFullBleedThumbnailChanged(hasActiveThumbnail && !isApk)
    }

    val filePastel = remember(file.name) {
        ExpressiveTokens.categoryPastel(fileCategoryForName(file.name))
    }
    val mediaContainerBg = if (!hasActiveThumbnail) filePastel else colors.insetCard

    Box(
        modifier = modifier.background(mediaContainerBg)
    ) {
        if (hasActiveThumbnail) {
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

        if (!hasActiveThumbnail) {
            val pastel = remember(file.name) {
                ExpressiveTokens.categoryPastel(fileCategoryForName(file.name))
            }
            CookieIcon(
                icon = fileIconForFile(file.type, ext),
                bgColor = ExpressiveTokens.OnPastel,
                iconTint = pastel,
                size = fileFallbackIconSize,
                lobes = cookieLobesForName(file.name),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 14.dp)
            )
        }

        val reduced = ExpressiveMotion.isReducedMotion()
        AnimatedVisibility(
            visible = isSelected,
            enter = ExpressiveMotion.popEnter(reduced),
            exit = ExpressiveMotion.popExit(reduced),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(selectedBadgePadding)
        ) {
            Box(
                modifier = Modifier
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
private fun ExpressiveFolderStyledGridCard(
    file: FileItem,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
    columns: Int,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val style = LocalFolderContainerStyle.current
    val activeQuery = LocalSearchQuery.current
    val folderAccent = com.ripple.filemanager.ui.getFolderAccent(file.name)
    val stats = rememberFolderStats(file)
    val nonEmpty = isFolderNonEmpty(file, stats)
    val hasGaugeContent = stats.sizeBytes > 0L
    val hasStyleContent = if (style == FolderContainerStyle.STORAGE_GAUGE) hasGaugeContent else nonEmpty
    val visuals = rememberFolderCardVisuals(
        style = style,
        folderAccent = folderAccent,
        isSelected = isSelected,
        hasStorageContent = hasStyleContent
    )
    val sizeScale = LocalGridCardScale.current.coerceIn(0.70f, 1.35f)
    val bigBase = when {
        style == FolderContainerStyle.SQUIRCLE_MATRIX -> when { columns >= 4 -> 16f; columns == 3 -> 22f; else -> 28f }
        columns >= 4 -> 14f
        columns == 3 -> 20f
        else -> 24f
    }
    val tabExtraTop = if (style == FolderContainerStyle.FOLDER_TAB) {
        when { columns >= 4 -> 7.dp; columns == 3 -> 9.dp; else -> 11.dp }
    } else 0.dp
    val cardShape = folderCardShape(
        style = style,
        topStartDp = bigBase,
        topEndDp = bigBase,
        bottomEndDp = bigBase,
        bottomStartDp = bigBase,
        tabHeightDp = when { columns >= 4 -> 7f; columns == 3 -> 9f; else -> 11f }
    )
    val chipShape = folderIconShape(file.name)

    val isSquircle = style == FolderContainerStyle.SQUIRCLE_MATRIX
    val badgeSize = (when {
        isSquircle -> when { columns >= 4 -> 32f; columns == 3 -> 40f; else -> 48f }
        columns >= 4 -> 28f
        columns == 3 -> 34f
        else -> 40f
    } * sizeScale).dp
    val iconSize = (when {
        isSquircle -> when { columns >= 4 -> 16f; columns == 3 -> 19f; else -> 23f }
        columns >= 4 -> 15f
        columns == 3 -> 17f
        else -> 20f
    } * sizeScale).dp
    val padH = when { columns >= 4 -> 8.dp; columns == 3 -> 11.dp; else -> 14.dp }
    val padV = when { columns >= 4 -> 8.dp; columns == 3 -> 10.dp; else -> 13.dp }
    val gapTopToText = (when {
        isSquircle -> when { columns >= 4 -> 6f; columns == 3 -> 9f; else -> 12f }
        columns >= 4 -> 8f
        columns == 3 -> 11f
        else -> 14f
    } * sizeScale).dp
    val titleFontSize = when { columns >= 4 -> 11.sp; columns == 3 -> 12.sp; else -> 13.5.sp }
    val metaFontSize = when { columns >= 4 -> 9.5.sp; columns == 3 -> 10.sp; else -> 11.sp }

    val reduced = ExpressiveMotion.isReducedMotion()
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 1.dp,
        animationSpec = if (reduced) snap() else ExpressiveMotion.FastDpTween,
        label = "folder_grid_border_w"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val cardAlpha = (if (file.isHidden) 0.55f else 1f) * if (visuals.isStackedPaper && !nonEmpty) 0.88f else 1f

    @Composable
    fun BadgeAndMenuRow() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(badgeSize)
                    .clip(chipShape)
                    .background(if (isSelected) colors.accent else visuals.badgeBg)
                    .then(
                        if (!isSelected && visuals.badgeBorder != Color.Transparent) {
                            Modifier.border(1.dp, visuals.badgeBorder, chipShape)
                        } else Modifier
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSelect
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.Check else Icons.Rounded.Folder,
                    contentDescription = if (isSelected) "Selected" else file.name,
                    tint = if (isSelected) colors.ink else visuals.iconTint,
                    modifier = Modifier
                        .size(iconSize)
                        .then(
                            if (!isSelected) Modifier.expressiveIconMotion("folder_grid_${file.name}")
                            else Modifier
                        )
                )
            }

            IconButton(
                onClick = onMenuClick,
                modifier = Modifier.size(if (columns >= 4) 22.dp else 28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Menu",
                    tint = visuals.metaColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(if (columns >= 4) 14.dp else 16.dp)
                )
            }
        }
    }

    @Composable
    fun DetailsColumn() {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val highlightedTitle = remember(file.name, activeQuery, colors.accent) {
                highlightSearchMatches(file.name, activeQuery, colors.accent.copy(alpha = 0.28f))
            }
            Text(
                text = highlightedTitle,
                fontFamily = LocalAppFont.current,
                fontSize = titleFontSize,
                lineHeight = if (columns >= 4) 14.sp else if (columns == 3) 15.sp else 17.sp,
                fontWeight = FontWeight.Bold,
                color = visuals.titleColor,
                maxLines = if (columns >= 4) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (file.isLocked) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = "Locked",
                    tint = if (style == FolderContainerStyle.DARK_TINTED && colors.bg.luminance() > 0.5f) {
                        ExpressiveTokens.OnPastel
                    } else {
                        colors.accent
                    },
                    modifier = Modifier.size(if (columns >= 4) 10.dp else 12.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = stats.countsLabel,
            fontFamily = LocalAppFont.current,
            fontSize = metaFontSize,
            lineHeight = if (columns >= 4) 12.sp else 13.sp,
            color = visuals.metaColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (stats.sizeLabel.isNotEmpty()) {
            if (visuals.useSizePill) {
                Spacer(modifier = Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(visuals.sizePillBg)
                        .then(
                            if (visuals.sizePillBorder != Color.Transparent) {
                                Modifier.border(1.dp, visuals.sizePillBorder, CircleShape)
                            } else Modifier
                        )
                        .padding(horizontal = if (columns >= 4) 6.dp else 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stats.sizeLabel,
                        fontFamily = LocalAppFont.current,
                        fontSize = if (columns >= 4) 8.5.sp else 10.sp,
                        fontWeight = if (style == FolderContainerStyle.STORAGE_GAUGE && hasGaugeContent) FontWeight.Bold else FontWeight.Medium,
                        color = visuals.sizeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = stats.sizeLabel,
                    fontFamily = LocalAppFont.current,
                    fontSize = metaFontSize,
                    lineHeight = if (columns >= 4) 12.sp else 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = visuals.sizeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    StackedPaperFolderShell(
        isStacked = visuals.isStackedPaper,
        showSheets = nonEmpty,
        backColor = visuals.backSheetColor,
        midColor = visuals.midSheetColor,
        topPadding = if (columns >= 4) 6.dp else 8.dp,
        sheetCornerDp = if (columns >= 4) 8.dp else 12.dp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pressScale(pressedScale = 0.97f, interactionSource = interactionSource)
                .alpha(cardAlpha)
                .clip(cardShape)
                .background(visuals.cardBrush)
                .border(width = borderWidth, color = visuals.borderColor, shape = cardShape)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                    onLongClick = onSelect
                )
        ) {
            if (visuals.gaugeBrush != null) {
                StorageGaugeBackdrop(
                    fillFraction = folderCapacityFraction(stats.sizeBytes),
                    brush = visuals.gaugeBrush,
                    edgeColor = visuals.gaugeEdgeColor
                )
            }

            if (visuals.headerBrush != null) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(visuals.headerBrush)
                            .padding(horizontal = padH, vertical = padV * 0.85f)
                    ) {
                        BadgeAndMenuRow()
                    }
                    HorizontalDivider(thickness = 1.dp, color = visuals.splitDividerColor)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = padH, vertical = padV * 0.9f)
                    ) {
                        DetailsColumn()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = padH,
                            end = padH,
                            top = padV + tabExtraTop,
                            bottom = padV
                        )
                ) {
                    BadgeAndMenuRow()
                    Spacer(modifier = Modifier.height(gapTopToText))
                    DetailsColumn()
                }
            }
        }
    }
}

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
    if (file.type == "folder") {
        ExpressiveFolderStyledGridCard(
            file = file,
            isSelected = isSelected,
            onSelect = onSelect,
            onClick = onClick,
            onMenuClick = onMenuClick,
            columns = columns,
            modifier = modifier
        )
        return
    }
    val colors = ExpressiveTheme.colors
    val activeQuery = LocalSearchQuery.current
    val sizeScale = LocalGridCardScale.current.coerceIn(0.70f, 1.35f)
    val sTS = cornerScale(0)
    val sTE = cornerScale(1)
    val sBE = cornerScale(2)
    val sBS = cornerScale(3)
    val bigBase = when { columns >= 4 -> 14f; columns == 3 -> 22f; else -> 30f }
    val cardShape = RoundedCornerShape(
        topStart = (bigBase * sTS).dp,
        topEnd = (bigBase * sTE).dp,
        bottomEnd = (bigBase * sBE).dp,
        bottomStart = (bigBase * sBS).dp
    )

    val topHeight = (when {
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

    val pastelTile = !hasThumbnail(file)
    val tilePastel = ExpressiveTokens.categoryPastel(fileCategoryForName(file.name))
    val titleColor = if (pastelTile) ExpressiveTokens.OnPastel else colors.text
    val metaColor = if (pastelTile) ExpressiveTokens.OnPastel.copy(alpha = 0.78f) else colors.muted

    val cardBg = if (pastelTile) tilePastel else colors.card
    val reduced = ExpressiveMotion.isReducedMotion()
    val cardBorderColor by animateColorAsState(
        targetValue = when {
            isSelected -> colors.accent
            pastelTile -> Color.Transparent
            else -> colors.line.copy(alpha = colors.lineAlpha)
        },
        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "grid_card_border"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 1.dp,
        animationSpec = if (reduced) snap() else ExpressiveMotion.FastDpTween,
        label = "grid_card_border_w"
    )
    val cardInteractionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(pressedScale = 0.97f, interactionSource = cardInteractionSource)
            .alpha(if (file.isHidden) 0.55f else 1f)
            .clip(cardShape)
            .background(cardBg)
            .border(
                width = borderWidth,
                color = cardBorderColor,
                shape = cardShape
            )
            .combinedClickable(
                interactionSource = cardInteractionSource,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onSelect
            )
    ) {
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
                            tint = if (pastelTile) ExpressiveTokens.OnPastel.copy(alpha = 0.72f) else colors.text.copy(alpha = 0.72f),
                            modifier = Modifier.size(if (columns >= 4) 14.dp else 16.dp)
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = colors.line.copy(alpha = (colors.lineAlpha * 0.7f).coerceIn(0f, 1f))
            )

            // Bottom half: name, size/date metadata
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
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                        maxLines = if (columns >= 4) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (file.isLocked) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Locked",
                            tint = if (pastelTile) ExpressiveTokens.OnPastel else colors.accent,
                            modifier = Modifier.size(if (columns >= 4) 10.dp else 12.dp)
                        )
                    }
                }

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
                        color = metaColor,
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
                        color = metaColor.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExpressiveFolderStyledListRow(
    file: FileItem,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val style = LocalFolderContainerStyle.current
    val activeQuery = LocalSearchQuery.current
    val folderAccent = com.ripple.filemanager.ui.getFolderAccent(file.name)
    val stats = rememberFolderStats(file)
    val nonEmpty = isFolderNonEmpty(file, stats)
    val hasGaugeContent = stats.sizeBytes > 0L
    val hasStyleContent = if (style == FolderContainerStyle.STORAGE_GAUGE) hasGaugeContent else nonEmpty
    val visuals = rememberFolderCardVisuals(
        style = style,
        folderAccent = folderAccent,
        isSelected = isSelected,
        hasStorageContent = hasStyleContent
    )
    val baseCorner = if (style == FolderContainerStyle.SQUIRCLE_MATRIX) 28f else 22f
    val rowShape = folderCardShape(
        style = style,
        topStartDp = baseCorner,
        topEndDp = baseCorner,
        bottomEndDp = baseCorner,
        bottomStartDp = baseCorner,
        tabHeightDp = 7f,
        tabWidthFraction = 0.34f
    )
    val chipShape = folderIconShape(file.name)
    val badgeSize = if (style == FolderContainerStyle.SQUIRCLE_MATRIX) 46.dp else 42.dp
    val iconSize = if (style == FolderContainerStyle.SQUIRCLE_MATRIX) 23.dp else 21.dp

    val reduced = ExpressiveMotion.isReducedMotion()
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 1.dp,
        animationSpec = if (reduced) snap() else ExpressiveMotion.FastDpTween,
        label = "folder_list_border_w"
    )
    val rowInteractionSource = remember { MutableInteractionSource() }
    val rowAlpha = (if (file.isHidden) 0.55f else 1f) * if (visuals.isStackedPaper && !nonEmpty) 0.88f else 1f

    StackedPaperFolderShell(
        isStacked = visuals.isStackedPaper,
        showSheets = nonEmpty,
        backColor = visuals.backSheetColor,
        midColor = visuals.midSheetColor,
        topPadding = 6.dp,
        sheetCornerDp = 12.dp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pressScale(pressedScale = 0.985f, interactionSource = rowInteractionSource)
                .alpha(rowAlpha)
                .clip(rowShape)
                .background(visuals.cardBrush)
                .border(width = borderWidth, color = visuals.borderColor, shape = rowShape)
                .combinedClickable(
                    interactionSource = rowInteractionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                    onLongClick = onSelect
                )
        ) {
            if (visuals.gaugeBrush != null) {
                StorageGaugeBackdrop(
                    fillFraction = folderCapacityFraction(stats.sizeBytes),
                    brush = visuals.gaugeBrush,
                    edgeColor = visuals.gaugeEdgeColor
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (visuals.headerBrush != null) {
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .fillMaxHeight()
                            .defaultMinSize(minHeight = 60.dp)
                            .background(visuals.headerBrush)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onSelect
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(chipShape)
                                .background(if (isSelected) colors.accent else visuals.badgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Default.Check else Icons.Rounded.Folder,
                                contentDescription = if (isSelected) "Selected" else file.name,
                                tint = if (isSelected) colors.ink else visuals.iconTint,
                                modifier = Modifier
                                    .size(19.dp)
                                    .then(
                                        if (!isSelected) Modifier.expressiveIconMotion("folder_list_split_${file.name}")
                                        else Modifier
                                    )
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(visuals.splitDividerColor)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .padding(
                                start = 12.dp,
                                top = if (style == FolderContainerStyle.FOLDER_TAB) 13.dp else 10.dp,
                                bottom = 10.dp
                            )
                            .size(badgeSize)
                            .clip(chipShape)
                            .background(if (isSelected) colors.accent else visuals.badgeBg)
                            .then(
                                if (!isSelected && visuals.badgeBorder != Color.Transparent) {
                                    Modifier.border(1.dp, visuals.badgeBorder, chipShape)
                                } else Modifier
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onSelect
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Default.Check else Icons.Rounded.Folder,
                            contentDescription = if (isSelected) "Selected" else file.name,
                            tint = if (isSelected) colors.ink else visuals.iconTint,
                            modifier = Modifier
                                .size(iconSize)
                                .then(
                                    if (!isSelected) Modifier.expressiveIconMotion("folder_list_${file.name}")
                                    else Modifier
                                )
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(
                            start = 12.dp,
                            end = 4.dp,
                            top = if (style == FolderContainerStyle.FOLDER_TAB) 13.dp else 10.dp,
                            bottom = 10.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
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
                            fontWeight = FontWeight.SemiBold,
                            color = visuals.titleColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (file.isLocked) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Locked",
                                tint = if (style == FolderContainerStyle.DARK_TINTED && colors.bg.luminance() > 0.5f) {
                                    ExpressiveTokens.OnPastel
                                } else {
                                    colors.accent
                                },
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (!visuals.useSizePill && stats.sizeLabel.isNotEmpty()) {
                                "${stats.countsLabel} · ${stats.sizeLabel}"
                            } else {
                                stats.countsLabel
                            },
                            fontFamily = LocalAppFont.current,
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            color = visuals.metaColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (visuals.useSizePill && stats.sizeLabel.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(visuals.sizePillBg)
                                    .then(
                                        if (visuals.sizePillBorder != Color.Transparent) {
                                            Modifier.border(1.dp, visuals.sizePillBorder, CircleShape)
                                        } else Modifier
                                    )
                                    .padding(horizontal = 7.dp, vertical = 1.5.dp)
                            ) {
                                Text(
                                    text = stats.sizeLabel,
                                    fontFamily = LocalAppFont.current,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (style == FolderContainerStyle.STORAGE_GAUGE && hasGaugeContent) FontWeight.Bold else FontWeight.Medium,
                                    color = visuals.sizeColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                IconButton(onClick = onMenuClick) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Menu",
                        tint = visuals.metaColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Shared list row card for files and styled folder cards.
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
    if (file.type == "folder") {
        ExpressiveFolderStyledListRow(
            file = file,
            isSelected = isSelected,
            onSelect = onSelect,
            onClick = onClick,
            onMenuClick = onMenuClick,
            modifier = modifier
        )
        return
    }
    val colors = ExpressiveTheme.colors
    val activeQuery = LocalSearchQuery.current
    val rowShape = dynamicRoundShape(22f)

    val reduced = ExpressiveMotion.isReducedMotion()
    val rowBg by animateColorAsState(
        targetValue = if (isSelected) colors.accent.copy(alpha = 0.14f) else colors.card,
        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "list_row_bg"
    )
    val rowBorderColor by animateColorAsState(
        targetValue = if (isSelected) colors.accent else colors.line.copy(alpha = colors.lineAlpha),
        animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "list_row_border"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 1.dp,
        animationSpec = if (reduced) snap() else ExpressiveMotion.FastDpTween,
        label = "list_row_border_w"
    )
    val rowInteractionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(pressedScale = 0.985f, interactionSource = rowInteractionSource)
            .alpha(if (file.isHidden) 0.55f else 1f)
            .clip(rowShape)
            .background(rowBg)
            .border(
                width = borderWidth,
                color = rowBorderColor,
                shape = rowShape
            )
            .combinedClickable(
                interactionSource = rowInteractionSource,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onSelect
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .fillMaxHeight()
                    .background(colors.line.copy(alpha = (colors.lineAlpha * 0.7f).coerceIn(0f, 1f)))
            )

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

