package com.sofi.book.feature.explore

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sofi.book.core.common.AppResult
import com.sofi.book.core.common.getOrNull
import com.sofi.book.core.common.userMessage
import com.sofi.book.core.domain.CreateCollectionUseCase
import com.sofi.book.core.domain.LoadAuthorsUseCase
import com.sofi.book.core.domain.LoadBrowseCountsUseCase
import com.sofi.book.core.domain.LoadCollectionsUseCase
import com.sofi.book.core.domain.LoadExploreBooksUseCase
import com.sofi.book.core.domain.LoadGenresUseCase
import com.sofi.book.core.domain.LoadSeriesUseCase
import com.sofi.book.core.domain.LoadSmartScopesUseCase
import com.sofi.book.core.model.AuthorSummary
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.BookCollection
import com.sofi.book.core.model.BrowseCounts
import com.sofi.book.core.model.BrowseQuery
import com.sofi.book.core.model.ExploreKind
import com.sofi.book.core.model.GenreSummary
import com.sofi.book.core.model.SeriesSummary
import com.sofi.book.core.model.SmartScopeSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ExploreFilter { ALL, ALPHABETICAL, NUMERIC, RECENT }

/** Entrada común de las listas de Explorar. */
data class ExploreEntry(
    val id: Long,
    val name: String,
    val bookCount: Int,
    val lastAddedAt: String?,
    val authorsLine: String? = null,
    val libraryCount: Int? = null,
    val isPeriodical: Boolean = false,
)

data class ExploreUiState(
    val category: String = CATEGORY_AUTHORS,
    val counts: BrowseCounts? = null,
    val query: String = "",
    val filter: ExploreFilter = ExploreFilter.ALL,
    val loading: Boolean = true,
    val error: String? = null,
    val authors: List<AuthorSummary> = emptyList(),
    val series: List<SeriesSummary> = emptyList(),
    val genres: List<GenreSummary> = emptyList(),
    val collections: List<BookCollection> = emptyList(),
    val smartScopes: List<SmartScopeSummary> = emptyList(),
    val creatingCollection: Boolean = false,
    val collectionError: String? = null,
) {
    val entries: List<ExploreEntry>
        get() {
            val base = when (category) {
                CATEGORY_AUTHORS -> authors.map {
                    ExploreEntry(it.id, it.name, it.bookCount, it.lastAddedAt)
                }
                CATEGORY_SERIES -> series.filter { !it.isPeriodical }.map {
                    ExploreEntry(
                        id = it.id,
                        name = it.name,
                        bookCount = it.bookCount,
                        lastAddedAt = it.lastAddedAt,
                        authorsLine = it.authors.joinToString(", ").ifBlank { null },
                    )
                }
                CATEGORY_MAGAZINES -> series.filter { it.isPeriodical }.map {
                    ExploreEntry(
                        id = it.id,
                        name = it.name,
                        bookCount = it.bookCount,
                        lastAddedAt = it.lastAddedAt,
                        isPeriodical = true,
                    )
                }
                CATEGORY_COLLECTIONS -> collections.map {
                    ExploreEntry(
                        id = it.id,
                        name = it.name,
                        bookCount = it.bookCount,
                        lastAddedAt = null,
                        authorsLine = it.description?.takeIf { d -> d.isNotBlank() },
                    )
                }
                CATEGORY_SCOPES -> smartScopes.map {
                    ExploreEntry(
                        id = it.id,
                        name = it.name,
                        bookCount = it.bookCount,
                        lastAddedAt = null,
                    )
                }
                else -> genres.map {
                    ExploreEntry(
                        id = it.id,
                        name = it.name,
                        bookCount = it.bookCount,
                        lastAddedAt = it.lastAddedAt,
                        libraryCount = it.libraryCount,
                    )
                }
            }
            val searched = if (query.isBlank()) {
                base
            } else {
                base.filter { it.name.contains(query, ignoreCase = true) }
            }
            return when (filter) {
                ExploreFilter.ALL -> searched
                ExploreFilter.ALPHABETICAL -> searched
                    .filter { it.name.firstOrNull()?.isLetter() == true }
                    .sortedBy { it.name.lowercase() }
                ExploreFilter.NUMERIC -> searched
                    .filter { it.name.firstOrNull()?.isDigit() == true }
                    .sortedBy { it.name.lowercase() }
                ExploreFilter.RECENT -> searched.sortedByDescending { it.lastAddedAt.orEmpty() }
            }
        }

    /** Series o revistas con la búsqueda y el filtro actuales. */
    val visibleSeries: List<SeriesSummary>
        get() {
            val isMagazines = category == CATEGORY_MAGAZINES
            val base = series
                .filter { if (isMagazines) it.isPeriodical else !it.isPeriodical }
                .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
            return when (filter) {
                ExploreFilter.ALL -> base
                ExploreFilter.ALPHABETICAL -> base
                    .filter { it.name.firstOrNull()?.isLetter() == true }
                    .sortedBy { it.name.lowercase() }
                ExploreFilter.NUMERIC -> base
                    .filter { it.name.firstOrNull()?.isDigit() == true }
                    .sortedBy { it.name.lowercase() }
                ExploreFilter.RECENT -> base.sortedByDescending { it.lastAddedAt.orEmpty() }
            }
        }
}

const val CATEGORY_AUTHORS = "authors"
const val CATEGORY_SERIES = "series"
const val CATEGORY_MAGAZINES = "magazines"
const val CATEGORY_GENRES = "genres"
const val CATEGORY_COLLECTIONS = "collections"
const val CATEGORY_SCOPES = "scopes"

