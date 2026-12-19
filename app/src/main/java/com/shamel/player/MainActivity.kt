package com.shamel.player

import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player as MediaPlayerEvents
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.media3.common.VideoSize
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.ui.AspectRatioFrameLayout
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

val Red = Color(0xFFE50914); val Blue = Color(0xFF2F6BFF); val Gold = Color(0xFFFFC83D)
val Glass = Color.White.copy(alpha = .08f)
val BG = Brush.verticalGradient(listOf(Color.Black, Color.Black))

data class Ch(val name: String, val url: String, val group: String, val logo: String, val type: String)
data class Pl(val name: String, val url: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        // Full screen on every device; on a phone the bars come back with a swipe from the edge.
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        val log = getSharedPreferences("crash", 0)
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            log.edit().putString("e", android.util.Log.getStackTraceString(e)).commit()
            old?.uncaughtException(t, e)
        }
        setContent {
            // The layout is always left-to-right, even on a phone set to Arabic.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                MaterialTheme(colorScheme = darkColorScheme(primary = Red)) {
                    Box(Modifier.fillMaxSize().background(BG)) {
                        var crash by remember { mutableStateOf(log.getString("e", null)) }
                        val text = crash
                        if (text == null) App()
                        else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                            Button({ log.edit().remove("e").apply(); crash = null }) { Text("متابعة") }
                            Text(text.take(3000), color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

fun <T> fetch(u: String, read: (java.io.BufferedReader) -> T): T {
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
                if (code == 200) return c.inputStream.bufferedReader().use(read)
                last = "HTTP $code"; break
            } catch (e: Exception) { last = e.javaClass.simpleName + ": " + (e.message ?: ""); break }
        }
    }
    throw Exception(last)
}

// TV boxes have little memory, so each section keeps at most this many entries.
const val MAX_PER_TYPE = 20000

