package com.ripple.filemanager.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ripple.filemanager.R
import com.ripple.filemanager.data.smb.DiscoveredSmbHost
import com.ripple.filemanager.data.smb.SmbConnection
import com.ripple.filemanager.data.smb.SmbNetworkScanner
import com.ripple.filemanager.ui.expressive.ConnectedButtonOption
import com.ripple.filemanager.ui.expressive.CookieIcon
import com.ripple.filemanager.ui.expressive.ExpressiveChip
import com.ripple.filemanager.ui.expressive.ExpressiveConnectedButtonGroup
import com.ripple.filemanager.ui.expressive.ExpressiveTheme
import com.ripple.filemanager.ui.expressive.ExpressiveTokens
import com.ripple.filemanager.ui.expressive.cornerScale
import com.ripple.filemanager.ui.expressive.cornerShape
import com.ripple.filemanager.ui.theme.LocalAppFont
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmbFormDialog(
    initialConnection: SmbConnection? = null,
    initialPassword: String = "",
    onSave: (SmbConnection, String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = com.ripple.filemanager.haptics.LocalHaptics.current
    val colors = ExpressiveTheme.colors
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val isEditing = initialConnection != null
    // Mode 0 = Search local Wi-Fi network, Mode 1 = Manual / Abroad IP
    var setupMode by remember(initialConnection?.id) {
        mutableIntStateOf(if (isEditing) 1 else 0)
    }

    var displayName by remember(initialConnection?.id) { mutableStateOf(initialConnection?.displayName.orEmpty()) }
    var host by remember(initialConnection?.id) { mutableStateOf(initialConnection?.host.orEmpty()) }
    var port by remember(initialConnection?.id) { mutableStateOf((initialConnection?.port ?: 445).toString()) }
    var shareName by remember(initialConnection?.id) { mutableStateOf(initialConnection?.shareName.orEmpty()) }
    var domain by remember(initialConnection?.id) { mutableStateOf(initialConnection?.domain.orEmpty()) }
    var isGuest by remember(initialConnection?.id) {
        mutableStateOf(initialConnection != null && initialConnection.username.isBlank())
    }
    var username by remember(initialConnection?.id) { mutableStateOf(initialConnection?.username.orEmpty()) }
    var password by remember(initialConnection?.id) { mutableStateOf(initialPassword) }
    var passwordVisible by remember { mutableStateOf(false) }

    var showAbroadSection by remember(initialConnection?.id) {
        mutableStateOf(initialConnection?.effectiveRemoteHost()?.isNotBlank() == true)
    }
    var remoteHost by remember(initialConnection?.id) { mutableStateOf(initialConnection?.effectiveRemoteHost().orEmpty()) }
    var remotePort by remember(initialConnection?.id) {
        mutableStateOf((initialConnection?.remotePort ?: initialConnection?.port ?: 445).toString())
    }

    var scanEpoch by remember { mutableIntStateOf(0) }
    var isScanning by remember { mutableStateOf(false) }
    var discoveredHosts by remember { mutableStateOf<List<DiscoveredSmbHost>>(emptyList()) }

    var isProbingShares by remember { mutableStateOf(false) }
    var discoveredShares by remember { mutableStateOf<List<String>>(emptyList()) }
    var shareProbeNote by remember { mutableStateOf<String?>(null) }

    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(setupMode, scanEpoch) {
        if (setupMode == 0) {
            isScanning = true
            discoveredHosts = emptyList()
            try {
                SmbNetworkScanner.discoverHosts(context).collect { hosts ->
                    discoveredHosts = hosts
                }
            } finally {
                isScanning = false
            }
        } else {
            isScanning = false
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.line.copy(alpha = colors.lineAlpha),
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.muted
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = colors.container,
        shape = RoundedCornerShape(topStart = (44f * cornerScale(0)).dp, topEnd = (44f * cornerScale(1)).dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.container)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 16.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.muted.copy(alpha = 0.4f))
                    .align(Alignment.CenterHorizontally)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pastel = ExpressiveTokens.categoryPastel("large")
                CookieIcon(
                    icon = Icons.Outlined.Dns,
                    bgColor = pastel,
                    size = 60.dp,
                    lobes = 8
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEditing) "Edit Samba Storage" else stringResource(R.string.add_smb_connection_title),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = LocalAppFont.current,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (setupMode == 0) "Search local network or enter remote IP later" else "Enter LAN, VPN, or remote IP address",
                        fontSize = 13.sp,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Mode selector: Search Network (Wi-Fi) vs Manual / Abroad
            ExpressiveConnectedButtonGroup(
                options = listOf(
                    ConnectedButtonOption("Search Network", Icons.Outlined.WifiFind),
                    ConnectedButtonOption("Manual / Abroad", Icons.Outlined.Public)
                ),
                selectedIndex = setupMode,
                onSelect = {
                    haptics.tap()
                    setupMode = it
                },
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Scrollable Content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (error != null) {
                    Text(
                        text = error!!,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        fontFamily = LocalAppFont.current
                    )
                }

                // Local Network Scanner Card (when Search Network mode is active)
                AnimatedVisibility(visible = setupMode == 0) {
                    val scanCardShape = cornerShape(22f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(scanCardShape)
                            .background(colors.card)
                            .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), scanCardShape)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.accent
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Wifi,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = when {
                                        isScanning && discoveredHosts.isEmpty() -> "Searching Wi-Fi network for SMB shares…"
                                        isScanning -> "Scanning… found ${discoveredHosts.size} device(s)"
                                        discoveredHosts.isEmpty() -> "No SMB devices found on this Wi-Fi"
                                        else -> "Found ${discoveredHosts.size} device(s) — tap to select"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = LocalAppFont.current,
                                    color = colors.text
                                )
                            }

                            TextButton(
                                onClick = {
                                    haptics.tap()
                                    scanEpoch++
                                },
                                enabled = !isScanning,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Rescan",
                                    tint = colors.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Rescan",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent
                                )
                            }
                        }

                        if (discoveredHosts.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                discoveredHosts.forEach { device ->
                                    val isSelected = host.trim() == device.ipAddress
                                    val itemShape = cornerShape(16f)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(itemShape)
                                            .background(if (isSelected) colors.accent.copy(alpha = 0.16f) else colors.insetCard)
                                            .border(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                color = if (isSelected) colors.accent else colors.line.copy(alpha = colors.lineAlpha),
                                                shape = itemShape
                                            )
                                            .clickable {
                                                haptics.tap()
                                                host = device.ipAddress
                                                port = device.port.toString()
                                                if (displayName.isBlank() || discoveredHosts.any { it.displayName == displayName || it.ipAddress == displayName }) {
                                                    displayName = device.displayName
                                                }
                                                discoveredShares = emptyList()
                                                shareProbeNote = null
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Computer,
                                            contentDescription = null,
                                            tint = if (isSelected) colors.accent else colors.text,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = device.displayName,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = LocalAppFont.current,
                                                color = colors.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${device.ipAddress}:${device.port} · ${device.source}",
                                                fontSize = 11.sp,
                                                fontFamily = LocalAppFont.current,
                                                color = colors.muted
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = colors.accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (!isScanning) {
                            Text(
                                text = "Make sure Samba / Windows File Sharing is enabled on the same Wi-Fi, or tap \"Manual / Abroad\" above to enter an IP directly.",
                                fontSize = 12.sp,
                                fontFamily = LocalAppFont.current,
                                color = colors.muted
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text(stringResource(R.string.display_name_hint), fontFamily = LocalAppFont.current) },
                    singleLine = true,
                    shape = cornerShape(24f),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = {
                            host = it
                            discoveredShares = emptyList()
                        },
                        label = {
                            Text(
                                text = if (setupMode == 0) "Local Host / IP (from scan or manual)" else "Host / IP / Tailscale / DDNS",
                                fontFamily = LocalAppFont.current
                            )
                        },
                        singleLine = true,
                        shape = cornerShape(24f),
                        colors = fieldColors,
                        modifier = Modifier.weight(0.72f)
                    )
                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it },
                        label = { Text(stringResource(R.string.port_label), fontFamily = LocalAppFont.current) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = cornerShape(24f),
                        colors = fieldColors,
                        modifier = Modifier.weight(0.28f)
                    )
                }

                // Credentials toggle (Guest vs Account) before Share probing so user can authenticate then find shares
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Authentication",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = LocalAppFont.current,
                        color = colors.muted
                    )
                    ExpressiveChip(
                        label = if (isGuest) "Guest access ON" else "Use username & password",
                        selected = isGuest,
                        icon = Icons.Outlined.PersonOutline,
                        iconSize = 16.dp,
                        onClick = {
                            haptics.tap()
                            isGuest = !isGuest
                        }
                    )
                }

                AnimatedVisibility(visible = !isGuest) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text(stringResource(R.string.username_label), fontFamily = LocalAppFont.current) },
                            singleLine = true,
                            shape = cornerShape(24f),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text(stringResource(R.string.password_label), fontFamily = LocalAppFont.current) },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                        tint = colors.muted
                                    )
                                }
                            },
                            singleLine = true,
                            shape = cornerShape(24f),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = domain,
                            onValueChange = { domain = it },
                            label = { Text(stringResource(R.string.domain_optional_label), fontFamily = LocalAppFont.current) },
                            singleLine = true,
                            shape = cornerShape(24f),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Share Name + "Find shares" action
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = shareName,
                            onValueChange = { shareName = it },
                            label = { Text(stringResource(R.string.share_name_label), fontFamily = LocalAppFont.current) },
                            singleLine = true,
                            shape = cornerShape(24f),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                if (host.isBlank()) {
                                    error = "Select a device or enter a Host / IP first."
                                    return@FilledTonalButton
                                }
                                error = null
                                shareProbeNote = null
                                isProbingShares = true
                                coroutineScope.launch {
                                    val portNum = port.toIntOrNull() ?: 445
                                    val res = SmbNetworkScanner.discoverShareNames(
                                        host = host.trim(),
                                        port = portNum,
                                        username = if (isGuest) "" else username.trim(),
                                        password = if (isGuest) "" else password,
                                        domain = if (isGuest) "" else domain.trim()
                                    )
                                    isProbingShares = false
                                    if (res.isSuccess) {
                                        val shares = res.getOrDefault(emptyList())
                                        discoveredShares = shares
                                        if (shares.isNotEmpty() && shareName.isBlank()) {
                                            shareName = shares.first()
                                        } else if (shares.isEmpty()) {
                                            shareProbeNote = "Connected, no common share names matched. Type your share name manually."
                                        }
                                    } else {
                                        shareProbeNote = "Could not browse shares (${res.exceptionOrNull()?.localizedMessage ?: "check credentials"})."
                                    }
                                }
                            },
                            enabled = !isProbingShares && host.isNotBlank(),
                            shape = cornerShape(20f),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = colors.card,
                                contentColor = colors.accent
                            )
                        ) {
                            if (isProbingShares) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.accent
                                )
                            } else {
                                Text("Find shares", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (discoveredShares.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            discoveredShares.forEach { candidate ->
                                ExpressiveChip(
                                    label = candidate,
                                    selected = shareName.equals(candidate, ignoreCase = true),
                                    onClick = {
                                        haptics.tap()
                                        shareName = candidate
                                    }
                                )
                            }
                        }
                    }

                    if (shareProbeNote != null) {
                        Text(
                            text = shareProbeNote!!,
                            fontSize = 11.sp,
                            fontFamily = LocalAppFont.current,
                            color = colors.muted
                        )
                    }
                }

                // Abroad / Remote fallback section (optional — can be set now or added later anytime)
                val abroadShape = cornerShape(20f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(abroadShape)
                        .background(colors.card)
                        .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), abroadShape)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptics.tap()
                                showAbroadSection = !showAbroadSection
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FlightTakeoff,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Abroad / Remote Fallback IP (Optional)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = LocalAppFont.current,
                                    color = colors.text
                                )
                                Text(
                                    text = "Set now or add later from Connections → Edit",
                                    fontSize = 11.sp,
                                    fontFamily = LocalAppFont.current,
                                    color = colors.muted
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showAbroadSection) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            tint = colors.muted
                        )
                    }

                    AnimatedVisibility(visible = showAbroadSection) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "When your local LAN IP isn't reachable away from home, Ripple automatically tries this VPN / Tailscale / Public DDNS address.",
                                fontSize = 11.sp,
                                fontFamily = LocalAppFont.current,
                                color = colors.muted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = remoteHost,
                                    onValueChange = { remoteHost = it },
                                    label = { Text("Remote / Tailscale / Public IP", fontFamily = LocalAppFont.current) },
                                    singleLine = true,
                                    shape = cornerShape(22f),
                                    colors = fieldColors,
                                    modifier = Modifier.weight(0.72f)
                                )
                                OutlinedTextField(
                                    value = remotePort,
                                    onValueChange = { remotePort = it },
                                    label = { Text("Port", fontFamily = LocalAppFont.current) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = cornerShape(22f),
                                    colors = fieldColors,
                                    modifier = Modifier.weight(0.28f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        haptics.tap()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = cornerShape(28f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.card,
                        contentColor = colors.text
                    )
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = LocalAppFont.current
                    )
                }

                Button(
                    onClick = {
                        haptics.tap()
                        focusManager.clearFocus()
                        val cleanHost = host.trim()
                        val cleanRemote = remoteHost.trim()
                        val effectivePrimaryHost = cleanHost.ifBlank { cleanRemote }
                        if (effectivePrimaryHost.isBlank() || shareName.isBlank()) {
                            error = "Host/IP and Share Name are required."
                            return@Button
                        }
                        if (!isGuest && username.isBlank()) {
                            error = "Enter a Username or enable Guest access."
                            return@Button
                        }
                        val portNum = port.toIntOrNull()?.takeIf { it > 0 } ?: 445
                        val remotePortNum = remotePort.toIntOrNull()?.takeIf { it > 0 } ?: portNum

                        val conn = SmbConnection(
                            id = initialConnection?.id ?: UUID.randomUUID().toString(),
                            displayName = displayName.trim().ifBlank { effectivePrimaryHost },
                            host = effectivePrimaryHost,
                            port = portNum,
                            shareName = shareName.trim(),
                            domain = if (isGuest) "" else domain.trim(),
                            username = if (isGuest) "" else username.trim(),
                            remoteHost = cleanRemote.takeIf { it.isNotBlank() && !it.equals(effectivePrimaryHost, ignoreCase = true) },
                            remotePort = if (cleanRemote.isNotBlank()) remotePortNum else null,
                            savedAt = initialConnection?.savedAt ?: System.currentTimeMillis()
                        )
                        onSave(conn, if (isGuest) "" else password)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = cornerShape(28f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.ink
                    )
                ) {
                    Text(
                        text = if (isEditing) "Update" else stringResource(R.string.save_action),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = LocalAppFont.current
                    )
                }
            }
        }
    }
}
