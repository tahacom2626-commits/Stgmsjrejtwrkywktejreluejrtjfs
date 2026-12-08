package com.tahamusic.player

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer

data class Song(
    val title: String,
    val artist: String,
    val uri: Uri
)

class MainActivity : ComponentActivity() {

    private lateinit var player: ExoPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        player = ExoPlayer.Builder(this).build()

        setContent {
            MusicScreen()
        }
    }

    private fun scanMusic(): List<Song> {
        val songs = mutableListOf<Song>()

        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST
        )

        contentResolver.query(
            collection,
            projection,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            "${MediaStore.Audio.Media.TITLE} ASC"
        )?.use { cursor ->

            val idColumn = cursor.getColumnIndexOrThrow(
                MediaStore.Audio.Media._ID
            )

            val titleColumn = cursor.getColumnIndexOrThrow(
                MediaStore.Audio.Media.TITLE
            )

            val artistColumn = cursor.getColumnIndexOrThrow(
                MediaStore.Audio.Media.ARTIST
            )

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val title = cursor.getString(titleColumn) ?: "Unknown"
                val artist = cursor.getString(artistColumn) ?: "Unknown"

                val uri = Uri.withAppendedPath(collection, id.toString())

                songs.add(Song(title, artist, uri))
            }
        }

        return songs
    }

    private fun scanFolder(folder: DocumentFile): List<Song> {
        val songs = mutableListOf<Song>()

        for (file in folder.listFiles()) {
            if (file.isDirectory) {
                songs.addAll(scanFolder(file))
            } else if (file.type?.startsWith("audio/") == true) {
                songs.add(
                    Song(
                        file.name ?: "Unknown",
                        "USB / Folder",
                        file.uri
                    )
                )
            }
        }

        return songs
    }

    @Composable
    private fun MusicScreen() {

        val songs = remember { mutableStateListOf<Song>() }

        var currentSong by remember { mutableStateOf<Song?>(null) }
        var playing by remember { mutableStateOf(false) }
        var search by remember { mutableStateOf("") }
        var section by remember { mutableStateOf("Songs") }
        var shuffle by remember { mutableStateOf(false) }
        var repeat by remember { mutableStateOf(false) }

        val permission = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        val permissionLauncher =
            rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    songs.clear()
                    songs.addAll(scanMusic())
                }
            }

        val folderLauncher =
            rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocumentTree()
            ) { uri ->
                if (uri != null) {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )

                    val folder = DocumentFile.fromTreeUri(
                        this@MainActivity,
                        uri
                    )

                    if (folder != null) {
                        songs.addAll(scanFolder(folder))
                    }
                }
            }

        val filteredSongs = songs.filter {
            it.title.contains(search, ignoreCase = true) ||
            it.artist.contains(search, ignoreCase = true)
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF080B18),
                            Color(0xFF17102F),
                            Color(0xFF090D1C)
                        )
                    )
                )
                .padding(12.dp)
        ) {

            Column(
                modifier = Modifier
                    .width(145.dp)
                    .fillMaxHeight()
                    .background(
                        Color(0xFF17182B),
                        RoundedCornerShape(20.dp)
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Text(
                    "TAHA MUSIC",
                    color = Color(0xFFB99AFF),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )

                Divider(color = Color.DarkGray)

                listOf(
                    "Songs",
                    "Albums",
                    "Folders",
                    "Recent",
                    "USB",
                    "Settings"
                ).forEach { item ->

                    Text(
                        item,
                        color = if (section == item)
                            Color(0xFFB99AFF) else Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (section == item)
                                    Color(0xFF343052)
                                else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                section = item

                                if (item == "USB" || item == "Folders") {
                                    folderLauncher.launch(null)
                                }

                                if (item == "Songs" &&
                                    checkSelfPermission(permission) ==
                                    PackageManager.PERMISSION_GRANTED
                                ) {
                                    songs.clear()
                                    songs.addAll(scanMusic())
                                }
                            }
                            .padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight()
                    .background(
                        Color(0xFF15182A),
                        RoundedCornerShape(20.dp)
                    )
                    .padding(14.dp)
            ) {

                Text(
                    "YOUR LIBRARY",
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text("Search music...", color = Color.Gray)
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = {
                        if (checkSelfPermission(permission) ==
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            songs.clear()
                            songs.addAll(scanMusic())
                        } else {
                            permissionLauncher.launch(permission)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("SCAN PHONE MUSIC")
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    "${filteredSongs.size} TRACKS",
                    color = Color(0xFFB99AFF)
                )

                LazyColumn {
                    itemsIndexed(filteredSongs) { index, song ->

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    currentSong = song
                                    player.setMediaItem(
                                        MediaItem.fromUri(song.uri)
                                    )
                                    player.prepare()
                                    player.play()
                                    playing = true
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            Text(
                                "${index + 1}",
                                color = Color.Gray,
                                modifier = Modifier.width(30.dp)
                            )

                            Column(Modifier.weight(1f)) {
                                Text(
                                    song.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    song.artist,
                                    color = Color.Gray,
                                    fontSize = 12.sp
                                )
                            }

                            Text("▶", color = Color(0xFFB99AFF))
                        }

                        Divider(color = Color(0xFF303047))
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF302052),
                                Color(0xFF15182A)
                            )
                        ),
                        RoundedCornerShape(20.dp)
                    )
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {

                Text(
                    "NOW PLAYING",
                    color = Color(0xFFB99AFF),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(25.dp))

                Box(
                    modifier = Modifier
                        .size(170.dp)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF7046C8),
                                    Color(0xFF202C68)
                                )
                            ),
                            RoundedCornerShape(30.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "♪",
                        color = Color.White,
                        fontSize = 95.sp
                    )
                }

                Spacer(Modifier.height(22.dp))

                Text(
                    currentSong?.title ?: "TAHA MUSIC",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    currentSong?.artist ?: "Select a song",
                    color = Color.LightGray,
                    fontSize = 14.sp
                )

                Spacer(Modifier.height(25.dp))

                Slider(
                    value = if (player.duration > 0)
                        (player.currentPosition.toFloat() /
                            player.duration.toFloat()).coerceIn(0f, 1f)
                    else 0f,
                    onValueChange = {
                        if (player.duration > 0) {
                            player.seekTo(
                                (it * player.duration).toLong()
                            )
                        }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFFB99AFF),
                        activeTrackColor = Color(0xFFB99AFF)
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "TAHA",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                    Text(
                        "MUSIC PLAYER",
                        color = Color.Gray,
                        fontSize = 11.sp
                    )
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Text(
                        "🔀",
                        color = if (shuffle) Color(0xFFB99AFF)
                        else Color.White,
                        modifier = Modifier.clickable {
                            shuffle = !shuffle
                            player.shuffleModeEnabled = shuffle
                        }
                    )

                    Text(
                        "⏮",
                        color = Color.White,
                        fontSize = 30.sp,
                        modifier = Modifier.clickable {
                            player.seekToPrevious()
                        }
                    )

                    Button(
                        onClick = {
                            if (player.isPlaying) {
                                player.pause()
                                playing = false
                            } else {
                                player.play()
                                playing = true
                            }
                        },
                        modifier = Modifier.size(65.dp),
                        shape = RoundedCornerShape(50.dp)
                    ) {
                        Text(
                            if (playing) "Ⅱ" else "▶",
                            fontSize = 22.sp
                        )
                    }

                    Text(
                        "⏭",
                        color = Color.White,
                        fontSize = 30.sp,
                        modifier = Modifier.clickable {
                            player.seekToNext()
                        }
                    )

                    Text(
                        "🔁",
                        color = if (repeat) Color(0xFFB99AFF)
                        else Color.White,
                        modifier = Modifier.clickable {
                            repeat = !repeat
                            player.repeatMode =
                                if (repeat) ExoPlayer.REPEAT_MODE_ONE
                                else ExoPlayer.REPEAT_MODE_OFF
                        }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }
}
