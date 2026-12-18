package com.example.listenyourmusic.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface YouTubeMusicApi {
    @GET("api/v1/search")
    suspend fun searchSongs(
        @Query("q") query: String,
        @Query("type") type: String = "video"
    ): List<InvidiousSearchItem>

    @GET("api/v1/videos/{videoId}")
    suspend fun getStreamInfo(
        @Path("videoId") videoId: String
    ): InvidiousVideoResponse
}

data class InvidiousSearchItem(
    @SerializedName("type") val type: String?,
    @SerializedName("videoId") val videoId: String?,
    @SerializedName("title") val title: String?,
    @SerializedName("author") val author: String?,
    @SerializedName("videoThumbnails") val videoThumbnails: List<InvidiousThumbnail>?,
    @SerializedName("lengthSeconds") val lengthSeconds: Long?
)

data class InvidiousThumbnail(
    @SerializedName("quality") val quality: String?,
    @SerializedName("url") val url: String?
)

data class InvidiousVideoResponse(
    @SerializedName("adaptiveFormats") val adaptiveFormats: List<InvidiousFormat>?
)

data class InvidiousFormat(
    @SerializedName("url") val url: String?,
    @SerializedName("type") val type: String?,
    @SerializedName("container") val container: String?
)
