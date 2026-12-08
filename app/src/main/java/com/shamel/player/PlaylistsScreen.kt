package com.shamel.player

import androidx.compose.animation.core.*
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

data class PlaylistItem(val name: String, val subtitle: String = "")

private val accents = listOf(
    Color(0xFFE50914) to Color(0xFF7A0410),
    Color(0xFF3B5BFF) to Color(0xFF1B2A8A),
    Color(0xFF00B894) to Color(0xFF006B57),
    Color(0xFFFF9F1C) to Color(0xFF9A5400),
    Color(0xFFA855F7) to Color(0xFF5B1D96)
)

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

    Box(Modifier.fillMaxSize()) {
        AnimatedBackground()

        Row(
            Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 36.dp),
            horizontalArrangement = Arrangement.spacedBy(40.dp)
        ) {

            Column(
                Modifier.weight(0.42f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                Text(
                    "SHAMEL",
                    style = TextStyle(
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFFFF4B4B), Color(0xFFE50914), Color(0xFFFF8A5B))
                        ),
                        fontSize = 44.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp
                    )
                )
                Text(
                    "PLAYER", color = Color.White.copy(.7f), fontSize = 14.sp,
                    fontWeight = FontWeight.Medium, letterSpacing = 8.sp
                )

                Spacer(Modifier.height(10.dp))

                Glass(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "DEVICE ID  ·  MAC ADDRESS", color = Color.White.copy(.55f),
                            fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Medium
                        )
                        Text(
                            mac, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace, letterSpacing = 2.sp
                        )
                        Text(
                            "DEVICE KEY", color = Color.White.copy(.55f),
                            fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Medium
                        )
                        Text(
                            deviceKey, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace, letterSpacing = 2.sp
                        )
                        if (note.isNotEmpty()) Text(note, color = Color(0xFFFF6B6B), fontSize = 11.sp)
                    }
                }

                AddButton("+  Add playlist", Modifier.focusRequester(addFocus), onAdd)
            }

            Glass(Modifier.weight(0.58f).fillMaxHeight(), radius = 28) {
                Column(
                    Modifier.fillMaxSize().padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("My Playlists", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)

                    if (playlists.isEmpty()) {
                        Column(
                            Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                Modifier.size(84.dp).clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(Color(0x33E50914), Color(0x11FFFFFF))))
                                    .border(1.dp, Color.White.copy(.15f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) { Text("▶", color = Color.White.copy(.85f), fontSize = 30.sp) }
                            Spacer(Modifier.height(16.dp))
                            Text("زيد اللائحة ديالك باش تبدا", color = Color.White.copy(.8f), fontSize = 16.sp)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            itemsIndexed(playlists) { i, p -> PlaylistCard(p, i) { onOpen(i) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedBackground() {
    val t = rememberInfiniteTransition(label = "bg")
    val a by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse),
        label = "a"
    )
    Box(
        Modifier.fillMaxSize().background(Color(0xFF07070B)).drawBehind {
            val w = size.width; val h = size.height
            drawRect(
                Brush.radialGradient(
                    listOf(Color(0x55E50914), Color.Transparent),
                    center = Offset(w * (0.15f + 0.25f * a), h * (0.2f + 0.2f * a)), radius = w * 0.45f
                )
            )
            drawRect(
                Brush.radialGradient(
                    listOf(Color(0x442B3BFF), Color.Transparent),
                    center = Offset(w * (0.85f - 0.25f * a), h * (0.85f - 0.2f * a)), radius = w * 0.5f
                )
            )
        }
    )
}

@Composable
private fun Glass(modifier: Modifier = Modifier, radius: Int = 18, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(radius.dp)
    Box(
        modifier.clip(shape)
            .background(Brush.linearGradient(listOf(Color.White.copy(.09f), Color.White.copy(.03f))))
            .border(1.dp, Color.White.copy(.12f), shape)
    ) { content() }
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
private fun AddButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.fillMaxWidth().height(64.dp)
            .onFocusChanged { f = it.isFocused }
            .tilt3D(f, idle = 0f)
            .shadow(
                if (f) 26.dp else 6.dp, shape,
                ambientColor = Color(0xFFE50914), spotColor = Color(0xFFE50914)
            )
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xFFFF3B30), Color(0xFFB0060F))))
            .border(if (f) 2.dp else 1.dp, if (f) Color.White else Color.White.copy(.18f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun PlaylistCard(p: PlaylistItem, index: Int, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val (c1, c2) = accents[index % accents.size]
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier.fillMaxWidth().height(120.dp)
            .onFocusChanged { f = it.isFocused }
            .tilt3D(f)
            .shadow(if (f) 24.dp else 4.dp, shape, ambientColor = c1, spotColor = c1)
            .clip(shape)
            .background(Brush.linearGradient(listOf(c1.copy(.85f), c2)))
            .border(if (f) 3.dp else 1.dp, if (f) Color.White else Color.White.copy(.15f), shape)
            .clickable(onClick = onClick)
            .padding(18.dp)
    ) {
        Row(
            Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(Color.Black.copy(.25f)),
                contentAlignment = Alignment.Center
            ) {
                Text(p.name.take(1).uppercase(), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    p.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (p.subtitle.isNotEmpty())
                    Text(
                        p.subtitle, color = Color.White.copy(.75f), fontSize = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
            }
            Text("▶", color = Color.White.copy(if (f) 1f else .6f), fontSize = 18.sp)
        }
    }
}
