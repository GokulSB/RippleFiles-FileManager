package com.ripple.filemanager.data.core

/**
 * Pure Kotlin batch-rename transformation helpers shared between UI live preview,
 * ViewModel execution, and JVM unit tests.
 */
object BatchRenameEngine {

    fun previewPatternRename(
        originalNames: List<String>,
        baseName: String,
        extension: String,
        padding: Int,
        startNumber: Int,
        isPrefix: Boolean,
        numberingStyle: String
    ): List<String> {
        var current = startNumber
        return originalNames.map { _ ->
            val numString = current.toString()
            val padded = if (padding > numString.length) {
                "0".repeat(padding - numString.length) + numString
            } else {
                numString
            }
            val numberToken = when (numberingStyle) {
                "None" -> ""
                "(1)" -> "($padded)"
                else -> padded
            }
            val sb = StringBuilder()
            if (numberingStyle != "None" && isPrefix) {
                sb.append(numberToken)
                sb.append(if (numberingStyle == "0001") "_" else " ")
            }
            sb.append(baseName)
            if (numberingStyle != "None" && !isPrefix) {
                sb.append(if (numberingStyle == "0001") "_" else " ")
                sb.append(numberToken)
            }
            val cleanExt = extension.removePrefix(".")
            if (cleanExt.isNotEmpty()) {
                sb.append(".").append(cleanExt)
            }
            current++
            sb.toString().trim()
        }
    }

    fun previewFindReplace(
        originalNames: List<String>,
        findText: String,
        replaceText: String,
        useRegex: Boolean,
        ignoreCase: Boolean,
        preserveExtension: Boolean
    ): List<String> {
        if (findText.isEmpty()) return originalNames
        val regexOptions = if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet()
        val compiledRegex = if (useRegex) {
            try {
                Regex(findText, regexOptions)
            } catch (_: Exception) {
                return originalNames
            }
        } else {
            null
        }

        return originalNames.map { name ->
            val dotIdx = if (preserveExtension) name.lastIndexOf('.') else -1
            val target = if (dotIdx > 0) name.substring(0, dotIdx) else name
            val ext = if (dotIdx > 0) name.substring(dotIdx) else ""
            val updated = if (compiledRegex != null) {
                compiledRegex.replace(target, replaceText)
            } else {
                target.replace(findText, replaceText, ignoreCase = ignoreCase)
            }
            (updated.ifBlank { target } + ext).trim()
        }
    }

    fun previewPrefixSuffix(
        originalNames: List<String>,
        prefix: String,
        suffix: String,
        preserveExtension: Boolean
    ): List<String> {
        return originalNames.map { name ->
            val dotIdx = if (preserveExtension) name.lastIndexOf('.') else -1
            val stem = if (dotIdx > 0) name.substring(0, dotIdx) else name
            val ext = if (dotIdx > 0) name.substring(dotIdx) else ""
            "$prefix$stem$suffix$ext".trim()
        }
    }
}
