package com.shamel.player

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import kotlinx.coroutines.delay

@Composable
fun NetflixBrowse(
    rows: List<Pair<String, List<Ch>>>, picked: Ch?, favs: Set<String>, showHero: Boolean,
    onFocus: (Ch) -> Unit, onPlay: (Ch) -> Unit, onFav: (Ch) -> Unit
) {
    val first = remember(rows) { rows.firstOrNull()?.second?.firstOrNull() }
    var shown by remember(rows) { mutableStateOf(picked ?: first) }
    var pending by remember { mutableStateOf<Ch?>(null) }

    // the hero changes only after the focus rests 350ms on a card (no flicker)
    LaunchedEffect(pending) {
        val p = pending ?: return@LaunchedEffect
        delay(350)
        shown = p
    }

    val firstCard = remember { FocusRequester() }
    LaunchedEffect(rows, showHero) {
        if (!showHero) return@LaunchedEffect
        delay(300)
        try { firstCard.requestFocus() } catch (e: Exception) { }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenH = maxHeight
        val cardH = if (showHero) screenH * 0.27f else screenH * 0.3f
        val s = shown
        Column(Modifier.fillMaxSize()) {
            if (showHero) NxHero(s, s != null && s.url in favs, screenH * 0.44f, onPlay, onFav)
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(rows, key = { i, r -> "$i-${r.first}" }) { ri, row ->
                    NxRow(
                        row.first, row.second.take(30), cardH, favs,
                        if (ri == 0 && showHero) firstCard else null,
                        { pending = it }, onPlay
                    )
                }
            }
        }
    }
}

@Composable
private fun NxHero(c: Ch?, fav: Boolean, height: Dp, onPlay: (Ch) -> Unit, onFav: (Ch) -> Unit) {
    val ctx = LocalContext.current
    val d = LocalDensity.current.density
    Box(Modifier.fillMaxWidth().height(height).background(Color.Black)) {
        if (c == null) {
            Text("Nothing here yet", Modifier.align(Alignment.Center), color = Color.White.copy(.6f))
        } else {
            val live = c.type == "live"

            // blurred-look backdrop: small image stretched + dark overlay
            if (!live && c.logo.isNotEmpty()) AsyncImage(
                ImageRequest.Builder(ctx).data(c.logo).size(240, 360).crossfade(true).build(), null,
                Modifier.fillMaxSize().graphicsLayer { alpha = .35f },
                contentScale = ContentScale.Crop, alignment = Alignment.TopCenter
            )
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black, .45f to Color.Black.copy(.8f), 1f to Color.Transparent)))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black)))

            // 3D poster on the right
            if (c.logo.isNotEmpty()) AsyncImage(
                ImageRequest.Builder(ctx).data(c.logo).size(400, 600).crossfade(true).build(), null,
                Modifier.align(Alignment.CenterEnd)
                    .padding(end = 56.dp, top = 44.dp, bottom = 16.dp)
                    .then(if (live) Modifier.width(260.dp).aspectRatio(16f / 9f) else Modifier.fillMaxHeight().aspectRatio(2f / 3f))
                    .graphicsLayer { rotationY = -14f; cameraDistance = 16f * d }
                    .shadow(20.dp, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp)),
                contentScale = if (live) ContentScale.Fit else ContentScale.Crop
            )

            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth(.55f).padding(start = 40.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(c.type.uppercase(), color = Red, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Text(
                    c.name.uppercase(), fontSize = 32.sp, lineHeight = 35.sp, fontWeight = FontWeight.Black,
                    color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "HD", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(.85f),
                        modifier = Modifier.border(1.dp, Color.White.copy(.5f), RoundedCornerShape(3.dp)).padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                    Text(c.group, fontSize = 12.sp, color = Color.White.copy(.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NxButton("▶  Play", Color.White, Color.Black) { onPlay(c) }
                    NxButton(if (fav) "✓  My List" else "＋  My List", Color(0xCC333333), Color.White) { onFav(c) }
                }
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
    val s by animateFloatAsState(if (f) 1.14f else 1f, spring(dampingRatio = 0.7f, stiffness = 300f), label = "s")
    val r by animateFloatAsState(if (f) 0f else -7f, spring(dampingRatio = 0.8f, stiffness = 250f), label = "r")
    val sh = RoundedCornerShape(8.dp)
    val live = c.type == "live"

    Box(
        Modifier.size(w, h)
            .zIndex(if (f) 1f else 0f)
            .then(if (focusReq != null) Modifier.focusRequester(focusReq) else Modifier)
            .onFocusChanged { f = it.isFocused; if (it.isFocused) onFocused() }
            .graphicsLayer { scaleX = s; scaleY = s; rotationY = r; cameraDistance = 14f * d }
            .shadow(if (f) 22.dp else 0.dp, sh, ambientColor = Red, spotColor = Red)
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
                ImageRequest.Builder(ctx).data(c.logo).size(300, 450).crossfade(false).build(), null,
                Modifier.fillMaxSize().padding(if (live) 10.dp else 0.dp),
                contentScale = if (live) ContentScale.Fit else ContentScale.Crop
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
