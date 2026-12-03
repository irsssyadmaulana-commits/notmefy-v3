package com.notmefy.music.data

import com.notmefy.music.model.AudioStreamCandidate
import com.notmefy.music.model.MusicShelf
import com.notmefy.music.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class MusicCatalogService {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(16, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val webUserAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private val iosUserAgent =
        "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1 like Mac OS X)"

    private val androidVrUserAgent =
        "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; Quest 3 Build/SQ3A.220605.009.A1) gzip"

    private val androidMusicUserAgent =
        "com.google.android.apps.youtube.music/7.16.53 (Linux; U; Android 14; en_US) gzip"

    private val invidiousMirrors = listOf(
        "https://inv.nadeko.net",
        "https://invidious.nerdvpn.de",
        "https://iv.datura.network",
        "https://invidious.jing.rocks"
    )

    private val pipedMirrors = listOf(
        "https://pipedapi.kavin.rocks",
        "https://pipedapi.adminforge.de",
        "https://api.piped.private.coffee"
    )

    @Volatile
    private var cachedVisitorData: String = ""

    private fun ensureVisitorData(): String {
        if (cachedVisitorData.isNotBlank()) return cachedVisitorData
        try {
            val req = Request.Builder()
                .url("https://music.youtube.com/")
                .header("User-Agent", webUserAgent)
                .header("Accept-Language", "en-US,en;q=0.9,id;q=0.8")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val html = resp.body?.string().orEmpty()
                val regex = Regex("\"VISITOR_DATA\":\"([^\"]+)\"")
                val match = regex.find(html)?.groupValues?.getOrNull(1).orEmpty()
                if (match.isNotBlank()) {
                    cachedVisitorData = match
                }
            }
        } catch (_: Exception) {
        }
        return cachedVisitorData
    }

    suspend fun fetchAutoHomeAndCharts(): List<MusicShelf> = withContext(Dispatchers.IO) {
        ensureVisitorData()
        val shelves = mutableListOf<MusicShelf>()

        val homeTracks = browseTracks("FEmusic_home", "Quick Picks")
        if (homeTracks.isNotEmpty()) {
            shelves.add(
                MusicShelf(
                    title = "Quick Picks",
                    subtitle = "Auto-curated picks updated live",
                    tracks = homeTracks.take(18)
                )
            )
        }

        val chartTracks = browseTracks("FEmusic_charts", "Top Charts")
        if (chartTracks.isNotEmpty()) {
            shelves.add(
                MusicShelf(
                    title = "Top Charts",
                    subtitle = "Most streamed tracks right now",
                    tracks = chartTracks.take(18)
                )
            )
        }

        val newReleaseTracks = browseTracks("FEmusic_new_releases", "New Releases")
        if (newReleaseTracks.isNotEmpty()) {
            shelves.add(
                MusicShelf(
                    title = "New Releases",
                    subtitle = "Fresh drops added automatically",
                    tracks = newReleaseTracks.take(16)
                )
            )
        }

        if (shelves.isEmpty()) {
            val trending = fetchPipedTrending()
            if (trending.isNotEmpty()) {
                shelves.add(
                    MusicShelf(
                        title = "Trending Radar",
                        subtitle = "Live global & local hits",
                        tracks = trending
                    )
                )
            }
        }

        shelves
    }

    suspend fun searchSongs(query: String): List<Track> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        ensureVisitorData()

        try {
            val bodyJson = buildWebRemixContext().apply {
                put("query", query)
                put("params", "EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D")
            }
            val raw = postInnerTube("search", bodyJson)
            if (raw != null) {
                val parsed = mutableListOf<Track>()
                extractTracksRecursive(JSONObject(raw), "Search", parsed)
                val distinct = parsed.distinctBy { it.id }
                if (distinct.isNotEmpty()) return@withContext distinct
            }
        } catch (_: Exception) {
        }

        for (mirror in pipedMirrors) {
            try {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val req = Request.Builder()
                    .url("$mirror/search?q=$encoded&filter=music_songs")
                    .header("User-Agent", webUserAgent)
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val json = JSONObject(resp.body?.string().orEmpty())
                        val items = json.optJSONArray("items") ?: JSONArray()
                        val results = mutableListOf<Track>()
                        for (i in 0 until items.length()) {
                            val item = items.optJSONObject(i) ?: continue
                            val trackId = item.optString("url").substringAfter("v=", "").take(11)
                            if (trackId.length == 11) {
                                results.add(
                                    Track(
                                        id = trackId,
                                        title = item.optString("title", "Unknown Track"),
                                        artist = item.optString("uploaderName", "Notmefy Artist"),
                                        durationText = formatDuration(item.optLong("duration", 210)),
                                        thumbnailUrl = item.optString(
                                            "thumbnail",
                                            "https://i.ytimg.com/vi/$trackId/hqdefault.jpg"
                                        ),
                                        shelf = "Search"
                                    )
                                )
                            }
                        }
                        if (results.isNotEmpty()) return@withContext results
                    }
                }
            } catch (_: Exception) {
            }
        }

        emptyList()
    }

    suspend fun fetchUpNextRadio(trackId: String): List<Track> = withContext(Dispatchers.IO) {
        try {
            val bodyJson = buildWebRemixContext().apply {
                put("videoId", trackId)
                put("playlistId", "RDAMVM$trackId")
                put("isAudioOnly", true)
            }
            val raw = postInnerTube("next", bodyJson) ?: return@withContext emptyList()
            val list = mutableListOf<Track>()
            extractTracksRecursive(JSONObject(raw), "Auto Radio", list)
            return@withContext list.filter { it.id != trackId }.distinctBy { it.id }.take(15)
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Resolves an ordered list of playable audio stream candidates (M4A/AAC/Opus)
     * across IOS, ANDROID_VR, ANDROID_MUSIC, Piped, and Invidious local proxy.
     * ExoPlayer automatically cascades through them if any single URL fails!
     */
    suspend fun resolveStreamCandidates(trackId: String): List<AudioStreamCandidate> =
        withContext(Dispatchers.IO) {
            ensureVisitorData()
            val candidates = mutableListOf<AudioStreamCandidate>()

            // Candidate 1: InnerTube IOS Client (Direct unencrypted M4A / HLS audio, no poToken block)
            fetchInnerTubePlayerStream(
                trackId = trackId,
                clientName = "IOS",
                clientVersion = "19.45.4",
                clientIdHeader = "5",
                userAgent = iosUserAgent,
                deviceMake = "Apple",
                deviceModel = "iPhone16,2",
                osName = "iPhone",
                osVersion = "18.1.0.22B83",
                label = "HD AAC (Direct)"
            )?.let { candidates.add(it) }

            // Candidate 2: InnerTube ANDROID_VR Client (Direct unencrypted adaptive audio)
            fetchInnerTubePlayerStream(
                trackId = trackId,
                clientName = "ANDROID_VR",
                clientVersion = "1.60.19",
                clientIdHeader = "28",
                userAgent = androidVrUserAgent,
                deviceMake = "Oculus",
                deviceModel = "Quest 3",
                osName = "Android",
                osVersion = "12L",
                label = "Studio Audio (VR)"
            )?.let { candidates.add(it) }

            // Candidate 3: InnerTube ANDROID_MUSIC Client
            fetchInnerTubePlayerStream(
                trackId = trackId,
                clientName = "ANDROID_MUSIC",
                clientVersion = "7.16.53",
                clientIdHeader = "21",
                userAgent = androidMusicUserAgent,
                deviceMake = "Google",
                deviceModel = "Pixel 8",
                osName = "Android",
                osVersion = "14",
                label = "Hi-Fi Stream"
            )?.let { candidates.add(it) }

            // Candidate 4: Piped Audio Stream Mirrors
            for (mirror in pipedMirrors.take(2)) {
                try {
                    val req = Request.Builder()
                        .url("$mirror/streams/$trackId")
                        .header("User-Agent", webUserAgent)
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val json = JSONObject(resp.body?.string().orEmpty())
                            val audioStreams = json.optJSONArray("audioStreams") ?: JSONArray()
                            var bestUrl: String? = null
                            var bestBitrate = 0
                            for (i in 0 until audioStreams.length()) {
                                val s = audioStreams.optJSONObject(i) ?: continue
                                val url = s.optString("url")
                                val mime = s.optString("mimeType")
                                val bitrate = s.optInt("bitrate", 0)
                                // Prefer mp4/m4a for universal Android MediaCodec support
                                val score = if (mime.contains("mp4")) bitrate + 50000 else bitrate
                                if (url.isNotBlank() && score > bestBitrate) {
                                    bestBitrate = score
                                    bestUrl = url
                                }
                            }
                            if (!bestUrl.isNullOrBlank()) {
                                candidates.add(
                                    AudioStreamCandidate(
                                        url = bestUrl,
                                        userAgent = webUserAgent,
                                        bitrateKbps = (bestBitrate / 1000).coerceAtLeast(128),
                                        sourceLabel = "Cloud Relay"
                                    )
                                )
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }

            // Candidate 5 & 6: Guaranteed Invidious Local Proxy M4A (itag=140)
            // Even if ISP/IP blocks direct GoogleVideo, Invidious proxies the M4A stream directly!
            for (mirror in invidiousMirrors.take(2)) {
                candidates.add(
                    AudioStreamCandidate(
                        url = "$mirror/latest_version?id=$trackId&itag=140&local=true",
                        userAgent = webUserAgent,
                        bitrateKbps = 128,
                        sourceLabel = "Notmefy Relay"
                    )
                )
            }

            candidates.distinctBy { it.url }
        }

    private fun fetchInnerTubePlayerStream(
        trackId: String,
        clientName: String,
        clientVersion: String,
        clientIdHeader: String,
        userAgent: String,
        deviceMake: String,
        deviceModel: String,
        osName: String,
        osVersion: String,
        label: String
    ): AudioStreamCandidate? {
        return try {
            val clientObj = JSONObject().apply {
                put("clientName", clientName)
                put("clientVersion", clientVersion)
                put("deviceMake", deviceMake)
                put("deviceModel", deviceModel)
                put("osName", osName)
                put("osVersion", osVersion)
                put("hl", "en")
                put("gl", "ID")
                if (cachedVisitorData.isNotBlank()) {
                    put("visitorData", cachedVisitorData)
                }
            }

            val payload = JSONObject().apply {
                put("videoId", trackId)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
                put("context", JSONObject().apply {
                    put("client", clientObj)
                })
            }

            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .header("User-Agent", userAgent)
                .header("X-YouTube-Client-Name", clientIdHeader)
                .header("X-YouTube-Client-Version", clientVersion)
                .apply {
                    if (cachedVisitorData.isNotBlank()) {
                        header("X-Goog-Visitor-Id", cachedVisitorData)
                    }
                }
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val root = JSONObject(resp.body?.string().orEmpty())
                val streamingData = root.optJSONObject("streamingData") ?: return null

                // 1. Prefer adaptive audio/mp4 (AAC M4A) with direct URL
                val adaptive = streamingData.optJSONArray("adaptiveFormats") ?: JSONArray()
                var bestAudioUrl: String? = null
                var bestScore = 0
                var bestBitrate = 128

                for (i in 0 until adaptive.length()) {
                    val fmt = adaptive.optJSONObject(i) ?: continue
                    val mime = fmt.optString("mimeType")
                    val url = fmt.optString("url")
                    if (mime.startsWith("audio/") && url.isNotBlank()) {
                        val bitrate = fmt.optInt("bitrate", 0)
                        // Boost audio/mp4 (AAC) because Android MediaCodec decodes it natively without fail
                        val score = if (mime.contains("mp4")) bitrate + 100_000 else bitrate
                        if (score > bestScore) {
                            bestScore = score
                            bestAudioUrl = url
                            bestBitrate = (bitrate / 1000).coerceAtLeast(128)
                        }
                    }
                }

                if (!bestAudioUrl.isNullOrBlank()) {
                    return AudioStreamCandidate(
                        url = bestAudioUrl,
                        userAgent = userAgent,
                        bitrateKbps = bestBitrate,
                        sourceLabel = label
                    )
                }

                // 2. Fallback to muxed formats (itag 18 mp4) if adaptive had only ciphered URLs
                val formats = streamingData.optJSONArray("formats") ?: JSONArray()
                for (i in 0 until formats.length()) {
                    val fmt = formats.optJSONObject(i) ?: continue
                    val url = fmt.optString("url")
                    if (url.isNotBlank()) {
                        return AudioStreamCandidate(
                            url = url,
                            userAgent = userAgent,
                            bitrateKbps = 128,
                            sourceLabel = label
                        )
                    }
                }

                // 3. Fallback to HLS manifest URL (iOS client provides this reliably)
                val hlsUrl = streamingData.optString("hlsManifestUrl")
                if (hlsUrl.isNotBlank()) {
                    return AudioStreamCandidate(
                        url = hlsUrl,
                        userAgent = userAgent,
                        bitrateKbps = 160,
                        sourceLabel = label
                    )
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun browseTracks(browseId: String, shelfName: String): List<Track> {
        return try {
            val payload = buildWebRemixContext().apply {
                put("browseId", browseId)
            }
            val raw = postInnerTube("browse", payload) ?: return emptyList()
            val results = mutableListOf<Track>()
            extractTracksRecursive(JSONObject(raw), shelfName, results)
            results.distinctBy { it.id }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun fetchPipedTrending(): List<Track> {
        for (mirror in pipedMirrors) {
            try {
                val req = Request.Builder()
                    .url("$mirror/trending?region=ID")
                    .header("User-Agent", webUserAgent)
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val arr = JSONArray(resp.body?.string().orEmpty())
                        val list = mutableListOf<Track>()
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            val trackId = item.optString("url").substringAfter("v=", "").take(11)
                            if (trackId.length == 11) {
                                list.add(
                                    Track(
                                        id = trackId,
                                        title = item.optString("title", "Trending Track"),
                                        artist = item.optString("uploaderName", "Notmefy Artist"),
                                        durationText = formatDuration(item.optLong("duration", 200)),
                                        thumbnailUrl = item.optString(
                                            "thumbnail",
                                            "https://i.ytimg.com/vi/$trackId/hqdefault.jpg"
                                        ),
                                        shelf = "Trending"
                                    )
                                )
                            }
                        }
                        if (list.isNotEmpty()) return list.take(20)
                    }
                }
            } catch (_: Exception) {
            }
        }
        return emptyList()
    }

    private fun buildWebRemixContext(): JSONObject {
        return JSONObject().apply {
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "WEB_REMIX")
                    put("clientVersion", "1.20241127.01.00")
                    put("hl", "en")
                    put("gl", "ID")
                    if (cachedVisitorData.isNotBlank()) {
                        put("visitorData", cachedVisitorData)
                    }
                })
            })
        }
    }

    private fun postInnerTube(endpoint: String, payload: JSONObject): String? {
        val reqBuilder = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/$endpoint?prettyPrint=false")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("User-Agent", webUserAgent)
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .header("X-YouTube-Client-Name", "67")
            .header("X-YouTube-Client-Version", "1.20241127.01.00")

        if (cachedVisitorData.isNotBlank()) {
            reqBuilder.header("X-Goog-Visitor-Id", cachedVisitorData)
        }

        httpClient.newCall(reqBuilder.build()).execute().use { resp ->
            return if (resp.isSuccessful) resp.body?.string() else null
        }
    }

    private fun extractTracksRecursive(node: Any?, shelf: String, out: MutableList<Track>) {
        when (node) {
            is JSONObject -> {
                if (node.has("musicResponsiveListItemRenderer")) {
                    parseResponsiveItem(node.getJSONObject("musicResponsiveListItemRenderer"), shelf)?.let {
                        out.add(it)
                    }
                }
                if (node.has("musicTwoRowItemRenderer")) {
                    parseTwoRowItem(node.getJSONObject("musicTwoRowItemRenderer"), shelf)?.let {
                        out.add(it)
                    }
                }
                if (node.has("playlistPanelVideoRenderer")) {
                    parsePlaylistPanelItem(node.getJSONObject("playlistPanelVideoRenderer"), shelf)?.let {
                        out.add(it)
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    extractTracksRecursive(node.opt(key), shelf, out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    extractTracksRecursive(node.opt(i), shelf, out)
                }
            }
        }
    }

    private fun parseResponsiveItem(obj: JSONObject, shelf: String): Track? {
        val trackId = obj.optJSONObject("playlistItemData")?.optString("videoId")
            ?.takeIf { it.length == 11 }
            ?: obj.optJSONObject("overlay")
                ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                ?.optJSONObject("content")
                ?.optJSONObject("musicPlayButtonRenderer")
                ?.optJSONObject("playNavigationEndpoint")
                ?.optJSONObject("watchEndpoint")
                ?.optString("videoId")
                ?.takeIf { it.length == 11 }
            ?: return null

        val flexColumns = obj.optJSONArray("flexColumns") ?: return null
        val title = extractRunsText(
            flexColumns.optJSONObject(0)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
        ).ifBlank { return null }

        val subtitle = extractRunsText(
            flexColumns.optJSONObject(1)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
        )
        val parts = subtitle.split("•").map { it.trim() }.filter { it.isNotBlank() }
        val artist = parts.firstOrNull { !it.equals("Song", true) && !it.equals("Video", true) }
            ?: "Notmefy Artist"
        val duration = parts.lastOrNull { it.contains(":") } ?: "3:30"

        val thumb = extractBestThumbnail(obj.optJSONObject("thumbnail"))
            ?: "https://i.ytimg.com/vi/$trackId/hqdefault.jpg"

        return Track(
            id = trackId,
            title = title,
            artist = artist,
            durationText = duration,
            thumbnailUrl = thumb,
            shelf = shelf
        )
    }

    private fun parseTwoRowItem(obj: JSONObject, shelf: String): Track? {
        val trackId = obj.optJSONObject("navigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId")
            ?.takeIf { it.length == 11 }
            ?: return null

        val title = extractRunsText(obj.optJSONObject("title")).ifBlank { return null }
        val subtitle = extractRunsText(obj.optJSONObject("subtitle"))
        val artist = subtitle.split("•").map { it.trim() }
            .firstOrNull { it.isNotBlank() && !it.equals("Song", true) }
            ?: "Notmefy Artist"

        val thumb = extractBestThumbnail(obj.optJSONObject("thumbnailRenderer"))
            ?: "https://i.ytimg.com/vi/$trackId/hqdefault.jpg"

        return Track(
            id = trackId,
            title = title,
            artist = artist,
            thumbnailUrl = thumb,
            shelf = shelf
        )
    }

    private fun parsePlaylistPanelItem(obj: JSONObject, shelf: String): Track? {
        val trackId = obj.optString("videoId").takeIf { it.length == 11 } ?: return null
        val title = extractRunsText(obj.optJSONObject("title")).ifBlank { return null }
        val artist = extractRunsText(obj.optJSONObject("shortBylineText"))
            .split("•").firstOrNull()?.trim().orEmpty().ifBlank { "Notmefy Artist" }
        val duration = extractRunsText(obj.optJSONObject("lengthText")).ifBlank { "3:30" }
        val thumb = extractBestThumbnail(obj.optJSONObject("thumbnail"))
            ?: "https://i.ytimg.com/vi/$trackId/hqdefault.jpg"

        return Track(
            id = trackId,
            title = title,
            artist = artist,
            durationText = duration,
            thumbnailUrl = thumb,
            shelf = shelf
        )
    }

    private fun extractRunsText(textObj: JSONObject?): String {
        if (textObj == null) return ""
        if (textObj.has("simpleText")) return textObj.optString("simpleText")
        val runs = textObj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().trim()
    }

    private fun extractBestThumbnail(thumbContainer: JSONObject?): String? {
        if (thumbContainer == null) return null
        val thumbnails = thumbContainer.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
            ?: thumbContainer.optJSONArray("thumbnails")
            ?: return null
        if (thumbnails.length() == 0) return null
        val rawUrl = thumbnails.optJSONObject(thumbnails.length() - 1)?.optString("url").orEmpty()
        return rawUrl.replace(Regex("=w\\d+-h\\d+"), "=w544-h544").ifBlank { null }
    }

    private fun formatDuration(seconds: Long): String {
        if (seconds <= 0) return "3:30"
        val mins = seconds / 60
        val secs = seconds % 60
        return "%d:%02d".format(mins, secs)
    }
}
