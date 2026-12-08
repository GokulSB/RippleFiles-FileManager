package com.ripple.filemanager.data.ai

import com.ripple.filemanager.FileItem
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

enum class AiTargetCategory(val label: String) {
    FOLDER("Folders"),
    IMAGE("Images"),
    VIDEO("Videos"),
    AUDIO("Audio"),
    DOC("Documents"),
    ARCHIVE("Archives"),
    APK("APKs"),
    FILE("Files")
}

data class ParsedAiQuery(
    val rawPrompt: String,
    val categories: Set<AiTargetCategory> = emptySet(),
    val extensions: Set<String> = emptySet(),
    val minBytes: Long? = null,
    val maxBytes: Long? = null,
    val minModifiedMs: Long? = null,
    val maxModifiedMs: Long? = null,
    val pathHints: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val searchAllStorage: Boolean = false,
    val includeHidden: Boolean = false,
    val onlyLocked: Boolean = false,
    val onlyPinned: Boolean = false,
    val intentBadges: List<String> = emptyList()
)

sealed class AiCommandIntent {
    data class NavigateToFolder(
        val targetName: String,
        val badges: List<String>
    ) : AiCommandIntent()

    data class NavigateToSection(
        val sectionKey: String,
        val displayLabel: String,
        val badges: List<String>
    ) : AiCommandIntent()

    data class MoveFiles(
        val sourceName: String?,
        val destinationName: String,
        val fileFilterQuery: ParsedAiQuery?,
        val badges: List<String>
    ) : AiCommandIntent()

    data class OrganiseDownloads(
        val badges: List<String>
    ) : AiCommandIntent()

    data class SearchFiles(
        val query: ParsedAiQuery
    ) : AiCommandIntent()
}

/**
 * Fully offline on-device natural language search engine for files, media, folders,
 * file extensions, sizes, recency, and fuzzy filename matching.
 */
object OnDeviceAiSearchEngine {

    private val imageExts = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg", "raw", "dng")
    private val videoExts = setOf("mp4", "mkv", "mov", "webm", "avi", "3gp", "ts", "m4v", "wmv", "flv", "mpg", "mpeg", "m2ts")
    private val audioExts = setOf("mp3", "flac", "wav", "m4a", "ogg", "aac", "opus", "wma", "mid", "midi")
    private val docExts = setOf("pdf", "doc", "docx", "txt", "rtf", "odt", "xls", "xlsx", "csv", "ppt", "pptx", "md", "json", "xml", "html", "htm", "log")
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz", "iso", "cab")
    private val apkExts = setOf("apk", "xapk", "apks", "apkm")

    private val allKnownExts = imageExts + videoExts + audioExts + docExts + archiveExts + apkExts

    private val pluralExtensionAliases = mapOf(
        "pdfs" to "pdf",
        "mp4s" to "mp4",
        "mkvs" to "mkv",
        "jpgs" to "jpg",
        "jpegs" to "jpeg",
        "pngs" to "png",
        "gifs" to "gif",
        "webps" to "webp",
        "mp3s" to "mp3",
        "wavs" to "wav",
        "flacs" to "flac",
        "docs" to "doc",
        "docx" to "docx",
        "zips" to "zip",
        "rars" to "rar",
        "apks" to "apk"
    )

    private val stopWords = setOf(
        "find", "show", "me", "search", "for", "get", "list", "all", "the", "a", "an",
        "my", "with", "that", "are", "is", "having", "named", "called", "from", "in",
        "on", "of", "and", "or", "to", "by", "please", "every", "any", "extension",
        "extensions", "ext", "format", "type", "types", "inside", "only", "just"
    )

    private val locationHintAliases = mapOf(
        "downloads" to "download",
        "download" to "download",
        "dcim" to "dcim",
        "camera" to "camera",
        "screenshots" to "screenshot",
        "screenshot" to "screenshot",
        "pictures" to "pictures",
        "documents" to "documents",
        "movies" to "movies",
        "music" to "music",
        "whatsapp" to "whatsapp",
        "telegram" to "telegram"
    )

