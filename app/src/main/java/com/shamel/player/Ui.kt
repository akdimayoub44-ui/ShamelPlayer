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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import kotlinx.coroutines.*
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val SUGGESTED = "أفلام مقترحة لك"
private val Edge = Color.White.copy(alpha = .22f)

fun loadRecent(sp: SharedPreferences): List<String> {
    val a = JSONArray(sp.getString("r", "[]"))
    return (0 until a.length()).map { a.getString(it) }
}

fun saveRecent(sp: SharedPreferences, l: List<String>) {
    sp.edit().putString("r", JSONArray(l).toString()).apply()
}

private fun lineIcon(d: String): ImageVector =
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            pathData = PathParser().parsePathString(d).toNodes(),
            stroke = SolidColor(Color.White), strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
        ).build()

private val menuItems = listOf(
    Triple("home", "الرئيسية", "M3 11l9-8 9 8M5 10v11h5v-6h4v6h5V10"),
    Triple("live", "قنوات مباشرة", "M3 7h18v13H3zM8 2l4 5 4-5"),
    Triple("movie", "أفلام", "M3 5h18v14H3zM7 5v14M17 5v14M3 12h18"),
    Triple("series", "مسلسلات", "M3 10h18v11H3zM3 10l-1-5 17-3 1 5z"),
    Triple("fav", "المفضلة", "M12 21C4 15 2 11 3 8c1-4 7-5 9-1 2-4 8-3 9 1 1 3-1 7-9 13z"),
    Triple("recent", "آخر المشاهدة", "M3 12a9 9 0 1 0 3-7M3 3v5h5M12 7v5l4 2"),
    Triple("pl", "قوائم التشغيل", "M4 6h16M4 12h16M4 18h16")
)

@Composable
fun SideMenu(selected: String, onPick: (String) -> Unit) {
    Column(
        Modifier.padding(start = 8.dp, top = 8.dp, bottom = 8.dp).width(150.dp).fillMaxHeight()
            .clip(RoundedCornerShape(20.dp)).background(Glass).border(1.dp, Edge, RoundedCornerShape(20.dp))
            .verticalScroll(rememberScrollState()).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        menuItems.forEach { (id, label, path) ->
            var focused by remember { mutableStateOf(false) }
            val on = selected == id
            val shape = RoundedCornerShape(14.dp)
            val fill = if (on) Brush.verticalGradient(listOf(Color(0xFF1A8CFF), Color(0xFF0952A8)))
                else SolidColor(Color.Transparent)
            Row(
                Modifier.fillMaxWidth().height(44.dp).clip(shape).background(fill)
                    .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else if (on) Color(0xFF7FD0FF) else Color.Transparent, shape)
                    .onFocusChanged { focused = it.isFocused }.clickable { onPick(id) }.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(remember { lineIcon(path) }, null, Modifier.size(20.dp), tint = Color.White)
                Text(label, Modifier.weight(1f), textAlign = TextAlign.End, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
            }
        }
    }
}

@Composable
fun TopBar(onSearch: () -> Unit) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000) } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column {
            Text("SHAMEL", fontSize = 18.sp, fontWeight = FontWeight.Black, color = Color.White)
            Text("PLAYER", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4CBCFF))
        }
        var focused by remember { mutableStateOf(false) }
        val shape = RoundedCornerShape(22.dp)
        Box(
            Modifier.weight(1f).height(40.dp).clip(shape).background(Glass).border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Edge, shape)
                .onFocusChanged { focused = it.isFocused }.clickable(onClick = onSearch).padding(horizontal = 18.dp),
            contentAlignment = Alignment.CenterEnd
        ) { Text("ابحث عن فيلم أو مسلسل ...", fontSize = 13.sp, color = Color.White.copy(.7f)) }
        Column(horizontalAlignment = Alignment.End) {
            Text(SimpleDateFormat("HH:mm", Locale.US).format(now), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(SimpleDateFormat("EEE, MMM d", Locale.US).format(now), fontSize = 10.sp, color = Color.White.copy(.75f))
        }
    }
}

