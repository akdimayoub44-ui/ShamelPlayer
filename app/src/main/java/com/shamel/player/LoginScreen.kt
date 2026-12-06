package com.shamel.player

import android.content.SharedPreferences
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class XtreamAccount(val server: String, val user: String, val pass: String)

data class XtreamInfo(
    val status: String,
    val expires: String,
    val maxConnections: String,
    val activeConnections: String
)

object Xtream {

    fun normalizeServer(raw: String): String {
        var s = raw.trim()
        if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) s = "http://$s"
        return try {
            val u = URL(s)
            val port = if (u.port != -1) ":${u.port}" else ""
            "${u.protocol}://${u.host}$port"
        } catch (e: Exception) { s.trimEnd('/') }
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.setRequestProperty("User-Agent", "Shamel/1.0")
        try {
            if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")

    private fun api(acc: XtreamAccount, action: String? = null): String {
        val a = if (action != null) "&action=$action" else ""
        return "${acc.server}/player_api.php?username=${enc(acc.user)}&password=${enc(acc.pass)}$a"
    }

    suspend fun login(acc: XtreamAccount): Result<XtreamInfo> = withContext(Dispatchers.IO) {
        try {
            val json = JSONObject(get(api(acc)))
            val ui = json.optJSONObject("user_info")
                ?: return@withContext Result.failure(Exception("Invalid server response"))
            if (ui.optString("auth") != "1")
                return@withContext Result.failure(Exception("Wrong username or password"))
            val status = ui.optString("status", "Active")
            if (!status.equals("Active", true))
                return@withContext Result.failure(Exception("Account is $status"))
            val exp = ui.optString("exp_date", "")
            val expText = exp.toLongOrNull()
                ?.let { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(it * 1000)) } ?: "Unlimited"
            Result.success(
                XtreamInfo(status, expText, ui.optString("max_connections", "?"), ui.optString("active_cons", "0"))
            )
        } catch (e: java.net.UnknownHostException) {
            Result.failure(Exception("Server not found, check the address"))
        } catch (e: java.net.SocketTimeoutException) {
            Result.failure(Exception("Server timed out"))
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Connection failed"))
        }
    }

    suspend fun list(acc: XtreamAccount, action: String): JSONArray = withContext(Dispatchers.IO) {
        JSONArray(get(api(acc, action)))
    }

    fun liveUrl(a: XtreamAccount, streamId: Int, ext: String = "m3u8") =
        "${a.server}/live/${a.user}/${a.pass}/$streamId.$ext"

    fun movieUrl(a: XtreamAccount, streamId: Int, ext: String = "mp4") =
        "${a.server}/movie/${a.user}/${a.pass}/$streamId.$ext"

    fun episodeUrl(a: XtreamAccount, episodeId: Int, ext: String = "mp4") =
        "${a.server}/series/${a.user}/${a.pass}/$episodeId.$ext"
}

fun loadAccount(sp: SharedPreferences): XtreamAccount? {
    val s = sp.getString("x_server", null) ?: return null
    val u = sp.getString("x_user", null) ?: return null
    val p = sp.getString("x_pass", null) ?: return null
    return XtreamAccount(s, u, p)
}

fun saveAccount(sp: SharedPreferences, a: XtreamAccount?) {
    sp.edit().apply {
        if (a == null) { remove("x_server"); remove("x_user"); remove("x_pass") }
        else { putString("x_server", a.server); putString("x_user", a.user); putString("x_pass", a.pass) }
    }.apply()
}

@Composable
fun XtreamLogin(
    sp: SharedPreferences,
    posters: List<String> = emptyList(),
    onLoggedIn: (XtreamAccount, XtreamInfo) -> Unit
) {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val saved = remember { loadAccount(sp) }

    LoginScreen(
        posters = posters,
        initialServer = saved?.server ?: "",
        initialUser = saved?.user ?: "",
        error = error, loading = loading,
        onSignIn = { server, user, pass, remember ->
            val acc = XtreamAccount(Xtream.normalizeServer(server), user.trim(), pass)
            loading = true; error = null
            scope.launch {
                Xtream.login(acc)
                    .onSuccess { info ->
                        saveAccount(sp, if (remember) acc else null)
                        loading = false
                        onLoggedIn(acc, info)
                    }
                    .onFailure { e -> loading = false; error = e.message }
            }
        }
    )
}

