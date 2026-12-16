package com.shamel.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import android.graphics.Bitmap
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun NetflixBrowse(
    rows: List<Pair<String, List<Ch>>>, picked: Ch?, favs: Set<String>, showHero: Boolean,
    onFocus: (Ch) -> Unit, onPlay: (Ch) -> Unit, onFav: (Ch) -> Unit
) {
    // The slider cycles through the first titles; it stops while the user moves over the cards.
    val pool = remember(rows) {
        val l = rows.firstOrNull()?.second ?: emptyList()
        l.filter { it.logo.isNotEmpty() }.take(8).ifEmpty { l.take(8) }
    }
    var shown by remember(rows) { mutableStateOf(picked ?: pool.firstOrNull()) }
    var pending by remember { mutableStateOf<Ch?>(null) }
    var lastMove by remember { mutableStateOf(0L) }

    // the hero changes only after the focus rests 350ms on a card (no flicker)
    LaunchedEffect(pending) {
        val p = pending ?: return@LaunchedEffect
        lastMove = System.currentTimeMillis()
        delay(350)
        shown = p
    }

    LaunchedEffect(pool) {
        var i = 0
        while (pool.size > 1) {
            delay(6000)
            if (System.currentTimeMillis() - lastMove < 9000) continue
            i = (i + 1) % pool.size
            shown = pool[i]
        }
    }

    val firstCard = remember { FocusRequester() }
    LaunchedEffect(rows, showHero) {
        if (!showHero) return@LaunchedEffect
        delay(300)
        try { firstCard.requestFocus() } catch (e: Exception) { }
    }

    // Plot/year/rating per title, fetched once from the server and kept for the rest of this screen.
    val infoCache = remember { mutableStateMapOf<String, VodInfo?>() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenH = maxHeight
        val cardH = if (showHero) screenH * 0.36f else screenH * 0.42f
        Column(Modifier.fillMaxSize()) {
            if (showHero) NxHero({ shown }, favs, screenH * 0.44f, onPlay, onFav, pool.size, pool.indexOfFirst { it.url == shown?.url }, infoCache)
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(rows, key = { i, r -> "$i-${r.first}" }) { ri, row ->
                    val items = remember(row) { row.second.take(20) }
                    NxRow(
                        row.first, items, cardH, favs,
                        if (ri == 0 && showHero) firstCard else null,
                        { pending = it }, onPlay
                    )
                }
            }
        }
    }
}

