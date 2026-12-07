package com.shamel.player

import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.security.MessageDigest

// Android hides the real MAC address from apps, so this is a stable per-device ID shown in MAC format.
fun deviceMac(androidId: String): String =
    MessageDigest.getInstance("SHA-256").digest(androidId.toByteArray())
        .take(6).joinToString(":") { "%02X".format(it.toInt() and 0xFF) }

@Composable
fun StartScreen(pls: List<Pl>, loading: Boolean, onOpen: (Pl) -> Unit, onAdd: () -> Unit, onDelete: (Pl) -> Unit) {
    val ctx = LocalContext.current
    val mac = remember { deviceMac(Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID) ?: "shamel") }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try { first.requestFocus() } catch (e: Exception) { }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF05060A), Color(0xFF0B1020), Color(0xFF1A0A10))))
        ) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(44.dp)
            ) {
                Column(
                    Modifier.weight(.38f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Text("SHAMEL", fontSize = 50.sp, fontWeight = FontWeight.Black, color = Color.White)
                    Box(Modifier.width(64.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Red))
                    Text("P L A Y E R", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(.6f))
                    Spacer(Modifier.height(10.dp))
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, Color.White.copy(.12f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        Text("DEVICE ID (MAC)", fontSize = 10.sp, color = Color.White.copy(.5f))
                        Spacer(Modifier.height(4.dp))
                        Text(mac, fontSize = 20.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    StartItem("+  Add playlist", Red, Modifier.focusRequester(first), onAdd)
                }
                Column(Modifier.weight(.62f).fillMaxHeight()) {
                    Text("My Playlists", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.height(16.dp))
                    if (loading) Text("Loading...", color = Color.White.copy(.8f))
                    if (pls.isEmpty()) {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                                .background(Color.White.copy(alpha = 0.04f))
                                .border(1.dp, Color.White.copy(.08f), RoundedCornerShape(20.dp))
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(Modifier.size(56.dp).clip(CircleShape).background(Red.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                                Text("+", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Red)
                            }
                            Text("No playlists yet", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Add an M3U or Xtream playlist to start watching.", fontSize = 13.sp, color = Color.White.copy(.6f))
                        }
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp)) {
                        items(pls) { p ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.weight(1f)) { PlaylistRow(p.name) { if (!loading) onOpen(p) } }
                                Box(Modifier.width(64.dp)) { StartItem("X", Color(0xFF1A1114)) { onDelete(p) } }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistRow(name: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (focused) 1.03f else 1f, tween(120), label = "pl")
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().height(66.dp)
            .graphicsLayer { scaleX = sc; scaleY = sc }
            .clip(shape)
            .background(if (focused) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f))
            .border(if (focused) 4.dp else 1.dp, if (focused) Color.White else Color.White.copy(.1f), shape)
            .clickable(onClick = onClick).onFocusChanged { focused = it.isFocused }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Red), contentAlignment = Alignment.Center) {
            Text(name.take(1).uppercase(), fontWeight = FontWeight.Black, color = Color.White, fontSize = 18.sp)
        }
        Text(name, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(">", color = Color.White.copy(.7f), fontSize = 18.sp)
    }
}

@Composable
fun StartItem(label: String, fill: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (focused) 1.03f else 1f, tween(120), label = "si")
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.fillMaxWidth().height(60.dp)
            .graphicsLayer { scaleX = sc; scaleY = sc }
            .clip(shape).background(fill)
            .border(if (focused) 4.dp else 1.dp, if (focused) Color.White else Color.White.copy(.12f), shape)
            .clickable(onClick = onClick).onFocusChanged { focused = it.isFocused }.padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}
