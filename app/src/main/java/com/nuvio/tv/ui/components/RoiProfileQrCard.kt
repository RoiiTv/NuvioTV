package com.nuvio.tv.ui.components

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.nuvio.tv.core.sync.ProfileSyncService
import com.nuvio.tv.core.sync.SetProfilePinResult
import com.nuvio.tv.data.local.ProfileLockStateDataStore
import com.nuvio.tv.domain.model.UserProfile
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RoiPinEntryPoint {
    fun profileSyncService(): ProfileSyncService
    fun profileLockStateDataStore(): ProfileLockStateDataStore
}


object RoiLocalPins {
    private const val PREFS = "roi_profile_pins"
    private val lastUnlockedPins = mutableMapOf<Int, String>()

    fun rememberUnlockedPin(profileId: Int, pin: String) {
        val clean = pin.trim()
        if (clean.length >= 4) lastUnlockedPins[profileId] = clean
    }

    fun getLastUnlockedPin(profileId: Int): String? = lastUnlockedPins[profileId]

    fun forgetUnlockedPin(profileId: Int) {
        lastUnlockedPins.remove(profileId)
    }

    fun isForceCleared(context: Context, profileId: Int): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("cleared_$profileId", false)
    }

    private fun hash(pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(pin.trim().toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun setPin(context: Context, profileId: Int, pin: String) {
        val clean = pin.trim()
        if (clean.length < 4) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("pin_$profileId", hash(clean))
            .putBoolean("cleared_$profileId", false)
            .apply()
        rememberUnlockedPin(profileId, clean)
    }

    fun clearPin(context: Context, profileId: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove("pin_$profileId")
            .putBoolean("cleared_$profileId", true)
            .apply()
    }

    fun getPinHash(context: Context, profileId: Int): String? {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("pin_$profileId", null)
            ?.takeIf { it.isNotBlank() }
    }

    fun hasPin(context: Context, profileId: Int): Boolean {
        return !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("pin_$profileId", null)
            .isNullOrBlank()
    }

    fun verify(context: Context, profileId: Int, pin: String): Boolean {
        val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("pin_$profileId", null) ?: return false
        return stored == hash(pin)
    }
}

object RoiPendingCreate {
    var avatarUrl: String? = null
    var pin: String? = null
    fun clear() {
        avatarUrl = null
        pin = null
    }
}

data class RoiProfileQrResult(
    val name: String?,
    val color: String?,
    val avatarUrl: String?,
    val pin: String?,
    val clearPin: Boolean
)

private data class RoiAvatarItem(val category: String, val url: String)

private val RoiPresetColors = listOf(
    "#8E52C4", "#5B6CE6", "#1FA2A6", "#10B981",
    "#F59E0B", "#EF4444", "#EC4899", "#64748B"
)

private val RoiAvatarCategories = listOf(
    "الكل", "Sketches", "Cute", "Weird", "Linear", "Robots"
)

private fun diceBearUrl(style: String, seed: String, bgHex: String): String =
    "https://api.dicebear.com/9.x/$style/png?seed=$seed&backgroundColor=$bgHex&size=256"

private val RoiAvatarItems: List<RoiAvatarItem> = buildList {
    // Sketches (clean hand-drawn characters)
    listOf("Mina" to "e9d5ff", "Omar" to "f9a8d4", "Kairo" to "fdba74", "Lina" to "7dd3fc", "Sami" to "86efac", "Rana" to "fde68a")
        .forEach { (s, bg) -> add(RoiAvatarItem("Sketches", diceBearUrl("lorelei", s, bg))) }
    // Cute (soft cartoon characters)
    listOf("Bader" to "fbcfe8", "Tala" to "ddd6fe", "Noor" to "bae6fd", "Yara" to "bbf7d0", "Zain" to "fed7aa", "Hala" to "fef08a")
        .forEach { (s, bg) -> add(RoiAvatarItem("Cute", diceBearUrl("adventurer", s, bg))) }
    // Weird / Funny (goofy expressive faces)
    listOf("Goofy" to "fde047", "Derp" to "f9a8d4", "Wink" to "a5b4fc", "Chaos" to "fca5a5", "Silly" to "86efac", "Mood" to "c4b5fd")
        .forEach { (s, bg) -> add(RoiAvatarItem("Weird", diceBearUrl("fun-emoji", s, bg))) }
    // Linear (clean minimal ink portraits)
    listOf("D7oom" to "e9d5ff", "Ray" to "bfdbfe", "Jood" to "fed7aa", "Fais" to "bbf7d0", "Maya" to "fbcfe8", "Noah" to "fde68a")
        .forEach { (s, bg) -> add(RoiAvatarItem("Linear", diceBearUrl("notionists", s, bg))) }
    // Robots (funny quirky bots)
    listOf("Bolt" to "c4b5fd", "Nova" to "bae6fd", "Pixel" to "fde68a", "Glitch" to "f9a8d4", "Byte" to "86efac", "Zero" to "fed7aa")
        .forEach { (s, bg) -> add(RoiAvatarItem("Robots", diceBearUrl("bottts", s, bg))) }
}

private fun parseHexColor(hex: String): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(Color(0xFF8E52C4))

private const val ROI_PROFILE_DEF_SB = "https://sxkxcxaxlotkuqysndll.supabase.co"
private const val ROI_PROFILE_PORTAL = "https://d7oomqqwweerrrr-sudo.github.io/NuvioTV/profile.html"

private fun roiProfileSbUrl(): String {
    val r = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    return if (r.startsWith("http://") || r.startsWith("https://")) r else ROI_PROFILE_DEF_SB
}

private val RoiProfileDns: Dns = object : Dns {
    override fun lookup(hostname: String): List<InetAddress> = try {
        Dns.SYSTEM.lookup(hostname).sortedBy { if (it is Inet4Address) 0 else 1 }
    } catch (e: UnknownHostException) {
        val c = runCatching {
            val conn = (URL("https://1.1.1.1/dns-query?name=${URLEncoder.encode(hostname, "UTF-8")}&type=A").openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000; readTimeout = 8_000; setRequestProperty("Accept", "application/dns-json")
            }
            try {
                if (conn.responseCode !in 200..299) null else {
                    val ans = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).optJSONArray("Answer") ?: return@runCatching null
                    buildList {
                        for (i in 0 until ans.length()) {
                            val o = ans.optJSONObject(i) ?: continue
                            if (o.optInt("type") == 1) o.optString("data").trim().takeIf { it.isNotBlank() }?.let { add(InetAddress.getByName(it)) }
                        }
                    }.takeIf { it.isNotEmpty() }
                }
            } finally { conn.disconnect() }
        }.getOrNull()
        c ?: throw e
    }
}

