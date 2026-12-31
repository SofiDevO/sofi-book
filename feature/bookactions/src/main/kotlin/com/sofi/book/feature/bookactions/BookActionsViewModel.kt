package com.sofi.book.feature.bookactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sofi.book.core.common.AppMessages
import com.sofi.book.core.common.AppResult
import com.sofi.book.core.common.userMessage
import com.sofi.book.core.domain.AddBookToCollectionUseCase
import com.sofi.book.core.domain.CreateCollectionUseCase
import com.sofi.book.core.domain.DeleteBookFromServerUseCase
import com.sofi.book.core.domain.DeleteBookmarkUseCase
import com.sofi.book.core.domain.DeleteDownloadUseCase
import com.sofi.book.core.domain.DownloadBookUseCase
import com.sofi.book.core.domain.GetBookUseCase
import com.sofi.book.core.domain.LoadBookmarksUseCase
import com.sofi.book.core.domain.LoadCollectionsUseCase
import com.sofi.book.core.domain.SendBookByEmailUseCase
import com.sofi.book.core.domain.SetBookStatusUseCase
import com.sofi.book.core.domain.UpdateBookMetadataUseCase
import com.sofi.book.core.domain.UpdateBookmarkUseCase
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.BookCollection
import com.sofi.book.core.model.BookMetadataUpdate
import com.sofi.book.core.model.Bookmark
import com.sofi.book.core.model.ReadStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BookActionsUiState(
    val selectedBook: Book? = null,
    val statusPickerOpen: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
    /** Se incrementa al mutar algo para que la pantalla anfitriona recargue. */
    val changes: Int = 0,
    val organizeBook: Book? = null,
    val collections: List<BookCollection> = emptyList(),
    val collectionsLoading: Boolean = false,
    val metadataBookId: Long? = null,
    val metadataDraft: BookMetadataUpdate? = null,
    val metadataLoading: Boolean = false,
    val metadataSaving: Boolean = false,
    val bookmarksBookId: Long? = null,
    val bookmarks: List<Bookmark> = emptyList(),
    val bookmarksLoading: Boolean = false,
    val editingBookmark: Bookmark? = null,
    val confirmDeleteBook: Book? = null,
)

