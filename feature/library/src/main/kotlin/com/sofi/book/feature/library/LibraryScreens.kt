package com.sofi.book.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.StarHalf
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import kotlin.math.roundToInt
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.sofi.book.core.designsystem.BookCover
import com.sofi.book.core.designsystem.BookProgress
import com.sofi.book.core.designsystem.EmptyState
import com.sofi.book.core.designsystem.ErrorState
import com.sofi.book.core.designsystem.FormatBadge
import com.sofi.book.core.designsystem.LoadingState
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.Library
import com.sofi.book.core.model.ReadStatus
import com.sofi.book.core.model.ReadingProgress
import com.sofi.book.core.model.BookDetail
import com.sofi.book.feature.bookactions.BookActionsHost
import com.sofi.book.feature.bookactions.BookActionsViewModel

const val LIBRARY_ROUTE = "library"
const val LIBRARY_PATTERN = "library?libraryId={libraryId}"
const val BOOK_DETAIL_ROUTE = "book/{bookId}"

fun NavController.navigateToBook(bookId: Long) = navigate("book/$bookId")

fun NavController.navigateToLibrary(libraryId: Long? = null) {
    navigate(if (libraryId != null) "library?libraryId=$libraryId" else LIBRARY_ROUTE)
}

fun NavGraphBuilder.libraryGraph(
    navController: NavController,
    onRead: (bookId: Long, fileId: Long, format: String) -> Unit,
    onExplore: () -> Unit = {},
) {
    composable(
        route = LIBRARY_PATTERN,
        arguments = listOf(
            navArgument("libraryId") {
                type = NavType.LongType
                defaultValue = -1L
            },
        ),
    ) {
        LibraryScreen(
            onBookClick = navController::navigateToBook,
            onExplore = onExplore,
            onRead = onRead,
        )
    }
    composable(
        route = BOOK_DETAIL_ROUTE,
        arguments = listOf(navArgument("bookId") { type = NavType.LongType }),
    ) {
        BookDetailScreen(
            onBack = { navController.popBackStack() },
            onRead = onRead,
            onBookClick = navController::navigateToBook,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onBookClick: (Long) -> Unit,
    onExplore: () -> Unit = {},
    onRead: (bookId: Long, fileId: Long, format: String) -> Unit = { _, _, _ -> },
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions: BookActionsViewModel = hiltViewModel()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.library_title)) },
                actions = {
                    IconButton(onClick = onExplore) {
                        Icon(Icons.Default.List, contentDescription = stringResource(R.string.library_explore))
                    }
                    IconButton(onClick = viewModel::refresh, enabled = !state.refreshing) {
                        if (state.refreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.library_refresh))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.library_search_placeholder)) },
            )

            LibraryFilterChips(
                libraries = state.libraries,
                selectedId = state.selectedLibraryId,
                totalBooks = state.availableBooks.size,
                countFor = state::countFor,
                onSelect = viewModel::selectLibrary,
            )

            when {
                state.loading -> LoadingState()
                state.visibleBooks.isEmpty() && state.error != null && state.online -> ErrorState(
                    message = state.error.orEmpty(),
                    onRetry = viewModel::refresh,
                )
                state.visibleBooks.isEmpty() -> EmptyState(
                    title = if (!state.online && state.query.isBlank()) {
                        stringResource(R.string.library_offline_empty_title)
                    } else {
                        stringResource(R.string.library_empty_title)
                    },
                    message = when {
                        !state.online && state.query.isBlank() ->
                            stringResource(R.string.library_offline_empty_message)
                        state.query.isBlank() -> stringResource(R.string.library_empty_message)
                        else -> stringResource(R.string.library_no_matches, state.query)
                    },
                    icon = Icons.Default.MenuBook,
                    actionLabel = if (state.query.isBlank() && state.online) {
                        stringResource(R.string.library_retry)
                    } else {
                        null
                    },
                    onAction = if (state.query.isBlank() && state.online) viewModel::refresh else null,
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(112.dp),
                    // Hueco inferior para que el último libro pueda subir por
                    // encima del menú flotante al hacer scroll.
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 108.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.visibleBooks, key = { it.id }) { book ->
                        BookGridItem(
                            book = book,
                            onClick = { onBookClick(book.id) },
                            onLongClick = { actions.openMenu(book) },
                        )
                    }
                }
            }
        }
    }

    BookActionsHost(
        viewModel = actions,
        onRead = { book ->
            book.fileId?.let { fileId -> onRead(book.id, fileId, book.format.name) }
        },
        onOpenDetails = { onBookClick(it.id) },
    )
}

