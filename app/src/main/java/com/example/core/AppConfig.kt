package com.example.core

import java.util.Locale

/**
 * Central application configuration.
 * Change APP_NAME here (along with res/values/strings.xml & metadata.json) to rebrand easily.
 */
object AppConfig {
    const val APP_NAME = "Hossain Sobuj"
    const val APP_TAGLINE_BN = "বাংলায় শেখা, চাকরি, ক্রিয়েটর রিসোর্স ও এআই সহায়ক"
    const val APP_TAGLINE_EN = "Bengali-first learning, jobs, creator resources & AI studio"
    const val OWNER_EMAIL = "ha2420331@gmail.com"
    const val FIRESTORE_REGION = "asia-south1"
    const val ADMIN_IDLE_TIMEOUT_MS = 30 * 60 * 1000L // 30 minutes
    const val DEFAULT_PAGE_LIMIT = 20L
}

object LinkHelpers {
    private val driveIdRegex = Regex("""(?:drive\.google\.com/file/d/|id=)([a-zA-Z0-9_-]{15,})""")
    private val youtubeIdRegex = Regex("""(?:youtu\.be/|v=|embed/|shorts/)([a-zA-Z0-9_-]{11})""")

    fun extractGoogleDriveId(url: String): String? =
        driveIdRegex.find(url.trim())?.groupValues?.getOrNull(1)

    fun toDrivePreviewUrl(url: String): String {
        val id = extractGoogleDriveId(url) ?: return url.trim()
        return "https://drive.google.com/file/d/$id/preview"
    }

    fun toDriveDownloadUrl(url: String): String {
        val id = extractGoogleDriveId(url) ?: return url.trim()
        return "https://drive.google.com/uc?export=download&id=$id"
    }

    fun extractYouTubeId(url: String): String? =
        youtubeIdRegex.find(url.trim())?.groupValues?.getOrNull(1)

    fun isSafeHttpsUrl(url: String): Boolean {
        val trimmed = url.trim().lowercase(Locale.ROOT)
        return trimmed.isEmpty() || trimmed.startsWith("https://")
    }

    fun isR2DevWarning(url: String): Boolean =
        url.trim().lowercase(Locale.ROOT).contains(".r2.dev")
}
