package com.ripple.filemanager.vault

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.ripple.filemanager.AppAction
import com.ripple.filemanager.AppState
import com.ripple.filemanager.FileItem
import com.ripple.filemanager.haptics.LocalHaptics
import com.ripple.filemanager.ui.FilePickerDialog
import com.ripple.filemanager.ui.appGradientBackground
import com.ripple.filemanager.ui.expressive.*
import com.ripple.filemanager.ui.theme.LocalAppFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(
    state: AppState,
    onAction: (AppAction) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = ExpressiveTheme.colors
    val coroutineScope = rememberCoroutineScope()
    val haptics = LocalHaptics.current

    var isVaultSetup by remember { mutableStateOf(VaultManager.isVaultSetup(context)) }
    var isVaultUnlocked by rememberSaveable { mutableStateOf(false) }

    var isImporting by remember { mutableStateOf(false) }
    var showFilePicker by remember { mutableStateOf(false) }
    var pickerFoldersOnly by remember { mutableStateOf(false) }
    var showAddOptionsSheet by remember { mutableStateOf(false) }
    var vaultRefreshTrigger by remember { mutableIntStateOf(0) }

    // Top-level unconditionally registered ActivityResult launcher for safe fallback system file picking
    val systemPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val data = result.data!!
            val uris = mutableListOf<Uri>()
            data.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i)?.uri?.let { uris.add(it) }
                }
            }
            if (uris.isEmpty()) {
                data.data?.let { uris.add(it) }
            }
            if (uris.isNotEmpty()) {
                isImporting = true
                coroutineScope.launch(Dispatchers.IO) {
                    val count = VaultManager.importFiles(context, uris)
                    withContext(Dispatchers.Main) {
                        isImporting = false
                        vaultRefreshTrigger++
                        haptics.tap()
                        Toast.makeText(context, "Added $count file(s) to Vault", Toast.LENGTH_SHORT).show()
                        onAction(AppAction.Reload)
                    }
                }
            }
        }
    }

    val launchSafeSystemPicker: () -> Unit = {
        try {
            val openDoc = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                type = "*/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                addCategory(Intent.CATEGORY_OPENABLE)
            }
            systemPickerLauncher.launch(openDoc)
        } catch (e: Exception) {
            try {
                val getContent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "*/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
                systemPickerLauncher.launch(Intent.createChooser(getContent, "Select Files"))
            } catch (ex: Exception) {
                Toast.makeText(context, "No file picker available", Toast.LENGTH_SHORT).show()
            }
        }
    }

    BackHandler {
        if (isVaultUnlocked) {
            isVaultUnlocked = false
        }
        onClose()
    }

    val reduced = ExpressiveMotion.isReducedMotion()
    Box(
        modifier = modifier
            .fillMaxSize()
            .appGradientBackground()
    ) {
        val vaultStep = when {
            !isVaultSetup -> 0
            !isVaultUnlocked -> 1
            else -> 2
        }
        AnimatedContent(
            targetState = vaultStep,
            transitionSpec = {
                if (reduced) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    (fadeIn(ExpressiveMotion.FastTween) + scaleIn(initialScale = 0.96f, animationSpec = ExpressiveMotion.SpatialDefault))
                        .togetherWith(fadeOut(ExpressiveMotion.FadeTween) + scaleOut(targetScale = 0.96f, animationSpec = ExpressiveMotion.EffectsFast))
                }
            },
            label = "vault_step_transition"
        ) { step ->
        when (step) {
            0 -> {
                VaultSetupWizard(
                    onSetupCompleted = {
                        isVaultSetup = true
                        isVaultUnlocked = true
                    },
                    onClose = onClose
                )
            }
            1 -> {
                VaultUnlockScreen(
                    onUnlocked = { isVaultUnlocked = true },
                    onClose = onClose
                )
            }
            else -> {
                VaultBrowserScreen(
                    onLock = { isVaultUnlocked = false },
                    onClose = {
                        isVaultUnlocked = false
                        onClose()
                    },
                    onAction = onAction,
                    isImporting = isImporting,
                    onAddClick = { showAddOptionsSheet = true },
                    onAddFilesClick = {
                        pickerFoldersOnly = false
                        showFilePicker = true
                    },
                    onAddFoldersClick = {
                        pickerFoldersOnly = true
                        showFilePicker = true
                    },
                    refreshTrigger = vaultRefreshTrigger
                )
            }
        }
        }

        if (showAddOptionsSheet) {
            ModalBottomSheet(
                onDismissRequest = { showAddOptionsSheet = false },
                containerColor = colors.container,
                shape = RoundedCornerShape(topStart = (28f * cornerScale(0)).dp, topEnd = (28f * cornerScale(1)).dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.muted.copy(alpha = 0.3f))
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Add to Vault",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = LocalAppFont.current,
                        color = colors.text
                    )
                    Text(
                        text = "Items are encrypted and hidden from other apps",
                        fontSize = 12.sp,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted
                    )
                    Spacer(modifier = Modifier.height(20.dp))

                    VaultActionTile(
                        icon = Icons.Outlined.InsertDriveFile,
                        title = "Add Files",
                        onClick = {
                            showAddOptionsSheet = false
                            pickerFoldersOnly = false
                            showFilePicker = true
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    VaultActionTile(
                        icon = Icons.Outlined.Folder,
                        title = "Add Folder",
                        onClick = {
                            showAddOptionsSheet = false
                            pickerFoldersOnly = true
                            showFilePicker = true
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }

        if (showFilePicker) {
            FilePickerDialog(
                title = if (pickerFoldersOnly) "Add Folder to Vault" else "Add Files to Vault",
                confirmText = "Add to Vault",
                allowFolders = true,
                foldersOnly = pickerFoldersOnly,
                cornerRoundness = state.cornerRoundness,
                onDismiss = { showFilePicker = false },
                onFilesSelected = { selectedFiles ->
                    showFilePicker = false
                    if (selectedFiles.isNotEmpty()) {
                        isImporting = true
                        coroutineScope.launch(Dispatchers.IO) {
                            val count = VaultManager.importFilesFromPaths(context, selectedFiles.map { it.path })
                            withContext(Dispatchers.Main) {
                                isImporting = false
                                vaultRefreshTrigger++
                                haptics.tap()
                                Toast.makeText(context, "Added $count item(s) to Vault", Toast.LENGTH_SHORT).show()
                                onAction(AppAction.Reload)
                            }
                        }
                    }
                },
                onOpenSystemPicker = {
                    launchSafeSystemPicker()
                }
            )
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// STEPPER HEADER
// ══════════════════════════════════════════════════════════════════════════════
@Composable
private fun StepperIndicator(currentStep: Int, totalSteps: Int = 3) {
    val colors = ExpressiveTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 1..totalSteps) {
            val isActive = i <= currentStep
            Box(
                modifier = Modifier
                    .width(if (i == currentStep) 24.dp else 8.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (isActive) colors.accent else colors.line.copy(alpha = colors.lineAlpha))
            )
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// VAULT SETUP WIZARD (3 PAGES)
// ══════════════════════════════════════════════════════════════════════════════
@Composable
private fun VaultSetupWizard(
    onSetupCompleted: () -> Unit,
    onClose: () -> Unit
) {
    var step by rememberSaveable { mutableIntStateOf(1) }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var hint by rememberSaveable { mutableStateOf("") }

    AnimatedContent(
        targetState = step,
        transitionSpec = {
            if (targetState > initialState) {
                slideInHorizontally { it } + fadeIn() togetherWith slideOutHorizontally { -it } + fadeOut()
            } else {
                slideInHorizontally { -it } + fadeIn() togetherWith slideOutHorizontally { it } + fadeOut()
            }
        },
        label = "vault_setup_step"
    ) { currentStep ->
        when (currentStep) {
            1 -> {
                VaultSetupStepOne(
                    onContinue = { step = 2 },
                    onClose = onClose
                )
            }
            2 -> {
                VaultSetupStepTwo(
                    initialPassword = password,
                    initialConfirm = confirmPassword,
                    initialHint = hint,
                    onBack = { step = 1 },
                    onContinue = { pwd, conf, hnt ->
                        password = pwd
                        confirmPassword = conf
                        hint = hnt
                        step = 3
                    }
                )
            }
            3 -> {
                VaultSetupStepThree(
                    password = password,
                    hint = hint,
                    onBack = { step = 2 },
                    onFinish = {
                        onSetupCompleted()
                    }
                )
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// PAGE 1: Welcome & Offline / Do Not Forget Notice
// ──────────────────────────────────────────────────────────────────────────────
@Composable
private fun VaultSetupStepOne(
    onContinue: () -> Unit,
    onClose: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val haptics = LocalHaptics.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CookieIconButton(
                onClick = onClose,
                icon = Icons.Default.Close,
                bgColor = colors.card,
                iconTint = colors.text,
                description = "Cancel setup",
                size = 40.dp,
                lobes = 8
            )
            StepperIndicator(currentStep = 1, totalSteps = 3)
            Spacer(modifier = Modifier.width(40.dp))
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Hero cookie icon
        CookieIcon(
            icon = Icons.Outlined.Security,
            bgColor = colors.card,
            iconTint = colors.accent,
            size = 80.dp,
            lobes = 10
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Welcome to Vault",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = LocalAppFont.current,
            color = colors.text,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Zero-knowledge offline file protection",
            fontSize = 14.sp,
            fontFamily = LocalAppFont.current,
            color = colors.muted,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Notice Cards
        SetupInfoCard(
            icon = Icons.Outlined.CloudOff,
            iconTint = colors.accent,
            title = "100% Offline & On-Device",
            description = "Ripple Vault operates strictly on your phone. Your files and encryption keys never leave this device. No servers, no tracking, and no internet access required."
        )

        Spacer(modifier = Modifier.height(12.dp))

        SetupInfoCard(
            icon = Icons.Outlined.KeyOff,
            iconTint = colors.accent,
            title = "No Cloud Recovery Available",
            description = "Because there are zero cloud accounts or remote servers, there is NO 'Forgot Password' email or reset button. Nobody in the world can reset it for you."
        )

        Spacer(modifier = Modifier.height(12.dp))

        SetupInfoCard(
            icon = Icons.Outlined.WarningAmber,
            iconTint = Color(0xFFE6A700),
            title = "Important: Do Not Forget Your Password",
            description = "If you lose your password, your vaulted files cannot be recovered. In the next steps, you will create a password and save a backup text file for safe recovery."
        )

        Spacer(modifier = Modifier.weight(1f, fill = false))
        Spacer(modifier = Modifier.height(32.dp))

        // Next button
        Button(
            onClick = {
                haptics.tap()
                onContinue()
            },
            shape = cornerShape(30f),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.ink
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text(
                text = "Set Up Vault Password",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = LocalAppFont.current
            )
        }
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// PAGE 2: Set Password, Retype Password & Hint
// ──────────────────────────────────────────────────────────────────────────────
@Composable
private fun VaultSetupStepTwo(
    initialPassword: String,
    initialConfirm: String,
    initialHint: String,
    onBack: () -> Unit,
    onContinue: (password: String, confirm: String, hint: String) -> Unit
) {
    val colors = ExpressiveTheme.colors
    val haptics = LocalHaptics.current

    var password by rememberSaveable { mutableStateOf(initialPassword) }
    var confirmPassword by rememberSaveable { mutableStateOf(initialConfirm) }
    var hint by rememberSaveable { mutableStateOf(initialHint) }

    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmVisible by rememberSaveable { mutableStateOf(false) }

    val isMinLength = password.length >= 4
    val isMatching = password.isNotEmpty() && password == confirmPassword
    val isValid = isMinLength && isMatching

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CookieIconButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                bgColor = colors.card,
                iconTint = colors.text,
                description = "Previous step",
                size = 40.dp,
                lobes = 8
            )
            StepperIndicator(currentStep = 2, totalSteps = 3)
            Spacer(modifier = Modifier.width(40.dp))
        }

        Spacer(modifier = Modifier.height(20.dp))

        CookieIcon(
            icon = Icons.Outlined.Lock,
            bgColor = colors.card,
            iconTint = colors.accent,
            size = 64.dp,
            lobes = 8
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Create Vault Password",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = LocalAppFont.current,
            color = colors.text,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Choose a master password and hint. You will need this to unlock your vault.",
            fontSize = 13.sp,
            fontFamily = LocalAppFont.current,
            color = colors.muted,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Input 1: Password
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Vault Password", fontFamily = LocalAppFont.current) },
            placeholder = { Text("At least 4 characters", fontFamily = LocalAppFont.current) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = cornerShape(24f),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.card,
                unfocusedContainerColor = colors.card,
                focusedBorderColor = colors.accent,
                unfocusedBorderColor = colors.line.copy(alpha = colors.lineAlpha),
                focusedTextColor = colors.text,
                unfocusedTextColor = colors.text
            ),
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = colors.muted
                )
            },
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

        Spacer(modifier = Modifier.height(14.dp))

        // Input 2: Retype Password
        OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it },
            label = { Text("Retype Password", fontFamily = LocalAppFont.current) },
            placeholder = { Text("Re-enter master password", fontFamily = LocalAppFont.current) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = cornerShape(24f),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.card,
                unfocusedContainerColor = colors.card,
                focusedBorderColor = if (confirmPassword.isNotEmpty() && !isMatching) MaterialTheme.colorScheme.error else colors.accent,
                unfocusedBorderColor = if (confirmPassword.isNotEmpty() && !isMatching) MaterialTheme.colorScheme.error else colors.line.copy(alpha = colors.lineAlpha),
                focusedTextColor = colors.text,
                unfocusedTextColor = colors.text
            ),
            visualTransformation = if (confirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.LockClock,
                    contentDescription = null,
                    tint = colors.muted
                )
            },
            trailingIcon = {
                IconButton(onClick = { confirmVisible = !confirmVisible }) {
                    Icon(
                        imageVector = if (confirmVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (confirmVisible) "Hide password" else "Show password",
                        tint = colors.muted
                    )
                }
            }
        )

        if (confirmPassword.isNotEmpty() && !isMatching) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Passwords do not match",
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                fontFamily = LocalAppFont.current,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            )
        } else if (password.isNotEmpty() && !isMinLength) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Password must be at least 4 characters",
                color = colors.muted,
                fontSize = 12.sp,
                fontFamily = LocalAppFont.current,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Input 3: Password Hint
        OutlinedTextField(
            value = hint,
            onValueChange = { hint = it },
            label = { Text("Password Hint (Recommended)", fontFamily = LocalAppFont.current) },
            placeholder = { Text("e.g. My first car + hometown", fontFamily = LocalAppFont.current) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = cornerShape(24f),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.card,
                unfocusedContainerColor = colors.card,
                focusedBorderColor = colors.accent,
                unfocusedBorderColor = colors.line.copy(alpha = colors.lineAlpha),
                focusedTextColor = colors.text,
                unfocusedTextColor = colors.text
            ),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Lightbulb,
                    contentDescription = null,
                    tint = colors.muted
                )
            }
        )

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "This hint will appear on the unlock screen if you ever need a clue.",
            color = colors.muted,
            fontSize = 12.sp,
            fontFamily = LocalAppFont.current,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.weight(1f, fill = false))
        Spacer(modifier = Modifier.height(32.dp))

        // Continue button
        Button(
            onClick = {
                if (isValid) {
                    haptics.tap()
                    onContinue(password, confirmPassword, hint)
                }
            },
            enabled = isValid,
            shape = cornerShape(30f),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.ink,
                disabledContainerColor = colors.accent.copy(alpha = 0.35f),
                disabledContentColor = colors.ink.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text(
                text = "Continue to Backup",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = LocalAppFont.current
            )
        }
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// PAGE 3: Save Password as Text File & Recovery Warning
// ──────────────────────────────────────────────────────────────────────────────
@Composable
private fun VaultSetupStepThree(
    password: String,
    hint: String,
    onBack: () -> Unit,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val colors = ExpressiveTheme.colors
    val haptics = LocalHaptics.current
    val coroutineScope = rememberCoroutineScope()

    var isSavedToFile by rememberSaveable { mutableStateOf(false) }
    var isPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var isAcknowledged by rememberSaveable { mutableStateOf(false) }

    val backupContent = remember(password, hint) {
        VaultManager.generateBackupText(password, hint)
    }

    // SAF Create Document launcher for saving as text file
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(backupContent.toByteArray(Charsets.UTF_8))
                }
                isSavedToFile = true
                haptics.tap()
                Toast.makeText(context, "Password backup saved successfully!", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to save file: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CookieIconButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                bgColor = colors.card,
                iconTint = colors.text,
                description = "Previous step",
                size = 40.dp,
                lobes = 8
            )
            StepperIndicator(currentStep = 3, totalSteps = 3)
            Spacer(modifier = Modifier.width(40.dp))
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Warning Cookie Icon
        CookieIcon(
            icon = Icons.Outlined.WarningAmber,
            bgColor = colors.card,
            iconTint = Color(0xFFE6A700),
            size = 64.dp,
            lobes = 8
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Save Password Backup",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = LocalAppFont.current,
            color = colors.text,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Critical recovery step for offline security",
            fontSize = 13.sp,
            fontFamily = LocalAppFont.current,
            color = colors.muted,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Alert Warning Box
        Card(
            shape = cornerShape(28f),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFE6A700).copy(alpha = 0.12f)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE6A700).copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = Color(0xFFE6A700),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Recovery Warning",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LocalAppFont.current,
                        color = colors.text
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Remember: Ripple Files cannot recover your vault if you lose this password. Save this text file now and store it in a secure location (such as external storage, another device, or safe notes).",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontFamily = LocalAppFont.current,
                        color = colors.text
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Password Preview Card
        Card(
            shape = cornerShape(28f),
            colors = CardDefaults.cardColors(containerColor = colors.card),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.line.copy(alpha = colors.lineAlpha)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "VAULT PASSWORD",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = LocalAppFont.current,
                            color = colors.muted,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isPasswordVisible) password else "•".repeat(password.length.coerceAtLeast(8)),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = LocalAppFont.current,
                            color = colors.text
                        )
                    }
                    IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                        Icon(
                            imageVector = if (isPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (isPasswordVisible) "Hide" else "Show",
                            tint = colors.muted
                        )
                    }
                }

                if (hint.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.line.copy(alpha = colors.lineAlpha * 0.5f))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "PASSWORD HINT",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = hint,
                        fontSize = 14.sp,
                        fontFamily = LocalAppFont.current,
                        color = colors.text
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Save as Text File Button
        OutlinedButton(
            onClick = {
                haptics.tap()
                createDocumentLauncher.launch("ripple_vault_password_backup.txt")
            },
            shape = cornerShape(28f),
            border = androidx.compose.foundation.BorderStroke(
                1.5.dp,
                if (isSavedToFile) colors.accent else colors.line.copy(alpha = colors.lineAlpha)
            ),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (isSavedToFile) colors.accent.copy(alpha = 0.12f) else colors.card
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Icon(
                imageVector = if (isSavedToFile) Icons.Outlined.CheckCircle else Icons.Outlined.SaveAlt,
                contentDescription = null,
                tint = if (isSavedToFile) colors.accent else colors.text,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isSavedToFile) "Password Backup Saved ✓" else "Save Password as Text File",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = LocalAppFont.current,
                color = if (isSavedToFile) colors.accent else colors.text
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Share / Copy Backup
        OutlinedButton(
            onClick = {
                haptics.tap()
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = ClipData.newPlainText("Ripple Vault Recovery", backupContent)
                clipboard.setPrimaryClip(clip)

                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Ripple Vault Password Backup")
                    putExtra(Intent.EXTRA_TEXT, backupContent)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share or Save Password"))
            },
            shape = cornerShape(28f),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.line.copy(alpha = colors.lineAlpha)),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.card),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Share,
                contentDescription = null,
                tint = colors.muted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Share or Copy to Safe Notes",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = LocalAppFont.current,
                color = colors.muted
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Acknowledgment Checkbox
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { isAcknowledged = !isAcknowledged }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isAcknowledged,
                onCheckedChange = { isAcknowledged = it },
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.accent,
                    checkmarkColor = colors.ink
                )
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "I understand that without this password, my vaulted files cannot be recovered.",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontFamily = LocalAppFont.current,
                color = colors.text
            )
        }

        Spacer(modifier = Modifier.weight(1f, fill = false))
        Spacer(modifier = Modifier.height(28.dp))

        // Finish setup button
        Button(
            onClick = {
                if (isAcknowledged) {
                    haptics.tap()
                    VaultManager.setupVault(context, password, hint)
                    Toast.makeText(context, "Vault setup completed successfully!", Toast.LENGTH_SHORT).show()
                    onFinish()
                }
            },
            enabled = isAcknowledged,
            shape = cornerShape(30f),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.ink,
                disabledContainerColor = colors.accent.copy(alpha = 0.35f),
                disabledContentColor = colors.ink.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text(
                text = "Finish Setup & Open Vault",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = LocalAppFont.current
            )
        }
    }
}

