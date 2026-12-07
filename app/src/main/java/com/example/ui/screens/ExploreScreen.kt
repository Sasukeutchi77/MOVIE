package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.DownloadStatus
import com.example.data.local.OfflineDownloadEntity
import com.example.data.model.CatalogMedia
import com.example.data.model.MediaSection
import com.example.data.model.UpcomingRelease
import com.example.ui.components.ExploreGridSkeleton
import com.example.ui.components.PosterMediaCard
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private enum class CatalogSort(val label: String) {
    POPULAR("Populaire"),
    TOP_RATED("Mieux notés"),
    RECENT("Nouveautés"),
    ALPHA("A → Z")
}

private enum class YearFilter(val label: String) {
    ALL("Toutes"),
    Y2026("2026"),
    Y2025("2025"),
    OLDER("2024 & avant")
}

private enum class DurationFilter(val label: String) {
    ALL("Toutes"),
    SHORT("< 30 min"),
    MEDIUM("30-90 min"),
    LONG("> 90 min")
}

@Composable
fun ExploreScreen(
    catalog: List<CatalogMedia>,
    isCatalogLoading: Boolean,
    catalogError: String?,
    upcomingReleases: List<UpcomingRelease>,
    reminderIds: Set<String>,
    downloads: List<OfflineDownloadEntity>,
    onRefreshCatalog: () -> Unit,
    onSelectMedia: (CatalogMedia) -> Unit,
    onPlayUpcomingTrailer: (UpcomingRelease) -> Unit,
    onToggleUpcomingReminder: (UpcomingRelease) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    // 0: Films, 1: Séries, 2: Manga, 3: Prochainement
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf("Tous") }
    var selectedSort by remember { mutableStateOf(CatalogSort.POPULAR) }
    var onlyOffline by remember { mutableStateOf(false) }
    var showAdvancedFilters by remember { mutableStateOf(false) }
    var selectedYear by remember { mutableStateOf(YearFilter.ALL) }
    var selectedMinRating by remember { mutableStateOf(0.0) }
    var selectedDuration by remember { mutableStateOf(DurationFilter.ALL) }
    var selectedCollection by remember { mutableStateOf("Toutes") }

    val availableCollections = remember(catalog) {
        listOf("Toutes") + catalog.mapNotNull { it.collectionTag.trim().takeIf(String::isNotEmpty) }.distinct()
    }

    val isUpcomingTab = selectedTabIndex == MediaSection.entries.size
    val selectedSection = if (!isUpcomingTab) MediaSection.entries[selectedTabIndex] else MediaSection.FILMS

    val downloadedIds = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.COMPLETED.name }.map { it.mediaId }.toSet()
    }

    val filteredItems = remember(
        catalog, searchQuery, isUpcomingTab, selectedSection, selectedCategory, selectedSort,
        onlyOffline, downloadedIds, selectedYear, selectedMinRating, selectedDuration, selectedCollection
    ) {
        val base = catalog.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.category.contains(searchQuery, ignoreCase = true) ||
                item.genres.any { it.contains(searchQuery, ignoreCase = true) } ||
                item.creatorName.contains(searchQuery, ignoreCase = true) ||
                item.collectionTag.contains(searchQuery, ignoreCase = true)

            val matchesSection = if (searchQuery.isNotBlank() || isUpcomingTab) true else item.sectionEnum() == selectedSection
            val matchesCategory = selectedCategory == "Tous" ||
                item.category.equals(selectedCategory, ignoreCase = true) ||
                item.genres.any { it.equals(selectedCategory, ignoreCase = true) }
            val matchesOffline = !onlyOffline || item.id in downloadedIds
            val matchesYear = when (selectedYear) {
                YearFilter.ALL -> true
                YearFilter.Y2026 -> item.releaseYear >= 2026L
                YearFilter.Y2025 -> item.releaseYear == 2025L
                YearFilter.OLDER -> item.releaseYear <= 2024L
            }
            val matchesRating = item.rating >= selectedMinRating
            val matchesDuration = when (selectedDuration) {
                DurationFilter.ALL -> true
                DurationFilter.SHORT -> item.durationMinutes < 30L
                DurationFilter.MEDIUM -> item.durationMinutes in 30L..90L
                DurationFilter.LONG -> item.durationMinutes > 90L
            }
            val matchesCollection = selectedCollection == "Toutes" ||
                item.collectionTag.equals(selectedCollection, ignoreCase = true)

            matchesQuery && matchesSection && matchesCategory && matchesOffline &&
                matchesYear && matchesRating && matchesDuration && matchesCollection
        }
        when (selectedSort) {
            CatalogSort.POPULAR -> base.sortedByDescending { it.viewsCount }
            CatalogSort.TOP_RATED -> base.sortedByDescending { it.rating }
            CatalogSort.RECENT -> base.sortedByDescending { it.releaseYear }
            CatalogSort.ALPHA -> base.sortedBy { it.title }
        }
    }

    val filteredUpcoming = remember(upcomingReleases, searchQuery) {
        upcomingReleases.filter { rel ->
            searchQuery.isBlank() ||
                rel.title.contains(searchQuery, ignoreCase = true) ||
                rel.category.contains(searchQuery, ignoreCase = true) ||
                rel.studioName.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Catalogue & Sorties",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isUpcomingTab) "${filteredUpcoming.size} à venir" else "${filteredItems.size} titre(s)",
                    style = MaterialTheme.typography.labelLarge,
                    color = CinemaGold
                )
                IconButton(onClick = onRefreshCatalog) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Actualiser le catalogue", tint = CinemaGold)
                }
            }
        }

        if (catalogError != null) {
            Surface(
                color = CrimsonPrimary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .border(1.dp, CrimsonPrimary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = catalogError,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRefreshCatalog) {
                        Text("Réessayer", color = CinemaGold)
                    }
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Rechercher un film, série, manga, genre...", color = TextSecondary) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Rechercher", tint = CinemaGold) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Effacer", tint = TextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = ObsidianCard,
                unfocusedContainerColor = ObsidianCard,
                focusedBorderColor = CrimsonPrimary,
                unfocusedBorderColor = OutlineSubtle,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("explore_search_input")
        )

        Spacer(Modifier.height(10.dp))

        // Sections TabRow: Films / Séries / Manga & Animé / Prochainement
        val tabTitles = MediaSection.entries.map { it.label } + "Prochainement"
        ScrollableTabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = ObsidianBlack,
            contentColor = TextPrimary,
            edgePadding = 12.dp,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                    color = CrimsonPrimary
                )
            }
        ) {
            tabTitles.forEachIndexed { idx, label ->
                val selected = selectedTabIndex == idx
                Tab(
                    selected = selected,
                    onClick = {
                        selectedTabIndex = idx
                        selectedCategory = "Tous"
                    },
                    text = {
                        Text(
                            text = label,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) TextPrimary else TextSecondary
                        )
                    },
                    modifier = Modifier.testTag("explore_tab_$idx")
                )
            }
        }

        if (isUpcomingTab) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredUpcoming, key = { it.id }) { release ->
                    val isReminded = release.id in reminderIds
                    Surface(
                        color = ObsidianCard,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(165.dp)
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(release.posterUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = release.title,
                                    contentScale = ContentScale.Crop,
                                    placeholder = painterResource(id = R.drawable.img_hero_cinema),
                                    error = painterResource(id = R.drawable.img_hero_cinema),
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    color = CinemaGold,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = "Sortie ${release.releaseDateLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ObsidianBlack,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = release.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${release.section.label} • ${release.category} • ${release.studioName} • Gratuit",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinemaGold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = release.synopsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = { onPlayUpcomingTrailer(release) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Theaters, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Bande-annonce", color = TextPrimary)
                                    }
                                    Button(
                                        onClick = { onToggleUpcomingReminder(release) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isReminded) EmeraldOffline else CrimsonPrimary,
                                            contentColor = if (isReminded) ObsidianBlack else TextPrimary
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (isReminded) Icons.Filled.NotificationsActive else Icons.Filled.Notifications,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isReminded) "Rappel activé" else "Me rappeler")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Category Chips for the selected section
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(selectedSection.categories) { category ->
                    val isSelected = selectedCategory == category
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategory = category },
                        label = { Text(category) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ObsidianCard,
                            labelColor = TextSecondary,
                            selectedContainerColor = CrimsonPrimary,
                            selectedLabelColor = TextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = OutlineSubtle,
                            selectedBorderColor = CrimsonPrimary
                        ),
                        modifier = Modifier.testTag("category_chip_$category")
                    )
                }
            }

            // Advanced Filters + Offline + Sort Row
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    val hasAdvActive = selectedYear != YearFilter.ALL ||
                        selectedMinRating > 0.0 ||
                        selectedDuration != DurationFilter.ALL ||
                        selectedCollection != "Toutes"
                    FilterChip(
                        selected = showAdvancedFilters || hasAdvActive,
                        onClick = { showAdvancedFilters = !showAdvancedFilters },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = null,
                                tint = if (showAdvancedFilters || hasAdvActive) ObsidianBlack else CinemaGold,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Filtres", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ObsidianCard,
                            labelColor = CinemaGold,
                            selectedContainerColor = CinemaGold,
                            selectedLabelColor = ObsidianBlack
                        ),
                        modifier = Modifier.testTag("explore_advanced_filters_toggle")
                    )
                }
                item {
                    FilterChip(
                        selected = onlyOffline,
                        onClick = { onlyOffline = !onlyOffline },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.CloudDone,
                                contentDescription = null,
                                tint = if (onlyOffline) EmeraldOffline else TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Hors-ligne", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ObsidianCard,
                            labelColor = TextSecondary,
                            selectedContainerColor = EmeraldOffline.copy(alpha = 0.2f),
                            selectedLabelColor = EmeraldOffline
                        )
                    )
                }
                items(CatalogSort.entries) { sort ->
                    val active = selectedSort == sort
                    FilterChip(
                        selected = active,
                        onClick = { selectedSort = sort },
                        label = { Text(sort.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ObsidianCard,
                            labelColor = TextSecondary,
                            selectedContainerColor = CrimsonPrimary.copy(alpha = 0.25f),
                            selectedLabelColor = TextPrimary
                        )
                    )
                }
            }

            if (showAdvancedFilters) {
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Année de sortie", style = MaterialTheme.typography.labelSmall, color = CinemaGold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(YearFilter.entries) { yf ->
                                FilterChip(
                                    selected = selectedYear == yf,
                                    onClick = { selectedYear = yf },
                                    label = { Text(yf.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Text("Note minimale", style = MaterialTheme.typography.labelSmall, color = CinemaGold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf(0.0 to "Toutes", 8.5 to "8.5+", 9.0 to "9.0+")) { (minR, lbl) ->
                                FilterChip(
                                    selected = selectedMinRating == minR,
                                    onClick = { selectedMinRating = minR },
                                    label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Text("Durée", style = MaterialTheme.typography.labelSmall, color = CinemaGold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(DurationFilter.entries) { df ->
                                FilterChip(
                                    selected = selectedDuration == df,
                                    onClick = { selectedDuration = df },
                                    label = { Text(df.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        if (availableCollections.size > 1) {
                            Text("Collection", style = MaterialTheme.typography.labelSmall, color = CinemaGold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(availableCollections) { col ->
                                    FilterChip(
                                        selected = selectedCollection == col,
                                        onClick = { selectedCollection = col },
                                        label = { Text(col, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isCatalogLoading && filteredItems.isEmpty()) {
                ExploreGridSkeleton()
            } else if (filteredItems.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.MovieFilter,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    Text(
                        text = "Aucun titre trouvé dans cette catégorie",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Essayez une autre catégorie ou réinitialisez les filtres.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = {
                            searchQuery = ""
                            selectedCategory = "Tous"
                            onlyOffline = false
                            selectedYear = YearFilter.ALL
                            selectedMinRating = 0.0
                            selectedDuration = DurationFilter.ALL
                            selectedCollection = "Toutes"
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CinemaGold)
                    ) {
                        Text("Réinitialiser les filtres")
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 115.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredItems, key = { it.id }) { media ->
                        PosterMediaCard(
                            media = media,
                            isDownloaded = media.id in downloadedIds,
                            onClick = { onSelectMedia(media) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
