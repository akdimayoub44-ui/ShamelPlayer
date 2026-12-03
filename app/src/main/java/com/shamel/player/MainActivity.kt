package com.shamel.player

import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

val Red = Color(0xFFE5173F); val Blue = Color(0xFF2F6BFF); val Gold = Color(0xFFFFC83D)
val Glass = Color.White.copy(alpha = .08f)
val BG = Brush.verticalGradient(listOf(Color(0xFF040A24), Color(0xFF1B0510)))

data class Ch(val name: String, val url: String, val group: String, val logo: String, val type: String)
data class Pl(val name: String, val url: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = Red)) { Box(Modifier.fillMaxSize().background(BG)) { App() } } }
    }
}

fun fetch(u: String): String {
    var last = ""
    val urls = if (u.startsWith("https://")) listOf(u, "http://" + u.removePrefix("https://")) else listOf(u)
    val uas = listOf(
        "okhttp/4.12.0", "Dalvik/2.1.0 (Linux; U; Android 13)", "IBOPlayer",
        "Lavf/60.3.100", "VLC/3.0.18 LibVLC/3.0.18",
        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"
    )
    for (base in urls) for (ua in uas) {
        var url = base
        for (i in 0..5) {
