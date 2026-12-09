package com.shamel.player

import org.json.JSONArray
import org.json.JSONObject

private fun JSONObject.str(k: String): String = if (isNull(k)) "" else optString(k, "")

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

fun loadXtream(url: String): List<Ch> {
    val uri = android.net.Uri.parse(url)
    val user = uri.getQueryParameter("username") ?: throw Exception("no username")
    val pass = uri.getQueryParameter("password") ?: throw Exception("no password")
    val host = (uri.scheme ?: "http") + "://" + uri.encodedAuthority
    val api = host + "/player_api.php?username=" + android.net.Uri.encode(user) + "&password=" + android.net.Uri.encode(pass) + "&action="
    val u = android.net.Uri.encode(user); val p = android.net.Uri.encode(pass)

    fun array(action: String): JSONArray = fetch(api + action) { it.readText() }.let {
        if (!it.trimStart().startsWith("[")) throw Exception("bad reply") else JSONArray(it)
    }
    fun names(action: String): Map<String, String> = try {
        val a = array(action)
        (0 until a.length()).associate { i -> a.getJSONObject(i).let { it.str("category_id") to it.str("category_name") } }
    } catch (e: Exception) { emptyMap() }

    val out = ArrayList<Ch>()
    val groups = HashMap<String, String>()

    run {
        val cats = names("get_live_categories")
        val a = array("get_live_streams")
        for (i in 0 until minOf(a.length(), MAX_PER_TYPE)) {
            val o = a.getJSONObject(i)
            val id = o.str("stream_id"); if (id.isEmpty()) continue
            val g = cats[o.str("category_id")]?.ifEmpty { null } ?: "Other"
            out.add(Ch(o.str("name").ifEmpty { id }, "$host/live/$u/$p/$id.ts", groups.getOrPut(g) { g }, o.str("stream_icon"), "live"))
        }
    }
    try {
        val cats = names("get_vod_categories")
        val a = array("get_vod_streams")
        for (i in 0 until minOf(a.length(), MAX_PER_TYPE)) {
            val o = a.getJSONObject(i)
            val id = o.str("stream_id"); if (id.isEmpty()) continue
            val ext = o.str("container_extension").ifEmpty { "mp4" }
            val g = cats[o.str("category_id")]?.ifEmpty { null } ?: "Other"
            out.add(Ch(o.str("name").ifEmpty { id }, "$host/movie/$u/$p/$id.$ext", groups.getOrPut(g) { g }, o.str("stream_icon"), "movie"))
        }
    } catch (e: Exception) { }
    return out
}
