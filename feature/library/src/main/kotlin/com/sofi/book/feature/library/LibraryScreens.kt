package com.sofi.book.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.sofi.book.core.designsystem.BookProgress
import com.sofi.book.core.designsystem.EmptyState
import com.sofi.book.core.designsystem.ErrorState
import com.sofi.book.core.designsystem.FormatBadge
import com.sofi.book.core.designsystem.LoadingState
import com.sofi.book.core.model.Book

const val LIBRARY_ROUTE = "library"
const val BOOK_DETAIL_ROUTE = "book/{bookId}"

fun NavController.navigateToBook(bookId: Long) = navigate("book/$bookId")

fun NavGraphBuilder.libraryGraph(
    navController: NavController,
    onRead: (bookId: Long, fileId: Long, format: String) -> Unit,
) {
    composable(LIBRARY_ROUTE) {
        LibraryScreen(onBookClick = navController::navigateToBook)
    }
    composable(
        route = BOOK_DETAIL_ROUTE,
        arguments = listOf(navArgument("bookId") { type = NavType.LongType }),
    ) {
        BookDetailScreen(
            onBack = { navController.popBackStack() },
            onRead = onRead,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onBookClick: (Long) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Biblioteca") },
                actions = {
                    IconButton(onClick = viewModel::refresh, enabled = !state.refreshing) {
                        if (state.refreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Actualizar")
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
                placeholder = { Text("Buscar título o autor") },
            )

            when {
                state.loading -> LoadingState()
                state.books.isEmpty() && state.error != null -> ErrorState(
                    message = state.error.orEmpty(),
                    onRetry = viewModel::refresh,
                )
                state.visibleBooks.isEmpty() -> EmptyState(
                    title = "Sin libros todavía",
                    message = if (state.query.isBlank()) {
                        "Descarga la biblioteca desde BookOrbit o añade libros al servidor."
                    } else {
                        "No hay coincidencias para \"${state.query}\"."
                    },
                    icon = Icons.Default.MenuBook,
                    actionLabel = if (state.query.isBlank()) "Reintentar" else null,
                    onAction = viewModel::refresh,
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(112.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.visibleBooks, key = { it.id }) { book ->
                        BookGridItem(book = book, onClick = { onBookClick(book.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun BookGridItem(book: Book, onClick: () -> Unit) {
    Column {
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
            text = "Abrir",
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
    viewModel: BookDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val detail = state.detail

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(detail?.book?.title ?: "Libro") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.loading -> LoadingState(Modifier.padding(padding))
            detail == null -> ErrorState(
                message = state.error ?: "No se pudo cargar el libro",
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
                Row {
                    BookCover(
                        book = detail.book,
                        modifier = Modifier
                            .width(124.dp)
                            .height(186.dp),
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
                                    text = "Progreso ${(detail.book.progressPercent * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                if (detail.files.size > 1) {
                    Text("Archivo", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        detail.files.forEach { file ->
                            FilterChip(
                                selected = state.selectedFile?.id == file.id,
                                onClick = { viewModel.selectFile(file) },
                                label = {
                                    Text(file.format.name + if (file.isPrimary) " · principal" else "")
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                detail.book.description?.takeIf { it.isNotBlank() }?.let { description ->
                    Text("Sinopsis", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                        Text("Leer")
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
                        Icon(Icons.Default.Delete, contentDescription = "Borrar descarga")
                    }
                }

                state.message?.let { message ->
                    Spacer(Modifier.height(12.dp))
                    AssistChip(onClick = {}, label = { Text(message) })
                }

                if (detail.book.downloaded) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Disponible sin conexión",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
