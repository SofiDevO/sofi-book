package com.sofi.book.feature.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sofi.book.core.common.AppMessages
import com.sofi.book.core.common.AppResult
import com.sofi.book.core.common.userMessage
import com.sofi.book.core.domain.DeleteDownloadUseCase
import com.sofi.book.core.domain.DownloadBookUseCase
import com.sofi.book.core.domain.GetBookUseCase
import com.sofi.book.core.domain.GetSimilarBooksUseCase
import com.sofi.book.core.domain.ObserveConnectivityUseCase
import com.sofi.book.core.domain.ObserveLibrariesUseCase
import com.sofi.book.core.domain.ObserveLibraryUseCase
import com.sofi.book.core.domain.RefreshLibraryUseCase
import com.sofi.book.core.domain.ServerProgressUseCase
import com.sofi.book.core.domain.SetBookRatingUseCase
import com.sofi.book.core.domain.SetBookStatusUseCase
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.BookDetail
import com.sofi.book.core.model.BookFile
import com.sofi.book.core.model.Library
import com.sofi.book.core.model.MediaType
import com.sofi.book.core.model.ReadStatus
import com.sofi.book.core.model.ReadingProgress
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
    val libraries: List<Library> = emptyList(),
    val selectedLibraryId: Long? = null,
    val query: String = "",
    val error: String? = null,
    val online: Boolean = true,
) {
    /** Sin conexión solo se muestran los libros que se pueden abrir sin red. */
    val availableBooks: List<Book>
        get() = if (online) books else books.filter { it.downloaded }

    val visibleBooks: List<Book>
        get() = availableBooks.filter { book ->
            val matchesLibrary = selectedLibraryId == null || book.libraryId == selectedLibraryId
            val matchesQuery = query.isBlank() ||
                book.title.contains(query, ignoreCase = true) ||
                book.authors.any { it.contains(query, ignoreCase = true) }
            matchesLibrary && matchesQuery
        }

    /** Contador del chip: el del servidor o, si falta, los libros locales. */
    fun countFor(library: Library): Int =
        if (online) {
            library.bookCount ?: books.count { it.libraryId == library.id }
        } else {
            availableBooks.count { it.libraryId == library.id }
        }
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeLibrary: ObserveLibraryUseCase,
    observeLibraries: ObserveLibrariesUseCase,
    observeConnectivity: ObserveConnectivityUseCase,
    private val refreshLibrary: RefreshLibraryUseCase,
    private val downloadBook: DownloadBookUseCase,
    private val deleteDownload: DeleteDownloadUseCase,
    private val setBookStatus: SetBookStatusUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(
        LibraryUiState(
            selectedLibraryId = savedStateHandle.get<Long>("libraryId")?.takeIf { it > 0L },
        ),
    )
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            observeLibrary().collect { books ->
                _state.update { it.copy(books = books, loading = false) }
            }
        }
        viewModelScope.launch {
            observeLibraries().collect { libraries ->
                _state.update { it.copy(libraries = libraries) }
            }
        }
        viewModelScope.launch {
            observeConnectivity().collect { online ->
                _state.update { it.copy(online = online) }
            }
        }
        viewModelScope.launch {
            savedStateHandle.getStateFlow("libraryId", -1L).collect { libraryId ->
                if (libraryId > 0L) {
                    _state.update { it.copy(selectedLibraryId = libraryId) }
                }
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

    fun selectLibrary(libraryId: Long?) = _state.update { it.copy(selectedLibraryId = libraryId) }

    fun download(book: Book) {
        val fileId = book.fileId ?: return
        viewModelScope.launch {
            when (val result = downloadBook(book.id, fileId, book.format)) {
                is AppResult.Success -> refresh()
                is AppResult.Failure -> _state.update {
                    it.copy(error = result.error.userMessage())
                }
            }
        }
    }

    fun removeDownload(book: Book) {
        val fileId = book.fileId ?: return
        viewModelScope.launch {
            when (val result = deleteDownload(fileId)) {
                is AppResult.Success -> refresh()
                is AppResult.Failure -> _state.update {
                    it.copy(error = result.error.userMessage())
                }
            }
        }
    }

    fun setStatus(book: Book, status: ReadStatus) {
        viewModelScope.launch {
            when (val result = setBookStatus(book.id, status)) {
                is AppResult.Success -> refresh()
                is AppResult.Failure -> _state.update {
                    it.copy(error = result.error.userMessage())
                }
            }
        }
    }
}

data class BookDetailUiState(
    val loading: Boolean = true,
    val detail: BookDetail? = null,
    val selectedFile: BookFile? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val serverProgress: List<ReadingProgress> = emptyList(),
    val similarBooks: List<Book> = emptyList(),
)

@HiltViewModel
class BookDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getBook: GetBookUseCase,
    private val getSimilarBooks: GetSimilarBooksUseCase,
    private val serverProgress: ServerProgressUseCase,
    private val downloadBook: DownloadBookUseCase,
    private val deleteDownload: DeleteDownloadUseCase,
    private val setBookRating: SetBookRatingUseCase,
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
                is AppResult.Success -> {
                    _state.update {
                        it.copy(
                            loading = false,
                            detail = result.value,
                            selectedFile = result.value.primaryFile,
                        )
                    }
                    loadExtras(result.value.book)
                }
                is AppResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.userMessage())
                }
            }
        }
    }

    private fun loadExtras(book: Book) {
        viewModelScope.launch {
            when (val result = serverProgress(book.id)) {
                is AppResult.Success -> _state.update { it.copy(serverProgress = result.value) }
                is AppResult.Failure -> Unit
            }
        }
        viewModelScope.launch {
            when (val result = getSimilarBooks(book)) {
                is AppResult.Success -> _state.update { it.copy(similarBooks = result.value) }
                is AppResult.Failure -> Unit
            }
        }
    }

    fun selectFile(file: BookFile) = _state.update { it.copy(selectedFile = file) }

    /** Fija (o borra, con `null`) la calificación personal del libro. */
    fun setRating(rating: Double?) {
        val detail = _state.value.detail ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            when (val result = setBookRating(detail.book.id, rating)) {
                is AppResult.Success -> _state.update {
                    it.copy(busy = false, detail = it.detail?.copy(rating = rating))
                }
                is AppResult.Failure -> _state.update {
                    it.copy(busy = false, message = result.error.userMessage())
                }
            }
        }
    }

    fun download() {
        val detail = _state.value.detail ?: return
        val file = _state.value.selectedFile ?: detail.primaryFile ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null) }
            when (val result = downloadBook(detail.book.id, file.id, file.format)) {
                is AppResult.Success -> _state.update {
                    it.copy(
                        busy = false,
                        message = AppMessages.text(
                            es = "Descarga completada",
                            en = "Download complete",
                        ),
                    )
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
                    it.copy(
                        busy = false,
                        message = AppMessages.text(
                            es = "Descarga eliminada",
                            en = "Download removed",
                        ),
                    )
                }
                is AppResult.Failure -> _state.update {
                    it.copy(busy = false, message = result.error.userMessage())
                }
            }
        }
    }
}

fun Book.readerFormat(): MediaType = format
