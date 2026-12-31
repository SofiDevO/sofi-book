package com.sofi.book.feature.dashboard

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sofi.book.core.designsystem.BookCover
import com.sofi.book.core.designsystem.BrandLoader
import com.sofi.book.core.designsystem.BookProgress
import com.sofi.book.core.designsystem.EmptyState
import com.sofi.book.core.designsystem.ErrorState
import com.sofi.book.core.designsystem.LoadingState
import com.sofi.book.core.designsystem.SectionHeader
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.BrowseCounts
import com.sofi.book.core.model.DashboardData
import com.sofi.book.core.model.DashboardShelf
import com.sofi.book.core.model.Library
import com.sofi.book.core.model.ReadingStreakSummary
import com.sofi.book.feature.bookactions.BookActionsHost
import com.sofi.book.feature.bookactions.BookActionsViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.format.TextStyle
import kotlinx.coroutines.flow.first

const val HOME_ROUTE = "home"

@Composable
fun DashboardScreen(
    onBookClick: (Long) -> Unit,
    onExplore: (String) -> Unit = {},
    onRead: (bookId: Long, fileId: Long, format: String) -> Unit = { _, _, _ -> },
    onLibraryClick: (Long) -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions: BookActionsViewModel = hiltViewModel()

    // Los textos del servidor (reto mensual, ADN lector…) llegan localizados:
    // se recargan al entrar o al cambiar de idioma (la actividad se recrea).
    LaunchedEffect(Unit) { viewModel.refresh() }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        when {
            state.loading && state.data == null -> BrandLoader(message = stringResource(R.string.dashboard_preparing))
            state.data == null -> ErrorState(
                message = state.error ?: stringResource(R.string.dashboard_load_error),
                onRetry = viewModel::refresh,
            )
            else -> DashboardContent(
                data = state.data!!,
                userName = state.userName,
                refreshing = state.refreshing,
                error = state.error,
                onRefresh = viewModel::refresh,
                onBookClick = onBookClick,
                onExplore = onExplore,
                onBookLongClick = actions::openMenu,
                onLibraryClick = onLibraryClick,
                onSetReadingGoal = viewModel::updateReadingGoal,
            )
        }
    }

    BookActionsHost(
        viewModel = actions,
        onRead = { book ->
            book.fileId?.let { fileId -> onRead(book.id, fileId, book.format.name) }
        },
        onOpenDetails = { onBookClick(it.id) },
        onBookChanged = viewModel::refresh,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DashboardContent(
    data: DashboardData,
    userName: String?,
    refreshing: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onBookClick: (Long) -> Unit,
    onExplore: (String) -> Unit,
    onBookLongClick: (Book) -> Unit,
    onLibraryClick: (Long) -> Unit,
    onSetReadingGoal: (Int?) -> Unit,
) {
    var editingGoal by remember { mutableStateOf(false) }
    var goalDraft by remember { mutableStateOf("") }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            DashboardHeader(userName = userName, refreshing = refreshing, onRefresh = onRefresh)
        }

        if (data.fromLocalCache) {
            item {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_offline),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        data.browseCounts?.let { counts ->
            item { BrowseCounters(counts, onExplore) }
        }

        if (data.libraries.isNotEmpty()) {
            item { LibrariesStrip(libraries = data.libraries, onLibraryClick = onLibraryClick) }
        }

        if (data.currentlyReading.isNotEmpty()) {
            item {
                Shelf(title = stringResource(R.string.dashboard_shelf_continue_reading)) {
                    BookCarousel(books = data.currentlyReading, onBookClick = onBookClick, onBookLongClick = onBookLongClick)
                }
            }
        }

        data.readingGoal?.let { goal ->
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.dashboard_goal_title, goal.year), style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = stringResource(
                                    R.string.dashboard_goal_progress,
                                    goal.completedBooks,
                                    goal.goalBooks?.toString() ?: "∞",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = if ((goal.goalBooks ?: 0) > 0) {
                                stringResource(
                                    R.string.dashboard_percent,
                                    goal.completedBooks * 100 / goal.goalBooks!!,
                                )
                            } else {
                                stringResource(R.string.dashboard_goal_none)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        IconButton(
                            onClick = {
                                goalDraft = goal.goalBooks?.toString().orEmpty()
                                editingGoal = true
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = stringResource(R.string.dashboard_goal_edit),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = {
                            if ((goal.goalBooks ?: 0) > 0) {
                                (goal.completedBooks.toFloat() / goal.goalBooks!!).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (editingGoal) {
                        ReadingGoalDialog(
                            initial = goalDraft,
                            onDismiss = { editingGoal = false },
                            onConfirm = { value ->
                                editingGoal = false
                                onSetReadingGoal(value)
                            },
                        )
                    }
                }
            }
        }

        data.streak?.let { streak ->
            item {
                GlassCard { StreakWidget(streak) }
            }
        }

        data.monthlyChallenge?.let { challenge ->
            if (challenge.title.isNotBlank()) {
                item {
                    GlassCard {
                        Text(challenge.title, style = MaterialTheme.typography.titleMedium)
                        if (challenge.description.isNotBlank()) {
                            Text(
                                text = challenge.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = {
                                if (challenge.target > 0) {
                                    (challenge.progress.toFloat() / challenge.target).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${challenge.progress} / ${challenge.target}" +
                                if (challenge.completed) {
                                    stringResource(R.string.dashboard_challenge_completed)
                                } else {
                                    ""
                                },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        data.readingDna?.let { dna ->
            if (dna.archetype.isNotBlank()) {
                item {
                    GlassCard {
                        Text(stringResource(R.string.dashboard_dna), style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = dna.archetype,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                dna.lengthLabel,
                                dna.varietyLabel,
                                dna.rhythmLabel,
                                dna.timeLabel,
                                dna.speedLabel,
                            ).filter { it.isNotBlank() }.take(3).forEach { label ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        data.diversity?.let { diversity ->
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.dashboard_diversity), style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = diversity.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = diversity.score.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    ScoreRow(stringResource(R.string.dashboard_genres), diversity.genreScore)
                    ScoreRow(stringResource(R.string.dashboard_authors), diversity.authorScore)
                    ScoreRow(stringResource(R.string.dashboard_era), diversity.eraScore)
                    ScoreRow(stringResource(R.string.dashboard_language), diversity.languageScore)
                }
            }
        }

        data.readingRhythm?.let { rhythm ->
            if (rhythm.days.isNotEmpty()) {
                item {
                    GlassCard {
                        Text(stringResource(R.string.dashboard_rhythm), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = stringResource(
                                R.string.dashboard_rhythm_summary,
                                rhythm.consistencyPercent,
                                rhythm.activeDays,
                                rhythm.totalDays,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        RhythmBars(rhythm.days.map { it.readingSeconds })
                    }
                }
            }
        }

        data.yearProjection?.let { projection ->
            item {
                GlassCard {
                    Text(stringResource(R.string.dashboard_year_projection), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Metric(stringResource(R.string.dashboard_books), projection.projectedBooks.toString())
                        Metric(stringResource(R.string.dashboard_pages), projection.projectedPages.toString())
                        Metric(stringResource(R.string.dashboard_hours), projection.projectedHours.toString())
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.dashboard_year_projection_summary,
                            projection.booksCompletedYtd,
                            projection.daysRemaining,
                        ) + (
                            projection.trend?.let {
                                stringResource(R.string.dashboard_year_projection_trend, it)
                            } ?: ""
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        data.libraryOverview?.let { overview ->
            item {
                GlassCard {
                    Text(stringResource(R.string.dashboard_your_library), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Metric(stringResource(R.string.dashboard_books), overview.totalBooks.toString())
                        Metric(stringResource(R.string.dashboard_authors), overview.totalAuthors.toString())
                        Metric(stringResource(R.string.dashboard_series), overview.totalSeries.toString())
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.dashboard_library_summary,
                            formatBytes(overview.totalStorageBytes),
                            overview.booksAddedThisYear,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        data.highlight?.let { highlight ->
            if (highlight.text.isNotBlank()) {
                item {
                    GlassCard {
                        Text(stringResource(R.string.dashboard_quote_of_day), style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.dashboard_quote, highlight.text),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        val source = listOfNotNull(highlight.bookTitle, highlight.chapterTitle)
                            .joinToString(" · ")
                        if (source.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = source,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (data.neglectedGems.isNotEmpty()) {
            item {
                GlassCard {
                    Text(stringResource(R.string.dashboard_neglected_gems), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    data.neglectedGems.take(4).forEach { gem ->
                        val gemTitle = gem.title ?: stringResource(R.string.dashboard_book_number, gem.bookId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { onBookClick(gem.bookId) },
                                    onLongClick = {
                                        onBookLongClick(
                                            Book(id = gem.bookId, title = gemTitle),
                                        )
                                    },
                                )
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("⭐", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = gemTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = stringResource(R.string.dashboard_waiting_days, gem.waitingDays),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        data.longWait?.let { wait ->
            item {
                GlassCard {
                    Text(stringResource(R.string.dashboard_long_wait), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    val waitTitle = wait.title ?: stringResource(R.string.dashboard_book_number, wait.bookId)
                    val waitBook = Book(
                        id = wait.bookId,
                        title = waitTitle,
                        coverUrl = wait.coverUrl,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onBookClick(wait.bookId) },
                                onLongClick = { onBookLongClick(waitBook) },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BookCover(
                            book = waitBook,
                            modifier = Modifier.size(width = 52.dp, height = 78.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = waitTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = pluralStringResource(
                                    R.plurals.dashboard_days_unopened,
                                    wait.waitingDays,
                                    wait.waitingDays,
                                ) + (
                                    wait.pageCount?.let {
                                        pluralStringResource(R.plurals.dashboard_page_count, it, it)
                                    } ?: ""
                                    ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        items(data.shelves, key = { it.id }) { shelf ->
            if (shelf.books.isNotEmpty()) {
                Shelf(title = shelfTitle(shelf.type)) {
                    BookCarousel(books = shelf.books, onBookClick = onBookClick, onBookLongClick = onBookLongClick)
                }
            }
        }

        error?.let { message ->
            item {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        if (data.shelves.isEmpty() && data.currentlyReading.isEmpty() &&
            data.browseCounts == null && data.libraries.isEmpty()
        ) {
            item {
                EmptyState(
                    title = stringResource(R.string.dashboard_empty_title),
                    message = stringResource(R.string.dashboard_empty_message),
                    modifier = Modifier.height(280.dp),
                )
            }
        }
    }
}

@Composable
private fun DashboardHeader(userName: String?, refreshing: Boolean, onRefresh: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = greeting(userName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.dashboard_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        IconButton(onClick = onRefresh, enabled = !refreshing) {
            if (refreshing) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp))
            } else {
                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.dashboard_refresh))
            }
        }
    }
}

@Composable
private fun BrowseCounters(counts: BrowseCounts, onExplore: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CounterTile(stringResource(R.string.dashboard_counter_authors), counts.authors, Modifier.weight(1f)) { onExplore("authors") }
        CounterTile(stringResource(R.string.dashboard_counter_series), counts.bookSeriesCount, Modifier.weight(1f)) { onExplore("series") }
        CounterTile(stringResource(R.string.dashboard_counter_magazines), counts.magazineCount, Modifier.weight(1f)) { onExplore("magazines") }
        CounterTile(stringResource(R.string.dashboard_counter_genres), counts.genreCount, Modifier.weight(1f)) { onExplore("genres") }
    }
}

@Composable
private fun CounterTile(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LibrariesStrip(libraries: List<Library>, onLibraryClick: (Long) -> Unit) {
    Column {
        SectionHeader(title = stringResource(R.string.dashboard_libraries))
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(libraries, key = { it.id }) { library ->
                Surface(
                    onClick = { onLibraryClick(library.id) },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = library.name + (library.bookCount?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Shelf(title: String, content: @Composable () -> Unit) {
    Column {
        SectionHeader(title = title)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun BookCarousel(
    books: List<Book>,
    onBookClick: (Long) -> Unit,
    onBookLongClick: (Book) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(books, key = { it.id }) { book ->
            BookTile(
                book = book,
                onClick = { onBookClick(book.id) },
                onLongClick = { onBookLongClick(book) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookTile(book: Book, onClick: () -> Unit, onLongClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(104.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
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
            style = MaterialTheme.typography.titleSmall,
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
        BookProgress(book.progressPercent, Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun GlassCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ScoreRow(label: String, score: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.width(64.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(text = score.toString(), style = MaterialTheme.typography.labelSmall)
    }
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun RhythmBars(seconds: List<Long>) {
    val max = (seconds.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Row(
        modifier = Modifier.fillMaxWidth().height(48.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        seconds.forEach { value ->
            val fraction = (value.toFloat() / max).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height((4 + 40 * fraction).dp)
                    .background(
                        brush = Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.secondary,
                                MaterialTheme.colorScheme.primary,
                            ),
                        ),
                        shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                    ),
            )
        }
    }
}

@Composable
private fun ReadingGoalDialog(
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (Int?) -> Unit,
) {
    var value by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dashboard_goal_dialog_title)) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { input -> value = input.filter { it.isDigit() }.take(4) },
                label = { Text(stringResource(R.string.dashboard_goal_dialog_label)) },
                supportingText = { Text(stringResource(R.string.dashboard_goal_dialog_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value.toIntOrNull()?.takeIf { it > 0 }) }) {
                Text(stringResource(R.string.dashboard_goal_dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dashboard_goal_dialog_cancel))
            }
        },
    )
}

@Composable
private fun StreakWidget(streak: ReadingStreakSummary) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Filled.LocalFireDepartment,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.dashboard_streak_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = pluralStringResource(
                R.plurals.dashboard_streak_best,
                streak.longestStreak,
                streak.longestStreak,
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = pluralStringResource(
                R.plurals.dashboard_streak_current,
                streak.currentStreak,
                streak.currentStreak,
            ),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.weight(1f))
        val todayMinutes = streak.dailyMinutes.lastOrNull() ?: 0
        Text(
            text = if (todayMinutes > 0) {
                stringResource(R.string.dashboard_streak_today_counted)
            } else {
                stringResource(R.string.dashboard_streak_today_pending)
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val start = remember(streak.startDate) {
        streak.startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    }
    if (start != null && streak.dailyMinutes.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        StreakCalendar(start = start, minutes = streak.dailyMinutes)
        Spacer(Modifier.height(10.dp))
        StreakLegend(minutes = streak.dailyMinutes)
    }
}

/**
 * Mapa de calor de lectura (estilo contribuciones): una columna por semana,
 * de lunes a domingo, con el nivel de color según los minutos leídos. Las
 * celdas tienen tamaño fijo y la tira se desplaza en horizontal, empezando
 * por la fecha más reciente.
 */
@Composable
private fun StreakCalendar(start: LocalDate, minutes: List<Int>) {
    val locale = LocalConfiguration.current.locales[0]
    // Hueco inicial para que la primera columna empiece en lunes.
    val leading = (start.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
    val weeks = (leading + minutes.size + 6) / 7
    val months = remember(start, weeks, leading, locale) {
        val changes = mutableListOf<Pair<Month, Int>>()
        var lastMonth: Month? = null
        for (column in 0 until weeks) {
            val offset = column * 7 - leading
            val date = if (offset <= 0) start else start.plusDays(offset.toLong())
            if (date.month != lastMonth) {
                changes += date.month to column
                lastMonth = date.month
            }
        }
        // Sin sitio para un mes parcial (principio o final) se omite.
        changes.filterIndexed { index, (_, column) ->
            val end = changes.getOrNull(index + 1)?.second ?: weeks
            end - column >= 2
        }.map { (month, column) ->
            month.getDisplayName(TextStyle.SHORT, locale).removeSuffix(".").take(3) to column
        }
    }
    val gap = 3.dp
    val cell = 12.dp
    val step = cell + gap
    val scrollState = rememberScrollState()
    LaunchedEffect(weeks) {
        // Arranca en las fechas recientes; se puede arrastrar hacia atrás.
        snapshotFlow { scrollState.maxValue }.first { it > 0 }
        scrollState.scrollTo(scrollState.maxValue)
    }

    Column(modifier = Modifier.horizontalScroll(scrollState)) {
        Row {
            val firstColumn = months.firstOrNull()?.second ?: 0
            if (firstColumn > 0) Spacer(Modifier.width(step * firstColumn))
            months.forEachIndexed { index, (label, column) ->
                val end = months.getOrNull(index + 1)?.second ?: weeks
                Text(
                    text = label,
                    modifier = Modifier.width(step * (end - column)),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            repeat(weeks) { column ->
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(7) { row ->
                        val index = column * 7 + row - leading
                        Box(
                            modifier = Modifier
                                .size(cell)
                                .background(
                                    color = streakColor(minutes.getOrNull(index), index in minutes.indices),
                                    shape = RoundedCornerShape(3.dp),
                                ),
                        )
                    }
                }
            }
        }
    }
}

/** Resumen de días leídos y leyenda de intensidad del mapa de racha. */
@Composable
private fun StreakLegend(minutes: List<Int>) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val readingDays = minutes.count { it > 0 }
        Text(
            text = pluralStringResource(
                R.plurals.dashboard_streak_reading_days,
                readingDays,
                readingDays,
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.dashboard_streak_less),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(6.dp))
        listOf(0f, 0.25f, 0.45f, 0.7f, 1f).forEach { alpha ->
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .background(
                        color = if (alpha == 0f) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = alpha)
                        },
                        shape = RoundedCornerShape(2.dp),
                    ),
            )
            Spacer(Modifier.width(3.dp))
        }
        Spacer(Modifier.width(3.dp))
        Text(
            text = stringResource(R.string.dashboard_streak_more),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun streakColor(minutes: Int?, inRange: Boolean): Color {
    if (!inRange) return Color.Transparent
    if (minutes == null || minutes <= 0) return MaterialTheme.colorScheme.surfaceVariant
    val alpha = when {
        minutes < 10 -> 0.25f
        minutes < 30 -> 0.45f
        minutes < 60 -> 0.7f
        else -> 1f
    }
    return MaterialTheme.colorScheme.primary.copy(alpha = alpha)
}

@Composable
private fun greeting(userName: String?): String {
    val base = stringResource(
        when (LocalTime.now().hour) {
            in 5..11 -> R.string.dashboard_greeting_morning
            in 12..19 -> R.string.dashboard_greeting_afternoon
            else -> R.string.dashboard_greeting_evening
        },
    )
    return if (userName.isNullOrBlank()) {
        base
    } else {
        stringResource(R.string.dashboard_greeting_named, base, userName)
    }
}

@Composable
private fun shelfTitle(type: String): String = when (type) {
    "recently-added" -> stringResource(R.string.dashboard_shelf_recently_added)
    "continue-reading" -> stringResource(R.string.dashboard_shelf_continue_reading)
    "continue-listening" -> stringResource(R.string.dashboard_shelf_continue_listening)
    "up-next-in-series" -> stringResource(R.string.dashboard_shelf_up_next)
    "want-to-read" -> stringResource(R.string.dashboard_shelf_want_to_read)
    "random" -> stringResource(R.string.dashboard_shelf_random)
    else -> type
}

@Composable
private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 GB"
    val gb = bytes / 1024.0 / 1024.0 / 1024.0
    val locale = LocalConfiguration.current.locales[0]
    return String.format(locale, "%.1f GB", gb)
}
