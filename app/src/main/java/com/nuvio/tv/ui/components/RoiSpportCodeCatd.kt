@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.data.local.AddonPreferences
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.auth.Auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RoiSupportCodeEntryPoint {
    fun supabaseAuth(): Auth
    fun addonPreferences(): AddonPreferences
}

private const val ROI_SUPPORT_DEF_SB = "https://sxkxcxaxlotkuqysndll.supabase.co"
private const val ROI_SUPPORT_PREFS = "roi_support_prefs"
private const val ROI_SUPPORT_KEY_CODE = "support_code"
private val RoiSupportJson = "application/json; charset=utf-8".toMediaType()

private val roiSupportHttp: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
}

private fun roiSupportBaseUrl(): String {
    val raw = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    return if (raw.startsWith("http")) raw else ROI_SUPPORT_DEF_SB
}

private fun roiSupportAnonKey(): String = BuildConfig.SUPABASE_ANON_KEY.trim()

private fun roiSupportIptvStatus(context: Context): String {
    val url = context.getSharedPreferences("roi_iptv_prefs", Context.MODE_PRIVATE)
        .getString("m3u_url", "")
        .orEmpty()
        .trim()
    return if (url.isNotEmpty()) "مربوط" else "غير مربوط"
}

private suspend fun callUserRpc(
    accessToken: String,
    name: String,
    bodyJson: String = "{}"
): String? = withContext(Dispatchers.IO) {
    val key = roiSupportAnonKey()
    if (key.isBlank() || accessToken.isBlank()) return@withContext null
    val req = Request.Builder()
        .url("${roiSupportBaseUrl()}/rest/v1/rpc/$name")
        .post(bodyJson.toRequestBody(RoiSupportJson))
        .header("apikey", key)
        .header("Authorization", "Bearer $accessToken")
        .header("Accept", "application/json")
        .build()
    runCatching {
        roiSupportHttp.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
        }
    }.getOrNull()
}

@Composable
fun RoiSupportCodeCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val entry = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            RoiSupportCodeEntryPoint::class.java
        )
    }
    val prefs = remember(context) {
        context.getSharedPreferences(ROI_SUPPORT_PREFS, Context.MODE_PRIVATE)
    }

    var supportCode by remember {
        mutableStateOf(prefs.getString(ROI_SUPPORT_KEY_CODE, "").orEmpty())
    }
    var statusText by remember { mutableStateOf("") }
    var isSyncing by remember { mutableStateOf(false) }

    fun syncNow() {
        if (isSyncing) return
        scope.launch {
            isSyncing = true
            statusText = "جاري المزامنة..."
            val token = entry.supabaseAuth().currentAccessTokenOrNull().orEmpty()
            if (token.isBlank()) {
                statusText = "سجّل دخولك أولاً لتفعيل الكود."
                isSyncing = false
                return@launch
            }

            // 1) Register/refresh support code & IPTV status
            val regBody = JSONObject()
                .put("p_iptv_status", roiSupportIptvStatus(context))
                .toString()
            val regResp = callUserRpc(token, "roi_user_register_code", regBody)
            val newCode = regResp?.trim()?.trim('"').orEmpty()
            if (newCode.startsWith("ROI-")) {
                supportCode = newCode
                prefs.edit().putString(ROI_SUPPORT_KEY_CODE, newCode).apply()
            }

            // 2) Pull any addons pushed by admin from admin.html
            val pullResp = callUserRpc(token, "roi_user_pull_addons")
            var addedCount = 0
            if (!pullResp.isNullOrBlank()) {
                runCatching {
                    val arr = JSONArray(pullResp)
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val type = obj.optString("addon_type", "addon")
                        val url = obj.optString("url", "").trim()
                        if (url.isNotEmpty() && (type == "addon" || type == "matches")) {
                            val added = entry.addonPreferences().addAddon(url)
                            if (added) addedCount++
                        }
                    }
                }
            }

            statusText = when {
                addedCount > 0 -> "تم استلام $addedCount إضافة جديدة ✓"
                supportCode.isNotEmpty() -> "محدّث ✓"
                else -> "تعذّر الاتصال، حاول مرة ثانية."
            }
            isSyncing = false
        }
    }

    LaunchedEffect(Unit) {
        syncNow()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = Color(0xFF171326),
                shape = RoundedCornerShape(12.dp)
            )
            .border(
                width = 1.dp,
                color = Color(0xFF3E305C),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "كود الدعم الخاص بحسابك",
                        color = Color(0xFFEDE6F9),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (supportCode.isNotEmpty()) supportCode else "جاري التحميل...",
                        color = Color(0xFFA975DB),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.5.sp
                    )
                }

                Button(
                    onClick = { syncNow() },
                    enabled = !isSyncing,
                    colors = ButtonDefaults.colors(
                        containerColor = Color(0xFF5D3494),
                        focusedContainerColor = Color(0xFF8E52C4),
                        contentColor = Color.White,
                        focusedContentColor = Color.White
                    ),
                    border = ButtonDefaults.border(
                        focusedBorder = Border(
                            border = BorderStroke(2.dp, Color(0xFFEDE6F9))
                        )
                    ),
                    shape = ButtonDefaults.shape(RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = if (isSyncing) "جاري التحديث..." else "تحديث واستقبال الإضافات",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = if (statusText.isNotEmpty()) {
                    "شارك هذا الكود مع الدعم فقط عند الحاجة (بدون بريد أو كلمة مرور) • $statusText"
                } else {
                    "شارك هذا الكود مع الدعم فقط عند الحاجة (بدون بريد أو كلمة مرور)."
                },
                color = Color(0xFFB3ADC2),
                fontSize = 11.sp
            )
        }
    }
}
