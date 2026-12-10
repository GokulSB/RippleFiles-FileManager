package com.ripple.filemanager.ui

import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.scaleOut
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.with
import androidx.compose.animation.togetherWith
import com.ripple.filemanager.FileItem
import com.ripple.filemanager.FileDetails
import com.ripple.filemanager.isCloudPath


import androidx.compose.animation.core.*
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect


import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ripple.filemanager.AppAction
import com.ripple.filemanager.AppState
import com.ripple.filemanager.ThemeMode
import com.ripple.filemanager.SortMode
import com.ripple.filemanager.ui.expressive.*
import com.ripple.filemanager.ui.theme.SiftTheme
import com.ripple.filemanager.ui.theme.JetBrainsMonoFamily
import com.ripple.filemanager.ui.theme.ManropeFontFamily
import com.ripple.filemanager.ui.theme.OutfitFontFamily
import com.ripple.filemanager.ui.theme.LocalAppFont
import com.ripple.filemanager.ui.theme.SkylineColors
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import android.os.Environment
import java.io.File
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.services.drive.DriveScopes
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.sp
import com.ripple.filemanager.ui.theme.PoppinsFontFamily
import kotlinx.coroutines.launch
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.ripple.filemanager.R

@Composable
fun getDynamicCornerShape(defaultRadius: Float, cornerRoundness: Float): RoundedCornerShape {
    return RoundedCornerShape((defaultRadius * (cornerRoundness * 2)).coerceIn(0f, 100f).dp)
}

@androidx.compose.runtime.Immutable
data class FlyingDelete(
    val id: String,
    val startRect: androidx.compose.ui.geometry.Rect,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val file: FileItem
)

@Composable
fun SiftApp(
    state: AppState,
    onActionOrig: (AppAction) -> Unit,
    snackbarHostState: androidx.compose.material3.SnackbarHostState,
    windowWidthSizeClass: androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
) {
    val isWideScreen = windowWidthSizeClass != WindowWidthSizeClass.Compact

    val haptics = com.ripple.filemanager.haptics.rememberHapticsController { state.haptics }
    androidx.compose.runtime.CompositionLocalProvider(
        com.ripple.filemanager.haptics.LocalHaptics provides haptics,
        LocalIconShapeType provides state.activeIconShape
    ) {
        val onAction: (AppAction) -> Unit = androidx.compose.runtime.remember(haptics, onActionOrig) { { action ->
            when (action) {
                is AppAction.DeleteSelectedFiles,
                is AppAction.PermanentlyDeleteTrashFiles,
                is AppAction.DeleteSelectedCleanerFiles -> haptics.delete()
                is AppAction.SetClipboard,
                is AppAction.PasteClipboard -> haptics.copyPaste()
                is AppAction.OpenFileViewer,
                is AppAction.PlayAudio -> haptics.fileOpen()
                is AppAction.SetShowSettingsScreen,
                is AppAction.SetShowVaultScreen,
                is AppAction.ToggleHapticsMaster,
                is AppAction.ToggleHapticsOption,
                is AppAction.SetRecycleBinSettings -> haptics.settingsToggle()
                is AppAction.SetCleanerScreenVisible,
                is AppAction.SetCleanerCategory,
                is AppAction.SelectAllCleanerFiles,
                is AppAction.ClearCleanerSelection -> haptics.cleaner()
                is AppAction.CreateFolder,
                is AppAction.CreateFile -> haptics.fab()
                is AppAction.Reload,
                is AppAction.LoadFileDetails,
                is AppAction.AuthSuccess,
                is AppAction.SetGoogleDriveAuthStatus,
                is AppAction.SetMegaAuthStatus,
                is AppAction.SetDropboxAuthStatus,
                is AppAction.AutoRequestAccess -> {}
                else -> haptics.tap()
            }
            onActionOrig(action)
        } }

    BackHandler(enabled = state.isSelectionMode) {
        onAction(AppAction.ClearSelection)
    }

    val isDark = when (state.themeMode) {
        com.ripple.filemanager.ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
        com.ripple.filemanager.ThemeMode.DARK,
        com.ripple.filemanager.ThemeMode.PURE_BLACK -> true
        com.ripple.filemanager.ThemeMode.LIGHT,
        com.ripple.filemanager.ThemeMode.PURE_WHITE -> false
    }

    SiftTheme(
        darkTheme = isDark,
        themeMode = state.themeMode,
        darkSurfaceStyle = state.darkSurfaceStyle,
        dynamicColor = state.useDynamicSystemTheme,
        customHue = state.themeHue,
        lightnessOffset = state.themeLightnessOffset,
        fontStyle = state.fontStyle,
        textDecorations = state.textDecorations,
        mainTextScale = state.mainTextScale,
        subTextScale = state.subTextScale,
        invertText = state.invertText,
        cornerRoundness = state.cornerRoundness,
        cornerCustomEnabled = state.cornerCustomEnabled,
        cornerTopStart = state.cornerTopStart,
        cornerTopEnd = state.cornerTopEnd,
        cornerBottomEnd = state.cornerBottomEnd,
        cornerBottomStart = state.cornerBottomStart,
        uiScale = state.uiScale,
        folderIconShape = state.folderIconShape,
        gridCardScale = state.gridCardScale,
        folderContainerStyle = state.folderContainerStyle,
        searchBarStyle = state.searchBarStyle,
        categoryCardStyle = state.categoryCardStyle,
        storageCardStyle = state.storageCardStyle,
        storageCardMetric = state.storageCardMetric,
        animationsEnabled = state.animationsEnabled,
        searchAllStorage = state.searchAllStorage,
        onToggleSearchScope = { onAction(AppAction.SetSearchAllStorage(it)) },
        onAiCommand = { command -> onAction(AppAction.RunAiSearch(command)) },
        iconShape = state.activeIconShape
    ) {
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
        val drawerScope = rememberCoroutineScope()
        var showAboutScreen by remember { mutableStateOf(false) }
        var returnToCleanerOnCategoryBack by remember { mutableStateOf(false) }

        var trashIconCenter by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        var trashPulse by remember { mutableStateOf(false) }
        if (state.showMegaPopup) {
            if (state.isMegaAuthenticated) {
                ExpressiveConfirmationSheet(
                    title = "Log out of Mega?",
                    subtitle = state.megaAccountEmail ?: "Connected account",
                    confirmLabel = stringResource(R.string.logout_action),
                    cancelLabel = stringResource(R.string.cancel),
                    onConfirm = {
                        onAction(AppAction.SetMegaAuthStatus(false, null, null))
                        onAction(AppAction.SetShowMegaPopup(false))
                        if (state.location.startsWith("mega")) {
                            onAction(AppAction.SetLocation(android.os.Environment.getExternalStorageDirectory().absolutePath))
                        }
                    },
                    onDismissRequest = {
                        onAction(AppAction.SetShowMegaPopup(false))
                    }
                )
            } else {
                CloudLoginBottomSheet(
                    providerName = "Mega",
                    providerIcon = Icons.Outlined.Cloud,
                    providerCategory = "archives",
                    errorMessage = state.megaLoginError,
                    registerUrl = "https://mega.io/register",
                    recoveryUrl = "https://mega.io/recovery",
                    onLogin = { email, password ->
                        onAction(AppAction.SetMegaAuthStatus(true, email, password))
                    },
                    onDismissRequest = {
                        onAction(AppAction.SetShowMegaPopup(false))
                    }
                )
            }
        }

        if (state.authRequestReason != null && state.authRequestPath != null) {
            AuthDialog(
                reason = state.authRequestReason,
                itemName = state.authRequestFolderName ?: state.authRequestPath?.substringAfterLast('/'),
                errorMessage = state.authErrorMessage,
                onDismiss = { onAction(AppAction.CancelAuth) },
                onConfirm = { password -> 
                    onAction(AppAction.AuthSuccess(
                        reason = state.authRequestReason,
                        path = state.authRequestPath,
                        fileId = state.authRequestFileId,
                        folderName = state.authRequestFolderName,
                        password = password
                    ))
                },
                onShowToast = { onAction(AppAction.ShowToast(it)) }
            )
        }

        val isAppReducedMotion = com.ripple.filemanager.ui.expressive.ExpressiveMotion.isReducedMotion()
        val modalEnter = if (isAppReducedMotion) {
            fadeIn(androidx.compose.animation.core.snap())
        } else {
            slideInVertically(animationSpec = androidx.compose.animation.core.tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { (it * 0.08f).toInt() } +
            fadeIn(animationSpec = androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        }
        val modalExit = if (isAppReducedMotion) {
            fadeOut(androidx.compose.animation.core.snap())
        } else {
            slideOutVertically(animationSpec = androidx.compose.animation.core.tween(180, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { (it * 0.08f).toInt() } +
            fadeOut(animationSpec = androidx.compose.animation.core.tween(150, easing = androidx.compose.animation.core.LinearEasing))
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = state.hasSeenOnboarding,
            drawerContent = {
                DrawerContent(
                    state = state,
                    onAction = onAction,
                    cornerRoundness = state.cornerRoundness,
                    onCloseDrawer = { drawerScope.launch { drawerState.close() } },
                    onShowAbout = { showAboutScreen = true }
                )
            }
        ) {
        Surface(
            color = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors.bg,
            contentColor = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxSize()
        ) {
            // Hoisted stable background layer drawn once behind navigation (never recomposed or animated during screen transitions)
            com.ripple.filemanager.ui.expressive.RippleBackground(modifier = Modifier.fillMaxSize())

            val currentScreen = when {
                showAboutScreen -> "about"
                state.showThemingStudio -> "theming_studio"
                state.showSettingsScreen -> "settings"
                state.showTrashScreen -> "trash"
                state.showCleanerScreen -> "cleaner"
                state.showVaultScreen -> "vault"
                else -> state.location
            }
            val isModalScreen = currentScreen in setOf("cleaner", "trash", "settings", "theming_studio", "about", "vault")

            if (isWideScreen) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Sidebar(
                        currentLocation = state.location,
                        cornerRoundness = state.cornerRoundness,
                        onLocationSelected = { 
                            onAction(AppAction.SetLocation(it))
                            if (it == "drive" && !state.isGoogleDriveAuthenticated && !state.isMegaAuthenticated && !state.isDropboxAuthenticated) {
                                onAction(AppAction.SetErrorMessage("Sign in to a cloud server in the menu first."))
                            }
                        },
                        modifier = Modifier.width(280.dp)
                    )
                    MainContent(
                        state = state,
                        onAction = onAction,
                        snackbarHostState = snackbarHostState,
                        onDrawerOpen = { drawerScope.launch { drawerState.open() } },
                        returnToCleanerOnCategoryBack = returnToCleanerOnCategoryBack,
                        onResetReturnToCleaner = { returnToCleanerOnCategoryBack = false },
                        showAboutScreen = showAboutScreen,
                        onCloseAbout = { showAboutScreen = false },
                        onSetReturnToCleaner = { returnToCleanerOnCategoryBack = it },
                        modifier = Modifier.weight(1f)
                    )
                    if (state.selectedFiles.isNotEmpty()) {
                        val file = state.files.find { it.id == state.selectedFiles.first() }
                        DetailsPane(
                            file = file,
                            cornerRoundness = state.cornerRoundness,
                            onClose = { onAction(AppAction.ClearSelection) },
                            modifier = Modifier.width(320.dp).background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f))
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    MainContent(
                        state = state,
                        onAction = onAction,
                        snackbarHostState = snackbarHostState,
                        onDrawerOpen = { drawerScope.launch { drawerState.open() } },
                        returnToCleanerOnCategoryBack = returnToCleanerOnCategoryBack,
                        onResetReturnToCleaner = { returnToCleanerOnCategoryBack = false },
                        showAboutScreen = showAboutScreen,
                        onCloseAbout = { showAboutScreen = false },
                        onSetReturnToCleaner = { returnToCleanerOnCategoryBack = it },
                        modifier = Modifier.fillMaxSize()
                    )
                    var fabMenuExpanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                    var showCreateFolderDialog by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                    var showCreateFileDialog by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                    var showCleanerIntroDialog by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

                    androidx.activity.compose.BackHandler(enabled = fabMenuExpanded) {
                        fabMenuExpanded = false
                    }

                    val animEnabled = android.animation.ValueAnimator.getDurationScale() > 0f

                    val scrimAlpha by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (fabMenuExpanded && !isModalScreen) 0.35f else 0f,
                        animationSpec = if (animEnabled) androidx.compose.animation.core.tween(if (fabMenuExpanded) 180 else 150) else androidx.compose.animation.core.snap(),
                        label = "scrim_alpha"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = scrimAlpha }
                            .background(androidx.compose.ui.graphics.Color.Black)
                            .then(
                                if (fabMenuExpanded && !isModalScreen) {
                                    Modifier.clickable(
                                        indication = null,
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                    ) { fabMenuExpanded = false }
                                } else {
                                    Modifier
                                }
                            )
                    )

                    if (!state.isSelectionMode && !isModalScreen) {
                          val navBottom = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                          val hasClipboardItems = state.clipboardPaths.isNotEmpty()
                          
                          // Menu and Small FABs (Absolute Positioned above the Bottom Row)
                          Box(
                              modifier = Modifier
                                  .align(Alignment.BottomEnd)
                                  .padding(end = 24.dp, bottom = navBottom + 24.dp + 68.dp + 16.dp)
                          ) {
                              val actions = kotlinx.collections.immutable.persistentListOf(
                                  FabMenuAction("New folder", Icons.Default.CreateNewFolder) { showCreateFolderDialog = true; fabMenuExpanded = false }
                              )
                              Column(
                                  horizontalAlignment = Alignment.End,
                                  verticalArrangement = Arrangement.spacedBy(12.dp),
                                  modifier = Modifier.align(Alignment.BottomEnd)
                              ) {
                                  actions.reversed().forEachIndexed { index, action ->
                                      val delay = if (fabMenuExpanded && animEnabled) index * 40 else 0
                                      androidx.compose.animation.AnimatedVisibility(
                                          visible = fabMenuExpanded,
                                          enter = if (animEnabled) {
                                              androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180, delayMillis = delay)) +
                                              androidx.compose.animation.scaleIn(
                                                  initialScale = 0.6f,
                                                  animationSpec = androidx.compose.animation.core.spring(
                                                      dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                                      stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                                                  )
                                              ) +
                                              androidx.compose.animation.slideInVertically(
                                                  initialOffsetY = { it / 2 },
                                                  animationSpec = androidx.compose.animation.core.tween(200, delayMillis = delay, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                                              )
                                          } else {
                                              androidx.compose.animation.fadeIn(androidx.compose.animation.core.snap())
                                          },
                                          exit = if (animEnabled) {
                                              androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) + androidx.compose.animation.scaleOut(targetScale = 0.6f, animationSpec = androidx.compose.animation.core.tween(150))
                                          } else {
                                              androidx.compose.animation.fadeOut(androidx.compose.animation.core.snap())
                                          }
                                      ) {
                                          Surface(
                                              color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                              shape = getDynamicCornerShape(50f, state.cornerRoundness),
                                              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                              onClick = action.onClick
                                          ) {
                                              Row(
                                                  verticalAlignment = Alignment.CenterVertically,
                                                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                  modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                              ) {
                                                  Icon(
                                                      action.icon,
                                                      contentDescription = action.label,
                                                      tint = MaterialTheme.colorScheme.primary,
                                                      modifier = Modifier.size(20.dp)
                                                  )
                                                  Text(
                                                      text = action.label,
                                                      color = MaterialTheme.colorScheme.onSurface,
                                                      fontFamily = PoppinsFontFamily,
                                                      fontSize = 14.sp
                                                  )
                                              }
                                          }
                                      }
                                  }
                              }
                          }
                          

                            
                            if (showCreateFolderDialog) {
                                var folderName by remember { mutableStateOf("") }
                                com.ripple.filemanager.ui.GradientAlertDialog(
                                    onDismissRequest = { showCreateFolderDialog = false },
                                    title = { com.ripple.filemanager.ui.MonoLabel("NEW FOLDER", color = com.ripple.filemanager.ui.theme.SkylineColors.Amber, fontSize = 14) },
                                    text = {
                                        OutlinedTextField(
                                            value = folderName,
                                            onValueChange = { folderName = it },
                                            label = { Text(stringResource(R.string.folder_name_label)) },
                                            singleLine = true,
                                            shape = getDynamicCornerShape(12f, state.cornerRoundness)
                                        )
                                    },
                                    confirmButton = {
                                        TextButton(
                                            onClick = {
                                                if (folderName.isNotBlank()) {
                                                    onAction(AppAction.CreateFolder(folderName))
                                                }
                                                showCreateFolderDialog = false
                                            }
                                        ) {
                                            Text(stringResource(R.string.save_action), color = com.ripple.filemanager.ui.theme.SkylineColors.Amber)
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { haptics.tap(); showCreateFolderDialog = false }) {
                                            Text(stringResource(R.string.cancel), color = com.ripple.filemanager.ui.theme.SkylineColors.TextDim)
                                        }
                                    },
                                    containerColor = com.ripple.filemanager.ui.theme.SkylineColors.Surface,
                                    shape = getDynamicCornerShape(12f, state.cornerRoundness)
                                )
                            }
                            
                            if (showCreateFileDialog) {
                                var fileName by remember { mutableStateOf("") }
                                com.ripple.filemanager.ui.GradientAlertDialog(
                                    onDismissRequest = { showCreateFileDialog = false },
                                    title = { com.ripple.filemanager.ui.MonoLabel("NEW FILE", color = com.ripple.filemanager.ui.theme.SkylineColors.Amber, fontSize = 14) },
                                    text = {
                                        OutlinedTextField(
                                            value = fileName,
                                            onValueChange = { fileName = it },
                                            label = { Text(stringResource(R.string.file_name_label)) },
                                            singleLine = true,
                                            shape = getDynamicCornerShape(12f, state.cornerRoundness)
                                        )
                                    },
                                    confirmButton = {
                                        TextButton(
                                            onClick = {
                                                if (fileName.isNotBlank()) {
                                                    onAction(AppAction.CreateFile(fileName))
                                                }
                                                showCreateFileDialog = false
                                            }
                                        ) {
                                            Text(stringResource(R.string.save_action), color = com.ripple.filemanager.ui.theme.SkylineColors.Amber)
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { haptics.tap(); showCreateFileDialog = false }) {
                                            Text(stringResource(R.string.cancel), color = com.ripple.filemanager.ui.theme.SkylineColors.TextDim)
                                        }
                                    },
                                    containerColor = com.ripple.filemanager.ui.theme.SkylineColors.Surface,
                                    shape = getDynamicCornerShape(12f, state.cornerRoundness)
                                )
                            }
                        } // end if (!state.isSelectionMode)
                    } // end MainContent Box
            }




            if (state.showBatchRenameDialog) {
                val selectedItems = state.files.filter { state.selectedFiles.contains(it.id) }.sortedBy { it.name }
                val selectedFilesList = selectedItems.map { it.name }
                val firstFile = state.files.find { it.id == state.selectedFiles.firstOrNull() }
                val initialName = firstFile?.name?.substringBeforeLast(".") ?: ""
                val initialExt = if (firstFile?.name?.contains(".") == true) firstFile.name.substringAfterLast(".") else ""
                BatchRenameDialog(
                    initialBaseName = initialName,
                    initialExtension = initialExt,
                    selectedFileNames = selectedFilesList,
                    cornerRoundness = state.cornerRoundness,
                    onDismiss = { onAction(AppAction.SetShowBatchRenameDialog(false)) },
                    onRename = { base, ext, pad, start, isPrefix, style ->
                        onAction(AppAction.BatchRenameFiles(base, ext, pad, start, isPrefix, style))
                    },
                    onRenameMapped = { newNames ->
                        val pairs = selectedItems.zip(newNames).map { (item, newName) -> item.path to newName }
                        onAction(AppAction.BatchRenameMapped(pairs))
                    }
                )
            }

            var lastViewingFile by remember { mutableStateOf<FileItem?>(null) }
            LaunchedEffect(state.viewingFile) {
                if (state.viewingFile != null) lastViewingFile = state.viewingFile
            }
            AnimatedVisibility(
                visible = state.viewingFile != null,
                enter = modalEnter,
                exit = modalExit
            ) {
                val activeViewingFile = state.viewingFile ?: lastViewingFile
                if (activeViewingFile != null) {
                    val currentViewing = activeViewingFile
                    if (com.ripple.filemanager.archive.ArchiveUtils.isArchiveFile(currentViewing)) {
                        androidx.compose.runtime.LaunchedEffect(currentViewing) {
                            onAction(AppAction.CloseFileViewer)
                            onAction(AppAction.OpenArchive(currentViewing))
                        }
                    } else if (currentViewing.type == "image") {
                        val isCloud = isCloudPath(currentViewing.path) || state.location.startsWith("drive") || state.location.startsWith("mega") || state.location.startsWith("dropbox") || state.location.startsWith("smb_") || state.location.startsWith("ftp_") || state.location.startsWith("sftp_") || state.location.startsWith("webdav_") || state.location.startsWith("nextcloud_")
                        val baseImages = if (isCloud) listOf(currentViewing) else state.files.filter { it.type == "image" }
                        val imageFiles = if (baseImages.none { it.id == currentViewing.id }) listOf(currentViewing) + baseImages else baseImages
                        val initialIndex = imageFiles.indexOfFirst { it.id == currentViewing.id }.coerceAtLeast(0)
                        ImageViewerScreen(
                            files = imageFiles,
                            initialIndex = initialIndex,
                            cornerRoundness = state.cornerRoundness,
                            onAction = onAction,
                            onClose = { onAction(AppAction.CloseFileViewer) },
                            onDeleteClick = { file -> 
                                onAction(AppAction.ClearSelection)
                                onAction(AppAction.ToggleSelection(file.id))
                                onAction(AppAction.DeleteSelectedFiles)
                            },
                            onNavigateToFolder = { path ->
                                onAction(AppAction.SetLocation(path))
                            }
                        )
                    } else {
                        val isDocument = currentViewing.name.endsWith(".pdf", true) ||
                                         currentViewing.name.endsWith(".docx", true) ||
                                         currentViewing.name.endsWith(".doc", true) ||
                                         currentViewing.name.endsWith(".txt", true) ||
                                         currentViewing.name.endsWith(".json", true) ||
                                         currentViewing.name.endsWith(".md", true) ||
                                         currentViewing.name.endsWith(".xml", true) ||
                                         currentViewing.name.endsWith(".html", true) ||
                                         currentViewing.name.endsWith(".htm", true) ||
                                         currentViewing.name.endsWith(".csv", true) ||
                                         currentViewing.name.endsWith(".log", true) ||
                                         currentViewing.type == "doc" ||
                                         currentViewing.type == "document" ||
                                         listOf(".kt", ".java", ".py", ".js", ".ts", ".css", ".sh", ".yaml", ".yml", ".properties", ".conf", ".ini").any { currentViewing.name.endsWith(it, true) }
                        if (isDocument) {
                            DocumentViewerScreen(
                                fileItem = currentViewing,
                                onClose = { onAction(AppAction.CloseFileViewer) },
                                onAction = onAction,
                                cornerRoundness = state.cornerRoundness
                            )
                        } else {
                            FileViewerScreen(
                                fileItem = currentViewing,
                                onClose = { onAction(AppAction.CloseFileViewer) },
                                cornerRoundness = state.cornerRoundness
                            )
                        }
                    }
                }
            }

        }
    }

    } // end ModalNavigationDrawer
}

    } // end CompositionLocalProvider

