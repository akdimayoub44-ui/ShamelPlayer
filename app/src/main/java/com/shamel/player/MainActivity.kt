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
            try {
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 20000; c.readTimeout = 60000; c.instanceFollowRedirects = false
                c.setRequestProperty("User-Agent", ua)
                val code = c.responseCode
                if (code in 300..399) { url = URL(URL(url), c.getHeaderField("Location")).toString(); continue }
                if (code == 200) return c.inputStream.bufferedReader().use { it.readText() }
                last = "HTTP $code"; break
            } catch (e: Exception) { last = e.javaClass.simpleName + ": " + (e.message ?: ""); break }
        }
    }
    throw Exception(last)
}

fun parseM3u(t: String): List<Ch> {
    val out = ArrayList<Ch>(); var n = ""; var g = ""; var lg = ""
    val rg = Regex("group-title=\"([^\"]*)\""); val rl = Regex("tvg-logo=\"([^\"]*)\"")
    for (l in t.lineSequence()) {
        val s = l.trim()
        if (s.startsWith("#EXTINF")) {
            n = s.substringAfterLast(",").trim()
            g = rg.find(s)?.groupValues?.get(1) ?: ""; lg = rl.find(s)?.groupValues?.get(1) ?: ""
        } else if (s.isNotEmpty() && !s.startsWith("#")) {
            val ty = if ("/movie/" in s) "movie" else if ("/series/" in s) "series" else "live"
            out.add(Ch(n.ifEmpty { s }, s, g.ifEmpty { "Other" }, lg, ty)); n = ""; g = ""; lg = ""
        }
    }
    return out
}

fun load(sp: SharedPreferences): List<Pl> {
    val a = JSONArray(sp.getString("pl", "[]"))
    return (0 until a.length()).map { a.getJSONObject(it).let { o -> Pl(o.getString("n"), o.getString("u")) } }
}
fun save(sp: SharedPreferences, l: List<Pl>) {
    val a = JSONArray(); l.forEach { a.put(JSONObject().put("n", it.name).put("u", it.url)) }
    sp.edit().putString("pl", a.toString()).apply()
}

fun buildRows(l: List<Ch>, s: String, favs: Set<String>, q: String): List<Pair<String, List<Ch>>> {
    fun byGroup(ty: String, max: Int) = l.filter { it.type == ty }.groupBy { it.group }.entries.take(max).map { it.key to it.value.take(100) }
    return when (s) {
        "home" -> listOfNotNull(l.filter { it.url in favs }.takeIf { it.isNotEmpty() }?.let { "⭐ My list" to it }) + byGroup("live", 4) + byGroup("movie", 4) + byGroup("series", 4)
        "fav" -> listOf("⭐ My list" to l.filter { it.url in favs })
        "search" -> if (q.length < 2) emptyList() else listOf("Results" to l.filter { it.name.contains(q, true) }.take(100))
        else -> byGroup(s, 80)
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val sp = remember { ctx.getSharedPreferences("p", 0) }
    val scope = rememberCoroutineScope()
    var pls by remember { mutableStateOf(load(sp)) }
    var favs by remember { mutableStateOf(sp.getStringSet("f", emptySet())!!.toSet()) }
    var chs by remember { mutableStateOf<List<Ch>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var play by remember { mutableStateOf<Ch?>(null) }
    var screen by remember { mutableStateOf("pl") }
    var hero by remember { mutableStateOf<Ch?>(null) }
    var q by remember { mutableStateOf("") }

    fun open(p: Pl) = scope.launch {
        loading = true; err = ""
        try { chs = withContext(Dispatchers.IO) { parseM3u(fetch(p.url)) }; screen = "home"; hero = null }
        catch (e: Exception) { err = "⚠ " + (e.message ?: "Error") }
        loading = false
    }
    fun toggleFav(c: Ch) { favs = if (c.url in favs) favs - c.url else favs + c.url; sp.edit().putStringSet("f", favs).apply() }

    BackHandler(play != null || screen == "add" || (chs != null && screen != "home")) {
        when { play != null -> play = null; screen == "add" -> screen = "pl"; else -> screen = "home" }
    }
    val cur = play
    if (cur != null) { Player(cur); return }
    val list = chs
    val scr = if (list == null && screen != "add") "pl" else screen

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(76.dp).fillMaxHeight().background(Color.Black.copy(.4f)).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
            listOf("🔍" to "search", "🏠" to "home", "📡" to "live", "🎬" to "movie", "🍿" to "series", "⭐" to "fav", "🔄" to "pl").forEach { (i, s) ->
                NavBtn(i, scr == s) { screen = s; q = ""; hero = null }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight().padding(start = 16.dp, end = 8.dp, top = 8.dp)) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Red)
            if (err.isNotEmpty()) Text(err, color = Color(0xFFFF6B6B))
            when {
                scr == "add" -> AddForm({ pls = pls + it; save(sp, pls); screen = "pl" }, { screen = "pl" })
                scr == "pl" -> {
                    Text("SHAMEL PLAYER  •  Playlists", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White)
                    Spacer(Modifier.height(10.dp))
                    GradBtn("＋  Add playlist") { screen = "add" }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(pls) { p ->
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Glass).clickable { open(p) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
                                    Text(p.url, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = Color.White.copy(.5f))
                                }
                                Text("✕", Modifier.clickable { pls = pls - p; save(sp, pls) }.padding(10.dp), color = Color.White.copy(.6f))
                            }
                        }
                    }
                }
                else -> {
                    val rows = remember(list, scr, favs, q) { buildRows(list!!, scr, favs, q) }
                    val h = hero ?: rows.firstOrNull()?.second?.firstOrNull()
                    if (scr == "search") OutlinedTextField(q, { q = it }, placeholder = { Text("🔍  Search") }, singleLine = true, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth())
                    Hero(h, h != null && h.url in favs, { h?.let { play = it } }, { h?.let { toggleFav(it) } })
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(rows) { row ->
                            Text(row.first, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
                            LazyRow(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(row.second) { c ->
                                    val live = c.type == "live"
                                    PCard(c, if (live) 150.dp else 100.dp, if (live) 90.dp else 150.dp, { hero = c }) { play = c }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Hero(c: Ch?, fav: Boolean, onPlay: () -> Unit, onFav: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(16.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF3A0A1C), Color(0xFF0E1A47))))) {
        if (c != null) {
            AsyncImage(c.logo.ifEmpty { null }, null, Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(170.dp).padding(14.dp), contentScale = ContentScale.Fit)
            Column(Modifier.align(Alignment.CenterStart).padding(20.dp).fillMaxWidth(.65f)) {
                Text(c.name, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, color = Color.White)
                Text("${c.group}  •  ${c.type.uppercase()}", color = Color.White.copy(.65f), maxLines = 1)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onPlay, colors = ButtonDefaults.buttonColors(containerColor = Red)) { Text("▶  Play") }
                    OutlinedButton(onFav) { Text(if (fav) "★ In list" else "☆ My list", color = Color.White) }
                }
            }
        } else Text("Nothing here yet", Modifier.align(Alignment.Center), color = Color.White.copy(.6f))
    }
}

