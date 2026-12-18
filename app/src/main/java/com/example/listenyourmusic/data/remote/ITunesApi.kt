package com.example.listenyourmusic.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Query

interface ITunesApi {
    @GET("search")
    suspend fun searchSongs(
        @Query("term") query: String,
        @Query("entity") entity: String = "song",
        @Query("limit") limit: Int = 20
    ): ITunesResponse
}

data class ITunesResponse(
    @SerializedName("results") val results: List<ITunesTrackDto>?
)

data class ITunesTrackDto(
    @SerializedName("trackId") val trackId: Long,
    @SerializedName("trackName") val trackName: String?,
    @SerializedName("artistName") val artistName: String?,
    @SerializedName("artworkUrl100") val artworkUrl100: String?,
    @SerializedName("previewUrl") val previewUrl: String?,
    @SerializedName("trackTimeMillis") val trackTimeMillis: Long?
)
