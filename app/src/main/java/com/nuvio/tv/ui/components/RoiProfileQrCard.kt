package com.nuvio.tv.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1A1628))
            .border(1.dp, Color(0xFF2D2742), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Box(
            modifier = Modifier
                .size(132.dp)
                .clip(sh)
                .background(if (bmp != null) Color.White else Color(0xFF231D38))
                .border(1.dp, Color(0xFFA975DB).copy(alpha = 0.5f), sh),
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) {
                Image(bmp!!.asImageBitmap(), "Profile QR", Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit)
            } else {
                Text(if (err != null) "خطأ" else "...", color = Color(0xFFEDE6F9), fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("تعديل الملف من الجوال (QR)", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            code?.let { Text("الرمز: $it", color = Color(0xFFA975DB), fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            Text(status, color = Color(0xFFB3ADC2), fontSize = 12.sp)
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
                Box(Modifier.padding(horizontal = 14.dp, vertical = 7.dp), contentAlignment = Alignment.Center) {
                    Text("تجديد الباركود", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