/** Clave de categoría de la lista → tipo de entrada al abrir sus libros. */
fun categoryKind(category: String): ExploreKind = when (category) {
    CATEGORY_SERIES -> ExploreKind.SERIES
    CATEGORY_MAGAZINES -> ExploreKind.MAGAZINE
    CATEGORY_GENRES -> ExploreKind.GENRE
    CATEGORY_COLLECTIONS -> ExploreKind.COLLECTION
    CATEGORY_SCOPES -> ExploreKind.SMART_SCOPE
    else -> ExploreKind.AUTHOR
}

@HiltViewModel
class ExploreViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val loadCounts: LoadBrowseCountsUseCase,
    private val loadAuthors: LoadAuthorsUseCase,
    private val loadSeries: LoadSeriesUseCase,
    private val loadGenres: LoadGenresUseCase,
    private val loadCollections: LoadCollectionsUseCase,
    private val loadSmartScopes: LoadSmartScopesUseCase,
    private val createCollection: CreateCollectionUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(
        ExploreUiState(
            category = savedStateHandle.get<String>("category") ?: CATEGORY_AUTHORS,
        ),
    )
    val state: StateFlow<ExploreUiState> = _state.asStateFlow()

    private var seriesLoaded = false
    private var collectionsLoaded = false
    private var scopesLoaded = false

    init {
        fetchCounts()
        loadCurrent()
    }

    fun selectCategory(category: String) {
        if (_state.value.category == category) return
        _state.update { it.copy(category = category, filter = ExploreFilter.ALL, error = null) }
        loadCurrent()
    }

    fun onQueryChange(query: String) = _state.update { it.copy(query = query) }

    fun onFilterChange(filter: ExploreFilter) = _state.update { it.copy(filter = filter) }

    fun retry() = loadCurrent()

    private fun fetchCounts() {
        viewModelScope.launch {
            val counts = loadCounts().getOrNull() ?: return@launch
            _state.update { it.copy(counts = counts) }
        }
    }

    fun loadCurrent() {
        val category = _state.value.category
        when (category) {
            CATEGORY_AUTHORS -> if (_state.value.authors.isEmpty()) loadAuthorsList()
            CATEGORY_SERIES, CATEGORY_MAGAZINES -> if (!seriesLoaded) loadSeriesList()
            CATEGORY_COLLECTIONS -> if (!collectionsLoaded) loadCollectionsList()
            CATEGORY_SCOPES -> if (!scopesLoaded) loadScopesList()
            else -> if (_state.value.genres.isEmpty()) loadGenresList()
        }
    }

    private fun loadCollectionsList() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = loadCollections()) {
                is AppResult.Success -> {
                    collectionsLoaded = true
                    _state.update { it.copy(loading = false, collections = result.value) }
                }
                is AppResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.userMessage())
                }
            }
        }
    }

    private fun loadScopesList() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = loadSmartScopes()) {
                is AppResult.Success -> {
                    scopesLoaded = true
                    _state.update { it.copy(loading = false, smartScopes = result.value) }
                }
                is AppResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.userMessage())
                }
            }
        }
    }

    fun createNewCollection(name: String, description: String? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(creatingCollection = true, collectionError = null) }
            when (val result = createCollection(name, description)) {
                is AppResult.Success -> _state.update {
                    it.copy(
                        creatingCollection = false,
                        collectionError = null,
                        collections = listOf(result.value) + it.collections,
                    )
                }
                is AppResult.Failure -> _state.update {
                    it.copy(
                        creatingCollection = false,
                        collectionError = result.error.userMessage(),
                    )
                }
            }
        }
    }

    fun clearCollectionError() = _state.update { it.copy(collectionError = null) }

    private fun loadAuthorsList() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = loadAuthors(BrowseQuery())) {
                is AppResult.Success -> _state.update {
                    it.copy(loading = false, authors = result.value.items)
                }
                is AppResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.userMessage())
                }
            }
        }
    }

    private fun loadSeriesList() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = loadSeries(BrowseQuery())) {
                is AppResult.Success -> {
                    seriesLoaded = true
                    _state.update { it.copy(loading = false, series = result.value.items) }
                }
                is AppResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.userMessage())
                }
            }
        }
    }

    private fun loadGenresList() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = loadGenres(BrowseQuery())) {
                is AppResult.Success -> _state.update {
                    it.copy(loading = false, genres = result.value.items)
                }
                is AppResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.userMessage())
                }
            }
        }
    }
}

data class ExploreBooksUiState(
    val loading: Boolean = true,
    val books: List<Book> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class ExploreBooksViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val loadBooks: LoadExploreBooksUseCase,
) : ViewModel() {

    val name: String = savedStateHandle.get<String>("name").orEmpty()
    private val kind = ExploreKind.fromKey(savedStateHandle.get<String>("kind"))
    private val id: Long = savedStateHandle.get<String>("id")?.toLongOrNull() ?: 0L

    private val _state = MutableStateFlow(ExploreBooksUiState())
    val state: StateFlow<ExploreBooksUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val result = loadBooks(kind, id)) {
                is AppResult.Success -> _state.update {
                    it.copy(loading = false, books = result.value.items)
                }
                is AppResult.Failure -> _state.update {
                    it.copy(loading = false, error = result.error.userMessage())
                }
            }
        }
    }
}