@Composable
private fun SetupInfoCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    description: String
) {
    val colors = ExpressiveTheme.colors
    Card(
        shape = cornerShape(28f),
        colors = CardDefaults.cardColors(containerColor = colors.card),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.line.copy(alpha = colors.lineAlpha)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            CookieIcon(
                icon = icon,
                bgColor = iconTint.copy(alpha = 0.15f),
                iconTint = iconTint,
                size = 40.dp,
                lobes = 8
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = LocalAppFont.current,
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = description,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontFamily = LocalAppFont.current,
                    color = colors.muted
                )
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// UNLOCK SCREEN (WHEN VAULT IS ALREADY SETUP)
// ══════════════════════════════════════════════════════════════════════════════
@Composable
private fun VaultUnlockScreen(
    onUnlocked: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val colors = ExpressiveTheme.colors
    val haptics = LocalHaptics.current

    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showHint by rememberSaveable { mutableStateOf(false) }

    val prefs = remember { context.getSharedPreferences("sift_prefs", Context.MODE_PRIVATE) }
    val biometricEnabled = remember { prefs.getBoolean("lock_biometric_enabled", false) }
    val hint = remember { VaultManager.getVaultPasswordHint(context) }

    fun triggerBiometrics() {
        if (biometricEnabled && context is androidx.fragment.app.FragmentActivity) {
            val executor = androidx.core.content.ContextCompat.getMainExecutor(context)
            val callback = object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    haptics.tap()
                    onUnlocked()
                }
            }
            val biometricPrompt = androidx.biometric.BiometricPrompt(context, executor, callback)
            val promptInfo = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Vault")
                .setSubtitle("Use your device credential to verify access")
                .setAllowedAuthenticators(
                    androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                .build()
            biometricPrompt.authenticate(promptInfo)
        }
    }

    LaunchedEffect(Unit) {
        if (biometricEnabled) {
            triggerBiometrics()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start
        ) {
            CookieIconButton(
                onClick = onClose,
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                bgColor = colors.card,
                iconTint = colors.text,
                description = "Back",
                size = 40.dp,
                lobes = 8
            )
        }

        Spacer(modifier = Modifier.height(36.dp))

        CookieIcon(
            icon = Icons.Outlined.Lock,
            bgColor = colors.card,
            iconTint = colors.accent,
            size = 72.dp,
            lobes = 8
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Unlock Vault",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = LocalAppFont.current,
            color = colors.text,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Enter your vault password to access your encrypted files",
            fontSize = 13.sp,
            fontFamily = LocalAppFont.current,
            color = colors.muted,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(28.dp))

        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                errorMessage = null
            },
            label = { Text("Vault Password", fontFamily = LocalAppFont.current) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = cornerShape(24f),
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
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                if (password.isNotEmpty()) {
                    if (VaultManager.verifyPassword(context, password)) {
                        haptics.tap()
                        onUnlocked()
                    } else {
                        errorMessage = "Incorrect password. Try again or check your hint."
                    }
                }
            })
        )

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                fontFamily = LocalAppFont.current,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Hint button / expansion
        if (hint.isNotBlank()) {
            TextButton(onClick = { showHint = !showHint }) {
                Icon(
                    imageVector = Icons.Outlined.Lightbulb,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (showHint) "Hide Password Hint" else "Need Help? View Hint",
                    color = colors.accent,
                    fontSize = 13.sp,
                    fontFamily = LocalAppFont.current
                )
            }

            AnimatedVisibility(visible = showHint) {
                Card(
                    shape = cornerShape(22f),
                    colors = CardDefaults.cardColors(containerColor = colors.card),
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.line.copy(alpha = colors.lineAlpha)),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "HINT",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.muted,
                            letterSpacing = 0.8.sp,
                            fontFamily = LocalAppFont.current
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = hint,
                            fontSize = 14.sp,
                            color = colors.text,
                            fontFamily = LocalAppFont.current
                        )
                    }
                }
            }
        }

        if (biometricEnabled && context is androidx.fragment.app.FragmentActivity) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = { triggerBiometrics() }) {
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
                    fontFamily = LocalAppFont.current
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f, fill = false))
        Spacer(modifier = Modifier.height(32.dp))

        // Unlock button
        Button(
            onClick = {
                if (password.isNotEmpty()) {
                    if (VaultManager.verifyPassword(context, password)) {
                        haptics.tap()
                        onUnlocked()
                    } else {
                        errorMessage = "Incorrect password. Try again or check your hint."
                    }
                }
            },
            enabled = password.isNotEmpty(),
            shape = cornerShape(30f),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.ink,
                disabledContainerColor = colors.accent.copy(alpha = 0.35f),
                disabledContentColor = colors.ink.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text(
                text = "Unlock Vault",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = LocalAppFont.current
            )
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// VAULT BROWSER SCREEN (UNLOCKED STATE)
// ══════════════════════════════════════════════════════════════════════════════
private data class VaultCategoryItem(
    val key: String,
    val title: String,
    val icon: ImageVector,
    val pastelKey: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultBrowserScreen(
    onLock: () -> Unit,
    onClose: () -> Unit,
    onAction: (AppAction) -> Unit,
    isImporting: Boolean,
    onAddClick: () -> Unit,
    onAddFilesClick: () -> Unit,
    onAddFoldersClick: () -> Unit,
    refreshTrigger: Int
) {
    val context = LocalContext.current
    val colors = ExpressiveTheme.colors
    val haptics = LocalHaptics.current
    val coroutineScope = rememberCoroutineScope()

    var currentVaultDir by remember { mutableStateOf<File?>(null) }
    var vaultFiles by remember { mutableStateOf(VaultManager.getVaultFiles(context, currentVaultDir)) }
    var selectedFileForMenu by remember { mutableStateOf<FileItem?>(null) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var isSelectionMode by remember { mutableStateOf(false) }
    val selectedPaths = remember { mutableStateListOf<String>() }
    var isRestoring by remember { mutableStateOf(false) }

    val vaultRoot = remember { VaultManager.getVaultDirectory(context) }

    fun navigateUp() {
        val parent = currentVaultDir?.parentFile
        if (parent != null && parent.absolutePath.startsWith(vaultRoot.absolutePath) && parent.absolutePath != vaultRoot.absolutePath) {
            currentVaultDir = parent
        } else {
            currentVaultDir = null
        }
    }

    BackHandler(enabled = isSelectionMode || currentVaultDir != null) {
        if (isSelectionMode) {
            isSelectionMode = false
            selectedPaths.clear()
        } else if (currentVaultDir != null) {
            navigateUp()
        }
    }

    LaunchedEffect(refreshTrigger, currentVaultDir) {
        vaultFiles = VaultManager.getVaultFiles(context, currentVaultDir)
    }

    fun refreshFiles() {
        vaultFiles = VaultManager.getVaultFiles(context, currentVaultDir)
        selectedPaths.retainAll(vaultFiles.map { it.path })
        if (selectedPaths.isEmpty()) {
            isSelectionMode = false
        }
    }

    fun restoreSelectedFiles() {
        val filesToRestore = vaultFiles.filter { selectedPaths.contains(it.path) }
        if (filesToRestore.isEmpty()) return
        isRestoring = true
        coroutineScope.launch(Dispatchers.IO) {
            val count = VaultManager.restoreFiles(context, filesToRestore)
            withContext(Dispatchers.Main) {
                isRestoring = false
                isSelectionMode = false
                selectedPaths.clear()
                refreshFiles()
                onAction(AppAction.Reload)
                Toast.makeText(
                    context,
                    "Restored $count item${if (count == 1) "" else "s"} to internal storage",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val categories = remember {
        listOf(
            VaultCategoryItem("image", "Images", Icons.Outlined.Image, "images"),
            VaultCategoryItem("video", "Videos", Icons.Outlined.Videocam, "videos"),
            VaultCategoryItem("audio", "Audio", Icons.Outlined.MusicNote, "audio"),
            VaultCategoryItem("doc", "Docs", Icons.Outlined.Description, "docs"),
            VaultCategoryItem("folder", "Folders", Icons.Outlined.Folder, "folders"),
            VaultCategoryItem("archive", "Archives", Icons.Outlined.FolderZip, "archives"),
            VaultCategoryItem("other", "Other", Icons.AutoMirrored.Outlined.InsertDriveFile, "large"),
            VaultCategoryItem("all", "All Files", Icons.Outlined.GridView, "downloads")
        )
    }

    fun matchesCategory(file: FileItem, key: String): Boolean {
        return when (key) {
            "image" -> file.type == "image"
            "video" -> file.type == "video"
            "audio" -> file.type == "audio"
            "doc" -> file.type == "doc"
            "folder" -> file.type == "folder" || file.kind == "folder"
            "archive" -> file.type == "archive"
            "other" -> file.type !in setOf("image", "video", "audio", "doc", "archive", "folder")
            "all" -> true
            else -> true
        }
    }

    fun getCategorySubtitle(key: String): String {
        val matches = vaultFiles.filter { matchesCategory(it, key) }
        if (matches.isEmpty()) return "0 items"
        val bytes = matches.sumOf { it.sizeBytes }
        return if (bytes > 0L) {
            android.text.format.Formatter.formatFileSize(context, bytes)
        } else {
            "${matches.size} items"
        }
    }

    val displayFiles = remember(vaultFiles, selectedCategory) {
        if (selectedCategory == null || selectedCategory == "all") {
            vaultFiles
        } else {
            vaultFiles.filter { matchesCategory(it, selectedCategory!!) }
        }
    }

    val totalBytes = remember(vaultFiles) { vaultFiles.sumOf { it.sizeBytes } }
    val formattedTotalSize = remember(totalBytes) {
        android.text.format.Formatter.formatFileSize(context, totalBytes)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            if (isSelectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CookieIconButton(
                            onClick = {
                                haptics.tap()
                                isSelectionMode = false
                                selectedPaths.clear()
                            },
                            icon = Icons.Default.Close,
                            bgColor = colors.card,
                            iconTint = colors.text,
                            description = "Close selection",
                            size = 40.dp,
                            lobes = 8
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "${selectedPaths.size} selected",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = LocalAppFont.current,
                                color = colors.text
                            )
                            val selBytes = displayFiles.filter { selectedPaths.contains(it.path) }.sumOf { it.sizeBytes }
                            if (selBytes > 0L) {
                                Text(
                                    text = android.text.format.Formatter.formatFileSize(context, selBytes),
                                    fontSize = 12.sp,
                                    fontFamily = LocalAppFont.current,
                                    color = colors.muted
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val allSelected = displayFiles.isNotEmpty() && selectedPaths.size >= displayFiles.size
                        CookieIconButton(
                            onClick = {
                                haptics.tap()
                                if (allSelected) {
                                    selectedPaths.clear()
                                } else {
                                    selectedPaths.clear()
                                    selectedPaths.addAll(displayFiles.map { it.path })
                                }
                            },
                            icon = if (allSelected) Icons.Default.Deselect else Icons.Default.SelectAll,
                            bgColor = colors.card,
                            iconTint = if (allSelected) colors.accent else colors.text,
                            description = if (allSelected) "Deselect All" else "Select All",
                            size = 40.dp,
                            lobes = 8
                        )

                        CookieIconButton(
                            onClick = {
                                if (selectedPaths.isNotEmpty()) {
                                    haptics.tap()
                                    restoreSelectedFiles()
                                }
                            },
                            icon = Icons.Outlined.SettingsBackupRestore,
                            bgColor = if (selectedPaths.isNotEmpty()) colors.accent else colors.card,
                            iconTint = if (selectedPaths.isNotEmpty()) colors.ink else colors.muted,
                            description = "Restore to Storage",
                            size = 40.dp,
                            lobes = 8
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CookieIconButton(
                            onClick = {
                                if (currentVaultDir != null) {
                                    haptics.tap()
                                    navigateUp()
                                } else {
                                    onClose()
                                }
                            },
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            bgColor = colors.card,
                            iconTint = colors.text,
                            description = if (currentVaultDir != null) "Back" else "Back and Lock",
                            size = 40.dp,
                            lobes = 8
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = currentVaultDir?.name ?: "Vault",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = LocalAppFont.current,
                                color = colors.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${vaultFiles.size} protected item${if (vaultFiles.size == 1) "" else "s"}",
                                fontSize = 12.sp,
                                fontFamily = LocalAppFont.current,
                                color = colors.muted
                            )
                        }
                    }

                    // Lock Vault button
                    CookieIconButton(
                        onClick = {
                            haptics.tap()
                            onLock()
                        },
                        icon = Icons.Outlined.Lock,
                        bgColor = colors.card,
                        iconTint = colors.accent,
                        description = "Lock Vault",
                        size = 40.dp,
                        lobes = 8
                    )
                }
            }
        },
        floatingActionButton = {
            if (isSelectionMode) {
                if (selectedPaths.isNotEmpty()) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            haptics.tap()
                            restoreSelectedFiles()
                        },
                        containerColor = colors.accent,
                        contentColor = colors.ink,
                        shape = cornerShape(24f),
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.SettingsBackupRestore,
                                contentDescription = "Restore to Internal Storage",
                                tint = colors.ink
                            )
                        },
                        text = {
                            Text(
                                text = "Restore (${selectedPaths.size})",
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = LocalAppFont.current
                            )
                        }
                    )
                }
            } else {
                ExtendedFloatingActionButton(
                    onClick = {
                        haptics.tap()
                        onAddClick()
                    },
                    containerColor = colors.accent,
                    contentColor = colors.ink,
                    shape = cornerShape(24f),
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Add to Vault",
                            tint = colors.ink
                        )
                    },
                    text = {
                        Text(
                            text = "Add to Vault",
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = LocalAppFont.current
                        )
                    }
                )
            }
        }
    ) { paddingValues ->
        if (isImporting || isRestoring) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = colors.accent)
                    if (isRestoring) {
                        Text(
                            text = "Restoring files...",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = LocalAppFont.current,
                            color = colors.muted
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(bottom = 96.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Overview Storage Card (only at vault root)
                if (currentVaultDir == null) {
                    item {
                        SectionContainer(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CookieIcon(
                                    icon = Icons.Outlined.Security,
                                    bgColor = colors.accent,
                                    iconTint = colors.ink,
                                    size = 52.dp,
                                    lobes = 10
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Encrypted Vault",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = LocalAppFont.current,
                                        color = colors.text
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Offline isolated storage • Invisible to other apps",
                                        fontSize = 12.sp,
                                        fontFamily = LocalAppFont.current,
                                        color = colors.muted
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            color = colors.card,
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text(
                                                text = "$formattedTotalSize used",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                fontFamily = LocalAppFont.current,
                                                color = colors.text,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Surface(
                                            color = colors.card,
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text(
                                                text = "${vaultFiles.size} protected",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                fontFamily = LocalAppFont.current,
                                                color = colors.text,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Categories Grid (only at vault root)
                    item {
                        SectionContainer(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Categories",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = LocalAppFont.current,
                                        color = colors.text
                                    )
                                    if (selectedCategory != null) {
                                        Text(
                                            text = "Clear filter",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFamily = LocalAppFont.current,
                                            color = colors.accent,
                                            modifier = Modifier.clickable {
                                                haptics.tap()
                                                selectedCategory = null
                                            }
                                        )
                                    }
                                }

                                // Row 1 (4 items)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    categories.take(4).forEach { cat ->
                                        VaultCategoryCookieTile(
                                            item = cat,
                                            subtitle = getCategorySubtitle(cat.key),
                                            isSelected = selectedCategory == cat.key,
                                            onClick = {
                                                haptics.tap()
                                                selectedCategory = if (selectedCategory == cat.key) null else cat.key
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                // Row 2 (4 items)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    categories.drop(4).take(4).forEach { cat ->
                                        VaultCategoryCookieTile(
                                            item = cat,
                                            subtitle = getCategorySubtitle(cat.key),
                                            isSelected = if (cat.key == "all") selectedCategory == null else selectedCategory == cat.key,
                                            onClick = {
                                                haptics.tap()
                                                selectedCategory = if (cat.key == "all" || selectedCategory == cat.key) null else cat.key
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Section Title
                item {
                    val categoryTitle = categories.find { it.key == selectedCategory }?.title
                    val sectionTitle = when {
                        currentVaultDir != null -> currentVaultDir!!.name
                        categoryTitle != null && selectedCategory != "all" -> "$categoryTitle in Vault"
                        else -> "All Items in Vault"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = sectionTitle,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = LocalAppFont.current,
                            color = colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${displayFiles.size} items",
                            fontSize = 12.sp,
                            fontFamily = LocalAppFont.current,
                            color = colors.muted
                        )
                    }
                }

                // 4. File items or Empty State
                if (vaultFiles.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CookieIcon(
                                icon = if (currentVaultDir != null) Icons.Outlined.FolderOpen else Icons.Outlined.Security,
                                bgColor = colors.card,
                                iconTint = colors.accent,
                                size = 64.dp,
                                lobes = 10
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = if (currentVaultDir != null) "Folder is Empty" else "Your Vault is Empty",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = LocalAppFont.current,
                                color = colors.text,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (currentVaultDir != null) "No items found in this folder." else "Import private photos, videos, documents, or entire folders here. Items are hidden from internal storage and other apps.",
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                fontFamily = LocalAppFont.current,
                                color = colors.muted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        haptics.tap()
                                        onAddFilesClick()
                                    },
                                    shape = cornerShape(28f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.ink
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.InsertDriveFile,
                                        contentDescription = null,
                                        tint = colors.ink,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Add Files",
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = LocalAppFont.current
                                    )
                                }

                                Button(
                                    onClick = {
                                        haptics.tap()
                                        onAddFoldersClick()
                                    },
                                    shape = cornerShape(28f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.card,
                                        contentColor = colors.text
                                    ),
                                    border = BorderStroke(1.dp, colors.line.copy(alpha = colors.lineAlpha * 0.6f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Folder,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Add Folder",
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = LocalAppFont.current
                                    )
                                }
                            }
                        }
                    }
                } else if (displayFiles.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No files found in this category",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = LocalAppFont.current,
                                color = colors.muted
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            TextButton(onClick = { selectedCategory = null }) {
                                Text("Show all items", color = colors.accent, fontFamily = LocalAppFont.current)
                            }
                        }
                    }
                } else {
                    items(displayFiles, key = { it.path }) { file ->
                        val isSelected = selectedPaths.contains(file.path)
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            VaultFileItemRow(
                                file = file,
                                isSelected = isSelected,
                                isSelectionMode = isSelectionMode,
                                onClick = {
                                    haptics.tap()
                                    if (isSelectionMode) {
                                        if (isSelected) {
                                            selectedPaths.remove(file.path)
                                        } else {
                                            selectedPaths.add(file.path)
                                        }
                                    } else {
                                        if (file.type == "folder" || file.kind == "folder") {
                                            currentVaultDir = File(file.path)
                                        } else {
                                            onAction(AppAction.ViewFile(file))
                                        }
                                    }
                                },
                                onLongClick = {
                                    haptics.tap()
                                    if (!isSelectionMode) {
                                        isSelectionMode = true
                                        selectedPaths.add(file.path)
                                    } else {
                                        if (isSelected) {
                                            selectedPaths.remove(file.path)
                                        } else {
                                            selectedPaths.add(file.path)
                                        }
                                    }
                                },
                                onMenuClick = {
                                    haptics.tap()
                                    selectedFileForMenu = file
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // File Action Bottom Sheet
    if (selectedFileForMenu != null) {
        val targetFile = selectedFileForMenu!!
        val isFolder = targetFile.type == "folder" || targetFile.kind == "folder"
        ModalBottomSheet(
            onDismissRequest = { selectedFileForMenu = null },
            containerColor = colors.container,
            shape = RoundedCornerShape(topStart = (28f * cornerScale(0)).dp, topEnd = (28f * cornerScale(1)).dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = targetFile.name,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = LocalAppFont.current,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${targetFile.size} • ${targetFile.changed}",
                    fontSize = 12.sp,
                    fontFamily = LocalAppFont.current,
                    color = colors.muted
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Action rows
                if (isFolder) {
                    VaultActionTile(
                        icon = Icons.Outlined.FolderOpen,
                        title = "Open Folder",
                        onClick = {
                            selectedFileForMenu = null
                            currentVaultDir = File(targetFile.path)
                        }
                    )
                } else {
                    VaultActionTile(
                        icon = Icons.Outlined.FileOpen,
                        title = "Open / View",
                        onClick = {
                            selectedFileForMenu = null
                            onAction(AppAction.ViewFile(targetFile))
                        }
                    )
                }

                VaultActionTile(
                    icon = Icons.Outlined.SettingsBackupRestore,
                    title = "Restore to Internal Storage",
                    onClick = {
                        selectedFileForMenu = null
                        coroutineScope.launch(Dispatchers.IO) {
                            val success = VaultManager.restoreFile(context, targetFile)
                            withContext(Dispatchers.Main) {
                                if (success) {
                                    refreshFiles()
                                    onAction(AppAction.Reload)
                                    Toast.makeText(context, "Restored ${targetFile.name} to internal storage", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Failed to restore", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                )

                VaultActionTile(
                    icon = Icons.Outlined.FileDownload,
                    title = "Export to Downloads",
                    onClick = {
                        selectedFileForMenu = null
                        val success = VaultManager.exportFile(context, targetFile)
                        if (success) {
                            Toast.makeText(context, "Exported ${targetFile.name} to Downloads", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Failed to export", Toast.LENGTH_SHORT).show()
                        }
                    }
                )

                if (!isFolder) {
                    VaultActionTile(
                        icon = Icons.Outlined.Share,
                        title = "Share",
                        onClick = {
                            selectedFileForMenu = null
                            try {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(targetFile.path))
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "*/*"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share ${targetFile.name}"))
                            } catch (e: Exception) {
                                Toast.makeText(context, "Cannot share: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }

                VaultActionTile(
                    icon = Icons.Outlined.Delete,
                    title = "Delete Permanently",
                    titleColor = colors.accent,
                    iconTint = colors.accent,
                    onClick = {
                        selectedFileForMenu = null
                        VaultManager.deleteFile(context, targetFile)
                        refreshFiles()
                        Toast.makeText(context, "Deleted from Vault", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }
}

@Composable
private fun VaultCategoryCookieTile(
    item: VaultCategoryItem,
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ExpressiveTheme.colors
    val pastel = ExpressiveTokens.categoryPastel(item.pastelKey)
    val roundness = LocalCornerRoundness.current
    val tileRadius = (30f * (roundness * 2).coerceIn(0f, 2f)).dp
    val tileShape = RoundedCornerShape(tileRadius)
    val onPastel = ExpressiveTokens.OnPastel

    val tileBg = pastel

    val borderColor = if (isSelected) colors.text else Color.Transparent
    val borderWidth = if (isSelected) 3.dp else 0.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(tileShape)
            .background(tileBg)
            .border(borderWidth, borderColor, tileShape)
            .pressScale(0.95f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 14.dp, horizontal = 2.dp)
    ) {
        CookieIcon(
            icon = item.icon,
            bgColor = onPastel,
            iconTint = pastel,
            size = 46.dp,
            lobes = cookieLobesForName(item.pastelKey)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = item.title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = LocalAppFont.current,
            color = onPastel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (subtitle.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = LocalAppFont.current,
                color = onPastel.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultFileItemRow(
    file: FileItem,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    val roundness = LocalCornerRoundness.current
    val rowShape = RoundedCornerShape((28f * (roundness * 2).coerceIn(0f, 2f)).dp)
    Card(
        shape = rowShape,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) colors.card else colors.container
        ),
        border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, colors.accent) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpressiveFileThumbnail(
                file = file,
                isSelected = isSelected,
                size = 48.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = LocalAppFont.current,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${file.size} • ${file.changed}",
                    fontSize = 12.sp,
                    fontFamily = LocalAppFont.current,
                    color = colors.muted
                )
            }
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = colors.accent,
                        checkmarkColor = colors.ink,
                        uncheckedColor = colors.muted
                    )
                )
            } else {
                IconButton(onClick = onMenuClick) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Options",
                        tint = colors.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultActionTile(
    icon: ImageVector,
    title: String,
    titleColor: Color = ExpressiveTheme.colors.text,
    iconTint: Color = ExpressiveTheme.colors.text,
    onClick: () -> Unit
) {
    val colors = ExpressiveTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cornerShape(24f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CookieIcon(
            icon = icon,
            bgColor = colors.card,
            iconTint = iconTint,
            size = 44.dp,
            lobes = 8
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = LocalAppFont.current,
            color = titleColor
        )
    }
}
