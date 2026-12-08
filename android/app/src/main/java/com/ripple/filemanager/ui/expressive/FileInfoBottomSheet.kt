package com.ripple.filemanager.ui.expressive

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ripple.filemanager.FileDetails
import com.ripple.filemanager.FileItem
import com.ripple.filemanager.ui.theme.LocalAppFont

/**
 * Expressive bottom sheet for file/folder details and primary actions (Share / Rename / Delete).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileInfoBottomSheet(
    file: FileItem,
    fileDetails: FileDetails?,
    onDismissRequest: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onToggleHide: () -> Unit = {},
    onToggleLock: () -> Unit = {},
    onOpenWith: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = ExpressiveTheme.colors

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = colors.container,
        shape = RoundedCornerShape(topStart = (44f * cornerScale(0)).dp, topEnd = (44f * cornerScale(1)).dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.container)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Grab handle centered at top
            Box(
                modifier = Modifier
                    .padding(top = 4.dp, bottom = 12.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.muted.copy(alpha = 0.4f))
            )

            // Header: cookie icon chip, bold name + subtitle, round close button
            val isFolderItem = file.type == "folder" || fileDetails?.isFolder == true
            val headerSubtitle = listOfNotNull(
                if (isFolderItem) "Folder" else file.type.replaceFirstChar { it.uppercase() },
                fileDetails?.size
            ).joinToString(" · ")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CookieIcon(
                    icon = if (isFolderItem) Icons.Outlined.Folder else Icons.Outlined.Description,
                    bgColor = if (isFolderItem) com.ripple.filemanager.ui.getFolderAccent(file.name) else colors.accent,
                    size = 60.dp,
                    lobes = cookieLobesForName(file.name)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.name,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = LocalAppFont.current,
                        letterSpacing = (-0.4).sp,
                        color = colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (headerSubtitle.isNotEmpty()) {
                        Text(
                            text = headerSubtitle,
                            fontSize = 14.sp,
                            fontFamily = LocalAppFont.current,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                CookieIconButton(
                    onClick = onDismissRequest,
                    icon = Icons.Default.Close,
                    bgColor = colors.card,
                    iconTint = colors.text,
                    description = "Close",
                    size = 48.dp,
                    lobes = 8,
                    shape = roundShape()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Primary actions grid (Open with / Share / Rename / Lock or Unlock / Hide or Unhide / Delete)
            val isHidden = file.name.startsWith(".")
            val actions = buildList {
                if (onOpenWith != null) {
                    add(
                        SheetActionItem(
                            title = "Open with",
                            icon = Icons.AutoMirrored.Outlined.OpenInNew,
                            iconTint = colors.text,
                            labelColor = colors.text,
                            onClick = onOpenWith
                        )
                    )
                }
                add(
                    SheetActionItem(
                        title = "Share",
                        icon = Icons.Outlined.Share,
                        iconTint = colors.text,
                        labelColor = colors.text,
                        onClick = onShare
                    )
                )
                add(
                    SheetActionItem(
                        title = "Rename",
                        icon = Icons.Outlined.Edit,
                        iconTint = colors.text,
                        labelColor = colors.text,
                        onClick = onRename
                    )
                )
                add(
                    SheetActionItem(
                        title = if (file.isLocked) "Unlock" else "Lock",
                        icon = if (file.isLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                        iconTint = if (file.isLocked) colors.accent else colors.text,
                        labelColor = if (file.isLocked) colors.accent else colors.text,
                        onClick = onToggleLock
                    )
                )
                add(
                    SheetActionItem(
                        title = if (isHidden) "Unhide" else "Hide",
                        icon = if (isHidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        iconTint = colors.text,
                        labelColor = colors.text,
                        onClick = onToggleHide
                    )
                )
                add(
                    SheetActionItem(
                        title = "Delete",
                        icon = Icons.Outlined.Delete,
                        iconTint = colors.accent,
                        labelColor = colors.accent,
                        onClick = onDelete
                    )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                actions.chunked(3).forEachIndexed { rowIndex, rowActions ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowActions.forEachIndexed { colIndex, act ->
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                ActionTileItem(
                                    title = act.title,
                                    icon = act.icon,
                                    iconTint = act.iconTint,
                                    labelColor = act.labelColor,
                                    isDestructive = act.title == "Delete",
                                    tileIndex = rowIndex * 3 + colIndex,
                                    onClick = act.onClick
                                )
                            }
                        }
                        repeat(3 - rowActions.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Stat rows (Type, Size, Items, Modified, Owner) inside an InnerCard
            val sheetReduced = ExpressiveMotion.isReducedMotion()
            InnerCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .animateContentSize(
                        animationSpec = if (sheetReduced) snap() else ExpressiveMotion.IntSizeSpringSpec
                    ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                shape = RoundedCornerShape(
                    topStart = (32f * cornerScale(0)).dp,
                    topEnd = (32f * cornerScale(1)).dp,
                    bottomEnd = (12f * cornerScale(2)).dp,
                    bottomStart = (12f * cornerScale(3)).dp
                )
            ) {
                if (fileDetails == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = colors.accent,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Loading details...",
                            fontSize = 13.sp,
                            fontFamily = LocalAppFont.current,
                            color = colors.muted
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val stats = listOfNotNull(
                            "Type" to if (file.type == "folder" || fileDetails.isFolder) "Folder" else (file.type.replaceFirstChar { it.uppercase() }),
                            "Size" to fileDetails.size,
                            fileDetails.itemCount?.let { "Items" to it.toString() },
                            "Modified" to fileDetails.changed,
                            "Owner" to fileDetails.owner,
                            fileDetails.format?.let { "Format" to it },
                            fileDetails.resolution?.let { "Resolution" to it },
                            fileDetails.duration?.let { "Duration" to it }
                        )

                        stats.forEachIndexed { index, (label, value) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = LocalAppFont.current,
                                    color = colors.muted
                                )
                                Text(
                                    text = value,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = LocalAppFont.current,
                                    color = colors.text,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.padding(start = 16.dp)
                                )
                            }
                            if (index < stats.size - 1) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(colors.line.copy(alpha = colors.lineAlpha * 0.6f))
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Path row inside its own InnerCard (allows wrapping so long paths are never clipped)
            InnerCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                shape = RoundedCornerShape(
                    topStart = (12f * cornerScale(0)).dp,
                    topEnd = (12f * cornerScale(1)).dp,
                    bottomEnd = (32f * cornerScale(2)).dp,
                    bottomStart = (32f * cornerScale(3)).dp
                )
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Location",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted
                    )
                    Text(
                        text = fileDetails?.path ?: file.path,
                        fontSize = 13.sp,
                        fontFamily = LocalAppFont.current,
                        color = colors.text,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

private data class SheetActionItem(
    val title: String,
    val icon: ImageVector,
    val iconTint: Color,
    val labelColor: Color,
    val onClick: () -> Unit
)

@Composable
private fun ActionTileItem(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    labelColor: Color,
    isDestructive: Boolean,
    tileIndex: Int,
    onClick: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val sTS = cornerScale(0)
    val sTE = cornerScale(1)
    val sBE = cornerScale(2)
    val sBS = cornerScale(3)
    val tileShape = when (tileIndex % 6) {
        0 -> RoundedCornerShape(topStart = (32f * sTS).dp, topEnd = (12f * sTE).dp, bottomEnd = (12f * sBE).dp, bottomStart = (12f * sBS).dp)
        2 -> RoundedCornerShape(topStart = (12f * sTS).dp, topEnd = (32f * sTE).dp, bottomEnd = (12f * sBE).dp, bottomStart = (12f * sBS).dp)
        3 -> RoundedCornerShape(topStart = (12f * sTS).dp, topEnd = (12f * sTE).dp, bottomEnd = (12f * sBE).dp, bottomStart = (32f * sBS).dp)
        5 -> RoundedCornerShape(topStart = (12f * sTS).dp, topEnd = (12f * sTE).dp, bottomEnd = (32f * sBE).dp, bottomStart = (12f * sBS).dp)
        else -> RoundedCornerShape(topStart = (12f * sTS).dp, topEnd = (12f * sTE).dp, bottomEnd = (12f * sBE).dp, bottomStart = (12f * sBS).dp)
    }

    val interactionSource = remember { MutableInteractionSource() }
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp)
            .pressScale(pressedScale = 0.94f, interactionSource = interactionSource)
            .clip(tileShape)
            .background(if (isDestructive) colors.accent.copy(alpha = 0.16f) else colors.card)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = LocalAppFont.current,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
