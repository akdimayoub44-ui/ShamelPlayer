package com.shamel.player

import android.app.Activity
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// QR code of SITE_URL. If the site address changes, this must be generated again.
private val QR = listOf(
    "11111110110000011001001111111",
    "10000010000000110000101000001",
    "10111010100111110001001011101",
    "10111010110100000111101011101",
    "10111010111101000001101011101",
    "10000010010010101111001000001",
    "11111110101010101010101111111",
    "00000000010101111100000000000",
    "11110010100001100111110011101",
    "11001001010000001001011110001",
    "10111011000000101010110000110",
    "00011000000111100010011110001",
    "00001111010100010100100001100",
    "01111000011101011001001000111",
    "11101010010010101111110100111",
    "01111100010011011001110010010",
    "00111111010100000011100111010",
    "01100101110011010010100101110",
    "10111010000110010110001010100",
    "00111100001010011100001110100",
    "11011011101111011110111111100",
    "00000000101011100110100011111",
    "11111110000111001001101011010",
    "10000010010000011010100011010",
    "10111010011010111100111110110",
    "10111010110110111101010111001",
    "10111010100101001010110100101",
    "10000010101100100000110101010",
    "11111110101010101011111101010"
)

private val Yellow = Color(0xFFFFEB3B)

private fun daysText(a: Account?): String {
    if (a == null) return "Connecting..."
    val end = a.expires ?: return "Your subscription is Lifetime"
    val day = 86400000L
    val days = (end - System.currentTimeMillis() + day - 1) / day
    val what = if (a.status == "trial") "free trial" else "subscription"
    return "Your $what expires in $days days"
}

@Composable
fun WelcomeScreen(
    account: Account?,
    mac: String,
    key: String,
    note: String,
    onContinue: () -> Unit
) {
    val ctx = LocalContext.current
    val config = LocalConfiguration.current
    val wide = config.screenWidthDp > config.screenHeightDp
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(250)
        try { first.requestFocus() } catch (e: Exception) { }
    }

    val side: @Composable () -> Unit = {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painterResource(R.drawable.app_icon), null,
                Modifier.size(90.dp).clip(RoundedCornerShape(18.dp))
            )
            QrCode()
            Text("Scan QR to add playlist", color = Yellow, fontSize = 13.sp)
        }
    }

    val info: @Composable () -> Unit = {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Line(daysText(account), 18, Color.White)
            Line("Playlists can be added or managed via the app or the website.", 13, Color.White)
            Line(SITE_URL, 17, Yellow)
            Line("عنوان ماك", 14, Color.White)
            Line(mac, 20, Yellow)
            Line("مفتاح الجهاز", 14, Color.White)
            Line(key, 20, Yellow)
            if (note.isNotEmpty()) Line(note, 11, Color(0xFFFF6B6B))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                WelcomeButton("يكمل", Modifier.focusRequester(first), onContinue)
                WelcomeButton("إلغاء") { (ctx as? Activity)?.finish() }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        if (wide) Row(
            Modifier.fillMaxSize().padding(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(.35f), contentAlignment = Alignment.Center) { side() }
            Box(
                Modifier.weight(.65f).verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) { info() }
        } else Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            info()
            side()
        }
    }
}

@Composable
private fun Line(text: String, size: Int, color: Color) {
    Text(text, color = color, fontSize = size.sp, textAlign = TextAlign.Center)
}

@Composable
private fun QrCode() {
    Canvas(Modifier.size(170.dp).background(Color.White).padding(12.dp)) {
        val cell = size.width / QR.size
        QR.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                if (c == '1') drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
            }
        }
    }
}

@Composable
private fun WelcomeButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier.width(130.dp).height(44.dp)
            .onFocusChanged { f = it.isFocused }
            .clip(shape)
            .background(if (f) Red else Color(0xFF3A3A42))
            .border(if (f) 3.dp else 0.dp, if (f) Color.White else Color.Transparent, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}
