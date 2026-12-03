package com.ripple.filemanager.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options
import java.io.File
import java.util.zip.ZipFile
import android.graphics.drawable.BitmapDrawable

class DocumentThumbnailFetcher(
    private val file: File,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val ext = file.extension.lowercase()
        val bitmap = when (ext) {
            "pdf" -> generatePdfThumbnail()
            "docx", "pptx", "xlsx" -> generateDocxThumbnail()
            "apk" -> generateApkThumbnail()
            "txt", "log", "md", "json", "xml", "kt", "java", "py", "html", "css", "js" -> generateTextThumbnail()
            else -> null
        }
        
        return if (bitmap != null) {
            DrawableResult(
                drawable = BitmapDrawable(options.context.resources, bitmap),
                isSampled = true,
                dataSource = DataSource.DISK
            )
        } else {
            null
        }
    }

    private fun generatePdfThumbnail(): Bitmap? {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var page: PdfRenderer.Page? = null
        return try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            if (renderer.pageCount > 0) {
                page = renderer.openPage(0)
                val width = 400
                val height = (width.toFloat() / page.width * page.height).toInt().coerceAtMost(600)
                
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            } else {
                null
            }
        } catch (e: Exception) {
            null
        } finally {
            try { page?.close() } catch (e: Exception) {}
            try { renderer?.close() } catch (e: Exception) {}
            try { pfd?.close() } catch (e: Exception) {}
        }
    }

    private fun generateTextThumbnail(): Bitmap? {
        return try {
            if (!file.exists() || !file.canRead() || file.length() <= 0L) return null

            val maxSampleBytes = 8192
            val rawBytes = java.io.FileInputStream(file).use { input ->
                val buf = ByteArray(maxSampleBytes)
                val read = input.read(buf)
                if (read <= 0) return null
                buf.copyOf(read)
            }

            // Reject binary files such as Android compiled binary XML (AXML) so they show a clean icon fallback
            val charset = when {
                rawBytes.size >= 2 && rawBytes[0] == 0xFF.toByte() && rawBytes[1] == 0xFE.toByte() -> Charsets.UTF_16LE
                rawBytes.size >= 2 && rawBytes[0] == 0xFE.toByte() && rawBytes[1] == 0xFF.toByte() -> Charsets.UTF_16BE
                else -> Charsets.UTF_8
            }
            if (charset == Charsets.UTF_8) {
                var controlCount = 0
                for (b in rawBytes) {
                    val v = b.toInt() and 0xFF
                    if (v == 0) return null
                    if (v < 0x20 && v != 0x09 && v != 0x0A && v != 0x0D) {
                        controlCount++
                    }
                }
                if (controlCount * 10 > rawBytes.size) return null
            }

            val rawText = String(rawBytes, charset)
                .removePrefix("\uFEFF")
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace("\t", "  ")

            val sourceLines = rawText.lineSequence()
                .map { line -> line.filter { ch -> ch >= ' ' || ch == '\t' }.trimEnd() }
                .dropWhile { it.isBlank() }
                .filter { it.isNotBlank() }
                .take(16)
                .toList()

            if (sourceLines.isEmpty()) return null

            // Wrap long lines (such as single-line minified XML/JSON) so thumbnails always show visible content
            val wrappedLines = ArrayList<String>(14)
            val maxCharsPerLine = 38
            for (src in sourceLines) {
                var remaining = src.trimStart().ifEmpty { src }
                while (remaining.isNotEmpty() && wrappedLines.size < 12) {
                    if (remaining.length <= maxCharsPerLine) {
                        wrappedLines.add(remaining)
                        break
                    } else {
                        wrappedLines.add(remaining.substring(0, maxCharsPerLine))
                        remaining = remaining.substring(maxCharsPerLine)
                    }
                }
                if (wrappedLines.size >= 12) break
            }

            if (wrappedLines.isEmpty()) return null

            val width = 480
            val height = 300
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.rgb(248, 249, 251))

            val headerPaint = Paint().apply {
                color = Color.rgb(233, 237, 242)
                style = Paint.Style.FILL
            }
            canvas.drawRect(0f, 0f, width.toFloat(), 26f, headerPaint)

            val extLabelPaint = Paint().apply {
                color = Color.rgb(92, 102, 114)
                textSize = 15f
                isAntiAlias = true
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            val extBadge = file.extension.uppercase().take(8).ifEmpty { "TEXT" }
            canvas.drawText(extBadge, 18f, 18f, extLabelPaint)

            val textPaint = Paint().apply {
                color = Color.rgb(32, 36, 42)
                textSize = 18f
                isAntiAlias = true
                typeface = android.graphics.Typeface.MONOSPACE
            }

            var y = 52f
            val lineStep = 23f
            for (line in wrappedLines) {
                if (y > height - 14f) break
                canvas.drawText(line, 18f, y, textPaint)
                y += lineStep
            }
            bitmap
        } catch (e: Exception) {
            null
        }
    }

    private fun generateDocxThumbnail(): Bitmap? {
        return try {
            var bitmap: Bitmap? = null
            ZipFile(file).use { zip ->
                val entry = zip.getEntry("docProps/thumbnail.jpeg")
                    ?: zip.getEntry("docProps/thumbnail.png")
                    ?: zip.getEntry("docProps/thumbnail.wmf")
                if (entry != null) {
                    zip.getInputStream(entry).use { input ->
                        bitmap = BitmapFactory.decodeStream(input)
                    }
                }
            }
            bitmap
        } catch (e: Exception) {
            null
        }
    }

    private fun generateApkThumbnail(): Bitmap? {
        return try {
            val pm = options.context.packageManager
            val info = pm.getPackageArchiveInfo(file.absolutePath, 0) ?: return null
            val appInfo = info.applicationInfo ?: return null
            appInfo.sourceDir = file.absolutePath
            appInfo.publicSourceDir = file.absolutePath
            val drawable = appInfo.loadIcon(pm) ?: return null

            val size = 192
            val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val clipPath = android.graphics.Path().apply {
                addRoundRect(
                    0f,
                    0f,
                    size.toFloat(),
                    size.toFloat(),
                    size * 0.24f,
                    size * 0.24f,
                    android.graphics.Path.Direction.CW
                )
            }
            canvas.save()
            canvas.clipPath(clipPath)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            canvas.restore()
            output
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        val SUPPORTED_EXTENSIONS = setOf(
            "pdf", "docx", "pptx", "xlsx", "apk",
            "txt", "log", "md", "json", "xml", "kt", "java", "py", "html", "css", "js"
        )
    }

    class Factory : Fetcher.Factory<File> {
        override fun create(data: File, options: Options, imageLoader: ImageLoader): Fetcher? {
            val ext = data.extension.lowercase()
            if (ext in SUPPORTED_EXTENSIONS) {
                return DocumentThumbnailFetcher(data, options)
            }
            return null
        }
    }

    class UriFactory : Fetcher.Factory<android.net.Uri> {
        override fun create(data: android.net.Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (data.scheme == "file" && data.path != null) {
                val file = File(data.path!!)
                val ext = file.extension.lowercase()
                if (ext in SUPPORTED_EXTENSIONS) {
                    return DocumentThumbnailFetcher(file, options)
                }
            }
            return null
        }
    }
}
