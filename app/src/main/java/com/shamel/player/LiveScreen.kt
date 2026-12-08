package com.shamel.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay

private const val ALL = "الكل"
private const val FAV = "★ المفضلة"

// kept here so the screen reopens where the viewer left it
private var pickedCategory by mutableStateOf("")
private var lastUrl by mutableStateOf("")

/** Live TV on its own screen: categories on one side, the numbered channels of the chosen one on the other. */
@Composable
fun LiveScreen(channels: List<Ch>, favs: Set<String>, onPlay: (Ch) -> Unit) {
    val live = remember(channels) {
        val films = listOf(".mp4", ".mkv", ".avi") // video files are films, not live channels
        channels.filter { c -> c.type == "live" && films.none { c.url.substringBefore('?').endsWith(it, ignoreCase = true) } }
    }
    val groups = remember(live) { live.groupBy { it.group } }
    val categories = remember(groups) { listOf(ALL, FAV) + groups.keys.toList() }
    val selected = if (pickedCategory in categories) pickedCategory else (groups.keys.firstOrNull() ?: ALL)
    val shown = remember(live, selected, favs) {
        when (selected) {
            ALL -> live
            FAV -> live.filter { it.url in favs }
            else -> groups[selected] ?: emptyList()
        }
    }

    // come back to the channel that was playing
    val start = remember(selected) { shown.indexOfFirst { it.url == lastUrl }.coerceAtLeast(0) }
    val channelState = remember(selected) { LazyListState((start - 2).coerceAtLeast(0)) }
    val categoryState = remember { LazyListState((categories.indexOf(selected) - 3).coerceAtLeast(0)) }
    val target = remember(selected) { FocusRequester() }
    LaunchedEffect(selected) {
        delay(250)
        try { target.requestFocus() } catch (e: Exception) { }
    }

    Row(
        Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 56.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LazyColumn(
            Modifier.weight(0.3f).fillMaxHeight(), state = categoryState,
            verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            itemsIndexed(categories) { _, name ->
                val count = when (name) {
                    ALL -> live.size
                    FAV -> live.count { it.url in favs }
                    else -> groups[name]?.size ?: 0
                }
                LiveItem(name == selected, null, { pickedCategory = name }) {
                    Text(
                        name, Modifier.weight(1f), color = Color.White, fontSize = 13.sp,
                        fontWeight = if (name == selected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text("$count", color = Color.White.copy(.5f), fontSize = 11.sp)
                }
            }
        }

        Box(Modifier.weight(0.7f).fillMaxHeight()) {
            if (shown.isEmpty()) Text("لا توجد قنوات هنا", Modifier.align(Alignment.Center), color = Color.White.copy(.6f))
            val ctx = LocalContext.current
            LazyColumn(
                Modifier.fillMaxSize(), state = channelState,
                verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(shown) { i, c ->
                    LiveItem(c.url == lastUrl, if (i == start) target else null, { lastUrl = c.url; onPlay(c) }) {
                        Text("${i + 1}", Modifier.width(44.dp), color = Color.White.copy(.5f), fontSize = 12.sp)
                        Box(
                            Modifier.size(52.dp, 32.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF222228)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (c.logo.isEmpty()) Text(c.name.take(1).uppercase(), color = Color.White, fontSize = 14.sp)
                            else AsyncImage(
                                ImageRequest.Builder(ctx).data(c.logo).size(160, 100).build(), null,
                                Modifier.fillMaxSize().padding(2.dp), contentScale = ContentScale.Fit
                            )
                        }
                        Text(
                            c.name, Modifier.weight(1f).padding(start = 12.dp), color = Color.White, fontSize = 14.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        if (c.url in favs) Text("★", color = Gold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveItem(active: Boolean, focus: FocusRequester?, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier.fillMaxWidth()
            .then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(if (focused) Red else if (active) Color.White.copy(.16f) else Color.White.copy(.05f))
            .border(if (focused) 2.dp else 0.dp, if (focused) Color.White else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}