@Composable
fun PCard(c: Ch, w: Dp, h: Dp, onFocus: () -> Unit, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (f) 1.1f else 1f, label = "s")
    val sh = RoundedCornerShape(10.dp)
    Box(Modifier.size(w, h).scale(sc).clip(sh).background(Glass).border(if (f) 3.dp else 0.dp, Color.White, sh)
        .onFocusChanged { f = it.isFocused; if (it.isFocused) onFocus() }.clickable(onClick = onClick)) {
        AsyncImage(c.logo.ifEmpty { null }, null, Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit)
        Text(c.name, Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.Black.copy(.6f)).padding(4.dp), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White)
    }
}

@Composable
fun NavBtn(icon: String, sel: Boolean, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    Box(Modifier.size(48.dp).clip(CircleShape).background(if (sel) Red else Glass).border(if (f) 3.dp else 0.dp, Color.White, CircleShape)
        .onFocusChanged { f = it.isFocused }.clickable(onClick = onClick), contentAlignment = Alignment.Center) { Text(icon, fontSize = 22.sp) }
}

@Composable
fun GradBtn(t: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Brush.horizontalGradient(listOf(Red, Blue))).clickable(onClick = onClick).padding(16.dp), contentAlignment = Alignment.Center) {
        Text(t, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
    }
}

@Composable
fun AddForm(onSave: (Pl) -> Unit, onCancel: () -> Unit) {
    var xt by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }; var url by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }; var user by remember { mutableStateOf("") }; var pass by remember { mutableStateOf("") }
    val sh = RoundedCornerShape(16.dp); val fm = Modifier.fillMaxWidth()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("＋  New playlist", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!xt, { xt = false }, { Text("M3U URL") }); FilterChip(xt, { xt = true }, { Text("Xtream Codes") })
        }
        OutlinedTextField(name, { name = it }, label = { Text("Name") }, shape = sh, modifier = fm)
        if (!xt) OutlinedTextField(url, { url = it }, label = { Text("M3U URL") }, shape = sh, modifier = fm)
        else {
            OutlinedTextField(host, { host = it }, label = { Text("Server (http://host:port)") }, shape = sh, modifier = fm)
            OutlinedTextField(user, { user = it }, label = { Text("Username") }, shape = sh, modifier = fm)
            OutlinedTextField(pass, { pass = it }, label = { Text("Password") }, shape = sh, modifier = fm)
        }
        GradBtn("Save") {
            val u = if (xt) "${host.trim().trimEnd('/')}/get.php?username=${user.trim()}&password=${pass.trim()}&type=m3u_plus&output=ts" else url.trim()
            if (u.isNotEmpty()) onSave(Pl(name.ifBlank { "Playlist" }, u))
        }
        TextButton(onClick = onCancel, modifier = fm) { Text("Cancel") }
    }
}

@Composable
fun Player(c: Ch) {
    val ctx = LocalContext.current
    val ex = remember { ExoPlayer.Builder(ctx).build() }
    LaunchedEffect(c) { ex.setMediaItem(MediaItem.fromUri(c.url)); ex.prepare(); ex.playWhenReady = true }
    DisposableEffect(Unit) { onDispose { ex.release() } }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView({ PlayerView(it).apply { player = ex; keepScreenOn = true } }, Modifier.fillMaxSize())
        Text(c.name, Modifier.padding(16.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(.5f)).padding(horizontal = 12.dp, vertical = 6.dp), color = Color.White, maxLines = 1)
    }
}
