package com.nuvio.tv.ui.components

import android.content.Context
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nuvio.tv.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class RoiCustomArtwork(
    val posterUrl: String? = null,
    val backdropUrl: String? = null
)

object RoiArtworkPrefs {
    private const val PREFS_NAME = "roi_custom_artwork"
    val version = mutableIntStateOf(0)

    private fun titleKey(title: String?): String? {
        if (title.isNullOrBlank()) return null
        val cleaned = title.trim().lowercase()
            .replace(Regex("[\\p{Punct}\\s]+"), " ")
            .trim()
        return if (cleaned.length >= 2) cleaned else null
    }

    fun load(context: Context, metaId: String, metaName: String? = null): RoiCustomArtwork {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val tKey = titleKey(metaName)
        val poster = prefs.getString("poster_$metaId", null)?.takeIf { it.isNotBlank() }
            ?: tKey?.let { prefs.getString("poster_title_$it", null)?.takeIf { s -> s.isNotBlank() } }
        val backdrop = prefs.getString("backdrop_$metaId", null)?.takeIf { it.isNotBlank() }
            ?: tKey?.let { prefs.getString("backdrop_title_$it", null)?.takeIf { s -> s.isNotBlank() } }
        return RoiCustomArtwork(
            posterUrl = poster,
            backdropUrl = backdrop
        )
    }

    fun save(context: Context, metaId: String, artwork: RoiCustomArtwork, metaName: String? = null) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val tKey = titleKey(metaName)
        prefs.edit().apply {
            if (artwork.posterUrl.isNullOrBlank()) {
                remove("poster_$metaId")
                tKey?.let { remove("poster_title_$it") }
            } else {
                putString("poster_$metaId", artwork.posterUrl)
                tKey?.let { putString("poster_title_$it", artwork.posterUrl) }
            }
            if (artwork.backdropUrl.isNullOrBlank()) {
                remove("backdrop_$metaId")
                tKey?.let { remove("backdrop_title_$it") }
            } else {
                putString("backdrop_$metaId", artwork.backdropUrl)
                tKey?.let { putString("backdrop_title_$it", artwork.backdropUrl) }
            }
        }.apply()
        version.intValue += 1
    }

    fun clear(context: Context, metaId: String, metaName: String? = null) {
        val tKey = titleKey(metaName)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().apply {
                remove("poster_$metaId")
                remove("backdrop_$metaId")
                tKey?.let {
                    remove("poster_title_$it")
                    remove("backdrop_title_$it")
                }
            }.apply()
        version.intValue += 1
    }
}

data class RoiTmdbArtworkResult(
    val posters: List<String> = emptyList(),
    val backdrops: List<String> = emptyList(),
    val error: String? = null
)

private fun httpGetJson(urlString: String): JSONObject? {
    val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 10000
        readTimeout = 10000
        setRequestProperty("Accept", "application/json")
    }
    return try {
        if (conn.responseCode in 200..299) {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(body)
        } else null
    } catch (_: Exception) {
        null
    } finally {
        conn.disconnect()
    }
}

