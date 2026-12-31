package com.sofi.book.core.network

import kotlinx.serialization.json.JsonObject
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/**
 * Superficie de BookOrbit usada por sofi-book.
 *
 * La API no es un contrato público estable: cualquier cambio debe aislarse
 * aquí y en los mappers de `core:data`.
 */
interface BookOrbitApi {

    @POST("api/v1/auth/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @POST("api/v1/auth/refresh")
    suspend fun refresh(): LoginResponse

    @GET("api/v1/auth/me")
    suspend fun me(): UserDto

    @PATCH("api/v1/users/me/settings")
    suspend fun updateUserSettings(@Body body: UpdateUserSettingsRequest)

    @GET("api/v1/libraries")
    suspend fun libraries(): List<LibraryDto>

    @POST("api/v1/scanner/libraries/{id}/scan")
    suspend fun scanLibrary(@Path("id") libraryId: Long)

    @POST("api/v1/libraries/{id}/books")
    suspend fun libraryBooks(
        @Path("id") libraryId: Long,
        @Body body: BooksQueryRequest = BooksQueryRequest(),
    ): BooksPageDto

    @GET("api/v1/books/{id}")
    suspend fun book(@Path("id") bookId: Long): BookDto

    @PATCH("api/v1/books/{id}/metadata")
    suspend fun updateBookMetadata(
        @Path("id") bookId: Long,
        @Body body: JsonObject,
    ): BookDto

    @DELETE("api/v1/books")
    suspend fun deleteBooks(@Body body: DeleteBooksRequest)

    @POST("api/v1/email/send/quick/{bookId}")
    suspend fun quickSendBook(@Path("bookId") bookId: Long)

    @GET("api/v1/books/{id}/progress")
    suspend fun bookProgress(@Path("id") bookId: Long): List<ProgressDto>

    @PATCH("api/v1/books/{id}/personal-rating")
    suspend fun setPersonalRating(@Path("id") bookId: Long, @Body body: PersonalRatingRequest)

    @PATCH("api/v1/books/{id}/status")
    suspend fun setReadStatus(@Path("id") bookId: Long, @Body body: SetReadStatusRequest)

    @POST("api/v1/books/files/{fileId}/progress")
    suspend fun saveProgress(
        @Path("fileId") fileId: Long,
        @Body body: SaveProgressRequest,
    )

    @POST("api/v1/books/files/{fileId}/sessions")
    suspend fun saveSession(
        @Path("fileId") fileId: Long,
        @Body body: ReadingSessionRequest,
    )

    @GET("api/v1/achievements")
    suspend fun achievements(): AchievementCatalogueDto

    @GET("api/v1/books/{bookId}/bookmarks")
    suspend fun bookmarks(
        @Path("bookId") bookId: Long,
        @Query("readerFileId") readerFileId: Long? = null,
    ): List<BookmarkDto>

    @POST("api/v1/books/{bookId}/bookmarks")
    suspend fun createBookmark(
        @Path("bookId") bookId: Long,
        @Body body: CreateBookmarkRequest,
    ): BookmarkDto

    @PATCH("api/v1/books/{bookId}/bookmarks/{bookmarkId}")
    suspend fun updateBookmark(
        @Path("bookId") bookId: Long,
        @Path("bookmarkId") bookmarkId: Long,
        @Body body: JsonObject,
    ): BookmarkDto

    @DELETE("api/v1/books/{bookId}/bookmarks/{bookmarkId}")
    suspend fun deleteBookmark(
        @Path("bookId") bookId: Long,
        @Path("bookmarkId") bookmarkId: Long,
    )

    @POST("api/v1/books/{bookId}/annotations")
    suspend fun createAnnotation(
        @Path("bookId") bookId: Long,
        @Body body: CreateAnnotationRequest,
    ): AnnotationDto

    @GET("api/v1/browse-counts")
    suspend fun browseCounts(): BrowseCountsDto

    @GET("api/v1/authors")
    suspend fun authors(
        @Query("q") q: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 100,
        @Query("sort") sort: String = "name",
        @Query("order") order: String = "asc",
    ): AuthorsPageDto

    @GET("api/v1/authors/{id}/books")
    suspend fun authorBooks(
        @Path("id") authorId: Long,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 100,
        @Query("sort") sort: String = "title",
        @Query("order") order: String = "asc",
    ): BookCardsPageDto

    @GET("api/v1/series")
    suspend fun series(
        @Query("q") q: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 100,
        @Query("sort") sort: String = "name",
        @Query("order") order: String = "asc",
        @Query("kind") kind: String? = null,
    ): SeriesPageDto

    @GET("api/v1/series/{seriesId}/books")
    suspend fun seriesBooks(
        @Path("seriesId") seriesId: Long,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 100,
        @Query("sort") sort: String = "seriesIndex",
        @Query("order") order: String = "asc",
    ): BookCardsPageDto

    @GET("api/v1/genres")
    suspend fun genres(
        @Query("q") q: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 100,
        @Query("sort") sort: String = "name",
        @Query("order") order: String = "asc",
    ): TaxonomyPageDto

    @POST("api/v1/genres/{id}/books/query")
    suspend fun genreBooks(
        @Path("id") genreId: Long,
        @Body body: BooksQueryRequest = BooksQueryRequest(),
    ): BookCardsPageDto

    @POST("api/v1/dashboard/widgets/batch")
    suspend fun dashboardWidgets(
        @Body body: DashboardWidgetBatchRequest,
    ): DashboardWidgetBatchResponse

    @POST("api/v1/dashboard/scrollers/batch")
    suspend fun dashboardScrollers(
        @Body body: DashboardScrollerBatchRequest,
    ): DashboardScrollerBatchResponse

    @GET("api/v1/collections")
    suspend fun collections(@Query("bookIds") bookIds: String? = null): List<CollectionDto>

    @POST("api/v1/collections")
    suspend fun createCollection(@Body body: CreateCollectionRequest): CollectionDto

    @GET("api/v1/collections/{id}/books")
    suspend fun collectionBooks(
        @Path("id") collectionId: Long,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 100,
        @Query("q") q: String? = null,
    ): BookCardsPageDto

    @POST("api/v1/collections/{id}/books")
    suspend fun addBooksToCollection(
        @Path("id") collectionId: Long,
        @Body body: CollectionBooksRequest,
    ): CollectionDto

    @GET("api/v1/smart-scopes")
    suspend fun smartScopes(): List<SmartScopeDto>

    @GET("api/v1/smart-scopes/{id}/books")
    suspend fun smartScopeBooks(
        @Path("id") smartScopeId: Long,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 100,
        @Query("q") q: String? = null,
    ): BookCardsPageDto

    @GET("api/v1/user-statistics/summary")
    suspend fun statsSummary(): UserStatsSummaryDto

    @Streaming
    @GET("api/v1/books/files/{fileId}/download")
    suspend fun download(@Path("fileId") fileId: Long): ResponseBody
}
