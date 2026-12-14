package com.shamel.player

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

data class PlaylistItem(val name: String, val subtitle: String = "")

private val RedA = Color(0xFFE50914)
private val RedB = Color(0xFFFF2A2A)
private val RedDeep = Color(0xFF7A0410)

@Composable
fun PlaylistsScreen(
    mac: String,
    deviceKey: String,
    note: String,
    playlists: List<PlaylistItem>,
    onAdd: () -> Unit,
    onOpen: (Int) -> Unit
) {
    val addFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(250)
        try { addFocus.requestFocus() } catch (e: Exception) { }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // everything scales with the screen height, so it fits a phone as well as a TV
        val k = (maxHeight / 560.dp).coerceIn(0.7f, 1.3f)
        RedBackground()

        Column(Modifier.fillMaxSize().padding(horizontal = (40 * k).dp, vertical = (24 * k).dp)) {
            // top: logo on the left, clock on the right
            Row(Modifier.fillMaxWidth().weight(0.27f), verticalAlignment = Alignment.CenterVertically) {
                LogoMark((64 * k).dp)
                Spacer(Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Text(
                        "SHAMEL",
                        style = TextStyle(
                            brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFBFBFBF))),
                            fontSize = (40 * k).sp, fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic, letterSpacing = 1.sp
                        )
                    )
                    Text(
                        "PLAYER", color = RedB, fontSize = (30 * k).sp, fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic, letterSpacing = 1.sp
                    )
                    Text(
                        "IPTV  •  LIVE TV  •  ON DEMAND", color = Color.White.copy(.8f),
                        fontSize = (10 * k).sp, letterSpacing = 3.sp, maxLines = 1
                    )
                }
                Spacer(Modifier.weight(1f))
                ClockBlock(k)
            }

            Spacer(Modifier.height(8.dp))

            Row(
                Modifier.fillMaxWidth().weight(0.73f),
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                // left: device card + add button
                RedCard(Modifier.weight(0.44f).fillMaxHeight()) {
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = (20 * k).dp, vertical = (16 * k).dp),
                        verticalArrangement = Arrangement.spacedBy((10 * k).dp)
                    ) {
                        DeviceRow("DEVICE ID", mac, 0, k)
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(RedA, Color.Transparent))))
                        DeviceRow("DEVICE KEY", deviceKey, 1, k)
                        if (note.isNotEmpty()) Text(note, color = Color(0xFFFF6B6B), fontSize = 11.sp, maxLines = 2)
                        Spacer(Modifier.weight(1f))
                        AddButton("Add Playlist", k, Modifier.focusRequester(addFocus), onAdd)
                    }
                }

                // right: playlists
                RedCard(Modifier.weight(0.56f).fillMaxHeight()) {
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = (20 * k).dp, vertical = (14 * k).dp),
                        verticalArrangement = Arrangement.spacedBy((12 * k).dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            LayersIcon((30 * k).dp)
                            Text("My Playlists", color = Color.White, fontSize = (20 * k).sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("›", color = Color.White, fontSize = 28.sp)
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(.12f)))

                        if (playlists.isEmpty()) {
                            Column(
                                Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("▶", color = RedB, fontSize = 34.sp)
                                Spacer(Modifier.height(12.dp))
                                Text("زيد اللائحة ديالك باش تبدا", color = Color.White.copy(.8f), fontSize = 16.sp)
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                contentPadding = PaddingValues(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                itemsIndexed(playlists) { i, p -> PlaylistTile(p, i, k) { onOpen(i) } }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RedBackground() {
    val t = rememberInfiniteTransition(label = "bg")
    val a by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(12000, easing = LinearEasing), RepeatMode.Reverse),
        label = "a"
    )
    Box(
        Modifier.fillMaxSize().background(Color(0xFF050506)).drawBehind {
            val w = size.width; val h = size.height
            drawRect(
                Brush.radialGradient(
                    listOf(Color(0x66E50914), Color.Transparent),
                    center = Offset(w * (0.05f + 0.08f * a), h * 0.05f), radius = w * 0.45f
                )
            )
            drawRect(
                Brush.radialGradient(
                    listOf(Color(0x44E50914), Color.Transparent),
                    center = Offset(w * 0.98f, h * (0.25f + 0.1f * a)), radius = w * 0.4f
                )
            )
            drawRect(
                Brush.radialGradient(
                    listOf(Color(0x55B0060F), Color.Transparent),
                    center = Offset(w * (0.3f + 0.3f * a), h * 1.02f), radius = w * 0.55f
                )
            )
        }
    )
}

@Composable
private fun RedCard(modifier: Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier.clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF1E0B0E), Color(0xFF0A0A0C))))
            .border(1.5.dp, Brush.verticalGradient(listOf(RedB, Color(0x55E50914))), shape)
    ) { content() }
}

