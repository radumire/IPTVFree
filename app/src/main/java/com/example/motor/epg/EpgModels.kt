package com.example.motor.epg

import android.util.Base64
import com.example.motor.db.IptvItem
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class EpgProgram(
    val channelId: String,
    val title: String,
    val description: String = "",
    val startMillis: Long,
    val endMillis: Long,
    val category: String? = null
) {
    fun isLiveAt(nowMillis: Long): Boolean = nowMillis in startMillis until endMillis

    fun isUpcomingOrLiveAt(nowMillis: Long): Boolean = endMillis > nowMillis

    fun progressAt(nowMillis: Long): Float {
        val duration = endMillis - startMillis
        if (duration <= 0L) return 0f
        return ((nowMillis - startMillis).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }

    fun formattedTimeRange(timeZone: TimeZone = TimeZone.getDefault()): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
            this.timeZone = timeZone
        }
        return "${fmt.format(startMillis)} - ${fmt.format(endMillis)}"
    }
}

data class EpgIndex(
    val dayKey: String,
    val fetchedAtMillis: Long,
    val programsByChannelId: Map<String, List<EpgProgram>>,
    val aliasToChannelIds: Map<String, List<String>>
) {
    fun isEmpty(): Boolean = programsByChannelId.isEmpty()

    companion object {
        fun empty(dayKey: String = EpgParserUtils.dayKey()): EpgIndex = EpgIndex(
            dayKey = dayKey,
            fetchedAtMillis = 0L,
            programsByChannelId = emptyMap(),
            aliasToChannelIds = emptyMap()
        )
    }
}

data class ParsedXmltvData(
    val programsByChannelId: Map<String, List<EpgProgram>>,
    val channelDisplayNames: Map<String, List<String>>
)

object EpgParserUtils {

    private val countryPrefixRegex = Regex(
        """^(?:\[[^\]]{1,10}\]|\([^)]{1,10}\)|[A-Za-z]{2,4}\s*[|:\-➔>]+)\s*"""
    )
    private val qualitySuffixRegex = Regex(
        """(?i)\b(uhd|fhd|hd|sd|4k|8k|hevc|h\.?265|h\.?264|1080p|720p|50fps|60fps|vip|raw|backup|multi)\b"""
    )
    private val streamIdFromUrlRegex = Regex("""/(?:live/)?(?:[^/]+/[^/]+/)?(\d+)(?:\.[a-zA-Z0-9]+)?(?:\?.*)?$""")
    private val cmdNumberRegex = Regex("""(?:^|[/:=])(\d{2,9})(?:\.[a-zA-Z0-9]+)?$""")

    fun dayBoundsMillis(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<Long, Long> {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val end = cal.timeInMillis
        return Pair(start, end)
    }

    fun dayKey(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            this.timeZone = timeZone
        }
        return fmt.format(nowMillis)
    }

