package com.nuvio.tv.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.qr.QrCodeGenerator
import androidx.compose.runtime.collectAsState
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.data.local.AddonPreferences
import io.github.jan.supabase.auth.Auth
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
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
private val CardBg = Color(0xFF171326)
private val PanelBg = Color(0xFF120F1E)
private val RowBg = Color(0xFF1B162C)
private val Violet = Color(0xFF8E52C4)
private val Ring = Color(0xFFA975DB)
private val Lav = Color(0xFFEDE6F9)
private val Muted = Color(0xFFB3ADC2)
private val BorderSub = Color(0xFF2D2742)


@EntryPoint
@InstallIn(SingletonComponent::class)
interface RoiAddonEntryPoint {
    fun addonPreferences(): AddonPreferences
    fun supabaseAuth(): Auth
    fun profileManager(): ProfileManager
}

private const val PREFS = "roi_iptv_prefs"
private const val K_URL = "m3u_url"
private const val K_CACHE = "m3u_cache"
private const val K_FMT = "stream_fmt"
private const val K_FAVS = "roi_iptv_favs"
private const val K_RECENTS = "roi_iptv_recents"
private const val K_EXP_DATE = "roi_iptv_exp_date"
private const val DEF_SB = "https://sxkxcxaxlotkuqysndll.supabase.co"
private const val PORTAL = "https://roiitv.github.io/NuvioTV/iptv.html"

private const val CAT_ALL = "__ALL__"
private const val CAT_FAVS = "__FAVS__"
private const val CAT_RECENTS = "__RECENTS__"
private const val ROI_ADDON_STREAM_PREFIX = "roi-stream:"

private fun sbUrl(): String {
    val r = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    return if (r.startsWith("http://") || r.startsWith("https://")) r else DEF_SB
}
private fun sbKey(): String = BuildConfig.SUPABASE_ANON_KEY.trim()

private tailrec fun Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun loadSet(prefs: android.content.SharedPreferences, key: String): List<String> =
    prefs.getString(key, "").orEmpty().split("\n").filter { it.isNotBlank() }

