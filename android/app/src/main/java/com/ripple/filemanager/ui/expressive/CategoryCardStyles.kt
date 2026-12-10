package com.ripple.filemanager.ui.expressive

import android.graphics.Matrix
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import com.ripple.filemanager.CategoryCardStyle
import com.ripple.filemanager.ui.theme.LocalAppFont

// ---------------------------------------------------------------------------
// Models
// ---------------------------------------------------------------------------

enum class CategoryTier(val height: Dp, val perRow: Int) {
    Large(116.dp, 2),   // Images, Videos
    Small(104.dp, 4),   // Audio, Docs, Apps, Downloads
    Wide(76.dp, 2)      // Archives, Large files
}

data class HomeCategoryItem(
    val id: String,
    val name: String,
    val sizeLabel: String,
    val icon: ImageVector,
    val container: Color,   // main pastel
    val accent: Color,      // darker tone (borders, hard shadow)
    val usage: Float,       // 0f..1f, used by the Usage meter style
    val tier: CategoryTier,
    val filterKey: String = id
)

private val StickerChipBg = Color(0xFFFFF3EE)

private val HomeCategoryItem.isSmall get() = tier == CategoryTier.Small
private val HomeCategoryItem.pad get() = if (isSmall) 10.dp else 14.dp

/**
 * Richer darker accents paired with [ExpressiveTokens.categoryPastel] colors.
 */
fun categoryAccentColor(pastelKey: String): Color = when (pastelKey.lowercase()) {
    "images", "image" -> Color(0xFFB8604A)
    "videos", "video" -> Color(0xFFB05F82)
    "audio", "music" -> Color(0xFF7A5CC0)
    "docs", "doc", "documents" -> Color(0xFF5A8DBF)
    "apps", "apk" -> Color(0xFF6E9A55)
    "downloads", "download" -> Color(0xFF3F9A89)
    "archives", "archive", "zip", "rar", "7z" -> Color(0xFF8B72C4)
    "large", "big" -> Color(0xFFB8923F)
    else -> Color(0xFFB8604A)
}

fun computeCategoryUsageFraction(categoryBytes: Long, totalStorageBytes: Long): Float {
    if (categoryBytes <= 0L || totalStorageBytes <= 0L) return 0f
    return (categoryBytes.toDouble() / totalStorageBytes.toDouble()).toFloat().coerceIn(0f, 1f)
}

// ---------------------------------------------------------------------------
// Expressive Polygon Shapes (compatible with graphics-shapes 1.0.1 / M3 1.3.x)
// ---------------------------------------------------------------------------

private class RoundedPolygonShape(
    private val polygon: RoundedPolygon
) : Shape {
    private val cache = LruCache<Long, Outline>(8)

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: androidx.compose.ui.unit.Density
    ): Outline {
        if (size.width <= 0f || size.height <= 0f) {
            return Outline.Rectangle(Rect.Zero)
        }
        val key = (size.width.toRawBits().toLong() shl 32) or (size.height.toRawBits().toLong() and 0xFFFFFFFFL)
        cache.get(key)?.let { return it }

        val bounds = FloatArray(4)
        polygon.calculateBounds(bounds, approximate = false)
        val bw = (bounds[2] - bounds[0]).coerceAtLeast(0.001f)
        val bh = (bounds[3] - bounds[1]).coerceAtLeast(0.001f)
        val cx = (bounds[0] + bounds[2]) * 0.5f
        val cy = (bounds[1] + bounds[3]) * 0.5f

        val path = polygon.toPath()
        val matrix = Matrix().apply {
            postTranslate(-cx, -cy)
            postScale(size.width / bw, size.height / bh)
            postTranslate(size.width * 0.5f, size.height * 0.5f)
        }
        path.transform(matrix)
        val outline = Outline.Generic(path.asComposePath())
        cache.put(key, outline)
        return outline
    }
}