private suspend fun fetchTmdbArtwork(
    metaId: String,
    isSeries: Boolean
): RoiTmdbArtworkResult = withContext(Dispatchers.IO) {
    val apiKey = BuildConfig.TMDB_API_KEY
    if (apiKey.isBlank()) {
        return@withContext RoiTmdbArtworkResult(error = "مفتاح TMDB غير مهيأ")
    }

    val mediaType = if (isSeries) "tv" else "movie"
    val cleanId = metaId.trim()

    val tmdbId: String? = when {
        cleanId.startsWith("tmdb:") -> cleanId.removePrefix("tmdb:").substringBefore(":")
        cleanId.all { it.isDigit() } && cleanId.isNotEmpty() -> cleanId
        cleanId.startsWith("tt") -> {
            val imdbId = cleanId.substringBefore(":")
            val findJson = httpGetJson(
                "https://api.themoviedb.org/3/find/$imdbId?api_key=$apiKey&external_source=imdb_id"
            )
            val key = if (isSeries) "tv_results" else "movie_results"
            val arr = findJson?.optJSONArray(key)
            val fallbackArr = if (arr != null && arr.length() > 0) arr
            else findJson?.optJSONArray(if (isSeries) "movie_results" else "tv_results")
            fallbackArr?.optJSONObject(0)?.optInt("id", -1)?.takeIf { it > 0 }?.toString()
        }
        else -> null
    }

    if (tmdbId.isNullOrBlank()) {
        return@withContext RoiTmdbArtworkResult(error = "لم يتم العثور على صور لهذا العمل في TMDB")
    }

    val imagesJson = httpGetJson(
        "https://api.themoviedb.org/3/$mediaType/$tmdbId/images?api_key=$apiKey&include_image_language=ar,en,null"
    ) ?: return@withContext RoiTmdbArtworkResult(error = "تعذر تحميل الصور من TMDB")

    val posters = mutableListOf<String>()
    imagesJson.optJSONArray("posters")?.let { arr ->
        for (i in 0 until arr.length()) {
            val path = arr.optJSONObject(i)?.optString("file_path").orEmpty()
            if (path.isNotBlank()) {
                val url = "https://image.tmdb.org/t/p/w500$path"
                if (url !in posters) posters.add(url)
            }
        }
    }

    val backdrops = mutableListOf<String>()
    imagesJson.optJSONArray("backdrops")?.let { arr ->
        for (i in 0 until arr.length()) {
            val path = arr.optJSONObject(i)?.optString("file_path").orEmpty()
            if (path.isNotBlank()) {
                val url = "https://image.tmdb.org/t/p/w1280$path"
                if (url !in backdrops) backdrops.add(url)
            }
        }
    }

    RoiTmdbArtworkResult(
        posters = posters.take(40),
        backdrops = backdrops.take(36),
        error = if (posters.isEmpty() && backdrops.isEmpty()) "لا توجد صور متاحة حالياً" else null
    )
}

