package com.example.listenyourmusic.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Query

interface MusicBrainzApi {
    @GET("recording")
    suspend fun searchRecordings(
        @Query("query") query: String,
        @Query("fmt") format: String = "json",
        @Query("limit") limit: Int = 20
    ): MusicBrainzResponse
}

data class MusicBrainzResponse(
    @SerializedName("recordings") val recordings: List<RecordingDto>?
)

data class RecordingDto(
    @SerializedName("id") val id: String,
    @SerializedName("title") val title: String,
    @SerializedName("artist-credit") val artistCredit: List<ArtistCreditDto>?,
    @SerializedName("releases") val releases: List<ReleaseDto>?,
    @SerializedName("length") val length: Long?
)

data class ArtistCreditDto(
    @SerializedName("name") val name: String
)

data class ReleaseDto(
    @SerializedName("title") val title: String
)