@Composable
private fun DeviceRow(label: String, value: String, icon: Int, k: Float) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((14 * k).dp)) {
        if (icon == 0) MonitorIcon((44 * k).dp) else KeyIcon((44 * k).dp)
        Column {
            Text(label, color = Color.White.copy(.85f), fontSize = (12 * k).sp, fontWeight = FontWeight.Medium)
            Text(value, color = Color.White, fontSize = (22 * k).sp, fontWeight = FontWeight.Bold, maxLines = 1, letterSpacing = 1.sp)
        }
    }
}

@Composable
private fun ClockBlock(k: Float) {
    var now by remember { mutableStateOf(java.util.Date()) }
    LaunchedEffect(Unit) {
        while (true) { now = java.util.Date(); delay(15000) }
    }
    val tf = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.ENGLISH) }
    val df = remember { java.text.SimpleDateFormat("EEE, MMM d", java.util.Locale.ENGLISH) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        WifiIcon((30 * k).dp)
        Column(horizontalAlignment = Alignment.End) {
            Text(tf.format(now), color = Color.White, fontSize = (26 * k).sp, fontWeight = FontWeight.Bold)
            Text(df.format(now), color = Color.White.copy(.85f), fontSize = (12 * k).sp)
        }
    }
}

private fun Modifier.tilt3D(focused: Boolean, idle: Float = -8f): Modifier = composed {
    val d = LocalDensity.current.density
    val s by animateFloatAsState(
        if (focused) 1.07f else 1f, spring(dampingRatio = 0.7f, stiffness = 300f), label = "s"
    )
    val r by animateFloatAsState(
        if (focused) 0f else idle, spring(dampingRatio = 0.8f, stiffness = 250f), label = "r"
    )
    graphicsLayer {
        scaleX = s; scaleY = s
        rotationY = r
        cameraDistance = 14f * d
    }
}

