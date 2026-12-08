package com.ripple.filemanager

enum class SearchBarStyle(val label: String) {
    CLASSIC("Classic"),
    SPLIT_AI_ORB("Split AI Orb"),
    SQUIRCLE_SCOPE("Squircle + Scope"),
    FROSTED_GLOW("Frosted Glow"),
    DUAL_ACTION_ASK_AI("Dual-Action AI");

    companion object {
        fun fromString(name: String?): SearchBarStyle {
            if (name.isNullOrBlank()) return CLASSIC
            return runCatching { valueOf(name) }.getOrDefault(CLASSIC)
        }
    }
}
