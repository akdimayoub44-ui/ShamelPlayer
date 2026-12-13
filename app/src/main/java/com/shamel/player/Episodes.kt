package com.shamel.player

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Seasons and episodes of one Xtream series. */
@Composable
fun EpisodesScreen(series: Ch, onPlay: (Ch) -> Unit, onBack: () -> Unit) {
    var data by remember(series.url) { mutableStateOf<Map<String, List<Ch>>?>(null) }
    var error by remember(series.url) { mutableStateOf("") }
    var season by remember(series.url) { mutableStateOf("") }

    LaunchedEffect(series.url) {
        try {
            val r = withContext(Dispatchers.IO) { loadEpisodes(series) }
            if (r.isEmpty()) error = "ما لقينا حلقات" else { data = r; season = r.keys.sortedBy { it.toIntOrNull() ?: 0 }.first() }
        } catch (e: Exception) { error = "⚠ " + (e.message ?: "Error") }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Pick("←", false) { onBack() }
            Text(series.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
        }
        val d = data
        if (d == null) {
            if (error.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Red)
            else Text(error, color = Color(0xFFFF6B6B))
        } else {
            val seasons = d.keys.sortedBy { it.toIntOrNull() ?: 0 }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                seasons.forEach { s -> Pick("S$s", s == season) { season = s } }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(d[season] ?: emptyList()) { ep -> Pick(ep.name, false, wide = true) { onPlay(ep) } }
            }
        }
    }
}

@Composable
private fun Pick(label: String, selected: Boolean, wide: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Text(
        label, color = Color.White, fontSize = 15.sp, maxLines = 1,
        modifier = (if (wide) Modifier.fillMaxWidth() else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) Blue else if (selected) Red else Color.White.copy(.08f))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    )
}
