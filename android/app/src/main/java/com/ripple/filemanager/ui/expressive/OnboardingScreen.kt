package com.ripple.filemanager.ui.expressive

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.Http
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ripple.filemanager.AppAction
import com.ripple.filemanager.AppState
import com.ripple.filemanager.BuildConfig
import com.ripple.filemanager.DarkSurfaceStyle
import com.ripple.filemanager.IconShapeType
import com.ripple.filemanager.R
import com.ripple.filemanager.ThemeMode
import com.ripple.filemanager.haptics.LocalHaptics
import com.ripple.filemanager.ui.theme.LocalAppFont
import com.ripple.filemanager.ui.theme.hsl
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val ONBOARDING_PAGE_COUNT = 7

enum class OnboardingCloudProvider {
    GOOGLE_DRIVE,
    MEGA,
    DROPBOX,
    SMB,
    NEXTCLOUD,
    WEBDAV,
    SFTP,
    FTP
}

@Composable
fun ExpressiveOnboardingScreen(
    state: AppState,
    onAction: (AppAction) -> Unit,
    onConnectProvider: (OnboardingCloudProvider) -> Unit,
    onOpenSettingsAfterOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val reduced = ExpressiveMotion.isReducedMotion()
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_PAGE_COUNT })

    BackHandler(enabled = true) {
        if (pagerState.currentPage > 0) {
            scope.launch {
                pagerState.animateScrollToPage(pagerState.currentPage - 1)
            }
        }
    }

    Surface(
        color = colors.bg,
        contentColor = colors.text,
        modifier = modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            RippleBackground(modifier = Modifier.fillMaxSize())

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Bar: Step Counter + Animated Progress + Persistent Skip Button on every page
                OnboardingTopBar(
                    currentPage = pagerState.currentPage,
                    pageCount = ONBOARDING_PAGE_COUNT,
                    reduced = reduced,
                    onSkip = {
                        haptics.tap()
                        onAction(AppAction.CompleteOnboarding)
                    }
                )

                // Main HorizontalPager across the 7 Expressive pages
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { page ->
                    val offset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                    val pageModifier = if (reduced) {
                        Modifier.fillMaxSize()
                    } else {
                        val absOffset = abs(offset).coerceIn(0f, 1f)
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val scale = 1f - absOffset * 0.04f
                                scaleX = scale
                                scaleY = scale
                                alpha = 1f - absOffset * 0.25f
                            }
                    }

                    when (page) {
                        0 -> OnboardingOverviewPage(pageModifier, reduced)
                        1 -> OnboardingPermissionsPage(state, onAction, pageModifier, reduced)
                        2 -> OnboardingPersonalizePage(state, onAction, pageModifier, reduced)
                        3 -> OnboardingViewersPage(state, onAction, pageModifier, reduced)
                        4 -> OnboardingSecurityPage(state, onAction, pageModifier, reduced)
                        5 -> OnboardingCloudPage(state, onConnectProvider, pageModifier, reduced)
                        else -> OnboardingFinishPage(
                            state = state,
                            onStartExploring = {
                                haptics.tap()
                                onAction(AppAction.CompleteOnboarding)
                            },
                            onOpenSettings = {
                                haptics.tap()
                                onAction(AppAction.CompleteOnboarding)
                                onOpenSettingsAfterOnboarding()
                            },
                            modifier = pageModifier,
                            reduced = reduced
                        )
                    }
                }

                // Bottom Navigation: Back + Dots + Next / Get Started CTA
                OnboardingBottomBar(
                    currentPage = pagerState.currentPage,
                    pageCount = ONBOARDING_PAGE_COUNT,
                    reduced = reduced,
                    onSelectPage = { idx ->
                        haptics.tap()
                        scope.launch { pagerState.animateScrollToPage(idx) }
                    },
                    onBack = {
                        haptics.tap()
                        if (pagerState.currentPage > 0) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        }
                    },
                    onNext = {
                        haptics.tap()
                        if (pagerState.currentPage < ONBOARDING_PAGE_COUNT - 1) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        } else {
                            onAction(AppAction.CompleteOnboarding)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun OnboardingTopBar(
    currentPage: Int,
    pageCount: Int,
    reduced: Boolean,
    onSkip: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val progress by animateFloatAsState(
        targetValue = (currentPage + 1f) / pageCount.toFloat(),
        animationSpec = if (reduced) snap() else ExpressiveMotion.SpringSpec,
        label = "onboarding_progress"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .clip(cornerShape(18f))
                    .background(colors.card)
                    .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), cornerShape(18f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Step ${currentPage + 1} of $pageCount",
                    fontFamily = LocalAppFont.current,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.muted
                )
            }

            val skipInteraction = remember { MutableInteractionSource() }
            val skipShape = cornerShape(20f)
            Box(
                modifier = Modifier
                    .pressScale(pressedScale = 0.94f, interactionSource = skipInteraction)
                    .clip(skipShape)
                    .background(colors.card)
                    .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), skipShape)
                    .clickable(
                        interactionSource = skipInteraction,
                        indication = LocalIndication.current,
                        onClick = onSkip
                    )
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (currentPage == pageCount - 1) "Done" else "Skip",
                    fontFamily = LocalAppFont.current,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(colors.card)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
            )
        }
    }
}

