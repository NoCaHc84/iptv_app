package com.example.xtreamplayer.data.remote

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale

data class XmltvProgramme(
    val channelId: String,
    val title: String,
    val description: String?,
    val startMillis: Long,
    val stopMillis: Long
)

/**
 * Streaming XMLTV parser for the `xmltv.php` guide most Xtream Codes panels
 * expose alongside player_api.php. Xtream doesn't have a bulk "EPG for all
 * channels" JSON endpoint — get_short_epg is per-channel and would mean one
 * HTTP call per row in a guide grid — so real EPG-grid clients (TiviMate
 * included) pull the single XMLTV dump instead and index it themselves.
 *
 * Parses as a stream (not DOM) and discards anything outside
 * [windowStart, windowEnd] or not in [relevantChannelIds] as it goes, since
 * a multi-day, multi-channel XMLTV file can run into tens of MB.
 */
object XmltvParser {

    fun parse(
        input: InputStream,
        relevantChannelIds: Set<String>,
        windowStart: Long,
        windowEnd: Long
    ): Map<String, List<XmltvProgramme>> {
        val result = LinkedHashMap<String, MutableList<XmltvProgramme>>()
        val parser: XmlPullParser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)

        var eventType = parser.eventType
        var currentChannel: String? = null
        var currentStart = 0L
        var currentStop = 0L
        var currentTitle: String? = null
        var currentDesc: String? = null
        var inProgramme = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "programme" -> {
                        inProgramme = true
                        currentChannel = parser.getAttributeValue(null, "channel")
                        currentStart = parseXmltvTime(parser.getAttributeValue(null, "start"))
                        currentStop = parseXmltvTime(parser.getAttributeValue(null, "stop"))
                        currentTitle = null
                        currentDesc = null
                    }
                    "title" -> if (inProgramme) currentTitle = readText(parser)
                    "desc" -> if (inProgramme) currentDesc = readText(parser)
                }
                XmlPullParser.END_TAG -> if (parser.name == "programme") {
                    val channel = currentChannel
                    if (inProgramme && channel != null && channel in relevantChannelIds &&
                        currentStop > windowStart && currentStart < windowEnd
                    ) {
                        result.getOrPut(channel) { mutableListOf() }.add(
                            XmltvProgramme(
                                channelId = channel,
                                title = currentTitle ?: "Sin información",
                                description = currentDesc,
                                startMillis = currentStart,
                                stopMillis = currentStop
                            )
                        )
                    }
                    inProgramme = false
                }
            }
            eventType = parser.next()
        }
        return result
    }

    private fun readText(parser: XmlPullParser): String {
        var text = ""
        if (parser.next() == XmlPullParser.TEXT) {
            text = parser.text
            parser.nextTag()
        }
        return text
    }

    /** XMLTV timestamps look like "20260908143000 +0000" (space+offset is sometimes omitted). */
    private fun parseXmltvTime(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val normalized = if (raw.contains(" ")) raw else {
            if (raw.length > 14) raw.substring(0, 14) + " " + raw.substring(14) else "$raw +0000"
        }
        return runCatching {
            SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).parse(normalized)?.time ?: 0L
        }.getOrDefault(0L)
    }
}