@Composable
fun LoginScreen(
    posters: List<String>,
    initialServer: String = "",
    initialUser: String = "",
    error: String? = null,
    loading: Boolean = false,
    onSignIn: (server: String, user: String, pass: String, remember: Boolean) -> Unit
) {
    var server by remember { mutableStateOf(initialServer) }
    var user by remember { mutableStateOf(initialUser) }
    var pass by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var remember by remember { mutableStateOf(true) }
    val focus = LocalFocusManager.current
    val submit = {
        if (!loading && server.isNotBlank() && user.isNotBlank() && pass.isNotBlank())
            onSignIn(server, user, pass, remember)
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        PosterWall(posters)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(.55f)))

        Text(
            "SHAMEL", Modifier.align(Alignment.TopStart).padding(28.dp),
            fontSize = 26.sp, fontWeight = FontWeight.Black, color = Red
        )

        Column(
            Modifier.align(Alignment.Center).width(400.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(.78f))
                .padding(horizontal = 40.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Sign In", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)

            LoginField(
                server, { server = it }, "Server URL  (http://host:port)",
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                actions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) })
            )

            LoginField(
                user, { user = it }, "Username",
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                actions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) })
            )

            LoginField(
                pass, { pass = it }, "Password",
                visual = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                actions = KeyboardActions(onDone = { submit() }),
                trailing = { FocusText(if (show) "HIDE" else "SHOW") { show = !show } }
            )

            if (error != null) Text(error, color = Color(0xFFFFA000), fontSize = 13.sp)

            FocusButton(if (loading) "Connecting…" else "Sign In", enabled = !loading, onClick = submit)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = remember, onCheckedChange = { remember = it },
                    colors = CheckboxDefaults.colors(
                        checkedColor = Color(0xFF8C8C8C), uncheckedColor = Color(0xFF8C8C8C)
                    )
                )
                Text("Remember me", color = Color(0xFFB3B3B3), fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun PosterWall(posters: List<String>) {
    if (posters.isEmpty()) return
    val ctx = LocalContext.current
    val list = remember(posters) { generateSequence { posters }.take(6).flatten().toList() }
    LazyVerticalGrid(
        columns = GridCells.Fixed(8),
        modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = -12f; scaleX = 1.5f; scaleY = 1.5f },
        userScrollEnabled = false,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(list) { url ->
            AsyncImage(
                ImageRequest.Builder(ctx).data(url).size(200, 300).crossfade(false).build(), null,
                Modifier.aspectRatio(2f / 3f).clip(RoundedCornerShape(4.dp)),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
private fun LoginField(
    value: String, onChange: (String) -> Unit, placeholder: String,
    visual: VisualTransformation = VisualTransformation.None,
    keyboard: KeyboardOptions, actions: KeyboardActions,
    trailing: (@Composable () -> Unit)? = null
) {
    var focused by remember { mutableStateOf(false) }
    TextField(
        value = value, onValueChange = onChange, singleLine = true,
        placeholder = { Text(placeholder, color = Color(0xFF8C8C8C), fontSize = 14.sp) },
        visualTransformation = visual, keyboardOptions = keyboard, keyboardActions = actions,
        trailingIcon = trailing,
        modifier = Modifier.fillMaxWidth()
            .border(
                if (focused) 2.dp else 0.dp,
                if (focused) Color.White else Color.Transparent,
                RoundedCornerShape(4.dp)
            )
            .onFocusChanged { focused = it.isFocused },
        shape = RoundedCornerShape(4.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color(0xFF333333), unfocusedContainerColor = Color(0xFF333333),
            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            cursorColor = Color.White
        )
    )
}

@Composable
private fun FocusButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(4.dp)
    Box(
        Modifier.fillMaxWidth().height(44.dp).clip(shape)
            .background(if (enabled) Red else Red.copy(.5f))
            .border(if (f) 3.dp else 0.dp, if (f) Color.White else Color.Transparent, shape)
            .clickable(enabled = enabled, onClick = onClick).onFocusChanged { f = it.isFocused },
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}

@Composable
private fun FocusText(label: String, onClick: () -> Unit) {
    var f by remember { mutableStateOf(false) }
    Text(
        label, fontSize = 13.sp, fontWeight = FontWeight.Medium,
        color = if (f) Color.Black else Color.White,
        modifier = Modifier.clip(RoundedCornerShape(3.dp))
            .background(if (f) Color.White else Color.Transparent)
            .clickable(onClick = onClick).onFocusChanged { f = it.isFocused }
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}