@Composable
private fun OnboardingBottomBar(
    currentPage: Int,
    pageCount: Int,
    reduced: Boolean,
    onSelectPage: (Int) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        AnimatedVisibility(
            visible = currentPage > 0,
            enter = ExpressiveMotion.popEnter(reduced),
            exit = ExpressiveMotion.popExit(reduced)
        ) {
            CookieIconButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                bgColor = colors.card,
                iconTint = colors.text,
                description = "Previous step",
                size = 48.dp,
                iconSize = 20.dp,
                lobes = 8
            )
        }

        if (currentPage == 0) {
            Spacer(modifier = Modifier.width(48.dp))
        }

        // Expressive morphing page dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(pageCount) { idx ->
                val isSelected = idx == currentPage
                val dotW by animateDpAsState(
                    targetValue = if (isSelected) 22.dp else 7.dp,
                    animationSpec = if (reduced) snap() else ExpressiveMotion.DpSpringSpec,
                    label = "onboarding_dot_w"
                )
                val dotColor by animateColorAsState(
                    targetValue = if (isSelected) colors.accent else colors.muted.copy(alpha = 0.35f),
                    animationSpec = if (reduced) snap() else ExpressiveMotion.EffectsColorSpec,
                    label = "onboarding_dot_c"
                )
                Box(
                    modifier = Modifier
                        .height(7.dp)
                        .width(dotW)
                        .clip(CircleShape)
                        .background(dotColor)
                        .clickable { onSelectPage(idx) }
                )
            }
        }

        val nextInteraction = remember { MutableInteractionSource() }
        val isLast = currentPage == pageCount - 1
        Button(
            onClick = onNext,
            interactionSource = nextInteraction,
            shape = cornerShape(24f),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.ink
            ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            modifier = Modifier
                .height(48.dp)
                .pressScale(pressedScale = 0.95f, interactionSource = nextInteraction)
        ) {
            AnimatedContent(
                targetState = isLast,
                transitionSpec = {
                    if (reduced) fadeIn(snap()) togetherWith fadeOut(snap())
                    else fadeIn(ExpressiveMotion.FastTween) togetherWith fadeOut(ExpressiveMotion.FadeTween)
                },
                label = "onboarding_cta_text"
            ) { finalPage ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (finalPage) "Start" else "Next",
                        fontFamily = LocalAppFont.current,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = if (finalPage) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingPageHero(
    icon: ImageVector,
    pastel: Color,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    reduced: Boolean = false
) {
    val colors = ExpressiveTheme.colors
    val heroStyle = remember(title) {
        AmbientMotionSession.pickStyle(
            seedKey = "hero_$title",
            pool = listOf(
                AmbientMotionStyle.SQUARE_BOUNCE,
                AmbientMotionStyle.FLOAT_BOB,
                AmbientMotionStyle.TWINKLE_POP,
                AmbientMotionStyle.GENTLE_WIGGLE
            )
        )
    }
    val pulseTransition = rememberInfiniteTransition(label = "hero_halo_$title")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_scale"
    )
    val haloAlpha by pulseTransition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_alpha"
    )
    val cookieShape = rememberIconShape(lobes = 10, amplitude = 0.08f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(96.dp),
            contentAlignment = Alignment.Center
        ) {
            if (!reduced) {
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .graphicsLayer {
                            scaleX = haloScale
                            scaleY = haloScale
                            alpha = haloAlpha
                        }
                        .clip(cookieShape)
                        .background(pastel)
                )
            }
            // Continuously spinning scalloped backdrop while keeping the foreground glyph upright
            Box(
                modifier = Modifier
                    .size(82.dp)
                    .ambientSpin(durationMillis = 12000)
                    .clip(cookieShape)
                    .background(pastel)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ExpressiveTokens.OnPastel,
                modifier = Modifier
                    .size(38.dp)
                    .expressiveIconMotion("hero_glyph_$title", forcedStyle = heroStyle)
            )
        }

        if (!badgeText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.accent.copy(alpha = 0.16f))
                    .border(1.dp, colors.accent.copy(alpha = 0.35f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = badgeText,
                    fontFamily = LocalAppFont.current,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = title,
            fontFamily = LocalAppFont.current,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            color = colors.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.expressiveTitleMotion("onboarding_hero_$title")
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = subtitle,
            fontFamily = LocalAppFont.current,
            fontSize = 14.sp,
            color = colors.muted,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}

// ---------------------------------------------------------------------------
// Page 1: App Overview
// ---------------------------------------------------------------------------

@Composable
private fun OnboardingOverviewPage(
    modifier: Modifier,
    reduced: Boolean
) {
    val colors = ExpressiveTheme.colors
    val features = remember {
        listOf(
            Triple(
                "Smart & On-Device AI",
                "Find files by type, size, date or natural language, plus sort Downloads cleanly in one tap.",
                Icons.Default.AutoAwesome to ExpressiveTokens.PastelTeal
            ),
            Triple(
                "Private Vault & Lock",
                "Encrypt private photos, videos & folders inside an isolated Vault with fingerprint lock.",
                Icons.Outlined.Lock to ExpressiveTokens.PastelLilac
            ),
            Triple(
                "Built-in Media & Docs",
                "Fast in-app viewers for PDFs, Office docs, code, images, music & floating PIP video player.",
                Icons.Outlined.PlayCircle to ExpressiveTokens.PastelSky
            ),
            Triple(
                "Nearby Share & Clouds",
                "LocalSend Wi-Fi P2P transfers plus Google Drive, Mega, Dropbox, SMB, SFTP, FTP & WebDAV.",
                Icons.Outlined.CloudQueue to ExpressiveTokens.PastelCoral
            )
        )
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OnboardingPageHero(
            icon = Icons.Outlined.FolderOpen,
            pastel = ExpressiveTokens.PastelPeach,
            badgeText = "Ripple Files • v${BuildConfig.VERSION_NAME}",
            title = "Every file, in flow.",
            subtitle = "An expressive Material 3 file manager engineered for speed, privacy, and customization.",
            reduced = reduced
        )

        SectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                features.forEach { (title, desc, iconPastel) ->
                    InnerCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CookieIcon(
                                icon = iconPastel.first,
                                bgColor = iconPastel.second,
                                iconTint = ExpressiveTokens.OnPastel,
                                size = 44.dp,
                                lobes = 8,
                                iconModifier = Modifier.expressiveIconMotion("onboarding_feat_$title")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    fontFamily = LocalAppFont.current,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.text
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = desc,
                                    fontFamily = LocalAppFont.current,
                                    fontSize = 12.5.sp,
                                    color = colors.muted,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Page 2: Permissions
// ---------------------------------------------------------------------------

@Composable
private fun OnboardingPermissionsPage(
    state: AppState,
    onAction: (AppAction) -> Unit,
    modifier: Modifier,
    reduced: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun checkNotificationGranted(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true

    fun checkNearbyGranted(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.NEARBY_WIFI_DEVICES) == PackageManager.PERMISSION_GRANTED
        } else true

    var notifGranted by remember { mutableStateOf(checkNotificationGranted(context)) }
    var nearbyGranted by remember { mutableStateOf(checkNearbyGranted(context)) }
    var resumeTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifGranted = checkNotificationGranted(context)
                nearbyGranted = checkNearbyGranted(context)
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val runtimePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        notifGranted = checkNotificationGranted(context)
        nearbyGranted = checkNearbyGranted(context)
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OnboardingPageHero(
            icon = Icons.Outlined.AdminPanelSettings,
            pastel = ExpressiveTokens.PastelTeal,
            title = "Grant essential access",
            subtitle = "Enable storage, transfer notifications, and nearby discovery—all optional to grant right now.",
            reduced = reduced
        )

        SectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PermissionActionCard(
                    title = "All Files Storage Access",
                    description = "Required to browse folders, edit documents, manage archives, and clean junk files.",
                    icon = Icons.Outlined.FolderSpecial,
                    pastel = ExpressiveTokens.PastelPeach,
                    isGranted = state.hasStoragePermission,
                    actionLabel = "Grant Files Access",
                    onActionClick = { onAction(AppAction.RequestStorageAccess) }
                )

                PermissionActionCard(
                    title = "Notifications",
                    description = "Shows progress for file copies, archive extractions, Organise Downloads, and incoming shares.",
                    icon = Icons.Outlined.Notifications,
                    pastel = ExpressiveTokens.PastelSky,
                    isGranted = notifGranted,
                    actionLabel = "Allow Notifications",
                    onActionClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            runtimePermLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                        }
                    }
                )

                PermissionActionCard(
                    title = "Nearby Wi-Fi Devices",
                    description = "Discovers phones and PCs on your Wi-Fi for high-speed LocalSend P2P transfers.",
                    icon = Icons.Outlined.Wifi,
                    pastel = ExpressiveTokens.PastelSage,
                    isGranted = nearbyGranted,
                    actionLabel = "Allow Nearby Wi-Fi",
                    onActionClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            runtimePermLauncher.launch(arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES))
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun PermissionActionCard(
    title: String,
    description: String,
    icon: ImageVector,
    pastel: Color,
    isGranted: Boolean,
    actionLabel: String,
    onActionClick: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    InnerCard(contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CookieIcon(
                    icon = icon,
                    bgColor = pastel,
                    iconTint = ExpressiveTokens.OnPastel,
                    size = 42.dp,
                    lobes = 8,
                    iconModifier = Modifier.expressiveIconMotion("onboarding_perm_$title")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontFamily = LocalAppFont.current,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.text
                    )
                    Text(
                        text = description,
                        fontFamily = LocalAppFont.current,
                        fontSize = 12.sp,
                        color = colors.muted,
                        lineHeight = 16.sp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (isGranted) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ExpressiveTokens.PastelSage)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = ExpressiveTokens.OnPastel,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Granted",
                            fontFamily = LocalAppFont.current,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ExpressiveTokens.OnPastel
                        )
                    }
                } else {
                    val btnInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = onActionClick,
                        interactionSource = btnInteraction,
                        shape = cornerShape(18f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.ink
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .pressScale(pressedScale = 0.94f, interactionSource = btnInteraction)
                    ) {
                        Text(
                            text = actionLabel,
                            fontFamily = LocalAppFont.current,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Page 3: Theme, DPI & Font Personalization
// ---------------------------------------------------------------------------

@Composable
private fun OnboardingPersonalizePage(
    state: AppState,
    onAction: (AppAction) -> Unit,
    modifier: Modifier,
    reduced: Boolean
) {
    val colors = ExpressiveTheme.colors

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OnboardingPageHero(
            icon = Icons.Outlined.Palette,
            pastel = ExpressiveTokens.PastelRose,
            title = "Make it truly yours",
            subtitle = "Adjust display scale (DPI), theme colors, typography, and Expressive icon shapes live.",
            reduced = reduced
        )

        // Theme Mode & Dynamic Wallpaper Accent
        SectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Theme & Colors",
                    fontFamily = LocalAppFont.current,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple(ThemeMode.SYSTEM, stringResource(R.string.theme_system), Icons.Outlined.BrightnessAuto),
                        Triple(ThemeMode.LIGHT, stringResource(R.string.theme_light), Icons.Outlined.LightMode),
                        Triple(ThemeMode.DARK, stringResource(R.string.theme_dark), Icons.Outlined.DarkMode),
                        Triple(ThemeMode.PURE_BLACK, stringResource(R.string.theme_pure_black), Icons.Outlined.DarkMode)
                    ).forEach { (mode, label, icon) ->
                        ExpressiveChip(
                            label = label,
                            icon = icon,
                            selected = state.themeMode == mode,
                            onClick = { onAction(AppAction.SetThemeMode(mode)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dynamic_color_label),
                            fontFamily = LocalAppFont.current,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.text
                        )
                        Text(
                            text = stringResource(R.string.use_system_theme_color),
                            fontFamily = LocalAppFont.current,
                            fontSize = 11.5.sp,
                            color = colors.muted
                        )
                    }
                    ExpressiveSwitch(
                        checked = state.useDynamicSystemTheme,
                        onCheckedChange = { onAction(AppAction.SetDynamicSystemTheme(it)) }
                    )
                }

                // Accent swatches (tapping switches dynamic off & applies custom hue cleanly)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val presets = listOf(14f, 262f, 178f, 44f, 340f, 104f)
                    presets.forEachIndexed { idx, hue ->
                        val color = hsl(hue, 65f, 66f)
                        val isActive = abs(state.themeHue - hue) < 1f && !state.useDynamicSystemTheme
                        val cookieShape = rememberIconShape(lobes = 8, amplitude = 0.08f)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .ambientSpin(durationMillis = 10000 + (idx * 900), reverse = idx % 2 == 1)
                                .clip(cookieShape)
                                .background(if (state.useDynamicSystemTheme) color.copy(alpha = 0.42f) else color)
                                .clickable { onAction(AppAction.SetThemeHue(hue)) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Expressive animations quick switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Playful animations",
                            fontFamily = LocalAppFont.current,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.text
                        )
                        Text(
                            text = "Lively icon motion, spinning shapes & transitions",
                            fontFamily = LocalAppFont.current,
                            fontSize = 11.5.sp,
                            color = colors.muted
                        )
                    }
                    ExpressiveSwitch(
                        checked = state.animationsEnabled,
                        onCheckedChange = { onAction(AppAction.SetAnimationsEnabled(it)) }
                    )
                }
            }
        }

        // Display Scale (DPI) & Font Style
        SectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Display Scale (DPI)",
                        fontFamily = LocalAppFont.current,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.text
                    )
                    Text(
                        text = "${(state.uiScale * 100f).roundToInt()}%",
                        fontFamily = LocalAppFont.current,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent
                    )
                }

                ExpressiveSlider(
                    value = state.uiScale,
                    onValueChange = {
                        val stepped = ((it * 20f).roundToInt() / 20f).coerceIn(0.8f, 1.3f)
                        if (stepped != state.uiScale) onAction(AppAction.SetUiScale(stepped))
                    },
                    valueRange = 0.8f..1.3f,
                    steps = 9
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0.85f to "Compact", 1.0f to "Default", 1.15f to "Large").forEach { (preset, label) ->
                        ExpressiveChip(
                            label = "$label (${(preset * 100).roundToInt()}%)",
                            selected = abs(state.uiScale - preset) < 0.02f,
                            onClick = { onAction(AppAction.SetUiScale(preset)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.line.copy(alpha = colors.lineAlpha))
                )

                Text(
                    text = "Font Style",
                    fontFamily = LocalAppFont.current,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Outfit", "System", "Skyline Ledger", "Roboto", "Google Sans", "Poppins").forEach { font ->
                        ExpressiveChip(
                            label = font,
                            selected = state.fontStyle == font,
                            onClick = { onAction(AppAction.SetFontStyle(font)) }
                        )
                    }
                }

                Text(
                    text = "Icon Shape",
                    fontFamily = LocalAppFont.current,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(
                        IconShapeType.COOKIE to "Cookie",
                        IconShapeType.CIRCLE to "Circle",
                        IconShapeType.ROUNDED_SQUARE to "Rounded",
                        IconShapeType.IOS to "iOS",
                        IconShapeType.ONE_UI to "One UI"
                    ).forEach { (shapeType, label) ->
                        val isSelected = state.iconShapeSetting == shapeType
                        val shape = remember(shapeType) { IconShapes.canonical(shapeType, lobes = 8, amplitude = 0.08f) }
                        val interaction = remember { MutableInteractionSource() }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .pressScale(pressedScale = 0.92f, interactionSource = interaction)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null
                                ) {
                                    onAction(AppAction.SetIconShape(shapeType))
                                }
                        ) {
                            val shapeMotionMod = when (shapeType) {
                                IconShapeType.CIRCLE -> Modifier.ambientSpin(durationMillis = 6500)
                                IconShapeType.COOKIE -> Modifier.ambientSpin(durationMillis = 9000, reverse = true)
                                IconShapeType.ROUNDED_SQUARE -> Modifier.expressiveIconMotion(
                                    seedKey = "onboarding_shape_square",
                                    forcedStyle = AmbientMotionStyle.SQUARE_BOUNCE
                                )
                                IconShapeType.IOS -> Modifier.expressiveIconMotion(
                                    seedKey = "onboarding_shape_ios",
                                    forcedStyle = AmbientMotionStyle.PULSE_BREATHE
                                )
                                else -> Modifier.expressiveIconMotion(
                                    seedKey = "onboarding_shape_other",
                                    forcedStyle = AmbientMotionStyle.FLOAT_BOB
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .then(shapeMotionMod)
                                    .clip(shape)
                                    .background(if (isSelected) colors.accent else colors.card)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) colors.accent else colors.line.copy(alpha = colors.lineAlpha),
                                        shape = shape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FolderOpen,
                                    contentDescription = label,
                                    tint = if (isSelected) colors.ink else colors.muted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = label,
                                fontFamily = LocalAppFont.current,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) colors.text else colors.muted
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Page 4: Built-in Viewers & Players
// ---------------------------------------------------------------------------

@Composable
private fun OnboardingViewersPage(
    state: AppState,
    onAction: (AppAction) -> Unit,
    modifier: Modifier,
    reduced: Boolean
) {
    val colors = ExpressiveTheme.colors
    val viewerCategories = listOf(
        Triple("Text/PDF", "Text, Code & PDF Viewer", "Open .pdf, .txt, .md, .docx & code files cleanly") to (Icons.Outlined.Description to state.viewerTextPdf),
        Triple("Image", "Image Viewer", "Full-resolution gallery zoom with quick share & EXIF") to (Icons.Outlined.Image to state.viewerImage),
        Triple("Video", "Video Player (LibVLC)", "Hardware playback, subtitles, gestures & floating PiP") to (Icons.Outlined.PlayCircle to state.viewerVideo),
        Triple("Music", "Music & Audio Player", "Seamless mini-player & full-screen artwork player") to (Icons.Outlined.MusicNote to state.viewerMusic)
    )

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OnboardingPageHero(
            icon = Icons.Outlined.Visibility,
            pastel = ExpressiveTokens.PastelSky,
            title = "Built-in viewers & players",
            subtitle = "Choose whether files open inside Ripple's built-in viewers or your device default apps.",
            reduced = reduced
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val allBuiltIn = state.viewerTextPdf == "In-app" &&
                state.viewerImage == "In-app" &&
                state.viewerVideo == "In-app" &&
                state.viewerMusic == "In-app"
            ExpressiveChip(
                label = "Use all In-app",
                icon = Icons.Default.Check,
                selected = allBuiltIn,
                onClick = {
                    listOf("Text/PDF", "Image", "Video", "Music").forEach { cat ->
                        onAction(AppAction.SetViewerPreference(cat, "In-app"))
                    }
                },
                modifier = Modifier.weight(1f)
            )
            ExpressiveChip(
                label = "Use all Device default",
                selected = !allBuiltIn &&
                    state.viewerTextPdf == "Device default" &&
                    state.viewerImage == "Device default" &&
                    state.viewerVideo == "Device default" &&
                    state.viewerMusic == "Device default",
                onClick = {
                    listOf("Text/PDF", "Image", "Video", "Music").forEach { cat ->
                        onAction(AppAction.SetViewerPreference(cat, "Device default"))
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }

        SectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                viewerCategories.forEach { (meta, iconPref) ->
                    val (catKey, title, desc) = meta
                    val (icon, currentPref) = iconPref
                    val isBuiltIn = currentPref != "Device default"
                    InnerCard(contentPadding = PaddingValues(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CookieIcon(
                                    icon = icon,
                                    bgColor = if (isBuiltIn) colors.accent else colors.card,
                                    iconTint = if (isBuiltIn) colors.ink else colors.muted,
                                    size = 40.dp,
                                    lobes = 8,
                                    iconModifier = Modifier.expressiveIconMotion("onboarding_viewer_$catKey")
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        fontFamily = LocalAppFont.current,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.text
                                    )
                                    Text(
                                        text = desc,
                                        fontFamily = LocalAppFont.current,
                                        fontSize = 12.sp,
                                        color = colors.muted
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("In-app", "Device default").forEach { option ->
                                    val active = if (option == "In-app") isBuiltIn else !isBuiltIn
                                    ExpressiveChip(
                                        label = option,
                                        selected = active,
                                        onClick = { onAction(AppAction.SetViewerPreference(catKey, option)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Page 5: Security & Privacy
// ---------------------------------------------------------------------------

@Composable
private fun OnboardingSecurityPage(
    state: AppState,
    onAction: (AppAction) -> Unit,
    modifier: Modifier,
    reduced: Boolean
) {
    val colors = ExpressiveTheme.colors
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("sift_prefs", Context.MODE_PRIVATE) }

    var hasCustomPassword by remember {
        mutableStateOf(prefs.getString("lock_password_hash", null) != null)
    }
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var biometricEnabled by remember { mutableStateOf(prefs.getBoolean("lock_biometric_enabled", false)) }

    val biometricAvailable = remember(context) {
        val status = BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.BIOMETRIC_STRONG
        )
        status == BiometricManager.BIOMETRIC_SUCCESS
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.insetCard,
        unfocusedContainerColor = colors.insetCard,
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.line.copy(alpha = colors.lineAlpha),
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text
    )

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OnboardingPageHero(
            icon = Icons.Outlined.Security,
            pastel = ExpressiveTokens.PastelLilac,
            badgeText = if (hasCustomPassword) "Custom lock active" else "Default PIN: 0000",
            title = "Security & Vault lock",
            subtitle = "Protect your private Vault and locked files with a custom password and fingerprint access.",
            reduced = reduced
        )

        SectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (hasCustomPassword) "Update Vault & Lock Password" else "Create Your Vault Password",
                    fontFamily = LocalAppFont.current,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text
                )

                val vis = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation()
                val eyeIcon: @Composable () -> Unit = {
                    IconButton(onClick = { showPasswords = !showPasswords }) {
                        Icon(
                            imageVector = if (showPasswords) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "Toggle password visibility",
                            tint = colors.muted
                        )
                    }
                }

                if (hasCustomPassword) {
                    OutlinedTextField(
                        value = oldPassword,
                        onValueChange = { oldPassword = it; localError = null },
                        label = { Text(stringResource(R.string.old_password_label), fontFamily = LocalAppFont.current) },
                        singleLine = true,
                        visualTransformation = vis,
                        trailingIcon = eyeIcon,
                        shape = cornerShape(18f),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; localError = null },
                    label = { Text(stringResource(R.string.set_new_password_label), fontFamily = LocalAppFont.current) },
                    singleLine = true,
                    visualTransformation = vis,
                    trailingIcon = if (!hasCustomPassword) eyeIcon else null,
                    shape = cornerShape(18f),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; localError = null },
                    label = { Text("Confirm password", fontFamily = LocalAppFont.current) },
                    singleLine = true,
                    visualTransformation = vis,
                    shape = cornerShape(18f),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                val shownError = localError ?: state.securitySettingsErrorMessage
                AnimatedVisibility(
                    visible = !shownError.isNullOrBlank(),
                    enter = ExpressiveMotion.expandFadeEnter(reduced),
                    exit = ExpressiveMotion.shrinkFadeExit(reduced)
                ) {
                    Text(
                        text = shownError.orEmpty(),
                        fontFamily = LocalAppFont.current,
                        fontSize = 12.sp,
                        color = Color(0xFFE57373)
                    )
                }

                val saveInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        when {
                            hasCustomPassword && oldPassword.isBlank() ->
                                localError = "Enter your current password first"
                            newPassword.length < 4 ->
                                localError = "Use at least 4 characters for your password"
                            newPassword != confirmPassword ->
                                localError = "Passwords do not match"
                            else -> {
                                val old = if (hasCustomPassword) oldPassword else "0000"
                                onAction(AppAction.UpdateGlobalPassword(old, newPassword))
                                hasCustomPassword = true
                                oldPassword = ""
                                newPassword = ""
                                confirmPassword = ""
                                localError = null
                            }
                        }
                    },
                    interactionSource = saveInteraction,
                    shape = cornerShape(22f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.ink
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .pressScale(pressedScale = 0.96f, interactionSource = saveInteraction)
                ) {
                    Text(
                        text = if (hasCustomPassword) "Update Password" else "Save Password",
                        fontFamily = LocalAppFont.current,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.line.copy(alpha = colors.lineAlpha))
                )

                // Biometric switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CookieIcon(
                            icon = Icons.Outlined.Fingerprint,
                            bgColor = ExpressiveTokens.PastelPeach,
                            iconTint = ExpressiveTokens.OnPastel,
                            size = 38.dp,
                            lobes = 8,
                            iconModifier = Modifier.expressiveIconMotion(
                                seedKey = "onboarding_fingerprint",
                                forcedStyle = AmbientMotionStyle.PULSE_BREATHE
                            )
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.enable_fingerprint_access),
                                fontFamily = LocalAppFont.current,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.text
                            )
                            Text(
                                text = if (biometricAvailable) "Unlock Vault & locked files with biometrics" else "Biometric hardware not enrolled on this device",
                                fontFamily = LocalAppFont.current,
                                fontSize = 11.5.sp,
                                color = colors.muted
                            )
                        }
                    }
                    ExpressiveSwitch(
                        checked = biometricEnabled,
                        enabled = biometricAvailable || biometricEnabled,
                        onCheckedChange = {
                            biometricEnabled = it
                            prefs.edit().putBoolean("lock_biometric_enabled", it).apply()
                            onAction(AppAction.SetBiometricEnabled(it))
                        }
                    )
                }

                // Always show Vault toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show Vault in navigation",
                            fontFamily = LocalAppFont.current,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.text
                        )
                        Text(
                            text = "Hide anytime for stealth mode (long-press '+' to reveal)",
                            fontFamily = LocalAppFont.current,
                            fontSize = 11.5.sp,
                            color = colors.muted
                        )
                    }
                    ExpressiveSwitch(
                        checked = state.isVaultAlwaysShown,
                        onCheckedChange = { onAction(AppAction.SetVaultAlwaysShown(it)) }
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Page 6: Cloud & Network Storage
// ---------------------------------------------------------------------------

private data class OnboardingCloudCardData(
    val provider: OnboardingCloudProvider,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val category: String,
    val isConnected: Boolean
)

@Composable
private fun OnboardingCloudPage(
    state: AppState,
    onConnectProvider: (OnboardingCloudProvider) -> Unit,
    modifier: Modifier,
    reduced: Boolean
) {
    val colors = ExpressiveTheme.colors
    val providers = listOf(
        OnboardingCloudCardData(OnboardingCloudProvider.SMB, "SMB / Samba", "Auto-scans LAN + remote IP", Icons.Outlined.Dns, "large", state.smbState.savedConnections.isNotEmpty()),
        OnboardingCloudCardData(OnboardingCloudProvider.GOOGLE_DRIVE, "Google Drive", "Cloud files & shared drives", Icons.Outlined.Cloud, "images", state.isGoogleDriveAuthenticated),
        OnboardingCloudCardData(OnboardingCloudProvider.MEGA, "Mega", "Encrypted cloud storage", Icons.Outlined.Cloud, "archives", state.isMegaAuthenticated),
        OnboardingCloudCardData(OnboardingCloudProvider.DROPBOX, "Dropbox", "Cloud sync folders", Icons.Outlined.Cloud, "videos", state.isDropboxAuthenticated),
        OnboardingCloudCardData(OnboardingCloudProvider.NEXTCLOUD, "Nextcloud", "Self-hosted cloud", Icons.Outlined.CloudSync, "downloads", state.webDavState.savedConnections.any { it.isNextcloud }),
        OnboardingCloudCardData(OnboardingCloudProvider.WEBDAV, "WebDAV", "HTTP/HTTPS servers", Icons.Outlined.Http, "docs", state.webDavState.savedConnections.any { !it.isNextcloud }),
        OnboardingCloudCardData(OnboardingCloudProvider.SFTP, "SFTP", "SSH encrypted servers", Icons.Outlined.Security, "apps", state.sftpState.savedConnections.isNotEmpty()),
        OnboardingCloudCardData(OnboardingCloudProvider.FTP, "FTP", "Local or remote FTP hosts", Icons.Outlined.FolderShared, "audio", state.ftpState.savedConnections.isNotEmpty())
    )

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OnboardingPageHero(
            icon = Icons.Outlined.CloudQueue,
            pastel = ExpressiveTokens.PastelSand,
            title = "Cloud & network drives",
            subtitle = "Connect your NAS, self-hosted server, or cloud accounts—tap any card to link now or anytime later.",
            reduced = reduced
        )

        SectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                providers.chunked(2).forEach { rowProviders ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowProviders.forEach { item ->
                            val interaction = remember { MutableInteractionSource() }
                            val shape = cornerShape(18f)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .pressScale(pressedScale = 0.95f, interactionSource = interaction)
                                    .clip(shape)
                                    .background(colors.insetCard)
                                    .border(
                                        width = if (item.isConnected) 1.5.dp else 1.dp,
                                        color = if (item.isConnected) colors.accent else colors.line.copy(alpha = colors.lineAlpha),
                                        shape = shape
                                    )
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = LocalIndication.current
                                    ) { onConnectProvider(item.provider) }
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CookieIcon(
                                        icon = item.icon,
                                        bgColor = ExpressiveTokens.categoryPastel(item.category),
                                        iconTint = ExpressiveTokens.OnPastel,
                                        size = 38.dp,
                                        lobes = 8,
                                        iconModifier = Modifier.expressiveIconMotion("onboarding_cloud_${item.provider.name}")
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (item.isConnected) ExpressiveTokens.PastelSage else colors.card)
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = if (item.isConnected) "Linked" else "Add",
                                            fontFamily = LocalAppFont.current,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (item.isConnected) ExpressiveTokens.OnPastel else colors.accent
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = item.title,
                                        fontFamily = LocalAppFont.current,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.subtitle,
                                        fontFamily = LocalAppFont.current,
                                        fontSize = 11.sp,
                                        color = colors.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Page 7: Welcome & More Customizations in Settings
// ---------------------------------------------------------------------------

@Composable
private fun OnboardingFinishPage(
    state: AppState,
    onStartExploring: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier,
    reduced: Boolean
) {
    val colors = ExpressiveTheme.colors
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("sift_prefs", Context.MODE_PRIVATE) }
    val hasCustomPwd = prefs.getString("lock_password_hash", null) != null

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OnboardingPageHero(
            icon = Icons.Outlined.Celebration,
            pastel = ExpressiveTokens.PastelSage,
            badgeText = "Setup Complete",
            title = "Welcome to Ripple Files!",
            subtitle = "Your file manager is personalized and ready. Even more Expressive options wait inside Settings.",
            reduced = reduced
        )

        // Setup Summary Card
        SectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Your Current Setup",
                    fontFamily = LocalAppFont.current,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text
                )
                SummaryRow("Files Access", if (state.hasStoragePermission) "Granted" else "Skipped (grant in Browse)")
                SummaryRow("Look & Scale", "${state.themeMode.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }} • ${state.fontStyle} • ${(state.uiScale * 100).roundToInt()}%")
                SummaryRow("Vault Lock", if (hasCustomPwd) "Custom password set" else "Default PIN (0000)")
                SummaryRow("Built-in Viewers", listOf(state.viewerTextPdf, state.viewerImage, state.viewerVideo, state.viewerMusic).count { it != "Device default" }.let { "$it of 4 in-app" })
            }
        }

        // Settings Customization Callout
        SectionContainer {
            InnerCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CookieIcon(
                        icon = Icons.Outlined.Settings,
                        bgColor = ExpressiveTokens.PastelPeach,
                        iconTint = ExpressiveTokens.OnPastel,
                        size = 46.dp,
                        lobes = 10,
                        iconModifier = Modifier.ambientSpin(durationMillis = 8000)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Explore More in Settings",
                            fontFamily = LocalAppFont.current,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.text
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Customize 6 Home Category Card styles, 8 Folder Container styles, 5 Search Bar styles, corner roundness, haptics, auto Downloads organiser rules, and Bin retention.",
                            fontFamily = LocalAppFont.current,
                            fontSize = 12.sp,
                            color = colors.muted,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val primaryInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = onStartExploring,
                interactionSource = primaryInteraction,
                shape = cornerShape(24f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.ink
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .pressScale(pressedScale = 0.96f, interactionSource = primaryInteraction)
            ) {
                Text(
                    text = "Start Exploring Files",
                    fontFamily = LocalAppFont.current,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            val secondaryInteraction = remember { MutableInteractionSource() }
            OutlinedButton(
                onClick = onOpenSettings,
                interactionSource = secondaryInteraction,
                shape = cornerShape(24f),
                border = BorderStroke(1.dp, colors.line.copy(alpha = colors.lineAlpha)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .pressScale(pressedScale = 0.96f, interactionSource = secondaryInteraction)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = null,
                    tint = colors.text,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Open Settings for More Customization",
                    fontFamily = LocalAppFont.current,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    val colors = ExpressiveTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cornerShape(12f))
            .background(colors.insetCard)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = LocalAppFont.current,
            fontSize = 13.sp,
            color = colors.muted
        )
        Text(
            text = value,
            fontFamily = LocalAppFont.current,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.text
        )
    }
}