fun parseM3u(lines: Sequence<String>): List<Ch> {
    val groups = HashMap<String, String>()
    val count = HashMap<String, Int>()
    val out = ArrayList<Ch>(); var n = ""; var g = ""; var lg = ""
    val rg = Regex("group-title=\"([^\"]*)\""); val rl = Regex("tvg-logo=\"([^\"]*)\"")
    for (l in lines) {
        val s = l.trim().removePrefix("\uFEFF")
        if (s.startsWith("#EXTINF")) {
            n = s.substringAfterLast(",").trim()
            g = rg.find(s)?.groupValues?.get(1) ?: ""; lg = rl.find(s)?.groupValues?.get(1) ?: ""
        } else if (s.isNotEmpty() && !s.startsWith("#")) {
            val ty = if ("/movie/" in s) "movie" else if ("/series/" in s) "series" else "live"
            val have = count[ty] ?: 0
            if (have < MAX_PER_TYPE) {
                val group = g.ifEmpty { "Other" }
                // The same group name is stored once, not once per channel.
                out.add(Ch(n.ifEmpty { s }, s, groups.getOrPut(group) { group }, lg, ty))
                count[ty] = have + 1
            }
            n = ""; g = ""; lg = ""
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

fun builtin(ctx: android.content.Context): Pl? = try {
    val u = ctx.assets.open("builtin.txt").bufferedReader().use { it.readText() }.trim()
    if (u.startsWith("http")) Pl("Shamel", u) else null
} catch (e: Exception) { null }

fun deviceMac(ctx: android.content.Context): String {
    val id = android.provider.Settings.Secure.getString(
        ctx.contentResolver, android.provider.Settings.Secure.ANDROID_ID
    ) ?: "000000000000"
    return id.uppercase().padEnd(12, '0').take(12).chunked(2).joinToString(":")
}

fun buildRows(l: List<Ch>, s: String, favs: Set<String>, recent: List<String>, q: String): List<Pair<String, List<Ch>>> {
    fun byGroup(ty: String, max: Int) = l.filter { it.type == ty }.groupBy { it.group }.entries.take(max).map { it.key to it.value.take(100) }
    return when (s) {
        "home" -> {
            val byUrl = l.associateBy { it.url }
            listOf(
                SUGGESTED to l.filter { it.type == "movie" }.take(30),
                "Continue watching" to recent.mapNotNull { byUrl[it] },
                "My List" to l.filter { it.url in favs }
            ).filter { it.second.isNotEmpty() } + byGroup("movie", 4) + byGroup("series", 4) + byGroup("live", 4)
        }
        "fav" -> listOf("My List" to l.filter { it.url in favs }).filter { it.second.isNotEmpty() }
        "search" -> if (q.length < 2) emptyList() else listOf("Results" to l.filter { it.name.contains(q, true) }.take(100))
        else -> byGroup(s, 80)
    }
}

/** Xtream live: host/user/pass/ID(.ts) or host/live/user/pass/ID(.ts) -> host/live/user/pass/ID.m3u8 */
fun toHls(url: String): String? {
    val m = Regex("^(https?://[^/]+)/(?:live/)?([^/]+)/([^/]+)/(\\d+)(?:\\.ts|\\.m3u8)?\$").find(url) ?: return null
    val (host, user, pass, id) = m.destructured
    return "$host/live/$user/$pass/$id.m3u8"
}

fun playError(e: PlaybackException): String {
    val h = e.cause as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
        ?: return e.errorCodeName
    val why = when (h.responseCode) {
        401, 403 -> "الحساب غير مصرح أو محظور"
        404 -> "الرابط غير موجود"
        409, 429, 509 -> "عدد الاتصالات تجاوز الحد، سكر باقي الأجهزة"
        else -> ""
    }
    return "HTTP ${h.responseCode} $why"
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val sp = remember { ctx.getSharedPreferences("p", 0) }
    val scope = rememberCoroutineScope()
    var pls by remember { mutableStateOf(load(sp)) }
    val built = remember { builtin(ctx) }
    val mac = remember { deviceMac(ctx) }
    val key = remember { deviceKey(ctx, sp) }
    var account by remember { mutableStateOf(cachedAccount(sp)) }
    var syncError by remember { mutableStateOf("") }
    var refresh by remember { mutableStateOf(0) }
    var welcome by remember { mutableStateOf(true) }
    val remote = account?.playlists ?: emptyList()
    val all = listOfNotNull(built) + remote + pls
    var favs by remember { mutableStateOf(sp.getStringSet("f", emptySet())!!.toSet()) }
    var recent by remember { mutableStateOf(loadRecent(sp)) }
    var chs by remember { mutableStateOf<List<Ch>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var play by remember { mutableStateOf<Ch?>(null) }
    var screen by remember { mutableStateOf("pl") }
    var hero by remember { mutableStateOf<Ch?>(null) }
    var q by remember { mutableStateOf("") }
    var series by remember { mutableStateOf<Ch?>(null) }

    // An error message disappears by itself.
    LaunchedEffect(err) {
        if (err.isNotEmpty()) { delay(6000); err = "" }
    }

    LaunchedEffect(screen == "pl", refresh) {
        try {
            account = withContext(Dispatchers.IO) { syncAccount(sp, mac, key) }
            syncError = ""
        } catch (e: Exception) {
            syncError = "ما قدرناش نتصلو بالموقع: " + (e.message ?: "")
        }
    }

    fun open(p: Pl) = scope.launch {
        if (loading) return@launch
        loading = true; err = ""
        chs = null; hero = null // free the old list before loading the new one
        try { chs = withContext(Dispatchers.IO) { loadPlaylist(p.url).also { if (it.isEmpty()) throw Exception("القائمة فارغة أو ليست M3U") } }; screen = "home"; hero = null; err = "" }
        catch (e: OutOfMemoryError) { err = "⚠ القائمة كبيرة على ذاكرة الجهاز" }
        catch (e: Exception) { err = "⚠ " + (e.message ?: "Error") }
        loading = false
    }
    fun toggleFav(c: Ch) { favs = if (c.url in favs) favs - c.url else favs + c.url; sp.edit().putStringSet("f", favs).apply() }

    fun start(c: Ch) {
        if (isXSeries(c)) { series = c; return }
        recent = (listOf(c.url) + recent.filter { it != c.url }).take(20)
        saveRecent(sp, recent); play = c
    }

    BackHandler(play != null || series != null || screen == "add" || (chs != null && screen != "home")) {
        when { play != null -> play = null; series != null -> series = null; screen == "add" -> screen = "pl"; else -> screen = "home" }
    }
    if (account?.expired == true) { ExpiredScreen(mac, key, syncError) { refresh++ }; return }
    if (welcome) { WelcomeScreen(account, mac, key, syncError) { welcome = false }; return }
    val cur = play
    if (cur != null) {
        val siblings = remember(chs, cur.group, cur.type) {
            chs?.filter { it.type == cur.type && it.group == cur.group } ?: emptyList()
        }
        fun step(d: Int) {
            val i = siblings.indexOfFirst { it.url == cur.url }
            if (i >= 0 && siblings.size > 1) start(siblings[(i + d + siblings.size) % siblings.size])
        }
        Player(cur, cur.url in favs, { toggleFav(cur) }, { step(-1) }, { step(1) }, { play = null })
        return
    }
    val sr = series
    if (sr != null) {
        EpisodesScreen(sr, { start(it) }, { series = null })
        return
    }
    val list = chs
    val scr = if (list == null && screen != "add") "pl" else screen

    val full = scr != "pl" && scr != "add" && scr != "search"
    Box(Modifier.fillMaxSize()) {
        val side = if (list != null) SIDEBAR_W.dp else 0.dp
        Column(Modifier.fillMaxSize().padding(start = side + (if (full) 0.dp else 20.dp), end = if (full) 0.dp else 20.dp, top = if (full) 0.dp else if (list != null) 12.dp else 56.dp)) {
            when {
                scr == "add" -> AddForm({ pls = pls + it; save(sp, pls); screen = "pl" }, { screen = "pl" })
                scr == "pl" -> PlaylistsScreen(
                    mac = mac,
                    deviceKey = key,
                    note = syncError,
                    playlists = all.map {
                        PlaylistItem(it.name, if (it === built) "Built-in" else if (it in remote) "Website" else it.url.substringAfter("://").substringBefore("/").take(40))
                    },
                    onAdd = { screen = "add" },
                    onOpen = { i -> open(all[i]) }
                )
                scr == "live" -> LiveScreen(list!!, favs) { start(it) }
                else -> {
                    val rows = remember(list, scr, favs, recent, q) { buildRows(list!!, scr, favs, recent, q) }
                    if (scr == "search") OutlinedTextField(q, { q = it }, placeholder = { Text("ابحث عن فيلم أو مسلسل ...") }, singleLine = true, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth())
                    NetflixBrowse(rows, hero, favs, full, { hero = it }, { start(it) }, { toggleFav(it) })
                }
            }
        }
        if (list != null) SideNav(scr) { screen = it; q = ""; hero = null }
        if (loading) LinearProgressIndicator(Modifier.align(Alignment.TopStart).padding(start = side).fillMaxWidth(), color = Red)
        if (err.isNotEmpty()) Text(
            err.take(160),
            Modifier.align(Alignment.BottomCenter).padding(start = side + 20.dp, end = 20.dp, bottom = 20.dp)
                .clip(RoundedCornerShape(12.dp)).background(Color(0xE6000000)).padding(horizontal = 16.dp, vertical = 10.dp),
            color = Color(0xFFFF6B6B), fontSize = 13.sp, maxLines = 3
        )
    }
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
fun Player(c: Ch, fav: Boolean, onFav: () -> Unit, onPrev: () -> Unit, onNext: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var problem by remember(c) { mutableStateOf("") }
    var reconnecting by remember(c) { mutableStateOf(false) }
    var quality by remember(c) { mutableStateOf("") }
    var mode by remember { mutableStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var touched by remember { mutableStateOf(0) }
    var visible by remember { mutableStateOf(true) }
    var position by remember(c) { mutableStateOf(0L) }
    var length by remember(c) { mutableStateOf(0L) }
    var paused by remember(c) { mutableStateOf(false) }
    val keys = remember { FocusRequester() }
    var menu by remember(c) { mutableStateOf(false) }
    var subs by remember(c) { mutableStateOf(listOf<Pair<String, TrackSelectionOverride>>()) }
    var row by remember(c) { mutableStateOf(0) }
    var chosen by remember(c) { mutableStateOf("") }
    var okDown by remember { mutableStateOf(false) }
    val ex = remember {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("VLC/3.0.18 LibVLC/3.0.18")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20000).setReadTimeoutMs(30000)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(20000, 60000, 3000, 6000)
            .build()
        ExoPlayer.Builder(ctx, DefaultRenderersFactory(ctx).setEnableDecoderFallback(true))
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(ctx, http)))
            .build()
    }
    DisposableEffect(Unit) { onDispose { ex.release() } }
    var subNote by remember(c) { mutableStateOf("") }
    // Merge a subtitle file picked by the user into the video that is playing.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            subNote = "..."
            Thread {
                val made = try { importSubtitle(ctx, picked) } catch (e: Exception) { null }
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    val item = ex.currentMediaItem
                    if (made == null || item == null) { subNote = "ما قدرناش نقراو الملف"; return@post }
                    val sub = MediaItem.SubtitleConfiguration.Builder(made.first)
                        .setMimeType(made.second).setLanguage("ar").setLabel("ملف الترجمة")
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()
                    val pos = ex.currentPosition
                    ex.trackSelectionParameters = ex.trackSelectionParameters.buildUpon()
                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build()
                    ex.setMediaItem(item.buildUpon().setSubtitleConfigurations(listOf(sub)).build(), pos)
                    ex.prepare(); ex.playWhenReady = true
                    paused = false; chosen = "ملف الترجمة"; subNote = ""; menu = false; touched++
                }
            }.start()
        }
    }
    DisposableEffect(c) {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val live = c.type == "live"
        val sources = if (live) listOfNotNull(toHls(c.url), c.url).distinct() else listOf(c.url)
        var idx = 0
        var retries = 0
        var firstError = ""

        // Every new video starts with the default subtitle choice.
        ex.trackSelectionParameters = ex.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()

        fun playCurrent() {
            val u = sources[idx]
            val item = if (u.endsWith(".m3u8"))
                MediaItem.Builder().setUri(u).setMimeType(MimeTypes.APPLICATION_M3U8).build()
            else MediaItem.fromUri(u)
            ex.setMediaItem(item); ex.prepare(); ex.playWhenReady = true
        }

        fun retryLater() {
            retries++
            reconnecting = true
            val wait = minOf(1000L * retries, 5000L)
            handler.postDelayed({ playCurrent() }, wait)
        }

        // A movie that stops with 401/403/429/509 or a network error: wait, then continue from the same minute.
        fun resumeLater() {
            retries++
            reconnecting = true
            val item = ex.currentMediaItem ?: MediaItem.fromUri(sources[idx])
            val at = ex.currentPosition.coerceAtLeast(0)
            handler.postDelayed({
                ex.setMediaItem(item, at); ex.prepare(); ex.playWhenReady = true
            }, minOf(2500L * retries, 10000L))
        }

        val listener = object : MediaPlayerEvents.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0) quality = "${videoSize.width}x${videoSize.height}"
            }

            override fun onPlayerError(error: PlaybackException) {
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    ex.seekToDefaultPosition(); ex.prepare()
                    return
                }
                if (firstError.isEmpty()) firstError = playError(error)
                val httpFail = error.cause is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
                val code = (error.cause as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)?.responseCode ?: 0
                val netFail = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                if (!live && retries < 6 && (code in listOf(401, 403, 429, 503, 509) || netFail)) {
                    resumeLater()
                    return
                }
                if (live && idx < sources.size - 1) {
                    idx++; playCurrent()
                } else if (live && !httpFail && retries < 15) {
                    retryLater()
                } else {
                    reconnecting = false
                    problem = "تعذر التشغيل: $firstError"
                    // Ask the server what it really sent, so the reason is visible on screen.
                    val failed = sources[idx]
                    Thread {
                        val why = probeUrl(failed)
                        if (why.isNotEmpty()) handler.post { problem = problem + "\n" + why }
                    }.start()
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == MediaPlayerEvents.STATE_READY) {
                    retries = 0; reconnecting = false; problem = ""; firstError = ""
                }
                if (state == MediaPlayerEvents.STATE_ENDED && live && retries < 30) {
                    retryLater()
                }
            }
        }
        ex.addListener(listener)
        playCurrent()
        onDispose {
            handler.removeCallbacksAndMessages(null)
            ex.removeListener(listener)
        }
    }
    val live = c.type == "live"
    LaunchedEffect(Unit) {
        try { keys.requestFocus() } catch (e: Exception) { }
    }
    // The info bar hides by itself after 5 seconds.
    LaunchedEffect(c, touched) {
        visible = true
        delay(5000)
        visible = false
    }
    LaunchedEffect(c, visible) {
        while (visible) {
            position = ex.currentPosition.coerceAtLeast(0)
            length = ex.duration.coerceAtLeast(0)
            delay(500)
        }
    }

    fun playPause() {
        if (ex.playWhenReady) ex.pause() else ex.play()
        paused = !ex.playWhenReady
        touched++
    }
    fun seek(ms: Long) { ex.seekTo((ex.currentPosition + ms).coerceAtLeast(0)); touched++ }
    fun nextMode() {
        mode = when (mode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        touched++
    }
    fun favorite() { onFav(); touched++ }

    fun openSubtitles() {
        subs = subtitleTracks(ex)
        row = 0
        menu = true
    }
    // Row 0 turns subtitles off, the other rows are the tracks inside the video.
    fun chooseSubtitle(n: Int) {
        val p = ex.trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_TEXT)
        if (n == 0) p.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        else p.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).setOverrideForType(subs[n - 1].second)
        ex.trackSelectionParameters = p.build()
        chosen = if (n == 0) "" else subs[n - 1].first
        menu = false
        touched++
    }
    fun pickSubtitleFile() {
        try { picker.launch(arrayOf("*/*")) } catch (e: Exception) { subNote = "ما كاينش اختيار الملفات فهاد الجهاز" }
    }
    fun isOk(code: Int) = code == android.view.KeyEvent.KEYCODE_DPAD_CENTER || code == android.view.KeyEvent.KEYCODE_ENTER

    fun onKey(code: Int, repeat: Int): Boolean {
        if (menu) {
            when (code) {
                android.view.KeyEvent.KEYCODE_DPAD_UP -> row = (row - 1).coerceAtLeast(0)
                android.view.KeyEvent.KEYCODE_DPAD_DOWN -> row = (row + 1).coerceAtMost(subs.size + 1)
                android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> { }
                else -> return false
            }
            return true
        }
        when (code) {
            android.view.KeyEvent.KEYCODE_CAPTIONS -> if (repeat == 0) openSubtitles()
            android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_CHANNEL_UP -> if (repeat == 0) { onNext(); touched++ }
            android.view.KeyEvent.KEYCODE_DPAD_DOWN, android.view.KeyEvent.KEYCODE_CHANNEL_DOWN -> if (repeat == 0) { onPrev(); touched++ }
            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> if (live) { if (repeat == 0) favorite() } else seek(-10000)
            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> if (live) { if (repeat == 0) nextMode() } else seek(10000)
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ->
                if (repeat == 0) { if (visible) playPause() else touched++ }
            android.view.KeyEvent.KEYCODE_MENU -> if (repeat == 0) favorite()
            else -> return false
        }
        return true
    }

    // OK: short press = pause, long press = subtitles.
    fun onOk(down: Boolean, repeat: Int) {
        if (down) {
            if (repeat == 0) okDown = true
            else if (okDown && !menu) { okDown = false; openSubtitles() }
        } else if (okDown) {
            okDown = false
            if (menu) { if (row == subs.size + 1) pickSubtitleFile() else chooseSubtitle(row) }
            else if (visible) playPause() else touched++
        }
    }

    BackHandler(menu) { menu = false }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            Modifier.fillMaxSize().background(Color.Black)
                .focusRequester(keys)
                .onKeyEvent {
                    val e = it.nativeKeyEvent
                    val down = e.action == android.view.KeyEvent.ACTION_DOWN
                    if (isOk(e.keyCode)) { onOk(down, e.repeatCount); true }
                    else down && onKey(e.keyCode, e.repeatCount)
                }
                .focusable()
                .pointerInput(Unit) { detectTapGestures { if (visible) visible = false else touched++ } }
        ) {
            AndroidView(
                {
                    PlayerView(it).apply {
                        player = ex; keepScreenOn = true; useController = false
                        isFocusable = false
                        descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    }
                },
                Modifier.fillMaxSize(),
                update = { it.resizeMode = mode }
            )

            if (visible && !menu) {
                Row(
                    Modifier.align(Alignment.TopStart).fillMaxWidth().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TapButton("←") { onBack() }
                    Spacer(Modifier.weight(1f))
                    TapButton(if (fav) "♥" else "♡") { favorite() }
                    TapButton("⛶") { nextMode() }
                    TapButton("CC") { openSubtitles() }
                }
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(48.dp)
                ) {
                    TapButton("⏮") { onPrev(); touched++ }
                    TapButton(if (paused) "▶" else "❚❚") { playPause() }
                    TapButton("⏭") { onNext(); touched++ }
                }
                Column(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.92f))))
                        .padding(horizontal = 32.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (c.logo.isNotEmpty()) AsyncImage(
                            c.logo, null,
                            Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)).background(Color.White).padding(6.dp),
                            contentScale = ContentScale.Fit
                        )
                        Column(Modifier.weight(1f)) {
                            Text(c.group, color = Color.White.copy(.7f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(c.name, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (live) Text("● LIVE", color = Red, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        if (quality.isNotEmpty()) Text(quality, color = Color.White, fontSize = 14.sp)
                    }
                    if (!live && length > 0) {
                        LinearProgressIndicator(
                            progress = { (position.toFloat() / length).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(), color = Red
                        )
                        Text("${clock(position)} / ${clock(length)}", color = Color.White, fontSize = 12.sp)
                    }
                    Text(
                        if (live) "▲▼ القناة    ◀ المفضلة    ▶ حجم الصورة    OK إيقاف"
                        else "▲▼ اللي من بعد / قبل    ◀▶ عشر ثواني    OK إيقاف",
                        color = Color.White.copy(.55f), fontSize = 11.sp
                    )
                    Text(
                        "ضغطة طويلة على OK: الترجمة" + if (chosen.isEmpty()) "" else "  ($chosen)",
                        color = Color.White.copy(.55f), fontSize = 11.sp
                    )
                }
            }

            if (menu) Column(
                Modifier.align(Alignment.CenterEnd).width(300.dp).fillMaxHeight()
                    .background(Color.Black.copy(.92f)).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("الترجمة", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                SubtitleRow("بلا ترجمة", row == 0) { chooseSubtitle(0) }
                val from = (row - 5).coerceIn(0, (subs.size - 7).coerceAtLeast(0))
                subs.forEachIndexed { i, t ->
                    if (i >= from) SubtitleRow(t.first, row == i + 1) { chooseSubtitle(i + 1) }
                }
                SubtitleRow("＋ إضافة ملف ترجمة", row == subs.size + 1) { pickSubtitleFile() }
                if (subNote.isNotEmpty()) Text(subNote, color = Color(0xFFFF6B6B), fontSize = 13.sp)
                if (subs.isEmpty()) Text("هاد الفيديو ما فيهش ترجمة، زيد ملف", color = Color.White.copy(.7f), fontSize = 13.sp)
            }

            if (reconnecting && problem.isEmpty()) Text("إعادة الاتصال...", Modifier.align(Alignment.TopCenter).padding(24.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(.6f)).padding(horizontal = 12.dp, vertical = 6.dp), color = Color.White)
            if (problem.isNotEmpty()) Text(problem, Modifier.align(Alignment.Center).background(Color.Black.copy(.8f)).padding(16.dp), color = Color.White)
        }
    }
}

private fun subtitleTracks(ex: ExoPlayer): List<Pair<String, TrackSelectionOverride>> {
    val out = ArrayList<Pair<String, TrackSelectionOverride>>()
    for (g in ex.currentTracks.groups) {
        if (g.type != C.TRACK_TYPE_TEXT) continue
        for (i in 0 until g.length) {
            if (!g.isTrackSupported(i)) continue
            val f = g.getTrackFormat(i)
            val language = f.language?.let { java.util.Locale.forLanguageTag(it).getDisplayLanguage(java.util.Locale("ar")) }
            val name = f.label ?: language ?: "ترجمة ${out.size + 1}"
            out.add(name to TrackSelectionOverride(g.mediaTrackGroup, i))
        }
    }
    return out
}

@Composable
private fun SubtitleRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val action by rememberUpdatedState(onClick)
    Text(
        label,
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
            .background(if (selected) Red else Color.White.copy(.08f))
            .pointerInput(Unit) { detectTapGestures { action() } }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        color = Color.White, fontSize = 15.sp
    )
}

private fun clock(ms: Long): String {
    val t = ms / 1000
    return "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60)
}

/** Touch-only button: it never takes focus, so the remote keys keep working. */
@Composable
private fun TapButton(label: String, onClick: () -> Unit) {
    val action by rememberUpdatedState(onClick)
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(Color.Black.copy(.5f))
            .pointerInput(Unit) { detectTapGestures { action() } },
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontSize = 20.sp) }
}
