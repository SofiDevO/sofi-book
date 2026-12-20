package com.sofi.book.feature.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sofi.book.core.common.AppResult
import com.sofi.book.core.common.userMessage
import com.sofi.book.core.domain.DeleteDownloadUseCase
import com.sofi.book.core.domain.DownloadBookUseCase
import com.sofi.book.core.domain.GetBookUseCase
import com.sofi.book.core.domain.ObserveLibraryUseCase
import com.sofi.book.core.domain.RefreshLibraryUseCase
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.BookDetail
import com.sofi.book.core.model.BookFile
import com.sofi.book.core.model.MediaType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val books: List<Book> = emptyList(),
    val query: String = "",
    val error: String? = null,
) {
    val visibleBooks: List<Book>
        get() = if (query.isBlank()) {
            books
        } else {
            books.filter { book ->
                book.title.contains(query, ignoreCase = true) ||
                    book.authors.any { it.contains(query, ignoreCase = true) }
            }
        }
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    observeLibrary: ObserveLibraryUseCase,
    private val refreshLibrary: RefreshLibraryUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            observeLibrary().collect { books ->
                _state.update { it.copy(books = books, loading = false) }
            }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(refreshing = true, error = null) }
            when (val result = refreshLibrary()) {
                is AppResult.Success -> _state.update { it.copy(refreshing = false, loading = false) }
                is AppResult.Failure -> _state.update {
                    it.copy(
                        refreshing = false,
                        loading = false,
                        error = result.error.userMessage(),
                    )
                }
            }
        }
    }

    fun onQueryChange(query: String) = _state.update { it.copy(query = query) }
}

data class BookDetailUiState(
    val loading: Boolean = true,
    val detail: BookDetail? = null,
    val selectedFile: BookFile? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val message: String? = null,
)

@HiltViewModel
class BookDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getBook: GetBookUseCase,
    private val downloadBook: DownloadBookUseCase,
    private val deleteDownload: DeleteDownloadUseCase,
) : ViewModel() {

    private val bookId: Long = checkNotNull(savedStateHandle["bookId"])

    private val _state = MutableStateFlow(BookDetailUiState())
    val state: StateFlow<BookDetailUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = getBook(bookId)) {
                is AppResult.Success -> _state.update {
                    it.copy(
                        loading = false,
                        detail = result.value,
                        selectedFile = result.value.primaryFile,
                    )
                }
                is AppResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.userMessage())
                }
            }
        }
    }

    fun selectFile(file: BookFile) = _state.update { it.copy(selectedFile = file) }

    fun download() {
        val detail = _state.value.detail ?: return
        val file = _state.value.selectedFile ?: detail.primaryFile ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null) }
            when (val result = downloadBook(detail.book.id, file.id, file.format)) {
                is AppResult.Success -> _state.update {
                    it.copy(busy = false, message = "Descarga completada")
                }
                is AppResult.Failure -> _state.update {
                    it.copy(busy = false, message = result.error.userMessage())
                }
            }
        }
    }

    fun removeDownload() {
        val file = _state.value.selectedFile ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null) }
            when (val result = deleteDownload(file.id)) {
                is AppResult.Success -> _state.update {
                    it.copy(busy = false, message = "Descarga eliminada")
                }
                is AppResult.Failure -> _state.update {
                    it.copy(busy = false, message = result.error.userMessage())
                }
            }
        }
    }
}

fun Book.readerFormat(): MediaType = format
