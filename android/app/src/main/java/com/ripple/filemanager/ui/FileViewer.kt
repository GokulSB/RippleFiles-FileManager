package com.ripple.filemanager.ui

import androidx.compose.ui.res.stringResource
import com.ripple.filemanager.R

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import android.widget.Toast
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ripple.filemanager.FileItem
import com.ripple.filemanager.ui.expressive.ExpressiveTheme
import com.ripple.filemanager.ui.expressive.ExpressiveWavyCircularProgress
import com.ripple.filemanager.ui.expressive.dynamicRoundShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import java.io.File
import androidx.activity.compose.BackHandler
import coil.compose.AsyncImage
import androidx.compose.ui.graphics.Color

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileViewerScreen(fileItem: FileItem, onClose: () -> Unit, cornerRoundness: Float = 0.5f) {
    val file = remember(fileItem.path) { File(fileItem.path) }
    val isArchive = com.ripple.filemanager.archive.ArchiveUtils.isArchiveFile(fileItem)
    val isPdf = fileItem.name.endsWith(".pdf", ignoreCase = true)
    val isDocx = fileItem.name.endsWith(".docx", ignoreCase = true) || fileItem.name.endsWith(".doc", ignoreCase = true)
    val isTextViewer = !isArchive && !isPdf

    val context = androidx.compose.ui.platform.LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isEditMode by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var saveTrigger by remember { mutableIntStateOf(0) }

    BackHandler {
        when {
            showAppearanceSheet -> showAppearanceSheet = false
            isEditMode -> isEditMode = false
            else -> onClose()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().appGradientBackground(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(fileItem.name, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = {
                        if (isEditMode) isEditMode = false else onClose()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (isTextViewer) {
                        IconButton(onClick = { showAppearanceSheet = true }) {
                            Icon(Icons.Outlined.TextFields, contentDescription = "Font & size")
                        }
                        if (!isDocx) {
                            if (isEditMode) {
                                IconButton(onClick = { saveTrigger++ }) {
                                    Icon(Icons.Outlined.Save, contentDescription = "Save")
                                }
                            } else {
                                IconButton(onClick = { isEditMode = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit text")
                                }
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors.text,
                    navigationIconContentColor = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors.text,
                    actionIconContentColor = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors.text
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (isArchive) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Archive files cannot be viewed as text.",
                        color = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors.muted
                    )
                }
            } else if (isPdf) {
                PdfViewer(file, cornerRoundness)
            } else {
                TextViewer(
                    file = file,
                    isDocx = isDocx,
                    isEditMode = isEditMode,
                    showAppearanceSheet = showAppearanceSheet,
                    onShowAppearanceSheetChange = { showAppearanceSheet = it },
                    externalSaveTrigger = saveTrigger,
                    onEditModeChange = { isEditMode = it },
                    onSaved = {
                        coroutineScope.launch(Dispatchers.Main) {
                            Toast.makeText(context, "File saved", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun PdfViewer(file: File, cornerRoundness: Float = 0.5f) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var pdfRenderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var needsPassword by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var isDecrypting by remember { mutableStateOf(false) }
    var decryptedFile by remember { mutableStateOf<File?>(null) }
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

    LaunchedEffect(file, decryptedFile) {
        val targetFile = decryptedFile ?: file
        withContext(Dispatchers.IO) {
            try {
                val fileDescriptor = ParcelFileDescriptor.open(targetFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(fileDescriptor)
                pdfRenderer = renderer
                pageCount = renderer.pageCount
                needsPassword = false
                errorMsg = null
            } catch (e: SecurityException) {
                needsPassword = true
            } catch (e: Exception) {
                if (e.message?.contains("password") == true || e.message?.contains("cannot create document") == true) {
                    needsPassword = true
                } else {
                    errorMsg = e.message
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pdfRenderer?.close()
            decryptedFile?.delete()
        }
    }

    if (needsPassword) {
        val colors = ExpressiveTheme.colors
        com.ripple.filemanager.ui.GradientAlertDialog(
            onDismissRequest = { /* Cannot dismiss */ },
            title = { Text("Password Required", fontWeight = MaterialTheme.typography.titleMedium.fontWeight, color = colors.text) },
            text = {
                Column {
                    Text(stringResource(R.string.pdf_password_protected), color = colors.muted)
                    if (errorMsg != null) {
                        Text(
                            text = errorMsg ?: "",
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    androidx.compose.material3.OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(stringResource(R.string.password_label)) },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        singleLine = true,
                        shape = dynamicRoundShape(16f)
                    )
                    if (isDecrypting) {
                        Spacer(modifier = Modifier.height(10.dp))
                        ExpressiveWavyCircularProgress(size = 24.dp, color = colors.accent)
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        isDecrypting = true
                        errorMsg = null
                        coroutineScope.launch(Dispatchers.IO) {
                            try {
                                val doc = com.tom_roush.pdfbox.pdmodel.PDDocument.load(file, password)
                                doc.setAllSecurityToBeRemoved(true)
                                val tempFile = File(context.cacheDir, "decrypted_${System.currentTimeMillis()}.pdf")
                                doc.save(tempFile)
                                doc.close()
                                decryptedFile = tempFile
                            } catch (e: Exception) {
                                errorMsg = "Invalid password or error: ${e.message}"
                            } finally {
                                isDecrypting = false
                            }
                        }
                    },
                    enabled = !isDecrypting && password.isNotEmpty()
                ) {
                    Text(stringResource(R.string.unlock_action), color = colors.accent)
                }
            },
            containerColor = colors.container,
            shape = dynamicRoundShape(28f)
        )
    }

    if (errorMsg != null && !needsPassword) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.error_opening_pdf, errorMsg!!), color = MaterialTheme.colorScheme.error)
        }
    } else if (pageCount > 0 && !needsPassword) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(pageCount) { index ->
                PdfPageImage(pdfRenderer, index)
            }
        }
    } else if (!needsPassword) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ExpressiveWavyCircularProgress()
        }
    }
}

@Composable
fun PdfPageImage(pdfRenderer: PdfRenderer?, pageIndex: Int) {
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    
    LaunchedEffect(pdfRenderer, pageIndex) {
        if (pdfRenderer != null) {
            withContext(Dispatchers.IO) {
                synchronized(pdfRenderer) {
                    try {
                        val page = pdfRenderer.openPage(pageIndex)
                        // Scale up for better resolution (assuming standard roughly 72dpi size, multiplying by 2.5 gives readable text)
                        val w = (page.width * 2.5).toInt()
                        val h = (page.height * 2.5).toInt()
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val canvas = android.graphics.Canvas(bmp)
                        canvas.drawColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()
                        bitmap = bmp
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = stringResource(R.string.page_number, pageIndex + 1),
            modifier = Modifier.fillMaxWidth(),
            contentScale = ContentScale.FillWidth
        )
    } else {
        Box(modifier = Modifier.fillMaxWidth().height(400.dp), contentAlignment = Alignment.Center) {
            ExpressiveWavyCircularProgress(size = 34.dp)
        }
    }
}

@Composable
fun TextViewer(
    file: File,
    isDocx: Boolean = false,
    isEditMode: Boolean = false,
    showAppearanceSheet: Boolean = false,
    onShowAppearanceSheetChange: (Boolean) -> Unit = {},
    externalSaveTrigger: Int = 0,
    onEditModeChange: (Boolean) -> Unit = {},
    onSaved: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val colors = com.ripple.filemanager.ui.expressive.ExpressiveTheme.colors

    var textContent by remember { mutableStateOf("Loading...") }
    var originalRawText by remember { mutableStateOf("") }
    var editorValue by remember { mutableStateOf(TextFieldValue("")) }
    val undoStack = remember { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember { mutableStateListOf<TextFieldValue>() }
    var config by remember { mutableStateOf(loadTextEditorConfig(context)) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    val docxFile = isDocx || file.name.endsWith(".docx", ignoreCase = true) || file.name.endsWith(".doc", ignoreCase = true)

    LaunchedEffect(file) {
        val freshCfg = loadTextEditorConfig(context)
        config = freshCfg
        isLoading = true
        if (docxFile) {
            textContent = readDocxContent(file, context)
        } else {
            val raw = try {
                readEditableTextContent(file, context)
            } catch (e: Exception) {
                ""
            }
            originalRawText = raw
            editorValue = TextFieldValue(raw, TextRange(raw.length))
            textContent = if (raw.isEmpty()) "(Empty file)" else raw
            if (freshCfg.openInEditMode) {
                onEditModeChange(true)
            }
        }
        undoStack.clear()
        redoStack.clear()
        isLoading = false
    }

    LaunchedEffect(externalSaveTrigger) {
        if (externalSaveTrigger > 0 && !docxFile && !isSaving) {
            isSaving = true
            val contentToSave = editorValue.text
            val res = writeEditableTextContent(context, file, contentToSave)
            isSaving = false
            if (res.isSuccess) {
                originalRawText = contentToSave
                textContent = if (contentToSave.isEmpty()) "(Empty file)" else contentToSave
                onSaved()
            } else {
                Toast.makeText(
                    context,
                    "Could not save: ${res.exceptionOrNull()?.localizedMessage ?: "Permission denied"}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ExpressiveWavyCircularProgress(color = colors.accent)
        }
    } else if (isEditMode && !docxFile) {
        TextEditorSurface(
            textFieldValue = editorValue,
            onValueChange = { newVal ->
                if (newVal.text != editorValue.text) {
                    if (undoStack.size >= 50) undoStack.removeAt(0)
                    undoStack.add(editorValue)
                    redoStack.clear()
                }
                editorValue = newVal
            },
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            onUndo = {
                if (undoStack.isNotEmpty()) {
                    val prev = undoStack.removeAt(undoStack.lastIndex)
                    redoStack.add(editorValue)
                    editorValue = prev
                }
            },
            onRedo = {
                if (redoStack.isNotEmpty()) {
                    val next = redoStack.removeAt(redoStack.lastIndex)
                    undoStack.add(editorValue)
                    editorValue = next
                }
            },
            config = config,
            onConfigChange = {
                config = it
                saveTextEditorConfig(context, it)
            },
            onOpenAppearance = { onShowAppearanceSheetChange(true) },
            hasUnsavedChanges = editorValue.text != originalRawText,
            isSaving = isSaving,
            modifier = Modifier.fillMaxSize()
        )
    } else {
        val viewerBg = when (config.themePreset) {
            EditorThemePreset.APP_THEME -> Color.Transparent
            EditorThemePreset.WARM_PAPER -> Color(0xFFFAF5EA)
            EditorThemePreset.DARK_INK -> Color(0xFF14161B)
            EditorThemePreset.HIGH_CONTRAST -> Color(0xFF000000)
        }
        val viewerFg = when (config.themePreset) {
            EditorThemePreset.APP_THEME -> colors.text
            EditorThemePreset.WARM_PAPER -> Color(0xFF2B2118)
            EditorThemePreset.DARK_INK -> Color(0xFFE6E9EF)
            EditorThemePreset.HIGH_CONTRAST -> Color(0xFFFFFFFF)
        }
        val charsPerPage = remember(config.fontSizeSp, config.lineHeightMultiplier) {
            val scale = (15f / config.fontSizeSp.coerceIn(10f, 32f)) * (1.45f / config.lineHeightMultiplier.coerceIn(1.1f, 2.2f))
            (1800 * scale).toInt().coerceIn(500, 3200)
        }
        val linesPerPage = remember(config.fontSizeSp, config.lineHeightMultiplier) {
            val scale = (15f / config.fontSizeSp.coerceIn(10f, 32f)) * (1.45f / config.lineHeightMultiplier.coerceIn(1.1f, 2.2f))
            (32 * scale).toInt().coerceIn(10, 56)
        }
        val pages = remember(textContent, charsPerPage, linesPerPage) {
            paginateTextContent(textContent, charsPerPage, linesPerPage)
        }
        val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(viewerBg)
        ) {
            VerticalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val pageShape = dynamicRoundShape(20f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .clip(pageShape)
                        .background(if (viewerBg == Color.Transparent) colors.container.copy(alpha = 0.35f) else viewerBg)
                        .border(1.dp, colors.line.copy(alpha = colors.lineAlpha), pageShape)
                ) {
                    SelectionContainer {
                        Text(
                            text = pages[pageIndex],
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = config.fontOption.fontFamily,
                                fontSize = config.fontSizeSp.sp,
                                lineHeight = (config.fontSizeSp * config.lineHeightMultiplier).sp,
                                fontWeight = config.weightOption.fontWeight,
                                textAlign = config.alignOption.textAlign
                            ),
                            color = viewerFg
                        )
                    }
                }
            }
            if (pages.size > 1) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = colors.container.copy(alpha = 0.92f),
                    contentColor = colors.text,
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.line.copy(alpha = colors.lineAlpha)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.page_of_total, pagerState.currentPage + 1, pages.size),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }

    if (showAppearanceSheet) {
        TextAppearanceBottomSheet(
            config = config,
            isEditing = isEditMode && !docxFile,
            onConfigChange = {
                config = it
                saveTextEditorConfig(context, it)
            },
            onDismiss = { onShowAppearanceSheetChange(false) }
        )
    }
}

private fun paginateTextContent(
    content: String,
    maxCharsPerPage: Int,
    maxLinesPerPage: Int
): List<String> {
    if (content.isEmpty()) return listOf("(Empty file)")
    val pages = mutableListOf<String>()
    val current = StringBuilder()
    var currentLines = 0
    val rawLines = content.split('\n')

    for (lineIdx in rawLines.indices) {
        val rawLine = rawLines[lineIdx]
        var cursor = 0
        do {
            val remaining = rawLine.length - cursor
            val chunkLen = minOf(remaining, maxCharsPerPage)
            var sliceEnd = cursor + chunkLen
            if (sliceEnd < rawLine.length) {
                val lastSpace = rawLine.lastIndexOf(' ', sliceEnd - 1)
                if (lastSpace > cursor + chunkLen / 2) {
                    sliceEnd = lastSpace + 1
                }
            }
            val chunk = rawLine.substring(cursor, sliceEnd)
            val estimatedWrappedLines = maxOf(1, (chunk.length / 46) + 1)

            if (current.isNotEmpty() && (current.length + chunk.length + 1 > maxCharsPerPage || currentLines + estimatedWrappedLines > maxLinesPerPage)) {
                pages.add(current.toString().trimEnd('\n'))
                current.setLength(0)
                currentLines = 0
            }

            if (current.isNotEmpty()) current.append('\n')
            current.append(chunk)
            currentLines += estimatedWrappedLines
            cursor = sliceEnd
        } while (cursor < rawLine.length)
    }

    if (current.isNotEmpty()) {
        pages.add(current.toString().trimEnd('\n'))
    }
    return pages.ifEmpty { listOf("(Empty file)") }
}

@Composable
fun ZipViewer(file: File) {
    var entries by remember { mutableStateOf<List<java.util.zip.ZipEntry>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(file) {
        withContext(Dispatchers.IO) {
            try {
                val zipFile = java.util.zip.ZipFile(file)
                val entryList = zipFile.entries().toList().filter { !it.isDirectory }
                entries = entryList.sortedBy { it.name }
                zipFile.close()
            } catch (e: Exception) {
                errorMsg = e.message
            } finally {
                isLoading = false
            }
        }
    }

    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ExpressiveWavyCircularProgress()
        }
    } else if (errorMsg != null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.error_opening_zip, errorMsg!!), color = MaterialTheme.colorScheme.error)
        }
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(entries) { entry ->
                ListItem(
                    headlineContent = { Text(entry.name, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                    supportingContent = { 
                        val sizeStr = if (entry.size > 0) "Size: $entry.size bytes" else "Unknown size"
                        Text(sizeStr) 
                    },
                    leadingContent = {
                        Icon(Icons.Default.InsertDriveFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                )
                HorizontalDivider()
            }
        }
    }
}