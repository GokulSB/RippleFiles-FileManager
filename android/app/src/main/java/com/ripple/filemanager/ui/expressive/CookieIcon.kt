package com.ripple.filemanager.ui.expressive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Icon inside a container styled with the active icon shape filled with a category pastel.
 * Glyph is ~46% of container size with dark on-color.
 */
@Composable
fun CookieIcon(
    icon: ImageVector,
    bgColor: Color,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
    iconTint: Color = ExpressiveTokens.OnPastel,
    size: Dp = 44.dp,
    lobes: Int = 8,
    shape: Shape? = null
) {
    val cornerRoundness = LocalCornerRoundness.current
    val activeShape = shape ?: rememberIconShape(lobes = lobes, cornerRoundness = cornerRoundness)
    Box(
        modifier = modifier
            .size(size)
            .clip(activeShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier
                .size(size * 0.48f)
                .then(iconModifier)
        )
    }
}

/**
 * Clickable icon button styled with a container whose corner roundness dynamically
 * responds to [LocalCornerRoundness] and accessibility description.
 */
@Composable
fun CookieIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    bgColor: Color,
    description: String,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
    iconTint: Color = ExpressiveTokens.OnPastel,
    size: Dp = 44.dp,
    iconSize: Dp = size * 0.48f,
    lobes: Int = 8,
    shape: Shape? = null
) {
    val cornerRoundness = LocalCornerRoundness.current
    val maxRadius = size.value / 2f
    val baseRadius = size.value / 3.2f
    val dynamicRadius = (baseRadius * (cornerRoundness * 2f)).coerceIn(0f, maxRadius)
    val dynamicShape = RoundedCornerShape(dynamicRadius.dp)
    val activeShape = shape ?: dynamicShape
    val interactionSource = remember { MutableInteractionSource() }
    val colors = ExpressiveTheme.colors
    val showSurfaceBorder = bgColor == colors.container || bgColor == colors.card || bgColor == colors.insetCard
    Box(
        modifier = modifier
            .size(size)
            .pressScale(pressedScale = 0.94f, interactionSource = interactionSource)
            .clip(activeShape)
            .background(bgColor)
            .then(
                if (showSurfaceBorder) Modifier.border(1.dp, colors.line.copy(alpha = colors.lineAlpha), activeShape)
                else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = iconTint,
            modifier = Modifier
                .size(iconSize)
                .then(iconModifier)
        )
    }
}
