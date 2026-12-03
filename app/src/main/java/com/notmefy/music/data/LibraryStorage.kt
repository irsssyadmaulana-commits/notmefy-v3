package com.notmefy.music.data

import android.content.Context
import com.notmefy.music.model.Track
import org.json.JSONArray
import org.json.JSONObject

class LibraryStorage(context: Context) {
    private val prefs = context.getSharedPreferences("notmefy_library_v2", Context.MODE_PRIVATE)

    fun getLikedTracks(): List<Track> {
        val raw = prefs.getString("liked_tracks_json", "[]") ?: "[]"
        return parseTrackList(raw)
    }

    fun saveLikedTracks(tracks: List<Track>) {
        prefs.edit().putString("liked_tracks_json", serializeTrackList(tracks)).apply()
    }

    fun getRecentTracks(): List<Track> {
        val raw = prefs.getString("recent_tracks_json", "[]") ?: "[]"
        return parseTrackList(raw)
    }

    fun addRecentTrack(track: Track) {
        val current = getRecentTracks().toMutableList()
        current.removeAll { it.id == track.id }
        current.add(0, track)
        prefs.edit().putString("recent_tracks_json", serializeTrackList(current.take(25))).apply()
    }

    private fun serializeTrackList(tracks: List<Track>): String {
        val arr = JSONArray()
        for (t in tracks) {
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("artist", t.artist)
                put("album", t.album)
                put("durationText", t.durationText)
                put("thumbnailUrl", t.thumbnailUrl)
                put("shelf", t.shelf)
            })
        }
        return arr.toString()
    }

    private fun parseTrackList(raw: String): List<Track> {
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<Track>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                if (id.isNotBlank()) {
                    list.add(
                        Track(
                            id = id,
                            title = obj.optString("title", "Unknown Track"),
                            artist = obj.optString("artist", "Notmefy Artist"),
                            album = obj.optString("album", "Notmefy Mix"),
                            durationText = obj.optString("durationText", "3:30"),
                            thumbnailUrl = obj.optString(
                                "thumbnailUrl",
                                "https://i.ytimg.com/vi/$id/hqdefault.jpg"
                            ),
                            shelf = obj.optString("shelf", "Library")
                        )
                    )
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }
}