@Composable
fun DrawerContent(
    state: AppState,
    onAction: (AppAction) -> Unit,
    cornerRoundness: Float,
    onCloseDrawer: () -> Unit,
    onShowAbout: () -> Unit = {}
) {
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var showGDrivePopup by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showDropboxPopup by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showSmbConnections by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showFtpConnections by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showSftpConnections by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showWebDavConnections by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var showNextcloudConnections by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    
    val launchDrivePicker = rememberDrivePickerLauncher { success, pickedIds ->
        showGDrivePopup = false
        if (success && !pickedIds.isNullOrEmpty()) {
            pickedIds.let { onAction(AppAction.SetDrivePickedIds(it)) }
            onCloseDrawer()
            onAction(AppAction.Reload)
        }
    }

    val googleSignInLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = com.google.android.gms.auth.api.signin.GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(com.google.android.gms.common.api.ApiException::class.java)
            if (account?.email != null) {
                val email = account.email!!
                onAction(AppAction.SetGoogleDriveAuthStatus(true, email))
                onCloseDrawer()
                onAction(AppAction.SwitchToStorage("drive_$email", "drive:$email"))
            }
        } catch (e: Exception) {
            onAction(AppAction.SetErrorMessage("Google Login Failed: ${e.message}"))
            showGDrivePopup = false
        }
    }
    ExpressiveDrawerContent(
        state = state,
        onAction = onAction,
        onCloseDrawer = onCloseDrawer,
        onShowAbout = onShowAbout,
        onConnectGoogleDrive = {
            onCloseDrawer()
            val gso = com.google.android.gms.auth.api.signin.GoogleSignInOptions.Builder(com.google.android.gms.auth.api.signin.GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestScopes(
                    com.google.android.gms.common.api.Scope(com.google.api.services.drive.DriveScopes.DRIVE_FILE),
                    com.google.android.gms.common.api.Scope(com.google.api.services.drive.DriveScopes.DRIVE)
                )
                .build()
            val client = com.google.android.gms.auth.api.signin.GoogleSignIn.getClient(context, gso)
            client.signOut().addOnCompleteListener {
                googleSignInLauncher.launch(client.signInIntent)
            }
        },
        onConnectMega = { onAction(AppAction.SetShowMegaPopup(true)) },
        onConnectDropbox = { showDropboxPopup = true },
        onConnectNextcloud = { showNextcloudConnections = true },
        onConnectWebDav = { showWebDavConnections = true },
        onConnectSftp = { showSftpConnections = true },
        onConnectFtp = { showFtpConnections = true },
        onConnectSmb = { showSmbConnections = true }
    )
    if (false) {
    ModalDrawerSheet(
        drawerContainerColor = androidx.compose.ui.graphics.Color.Transparent,
        drawerContentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.width(300.dp).appGradientBackground()
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // Close button with container
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    shape = getDynamicCornerShape(12f, cornerRoundness),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(40.dp)
                ) {
                    IconButton(onClick = { haptics.tap(); onCloseDrawer() }) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Branding card
            Surface(
                shape = getDynamicCornerShape(16f, cornerRoundness),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Surface(
                        shape = getDynamicCornerShape(12f, cornerRoundness),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            state.customAppName.ifBlank { "Ripple Files" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "Every file, in flow.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Menu items
            var isCloudExpanded by remember { mutableStateOf(false) }

            // Link cloud - expandable section
            Surface(
                shape = getDynamicCornerShape(14f, cornerRoundness),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, com.ripple.filemanager.ui.theme.SkylineColors.Border),
                onClick = { haptics.tap(); isCloudExpanded = !isCloudExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Surface(
                            shape = getDynamicCornerShape(12f, cornerRoundness),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.Cloud,
                                    contentDescription = stringResource(R.string.connections_content_desc),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            "Connections",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            if (isCloudExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    AnimatedVisibility(visible = isCloudExpanded) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp).horizontalScroll(rememberScrollState())
                        ) {
                            // Google Drive
                            Surface(
                                shape = getDynamicCornerShape(12f, cornerRoundness),
                                color = if (state.isGoogleDriveAuthenticated) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = if (state.isGoogleDriveAuthenticated) null else BorderStroke(1.dp, com.ripple.filemanager.ui.theme.SkylineColors.Border),
                                onClick = { haptics.tap(); showGDrivePopup = true },
                                modifier = Modifier.size(64.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize().padding(4.dp)
                                ) {
                                    Icon(
                                        if (state.isGoogleDriveAuthenticated) Icons.Default.CloudDone else Icons.Default.Cloud,
                                        contentDescription = stringResource(R.string.google_drive),
                                        tint = if (state.isGoogleDriveAuthenticated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        "GDrive",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (state.isGoogleDriveAuthenticated) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        maxLines = 1
                                    )
                                }
                            }

                            // Mega
                            Surface(
                                shape = getDynamicCornerShape(12f, cornerRoundness),
                                color = if (state.isMegaAuthenticated) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = if (state.isMegaAuthenticated) null else BorderStroke(1.dp, com.ripple.filemanager.ui.theme.SkylineColors.Border),
                                onClick = { haptics.tap(); onAction(AppAction.SetShowMegaPopup(true)) },
                                modifier = Modifier.size(64.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize().padding(4.dp)
                                ) {
                                    Icon(
                                        if (state.isMegaAuthenticated) Icons.Default.CloudDone else Icons.Default.Cloud,
                                        contentDescription = stringResource(R.string.mega),
                                        tint = if (state.isMegaAuthenticated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        "Mega",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (state.isMegaAuthenticated) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        maxLines = 1
                                    )
                                }
                            }

                            // Dropbox
                            Surface(
                                shape = getDynamicCornerShape(12f, cornerRoundness),
                                color = if (state.isDropboxAuthenticated) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = if (state.isDropboxAuthenticated) null else BorderStroke(1.dp, com.ripple.filemanager.ui.theme.SkylineColors.Border),
                                onClick = { haptics.tap(); showDropboxPopup = true },
                                modifier = Modifier.size(64.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize().padding(4.dp)
                                ) {
                                    Icon(
                                        if (state.isDropboxAuthenticated) Icons.Default.CloudDone else Icons.Default.Cloud,
                                        contentDescription = stringResource(R.string.dropbox),
                                        tint = if (state.isDropboxAuthenticated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        "Dropbox",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (state.isDropboxAuthenticated) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        maxLines = 1
                                    )
                                }
                            }

                            // LAN / SMB
                            val smbIsActive = state.smbState.activeConnectionId != null
                            Surface(
                                shape = getDynamicCornerShape(12f, cornerRoundness),
                                color = if (smbIsActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = if (smbIsActive) null else BorderStroke(1.dp, com.ripple.filemanager.ui.theme.SkylineColors.Border),
                                onClick = { haptics.tap(); showSmbConnections = true },
                                modifier = Modifier.size(64.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize().padding(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Dns,
                                        contentDescription = stringResource(R.string.lan_smb),
                                        tint = if (smbIsActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        "LAN/SMB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (smbIsActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // FTP
                            val ftpIsActive = state.ftpState.activeConnectionId != null
                            Surface(
                                shape = getDynamicCornerShape(12f, cornerRoundness),
                                color = if (ftpIsActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = if (ftpIsActive) null else BorderStroke(1.dp, com.ripple.filemanager.ui.theme.SkylineColors.Border),
                                onClick = { haptics.tap(); showFtpConnections = true },
                                modifier = Modifier.size(64.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize().padding(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Storage,
                                        contentDescription = stringResource(R.string.ftp),
                                        tint = if (ftpIsActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        "FTP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ftpIsActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // SFTP
                            val sftpIsActive = state.sftpState.activeConnectionId != null
                            Surface(
                                shape = getDynamicCornerShape(12f, cornerRoundness),
                                color = if (sftpIsActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = if (sftpIsActive) null else BorderStroke(1.dp, com.ripple.filemanager.ui.theme.SkylineColors.Border),
                                onClick = { haptics.tap(); showSftpConnections = true },
                                modifier = Modifier.size(64.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize().padding(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Security,
                                        contentDescription = stringResource(R.string.sftp),
                                        tint = if (sftpIsActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        "SFTP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (sftpIsActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Nextcloud
                            val nextcloudIsActive = state.webDavState.savedConnections.any { it.isNextcloud && it.id == state.webDavState.activeConnectionId }
                            Surface(
                                shape = getDynamicCornerShape(12f, cornerRoundness),
                                color = if (nextcloudIsActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = if (nextcloudIsActive) null else BorderStroke(1.dp, com.ripple.filemanager.ui.theme.SkylineColors.Border),
                                onClick = { haptics.tap(); showNextcloudConnections = true },
                                modifier = Modifier.size(64.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize().padding(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.CloudSync,
                                        contentDescription = "Nextcloud",
                                        tint = if (nextcloudIsActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        "Nextcloud",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (nextcloudIsActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // WebDAV
                            val webdavIsActive = state.webDavState.savedConnections.any { !it.isNextcloud && it.id == state.webDavState.activeConnectionId }
                            Surface(
                                shape = getDynamicCornerShape(12f, cornerRoundness),
                                color = if (webdavIsActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = if (webdavIsActive) null else BorderStroke(1.dp, com.ripple.filemanager.ui.theme.SkylineColors.Border),
                                onClick = { haptics.tap(); showWebDavConnections = true },
                                modifier = Modifier.size(64.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize().padding(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.FolderShared,
                                        contentDescription = "WebDAV",
                                        tint = if (webdavIsActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        "WebDAV",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (webdavIsActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            DrawerMenuItem(
                icon = Icons.Outlined.CleaningServices,
                label = stringResource(R.string.storage_cleaner_nav),
                cornerRoundness = cornerRoundness,
                onClick = {
                    onCloseDrawer()
                    onAction(AppAction.SetCleanerScreenVisible(true))
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            DrawerMenuItem(
                icon = Icons.Outlined.Settings,
                label = stringResource(R.string.settings_nav),
                cornerRoundness = cornerRoundness,
                onClick = {
                    onCloseDrawer()
                    onAction(AppAction.SetShowSettingsScreen(true))
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            DrawerMenuItem(
                icon = Icons.Outlined.Info,
                label = stringResource(R.string.about_nav),
                cornerRoundness = cornerRoundness,
                onClick = {
                    onCloseDrawer()
                    onShowAbout()
                }
            )
        }
        
        if (showGDrivePopup) {
            val gso = com.google.android.gms.auth.api.signin.GoogleSignInOptions.Builder(com.google.android.gms.auth.api.signin.GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestScopes(com.google.android.gms.common.api.Scope(com.google.api.services.drive.DriveScopes.DRIVE_FILE))
                .build()
            val googleSignInClient = com.google.android.gms.auth.api.signin.GoogleSignIn.getClient(context, gso)

            if (state.isGoogleDriveAuthenticated) {
                ExpressiveConfirmationSheet(
                    title = "Log out of Google Drive?",
                    subtitle = state.googleDriveAccountEmail ?: "Connected account",
                    confirmLabel = stringResource(R.string.logout_action),
                    cancelLabel = stringResource(R.string.cancel),
                    onConfirm = {
                        googleSignInClient.signOut().addOnCompleteListener {
                            onAction(AppAction.SetGoogleDriveAuthStatus(false, null))
                        }
                        showGDrivePopup = false
                        if (state.location.startsWith("drive")) {
                            onAction(AppAction.SetLocation(android.os.Environment.getExternalStorageDirectory().absolutePath))
                        }
                    },
                    onDismissRequest = {
                        showGDrivePopup = false
                    }
                )
            } else {
                LaunchedEffect(Unit) {
                    googleSignInClient.signOut().addOnCompleteListener {
                        googleSignInLauncher.launch(googleSignInClient.signInIntent)
                    }
                    showGDrivePopup = false
                }
            }
        }
    } // end if (false)

        if (showDropboxPopup) {
            if (state.isDropboxAuthenticated) {
                ExpressiveConfirmationSheet(
                    title = "Log out of Dropbox?",
                    subtitle = state.dropboxAccountEmail ?: "Connected account",
                    confirmLabel = stringResource(R.string.logout_action),
                    cancelLabel = stringResource(R.string.cancel),
                    onConfirm = {
                        onAction(AppAction.SetDropboxAuthStatus(false, null))
                        showDropboxPopup = false
                        if (state.location.startsWith("dropbox")) {
                            onAction(AppAction.SetLocation(android.os.Environment.getExternalStorageDirectory().absolutePath))
                        }
                    },
                    onDismissRequest = {
                        showDropboxPopup = false
                    }
                )
            } else {
                CloudLoginBottomSheet(
                    providerName = "Dropbox",
                    providerIcon = Icons.Outlined.Cloud,
                    providerCategory = "videos",
                    registerUrl = "https://dropbox.com/register",
                    recoveryUrl = "https://www.dropbox.com/forgot",
                    onLogin = { email, password ->
                        onAction(AppAction.SetDropboxAuthStatus(true, email))
                        showDropboxPopup = false
                    },
                    onDismissRequest = {
                        showDropboxPopup = false
                    }
                )
            }
        }

        if (showSmbConnections) {
            SmbConnectionsDialog(
                state = state.smbState,
                onAction = onAction,
                onDismiss = { showSmbConnections = false }
            )
        }

        if (showFtpConnections) {
            FtpConnectionsDialog(
                state = state.ftpState,
                onAction = onAction,
                onDismiss = { showFtpConnections = false }
            )
        }

        if (showSftpConnections) {
            SftpConnectionsDialog(
                state = state.sftpState,
                onAction = onAction,
                onDismiss = { showSftpConnections = false }
            )
        }

        if (showWebDavConnections) {
            WebDavConnectionsDialog(
                state = state.webDavState,
                onAction = onAction,
                onDismiss = { showWebDavConnections = false }
            )
        }

        if (showNextcloudConnections) {
            NextcloudConnectionsDialog(
                state = state.webDavState,
                onAction = onAction,
                onDismiss = { showNextcloudConnections = false }
            )
        }
    }
}

@Composable
fun DrawerMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    cornerRoundness: Float,
    onClick: () -> Unit
) {
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
    Surface(
        shape = getDynamicCornerShape(14f, cornerRoundness),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, com.ripple.filemanager.ui.theme.SkylineColors.Border),
        onClick = { haptics.tap(); onClick() },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Surface(
                shape = getDynamicCornerShape(12f, cornerRoundness),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun AboutScreen(
    cornerRoundness: Float,
    appName: String = "Ripple Files",
    onClose: () -> Unit
) {
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
    val context = LocalContext.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar with back button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { haptics.tap(); onClose() }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back))
                }
                Text(
                    "About",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(24.dp))

                // App icon / branding
                Surface(
                    shape = getDynamicCornerShape(20f, cornerRoundness),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.size(100.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(56.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    appName,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    "Every file, in flow.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
                Text(
                    "Version ${com.ripple.filemanager.BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                    modifier = Modifier.padding(top = 4.dp)
                )

                Spacer(modifier = Modifier.height(32.dp))

                // App description card
                Surface(
                    shape = getDynamicCornerShape(16f, cornerRoundness),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            "About $appName",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "$appName is a modern, powerful, and beautifully designed file manager built for Android. " +
                            "It gives you complete control over your files with an intuitive interface that makes browsing, organizing, " +
                            "and managing files effortless.\n\n" +
                            "Key features include smart file categorization, built-in media viewers for images, music, and documents, " +
                            "Google Drive cloud integration, a storage cleaner to free up space, a secure recycle bin with auto-delete, " +
                            "batch file renaming, zip extraction, and extensive theming options with dynamic colors.\n\n" +
                            "Designed with Material You design language, $appName adapts to your device's theme and offers " +
                            "a premium, fluid experience — making file management not just functional, but enjoyable.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                            lineHeight = androidx.compose.ui.unit.TextUnit(22f, androidx.compose.ui.unit.TextUnitType.Sp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Developer card
                Surface(
                    shape = getDynamicCornerShape(16f, cornerRoundness),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            "Developer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        // Dev name
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = getDynamicCornerShape(12f, cornerRoundness),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    "GokuCruz",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "Lead Developer",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Email
                        Surface(
                            shape = getDynamicCornerShape(12f, cornerRoundness),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            onClick = {
                                val intent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = android.net.Uri.parse("mailto:gokulsb009@gmail.com")
                                }
                                try {
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    // No email app found
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Email,
                                    contentDescription = stringResource(R.string.email_label),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    "gokulsb009@gmail.com",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                Icon(
                                    Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Privacy Policy card
                Surface(
                    shape = getDynamicCornerShape(16f, cornerRoundness),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            "Privacy & Legal",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Surface(
                            shape = getDynamicCornerShape(12f, cornerRoundness),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://ripplefiles.in/privacy")).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                try {
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    // No browser available
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Surface(
                                    shape = getDynamicCornerShape(10f, cornerRoundness),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Outlined.Security,
                                            contentDescription = "Privacy Policy",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Privacy Policy",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        "https://ripplefiles.in/privacy",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Icon(
                                    Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Made with love footer
                Surface(
                    shape = getDynamicCornerShape(16f, cornerRoundness),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            "Made with ❤\uFE0F in India",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "© 2025 GokuCruz. All rights reserved.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        )
                    }
                }


                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

fun handleFileOpen(
    file: FileItem,
    context: android.content.Context,
    state: AppState,
    focusManager: androidx.compose.ui.focus.FocusManager,
    onAction: (AppAction) -> Unit
) {
    if (file.type == "folder") {
        if (state.query.isNotEmpty()) { focusManager.clearFocus(); onAction(AppAction.SetQuery("")) }
        onAction(AppAction.SetLocation(file.path, file.name))
        return
    }
    if (isCloudPath(file.path)) {
        val cloudCacheDir = java.io.File(context.cacheDir, "cloud_cache")
        val safeName = file.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val localCached = java.io.File(cloudCacheDir, "${file.id.toLong() and 0xFFFFFFFFL}_$safeName")
        if (localCached.exists() && localCached.length() > 0L) {
            val finalType = if (localCached.name.endsWith(".pdf", true)) "document" else file.type
            handleFileOpen(file.copy(path = localCached.absolutePath, type = finalType), context, state, focusManager, onAction)
            return
        }
        if (localCached.exists() && localCached.length() == 0L) {
            localCached.delete()
        }
        onAction(AppAction.DownloadAndOpenFile(file))
        return
    }

    if (com.ripple.filemanager.archive.ArchiveUtils.isArchiveFile(file)) {
        onAction(AppAction.OpenArchive(file))
        return
    }

    if (file.path.startsWith("/")) {
        onAction(AppAction.LogRecentAction(file.path, "Opened"))
    }
    val isDoc = file.name.endsWith(".pdf", ignoreCase = true) ||
                file.name.endsWith(".docx", ignoreCase = true) ||
                file.name.endsWith(".doc", ignoreCase = true) ||
                file.type == "doc" ||
                file.type == "document" ||
                listOf(".txt", ".json", ".md", ".csv", ".xml", ".log", ".kt", ".java", ".py", ".html", ".htm", ".css", ".js", ".ts", ".yaml", ".yml", ".ini", ".conf", ".properties", ".sh").any { file.name.endsWith(it, ignoreCase = true) }
    if (isDoc || file.type == "image") {
        if (file.type == "image" && state.viewerImage == "Device default") {
            if (state.query.isNotEmpty()) { focusManager.clearFocus(); onAction(AppAction.SetQuery("")) }
            openFileInExternalApp(context, file, "image/*")
        } else if (file.type != "image" && state.viewerTextPdf == "Device default") {
            val defaultMime = when {
                file.name.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
                file.name.endsWith(".docx", ignoreCase = true) -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                file.name.endsWith(".doc", ignoreCase = true) -> "application/msword"
                file.name.endsWith(".html", ignoreCase = true) || file.name.endsWith(".htm", ignoreCase = true) -> "text/html"
                file.name.endsWith(".xml", ignoreCase = true) -> "text/xml"
                file.name.endsWith(".json", ignoreCase = true) -> "application/json"
                else -> "text/plain"
            }
            if (state.query.isNotEmpty()) { focusManager.clearFocus(); onAction(AppAction.SetQuery("")) }
            openFileInExternalApp(context, file, defaultMime)
        } else {
            focusManager.clearFocus()
            onAction(AppAction.ViewFile(file))
            if (state.query.isNotEmpty()) { onAction(AppAction.SetQuery("")) }
        }
    } else if (file.type == "audio") {
        if (state.viewerMusic == "Device default") {
            openFileInExternalApp(context, file, "audio/*")
        } else {
            onAction(AppAction.PlayAudio(file))
        }
    } else if (file.type == "video" || file.name.substringAfterLast('.', "").lowercase(java.util.Locale.getDefault()) in setOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "3gp", "ts", "m2ts", "ogv", "vob", "mpg", "mpeg")) {
        if (state.viewerVideo.equals("External", ignoreCase = true) || state.viewerVideo.equals("Device default", ignoreCase = true)) {
            openFileInExternalApp(context, file, "video/*") { msg ->
                onAction(AppAction.ShowToast(msg))
            }
        } else {
            val videoExts = setOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "3gp", "ts", "m2ts", "ogv", "vob", "mpg", "mpeg")
            val folderVideos = state.files
                .filter { it.type == "video" || it.name.substringAfterLast('.', "").lowercase(java.util.Locale.getDefault()) in videoExts }
                .map { it.path }
            val intent = Intent(context, com.ripple.filemanager.video.VideoPlayerActivity::class.java).apply {
                putExtra(com.ripple.filemanager.video.VideoPlayerActivity.EXTRA_VIDEO_PATH, file.path)
                putExtra(com.ripple.filemanager.video.VideoPlayerActivity.EXTRA_VIDEO_TITLE, file.name)
                if (folderVideos.isNotEmpty() && folderVideos.contains(file.path)) {
                    putStringArrayListExtra(com.ripple.filemanager.video.VideoPlayerActivity.EXTRA_PLAYLIST_PATHS, ArrayList(folderVideos))
                    putExtra(com.ripple.filemanager.video.VideoPlayerActivity.EXTRA_PLAYLIST_INDEX, folderVideos.indexOf(file.path))
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
            } catch (e: Exception) {
                e.printStackTrace()
                openFileInExternalApp(context, file, "video/*") { msg ->
                    onAction(AppAction.ShowToast(msg))
                }
            }
        }
    } else if (file.name.endsWith(".apk", ignoreCase = true)) {
        try {
            val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", java.io.File(file.path))
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
            onAction(AppAction.ShowToast(context.getString(R.string.error_opening_apk, e.message ?: "")))
        }
    } else {
        openFileInExternalApp(context, file, "*/*")
    }
}

@androidx.compose.runtime.Immutable
data class FabMenuAction(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val onClick: () -> Unit)

/**
 * Same decision chain as the single-pane onFileClick block below
 * (lock check -> archive check -> handleFileOpen), pulled out so the
 * dual-pane screen's onOpenFile callback can reuse it without duplicating
 * the whole if/else chain. Selection-mode and folder handling aren't
 * included here since dual-pane doesn't support multi-select yet and
 * folders are already routed to onNavigate before this is called.
 */
fun handleFileTapForPane(
    file: FileItem,
    state: AppState,
    context: android.content.Context,
    focusManager: androidx.compose.ui.focus.FocusManager,
    onAction: (AppAction) -> Unit,
    onShowArchiveOptions: (FileItem) -> Unit
) {
    if (file.isLocked) {
        onAction(AppAction.RequestAuth(com.ripple.filemanager.AuthReason.OPEN_FILE, file.path, fileId = file.id, folderName = file.name))
    } else if (com.ripple.filemanager.archive.ArchiveUtils.isArchiveFile(file)) {
        if (isCloudPath(file.path)) {
            val cloudCacheDir = java.io.File(context.cacheDir, "cloud_cache")
            val safeName = file.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val localCached = java.io.File(cloudCacheDir, "${file.id.toLong() and 0xFFFFFFFFL}_$safeName")
            if (localCached.exists() && localCached.length() > 0L) {
                onShowArchiveOptions(file.copy(path = localCached.absolutePath))
            } else {
                onAction(AppAction.DownloadAndOpenFile(file))
            }
        } else {
            onShowArchiveOptions(file)
        }
    } else {
        handleFileOpen(file, context, state, focusManager, onAction)
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun MainContent(
    state: AppState,
    onAction: (AppAction) -> Unit,
    snackbarHostState: SnackbarHostState,
    onDrawerOpen: () -> Unit = {},
    returnToCleanerOnCategoryBack: Boolean = false,
    onResetReturnToCleaner: () -> Unit = {},
    showAboutScreen: Boolean = false,
    onCloseAbout: () -> Unit = {},
    onSetReturnToCleaner: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
    val context = LocalContext.current
    val isDark = when (state.themeMode) {
        com.ripple.filemanager.ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
        com.ripple.filemanager.ThemeMode.DARK,
        com.ripple.filemanager.ThemeMode.PURE_BLACK -> true
        com.ripple.filemanager.ThemeMode.LIGHT,
        com.ripple.filemanager.ThemeMode.PURE_WHITE -> false
    }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showMoveToPicker by remember { mutableStateOf(false) }

    // Auto-hide the bottom navigation bar while the user scrolls down; show it again on scroll up
    var navHiddenByScroll by remember { mutableStateOf(false) }
    val autoHideNavEnabled by androidx.compose.runtime.rememberUpdatedState(state.autoHideNavBar)
    val navScrollConnection = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(
                available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource
            ): androidx.compose.ui.geometry.Offset {
                if (autoHideNavEnabled) {
                    if (available.y < -12f) navHiddenByScroll = true
                    else if (available.y > 12f) navHiddenByScroll = false
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    androidx.compose.runtime.LaunchedEffect(state.location, state.autoHideNavBar) { navHiddenByScroll = false }
    var extractTargetFile by remember { mutableStateOf<FileItem?>(null) }
    var viewingArchive by remember { mutableStateOf<FileItem?>(null) }
    var showArchiveOptionsFor by remember { mutableStateOf<FileItem?>(null) }
    var fileForSafExtraction by remember { mutableStateOf<FileItem?>(null) }
    var pendingArchivePassword by remember { mutableStateOf<String?>(null) }
    var pendingSelectedIndices by remember { mutableStateOf<List<Int>?>(null) }
    val coroutineScope = rememberCoroutineScope()
    var showArchiveCreateSheet by remember { mutableStateOf(false) }
    var filesToArchive by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var isArchivingInProgress by remember { mutableStateOf(false) }
    var archiveProgressPercent by remember { mutableStateOf(0) }
    var archiveProgressCurrentFile by remember { mutableStateOf("") }
    var archiveCancelFlag by remember { mutableStateOf(false) }
    var createdArchiveResult by remember { mutableStateOf<File?>(null) }
    var targetArchiveName by remember { mutableStateOf("") }
    
    val archiveViewModel: com.ripple.filemanager.archive.ArchiveViewModel = viewModel()
    val archiveProgress by archiveViewModel.archiveProgress.collectAsState()
    
    val safExtractLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null && fileForSafExtraction != null) {
            val file = fileForSafExtraction!!
            val sourceUri = if (file.path.startsWith("content://")) android.net.Uri.parse(file.path) else android.net.Uri.fromFile(File(file.path))
            val pwd = pendingArchivePassword
            val indices = pendingSelectedIndices
            pendingArchivePassword = null
            pendingSelectedIndices = null
            archiveViewModel.extract(sourceUri, uri, pwd, archiveName = file.name, selectedIndices = indices)
            showArchiveOptionsFor = null
            fileForSafExtraction = null
        }
    }
    
    var isExtracting by remember { mutableStateOf(false) }
    // Search is always visible in the new header design
    var infoDialogFile by remember { mutableStateOf<FileItem?>(null) }
    var fileToDelete by remember { mutableStateOf<FileItem?>(null) }
    var showSmbConnections by remember { mutableStateOf(false) }
    var showFtpConnections by remember { mutableStateOf(false) }
    var showSftpConnections by remember { mutableStateOf(false) }
    var showWebDavConnections by remember { mutableStateOf(false) }
    var showNextcloudConnections by remember { mutableStateOf(false) }
    var showDropboxPopup by remember { mutableStateOf(false) }
    var fileDetails by remember { mutableStateOf<FileDetails?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var backProgress by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }

    var capturedTargetFolderName by remember { mutableStateOf<String?>(null) }
    var pillNavExpanded by remember { mutableStateOf(false) }
    var showNewCloudConnectionSheet by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var showFirstTimeHideWarning by remember { mutableStateOf(false) }
    var pendingHideFiles by remember { mutableStateOf<List<FileItem>>(emptyList()) }

    LaunchedEffect(state.archiveFileToOpen) {
        state.archiveFileToOpen?.let { file ->
            onAction(AppAction.ClearArchiveFileToOpen)
            showArchiveOptionsFor = file
        }
    }

    LaunchedEffect(state.unlockedFileToOpen) {
        state.unlockedFileToOpen?.let { file ->
            if (file.type == "folder") {
                onAction(AppAction.SetLocation(file.path, file.name))
            } else if (com.ripple.filemanager.archive.ArchiveUtils.isArchiveFile(file)) {
                showArchiveOptionsFor = file
            } else {
                handleFileOpen(file, context, state, focusManager, onAction)
            }
            onAction(AppAction.ClearUnlockedFileToOpen)
        }
    }

    LaunchedEffect(state.downloadedCloudFileToOpen) {
        state.downloadedCloudFileToOpen?.let { file ->
            onAction(AppAction.ClearDownloadedCloudFileToOpen)
            if (com.ripple.filemanager.archive.ArchiveUtils.isArchiveFile(file)) {
                showArchiveOptionsFor = file
            } else {
                handleFileOpen(file, context, state, focusManager, onAction)
            }
        }
    }
    
    LaunchedEffect(state.isPasteComplete) {
        if (state.isPasteComplete) {
            val fileCount = state.clipboardPaths.size
            snackbarHostState.showSnackbar("Pasted $fileCount item(s) into ${capturedTargetFolderName ?: "folder"}")
            capturedTargetFolderName = null
        }
    }

    val launchDrivePicker = rememberDrivePickerLauncher { success, pickedIds ->
        if (success && !pickedIds.isNullOrEmpty()) {
            pickedIds.let { onAction(AppAction.SetDrivePickedIds(it)) }
            onAction(AppAction.Reload)
        }
    }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(com.google.android.gms.common.api.ApiException::class.java)
            if (account?.email != null) {
                val email = account.email!!
                showNewCloudConnectionSheet = false
                onAction(AppAction.SetGoogleDriveAuthStatus(true, email))
                onAction(AppAction.SwitchToStorage("drive_$email", "drive:$email"))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            showNewCloudConnectionSheet = false
            onAction(AppAction.SetErrorMessage("Google Login Failed: ${e.message}"))
        }
    }

    val authRecoverLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            onAction(AppAction.ClearRecoverableAuthIntent)
            onAction(AppAction.Reload)
        } else {
            onAction(AppAction.ClearRecoverableAuthIntent)
        }
    }

    LaunchedEffect(infoDialogFile) {
        if (infoDialogFile != null) {
            onAction(AppAction.LoadFileDetails(infoDialogFile!!.path) { fileDetails = it })
        } else {
            fileDetails = null
        }
    }
    
    val isImeVisible = androidx.compose.foundation.layout.WindowInsets.Companion.isImeVisible
    BackHandler(enabled = state.query.isNotEmpty() && !isImeVisible) {
        focusManager.clearFocus()
        onAction(AppAction.SetQuery(""))
    }

    BackHandler(enabled = state.selectedFiles.isNotEmpty()) {
        onAction(AppAction.ClearSelection)
    }

    val canDualPaneGoBack = if (state.dualPaneMode != com.ripple.filemanager.DualPaneMode.OFF) {
        if (state.activePaneSide == com.ripple.filemanager.PaneSide.LEFT) {
            state.driveFolderStack.isNotEmpty() || state.location != "home"
        } else {
            state.secondPaneState.folderStack.isNotEmpty() || state.secondPaneState.location != "home"
        }
    } else false

    val targetLocation = when {
        showAboutScreen -> "about"
        state.showThemingStudio -> "theming_studio"
        state.showSettingsScreen -> "settings"
        state.showTrashScreen -> "trash"
        state.showCleanerScreen -> "cleaner"
        state.showVaultScreen -> "vault"
        else -> state.location
    }
    val isModalScreen = targetLocation in setOf("cleaner", "trash", "settings", "theming_studio", "about", "vault")

    androidx.activity.compose.PredictiveBackHandler(
        enabled = !isModalScreen && (if (state.dualPaneMode != com.ripple.filemanager.DualPaneMode.OFF) canDualPaneGoBack else (state.selectedFiles.isEmpty() && state.query.isEmpty() && state.location != "home"))
    ) { progress ->
        try {
            progress.collect { backEvent ->
                backProgress = backEvent.progress
            }
            if (state.dualPaneMode != com.ripple.filemanager.DualPaneMode.OFF) {
                onAction(AppAction.NavigateBackInPane(state.activePaneSide))
            } else if (state.location.startsWith("category/")) {
                if (returnToCleanerOnCategoryBack) {
                    onResetReturnToCleaner()
                    onAction(AppAction.SetLocation("home"))
                    onAction(AppAction.SetCleanerScreenVisible(true))
                } else {
                    onAction(AppAction.SetLocation("home"))
                }
            } else if (state.location.startsWith("/")) {
                val parent = File(state.location).parent
                val rootPath = Environment.getExternalStorageDirectory().absolutePath
                if (parent != null && parent.length >= rootPath.length) {
                    onAction(AppAction.SetLocation(parent))
                } else {
                    onAction(AppAction.SetLocation("home"))
                }
            } else if (state.location == "drive" || state.location.startsWith("drive_id:") ||
                       state.location == "mega" || state.location.startsWith("mega_id:") ||
                       state.location == "dropbox" || state.location.startsWith("dropbox_id:")) {
                onAction(AppAction.NavigateBackInDrive)
            } else {
                onAction(AppAction.SetLocation("home"))
            }
        } catch (e: java.util.concurrent.CancellationException) {
            // Cancelled
        } finally {
            backProgress = 0f
        }
    }
    
    val files = state.files

    

    val exprBg = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors.bg
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        snackbarHost = {
            val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val isThreeButton = navBottom > 24.dp
            val finalBottomPadding = if (isThreeButton) navBottom + 25.dp else 23.dp
            val toastBottomPadding = if (state.isSelectionMode) {
                finalBottomPadding + 52.dp + 14.dp
            } else {
                finalBottomPadding + 56.dp + 14.dp
            }
            
            ExpressiveToastHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .imePadding()
                    .padding(bottom = toastBottomPadding)
            )
        },
        topBar = {}
    ) { paddingValues ->
        val animatedBackProgress by androidx.compose.animation.core.animateFloatAsState(
            targetValue = backProgress,
            animationSpec = if (backProgress > 0f) androidx.compose.animation.core.snap()
            else com.ripple.filemanager.ui.expressive.ExpressiveMotion.SpatialDefault,
            label = "predictive_back_progress"
        )
        Box(modifier = Modifier.fillMaxSize().nestedScroll(navScrollConnection)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onPress = { focusManager.clearFocus() })
                    }
                    .graphicsLayer {
                        val scale = 1f - (animatedBackProgress * 0.1f)
                        scaleX = scale
                        scaleY = scale
                        translationX = animatedBackProgress * 150f
                        alpha = 1f - (animatedBackProgress * 0.3f)
                    }
            ) {



            val screenKey = when {
                showAboutScreen -> "about"
                state.showThemingStudio -> "theming_studio"
                state.showSettingsScreen -> "settings"
                state.showTrashScreen -> "trash"
                state.showCleanerScreen -> "cleaner"
                state.showVaultScreen -> "vault"
                state.location == "home" -> "home"
                state.location == "send" -> "send"
                state.location.startsWith("category/") -> state.location
                state.dualPaneMode != com.ripple.filemanager.DualPaneMode.OFF -> "dual_pane"
                else -> "browse"
            }

            if (state.errorMessage != null && screenKey == "home" && state.files.isEmpty() && state.recentFiles.isEmpty()) {
                val colors = ExpressiveTheme.colors
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    ExpressiveScreenHeader(
                        title = "Error",
                        subtitle = "Something went wrong",
                        leftIcon = Icons.Default.Menu,
                        onLeftClick = onDrawerOpen,
                        showSearch = false
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .padding(bottom = 110.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CookieIcon(
                            icon = Icons.Outlined.ErrorOutline,
                            size = 72.dp,
                            lobes = 8,
                            bgColor = colors.card,
                            iconTint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.something_went_wrong),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.text
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = state.errorMessage ?: "",
                            fontSize = 14.sp,
                            color = colors.muted,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(28.dp))
                        if (state.recoverableAuthIntent != null) {
                            Button(
                                onClick = { authRecoverLauncher.launch(state.recoverableAuthIntent) },
                                shape = RoundedCornerShape(28.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.ink),
                                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp)
                            ) {
                                Text(stringResource(R.string.grant_permission), fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Button(
                                onClick = { onAction(AppAction.Reload) },
                                shape = RoundedCornerShape(28.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.ink),
                                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp)
                            ) {
                                Text(stringResource(R.string.retry), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            } else {

                    val onFileClickCommon: (com.ripple.filemanager.FileItem) -> Unit = { file ->
                        if (file.path.startsWith("/")) {
                            onAction(com.ripple.filemanager.AppAction.LogRecentAction(file.path, if (file.type == "folder") "Visited" else "Opened"))
                        }
                        if (file.isLocked) {
                            onAction(com.ripple.filemanager.AppAction.RequestAuth(com.ripple.filemanager.AuthReason.OPEN_FILE, file.path, fileId = file.id, folderName = file.name))
                        } else if (state.isSelectionMode) {
                            onAction(com.ripple.filemanager.AppAction.ToggleSelection(file.id))
                        } else if (file.type == "folder") {
                            if (state.query.isNotEmpty()) { focusManager.clearFocus(); onAction(com.ripple.filemanager.AppAction.SetQuery("")) }
                            onAction(com.ripple.filemanager.AppAction.SetLocation(file.path, file.name))
                        } else if (com.ripple.filemanager.archive.ArchiveUtils.isArchiveFile(file)) {
                            if (isCloudPath(file.path)) {
                                val cloudCacheDir = java.io.File(context.cacheDir, "cloud_cache")
                                val safeName = file.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                val localCached = java.io.File(cloudCacheDir, "${file.id.toLong() and 0xFFFFFFFFL}_$safeName")
                                if (localCached.exists() && localCached.length() > 0L) {
                                    showArchiveOptionsFor = file.copy(path = localCached.absolutePath)
                                } else {
                                    onAction(AppAction.DownloadAndOpenFile(file))
                                }
                            } else {
                                showArchiveOptionsFor = file
                            }
                        } else {
                            handleFileOpen(file, context, state, focusManager, onAction)
                        }
                    }

                    val isReducedMotion = com.ripple.filemanager.ui.expressive.ExpressiveMotion.isReducedMotion()
                    fun getNavTabGroup(loc: String): String = when {
                        loc == "home" -> "home"
                        loc == "send" -> "send"
                        loc.startsWith("category/") -> "category"
                        loc == "cleaner" || loc == "trash" || loc == "settings" || loc == "about" || loc == "vault" -> "modal"
                        else -> "browse"
                    }
                    val tabOrder = mapOf("home" to 0, "browse" to 1, "send" to 2)
                    val modalOrder = mapOf("cleaner" to 0, "trash" to 1, "settings" to 2, "about" to 3, "vault" to 4)

                    AnimatedContent(
                        targetState = screenKey,
                        transitionSpec = {
                            if (isReducedMotion) {
                                (fadeIn(animationSpec = androidx.compose.animation.core.snap()))
                                    .togetherWith(
                                        fadeOut(animationSpec = androidx.compose.animation.core.snap())
                                    )
                            } else {
                                val initialGroup = getNavTabGroup(initialState)
                                val targetGroup = getNavTabGroup(targetState)
                                val initialTab = tabOrder[initialGroup]
                                val targetTab = tabOrder[targetGroup]

                                val isTabSwitch = initialTab != null && targetTab != null && initialTab != targetTab
                                com.ripple.filemanager.ui.TabSwitchLatencyTracker.onTransitionStart(initialState, targetState)

                                val isForward = when {
                                    // 1. Between distinct main tabs: follow horizontal tab order (Home < Browse < Send)
                                    isTabSwitch -> {
                                        targetTab!! > initialTab!!
                                    }
                                    // 2. From modal to modal (e.g. Cleaner -> Trash)
                                    initialGroup == "modal" && targetGroup == "modal" -> {
                                        val initM = modalOrder[initialState] ?: 0
                                        val targetM = modalOrder[targetState] ?: 0
                                        targetM >= initM
                                    }
                                    // 3. Modal screens: modal is forward relative to main tabs, backward when leaving modal to main tab
                                    targetGroup == "modal" && initialGroup != "modal" && initialGroup != "category" -> true
                                    initialGroup == "modal" && targetGroup != "modal" && targetGroup != "category" -> false
                                    // 4. Modal (Cleaner) <-> Category
                                    initialGroup == "modal" && targetGroup == "category" -> true
                                    initialGroup == "category" && targetGroup == "modal" -> false
                                    // 5. From category to another main tab (browse, send): forward
                                    initialGroup == "category" && targetTab != null && targetTab > 0 -> true
                                    // 6. Home/Main <-> Category
                                    initialGroup != "category" && targetGroup == "category" -> true
                                    initialGroup == "category" && targetGroup != "category" -> false
                                    // 7. Within file paths (folder open vs back navigation)
                                    initialState.startsWith("/") && targetState.startsWith("/") -> {
                                        if (targetState.startsWith(initialState) && targetState != initialState) true
                                        else if (initialState.startsWith(targetState) && initialState != targetState) false
                                        else targetState.length > initialState.length
                                    }
                                    // 8. Default: forward if target path is longer than initial
                                    targetState.length > initialState.length -> true
                                    else -> false
                                }

                                val emphasized = com.ripple.filemanager.ui.expressive.ExpressiveMotion.EmphasizedEasing
                                if (isTabSwitch) {
                                    // Smooth 220ms tab switch with subtle parallax & scale
                                    if (isForward) {
                                        (slideInHorizontally(
                                            animationSpec = androidx.compose.animation.core.tween(220, easing = emphasized)
                                        ) { fullWidth -> fullWidth / 5 } +
                                         fadeIn(
                                            animationSpec = androidx.compose.animation.core.tween(180, easing = androidx.compose.animation.core.LinearEasing)
                                        )).togetherWith(
                                            slideOutHorizontally(
                                                animationSpec = androidx.compose.animation.core.tween(200, easing = emphasized)
                                            ) { fullWidth -> -fullWidth / 5 } +
                                            fadeOut(
                                                animationSpec = androidx.compose.animation.core.tween(140, easing = androidx.compose.animation.core.LinearEasing)
                                            )
                                        ).apply {
                                            targetContentZIndex = 1f
                                        }
                                    } else {
                                        (slideInHorizontally(
                                            animationSpec = androidx.compose.animation.core.tween(220, easing = emphasized)
                                        ) { fullWidth -> -fullWidth / 5 } +
                                         fadeIn(
                                            animationSpec = androidx.compose.animation.core.tween(180, easing = androidx.compose.animation.core.LinearEasing)
                                        )).togetherWith(
                                            slideOutHorizontally(
                                                animationSpec = androidx.compose.animation.core.tween(200, easing = emphasized)
                                            ) { fullWidth -> fullWidth / 5 } +
                                            fadeOut(
                                                animationSpec = androidx.compose.animation.core.tween(140, easing = androidx.compose.animation.core.LinearEasing)
                                            )
                                        ).apply {
                                            targetContentZIndex = 0f
                                        }
                                    }
                                } else if (isForward) {
                                    (slideInHorizontally(
                                        animationSpec = androidx.compose.animation.core.tween(280, easing = emphasized)
                                    ) { fullWidth -> fullWidth } +
                                     fadeIn(
                                        animationSpec = androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.LinearEasing)
                                    )).togetherWith(
                                        slideOutHorizontally(
                                            animationSpec = androidx.compose.animation.core.tween(260, easing = emphasized)
                                        ) { fullWidth -> -fullWidth / 4 } +
                                        fadeOut(
                                            animationSpec = androidx.compose.animation.core.tween(180, easing = androidx.compose.animation.core.LinearEasing)
                                        )
                                    ).apply {
                                        targetContentZIndex = 1f
                                    }
                                } else {
                                    (slideInHorizontally(
                                        animationSpec = androidx.compose.animation.core.tween(280, easing = emphasized)
                                    ) { fullWidth -> -fullWidth / 4 } +
                                     fadeIn(
                                        animationSpec = androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.LinearEasing)
                                    )).togetherWith(
                                        slideOutHorizontally(
                                            animationSpec = androidx.compose.animation.core.tween(260, easing = emphasized)
                                        ) { fullWidth -> fullWidth } +
                                        fadeOut(
                                            animationSpec = androidx.compose.animation.core.tween(180, easing = androidx.compose.animation.core.LinearEasing)
                                        )
                                    ).apply {
                                        targetContentZIndex = 0f
                                    }
                                }
                            }
                        },
                        label = "screen_content",
                        modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()
                    ) { currentTargetLocation ->
                        DisposableEffect(currentTargetLocation) {
                            ScreenCompositionTracker.onScreenEnter(currentTargetLocation)
                            TabSwitchLatencyTracker.onTransitionSettled(currentTargetLocation)
                            onDispose {
                                ScreenCompositionTracker.onScreenExit(currentTargetLocation)
                            }
                        }

                        if (currentTargetLocation == "cleaner") {
                            BackHandler(enabled = true) {
                                if (state.currentCleanerCategory != null) {
                                    onAction(AppAction.SetCleanerCategory(null))
                                } else {
                                    onAction(AppAction.SetCleanerScreenVisible(false))
                                }
                            }
                            CleanerScreen(
                                state = state,
                                onAction = onAction,
                                snackbarHostState = snackbarHostState,
                                onNavigateToCategory = { filterKey ->
                                    onSetReturnToCleaner(true)
                                    onAction(AppAction.SetCleanerScreenVisible(false))
                                    onAction(AppAction.SetLocation("category/$filterKey"))
                                }
                            )
                        } else if (currentTargetLocation == "trash") {
                            BackHandler(enabled = true) {
                                onAction(AppAction.SetTrashScreenVisible(false))
                            }
                            TrashScreen(
                                state = state,
                                onAction = onAction,
                                onClose = { onAction(AppAction.SetTrashScreenVisible(false)) }
                            )
                        } else if (currentTargetLocation == "theming_studio") {
                            BackHandler(enabled = true) {
                                onAction(AppAction.SetShowThemingStudio(false))
                            }
                            ThemingStudioScreen(
                                state = state,
                                onAction = onAction,
                                onBack = { onAction(AppAction.SetShowThemingStudio(false)) }
                            )
                        } else if (currentTargetLocation == "settings") {
                            BackHandler(enabled = true) {
                                onAction(AppAction.SetShowSettingsScreen(false))
                            }
                            SettingsScreen(state = state, onAction = onAction)
                        } else if (currentTargetLocation == "about") {
                            BackHandler(enabled = true) {
                                onCloseAbout()
                            }
                            ExpressiveAboutScreen(
                                appName = state.customAppName.ifBlank { "Ripple Files" },
                                onClose = onCloseAbout
                            )
                        } else if (currentTargetLocation == "vault") {
                            BackHandler(enabled = true) {
                                onAction(AppAction.SetShowVaultScreen(false))
                            }
                            com.ripple.filemanager.vault.VaultScreen(
                                state = state,
                                onAction = onAction,
                                onClose = { onAction(AppAction.SetShowVaultScreen(false)) }
                            )
                        } else if (currentTargetLocation == "home") {
                            val defaultBrowse = android.os.Environment.getExternalStorageDirectory().absolutePath
                            val targetStorageId = com.ripple.filemanager.getStorageIdForLocation(
                                state.location,
                                state.sdCardPath,
                                state.googleDriveAccountEmail,
                                state.megaAccountEmail,
                                state.otgStorages
                            )
                            val browseTarget = state.storageStates[targetStorageId]?.lastLocation
                                ?: state.lastBrowseLocation.ifEmpty { defaultBrowse }

                            ExpressiveHomeScreen(
                                state = state,
                                onAction = onAction,
                                onMenuClick = onDrawerOpen,
                                onTrashClick = { onAction(com.ripple.filemanager.AppAction.SetTrashScreenVisible(true)) },
                                onOrganiseClick = { onAction(com.ripple.filemanager.AppAction.OrganiseDownloads) },
                                onOpenNewConnection = { showNewCloudConnectionSheet = true },
                                onFileClick = onFileClickCommon,
                                onFileMenuClick = { file -> infoDialogFile = file },
                                onSwipeToBrowse = {
                                    com.ripple.filemanager.ui.TabSwitchLatencyTracker.onActionDispatched(browseTarget)
                                    onAction(AppAction.SetLocation(browseTarget))
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (currentTargetLocation == "send") {
                            BackHandler(enabled = true) {
                                onAction(AppAction.SetLocation("home"))
                            }
                            ExpressiveSendScreen(
                                state = state,
                                onAction = onAction,
                                onMenuClick = onDrawerOpen,
                                onTrashClick = { onAction(com.ripple.filemanager.AppAction.SetTrashScreenVisible(true)) },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (currentTargetLocation.startsWith("category/")) {
                            val categoryKey = currentTargetLocation.removePrefix("category/")
                            ExpressiveCategoryDetailScreen(
                                categoryKey = categoryKey,
                                state = state,
                                onAction = onAction,
                                onBack = {
                                    if (returnToCleanerOnCategoryBack) {
                                        onResetReturnToCleaner()
                                        onAction(AppAction.SetLocation("home"))
                                        onAction(AppAction.SetCleanerScreenVisible(true))
                                    } else {
                                        onAction(com.ripple.filemanager.AppAction.SetLocation("home"))
                                    }
                                },
                                onTrashClick = { onAction(com.ripple.filemanager.AppAction.SetTrashScreenVisible(true)) },
                                onFileClick = onFileClickCommon,
                                onFileMenuClick = { file -> infoDialogFile = file },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (state.dualPaneMode != com.ripple.filemanager.DualPaneMode.OFF) {
                            com.ripple.filemanager.ui.dualpane.DualPaneFileManagerScreen(
                                state = state,
                                mode = state.dualPaneMode,
                                onNavigate = { side, path, name ->
                                    if (side == com.ripple.filemanager.PaneSide.LEFT) {
                                        onAction(com.ripple.filemanager.AppAction.SetLocation(path, name))
                                    } else {
                                        onAction(com.ripple.filemanager.AppAction.SetLocationForPane(path, name))
                                    }
                                },
                                onBack = { side -> onAction(com.ripple.filemanager.AppAction.NavigateBackInPane(side)) },
                                onSetActivePane = { side -> onAction(com.ripple.filemanager.AppAction.SetActivePane(side)) },
                                onOpenFile = { _, file ->
                                    handleFileTapForPane(
                                        file = file,
                                        state = state,
                                        context = context,
                                        focusManager = focusManager,
                                        onAction = onAction,
                                        onShowArchiveOptions = { showArchiveOptionsFor = it }
                                    )
                                },
                                onDropFile = { sourceSide, file, destSide, mode, conflictResolution ->
                                    onAction(com.ripple.filemanager.AppAction.TransferFileBetweenPanes(sourceSide, file, destSide, mode, conflictResolution))
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            ExpressiveBrowseScreen(
                                state = state,
                                onAction = onAction,
                                onFileClick = onFileClickCommon,
                                onFileMenuClick = { file -> infoDialogFile = file },
                                onMenuClick = onDrawerOpen,
                                onTrashClick = { onAction(com.ripple.filemanager.AppAction.SetTrashScreenVisible(true)) },
                                onOrganiseClick = { onAction(com.ripple.filemanager.AppAction.OrganiseDownloads) },
                                onOpenNewConnection = { showNewCloudConnectionSheet = true },
                                onConnectGoogleDrive = {
                                    val gso = com.google.android.gms.auth.api.signin.GoogleSignInOptions.Builder(com.google.android.gms.auth.api.signin.GoogleSignInOptions.DEFAULT_SIGN_IN)
                                        .requestEmail()
                                        .requestScopes(
                                            com.google.android.gms.common.api.Scope(com.google.api.services.drive.DriveScopes.DRIVE_FILE),
                                            com.google.android.gms.common.api.Scope(com.google.api.services.drive.DriveScopes.DRIVE)
                                        )
                                        .build()
                                    val client = com.google.android.gms.auth.api.signin.GoogleSignIn.getClient(context, gso)
                                    client.signOut().addOnCompleteListener {
                                        googleSignInLauncher.launch(client.signInIntent)
                                    }
                                },
                                onLaunchDrivePicker = launchDrivePicker,
                                onResolveAuthIntent = { state.recoverableAuthIntent?.let { authRecoverLauncher.launch(it) } },
                                onConnectMega = { onAction(com.ripple.filemanager.AppAction.SetShowMegaPopup(true)) },
                                onConnectDropbox = { showDropboxPopup = true },
                                onConnectNextcloud = { showNextcloudConnections = true },
                                onConnectWebDav = { showWebDavConnections = true },
                                onConnectSftp = { showSftpConnections = true },
                                onConnectFtp = { showFtpConnections = true },
                                onConnectSmb = { showSmbConnections = true },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        } 
        val isSheetMode = !state.isSelectionMode && state.clipboardPaths.isNotEmpty()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isSheetMode) Modifier
                    else Modifier.navigationBarsPadding().padding(bottom = 14.dp)
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val miniPlayerReduced = com.ripple.filemanager.ui.expressive.ExpressiveMotion.isReducedMotion()
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.currentAudioFile != null && !state.showFullScreenPlayer && !state.isSelectionMode,
                    enter = com.ripple.filemanager.ui.expressive.ExpressiveMotion.slideUpEnter(miniPlayerReduced),
                    exit = com.ripple.filemanager.ui.expressive.ExpressiveMotion.slideDownExit(miniPlayerReduced),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    MiniMusicPlayer(
                        state = state,
                        onAction = onAction
                    )
                }

                val selectedFiles = androidx.compose.runtime.remember(state.files, state.selectedFiles) {
                    state.files.filter { it.id in state.selectedFiles }
                }
                val selectedApks = androidx.compose.runtime.remember(selectedFiles) {
                    selectedFiles.filter { it.name.endsWith(".apk", ignoreCase = true) || it.name.endsWith(".apks", ignoreCase = true) }
                }
                val showInstallFab = state.isSelectionMode && selectedApks.isNotEmpty() && selectedApks.size == selectedFiles.size

                var showSingleApkInstallPopup by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                var showBatchApkInstallPopup by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                var showDowngradeWarningSingle by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                var showDowngradeWarningBatch by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                var batchSheetMode by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<com.ripple.filemanager.ui.InstallMode?>(null) }
                var parsedBatchApks by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<List<com.ripple.filemanager.ui.ParsedApkItem>?>(null) }

                androidx.compose.runtime.LaunchedEffect(selectedApks, showBatchApkInstallPopup) {
                    if (selectedApks.size > 1 && showBatchApkInstallPopup) {
                        parsedBatchApks = null
                        val results = mutableListOf<com.ripple.filemanager.ui.ParsedApkItem>()
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            val pm = context.packageManager
                            for (apk in selectedApks) {
                                if (apk.path.startsWith("/")) {
                                    val pi = pm.getPackageArchiveInfo(apk.path, android.content.pm.PackageManager.GET_ACTIVITIES)
                                    if (pi != null) {
                                        pi.applicationInfo?.sourceDir = apk.path
                                        pi.applicationInfo?.publicSourceDir = apk.path
                                        val label = pi.applicationInfo?.loadLabel(pm)?.toString() ?: apk.name
                                        val vName = pi.versionName ?: "Unknown"
                                        
                                        var isDowngrade = false
                                        var installedVName: String? = null
                                        var installedVCode: Long? = null
                                        try {
                                            val installed = pm.getPackageInfo(pi.packageName, 0)
                                            installedVName = installed.versionName
                                            installedVCode = installed.longVersionCode
                                            if (pi.longVersionCode < installed.longVersionCode) {
                                                isDowngrade = true
                                            }
                                        } catch (e: Exception) {}
                                        
                                        results.add(com.ripple.filemanager.ui.ParsedApkItem(apk, label, vName, pi.longVersionCode, isDowngrade, installedVName, installedVCode))
                                    } else {
                                        results.add(com.ripple.filemanager.ui.ParsedApkItem(apk, apk.name, "Unknown", 0L, false, null, null))
                                    }
                                } else {
                                    results.add(com.ripple.filemanager.ui.ParsedApkItem(apk, apk.name, "Unknown", 0L, false, null, null))
                                }
                            }
                        }
                        parsedBatchApks = results
                    }
                }

                val apkPopupReduced = com.ripple.filemanager.ui.expressive.ExpressiveMotion.isReducedMotion()
                androidx.compose.animation.AnimatedVisibility(
                    visible = showSingleApkInstallPopup && showInstallFab && selectedApks.size == 1,
                    enter = if (apkPopupReduced) fadeIn(androidx.compose.animation.core.snap()) else androidx.compose.animation.scaleIn(
                        initialScale = 0.88f,
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f),
                        animationSpec = com.ripple.filemanager.ui.expressive.ExpressiveMotion.SpatialFast
                    ) + androidx.compose.animation.fadeIn(com.ripple.filemanager.ui.expressive.ExpressiveMotion.FastTween),
                    exit = if (apkPopupReduced) fadeOut(androidx.compose.animation.core.snap()) else androidx.compose.animation.scaleOut(
                        targetScale = 0.88f,
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f),
                        animationSpec = com.ripple.filemanager.ui.expressive.ExpressiveMotion.EffectsFast
                    ) + androidx.compose.animation.fadeOut(com.ripple.filemanager.ui.expressive.ExpressiveMotion.FadeTween)
                ) {
                    val singleApk = selectedApks.firstOrNull() ?: return@AnimatedVisibility
                    var apkInfo by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<android.content.pm.PackageInfo?>(null) }
                    var installedInfo by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<android.content.pm.PackageInfo?>(null) }
                    var hasLoaded by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                    
                    androidx.compose.runtime.LaunchedEffect(singleApk) {
                        hasLoaded = false
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            if (singleApk.path.startsWith("/")) {
                                val pm = context.packageManager
                                @Suppress("DEPRECATION")
                                val flags = android.content.pm.PackageManager.GET_ACTIVITIES or android.content.pm.PackageManager.GET_PERMISSIONS
                                val pi = pm.getPackageArchiveInfo(singleApk.path, flags)
                                if (pi != null) {
                                    pi.applicationInfo?.sourceDir = singleApk.path
                                    pi.applicationInfo?.publicSourceDir = singleApk.path
                                    apkInfo = pi
                                    try {
                                        installedInfo = pm.getPackageInfo(pi.packageName, 0)
                                    } catch (e: Exception) {
                                        installedInfo = null
                                    }
                                }
                            }
                        }
                        hasLoaded = true
                    }
                    
                    if (!hasLoaded) {
                        Box(modifier = Modifier.padding(bottom = 8.dp).size(56.dp), contentAlignment = Alignment.Center) {
                            com.ripple.filemanager.ui.expressive.ExpressiveWavyCircularProgress(
                                color = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors.accent
                            )
                        }
                    } else {
                        val pm = context.packageManager
                        val appLabel = apkInfo?.applicationInfo?.loadLabel(pm)?.toString() ?: singleApk.name
                        val modes = com.ripple.filemanager.ui.evaluateInstallModes(
                            selectedApk = if (apkInfo != null) com.ripple.filemanager.ui.ApkVersionInfo(apkInfo!!.packageName, apkInfo!!.longVersionCode, apkInfo!!.versionName ?: "Unknown") else com.ripple.filemanager.ui.ApkVersionInfo("", 0, "Unknown"),
                            installedApp = if (installedInfo != null) com.ripple.filemanager.ui.ApkVersionInfo(installedInfo!!.packageName, installedInfo!!.longVersionCode, installedInfo!!.versionName ?: "Unknown") else null,
                            shizukuConnected = state.hasShizuku
                        )
                        
                        val vText = if (apkInfo != null) {
                            if (installedInfo != null) "${installedInfo!!.versionName ?: "Unknown"} (${installedInfo!!.longVersionCode}) -> ${apkInfo!!.versionName ?: "Unknown"} (${apkInfo!!.longVersionCode})" else "${apkInfo!!.versionName ?: "Unknown"} (${apkInfo!!.longVersionCode})"
                        } else {
                            "Unknown Version"
                        }
                        
                        val sdkSummaryText = apkInfo?.applicationInfo?.let { app ->
                            val minSdk = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) app.minSdkVersion else 21
                            "API $minSdk → ${app.targetSdkVersion}"
                        } ?: ""
                        val permList = apkInfo?.requestedPermissions?.toList() ?: emptyList()

                        com.ripple.filemanager.ui.SingleApkInstallPopup(
                            appName = appLabel,
                            versionText = vText,
                            modes = modes,
                            onNormalInstall = { 
                                showSingleApkInstallPopup = false
                                handleFileOpen(singleApk, context, state, focusManager, onAction)
                            },
                            onDowngradeInstall = {
                                showSingleApkInstallPopup = false
                                showDowngradeWarningSingle = true
                            },
                            onSilentInstall = {
                                showSingleApkInstallPopup = false
                                onAction(com.ripple.filemanager.AppAction.SilentInstallApk(singleApk.path, downgrade = false))
                            },
                            modifier = Modifier.padding(bottom = 8.dp, end = 16.dp),
                            cornerRoundness = state.cornerRoundness,
                            packageName = apkInfo?.packageName ?: "",
                            sdkSummary = sdkSummaryText,
                            permissions = permList
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showBatchApkInstallPopup && showInstallFab && selectedApks.size > 1,
                    enter = if (apkPopupReduced) fadeIn(androidx.compose.animation.core.snap()) else androidx.compose.animation.scaleIn(
                        initialScale = 0.88f,
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f),
                        animationSpec = com.ripple.filemanager.ui.expressive.ExpressiveMotion.SpatialFast
                    ) + androidx.compose.animation.fadeIn(com.ripple.filemanager.ui.expressive.ExpressiveMotion.FastTween),
                    exit = if (apkPopupReduced) fadeOut(androidx.compose.animation.core.snap()) else androidx.compose.animation.scaleOut(
                        targetScale = 0.88f,
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f),
                        animationSpec = com.ripple.filemanager.ui.expressive.ExpressiveMotion.EffectsFast
                    ) + androidx.compose.animation.fadeOut(com.ripple.filemanager.ui.expressive.ExpressiveMotion.FadeTween)
                ) {
                    val parsed = parsedBatchApks
                    if (parsed == null) {
                        Box(modifier = Modifier.padding(bottom = 8.dp, end = 16.dp).size(56.dp), contentAlignment = Alignment.Center) {
                            com.ripple.filemanager.ui.expressive.ExpressiveWavyCircularProgress(
                                color = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors.accent
                            )
                        }
                    } else {
                        val normalCount = parsed.count { !it.isDowngrade }
                        val downgradeCount = parsed.count { it.isDowngrade }
                        
                        com.ripple.filemanager.ui.BatchApkInstallPopup(
                            selectedCount = parsed.size,
                            normalPillText = "$normalCount apps",
                            normalPillIsCoral = normalCount < parsed.size,
                            downgradePillText = "$downgradeCount apps",
                            downgradePillIsCoral = downgradeCount == 0,
                            silentPillText = "$normalCount apps",
                            silentPillIsCoral = normalCount < parsed.size,
                            isShizukuConnected = state.hasShizuku,
                            onNormalClick = {
                                showBatchApkInstallPopup = false
                                batchSheetMode = com.ripple.filemanager.ui.InstallMode.NORMAL
                            },
                            onDowngradeClick = {
                                showBatchApkInstallPopup = false
                                batchSheetMode = com.ripple.filemanager.ui.InstallMode.DOWNGRADE
                            },
                            onSilentClick = {
                                showBatchApkInstallPopup = false
                                batchSheetMode = com.ripple.filemanager.ui.InstallMode.SILENT
                            },
                            modifier = Modifier.padding(bottom = 8.dp, end = 16.dp),
                            cornerRoundness = state.cornerRoundness
                        )
                    }
                }


                if (showDowngradeWarningSingle) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { showDowngradeWarningSingle = false },
                        shape = getDynamicCornerShape(24f, state.cornerRoundness),
                        title = { androidx.compose.material3.Text("Downgrade Warning", color = com.ripple.filemanager.ui.theme.SkylineColors.Rust) },
                        text = { androidx.compose.material3.Text("Android OS strictly forbids downgrading most apps to prevent security vulnerabilities.\n\nTo install this older version, the currently installed app MUST be completely uninstalled first, WHICH WILL PERMANENTLY DELETE ALL ITS DATA.\n\nWould you like to proceed with a clean downgrade (wipes data)?") },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                showDowngradeWarningSingle = false
                                onAction(com.ripple.filemanager.AppAction.SilentInstallApk(selectedApks.first().path, downgrade = true, forceUninstall = true))
                            }) {
                                androidx.compose.material3.Text("Wipe Data & Downgrade", color = com.ripple.filemanager.ui.theme.SkylineColors.Rust)
                            }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                showDowngradeWarningSingle = false
                                // Try keeping data anyway
                                onAction(com.ripple.filemanager.AppAction.SilentInstallApk(selectedApks.first().path, downgrade = true, forceUninstall = false))
                            }) {
                                androidx.compose.material3.Text("Try Keeping Data (May Fail)")
                            }
                        },
                        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant
                    )
                }

                if (showDowngradeWarningBatch) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { showDowngradeWarningBatch = false },
                        shape = getDynamicCornerShape(24f, state.cornerRoundness),
                        title = { androidx.compose.material3.Text("Batch Downgrade Warning", color = com.ripple.filemanager.ui.theme.SkylineColors.Rust) },
                        text = { androidx.compose.material3.Text("Android OS strictly forbids downgrading most apps. To install older versions, the currently installed apps MUST be completely uninstalled first, WHICH WILL PERMANENTLY DELETE ALL THEIR DATA.\n\nWould you like to proceed with a clean downgrade for all selected apps (wipes data)?") },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                showDowngradeWarningBatch = false
                                val filteredApks = parsedBatchApks?.filter { it.isDowngrade } ?: emptyList()
                                onAction(com.ripple.filemanager.AppAction.BatchInstallApks(filteredApks.map { it.file.path }, downgrade = true, silent = true, forceUninstall = true))
                            }) {
                                androidx.compose.material3.Text("Wipe Data & Downgrade", color = com.ripple.filemanager.ui.theme.SkylineColors.Rust)
                            }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                showDowngradeWarningBatch = false
                                val filteredApks = parsedBatchApks?.filter { it.isDowngrade } ?: emptyList()
                                onAction(com.ripple.filemanager.AppAction.BatchInstallApks(filteredApks.map { it.file.path }, downgrade = true, silent = true, forceUninstall = false))
                            }) {
                                androidx.compose.material3.Text("Try Keeping Data (May Fail)")
                            }
                        },
                        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant
                    )
                }

                if (batchSheetMode != null) {
                    val filteredApks = parsedBatchApks?.filter {
                        when (batchSheetMode) {
                            com.ripple.filemanager.ui.InstallMode.NORMAL -> !it.isDowngrade
                            com.ripple.filemanager.ui.InstallMode.SILENT -> !it.isDowngrade
                            com.ripple.filemanager.ui.InstallMode.DOWNGRADE -> it.isDowngrade
                            else -> true
                        }
                    } ?: emptyList()
                    
                    val batchApks = filteredApks.map { parsedApk ->
                        val vTransition = if (parsedApk.installedVersionName != null) "${parsedApk.installedVersionName} (${parsedApk.installedVersionCode}) -> ${parsedApk.versionName} (${parsedApk.versionCode})" else "${parsedApk.versionName} (${parsedApk.versionCode})"
                        com.ripple.filemanager.ui.BatchApkItem(
                            name = parsedApk.appName,
                            initial = parsedApk.appName.take(1).uppercase(),
                            versionTransition = vTransition,
                            note = null,
                            isNoteWarning = false,
                            overrideMode = null
                        )
                    }
                    com.ripple.filemanager.ui.BatchInstallSheet(
                        fileCount = batchApks.size,
                        selectedMode = batchSheetMode!!,
                        apks = batchApks,
                        isShizukuConnected = state.hasShizuku,
                        cornerRoundness = state.cornerRoundness,
                        onRemove = { /* implement remove later */ },
                        onCancel = { batchSheetMode = null },
                        onInstall = {
                            val mode = batchSheetMode
                            batchSheetMode = null
                            if (mode == com.ripple.filemanager.ui.InstallMode.DOWNGRADE) {
                                showDowngradeWarningBatch = true
                            } else {
                                val isSilent = mode == com.ripple.filemanager.ui.InstallMode.SILENT
                                onAction(com.ripple.filemanager.AppAction.BatchInstallApks(filteredApks.map { it.file.path }, downgrade = false, silent = isSilent))
                            }
                        }
                    )
                }

                if (state.hasSeenOnboarding && (((!isModalScreen && !targetLocation.startsWith("category/")) || state.isSelectionMode || state.clipboardPaths.isNotEmpty()) && viewingArchive == null)) {
                    val selectedFileItems = remember(state.selectedFiles, state.files) {
                        state.files.filter { it.id in state.selectedFiles }
                    }
                    val isAllSelectedHidden = selectedFileItems.isNotEmpty() && selectedFileItems.all { it.name.startsWith(".") }
                    val isDockedFooter = archiveProgress !is com.ripple.filemanager.archive.ArchiveProgress.Running &&
                        archiveProgress !is com.ripple.filemanager.archive.ArchiveProgress.Complete &&
                        state.pasteProgress == null &&
                        !state.isSelectionMode
                    val pillModifier = if (isDockedFooter) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(bottom = if (state.pasteProgress != null || archiveProgress != null) 10.dp else 0.dp)
                    }
                    UnifiedBottomPill(
                        state = state,
                        archiveProgress = archiveProgress,
                        onCancelExtract = { archiveViewModel.cancelExtraction() },
                        onAction = onAction,
                        capturedTargetFolderName = capturedTargetFolderName,
                        onCaptureTargetFolder = { capturedTargetFolderName = it },
                        modifier = pillModifier,
                        selectionModeContent = {
                            ExpressiveSelectionBar(
                                selectedCount = state.selectedFiles.size,
                                onClearSelection = {
                                    haptics.tap()
                                    onAction(AppAction.ClearSelection)
                                },
                                onSelectAll = {
                                    haptics.tap()
                                    onAction(AppAction.SelectAll())
                                },
                                onSelectNone = {
                                    haptics.tap()
                                    onAction(AppAction.SelectNone)
                                },
                                onArchive = {
                                    haptics.tap()
                                    if (selectedFileItems.isNotEmpty()) {
                                        filesToArchive = selectedFileItems
                                        showArchiveCreateSheet = true
                                    }
                                },
                                onBatchRename = {
                                    haptics.tap()
                                    onAction(AppAction.SetShowBatchRenameDialog(true))
                                },
                                onShare = {
                                    haptics.tap()
                                    val uris = state.selectedFiles.mapNotNull { id ->
                                        state.files.find { it.id == id }?.path?.let { path ->
                                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
                                        }
                                    }
                                    if (uris.isNotEmpty()) {
                                        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                            type = "*/*"
                                            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share files"))
                                    }
                                },
                                onCopy = {
                                    haptics.tap()
                                    onAction(AppAction.SetClipboard("copy"))
                                },
                                onCut = {
                                    haptics.tap()
                                    onAction(AppAction.SetClipboard("cut"))
                                },
                                onMoveTo = {
                                    haptics.tap()
                                    showMoveToPicker = true
                                },
                                onPaste = if (state.clipboardPaths.isNotEmpty()) {
                                    {
                                        haptics.tap()
                                        capturedTargetFolderName = state.currentFolderName ?: "Current Folder"
                                        onAction(AppAction.PasteClipboard(state.location))
                                        onAction(AppAction.ClearSelection)
                                    }
                                } else null,
                                onDelete = {
                                    haptics.tap()
                                    showDeleteConfirm = true
                                },
                                onToggleHide = {
                                    haptics.tap()
                                    if (selectedFileItems.isNotEmpty()) {
                                        if (!isAllSelectedHidden && !state.hasSeenHideWarning) {
                                            pendingHideFiles = selectedFileItems
                                            showFirstTimeHideWarning = true
                                        } else {
                                            onAction(AppAction.ToggleHideFiles(selectedFileItems))
                                            onAction(AppAction.ClearSelection)
                                        }
                                    }
                                },
                                isAllHidden = isAllSelectedHidden,
                                onInstallApks = if (showInstallFab) {
                                    {
                                        haptics.tap()
                                        if (selectedApks.size == 1) {
                                            showSingleApkInstallPopup = !showSingleApkInstallPopup
                                            showBatchApkInstallPopup = false
                                        } else {
                                            showBatchApkInstallPopup = !showBatchApkInstallPopup
                                            showSingleApkInstallPopup = false
                                        }
                                    }
                                } else null,
                                isSingleApk = selectedApks.size == 1
                            )
                        },
                        rippleNavContent = {
                            val activeTab = when {
                                state.showVaultScreen -> ExpressiveTab.VAULT
                                state.location == "send" -> ExpressiveTab.SEND
                                state.location == "home" -> ExpressiveTab.HOME
                                else -> ExpressiveTab.BROWSE
                            }
                            val navBarReduced = com.ripple.filemanager.ui.expressive.ExpressiveMotion.isReducedMotion()
                            androidx.compose.animation.AnimatedVisibility(
                                visible = !(state.autoHideNavBar && navHiddenByScroll),
                                enter = com.ripple.filemanager.ui.expressive.ExpressiveMotion.slideUpEnter(navBarReduced),
                                exit = com.ripple.filemanager.ui.expressive.ExpressiveMotion.slideDownExit(navBarReduced)
                            ) {
                            ExpressiveNavShell(
                                activeTab = activeTab,
                                isVaultVisible = state.isVaultVisible,
                                onTabSelected = { tab ->
                                    haptics.tap()
                                    when (tab) {
                                        ExpressiveTab.HOME -> {
                                            if (state.showVaultScreen) {
                                                onAction(AppAction.SetShowVaultScreen(false))
                                            }
                                            com.ripple.filemanager.ui.TabSwitchLatencyTracker.onActionDispatched("home")
                                            onAction(AppAction.SelectNavTab(com.ripple.filemanager.NavTab.HOME))
                                        }
                                        ExpressiveTab.BROWSE -> {
                                            if (state.showVaultScreen) {
                                                onAction(AppAction.SetShowVaultScreen(false))
                                            }
                                            val defaultBrowse = android.os.Environment.getExternalStorageDirectory().absolutePath
                                            val targetStorageId = com.ripple.filemanager.getStorageIdForLocation(
                                                state.location,
                                                state.sdCardPath,
                                                state.googleDriveAccountEmail,
                                                state.megaAccountEmail,
                                                state.otgStorages
                                            )
                                            val browseTarget = state.storageStates[targetStorageId]?.lastLocation
                                                ?: state.lastBrowseLocation.ifEmpty { defaultBrowse }
                                            com.ripple.filemanager.ui.TabSwitchLatencyTracker.onActionDispatched(browseTarget)
                                            onAction(AppAction.SetLocation(browseTarget))
                                        }
                                        ExpressiveTab.VAULT -> {
                                            onAction(AppAction.SetShowVaultScreen(true))
                                        }
                                        ExpressiveTab.SEND -> {
                                            if (state.showVaultScreen) {
                                                onAction(AppAction.SetShowVaultScreen(false))
                                            }
                                            com.ripple.filemanager.ui.TabSwitchLatencyTracker.onActionDispatched("send")
                                            if (state.isSelectionMode && state.selectedFiles.isNotEmpty()) {
                                                val selectedItems = state.selectedFiles.mapNotNull { id -> state.files.find { it.id == id } }
                                                onAction(AppAction.NearbyShareAction.StageFiles(selectedItems))
                                                onAction(AppAction.ClearSelection)
                                            }
                                            onAction(AppAction.SetLocation("send"))
                                        }
                                    }
                                },
                                onSendClick = {
                                    haptics.tap()
                                    if (state.showVaultScreen) {
                                        onAction(AppAction.SetShowVaultScreen(false))
                                    }
                                    if (state.location == "send") {
                                        onAction(AppAction.SetLocation("home"))
                                    } else {
                                        com.ripple.filemanager.ui.TabSwitchLatencyTracker.onActionDispatched("send")
                                        if (state.isSelectionMode && state.selectedFiles.isNotEmpty()) {
                                            val selectedItems = state.selectedFiles.mapNotNull { id -> state.files.find { it.id == id } }
                                            onAction(AppAction.NearbyShareAction.StageFiles(selectedItems))
                                            onAction(AppAction.ClearSelection)
                                        }
                                        onAction(AppAction.SetLocation("send"))
                                    }
                                },
                                onFabClick = {
                                    haptics.tap()
                                    pillNavExpanded = !pillNavExpanded
                                },
                                onFabLongClick = {
                                    haptics.fab()
                                    onAction(AppAction.SetVaultTemporarilyUnhidden(true))
                                    onAction(AppAction.ShowToast("Vault revealed"))
                                },
                                isSelectionMode = state.isSelectionMode,
                                selectedCount = state.selectedFiles.size,
                                onClearSelection = { onAction(AppAction.ClearSelection) },
                                onCopy = { onAction(AppAction.SetClipboard("copy")) },
                                onArchive = {
                                    haptics.tap()
                                    if (selectedFileItems.isNotEmpty()) {
                                        filesToArchive = selectedFileItems
                                        showArchiveCreateSheet = true
                                    }
                                },
                                onMove = { onAction(AppAction.SetClipboard("cut")) },
                                onMoveTo = {
                                    haptics.tap()
                                    showMoveToPicker = true
                                },
                                onShare = {
                                    haptics.tap()
                                    val uris = state.selectedFiles.mapNotNull { id ->
                                        state.files.find { it.id == id }?.path?.let { p ->
                                            androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", java.io.File(p))
                                        }
                                    }
                                    if (uris.isNotEmpty()) {
                                        val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE).apply {
                                            type = "*/*"
                                            putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, ArrayList(uris))
                                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(android.content.Intent.createChooser(sendIntent, "Share files"))
                                    }
                                },
                                onDelete = {
                                    haptics.tap()
                                    showDeleteConfirm = true
                                },
                                onSelectAll = { onAction(AppAction.SelectAll()) },
                                onToggleHide = {
                                    haptics.tap()
                                    if (selectedFileItems.isNotEmpty()) {
                                        if (!isAllSelectedHidden && !state.hasSeenHideWarning) {
                                            pendingHideFiles = selectedFileItems
                                            showFirstTimeHideWarning = true
                                        } else {
                                            onAction(AppAction.ToggleHideFiles(selectedFileItems))
                                            onAction(AppAction.ClearSelection)
                                        }
                                    }
                                },
                                isAllHidden = isAllSelectedHidden,
                                isFabExpanded = pillNavExpanded || showNewCloudConnectionSheet,
                                iconShape = state.activeIconShape
                            )
                            }

                            if (pillNavExpanded) {
                                CreateBottomSheet(
                                    onDismissRequest = { pillNavExpanded = false },
                                    onNewFolder = { showCreateFolderDialog = true },
                                    onNewFile = { showCreateFileDialog = true },
                                    onAddCloud = {
                                        pillNavExpanded = false
                                        showNewCloudConnectionSheet = true
                                    },
                                    onReceive = { onAction(AppAction.SetLocation("send")) }
                                )
                            }

                            if (showNewCloudConnectionSheet) {
                                NewCloudConnectionSheet(
                                    onDismissRequest = { showNewCloudConnectionSheet = false },
                                    onConnectGoogleDrive = {
                                        showNewCloudConnectionSheet = false
                                        val gso = com.google.android.gms.auth.api.signin.GoogleSignInOptions.Builder(com.google.android.gms.auth.api.signin.GoogleSignInOptions.DEFAULT_SIGN_IN)
                                            .requestEmail()
                                            .requestScopes(
                                                com.google.android.gms.common.api.Scope(com.google.api.services.drive.DriveScopes.DRIVE_FILE),
                                                com.google.android.gms.common.api.Scope(com.google.api.services.drive.DriveScopes.DRIVE)
                                            )
                                            .build()
                                        val client = com.google.android.gms.auth.api.signin.GoogleSignIn.getClient(context, gso)
                                        client.signOut().addOnCompleteListener {
                                            googleSignInLauncher.launch(client.signInIntent)
                                        }
                                    },
                                    onConnectMega = { onAction(com.ripple.filemanager.AppAction.SetShowMegaPopup(true)) },
                                    onConnectDropbox = { showDropboxPopup = true },
                                    onConnectNextcloud = { showNextcloudConnections = true },
                                    onConnectWebDav = { showWebDavConnections = true },
                                    onConnectSftp = { showSftpConnections = true },
                                    onConnectFtp = { showFtpConnections = true },
                                    onConnectSmb = { showSmbConnections = true }
                                )
                            }
                        }
                    )
                }

                if (showCreateFolderDialog) {
                    var folderName by remember { mutableStateOf("") }
                    val colors = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors
                    val dialogShape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(28f)
                    com.ripple.filemanager.ui.GradientAlertDialog(
                        onDismissRequest = { showCreateFolderDialog = false },
                        title = {
                            Text(
                                text = "New Folder",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = com.ripple.filemanager.ui.theme.LocalAppFont.current,
                                color = colors.text
                            )
                        },
                        text = {
                            OutlinedTextField(
                                value = folderName,
                                onValueChange = { folderName = it },
                                label = { Text(stringResource(R.string.folder_name_label)) },
                                singleLine = true,
                                shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(16f),
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    if (folderName.isNotBlank()) {
                                        onAction(AppAction.CreateFolder(folderName))
                                    }
                                    showCreateFolderDialog = false
                                },
                                shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(18f),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.ink)
                            ) {
                                Text(stringResource(R.string.save_action), fontWeight = FontWeight.SemiBold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { haptics.tap(); showCreateFolderDialog = false }) {
                                Text(stringResource(R.string.cancel), color = colors.muted)
                            }
                        },
                        containerColor = colors.container,
                        shape = dialogShape
                    )
                }

                if (showCreateFileDialog) {
                    var fileName by remember { mutableStateOf("") }
                    val colors = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors
                    val dialogShape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(28f)
                    com.ripple.filemanager.ui.GradientAlertDialog(
                        onDismissRequest = { showCreateFileDialog = false },
                        title = {
                            Text(
                                text = "New File",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = com.ripple.filemanager.ui.theme.LocalAppFont.current,
                                color = colors.text
                            )
                        },
                        text = {
                            OutlinedTextField(
                                value = fileName,
                                onValueChange = { fileName = it },
                                label = { Text(stringResource(R.string.file_name_label)) },
                                singleLine = true,
                                shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(16f),
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    if (fileName.isNotBlank()) {
                                        onAction(AppAction.CreateFile(fileName))
                                    }
                                    showCreateFileDialog = false
                                },
                                shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(18f),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.ink)
                            ) {
                                Text(stringResource(R.string.save_action), fontWeight = FontWeight.SemiBold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { haptics.tap(); showCreateFileDialog = false }) {
                                Text(stringResource(R.string.cancel), color = colors.muted)
                            }
                        },
                        containerColor = colors.container,
                        shape = dialogShape
                    )
                }

            }
        }
        
        val fullPlayerReduced = com.ripple.filemanager.ui.expressive.ExpressiveMotion.isReducedMotion()
        androidx.compose.animation.AnimatedVisibility(
            visible = state.showFullScreenPlayer,
            enter = com.ripple.filemanager.ui.expressive.ExpressiveMotion.slideUpEnter(fullPlayerReduced),
            exit = com.ripple.filemanager.ui.expressive.ExpressiveMotion.slideDownExit(fullPlayerReduced)
        ) {
            FullScreenMusicPlayer(state = state, onAction = onAction)
        }
        
        if (showDeleteConfirm) {
            val isDrive = state.location == "drive"
            val targetFile = fileToDelete
            
            val allAvailableFiles = remember(state.files, state.cleanerData) {
                (state.files + (state.cleanerData?.let { cd ->
                    cd.documents.files + cd.images.files + cd.videos.files + 
                    cd.audio.files + cd.apps.files + cd.archives.files + 
                    cd.downloads.files + cd.large.files + cd.duplicates.files
                } ?: emptyList())).distinctBy { it.id }
            }
            
            val selectedFilesList = remember(state.selectedFiles, allAvailableFiles, targetFile) {
                if (targetFile != null) {
                    listOf(targetFile)
                } else {
                    state.selectedFiles.mapNotNull { id -> allAvailableFiles.find { it.id == id } }
                }
            }
            
            val titleText = when {
                targetFile != null -> "Delete \"${targetFile.name}\"?"
                selectedFilesList.size == 1 -> "Delete \"${selectedFilesList.first().name}\"?"
                state.selectedFiles.size == 1 -> "Delete selected item?"
                state.selectedFiles.size > 1 -> "Delete ${state.selectedFiles.size} items?"
                selectedFilesList.size > 1 -> "Delete ${selectedFilesList.size} items?"
                else -> "Delete selected items?"
            }
            
            val warningText = if (isDrive) {
                "Deleting is irreversible proceed"
            } else if (state.isRecycleBinEnabled) {
                "Files will be moved to Trash."
            } else {
                "This action cannot be undone."
            }

            ExpressiveConfirmationSheet(
                title = titleText,
                subtitle = warningText,
                confirmLabel = stringResource(R.string.delete_action),
                cancelLabel = stringResource(R.string.cancel),
                onConfirm = {
                    haptics.delete()
                    if (targetFile != null) {
                        onAction(AppAction.ClearSelection)
                        onAction(AppAction.ToggleSelection(targetFile.id))
                        onAction(AppAction.DeleteSelectedFiles)
                        fileToDelete = null
                    } else {
                        onAction(AppAction.DeleteSelectedFiles)
                    }
                    showDeleteConfirm = false
                },
                onDismissRequest = { 
                    haptics.tap()
                    showDeleteConfirm = false 
                    fileToDelete = null
                }
            )
        }

        val onboardingReduced = com.ripple.filemanager.ui.expressive.ExpressiveMotion.isReducedMotion()
        androidx.compose.animation.AnimatedVisibility(
            visible = !state.hasSeenOnboarding,
            enter = if (onboardingReduced) fadeIn(androidx.compose.animation.core.snap()) else fadeIn(com.ripple.filemanager.ui.expressive.ExpressiveMotion.FastTween),
            exit = if (onboardingReduced) fadeOut(androidx.compose.animation.core.snap()) else fadeOut(com.ripple.filemanager.ui.expressive.ExpressiveMotion.FadeTween) + scaleOut(targetScale = 1.03f, animationSpec = com.ripple.filemanager.ui.expressive.ExpressiveMotion.EffectsFast)
        ) {
            com.ripple.filemanager.ui.expressive.ExpressiveOnboardingScreen(
                state = state,
                onAction = onAction,
                onConnectProvider = { provider ->
                    when (provider) {
                        com.ripple.filemanager.ui.expressive.OnboardingCloudProvider.GOOGLE_DRIVE -> {
                            val gso = com.google.android.gms.auth.api.signin.GoogleSignInOptions.Builder(com.google.android.gms.auth.api.signin.GoogleSignInOptions.DEFAULT_SIGN_IN)
                                .requestEmail()
                                .requestScopes(
                                    com.google.android.gms.common.api.Scope(com.google.api.services.drive.DriveScopes.DRIVE_FILE),
                                    com.google.android.gms.common.api.Scope(com.google.api.services.drive.DriveScopes.DRIVE)
                                )
                                .build()
                            val client = com.google.android.gms.auth.api.signin.GoogleSignIn.getClient(context, gso)
                            client.signOut().addOnCompleteListener {
                                googleSignInLauncher.launch(client.signInIntent)
                            }
                        }
                        com.ripple.filemanager.ui.expressive.OnboardingCloudProvider.MEGA ->
                            onAction(com.ripple.filemanager.AppAction.SetShowMegaPopup(true))
                        com.ripple.filemanager.ui.expressive.OnboardingCloudProvider.DROPBOX -> showDropboxPopup = true
                        com.ripple.filemanager.ui.expressive.OnboardingCloudProvider.SMB -> showSmbConnections = true
                        com.ripple.filemanager.ui.expressive.OnboardingCloudProvider.NEXTCLOUD -> showNextcloudConnections = true
                        com.ripple.filemanager.ui.expressive.OnboardingCloudProvider.WEBDAV -> showWebDavConnections = true
                        com.ripple.filemanager.ui.expressive.OnboardingCloudProvider.SFTP -> showSftpConnections = true
                        com.ripple.filemanager.ui.expressive.OnboardingCloudProvider.FTP -> showFtpConnections = true
                    }
                },
                onOpenSettingsAfterOnboarding = {
                    onAction(AppAction.SetShowSettingsScreen(true))
                }
            )
        }

        if (showDropboxPopup) {
            if (state.isDropboxAuthenticated) {
                ExpressiveConfirmationSheet(
                    title = "Log out of Dropbox?",
                    subtitle = state.dropboxAccountEmail ?: "Connected account",
                    confirmLabel = stringResource(R.string.logout_action),
                    cancelLabel = stringResource(R.string.cancel),
                    onConfirm = {
                        onAction(AppAction.SetDropboxAuthStatus(false, null))
                        showDropboxPopup = false
                        if (state.location.startsWith("dropbox")) {
                            onAction(AppAction.SetLocation(android.os.Environment.getExternalStorageDirectory().absolutePath))
                        }
                    },
                    onDismissRequest = {
                        showDropboxPopup = false
                    }
                )
            } else {
                CloudLoginBottomSheet(
                    providerName = "Dropbox",
                    providerIcon = Icons.Outlined.Cloud,
                    providerCategory = "videos",
                    registerUrl = "https://dropbox.com/register",
                    recoveryUrl = "https://www.dropbox.com/forgot",
                    onLogin = { email, password ->
                        onAction(AppAction.SetDropboxAuthStatus(true, email))
                        showDropboxPopup = false
                    },
                    onDismissRequest = {
                        showDropboxPopup = false
                    }
                )
            }
        }

        if (showSmbConnections) {
            SmbConnectionsDialog(
                state = state.smbState,
                onAction = onAction,
                onDismiss = { showSmbConnections = false }
            )
        }

        if (showFtpConnections) {
            FtpConnectionsDialog(
                state = state.ftpState,
                onAction = onAction,
                onDismiss = { showFtpConnections = false }
            )
        }

        if (showSftpConnections) {
            SftpConnectionsDialog(
                state = state.sftpState,
                onAction = onAction,
                onDismiss = { showSftpConnections = false }
            )
        }

        if (showWebDavConnections) {
            WebDavConnectionsDialog(
                state = state.webDavState,
                onAction = onAction,
                onDismiss = { showWebDavConnections = false }
            )
        }

        if (showNextcloudConnections) {
            NextcloudConnectionsDialog(
                state = state.webDavState,
                onAction = onAction,
                onDismiss = { showNextcloudConnections = false }
            )
        }

        if (extractTargetFile != null) {
            if (!isExtracting) {
                FolderPickerDialog(
                    onDismiss = { extractTargetFile = null },
                    onFolderSelected = { path ->
                        isExtracting = true
                        onAction(AppAction.ExtractZip(extractTargetFile!!.path, path))
                    },
                    cornerRoundness = state.cornerRoundness
                )
            } else {
                if (state.extractProgress == null) {
                    isExtracting = false
                    extractTargetFile = null
                } else {
                    val colors = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors
                    com.ripple.filemanager.ui.GradientAlertDialog(
                        onDismissRequest = {},
                        title = {
                            Text(
                                text = "Extracting archive",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = com.ripple.filemanager.ui.theme.LocalAppFont.current,
                                color = colors.text
                            )
                        },
                        text = {
                            Column {
                                Text(
                                    text = stringResource(R.string.extracting_file, extractTargetFile!!.name),
                                    fontFamily = com.ripple.filemanager.ui.theme.LocalAppFont.current,
                                    color = colors.muted
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                com.ripple.filemanager.ui.expressive.ExpressiveWavyLinearProgress(
                                    progress = state.extractProgress ?: 0f,
                                    activeColor = colors.accent,
                                    trackColor = colors.insetCard
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.extraction_progress_percent, ((state.extractProgress ?: 0f) * 100).toInt()),
                                    fontWeight = FontWeight.Medium,
                                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                                    color = colors.text
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = { onAction(AppAction.ToggleExtractPause) },
                                shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(16f),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.ink)
                            ) {
                                Text(if (state.isExtractPaused) "Resume" else "Pause", fontWeight = FontWeight.SemiBold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { onAction(AppAction.CancelExtract) }) {
                                Text(stringResource(R.string.cancel), color = colors.muted)
                            }
                        },
                        containerColor = colors.container,
                        shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(28f)
                    )
                }
            }
        }

        val archiveReduced = com.ripple.filemanager.ui.expressive.ExpressiveMotion.isReducedMotion()
        var lastViewingArchive by remember { mutableStateOf<FileItem?>(null) }
        LaunchedEffect(viewingArchive) {
            if (viewingArchive != null) lastViewingArchive = viewingArchive
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = viewingArchive != null,
            enter = com.ripple.filemanager.ui.expressive.ExpressiveMotion.slideUpEnter(archiveReduced),
            exit = com.ripple.filemanager.ui.expressive.ExpressiveMotion.slideDownExit(archiveReduced)
        ) {
            val activeArchive = viewingArchive ?: lastViewingArchive
            if (activeArchive != null) {
                com.ripple.filemanager.ui.ArchiveBrowserScreen(
                    archiveFile = activeArchive,
                    onClose = { viewingArchive = null },
                    onExtractRequest = { pwd, indices ->
                        pendingArchivePassword = pwd
                        pendingSelectedIndices = indices
                        fileForSafExtraction = activeArchive
                        safExtractLauncher.launch(null)
                        viewingArchive = null
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        
        if (showArchiveOptionsFor != null) {
            val file = showArchiveOptionsFor!!
            // Detect format via magic bytes; fall back to extension while async detection runs
            var isRar by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(file.name.lowercase().endsWith(".rar")) }
            androidx.compose.runtime.LaunchedEffect(file.path) {
                val sourceUri = if (file.path.startsWith("content://")) android.net.Uri.parse(file.path) else android.net.Uri.fromFile(File(file.path))
                isRar = archiveViewModel.detectIsRar(sourceUri)
            }
            com.ripple.filemanager.ui.ArchiveExtractDialog(
                cornerRoundness = state.cornerRoundness,
                archiveName = file.name,
                itemCount = file.size,
                isRar = isRar,
                onExtractHere = { pwd ->
                    val sourceUri = if (file.path.startsWith("content://")) android.net.Uri.parse(file.path) else android.net.Uri.fromFile(File(file.path))
                    val parentDir = File(file.path).parentFile ?: File(state.location)
                    val destUri = android.net.Uri.fromFile(parentDir)
                    archiveViewModel.extract(sourceUri, destUri, pwd, archiveName = file.name)
                    showArchiveOptionsFor = null
                },
                onExtractToNewFolder = { pwd ->
                    val sourceUri = if (file.path.startsWith("content://")) android.net.Uri.parse(file.path) else android.net.Uri.fromFile(File(file.path))
                    if (file.path.startsWith("content://")) {
                        pendingArchivePassword = pwd
                        fileForSafExtraction = file
                        safExtractLauncher.launch(null)
                    } else {
                        val parentDir = File(file.path).parentFile ?: File(state.location)
                        val baseName = if (file.name.endsWith(".tar.gz", true) || file.name.endsWith(".tar.zst", true) || file.name.endsWith(".tar.xz", true) || file.name.endsWith(".tar.bz2", true)) {
                            file.name.substringBeforeLast(".").substringBeforeLast(".")
                        } else {
                            file.name.substringBeforeLast(".")
                        }.ifEmpty { "Extracted" }
                        var targetExtractDir = File(parentDir, baseName)
                        if (targetExtractDir.exists()) {
                            var counter = 1
                            while (targetExtractDir.exists() && (targetExtractDir.list()?.isNotEmpty() == true)) {
                                targetExtractDir = File(parentDir, "$baseName ($counter)")
                                counter++
                            }
                        }
                        targetExtractDir.mkdirs()
                        val destUri = android.net.Uri.fromFile(targetExtractDir)
                        archiveViewModel.extract(sourceUri, destUri, pwd, archiveName = file.name)
                    }
                    showArchiveOptionsFor = null
                },
                onExtractTo = { pwd ->
                    pendingArchivePassword = pwd
                    fileForSafExtraction = file
                    safExtractLauncher.launch(null)
                    showArchiveOptionsFor = null
                },
                onViewContents = {
                    viewingArchive = file
                    showArchiveOptionsFor = null
                },
                onDelete = {
                    onAction(AppAction.ClearSelection)
                    onAction(AppAction.ToggleSelection(file.id))
                    onAction(AppAction.DeleteSelectedFiles)
                    showArchiveOptionsFor = null
                },
                onDismiss = { showArchiveOptionsFor = null }
            )
        }

        val progressState = archiveProgress
        if (progressState is com.ripple.filemanager.archive.ArchiveProgress.Complete) {
            androidx.compose.runtime.LaunchedEffect(progressState) {
                kotlinx.coroutines.delay(1500)
                archiveViewModel.resetState()
                onAction(AppAction.Reload)
            }
        } else if (progressState is com.ripple.filemanager.archive.ArchiveProgress.NeedsPassword) {
            com.ripple.filemanager.ui.ArchivePasswordDialog(
                cornerRoundness = state.cornerRoundness,
                archiveName = "Encrypted Archive",
                attemptFailed = progressState.attemptFailed,
                onSubmit = { password -> archiveViewModel.submitPassword(password) },
                onDismiss = { archiveViewModel.cancelExtraction() }
            )
        } else if (progressState is com.ripple.filemanager.archive.ArchiveProgress.Failed) {
            com.ripple.filemanager.ui.ArchiveFailedDialog(
                cornerRoundness = state.cornerRoundness,
                archiveName = "Extraction Error",
                reason = progressState.reason,
                onDismiss = { archiveViewModel.resetState() }
            )
        }

        if (showMoveToPicker && state.selectedFiles.isNotEmpty()) {
            val selectedItemsForMove = remember(state.selectedFiles, state.files) {
                state.files.filter { it.id in state.selectedFiles }
            }
            val startPath = selectedItemsForMove.firstOrNull()?.path?.let { File(it).parent }
                ?: if (state.location.startsWith("/")) state.location else android.os.Environment.getExternalStorageDirectory().path
            FolderPickerDialog(
                initialPath = startPath,
                title = "MOVE TO FOLDER",
                confirmLabel = "Move here",
                cornerRoundness = state.cornerRoundness,
                onDismiss = { showMoveToPicker = false },
                onFolderSelected = { destPath ->
                    val invalidMove = selectedItemsForMove.any { item ->
                        destPath == item.path || destPath.startsWith("${item.path}/")
                    }
                    if (invalidMove) {
                        onAction(AppAction.ShowToast("Cannot move a folder into itself"))
                    } else {
                        showMoveToPicker = false
                        onAction(AppAction.SetClipboard("cut"))
                        capturedTargetFolderName = File(destPath).name.ifBlank { "Selected Folder" }
                        onAction(AppAction.PasteClipboard(destPath))
                    }
                }
            )
        }

        // Archive Creation Bottom Sheet
        if (showArchiveCreateSheet && filesToArchive.isNotEmpty()) {
            val defaultArchiveName = remember(filesToArchive) {
                val first = filesToArchive.first()
                val baseName = if (first.type == "directory") first.name else first.name.substringBeforeLast('.')
                if (filesToArchive.size == 1) {
                    "${baseName}.zip"
                } else {
                    "${baseName}_archive.zip"
                }
            }
            ArchiveCreateBottomSheet(
                selectedFiles = filesToArchive,
                defaultName = defaultArchiveName,
                onDismissRequest = {
                    showArchiveCreateSheet = false
                },
                onConfirm = { config ->
                    showArchiveCreateSheet = false
                    isArchivingInProgress = true
                    archiveProgressPercent = 0
                    archiveProgressCurrentFile = ""
                    archiveCancelFlag = false
                    targetArchiveName = config.name

                    coroutineScope.launch {
                        try {
                            val firstFile = filesToArchive.firstOrNull()?.path?.let { File(it) }
                            val parentDir = firstFile?.parentFile ?: File(state.location)
                            val finalFileName = if (config.name.lowercase().endsWith(".${config.format.extension}")) {
                                config.name
                            } else {
                                "${config.name}.${config.format.extension}"
                            }
                            val destFile = File(parentDir, finalFileName)
                            val sourceFiles = filesToArchive.mapNotNull { item ->
                                val f = File(item.path)
                                if (f.exists()) f else null
                            }

                            val resultFile = com.ripple.filemanager.archive.ArchiveCreateManager.createArchive(
                                sourceFiles = sourceFiles,
                                destinationFile = destFile,
                                config = config,
                                onProgress = { pct, curFile ->
                                    archiveProgressPercent = pct
                                    archiveProgressCurrentFile = curFile
                                },
                                isCancelled = { archiveCancelFlag },
                                context = context
                            )

                            android.media.MediaScannerConnection.scanFile(
                                context,
                                arrayOf(resultFile.absolutePath),
                                null,
                                null
                            )

                            onAction(AppAction.SetLocation(state.location))
                            isArchivingInProgress = false
                            createdArchiveResult = resultFile
                        } catch (e: Exception) {
                            isArchivingInProgress = false
                            if (e !is kotlin.coroutines.cancellation.CancellationException) {
                                e.printStackTrace()
                                android.widget.Toast.makeText(
                                    context,
                                    "Archive failed: ${e.localizedMessage ?: e.message}",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }
            )
        }

        // Archive Creation Progress Dialog
        if (isArchivingInProgress) {
            ArchiveProgressDialog(
                archiveName = targetArchiveName,
                currentFileName = archiveProgressCurrentFile,
                percent = archiveProgressPercent,
                onCancel = {
                    archiveCancelFlag = true
                }
            )
        }

        // Archive Creation Completed Dialog
        if (createdArchiveResult != null) {
            val createdFile = createdArchiveResult!!
            ArchiveCompletedDialog(
                archiveFile = createdFile,
                onOpenArchive = {
                    val isRar = createdFile.name.lowercase().endsWith(".rar")
                    val archiveItem = FileItem(
                        id = createdFile.absolutePath.hashCode(),
                        path = createdFile.absolutePath,
                        name = createdFile.name,
                        type = if (isRar) "rar" else "zip",
                        kind = "Archive",
                        size = formatSize(createdFile.length()),
                        sizeBytes = createdFile.length(),
                        changed = "",
                        owner = "Me",
                        lastModified = createdFile.lastModified()
                    )
                    createdArchiveResult = null
                    onAction(AppAction.ClearSelection)
                    showArchiveOptionsFor = archiveItem
                },
                onShare = {
                    try {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            createdFile
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "*/*"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Archive"))
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                    createdArchiveResult = null
                    onAction(AppAction.ClearSelection)
                },
                onClose = {
                    createdArchiveResult = null
                    onAction(AppAction.ClearSelection)
                }
            )
        }
        
        if (state.extractResultPath != null) {
            com.ripple.filemanager.ui.GradientAlertDialog(
                onDismissRequest = { onAction(AppAction.ClearExtractResult) },
                title = { com.ripple.filemanager.ui.MonoLabel("EXTRACTION COMPLETE", color = com.ripple.filemanager.ui.theme.SkylineColors.Amber, fontSize = 14) },
                text = { Text(stringResource(R.string.extract_open_prompt)) },
                confirmButton = {
                    TextButton(onClick = { 
                        val path = state.extractResultPath
                        onAction(AppAction.ClearExtractResult)
                        if (path != null) {
                            onAction(AppAction.SetLocation(path))
                        }
                    }) {
                        Text(stringResource(R.string.open_action), color = com.ripple.filemanager.ui.theme.SkylineColors.Amber)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onAction(AppAction.ClearExtractResult) }) {
                        Text(stringResource(R.string.cancel), color = com.ripple.filemanager.ui.theme.SkylineColors.TextDim)
                    }
                },
                containerColor = com.ripple.filemanager.ui.theme.SkylineColors.Surface,
                shape = getDynamicCornerShape(12f, state.cornerRoundness)
            )
        }
        
        if (state.showAiSearchSheet) {
            com.ripple.filemanager.ui.expressive.AiSearchBottomSheet(
                initialQuery = state.query,
                onRunSearch = { prompt -> onAction(AppAction.RunAiSearch(prompt)) },
                onDismissRequest = { onAction(AppAction.SetAiSearchSheetVisible(false)) }
            )
        }

        if (infoDialogFile != null) {
            val targetFile = infoDialogFile!!
            var showRenameForThisFile by remember { mutableStateOf(false) }
            var renameText by remember { mutableStateOf(targetFile.name) }

            if (showRenameForThisFile) {
                com.ripple.filemanager.ui.GradientAlertDialog(
                    onDismissRequest = { showRenameForThisFile = false },
                    title = { com.ripple.filemanager.ui.MonoLabel("RENAME", color = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors.text, fontSize = 14) },
                    text = {
                        OutlinedTextField(
                            value = renameText,
                            onValueChange = { renameText = it },
                            label = { Text("New name") },
                            singleLine = true,
                            shape = getDynamicCornerShape(12f, state.cornerRoundness)
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            if (renameText.isNotBlank()) {
                                onAction(AppAction.RenameFile(targetFile.path, renameText.trim()))
                            }
                            showRenameForThisFile = false
                            infoDialogFile = null
                        }) {
                            Text("SAVE", color = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors.accent)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showRenameForThisFile = false }) {
                            Text("CANCEL", color = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors.muted)
                        }
                    },
                    containerColor = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors.container,
                    shape = getDynamicCornerShape(12f, state.cornerRoundness)
                )
            }

            FileInfoBottomSheet(
                file = targetFile,
                fileDetails = fileDetails,
                onDismissRequest = { infoDialogFile = null },
                onShare = {
                    haptics.tap()
                    infoDialogFile = null
                    val uri = if (targetFile.path.startsWith("content://")) {
                        android.net.Uri.parse(targetFile.path)
                    } else {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(targetFile.path))
                    }
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "*/*"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share ${targetFile.name}"))
                },
                onRename = {
                    haptics.tap()
                    renameText = targetFile.name
                    showRenameForThisFile = true
                },
                onToggleHide = {
                    haptics.tap()
                    infoDialogFile = null
                    val isUnhide = targetFile.name.startsWith(".")
                    if (!isUnhide && !state.hasSeenHideWarning) {
                        pendingHideFiles = listOf(targetFile)
                        showFirstTimeHideWarning = true
                    } else {
                        onAction(AppAction.ToggleHideFiles(listOf(targetFile)))
                    }
                },
                onDelete = {
                    haptics.tap()
                    fileToDelete = targetFile
                    infoDialogFile = null
                    showDeleteConfirm = true
                },
                onToggleLock = {
                    haptics.tap()
                    val fileToLock = targetFile
                    infoDialogFile = null
                    val reason = if (fileToLock.isLocked) com.ripple.filemanager.AuthReason.UNLOCK_FILE else com.ripple.filemanager.AuthReason.LOCK_FILE
                    onAction(com.ripple.filemanager.AppAction.RequestAuth(reason, fileToLock.path, fileId = fileToLock.id, folderName = fileToLock.name))
                },
                onOpenWith = if (targetFile.type != "folder") {
                    {
                        haptics.tap()
                        infoDialogFile = null
                        try {
                            val uri = if (targetFile.path.startsWith("content://")) {
                                android.net.Uri.parse(targetFile.path)
                            } else {
                                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(targetFile.path))
                            }
                            val ext = targetFile.name.substringAfterLast('.', "").lowercase(java.util.Locale.getDefault())
                            val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: when (ext) {
                                "pdf" -> "application/pdf"
                                "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                "doc" -> "application/msword"
                                "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                "xls" -> "application/vnd.ms-excel"
                                "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                                "ppt" -> "application/vnd.ms-powerpoint"
                                "txt", "log", "md", "csv", "xml", "json", "kt", "java", "py", "sh" -> "text/plain"
                                "apk" -> "application/vnd.android.package-archive"
                                "zip" -> "application/zip"
                                "rar" -> "application/x-rar-compressed"
                                "7z" -> "application/x-7z-compressed"
                                "tar" -> "application/x-tar"
                                "gz" -> "application/gzip"
                                "mp3", "m4a", "wav", "flac", "ogg", "aac" -> "audio/*"
                                "mp4", "mkv", "webm", "avi", "mov", "3gp" -> "video/*"
                                "jpg", "jpeg", "png", "webp", "gif", "svg", "bmp" -> "image/*"
                                else -> "*/*"
                            }
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, mime)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            val chooser = Intent.createChooser(intent, "Open with")
                            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(chooser)
                        } catch (e: Exception) {
                            onAction(AppAction.ShowToast("No app available to open this file"))
                        }
                    }
                } else null
            )
        }

        if (state.isDownloading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(stringResource(R.string.downloading_file), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        if (state.incomingNearbyRequest != null) {
            val req = state.incomingNearbyRequest
            com.ripple.filemanager.ui.expressive.IncomingTransferBottomSheet(
                request = req,
                onAccept = {
                    onAction(com.ripple.filemanager.AppAction.NearbyShareAction.AcceptIncoming(req.sessionId))
                },
                onDecline = {
                    onAction(com.ripple.filemanager.AppAction.NearbyShareAction.DeclineIncoming(req.sessionId))
                }
            )
        }

        if (state.receivedFilesPrompt != null) {
            val prompt = state.receivedFilesPrompt
            com.ripple.filemanager.ui.expressive.ReceivedFilesBottomSheet(
                prompt = prompt,
                onOpen = { fileItem ->
                    onAction(com.ripple.filemanager.AppAction.NearbyShareAction.DismissReceivedFilesPrompt)
                    handleFileOpen(fileItem, context, state, focusManager, onAction)
                },
                onOpenFolder = { folderPath ->
                    onAction(com.ripple.filemanager.AppAction.NearbyShareAction.DismissReceivedFilesPrompt)
                    onAction(com.ripple.filemanager.AppAction.NavTabTapped("browse"))
                    onAction(com.ripple.filemanager.AppAction.SetLocation(folderPath, "RippleReceived"))
                },
                onDismiss = {
                    onAction(com.ripple.filemanager.AppAction.NearbyShareAction.DismissReceivedFilesPrompt)
                }
            )
        }

        if (state.incomingSharePrompt != null) {
            val prompt = state.incomingSharePrompt
            com.ripple.filemanager.ui.expressive.SaveToRippleSheet(
                prompt = prompt,
                appName = state.customAppName.ifBlank { "Ripple Files" },
                onSave = { destinationPath ->
                    onAction(com.ripple.filemanager.AppAction.SaveIncomingShare(destinationPath))
                },
                onDismiss = {
                    onAction(com.ripple.filemanager.AppAction.DismissIncomingShare)
                }
            )
        }

        if (showFirstTimeHideWarning) {
            com.ripple.filemanager.ui.GradientAlertDialog(
                onDismissRequest = {
                    showFirstTimeHideWarning = false
                    pendingHideFiles = emptyList()
                },
                title = {
                    Text(
                        "Hiding files",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ExpressiveTheme.colors.text
                    )
                },
                text = {
                    Text(
                        "Hiding renames the file so other apps can't see it. You can unhide it anytime from here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ExpressiveTheme.colors.muted
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showFirstTimeHideWarning = false
                            onAction(AppAction.SetHasSeenHideWarning(true))
                            if (pendingHideFiles.isNotEmpty()) {
                                onAction(AppAction.ToggleHideFiles(pendingHideFiles))
                                if (state.isSelectionMode) {
                                    onAction(AppAction.ClearSelection)
                                }
                                pendingHideFiles = emptyList()
                            }
                        }
                    ) {
                        Text("Got it", color = ExpressiveTheme.colors.accent, fontWeight = FontWeight.Medium)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showFirstTimeHideWarning = false
                            pendingHideFiles = emptyList()
                        }
                    ) {
                        Text(stringResource(R.string.cancel), color = ExpressiveTheme.colors.muted)
                    }
                },
                shape = getDynamicCornerShape(16f, state.cornerRoundness),
                containerColor = ExpressiveTheme.colors.container
            )
        }

        if (state.pendingHideConflict != null) {
            val conflict = state.pendingHideConflict!!
            com.ripple.filemanager.ui.GradientAlertDialog(
                onDismissRequest = {
                    onAction(AppAction.DismissHideConflict)
                },
                title = {
                    Text(
                        "Item already exists",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ExpressiveTheme.colors.text
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "An item named \"${conflict.targetName}\" already exists in this destination.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ExpressiveTheme.colors.text
                        )
                        Text(
                            "Would you like to overwrite it, rename to \"${conflict.suggestedName}\", or skip?",
                            style = MaterialTheme.typography.bodySmall,
                            color = ExpressiveTheme.colors.muted
                        )
                    }
                },
                confirmButton = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                onAction(AppAction.ResolveHideConflict(com.ripple.filemanager.data.core.ConflictResolution.Rename(conflict.suggestedName)))
                            }
                        ) {
                            Text("Rename", color = ExpressiveTheme.colors.accent, fontWeight = FontWeight.Medium)
                        }
                        TextButton(
                            onClick = {
                                onAction(AppAction.ResolveHideConflict(com.ripple.filemanager.data.core.ConflictResolution.Overwrite))
                            }
                        ) {
                            Text("Overwrite", color = ExpressiveTheme.colors.accent, fontWeight = FontWeight.Medium)
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            onAction(AppAction.DismissHideConflict)
                        }
                    ) {
                        Text("Skip", color = ExpressiveTheme.colors.muted)
                    }
                },
                shape = getDynamicCornerShape(16f, state.cornerRoundness),
                containerColor = ExpressiveTheme.colors.container
            )
        }
    }
}

@Composable
fun Sidebar(currentLocation: String, onLocationSelected: (String) -> Unit, cornerRoundness: Float, modifier: Modifier = Modifier) {
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
    Column(
        modifier = modifier.fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.8f)).windowInsetsPadding(WindowInsets.statusBars).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
            Box(modifier = Modifier.size(46.dp).background(MaterialTheme.colorScheme.primary, getDynamicCornerShape(16f, cornerRoundness)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(stringResource(R.string.app_name_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text(stringResource(R.string.app_subtitle), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Button(
            onClick = {},
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = getDynamicCornerShape(27f, cornerRoundness),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.create_action), fontWeight = FontWeight.ExtraBold)
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            NavButton("Home", "home", Icons.Default.Home, currentLocation, cornerRoundness, onLocationSelected)
            NavButton("Recents", "recent", Icons.Default.Schedule, currentLocation, cornerRoundness, onLocationSelected)
            NavButton("Pinned", "pinned", Icons.Default.PushPin, currentLocation, cornerRoundness, onLocationSelected)
            NavButton("Drive", "drive", Icons.Default.Cloud, currentLocation, cornerRoundness, onLocationSelected)
            NavButton("Trash", "trash", Icons.Default.Delete, currentLocation, cornerRoundness, onLocationSelected)
        }
        
        Spacer(modifier = Modifier.weight(1f))
        
        Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh, getDynamicCornerShape(22f, cornerRoundness)).padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.device_storage_label), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.storage_percentage, 64), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(progress = { 0.64f }, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).height(10.dp).clip(getDynamicCornerShape(5f, cornerRoundness)))
            Text(stringResource(R.string.storage_usage_summary, "164 GB", "256 GB", "Photos and videos use the most space."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun NavButton(label: String, id: String, icon: androidx.compose.ui.graphics.vector.ImageVector, currentId: String, cornerRoundness: Float, onSelect: (String) -> Unit) {
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
    val active = if (id == "drive") {
        currentId == "drive" || currentId.startsWith("drive_id:") ||
        currentId == "mega" || currentId.startsWith("mega_id:") ||
        currentId == "dropbox" || currentId.startsWith("dropbox_id:")
    } else if (id == "home") {
        currentId == "home" || currentId.startsWith(android.os.Environment.getExternalStorageDirectory().absolutePath)
    } else {
        currentId == id
    }
    val bg = if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val fg = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    val shape = if (active) getDynamicCornerShape(24f, cornerRoundness) else getDynamicCornerShape(18f, cornerRoundness)
    
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(shape).background(bg).clickable { onSelect(id) }.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, color = fg, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun RippleBottomNav(
    currentLocation: String, 
    onLocationSelected: (String) -> Unit, 
    onTabTapped: (String) -> Unit,
    tapCounters: kotlinx.collections.immutable.ImmutableMap<String, Int>,
    cornerRoundness: Float, 
    modifier: Modifier = Modifier
) {
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
    val items = listOf(
        Triple("home", androidx.compose.material.icons.Icons.Filled.Home, androidx.compose.material.icons.Icons.Outlined.Home),
        Triple("recent", androidx.compose.material.icons.Icons.Filled.Schedule, androidx.compose.material.icons.Icons.Outlined.Schedule),
        Triple("pinned", androidx.compose.material.icons.Icons.Filled.PushPin, androidx.compose.material.icons.Icons.Outlined.PushPin),
        Triple("drive", androidx.compose.material.icons.Icons.Filled.Cloud, androidx.compose.material.icons.Icons.Outlined.Cloud)
    )
    
    val selectedIndex = items.indexOfFirst { (id, _, _) ->
        if (id == "drive") {
            currentLocation == "drive" || currentLocation.startsWith("drive_id:") ||
            currentLocation == "mega" || currentLocation.startsWith("mega_id:") ||
            currentLocation == "dropbox" || currentLocation.startsWith("dropbox_id:")
        } else if (id == "home") {
            currentLocation == "home" || currentLocation.startsWith(android.os.Environment.getExternalStorageDirectory().absolutePath)
        } else {
            currentLocation == id
        }
    }.coerceAtLeast(0)

    val selectedId = items.getOrNull(selectedIndex)?.first ?: "home"

    BottomNavBar(
        items = items.map { (id, activeIcon, inactiveIcon) ->
            val label = when(id) {
                "home"    -> "Home"
                "recent"  -> "Recent"
                "pinned" -> "Pinned"
                "drive"   -> "Cloud"
                else      -> id
            }
            BottomNavItem(id = id, activeIcon = activeIcon, inactiveIcon = inactiveIcon, label = label)
        },
        selectedId = selectedId,
        tapCounters = tapCounters,
        cornerRoundness = cornerRoundness,
        onSelect = { 
            onTabTapped(it)
            onLocationSelected(it) 
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchRenameDialog(
    initialBaseName: String,
    initialExtension: String,
    selectedFileNames: List<String>,
    cornerRoundness: Float,
    onDismiss: () -> Unit,
    onRename: (String, String, Int, Int, Boolean, String) -> Unit,
    onRenameMapped: ((List<String>) -> Unit)? = null
) {
    val colors = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
    var renameModeIndex by remember { mutableStateOf(0) } // 0 = Pattern/Number, 1 = Find & Replace, 2 = Prefix/Suffix

    var baseName by remember { mutableStateOf(initialBaseName) }
    var extension by remember { mutableStateOf(initialExtension) }
    var startNumberStr by remember { mutableStateOf("1") }
    var paddingStr by remember { mutableStateOf("0") }
    var isPrefix by remember { mutableStateOf(false) }
    var numberingStyle by remember { mutableStateOf("None") }

    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var useRegex by remember { mutableStateOf(false) }
    var ignoreCase by remember { mutableStateOf(true) }

    var customPrefix by remember { mutableStateOf("") }
    var customSuffix by remember { mutableStateOf("") }

    val pad = paddingStr.toIntOrNull() ?: 0
    val startNum = startNumberStr.toIntOrNull() ?: 1
    val previewNames = remember(
        renameModeIndex, selectedFileNames, baseName, extension, pad, startNum, isPrefix, numberingStyle,
        findText, replaceText, useRegex, ignoreCase, customPrefix, customSuffix
    ) {
        when (renameModeIndex) {
            1 -> com.ripple.filemanager.data.core.BatchRenameEngine.previewFindReplace(
                selectedFileNames, findText, replaceText, useRegex, ignoreCase, preserveExtension = true
            )
            2 -> com.ripple.filemanager.data.core.BatchRenameEngine.previewPrefixSuffix(
                selectedFileNames, customPrefix, customSuffix, preserveExtension = true
            )
            else -> com.ripple.filemanager.data.core.BatchRenameEngine.previewPatternRename(
                selectedFileNames, baseName, extension, pad, startNum, isPrefix, numberingStyle
            )
        }
    }

    val dialogShape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(28f)
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .wrapContentHeight()
                .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), dialogShape),
            shape = dialogShape,
            color = colors.container
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Batch Rename",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = com.ripple.filemanager.ui.theme.LocalAppFont.current,
                    color = colors.text
                )

                com.ripple.filemanager.ui.expressive.ExpressiveConnectedButtonGroup(
                    options = listOf(
                        com.ripple.filemanager.ui.expressive.ConnectedButtonOption("Pattern"),
                        com.ripple.filemanager.ui.expressive.ConnectedButtonOption("Find/Replace"),
                        com.ripple.filemanager.ui.expressive.ConnectedButtonOption("Add Affix")
                    ),
                    selectedIndex = renameModeIndex,
                    onSelect = { renameModeIndex = it }
                )

                // Live Before -> After Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(com.ripple.filemanager.ui.expressive.dynamicRoundShape(18f))
                        .background(colors.card)
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "LIVE PREVIEW",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent
                        )
                        selectedFileNames.take(4).forEachIndexed { idx, oldName ->
                            val newName = previewNames.getOrElse(idx) { oldName }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = oldName,
                                    fontSize = 12.sp,
                                    color = colors.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text("→", fontSize = 12.sp, color = colors.accent)
                                Text(
                                    text = newName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (selectedFileNames.size > 4) {
                            Text(
                                text = "+${selectedFileNames.size - 4} more files",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.muted
                            )
                        }
                    }
                }

                when (renameModeIndex) {
                    1 -> {
                        OutlinedTextField(
                            value = findText,
                            onValueChange = { findText = it },
                            label = { Text(if (useRegex) "Regex pattern" else "Find text") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(14f)
                        )
                        OutlinedTextField(
                            value = replaceText,
                            onValueChange = { replaceText = it },
                            label = { Text("Replace with") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(14f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.ripple.filemanager.ui.expressive.ExpressiveChip(
                                label = "Regex",
                                selected = useRegex,
                                onClick = { useRegex = !useRegex }
                            )
                            com.ripple.filemanager.ui.expressive.ExpressiveChip(
                                label = "Ignore case",
                                selected = ignoreCase,
                                onClick = { ignoreCase = !ignoreCase }
                            )
                        }
                    }
                    2 -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = customPrefix,
                                onValueChange = { customPrefix = it },
                                label = { Text("Prefix") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(14f)
                            )
                            OutlinedTextField(
                                value = customSuffix,
                                onValueChange = { customSuffix = it },
                                label = { Text("Suffix") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(14f)
                            )
                        }
                    }
                    else -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = baseName,
                                onValueChange = { baseName = it },
                                label = { Text(stringResource(R.string.base_name_label)) },
                                modifier = Modifier.weight(2f),
                                singleLine = true,
                                shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(14f)
                            )
                            OutlinedTextField(
                                value = extension,
                                onValueChange = { extension = it },
                                label = { Text(stringResource(R.string.file_type_label)) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(14f)
                            )
                        }

                        Text(stringResource(R.string.numbering_style_label), style = MaterialTheme.typography.labelMedium, color = colors.text)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf("None", "(1)", "0001").forEach { style ->
                                com.ripple.filemanager.ui.expressive.ExpressiveChip(
                                    label = style,
                                    selected = numberingStyle == style,
                                    onClick = { numberingStyle = style }
                                )
                            }
                        }

                        if (numberingStyle != "None") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = startNumberStr,
                                    onValueChange = { startNumberStr = it },
                                    label = { Text(stringResource(R.string.starts_from_label)) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(14f)
                                )
                                OutlinedTextField(
                                    value = paddingStr,
                                    onValueChange = { paddingStr = it },
                                    label = { Text(stringResource(R.string.leading_zeros_label)) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(14f)
                                )
                            }

                            com.ripple.filemanager.ui.expressive.ExpressiveConnectedButtonGroup(
                                options = listOf(
                                    com.ripple.filemanager.ui.expressive.ConnectedButtonOption(stringResource(R.string.prefix_label)),
                                    com.ripple.filemanager.ui.expressive.ConnectedButtonOption(stringResource(R.string.suffix_label))
                                ),
                                selectedIndex = if (isPrefix) 0 else 1,
                                onSelect = { haptics.tap(); isPrefix = it == 0 }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${selectedFileNames.size} selected",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.cancel), color = colors.muted)
                        }
                        Button(
                            onClick = {
                                if (renameModeIndex != 0 && onRenameMapped != null) {
                                    onRenameMapped(previewNames)
                                } else {
                                    onRename(baseName, extension, pad, startNum, isPrefix, numberingStyle)
                                }
                            },
                            shape = com.ripple.filemanager.ui.expressive.dynamicRoundShape(18f),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.ink)
                        ) {
                            Text(stringResource(R.string.rename_action), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun FabMenuItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    cornerRoundness: Float,
    onClick: () -> Unit
) {
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
    androidx.compose.material3.Surface(
        shape = getDynamicCornerShape(24f, cornerRoundness),
        color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh,
        onClick = onClick
    ) {
        androidx.compose.foundation.layout.Row(
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
        ) {
            androidx.compose.material3.Text(
                text = label,
                style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 12.dp)
            )
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.size(40.dp)
                    .background(
                        androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer,
                        getDynamicCornerShape(20f, cornerRoundness)
                    ),
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) {
                androidx.compose.material3.Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun ViewerPreferenceItem(
    label: String,
    currentValue: String,
    cornerRoundness: Float,
    onValueChange: (String) -> Unit
) {
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
    var expanded by remember { mutableStateOf(false) }
    Surface(
        shape = getDynamicCornerShape(16f, cornerRoundness),
        color = com.ripple.filemanager.ui.theme.SkylineColors.Surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, com.ripple.filemanager.ui.theme.SkylineColors.Border),
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = com.ripple.filemanager.ui.theme.SkylineColors.TextPrimary)
            androidx.compose.foundation.layout.Box {
                Surface(
                    shape = getDynamicCornerShape(12f, cornerRoundness),
                    color = com.ripple.filemanager.ui.theme.SkylineColors.Surface2,
                    border = androidx.compose.foundation.BorderStroke(1.dp, com.ripple.filemanager.ui.theme.SkylineColors.Border),
                    onClick = { expanded = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(currentValue, style = MaterialTheme.typography.bodyMedium, color = com.ripple.filemanager.ui.theme.SkylineColors.TextPrimary)
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.select_content_desc), tint = com.ripple.filemanager.ui.theme.SkylineColors.TextDim, modifier = Modifier.size(18.dp))
                    }
                }
                androidx.compose.material3.DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(stringResource(R.string.in_app_viewer)) },
                        onClick = { onValueChange("In-app"); expanded = false }
                    )
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(stringResource(R.string.device_default_viewer)) },
                        onClick = { onValueChange("Device default"); expanded = false }
                    )
                }
            }
        }
    }
}

fun openFileInExternalApp(context: android.content.Context, file: com.ripple.filemanager.FileItem, defaultMime: String, onShowToast: ((String) -> Unit)? = null) {
    try {
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", java.io.File(file.path))
        val mimeType = when {
            file.name.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
            file.name.endsWith(".html", ignoreCase = true) || file.name.endsWith(".htm", ignoreCase = true) -> "text/html"
            file.name.endsWith(".csv", ignoreCase = true) -> "text/csv"
            file.name.endsWith(".json", ignoreCase = true) -> "application/json"
            file.name.endsWith(".xml", ignoreCase = true) -> "text/xml"
            file.name.endsWith(".txt", ignoreCase = true) || file.name.endsWith(".json", ignoreCase = true) || file.name.endsWith(".md", ignoreCase = true) || file.name.endsWith(".log", ignoreCase = true) || file.name.endsWith(".kt", ignoreCase = true) || file.name.endsWith(".java", ignoreCase = true) || file.name.endsWith(".py", ignoreCase = true) -> "text/plain"
            else -> defaultMime
        }
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = android.content.Intent.createChooser(intent, "Open with").apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    } catch (e: Exception) {
        e.printStackTrace()
        val msg = context.getString(R.string.no_app_found)
        if (onShowToast != null) {
            onShowToast(msg)
        } else {
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
fun GradientProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    trackColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerHigh
) {
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
    val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "gradient")
    val offset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(2000, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        ),
        label = "offset"
    )

    val brush = androidx.compose.ui.graphics.Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.primary
        ),
        start = androidx.compose.ui.geometry.Offset(offset, 0f),
        end = androidx.compose.ui.geometry.Offset(offset + 500f, 0f),
        tileMode = androidx.compose.ui.graphics.TileMode.Mirror
    )

    androidx.compose.foundation.Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val progressWidth = width * progress
        val strokeW = height

        // Draw track
        drawLine(
            color = trackColor,
            start = androidx.compose.ui.geometry.Offset(0f, height / 2),
            end = androidx.compose.ui.geometry.Offset(width, height / 2),
            strokeWidth = strokeW,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )

        // Draw progress with gradient
        if (progressWidth > 0) {
            drawLine(
                brush = brush,
                start = androidx.compose.ui.geometry.Offset(0f, height / 2),
                end = androidx.compose.ui.geometry.Offset(progressWidth, height / 2),
                strokeWidth = strokeW,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
    }
}

@Composable
fun StorageCard(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    titleText: String,
    usedText: String,
    totalText: String,
    freeText: String,
    progress: Float,
    cornerRoundness: Float,
    onClick: () -> Unit
) {
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
        BlueprintCard(
            modifier = modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                ),
            heroEmphasis = false,
            cornerRoundness = cornerRoundness
        ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Top mono label (e.g. LOCAL / GDRIVE) and total size
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                com.ripple.filemanager.ui.MonoLabel(
                    text = titleText.uppercase(),
                    color = com.ripple.filemanager.ui.theme.SkylineColors.TextDim,
                    fontSize = 11
                )
                com.ripple.filemanager.ui.MonoLabel(
                    text = totalText,
                    color = com.ripple.filemanager.ui.theme.SkylineColors.TextDim,
                    fontSize = 10
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Fraunces headline (Free space), allowed to wrap
            Text(
                text = freeText,
                style = MaterialTheme.typography.headlineMedium,
                color = com.ripple.filemanager.ui.theme.SkylineColors.TextPrimary
            )
            
            Spacer(modifier = Modifier.height(4.dp))
            
            // Subline: OF x GB · y GB USED
            com.ripple.filemanager.ui.MonoLabel(
                text = "OF $totalText · $usedText",
                color = com.ripple.filemanager.ui.theme.SkylineColors.TextDim,
                fontSize = 10
            )
        }
    }
}

@Composable
fun AuthDialog(
    reason: com.ripple.filemanager.AuthReason? = null,
    itemName: String? = null,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (password: String?) -> Unit,
    onShowToast: ((String) -> Unit)? = null
) {
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
    val colors = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("sift_prefs", android.content.Context.MODE_PRIVATE) }
    val biometricEnabled = prefs.getBoolean("lock_biometric_enabled", false)
    val hasCustomPassword = prefs.getString("lock_password_hash", null) != null
    var showPasswordField by remember { mutableStateOf(!biometricEnabled) }
    val biometricFailures = remember { mutableStateOf(0) }

    fun triggerBiometrics() {
        if (biometricEnabled && context is androidx.fragment.app.FragmentActivity) {
            val executor = androidx.core.content.ContextCompat.getMainExecutor(context)
            val callback = object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    haptics.tap()
                    onConfirm(null)
                }
                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    biometricFailures.value++
                    if (biometricFailures.value >= 3) {
                        val msg = context.getString(R.string.fingerprint_failed_fallback)
                        if (onShowToast != null) {
                            onShowToast(msg)
                        } else {
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                        }
                        showPasswordField = true
                    }
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    showPasswordField = true
                }
            }
            val biometricPrompt = androidx.biometric.BiometricPrompt(context, executor, callback)
            val promptInfo = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
                .setTitle("Authenticate")
                .setSubtitle(when (reason) {
                    com.ripple.filemanager.AuthReason.LOCK_FILE -> "Verify identity to lock item"
                    com.ripple.filemanager.AuthReason.UNLOCK_FILE -> "Verify identity to unlock item"
                    else -> "Verify identity to open locked item"
                })
                .setAllowedAuthenticators(
                    androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                .build()
            biometricPrompt.authenticate(promptInfo)
        } else {
            showPasswordField = true
        }
    }

    LaunchedEffect(Unit) {
        if (biometricEnabled) {
            triggerBiometrics()
        } else {
            showPasswordField = true
        }
    }

    if (showPasswordField) {
        val titleText = when (reason) {
            com.ripple.filemanager.AuthReason.LOCK_FILE -> "Lock Item"
            com.ripple.filemanager.AuthReason.UNLOCK_FILE -> "Unlock Item"
            com.ripple.filemanager.AuthReason.OPEN_FILE -> "Unlock to Open"
            else -> "Authenticate"
        }
        val icon = when (reason) {
            com.ripple.filemanager.AuthReason.UNLOCK_FILE -> Icons.Outlined.LockOpen
            else -> Icons.Outlined.Lock
        }

        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = colors.container,
            shape = RoundedCornerShape(28.dp),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    com.ripple.filemanager.ui.expressive.CookieIcon(
                        icon = icon,
                        bgColor = colors.card,
                        iconTint = colors.accent,
                        size = 38.dp,
                        lobes = 8
                    )
                    Column {
                        Text(
                            text = titleText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = com.ripple.filemanager.ui.theme.LocalAppFont.current,
                            color = colors.text
                        )
                        if (!itemName.isNullOrEmpty()) {
                            Text(
                                text = itemName,
                                fontSize = 12.sp,
                                fontFamily = com.ripple.filemanager.ui.theme.LocalAppFont.current,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (biometricEnabled) {
                            "Enter your file manager password or use fingerprint authentication."
                        } else {
                            "Enter your file manager password."
                        },
                        fontSize = 13.sp,
                        fontFamily = com.ripple.filemanager.ui.theme.LocalAppFont.current,
                        color = colors.muted
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = {
                            Text(
                                if (hasCustomPassword) stringResource(R.string.enter_global_password)
                                else "Password (default: 0000)",
                                fontFamily = com.ripple.filemanager.ui.theme.LocalAppFont.current
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.card,
                            unfocusedContainerColor = colors.card,
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.line.copy(alpha = colors.lineAlpha),
                            focusedTextColor = colors.text,
                            unfocusedTextColor = colors.text
                        ),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                    tint = colors.muted
                                )
                            }
                        }
                    )

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            fontFamily = com.ripple.filemanager.ui.theme.LocalAppFont.current
                        )
                    }

                    if (biometricEnabled && context is androidx.fragment.app.FragmentActivity) {
                        TextButton(
                            onClick = { triggerBiometrics() },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fingerprint,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Use Fingerprint",
                                color = colors.accent,
                                fontSize = 13.sp,
                                fontFamily = com.ripple.filemanager.ui.theme.LocalAppFont.current
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (password.isNotEmpty()) {
                            haptics.tap()
                            onConfirm(password)
                        }
                    },
                    enabled = password.isNotEmpty(),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.ink,
                        disabledContainerColor = colors.accent.copy(alpha = 0.4f),
                        disabledContentColor = colors.ink.copy(alpha = 0.4f)
                    )
                ) {
                    Text(
                        text = if (reason == com.ripple.filemanager.AuthReason.LOCK_FILE) "Lock" else "Unlock",
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = com.ripple.filemanager.ui.theme.LocalAppFont.current
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = colors.muted,
                        fontFamily = com.ripple.filemanager.ui.theme.LocalAppFont.current
                    )
                }
            }
        )
    }
}

