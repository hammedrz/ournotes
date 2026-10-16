package com.ournotes.data.api

import com.ournotes.data.model.Note
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

@JsonClass(generateAdapter = true)
data class SyncPayload(
    val notes: List<Note>
)

interface SyncApi {
    // A universal collaboration key sync endpoint or generic key-value sync
    @GET("sync/{key}")
    suspend fun getNotes(@Path("key") key: String): SyncPayload

    @POST("sync/{key}")
    suspend fun uploadNotes(
        @Path("key") key: String,
        @Body payload: SyncPayload
    ): SyncPayload
}
