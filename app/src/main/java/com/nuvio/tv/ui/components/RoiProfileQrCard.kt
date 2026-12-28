package com.nuvio.tv.ui.components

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
import androidx.compose.ui.text.font.FontWeight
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
import com.nuvio.tv.domain.model.UserProfile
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
import java.util.concurrent.TimeUnit

data class RoiProfileQrResult(
    val name: String?,
    val color: String?,
    val avatarUrl: String?,
    val pin: String?,
    val clearPin: Boolean
)

private data class RoiPresetAvatar(val label: String, val url: String)

private val RoiPresetColors = listOf(
    "#8E52C4", "#5B6CE6", "#1FA2A6", "#10B981",
    "#F59E0B", "#EF4444", "#EC4899", "#64748B"
)

private val RoiPresetAvatars = listOf(
    RoiPresetAvatar("Eleven", "https://mijuru.com/uploads/thumbnails/avatar/2026-308/20/avatar-2688-w1600-horig-q75-mijuru.com.jpeg"),
    RoiPresetAvatar("Steve", "https://mijuru.com/uploads/thumbnails/avatar/2026-308/20/avatar-2677-w1600-horig-q75-mijuru.com.jpeg"),
    RoiPresetAvatar("Peaky Blinders", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-125/17/thomas-shelby-in-peaky-blinders-the-immortal-man-144376-w480-h640-q85-crop-mijuru.com.jpeg"),
    RoiPresetAvatar("Squid Game", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-282/10/minimalist-pink-guard-squid-game-art-261131-w480-h640-q85-crop-mijuru.com.jpeg"),
    RoiPresetAvatar("Thunderbolts", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-282/16/marvel-s-thunderbolts-ensemble-movie-poster-289152-w480-h640-q85-crop-mijuru.com.jpeg"),
    RoiPresetAvatar("Mandalorian", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-125/17/the-mandalorian-and-grogu-in-star-wars-140515-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Daredevil", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-125/17/daredevil-born-again-matt-murdock-cinematic-portrait-141586-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("The Boys", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-125/17/billy-butcher-from-the-boys-140853-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Wednesday", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-282/11/wednesday-addams-from-netflix-s-wednesday-282496-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("One Piece", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-125/17/monkey-d.-luffy-one-piece-netflix-season-2-cinematic-visual-143016-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Peacemaker", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-115/08/peacemaker-john-cena-in-dc-s-peacemaker-season-2-58018-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Fallout", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-282/10/fallout-series-lucy-maclean-maximus-and-the-ghoul-260748-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Dexter", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-115/08/dexter-morgan-michael-c.-hall-from-the-tv-series-dexter-57838-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Andor", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-115/08/star-wars-andor-season-2-cinematic-character-portrait-55294-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("John Wick", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-276/21/john-wick-in-neon-rain-253180-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Fight Club", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-282/11/tyler-durden-fight-club-low-poly-portrait-282200-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Kill Bill", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-114/13/the-bride-kill-bill-minimalist-illustration-53782-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Darth Vader", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-282/16/darth-vader-20th-anniversary-tribute-star-wars-289160-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Superman", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-282/11/isabela-merced-in-superman-2025-281920-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Avengers", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-282/19/natasha-romanoff-as-black-widow-from-the-marvel-cinematic-universe-297328-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Ballerina", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-115/08/eve-macarro-in-ballerina-57382-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Scream", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-125/18/ghostface-in-flames-scream-7-concept-154819-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Tron: Ares", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-282/11/tron-ares-cinematic-sci-fi-movie-poster-282472-w480-h640-q85-crop-mijuru.com.avif"),
    RoiPresetAvatar("Avatar", "https://mijuru.com/uploads/thumbnails/category_wallpaper/2026-282/19/neytiri-and-varang-in-avatar-fire-and-ash-296968-w480-h640-q85-crop-mijuru.com.avif")
)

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
    var nonce by remember { mutableIntStateOf(0) }
    var code by remember { mutableStateOf<String?>(null) }
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var status by remember { mutableStateOf("جاري تجهيز الباركود...") }
    var err by remember { mutableStateOf<String?>(null) }
    var manualMsg by remember { mutableStateOf<String?>(null) }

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
                status = "تم استلام التعديلات بنجاح!"
                onApply(polled)
                return@LaunchedEffect
            }
        }
        status = "انتهت صلاحية الرمز، اضغط تجديد الباركود."
    }

    val sh = RoundedCornerShape(12.dp)
    val avShape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1A1628))
            .border(1.dp, Color(0xFF2D2742), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(sh)
                    .background(if (bmp != null) Color.White else Color(0xFF231D38))
                    .border(1.dp, Color(0xFFA975DB).copy(alpha = 0.5f), sh),
                contentAlignment = Alignment.Center
            ) {
                if (bmp != null) {
                    Image(bmp!!.asImageBitmap(), "Profile QR", Modifier.fillMaxSize().padding(5.dp), contentScale = ContentScale.Fit)
                } else {
                    Text(if (err != null) "خطأ" else "...", color = Color(0xFFEDE6F9), fontSize = 12.sp, textAlign = TextAlign.Center)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("تعديل الملف من الجوال (QR)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                code?.let { Text("الرمز: $it", color = Color(0xFFA975DB), fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                Text(status, color = Color(0xFFB3ADC2), fontSize = 11.sp)
                err?.let { Text(it, color = Color(0xFFFF6E6E), fontSize = 11.sp) }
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
                    Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                        Text("تجديد الباركود", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("اختر لون الملف (يدوياً)", color = Color(0xFFEDE6F9), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(RoiPresetColors) { hex ->
                    val isSelected = profile.avatarColorHex.equals(hex, ignoreCase = true)
                    val swColor = parseHexColor(hex)
                    Surface(
                        onClick = {
                            manualMsg = "تم تغيير اللون."
                            onApply(RoiProfileQrResult(null, hex, null, null, false))
                        },
                        shape = ClickableSurfaceDefaults.shape(CircleShape),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = swColor,
                            focusedContainerColor = swColor
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = Border(BorderStroke(if (isSelected) 2.5.dp else 1.dp, if (isSelected) Color.White else Color.White.copy(alpha = 0.25f)), shape = CircleShape),
                            focusedBorder = Border(BorderStroke(3.dp, Color.White), shape = CircleShape)
                        ),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.15f)
                    ) {
                        Box(Modifier.size(34.dp))
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("أفاتارات جاهزة — 24 فيلم ومسلسل", color = Color(0xFFEDE6F9), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                manualMsg?.let { Text(it, color = Color(0xFF34D399), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(RoiPresetAvatars) { av ->
                    val isSelected = profile.avatarUrl == av.url
                    Surface(
                        onClick = {
                            manualMsg = "تم اختيار: ${av.label}"
                            onApply(RoiProfileQrResult(null, null, av.url, null, false))
                        },
                        shape = ClickableSurfaceDefaults.shape(avShape),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = Color(0xFF120F1D),
                            focusedContainerColor = Color(0xFF2B2145)
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = Border(BorderStroke(if (isSelected) 2.5.dp else 1.dp, if (isSelected) Color(0xFFA975DB) else Color(0xFF2D2742)), shape = avShape),
                            focusedBorder = Border(BorderStroke(2.5.dp, Color.White), shape = avShape)
                        ),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f)
                    ) {
                        Box(Modifier.size(width = 74.dp, height = 74.dp)) {
                            AsyncImage(
                                model = av.url,
                                contentDescription = av.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(avShape)
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(Color.Black.copy(alpha = 0.68f))
                                    .padding(horizontal = 3.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = av.label,
                                    color = Color.White,
                                    fontSize = 8.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
