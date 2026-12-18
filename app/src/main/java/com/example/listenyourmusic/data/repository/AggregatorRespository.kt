package com.example.listenyourmusic.data.repository

import android.util.Log
import com.example.listenyourmusic.data.remote.YouTubeMusicApi
import com.example.listenyourmusic.domain.MusicSource
import com.example.listenyourmusic.domain.UnifiedTrack
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class AggregatorRepository {

    companion object {
        // Cache URL audio (.m4a) lintas Fragment & MainActivity
        private val resolvedUrlCache = ConcurrentHashMap<String, String>()
        // Cache hasil pencarian agar kata kunci yang sama muncul 0ms tanpa loading
        private val searchCache = ConcurrentHashMap<String, List<UnifiedTrack>>()
    }

    // OkHttpClient dengan timeout ketat & connection pooling agar request lebih responsif
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    // Khusus YouTube Music via Invidious API
    private val youTubeApi: YouTubeMusicApi = Retrofit.Builder()
        .baseUrl("https://yt.chocolatemoo53.com/")
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(YouTubeMusicApi::class.java)

    suspend fun searchAllSources(query: String): List<UnifiedTrack> {
        val normalizedQuery = query.trim().lowercase()
        if (normalizedQuery.isBlank()) return emptyList()

        // 1. Jika query pernah dicari, kembalikan langsung dari cache (0ms)
        searchCache[normalizedQuery]?.let { cached ->
            if (cached.isNotEmpty()) return cached
        }

        // 2. Hanya ambil dari YouTube Music (tidak menunggu Spotify/Saavn/iTunes/MusicBrainz)
        val youtubeTracks = fetchFromYouTube(query)
        if (youtubeTracks.isNotEmpty()) {
            searchCache[normalizedQuery] = youtubeTracks
        }
        return youtubeTracks
    }

    /**
     * Siapkan URL audio 5 lagu teratas secara paralel di latar belakang
     */
    suspend fun preResolveTopTracks(tracks: List<UnifiedTrack>) = coroutineScope {
        tracks.take(5).forEach { track ->
            if (!resolvedUrlCache.containsKey(track.id)) {
                async { resolvePlayableUrl(track) }
            }
        }
    }

    /**
     * Siapkan URL lagu berikutnya dan sebelumnya saat lagu saat ini sedang diputar,
     * agar tombol Next / Prev langsung bunyi tanpa menunggu.
     */
    suspend fun preResolveNeighbors(playlist: List<UnifiedTrack>, currentIndex: Int) = coroutineScope {
        if (playlist.size <= 1) return@coroutineScope
        val nextIndex = (currentIndex + 1) % playlist.size
        val prevIndex = if (currentIndex - 1 < 0) playlist.size - 1 else currentIndex - 1

        listOf(playlist[nextIndex], playlist[prevIndex]).forEach { neighbor ->
            if (!resolvedUrlCache.containsKey(neighbor.id)) {
                async { resolvePlayableUrl(neighbor) }
            }
        }
    }

    fun isUrlCached(trackId: String): Boolean = !resolvedUrlCache[trackId].isNullOrEmpty()

    private suspend fun fetchFromYouTube(query: String): List<UnifiedTrack> {
        return try {
            // Tambahkan kata kunci "audio" secara halus hanya jika query belum spesifik
            val result = youTubeApi.searchSongs(query)
            result.mapNotNull { dto ->
                val videoId = dto.videoId ?: return@mapNotNull null
                val durationSec = dto.lengthSeconds ?: 0L

                // Filter agar hasil benar-benar lagu (bukan Shorts < 45 detik atau kompilasi > 12 menit)
                if (durationSec in 1..44 || durationSec > 720) return@mapNotNull null

                val bestThumbnail = dto.videoThumbnails?.find { it.quality == "maxresdefault" }?.url
                    ?: dto.videoThumbnails?.find { it.quality == "sddefault" }?.url
                    ?: dto.videoThumbnails?.firstOrNull()?.url.orEmpty()

                UnifiedTrack(
                    id = "yt_$videoId",
                    title = dto.title ?: "Unknown Title",
                    artist = dto.author ?: "YouTube Music",
                    artworkUrl = bestThumbnail,
                    streamUrl = "",
                    durationMs = durationSec * 1000L,
                    source = MusicSource.YOUTUBE
                )
            }
        } catch (e: Exception) {
            Log.e("AggregatorRepo", "YouTube Search Error: ${e.message}")
            emptyList()
        }
    }

    suspend fun resolvePlayableUrl(track: UnifiedTrack): String {
        // 0. Langsung ambil dari cache memori (0ms)
        resolvedUrlCache[track.id]?.let { cached ->
            if (cached.startsWith("http")) return cached
        }

        // 1. Ekstrak audio stream terbaik dari YouTube (prioritaskan audio/mp4 bitrate stabil)
        if (track.id.startsWith("yt_")) {
            return try {
                val videoId = track.id.removePrefix("yt_")
                val streamInfo = youTubeApi.getStreamInfo(videoId)

                // Pilih audio/mp4 (M4A) agar ringan, cepat didekode, dan tidak mudah buffering
                val audioStream = streamInfo.adaptiveFormats?.find { it.type?.contains("audio/mp4") == true }
                    ?: streamInfo.adaptiveFormats?.find { it.type?.contains("audio/webm") == true }
                    ?: streamInfo.adaptiveFormats?.firstOrNull()

                val finalUrl = audioStream?.url.orEmpty()
                if (finalUrl.startsWith("http")) {
                    resolvedUrlCache[track.id] = finalUrl
                }
                finalUrl
            } catch (e: Exception) {
                Log.e("AggregatorRepo", "YouTube Resolve Error: ${e.message}")
                ""
            }
        }

        return track.streamUrl
    }
}