@Composable
private fun LibraryFilterChips(
    libraries: List<Library>,
    selectedId: Long?,
    totalBooks: Int,
    countFor: (Library) -> Int,
    onSelect: (Long?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = selectedId == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.library_all_libraries, totalBooks)) },
        )
        libraries.forEach { library ->
            FilterChip(
                selected = selectedId == library.id,
                onClick = { onSelect(library.id) },
                label = { Text("${library.name} · ${countFor(library)}") },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookGridItem(
    book: Book,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        modifier = Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick,
        ),
    ) {
        BookCover(
            book = book,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = book.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (book.authors.isNotEmpty()) {
            Text(
                text = book.authorLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(4.dp))
        BookProgress(
            progress = book.progressPercent,
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
        )
        Text(
            text = stringResource(R.string.library_open),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(
    onBack: () -> Unit,
    onRead: (bookId: Long, fileId: Long, format: String) -> Unit,
    onBookClick: (Long) -> Unit,
    viewModel: BookDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val detail = state.detail
    val actions: BookActionsViewModel = hiltViewModel()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(detail?.book?.title ?: stringResource(R.string.library_book_fallback)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.library_back),
                        )
                    }
                },
                actions = {
                    if (detail != null) {
                        IconButton(onClick = { actions.openMenu(detail.book) }) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.library_more_actions),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.loading -> LoadingState(Modifier.padding(padding))
            detail == null -> ErrorState(
                message = state.error ?: stringResource(R.string.library_load_error),
                modifier = Modifier.padding(padding),
                onRetry = viewModel::load,
            )
            else -> Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                var showCover by remember(detail.book.id) { mutableStateOf(false) }
                if (showCover) {
                    Dialog(onDismissRequest = { showCover = false }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCover = false }
                                .padding(8.dp),
                        ) {
                            BookCover(
                                book = detail.book,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.68f),
                            )
                        }
                    }
                }

                Row {
                    BookCover(
                        book = detail.book,
                        modifier = Modifier
                            .width(124.dp)
                            .height(186.dp)
                            .clickable { showCover = true },
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = detail.book.title,
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        detail.book.subtitle?.takeIf { it.isNotBlank() }?.let { subtitle ->
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (detail.book.authors.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = detail.book.authorLine,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        detail.book.seriesName?.let { series ->
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = series + detail.book.seriesIndex?.let { index ->
                                    if (index == index.toLong().toDouble()) {
                                        " · #${index.toLong()}"
                                    } else {
                                        " · #$index"
                                    }
                                }.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FormatBadge(detail.book.format)
                            Spacer(Modifier.width(8.dp))
                            if (detail.book.progressPercent > 0.0) {
                                Text(
                                    text = stringResource(
                                        R.string.library_progress,
                                        formatPercent(detail.book.progressPercent),
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        RatingStars(
                            rating = detail.rating,
                            enabled = !state.busy,
                            onRatingChange = viewModel::setRating,
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                BookReadingStats(
                    detail = detail,
                    serverProgress = state.serverProgress,
                )

                Spacer(Modifier.height(20.dp))

                if (detail.files.size > 1) {
                    Text(stringResource(R.string.library_file), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        detail.files.forEach { file ->
                            FilterChip(
                                selected = state.selectedFile?.id == file.id,
                                onClick = { viewModel.selectFile(file) },
                                label = {
                                    Text(
                                        file.format.name + if (file.isPrimary) {
                                            stringResource(R.string.library_primary_suffix)
                                        } else {
                                            ""
                                        },
                                    )
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                BookMetadataSection(book = detail.book)

                Spacer(Modifier.height(20.dp))

                detail.book.description?.takeIf { it.isNotBlank() }?.let { description ->
                    var expanded by remember(detail.book.id) { mutableStateOf(false) }
                    var canExpand by remember(description) { mutableStateOf(false) }
                    Text(stringResource(R.string.library_synopsis), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (expanded) Int.MAX_VALUE else 8,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { layout ->
                            if (!expanded) canExpand = layout.hasVisualOverflow
                        },
                    )
                    if (canExpand || expanded) {
                        TextButton(
                            onClick = { expanded = !expanded },
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Text(
                                if (expanded) {
                                    stringResource(R.string.library_show_less)
                                } else {
                                    stringResource(R.string.library_show_more)
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }

                val file = state.selectedFile ?: detail.primaryFile
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            if (file != null) {
                                onRead(detail.book.id, file.id, file.format.name)
                            }
                        },
                        enabled = file != null && file.format.isReadable && !state.busy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.MenuBook, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.library_read))
                    }
                    OutlinedButton(
                        onClick = viewModel::download,
                        enabled = file != null && !state.busy,
                    ) {
                        if (state.busy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Default.Download, contentDescription = null)
                        }
                    }
                    OutlinedButton(
                        onClick = viewModel::removeDownload,
                        enabled = !state.busy,
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.library_delete_download),
                        )
                    }
                }

                state.message?.let { message ->
                    Spacer(Modifier.height(12.dp))
                    AssistChip(onClick = {}, label = { Text(message) })
                }

                if (detail.book.downloaded) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.library_offline_available),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                if (state.similarBooks.isNotEmpty()) {
                    Spacer(Modifier.height(28.dp))
                    Text(stringResource(R.string.library_similar_books), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.similarBooks, key = { it.id }) { similar ->
                            Column(
                                modifier = Modifier
                                    .width(96.dp)
                                    .clickable { onBookClick(similar.id) },
                            ) {
                                BookCover(
                                    book = similar,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.68f),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = similar.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    BookActionsHost(
        viewModel = actions,
        onRead = { book ->
            val file = state.selectedFile ?: detail?.primaryFile
            if (file != null) onRead(book.id, file.id, file.format.name)
        },
        onOpenDetails = {},
        onBookChanged = viewModel::load,
    )
}

@Composable
private fun BookMetadataSection(book: Book) {
    val entries = buildList {
        book.publisher?.takeIf { it.isNotBlank() }?.let {
            add(stringResource(R.string.library_metadata_publisher) to it)
        }
        book.publishedYear?.let {
            add(stringResource(R.string.library_metadata_year) to it.toString())
        }
        book.language?.takeIf { it.isNotBlank() }?.let {
            add(stringResource(R.string.library_metadata_language) to it)
        }
        book.isbn?.takeIf { it.isNotBlank() }?.let {
            add(stringResource(R.string.library_metadata_isbn) to it)
        }
        book.pageCount?.let {
            add(stringResource(R.string.library_metadata_pages) to it.toString())
        }
        book.genres.takeIf { it.isNotEmpty() }?.let {
            add(stringResource(R.string.library_metadata_genres) to it.joinToString(", "))
        }
        book.tags.takeIf { it.isNotEmpty() }?.let {
            add(stringResource(R.string.library_metadata_tags) to it.joinToString(", "))
        }
    }
    if (entries.isEmpty()) return
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.library_metadata_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(8.dp))
            entries.forEach { (label, value) -> StatLine(label, value) }
        }
    }
}

@Composable
private fun BookReadingStats(
    detail: BookDetail,
    serverProgress: List<ReadingProgress>,
) {
    val book = detail.book
    val latestServer = serverProgress
        .maxByOrNull { it.updatedAt }
        ?.takeIf { it.updatedAt > 0 }
    val progress = book.progressPercent
    val page = book.pageNumber ?: latestServer?.pageNumber
    val lastRead = book.lastReadAt ?: latestServer?.updatedAt?.let {
        java.time.Instant.ofEpochMilli(it).toString()
    }
    val size = detail.files.sumOf { it.sizeBytes ?: 0L }.takeIf { it > 0 }
        ?: book.sizeBytes

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.library_your_reading),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatPercent(progress),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { book.progressPercent.toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            StatLine(stringResource(R.string.library_page), page?.toString() ?: "—")
            StatLine(
                stringResource(R.string.library_last_read),
                formatBookDate(lastRead) ?: stringResource(R.string.library_not_started),
            )
            StatLine(
                stringResource(R.string.library_format),
                pluralStringResource(
                    R.plurals.library_files_count,
                    detail.files.size,
                    book.format.name,
                    detail.files.size,
                ),
            )
            StatLine(
                stringResource(R.string.library_size),
                size?.let { stringResource(R.string.library_size_mb, formatMegabytes(it)) } ?: "—",
            )
            latestServer?.let { server ->
                StatLine(
                    stringResource(R.string.library_server_progress),
                    stringResource(
                        R.string.library_server_progress_value,
                        formatPercent(server.percentage),
                        formatBookDate(server.updatedAt?.let { java.time.Instant.ofEpochMilli(it).toString() }) ?: "—",
                    ),
                )
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(text = value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun formatPercent(fraction: Double): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(fraction, locale) {
        NumberFormat.getPercentInstance(locale).apply {
            maximumFractionDigits = 0
        }.format(fraction)
    }
}

/** Cinco estrellas con medias estrellas; tocar la misma mitad la borra. */
@Composable
private fun RatingStars(
    rating: Double?,
    enabled: Boolean,
    onRatingChange: (Double?) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val numberFormat = remember(locale) {
        NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (star in 1..5) {
            val fill = (rating ?: 0.0) - (star - 1)
            Box(modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = when {
                        fill >= 1.0 -> Icons.Filled.Star
                        fill >= 0.5 -> Icons.Filled.StarHalf
                        else -> Icons.Filled.StarBorder
                    },
                    contentDescription = null,
                    tint = if (fill > 0.0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    },
                    modifier = Modifier.size(24.dp),
                )
                Row(modifier = Modifier.matchParentSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                enabled = enabled,
                                onClickLabel = stringResource(
                                    R.string.library_rate_with,
                                    numberFormat.format(star - 0.5),
                                ),
                            ) {
                                onRatingChange((star - 0.5).takeIf { it != rating })
                            },
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                enabled = enabled,
                                onClickLabel = stringResource(
                                    R.string.library_rate_with,
                                    numberFormat.format(star.toDouble()),
                                ),
                            ) {
                                onRatingChange(star.toDouble().takeIf { it != rating })
                            },
                    )
                }
            }
        }
        if (rating != null) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = numberFormat.format(rating),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun formatMegabytes(bytes: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(bytes, locale) {
        String.format(locale, "%.1f", bytes / 1024.0 / 1024.0)
    }
}

@Composable
private fun formatBookDate(iso: String?): String? {
    val locale = LocalConfiguration.current.locales[0]
    return remember(iso, locale) {
        iso?.let { raw ->
            runCatching {
                java.time.Instant.parse(raw)
                    .atZone(java.time.ZoneId.systemDefault())
                    .takeIf { it.year >= 2000 }
                    ?.format(
                        java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", locale),
                    )
            }.getOrNull()
        }
    }
}
