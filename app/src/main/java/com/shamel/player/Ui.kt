package com.shamel.player

import android.content.SharedPreferences
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import coil.request.ImageRequest
import org.json.JSONArray

const val SUGGESTED = "Movies"

fun loadRecent(sp: SharedPreferences): List<String> {
    val a = JSONArray(sp.getString("r", "[]"))
    return (0 until a.length()).map { a.getString(it) }
}

fun saveRecent(sp: SharedPreferences, l: List<String>) {
    sp.edit().putString("r", JSONArray(l).toString()).apply()
}

private val tabs = listOf(
    "home" to "Home", "live" to "Live TV", "movie" to "Movies", "series" to "TV Shows",
    "search" to "Search", "fav" to "My List", "pl" to "Playlists"
)

@Composable
fun TopNav(selected: String, onPick: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(52.dp)
            .background(Brush.verticalGradient(listOf(Color.Black.copy(.85f), Color.Transparent)))
            .horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("SHAMEL", fontSize = 18.sp, fontWeight = FontWeight.Black, color = Red)
        Spacer(Modifier.width(18.dp))
        tabs.forEach { (id, label) ->
            var focused by remember { mutableStateOf(false) }
            val on = selected == id
            Column(
                Modifier.clip(RoundedCornerShape(8.dp)).background(if (focused) Color.White.copy(.18f) else Color.Transparent)
                    .clickable { onPick(id) }.onFocusChanged { focused = it.isFocused }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(label, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    color = if (on || focused) Color.White else Color.White.copy(.65f))
                Spacer(Modifier.height(3.dp))
                Box(Modifier.size(26.dp, 2.dp).background(if (on) Red else Color.Transparent))
            }
        }
    }
}

@Composable
fun Browse(
    rows: List<Pair<String, List<Ch>>>, picked: Ch?, favs: Set<String>, showHero: Boolean,
    onFocus: (Ch) -> Unit, onPlay: (Ch) -> Unit, onFav: (Ch) -> Unit
) {
    val featured = remember(rows) {
        val all = rows.flatMap { it.second }
        all.filter { it.logo.isNotEmpty() }.distinctBy { it.url }.take(5).ifEmpty { all.take(5) }
    }
    val shown = picked ?: featured.firstOrNull()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heroHeight = maxHeight * 0.5f
        val cardHeight = maxHeight * 0.32f
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            if (showHero) item(key = "hero") {
                Hero(shown, shown != null && shown.url in favs, heroHeight, onPlay, onFav)
            }
            items(rows, key = { it.first }) { row -> MediaRow(row.first, row.second.take(30), cardHeight, onFocus, onPlay) }
        }
    }
}

@Composable
fun Hero(c: Ch?, fav: Boolean, height: Dp, onPlay: (Ch) -> Unit, onFav: (Ch) -> Unit) {
    var details by remember { mutableStateOf<Ch?>(null) }
    val watchFocus = remember { FocusRequester() }
    var focusAsked by remember { mutableStateOf(false) }
    LaunchedEffect(c != null) {
        if (c != null && !focusAsked) {
            focusAsked = true
            try { watchFocus.requestFocus() } catch (e: Exception) { }
        }
    }
    val ctx = LocalContext.current
    Box(Modifier.fillMaxWidth().height(height).background(Color.Black)) {
        if (c == null) {
            Text("Nothing here yet", Modifier.align(Alignment.Center), color = Color.White.copy(.6f))
        } else {
            val live = c.type == "live"
            AsyncImage(
                ImageRequest.Builder(ctx).data(c.logo.ifEmpty { null }).size(960, 540).crossfade(false).build(), null,
                Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(if (live) .45f else .7f)
                    .padding(if (live) 40.dp else 0.dp),
                contentScale = if (live) ContentScale.Fit else ContentScale.Crop,
                alignment = Alignment.TopCenter
            )
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black, .32f to Color.Black, .65f to Color.Transparent)))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black)))
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(.55f).padding(start = 20.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(c.name.uppercase(), fontSize = 26.sp, lineHeight = 29.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${c.group}  •  ${c.type.uppercase()}", fontSize = 12.sp, color = Color.White.copy(.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HeroButton("▶  Watch now", Color.White, Color.Black, Modifier.focusRequester(watchFocus)) { onPlay(c) }
                    HeroButton("ⓘ  More details", Color(0xCC333333), Color.White) { details = c }
                }
            }
        }
    }
    val d = details
    if (d != null) AlertDialog(
        onDismissRequest = { details = null },
        containerColor = Color(0xFF181818),
        title = { Text(d.name, color = Color.White) },
        text = { Text("${d.group}\n${d.type.uppercase()}", color = Color.White.copy(.75f)) },
        confirmButton = { TextButton({ details = null; onPlay(d) }) { Text("▶  Watch now", color = Color.White) } },
        dismissButton = { TextButton({ onFav(d); details = null }) { Text(if (fav) "Remove from My List" else "+  My List", color = Color.White) } }
    )
}

@Composable
fun HeroButton(label: String, fill: Color, ink: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier.height(40.dp).clip(shape).background(fill)
            .border(if (focused) 3.dp else 0.dp, if (focused) Red else Color.Transparent, shape)
            .clickable(onClick = onClick).onFocusChanged { focused = it.isFocused }
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ink) }
}

@Composable
fun MediaRow(title: String, items: List<Ch>, cardHeight: Dp, onFocus: (Ch) -> Unit, onPlay: (Ch) -> Unit) {
    Column {
        Row(Modifier.padding(start = 20.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(4.dp, 16.dp).clip(RoundedCornerShape(2.dp)).background(Red))
            Spacer(Modifier.width(8.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White, maxLines = 1)
        }
        LazyRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
        ) {
            items(items, key = { it.url }) { c ->
                val live = c.type == "live"
                PCard(c, if (live) cardHeight * 1.5f else cardHeight * 0.7f, cardHeight, { onFocus(c) }) { onPlay(c) }
            }
        }
    }
}

@Composable
fun PCard(c: Ch, w: Dp, h: Dp, onFocus: () -> Unit, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (f) 1.04f else 1f, tween(200), label = "card")
    val sh = RoundedCornerShape(8.dp)
    val ctx = LocalContext.current
    val d = LocalDensity.current
    val pw = with(d) { w.roundToPx() }
    val ph = with(d) { h.roundToPx() }
    Box(
        Modifier.size(w, h).scale(sc).clip(sh)
            .background(Color(0xFF1C1C1C))
            .border(if (f) 4.dp else 1.dp, if (f) Red else Color.White.copy(.15f), sh)
            .clickable(onClick = onClick).onFocusChanged { f = it.isFocused; if (it.isFocused) onFocus() }
    ) {
        if (c.logo.isEmpty()) Text(c.name.take(1).uppercase(), Modifier.align(Alignment.Center), fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color.White.copy(.85f))
        else AsyncImage(
            ImageRequest.Builder(ctx).data(c.logo).size(pw, ph).crossfade(false).build(), null,
            Modifier.fillMaxSize().padding(if (c.type == "live") 10.dp else 0.dp),
            contentScale = if (c.type == "live") ContentScale.Fit else ContentScale.Crop
        )
        Text(c.name, Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color(0xCC000000)).padding(6.dp),
            fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White)
    }
}
