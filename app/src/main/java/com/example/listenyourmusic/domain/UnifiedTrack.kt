package com.example.listenyourmusic.domain

enum class MusicSource(val displayName: String) {
    SPOTIFY("PLAYING FROM SPOTIFY"),
    YOUTUBE("PLAYING FROM YOUTUBE MUSIC"),
    APPLE_MUSIC("PLAYING FROM APPLE MUSIC"),
    LOCAL("PLAYING FROM LOCAL DEVICE")
}

data class UnifiedTrack(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val streamUrl: String, // URL audio hasil injeksi/ekstraksi
    val durationMs: Long = 0L,
    val source: MusicSource
)