@HiltViewModel
class BookActionsViewModel @Inject constructor(
    private val getBook: GetBookUseCase,
    private val updateMetadata: UpdateBookMetadataUseCase,
    private val deleteFromServer: DeleteBookFromServerUseCase,
    private val sendByEmail: SendBookByEmailUseCase,
    private val loadCollections: LoadCollectionsUseCase,
    private val createCollection: CreateCollectionUseCase,
    private val addBookToCollection: AddBookToCollectionUseCase,
    private val downloadBook: DownloadBookUseCase,
    private val deleteDownload: DeleteDownloadUseCase,
    private val setBookStatus: SetBookStatusUseCase,
    private val loadBookmarks: LoadBookmarksUseCase,
    private val updateBookmark: UpdateBookmarkUseCase,
    private val deleteBookmark: DeleteBookmarkUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(BookActionsUiState())
    val state: StateFlow<BookActionsUiState> = _state.asStateFlow()

    fun openMenu(book: Book) {
        _state.update { it.copy(selectedBook = book, statusPickerOpen = false) }
    }

    fun closeMenu() {
        _state.update { it.copy(selectedBook = null, statusPickerOpen = false) }
    }

    fun openStatusPicker() = _state.update { it.copy(statusPickerOpen = true) }

    fun closeStatusPicker() = _state.update { it.copy(statusPickerOpen = false) }

    fun clearMessage() = _state.update { it.copy(message = null) }

    fun setStatus(status: ReadStatus) {
        val book = _state.value.selectedBook ?: return
        viewModelScope.launch {
            when (val result = setBookStatus(book.id, status)) {
                is AppResult.Success -> _state.update {
                    it.copy(
                        selectedBook = null,
                        statusPickerOpen = false,
                        changes = it.changes + 1,
                        message = AppMessages.text("Estado actualizado", "Status updated"),
                    )
                }
                is AppResult.Failure -> _state.update {
                    it.copy(message = result.error.userMessage())
                }
            }
        }
    }

    fun download(book: Book) {
        val fileId = book.fileId ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            when (val result = downloadBook(book.id, fileId, book.format)) {
                is AppResult.Success -> _state.update {
                    it.copy(
                        busy = false,
                        selectedBook = null,
                        changes = it.changes + 1,
                        message = AppMessages.text("Descarga completada", "Download complete"),
                    )
                }
                is AppResult.Failure -> _state.update {
                    it.copy(busy = false, message = result.error.userMessage())
                }
            }
        }
    }

    fun removeDownload(book: Book) {
        val fileId = book.fileId ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            when (val result = deleteDownload(fileId)) {
                is AppResult.Success -> _state.update {
                    it.copy(
                        busy = false,
                        selectedBook = null,
                        changes = it.changes + 1,
                        message = AppMessages.text("Descarga eliminada", "Download removed"),
                    )
                }
                is AppResult.Failure -> _state.update {
                    it.copy(busy = false, message = result.error.userMessage())
                }
            }
        }
    }

    fun openOrganize(book: Book) {
        _state.update {
            it.copy(
                selectedBook = null,
                statusPickerOpen = false,
                organizeBook = book,
                collections = emptyList(),
                collectionsLoading = true,
            )
        }
        reloadCollections(book.id)
    }

    fun dismissOrganize() {
        _state.update {
            it.copy(organizeBook = null, collections = emptyList(), collectionsLoading = false)
        }
    }

    private fun reloadCollections(bookId: Long) {
        viewModelScope.launch {
            _state.update { it.copy(collectionsLoading = true) }
            when (val result = loadCollections(bookId)) {
                is AppResult.Success -> _state.update {
                    it.copy(collections = result.value, collectionsLoading = false)
                }
                is AppResult.Failure -> _state.update {
                    it.copy(
                        collectionsLoading = false,
                        message = result.error.userMessage(),
                    )
                }
            }
        }
    }

    fun addToCollection(collectionId: Long) {
        val book = _state.value.organizeBook ?: return
        viewModelScope.launch {
            when (val result = addBookToCollection(collectionId, book.id)) {
                is AppResult.Success -> {
                    _state.update { current ->
                        current.copy(
                            changes = current.changes + 1,
                            message = AppMessages.text(
                                "Añadido a la colección",
                                "Added to collection",
                            ),
                        )
                    }
                    reloadCollections(book.id)
                }
                is AppResult.Failure -> _state.update {
                    it.copy(message = result.error.userMessage())
                }
            }
        }
    }

    fun createAndAddCollection(
        name: String,
        description: String? = null,
        onResult: (Boolean) -> Unit = {},
    ) {
        val book = _state.value.organizeBook ?: return
        if (name.isBlank()) return onResult(false)
        viewModelScope.launch {
            when (val created = createCollection(name, description)) {
                is AppResult.Success -> {
                    when (val added = addBookToCollection(created.value.id, book.id)) {
                        is AppResult.Success -> {
                            _state.update { current ->
                                current.copy(
                                    changes = current.changes + 1,
                                    message = AppMessages.text(
                                        "Colección creada y añadida",
                                        "Collection created and added",
                                    ),
                                )
                            }
                            reloadCollections(book.id)
                            onResult(true)
                        }
                        is AppResult.Failure -> {
                            _state.update { it.copy(message = added.error.userMessage()) }
                            onResult(false)
                        }
                    }
                }
                is AppResult.Failure -> {
                    _state.update { it.copy(message = created.error.userMessage()) }
                    onResult(false)
                }
            }
        }
    }

    fun openMetadata(book: Book) {
        _state.update {
            it.copy(
                selectedBook = null,
                statusPickerOpen = false,
                metadataBookId = book.id,
                metadataDraft = null,
                metadataLoading = true,
                metadataSaving = false,
            )
        }
        viewModelScope.launch {
            when (val result = getBook(book.id)) {
                is AppResult.Success -> _state.update {
                    it.copy(
                        metadataLoading = false,
                        metadataDraft = result.value.book.toMetadataUpdate(),
                    )
                }
                is AppResult.Failure -> _state.update {
                    it.copy(
                        metadataLoading = false,
                        metadataDraft = book.toMetadataUpdate(),
                        message = result.error.userMessage(),
                    )
                }
            }
        }
    }

    fun dismissMetadata() {
        _state.update {
            it.copy(
                metadataBookId = null,
                metadataDraft = null,
                metadataLoading = false,
                metadataSaving = false,
            )
        }
    }

    fun saveMetadata(update: BookMetadataUpdate) {
        val bookId = _state.value.metadataBookId ?: return
        viewModelScope.launch {
            _state.update { it.copy(metadataSaving = true) }
            when (val result = updateMetadata(bookId, update)) {
                is AppResult.Success -> _state.update {
                    it.copy(
                        metadataBookId = null,
                        metadataDraft = null,
                        metadataSaving = false,
                        changes = it.changes + 1,
                        message = AppMessages.text(
                            "Metadatos actualizados",
                            "Metadata updated",
                        ),
                    )
                }
                is AppResult.Failure -> _state.update {
                    it.copy(
                        metadataSaving = false,
                        message = result.error.userMessage(),
                    )
                }
            }
        }
    }

    fun openBookmarks(book: Book) {
        _state.update {
            it.copy(
                selectedBook = null,
                statusPickerOpen = false,
                bookmarksBookId = book.id,
                bookmarks = emptyList(),
                bookmarksLoading = true,
                editingBookmark = null,
            )
        }
        reloadBookmarks(book.id)
    }

    fun dismissBookmarks() {
        _state.update {
            it.copy(
                bookmarksBookId = null,
                bookmarks = emptyList(),
                bookmarksLoading = false,
                editingBookmark = null,
            )
        }
    }

    private fun reloadBookmarks(bookId: Long) {
        viewModelScope.launch {
            _state.update { it.copy(bookmarksLoading = true) }
            when (val result = loadBookmarks(bookId)) {
                is AppResult.Success -> _state.update {
                    it.copy(bookmarks = result.value, bookmarksLoading = false)
                }
                is AppResult.Failure -> _state.update {
                    it.copy(
                        bookmarksLoading = false,
                        message = result.error.userMessage(),
                    )
                }
            }
        }
    }

    fun startEditBookmark(bookmark: Bookmark) =
        _state.update { it.copy(editingBookmark = bookmark) }

    fun cancelEditBookmark() = _state.update { it.copy(editingBookmark = null) }

    fun saveBookmark(bookmarkId: Long, title: String, note: String?) {
        val bookId = _state.value.bookmarksBookId ?: return
        if (title.isBlank()) return
        viewModelScope.launch {
            when (val result = updateBookmark(bookId, bookmarkId, title, note)) {
                is AppResult.Success -> {
                    _state.update {
                        it.copy(
                            editingBookmark = null,
                            message = AppMessages.text(
                                "Marcador actualizado",
                                "Bookmark updated",
                            ),
                        )
                    }
                    reloadBookmarks(bookId)
                }
                is AppResult.Failure -> _state.update {
                    it.copy(message = result.error.userMessage())
                }
            }
        }
    }

    fun deleteBookmark(bookmark: Bookmark) {
        val bookId = _state.value.bookmarksBookId ?: return
        viewModelScope.launch {
            when (val result = deleteBookmark(bookId, bookmark.id)) {
                is AppResult.Success -> {
                    _state.update {
                        it.copy(
                            message = AppMessages.text(
                                "Marcador eliminado",
                                "Bookmark deleted",
                            ),
                        )
                    }
                    reloadBookmarks(bookId)
                }
                is AppResult.Failure -> _state.update {
                    it.copy(message = result.error.userMessage())
                }
            }
        }
    }

    fun sendEmail(book: Book) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, selectedBook = null) }
            when (val result = sendByEmail(book.id)) {
                is AppResult.Success -> _state.update {
                    it.copy(
                        busy = false,
                        message = AppMessages.text(
                            "Libro enviado por correo",
                            "Book sent by email",
                        ),
                    )
                }
                is AppResult.Failure -> _state.update {
                    it.copy(busy = false, message = result.error.userMessage())
                }
            }
        }
    }

    fun requestDelete(book: Book) {
        _state.update {
            it.copy(selectedBook = null, statusPickerOpen = false, confirmDeleteBook = book)
        }
    }

    fun dismissDelete() = _state.update { it.copy(confirmDeleteBook = null) }

    fun confirmDelete() {
        val book = _state.value.confirmDeleteBook ?: return
        viewModelScope.launch {
            when (val result = deleteFromServer(book.id)) {
                is AppResult.Success -> _state.update {
                    it.copy(
                        confirmDeleteBook = null,
                        changes = it.changes + 1,
                        message = AppMessages.text(
                            "Libro eliminado del servidor",
                            "Book deleted from server",
                        ),
                    )
                }
                is AppResult.Failure -> _state.update {
                    it.copy(message = result.error.userMessage())
                }
            }
        }
    }
}

private fun Book.toMetadataUpdate(): BookMetadataUpdate = BookMetadataUpdate(
    title = title,
    subtitle = subtitle,
    authors = authors,
    description = description,
    publisher = publisher,
    publishedYear = publishedYear,
    language = language,
    seriesName = seriesName,
    seriesIndex = seriesIndex?.let {
        if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString()
    },
    isbn = isbn,
    pageCount = pageCount,
    genres = genres,
    tags = tags,
)
