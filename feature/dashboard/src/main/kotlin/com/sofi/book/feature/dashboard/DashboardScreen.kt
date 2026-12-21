package com.sofi.book.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import java.time.LocalTime

const val HOME_ROUTE = "home"

@Composable
fun DashboardScreen(
    onBookClick: (Long) -> Unit,
    onExplore: (String) -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        when {
            state.loading && state.data == null -> BrandLoader(message = "Preparando tu biblioteca…")
            state.data == null -> ErrorState(
                message = state.error ?: "No se pudo cargar el inicio",
                onRetry = viewModel::refresh,
            )
            else -> DashboardContent(
                data = state.data!!,
                refreshing = state.refreshing,
                error = state.error,
                onRefresh = viewModel::refresh,
                onBookClick = onBookClick,
                onExplore = onExplore,
            )
        }
    }
}

@Composable
private fun DashboardContent(
    data: DashboardData,
    refreshing: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onBookClick: (Long) -> Unit,
    onExplore: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            DashboardHeader(refreshing = refreshing, onRefresh = onRefresh)
        }

        if (data.fromLocalCache) {
            item {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = "Sin conexión · mostrando datos guardados",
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
            item { LibrariesStrip(libraries = data.libraries) }
        }

        if (data.currentlyReading.isNotEmpty()) {
            item {
                Shelf(title = "Sigue leyendo") {
                    BookCarousel(books = data.currentlyReading, onBookClick = onBookClick)
                }
            }
        }

        data.readingGoal?.let { goal ->
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Meta de lectura ${goal.year}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${goal.completedBooks} de ${goal.goalBooks ?: "∞"} libros",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = if ((goal.goalBooks ?: 0) > 0) {
                                "${(goal.completedBooks * 100 / goal.goalBooks!!)}%"
                            } else {
                                "Sin meta"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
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
                }
            }
        }

        data.streak?.let { streak ->
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🔥", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${streak.currentStreak} días de racha",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Récord: ${streak.longestStreak} días",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (streak.lastSevenDays.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            streak.lastSevenDays.takeLast(7).forEach { active ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .background(
                                            color = if (active) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            shape = RoundedCornerShape(4.dp),
                                        ),
                                )
                            }
                        }
                    }
                }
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
                                if (challenge.completed) " · completado" else "",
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
                        Text("ADN lector", style = MaterialTheme.typography.labelLarge)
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
                            Text("Diversidad lectora", style = MaterialTheme.typography.titleMedium)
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
                    ScoreRow("Géneros", diversity.genreScore)
                    ScoreRow("Autores", diversity.authorScore)
                    ScoreRow("Época", diversity.eraScore)
                    ScoreRow("Idioma", diversity.languageScore)
                }
            }
        }

        data.readingRhythm?.let { rhythm ->
            if (rhythm.days.isNotEmpty()) {
                item {
                    GlassCard {
                        Text("Ritmo de lectura", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${rhythm.consistencyPercent}% de constancia · " +
                                "${rhythm.activeDays}/${rhythm.totalDays} días activos",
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
                    Text("Proyección anual", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Metric("Libros", projection.projectedBooks.toString())
                        Metric("Páginas", projection.projectedPages.toString())
                        Metric("Horas", projection.projectedHours.toString())
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "${projection.booksCompletedYtd} completados este año · " +
                            "${projection.daysRemaining} días restantes" +
                            (projection.trend?.let { " · tendencia $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        data.libraryOverview?.let { overview ->
            item {
                GlassCard {
                    Text("Tu biblioteca", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Metric("Libros", overview.totalBooks.toString())
                        Metric("Autores", overview.totalAuthors.toString())
                        Metric("Series", overview.totalSeries.toString())
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "${formatBytes(overview.totalStorageBytes)} · " +
                            "${overview.booksAddedThisYear} añadidos este año",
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
                        Text("Cita del día", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "“${highlight.text}”",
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
                    Text("Joyas olvidadas", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    data.neglectedGems.take(4).forEach { gem ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onBookClick(gem.bookId) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("⭐", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = gem.title ?: "Libro #${gem.bookId}",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${gem.waitingDays} d",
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
                    Text("Te espera desde hace tiempo", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onBookClick(wait.bookId) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BookCover(
                            book = Book(
                                id = wait.bookId,
                                title = wait.title ?: "Libro #${wait.bookId}",
                                coverUrl = wait.coverUrl,
                            ),
                            modifier = Modifier.size(width = 52.dp, height = 78.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = wait.title ?: "Libro #${wait.bookId}",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${wait.waitingDays} días sin abrir" +
                                    (wait.pageCount?.let { " · $it páginas" } ?: ""),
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
                Shelf(title = shelf.title) {
                    BookCarousel(books = shelf.books, onBookClick = onBookClick)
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
                    title = "Nada por aquí todavía",
                    message = "Añade libros a tu biblioteca de BookOrbit y vuelve a cargar.",
                    modifier = Modifier.height(280.dp),
                )
            }
        }
    }
}

@Composable
private fun DashboardHeader(refreshing: Boolean, onRefresh: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = greeting(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Inicio",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        IconButton(onClick = onRefresh, enabled = !refreshing) {
            if (refreshing) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp))
            } else {
                Icon(Icons.Default.Refresh, contentDescription = "Recargar")
            }
        }
    }
}

@Composable
private fun BrowseCounters(counts: BrowseCounts, onExplore: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CounterTile("Autores", counts.authors, Modifier.weight(1f)) { onExplore("authors") }
        CounterTile("Series", counts.bookSeriesCount, Modifier.weight(1f)) { onExplore("series") }
        CounterTile("Revistas", counts.magazineCount, Modifier.weight(1f)) { onExplore("magazines") }
        CounterTile("Géneros", counts.genreCount, Modifier.weight(1f)) { onExplore("genres") }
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
private fun LibrariesStrip(libraries: List<Library>) {
    Column {
        SectionHeader(title = "Bibliotecas")
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(libraries, key = { it.id }) { library ->
                Surface(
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
private fun BookCarousel(books: List<Book>, onBookClick: (Long) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(books, key = { it.id }) { book ->
            BookTile(book = book, onClick = { onBookClick(book.id) })
        }
    }
}

@Composable
private fun BookTile(book: Book, onClick: () -> Unit) {
    Column(modifier = Modifier.width(104.dp).clickable(onClick = onClick)) {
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

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Buenos días"
    in 12..19 -> "Buenas tardes"
    else -> "Buenas noches"
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 GB"
    val gb = bytes / 1024.0 / 1024.0 / 1024.0
    return "%.1f GB".format(gb).replace('.', ',')
}
