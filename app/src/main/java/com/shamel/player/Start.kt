package com.shamel.player

import android.provider.Settings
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
            Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF14111A), Color(0xFF0A0A0E), Color(0xFF050507))))
        ) {
            Row(
                Modifier.fillMaxSize().padding(28.dp),
                horizontalArrangement = Arrangement.spacedBy(36.dp)
            ) {
                Column(
                    Modifier.weight(.4f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("SHAMEL", fontSize = 48.sp, fontWeight = FontWeight.Black, color = Red)
                    Text("PLAYER", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(.7f))
                    Spacer(Modifier.height(6.dp))
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, Color.White.copy(.1f), RoundedCornerShape(18.dp))
                            .padding(18.dp)
                    ) {
                        Text("DEVICE ID (MAC)", fontSize = 11.sp, color = Color.White.copy(.55f))
                        Spacer(Modifier.height(6.dp))
                        Text(mac, fontSize = 22.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    StartItem("+  Add playlist", Red, Modifier.focusRequester(first), onAdd)
                }
                Column(Modifier.weight(.6f).fillMaxHeight()) {
                    Text("My Playlists", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.height(14.dp))
                    if (loading) Text("Loading...", color = Color.White.copy(.8f))
                    if (pls.isEmpty()) {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.05f)).padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("No playlists yet", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Press Add playlist to add M3U or Xtream.", fontSize = 13.sp, color = Color.White.copy(.6f))
                        }
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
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
    val shape = RoundedCornerShape(16.dp)
    val blue = Color(0xFF2F8CFF)
    Row(
        Modifier.fillMaxWidth().height(64.dp).clip(shape)
            .background(if (focused) blue.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
            .border(if (focused) 3.dp else 1.dp, if (focused) blue else Color.White.copy(.1f), shape)
            .clickable(onClick = onClick).onFocusChanged { focused = it.isFocused }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Red), contentAlignment = Alignment.Center) {
            Text(name.take(1).uppercase(), fontWeight = FontWeight.Black, color = Color.White, fontSize = 18.sp)
        }
        Text(name, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(">", color = Color.White.copy(.7f), fontSize = 16.sp)
    }
}

@Composable
fun StartItem(label: String, fill: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val blue = Color(0xFF2F8CFF)
    Box(
        modifier.fillMaxWidth().height(60.dp).clip(shape)
            .background(if (focused) blue.copy(alpha = 0.22f) else fill)
            .border(if (focused) 3.dp else 1.dp, if (focused) blue else Color.White.copy(.12f), shape)
            .clickable(onClick = onClick).onFocusChanged { focused = it.isFocused }.padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}
