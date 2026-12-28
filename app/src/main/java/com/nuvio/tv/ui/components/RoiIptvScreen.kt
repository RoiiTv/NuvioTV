package com.nuvio.tv.ui.components

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.qr.QrCodeGenerator
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.*
import java.util.concurrent.TimeUnit

data class RoiIptvChannel(val name: String, val url: String, val logo: String? = null, val group: String = "عام")

private val BgTop = Color(0xFF141021)
private val BgBot = Color(0xFF0A090F)
private val CardBg = Color(0xFF1A1628)
private val Violet = Color(0xFF8E52C4)
private val Ring = Color(0xFFA975DB)
private val Lav = Color(0xFFEDE6F9)
private val Muted = Color(0xFFB3ADC2)
private val BorderSub = Color(0xFF2D2742)

private const val PREFS = "roi_iptv_prefs"
private const val K_URL = "m3u_url"
private const val K_MODE = "mode"
private const val K_HOST = "xtream_host"
private const val K_USER = "xtream_user"
private const val K_PASS = "xtream_pass"
private const val K_CACHE = "m3u_cache"
private const val DEF_SB = "https://sxkxcxaxlotkuqysndll.supabase.co"
private const val PORTAL = "https://d7oomqqwweerrrr-sudo.github.io/NuvioTV/iptv.html"

