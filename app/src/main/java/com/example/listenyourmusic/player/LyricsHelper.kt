package com.example.listenyourmusic.player

import com.example.listenyourmusic.data.remote.LrcLibApi
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

data class LyricLine(
    val timeMs: Long,
    val text: String
)

object LyricsHelper {

    private val lrcApi: LrcLibApi = Retrofit.Builder()
        .baseUrl("https://lrclib.net/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(LrcLibApi::class.java)

    suspend fun fetchSyncedLyrics(rawTitle: String, rawArtist: String): List<LyricLine> {
        // 1. Bersihkan nama artis dari embel-embel YouTube ("- Topic", "VEVO", "Official")
        val cleanArtist = rawArtist
            .replace(" - Topic", "", ignoreCase = true)
            .replace("VEVO", "", ignoreCase = true)
            .replace("Official", "", ignoreCase = true)
            .substringBefore(",")
            .substringBefore("&")
            .trim()

        // 2. Jika judul berbentuk "Artis - Judul Lagu (Official Video)", ambil bagian judulnya saja
        var cleanTitle = rawTitle
        if (cleanTitle.contains(" - ") && cleanArtist.isNotEmpty() &&
            cleanTitle.substringBefore(" - ").contains(cleanArtist, ignoreCase = true)
        ) {
            cleanTitle = cleanTitle.substringAfter(" - ")
        }

        // Hapus kurung seperti (Official Video), [Lyrics], (Audio), dll.
        cleanTitle = cleanTitle
            .replace(Regex("""\([^)]*\)"""), "")
            .replace(Regex("""\[[^\]]*]"""), "")
            .substringBefore(" ft.")
            .substringBefore(" feat.")
            .trim()

        // 3. Coba pencarian eksak dulu (/api/get)
        val exactResponse = runCatching {
            lrcApi.getLyrics(cleanTitle, cleanArtist)
        }.getOrNull()

        if (exactResponse != null) {
            val parsed = extractLines(exactResponse.syncedLyrics, exactResponse.plainLyrics)
            if (parsed.isNotEmpty()) return parsed
        }

        // 4. Fallback: Jika eksak gagal (sering terjadi pada judul YouTube), gunakan pencarian bebas (/api/search)
        return try {
            val searchQuery = "$cleanTitle $cleanArtist".trim()
            val candidates = lrcApi.searchLyrics(searchQuery)

            // Prioritaskan hasil yang punya syncedLyrics (lirik berjalan)
            val bestMatch = candidates.firstOrNull { !it.syncedLyrics.isNullOrBlank() }
                ?: candidates.firstOrNull { !it.plainLyrics.isNullOrBlank() }

            extractLines(bestMatch?.syncedLyrics, bestMatch?.plainLyrics)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun extractLines(synced: String?, plain: String?): List<LyricLine> {
        return when {
            !synced.isNullOrBlank() -> parseLrc(synced)
            !plain.isNullOrBlank() -> plain.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { LyricLine(0L, it) }
            else -> emptyList()
        }
    }

    private fun parseLrc(lrcText: String): List<LyricLine> {
        val regex = Regex("""\[(\d{2}):(\d{2})\.(\d{2,3})]\s*(.*)""")
        return lrcText.lines().mapNotNull { line ->
            val match = regex.find(line.trim()) ?: return@mapNotNull null
            val min = match.groupValues[1].toLongOrNull() ?: 0L
            val sec = match.groupValues[2].toLongOrNull() ?: 0L
            val fractionStr = match.groupValues[3]
            val ms = if (fractionStr.length == 2) {
                (fractionStr.toLongOrNull() ?: 0L) * 10L
            } else {
                fractionStr.toLongOrNull() ?: 0L
            }
            val text = match.groupValues[4].trim()
            if (text.isEmpty()) null else LyricLine((min * 60_000L) + (sec * 1_000L) + ms, text)
        }
    }
}