    fun formatDayHeader(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val fmt = SimpleDateFormat("EEEE d 'de' MMMM", Locale("es", "ES")).apply {
            this.timeZone = timeZone
        }
        val raw = fmt.format(nowMillis)
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("es", "ES")) else it.toString() }
    }

    fun formatTime(
        millis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
            this.timeZone = timeZone
        }
        return fmt.format(millis)
    }

    /**
     * Parses XMLTV timestamps like:
     * - "20261129213000 +0100"
     * - "20261129213000 +00:00"
     * - "20261129213000Z"
     * - "20261129213000"
     * - "2026-11-29 21:30:00"
     * - "2026-11-29T21:30:00Z" / "+01:00"
     * - Epoch seconds or millis
     */
    fun parseTimestamp(
        raw: String?,
        defaultTimeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null

        // Epoch seconds (10 digits) or millis (13 digits)
        if (trimmed.all { it.isDigit() } && (trimmed.length == 10 || trimmed.length == 13)) {
            val num = trimmed.toLongOrNull() ?: return null
            return if (trimmed.length == 10) num * 1000L else num
        }

        // Standard XMLTV compact format: YYYYMMDDHHmmss [+/-HHMM | +/-HH:MM | Z]
        val xmltvMatch = Regex(
            """^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})?\s*([Zz]|[+-]\d{2}:?\d{2})?$"""
        ).find(trimmed)
        if (xmltvMatch != null) {
            val year = xmltvMatch.groupValues[1].toInt()
            val month = xmltvMatch.groupValues[2].toInt()
            val day = xmltvMatch.groupValues[3].toInt()
            val hour = xmltvMatch.groupValues[4].toInt()
            val minute = xmltvMatch.groupValues[5].toInt()
            val second = xmltvMatch.groupValues[6].toIntOrNull() ?: 0
            val tzRaw = xmltvMatch.groupValues[7].trim()
            val tz = parseTimeZoneOffset(tzRaw, defaultTimeZone)
            val cal = Calendar.getInstance(tz, Locale.US).apply {
                isLenient = false
                clear()
                set(year, month - 1, day, hour, minute, second)
                set(Calendar.MILLISECOND, 0)
            }
            return try {
                cal.timeInMillis
            } catch (_: Exception) {
                null
            }
        }

        // ISO / SQL datetime: YYYY-MM-DD[T ]HH:mm[:ss][Z|+HH:MM]
        val isoMatch = Regex(
            """^(\d{4})-(\d{2})-(\d{2})[T\s](\d{2}):(\d{2})(?::(\d{2}))?(?:\.\d+)?\s*([Zz]|[+-]\d{2}:?\d{2})?$"""
        ).find(trimmed)
        if (isoMatch != null) {
            val year = isoMatch.groupValues[1].toInt()
            val month = isoMatch.groupValues[2].toInt()
            val day = isoMatch.groupValues[3].toInt()
            val hour = isoMatch.groupValues[4].toInt()
            val minute = isoMatch.groupValues[5].toInt()
            val second = isoMatch.groupValues[6].toIntOrNull() ?: 0
            val tzRaw = isoMatch.groupValues[7].trim()
            val tz = parseTimeZoneOffset(tzRaw, defaultTimeZone)
            val cal = Calendar.getInstance(tz, Locale.US).apply {
                isLenient = false
                clear()
                set(year, month - 1, day, hour, minute, second)
                set(Calendar.MILLISECOND, 0)
            }
            return try {
                cal.timeInMillis
            } catch (_: Exception) {
                null
            }
        }

        return null
    }

    private fun parseTimeZoneOffset(tzRaw: String, fallback: TimeZone): TimeZone {
        if (tzRaw.isEmpty()) return fallback
        if (tzRaw.equals("Z", ignoreCase = true)) return TimeZone.getTimeZone("UTC")
        val normalized = if (tzRaw.length == 5 && (tzRaw[0] == '+' || tzRaw[0] == '-')) {
            "${tzRaw.substring(0, 3)}:${tzRaw.substring(3, 5)}"
        } else {
            tzRaw
        }
        return TimeZone.getTimeZone("GMT$normalized")
    }

    fun decodeBase64IfNeeded(raw: String?): String {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return ""
        // Base64 text from Xtream short EPG has no whitespace, length multiple of 4, and valid charset
        if (s.length >= 4 && s.length % 4 == 0 && s.matches(Regex("^[A-Za-z0-9+/]+={0,2}$"))) {
            return try {
                val decodedBytes = try {
                    Base64.decode(s, Base64.DEFAULT)
                } catch (_: Throwable) {
                    java.util.Base64.getDecoder().decode(s)
                }
                val decoded = String(decodedBytes, Charsets.UTF_8)
                val hasControlChars = decoded.any { ch ->
                    ch.code < 0x20 && ch != '\n' && ch != '\r' && ch != '\t'
                }
                if (!hasControlChars && decoded.isNotBlank()) decoded.trim() else s
            } catch (_: Exception) {
                s
            }
        }
        return s
    }

    fun extractM3uTvgUrls(headerContent: String): List<String> {
        val urls = LinkedHashSet<String>()
        val firstHeaderLine = headerContent
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("#EXTM3U", ignoreCase = true) }
            ?: return emptyList()

        val attrPatterns = listOf(
            Regex("""(?:url-tvg|x-tvg-url|tvg-url)\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE),
            Regex("""(?:url-tvg|x-tvg-url|tvg-url)\s*=\s*'([^']+)'""", RegexOption.IGNORE_CASE),
            Regex("""(?:url-tvg|x-tvg-url|tvg-url)\s*=\s*([^\s"']+)""", RegexOption.IGNORE_CASE)
        )
        for (pattern in attrPatterns) {
            pattern.findAll(firstHeaderLine).forEach { match ->
                match.groupValues[1]
                    .split(",", ";")
                    .map { it.trim() }
                    .filter { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
                    .forEach { urls.add(it) }
            }
        }
        return urls.toList()
    }

    fun normalizeChannelKey(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var cleaned = raw.trim()
        // Strip leading country tags such as "ES | La 1" or "[ES] La 1"
        cleaned = cleaned.replace(countryPrefixRegex, "")
        cleaned = cleaned.replace(qualitySuffixRegex, " ")
        val decomposed = Normalizer.normalize(cleaned, Normalizer.Form.NFD)
        val noAccents = decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return noAccents
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]"), "")
    }

    fun extractStreamIdFromChannel(channel: IptvItem): String? {
        val url = channel.url?.trim().orEmpty()
        if (url.isNotEmpty()) {
            streamIdFromUrlRegex.find(url)?.groupValues?.getOrNull(1)?.let { return it }
        }
        val cmd = channel.stalkerCmd?.trim().orEmpty()
        if (cmd.isNotEmpty()) {
            cmdNumberRegex.find(cmd)?.groupValues?.getOrNull(1)?.let { return it }
        }
        return null
    }

    fun buildEpgIndex(
        dayKey: String,
        programsByChannelId: Map<String, List<EpgProgram>>,
        channelDisplayNames: Map<String, List<String>> = emptyMap(),
        fetchedAtMillis: Long = System.currentTimeMillis()
    ): EpgIndex {
        val sortedById = LinkedHashMap<String, List<EpgProgram>>(programsByChannelId.size)
        val aliasMap = LinkedHashMap<String, MutableList<String>>()

        fun registerAlias(aliasRaw: String?, canonicalId: String) {
            val rawLower = aliasRaw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (rawLower.isNotEmpty()) {
                val list = aliasMap.getOrPut(rawLower) { ArrayList(2) }
                if (!list.contains(canonicalId)) list.add(canonicalId)
            }
            val norm = normalizeChannelKey(aliasRaw)
            if (norm.isNotEmpty()) {
                val list = aliasMap.getOrPut(norm) { ArrayList(2) }
                if (!list.contains(canonicalId)) list.add(canonicalId)
            }
        }

        for ((rawChId, rawList) in programsByChannelId) {
            val canonicalId = rawChId.trim()
            if (canonicalId.isEmpty() || rawList.isEmpty()) continue
            val sorted = rawList.sortedBy { it.startMillis }
            sortedById[canonicalId] = sorted
            registerAlias(canonicalId, canonicalId)
            channelDisplayNames[canonicalId]?.forEach { display ->
                registerAlias(display, canonicalId)
            }
        }

        return EpgIndex(
            dayKey = dayKey,
            fetchedAtMillis = fetchedAtMillis,
            programsByChannelId = sortedById,
            aliasToChannelIds = aliasMap
        )
    }

    fun findProgramsForChannel(channel: IptvItem, index: EpgIndex): List<EpgProgram> {
        if (index.isEmpty()) return emptyList()

        fun lookup(candidate: String?): List<EpgProgram>? {
            val clean = candidate?.trim().orEmpty()
            if (clean.isEmpty()) return null
            index.programsByChannelId[clean]?.let { return it }
            val lower = clean.lowercase(Locale.ROOT)
            index.aliasToChannelIds[lower]?.firstOrNull()?.let { canonical ->
                index.programsByChannelId[canonical]?.let { return it }
            }
            val norm = normalizeChannelKey(clean)
            if (norm.isNotEmpty()) {
                index.aliasToChannelIds[norm]?.firstOrNull()?.let { canonical ->
                    index.programsByChannelId[canonical]?.let { return it }
                }
            }
            return null
        }

        // 1. Exact/normalized tvgId
        lookup(channel.tvgId)?.let { return it }
        // 2. tvgName
        lookup(channel.tvgName)?.let { return it }
        // 3. Channel display name (full & normalized)
        lookup(channel.name)?.let { return it }
        // 4. Stream ID extracted from URL / stalkerCmd
        extractStreamIdFromChannel(channel)?.let { streamId ->
            lookup(streamId)?.let { return it }
        }
        // 5. Channel number fallback (exact key only, avoid false positives on short numbers)
        val chno = channel.tvgChno?.trim().orEmpty()
        if (chno.isNotEmpty()) {
            index.programsByChannelId[chno]?.let { return it }
        }

        return emptyList()
    }

    /**
     * Streaming XMLTV parser keeping only programs intersecting [startOfDayMillis, endOfDayMillis).
     */
    fun parseXmltvStream(
        inputStream: InputStream,
        startOfDayMillis: Long,
        endOfDayMillis: Long,
        defaultTimeZone: TimeZone = TimeZone.getDefault()
    ): ParsedXmltvData {
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val parser = factory.newPullParser()
        parser.setInput(inputStream, "UTF-8")

        val programsByChannel = LinkedHashMap<String, MutableList<EpgProgram>>()
        val displayNamesByChannel = LinkedHashMap<String, MutableList<String>>()

        var currentChannelDefId: String? = null
        var inDisplayName = false

        var currentProgChannelId: String? = null
        var currentProgStart: Long? = null
        var currentProgEnd: Long? = null
        var currentProgTitle: String? = null
        var currentProgDesc: String? = null
        var currentProgCategory: String? = null
        var currentProgTag: String? = null

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name?.lowercase(Locale.ROOT)) {
                        "channel" -> {
                            currentChannelDefId = parser.getAttributeValue(null, "id")?.trim()
                        }
                        "display-name" -> {
                            if (currentChannelDefId != null) {
                                inDisplayName = true
                            }
                        }
                        "programme" -> {
                            val chId = parser.getAttributeValue(null, "channel")?.trim().orEmpty()
                            val startMs = parseTimestamp(parser.getAttributeValue(null, "start"), defaultTimeZone)
                            val stopMs = parseTimestamp(parser.getAttributeValue(null, "stop"), defaultTimeZone)
                                ?: startMs?.plus(30 * 60 * 1000L)
                            if (chId.isNotEmpty() && startMs != null && stopMs != null &&
                                stopMs > startOfDayMillis && startMs < endOfDayMillis
                            ) {
                                currentProgChannelId = chId
                                currentProgStart = startMs
                                currentProgEnd = stopMs
                                currentProgTitle = null
                                currentProgDesc = null
                                currentProgCategory = null
                            } else {
                                currentProgChannelId = null
                            }
                        }
                        "title", "desc", "category" -> {
                            if (currentProgChannelId != null) {
                                currentProgTag = parser.name?.lowercase(Locale.ROOT)
                            }
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text
                    if (inDisplayName && currentChannelDefId != null && !text.isNullOrBlank()) {
                        displayNamesByChannel.getOrPut(currentChannelDefId) { ArrayList(2) }
                            .add(text.trim())
                    } else if (currentProgChannelId != null && currentProgTag != null && !text.isNullOrBlank()) {
                        when (currentProgTag) {
                            "title" -> if (currentProgTitle.isNullOrBlank()) currentProgTitle = text.trim()
                            "desc" -> if (currentProgDesc.isNullOrBlank()) currentProgDesc = text.trim()
                            "category" -> if (currentProgCategory.isNullOrBlank()) currentProgCategory = text.trim()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name?.lowercase(Locale.ROOT)) {
                        "display-name" -> inDisplayName = false
                        "channel" -> {
                            currentChannelDefId = null
                            inDisplayName = false
                        }
                        "title", "desc", "category" -> currentProgTag = null
                        "programme" -> {
                            val chId = currentProgChannelId
                            val startMs = currentProgStart
                            val endMs = currentProgEnd
                            val title = currentProgTitle?.takeIf { it.isNotBlank() }
                            if (chId != null && startMs != null && endMs != null && title != null) {
                                val list = programsByChannel.getOrPut(chId) { ArrayList() }
                                list.add(
                                    EpgProgram(
                                        channelId = chId,
                                        title = title,
                                        description = currentProgDesc.orEmpty(),
                                        startMillis = startMs,
                                        endMillis = endMs,
                                        category = currentProgCategory
                                    )
                                )
                            }
                            currentProgChannelId = null
                            currentProgStart = null
                            currentProgEnd = null
                            currentProgTitle = null
                            currentProgDesc = null
                            currentProgCategory = null
                            currentProgTag = null
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        return ParsedXmltvData(
            programsByChannelId = programsByChannel,
            channelDisplayNames = displayNamesByChannel
        )
    }
}
