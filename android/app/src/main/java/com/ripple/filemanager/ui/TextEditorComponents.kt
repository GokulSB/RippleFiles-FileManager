package com.ripple.filemanager.ui

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.ripple.filemanager.R
import com.ripple.filemanager.haptics.LocalHaptics
import com.ripple.filemanager.ui.expressive.ExpressiveChip
import com.ripple.filemanager.ui.expressive.ExpressiveSheetContent
import com.ripple.filemanager.ui.expressive.ExpressiveTheme
import com.ripple.filemanager.ui.expressive.cornerScale
import com.ripple.filemanager.ui.expressive.roundShape
import com.ripple.filemanager.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import com.ripple.filemanager.ui.expressive.cornerShape

enum class EditorFontOption(
    val displayName: String,
    val fontFamily: FontFamily,
    val resId: Int? = null
) {
    SYSTEM("System", FontFamily.Default),
    JETBRAINS_MONO("JetBrains Mono", JetBrainsMonoFamily, R.font.jetbrains_mono),
    MONOSPACE("Monospace", FontFamily.Monospace),
    SANS_SERIF("Sans Serif", FontFamily.SansSerif),
    SERIF("Serif", FontFamily.Serif),
    OUTFIT("Outfit", OutfitFontFamily, R.font.outfit_regular),
    ROBOTO("Roboto", RobotoFontFamily, R.font.roboto),
    GOOGLE_SANS("Google Sans", GoogleSansFontFamily, R.font.google_sans),
    POPPINS("Poppins", PoppinsFontFamily, R.font.poppins),
    MANROPE("Manrope", ManropeFontFamily, R.font.manrope),
    FRAUNCES("Fraunces", FrauncesFontFamily, R.font.fraunces);

    fun toAndroidTypeface(context: Context, weight: EditorWeightOption = EditorWeightOption.REGULAR): Typeface {
        val base = if (resId != null) {
            try {
                ResourcesCompat.getFont(context, resId) ?: Typeface.DEFAULT
            } catch (_: Exception) {
                Typeface.DEFAULT
            }
        } else {
            when (this) {
                MONOSPACE -> Typeface.MONOSPACE
                SERIF -> Typeface.SERIF
                SANS_SERIF -> Typeface.SANS_SERIF
                else -> Typeface.DEFAULT
            }
        }
        val style = if (weight == EditorWeightOption.SEMIBOLD || weight == EditorWeightOption.MEDIUM) {
            Typeface.BOLD
        } else {
            Typeface.NORMAL
        }
        return Typeface.create(base, style)
    }
}

enum class EditorWeightOption(val label: String, val fontWeight: FontWeight) {
    LIGHT("Light", FontWeight.Light),
    REGULAR("Regular", FontWeight.Normal),
    MEDIUM("Medium", FontWeight.Medium),
    SEMIBOLD("SemiBold", FontWeight.SemiBold)
}

enum class EditorAlignOption(val label: String, val textAlign: TextAlign) {
    LEFT("Left", TextAlign.Start),
    CENTER("Center", TextAlign.Center),
    JUSTIFY("Justify", TextAlign.Justify)
}

enum class EditorThemePreset(val label: String) {
    APP_THEME("App Theme"),
    WARM_PAPER("Warm Paper"),
    DARK_INK("Dark Slate"),
    HIGH_CONTRAST("Midnight")
}

@Immutable
data class TextEditorConfig(
    val fontOption: EditorFontOption = EditorFontOption.SYSTEM,
    val fontSizeSp: Float = 15f,
    val lineHeightMultiplier: Float = 1.45f,
    val weightOption: EditorWeightOption = EditorWeightOption.REGULAR,
    val alignOption: EditorAlignOption = EditorAlignOption.LEFT,
    val wordWrap: Boolean = true,
    val showLineNumbers: Boolean = true,
    val themePreset: EditorThemePreset = EditorThemePreset.APP_THEME,
    val openInEditMode: Boolean = false
)

private const val PREFS_TEXT_EDITOR = "text_editor_prefs"
private const val KEY_OPEN_IN_EDIT_MODE = "open_in_edit_mode"

