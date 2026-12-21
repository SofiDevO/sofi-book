package com.sofi.book.core.data

import com.sofi.book.core.common.AppResult
import com.sofi.book.core.common.DispatchersProvider
import com.sofi.book.core.domain.ExploreRepository
import com.sofi.book.core.model.AuthorSummary
import com.sofi.book.core.model.Book
import com.sofi.book.core.model.BrowseCounts
import com.sofi.book.core.model.BrowseQuery
import com.sofi.book.core.model.ExploreKind
import com.sofi.book.core.model.GenreSummary
import com.sofi.book.core.model.Paged
import com.sofi.book.core.model.SeriesSummary
import com.sofi.book.core.network.ApiProvider
import com.sofi.book.core.network.BooksQueryRequest
import com.sofi.book.core.network.PaginationDto
import com.sofi.book.core.network.SessionStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

/**
 * Listados de Explorar. Las listas son pequeñas (decenas de entradas), así que
 * se pide una página grande y el filtrado A-Z / 1-9 / Recientes se hace en la UI.
 */
@Singleton
class ExploreRepositoryImpl @Inject constructor(
    private val apiProvider: ApiProvider,
    private val sessionStore: SessionStore,
    private val dispatchers: DispatchersProvider,
) : ExploreRepository {

    override suspend fun counts(): AppResult<BrowseCounts> = withContext(dispatchers.io) {
        safeCall { apiProvider.api().browseCounts().toDomain() }
    }

    override suspend fun authors(query: BrowseQuery): AppResult<Paged<AuthorSummary>> =
        withContext(dispatchers.io) {
            safeCall {
                val serverUrl = sessionStore.serverUrl()
                val page = apiProvider.api().authors(
                    q = query.q.ifBlank { null },
                    page = query.page,
                    size = query.size,
                    sort = query.sort,
                    order = query.order,
                )
                Paged(
                    items = page.items.map { it.toDomain(serverUrl) },
                    total = page.total,
                    page = page.page,
                    size = page.size,
                )
            }
        }

    override suspend fun series(query: BrowseQuery): AppResult<Paged<SeriesSummary>> =
        withContext(dispatchers.io) {
            safeCall {
                val serverUrl = sessionStore.serverUrl()
                val api = apiProvider.api()
                // `kind` no está en el contrato documentado de v3.13: si el
                // servidor lo rechaza se repite la petición sin él.
                val page = if (query.kind == null) {
                    api.series(
                        q = query.q.ifBlank { null },
                        page = query.page,
                        size = query.size,
                        sort = query.sort,
                        order = query.order,
                    )
                } else {
                    runCatching {
                        api.series(
                            q = query.q.ifBlank { null },
                            page = query.page,
                            size = query.size,
                            sort = query.sort,
                            order = query.order,
                            kind = query.kind,
                        )
                    }.getOrElse {
                        api.series(
                            q = query.q.ifBlank { null },
                            page = query.page,
                            size = query.size,
                            sort = query.sort,
                            order = query.order,
                        )
                    }
                }
                Paged(
                    items = page.items.map { it.toDomain(serverUrl) },
                    total = page.total,
                    page = page.page,
                    size = page.size,
                )
            }
        }

    override suspend fun genres(query: BrowseQuery): AppResult<Paged<GenreSummary>> =
        withContext(dispatchers.io) {
            safeCall {
                val serverUrl = sessionStore.serverUrl()
                val page = apiProvider.api().genres(
                    q = query.q.ifBlank { null },
                    page = query.page,
                    size = query.size,
                    sort = query.sort,
                    order = query.order,
                )
                Paged(
                    items = page.items.map { it.toDomain(serverUrl) },
                    total = page.total,
                    page = page.page,
                    size = page.size,
                )
            }
        }

    override suspend fun books(
        kind: ExploreKind,
        id: Long,
        page: Int,
        size: Int,
    ): AppResult<Paged<Book>> = withContext(dispatchers.io) {
        safeCall {
            val serverUrl = sessionStore.serverUrl()
            val api = apiProvider.api()
            val response = when (kind) {
                ExploreKind.AUTHOR -> api.authorBooks(
                    authorId = id,
                    page = page,
                    size = size,
                )
                ExploreKind.SERIES, ExploreKind.MAGAZINE -> api.seriesBooks(
                    seriesId = id,
                    page = page,
                    size = size,
                )
                ExploreKind.GENRE -> api.genreBooks(
                    genreId = id,
                    body = BooksQueryRequest(pagination = PaginationDto(page = page, size = size)),
                )
            }
            Paged(
                items = response.items.map { it.toDomain(serverUrl) },
                total = response.total,
                page = response.page,
                size = response.size,
            )
        }
    }
}
