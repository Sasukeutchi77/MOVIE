package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ViewDay
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.CatalogMedia
import com.example.data.model.MangaChapter
import com.example.data.model.MangaPage
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private enum class MangaReadMode(val label: String) {
    WEBTOON("Webtoon"),
    PAGE_BY_PAGE("Page à page")
}

@Composable
fun MangaReaderScreen(
    media: CatalogMedia,
    initialChapterNumber: Int,
    initialPageIndex: Int = 0,
    isOfflineReady: Boolean,
    resolveLocalPageFile: (chapterNumber: Int, pageNumber: Int) -> File? = { _, _ -> null },
    onPageProgressChanged: (chapterNumber: Int, pageIndex: Int) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val chapters = remember(media) { media.mangaChapters }
    var currentChapter by remember(media.id, initialChapterNumber) {
        mutableStateOf(
            chapters.firstOrNull { it.number == initialChapterNumber }
                ?: chapters.firstOrNull()
                ?: MangaChapter(1, "Chapitre 1", emptyList())
        )
    }
    var chapterStartPage by remember(media.id, initialChapterNumber) {
        mutableIntStateOf(initialPageIndex.coerceAtLeast(0))
    }
    var currentVisiblePageIndex by remember(media.id, initialChapterNumber) {
        mutableIntStateOf(initialPageIndex.coerceAtLeast(0))
    }
    var readMode by remember { mutableStateOf(MangaReadMode.WEBTOON) }
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Reader Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianCard)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .testTag("manga_reader_back")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour", tint = TextPrimary)
                }
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        text = media.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val totalPages = currentChapter.pages.size.coerceAtLeast(1)
                    Text(
                        text = "${currentChapter.title} • p.${(currentVisiblePageIndex + 1).coerceAtMost(totalPages)}/$totalPages",
                        style = MaterialTheme.typography.labelSmall,
                        color = CinemaGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isOfflineReady) {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = "Disponible hors-ligne",
                        tint = EmeraldOffline,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Surface(
                    color = ObsidianElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(10.dp))
                        .clickable {
                            chapterStartPage = currentVisiblePageIndex
                            readMode = if (readMode == MangaReadMode.WEBTOON) {
                                MangaReadMode.PAGE_BY_PAGE
                            } else {
                                MangaReadMode.WEBTOON
                            }
                        }
                        .testTag("manga_mode_toggle")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (readMode == MangaReadMode.WEBTOON) Icons.Filled.ViewDay else Icons.Filled.ViewCarousel,
                            contentDescription = null,
                            tint = CinemaGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = readMode.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Pages Content
        val pages = currentChapter.pages
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (pages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = CinemaGold,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Aucune planche disponible pour ce chapitre", color = TextPrimary)
                }
            } else {
                key(currentChapter.number, readMode) {
                    val safeStartPage = chapterStartPage.coerceIn(0, pages.lastIndex)
                    if (readMode == MangaReadMode.WEBTOON) {
                        val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeStartPage)
                        LaunchedEffect(listState, currentChapter.number) {
                            snapshotFlow { listState.firstVisibleItemIndex }
                                .distinctUntilChanged()
                                .collect { idx ->
                                    currentVisiblePageIndex = idx
                                    onPageProgressChanged(currentChapter.number, idx)
                                }
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            itemsIndexed(
                                items = pages,
                                key = { _, it -> "${currentChapter.number}_${it.pageNumber}" }
                            ) { _, page ->
                                MangaPanelCard(
                                    chapterNumber = currentChapter.number,
                                    page = page,
                                    totalPages = pages.size,
                                    localFile = resolveLocalPageFile(currentChapter.number, page.pageNumber)
                                )
                            }
                        }
                    } else {
                        val pagerState = rememberPagerState(
                            initialPage = safeStartPage,
                            pageCount = { pages.size }
                        )
                        LaunchedEffect(pagerState, currentChapter.number) {
                            snapshotFlow { pagerState.currentPage }
                                .distinctUntilChanged()
                                .collect { idx ->
                                    currentVisiblePageIndex = idx
                                    onPageProgressChanged(currentChapter.number, idx)
                                }
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) { index ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val page = pages[index]
                                    MangaPanelCard(
                                        chapterNumber = currentChapter.number,
                                        page = page,
                                        totalPages = pages.size,
                                        localFile = resolveLocalPageFile(currentChapter.number, page.pageNumber)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = ObsidianCard,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.clickable(enabled = pagerState.currentPage > 0) {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                        }
                                    }
                                ) {
                                    Text(
                                        text = "← Précédent",
                                        color = if (pagerState.currentPage > 0) TextPrimary else TextSecondary,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                                Text(
                                    text = "Page ${pagerState.currentPage + 1} / ${pages.size}",
                                    color = CinemaGold,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = CrimsonPrimary,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.clickable(enabled = pagerState.currentPage < pages.lastIndex) {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                        }
                                    }
                                ) {
                                    Text(
                                        text = "Suivant →",
                                        color = TextPrimary,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Chapter Switcher Bar
        if (chapters.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianCard)
            ) {
                items(chapters, key = { it.number }) { chap ->
                    val selected = chap.number == currentChapter.number
                    Surface(
                        color = if (selected) CrimsonPrimary else ObsidianElevated,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.clickable {
                            currentChapter = chap
                            chapterStartPage = 0
                            currentVisiblePageIndex = 0
                        }
                    ) {
                        Text(
                            text = "Ch. ${chap.number} • ${chap.pages.size} p.",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MangaPanelCard(
    chapterNumber: Int,
    page: MangaPage,
    totalPages: Int,
    localFile: File?
) {
    var scale by remember(chapterNumber, page.pageNumber) { mutableFloatStateOf(1f) }
    var offset by remember(chapterNumber, page.pageNumber) { mutableStateOf(Offset.Zero) }

    Surface(
        color = Color(0xFF121218),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, TextPrimary.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .clipToBounds()
                    .pointerInput(chapterNumber, page.pageNumber) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.05f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.0f
                                }
                            }
                        )
                    }
                    .pointerInput(chapterNumber, page.pageNumber) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pointerCount = event.changes.count { it.pressed }
                                if (pointerCount >= 2 || scale > 1.05f) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val nextScale = (scale * zoomChange).coerceIn(1f, 2.5f)
                                    scale = nextScale
                                    if (nextScale > 1.05f) {
                                        val maxPanX = (size.width * (nextScale - 1f)) / 2f
                                        val maxPanY = (size.height * (nextScale - 1f)) / 2f
                                        offset = Offset(
                                            x = (offset.x + panChange.x).coerceIn(-maxPanX, maxPanX),
                                            y = (offset.y + panChange.y).coerceIn(-maxPanY, maxPanY)
                                        )
                                        event.changes.forEach { it.consume() }
                                    } else {
                                        offset = Offset.Zero
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(localFile ?: page.imageUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = page.sceneTitle,
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(id = R.drawable.img_hero_cinema),
                    error = painterResource(id = R.drawable.img_offline_cinema),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.82f))
                            )
                        )
                )
                Surface(
                    color = ObsidianBlack.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "${page.sceneTitle} • ${page.pageNumber}/$totalPages",
                        style = MaterialTheme.typography.labelSmall,
                        color = CinemaGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (localFile != null) {
                        Surface(
                            color = EmeraldOffline.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Hors-ligne",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianBlack,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .clickable {
                                if (scale > 1.05f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.0f
                                }
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom", tint = CinemaGold, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = String.format(Locale.FRANCE, "%.1fx", scale),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            // Manga dialogue / narration bubble box
            Surface(
                color = TextPrimary,
                shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = page.caption,
                    style = MaterialTheme.typography.bodyLarge,
                    color = ObsidianBlack,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }
    }
}
