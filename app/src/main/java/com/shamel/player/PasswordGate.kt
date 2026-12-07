package com.shamel.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.security.MessageDigest

private fun sha256(s: String): String =
    MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

private fun gateHash(ctx: android.content.Context): String? = try {
    ctx.assets.open("gate.txt").bufferedReader().use { it.readText() }
        .trim().lowercase().ifEmpty { null }
} catch (e: Exception) { null }

/** Shows a password screen first. Wrap the whole app: PasswordGate { App() } */
@Composable
fun PasswordGate(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val hash = remember { gateHash(ctx) }
    var unlocked by remember { mutableStateOf(hash == null) }

    if (unlocked) content()
    else GateScreen(hash!!) { unlocked = true }
}

@Composable
private fun GateScreen(hash: String, onUnlock: () -> Unit) {
    var pass by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var fails by remember { mutableStateOf(0) }
    var lockLeft by remember { mutableStateOf(0) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(300)
        try { focus.requestFocus() } catch (e: Exception) { }
    }
    // 30s countdown after 5 wrong attempts
    LaunchedEffect(lockLeft) {
        if (lockLeft > 0) { delay(1000); lockLeft -= 1 }
    }

    fun submit() {
        if (lockLeft > 0 || pass.isEmpty()) return
        if (sha256(pass) == hash) {
            onUnlock()
        } else {
            pass = ""
            fails += 1
            if (fails >= 5) { fails = 0; lockLeft = 30; error = "محاولات كثيرة" }
            else error = "كلمة السر غير صحيحة"
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(380.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("SHAMEL", color = Red, fontSize = 40.sp, fontWeight = FontWeight.Black)
            Text("أدخل كلمة السر", color = Color.White.copy(.8f), fontSize = 16.sp)

            var f by remember { mutableStateOf(false) }
            TextField(
                value = pass, onValueChange = { pass = it }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
                    .border(if (f) 2.dp else 0.dp, if (f) Color.White else Color.Transparent, RoundedCornerShape(6.dp))
                    .onFocusChanged { f = it.isFocused },
                shape = RoundedCornerShape(6.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF333333), unfocusedContainerColor = Color(0xFF333333),
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = Color.White
                )
            )

            if (lockLeft > 0) Text("انتظر $lockLeft ثانية", color = Color(0xFFFFA000), fontSize = 13.sp)
            else if (error.isNotEmpty()) Text(error, color = Color(0xFFFF6B6B), fontSize = 13.sp)

            var bf by remember { mutableStateOf(false) }
            val shape = RoundedCornerShape(6.dp)
            Box(
                Modifier.fillMaxWidth().height(46.dp)
                    .onFocusChanged { bf = it.isFocused }
                    .clip(shape)
                    .background(if (lockLeft > 0) Red.copy(.4f) else Red)
                    .border(if (bf) 3.dp else 0.dp, if (bf) Color.White else Color.Transparent, shape)
                    .clickable { submit() },
                contentAlignment = Alignment.Center
            ) { Text("دخول", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        }
    }
}