private val CategoryBlobShapes: List<Shape> by lazy {
    listOf(
        CookieShape(lobes = 9, amplitude = 0.08f),
        RoundedPolygonShape(
            RoundedPolygon.star(
                numVerticesPerRadius = 4,
                innerRadius = 0.58f,
                rounding = CornerRounding(0.42f)
            )
        ),
        CookieShape(lobes = 6, amplitude = 0.09f),
        RoundedPolygonShape(
            RoundedPolygon.star(
                numVerticesPerRadius = 8,
                innerRadius = 0.68f,
                rounding = CornerRounding(0.38f)
            )
        ),
        RoundedPolygonShape(
            RoundedPolygon.star(
                numVerticesPerRadius = 10,
                innerRadius = 0.72f,
                rounding = CornerRounding(0.28f)
            )
        ),
        CookieShape(lobes = 12, amplitude = 0.06f),
        RoundedPolygonShape(
            RoundedPolygon.star(
                numVerticesPerRadius = 5,
                innerRadius = 0.74f,
                rounding = CornerRounding(0.44f)
            )
        ),
        SuperellipseShape(n = 3.2f)
    )
}

// ---------------------------------------------------------------------------
// Shared building blocks
// ---------------------------------------------------------------------------

@Composable
private fun CategoryIconChip(
    item: HomeCategoryItem,
    shape: Shape,
    background: Color,
    tint: Color,
    outlined: Boolean = false
) {
    val s = if (item.isSmall) 32.dp else 44.dp
    val ink = ExpressiveTokens.OnPastel
    Box(
        modifier = Modifier
            .size(s)
            .clip(shape)
            .background(background)
            .then(if (outlined) Modifier.border(2.dp, ink, shape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .size(if (item.isSmall) 17.dp else 22.dp)
                .expressiveIconMotion("category_chip_${item.id}")
        )
    }
}

@Composable
private fun CategoryCardContent(
    item: HomeCategoryItem,
    nameColor: Color,
    subColor: Color,
    icon: (@Composable () -> Unit)?
) {
    val label: @Composable () -> Unit = {
        Column {
            Text(
                text = item.name,
                color = nameColor,
                fontSize = if (item.isSmall) 12.sp else 16.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = LocalAppFont.current,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.sizeLabel,
                color = subColor,
                fontSize = if (item.isSmall) 11.sp else 12.sp,
                fontFamily = LocalAppFont.current,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    if (item.tier == CategoryTier.Wide) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            icon?.invoke()
            label()
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (icon != null) icon() else Spacer(Modifier)
            label()
        }
    }
}

// ---------------------------------------------------------------------------
// Style 1: Folder tab
// ---------------------------------------------------------------------------

@Composable
fun FolderTabCategoryCard(
    item: HomeCategoryItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ink = ExpressiveTokens.OnPastel
    val inkSoft = ink.copy(alpha = 0.78f)
    val r = if (item.isSmall) 18.dp else 24.dp
    val shape = RoundedCornerShape(topStart = 4.dp, topEnd = r, bottomEnd = r, bottomStart = r)
    val interaction = remember { MutableInteractionSource() }

    Box(modifier.pressScale(pressedScale = 0.96f, interactionSource = interaction)) {
        Box(
            Modifier
                .align(Alignment.TopStart)
                .width(if (item.isSmall) 30.dp else 46.dp)
                .height(14.dp)
                .background(item.container, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
        )
        Box(
            Modifier
                .fillMaxSize()
                .padding(top = 10.dp)
                .clip(shape)
                .background(item.container)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    onClick = onClick
                )
                .padding(item.pad)
        ) {
            CategoryCardContent(
                item = item,
                nameColor = ink,
                subColor = inkSoft,
                icon = {
                    CategoryIconChip(
                        item = item,
                        shape = RoundedCornerShape(if (item.isSmall) 11.dp else 14.dp),
                        background = ink,
                        tint = item.container
                    )
                }
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Style 2: Blob badge on a tonal card
// ---------------------------------------------------------------------------

@Composable
fun BlobBadgeCategoryCard(
    item: HomeCategoryItem,
    index: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val isLight = colors.bg.luminance() > 0.5f
    val ink = ExpressiveTokens.OnPastel
    val blob = CategoryBlobShapes[index % CategoryBlobShapes.size]
    val cardShape = RoundedCornerShape(if (item.isSmall) 22.dp else 28.dp)
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier
            .pressScale(pressedScale = 0.96f, interactionSource = interaction)
            .clip(cardShape)
            .background(colors.card)
            .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), cardShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(item.pad)
    ) {
        CategoryCardContent(
            item = item,
            nameColor = if (isLight) colors.text else item.container,
            subColor = colors.muted,
            icon = { CategoryIconChip(item = item, shape = blob, background = item.container, tint = ink) }
        )
    }
}

// ---------------------------------------------------------------------------
// Style 3: Giant watermark icon
// ---------------------------------------------------------------------------

@Composable
fun WatermarkCategoryCard(
    item: HomeCategoryItem,
    index: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ink = ExpressiveTokens.OnPastel
    val inkSoft = ink.copy(alpha = 0.78f)
    val shape = if (index % 2 == 0) {
        RoundedCornerShape(topStart = 30.dp, topEnd = 12.dp, bottomEnd = 30.dp, bottomStart = 12.dp)
    } else {
        RoundedCornerShape(topStart = 12.dp, topEnd = 30.dp, bottomEnd = 12.dp, bottomStart = 30.dp)
    }
    val watermarkSize = when (item.tier) {
        CategoryTier.Small -> 58.dp
        CategoryTier.Wide -> 78.dp
        CategoryTier.Large -> 96.dp
    }
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier
            .pressScale(pressedScale = 0.96f, interactionSource = interaction)
            .clip(shape)
            .background(item.container)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            )
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = ink.copy(alpha = 0.16f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 10.dp, y = 14.dp)
                .size(watermarkSize)
        )
        Box(Modifier.fillMaxSize().padding(item.pad)) {
            CategoryCardContent(
                item = item,
                nameColor = ink,
                subColor = inkSoft,
                icon = if (item.tier == CategoryTier.Wide) null else {
                    { Box(Modifier.size(28.dp, 4.dp).background(ink, RoundedCornerShape(2.dp))) }
                }
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Style 4: Usage meter
// ---------------------------------------------------------------------------

@Composable
fun UsageMeterCategoryCard(
    item: HomeCategoryItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val isLight = colors.bg.luminance() > 0.5f
    val ink = ExpressiveTokens.OnPastel
    val reduced = ExpressiveMotion.isReducedMotion()
    val animatedFill by animateFloatAsState(
        targetValue = item.usage.coerceIn(0.08f, 1f),
        animationSpec = if (reduced) snap() else ExpressiveMotion.SpringSpec,
        label = "category_usage_fill"
    )
    val shape = RoundedCornerShape(if (item.isSmall) 18.dp else 22.dp)
    val borderColor = if (isLight) item.accent.copy(alpha = 0.45f) else item.accent
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier
            .pressScale(pressedScale = 0.96f, interactionSource = interaction)
            .clip(shape)
            .background(colors.card)
            .border(1.dp, borderColor, shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = item.pad, end = item.pad, top = item.pad, bottom = 24.dp)
        ) {
            CategoryCardContent(
                item = item,
                nameColor = if (isLight) colors.text else item.container,
                subColor = if (isLight) colors.muted else colors.text.copy(alpha = 0.78f),
                icon = { CategoryIconChip(item = item, shape = CircleShape, background = item.container, tint = ink) }
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = item.pad, end = item.pad, bottom = 10.dp)
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(colors.insetCard)
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedFill)
                    .background(item.container, CircleShape)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Style 5: Sticker with hard offset shadow
// ---------------------------------------------------------------------------

@Composable
fun StickerCategoryCard(
    item: HomeCategoryItem,
    index: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ink = ExpressiveTokens.OnPastel
    val inkSoft = ink.copy(alpha = 0.78f)
    val shape = RoundedCornerShape(if (item.isSmall) 14.dp else 18.dp)
    val tilt = if (index % 2 == 0) -1.2f else 1.2f
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier
            .pressScale(pressedScale = 0.95f, interactionSource = interaction)
            .graphicsLayer { rotationZ = tilt }
            .padding(end = 4.dp, bottom = 4.dp)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .offset(4.dp, 4.dp)
                .background(item.accent, shape)
        )
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .background(item.container)
                .border(2.dp, ink, shape)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    onClick = onClick
                )
                .padding(if (item.isSmall) 9.dp else 12.dp)
        ) {
            CategoryCardContent(
                item = item,
                nameColor = ink,
                subColor = inkSoft,
                icon = {
                    CategoryIconChip(
                        item = item,
                        shape = RoundedCornerShape(if (item.isSmall) 9.dp else 12.dp),
                        background = StickerChipBg,
                        tint = ink,
                        outlined = true
                    )
                }
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Dispatcher + Grid + Pickers/Previews
// ---------------------------------------------------------------------------

@Composable
fun StyledCategoryCard(
    item: HomeCategoryItem,
    style: CategoryCardStyle,
    index: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    when (style) {
        CategoryCardStyle.CLASSIC -> FolderTabCategoryCard(item, modifier, onClick)
        CategoryCardStyle.FOLDER_TAB -> FolderTabCategoryCard(item, modifier, onClick)
        CategoryCardStyle.BLOB_BADGE -> BlobBadgeCategoryCard(item, index, modifier, onClick)
        CategoryCardStyle.WATERMARK -> WatermarkCategoryCard(item, index, modifier, onClick)
        CategoryCardStyle.USAGE_METER -> UsageMeterCategoryCard(item, modifier, onClick)
        CategoryCardStyle.STICKER -> StickerCategoryCard(item, index, modifier, onClick)
    }
}

/**
 * Ordered bento-tier category grid for the Home page styles,
 * packing items in order into rows of up to 4 columns (Small = 1, Large/Wide = 2).
 */
@Composable
fun CategoryGrid(
    items: List<HomeCategoryItem>,
    style: CategoryCardStyle,
    modifier: Modifier = Modifier,
    onItemClick: (HomeCategoryItem) -> Unit
) {
    val rows = remember(items) {
        val out = mutableListOf<List<IndexedValue<HomeCategoryItem>>>()
        var currentRow = mutableListOf<IndexedValue<HomeCategoryItem>>()
        var currentSpan = 0
        items.withIndex().forEach { indexed ->
            val span = if (indexed.value.tier == CategoryTier.Small) 1 else 2
            if (currentSpan + span > 4 && currentRow.isNotEmpty()) {
                out.add(currentRow)
                currentRow = mutableListOf()
                currentSpan = 0
            }
            currentRow.add(indexed)
            currentSpan += span
            if (currentSpan >= 4) {
                out.add(currentRow)
                currentRow = mutableListOf()
                currentSpan = 0
            }
        }
        if (currentRow.isNotEmpty()) {
            out.add(currentRow)
        }
        out
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { rowItems ->
            val rowHeight = if (rowItems.any { it.value.tier == CategoryTier.Large }) {
                CategoryTier.Large.height
            } else if (rowItems.all { it.value.tier == CategoryTier.Wide }) {
                CategoryTier.Wide.height
            } else {
                CategoryTier.Small.height
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { (index, item) ->
                    val spanWeight = if (item.tier == CategoryTier.Small) 1f else 2f
                    StyledCategoryCard(
                        item = item,
                        style = style,
                        index = index,
                        modifier = Modifier
                            .weight(spanWeight)
                            .height(rowHeight),
                        onClick = { onItemClick(item) }
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryStylePicker(
    selected: CategoryCardStyle,
    onSelect: (CategoryCardStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CategoryCardStyle.entries.forEach { style ->
            FilterChip(
                selected = style == selected,
                onClick = { onSelect(style) },
                label = { Text(style.label, fontFamily = LocalAppFont.current) }
            )
        }
    }
}

/**
 * Miniature preview card for [CategoryCardStyle], rendered inside Appearance settings.
 */
@Composable
fun CategoryCardStylePreview(
    style: CategoryCardStyle,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val isLight = colors.bg.luminance() > 0.5f
    val previewReduced = ExpressiveMotion.isReducedMotion()
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) colors.accent else colors.line.copy(alpha = colors.lineAlpha),
        animationSpec = if (previewReduced) snap() else ExpressiveMotion.EffectsColorSpec,
        label = "cat_preview_border_color"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 1.dp,
        animationSpec = if (previewReduced) snap() else ExpressiveMotion.DpSpringSpec,
        label = "cat_preview_border_width"
    )

    val samplePastel = ExpressiveTokens.categoryPastel("images")
    val sampleAccent = categoryAccentColor("images")
    val ink = ExpressiveTokens.OnPastel
    val outerShape = cornerShape(18f)

    Box(
        modifier = modifier
            .size(width = 88.dp, height = 92.dp)
            .clip(outerShape)
            .background(colors.bg)
            .border(borderWidth, borderColor, outerShape)
            .padding(7.dp),
        contentAlignment = Alignment.Center
    ) {
        when (style) {
            CategoryCardStyle.CLASSIC -> {
                val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 6.dp, bottomStart = 20.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(shape)
                        .background(samplePastel)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(ink),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Image, null, tint = samplePastel, modifier = Modifier.size(13.dp))
                    }
                    Column {
                        Text("Images", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ink, maxLines = 1)
                        Text("415 MB", fontSize = 8.sp, color = ink.copy(alpha = 0.78f), maxLines = 1)
                    }
                }
            }

            CategoryCardStyle.FOLDER_TAB -> {
                val bodyShape = RoundedCornerShape(topStart = 3.dp, topEnd = 13.dp, bottomEnd = 13.dp, bottomStart = 13.dp)
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .width(26.dp)
                            .height(9.dp)
                            .background(samplePastel, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 6.dp)
                            .clip(bodyShape)
                            .background(samplePastel)
                            .padding(7.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(ink),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Image, null, tint = samplePastel, modifier = Modifier.size(12.dp))
                        }
                        Column {
                            Text("Images", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1)
                            Text("415 MB", fontSize = 8.sp, color = ink.copy(alpha = 0.78f), maxLines = 1)
                        }
                    }
                }
            }

            CategoryCardStyle.BLOB_BADGE -> {
                val cardShape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(cardShape)
                        .background(colors.card)
                        .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), cardShape)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CategoryBlobShapes[0])
                            .background(samplePastel),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Image, null, tint = ink, modifier = Modifier.size(12.dp))
                    }
                    Column {
                        Text(
                            "Images",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isLight) colors.text else samplePastel,
                            maxLines = 1
                        )
                        Text("415 MB", fontSize = 8.sp, color = colors.muted, maxLines = 1)
                    }
                }
            }

            CategoryCardStyle.WATERMARK -> {
                val cardShape = RoundedCornerShape(topStart = 18.dp, topEnd = 7.dp, bottomEnd = 18.dp, bottomStart = 7.dp)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(cardShape)
                        .background(samplePastel)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = null,
                        tint = ink.copy(alpha = 0.18f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 6.dp, y = 8.dp)
                            .size(48.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(Modifier.size(16.dp, 3.dp).background(ink, RoundedCornerShape(2.dp)))
                        Column {
                            Text("Images", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1)
                            Text("415 MB", fontSize = 8.sp, color = ink.copy(alpha = 0.78f), maxLines = 1)
                        }
                    }
                }
            }

            CategoryCardStyle.USAGE_METER -> {
                val cardShape = RoundedCornerShape(13.dp)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(cardShape)
                        .background(colors.card)
                        .border(1.dp, sampleAccent, cardShape)
                        .padding(7.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(samplePastel),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Image, null, tint = ink, modifier = Modifier.size(12.dp))
                        }
                        Column {
                            Text(
                                "Images",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isLight) colors.text else samplePastel,
                                maxLines = 1
                            )
                            Text("415 MB", fontSize = 8.sp, color = colors.muted, maxLines = 1)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(colors.insetCard)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(0.62f)
                                .background(samplePastel, CircleShape)
                        )
                    }
                }
            }

            CategoryCardStyle.STICKER -> {
                val cardShape = RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = -1.5f }
                        .padding(end = 3.dp, bottom = 3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset(3.dp, 3.dp)
                            .background(sampleAccent, cardShape)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(cardShape)
                            .background(samplePastel)
                            .border(1.5.dp, ink, cardShape)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(19.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(StickerChipBg)
                                .border(1.2.dp, ink, RoundedCornerShape(5.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Image, null, tint = ink, modifier = Modifier.size(11.dp))
                        }
                        Column {
                            Text("Images", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1)
                            Text("415 MB", fontSize = 8.sp, color = ink.copy(alpha = 0.78f), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
