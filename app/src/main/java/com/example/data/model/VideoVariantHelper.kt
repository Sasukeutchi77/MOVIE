package com.example.data.model

object VideoVariantHelper {
    fun resolveStreamUrl(input: String): String = input.trim()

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

        val trimmed = rawUrl.trim()
        val formatLabel = if (trimmed.contains(".m3u8", ignoreCase = true)) "HLS" else "MP4"
        return DownloadQuality.entries.map { q ->
            VideoVariant(
                quality = q.resolutionTag,
                url = trimmed,
                estimatedSizeMb = estimateSizeMb(durationMinutes, q),
                format = formatLabel
            )
        }
    }

    fun candidateDownloadUrls(streamOrMediaUrl: String): List<String> {
        val trimmed = streamOrMediaUrl.trim()
        return if (trimmed.isEmpty()) emptyList() else listOf(trimmed)
    }
}
