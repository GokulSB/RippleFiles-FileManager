package com.ripple.filemanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ripple.filemanager.FileItem
import com.ripple.filemanager.FileRepository
import com.ripple.filemanager.R
import com.ripple.filemanager.ui.expressive.*
import com.ripple.filemanager.ui.theme.LocalAppFont
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun FolderPickerDialog(
    initialPath: String = android.os.Environment.getExternalStorageDirectory().path,
    title: String = "SELECT LOCATION",
    confirmLabel: String? = null,
    onDismiss: () -> Unit,
    onFolderSelected: (String) -> Unit,
    cornerRoundness: Float = 0.5f
) {
    val context = LocalContext.current
    val colors = ExpressiveTheme.colors
    var currentPath by remember { mutableStateOf(initialPath) }
    var folders by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val coroutineScope = rememberCoroutineScope()
    val repository = remember { FileRepository(context) }

    fun loadFolders(path: String) {
        isLoading = true
        coroutineScope.launch {
            val files = repository.getFiles(path)
            folders = files.filter { it.type == "folder" }.sortedBy { it.name.lowercase() }
            currentPath = path
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadFolders(currentPath)
    }

    val dialogShape = dynamicRoundShape(28f)
    val rootPath = android.os.Environment.getExternalStorageDirectory().path

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .fillMaxHeight(0.76f)
                .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), dialogShape),
            shape = dialogShape,
            color = colors.container
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (currentPath != rootPath) {
                        CookieIconButton(
                            onClick = {
                                val parent = File(currentPath).parent
                                if (parent != null) loadFolders(parent)
                            },
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            bgColor = colors.card,
                            iconTint = colors.text,
                            description = stringResource(R.string.back),
                            size = 38.dp
                        )
                    } else {
                        CookieIcon(
                            icon = Icons.Outlined.FolderOpen,
                            bgColor = ExpressiveTokens.PastelPeach,
                            iconTint = ExpressiveTokens.OnPastel,
                            size = 38.dp,
                            lobes = 8
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = LocalAppFont.current,
                            color = colors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentPath,
                            fontSize = 12.sp,
                            fontFamily = LocalAppFont.current,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(dynamicRoundShape(20f))
                        .background(colors.card)
                ) {
                    when {
                        isLoading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                ExpressiveWavyCircularProgress(color = colors.accent)
                            }
                        }
                        folders.isEmpty() -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CookieIcon(
                                    icon = Icons.Outlined.FolderOpen,
                                    bgColor = colors.insetCard,
                                    iconTint = colors.muted,
                                    size = 48.dp,
                                    lobes = 8
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = stringResource(R.string.no_folders_here),
                                    fontSize = 14.sp,
                                    fontFamily = LocalAppFont.current,
                                    color = colors.muted
                                )
                            }
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(folders, key = { it.path }) { folder ->
                                    val interactionSource = remember { MutableInteractionSource() }
                                    val rowShape = dynamicRoundShape(16f)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .pressScale(pressedScale = 0.97f, interactionSource = interactionSource)
                                            .clip(rowShape)
                                            .background(colors.container.copy(alpha = 0.7f))
                                            .clickable(
                                                interactionSource = interactionSource,
                                                indication = null,
                                                onClick = { loadFolders(folder.path) }
                                            )
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CookieIcon(
                                            icon = Icons.Outlined.Folder,
                                            bgColor = getFolderAccent(folder.name),
                                            iconTint = ExpressiveTokens.OnPastel,
                                            size = 36.dp,
                                            lobes = cookieLobesForName(folder.name)
                                        )
                                        Text(
                                            text = folder.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFamily = LocalAppFont.current,
                                            color = colors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        shape = dynamicRoundShape(16f)
                    ) {
                        Text(
                            text = stringResource(R.string.cancel),
                            fontFamily = LocalAppFont.current,
                            color = colors.muted
                        )
                    }
                    Button(
                        onClick = { onFolderSelected(currentPath) },
                        shape = dynamicRoundShape(18f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.ink
                        )
                    ) {
                        Text(
                            text = confirmLabel ?: stringResource(R.string.extract_action),
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = LocalAppFont.current
                        )
                    }
                }
            }
        }
    }
}
