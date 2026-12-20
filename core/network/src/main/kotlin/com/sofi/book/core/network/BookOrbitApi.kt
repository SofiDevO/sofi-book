package com.sofi.book.core.network

import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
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

    @GET("api/v1/libraries")
    suspend fun libraries(): List<LibraryDto>

    @POST("api/v1/libraries/{id}/books")
    suspend fun libraryBooks(
        @Path("id") libraryId: Long,
        @Body body: BooksQueryRequest = BooksQueryRequest(),
    ): BooksPageDto

    @GET("api/v1/books/{id}")
    suspend fun book(@Path("id") bookId: Long): BookDto

    @GET("api/v1/books/{id}/progress")
    suspend fun bookProgress(@Path("id") bookId: Long): List<ProgressDto>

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
    suspend fun achievements(): List<AchievementDto>

    @GET("api/v1/user-statistics/summary")
    suspend fun statsSummary(): UserStatsSummaryDto

    @Streaming
    @GET("api/v1/books/files/{fileId}/download")
    suspend fun download(@Path("fileId") fileId: Long): ResponseBody
}