    private val sizeComparatorMinRegex = Regex(
        """\b(?:over|above|more\s+than|greater\s+than|larger\s+than|bigger\s+than|at\s+least)\s+(\d+(?:\.\d+)?)\s*(b|bytes?|kb|k|mb|m|gb|g)\b"""
    )
    private val sizeSymbolMinRegex = Regex(
        """(?:>=|>)\s*(\d+(?:\.\d+)?)\s*(b|bytes?|kb|k|mb|m|gb|g)\b"""
    )
    private val sizeComparatorMaxRegex = Regex(
        """\b(?:under|below|less\s+than|smaller\s+than|at\s+most)\s+(\d+(?:\.\d+)?)\s*(b|bytes?|kb|k|mb|m|gb|g)\b"""
    )
    private val sizeSymbolMaxRegex = Regex(
        """(?:<=|<)\s*(\d+(?:\.\d+)?)\s*(b|bytes?|kb|k|mb|m|gb|g)\b"""
    )
    private val dottedExtRegex = Regex("""(?:^|\s)\.([a-z0-9]{1,8})\b""")
    private val inFolderRegex = Regex("""\b(?:in|inside|from)\s+(?:(?:the|my)\s+)?(?!in\b|inside\b|from\b)([a-z0-9_\-]+)\b""")

    private val navCommandRegex = Regex(
        """^(?:please\s+)?(?:can\s+you\s+|could\s+you\s+)?(go\s+to|goto|navigate\s+to|take\s+me\s+to|bring\s+me\s+to|jump\s+to|switch\s+to|head\s+to|visit|open)\s+(?:the\s+|my\s+)?(.+?)$"""
    )
    private val moveFromToRegex = Regex(
        """^(?:please\s+)?(?:can\s+you\s+|could\s+you\s+)?(?:move|transfer|put)\s+(?:(.*?)\s+)?from\s+(?:the\s+|my\s+)?(.+?)\s+(?:to|into)\s+(?:the\s+|my\s+)?(.+?)$"""
    )
    private val moveToRegex = Regex(
        """^(?:please\s+)?(?:can\s+you\s+|could\s+you\s+)?(?:move|transfer|put)\s+(.+?)\s+(?:to|into)\s+(?:the\s+|my\s+)?(.+?)$"""
    )
    private val organiseCommandRegex = Regex(
        """^(?:please\s+)?(?:can\s+you\s+|could\s+you\s+)?(?:organise|organize|clean\s+up|sort\s+out)\s+(?:my\s+|the\s+)?downloads?(?:\s+folder)?$"""
    )
    private val genericFileMoveWords = setOf("file", "files", "all", "all files", "everything", "items", "them", "these", "this")

