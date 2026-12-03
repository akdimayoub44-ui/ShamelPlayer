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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
    Row(Modifier.fillMaxSize().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(Modifier.weight(.42f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("SHAMEL", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Red)
            Text("PLAYER", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF161616)).padding(14.dp)) {
                Text("MAC ADDRESS (Device ID)", fontSize = 11.sp, color = Color.White.copy(.6f))
                Text(mac, fontSize = 18.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color.White)
            }
            StartItem("＋  Add playlist", Red, onAdd)
        }
        Column(Modifier.weight(.58f).fillMaxHeight()) {
            Text("My Playlists", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(8.dp))
            if (loading) Text("جاري التحميل...", color = Color.White.copy(.7f))
            if (pls.isEmpty()) Text("زيد القائمة ديالك باش تبدا", color = Color.White.copy(.6f))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(pls) { p ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { StartItem(p.name, Color(0xFF1C1C1C)) { if (!loading) onOpen(p) } }
                        Box(Modifier.width(52.dp)) { StartItem("✕", Color(0xFF1C1C1C)) { onDelete(p) } }
                    }
                }
            }
        }
    }
}

@Composable
fun StartItem(label: String, fill: Color, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.fillMaxWidth().height(48.dp).clip(shape).background(fill)
            .border(if (focused) 3.dp else 1.dp, if (focused) Color.White else Color.White.copy(.15f), shape)
            .onFocusChanged { focused = it.isFocused }.clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}
