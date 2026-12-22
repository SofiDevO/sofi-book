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

const val LIBRARY_ROUTE = "library"
const val BOOK_DETAIL_ROUTE = "book/{bookId}"

fun NavController.navigateToBook(bookId: Long) = navigate("book/$bookId")

fun NavGraphBuilder.libraryGraph(
    navController: NavController,
    onRead: (bookId: Long, fileId: Long, format: String) -> Unit,
    onExplore: () -> Unit = {},
) {
    composable(LIBRARY_ROUTE) {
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
                totalBooks = state.books.size,
                countFor = state::countFor,
                onSelect = viewModel::selectLibrary,
            )

            when {
                state.loading -> LoadingState()
                state.books.isEmpty() && state.error != null -> ErrorState(
                    message = state.error.orEmpty(),
                    onRetry = viewModel::refresh,
                )
                state.visibleBooks.isEmpty() -> EmptyState(
                    title = stringResource(R.string.library_empty_title),
                    message = if (state.query.isBlank()) {
                        stringResource(R.string.library_empty_message)
                    } else {
                        stringResource(R.string.library_no_matches, state.query)
                    },
                    icon = Icons.Default.MenuBook,
                    actionLabel = if (state.query.isBlank()) {
                        stringResource(R.string.library_retry)
                    } else {
                        null
                    },
                    onAction = viewModel::refresh,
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
                            onRead = {
                                book.fileId?.let { fileId ->
                                    onRead(book.id, fileId, book.format.name)
                                }
                            },
                            onDownload = { viewModel.download(book) },
                            onRemoveDownload = { viewModel.removeDownload(book) },
                            onSetStatus = { viewModel.setStatus(book, it) },
                        )
                    }
                }
            }
        }
    }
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
    onRead: () -> Unit,
    onDownload: () -> Unit,
    onRemoveDownload: () -> Unit,
    onSetStatus: (ReadStatus) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var statusOpen by remember { mutableStateOf(false) }
    Box {
        Column(
            modifier = Modifier.combinedClickable(
                onClick = onClick,
                onLongClick = { menuOpen = true },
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

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (book.readable) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.library_menu_read)) },
                    leadingIcon = { Icon(Icons.Default.MenuBook, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onRead()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_menu_details)) },
                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onClick()
                },
            )
            if (!book.downloaded && book.fileId != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.library_menu_download)) },
                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onDownload()
                    },
                )
            }
            if (book.downloaded) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.library_menu_delete_download)) },
                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onRemoveDownload()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_menu_set_status)) },
                leadingIcon = { Icon(Icons.Default.BookmarkBorder, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    statusOpen = true
                },
            )
        }

        DropdownMenu(expanded = statusOpen, onDismissRequest = { statusOpen = false }) {
            ReadStatus.entries.forEach { status ->
                DropdownMenuItem(
                    text = { Text(status.label()) },
                    leadingIcon = {
                        Icon(
                            imageVector = status.icon(),
                            contentDescription = null,
                            tint = status.tint(),
                        )
                    },
                    onClick = {
                        statusOpen = false
                        onSetStatus(status)
                    },
                )
            }
        }
    }
}

@Composable
private fun ReadStatus.label(): String = stringResource(
    when (this) {
        ReadStatus.UNREAD -> R.string.status_unread
        ReadStatus.WANT_TO_READ -> R.string.status_want_to_read
        ReadStatus.READING -> R.string.status_reading
        ReadStatus.ON_HOLD -> R.string.status_on_hold
        ReadStatus.REREADING -> R.string.status_rereading
        ReadStatus.READ -> R.string.status_read
        ReadStatus.SKIMMED -> R.string.status_skimmed
        ReadStatus.ABANDONED -> R.string.status_abandoned
    },
)

private fun ReadStatus.icon(): ImageVector = when (this) {
    ReadStatus.UNREAD -> Icons.Filled.MenuBook
    ReadStatus.WANT_TO_READ -> Icons.Filled.BookmarkAdd
    ReadStatus.READING -> Icons.Filled.MenuBook
    ReadStatus.ON_HOLD -> Icons.Filled.PauseCircle
    ReadStatus.REREADING -> Icons.Filled.Replay
    ReadStatus.READ -> Icons.Filled.CheckCircle
    ReadStatus.SKIMMED -> Icons.Filled.DocumentScanner
    ReadStatus.ABANDONED -> Icons.Filled.Cancel
}

@Composable
private fun ReadStatus.tint(): Color = when (this) {
    ReadStatus.UNREAD -> MaterialTheme.colorScheme.onSurfaceVariant
    ReadStatus.WANT_TO_READ -> MaterialTheme.colorScheme.secondary
    ReadStatus.READING -> MaterialTheme.colorScheme.primary
    ReadStatus.ON_HOLD -> Color(0xFFF59E0B)
    ReadStatus.REREADING -> Color(0xFFF472B6)
    ReadStatus.READ -> Color(0xFF34D399)
    ReadStatus.SKIMMED -> Color(0xFF38BDF8)
    ReadStatus.ABANDONED -> MaterialTheme.colorScheme.error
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
                                text = series,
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
