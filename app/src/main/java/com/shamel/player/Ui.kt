package com.shamel.player

import android.content.SharedPreferences
import androidx.compose.animation.Crossfade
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import kotlinx.coroutines.*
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
    var index by remember(featured) { mutableStateOf(0) }
    LaunchedEffect(featured) { while (featured.size > 1) { delay(6000); index = (index + 1) % featured.size } }
    val shown = picked ?: featured.getOrNull(index)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heroHeight = maxHeight * 0.62f
        val cardHeight = maxHeight * 0.29f
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            if (showHero) item {
                Hero(shown, shown != null && shown.url in favs, heroHeight, featured.size, if (picked == null) index else -1, onPlay, onFav)
            }
            items(rows) { row -> MediaRow(row.first, row.second, false, cardHeight, onFocus, onPlay) }
        }
    }
}

@Composable
fun Hero(c: Ch?, fav: Boolean, height: Dp, count: Int, index: Int, onPlay: (Ch) -> Unit, onFav: (Ch) -> Unit) {
    val motion = rememberInfiniteTransition(label = "motion")
    val zoom by motion.animateFloat(1.02f, 1.18f, infiniteRepeatable(tween(12000), RepeatMode.Reverse), label = "zoom")
    var details by remember { mutableStateOf<Ch?>(null) }
    val watchFocus = remember { FocusRequester() }
    var focusAsked by remember { mutableStateOf(false) }
    LaunchedEffect(c != null) {
        if (c != null && !focusAsked) {
            focusAsked = true
            try { watchFocus.requestFocus() } catch (e: Exception) { }
        }
    }
    Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(0.dp)).background(Color.Black)) {
        if (c == null) {
            Text("Nothing here yet", Modifier.align(Alignment.Center), color = Color.White.copy(.6f))
        } else {
            Crossfade(c, animationSpec = tween(900), label = "hero") { item ->
                Box(Modifier.fillMaxSize()) {
                    val live = item.type == "live"
                    AsyncImage(
                        item.logo.ifEmpty { null }, null,
                        Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(if (live) .45f else .7f)
                            .padding(if (live) 40.dp else 0.dp).scale(if (live) 1f else zoom),
                        contentScale = if (live) ContentScale.Fit else ContentScale.Crop,
                        alignment = Alignment.TopCenter
                    )
                }
            }
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black, .32f to Color.Black, .65f to Color.Transparent)))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black)))
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(.55f).padding(start = 20.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(c.name.uppercase(), fontSize = 28.sp, lineHeight = 31.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${c.group}  •  ${c.type.uppercase()}", fontSize = 12.sp, color = Color.White.copy(.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HeroButton("▶  Watch now", Color.White, Color.Black, Modifier.focusRequester(watchFocus)) { onPlay(c) }
                    HeroButton("ⓘ  More details", Color(0xCC333333), Color.White) { details = c }
                }
            }
            if (index >= 0) Row(Modifier.align(Alignment.BottomEnd).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(count) { i -> Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(if (i == index) Red else Color.White.copy(.5f))) }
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
    val size by animateFloatAsState(if (focused) 1.08f else 1f, label = "button")
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier.scale(size).height(40.dp).clip(shape).background(fill)
            .border(if (focused) 3.dp else 0.dp, if (focused) Red else Color.Transparent, shape)
            .clickable(onClick = onClick).onFocusChanged { focused = it.isFocused }
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ink) }
}

@Composable
fun MediaRow(title: String, items: List<Ch>, auto: Boolean, cardHeight: Dp, onFocus: (Ch) -> Unit, onPlay: (Ch) -> Unit) {
    val state = rememberLazyListState()
    var focused by remember { mutableStateOf(false) }
    if (auto) LaunchedEffect(items, focused) {
        while (!focused) {
            delay(2500)
            if (!state.isScrollInProgress) {
                try {
                    state.animateScrollToItem(if (state.canScrollForward) state.firstVisibleItemIndex + 1 else 0)
                } catch (e: CancellationException) {
                    currentCoroutineContext().ensureActive()
                }
            }
        }
    }
    Column {
        Row(Modifier.padding(start = 20.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(4.dp, 16.dp).clip(RoundedCornerShape(2.dp)).background(Red))
            Spacer(Modifier.width(8.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White, maxLines = 1)
        }
        LazyRow(
            Modifier.fillMaxWidth().onFocusChanged { focused = it.hasFocus },
            state = state, horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
        ) {
            itemsIndexed(items) { i, c ->
                val live = c.type == "live"
                PCard(c, if (live) cardHeight * 1.5f else cardHeight * 0.7f, cardHeight, {
                    onFocus(c)
                }) { onPlay(c) }
            }
        }
    }
}

@Composable
fun PCard(c: Ch, w: Dp, h: Dp, onFocus: () -> Unit, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (f) 1.1f else 1f, label = "card")
    val sh = RoundedCornerShape(8.dp)
    val hue = Math.floorMod(c.name.hashCode(), 360).toFloat()
    val motion = rememberInfiniteTransition(label = "poster")
    val zoom by motion.animateFloat(
        1f, 1.15f, infiniteRepeatable(tween(3000 + hue.toInt() * 8), RepeatMode.Reverse), label = "posterZoom"
    )
    Box(
        Modifier.size(w, h).scale(sc).clip(sh)
            .background(Brush.verticalGradient(listOf(Color.hsl(hue, .55f, .38f), Color.hsl(hue, .6f, .12f))))
            .border(if (f) 3.dp else 1.dp, if (f) Color.White else Color.White.copy(.15f), sh)
            .clickable(onClick = onClick).onFocusChanged { f = it.isFocused; if (it.isFocused) onFocus() }
    ) {
        if (c.logo.isEmpty()) Text(c.name.take(1).uppercase(), Modifier.align(Alignment.Center), fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color.White.copy(.85f))
        AsyncImage(
            c.logo.ifEmpty { null }, null,
            Modifier.fillMaxSize().padding(if (c.type == "live") 10.dp else 0.dp).scale(if (c.type == "live") 1f else zoom),
            contentScale = if (c.type == "live") ContentScale.Fit else ContentScale.Crop
        )
        Text(c.name, Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE000000)))).padding(6.dp),
            fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White)
    }
}
