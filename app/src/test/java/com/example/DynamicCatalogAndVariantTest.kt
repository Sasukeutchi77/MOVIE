package com.example

import com.example.data.catalog.CatalogFeedDto
import com.example.data.catalog.toDomain
import com.example.data.model.DownloadQuality
import com.example.data.model.MediaSection
import com.example.data.model.VideoVariantHelper
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DynamicCatalogAndVariantTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Test
    fun `demo catalog json parses multi-season series and quality variants`() {
        val assetFile = listOf(
            File("src/main/assets/catalog_demo.json"),
            File("app/src/main/assets/catalog_demo.json")
        ).firstOrNull { it.exists() }
        requireNotNull(assetFile) { "catalog_demo.json should exist in src/main/assets" }

        val feed = json.decodeFromString<CatalogFeedDto>(assetFile.readText())
        assertTrue(feed.items.isNotEmpty())

        val domainItems = feed.items.map { it.toDomain(bundledOnly = true) }
        val series = domainItems.filter { it.sectionEnum() == MediaSection.SERIES }
        assertTrue("Expected at least one multi-season series", series.any { it.seasons().size >= 2 })
        assertTrue("Expected editorial collectionTag on catalog items", domainItems.any { it.collectionTag.isNotBlank() })
        val multiEp = domainItems.flatMap { it.parsedEpisodes() }
        assertTrue("Expected intro skip timestamps on episodes", multiEp.any { it.introEndSec > it.introStartSec })

        domainItems.forEach { media ->
            val filmVariants = media.variantsFor()
            assertEquals(3, filmVariants.size)
            assertEquals(listOf("480p", "720p", "1080p"), filmVariants.map { it.quality })
            assertTrue(filmVariants.all { it.estimatedSizeMb > 0L && it.url.isNotBlank() })
        }
    }

    @Test
    fun `variant helper builds ordered quality variants and resolves sizes`() {
        val variants = VideoVariantHelper.buildQualityVariants(
            rawUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            durationMinutes = 95
        )
        assertEquals(3, variants.size)
        assertEquals("480p", variants[0].quality)
        assertEquals("720p", variants[1].quality)
        assertEquals("1080p", variants[2].quality)
        assertTrue(variants[0].estimatedSizeMb < variants[1].estimatedSizeMb)
        assertTrue(variants[1].estimatedSizeMb < variants[2].estimatedSizeMb)
        assertEquals(DownloadQuality.ECO, DownloadQuality.fromRaw("480p"))
        assertEquals(DownloadQuality.STANDARD, DownloadQuality.fromRaw("720p"))
        assertEquals(DownloadQuality.HD, DownloadQuality.fromRaw("1080p"))
    }
}
