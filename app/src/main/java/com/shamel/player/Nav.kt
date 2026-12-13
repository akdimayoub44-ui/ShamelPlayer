package com.shamel.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val navItems = listOf(
    "home" to "Home", "live" to "Live", "movie" to "Movies", "series" to "Series",
    "search" to "Search", "fav" to "My List", "pl" to "Lists"
)

/** Side menu with thin line icons, always on the left. */
@Composable
fun SideNav(selected: String, onPick: (String) -> Unit) {
    Column(
        Modifier.fillMaxHeight().width(SIDEBAR_W.dp)
            .background(Color(0xF2090910))
            .verticalScroll(rememberScrollState())
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "S", Modifier.size(34.dp).background(Red, CircleShape).wrapContentSize(Alignment.Center),
            fontSize = 18.sp, fontWeight = FontWeight.Black, color = Color.White
        )
        Spacer(Modifier.height(10.dp))
        navItems.forEach { (id, label) ->
            var focused by remember { mutableStateOf(false) }
            val on = selected == id
            val shape = RoundedCornerShape(14.dp)
            val ink = if (focused || on) Color.White else Color.White.copy(alpha = .6f)
            Box(Modifier.width(SIDEBAR_W.dp), contentAlignment = Alignment.CenterStart) {
                if (on) Box(Modifier.size(3.dp, 26.dp).background(Red, RoundedCornerShape(2.dp)))
                Column(
                    Modifier.align(Alignment.Center).width(58.dp)
                        .onFocusChanged { focused = it.isFocused }
                        .clip(shape)
                        .background(if (focused) Red else Color.Transparent)
                        .border(if (focused) 2.dp else 0.dp, if (focused) Color.White else Color.Transparent, shape)
                        .clickable { onPick(id) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    NavIcon(id, ink, 24.dp)
                    Text(label, fontSize = 10.sp, maxLines = 1, color = ink, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}

private fun poly(k: Float, shut: Boolean, vararg pts: Float): Path = Path().apply {
    moveTo(pts[0] * k, pts[1] * k)
    var i = 2
    while (i < pts.size) { lineTo(pts[i] * k, pts[i + 1] * k); i += 2 }
    if (shut) close()
}

/** Thin white line icons drawn by code, so no icon library is needed. */
@Composable
fun NavIcon(id: String, color: Color, dp: Dp) {
    Canvas(Modifier.size(dp)) {
        val k = this.size.minDimension / 24f
        val w = 2f * k
        val st = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun at(x: Float, y: Float) = Offset(x * k, y * k)
        when (id) {
            "home" -> {
                drawPath(poly(k, false, 3f, 11f, 12f, 3f, 21f, 11f), color, style = st)
                drawPath(poly(k, false, 5f, 9.5f, 5f, 20f, 10f, 20f, 10f, 14f, 14f, 14f, 14f, 20f, 19f, 20f, 19f, 9.5f), color, style = st)
            }
            "live" -> {
                drawCircle(color, radius = 2f * k, center = at(12f, 12f))
                for (r in listOf(5.5f, 9f)) {
                    val s = Size(2f * r * k, 2f * r * k)
                    drawArc(color, -40f, 80f, false, at(12f - r, 12f - r), s, style = st)
                    drawArc(color, 140f, 80f, false, at(12f - r, 12f - r), s, style = st)
                }
            }
            "movie" -> {
                drawRoundRect(color, at(3f, 5f), Size(18f * k, 14f * k), CornerRadius(2.5f * k), style = st)
                drawPath(poly(k, true, 10f, 9.3f, 15f, 12f, 10f, 14.7f), color, style = st)
            }
            "series" -> {
                drawRoundRect(color, at(3f, 7f), Size(18f * k, 12f * k), CornerRadius(2.5f * k), style = st)
                drawPath(poly(k, false, 8f, 3f, 12f, 7f, 16f, 3f), color, style = st)
            }
            "search" -> {
                drawCircle(color, radius = 6.5f * k, center = at(10.5f, 10.5f), style = st)
                drawLine(color, at(15.3f, 15.3f), at(20.5f, 20.5f), strokeWidth = w, cap = StrokeCap.Round)
            }
            "fav" -> drawPath(poly(k, true, 6f, 3f, 18f, 3f, 18f, 21f, 12f, 16.5f, 6f, 21f), color, style = st)
            else -> {
                for (y in listOf(6f, 12f, 18f)) {
                    drawLine(color, at(9f, y), at(20f, y), strokeWidth = w, cap = StrokeCap.Round)
                    drawCircle(color, radius = 1.3f * k, center = at(4.5f, y))
                }
            }
        }
    }
}
