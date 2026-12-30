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
import java.net.URL
import java.net.URLEncoder

data class Track(
    val title: String,
    val artist: String,
    val streamUrl: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            KajungApp()
        }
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
    var lyricText by remember { mutableStateOf("Cari lagu online atau pilih MP3 dari HP Anda") }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val localTracks = uris.mapIndexed { idx, uri ->
                Track(
                    title = uri.lastPathSegment?.substringAfterLast("/") ?: "Lagu Lokal ${idx + 1}",
                    artist = "Penyimpanan HP",
                    streamUrl = uri.toString()
                )
            }
            tracks = localTracks
        }
    }

    fun searchMusic(query: String) {
        if (query.isBlank()) return
        scope.launch {
            isLoading = true
            try {
                val encoded = withContext(Dispatchers.IO) { URLEncoder.encode(query, "UTF-8") }
                val jsonStr = withContext(Dispatchers.IO) {
                    URL("https://audius.co").readText()
                }
                val dataArray = JSONObject(jsonStr).getJSONArray("data")
                val result = mutableListOf<Track>()
                for (i in 0 until minOf(dataArray.length(), 15)) {
                    val item = dataArray.getJSONObject(i)
                    val id = item.getString("id")
                    val title = item.getString("title")
                    val user = item.getJSONObject("user").getString("name")
                    result.add(
                        Track(
                            title = title,
                            artist = user,
                            streamUrl = "https://audius.co"
                        )
                    )
                }
                tracks = result
            } catch (e: Exception) {
                lyricText = "Gagal memuat pencarian. Periksa koneksi internet."
            }
            isLoading = false
        }
    }

    fun playTrack(track: Track) {
        currentTrack = track
        exoPlayer.setMediaItem(MediaItem.fromUri(track.streamUrl))
        exoPlayer.prepare()
        exoPlayer.play()
        isPlaying = true
        lyricText = "Memuat lirik untuk ${track.title}..."

        scope.launch {
            try {
                val t = withContext(Dispatchers.IO) { URLEncoder.encode(track.title, "UTF-8") }
                val a = withContext(Dispatchers.IO) { URLEncoder.encode(track.artist, "UTF-8") }
                val lrcJson = withContext(Dispatchers.IO) {
                    URL("https://lrclib.net").readText()
                }
                val plainLyrics = JSONObject(lrcJson).optString("plainLyrics", "")
                lyricText = if (plainLyrics.isNotBlank()) plainLyrics else "Lirik tidak tersedia untuk lagu ini."
            } catch (e: Exception) {
                lyricText = "Lirik tidak ditemukan."
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1E1B4B), Color(0xFF090B10), Color(0xFF07090F))
                )
            )
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kajung",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Button(
                    onClick = { filePicker.launch("audio/*") },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.12f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("MP3 Lokal", color = Color.White, fontSize = 13.sp)
                }
            }

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari judul lagu atau artis...", color = Color.Gray) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF818CF8),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                ),
                trailingIcon = {
                    IconButton(onClick = { searchMusic(searchQuery) }) {
                        Icon(Icons.Default.Search, contentDescription = "Cari", tint = Color(0xFF818CF8))
                    }
                }
            )

            Spacer(Modifier.height(14.dp))

            currentTrack?.let { track ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, color = Color(0xFFA5B4FC), fontSize = 13.sp, maxLines = 1)
                        }
                        IconButton(
                            onClick = {
                                if (isPlaying) exoPlayer.pause() else exoPlayer.play()
                                isPlaying = !isPlaying
                            },
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF6366F1))
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = Color.White
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = lyricText,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
Gunakan kode dengan hati-hati.
Spacer(Modifier.height(14.dp))
}
if (isLoading) {
LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Color(0xFF818CF8))
Spacer(Modifier.height(10.dp))
}
LazyColumn(
modifier = Modifier.weight(1f),
verticalArrangement = Arrangement.spacedBy(8.dp)
) {
items(tracks) { track ->
Row(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(14.dp))
.background(Color.White.copy(alpha = 0.05f))
.clickable { playTrack(track) }
.padding(14.dp),
verticalAlignment = Alignment.CenterVertically
) {
Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color(0xFFF472B6))
Spacer(Modifier.width(12.dp))
Column(modifier = Modifier.weight(1f)) {
Text(track.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
Text(track.artist, color = Color.Gray, fontSize = 12.sp, maxLines = 1)
}
}
}
}
}
}
}

<FollowUp>
Apakah Anda juga butuh **kode bersih siap salin untuk `build-apk.yml`**, atau sudah siap mengecek hasil di tab **Actions**?
</FollowUp>