@Composable
fun Browse(
    rows: List<Pair<String, List<Ch>>>, picked: Ch?, favs: Set<String>,
    onFocus: (Ch) -> Unit, onPlay: (Ch) -> Unit, onFav: (Ch) -> Unit
) {
    val featured = remember(rows) {
        val all = rows.flatMap { it.second }
        all.filter { it.type != "live" && it.logo.isNotEmpty() }.distinctBy { it.url }.take(5).ifEmpty { all.take(5) }
    }
    var index by remember(featured) { mutableStateOf(0) }
    LaunchedEffect(featured) { while (featured.size > 1) { delay(5000); index = (index + 1) % featured.size } }
    val shown = picked ?: featured.getOrNull(index)

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
        item { Hero(shown, shown != null && shown.url in favs, featured.size, if (picked == null) index else -1, onPlay, onFav) }
        items(rows) { row -> MediaRow(row.first, row.second, row.first == SUGGESTED, onFocus, onPlay) }
    }
}

@Composable
fun Hero(c: Ch?, fav: Boolean, count: Int, index: Int, onPlay: (Ch) -> Unit, onFav: (Ch) -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val zoom by rememberInfiniteTransition(label = "zoom").animateFloat(
        1f, 1.15f, infiniteRepeatable(tween(9000), RepeatMode.Reverse), label = "zoomValue"
    )
    Box(Modifier.fillMaxWidth().height(190.dp).clip(shape).background(Color(0xFF0C1220)).border(1.dp, Edge, shape)) {
        if (c == null) {
            Text("لا يوجد محتوى", Modifier.align(Alignment.Center), color = Color.White.copy(.6f))
            return@Box
        }
        Crossfade(c, animationSpec = tween(800), label = "hero") { item ->
            Box(Modifier.fillMaxSize()) {
                AsyncImage(item.logo.ifEmpty { null }, null, Modifier.fillMaxSize().scale(zoom), alpha = .45f, contentScale = ContentScale.Crop)
                AsyncImage(item.logo.ifEmpty { null }, null, Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(180.dp).padding(12.dp), contentScale = ContentScale.Fit)
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xF005080F), Color(0x9905080F), Color.Transparent))))
        Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(.62f).padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(c.name, fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(c.group, fontSize = 12.sp, color = Color.White.copy(.75f), maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button({ onPlay(c) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A63C9)), border = BorderStroke(2.dp, Color(0xFF7FD0FF))) {
                    Text("▶  تشغيل الآن", color = Color.White)
                }
                OutlinedButton({ onFav(c) }) { Text(if (fav) "★ في المفضلة" else "☆ المفضلة", color = Color.White) }
            }
        }
        if (index >= 0) Row(Modifier.align(Alignment.BottomEnd).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(count) { i ->
                Box(Modifier.size(if (i == index) 18.dp else 7.dp, 7.dp).clip(RoundedCornerShape(4.dp)).background(if (i == index) Red else Color.Gray))
            }
        }
    }
}

@Composable
fun MediaRow(title: String, items: List<Ch>, auto: Boolean, onFocus: (Ch) -> Unit, onPlay: (Ch) -> Unit) {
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White, maxLines = 1)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(5.dp, 20.dp).clip(RoundedCornerShape(3.dp)).background(Red))
        }
        LazyRow(
            Modifier.fillMaxWidth().onFocusChanged { focused = it.hasFocus },
            state = state, horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
        ) {
            items(items) { c ->
                val live = c.type == "live"
                PCard(c, if (live) 160.dp else 112.dp, if (live) 96.dp else 162.dp, { onFocus(c) }) { onPlay(c) }
            }
        }
    }
}

@Composable
fun PCard(c: Ch, w: Dp, h: Dp, onFocus: () -> Unit, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (f) 1.1f else 1f, label = "card")
    val sh = RoundedCornerShape(14.dp)
    Box(
        Modifier.size(w, h).scale(sc).clip(sh).background(Glass).border(if (f) 3.dp else 1.dp, if (f) Color(0xFF38A8FF) else Edge, sh)
            .onFocusChanged { f = it.isFocused; if (it.isFocused) onFocus() }.clickable(onClick = onClick)
    ) {
        AsyncImage(c.logo.ifEmpty { null }, null, Modifier.fillMaxSize().padding(if (c.type == "live") 10.dp else 0.dp),
            contentScale = if (c.type == "live") ContentScale.Fit else ContentScale.Crop)
        Text(c.name, Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE000000)))).padding(6.dp),
            fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White)
    }
}
