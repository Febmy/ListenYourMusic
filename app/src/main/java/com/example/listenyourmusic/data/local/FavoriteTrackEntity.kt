package com.example.listenyourmusic.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.listenyourmusic.domain.MusicSource
import com.example.listenyourmusic.domain.UnifiedTrack

@Entity(tableName = "favorite_tracks")
data class FavoriteTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val streamUrl: String,
    val durationMs: Long,
    val sourceName: String,
    val addedAt: Long = System.currentTimeMillis()
) {
    fun toUnifiedTrack() = UnifiedTrack(
        id = id,
        title = title,
        artist = artist,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        durationMs = durationMs,
        source = runCatching { MusicSource.valueOf(sourceName) }.getOrDefault(MusicSource.SPOTIFY)
    )
}

fun UnifiedTrack.toFavoriteEntity() = FavoriteTrackEntity(
    id = id,
    title = title,
    artist = artist,
    artworkUrl = artworkUrl,
    streamUrl = streamUrl,
    durationMs = durationMs,
    sourceName = source.name
)