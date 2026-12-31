package com.sofi.book.feature.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sofi.book.core.designsystem.BookRow
import com.sofi.book.core.designsystem.EmptyState
import com.sofi.book.core.domain.DeleteDownloadUseCase
import com.sofi.book.core.domain.ObserveDownloadsUseCase
import com.sofi.book.core.model.Book
import com.sofi.book.feature.bookactions.BookActionsHost
import com.sofi.book.feature.bookactions.BookActionsViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val DOWNLOADS_ROUTE = "downloads"

data class DownloadsUiState(
    val loading: Boolean = true,
    val books: List<Book> = emptyList(),
)

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    observeDownloads: ObserveDownloadsUseCase,
    private val deleteDownload: DeleteDownloadUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(DownloadsUiState())
    val state: StateFlow<DownloadsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            observeDownloads().collect { books ->
                _state.update { it.copy(books = books, loading = false) }
            }
        }
    }

    fun remove(book: Book) {
        val fileId = book.fileId ?: return
        viewModelScope.launch { deleteDownload(fileId) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    onOpenBook: (Long) -> Unit,
    onRead: (bookId: Long, fileId: Long, format: String) -> Unit = { _, _, _ -> },
    viewModel: DownloadsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions: BookActionsViewModel = hiltViewModel()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.downloads_title)) }) },
    ) { padding ->
        if (state.books.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.downloads_empty_title),
                message = stringResource(R.string.downloads_empty_message),
                modifier = Modifier.padding(padding).padding(bottom = 88.dp),
                icon = Icons.Default.CloudOff,
            )
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.books, key = { it.id }) { book ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BookRow(
                            book = book,
                            onClick = { onOpenBook(book.id) },
                            onLongClick = { actions.openMenu(book) },
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = { viewModel.remove(book) }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.downloads_delete),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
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
        onOpenDetails = { onOpenBook(it.id) },
    )
}
