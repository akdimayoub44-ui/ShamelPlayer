package com.shamel.player

import android.util.JsonReader
import android.util.JsonToken

/** A get.php link with username and password can also be read through the Xtream API. */
fun isXtream(url: String): Boolean = "get.php" in url && "username=" in url && "password=" in url

/** Some servers refuse the M3U file (get.php) but answer the Xtream API, so that is tried first for those links. */
fun loadPlaylist(url: String): List<Ch> {
    var first: Exception? = null
    if (isXtream(url)) {
        try {
            val r = loadXtream(url)
            if (r.isNotEmpty()) return r
        } catch (e: Exception) { first = e }
    }
    try {
        return fetch(url) { parseM3u(it.lineSequence()) }
    } catch (e: Exception) {
        throw Exception(e.message + (first?.let { " / API: " + it.message } ?: ""))
    }
}

/** Reads a big JSON array one item at a time and keeps only the wanted fields, so the whole reply never sits in memory. */
private fun readItems(reader: java.io.Reader, keys: Set<String>, limit: Int): List<Map<String, String>> {
    val out = ArrayList<Map<String, String>>()
    val r = JsonReader(reader)
    if (r.peek() != JsonToken.BEGIN_ARRAY) throw Exception("bad reply")
    r.beginArray()
    while (r.hasNext() && out.size < limit) {
        if (r.peek() != JsonToken.BEGIN_OBJECT) { r.skipValue(); continue }
        val m = HashMap<String, String>()
        r.beginObject()
        while (r.hasNext()) {
            val k = r.nextName()
            val t = r.peek()
            if (k in keys && (t == JsonToken.STRING || t == JsonToken.NUMBER)) m[k] = r.nextString() else r.skipValue()
        }
        r.endObject()
        out.add(m)
    }
    return out
}

fun loadXtream(url: String): List<Ch> {
    val uri = android.net.Uri.parse(url)
    val user = uri.getQueryParameter("username") ?: throw Exception("no username")
    val pass = uri.getQueryParameter("password") ?: throw Exception("no password")
    val host = (uri.scheme ?: "http") + "://" + uri.encodedAuthority
    val u = android.net.Uri.encode(user); val p = android.net.Uri.encode(pass)
    val api = host + "/player_api.php?username=" + u + "&password=" + p + "&action="

    fun items(action: String, keys: Set<String>, limit: Int) = fetch(api + action) { readItems(it, keys, limit) }
    fun names(action: String): Map<String, String> = try {
        items(action, setOf("category_id", "category_name"), 5000).associate { (it["category_id"] ?: "") to (it["category_name"] ?: "") }
    } catch (e: Exception) { emptyMap() }

    val out = ArrayList<Ch>()
    val groups = HashMap<String, String>()

    run {
        val cats = names("get_live_categories")
        for (o in items("get_live_streams", setOf("stream_id", "name", "stream_icon", "category_id"), MAX_PER_TYPE)) {
            val id = o["stream_id"] ?: continue
            val g = cats[o["category_id"]]?.ifEmpty { null } ?: "Other"
            out.add(Ch((o["name"] ?: "").ifEmpty { id }, "$host/live/$u/$p/$id.ts", groups.getOrPut(g) { g }, o["stream_icon"] ?: "", "live"))
        }
    }
    try {
        val cats = names("get_vod_categories")
        for (o in items("get_vod_streams", setOf("stream_id", "name", "stream_icon", "category_id", "container_extension"), MAX_PER_TYPE)) {
            val id = o["stream_id"] ?: continue
            val ext = (o["container_extension"] ?: "").ifEmpty { "mp4" }
            val g = cats[o["category_id"]]?.ifEmpty { null } ?: "Other"
            out.add(Ch((o["name"] ?: "").ifEmpty { id }, "$host/movie/$u/$p/$id.$ext", groups.getOrPut(g) { g }, o["stream_icon"] ?: "", "movie"))
        }
    } catch (e: Exception) { }
    // Series: one entry per series; its episodes are read when it is opened.
    try {
        val cats = names("get_series_categories")
        for (o in items("get_series", setOf("series_id", "name", "cover", "category_id"), MAX_PER_TYPE)) {
            val id = o["series_id"] ?: continue
            val g = cats[o["category_id"]]?.ifEmpty { null } ?: "Other"
            out.add(Ch((o["name"] ?: "").ifEmpty { id }, "xseries:$host|$u|$p|$id", groups.getOrPut(g) { g }, o["cover"] ?: "", "series"))
        }
    } catch (e: Exception) { }
    return out
}

private class XSeries(val host: String, val u: String, val p: String, val id: String)

private fun xseriesOf(url: String): XSeries? {
    if (!url.startsWith("xseries:")) return null
    val a = url.removePrefix("xseries:").split("|")
    return if (a.size == 4) XSeries(a[0], a[1], a[2], a[3]) else null
}

fun isXSeries(c: Ch) = c.url.startsWith("xseries:")

