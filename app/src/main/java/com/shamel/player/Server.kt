package com.shamel.player

import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.math.BigInteger
import java.security.MessageDigest

const val SITE_URL = "https://shamel.solor482.workers.dev"

data class Account(val status: String, val expires: Long?, val playlists: List<Pl>) {
    val expired: Boolean
        get() = status == "expired" || (expires != null && System.currentTimeMillis() >= expires)
}

/** 6 digit key. Derived from the device ID, so it stays the same after reinstalling the app. */
fun deviceKey(ctx: android.content.Context, sp: SharedPreferences): String {
    sp.getString("dk", null)?.let { return it }
    val id = android.provider.Settings.Secure.getString(
        ctx.contentResolver, android.provider.Settings.Secure.ANDROID_ID
    ) ?: "shamel"
    val h = MessageDigest.getInstance("SHA-256").digest("shamel-key:$id".toByteArray())
    val k = (100000 + BigInteger(1, h).mod(BigInteger.valueOf(900000)).toInt()).toString()
    sp.edit().putString("dk", k).apply()
    return k
}

private fun parseAccount(text: String): Account {
    val o = JSONObject(text)
    val a = o.getJSONArray("playlists")
    val list = (0 until a.length()).map {
        val p = a.getJSONObject(it)
        Pl(p.getString("name"), p.getString("url"))
    }
    val expires = if (o.isNull("expires")) null else o.getLong("expires")
    return Account(o.getString("status"), expires, list)
}

fun cachedAccount(sp: SharedPreferences): Account? =
    try { sp.getString("acc", null)?.let { parseAccount(it) } } catch (e: Exception) { null }

/** Registers the device (first time) and returns its status and playlists. Call off the main thread. */
fun syncAccount(sp: SharedPreferences, mac: String, key: String): Account {
    val c = URL("$SITE_URL/api/register").openConnection() as HttpURLConnection
    try {
        c.requestMethod = "POST"
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("User-Agent", "ShamelPlayer/1.0")
        val body = JSONObject().put("mac", mac).put("key", key).toString()
        c.outputStream.use { it.write(body.toByteArray()) }
        if (c.responseCode != 200) throw Exception("HTTP ${c.responseCode}")
        val text = c.inputStream.bufferedReader().use { it.readText() }
        val account = parseAccount(text)
        sp.edit().putString("acc", text).apply()
        return account
    } finally {
        c.disconnect()
    }
}

@Composable
fun ExpiredScreen(mac: String, key: String, message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(380.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("SHAMEL", color = Red, fontSize = 40.sp, fontWeight = FontWeight.Black)
            Text("سالات المدة، خاصك التفعيل", color = Color.White, fontSize = 18.sp)
            Text("MAC: $mac", color = Color.White, fontSize = 18.sp)
            Text("Device Key: $key", color = Gold, fontSize = 18.sp)
            if (message.isNotEmpty()) Text(message, color = Color(0xFFFF6B6B), fontSize = 13.sp)
            GradBtn("تحقق من التفعيل", onRetry)
        }
    }
}
