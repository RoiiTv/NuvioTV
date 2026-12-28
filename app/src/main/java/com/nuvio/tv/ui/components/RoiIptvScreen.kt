package com.nuvio.tv.ui.components

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.qr.QrCodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class RoiIptvChannel(
    val name: String,
    val url: String,
    val logo: String? = null,
    val group: String = "عام"
)

private val IptvBgTop = Color(0xFF141021)
private val IptvBgBottom = Color(0xFF0A090F)
private val IptvCardBg = Color(0xFF1A1628)
private val IptvViolet = Color(0xFF8E52C4)
private val IptvFocusRing = Color(0xFFA975DB)
private val IptvLavender = Color(0xFFEDE6F9)
private val IptvTextMuted = Color(0xFFB3ADC2)
private val IptvBorderSubtle = Color(0xFF2D2742)

private const val PREFS_NAME = "roi_iptv_prefs"
private const val KEY_M3U_URL = "m3u_url"
private const val KEY_CACHE = "m3u_cache"

private const val DEFAULT_SUPABASE_URL = "https://sxkxcxaxlotkuqysndll.supabase.co"
private const val IPTV_QR_PORTAL_BASE = "https://d7oomqqwweerrrr-sudo.github.io/NuvioTV/iptv.html"

private fun supabaseBaseUrl(): String {
    val raw = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    return if (raw.startsWith("http://") || raw.startsWith("https://")) raw else DEFAULT_SUPABASE_URL
}

