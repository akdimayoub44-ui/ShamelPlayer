package com.shamel.player

import android.content.SharedPreferences
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import org.json.JSONArray

const val SUGGESTED = "Movies"

fun loadRecent(sp: SharedPreferences): List<String> {
    return try {
        val a = JSONArray(sp.getString("r", "[]"))
        (0 until a.length()).map { a.getString(it) }
    } catch (e: Exception) { emptyList() }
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
            .background(Brush.verticalGradient(listOf(Color.Black.copy(.9f), Color.Transparent)))
            .horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("SHAMEL", fontSize = 18.sp, fontWeight = FontWeight.Black, color = Red)
        Spacer(Modifier.width(18.dp))
        tabs.forEach { (id, label) ->
            var focused by remember { mutableStateOf(false) }
            val on = selected == id
            Column(
                Modifier.clip(RoundedCornerShape(4.dp))
                    .background(if (focused) Color.White else Color.Transparent)
                    .clickable { onPick(id) }.onFocusChanged { focused = it.isFocused }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(label, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    color = if (focused) Color.Black else if (on) Color.White else Color.White.copy(.6f))
                Spacer(Modifier.height(2.dp))
                Box(Modifier.size(22.dp, 2.dp).background(if (on && !focused) Red else Color.Transparent))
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
        all.firstOrNull { it.logo.isNotEmpty() } ?: all.firstOrNull()
    }
    val shown = picked ?: featured

    // Debounce: the hero changes only after the user rests on a card for 500ms.
    var pending by remember { mutableStateOf<Ch?>(null) }
    LaunchedEffect(pending) {
        val p = pending
        if (p != null) {
            delay(500)
            onFocus(p)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heroHeight = maxHeight * 0.48f
        val cardHeight = maxHeight * 0.28f
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (showHero) item {
                Hero(shown, shown != null && shown.url in favs, heroHeight, onPlay, onFav)
            }
            items(rows) { row -> MediaRow(row.first, row.second.take(12), cardHeight, { pending = it }, onPlay) }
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
            delay(300)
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
                ImageRequest.Builder(ctx).data(c.logo.ifEmpty { null }).size(800, 450).crossfade(false).build(), null,
                Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(if (live) .45f else .8f)
                    .padding(if (live) 24.dp else 0.dp),
                contentScale = if (live) ContentScale.Fit else ContentScale.Crop,
                alignment = Alignment.TopCenter
            )
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black, .3f to Color.Black.copy(.85f), .75f to Color.Transparent)))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black)))
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(.5f).padding(start = 32.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(c.name.uppercase(), fontSize = 28.sp, lineHeight = 31.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("HD", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(.85f),
                        modifier = Modifier.border(1.dp, Color.White.copy(.5f), RoundedCornerShape(3.dp)).padding(horizontal = 5.dp, vertical = 1.dp))
                    Text("${c.group}  •  ${c.type.uppercase()}", fontSize = 12.sp, color = Color.White.copy(.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier.height(40.dp).clip(shape).background(if (focused) Color.White else fill)
            .border(if (focused) 3.dp else 0.dp, if (focused) Color.White else Color.Transparent, shape)
            .clickable(onClick = onClick).onFocusChanged { focused = it.isFocused }
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (focused) Color.Black else ink) }
}

@Composable
fun MediaRow(title: String, items: List<Ch>, cardHeight: Dp, onFocus: (Ch) -> Unit, onPlay: (Ch) -> Unit) {
    var sel by remember { mutableStateOf(-1) }
    Column {
        Text(title, Modifier.padding(start = 32.dp, top = 6.dp), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White, maxLines = 1)
        LazyRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 40.dp, vertical = 24.dp)
        ) {
            itemsIndexed(items) { i, c ->
                val live = c.type == "live"
                val side = if (sel < 0) 0 else if (i < sel) -1 else if (i > sel) 1 else 0
                PCard(c, if (live) cardHeight * 1.5f else cardHeight * 0.7f, cardHeight, side,
                    { sel = i; onFocus(c) }) { onPlay(c) }
            }
        }
    }
}

@Composable
fun PCard(c: Ch, w: Dp, h: Dp, side: Int, onFocus: () -> Unit, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (f) 1.12f else 0.95f, tween(180), label = "card")
    val tilt by animateFloatAsState(if (f) 0f else side * 16f, tween(180), label = "tilt")
    val sh = RoundedCornerShape(6.dp)
    val ctx = LocalContext.current
    Box(
        Modifier.size(w, h).zIndex(if (f) 1f else 0f)
            .graphicsLayer {
                scaleX = sc; scaleY = sc
                rotationY = tilt
                cameraDistance = 14f * density
            }
            .clip(sh)
            .background(Color(0xFF1C1C1C))
            .border(if (f) 3.dp else 0.dp, if (f) Color.White else Color.Transparent, sh)
            .clickable(onClick = onClick).onFocusChanged { f = it.isFocused; if (it.isFocused) onFocus() }
    ) {
        if (c.logo.isEmpty()) Text(c.name.take(1).uppercase(), Modifier.align(Alignment.Center), fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color.White.copy(.85f))
        else AsyncImage(
            ImageRequest.Builder(ctx).data(c.logo).size(300, 450).crossfade(false).build(), null,
            Modifier.fillMaxSize().padding(if (c.type == "live") 10.dp else 0.dp),
            contentScale = if (c.type == "live") ContentScale.Fit else ContentScale.Crop
        )
        if (!f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
        Text(c.name, Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color(0xCC000000)).padding(horizontal = 8.dp, vertical = 5.dp),
            fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White)
    }
}
