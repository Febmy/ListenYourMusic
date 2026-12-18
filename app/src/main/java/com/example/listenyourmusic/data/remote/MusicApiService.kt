package com.example.listenyourmusic.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

// --- 1. SPOTIFY API ---
interface SpotifyAuthApi {
    @FormUrlEncoded
    @POST("api/token")
    suspend fun getAccessToken(
        @Header("Authorization") basicAuth: String,
        @Field("grant_type") grantType: String = "client_credentials"
    ): SpotifyTokenResponse
}

interface SpotifySearchApi {
    @GET("v1/search")
    suspend fun searchTracks(
        @Header("Authorization") bearerToken: String,
        @Query("q") query: String,
        @Query("type") type: String = "track",
        @Query("limit") limit: Int = 15
    ): SpotifySearchResponse
}

data class SpotifyTokenResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("expires_in") val expiresIn: Int
)

data class SpotifySearchResponse(
    val tracks: SpotifyTracksPage?
)

data class SpotifyTracksPage(
    val items: List<SpotifyTrackDto>
)

data class SpotifyTrackDto(
    val id: String,
    val name: String,
    @SerializedName("duration_ms") val durationMs: Long,
    @SerializedName("preview_url") val previewUrl: String?,
    val artists: List<SpotifyArtistDto>,
    val album: SpotifyAlbumDto
)

data class SpotifyArtistDto(val name: String)
data class SpotifyAlbumDto(val images: List<SpotifyImageDto>)
data class SpotifyImageDto(val url: String)

// --- 2. YOUTUBE AUDIO STREAM EXTRACTOR API (Contoh via Piped/Invidious Instance) ---
interface YouTubeStreamApi {
    @GET("search")
    suspend fun searchAudio(
        @Query("q") query: String
    ): YouTubeSearchResponse

    @GET("stream")
    suspend fun getStreamDetail(
        @Query("id") videoId: String
    ): YouTubeStreamDetailResponse
}

data class YouTubeSearchResponse(
    val items: List<YouTubeSearchItemDto>
)

data class YouTubeSearchItemDto(
    val url: String, // format: "/watch?v=VIDEO_ID"
    val title: String,
    val uploaderName: String?,
    val thumbnail: String?,
    val duration: Long
)

data class YouTubeStreamDetailResponse(
    val audioStreams: List<AudioStreamDto>
)

data class AudioStreamDto(
    val url: String,
    val mimeType: String,
    val bitrate: Int
)

// --- 3. ITUNES / APPLE MUSIC CATALOG API (Gratis Tanpa API Key) ---
interface AppleMusicCatalogApi {
    @GET("search")
    suspend fun searchSongs(
        @Query("term") term: String,
        @Query("media") media: String = "music",
        @Query("entity") entity: String = "song",
        @Query("limit") limit: Int = 20
    ): AppleMusicSearchResponse
}

data class AppleMusicSearchResponse(
    val results: List<AppleMusicTrackDto>
)

data class AppleMusicTrackDto(
    val trackId: Long,
    val trackName: String,
    val artistName: String,
    val artworkUrl100: String,
    val previewUrl: String?,
    val trackTimeMillis: Long?
)

// --- 4. AUDIUS OPEN MUSIC API (Gratis Tanpa API Key - Full Song Stream) ---
interface AudiusMusicApi {
    @GET("v1/tracks/search")
    suspend fun searchTracks(
        @Query("query") query: String,
        @Query("app_name") appName: String = "ListenYourMusic"
    ): AudiusSearchResponse
}

data class AudiusSearchResponse(
    val data: List<AudiusTrackDto>?
)

data class AudiusTrackDto(
    val id: String,
    val title: String,
    val duration: Long, // dalam detik
    val user: AudiusUserDto?,
    val artwork: AudiusArtworkDto?
)

data class AudiusUserDto(
    val name: String
)

data class AudiusArtworkDto(
    @SerializedName("480x480") val medium: String?,
    @SerializedName("1000x1000") val large: String?
)

// --- 5. SAAVN FULL STREAM VIA CLOUDFLARE WORKER ---
interface SaavnMusicApi {
    @GET("saavn")
    suspend fun searchSongs(
        @Query("q") query: String
    ): WorkerSaavnResponse
}

data class WorkerSaavnResponse(
    val results: List<WorkerSaavnTrackDto>?
)

data class WorkerSaavnTrackDto(
    val id: String,
    val title: String,
    val artist: String,
    val image: String,
    val duration: Int,
    val streamUrl: String
)

// --- LRCLIB SYNCED LYRICS API (Gratis Tanpa API Key) ---
// --- LRCLIB SYNCED LYRICS API (Gratis Tanpa API Key) ---
interface LrcLibApi {
    @GET("api/get")
    suspend fun getLyrics(
        @Query("track_name") trackName: String,
        @Query("artist_name") artistName: String
    ): LrcLibResponse

    @GET("api/search")
    suspend fun searchLyrics(
        @Query("q") query: String
    ): List<LrcLibResponse>
}

data class LrcLibResponse(
    val id: Int?,
    val trackName: String?,
    val artistName: String?,
    val plainLyrics: String?,
    val syncedLyrics: String?
)