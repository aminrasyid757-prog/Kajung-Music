package com.aminrasyid.kajung

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Track(val title: String, val artist: String, val streamUrl: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { KajungApp() }
    }
}

@Composable
fun KajungApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exoPlayer = remember { ExoPlayer.Builder(context).build() }

    var searchQuery by remember { mutableStateOf("") }
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var currentTrack by remember { mutableStateOf<Track?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf("Memuat lagu populer...") }
    var lyricText by remember { mutableStateOf("Pilih lagu untuk melihat lirik") }

    val audiusHost = "https://" + "discoveryprovider.audius.co" + "/v1/tracks"
    val lrcHost = "https://" + "lrclib.net" + "/api/get"

    fun fetchJson(urlStr: String): String {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("User-Agent", "KajungMusicApp/1.0")
        conn.connectTimeout = 10000
        conn.readTimeout = 10000
        return conn.inputStream.bufferedReader().use { it.readText() }
    }

    fun loadTracks(query: String) {
        scope.launch {
            isLoading = true
            statusMsg = if (query.isBlank()) "Memuat lagu populer..." else "Mencari \"$query\"..."
            try {
                val url = if (query.isBlank()) {
                    "$audiusHost/trending?app_name=Kajung"
                } else {
                    val enc = withContext(Dispatchers.IO) { URLEncoder.encode(query, "UTF-8") }
                    "$audiusHost/search?query=$enc&app_name=Kajung"
                }
                val json = withContext(Dispatchers.IO) { fetchJson(url) }
                val arr = JSONObject(json).getJSONArray("data")
                val list = mutableListOf<Track>()
                for (i in 0 until minOf(arr.length(), 20)) {
                    val item = arr.getJSONObject(i)
                    val id = item.getString("id")
                    list.add(
                        Track(
                            title = item.getString("title"),
                            artist = item.getJSONObject("user").getString("name"),
                            streamUrl = "$audiusHost/$id/stream?app_name=Kajung"
                        )
                    )
                }
                tracks = list
                statusMsg = if (list.isEmpty()) "Lagu tidak ditemukan." else "Menampilkan ${list.size} lagu"
            } catch (e: Exception) {
                statusMsg = "Gagal terhubung ke server lagu. Coba cari ulang."
            }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { loadTracks("") }
    DisposableEffect(Unit) { onDispose { exoPlayer.release() } }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            tracks = uris.mapIndexed { idx, uri ->
                Track(uri.lastPathSegment?.substringAfterLast("/") ?: "Lagu Lokal ${idx + 1}", "Penyimpanan HP", uri.toString())
            }
            statusMsg = "Menampilkan ${tracks.size} lagu lokal"
        }
    }

    fun playTrack(track: Track) {
        currentTrack = track
        exoPlayer.setMediaItem(MediaItem.fromUri(track.streamUrl))
        exoPlayer.prepare()
        exoPlayer.play()
        isPlaying = true
        lyricText = "Mencari lirik untuk ${track.title}..."
        scope.launch {
            try {
                val t = withContext(Dispatchers.IO) { URLEncoder.encode(track.title, "UTF-8") }
                val a = withContext(Dispatchers.IO) { URLEncoder.encode(track.artist, "UTF-8") }
                val res = withContext(Dispatchers.IO) { fetchJson("$lrcHost?track_name=$t&artist_name=$a") }
                val lrc = JSONObject(res).optString("plainLyrics", "")
                lyricText = if (lrc.isNotBlank()) lrc else "Lirik belum tersedia untuk lagu ini."
            } catch (e: Exception) {
                lyricText = "Lirik tidak ditemukan."
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1E1B4B), Color(0xFF090B10), Color(0xFF05070B)))).padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Kajung", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Text("Liquid Glass Music", fontSize = 12.sp, color = Color(0xFFA5B4FC))
                }
                Button(onClick = { filePicker.launch("audio/*") }, colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.12f)), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.FolderOpen, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("MP3 Lokal", color = Color.White, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = searchQuery, onValueChange = { searchQuery = it },
                placeholder = { Text("Cari lagu, DJ, atau artis...", color = Color.Gray) },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color(0xFF818CF8), unfocusedBorderColor = Color.White.copy(alpha = 0.2f)),
                trailingIcon = { IconButton(onClick = { loadTracks(searchQuery) }) { Icon(Icons.Default.Search, "Cari", tint = Color(0xFF818CF8)) } }
            )
            Spacer(Modifier.height(10.dp))
            Text(statusMsg, color = Color(0xFF94A3B8), fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            currentTrack?.let { track ->
                Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.09f)).border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(22.dp)).padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFFEC4899)))), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.GraphicEq, null, tint = Color.White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, color = Color(0xFFA5B4FC), fontSize = 12.sp, maxLines = 1)
                        }
                        IconButton(onClick = { if (isPlaying) exoPlayer.pause() else exoPlayer.play(); isPlaying = !isPlaying }, modifier = Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF6366F1))) {
                            Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Play", tint = Color.White)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.35f)).padding(12.dp)) {
                        Text(lyricText, color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, maxLines = 5, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (isLoading) {
LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Color(0xFF818CF8))
Spacer(Modifier.height(10.dp))
}
LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
items(tracks) { track ->
val isSelected = currentTrack?.streamUrl == track.streamUrl
Row(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(16.dp))
.background(if (isSelected) Color(0xFF6366F1).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f))
.border(1.dp, if (isSelected) Color(0xFF818CF8) else Color.Transparent, RoundedCornerShape(16.dp))
.clickable { playTrack(track) }
.padding(14.dp),
verticalAlignment = Alignment.CenterVertically
) {
Icon(if (isSelected) Icons.Default.VolumeUp else Icons.Default.MusicNote, null, tint = if (isSelected) Color(0xFF818CF8) else Color(0xFFF472B6))
Spacer(Modifier.width(12.dp))
Column(modifier = Modifier.weight(1f)) {
Text(track.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
Text(track.artist, color = Color(0xFF94A3B8), fontSize = 12.sp, maxLines = 1)
}
}
}
}
}
}
}
