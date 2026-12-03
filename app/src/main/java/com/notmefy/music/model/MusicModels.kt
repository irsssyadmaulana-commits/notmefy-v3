package com.notmefy.music.model

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "Notmefy Mix",
    val durationText: String = "3:30",
    val thumbnailUrl: String = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
    val shelf: String = "For You"
)

data class MusicShelf(
    val title: String,
    val subtitle: String,
    val tracks: List<Track>
)

data class AudioStreamCandidate(
    val url: String,
    val userAgent: String,
    val bitrateKbps: Int,
    val sourceLabel: String
)

data class LyricLine(
    val timeMs: Long,
    val originalText: String,
    val translatedText: String? = null
)

data class EqualizerState(
    val enabled: Boolean = true,
    val presetName: String = "Flat",
    val bandLevelsMb: List<Short> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Short = 300
)

data class MoodTile(
    val title: String,
    val query: String,
    val startColorHex: Long,
    val endColorHex: Long
)