/** Episodes of one series, grouped by season number. */
fun loadEpisodes(c: Ch): Map<String, List<Ch>> {
    val s = xseriesOf(c.url) ?: return emptyMap()
    val api = s.host + "/player_api.php?username=" + s.u + "&password=" + s.p + "&action=get_series_info&series_id=" + s.id
    return fetch(api) { readEpisodes(it, s, c) }
}

private fun readEpisodes(reader: java.io.Reader, s: XSeries, c: Ch): Map<String, List<Ch>> {
    val out = LinkedHashMap<String, MutableList<Ch>>()
    val r = JsonReader(reader)

    fun readEpisode(season: String) {
        var id = ""; var title = ""; var num = ""; var ext = ""
        r.beginObject()
        while (r.hasNext()) {
            val k = r.nextName()
            val t = r.peek()
            if (t == JsonToken.STRING || t == JsonToken.NUMBER) {
                val v = r.nextString()
                when (k) {
                    "id" -> id = v
                    "title" -> title = v
                    "episode_num" -> num = v
                    "container_extension" -> ext = v
                }
            } else r.skipValue()
        }
        r.endObject()
        if (id.isEmpty()) return
        val name = "S$season E$num" + (if (title.isNotEmpty()) " · $title" else "")
        val url = s.host + "/series/" + s.u + "/" + s.p + "/" + id + "." + ext.ifEmpty { "mp4" }
        out.getOrPut(season) { ArrayList() }.add(Ch(name, url, c.name, c.logo, "series"))
    }

    fun readSeason(season: String) {
        if (r.peek() != JsonToken.BEGIN_ARRAY) { r.skipValue(); return }
        r.beginArray()
        while (r.hasNext()) {
            if (r.peek() == JsonToken.BEGIN_OBJECT) readEpisode(season) else r.skipValue()
        }
        r.endArray()
    }

    if (r.peek() != JsonToken.BEGIN_OBJECT) throw Exception("bad reply")
    r.beginObject()
    while (r.hasNext()) {
        if (r.nextName() != "episodes") { r.skipValue(); continue }
        when (r.peek()) {
            JsonToken.BEGIN_OBJECT -> {
                r.beginObject()
                while (r.hasNext()) readSeason(r.nextName())
                r.endObject()
            }
            JsonToken.BEGIN_ARRAY -> {
                r.beginArray()
                var i = 1
                while (r.hasNext()) readSeason((i++).toString())
                r.endArray()
            }
            else -> r.skipValue()
        }
    }
    r.endObject()
    return out
}

/** Plot, release year and rating for one movie or series — only real figures the server gives; any missing one is left blank. */
data class VodInfo(val plot: String, val year: String, val rating: String)

private fun vodInfoUrl(c: Ch): String? {
    if (c.type == "movie") {
        val m = Regex("^(https?://[^/]+)/movie/([^/]+)/([^/]+)/(\\d+)\\.").find(c.url) ?: return null
        val (host, u, p, id) = m.destructured
        return "$host/player_api.php?username=$u&password=$p&action=get_vod_info&vod_id=$id"
    }
    if (c.type == "series" && c.url.startsWith("xseries:")) {
        val a = c.url.removePrefix("xseries:").split("|")
        if (a.size != 4) return null
        return "${a[0]}/player_api.php?username=${a[1]}&password=${a[2]}&action=get_series_info&series_id=${a[3]}"
    }
    return null
}

/** Fetches the "info" block Xtream servers attach to a movie or series (not available for live channels or plain M3U links). */
fun loadVodInfo(c: Ch): VodInfo? {
    val url = vodInfoUrl(c) ?: return null
    return try { fetch(url) { readVodInfo(it) } } catch (e: Exception) { null }
}

private fun readVodInfo(reader: java.io.Reader): VodInfo {
    val r = JsonReader(reader)
    var plot = ""; var year = ""; var rating = ""
    if (r.peek() != JsonToken.BEGIN_OBJECT) return VodInfo("", "", "")
    r.beginObject()
    while (r.hasNext()) {
        val k = r.nextName()
        if (k == "info" && r.peek() == JsonToken.BEGIN_OBJECT) {
            r.beginObject()
            while (r.hasNext()) {
                val fk = r.nextName()
                val t = r.peek()
                if (t != JsonToken.STRING && t != JsonToken.NUMBER) { r.skipValue(); continue }
                val v = r.nextString()
                when (fk) {
                    "plot", "description" -> if (plot.isEmpty()) plot = v
                    "releasedate", "releaseDate", "release_date", "year" -> if (year.isEmpty()) year = v
                    "rating" -> if (rating.isEmpty()) rating = v
                    "rating_5based" -> if (rating.isEmpty()) rating = v.toDoubleOrNull()?.times(2)?.toString() ?: ""
                }
            }
            r.endObject()
        } else r.skipValue()
    }
    r.endObject()
    val y = year.filter { it.isDigit() }.take(4)
    val rt = rating.toDoubleOrNull()
    val ratingStr = if (rt != null && rt > 0) String.format("%.1f", rt) else ""
    return VodInfo(plot.trim(), y, ratingStr)
}
