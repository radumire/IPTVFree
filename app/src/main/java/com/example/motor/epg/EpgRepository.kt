package com.example.motor.epg

import android.app.Application
import android.util.Log
import com.example.motor.config.JsonUtils
import com.example.motor.config.Playlist
import com.example.motor.config.StalkerDevice
import com.example.motor.db.IptvItem
import com.example.motor.parser.BaseEngine
import com.example.motor.parser.RobustDns
import com.example.motor.parser.StalkerParser
import com.example.motor.parser.XtreamParser
import com.example.motor.repository.PortalSessionRepository
import com.example.motor.source.IptvSourceType
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.buffer
import okio.sink
import okio.source
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.io.PushbackInputStream
import java.net.URLEncoder
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

class EpgRepository private constructor(
    private val application: Application,
    private val sessionRepo: PortalSessionRepository
) {
    companion object {
        private const val TAG = "EpgRepository"
        private const val CACHE_TTL_MS = 2 * 60 * 60 * 1000L // 2 hours

        @Volatile
        private var INSTANCE: EpgRepository? = null

        fun getInstance(
            application: Application,
            sessionRepo: PortalSessionRepository
        ): EpgRepository {
            val current = INSTANCE
            if (current != null && current.application === application && current.sessionRepo === sessionRepo) {
                return current
            }
            return synchronized(this) {
                val existing = INSTANCE
                if (existing != null && existing.application === application && existing.sessionRepo === sessionRepo) {
                    existing
                } else {
                    EpgRepository(application, sessionRepo).also { INSTANCE = it }
                }
            }
        }
    }

    private val memoryCache = ConcurrentHashMap<String, EpgIndex>()

    private val epgClient: OkHttpClient by lazy {
        val trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        })
        val sslContext = SSLContext.getInstance("SSL").apply {
            init(null, trustAllCerts, java.security.SecureRandom())
        }
        OkHttpClient.Builder()
            .dns(RobustDns)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
            .hostnameVerifier { _, _ -> true }
            .followRedirects(true)
            .followSslRedirects(true)
            .cookieJar(CookieJar.NO_COOKIES)
            .build()
    }

    private fun cacheKey(playlistId: Long, dayKey: String): String = "${playlistId}_$dayKey"

    private fun cacheFile(playlistId: Long, dayKey: String): File =
        File(application.cacheDir, "epg_${playlistId}_${dayKey}.json")

    private fun cleanExpiredCaches(activeDayKey: String) {
        try {
            application.cacheDir.listFiles { _, name ->
                name.startsWith("epg_") && name.endsWith(".json") && !name.contains("_$activeDayKey.json")
            }?.forEach { it.delete() }
        } catch (_: Exception) {}
    }

    private fun loadDiskCache(playlistId: Long, dayKey: String): EpgIndex? {
        val file = cacheFile(playlistId, dayKey)
        if (!file.exists() || file.length() == 0L) return null
        return try {
            file.source().buffer().use { source ->
                val adapter = JsonUtils.moshi.adapter(EpgIndex::class.java)
                val cached = adapter.fromJson(source)
                if (cached != null &&
                    cached.dayKey == dayKey &&
                    !cached.isEmpty() &&
                    (System.currentTimeMillis() - cached.fetchedAtMillis) < CACHE_TTL_MS
                ) {
                    cached
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error reading EPG cache: ${e.message}")
            null
        }
    }

    private fun saveDiskCache(playlistId: Long, index: EpgIndex) {
        if (index.isEmpty()) return
        try {
            cleanExpiredCaches(index.dayKey)
            cacheFile(playlistId, index.dayKey).sink().buffer().use { sink ->
                val adapter = JsonUtils.moshi.adapter(EpgIndex::class.java)
                adapter.toJson(sink, index)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error writing EPG cache: ${e.message}")
        }
    }

    suspend fun loadTodayEpg(
        playlist: Playlist,
        visibleChannels: List<IptvItem> = emptyList(),
        forceRefresh: Boolean = false
    ): EpgIndex = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val dayKey = EpgParserUtils.dayKey(now)
        val memKey = cacheKey(playlist.id, dayKey)

        if (!forceRefresh) {
            memoryCache[memKey]?.let { cached ->
                if (!cached.isEmpty() && (now - cached.fetchedAtMillis) < CACHE_TTL_MS) {
                    return@withContext cached
                }
            }
            loadDiskCache(playlist.id, dayKey)?.let { diskCached ->
                memoryCache[memKey] = diskCached
                return@withContext diskCached
            }
        }

        val (startOfDay, endOfDay) = EpgParserUtils.dayBoundsMillis(now)

        val parsed: ParsedXmltvData = when (IptvSourceType.fromPlaylist(playlist)) {
            IptvSourceType.STALKER -> loadStalkerTodayEpg(playlist, startOfDay, endOfDay)
            IptvSourceType.XTREAM -> loadXtreamTodayEpg(playlist, visibleChannels, startOfDay, endOfDay)
            IptvSourceType.M3U -> loadM3uTodayEpg(playlist, visibleChannels, startOfDay, endOfDay)
            IptvSourceType.UNKNOWN -> ParsedXmltvData(emptyMap(), emptyMap())
        }

        val index = EpgParserUtils.buildEpgIndex(
            dayKey = dayKey,
            programsByChannelId = parsed.programsByChannelId,
            channelDisplayNames = parsed.channelDisplayNames,
            fetchedAtMillis = System.currentTimeMillis()
        )
        if (!index.isEmpty()) {
            memoryCache[memKey] = index
            saveDiskCache(playlist.id, index)
        }
        index
    }

    private suspend fun loadStalkerTodayEpg(
        playlist: Playlist,
        startOfDay: Long,
        endOfDay: Long
    ): ParsedXmltvData {
        val plIdStr = playlist.id.toString()
        var session = sessionRepo.getStalkerSession(plIdStr)
        if (session == null || (session["token"] as? String).isNullOrEmpty()) {
            try {
                sessionRepo.reconnectActivePlaylistSilently()
                session = sessionRepo.getStalkerSession(plIdStr)
            } catch (e: Exception) {
                Log.w(TAG, "Silent reconnect for Stalker EPG failed: ${e.message}")
            }
        }
        val device = if (playlist.stalkerDeviceJson.isNotBlank()) {
            JsonUtils.stalkerDeviceFromJson(playlist.stalkerDeviceJson)
        } else {
            (session?.get("device") as? StalkerDevice) ?: StalkerDevice()
        }
        return try {
            StalkerParser.fetchStalkerTodayEpg(
                host = playlist.host,
                mac = playlist.mac,
                device = device,
                startOfDayMillis = startOfDay,
                endOfDayMillis = endOfDay,
                existingSession = session,
                playlistId = playlist.id
            )
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.w(TAG, "Stalker EPG fetch failed: ${e.message}")
            ParsedXmltvData(emptyMap(), emptyMap())
        }
    }

    private suspend fun resolveXtreamCreds(playlist: Playlist): Triple<String, String, Pair<String, String>>? {
        var host = playlist.host.trim()
        var port = playlist.port.trim()
        var user = playlist.user.trim()
        var pass = playlist.pass.trim()

        if (host.isEmpty() || user.isEmpty() || pass.isEmpty()) {
            val rawInput = playlist.url.ifEmpty { playlist.host }
            if (rawInput.isNotBlank()) {
                val creds = XtreamParser.parseXtreamCredentialsDirect(rawInput)
                    ?: XtreamParser.resolveXtreamCredentials(rawInput)
                if (creds != null) {
                    host = creds.host
                    port = creds.port
                    user = creds.user
                    pass = creds.pass
                }
            }
        }
        if (host.isEmpty() || user.isEmpty() || pass.isEmpty()) return null
        return Triple(host, port, Pair(user, pass))
    }

    private suspend fun loadXtreamTodayEpg(
        playlist: Playlist,
        visibleChannels: List<IptvItem>,
        startOfDay: Long,
        endOfDay: Long
    ): ParsedXmltvData {
        val creds = resolveXtreamCreds(playlist) ?: return ParsedXmltvData(emptyMap(), emptyMap())
        val (host, port, userPass) = creds
        val (user, pass) = userPass
        val base = XtreamParser.xtreamBaseUrl(host, port)
        if (base.isEmpty()) return ParsedXmltvData(emptyMap(), emptyMap())

        val encUser = URLEncoder.encode(user, "UTF-8").replace("+", "%20")
        val encPass = URLEncoder.encode(pass, "UTF-8").replace("+", "%20")
        val xmltvUrl = "$base/xmltv.php?username=$encUser&password=$encPass"

        val xmltvParsed = fetchAndParseXmltv(xmltvUrl, startOfDay, endOfDay)
        if (xmltvParsed.programsByChannelId.isNotEmpty()) {
            return xmltvParsed
        }

        // Fallback to Xtream short EPG per visible channel when xmltv.php is blocked/empty
        return fetchXtreamShortEpgFallback(base, encUser, encPass, visibleChannels, startOfDay, endOfDay)
    }

    private suspend fun loadM3uTodayEpg(
        playlist: Playlist,
        visibleChannels: List<IptvItem>,
        startOfDay: Long,
        endOfDay: Long
    ): ParsedXmltvData {
        // 1. Try Xtream xmltv.php if this M3U wraps Xtream credentials
        val xtreamResult = loadXtreamTodayEpg(playlist, visibleChannels, startOfDay, endOfDay)
        if (xtreamResult.programsByChannelId.isNotEmpty()) {
            return xtreamResult
        }

        // 2. Inspect #EXTM3U header for url-tvg / x-tvg-url
        val m3uUrl = playlist.url.ifEmpty { playlist.host }.trim()
        if (!m3uUrl.startsWith("http://", ignoreCase = true) &&
            !m3uUrl.startsWith("https://", ignoreCase = true)
        ) {
            return ParsedXmltvData(emptyMap(), emptyMap())
        }

        val headerSnippet = fetchHeaderSnippet(m3uUrl)
        val epgUrls = EpgParserUtils.extractM3uTvgUrls(headerSnippet)
        if (epgUrls.isEmpty()) {
            return ParsedXmltvData(emptyMap(), emptyMap())
        }

        val combinedPrograms = LinkedHashMap<String, MutableList<EpgProgram>>()
        val combinedDisplayNames = LinkedHashMap<String, MutableList<String>>()
        for (url in epgUrls.take(3)) {
            val part = fetchAndParseXmltv(url, startOfDay, endOfDay)
            for ((k, list) in part.programsByChannelId) {
                combinedPrograms.getOrPut(k) { ArrayList() }.addAll(list)
            }
            for ((k, names) in part.channelDisplayNames) {
                combinedDisplayNames.getOrPut(k) { ArrayList() }.addAll(names)
            }
        }
        return ParsedXmltvData(combinedPrograms, combinedDisplayNames)
    }

    private fun fetchHeaderSnippet(url: String): String {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "IPTVSmartersPro/3.1.5 (Linux; Android 11)")
                .build()
            epgClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return ""
                val reader = resp.body?.charStream()?.buffered() ?: return ""
                val sb = StringBuilder()
                repeat(10) {
                    val line = reader.readLine() ?: return@repeat
                    sb.appendLine(line)
                    if (line.startsWith("#EXTINF", ignoreCase = true)) {
                        return@use sb.toString()
                    }
                }
                sb.toString()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error inspecting M3U header for url-tvg: ${e.message}")
            ""
        }
    }

    private fun fetchAndParseXmltv(
        url: String,
        startOfDay: Long,
        endOfDay: Long
    ): ParsedXmltvData {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "IPTVSmartersPro/3.1.5 (Linux; Android 11)")
                .header("Accept", "application/xml, text/xml, application/gzip, */*")
                .build()

            epgClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "XMLTV HTTP ${resp.code} from $url")
                    return ParsedXmltvData(emptyMap(), emptyMap())
                }
                val body = resp.body ?: return ParsedXmltvData(emptyMap(), emptyMap())
                val rawStream = BufferedInputStream(body.byteStream(), 32 * 1024)
                val xmlStream = unwrapGzipIfNeeded(rawStream, url)
                xmlStream.use { stream ->
                    EpgParserUtils.parseXmltvStream(stream, startOfDay, endOfDay)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching XMLTV from $url: ${e.message}")
            ParsedXmltvData(emptyMap(), emptyMap())
        }
    }

    private fun unwrapGzipIfNeeded(rawStream: InputStream, url: String): InputStream {
        val pb = PushbackInputStream(rawStream, 2)
        val header = ByteArray(2)
        val read = pb.read(header)
        if (read > 0) {
            pb.unread(header, 0, read)
        }
        val isGzipMagic = read == 2 && (header[0].toInt() and 0xFF) == 0x1F && (header[1].toInt() and 0xFF) == 0x8B
        return if (isGzipMagic || url.substringBefore("?").endsWith(".gz", ignoreCase = true)) {
            GZIPInputStream(pb)
        } else {
            pb
        }
    }

    private suspend fun fetchXtreamShortEpgFallback(
        base: String,
        encUser: String,
        encPass: String,
        channels: List<IptvItem>,
        startOfDay: Long,
        endOfDay: Long
    ): ParsedXmltvData = coroutineScope {
        val candidates = channels
            .mapNotNull { ch ->
                val sid = EpgParserUtils.extractStreamIdFromChannel(ch) ?: return@mapNotNull null
                ch to sid
            }
            .distinctBy { it.second }
            .take(36)

        if (candidates.isEmpty()) return@coroutineScope ParsedXmltvData(emptyMap(), emptyMap())

        val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        val adapter = JsonUtils.moshi.adapter<Map<String, Any?>>(mapType)
        val semaphore = Semaphore(5)

        val results = candidates.map { (ch, streamId) ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    try {
                        val apiUrl = "$base/player_api.php?username=$encUser&password=$encPass&action=get_short_epg&stream_id=$streamId&limit=10"
                        val body = BaseEngine.executeGetRequest(apiUrl, timeoutSeconds = 12)
                        val parsed = adapter.fromJson(body) ?: return@withPermit null
                        val listings = parsed["epg_listings"] as? List<*> ?: return@withPermit null
                        val canonicalKey = ch.tvgId?.takeIf { it.isNotBlank() } ?: streamId
                        val programs = ArrayList<EpgProgram>()
                        for (entry in listings) {
                            val m = entry as? Map<*, *> ?: continue
                            val rawTitle = m["title"]?.toString() ?: continue
                            val title = EpgParserUtils.decodeBase64IfNeeded(rawTitle)
                            if (title.isBlank()) continue
                            val startMs = EpgParserUtils.parseTimestamp(m["start_timestamp"]?.toString())
                                ?: EpgParserUtils.parseTimestamp(m["start"]?.toString())
                                ?: continue
                            val stopMs = EpgParserUtils.parseTimestamp(m["stop_timestamp"]?.toString())
                                ?: EpgParserUtils.parseTimestamp(m["end"]?.toString())
                                ?: (startMs + 30 * 60 * 1000L)
                            if (stopMs <= startOfDay || startMs >= endOfDay) continue
                            val desc = EpgParserUtils.decodeBase64IfNeeded(m["description"]?.toString())
                            programs.add(
                                EpgProgram(
                                    channelId = canonicalKey,
                                    title = title,
                                    description = desc,
                                    startMillis = startMs,
                                    endMillis = stopMs
                                )
                            )
                        }
                        if (programs.isEmpty()) null else Triple(canonicalKey, ch.name, programs)
                    } catch (_: Exception) {
                        null
                    }
                }
            }
        }.awaitAll().filterNotNull()

        val programsByChannel = LinkedHashMap<String, MutableList<EpgProgram>>()
        val displayNames = LinkedHashMap<String, MutableList<String>>()
        for ((key, chName, progs) in results) {
            programsByChannel.getOrPut(key) { ArrayList() }.addAll(progs)
            displayNames.getOrPut(key) { ArrayList() }.add(chName)
        }
        ParsedXmltvData(programsByChannel, displayNames)
    }
}