fun isOpenTextInEditModeEnabled(context: Context): Boolean {
    return context.getSharedPreferences(PREFS_TEXT_EDITOR, Context.MODE_PRIVATE)
        .getBoolean(KEY_OPEN_IN_EDIT_MODE, false)
}

fun setOpenTextInEditModeEnabled(context: Context, enabled: Boolean) {
    context.getSharedPreferences(PREFS_TEXT_EDITOR, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_OPEN_IN_EDIT_MODE, enabled)
        .apply()
}

fun loadTextEditorConfig(context: Context): TextEditorConfig {
    val prefs = context.getSharedPreferences(PREFS_TEXT_EDITOR, Context.MODE_PRIVATE)
    val fontName = prefs.getString("font_option", EditorFontOption.SYSTEM.name)
    val weightName = prefs.getString("weight_option", EditorWeightOption.REGULAR.name)
    val alignName = prefs.getString("align_option", EditorAlignOption.LEFT.name)
    val themeName = prefs.getString("theme_preset", EditorThemePreset.APP_THEME.name)

    return TextEditorConfig(
        fontOption = EditorFontOption.values().find { it.name == fontName } ?: EditorFontOption.SYSTEM,
        fontSizeSp = prefs.getFloat("font_size_sp", 15f).coerceIn(10f, 32f),
        lineHeightMultiplier = prefs.getFloat("line_height_mult", 1.45f).coerceIn(1.1f, 2.2f),
        weightOption = EditorWeightOption.values().find { it.name == weightName } ?: EditorWeightOption.REGULAR,
        alignOption = EditorAlignOption.values().find { it.name == alignName } ?: EditorAlignOption.LEFT,
        wordWrap = prefs.getBoolean("word_wrap", true),
        showLineNumbers = prefs.getBoolean("show_line_numbers", true),
        themePreset = EditorThemePreset.values().find { it.name == themeName } ?: EditorThemePreset.APP_THEME,
        openInEditMode = prefs.getBoolean(KEY_OPEN_IN_EDIT_MODE, false)
    )
}

fun saveTextEditorConfig(context: Context, config: TextEditorConfig) {
    context.getSharedPreferences(PREFS_TEXT_EDITOR, Context.MODE_PRIVATE)
        .edit()
        .putString("font_option", config.fontOption.name)
        .putFloat("font_size_sp", config.fontSizeSp)
        .putFloat("line_height_mult", config.lineHeightMultiplier)
        .putString("weight_option", config.weightOption.name)
        .putString("align_option", config.alignOption.name)
        .putBoolean("word_wrap", config.wordWrap)
        .putBoolean("show_line_numbers", config.showLineNumbers)
        .putString("theme_preset", config.themePreset.name)
        .putBoolean(KEY_OPEN_IN_EDIT_MODE, config.openInEditMode)
        .apply()
}

