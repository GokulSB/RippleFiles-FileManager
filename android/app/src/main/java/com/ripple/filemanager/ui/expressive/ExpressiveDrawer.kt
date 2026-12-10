package com.ripple.filemanager.ui.expressive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ripple.filemanager.AppAction
import com.ripple.filemanager.AppState
import com.ripple.filemanager.R
import com.ripple.filemanager.ui.appGradientBackground

/**
 * Expressive Drawer:
 * - 86% width (max 340dp), bg colour + glow
 * - Top-right ✕ cookie button
 * - Brand card (accent cookie folder icon, "Ripple Files", "Every file, in flow.")
 * - Connections card that expands to horizontally scrolling chips (GDrive, Mega, Dropbox, Nextcloud, WebDAV, SFTP, FTP, SMB)
 * - Cards: Storage cleaner, Settings, About (cookie icon + label + chevron)
 */
@Composable
fun ExpressiveDrawerContent(
    state: AppState,
    onAction: (AppAction) -> Unit,
    onCloseDrawer: () -> Unit,
    onShowAbout: () -> Unit,
    onConnectGoogleDrive: () -> Unit,
    onConnectMega: () -> Unit,
    onConnectDropbox: () -> Unit,
    onConnectNextcloud: () -> Unit,
    onConnectWebDav: () -> Unit,
    onConnectSftp: () -> Unit,
    onConnectFtp: () -> Unit,
    onConnectSmb: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    var connectionsExpanded by remember { mutableStateOf(false) }
    val shapeScale = (LocalCornerRoundness.current * 2).coerceIn(0f, 2f)
    val drawerShape = RoundedCornerShape(topEnd = (40f * cornerScale(1)).dp, bottomEnd = (40f * cornerScale(2)).dp)

    ModalDrawerSheet(
        drawerContainerColor = Color.Transparent,
        drawerContentColor = colors.text,
        drawerShape = drawerShape,
        modifier = modifier
            .fillMaxHeight()
            .widthIn(max = 340.dp)
            .fillMaxWidth(0.86f)
            .clip(drawerShape)
            .appGradientBackground()
            .border(
                1.dp,
                colors.line.copy(alpha = colors.lineAlpha),
                drawerShape
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top-right ✕ cookie button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                CookieIconButton(
                    onClick = onCloseDrawer,
                    icon = Icons.Default.Close,
                    bgColor = colors.card,
                    description = "Close drawer",
                    iconTint = colors.text,
                    size = 48.dp,
                    lobes = 8
                )
            }

            // Brand Card
            Card(
                shape = RoundedCornerShape(
                    topStart = (36f * cornerScale(0)).dp,
                    topEnd = (36f * cornerScale(1)).dp,
                    bottomEnd = (36f * cornerScale(2)).dp,
                    bottomStart = (12f * cornerScale(3)).dp
                ),
                colors = CardDefaults.cardColors(containerColor = colors.card),
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.line.copy(alpha = colors.lineAlpha)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CookieIcon(
                        icon = Icons.Outlined.Folder,
                        bgColor = colors.accent,
                        iconTint = colors.ink,
                        size = 60.dp,
                        lobes = 10
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = state.customAppName.ifBlank { "Ripple Files" },
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                            color = colors.text
                        )
                        Text(
                            text = "Every file, in flow.",
                            fontSize = 14.sp,
                            color = colors.muted
                        )
                    }
                }
            }

            // Connections Card (expandable to horizontally scrolling chips)
            val reduced = ExpressiveMotion.isReducedMotion()
            val rotation by animateFloatAsState(
                targetValue = if (connectionsExpanded) 180f else 0f,
                animationSpec = if (reduced) snap() else ExpressiveMotion.SpatialDefault,
                label = "chevron_rot"
            )

            Card(
                shape = cornerShape(30f),
                colors = CardDefaults.cardColors(containerColor = colors.card),
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.line.copy(alpha = colors.lineAlpha)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { connectionsExpanded = !connectionsExpanded }
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CookieIcon(
                                icon = Icons.Outlined.CloudSync,
                                bgColor = ExpressiveTokens.PastelTeal,
                                size = 52.dp,
                                lobes = 8
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.connections_content_desc),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.text
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = colors.muted,
                            modifier = Modifier.rotate(rotation)
                        )
                    }

                    AnimatedVisibility(
                        visible = connectionsExpanded,
                        enter = ExpressiveMotion.expandFadeEnter(reduced),
                        exit = ExpressiveMotion.shrinkFadeExit(reduced)
                    ) {
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DrawerConnectionChip("GDrive", onConnectGoogleDrive)
                                DrawerConnectionChip("Mega", onConnectMega)
                                DrawerConnectionChip("Dropbox", onConnectDropbox)
                                DrawerConnectionChip("Nextcloud", onConnectNextcloud)
                                DrawerConnectionChip("WebDAV", onConnectWebDav)
                                DrawerConnectionChip("SFTP", onConnectSftp)
                                DrawerConnectionChip("FTP", onConnectFtp)
                                DrawerConnectionChip("SMB", onConnectSmb)
                            }
                        }
                    }
                }
            }

            // Cards: Vault, Storage cleaner, Settings, About
            if (state.isVaultVisible) {
                DrawerActionCard(
                    title = "Vault",
                    subtitle = "Secure offline storage",
                    icon = Icons.Outlined.Security,
                    category = "apps",
                    onClick = {
                        onAction(AppAction.SetShowVaultScreen(true))
                        onCloseDrawer()
                    }
                )
            }

            DrawerActionCard(
                title = stringResource(R.string.storage_cleaner_nav),
                subtitle = "Free up device space",
                icon = Icons.Outlined.CleaningServices,
                category = "docs",
                onClick = {
                    onAction(AppAction.SetCleanerScreenVisible(true))
                    onCloseDrawer()
                }
            )

            DrawerActionCard(
                title = stringResource(R.string.settings_nav),
                subtitle = stringResource(R.string.settings_appearance_desc),
                icon = Icons.Outlined.Settings,
                category = "archives",
                onClick = {
                    onAction(AppAction.SetShowSettingsScreen(true))
                    onCloseDrawer()
                }
            )

            DrawerActionCard(
                title = stringResource(R.string.about_nav),
                subtitle = stringResource(R.string.settings_about_desc),
                icon = Icons.Outlined.Info,
                category = "large",
                onClick = {
                    onShowAbout()
                    onCloseDrawer()
                }
            )
        }
    }
}

@Composable
private fun DrawerConnectionChip(
    name: String,
    onClick: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val chipShape = cornerShape(20f)
    Box(
        modifier = Modifier
            .pressScale(pressedScale = 0.94f, interactionSource = interactionSource)
            .clip(chipShape)
            .background(colors.insetCard)
            .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), chipShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            text = name,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.text
        )
    }
}

@Composable
private fun DrawerActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    category: String,
    onClick: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val pastel = ExpressiveTokens.categoryPastel(category)
    val interactionSource = remember { MutableInteractionSource() }

    Card(
        shape = cornerShape(30f),
        colors = CardDefaults.cardColors(containerColor = colors.card),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.line.copy(alpha = colors.lineAlpha)),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(pressedScale = 0.97f, interactionSource = interactionSource)
            .clip(cornerShape(30f))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CookieIcon(
                icon = icon,
                bgColor = pastel,
                size = 52.dp,
                lobes = cookieLobesForName(title),
                iconModifier = Modifier.expressiveIconMotion("drawer_card_$title")
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.text
                )
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = colors.muted
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.muted
            )
        }
    }
}