private val RoiProfileHttp by lazy {
    OkHttpClient.Builder().dns(RoiProfileDns).connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
}
private val RoiProfileJson = "application/json; charset=utf-8".toMediaType()

private fun roiProfileRpc(base: String, key: String, name: String, body: String): String {
    val req = Request.Builder().url("$base/rest/v1/rpc/$name").post(body.toRequestBody(RoiProfileJson))
        .header("apikey", key).header("Authorization", "Bearer $key").header("Accept", "application/json").build()
    RoiProfileHttp.newCall(req).execute().use { r ->
        val t = r.body?.string().orEmpty()
        if (!r.isSuccessful) error("HTTP ${r.code}: ${t.take(160)}")
        return t.trim()
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun RoiProfileQrCard(
    profile: UserProfile,
    onApply: (RoiProfileQrResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pinEntry = remember(context) {
        runCatching {
            EntryPointAccessors.fromApplication(context.applicationContext, RoiPinEntryPoint::class.java)
        }.getOrNull()
    }

    var nonce by remember { mutableIntStateOf(0) }
    var code by remember { mutableStateOf<String?>(null) }
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var status by remember { mutableStateOf("جاري تجهيز الباركود...") }
    var err by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember { mutableStateOf("Sketches") }

    val filteredAvatars = remember(selectedCategory) {
        if (selectedCategory == "الكل") RoiAvatarItems else RoiAvatarItems.filter { it.category == selectedCategory }
    }

    LaunchedEffect(profile.id, nonce) {
        code = null; bmp = null; err = null; status = "جاري تجهيز الباركود..."
        val key = BuildConfig.SUPABASE_ANON_KEY.trim()
        if (key.isBlank()) { err = "مفتاح Supabase غير مضبوط."; return@LaunchedEffect }
        val base = roiProfileSbUrl()
        val created = withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject()
                    .put("p_profile_index", profile.id)
                    .put("p_name", profile.name)
                    .put("p_color", profile.avatarColorHex)
                    .put("p_avatar_url", profile.avatarUrl ?: JSONObject.NULL)
                    .put("p_pin_hash", RoiLocalPins.getPinHash(context, profile.id) ?: JSONObject.NULL)
                    .toString()
                roiProfileRpc(base, key, "roi_create_profile_qr", payload).trim('"')
            }
        }
        val c = created.getOrNull()
        if (c.isNullOrBlank()) {
            err = created.exceptionOrNull()?.message ?: "تعذّر إنشاء الباركود."
            return@LaunchedEffect
        }
        val link = "$ROI_PROFILE_PORTAL?code=${URLEncoder.encode(c, "UTF-8")}"
        bmp = withContext(Dispatchers.Default) { runCatching { QrCodeGenerator.generate(link, 420, 2) }.getOrNull() }
        code = c
        status = "امسح الباركود بجوالك لتعديل الاسم واللون والصورة والرمز"
        repeat(200) {
            delay(3000)
            val polled = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = roiProfileRpc(base, key, "roi_poll_profile_qr", JSONObject().put("p_code", c).toString())
                    if (raw.isBlank() || raw == "null") null else {
                        val o = JSONObject(raw)
                        RoiProfileQrResult(
                            name = o.optString("name").takeIf { it.isNotBlank() && it != "null" },
                            color = o.optString("color").takeIf { it.isNotBlank() && it != "null" },
                            avatarUrl = o.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
                            pin = o.optString("pin").takeIf { it.isNotBlank() && it != "null" },
                            clearPin = o.optBoolean("clear_pin", false)
                        )
                    }
                }.getOrNull()
            }
            if (polled != null) {
                var pinNote = ""
                if (polled.clearPin) {
                    val curPin = RoiLocalPins.getLastUnlockedPin(profile.id)
                    RoiLocalPins.clearPin(context, profile.id)
                    pinEntry?.profileLockStateDataStore()?.setPinEnabled(profile.id, false)
                    runCatching { pinEntry?.profileSyncService()?.clearProfilePin(profile.id, curPin) }
                    RoiLocalPins.forgetUnlockedPin(profile.id)
                    pinNote = " — تم إزالة الرمز السري."
                } else if (!polled.pin.isNullOrBlank()) {
                    val curPin = RoiLocalPins.getLastUnlockedPin(profile.id)
                    RoiLocalPins.setPin(context, profile.id, polled.pin)
                    pinEntry?.profileLockStateDataStore()?.setPinEnabled(profile.id, true)
                    if (pinEntry != null) {
                        runCatching { pinEntry.profileSyncService().setProfilePin(profile.id, polled.pin, curPin) }
                    }
                    pinNote = " — تم تفعيل الرمز السري."
                }
                status = "تم استلام التعديلات بنجاح!$pinNote"
                onApply(polled)
                return@LaunchedEffect
            }
        }
        status = "انتهت صلاحية الرمز، اضغط تجديد الباركود."
    }

    val sh = RoundedCornerShape(10.dp)
    val pillShape = RoundedCornerShape(999.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1A1628))
            .border(1.dp, Color(0xFF2D2742), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(sh)
                    .background(if (bmp != null) Color.White else Color(0xFF231D38))
                    .border(1.dp, Color(0xFFA975DB).copy(alpha = 0.5f), sh),
                contentAlignment = Alignment.Center
            ) {
                if (bmp != null) {
                    Image(bmp!!.asImageBitmap(), "Profile QR", Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit)
                } else {
                    Text(if (err != null) "خطأ" else "...", color = Color(0xFFEDE6F9), fontSize = 11.sp, textAlign = TextAlign.Center)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("تعديل من الجوال (QR)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    if (RoiLocalPins.hasPin(context, profile.id)) {
                        Text("🔒 محمي برمز", color = Color(0xFF86EFAC), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                code?.let { Text("الرمز: $it", color = Color(0xFFA975DB), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                Text(status, color = Color(0xFFB3ADC2), fontSize = 10.5.sp, maxLines = 1)
                err?.let { Text(it, color = Color(0xFFFF6E6E), fontSize = 10.5.sp, maxLines = 2) }
                Surface(
                    onClick = { nonce++ },
                    shape = ClickableSurfaceDefaults.shape(sh),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = Color(0xFF8E52C4).copy(alpha = 0.55f),
                        focusedContainerColor = Color(0xFF8E52C4),
                        contentColor = Color.White,
                        focusedContentColor = Color.White
                    ),
                    border = ClickableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, Color(0xFF2D2742)), shape = sh),
                        focusedBorder = Border(BorderStroke(2.dp, Color(0xFFA975DB)), shape = sh)
                    ),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f)
                ) {
                    Box(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                        Text("تجديد الباركود", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("اللون", color = Color(0xFFEDE6F9), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(RoiPresetColors) { hex ->
                    val isSelected = profile.avatarColorHex.equals(hex, ignoreCase = true)
                    val swColor = parseHexColor(hex)
                    Surface(
                        onClick = { onApply(RoiProfileQrResult(null, hex, null, null, false)) },
                        shape = ClickableSurfaceDefaults.shape(CircleShape),
                        colors = ClickableSurfaceDefaults.colors(containerColor = swColor, focusedContainerColor = swColor),
                        border = ClickableSurfaceDefaults.border(
                            border = Border(BorderStroke(if (isSelected) 2.5.dp else 1.dp, if (isSelected) Color.White else Color.White.copy(alpha = 0.25f)), shape = CircleShape),
                            focusedBorder = Border(BorderStroke(2.5.dp, Color.White), shape = CircleShape)
                        ),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.15f)
                    ) {
                        Box(Modifier.size(26.dp))
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("أفاتار", color = Color(0xFFEDE6F9), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(RoiAvatarCategories) { cat ->
                    val active = selectedCategory == cat
                    Surface(
                        onClick = { selectedCategory = cat },
                        shape = ClickableSurfaceDefaults.shape(pillShape),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = if (active) Color(0xFF8E52C4) else Color(0xFF231D38),
                            focusedContainerColor = Color(0xFFA975DB),
                            contentColor = if (active) Color.White else Color(0xFFEDE6F9),
                            focusedContentColor = Color.White
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = Border(BorderStroke(1.dp, if (active) Color.White else Color(0xFF3A3256)), shape = pillShape),
                            focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = pillShape)
                        ),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f)
                    ) {
                        Box(Modifier.padding(horizontal = 11.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                            Text(cat, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(filteredAvatars) { av ->
                val isSelected = profile.avatarUrl == av.url
                Surface(
                    onClick = { onApply(RoiProfileQrResult(null, null, av.url, null, false)) },
                    shape = ClickableSurfaceDefaults.shape(CircleShape),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = Color(0xFF231D38),
                        focusedContainerColor = Color(0xFF2B2145)
                    ),
                    border = ClickableSurfaceDefaults.border(
                        border = Border(BorderStroke(if (isSelected) 2.5.dp else 1.5.dp, if (isSelected) Color.White else Color.White.copy(alpha = 0.18f)), shape = CircleShape),
                        focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = CircleShape)
                    ),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f)
                ) {
                    AsyncImage(
                        model = av.url,
                        contentDescription = av.category,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(CircleShape)
                    )
                }
            }
        }
    }
}
