package com.sofi.book.feature.reader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.sofi.book.core.designsystem.ErrorState
import com.sofi.book.core.designsystem.LoadingState
import com.sofi.book.core.model.ReaderTheme
import com.sofi.book.core.model.TocEntry

const val READER_ROUTE = "reader/{bookId}/{fileId}/{format}"

fun NavController.navigateToReader(bookId: Long, fileId: Long, format: String) {
    navigate("reader/$bookId/$fileId/$format")
}

fun NavGraphBuilder.readerGraph(onBack: () -> Unit) {
    composable(
        route = READER_ROUTE,
        arguments = listOf(
            navArgument("bookId") { type = NavType.LongType },
            navArgument("fileId") { type = NavType.LongType },
            navArgument("format") { type = NavType.StringType },
        ),
    ) {
        ReaderScreen(onBack = onBack)
    }
}

@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    BackHandler {
        viewModel.close()
        onBack()
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.close() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val session = state.session
        val engine = state.engine

        when {
            state.loading -> LoadingState()
            state.error != null -> ErrorState(
                message = state.error.orEmpty(),
                onRetry = onBack,
            )
            session != null && engine != null -> {
                engine.Content(session, Modifier.fillMaxSize())

                ReaderTopBar(
                    title = state.title,
                    onBack = {
                        viewModel.close()
                        onBack()
                    },
                    onToc = { viewModel.showToc(true) },
                    onSettings = { viewModel.showSettings(true) },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                ReaderBottomBar(
                    progression = session.locator.collectAsStateWithLifecycle().value.progression,
                    onPrevious = viewModel::goBackward,
                    onNext = viewModel::goForward,
                    onSeek = viewModel::goToProgression,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        if (state.showSettings) {
            ReaderSettingsSheet(
                settings = state.settings,
                onDismiss = { viewModel.showSettings(false) },
                onApply = viewModel::updateSettings,
            )
        }

        if (state.showToc) {
            TocSheet(
                entries = state.toc,
                onDismiss = { viewModel.showToc(false) },
                onSelect = viewModel::goToEntry,
            )
        }
    }
}

@Composable
private fun ReaderTopBar(
    title: String,
    onBack: () -> Unit,
    onToc: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Salir del lector")
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onToc) {
                Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Índice")
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Ajustes de lectura")
            }
        }
    }
}

@Composable
private fun ReaderBottomBar(
    progression: Double,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevious) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Página anterior")
                }
                Slider(
                    value = progression.toFloat().coerceIn(0f, 1f),
                    onValueChange = { onSeek(it.toDouble()) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onNext) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Página siguiente")
                }
            }
            Text(
                text = "${(progression * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderSettingsSheet(
    settings: com.sofi.book.core.model.ReaderSettings,
    onDismiss: () -> Unit,
    onApply: (com.sofi.book.core.model.ReaderSettings) -> Unit,
) {
    var draft by remember(settings) { mutableStateOf(settings) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
            Text("Ajustes de lectura", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))

            Text("Tema", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReaderTheme.entries.forEach { theme ->
                    FilterChip(
                        selected = draft.theme == theme,
                        onClick = { draft = draft.copy(theme = theme) },
                        label = {
                            Text(
                                when (theme) {
                                    ReaderTheme.LIGHT -> "Claro"
                                    ReaderTheme.DARK -> "Oscuro"
                                    ReaderTheme.SEPIA -> "Sepia"
                                }
                            )
                        },
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Text("Tamaño de letra", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = draft.fontSize,
                onValueChange = { draft = draft.copy(fontSize = it) },
                onValueChangeFinished = { onApply(draft) },
                valueRange = 12f..32f,
            )

            Spacer(Modifier.height(12.dp))
            Text("Interlineado", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = draft.lineHeight,
                onValueChange = { draft = draft.copy(lineHeight = it) },
                onValueChangeFinished = { onApply(draft) },
                valueRange = 1.2f..2.2f,
            )

            Spacer(Modifier.height(12.dp))
            Text("Márgenes", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = draft.margins,
                onValueChange = { draft = draft.copy(margins = it) },
                onValueChangeFinished = { onApply(draft) },
                valueRange = 0f..2f,
            )

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilterChip(
                    selected = true,
                    onClick = { onApply(draft) },
                    label = { Text("Aplicar") },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TocSheet(
    entries: List<TocEntry>,
    onDismiss: () -> Unit,
    onSelect: (TocEntry) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = "Índice",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (entries.isEmpty()) {
                Text(
                    text = "Este libro no incluye índice.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.height(420.dp)) {
                    items(entries) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(entry) }
                                .padding(
                                    start = 16.dp + (entry.level * 16).dp,
                                    end = 16.dp,
                                    top = 12.dp,
                                    bottom = 12.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(16.dp)
                                    .background(
                                        if (entry.level == 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            Color.Transparent
                                        }
                                    ),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