    fun parseCommand(rawPrompt: String, nowMs: Long = System.currentTimeMillis()): AiCommandIntent {
        val trimmed = rawPrompt.trim()
        if (trimmed.isEmpty()) return AiCommandIntent.SearchFiles(ParsedAiQuery(rawPrompt))
        val lower = trimmed.lowercase(Locale.getDefault())
            .replace(Regex("""[.!?]+$"""), "")
            .trim()

        // 1. Explicit Organise Downloads request
        if (organiseCommandRegex.matches(lower)) {
            return AiCommandIntent.OrganiseDownloads(badges = listOf("Action: Organise Downloads"))
        }

        // 2. Move files commands ("move files from downloads to backups", "move zip files to archives")
        moveFromToRegex.matchEntire(lower)?.let { m ->
            val rawWhat = m.groupValues[1].trim()
            val rawSource = cleanFolderTarget(m.groupValues[2])
            val rawDest = cleanFolderTarget(m.groupValues[3])
            if (rawSource.isNotEmpty() && rawDest.isNotEmpty()) {
                val filterQuery = parseMoveFilter(rawWhat, nowMs)
                val badges = buildList {
                    add("Action: Move")
                    filterQuery?.intentBadges?.let { addAll(it) } ?: add("All files")
                    add("From: $rawSource")
                    add("To: $rawDest")
                }
                return AiCommandIntent.MoveFiles(
                    sourceName = rawSource,
                    destinationName = rawDest,
                    fileFilterQuery = filterQuery,
                    badges = badges
                )
            }
        }
        moveToRegex.matchEntire(lower)?.let { m ->
            val rawWhat = m.groupValues[1].trim()
            val rawDest = cleanFolderTarget(m.groupValues[2])
            if (rawWhat.isNotEmpty() && rawDest.isNotEmpty()) {
                val filterQuery = parseMoveFilter(rawWhat, nowMs)
                val badges = buildList {
                    add("Action: Move")
                    filterQuery?.intentBadges?.let { addAll(it) } ?: add("All files")
                    add("From: Current folder")
                    add("To: $rawDest")
                }
                return AiCommandIntent.MoveFiles(
                    sourceName = null,
                    destinationName = rawDest,
                    fileFilterQuery = filterQuery,
                    badges = badges
                )
            }
        }

        // 3. Explicit navigation commands ("go to download folder", "open dcim", "go to trash")
        navCommandRegex.matchEntire(lower)?.let { m ->
            val verb = m.groupValues[1]
            val rawTarget = m.groupValues[2].trim()
            val section = matchSectionTarget(rawTarget)
            if (section != null) {
                return AiCommandIntent.NavigateToSection(
                    sectionKey = section.first,
                    displayLabel = section.second,
                    badges = listOf("Action: Open page", section.second)
                )
            }

            val explicitFolderWord = Regex("""\b(?:folder|directory|dir|page|tab|section)\b""").containsMatchIn(rawTarget)
            val cleanedFolder = cleanFolderTarget(rawTarget)
            if (cleanedFolder.isNotEmpty()) {
                // If user only said "open zip files" or "open large pdf" without "folder", keep it as search.
                val looksLikeFileSearch = verb == "open" && !explicitFolderWord &&
                    (cleanedFolder in allKnownExts || pluralExtensionAliases.containsKey(cleanedFolder) ||
                        cleanedFolder.contains("file") || cleanedFolder.startsWith("large ") || cleanedFolder.startsWith("recent "))
                if (!looksLikeFileSearch) {
                    return AiCommandIntent.NavigateToFolder(
                        targetName = cleanedFolder,
                        badges = listOf("Action: Open folder", "Target: $cleanedFolder")
                    )
                }
            }
        }

        // Quick shorthand like "go home"
        if (lower == "go home" || lower == "home page") {
            return AiCommandIntent.NavigateToSection(
                sectionKey = "home",
                displayLabel = "Home",
                badges = listOf("Action: Open page", "Home")
            )
        }

        // 4. Default: natural-language file/folder/extension search
        return AiCommandIntent.SearchFiles(parse(rawPrompt, nowMs))
    }

    private fun parseMoveFilter(rawWhat: String, nowMs: Long): ParsedAiQuery? {
        val cleaned = rawWhat
            .replace(Regex("""^(?:all\s+|the\s+|my\s+|selected\s+)+"""), "")
            .trim()
        if (cleaned.isEmpty() || cleaned in genericFileMoveWords || cleaned == "files") {
            return null
        }
        val parsed = parse(cleaned, nowMs)
        return if (parsed.categories.isEmpty() &&
            parsed.extensions.isEmpty() &&
            parsed.minBytes == null &&
            parsed.maxBytes == null &&
            parsed.minModifiedMs == null &&
            parsed.maxModifiedMs == null &&
            parsed.keywords.isEmpty()
        ) {
            null
        } else {
            parsed
        }
    }

    private fun cleanFolderTarget(raw: String): String = raw
        .trim()
        .replace(Regex("""^(?:the|my)\s+"""), "")
        .replace(Regex("""\s+(?:folder|directory|dir|page|tab|section|screen)$"""), "")
        .trim()

    private fun matchSectionTarget(rawTarget: String): Pair<String, String>? {
        val normalized = cleanFolderTarget(rawTarget)
        return when (normalized) {
            "home", "start" -> "home" to "Home"
            "trash", "bin", "recycle", "recycle bin" -> "trash" to "Trash"
            "cleaner", "storage cleaner", "clean" -> "cleaner" to "Cleaner"
            "send", "share", "send and receive", "receive" -> "send" to "Send & Receive"
            "browse", "storage", "internal storage", "files" -> "browse" to "Internal Storage"
            else -> null
        }
    }

