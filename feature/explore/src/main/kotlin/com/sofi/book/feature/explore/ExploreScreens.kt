package com.sofi.book.feature.explore

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.sofi.book.core.designsystem.BookCover
import com.sofi.book.core.designsystem.CoverStack
import com.sofi.book.core.designsystem.EmptyState
import com.sofi.book.core.designsystem.ErrorState
import com.sofi.book.core.designsystem.LoadingState
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.BrowseCounts
import com.sofi.book.core.model.ExploreKind
import com.sofi.book.core.model.SeriesSummary
import com.sofi.book.feature.bookactions.BookActionsHost
import com.sofi.book.feature.bookactions.BookActionsViewModel
import kotlin.math.roundToInt

const val EXPLORE_ROUTE = "explore?category={category}"
const val EXPLORE_BOOKS_ROUTE = "explore/books/{kind}/{id}?name={name}"

fun NavController.navigateToExplore(category: String = CATEGORY_AUTHORS) {
    navigate("explore?category=$category")
}

fun NavController.navigateToExploreBooks(kind: ExploreKind, id: Long, name: String) {
    navigate("explore/books/${kind.routeKey}/$id?name=${Uri.encode(name)}")
}

fun NavGraphBuilder.exploreGraph(
    navController: NavController,
    onBookClick: (Long) -> Unit,
    onRead: (bookId: Long, fileId: Long, format: String) -> Unit = { _, _, _ -> },
) {
    composable(
        route = EXPLORE_ROUTE,
        arguments = listOf(
            navArgument("category") {
                type = NavType.StringType
                defaultValue = CATEGORY_AUTHORS
            },
        ),
    ) {
        ExploreScreen(
            onBack = { navController.popBackStack() },
            onEntryClick = { entry, category ->
                navController.navigateToExploreBooks(
                    kind = categoryKind(category),
                    id = entry.id,
                    name = entry.name,
                )
            },
        )
    }
    composable(
        route = EXPLORE_BOOKS_ROUTE,
        arguments = listOf(
            navArgument("kind") { type = NavType.StringType },
            navArgument("id") { type = NavType.StringType },
            navArgument("name") {
                type = NavType.StringType
                defaultValue = ""
            },
        ),
    ) {
        ExploreBooksScreen(
            onBack = { navController.popBackStack() },
            onBookClick = onBookClick,
            onRead = onRead,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    onBack: () -> Unit,
    onEntryClick: (ExploreEntry, String) -> Unit,
    viewModel: ExploreViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val entries = state.entries
    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.explore_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.explore_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            CategoryChips(
                counts = state.counts,
                selected = state.category,
                onSelect = viewModel::selectCategory,
                collectionCount = state.collections.size,
                scopeCount = state.smartScopes.size,
            )
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = { Text(stringResource(R.string.explore_search)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = state.filter == ExploreFilter.ALL,
                    onClick = { viewModel.onFilterChange(ExploreFilter.ALL) },
                    label = { Text(stringResource(R.string.explore_filter_all)) },
                )
                FilterChip(
                    selected = state.filter == ExploreFilter.ALPHABETICAL,
                    onClick = { viewModel.onFilterChange(ExploreFilter.ALPHABETICAL) },
                    label = { Text("A-Z") },
                )
                FilterChip(
                    selected = state.filter == ExploreFilter.NUMERIC,
                    onClick = { viewModel.onFilterChange(ExploreFilter.NUMERIC) },
                    label = { Text("1-9") },
                )
                FilterChip(
                    selected = state.filter == ExploreFilter.RECENT,
                    onClick = { viewModel.onFilterChange(ExploreFilter.RECENT) },
                    label = { Text(stringResource(R.string.explore_filter_recent)) },
                )
            }
            Spacer(Modifier.height(8.dp))

            if (state.category == CATEGORY_COLLECTIONS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(onClick = { viewModel.clearCollectionError(); showCreateDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.explore_collection_new))
                    }
                    state.collectionError?.let { error ->
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            val isSeriesCategory = state.category == CATEGORY_SERIES ||
                state.category == CATEGORY_MAGAZINES
            val itemCount = if (isSeriesCategory) state.visibleSeries.size else entries.size

            when {
                state.loading && itemCount == 0 -> LoadingState()
                state.error != null && itemCount == 0 -> ErrorState(
                    message = state.error!!,
                    onRetry = viewModel::retry,
                )
                itemCount == 0 -> EmptyState(
                    title = stringResource(R.string.explore_empty_title),
                    message = stringResource(R.string.explore_empty_message),
                )
                isSeriesCategory -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 4.dp,
                        end = 16.dp,
                        bottom = 108.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.visibleSeries, key = { it.id }) { series ->
                        SeriesCard(
                            series = series,
                            onClick = {
                                onEntryClick(
                                    ExploreEntry(
                                        id = series.id,
                                        name = series.name,
                                        bookCount = series.bookCount,
                                        lastAddedAt = series.lastAddedAt,
                                        isPeriodical = series.isPeriodical,
                                    ),
                                    state.category,
                                )
                            },
                        )
                    }
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 4.dp,
                        end = 16.dp,
                        bottom = 108.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(entries, key = { "${state.category}-${it.id}" }) { entry ->
                        ExploreEntryRow(
                            entry = entry,
                            onClick = { onEntryClick(entry, state.category) },
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(stringResource(R.string.explore_collection_new)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.explore_collection_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(stringResource(R.string.explore_collection_description)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createNewCollection(
                            name.trim(),
                            description.trim().ifBlank { null },
                        )
                        showCreateDialog = false
                    },
                    enabled = name.isNotBlank() && !state.creatingCollection,
                ) {
                    Text(stringResource(R.string.explore_collection_create))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(stringResource(R.string.explore_collection_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChips(
    counts: BrowseCounts?,
    selected: String,
    onSelect: (String) -> Unit,
    collectionCount: Int,
    scopeCount: Int,
) {
    val categories = listOf(
        CATEGORY_AUTHORS to (stringResource(R.string.explore_category_authors) to (counts?.authors ?: 0)),
        CATEGORY_SERIES to (stringResource(R.string.explore_category_series) to (counts?.bookSeriesCount ?: 0)),
        CATEGORY_MAGAZINES to (stringResource(R.string.explore_category_magazines) to (counts?.magazineCount ?: 0)),
        CATEGORY_GENRES to (stringResource(R.string.explore_category_genres) to (counts?.genreCount ?: 0)),
        CATEGORY_COLLECTIONS to (stringResource(R.string.explore_category_collections) to collectionCount),
        CATEGORY_SCOPES to (stringResource(R.string.explore_category_scopes) to scopeCount),
    )
    FlowRow(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        categories.forEach { (key, info) ->
            FilterChip(
                selected = key == selected,
                onClick = { onSelect(key) },
                label = {
                    Text(
                        text = "${info.first} ${info.second}",
                        maxLines = 1,
                        softWrap = false,
                    )
                },
            )
        }
    }
}

@Composable
private fun SeriesCard(series: SeriesSummary, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(138.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
            ) {
                CoverStack(
                    coverUrls = series.coverUrls,
                    modifier = Modifier.align(Alignment.Center),
                    coverWidth = 54.dp,
                    coverHeight = 82.dp,
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                ) {
                    Text(
                        text = series.bookCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Column(modifier = Modifier.padding(12.dp)) {
                SegmentProgress(
                    fraction = if (series.bookCount > 0) {
                        series.readCount.toFloat() / series.bookCount
                    } else {
                        0f
                    },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (series.isPeriodical) {
                        pluralStringResource(
                            R.plurals.explore_issues_count,
                            series.bookCount,
                            series.bookCount,
                        )
                    } else {
                        pluralStringResource(
                            R.plurals.explore_books_count,
                            series.bookCount,
                            series.bookCount,
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = series.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (series.authors.isNotEmpty()) {
                    Text(
                        text = series.authors.joinToString(", "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    series.libraryNames.firstOrNull()?.let { library ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = library,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${series.readCount}/${series.bookCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentProgress(fraction: Float, segments: Int = 14) {
    val filled = (fraction.coerceIn(0f, 1f) * segments).roundToInt()
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(segments) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .background(
                        color = if (index < filled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        shape = RoundedCornerShape(2.dp),
                    ),
            )
        }
    }
}

@Composable
private fun ExploreEntryRow(entry: ExploreEntry, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = entry.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = buildList {
                    entry.authorsLine?.let(::add)
                    add(
                        if (entry.isPeriodical) {
                            pluralStringResource(
                                R.plurals.explore_issues_count,
                                entry.bookCount,
                                entry.bookCount,
                            )
                        } else {
                            pluralStringResource(
                                R.plurals.explore_books_count,
                                entry.bookCount,
                                entry.bookCount,
                            )
                        },
                    )
                    entry.libraryCount?.let {
                        add(pluralStringResource(R.plurals.explore_libraries_count, it, it))
                    }
                }.joinToString(" · ")
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreBooksScreen(
    onBack: () -> Unit,
    onBookClick: (Long) -> Unit,
    onRead: (bookId: Long, fileId: Long, format: String) -> Unit = { _, _, _ -> },
    viewModel: ExploreBooksViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions: BookActionsViewModel = hiltViewModel()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = viewModel.name.ifBlank { stringResource(R.string.explore_books_fallback) },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.explore_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.loading -> LoadingState(Modifier.padding(padding))
            state.error != null -> ErrorState(
                message = state.error!!,
                modifier = Modifier.padding(padding),
                onRetry = viewModel::load,
            )
            state.books.isEmpty() -> EmptyState(
                title = stringResource(R.string.explore_no_books_title),
                message = stringResource(R.string.explore_no_books_message),
                modifier = Modifier.padding(padding),
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 108.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(state.books, key = { it.id }) { book ->
                    ExploreBookTile(
                        book = book,
                        onClick = { onBookClick(book.id) },
                        onLongClick = { actions.openMenu(book) },
                    )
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
        onBookChanged = viewModel::load,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExploreBookTile(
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
                .aspectRatio(0.68f),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = book.title,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (book.authors.isNotEmpty()) {
            Text(
                text = book.authorLine,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