private fun saveSet(prefs: android.content.SharedPreferences, key: String, items: List<String>) {
    prefs.edit().putString(key, items.take(80).joinToString("\n")).apply()
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun RoiIptvScreen(onPlayChannel: (String, String, String?) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val addonEntry = remember(ctx) {
        runCatching {
            EntryPointAccessors.fromApplication(ctx.applicationContext, RoiAddonEntryPoint::class.java)
        }.getOrNull()
    }
    val profileIndex by (addonEntry?.profileManager()?.activeProfileId?.collectAsState()
        ?: remember { mutableStateOf(1) })
    val prefsName = if (profileIndex == 1) PREFS else "${PREFS}_p${profileIndex}"
    val prefs = remember(ctx, prefsName) { ctx.getSharedPreferences(prefsName, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()

    var savedUrl by remember(prefsName) { mutableStateOf(prefs.getString(K_URL, "").orEmpty()) }
    var channels by remember(prefsName) { mutableStateOf<List<RoiIptvChannel>>(emptyList()) }
    var selectedCat by remember(prefsName) { mutableStateOf(CAT_ALL) }
    var query by remember(prefsName) { mutableStateOf("") }
    var loading by remember(prefsName) { mutableStateOf(false) }
    var err by remember(prefsName) { mutableStateOf<String?>(null) }
    var showSetup by remember(prefsName) { mutableStateOf(savedUrl.isBlank()) }
    var streamFmt by remember(prefsName) { mutableStateOf(prefs.getString(K_FMT, "m3u8").orEmpty().ifBlank { "m3u8" }) }
    var expDateText by remember(prefsName) { mutableStateOf(prefs.getString(K_EXP_DATE, "").orEmpty()) }
    var clockText by remember { mutableStateOf(formatLocalClock12h()) }

    LaunchedEffect(Unit) {
        while (true) {
            clockText = formatLocalClock12h()
            delay(15_000L)
        }
    }

    var favUrls by remember(prefsName) { mutableStateOf(loadSet(prefs, K_FAVS).toSet()) }
    var recentUrls by remember(prefsName) { mutableStateOf(loadSet(prefs, K_RECENTS)) }
    var previewChannel by remember { mutableStateOf<RoiIptvChannel?>(null) }
    var playingChannel by remember { mutableStateOf<RoiIptvChannel?>(null) }
    val previewPlayer = remember(ctx) {
        runCatching {
            val httpFactory = DefaultHttpDataSource.Factory()
                .setUserAgent("IPTVSmartersPlayer")
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(30_000)
            ExoPlayer.Builder(ctx)
                .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
                .build()
                .apply { playWhenReady = true }
        }.getOrNull()
    }
    var previewPlaying by remember { mutableStateOf(false) }
    var previewLoading by remember { mutableStateOf(false) }
    var previewErr by remember { mutableStateOf(false) }
    var previewErrMsg by remember { mutableStateOf<String?>(null) }
    var isExpanded by remember { mutableStateOf(false) }
    var hudVisible by remember { mutableStateOf(true) }
    var hudNonce by remember { mutableIntStateOf(0) }
    var previewInfo by remember { mutableStateOf("") }
    var previewStreamUrl by remember { mutableStateOf<String?>(null) }
    var audioTracks by remember { mutableStateOf<List<Pair<androidx.media3.common.TrackGroup, Int>>>(emptyList()) }
    var audioTrackLabels by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedAudioIdx by remember { mutableIntStateOf(0) }
    val cacheFile = remember(ctx, profileIndex) { java.io.File(ctx.filesDir, if (profileIndex == 1) "roi_iptv_cache.m3u" else "roi_iptv_cache_p${profileIndex}.m3u") }
    val entryFocusRequester = remember { FocusRequester() }
    val expandFocusRequester = remember { FocusRequester() }
    val fullscreenRootFocus = remember { FocusRequester() }
    val channelsListState = rememberLazyListState()
    val catsListState = rememberLazyListState()
    val catsActiveFocus = remember { FocusRequester() }
    val channelsFirstFocus = remember { FocusRequester() }
    val previewExpandFocus = remember { FocusRequester() }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val toChannelsKey = if (isRtl) Key.DirectionLeft else Key.DirectionRight
    val toCatsKey = if (isRtl) Key.DirectionRight else Key.DirectionLeft
    val toPreviewKey = if (isRtl) Key.DirectionLeft else Key.DirectionRight
    val fromPreviewKey = if (isRtl) Key.DirectionRight else Key.DirectionLeft
    val firstVisibleChIdx by remember { derivedStateOf { channelsListState.firstVisibleItemIndex } }

    LaunchedEffect(isExpanded, hudNonce) {
        if (isExpanded) {
            hudVisible = true
            delay(6_000)
            hudVisible = false
        } else {
            hudVisible = true
        }
    }

    LaunchedEffect(isExpanded, hudVisible, showSetup) {
        if (isExpanded) {
            repeat(3) {
                delay(40)
                val ok = runCatching {
                    if (hudVisible) expandFocusRequester.requestFocus()
                    else fullscreenRootFocus.requestFocus()
                }.isSuccess
                if (ok) return@LaunchedEffect
            }
        } else if (!showSetup) {
            delay(60)
            runCatching { entryFocusRequester.requestFocus() }
        }
    }

    // Keep NuvioTV's in-app Ambient Mode from starting ONLY while inside Live TV (stays enabled everywhere else)
    LaunchedEffect(ctx) {
        val activity = ctx.findActivity()
        while (true) {
            activity?.onUserInteraction()
            delay(30_000)
        }
    }

    DisposableEffect(previewPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                previewLoading = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    previewErr = false
                    previewPlaying = previewPlayer?.isPlaying == true
                } else if (state == Player.STATE_IDLE || state == Player.STATE_ENDED) {
                    previewPlaying = false
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    previewPlaying = true
                    previewLoading = false
                    previewErr = false
                    val vf = previewPlayer?.videoFormat
                    if (vf != null) {
                        val res = when {
                            vf.height >= 2000 -> "4K"
                            vf.height >= 1000 -> "1080p"
                            vf.height >= 700 -> "720p"
                            vf.height > 0 -> "${vf.height}p"
                            else -> ""
                        }
                        val fps = if (vf.frameRate > 0f) "${vf.frameRate.toInt()}fps" else ""
                        val codec = when {
                            vf.sampleMimeType?.contains("hevc", true) == true || vf.sampleMimeType?.contains("h265", true) == true -> "HEVC"
                            vf.sampleMimeType?.contains("avc", true) == true || vf.sampleMimeType?.contains("h264", true) == true -> "H264"
                            else -> ""
                        }
                        previewInfo = listOf(res, fps, codec).filter { it.isNotBlank() }.joinToString(" · ")
                    }
                }
            }
            override fun onTracksChanged(tracks: Tracks) {
                val found = mutableListOf<Pair<androidx.media3.common.TrackGroup, Int>>()
                val labels = mutableListOf<String>()
                for (group in tracks.groups) {
                    if (group.type == C.TRACK_TYPE_AUDIO) {
                        for (i in 0 until group.length) {
                            if (group.isTrackSupported(i)) {
                                val fmt = group.getTrackFormat(i)
                                val lang = fmt.language?.takeIf { it.isNotBlank() && it != "und" }?.uppercase()
                                val lbl = fmt.label?.takeIf { it.isNotBlank() }
                                val name = listOfNotNull(lbl, lang).joinToString(" ").ifBlank { "تعليق ${found.size + 1}" }
                                found.add(group.mediaTrackGroup to i)
                                labels.add(name)
                            }
                        }
                    }
                }
                audioTracks = found
                audioTrackLabels = labels
                if (selectedAudioIdx >= found.size) selectedAudioIdx = 0
            }
            override fun onPlayerError(error: PlaybackException) {
                previewPlaying = false
                previewLoading = false
                previewErr = true
                previewErrMsg = error.errorCodeName
            }
        }
        previewPlayer?.addListener(listener)
        onDispose {
            previewPlayer?.removeListener(listener)
            runCatching {
                previewPlayer?.stop()
                previewPlayer?.clearMediaItems()
                previewPlayer?.clearVideoSurface()
            }
            runCatching { previewPlayer?.release() }
        }
    }

    LaunchedEffect(playingChannel?.url, showSetup, streamFmt) {
        val player = previewPlayer ?: return@LaunchedEffect
        val target = playingChannel
        if (showSetup || target == null) {
            player.stop()
            player.clearMediaItems()
            previewPlaying = false
            previewLoading = false
            previewErr = false
            return@LaunchedEffect
        }
        previewPlaying = false
        previewErr = false
        previewErrMsg = null
        previewInfo = ""
        previewStreamUrl = null
        audioTracks = emptyList()
        audioTrackLabels = emptyList()
        selectedAudioIdx = 0
        previewLoading = true
        player.stop()
        player.clearMediaItems()
        val urlRes = withContext(Dispatchers.IO) {
            runCatching {
                if (target.url.startsWith(ROI_ADDON_STREAM_PREFIX, ignoreCase = true)) {
                    resolveAddonStreamUrl(target.url.substring(ROI_ADDON_STREAM_PREFIX.length).trim(), streamFmt)
                } else {
                    applyFmt(target.url, streamFmt)
                }
            }
        }
        val streamUrl = urlRes.getOrNull()
        if (streamUrl.isNullOrBlank()) {
            previewLoading = false
            previewErr = true
            previewErrMsg = urlRes.exceptionOrNull()?.message ?: "تعذّر جلب رابط البث"
            return@LaunchedEffect
        }
        previewStreamUrl = streamUrl
        player.setMediaItem(MediaItem.fromUri(streamUrl))
        player.prepare()
        player.playWhenReady = true
    }

    var qrNonce by remember { mutableIntStateOf(0) }
    var qrCode by remember { mutableStateOf<String?>(null) }
    var qrBmp by remember { mutableStateOf<Bitmap?>(null) }
    var qrStatus by remember { mutableStateOf("جاري تجهيز الباركود...") }
    var qrErr by remember { mutableStateOf<String?>(null) }

    fun toggleFav(ch: RoiIptvChannel) {
        val next = if (favUrls.contains(ch.url)) favUrls - ch.url else favUrls + ch.url
        favUrls = next
        saveSet(prefs, K_FAVS, next.toList())
    }

    fun startPreview(ch: RoiIptvChannel) {
        if (recentUrls.firstOrNull() != ch.url) {
            val nextRecent = listOf(ch.url) + recentUrls.filter { it != ch.url }
            recentUrls = nextRecent.take(40)
            saveSet(prefs, K_RECENTS, recentUrls)
        }
        previewChannel = ch
        playingChannel = ch
    }

    fun expandChannel(ch: RoiIptvChannel) {
        startPreview(ch)
        hudVisible = true
        hudNonce++
        isExpanded = true
    }

    fun onChannelClick(ch: RoiIptvChannel) {
        if (playingChannel?.url == ch.url) {
            hudVisible = true
            hudNonce++
            isExpanded = true
        } else {
            startPreview(ch)
        }
    }

    fun load(url: String) {
        val u = url.trim()
        if (u.isBlank()) { err = "الرابط غير صالح."; return }
        loading = true; err = null
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val (cleanUrl, selectedCats) = extractRoiCats(u)
                    val xt = parseXtreamParams(cleanUrl)
                    val fmt = xt?.fourth ?: streamFmt
                    val (list, cacheRaw) = if (isManifestUrl(cleanUrl)) {
                        val addonList = fetchAddonTvChannels(cleanUrl) ?: error("الإضافة لا تحتوي قنوات بث مباشر (tv).")
                        addonList to toM3uCache(addonList)
                    } else if (xt != null) {
                        val apiRes = runCatching { fetchXtreamApi(xt.host, xt.user, xt.pass, fmt, selectedCats) }
                        val apiList = apiRes.getOrNull()
                        if (!apiList.isNullOrEmpty()) {
                            apiList to toM3uCache(apiList)
                        } else {
                            val apiErr = apiRes.exceptionOrNull()?.message ?: "فارغ"
                            val fallback = runCatching { fetchText(cleanUrl) }
                            val raw = fallback.getOrNull()
                            if (raw.isNullOrBlank()) {
                                val m3uErr = fallback.exceptionOrNull()?.message ?: "فشل"
                                error("API: $apiErr | M3U: $m3uErr")
                            }
                            val parsed = filterByGroups(parseM3u(raw), selectedCats)
                            parsed to toM3uCache(parsed)
                        }
                    } else {
                        val raw = fetchText(cleanUrl)
                        val parsed = filterByGroups(parseM3u(raw), selectedCats)
                        parsed to toM3uCache(parsed)
                    }
                    if (list.isEmpty()) error("القائمة فارغة أو الرابط غير صالح.")
                    val fetchedExp = if (xt != null) {
                        runCatching { fetchXtreamExpDate(xt.host, xt.user, xt.pass) }.getOrNull().orEmpty()
                    } else {
                        ""
                    }
                    runCatching { cacheFile.writeText(cacheRaw) }
                    val editor = prefs.edit().putString(K_URL, u).remove(K_CACHE)
                    if (fetchedExp.isNotBlank()) editor.putString(K_EXP_DATE, fetchedExp) else editor.remove(K_EXP_DATE)
                    editor.apply()
                    list to fetchedExp
                }
            }
            loading = false
            res.onSuccess { (list, fetchedExp) ->
                val newFmt = parseXtreamParams(extractRoiCats(u).first)?.fourth
                if (newFmt != null) {
                    streamFmt = newFmt
                    prefs.edit().putString(K_FMT, newFmt).apply()
                }
                expDateText = fetchedExp
                savedUrl = u
                channels = list
                selectedCat = CAT_ALL
                previewChannel = list.firstOrNull()
                playingChannel = null
                showSetup = false
                qrErr = null
            }.onFailure { e ->
                val m = e.message ?: "تعذّر تحميل القائمة."; err = m; qrErr = m
            }
        }
    }

    LaunchedEffect(profileIndex) {
        val cached = withContext(Dispatchers.IO) {
            runCatching {
                if (cacheFile.exists() && cacheFile.length() > 0L) cacheFile.readText()
                else prefs.getString(K_CACHE, null)
            }.getOrNull()
        }
        cached?.takeIf { it.isNotBlank() }?.let { raw ->
            val p = withContext(Dispatchers.Default) { parseM3u(raw) }
            if (p.isNotEmpty()) {
                channels = p
                previewChannel = p.firstOrNull()
                showSetup = false
            }
        }
        val token = addonEntry?.supabaseAuth()?.currentAccessTokenOrNull().orEmpty()
        val key = sbKey()
        if (token.isNotBlank() && key.isNotBlank()) {
            val remote = withContext(Dispatchers.IO) {
                runCatching { fetchProfileIptv(sbUrl(), key, token, profileIndex) }.getOrNull()
            }
            if (!remote.isNullOrBlank() && remote != savedUrl) {
                val rTrim = remote.trim()
                val isAddon = rTrim.startsWith("roi-addon:", ignoreCase = true) ||
                    rTrim.substringBefore("?").trimEnd('/').endsWith("/manifest.json", ignoreCase = true)
                if (isAddon) {
                    val rawAddon = rTrim.removePrefix("roi-addon:").removePrefix("ROI-ADDON:").trim()
                    val addonUrl = if (isManifestUrl(rawAddon)) rawAddon else rawAddon.trimEnd('/') + "/manifest.json"
                    val tvChannels = withContext(Dispatchers.IO) { runCatching { fetchAddonTvChannels(addonUrl) }.getOrNull() }
                    if (!tvChannels.isNullOrEmpty()) {
                        val cacheRaw = toM3uCache(tvChannels)
                        withContext(Dispatchers.IO) { runCatching { cacheFile.writeText(cacheRaw) } }
                        prefs.edit().putString(K_URL, addonUrl).remove(K_CACHE).apply()
                        savedUrl = addonUrl
                        channels = tvChannels
                        selectedCat = CAT_ALL
                        previewChannel = tvChannels.firstOrNull()
                        showSetup = false
                        qrErr = null
                        return@LaunchedEffect
                    }
                } else {
                    load(rTrim)
                    return@LaunchedEffect
                }
            }
        }
        if (savedUrl.isNotBlank() && channels.isEmpty()) {
            load(savedUrl)
        } else if (savedUrl.isNotBlank() && expDateText.isBlank()) {
            val xt = parseXtreamParams(extractRoiCats(savedUrl).first)
            if (xt != null) {
                val fetchedExp = withContext(Dispatchers.IO) {
                    runCatching { fetchXtreamExpDate(xt.host, xt.user, xt.pass) }.getOrNull().orEmpty()
                }
                if (fetchedExp.isNotBlank()) {
                    expDateText = fetchedExp
                    prefs.edit().putString(K_EXP_DATE, fetchedExp).apply()
                }
            }
        }
    }

    LaunchedEffect(showSetup, qrNonce) {
        if (!showSetup) return@LaunchedEffect
        qrCode = null; qrBmp = null; qrErr = null; qrStatus = "جاري تجهيز الباركود..."
        val key = sbKey()
        if (key.isBlank()) { qrErr = "مفتاح Supabase غير مضبوط."; return@LaunchedEffect }
        val created = withContext(Dispatchers.IO) { runCatching { createQr(sbUrl(), key) } }
        val code = created.getOrNull()
        if (code.isNullOrBlank()) { qrErr = created.exceptionOrNull()?.message ?: "تعذّر إنشاء الباركود."; return@LaunchedEffect }
        val link = "$PORTAL?code=${withContext(Dispatchers.Default) { URLEncoder.encode(code, "UTF-8") }}"
        qrBmp = withContext(Dispatchers.Default) { runCatching { QrCodeGenerator.generate(link, 512, 2) }.getOrNull() }
        qrCode = code
        qrStatus = "امسح الباركود بجوالك لإضافة اشتراكك"
        repeat(200) {
            delay(3000)
            val tok = addonEntry?.supabaseAuth()?.currentAccessTokenOrNull().orEmpty()
            val direct = if (tok.isNotBlank()) {
                withContext(Dispatchers.IO) { runCatching { fetchProfileIptv(sbUrl(), key, tok, profileIndex) }.getOrNull() }
                    ?.takeIf { it.isNotBlank() && it != savedUrl }
            } else null
            val polled = direct ?: withContext(Dispatchers.IO) { runCatching { pollQr(sbUrl(), key, code) }.getOrNull() }
            if (!polled.isNullOrBlank()) {
                val pTrim = polled.trim()
                val isAddon = pTrim.startsWith("roi-addon:", ignoreCase = true) ||
                    pTrim.substringBefore("?").trimEnd('/').endsWith("/manifest.json", ignoreCase = true)
                if (isAddon) {
                    val rawAddon = pTrim.removePrefix("roi-addon:").removePrefix("ROI-ADDON:").trim()
                    val addonUrl = if (isManifestUrl(rawAddon)) rawAddon else rawAddon.trimEnd('/') + "/manifest.json"
                    qrStatus = "جاري فحص الإضافة..."
                    val tvChannels = withContext(Dispatchers.IO) {
                        runCatching { fetchAddonTvChannels(addonUrl) }.getOrNull()
                    }
                    if (!tvChannels.isNullOrEmpty()) {
                        val cacheRaw = toM3uCache(tvChannels)
                        withContext(Dispatchers.IO) { runCatching { cacheFile.writeText(cacheRaw) } }
                        prefs.edit().putString(K_URL, addonUrl).remove(K_CACHE).apply()
                        val tok = addonEntry?.supabaseAuth()?.currentAccessTokenOrNull().orEmpty()
                        if (tok.isNotBlank() && key.isNotBlank()) {
                            withContext(Dispatchers.IO) { runCatching { saveProfileIptv(sbUrl(), key, tok, profileIndex, addonUrl) } }
                        }
                        savedUrl = addonUrl
                        channels = tvChannels
                        selectedCat = CAT_ALL
                        previewChannel = tvChannels.firstOrNull()
                        showSetup = false
                        qrErr = null
                        qrStatus = "تمت إضافة القنوات في صفحة البث المباشر بنجاح! ✅"
                        return@LaunchedEffect
                    }
                    val added = runCatching { addonEntry?.addonPreferences()?.addAddon(addonUrl) ?: false }.getOrDefault(false)
                    qrErr = null
                    qrStatus = if (added) "تم تفعيل الإضافة وإضافتها للتطبيق بنجاح! ✅" else "الإضافة مفعّلة مسبقاً أو تعذّرت إضافتها."
                    return@LaunchedEffect
                }
                qrStatus = "تم استلام القائمة! جاري التحميل..."
                val tok = addonEntry?.supabaseAuth()?.currentAccessTokenOrNull().orEmpty()
                if (tok.isNotBlank() && key.isNotBlank()) {
                    withContext(Dispatchers.IO) { runCatching { saveProfileIptv(sbUrl(), key, tok, profileIndex, pTrim) } }
                }
                load(pTrim)
                return@LaunchedEffect
            }
        }
        qrStatus = "انتهت صلاحية الرمز، اضغط تجديد الباركود."
    }

    fun safeClose() {
        runCatching {
            previewPlayer?.stop()
            previewPlayer?.clearMediaItems()
            previewPlayer?.clearVideoSurface()
        }
        onClose()
    }

    BackHandler { when { isExpanded -> isExpanded = false; showSetup && channels.isNotEmpty() -> showSetup = false; else -> safeClose() } }

    val groupCounts: List<Pair<String, Int>> by produceState(initialValue = emptyList(), channels) {
        value = withContext(Dispatchers.Default) {
            channels.groupingBy { it.group.ifBlank { "عام" } }.eachCount().entries.map { it.key to it.value }
        }
    }
    val recentCount by produceState(initialValue = 0, channels, recentUrls) {
        value = withContext(Dispatchers.Default) {
            val set = recentUrls.toSet()
            channels.count { set.contains(it.url) }
        }
    }
    val recentKey = if (selectedCat == CAT_RECENTS) recentUrls else emptyList()
    val favKey = if (selectedCat == CAT_FAVS) favUrls else emptySet()
    val filtered by produceState(initialValue = emptyList<RoiIptvChannel>(), channels, selectedCat, query, favKey, recentKey) {
        val q = normalizeSearch(query)
        val tokens = if (q.isEmpty()) emptyList() else q.split(' ').filter { it.isNotBlank() }
        if (q.isNotEmpty()) delay(150)
        value = withContext(Dispatchers.Default) {
            val base = when (selectedCat) {
                CAT_ALL -> channels
                CAT_FAVS -> channels.filter { favKey.contains(it.url) }
                CAT_RECENTS -> {
                    val map = channels.associateBy { it.url }
                    recentKey.mapNotNull { map[it] }
                }
                else -> channels.filter { it.group.ifBlank { "عام" } == selectedCat }
            }
            if (tokens.isEmpty()) {
                base
            } else {
                val exactPrefix = mutableListOf<RoiIptvChannel>()
                val nameContainsPhrase = mutableListOf<RoiIptvChannel>()
                val nameContainsAllTokens = mutableListOf<RoiIptvChannel>()
                for (ch in base) {
                    val nName = normalizeSearch(ch.name)
                    when {
                        nName.startsWith(q) -> exactPrefix.add(ch)
                        nName.contains(q) -> nameContainsPhrase.add(ch)
                        tokens.size > 1 && tokens.all { nName.contains(it) } -> nameContainsAllTokens.add(ch)
                    }
                }
                exactPrefix + nameContainsPhrase + nameContainsAllTokens
            }
        }
    }

    LaunchedEffect(selectedCat, query) {
        channelsListState.scrollToItem(0)
    }

    LaunchedEffect(filtered) {
        if (previewChannel == null || (filtered.isNotEmpty() && filtered.none { it.url == previewChannel?.url })) {
            previewChannel = filtered.firstOrNull()
        }
    }

    Dialog(
        onDismissRequest = {
            when {
                isExpanded -> isExpanded = false
                showSetup && channels.isNotEmpty() -> showSetup = false
                else -> safeClose()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BgTop, BgBot)))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .focusProperties { canFocus = !isExpanded }
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            // Top Header Bar
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BrandWordmark()
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("بث مباشر", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                if (channels.isNotEmpty()) "${filtered.size} قناة" else "ربط بالباركود فقط",
                                color = Muted,
                                fontSize = 12.sp
                            )
                            if (!showSetup && expDateText.isNotBlank()) {
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(RowBg)
                                        .border(1.dp, BorderSub, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        "انتهاء الاشتراك: $expDateText",
                                        color = Lav,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(RowBg)
                                    .border(1.dp, BorderSub, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    clockText,
                                    color = Ring,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (!showSetup && channels.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        RoiInput(query, { query = it }, "ابحث عن قناة...", Modifier.width(230.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (savedUrl.isNotBlank() && !showSetup) {
                        PillBtn(if (streamFmt == "m3u8") "HLS" else "TS", true) {
                            val next = if (streamFmt == "m3u8") "ts" else "m3u8"
                            streamFmt = next
                            prefs.edit().putString(K_FMT, next).apply()
                        }
                        PillBtn(if (loading) "تحديث..." else "تحديث", false) { if (!loading) load(savedUrl) }
                    }
                    PillBtn(if (showSetup && channels.isNotEmpty()) "إلغاء" else "تغيير القائمة (QR)", showSetup) {
                        showSetup = !(showSetup && channels.isNotEmpty())
                    }
                    PillBtn("رجوع", false, onClick = ::safeClose)
                }
            }

            Spacer(Modifier.height(14.dp))

            if (showSetup) {
                SetupPanel(
                    qrCode = qrCode,
                    qrBmp = qrBmp,
                    qrStatus = qrStatus,
                    qrErr = qrErr,
                    loading = loading,
                    onRefresh = { qrNonce++ },
                    onClear = if (savedUrl.isNotBlank()) ({
                        runCatching { cacheFile.delete() }
                        prefs.edit().clear().apply()
                        savedUrl = ""
                        expDateText = ""
                        channels = emptyList()
                        favUrls = emptySet()
                        recentUrls = emptyList()
                        previewPlayer?.stop()
                        previewPlayer?.clearMediaItems()
                        previewPlaying = false
                        isExpanded = false
                        previewChannel = null
                        playingChannel = null
                        err = null
                        qrErr = null
                        qrNonce++
                    }) else null
                )
            } else {
                err?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = Color(0xFFFF6E6E), fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                }
                // Classic 3-Column IPTV Layout (Categories | Channels | Preview)
                Row(
                    Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Column 1: Categories
                    Column(
                        Modifier
                            .width(220.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .background(PanelBg)
                            .border(1.dp, BorderSub, RoundedCornerShape(14.dp))
                            .padding(8.dp)
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.key == toChannelsKey) {
                                    if (filtered.isNotEmpty()) {
                                        runCatching { channelsFirstFocus.requestFocus() }
                                        return@onPreviewKeyEvent true
                                    }
                                }
                                false
                            }
                    ) {
                        LazyColumn(state = catsListState, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            item {
                                val allMod = Modifier
                                    .focusRequester(entryFocusRequester)
                                    .let { if (selectedCat == CAT_ALL) it.focusRequester(catsActiveFocus) else it }
                                CatRow("الكل", channels.size, selectedCat == CAT_ALL, allMod) { selectedCat = CAT_ALL }
                            }
                            item {
                                val favMod = if (selectedCat == CAT_FAVS) Modifier.focusRequester(catsActiveFocus) else Modifier
                                CatRow("المفضلة ★", favUrls.size, selectedCat == CAT_FAVS, favMod) { selectedCat = CAT_FAVS }
                            }
                            item {
                                val recMod = if (selectedCat == CAT_RECENTS) Modifier.focusRequester(catsActiveFocus) else Modifier
                                CatRow("شوهدت مؤخراً", recentCount, selectedCat == CAT_RECENTS, recMod) { selectedCat = CAT_RECENTS }
                            }
                            item {
                                Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(BorderSub))
                            }
                            items(groupCounts) { (gName, count) ->
                                val gMod = if (selectedCat == gName) Modifier.focusRequester(catsActiveFocus) else Modifier
                                CatRow(gName, count, selectedCat == gName, gMod) { selectedCat = gName }
                            }
                        }
                    }

                    // Column 2: Numbered Channel List
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .background(PanelBg)
                            .border(1.dp, BorderSub, RoundedCornerShape(14.dp))
                            .padding(8.dp)
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown) {
                                    if (ev.key == toCatsKey) {
                                        val ok = runCatching { catsActiveFocus.requestFocus() }.isSuccess
                                        if (!ok) runCatching { entryFocusRequester.requestFocus() }
                                        return@onPreviewKeyEvent true
                                    }
                                    if (ev.key == toPreviewKey && previewChannel != null) {
                                        runCatching { previewExpandFocus.requestFocus() }
                                        return@onPreviewKeyEvent true
                                    }
                                }
                                false
                            }
                    ) {
                        if (filtered.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    if (loading) "جاري تحميل القنوات..." else "لا توجد قنوات في هذا القسم",
                                    color = Muted,
                                    fontSize = 14.sp
                                )
                            }
                        } else {
                            val targetChFocusIdx = remember(filtered, previewChannel?.url, firstVisibleChIdx) {
                                val selIdx = filtered.indexOfFirst { it.url == previewChannel?.url }
                                if (selIdx in firstVisibleChIdx..(firstVisibleChIdx + 10)) selIdx
                                else firstVisibleChIdx.coerceIn(0, (filtered.size - 1).coerceAtLeast(0))
                            }
                            LazyColumn(state = channelsListState, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                itemsIndexed(filtered, key = { idx, _ -> idx }) { idx, ch ->
                                    val rowMod = if (idx == targetChFocusIdx) Modifier.focusRequester(channelsFirstFocus) else Modifier
                                    ChannelListRow(
                                        index = idx + 1,
                                        ch = ch,
                                        isSelected = playingChannel?.url == ch.url || previewChannel?.url == ch.url,
                                        isFav = favUrls.contains(ch.url),
                                        onFocus = { if (previewChannel?.url != ch.url) previewChannel = ch },
                                        onClick = { onChannelClick(ch) },
                                        modifier = rowMod
                                    )
                                }
                            }
                        }
                    }

                    // Column 3: Preview & Controls (locked on playingChannel while browsing other channels)
                    val pCh = playingChannel ?: previewChannel
                    Column(
                        Modifier
                            .width(340.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .background(PanelBg)
                            .border(1.dp, BorderSub, RoundedCornerShape(14.dp))
                            .padding(16.dp)
                            .onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.key == fromPreviewKey && filtered.isNotEmpty()) {
                                    runCatching { channelsFirstFocus.requestFocus() }
                                    return@onPreviewKeyEvent true
                                }
                                false
                            },
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF0A0812))
                                    .border(1.dp, BorderSub, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                val isFocusedPlaying = pCh != null && playingChannel?.url == pCh.url
                                if (!isExpanded && isFocusedPlaying && previewPlayer != null) {
                                    AndroidView(
                                        factory = { viewCtx ->
                                            PlayerView(viewCtx).apply {
                                                useController = false
                                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                                keepScreenOn = true
                                                player = previewPlayer
                                            }
                                        },
                                        update = { pv ->
                                            if (pv.player !== previewPlayer) pv.player = previewPlayer
                                        },
                                        onRelease = { pv ->
                                            pv.player = null
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (!isFocusedPlaying || !previewPlaying) {
                                    Box(
                                        Modifier.fillMaxSize().background(Color(0xFF0A0812).copy(0.88f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (pCh != null) {
                                            RoiChannelLogo(ch = pCh, modifier = Modifier.fillMaxSize().padding(18.dp), isLarge = true)
                                        } else {
                                            Text(
                                                text = "TV",
                                                color = Ring,
                                                fontSize = 34.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (pCh != null) {
                                            val hintText = when {
                                                !isFocusedPlaying -> "اضغط OK لتشغيل القناة"
                                                previewErr -> previewErrMsg ?: "تعذّر التشغيل"
                                                previewLoading -> "جاري التشغيل..."
                                                else -> null
                                            }
                                            if (hintText != null) {
                                                Box(
                                                    Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .padding(bottom = 8.dp, start = 8.dp, end = 8.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color.Black.copy(0.75f))
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                ) {
                                                    Text(
                                                        text = hintText,
                                                        color = if (isFocusedPlaying && previewErr) Color(0xFFFF6E6E) else Lav,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (pCh != null) {
                                Text(
                                    text = pCh.name,
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Violet.copy(0.25f))
                                        .border(1.dp, Ring.copy(0.45f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = pCh.group.ifBlank { "عام" },
                                        color = Lav,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (previewInfo.isNotBlank()) {
                                    Text(
                                        text = "$previewInfo · ${if (streamFmt == "m3u8") "HLS" else "TS"}",
                                        color = Muted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            } else {
                                Text("اختر قناة للمعاينة", color = Muted, fontSize = 14.sp)
                            }
                        }

                        if (pCh != null) {
                            val isPlayingThis = playingChannel?.url == pCh.url
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (isPlayingThis) {
                                    PillBtn("⛶ تكبير الشاشة", true, Modifier.fillMaxWidth().focusRequester(previewExpandFocus)) { expandChannel(pCh) }
                                } else {
                                    PillBtn("▶ تشغيل القناة", true, Modifier.fillMaxWidth().focusRequester(previewExpandFocus)) { startPreview(pCh) }
                                    PillBtn("⛶ تكبير الشاشة", false, Modifier.fillMaxWidth()) { expandChannel(pCh) }
                                }
                                val isFav = favUrls.contains(pCh.url)
                                PillBtn(
                                    if (isFav) "★ إزالة من المفضلة" else "☆ إضافة إلى المفضلة",
                                    isFav,
                                    Modifier.fillMaxWidth()
                                ) { toggleFav(pCh) }
                            }
                        }
                    }
                }
            }
        }

        if (isExpanded && previewPlayer != null) {
            val activeCh = playingChannel ?: previewChannel
            val curIdx = remember(filtered, activeCh?.url) {
                filtered.indexOfFirst { it.url == activeCh?.url }.coerceAtLeast(0)
            }
            val isFavActive = activeCh != null && favUrls.contains(activeCh.url)
            val metaParts = listOf(
                previewInfo,
                if (streamFmt == "m3u8") "HLS" else "TS"
            ).filter { it.isNotBlank() }.joinToString(" · ")

            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .focusRequester(fullscreenRootFocus)
                    .focusable()
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown) {
                            val k = ev.key
                            if (k == Key.Back || k == Key.Escape) return@onPreviewKeyEvent false
                            if (!hudVisible) {
                                hudVisible = true
                                hudNonce++
                                return@onPreviewKeyEvent true
                            }
                            hudNonce++
                        }
                        false
                    }
            ) {
                AndroidView(
                    factory = { viewCtx ->
                        PlayerView(viewCtx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                            keepScreenOn = true
                            player = previewPlayer
                        }
                    },
                    update = { pv ->
                        if (pv.player !== previewPlayer) pv.player = previewPlayer
                    },
                    onRelease = { pv ->
                        pv.player = null
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (!previewPlaying) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = when {
                                    previewErr -> "تعذّر تشغيل القناة: ${previewErrMsg ?: "خطأ في البث"}"
                                    previewLoading -> "جاري تحميل البث..."
                                    else -> "جاري تجهيز القناة..."
                                },
                                color = if (previewErr) Color(0xFFFF6E6E) else Lav,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // NuvioTV-style top gradient bar (instant toggle, zero SurfaceView flicker)
                if (hudVisible) {
                    Row(
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color(0xD90A0812), Color.Transparent)))
                            .padding(horizontal = 32.dp, vertical = 22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (activeCh != null && (isBeinChannel(activeCh) || !activeCh.logo.isNullOrBlank())) {
                                Box(
                                    Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xAA161224))
                                        .border(1.dp, Ring.copy(0.35f), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    RoiChannelLogo(ch = activeCh, modifier = Modifier.fillMaxSize().padding(3.dp), isLarge = false)
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = activeCh?.name.orEmpty(),
                                        color = Color.White,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                }
                                val subLine = listOfNotNull(
                                    activeCh?.group?.takeIf { it.isNotBlank() },
                                    metaParts.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                if (subLine.isNotBlank()) {
                                    Text(
                                        text = subLine,
                                        color = Lav.copy(0.85f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                    }
                }

                // NuvioTV-style bottom gradient controls bar (single row: Left/Right navigates everything)
                if (hudVisible) {
                    Row(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE60A0812))))
                            .padding(horizontal = 32.dp, vertical = 22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PillBtn("↗ تصدير", false) {
                                val targetUrl = previewStreamUrl
                                    ?: activeCh?.url?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                                if (!targetUrl.isNullOrBlank()) {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        ctx.startActivity(intent)
                                    }.onFailure {
                                        err = "تعذّر فتح الرابط في متصفح الجهاز."
                                    }
                                }
                                hudNonce++
                            }
                            if (audioTracks.size > 1) {
                                val activeAudioLabel = audioTrackLabels.getOrNull(selectedAudioIdx) ?: "تعليق ${selectedAudioIdx + 1}"
                                PillBtn("🔊 $activeAudioLabel (${selectedAudioIdx + 1}/${audioTracks.size})", false) {
                                    val nextIdx = (selectedAudioIdx + 1) % audioTracks.size
                                    selectedAudioIdx = nextIdx
                                    val (tg, ti) = audioTracks[nextIdx]
                                    previewPlayer.trackSelectionParameters = previewPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(tg, listOf(ti)))
                                        .build()
                                    hudNonce++
                                }
                            } else if (audioTracks.size == 1) {
                                val activeAudioLabel = audioTrackLabels.firstOrNull() ?: "تعليق 1"
                                PillBtn("🔊 $activeAudioLabel", false) {
                                    hudNonce++
                                }
                            }
                            if (activeCh != null) {
                                PillBtn(if (isFavActive) "★ بالمفضلة" else "☆ مفضلة", isFavActive) {
                                    toggleFav(activeCh)
                                    hudNonce++
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (filtered.isNotEmpty()) {
                                Text(
                                    text = "${curIdx + 1} / ${filtered.size}",
                                    color = Muted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                            PillBtn(
                                label = if (streamFmt == "m3u8") "HLS" else "TS",
                                active = false
                            ) {
                                val next = if (streamFmt == "m3u8") "ts" else "m3u8"
                                streamFmt = next
                                prefs.edit().putString(K_FMT, next).apply()
                                hudNonce++
                            }
                            PillBtn("تصغير الشاشة", true, Modifier.focusRequester(expandFocusRequester)) { isExpanded = false }
                        }
                    }
                }
            }
        }
    }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SetupPanel(
    qrCode: String?,
    qrBmp: Bitmap?,
    qrStatus: String,
    qrErr: String?,
    loading: Boolean,
    onRefresh: () -> Unit,
    onClear: (() -> Unit)?
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .fillMaxWidth(0.88f)
                .clip(RoundedCornerShape(22.dp))
                .background(CardBg)
                .border(1.dp, BorderSub, RoundedCornerShape(22.dp))
                .padding(32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(36.dp)
        ) {
            Box(
                Modifier
                    .size(230.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (qrBmp != null) Color.White else Color(0xFF231D38))
                    .border(2.dp, Ring.copy(0.65f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (qrBmp != null) {
                    Image(qrBmp.asImageBitmap(), "QR", Modifier.fillMaxSize().padding(12.dp), contentScale = ContentScale.Fit)
                } else {
                    Text(
                        if (!qrErr.isNullOrBlank()) "تعذّر التوليد" else "جاري التحضير...",
                        color = Lav,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("ربط اشتراك القنوات بالباركود", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(
                    "1. وجّه كاميرا جوالك نحو الباركود.\n2. أدخل بيانات اشتراكك في الصفحة.\n3. اضغط إرسال وستظهر قنواتك هنا تلقائيًا.",
                    color = Lav,
                    fontSize = 15.sp,
                    lineHeight = 24.sp
                )
                qrCode?.let {
                    Text("الرمز: $it", color = Ring, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Text(if (loading) "جاري تحميل القنوات..." else qrStatus, color = Muted, fontSize = 13.sp)
                qrErr?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = Color(0xFFFF6E6E), fontSize = 13.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PillBtn("تجديد الباركود", true, onClick = onRefresh)
                    if (onClear != null) PillBtn("مسح القائمة", false, onClick = onClear)
                }
            }
        }
    }
}

private fun isBeinChannel(ch: RoiIptvChannel): Boolean {
    val text = normalizeSearch("${ch.name} ${ch.group}")
    return text.contains("bein") || text.contains("be in") || text.contains("بي ان") || text.contains("بين سبورت")
}

@Composable
private fun RoiChannelLogo(ch: RoiIptvChannel, modifier: Modifier = Modifier, isLarge: Boolean = false) {
    if (isBeinChannel(ch)) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(if (isLarge) 16.dp else 6.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF4B2575), Violet, Color(0xFF2B144A))))
                .border(
                    width = if (isLarge) 2.dp else 1.dp,
                    color = Ring.copy(0.85f),
                    shape = RoundedCornerShape(if (isLarge) 16.dp else 6.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isLarge) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(Lav)
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text("Roi", color = Color(0xFF5D3494), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Text("×", color = Lav.copy(0.85f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("beIN", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text("SPORTS", color = Lav.copy(0.9f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp)
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text("Roi", color = Lav, fontSize = 7.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    Text("beIN", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                }
            }
        }
    } else if (!ch.logo.isNullOrBlank()) {
        AsyncImage(
            model = ch.logo,
            contentDescription = ch.name,
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
    } else {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                text = ch.name.take(if (isLarge) 3 else 2).uppercase(),
                color = Ring,
                fontSize = if (isLarge) 34.sp else 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CatRow(title: String, count: Int, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val sh = RoundedCornerShape(9.dp)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(sh),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (active) Violet.copy(0.65f) else RowBg,
            focusedContainerColor = Violet,
            contentColor = if (active) Color.White else Lav,
            focusedContentColor = Color.White
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, if (active) Ring else BorderSub), shape = sh),
            focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = sh)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Text(
                text = count.toString(),
                color = if (active) Color.White else Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ChannelListRow(
    index: Int,
    ch: RoiIptvChannel,
    isSelected: Boolean,
    isFav: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sh = RoundedCornerShape(9.dp)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(sh),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isSelected) Violet.copy(0.32f) else RowBg,
            focusedContainerColor = Violet.copy(0.75f),
            contentColor = Lav,
            focusedContentColor = Color.White
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, if (isSelected) Ring else BorderSub), shape = sh),
            focusedBorder = Border(BorderStroke(2.dp, Ring), shape = sh)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.015f),
        modifier = modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onFocus() }.clickable(onClick = onClick)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = index.toString(),
                color = if (isSelected) Color.White else Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.width(34.dp),
                textAlign = TextAlign.Center
            )
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFF0E0B18)),
                contentAlignment = Alignment.Center
            ) {
                RoiChannelLogo(ch = ch, modifier = Modifier.fillMaxSize().padding(2.dp), isLarge = false)
            }
            Text(
                text = ch.name,
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isFav) {
                Text("★", color = Ring, fontSize = 14.sp)
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PillBtn(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val sh = RoundedCornerShape(10.dp)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(sh),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (active) Violet.copy(0.65f) else Color(0xFF1E192E),
            focusedContainerColor = Violet,
            contentColor = if (active) Color.White else Lav,
            focusedContentColor = Color.White
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, if (active) Ring else BorderSub), shape = sh),
            focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = sh)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        modifier = modifier.clickable(onClick = onClick)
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
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF120F1D))
            .border(1.5.dp, bd, RoundedCornerShape(10.dp))
            .onFocusChanged { f = it.isFocused }
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        if (value.isEmpty()) Text(hint, color = Muted.copy(0.65f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicTextField(
            value,
            onChange,
            singleLine = true,
            cursorBrush = SolidColor(Ring),
            visualTransformation = if (isPwd) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = if (isPwd) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
            modifier = Modifier.fillMaxWidth()
        )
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

private fun userRpc(base: String, key: String, token: String, name: String, body: String): String {
    val req = Request.Builder().url("$base/rest/v1/rpc/$name").post(body.toRequestBody(JsonType))
        .header("apikey", key).header("Authorization", "Bearer $token").header("Accept", "application/json").build()
    Http.newCall(req).execute().use { r ->
        val t = r.body?.string().orEmpty()
        if (!r.isSuccessful) error("HTTP ${r.code}: ${t.take(180)}")
        return t.trim()
    }
}

private fun fetchProfileIptv(base: String, key: String, token: String, profileIndex: Int): String? {
    val body = JSONObject().put("p_profile_index", profileIndex).toString()
    val raw = userRpc(base, key, token, "roi_user_get_profile_iptv", body)
    if (raw.isBlank() || raw == "null" || raw == "{}" || raw == "[]") return null
    val o = when { raw.startsWith("{") -> JSONObject(raw); raw.startsWith("[") -> JSONArray(raw).optJSONObject(0); else -> null } ?: return null
    return o.optString("url").trim().takeIf { it.isNotBlank() && it != "null" }
}

private fun saveProfileIptv(base: String, key: String, token: String, profileIndex: Int, url: String) {
    val body = JSONObject().put("p_profile_index", profileIndex).put("p_url", url).toString()
    userRpc(base, key, token, "roi_user_set_profile_iptv", body)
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
            if (line.startsWith("http://", true) || line.startsWith("https://", true) || line.startsWith(ROI_ADDON_STREAM_PREFIX, true)) out.add(RoiIptvChannel(name.ifBlank { "قناة ${out.size + 1}" }, line, logo, grp))
            name = ""; logo = null; grp = "عام"
        }
    }
    return out
}

private data class XtParams(val host: String, val user: String, val pass: String, val fourth: String)

private fun extractRoiCats(rawUrl: String): Pair<String, Set<String>> {
    val idx = rawUrl.indexOf('?')
    if (idx < 0) return rawUrl to emptySet()
    val base = rawUrl.substring(0, idx)
    val q = rawUrl.substring(idx + 1)
    val kept = mutableListOf<String>()
    val cats = mutableSetOf<String>()
    for (part in q.split("&")) {
        if (part.isBlank()) continue
        val eq = part.indexOf('=')
        val k = if (eq > 0) part.substring(0, eq) else part
        val v = if (eq > 0) URLDecoder.decode(part.substring(eq + 1), "UTF-8") else ""
        if (k.equals("roi_cats", ignoreCase = true)) {
            v.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { cats.add(it) }
        } else kept.add(part)
    }
    return (if (kept.isEmpty()) base else "$base?${kept.joinToString("&")}") to cats
}

private fun filterByGroups(list: List<RoiIptvChannel>, cats: Set<String>): List<RoiIptvChannel> =
    if (cats.isEmpty()) list else list.filter { it.group in cats }.ifEmpty { list }

private fun applyFmt(url: String, fmt: String): String =
    if (url.contains("/live/") && (url.endsWith(".m3u8") || url.endsWith(".ts")))
        url.replace(Regex("""\.(m3u8|ts)$"""), ".$fmt")
    else url

private fun parseXtreamParams(url: String): XtParams? {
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
        val out = if (q["output"].equals("ts", ignoreCase = true)) "ts" else "m3u8"
        if (user.isBlank() || pass.isBlank()) null else XtParams(host, user, pass, out)
    }.getOrNull()
}

private fun normalizeSearch(raw: String): String {
    val sb = StringBuilder(raw.length)
    for (ch in raw.lowercase()) {
        when (ch) {
            'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
            'ى' -> sb.append('ي')
            'ة' -> sb.append('ه')
            'ؤ' -> sb.append('و')
            'ئ' -> sb.append('ي')
            '\u064B', '\u064C', '\u064D', '\u064E', '\u064F', '\u0650', '\u0651', '\u0652', '\u0670', '\u0640' -> Unit
            else -> sb.append(ch)
        }
    }
    return sb.toString().replace(Regex("\\s+"), " ").trim()
}

private fun fetchXtreamApi(host: String, user: String, pass: String, fmt: String, selectedCats: Set<String>): List<RoiIptvChannel> {
    val eu = URLEncoder.encode(user, "UTF-8")
    val ep = URLEncoder.encode(pass, "UTF-8")
    val catOrder = mutableListOf<String>()
    val catsMap = LinkedHashMap<String, String>()
    runCatching {
        val cText = fetchText("$host/player_api.php?username=$eu&password=$ep&action=get_live_categories")
        val cArr = JSONArray(cText)
        for (i in 0 until cArr.length()) {
            val o = cArr.optJSONObject(i) ?: continue
            val id = o.optString("category_id").trim()
            val nm = o.optString("category_name").trim()
            if (id.isNotBlank() && nm.isNotBlank()) {
                catsMap[id] = nm
                if (!catOrder.contains(nm)) catOrder.add(nm)
            }
        }
    }
    val sText = fetchText("$host/player_api.php?username=$eu&password=$ep&action=get_live_streams")
    val sArr = JSONArray(sText)
    val catRank = catOrder.withIndex().associate { it.value to it.index }
    val out = mutableListOf<RoiIptvChannel>()
    for (i in 0 until sArr.length()) {
        val o = sArr.optJSONObject(i) ?: continue
        val cid = o.optString("category_id").trim()
        if (selectedCats.isNotEmpty() && cid !in selectedCats) continue
        val sid = o.optString("stream_id").trim()
        if (sid.isBlank()) continue
        val nm = o.optString("name").trim().ifBlank { "قناة ${out.size + 1}" }
        val logo = o.optString("stream_icon").trim().takeIf { it.startsWith("http") }
        val grp = catsMap[cid] ?: "عام"
        out.add(RoiIptvChannel(nm, "$host/live/$eu/$ep/$sid.$fmt", logo, grp))
    }
    return if (catRank.isNotEmpty()) {
        out.sortedBy { catRank[it.group] ?: Int.MAX_VALUE }
    } else {
        out
    }
}

private fun toM3uCache(list: List<RoiIptvChannel>): String = buildString {
    append("#EXTM3U\n")
    for (ch in list) {
        val lg = ch.logo?.replace("\"", "").orEmpty()
        val gp = ch.group.replace("\"", "")
        append("#EXTINF:-1 tvg-logo=\"$lg\" group-title=\"$gp\",${ch.name}\n${ch.url}\n")
    }
}

private fun isManifestUrl(url: String): Boolean =
    url.substringBefore("?").trimEnd('/').endsWith("/manifest.json", ignoreCase = true)

private fun fetchAddonTvChannels(manifestUrl: String): List<RoiIptvChannel>? {
    val cleanManifest = manifestUrl.trim()
    val rawManifest = fetchText(cleanManifest)
    val manifest = JSONObject(rawManifest)
    val catalogs = manifest.optJSONArray("catalogs") ?: return null
    val base = cleanManifest.substringBefore("?").trimEnd('/').removeSuffix("/manifest.json")
    val out = mutableListOf<RoiIptvChannel>()
    var foundTvCatalog = false
    for (i in 0 until catalogs.length()) {
        val cat = catalogs.optJSONObject(i) ?: continue
        val type = cat.optString("type").trim()
        if (!type.equals("tv", ignoreCase = true)) continue
        val catId = cat.optString("id").trim()
        if (catId.isBlank()) continue
        foundTvCatalog = true
        val catName = cat.optString("name").trim().ifBlank { "عام" }
        val encodedCat = URLEncoder.encode(catId, "UTF-8").replace("+", "%20")
        val catRaw = runCatching { fetchText("$base/catalog/tv/$encodedCat.json") }.getOrNull() ?: continue
        val metas = JSONObject(catRaw).optJSONArray("metas") ?: continue
        for (j in 0 until metas.length()) {
            val m = metas.optJSONObject(j) ?: continue
            val id = m.optString("id").trim()
            if (id.isBlank()) continue
            val name = m.optString("name").trim().ifBlank { "قناة ${out.size + 1}" }
            val logo = m.optString("poster").trim().takeIf { it.startsWith("http") }
            val genres = m.optJSONArray("genres")
            val grp = (0 until (genres?.length() ?: 0))
                .firstNotNullOfOrNull { idx -> genres?.optString(idx)?.trim()?.takeIf { it.isNotBlank() } }
                ?: catName
            val encodedId = URLEncoder.encode(id, "UTF-8").replace("+", "%20")
            val streamEndpoint = "$ROI_ADDON_STREAM_PREFIX$base/stream/tv/$encodedId.json"
            out.add(RoiIptvChannel(name, streamEndpoint, logo, grp))
        }
    }
    return if (foundTvCatalog) out else null
}

private fun resolveAddonStreamUrl(streamEndpoint: String, preferredFmt: String): String {
    val raw = fetchText(streamEndpoint)
    val streams = JSONObject(raw).optJSONArray("streams") ?: error("لا يوجد رابط بث لهذه القناة.")
    val urls = mutableListOf<String>()
    for (i in 0 until streams.length()) {
        val s = streams.optJSONObject(i) ?: continue
        val u = s.optString("url").trim()
        if (u.startsWith("http://", true) || u.startsWith("https://", true)) urls.add(u)
    }
    if (urls.isEmpty()) error("لا يوجد رابط بث متاح لهذه القناة.")
        val match = urls.firstOrNull { it.substringBefore("?").endsWith(".$preferredFmt", ignoreCase = true) }
    return match ?: urls.first()
}


private fun formatLocalClock12h(): String {
    val tz = java.util.TimeZone.getDefault()
    val cal = java.util.Calendar.getInstance(tz)
    val sdf = java.text.SimpleDateFormat("h:mm", java.util.Locale.US)
    sdf.timeZone = tz
    val period = if (cal.get(java.util.Calendar.AM_PM) == java.util.Calendar.AM) "ص" else "م"
    return "${sdf.format(cal.time)} $period"
}

private fun formatExpDate(raw: String?): String {
    val cleaned = raw?.trim().orEmpty()
    if (cleaned.isBlank() || cleaned.equals("null", ignoreCase = true) || cleaned == "0") return ""
    val epochSec = cleaned.toLongOrNull() ?: return ""
    if (epochSec <= 0L) return ""
    val sdf = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.US)
    sdf.timeZone = java.util.TimeZone.getDefault()
    return sdf.format(java.util.Date(epochSec * 1000L))
}

private fun fetchXtreamExpDate(host: String, user: String, pass: String): String {
    val eu = URLEncoder.encode(user, "UTF-8")
    val ep = URLEncoder.encode(pass, "UTF-8")
    val raw = fetchText("$host/player_api.php?username=$eu&password=$ep")
    val userInfo = JSONObject(raw).optJSONObject("user_info") ?: return ""
    return formatExpDate(userInfo.optString("exp_date"))
}