    fun isDirectoryNameFuzzyMatch(query: String, folderName: String): Boolean {
        val a = query.trim().lowercase(Locale.getDefault())
        val b = folderName.trim().lowercase(Locale.getDefault())
        if (a == b) return true
        if (a.length < 4 || b.length < 4) return false
        return abs(a.length - b.length) <= 2 && levenshtein(a, b) <= 2
    }

    fun parse(rawPrompt: String, nowMs: Long = System.currentTimeMillis()): ParsedAiQuery {
        val trimmed = rawPrompt.trim()
        if (trimmed.isEmpty()) return ParsedAiQuery(rawPrompt = rawPrompt)

        val lower = trimmed.lowercase(Locale.getDefault())
        val categories = mutableSetOf<AiTargetCategory>()
        val extensions = mutableSetOf<String>()
        val pathHints = mutableSetOf<String>()
        val badges = mutableListOf<String>()

        var working = lower
        var minBytes: Long? = null
        var maxBytes: Long? = null
        var minModifiedMs: Long? = null
        var maxModifiedMs: Long? = null
        var searchAllStorage = false
        var includeHidden = false
        var onlyLocked = false
        var onlyPinned = false

        fun parseSizeBytes(amount: String, unit: String): Long {
            val value = amount.toDoubleOrNull() ?: 0.0
            val mult = when {
                unit.startsWith("g") -> 1024.0 * 1024.0 * 1024.0
                unit.startsWith("m") -> 1024.0 * 1024.0
                unit.startsWith("k") -> 1024.0
                else -> 1.0
            }
            return (value * mult).toLong()
        }

        // 1. Explicit size comparisons
        for (regex in listOf(sizeComparatorMinRegex, sizeSymbolMinRegex)) {
            regex.find(working)?.let { m ->
                val bytes = parseSizeBytes(m.groupValues[1], m.groupValues[2])
                minBytes = maxOf(minBytes ?: 0L, bytes)
                badges += "> ${formatCompactSize(bytes)}"
                working = working.replace(m.value, " ")
            }
        }
        for (regex in listOf(sizeComparatorMaxRegex, sizeSymbolMaxRegex)) {
            regex.find(working)?.let { m ->
                val bytes = parseSizeBytes(m.groupValues[1], m.groupValues[2])
                maxBytes = minOf(maxBytes ?: Long.MAX_VALUE, bytes)
                badges += "< ${formatCompactSize(bytes)}"
                working = working.replace(m.value, " ")
            }
        }

        // 2. Dotted extensions (.pdf, .mp4, etc.)
        dottedExtRegex.findAll(working).forEach { m ->
            val ext = m.groupValues[1]
            if (ext.isNotEmpty()) {
                extensions += ext
            }
        }
        working = working.replace(dottedExtRegex, " ")

        // 2b. Path hints like "in downloads", "from dcim" (extracted before date tokens leave orphan prepositions)
        inFolderRegex.findAll(working).toList().forEach { m ->
            val candidate = m.groupValues[1]
            val mapped = locationHintAliases[candidate]
            if (mapped != null) {
                pathHints += mapped
                badges += "In: $mapped"
                working = working.replace(m.value, " ")
            }
        }

        // 3. Date phrases
        val startOfToday = startOfDayMs(nowMs)
        when {
            Regex("""\btoday\b""").containsMatchIn(working) -> {
                minModifiedMs = startOfToday
                badges += "Today"
                working = working.replace(Regex("""\btoday\b"""), " ")
            }
            Regex("""\byesterday\b""").containsMatchIn(working) -> {
                minModifiedMs = startOfToday - 86_400_000L
                maxModifiedMs = startOfToday
                badges += "Yesterday"
                working = working.replace(Regex("""\byesterday\b"""), " ")
            }
            Regex("""\b(?:last|past)\s+24\s+hours?\b""").containsMatchIn(working) -> {
                minModifiedMs = nowMs - 86_400_000L
                badges += "Last 24h"
                working = working.replace(Regex("""\b(?:last|past)\s+24\s+hours?\b"""), " ")
            }
            Regex("""\b(?:this\s+week|last\s+week|past\s+week|last\s+7\s+days?|recent|recently)\b""").containsMatchIn(working) -> {
                minModifiedMs = nowMs - 7L * 86_400_000L
                badges += "Last 7 days"
                working = working.replace(Regex("""\b(?:this\s+week|last\s+week|past\s+week|last\s+7\s+days?|recent|recently)\b"""), " ")
            }
            Regex("""\b(?:this\s+month|last\s+month|past\s+30\s+days?|last\s+30\s+days?)\b""").containsMatchIn(working) -> {
                minModifiedMs = nowMs - 30L * 86_400_000L
                badges += "Last 30 days"
                working = working.replace(Regex("""\b(?:this\s+month|last\s+month|past\s+30\s+days?|last\s+30\s+days?)\b"""), " ")
            }
            Regex("""\b(?:this\s+year|last\s+year)\b""").containsMatchIn(working) -> {
                minModifiedMs = nowMs - 365L * 86_400_000L
                badges += "This year"
                working = working.replace(Regex("""\b(?:this\s+year|last\s+year)\b"""), " ")
            }
            Regex("""\b(?:old|older)\b""").containsMatchIn(working) -> {
                maxModifiedMs = nowMs - 90L * 86_400_000L
                badges += "Older (>90d)"
                working = working.replace(Regex("""\b(?:old|older)\b"""), " ")
            }
        }

        // 4. Scope hints
        val allStorageRegex = Regex("""\b(?:everywhere|all\s+storage|on\s+device|across\s+phone|entire\s+storage|all\s+folders)\b""")
        if (allStorageRegex.containsMatchIn(working)) {
            searchAllStorage = true
            badges += "All storage"
            working = working.replace(allStorageRegex, " ")
        }

        // 5. Token pass for categories, bare extensions, qualitative sizes, flags, and keywords
        val tokens = working
            .replace(Regex("""[,;:!?()\[\]{}'"]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }

        val keywords = mutableListOf<String>()
        var requestedGenericFiles = false
        var requestedFolders = false

        for (token in tokens) {
            if (token in stopWords) continue

            // Qualitative sizes
            if (minBytes == null && (token == "huge" || token == "giant")) {
                minBytes = 100L * 1024L * 1024L
                badges += "> 100 MB"
                continue
            }
            if (minBytes == null && (token == "large" || token == "big" || token == "heavy")) {
                minBytes = 10L * 1024L * 1024L
                badges += "> 10 MB"
                continue
            }
            if (maxBytes == null && (token == "tiny" || token == "small" || token == "lightweight")) {
                maxBytes = 1024L * 1024L
                badges += "< 1 MB"
                continue
            }
            if (maxBytes == null && token == "empty") {
                maxBytes = 0L
                badges += "Empty"
                continue
            }

            // Modifiers
            if (token == "hidden" || token == "dotfiles" || token == "dotfile") {
                includeHidden = true
                badges += "Hidden"
                continue
            }
            if (token == "locked" || token == "protected") {
                onlyLocked = true
                badges += "Locked"
                continue
            }
            if (token == "pinned" || token == "starred") {
                onlyPinned = true
                badges += "Pinned"
                continue
            }

            // Category words
            when (token) {
                "folder", "folders", "directory", "directories", "dir", "dirs" -> {
                    requestedFolders = true
                    categories += AiTargetCategory.FOLDER
                    continue
                }
                "file", "files" -> {
                    requestedGenericFiles = true
                    continue
                }
                "image", "images", "photo", "photos", "picture", "pictures", "pic", "pics" -> {
                    categories += AiTargetCategory.IMAGE
                    continue
                }
                "screenshot", "screenshots" -> {
                    categories += AiTargetCategory.IMAGE
                    keywords += "screenshot"
                    continue
                }
                "wallpaper", "wallpapers" -> {
                    categories += AiTargetCategory.IMAGE
                    keywords += "wallpaper"
                    continue
                }
                "selfie", "selfies" -> {
                    categories += AiTargetCategory.IMAGE
                    keywords += "selfie"
                    continue
                }
                "video", "videos", "movie", "movies", "clip", "clips", "film", "films" -> {
                    categories += AiTargetCategory.VIDEO
                    continue
                }
                "recording", "recordings" -> {
                    categories += AiTargetCategory.VIDEO
                    categories += AiTargetCategory.AUDIO
                    keywords += "record"
                    continue
                }
                "audio", "music", "song", "songs", "track", "tracks", "podcast", "podcasts", "ringtone", "ringtones" -> {
                    categories += AiTargetCategory.AUDIO
                    continue
                }
                "document", "documents", "spreadsheet", "spreadsheets", "presentation", "slides", "ebook", "ebooks" -> {
                    categories += AiTargetCategory.DOC
                    continue
                }
                "docs" -> {
                    // Matches both Documents category & .doc/.docx
                    categories += AiTargetCategory.DOC
                    continue
                }
                "archive", "archives", "compressed", "zipped" -> {
                    categories += AiTargetCategory.ARCHIVE
                    continue
                }
                "app", "apps", "installer", "installers", "package", "packages" -> {
                    categories += AiTargetCategory.APK
                    continue
                }
                "whatsapp" -> {
                    pathHints += "whatsapp"
                    keywords += "whatsapp"
                    continue
                }
                "telegram" -> {
                    pathHints += "telegram"
                    keywords += "telegram"
                    continue
                }
            }

            // Bare extensions (or plural forms like "pdfs", "apks", "mp4s")
            val resolvedExt = when {
                token in allKnownExts -> token
                pluralExtensionAliases.containsKey(token) -> pluralExtensionAliases[token]
                else -> null
            }
            if (resolvedExt != null) {
                extensions += resolvedExt
                continue
            }

            keywords += token
        }

        if (requestedGenericFiles && !requestedFolders && categories.isEmpty()) {
            categories += AiTargetCategory.FILE
        }

        val orderedBadges = buildList {
            categories.forEach { add(it.label) }
            extensions.sorted().forEach { add(".$it") }
            addAll(badges)
            if (keywords.isNotEmpty()) {
                add("Match: ${keywords.joinToString(" ")}")
            }
        }.distinct()

        return ParsedAiQuery(
            rawPrompt = rawPrompt,
            categories = categories,
            extensions = extensions,
            minBytes = minBytes,
            maxBytes = maxBytes,
            minModifiedMs = minModifiedMs,
            maxModifiedMs = maxModifiedMs,
            pathHints = pathHints.toList(),
            keywords = keywords.distinct(),
            searchAllStorage = searchAllStorage,
            includeHidden = includeHidden,
            onlyLocked = onlyLocked,
            onlyPinned = onlyPinned,
            intentBadges = orderedBadges
        )
    }

    /**
     * Evaluates a file/folder against [parsed] and returns a positive relevance score if matched,
     * or `0` if filtered out.
     */
    fun scoreCandidate(
        name: String,
        path: String,
        isDirectory: Boolean,
        isHidden: Boolean,
        sizeBytes: Long,
        lastModifiedMs: Long,
        isLocked: Boolean = false,
        isPinned: Boolean = false,
        parsed: ParsedAiQuery,
        showHiddenSetting: Boolean = false
    ): Int {
        if (!showHiddenSetting && !parsed.includeHidden && isHidden) return 0
        if (parsed.onlyLocked && !isLocked) return 0
        if (parsed.onlyPinned && !isPinned) return 0

        val lowerName = name.lowercase(Locale.getDefault())
        val lowerPath = path.lowercase(Locale.getDefault())
        val ext = if (isDirectory) "" else lowerName.substringAfterLast('.', "")
        val category = if (isDirectory) AiTargetCategory.FOLDER else classifyExtension(ext)

        // Category constraint
        if (parsed.categories.isNotEmpty()) {
            val matchesCat = parsed.categories.any { target ->
                when (target) {
                    AiTargetCategory.FILE -> !isDirectory
                    else -> category == target
                }
            }
            if (!matchesCat) return 0
        }

        // Extension constraint
        if (parsed.extensions.isNotEmpty()) {
            if (isDirectory || ext !in parsed.extensions) return 0
        }

        // Size constraints (apply to files, and to folders for min/max 0 empty checks)
        if (parsed.minBytes != null) {
            if (isDirectory || sizeBytes < parsed.minBytes) return 0
        }
        if (parsed.maxBytes != null) {
            if (sizeBytes > parsed.maxBytes) return 0
        }

        // Date constraints
        if (parsed.minModifiedMs != null && lastModifiedMs < parsed.minModifiedMs) return 0
        if (parsed.maxModifiedMs != null && lastModifiedMs >= parsed.maxModifiedMs) return 0

        // Path hints (must appear somewhere in parent/item path)
        if (parsed.pathHints.isNotEmpty()) {
            val matchesAnyHint = parsed.pathHints.any { hint -> lowerPath.contains(hint) }
            if (!matchesAnyHint) return 0
        }

        var score = 50
        if (parsed.categories.isNotEmpty()) score += 20
        if (parsed.extensions.isNotEmpty()) score += 25
        if (parsed.minBytes != null || parsed.maxBytes != null) score += 10
        if (parsed.minModifiedMs != null || parsed.maxModifiedMs != null) score += 10
        if (parsed.pathHints.isNotEmpty()) score += 15

        // Semantic/fuzzy keyword scoring
        if (parsed.keywords.isNotEmpty()) {
            val nameBase = if (isDirectory) lowerName else lowerName.substringBeforeLast('.')
            val nameTokens = nameBase.split(Regex("""[\s._\-]+""")).filter { it.isNotEmpty() }
            var matchedCount = 0
            for (kw in parsed.keywords) {
                when {
                    lowerName == kw || nameBase == kw -> {
                        score += 120
                        matchedCount++
                    }
                    lowerName.startsWith(kw) -> {
                        score += 90
                        matchedCount++
                    }
                    lowerName.contains(kw) -> {
                        score += 70
                        matchedCount++
                    }
                    lowerPath.contains(kw) -> {
                        score += 35
                        matchedCount++
                    }
                    kw.length >= 4 && nameTokens.any { token -> isFuzzyMatch(kw, token) } -> {
                        score += 25
                        matchedCount++
                    }
                }
            }
            if (matchedCount == 0) return 0
        }

        return score
    }

    fun filterAndRank(
        items: List<FileItem>,
        parsed: ParsedAiQuery,
        showHiddenSetting: Boolean = false
    ): List<FileItem> {
        if (parsed.rawPrompt.isBlank()) return items
        return items.mapNotNull { item ->
            val score = scoreCandidate(
                name = item.name,
                path = item.path,
                isDirectory = item.type == "folder",
                isHidden = item.isHidden,
                sizeBytes = item.sizeBytes,
                lastModifiedMs = item.lastModified,
                isLocked = item.isLocked,
                isPinned = item.isPinned,
                parsed = parsed,
                showHiddenSetting = showHiddenSetting
            )
            if (score > 0) item to score else null
        }.sortedWith(
            compareByDescending<Pair<FileItem, Int>> { it.second }
                .thenByDescending { it.first.lastModified }
                .thenBy { it.first.name.lowercase(Locale.getDefault()) }
        ).map { it.first }
    }

    private fun classifyExtension(ext: String): AiTargetCategory = when (ext) {
        in imageExts -> AiTargetCategory.IMAGE
        in videoExts -> AiTargetCategory.VIDEO
        in audioExts -> AiTargetCategory.AUDIO
        in docExts -> AiTargetCategory.DOC
        in archiveExts -> AiTargetCategory.ARCHIVE
        in apkExts -> AiTargetCategory.APK
        else -> AiTargetCategory.FILE
    }

    private fun isFuzzyMatch(queryToken: String, candidateToken: String): Boolean {
        if (abs(queryToken.length - candidateToken.length) > 2) return false
        val maxDist = if (queryToken.length >= 6) 2 else 1
        return levenshtein(queryToken, candidateToken) <= maxDist
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) {
                    prev
                } else {
                    1 + min(prev, min(dp[j], dp[j - 1]))
                }
                prev = temp
            }
        }
        return dp[b.length]
    }

    private fun startOfDayMs(nowMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun formatCompactSize(bytes: Long): String = when {
        bytes >= 1024L * 1024L * 1024L -> "${bytes / (1024L * 1024L * 1024L)} GB"
        bytes >= 1024L * 1024L -> "${bytes / (1024L * 1024L)} MB"
        bytes >= 1024L -> "${bytes / 1024L} KB"
        else -> "$bytes B"
    }
}
