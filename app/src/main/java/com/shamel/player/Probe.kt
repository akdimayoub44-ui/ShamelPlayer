package com.shamel.player

import java.net.HttpURLConnection
import java.net.URL

/** Asks the server what it really sends for a link, to explain a playback error. */
fun probeUrl(url: String): String {
    return try {
        var u = url
        var out = ""
        for (i in 0..5) {
            val c = URL(u).openConnection() as HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 8000; c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", "VLC/3.0.18 LibVLC/3.0.18")
            c.setRequestProperty("Range", "bytes=0-255")
            val code = c.responseCode
            if (code in 300..399) { u = URL(URL(u), c.getHeaderField("Location")).toString(); continue }
            val type = c.contentType ?: "?"
            val readable = type.startsWith("text") || type.contains("json") || type.contains("xml")
            var body = ""
            if (readable) {
                val s = if (code in 200..299) c.inputStream else c.errorStream
                if (s != null) s.use {
                    val b = ByteArray(160)
                    val n = it.read(b)
                    if (n > 0) body = String(b, 0, n, Charsets.UTF_8).filter { ch -> ch >= ' ' }.take(100)
                }
            }
            out = "HTTP $code · $type" + (if (body.isNotEmpty()) " · $body" else "")
            break
        }
        out
    } catch (e: Exception) { "" }
}