private fun supabaseAnonKey(): String = BuildConfig.SUPABASE_ANON_KEY.trim()

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun RoiIptvScreen(
    onPlayChannel: (url: String, title: String, logo: String?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()

    var savedUrl by remember { mutableStateOf(prefs.getString(KEY_M3U_URL, "").orEmpty()) }
    var channels by remember { mutableStateOf<List<RoiIptvChannel>>(emptyList()) }
    var selectedGroup by remember { mutableStateOf("الكل") }
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showSetup by remember { mutableStateOf(savedUrl.isBlank()) }

    // QR session state
    var qrNonce by remember { mutableIntStateOf(0) }
    var qrCodeText by remember { mutableStateOf<String?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var qrStatus by remember { mutableStateOf("جاري تجهيز الباركود...") }
    var qrError by remember { mutableStateOf<String?>(null) }

    fun loadFromUrl(url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) {
            errorText = "الرابط المرسل غير صالح."
            return
        }
        isLoading = true
        errorText = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = fetchPlaylistText(cleanUrl)
                    val parsed = parseM3uPlaylist(raw)
                    if (parsed.isEmpty()) error("القائمة فارغة أو الرابط غير صالح.")
                    prefs.edit()
                        .putString(KEY_M3U_URL, cleanUrl)
                        .putString(KEY_CACHE, raw.take(400_000))
                        .apply()
                    parsed
                }
            }
            isLoading = false
            result.onSuccess { list ->
                savedUrl = cleanUrl
                channels = list
                selectedGroup = "الكل"
                showSetup = false
                qrError = null
            }.onFailure { err ->
                val msg = err.message ?: "تعذّر تحميل القائمة."
                errorText = msg
                qrError = msg
            }
        }
    }

    // Load cached playlist on open
    LaunchedEffect(Unit) {
        val cached = prefs.getString(KEY_CACHE, null)
        if (!cached.isNullOrBlank()) {
            val parsed = withContext(Dispatchers.Default) { parseM3uPlaylist(cached) }
            if (parsed.isNotEmpty()) {
                channels = parsed
                showSetup = false
            }
        }
        if (savedUrl.isNotBlank() && channels.isEmpty()) {
            loadFromUrl(savedUrl)
        }
    }

    // Create QR session & poll Supabase when in setup mode (QR-only login)
    LaunchedEffect(showSetup, qrNonce) {
        if (!showSetup) return@LaunchedEffect
        qrCodeText = null
        qrBitmap = null
        qrError = null
        qrStatus = "جاري تجهيز الباركود..."

        val anonKey = supabaseAnonKey()
        if (anonKey.isBlank()) {
            qrError = "مفتاح Supabase غير مضبوط في نسخة البناء."
            return@LaunchedEffect
        }

        val created = withContext(Dispatchers.IO) {
            runCatching { createIptvQrSession(supabaseBaseUrl(), anonKey) }
        }
        val code = created.getOrNull()
        if (code.isNullOrBlank()) {
            qrError = created.exceptionOrNull()?.message ?: "تعذّر إنشاء الباركود."
            return@LaunchedEffect
        }

        val encoded = withContext(Dispatchers.Default) { URLEncoder.encode(code, "UTF-8") }
        val link = "$IPTV_QR_PORTAL_BASE?code=$encoded"
        val bmp = withContext(Dispatchers.Default) {
            runCatching { QrCodeGenerator.generate(link, 512, 2) }.getOrNull()
        }
        qrCodeText = code
        qrBitmap = bmp
        qrStatus = "امسح الباركود بجوالك لإضافة القائمة"

        // Poll every 3 seconds until submitted (max ~10 minutes)
        repeat(200) {
            delay(3000)
            val polled = withContext(Dispatchers.IO) {
                runCatching { pollIptvQrSession(supabaseBaseUrl(), anonKey, code) }.getOrNull()
            }
            if (!polled.isNullOrBlank()) {
                qrStatus = "تم استلام القائمة! جاري التحميل..."
                loadFromUrl(polled)
                return@LaunchedEffect
            }
        }
        qrStatus = "انتهت صلاحية الرمز، اضغط تجديد الباركود."
    }

    BackHandler {
        if (showSetup && channels.isNotEmpty()) {
            showSetup = false
        } else {
            onClose()
        }
    }

    val groups = remember(channels) {
        val distinct = channels.map { it.group }.filter { it.isNotBlank() }.distinct().sorted()
        listOf("الكل") + distinct
    }

    val filteredChannels = remember(channels, selectedGroup, searchQuery) {
        val q = searchQuery.trim().lowercase()
        channels.filter { ch ->
            val groupMatch = selectedGroup == "الكل" || ch.group == selectedGroup
            val searchMatch = q.isEmpty() || ch.name.lowercase().contains(q) || ch.group.lowercase().contains(q)
            groupMatch && searchMatch
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(IptvBgTop, IptvBgBottom)))
            .padding(horizontal = 36.dp, vertical = 22.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BrandWordmark()
                    Column {
                        Text(
                            text = "القنوات المباشرة",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (channels.isNotEmpty()) "${filteredChannels.size} قناة" else "تسجيل الدخول بالباركود فقط",
                            color = IptvTextMuted,
                            fontSize = 13.sp
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (savedUrl.isNotBlank() && !showSetup) {
                        RoiIptvPillButton(
                            label = if (isLoading) "جاري التحديث..." else "تحديث",
                            active = false,
                            onClick = { if (!isLoading) loadFromUrl(savedUrl) }
                        )
                    }
                    RoiIptvPillButton(
                        label = if (showSetup && channels.isNotEmpty()) "إلغاء" else "تغيير القائمة",
                        active = showSetup,
                        onClick = {
                            if (showSetup && channels.isNotEmpty()) showSetup = false
                            else showSetup = true
                        }
                    )
                    RoiIptvPillButton(
                        label = "رجوع",
                        active = false,
                        onClick = onClose
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (showSetup) {
                RoiIptvQrSetupPanel(
                    qrCodeText = qrCodeText,
                    qrBitmap = qrBitmap,
                    statusText = qrStatus,
                    errorText = qrError ?: errorText,
                    isLoading = isLoading,
                    onRefreshQr = { qrNonce++ },
                    onClearPlaylist = if (savedUrl.isNotBlank()) {
                        {
                            prefs.edit().clear().apply()
                            savedUrl = ""
                            channels = emptyList()
                            errorText = null
                            qrError = null
                            qrNonce++
                        }
                    } else null
                )
            } else {
                // Search + Categories
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RoiIptvInput(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "ابحث عن قناة...",
                        modifier = Modifier.width(260.dp)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(groups) { group ->
                            RoiIptvPillButton(
                                label = group,
                                active = selectedGroup == group,
                                onClick = { selectedGroup = group }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText.orEmpty(),
                        color = Color(0xFFFF6E6E),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                if (filteredChannels.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isLoading) "جاري تحميل القنوات..." else "لا توجد قنوات مطابقة للبحث",
                            color = IptvTextMuted,
                            fontSize = 16.sp
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 190.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(filteredChannels) { channel ->
                            RoiIptvChannelCard(
                                channel = channel,
                                onClick = { onPlayChannel(channel.url, channel.name, channel.logo) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RoiIptvQrSetupPanel(
    qrCodeText: String?,
    qrBitmap: Bitmap?,
    statusText: String,
    errorText: String?,
    isLoading: Boolean,
    onRefreshQr: () -> Unit,
    onClearPlaylist: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(IptvCardBg)
            .border(1.dp, IptvBorderSubtle, RoundedCornerShape(18.dp))
            .padding(28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(32.dp)
    ) {
        // QR Box
        Box(
            modifier = Modifier
                .size(220.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (qrBitmap != null) Color.White else Color(0xFF231D38))
                .border(1.5.dp, IptvFocusRing.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (qrBitmap != null) {
                Image(
                    bitmap = qrBitmap.asImageBitmap(),
                    contentDescription = "QR Code",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    contentScale = ContentScale.Fit
                )
            } else {
                Text(
                    text = if (!errorText.isNullOrBlank()) "تعذّر التوليد" else "جاري التحضير...",
                    color = IptvLavender,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Instructions
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "ربط قائمة IPTV بالباركود",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "التسجيل في القنوات يتم عبر الباركود فقط لسهولة الإدخال من جوالك:",
                color = IptvTextMuted,
                fontSize = 14.sp
            )
            Text(
                text = "1. وجّه كاميرا جوالك نحو الباركود.\n2. أدخل رابط M3U أو بيانات Xtream Codes.\n3. اضغط إرسال وستظهر القنوات هنا تلقائيًا.",
                color = IptvLavender,
                fontSize = 14.sp,
                lineHeight = 22.sp
            )

            if (!qrCodeText.isNullOrBlank()) {
                Text(
                    text = "الرمز: $qrCodeText",
                    color = IptvFocusRing,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = if (isLoading) "جاري تحميل القنوات..." else statusText,
                color = IptvTextMuted,
                fontSize = 13.sp
            )

            if (!errorText.isNullOrBlank()) {
                Text(
                    text = errorText,
                    color = Color(0xFFFF6E6E),
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RoiIptvPillButton(
                    label = "تجديد الباركود",
                    active = true,
                    onClick = onRefreshQr
                )
                if (onClearPlaylist != null) {
                    RoiIptvPillButton(
                        label = "مسح القائمة",
                        active = false,
                        onClick = onClearPlaylist
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RoiIptvChannelCard(
    channel: RoiIptvChannel,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = tween(140),
        label = "iptvCardScale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) IptvFocusRing else IptvBorderSubtle,
        animationSpec = tween(140),
        label = "iptvCardBorder"
    )
    val bgColor by animateColorAsState(
        targetValue = if (focused) Color(0xFF261E3C) else IptvCardBg,
        animationSpec = tween(140),
        label = "iptvCardBg"
    )

    Column(
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(BorderStroke(if (focused) 2.dp else 1.dp, borderColor), RoundedCornerShape(14.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF110E1B)),
            contentAlignment = Alignment.Center
        ) {
            if (!channel.logo.isNullOrBlank()) {
                AsyncImage(
                    model = channel.logo,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                )
            } else {
                Text(
                    text = channel.name.take(2).uppercase(),
                    color = IptvLavender,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Text(
            text = channel.name,
            color = if (focused) Color.White else IptvLavender,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = channel.group,
            color = IptvTextMuted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RoiIptvPillButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bgColor by animateColorAsState(
        targetValue = when {
            focused -> IptvViolet
            active -> IptvViolet.copy(alpha = 0.55f)
            else -> Color(0xFF1E192E)
        },
        animationSpec = tween(140),
        label = "pillBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) IptvFocusRing else IptvBorderSubtle,
        animationSpec = tween(140),
        label = "pillBorder"
    )

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (focused || active) Color.White else IptvLavender,
            fontSize = 13.sp,
            fontWeight = if (focused || active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RoiIptvInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (focused) IptvFocusRing else IptvBorderSubtle,
        animationSpec = tween(140),
        label = "inputBorder"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF120F1D))
            .border(1.5.dp, borderColor, RoundedCornerShape(10.dp))
            .onFocusChanged { focused = it.isFocused }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = IptvTextMuted.copy(alpha = 0.65f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            cursorBrush = SolidColor(IptvFocusRing),
            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun supabaseRpcPost(baseUrl: String, anonKey: String, rpcName: String, bodyJson: String): String {
    val conn = (URL("$baseUrl/rest/v1/rpc/$rpcName").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15_000
        readTimeout = 20_000
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Accept", "application/json")
        setRequestProperty("apikey", anonKey)
        setRequestProperty("Authorization", "Bearer $anonKey")
    }
    return try {
        conn.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (conn.responseCode !in 200..299) {
            error("HTTP ${conn.responseCode}: ${text.take(180)}")
        }
        text.trim()
    } finally {
        conn.disconnect()
    }
}

private fun createIptvQrSession(baseUrl: String, anonKey: String): String {
    val raw = supabaseRpcPost(baseUrl, anonKey, "roi_create_iptv_qr", "{}")
    if (raw.isBlank()) error("لم يرجع السيرفر رمز الجلسة.")
    return when {
        raw.startsWith("\"") -> raw.trim('"')
        raw.startsWith("{") -> {
            val obj = JSONObject(raw)
            listOf("code", "token", "session_code", "qr_code", "id")
                .firstNotNullOfOrNull { key -> obj.optString(key).takeIf { it.isNotBlank() } }
                ?: error("تعذّر قراءة الرمز من الاستجابة.")
        }
        raw.startsWith("[") -> {
            val arr = JSONArray(raw)
            if (arr.length() == 0) error("الاستجابة فارغة.")
            val obj = arr.optJSONObject(0) ?: error("تعذّر قراءة الرمز.")
            listOf("code", "token", "session_code", "qr_code", "id")
                .firstNotNullOfOrNull { key -> obj.optString(key).takeIf { it.isNotBlank() } }
                ?: error("تعذّر قراءة الرمز.")
        }
        else -> raw
    }
}

private fun pollIptvQrSession(baseUrl: String, anonKey: String, code: String): String? {
    val body = JSONObject().put("p_code", code).toString()
    val raw = supabaseRpcPost(baseUrl, anonKey, "roi_poll_iptv_qr", body)
    if (raw.isBlank() || raw == "null" || raw == "[]" || raw == "{}") return null

    val obj = when {
        raw.startsWith("{") -> JSONObject(raw)
        raw.startsWith("[") -> JSONArray(raw).optJSONObject(0)
        else -> null
    } ?: return null

    val directUrl = listOf("m3u_url", "playlist_url", "url")
        .firstNotNullOfOrNull { key ->
            val v = obj.optString(key).trim()
            v.takeIf { it.isNotBlank() && it != "null" }
        }
    if (!directUrl.isNullOrBlank()) return directUrl

    val host = listOf("xtream_host", "host", "server").firstNotNullOfOrNull { k ->
        obj.optString(k).trim().takeIf { it.isNotBlank() && it != "null" }
    }.orEmpty()
    val user = listOf("xtream_user", "username", "user").firstNotNullOfOrNull { k ->
        obj.optString(k).trim().takeIf { it.isNotBlank() && it != "null" }
    }.orEmpty()
    val pass = listOf("xtream_pass", "password", "pass").firstNotNullOfOrNull { k ->
        obj.optString(k).takeIf { it.isNotBlank() && it != "null" }
    }.orEmpty()

    if (host.isNotBlank() && user.isNotBlank() && pass.isNotBlank()) {
        return buildXtreamM3uUrl(host, user, pass)
    }
    return null
}

private fun buildXtreamM3uUrl(host: String, user: String, pass: String): String {
    val cleanHost = host.trim().trimEnd('/')
    val cleanUser = user.trim()
    val cleanPass = pass.trim()
    if (cleanHost.isBlank() || cleanUser.isBlank() || cleanPass.isBlank()) return ""
    val prefix = if (cleanHost.startsWith("http://") || cleanHost.startsWith("https://")) cleanHost else "http://$cleanHost"
    return "$prefix/get.php?username=${URLEncoder.encode(cleanUser, "UTF-8")}&password=${URLEncoder.encode(cleanPass, "UTF-8")}&type=m3u_plus&output=ts"
}

private fun fetchPlaylistText(urlString: String): String {
    val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 25_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "RoiTV/1.0")
    }
    return try {
        val code = conn.responseCode
        if (code !in 200..299) error("خطأ في السيرفر ($code)")
        conn.inputStream.bufferedReader().use { it.readText() }
    } finally {
        conn.disconnect()
    }
}

private val LogoRegex = Regex("""tvg-logo="([^"]*)"""")
private val GroupRegex = Regex("""group-title="([^"]*)"""")

private fun parseM3uPlaylist(raw: String): List<RoiIptvChannel> {
    val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    val result = mutableListOf<RoiIptvChannel>()
    var pendingName = ""
    var pendingLogo: String? = null
    var pendingGroup = "عام"

    for (line in lines) {
        if (line.startsWith("#EXTINF", ignoreCase = true)) {
            val comma = line.lastIndexOf(',')
            pendingName = if (comma >= 0 && comma + 1 < line.length) line.substring(comma + 1).trim() else "قناة"
            pendingLogo = LogoRegex.find(line)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
            pendingGroup = GroupRegex.find(line)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "عام"
        } else if (!line.startsWith("#")) {
            if (line.startsWith("http://", ignoreCase = true) || line.startsWith("https://", ignoreCase = true)) {
                result.add(
                    RoiIptvChannel(
                        name = pendingName.ifBlank { "قناة ${result.size + 1}" },
                        url = line,
                        logo = pendingLogo,
                        group = pendingGroup
                    )
                )
            }
            pendingName = ""
            pendingLogo = null
            pendingGroup = "عام"
        }
    }
    return result
}
