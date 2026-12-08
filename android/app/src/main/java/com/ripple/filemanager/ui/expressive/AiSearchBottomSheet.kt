package com.ripple.filemanager.ui.expressive

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ripple.filemanager.data.ai.AiCommandIntent
import com.ripple.filemanager.data.ai.OnDeviceAiSearchEngine
import com.ripple.filemanager.ui.theme.LocalAppFont

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiSearchBottomSheet(
    initialQuery: String,
    onRunSearch: (String) -> Unit,
    onDismissRequest: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val context = LocalContext.current
    var draftPrompt by remember(initialQuery) { mutableStateOf(initialQuery) }
    val previewIntent = remember(draftPrompt) { OnDeviceAiSearchEngine.parseCommand(draftPrompt) }
    val previewBadges = remember(previewIntent) {
        when (previewIntent) {
            is AiCommandIntent.NavigateToFolder -> previewIntent.badges
            is AiCommandIntent.NavigateToSection -> previewIntent.badges
            is AiCommandIntent.MoveFiles -> previewIntent.badges
            is AiCommandIntent.OrganiseDownloads -> previewIntent.badges
            is AiCommandIntent.SearchFiles -> previewIntent.query.intentBadges
        }
    }
    val actionButtonLabel = remember(previewIntent) {
        when (previewIntent) {
            is AiCommandIntent.NavigateToFolder -> "Open Folder"
            is AiCommandIntent.NavigateToSection -> "Open ${previewIntent.displayLabel}"
            is AiCommandIntent.MoveFiles -> "Move Files"
            is AiCommandIntent.OrganiseDownloads -> "Organise Downloads"
            is AiCommandIntent.SearchFiles -> "Search with On-Device AI"
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotEmpty()) {
                draftPrompt = spoken
                onRunSearch(spoken)
            }
        }
    }

    val sheetSuggestions = remember {
        listOf(
            "Go to download folder",
            "Move files from downloads to backups",
            "Zip files",
            "Large files",
            "Images & screenshots",
            "Videos over 10 MB",
            "PDF documents",
            "Download folder"
        )
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val reduced = ExpressiveMotion.isReducedMotion()

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = colors.container,
        contentColor = colors.text,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.line.copy(alpha = 0.25f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = if (reduced) snap() else ExpressiveMotion.IntSizeSpringSpec
                )
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CookieIcon(
                    icon = Icons.Default.AutoAwesome,
                    bgColor = colors.accent,
                    iconTint = colors.ink,
                    size = 44.dp,
                    lobes = 8
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "On-Device AI Assistant",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = LocalAppFont.current,
                        color = colors.text
                    )
                    Text(
                        text = "Search files, open folders, or move files offline",
                        fontSize = 12.5.sp,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted
                    )
                }
            }

            // Natural language prompt box
            val promptShape = cornerShape(20f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(promptShape)
                    .background(colors.card)
                    .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), promptShape)
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                BasicTextField(
                    value = draftPrompt,
                    onValueChange = { draftPrompt = it },
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(
                        fontSize = 15.sp,
                        color = colors.text,
                        fontWeight = FontWeight.Medium,
                        fontFamily = LocalAppFont.current
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (draftPrompt.isNotBlank()) onRunSearch(draftPrompt)
                        }
                    ),
                    decorationBox = { innerTextField ->
                        if (draftPrompt.isEmpty()) {
                            Text(
                                text = "e.g. go to downloads, move zips, or large videos...",
                                fontSize = 14.sp,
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
                    visible = draftPrompt.isNotEmpty(),
                    enter = ExpressiveMotion.popEnter(reduced),
                    exit = ExpressiveMotion.popExit(reduced)
                ) {
                    IconButton(
                        onClick = { draftPrompt = "" },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = colors.muted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                val micInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Describe files, folders or media to find")
                        }
                        try {
                            voiceLauncher.launch(intent)
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, "Voice search is not available on this device", Toast.LENGTH_SHORT).show()
                        }
                    },
                    interactionSource = micInteraction,
                    modifier = Modifier
                        .size(34.dp)
                        .pressScale(pressedScale = 0.90f, interactionSource = micInteraction)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = "Voice search",
                        tint = colors.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Live detected AI intent / filters
            AnimatedVisibility(
                visible = previewBadges.isNotEmpty(),
                enter = ExpressiveMotion.expandFadeEnter(reduced),
                exit = ExpressiveMotion.shrinkFadeExit(reduced)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Understood intent",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LocalAppFont.current,
                        color = colors.accent
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        previewBadges.forEach { badge ->
                            Box(
                                modifier = Modifier
                                    .clip(cornerShape(10f))
                                    .background(colors.accent.copy(alpha = 0.16f))
                                    .border(1.dp, colors.accent.copy(alpha = 0.35f), cornerShape(10f))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = badge,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = LocalAppFont.current,
                                    color = colors.text
                                )
                            }
                        }
                    }
                }
            }

            // Quick prompt suggestions
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Try asking",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = LocalAppFont.current,
                    color = colors.muted
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sheetSuggestions.forEach { suggestion ->
                        val chipInteraction = remember { MutableInteractionSource() }
                        val chipShape = cornerShape(14f)
                        Box(
                            modifier = Modifier
                                .pressScale(pressedScale = 0.94f, interactionSource = chipInteraction)
                                .clip(chipShape)
                                .background(colors.card)
                                .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), chipShape)
                                .clickable(
                                    interactionSource = chipInteraction,
                                    indication = null
                                ) {
                                    draftPrompt = suggestion
                                    onRunSearch(suggestion)
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = suggestion,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = LocalAppFont.current,
                                color = colors.text
                            )
                        }
                    }
                }
            }

            // Submit action
            val submitInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = { onRunSearch(draftPrompt) },
                enabled = draftPrompt.isNotBlank(),
                interactionSource = submitInteraction,
                shape = cornerShape(18f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.ink,
                    disabledContainerColor = colors.card,
                    disabledContentColor = colors.muted
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .pressScale(pressedScale = 0.97f, interactionSource = submitInteraction)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                AnimatedContent(
                    targetState = actionButtonLabel,
                    transitionSpec = {
                        if (reduced) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn(ExpressiveMotion.FastTween) togetherWith fadeOut(ExpressiveMotion.FadeTween)
                        }
                    },
                    label = "ai_submit_label"
                ) { label ->
                    Text(
                        text = label,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = LocalAppFont.current
                    )
                }
            }
        }
    }
}