@Composable
private fun NxHero(
    get: () -> Ch?, favs: Set<String>, height: Dp, onPlay: (Ch) -> Unit, onFav: (Ch) -> Unit,
    dots: Int, current: Int, infoCache: MutableMap<String, VodInfo?>
) {
    val shownNow = get()
    val ctx = LocalContext.current

    // Real plot/year/rating only — fetched once per title and reused; nothing shown if the server has none.
    var info by remember(shownNow?.url) { mutableStateOf(shownNow?.let { infoCache[it.url] }) }
    LaunchedEffect(shownNow?.url) {
        val c = shownNow ?: return@LaunchedEffect
        if (infoCache.containsKey(c.url)) { info = infoCache[c.url]; return@LaunchedEffect }
        val v = try { withContext(Dispatchers.IO) { loadVodInfo(c) } } catch (e: Exception) { null }
        infoCache[c.url] = v
        info = v
    }

    Box(Modifier.fillMaxWidth().height(height).background(Color.Black)) {
        if (shownNow == null) {
            Text("Nothing here yet", Modifier.align(Alignment.Center), color = Color.White.copy(.6f))
        } else {
            Crossfade(shownNow, animationSpec = tween(700), label = "hero") { c ->
                val fav = c.url in favs
                val live = c.type == "live"
                Box(Modifier.fillMaxSize()) {
                    // the picture fills the whole hero
                    if (c.logo.isNotEmpty()) AsyncImage(
                        ImageRequest.Builder(ctx).data(sharpUrl(c.logo, "original")).size(1920, 1080).bitmapConfig(Bitmap.Config.ARGB_8888).crossfade(false).build(), null,
                        if (live) Modifier.align(Alignment.CenterEnd).padding(end = 56.dp).width(260.dp).aspectRatio(16f / 9f)
                        else Modifier.fillMaxSize(),
                        contentScale = if (live) ContentScale.Fit else ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        filterQuality = FilterQuality.High
                    )
                    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black.copy(.92f), .35f to Color.Black.copy(.6f), .75f to Color.Transparent)))
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black)))

                    Column(
                        Modifier.align(Alignment.BottomStart).fillMaxWidth(.6f).padding(start = 40.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(c.type.uppercase(), color = Red, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        Text(
                            c.name.uppercase(), fontSize = 32.sp, lineHeight = 35.sp, fontWeight = FontWeight.Black,
                            color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOfNotNull(info?.year?.takeIf { it.isNotEmpty() }, c.group.takeIf { it.isNotEmpty() })
                            .joinToString("   ·   ")
                        if (meta.isNotEmpty()) Text(
                            meta, fontSize = 13.sp, color = Color.White.copy(.78f), fontWeight = FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        val rating = info?.rating
                        if (!rating.isNullOrEmpty()) Text(
                            "★ $rating", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(.9f),
                            modifier = Modifier.border(1.dp, Color.White.copy(.5f), RoundedCornerShape(3.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        val plot = info?.plot
                        if (!plot.isNullOrEmpty()) Text(
                            plot, fontSize = 13.sp, lineHeight = 17.sp, color = Color.White.copy(.82f),
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            NxButton("▶  Play", Color.White, Color.Black) { onPlay(c) }
                            NxButton(if (fav) "✓  My List" else "＋  My List", Color(0xCC333333), Color.White) { onFav(c) }
                        }
                    }
                }
            }

            // slide dots
            if (dots > 1) Row(
                Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (i in 0 until dots) Box(
                    Modifier.size(if (i == current) 18.dp else 6.dp, 6.dp)
                        .background(if (i == current) Red else Color.White.copy(.4f), CircleShape)
                )
            }
        }
    }
}

@Composable
private fun NxButton(label: String, fill: Color, ink: Color, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val s by animateFloatAsState(if (f) 1.08f else 1f, label = "bs")
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.height(40.dp)
            .onFocusChanged { f = it.isFocused }
            .graphicsLayer { scaleX = s; scaleY = s }
            .clip(shape)
            .background(if (f) Color.White else fill)
            .border(if (f) 2.dp else 0.dp, if (f) Color.White else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (f) Color.Black else ink) }
}

@Composable
private fun NxRow(
    title: String, items: List<Ch>, cardH: Dp, favs: Set<String>,
    firstFocus: FocusRequester?, onFocused: (Ch) -> Unit, onPlay: (Ch) -> Unit
) {
    Column {
        Text(
            title, Modifier.padding(start = 40.dp, top = 8.dp),
            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1
        )
        LazyRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = 40.dp, vertical = 16.dp)
        ) {
            itemsIndexed(items, key = { i, c -> "$i-${c.url}" }) { i, c ->
                val live = c.type == "live"
                NxCard(
                    c, if (live) cardH * 1.6f else cardH * 0.68f, cardH, c.url in favs,
                    if (i == 0) firstFocus else null, { onFocused(c) }
                ) { onPlay(c) }
            }
        }
    }
}

@Composable
private fun NxCard(
    c: Ch, w: Dp, h: Dp, fav: Boolean, focusReq: FocusRequester?,
    onFocused: () -> Unit, onClick: () -> Unit
) {
    var f by remember { mutableStateOf(false) }
    val d = LocalDensity.current.density
    val ctx = LocalContext.current
    val s by animateFloatAsState(if (f) 1.08f else 1f, tween(120), label = "s")
    val sh = RoundedCornerShape(8.dp)
    val live = c.type == "live"

    Box(
        Modifier.size(w, h)
            .zIndex(if (f) 1f else 0f)
            .then(if (focusReq != null) Modifier.focusRequester(focusReq) else Modifier)
            .onFocusChanged { f = it.isFocused; if (it.isFocused) onFocused() }
            .graphicsLayer { scaleX = s; scaleY = s }
            .clip(sh)
            .background(Color(0xFF1C1C1C))
            .border(if (f) 3.dp else 0.dp, if (f) Color.White else Color.Transparent, sh)
            .clickable(onClick = onClick)
    ) {
        if (c.logo.isEmpty()) {
            Text(
                c.name.take(1).uppercase(), Modifier.align(Alignment.Center),
                fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color.White.copy(.85f)
            )
        } else {
            AsyncImage(
                remember(c.logo) { ImageRequest.Builder(ctx).data(sharpUrl(c.logo, "w500")).size(500, 750).bitmapConfig(Bitmap.Config.ARGB_8888).crossfade(false).build() }, null,
                Modifier.fillMaxSize().padding(if (live) 10.dp else 0.dp),
                contentScale = if (live) ContentScale.Fit else ContentScale.Crop,
                filterQuality = FilterQuality.High
            )
        }

        if (f || live || c.logo.isEmpty()) {
            Text(
                c.name,
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.9f))))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White
            )
        }

        if (fav) Text(
            "✓", Modifier.align(Alignment.TopEnd).padding(6.dp)
                .background(Red, CircleShape).padding(horizontal = 6.dp, vertical = 2.dp),
            color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold
        )
    }
}

/** Many Xtream servers give the small TMDB poster (w92 / w185). Ask TMDB for the bigger file of the same picture. */
private fun sharpUrl(u: String, size: String): String =
    Regex("/t/p/(w\\d+|original)/").replace(u, "/t/p/$size/")