@Composable
fun TextEditorSurface(
    textFieldValue: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    config: TextEditorConfig,
    onConfigChange: (TextEditorConfig) -> Unit,
    onOpenAppearance: () -> Unit,
    hasUnsavedChanges: Boolean,
    isSaving: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val haptics = LocalHaptics.current
    val density = LocalDensity.current

    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var currentMatchIdx by remember { mutableIntStateOf(0) }

    val matchIndices = remember(textFieldValue.text, findQuery) {
        if (findQuery.isEmpty()) emptyList()
        else {
            val list = mutableListOf<Int>()
            var idx = textFieldValue.text.indexOf(findQuery, ignoreCase = true)
            while (idx >= 0 && list.size < 2000) {
                list.add(idx)
                idx = textFieldValue.text.indexOf(findQuery, idx + findQuery.length, ignoreCase = true)
            }
            list
        }
    }

    LaunchedEffect(matchIndices.size) {
        if (currentMatchIdx >= matchIndices.size) {
            currentMatchIdx = 0
        }
    }

    val canvasBg = when (config.themePreset) {
        EditorThemePreset.APP_THEME -> colors.card
        EditorThemePreset.WARM_PAPER -> Color(0xFFFAF5EA)
        EditorThemePreset.DARK_INK -> Color(0xFF14161B)
        EditorThemePreset.HIGH_CONTRAST -> Color(0xFF000000)
    }
    val canvasText = when (config.themePreset) {
        EditorThemePreset.APP_THEME -> colors.text
        EditorThemePreset.WARM_PAPER -> Color(0xFF2B2118)
        EditorThemePreset.DARK_INK -> Color(0xFFE6E9EF)
        EditorThemePreset.HIGH_CONTRAST -> Color(0xFFFFFFFF)
    }
    val gutterBg = when (config.themePreset) {
        EditorThemePreset.APP_THEME -> colors.container.copy(alpha = 0.7f)
        EditorThemePreset.WARM_PAPER -> Color(0xFFF1E9DA)
        EditorThemePreset.DARK_INK -> Color(0xFF1B1E25)
        EditorThemePreset.HIGH_CONTRAST -> Color(0xFF111111)
    }
    val gutterText = when (config.themePreset) {
        EditorThemePreset.APP_THEME -> colors.muted
        EditorThemePreset.WARM_PAPER -> Color(0xFF7B6B5A)
        EditorThemePreset.DARK_INK -> Color(0xFF7C8495)
        EditorThemePreset.HIGH_CONTRAST -> Color(0xFF9E9E9E)
    }

    val verticalScrollState = rememberScrollState()
    val horizontalScrollState = rememberScrollState()
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val lineStartOffsets = remember(textFieldValue.text) {
        val text = textFieldValue.text
        val starts = ArrayList<Int>(64)
        starts.add(0)
        for (i in text.indices) {
            if (text[i] == '\n') {
                starts.add(i + 1)
            }
        }
        starts
    }

    val cursorStats = remember(textFieldValue.text, textFieldValue.selection) {
        val text = textFieldValue.text
        val cursor = textFieldValue.selection.start.coerceIn(0, text.length)
        var line = 1
        var col = 1
        for (i in 0 until cursor) {
            if (text[i] == '\n') {
                line++
                col = 1
            } else {
                col++
            }
        }
        val words = if (text.isBlank()) 0 else text.trim().split(Regex("\\s+")).size
        Triple(line, col, words)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .navigationBarsPadding()
    ) {
        // Quick editor tool strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.container.copy(alpha = 0.85f))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditorToolbarPill(
                icon = Icons.AutoMirrored.Outlined.Undo,
                contentDescription = "Undo",
                enabled = canUndo,
                onClick = { haptics.tap(); onUndo() }
            )
            EditorToolbarPill(
                icon = Icons.AutoMirrored.Outlined.Redo,
                contentDescription = "Redo",
                enabled = canRedo,
                onClick = { haptics.tap(); onRedo() }
            )

            ToolbarDivider()

            // Quick Font Size A- / Size / A+
            EditorToolbarPill(
                label = "A-",
                contentDescription = "Decrease font size",
                enabled = config.fontSizeSp > 10f,
                onClick = {
                    haptics.tap()
                    onConfigChange(config.copy(fontSizeSp = (config.fontSizeSp - 1f).coerceAtLeast(10f)))
                }
            )
            Text(
                text = "${config.fontSizeSp.roundToInt()}sp",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = LocalAppFont.current,
                color = colors.muted,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { haptics.tap(); onOpenAppearance() }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            EditorToolbarPill(
                label = "A+",
                contentDescription = "Increase font size",
                enabled = config.fontSizeSp < 32f,
                onClick = {
                    haptics.tap()
                    onConfigChange(config.copy(fontSizeSp = (config.fontSizeSp + 1f).coerceAtMost(32f)))
                }
            )

            // Font family picker button
            EditorToolbarPill(
                icon = Icons.Outlined.TextFields,
                label = config.fontOption.displayName,
                contentDescription = "Font and appearance",
                isActive = false,
                onClick = { haptics.tap(); onOpenAppearance() }
            )

            ToolbarDivider()

            // Find & replace
            EditorToolbarPill(
                icon = Icons.Outlined.FindReplace,
                label = "Find",
                contentDescription = "Find and replace",
                isActive = showFindBar,
                onClick = { haptics.tap(); showFindBar = !showFindBar }
            )

            // Word wrap
            EditorToolbarPill(
                icon = Icons.AutoMirrored.Outlined.WrapText,
                label = "Wrap",
                contentDescription = "Toggle word wrap",
                isActive = config.wordWrap,
                onClick = {
                    haptics.tap()
                    onConfigChange(config.copy(wordWrap = !config.wordWrap))
                }
            )

            // Line numbers
            EditorToolbarPill(
                icon = Icons.Outlined.FormatListNumbered,
                label = "Lines",
                contentDescription = "Toggle line numbers",
                isActive = config.showLineNumbers,
                onClick = {
                    haptics.tap()
                    onConfigChange(config.copy(showLineNumbers = !config.showLineNumbers))
                }
            )

            ToolbarDivider()

            // Insert Tab (4 spaces)
            EditorToolbarPill(
                label = "Tab",
                contentDescription = "Insert indentation",
                onClick = {
                    haptics.tap()
                    val sel = textFieldValue.selection
                    val start = minOf(sel.start, sel.end)
                    val end = maxOf(sel.start, sel.end)
                    val updated = textFieldValue.text.replaceRange(start, end, "    ")
                    onValueChange(TextFieldValue(updated, TextRange(start + 4)))
                }
            )

            // Insert timestamp
            EditorToolbarPill(
                icon = Icons.Outlined.Schedule,
                label = "Time",
                contentDescription = "Insert date and time",
                onClick = {
                    haptics.tap()
                    val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
                    val sel = textFieldValue.selection
                    val start = minOf(sel.start, sel.end)
                    val end = maxOf(sel.start, sel.end)
                    val updated = textFieldValue.text.replaceRange(start, end, stamp)
                    onValueChange(TextFieldValue(updated, TextRange(start + stamp.length)))
                }
            )
        }

        // Collapsible Find & Replace Bar
        AnimatedVisibility(visible = showFindBar) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.container)
                    .border(width = 1.dp, color = colors.line.copy(alpha = colors.lineAlpha * 0.5f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactFindInput(
                        value = findQuery,
                        onValueChange = {
                            findQuery = it
                            currentMatchIdx = 0
                        },
                        placeholder = "Find...",
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (findQuery.isEmpty()) "" else if (matchIndices.isEmpty()) "0/0" else "${currentMatchIdx + 1}/${matchIndices.size}",
                        fontSize = 11.sp,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted
                    )
                    IconButton(
                        onClick = {
                            if (matchIndices.isNotEmpty()) {
                                currentMatchIdx = if (currentMatchIdx > 0) currentMatchIdx - 1 else matchIndices.lastIndex
                                val pos = matchIndices[currentMatchIdx]
                                onValueChange(textFieldValue.copy(selection = TextRange(pos, pos + findQuery.length)))
                            }
                        },
                        enabled = matchIndices.isNotEmpty(),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Previous match", tint = colors.text, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = {
                            if (matchIndices.isNotEmpty()) {
                                currentMatchIdx = (currentMatchIdx + 1) % matchIndices.size
                                val pos = matchIndices[currentMatchIdx]
                                onValueChange(textFieldValue.copy(selection = TextRange(pos, pos + findQuery.length)))
                            }
                        },
                        enabled = matchIndices.isNotEmpty(),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Next match", tint = colors.text, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { showFindBar = false },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close find", tint = colors.muted, modifier = Modifier.size(16.dp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactFindInput(
                        value = replaceQuery,
                        onValueChange = { replaceQuery = it },
                        placeholder = "Replace with...",
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            if (matchIndices.isNotEmpty()) {
                                val pos = matchIndices[currentMatchIdx.coerceIn(0, matchIndices.lastIndex)]
                                val updated = textFieldValue.text.replaceRange(pos, pos + findQuery.length, replaceQuery)
                                onValueChange(TextFieldValue(updated, TextRange(pos, pos + replaceQuery.length)))
                            }
                        },
                        enabled = matchIndices.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Replace", fontSize = 12.sp, fontFamily = LocalAppFont.current, color = colors.accent)
                    }
                    TextButton(
                        onClick = {
                            if (findQuery.isNotEmpty() && matchIndices.isNotEmpty()) {
                                val updated = textFieldValue.text.replace(findQuery, replaceQuery, ignoreCase = true)
                                onValueChange(TextFieldValue(updated, TextRange(0)))
                            }
                        },
                        enabled = matchIndices.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("All", fontSize = 12.sp, fontFamily = LocalAppFont.current, color = colors.accent)
                    }
                }
            }
        }

        // Main Editor Canvas
        val lineCountDigits = lineStartOffsets.size.toString().length.coerceAtLeast(2)
        val gutterWidth = (18 + lineCountDigits * 9).dp

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = (36f * cornerScale(0)).dp,
                        topEnd = (36f * cornerScale(1)).dp,
                        bottomEnd = (36f * cornerScale(2)).dp,
                        bottomStart = (12f * cornerScale(3)).dp
                    )
                )
                .background(canvasBg)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(verticalScrollState)
            ) {
                if (config.showLineNumbers) {
                    val gutterTextSizePx = with(density) { (config.fontSizeSp * 0.82f).sp.toPx() }
                    val topPaddingPx = with(density) { 14.dp.toPx() }
                    val layoutHeightDp = with(density) {
                        val hPx = textLayoutResult?.size?.height ?: 0
                        maxOf(hPx, 400).toDp()
                    }
                    val gutterArgb = gutterText.toArgb()

                    Box(
                        modifier = Modifier
                            .width(gutterWidth)
                            .heightIn(min = layoutHeightDp + 28.dp)
                            .fillMaxHeight()
                            .background(gutterBg)
                            .drawBehind {
                                val layout = textLayoutResult ?: return@drawBehind
                                val paint = Paint().apply {
                                    isAntiAlias = true
                                    color = gutterArgb
                                    textSize = gutterTextSizePx
                                    textAlign = Paint.Align.RIGHT
                                    typeface = Typeface.MONOSPACE
                                }
                                val scrollTop = verticalScrollState.value.toFloat()
                                val xPos = size.width - 14f
                                val totalTextLen = textFieldValue.text.length
                                for (i in lineStartOffsets.indices) {
                                    val offset = lineStartOffsets[i].coerceAtMost(totalTextLen)
                                    val visualLine = try { layout.getLineForOffset(offset) } catch (_: Exception) { continue }
                                    val lineTop = layout.getLineTop(visualLine)
                                    val lineBottom = layout.getLineBottom(visualLine)
                                    // Draw number baseline near vertical center of first visual line
                                    val baselineY = topPaddingPx + lineTop + ((lineBottom - lineTop) * 0.72f)
                                    if (baselineY + 120f < scrollTop) continue
                                    drawContext.canvas.nativeCanvas.drawText(
                                        (i + 1).toString(),
                                        xPos,
                                        baselineY,
                                        paint
                                    )
                                }
                            }
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(colors.line.copy(alpha = colors.lineAlpha * 0.6f))
                    )
                }

                val textFieldModifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 420.dp)
                    .then(if (!config.wordWrap) Modifier.horizontalScroll(horizontalScrollState) else Modifier)
                    .padding(horizontal = 14.dp, vertical = 14.dp)

                BasicTextField(
                    value = textFieldValue,
                    onValueChange = onValueChange,
                    modifier = textFieldModifier,
                    onTextLayout = { textLayoutResult = it },
                    textStyle = TextStyle(
                        fontFamily = config.fontOption.fontFamily,
                        fontSize = config.fontSizeSp.sp,
                        lineHeight = (config.fontSizeSp * config.lineHeightMultiplier).sp,
                        fontWeight = config.weightOption.fontWeight,
                        textAlign = config.alignOption.textAlign,
                        color = canvasText
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    decorationBox = { innerTextField ->
                        if (textFieldValue.text.isEmpty()) {
                            Text(
                                text = "Start typing...",
                                fontFamily = config.fontOption.fontFamily,
                                fontSize = config.fontSizeSp.sp,
                                color = gutterText.copy(alpha = 0.6f)
                            )
                        }
                        innerTextField()
                    }
                )
            }
        }

        // Bottom status strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.container.copy(alpha = 0.9f))
                .padding(horizontal = 16.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ln ${cursorStats.first}, Col ${cursorStats.second}  ·  ${cursorStats.third} words  ·  ${textFieldValue.text.length} chars",
                fontSize = 11.sp,
                fontFamily = LocalAppFont.current,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "UTF-8",
                    fontSize = 11.sp,
                    fontFamily = LocalAppFont.current,
                    color = colors.muted
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when {
                                isSaving -> colors.accent.copy(alpha = 0.25f)
                                hasUnsavedChanges -> colors.accent.copy(alpha = 0.18f)
                                else -> colors.card
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = when {
                            isSaving -> "Saving…"
                            hasUnsavedChanges -> "Modified"
                            else -> "Saved"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LocalAppFont.current,
                        color = if (hasUnsavedChanges || isSaving) colors.accent else colors.muted
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorToolbarPill(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    label: String? = null,
    isActive: Boolean = false,
    enabled: Boolean = true
) {
    val colors = ExpressiveTheme.colors
    val bg = when {
        isActive -> colors.accent
        else -> colors.card
    }
    val fg = when {
        !enabled -> colors.muted.copy(alpha = 0.4f)
        isActive -> colors.ink
        else -> colors.text
    }

    Row(
        modifier = modifier
            .height(40.dp)
            .clip(roundShape())
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (label != null) 14.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
        }
        if (label != null) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = LocalAppFont.current,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ToolbarDivider() {
    val colors = ExpressiveTheme.colors
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(20.dp)
            .background(colors.line.copy(alpha = colors.lineAlpha))
    )
}

@Composable
private fun CompactFindInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(cornerShape(20f))
            .background(colors.card)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(
                fontSize = 13.sp,
                color = colors.text,
                fontFamily = LocalAppFont.current
            ),
            cursorBrush = SolidColor(colors.accent),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 13.sp,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted.copy(alpha = 0.7f)
                    )
                }
                inner()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TextAppearanceBottomSheet(
    config: TextEditorConfig,
    isEditing: Boolean,
    onConfigChange: (TextEditorConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val haptics = LocalHaptics.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = null,
        containerColor = colors.container,
        shape = RoundedCornerShape(topStart = (44f * cornerScale(0)).dp, topEnd = (44f * cornerScale(1)).dp)
    ) {
        ExpressiveSheetContent(title = "Font & Text Settings") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Live preview strip
                val previewBg = when (config.themePreset) {
                    EditorThemePreset.APP_THEME -> colors.card
                    EditorThemePreset.WARM_PAPER -> Color(0xFFFAF5EA)
                    EditorThemePreset.DARK_INK -> Color(0xFF14161B)
                    EditorThemePreset.HIGH_CONTRAST -> Color(0xFF000000)
                }
                val previewFg = when (config.themePreset) {
                    EditorThemePreset.APP_THEME -> colors.text
                    EditorThemePreset.WARM_PAPER -> Color(0xFF2B2118)
                    EditorThemePreset.DARK_INK -> Color(0xFFE6E9EF)
                    EditorThemePreset.HIGH_CONTRAST -> Color(0xFFFFFFFF)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cornerShape(24f))
                        .background(previewBg)
                        .padding(14.dp)
                ) {
                    Text(
                        text = "The quick brown fox jumps over the lazy dog. 0123456789",
                        fontFamily = config.fontOption.fontFamily,
                        fontSize = config.fontSizeSp.sp,
                        lineHeight = (config.fontSizeSp * config.lineHeightMultiplier).sp,
                        fontWeight = config.weightOption.fontWeight,
                        textAlign = config.alignOption.textAlign,
                        color = previewFg,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Font Size slider + +/- buttons
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Font Size",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = LocalAppFont.current,
                            color = colors.muted
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(colors.card)
                                    .clickable {
                                        haptics.tap()
                                        onConfigChange(config.copy(fontSizeSp = (config.fontSizeSp - 1f).coerceAtLeast(10f)))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Remove, contentDescription = "Decrease size", tint = colors.text, modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = "${config.fontSizeSp.roundToInt()} sp",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = LocalAppFont.current,
                                color = colors.accent
                            )
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(colors.card)
                                    .clickable {
                                        haptics.tap()
                                        onConfigChange(config.copy(fontSizeSp = (config.fontSizeSp + 1f).coerceAtMost(32f)))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Increase size", tint = colors.text, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    Slider(
                        value = config.fontSizeSp,
                        onValueChange = { onConfigChange(config.copy(fontSizeSp = it.roundToInt().toFloat())) },
                        valueRange = 10f..32f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accent,
                            activeTrackColor = colors.accent
                        )
                    )
                }

                // Font Family selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Font Family",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EditorFontOption.values().forEach { font ->
                            val selected = font == config.fontOption
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) colors.accent else colors.card)
                                    .clickable {
                                        haptics.tap()
                                        onConfigChange(config.copy(fontOption = font))
                                    }
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = font.displayName,
                                    fontFamily = font.fontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) colors.ink else colors.text
                                )
                            }
                        }
                    }
                }

                // Line Spacing
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Line Spacing",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            1.15f to "Compact",
                            1.45f to "Normal",
                            1.75f to "Relaxed",
                            2.0f to "Wide"
                        ).forEach { (mult, label) ->
                            ExpressiveChip(
                                label = label,
                                selected = kotlin.math.abs(config.lineHeightMultiplier - mult) < 0.05f,
                                onClick = {
                                    haptics.tap()
                                    onConfigChange(config.copy(lineHeightMultiplier = mult))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Paper Theme
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paper Style",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EditorThemePreset.values().forEach { preset ->
                            ExpressiveChip(
                                label = preset.label,
                                selected = preset == config.themePreset,
                                onClick = {
                                    haptics.tap()
                                    onConfigChange(config.copy(themePreset = preset))
                                }
                            )
                        }
                    }
                }

                if (isEditing) {
                    // Font Weight
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Font Weight",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = LocalAppFont.current,
                            color = colors.muted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EditorWeightOption.values().forEach { weight ->
                                ExpressiveChip(
                                    label = weight.label,
                                    selected = weight == config.weightOption,
                                    onClick = {
                                        haptics.tap()
                                        onConfigChange(config.copy(weightOption = weight))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Alignment
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Text Alignment",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = LocalAppFont.current,
                            color = colors.muted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EditorAlignOption.values().forEach { align ->
                                ExpressiveChip(
                                    label = align.label,
                                    selected = align == config.alignOption,
                                    onClick = {
                                        haptics.tap()
                                        onConfigChange(config.copy(alignOption = align))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Word wrap + Line numbers toggles
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.card)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onConfigChange(config.copy(wordWrap = !config.wordWrap)) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.WrapText, contentDescription = null, tint = colors.text, modifier = Modifier.size(20.dp))
                                Text("Word wrap", fontSize = 14.sp, fontFamily = LocalAppFont.current, color = colors.text)
                            }
                            Switch(
                                checked = config.wordWrap,
                                onCheckedChange = { onConfigChange(config.copy(wordWrap = it)) },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.ink)
                            )
                        }
                        HorizontalDivider(color = colors.line.copy(alpha = colors.lineAlpha * 0.5f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onConfigChange(config.copy(showLineNumbers = !config.showLineNumbers)) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Outlined.FormatListNumbered, contentDescription = null, tint = colors.text, modifier = Modifier.size(20.dp))
                                Text("Show line numbers", fontSize = 14.sp, fontFamily = LocalAppFont.current, color = colors.text)
                            }
                            Switch(
                                checked = config.showLineNumbers,
                                onCheckedChange = { onConfigChange(config.copy(showLineNumbers = it)) },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.ink)
                            )
                        }
                    }
                }

                // Behavior toggle: always open text files directly in edit mode
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.card)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onConfigChange(config.copy(openInEditMode = !config.openInEditMode)) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, tint = colors.text, modifier = Modifier.size(20.dp))
                            Column {
                                Text("Open in edit mode", fontSize = 14.sp, fontFamily = LocalAppFont.current, color = colors.text)
                                Text(
                                    "Enter edit mode immediately when opening text files",
                                    fontSize = 11.sp,
                                    fontFamily = LocalAppFont.current,
                                    color = colors.muted
                                )
                            }
                        }
                        Switch(
                            checked = config.openInEditMode,
                            onCheckedChange = { onConfigChange(config.copy(openInEditMode = it)) },
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent, checkedThumbColor = colors.ink)
                        )
                    }
                }

                // Reset & Done buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onConfigChange(TextEditorConfig()) },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Reset defaults", fontFamily = LocalAppFont.current, color = colors.text)
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.ink),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Done", fontWeight = FontWeight.SemiBold, fontFamily = LocalAppFont.current)
                    }
                }
            }
        }
    }
}