@Composable
private fun AddButton(label: String, k: Float, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Box(
        modifier.fillMaxWidth().height((56 * k).dp)
            .onFocusChanged { f = it.isFocused }
            .tilt3D(f, idle = 0f)
            .shadow(if (f) 26.dp else 8.dp, shape, ambientColor = RedA, spotColor = RedA)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFFFF3B30), Color(0xFFB0060F))))
            .border(if (f) 2.dp else 1.dp, if (f) Color.White else Color.White.copy(.25f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size((28 * k).dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Text("+", color = RedA, fontSize = (22 * k).sp, fontWeight = FontWeight.Black)
            }
            Text(label, color = Color.White, fontSize = (18 * k).sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PlaylistTile(p: PlaylistItem, index: Int, k: Float, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val red = f || index == 0
    val shape = RoundedCornerShape(22.dp)
    val fill = if (red) listOf(RedB, RedDeep) else listOf(Color(0xFF2B2B30), Color(0xFF0D0D10))
    Box(
        Modifier.fillMaxWidth().height((130 * k).dp)
            .onFocusChanged { f = it.isFocused }
            .tilt3D(f, idle = 0f)
            .shadow(if (f) 24.dp else 4.dp, shape, ambientColor = RedA, spotColor = RedA)
            .clip(shape)
            .background(Brush.linearGradient(fill))
            .border(if (f) 3.dp else 1.dp, if (f) Color.White else Color.White.copy(.15f), shape)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                Modifier.size((48 * k).dp).clip(CircleShape).background(Color.Black.copy(.3f))
                    .border(1.dp, Color.White.copy(.3f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(p.name.take(1).uppercase(), color = Color.White, fontSize = (24 * k).sp, fontWeight = FontWeight.Black)
            }
            Text(
                p.name, color = Color.White, fontSize = (16 * k).sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text("▶", color = Color.White, fontSize = (18 * k).sp)
        }
    }
}

// ---- small icons drawn with Canvas ----

@Composable
private fun LogoMark(dim: Dp) {
    Canvas(Modifier.size(dim)) {
        val w = this.size.width; val h = this.size.height
        val p = Path().apply {
            moveTo(w * 0.25f, h * 0.12f)
            lineTo(w * 0.9f, h * 0.5f)
            lineTo(w * 0.25f, h * 0.88f)
            close()
        }
        drawPath(p, Brush.linearGradient(listOf(Color(0xFFFF3B30), Color(0xFF8A0610))))
        drawArc(
            Color.White.copy(.9f), 195f, 150f, false,
            topLeft = Offset(w * 0.0f, h * 0.3f), size = Size(w * 1.0f, h * 0.62f),
            style = Stroke(w * 0.05f, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun MonitorIcon(dim: Dp) {
    Canvas(Modifier.size(dim)) {
        val w = this.size.width; val h = this.size.height; val sw = w * 0.08f
        drawRoundRect(
            RedB, Offset(w * 0.05f, h * 0.1f), Size(w * 0.9f, h * 0.6f),
            CornerRadius(w * 0.08f), style = Stroke(sw)
        )
        drawLine(RedB, Offset(w * 0.5f, h * 0.7f), Offset(w * 0.5f, h * 0.88f), sw)
        drawLine(RedB, Offset(w * 0.28f, h * 0.9f), Offset(w * 0.72f, h * 0.9f), sw, StrokeCap.Round)
    }
}

@Composable
private fun KeyIcon(dim: Dp) {
    Canvas(Modifier.size(dim)) {
        val w = this.size.width; val h = this.size.height; val sw = w * 0.09f
        drawCircle(RedB, radius = w * 0.2f, center = Offset(w * 0.3f, h * 0.35f), style = Stroke(sw))
        drawLine(RedB, Offset(w * 0.42f, h * 0.48f), Offset(w * 0.88f, h * 0.92f), sw, StrokeCap.Round)
        drawLine(RedB, Offset(w * 0.7f, h * 0.74f), Offset(w * 0.82f, h * 0.62f), sw, StrokeCap.Round)
    }
}

@Composable
private fun LayersIcon(dim: Dp) {
    Canvas(Modifier.size(dim)) {
        val w = this.size.width; val h = this.size.height
        for (i in 0..2) {
            val y = h * (0.3f + 0.2f * i)
            val d = Path().apply {
                moveTo(w * 0.5f, y - h * 0.18f)
                lineTo(w * 0.95f, y)
                lineTo(w * 0.5f, y + h * 0.18f)
                lineTo(w * 0.05f, y)
                close()
            }
            if (i == 0) drawPath(d, RedB) else drawPath(d, RedB, style = Stroke(w * 0.07f))
        }
    }
}

@Composable
private fun WifiIcon(dim: Dp) {
    Canvas(Modifier.size(dim)) {
        val w = this.size.width; val h = this.size.height
        val cx = w * 0.5f; val cy = h * 0.85f
        for (r in listOf(0.95f, 0.65f, 0.35f)) {
            val rad = w * 0.5f * r
            drawArc(
                Color.White, 225f, 90f, false,
                topLeft = Offset(cx - rad, cy - rad), size = Size(rad * 2, rad * 2),
                style = Stroke(w * 0.08f, cap = StrokeCap.Round)
            )
        }
        drawCircle(Color.White, radius = w * 0.07f, center = Offset(cx, cy))
    }
}