private fun sbUrl(): String {
    val r = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    return if (r.startsWith("http://") || r.startsWith("https://")) r else DEF_SB
}
private fun sbKey(): String = BuildConfig.SUPABASE_ANON_KEY.trim()

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun RoiIptvScreen(onPlayChannel: (String, String, String?) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val prefs = remember(ctx) { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()

    var savedUrl by remember { mutableStateOf(prefs.getString(K_URL, "").orEmpty()) }
    var setupMode by remember { mutableStateOf("qr") }
    var m3uInput by remember { mutableStateOf(savedUrl) }
    var xHost by remember { mutableStateOf(prefs.getString(K_HOST, "").orEmpty()) }
    var xUser by remember { mutableStateOf(prefs.getString(K_USER, "").orEmpty()) }
    var xPass by remember { mutableStateOf(prefs.getString(K_PASS, "").orEmpty()) }

    var channels by remember { mutableStateOf<List<RoiIptvChannel>>(emptyList()) }
    var group by remember { mutableStateOf("الكل") }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var showSetup by remember { mutableStateOf(savedUrl.isBlank()) }

    var qrNonce by remember { mutableIntStateOf(0) }
    var qrCode by remember { mutableStateOf<String?>(null) }
    var qrBmp by remember { mutableStateOf<Bitmap?>(null) }
    var qrStatus by remember { mutableStateOf("جاري تجهيز الباركود...") }
    var qrErr by remember { mutableStateOf<String?>(null) }

    fun load(url: String) {
        val u = url.trim()
        if (u.isBlank()) { err = "الرابط غير صالح."; return }
        loading = true; err = null
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val xt = parseXtreamParams(u)
                    val (list, cacheRaw) = if (xt != null) {
                        val apiRes = runCatching { fetchXtreamApi(xt.first, xt.second, xt.third) }
                        val apiList = apiRes.getOrNull()
                        if (!apiList.isNullOrEmpty()) {
                            apiList to toM3uCache(apiList)
                        } else {
                            val apiErr = apiRes.exceptionOrNull()?.message ?: "فارغ"
                            val fallback = runCatching { fetchText(u) }
                            val raw = fallback.getOrNull()
                            if (raw.isNullOrBlank()) {
                                val m3uErr = fallback.exceptionOrNull()?.message ?: "فشل"
                                error("API: $apiErr | M3U: $m3uErr")
                            }
                            parseM3u(raw) to raw
                        }
                    } else {
                        val raw = fetchText(u)
                        parseM3u(raw) to raw
                    }
                    if (list.isEmpty()) error("القائمة فارغة أو الرابط غير صالح.")
                    prefs.edit().putString(K_URL, u).putString(K_CACHE, cacheRaw.take(400_000)).apply()
                    list
                }
            }
            loading = false
            res.onSuccess { list ->
                savedUrl = u; m3uInput = u; channels = list; group = "الكل"; showSetup = false; qrErr = null
            }.onFailure { e ->
                val m = e.message ?: "تعذّر تحميل القائمة."; err = m; qrErr = m
            }
        }
    }

    LaunchedEffect(Unit) {
        prefs.getString(K_CACHE, null)?.takeIf { it.isNotBlank() }?.let { cached ->
            val p = withContext(Dispatchers.Default) { parseM3u(cached) }
            if (p.isNotEmpty()) { channels = p; showSetup = false }
        }
        if (savedUrl.isNotBlank() && channels.isEmpty()) load(savedUrl)
    }

    LaunchedEffect(showSetup, setupMode, qrNonce) {
        if (!showSetup || setupMode != "qr") return@LaunchedEffect
        qrCode = null; qrBmp = null; qrErr = null; qrStatus = "جاري تجهيز الباركود..."
        val key = sbKey()
        if (key.isBlank()) { qrErr = "مفتاح Supabase غير مضبوط."; return@LaunchedEffect }
        val created = withContext(Dispatchers.IO) { runCatching { createQr(sbUrl(), key) } }
        val code = created.getOrNull()
        if (code.isNullOrBlank()) { qrErr = created.exceptionOrNull()?.message ?: "تعذّر إنشاء الباركود."; return@LaunchedEffect }
        val link = "$PORTAL?code=${withContext(Dispatchers.Default) { URLEncoder.encode(code, "UTF-8") }}"
        qrBmp = withContext(Dispatchers.Default) { runCatching { QrCodeGenerator.generate(link, 512, 2) }.getOrNull() }
        qrCode = code
        qrStatus = "امسح الباركود بجوالك لإضافة القائمة"
        repeat(200) {
            delay(3000)
            val polled = withContext(Dispatchers.IO) { runCatching { pollQr(sbUrl(), key, code) }.getOrNull() }
            if (!polled.isNullOrBlank()) { qrStatus = "تم استلام القائمة! جاري التحميل..."; load(polled); return@LaunchedEffect }
        }
        qrStatus = "انتهت صلاحية الرمز، اضغط تجديد الباركود."
    }

    BackHandler { if (showSetup && channels.isNotEmpty()) showSetup = false else onClose() }

    val groups = remember(channels) { listOf("الكل") + channels.map { it.group }.filter { it.isNotBlank() }.distinct().sorted() }
    val filtered = remember(channels, group, query) {
        val q = query.trim().lowercase()
        channels.filter { (group == "الكل" || it.group == group) && (q.isEmpty() || it.name.lowercase().contains(q) || it.group.lowercase().contains(q)) }
    }

    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(BgTop, BgBot))).padding(horizontal = 36.dp, vertical = 22.dp)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BrandWordmark()
                    Column {
                        Text("القنوات المباشرة", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(if (channels.isNotEmpty()) "${filtered.size} قناة" else "ربط بالباركود أو الإدخال اليدوي", color = Muted, fontSize = 13.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (savedUrl.isNotBlank() && !showSetup) PillBtn(if (loading) "جاري التحديث..." else "تحديث", false) { if (!loading) load(savedUrl) }
                    PillBtn(if (showSetup && channels.isNotEmpty()) "إلغاء" else "تغيير القائمة", showSetup) { showSetup = !(showSetup && channels.isNotEmpty()) }
                    PillBtn("رجوع", false, onClose)
                }
            }

            Spacer(Modifier.height(18.dp))

            if (showSetup) {
                SetupPanel(
                    mode = setupMode, onMode = { setupMode = it; err = null; qrErr = null },
                    qrCode = qrCode, qrBmp = qrBmp, qrStatus = qrStatus, qrErr = qrErr, onRefresh = { qrNonce++ },
                    m3u = m3uInput, onM3u = { m3uInput = it },
                    host = xHost, onHost = { xHost = it }, user = xUser, onUser = { xUser = it }, pass = xPass, onPass = { xPass = it },
                    loading = loading, err = err,
                    onSave = {
                        prefs.edit().putString(K_MODE, setupMode).putString(K_HOST, xHost.trim()).putString(K_USER, xUser.trim()).putString(K_PASS, xPass).apply()
                        val target = if (setupMode == "xtream") xtreamUrl(xHost, xUser, xPass) else m3uInput.trim()
                        if (target.isBlank()) err = "أكمل بيانات القائمة أولاً." else load(target)
                    },
                    onClear = if (savedUrl.isNotBlank()) ({
                        prefs.edit().clear().apply(); savedUrl = ""; m3uInput = ""; channels = emptyList(); err = null; qrErr = null; qrNonce++
                    }) else null
                )
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RoiInput(query, { query = it }, "ابحث عن قناة...", Modifier.width(260.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(groups) { g -> PillBtn(g, group == g) { group = g } }
                    }
                }
                Spacer(Modifier.height(16.dp))
                err?.takeIf { it.isNotBlank() }?.let { Text(it, color = Color(0xFFFF6E6E), fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp)) }
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(if (loading) "جاري تحميل القنوات..." else "لا توجد قنوات مطابقة للبحث", color = Muted, fontSize = 16.sp)
                    }
                } else {
                    LazyVerticalGrid(GridCells.Adaptive(190.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(filtered) { ch -> ChannelCard(ch) { onPlayChannel(ch.url, ch.name, ch.logo) } }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SetupPanel(
    mode: String, onMode: (String) -> Unit,
    qrCode: String?, qrBmp: Bitmap?, qrStatus: String, qrErr: String?, onRefresh: () -> Unit,
    m3u: String, onM3u: (String) -> Unit,
    host: String, onHost: (String) -> Unit, user: String, onUser: (String) -> Unit, pass: String, onPass: (String) -> Unit,
    loading: Boolean, err: String?, onSave: () -> Unit, onClear: (() -> Unit)?
) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CardBg).border(1.dp, BorderSub, RoundedCornerShape(18.dp)).padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillBtn("الباركود (QR)", mode == "qr") { onMode("qr") }
            PillBtn("يدوي: رابط M3U", mode == "m3u") { onMode("m3u") }
            PillBtn("يدوي: Xtream Codes", mode == "xtream") { onMode("xtream") }
        }
        if (mode == "qr") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Box(Modifier.size(210.dp).clip(RoundedCornerShape(16.dp)).background(if (qrBmp != null) Color.White else Color(0xFF231D38)).border(1.5.dp, Ring.copy(0.55f), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                    if (qrBmp != null) Image(qrBmp.asImageBitmap(), "QR", Modifier.fillMaxSize().padding(10.dp), contentScale = ContentScale.Fit)
                    else Text(if (!qrErr.isNullOrBlank()) "تعذّر التوليد" else "جاري التحضير...", color = Lav, fontSize = 14.sp, textAlign = TextAlign.Center)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ربط قائمة IPTV بالباركود", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("1. وجّه كاميرا جوالك نحو الباركود.\n2. أدخل رابط M3U أو بيانات Xtream.\n3. اضغط إرسال وستظهر القنوات تلقائيًا.", color = Lav, fontSize = 14.sp, lineHeight = 22.sp)
                    qrCode?.let { Text("الرمز: $it", color = Ring, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                    Text(if (loading) "جاري تحميل القنوات..." else qrStatus, color = Muted, fontSize = 13.sp)
                    qrErr?.takeIf { it.isNotBlank() }?.let { Text(it, color = Color(0xFFFF6E6E), fontSize = 13.sp) }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PillBtn("تجديد الباركود", true, onRefresh)
                        if (onClear != null) PillBtn("مسح القائمة", false, onClear)
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (mode == "m3u") "إضافة رابط M3U يدوياً" else "إضافة بيانات Xtream Codes يدوياً", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                if (mode == "m3u") {
                    RoiInput(m3u, onM3u, "https://example.com/playlist.m3u", Modifier.fillMaxWidth())
                } else {
                    RoiInput(host, onHost, "رابط السيرفر (http://server.com:8080)", Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RoiInput(user, onUser, "اسم المستخدم", Modifier.weight(1f))
                        RoiInput(pass, onPass, "كلمة المرور", Modifier.weight(1f), isPwd = true)
                    }
                }
                err?.takeIf { it.isNotBlank() }?.let { Text(it, color = Color(0xFFFF6E6E), fontSize = 13.sp) }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PillBtn(if (loading) "جاري التحميل..." else "حفظ وتشغيل القائمة", true) { if (!loading) onSave() }
                    if (onClear != null) PillBtn("مسح القائمة", false, onClear)
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ChannelCard(ch: RoiIptvChannel, onClick: () -> Unit) {
    val sh = RoundedCornerShape(14.dp)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(sh),
        colors = ClickableSurfaceDefaults.colors(containerColor = CardBg, focusedContainerColor = Color(0xFF261E3C), contentColor = Lav, focusedContentColor = Color.White),
        border = ClickableSurfaceDefaults.border(border = Border(BorderStroke(1.dp, BorderSub), shape = sh), focusedBorder = Border(BorderStroke(2.dp, Ring), shape = sh)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f)
    ) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().height(82.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF110E1B)), contentAlignment = Alignment.Center) {
                if (!ch.logo.isNullOrBlank()) AsyncImage(ch.logo, ch.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(10.dp))
                else Text(ch.name.take(2).uppercase(), color = Lav, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Text(ch.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(ch.group, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PillBtn(label: String, active: Boolean, onClick: () -> Unit) {
    val sh = RoundedCornerShape(10.dp)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(sh),
        colors = ClickableSurfaceDefaults.colors(containerColor = if (active) Violet.copy(0.55f) else Color(0xFF1E192E), focusedContainerColor = Violet, contentColor = if (active) Color.White else Lav, focusedContentColor = Color.White),
        border = ClickableSurfaceDefaults.border(border = Border(BorderStroke(1.dp, BorderSub), shape = sh), focusedBorder = Border(BorderStroke(2.dp, Ring), shape = sh)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f)
    ) {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 9.dp), contentAlignment = Alignment.Center) {
            Text(label, fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RoiInput(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, isPwd: Boolean = false) {
    var f by remember { mutableStateOf(false) }
    val bd by animateColorAsState(if (f) Ring else BorderSub, tween(140), label = "ib")
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF120F1D)).border(1.5.dp, bd, RoundedCornerShape(10.dp)).onFocusChanged { f = it.isFocused }.padding(horizontal = 14.dp, vertical = 10.dp)) {
        if (value.isEmpty()) Text(hint, color = Muted.copy(0.65f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicTextField(value, onChange, singleLine = true, cursorBrush = SolidColor(Ring), visualTransformation = if (isPwd) PasswordVisualTransformation() else VisualTransformation.None, keyboardOptions = if (isPwd) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default, textStyle = TextStyle(color = Color.White, fontSize = 13.sp), modifier = Modifier.fillMaxWidth())
    }
}

private val RoiDohDns: Dns = object : Dns {
    override fun lookup(hostname: String): List<InetAddress> = try {
        Dns.SYSTEM.lookup(hostname).sortedBy { if (it is Inet4Address) 0 else 1 }
    } catch (e: UnknownHostException) {
        resolveDoh(hostname) ?: throw e
    }
}

private fun resolveDoh(host: String): List<InetAddress>? = runCatching {
    val c = (URL("https://1.1.1.1/dns-query?name=${URLEncoder.encode(host, "UTF-8")}&type=A").openConnection() as HttpURLConnection).apply {
        connectTimeout = 8_000; readTimeout = 8_000; setRequestProperty("Accept", "application/dns-json")
    }
    try {
        if (c.responseCode !in 200..299) return null
        val ans = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optJSONArray("Answer") ?: return null
        buildList {
            for (i in 0 until ans.length()) {
                val o = ans.optJSONObject(i) ?: continue
                if (o.optInt("type") == 1) o.optString("data").trim().takeIf { it.isNotBlank() }?.let { add(InetAddress.getByName(it)) }
            }
        }.takeIf { it.isNotEmpty() }
    } finally { c.disconnect() }
}.getOrNull()

private val Http by lazy { OkHttpClient.Builder().dns(RoiDohDns).followRedirects(true).followSslRedirects(true).connectTimeout(15, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS).build() }
private val JsonType = "application/json; charset=utf-8".toMediaType()

private fun rpc(base: String, key: String, name: String, body: String): String {
    val req = Request.Builder().url("$base/rest/v1/rpc/$name").post(body.toRequestBody(JsonType))
        .header("apikey", key).header("Authorization", "Bearer $key").header("Accept", "application/json").build()
    Http.newCall(req).execute().use { r ->
        val t = r.body?.string().orEmpty()
        if (!r.isSuccessful) error("HTTP ${r.code}: ${t.take(180)}")
        return t.trim()
    }
}

private fun createQr(base: String, key: String): String {
    val raw = rpc(base, key, "roi_create_iptv_qr", "{}")
    if (raw.isBlank()) error("لم يرجع السيرفر رمز الجلسة.")
    fun pick(o: JSONObject) = listOf("code", "token", "session_code", "qr_code", "id").firstNotNullOfOrNull { o.optString(it).takeIf { v -> v.isNotBlank() } }
    return when {
        raw.startsWith("\"") -> raw.trim('"')
        raw.startsWith("{") -> pick(JSONObject(raw)) ?: error("تعذّر قراءة الرمز.")
        raw.startsWith("[") -> JSONArray(raw).optJSONObject(0)?.let(::pick) ?: error("تعذّر قراءة الرمز.")
        else -> raw
    }
}

private fun pollQr(base: String, key: String, code: String): String? {
    val raw = rpc(base, key, "roi_poll_iptv_qr", JSONObject().put("p_code", code).toString())
    if (raw.isBlank() || raw == "null" || raw == "[]" || raw == "{}") return null
    val o = when { raw.startsWith("{") -> JSONObject(raw); raw.startsWith("[") -> JSONArray(raw).optJSONObject(0); else -> null } ?: return null
    listOf("m3u_url", "playlist_url", "url").firstNotNullOfOrNull { o.optString(it).trim().takeIf { v -> v.isNotBlank() && v != "null" } }?.let { return it }
    val h = listOf("xtream_host", "host", "server").firstNotNullOfOrNull { o.optString(it).trim().takeIf { v -> v.isNotBlank() && v != "null" } }.orEmpty()
    val u = listOf("xtream_user", "username", "user").firstNotNullOfOrNull { o.optString(it).trim().takeIf { v -> v.isNotBlank() && v != "null" } }.orEmpty()
    val p = listOf("xtream_pass", "password", "pass").firstNotNullOfOrNull { o.optString(it).takeIf { v -> v.isNotBlank() && v != "null" } }.orEmpty()
    return if (h.isNotBlank() && u.isNotBlank() && p.isNotBlank()) xtreamUrl(h, u, p) else null
}

private fun xtreamUrl(host: String, user: String, pass: String): String {
    val h = host.trim().trimEnd('/'); val u = user.trim(); val p = pass.trim()
    if (h.isBlank() || u.isBlank() || p.isBlank()) return ""
    val pre = if (h.startsWith("http://") || h.startsWith("https://")) h else "http://$h"
    return "$pre/get.php?username=${URLEncoder.encode(u, "UTF-8")}&password=${URLEncoder.encode(p, "UTF-8")}&type=m3u_plus&output=ts"
}

private val IptvUserAgents = listOf(
    "IPTVSmartersPlayer",
    "VLC/3.0.18 LibVLC/3.0.18",
    "Mozilla/5.0 (Linux; Android 11; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
)

private fun fetchText(url: String): String {
    var lastCode = 0
    var lastSnippet = ""
    for (ua in IptvUserAgents) {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", ua)
            .header("Accept", "application/json, text/plain, */*")
            .build()
        Http.newCall(req).execute().use { r ->
            val body = r.body?.string().orEmpty()
            if (r.isSuccessful) return body
            lastCode = r.code
            lastSnippet = body.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim().take(120)
            if (r.code != 403 && r.code != 401 && r.code != 406) error("HTTP ${r.code}: $lastSnippet")
        }
    }
    error("رفض ($lastCode): ${lastSnippet.ifBlank { "بدون رسالة" }}")
}

private val LogoRe = Regex("""tvg-logo="([^"]*)"""")
private val GroupRe = Regex("""group-title="([^"]*)"""")

private fun parseM3u(raw: String): List<RoiIptvChannel> {
    val out = mutableListOf<RoiIptvChannel>()
    var name = ""; var logo: String? = null; var grp = "عام"
    for (line in raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }) {
        if (line.startsWith("#EXTINF", true)) {
            val c = line.lastIndexOf(',')
            name = if (c >= 0 && c + 1 < line.length) line.substring(c + 1).trim() else "قناة"
            logo = LogoRe.find(line)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
            grp = GroupRe.find(line)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "عام"
        } else if (!line.startsWith("#")) {
            if (line.startsWith("http://", true) || line.startsWith("https://", true)) out.add(RoiIptvChannel(name.ifBlank { "قناة ${out.size + 1}" }, line, logo, grp))
            name = ""; logo = null; grp = "عام"
        }
    }
    return out
}

private fun parseXtreamParams(url: String): Triple<String, String, String>? {
    if (!url.contains("/get.php?", ignoreCase = true)) return null
    return runCatching {
        val u = URL(url)
        val port = if (u.port > 0) ":${u.port}" else ""
        val host = "${u.protocol}://${u.host}$port"
        val q = u.query.orEmpty().split("&").mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq > 0) part.substring(0, eq) to URLDecoder.decode(part.substring(eq + 1), "UTF-8") else null
        }.toMap()
        val user = q["username"].orEmpty().trim()
        val pass = q["password"].orEmpty()
        if (user.isBlank() || pass.isBlank()) null else Triple(host, user, pass)
    }.getOrNull()
}

private fun fetchXtreamApi(host: String, user: String, pass: String): List<RoiIptvChannel> {
    val eu = URLEncoder.encode(user, "UTF-8")
    val ep = URLEncoder.encode(pass, "UTF-8")
    val catsMap = mutableMapOf<String, String>()
    runCatching {
        val cText = fetchText("$host/player_api.php?username=$eu&password=$ep&action=get_live_categories")
        val cArr = JSONArray(cText)
        for (i in 0 until cArr.length()) {
            val o = cArr.optJSONObject(i) ?: continue
            val id = o.optString("category_id").trim()
            val nm = o.optString("category_name").trim()
            if (id.isNotBlank() && nm.isNotBlank()) catsMap[id] = nm
        }
    }
    val sText = fetchText("$host/player_api.php?username=$eu&password=$ep&action=get_live_streams")
    val sArr = JSONArray(sText)
    val out = mutableListOf<RoiIptvChannel>()
    for (i in 0 until sArr.length()) {
        val o = sArr.optJSONObject(i) ?: continue
        val sid = o.optString("stream_id").trim()
        if (sid.isBlank()) continue
        val nm = o.optString("name").trim().ifBlank { "قناة ${out.size + 1}" }
        val logo = o.optString("stream_icon").trim().takeIf { it.startsWith("http") }
        val grp = catsMap[o.optString("category_id").trim()] ?: "عام"
        out.add(RoiIptvChannel(nm, "$host/live/$eu/$ep/$sid.m3u8", logo, grp))
    }
    return out
}

private fun toM3uCache(list: List<RoiIptvChannel>): String = buildString {
    append("#EXTM3U\n")
    for (ch in list) {
        val lg = ch.logo?.replace("\"", "").orEmpty()
        val gp = ch.group.replace("\"", "")
        append("#EXTINF:-1 tvg-logo=\"$lg\" group-title=\"$gp\",${ch.name}\n${ch.url}\n")
    }
}
