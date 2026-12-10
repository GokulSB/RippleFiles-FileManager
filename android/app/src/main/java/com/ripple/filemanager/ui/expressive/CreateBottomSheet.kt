package com.ripple.filemanager.ui.expressive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.ripple.filemanager.R
import com.ripple.filemanager.ui.theme.LocalAppFont

/**
 * Material 3 Expressive FAB Menu that blooms upward directly out of the primary `+` FAB
 * with staggered pastel pill items and spring physics.
 */
@Composable
fun CreateBottomSheet(
    onDismissRequest: () -> Unit,
    onNewFolder: () -> Unit,
    onNewFile: () -> Unit,
    onAddCloud: () -> Unit,
    onReceive: () -> Unit
) {
    val reduced = ExpressiveMotion.isReducedMotion()
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val items = listOf(
        Triple(stringResource(R.string.receive_action), Icons.AutoMirrored.Outlined.Send, "large") to onReceive,
        Triple(stringResource(R.string.add_cloud), Icons.Outlined.CloudUpload, "archives") to onAddCloud,
        Triple(stringResource(R.string.new_file), Icons.AutoMirrored.Outlined.NoteAdd, "docs") to onNewFile,
        Triple(stringResource(R.string.new_folder), Icons.Outlined.CreateNewFolder, "folder") to onNewFolder
    )

    Popup(
        alignment = Alignment.BottomEnd,
        offset = IntOffset(0, 0),
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
    ) {
        Box(
            modifier = Modifier
                .padding(end = 16.dp, bottom = 94.dp)
                .navigationBarsPadding(),
            contentAlignment = Alignment.BottomEnd
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items.forEachIndexed { idx, (meta, action) ->
                    val (label, icon, category) = meta
                    val delayMs = if (reduced) 0 else (items.size - 1 - idx) * 28
                    AnimatedVisibility(
                        visible = visible,
                        enter = if (reduced) {
                            fadeIn(snap())
                        } else {
                            fadeIn(tween(150, delayMillis = delayMs)) +
                                slideInVertically(
                                    initialOffsetY = { it / 2 },
                                    animationSpec = tween(220, delayMillis = delayMs)
                                ) +
                                scaleIn(initialScale = 0.85f, animationSpec = ExpressiveMotion.SpatialFast)
                        },
                        exit = fadeOut(if (reduced) snap() else tween(120))
                    ) {
                        FabMenuPillItem(
                            title = label,
                            icon = icon,
                            pastel = if (category == "folder") ExpressiveTokens.PastelPeach else ExpressiveTokens.categoryPastel(category),
                            onClick = {
                                onDismissRequest()
                                action()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FabMenuPillItem(
    title: String,
    icon: ImageVector,
    pastel: Color,
    onClick: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val pillShape = dynamicRoundShape(22f, 32f)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .pressScale(pressedScale = 0.95f, interactionSource = interactionSource)
            .shadow(
                elevation = 10.dp,
                shape = pillShape,
                ambientColor = Color.Transparent,
                spotColor = colors.shadow.copy(alpha = 0.26f)
            )
            .clip(pillShape)
            .background(colors.container)
            .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), pillShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(start = 8.dp, end = 18.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CookieIcon(
            icon = icon,
            bgColor = pastel,
            iconTint = ExpressiveTokens.OnPastel,
            size = 38.dp,
            lobes = 8,
            iconModifier = Modifier.expressiveIconMotion("fab_menu_$title")
        )
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = LocalAppFont.current,
            color = colors.text,
            maxLines = 1
        )
    }
}
