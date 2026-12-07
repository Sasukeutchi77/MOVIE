package com.example.data.remote

import com.example.data.model.DownloadQuality
import com.example.data.model.VideoVariant

object MuxMediaHelper {
    private val muxHostRegex = Regex("""https?://(?:stream|image)\.mux\.com/([A-Za-z0-9_-]+)""")
    private val rawPlaybackIdRegex = Regex("""^[A-Za-z0-9_-]{12,80}$""")

    fun extractPlaybackId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        val hostMatch = muxHostRegex.find(trimmed)
        if (hostMatch != null) {
            return hostMatch.groupValues[1]
        }
        if (!trimmed.contains("/") && !trimmed.contains(".") && !trimmed.contains(":") && rawPlaybackIdRegex.matches(trimmed)) {
            return trimmed
        }
        return null
    }

    fun isMuxSource(input: String): Boolean = extractPlaybackId(input) != null

    fun resolveStreamUrl(input: String): String {
        val trimmed = input.trim()
        val playbackId = extractPlaybackId(trimmed)
        return if (playbackId != null) {
            "https://stream.mux.com/$playbackId.m3u8"
        } else {
            trimmed
        }
    }

    fun resolveThumbnailUrl(input: String): String? {
        val playbackId = extractPlaybackId(input) ?: return null
        return "https://image.mux.com/$playbackId/thumbnail.jpg?time=2&width=960"
    }

    fun estimateSizeMb(durationMinutes: Int, quality: DownloadQuality): Long {
        val mins = durationMinutes.coerceIn(1, 300).toLong()
        return when (quality) {
            DownloadQuality.ECO -> (mins * 4L).coerceAtLeast(12L)
            DownloadQuality.STANDARD -> (mins * 9L).coerceAtLeast(25L)
            DownloadQuality.HD -> (mins * 18L).coerceAtLeast(48L)
        }
    }

    fun buildQualityVariants(
        rawUrl: String,
        durationMinutes: Int,
        explicitVariants: List<VideoVariant> = emptyList()
    ): List<VideoVariant> {
        if (explicitVariants.isNotEmpty()) {
            return explicitVariants.map { variant ->
                val resolvedSize = if (variant.estimatedSizeMb > 0L) {
                    variant.estimatedSizeMb
                } else {
                    estimateSizeMb(durationMinutes, variant.qualityEnum())
                }
                variant.copy(
                    quality = variant.qualityEnum().resolutionTag,
                    url = resolveStreamUrl(variant.url.ifBlank { rawUrl }),
                    estimatedSizeMb = resolvedSize
                )
            }
        }

        val playbackId = extractPlaybackId(rawUrl)
        val trimmed = rawUrl.trim()
        return DownloadQuality.entries.map { q ->
            val variantUrl = if (playbackId != null) {
                "https://stream.mux.com/$playbackId.m3u8"
            } else {
                trimmed
            }
            VideoVariant(
                quality = q.resolutionTag,
                url = variantUrl,
                estimatedSizeMb = estimateSizeMb(durationMinutes, q),
                format = if (playbackId != null) "HLS / MP4" else "MP4"
            )
        }
    }

    fun candidateDownloadUrls(streamOrMediaUrl: String, quality: DownloadQuality): List<String> {
        val playbackId = extractPlaybackId(streamOrMediaUrl)
        if (playbackId == null) {
            return listOf(streamOrMediaUrl.trim())
        }
        val filenames = when (quality) {
            DownloadQuality.ECO -> listOf("low.mp4", "medium.mp4", "capped-1080p.mp4", "highest.mp4", "high.mp4")
            DownloadQuality.STANDARD -> listOf("medium.mp4", "capped-1080p.mp4", "highest.mp4", "high.mp4", "low.mp4")
            DownloadQuality.HD -> listOf("highest.mp4", "high.mp4", "capped-1080p.mp4", "medium.mp4")
        }
        return filenames.map { "https://stream.mux.com/$playbackId/$it" }
    }
}