@Composable
fun RoiFloatingPosterCard(
    posterUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (posterUrl.isNullOrBlank()) return
    val shape = RoundedCornerShape(14.dp)

    // Mouse/touch clickable only so it NEVER traps TV remote D-pad focus
    Box(
        modifier = modifier
            .width(122.dp)
            .aspectRatio(0.67f)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(posterUrl)
                .crossfade(true)
                .build(),
            contentDescription = "تغيير البوستر والخلفية",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun RoiArtworkPickerDialog(
    metaId: String,
    isSeries: Boolean,
    metaName: String? = null,
    defaultPoster: String?,
    defaultBackdrop: String?,
    currentArtwork: RoiCustomArtwork,
    onArtworkChanged: (RoiCustomArtwork) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) } // 0 = poster, 1 = backdrop
    var loading by remember { mutableStateOf(true) }
    var result by remember { mutableStateOf(RoiTmdbArtworkResult()) }
    var previewPoster by remember(currentArtwork.posterUrl, defaultPoster) {
        mutableStateOf(currentArtwork.posterUrl ?: defaultPoster)
    }

    val posterTabFocus = remember { FocusRequester() }
    val firstPosterFocus = remember { FocusRequester() }
    val firstBackdropFocus = remember { FocusRequester() }

    LaunchedEffect(metaId, isSeries) {
        loading = true
        result = fetchTmdbArtwork(metaId, isSeries)
        loading = false
    }

    LaunchedEffect(loading, activeTab, result) {
        if (!loading) {
            runCatching {
                when {
                    activeTab == 0 && result.posters.isNotEmpty() -> firstPosterFocus.requestFocus()
                    activeTab == 1 && result.backdrops.isNotEmpty() -> firstBackdropFocus.requestFocus()
                    else -> posterTabFocus.requestFocus()
                }
            }
        } else {
            runCatching { posterTabFocus.requestFocus() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xA60E071B))
                    .padding(horizontal = 36.dp, vertical = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    // Main rounded panel (translucent deep purple)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xEB261447))
                            .border(
                                1.2.dp,
                                Color(0xFFC084FC).copy(alpha = 0.28f),
                                RoundedCornerShape(22.dp)
                            )
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        // Top handle
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.35f))
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Title row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (activeTab == 0) "اختر البوستر" else "اختر الخلفية",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )

                            if (currentArtwork.posterUrl != null || currentArtwork.backdropUrl != null) {
                                RoiPickerTabPill(
                                    label = "إعادة الافتراضي",
                                    selected = false,
                                    onClick = {
                                        RoiArtworkPrefs.clear(context, metaId, metaName)
                                        previewPoster = defaultPoster
                                        onArtworkChanged(RoiCustomArtwork())
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Tabs row
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RoiPickerTabPill(
                                label = "البوستر",
                                selected = activeTab == 0,
                                modifier = Modifier.focusRequester(posterTabFocus),
                                onClick = { activeTab = 0 }
                            )
                            RoiPickerTabPill(
                                label = "الخلفية",
                                selected = activeTab == 1,
                                onClick = { activeTab = 1 }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Grid area
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            when {
                                loading -> {
                                    CircularProgressIndicator(
                                        color = Color(0xFFD8B4FE),
                                        modifier = Modifier.align(Alignment.Center)
                                    )
                                }

                                activeTab == 0 && result.posters.isNotEmpty() -> {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(5),
                                        contentPadding = PaddingValues(bottom = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        itemsIndexed(result.posters) { index, url ->
                                            val isSelected = url == (currentArtwork.posterUrl ?: defaultPoster)
                                            RoiArtworkGridItem(
                                                imageUrl = url,
                                                aspectRatio = 0.67f,
                                                isSelected = isSelected,
                                                modifier = if (index == 0) Modifier.focusRequester(firstPosterFocus) else Modifier,
                                                onFocused = { previewPoster = url },
                                                onClick = {
                                                    val updated = currentArtwork.copy(posterUrl = url)
                                                    RoiArtworkPrefs.save(context, metaId, updated, metaName)
                                                    previewPoster = url
                                                    onArtworkChanged(updated)
                                                    onDismiss()
                                                }
                                            )
                                        }
                                    }
                                }

                                activeTab == 1 && result.backdrops.isNotEmpty() -> {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(3),
                                        contentPadding = PaddingValues(bottom = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        itemsIndexed(result.backdrops) { index, url ->
                                            val isSelected = url == (currentArtwork.backdropUrl ?: defaultBackdrop)
                                            RoiArtworkGridItem(
                                                imageUrl = url,
                                                aspectRatio = 1.78f,
                                                isSelected = isSelected,
                                                modifier = if (index == 0) Modifier.focusRequester(firstBackdropFocus) else Modifier,
                                                onFocused = {},
                                                onClick = {
                                                    val updated = currentArtwork.copy(backdropUrl = url)
                                                    RoiArtworkPrefs.save(context, metaId, updated, metaName)
                                                    onArtworkChanged(updated)
                                                    onDismiss()
                                                }
                                            )
                                        }
                                    }
                                }

                                else -> {
                                    Text(
                                        text = result.error ?: "لا توجد صور متاحة",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.85f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.align(Alignment.Center)
                                    )
                                }
                            }
                        }
                    }

                    // Live preview poster on the side
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(bottom = 12.dp),
                        verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val shownPreview = previewPoster ?: defaultPoster
                        if (!shownPreview.isNullOrBlank()) {
                            val cardShape = RoundedCornerShape(14.dp)
                            Box(
                                modifier = Modifier
                                    .width(122.dp)
                                    .aspectRatio(0.67f)
                                    .clip(cardShape)
                                                                ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(shownPreview)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "معاينة البوستر",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun isSelectKeyEvent(event: androidx.compose.ui.input.key.KeyEvent): Boolean {
    val native = event.nativeKeyEvent
    if (native.action != AndroidKeyEvent.ACTION_UP) return false
    return native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
        native.keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
        native.keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
}

@Composable
private fun RoiPickerTabPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        selected -> Color.White
        focused -> Color(0xFFC084FC).copy(alpha = 0.35f)
        else -> Color.Transparent
    }
    val fg = if (selected) Color(0xFF261447) else Color.White
    val border = BorderStroke(
        width = if (focused) 2.5.dp else 1.2.dp,
        color = when {
            focused -> Color.White
            selected -> Color.White
            else -> Color(0xFFD8B4FE).copy(alpha = 0.55f)
        }
    )

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(border, CircleShape)
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { keyEvent ->
                if (isSelectKeyEvent(keyEvent)) {
                    onClick()
                    true
                } else false
            }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun RoiArtworkGridItem(
    imageUrl: String,
    aspectRatio: Float,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    val borderColor = when {
        focused -> Color.White
        isSelected -> Color(0xFFD8B4FE)
        else -> Color.White.copy(alpha = 0.14f)
    }
    val borderWidth = when {
        focused -> 3.dp
        isSelected -> 2.dp
        else -> 1.dp
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.35f))
            .border(borderWidth, borderColor, shape)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .onKeyEvent { keyEvent ->
                if (isSelectKeyEvent(keyEvent)) {
                    onClick()
                    true
                } else false
            }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(imageUrl)
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
