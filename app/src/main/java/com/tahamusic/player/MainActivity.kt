
package com.tahamusic.player

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val folder: String,
    val uri: String
)

class MainActivity : ComponentActivity() {

    private var player: ExoPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        player = ExoPlayer.Builder(this).build()

        setContent {
            MaterialTheme {
                MusicApp()
            }
        }
    }

    @Composable
    fun MusicApp() {
        var songs by remember { mutableStateOf(listOf<Song>()) }
        var selectedFolder by remember { mutableStateOf<String?>(null) }
        var tab by remember { mutableStateOf("Folders") }
        var playlists by remember { mutableStateOf(listOf<String>()) }
        var currentSong by remember { mutableStateOf<Song?>(null) }
        var permissionGranted by remember { mutableStateOf(false) }

        val permission = if (Build.VERSION.SDK_INT >= 33)
            Manifest.permission.READ_MEDIA_AUDIO
        else
            Manifest.permission.READ_EXTERNAL_STORAGE

        fun scanMusic() {
            val result = mutableListOf<Song>()
            val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.RELATIVE_PATH
            )

            contentResolver.query(
                collection,
                projection,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val pathColumn = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val uri = MediaStore.Audio.Media.getContentUriForPath("audio")
                    val songUri = android.content.ContentUris.withAppendedId(collection, id)

                    result.add(
                        Song(
                            id,
                            cursor.getString(titleColumn) ?: "Unknown",
                            cursor.getString(artistColumn) ?: "Unknown",
                            cursor.getString(albumColumn) ?: "Unknown",
                            if (pathColumn >= 0) cursor.getString(pathColumn)?.trimEnd('/') ?: "Music" else "Music",
                            songUri.toString()
                        )
                    )
                }
            }
            songs = result
        }

        val permissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            permissionGranted = granted
            if (granted) scanMusic()
        }

        LaunchedEffect(Unit) {
            if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
                permissionGranted = true
                scanMusic()
            } else {
                permissionLauncher.launch(permission)
            }
        }

        Scaffold(
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == "Folders",
                        onClick = { tab = "Folders"; selectedFolder = null },
                        icon = { Icon(Icons.Default.Folder, null) },
                        label = { Text("Folders") }
                    )
                    NavigationBarItem(
                        selected = tab == "Songs",
                        onClick = { tab = "Songs"; selectedFolder = null },
                        icon = { Icon(Icons.Default.MusicNote, null) },
                        label = { Text("Songs") }
                    )
                    NavigationBarItem(
                        selected = tab == "Albums",
                        onClick = { tab = "Albums"; selectedFolder = null },
                        icon = { Icon(Icons.Default.Album, null) },
                        label = { Text("Albums") }
                    )
                    NavigationBarItem(
                        selected = tab == "Playlists",
                        onClick = { tab = "Playlists"; selectedFolder = null },
                        icon = { Icon(Icons.Default.QueueMusic, null) },
                        label = { Text("Playlists") }
                    )
                }
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(16.dp)
            ) {
                Text(
                    "TAHA MUSIC",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(16.dp))

                when (tab) {
                    "Folders" -> {
                        if (selectedFolder == null) {
                            Text("Your Folders", style = MaterialTheme.typography.titleLarge)
                            val folders = songs.map { it.folder }.distinct().sorted()
                            if (folders.isEmpty()) Text("No music found")
                            LazyColumn {
                                items(folders) { folder ->
                                    ListItem(
                                        headlineContent = { Text(folder) },
                                        supportingContent = {
                                            Text("${songs.count { it.folder == folder }} songs")
                                        },
                                        leadingContent = { Icon(Icons.Default.Folder, null) },
                                        modifier = Modifier.clickable { selectedFolder = folder }
                                    )
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { selectedFolder = null }) {
                                    Icon(Icons.Default.ArrowBack, "Back")
                                }
                                Text(selectedFolder!!, style = MaterialTheme.typography.titleLarge)
                            }
                            SongList(songs.filter { it.folder == selectedFolder }, player) {
                                currentSong = it
                            }
                        }
                    }

                    "Songs" -> SongList(songs, player) { currentSong = it }

                    "Albums" -> {
                        val albums = songs.groupBy { it.album }
                        LazyColumn {
                            items(albums.keys.toList()) { album ->
                                ListItem(
                                    headlineContent = { Text(album) },
                                    supportingContent = { Text("${albums[album]?.size ?: 0} songs") },
                                    leadingContent = { Icon(Icons.Default.Album, null) }
                                )
                            }
                        }
                    }

                    "Playlists" -> {
                        Button(onClick = {
                            playlists = playlists + "Playlist ${playlists.size + 1}"
                        }) {
                            Icon(Icons.Default.Add, null)
                            Text(" Create Playlist")
                        }
                        playlists.forEach { Text(it, modifier = Modifier.padding(12.dp)) }
                    }
                }

                Spacer(Modifier.weight(1f))

                currentSong?.let {
                    HorizontalDivider()
                    ListItem(
                        headlineContent = { Text(it.title) },
                        supportingContent = { Text(it.artist) },
                        trailingContent = {
                            IconButton(onClick = {
                                player?.seekToPreviousMediaItem()
                            }) { Icon(Icons.Default.SkipPrevious, null) }
                        }
                    )
                }
            }
        }
    }

    @Composable
    fun SongList(
        list: List<Song>,
        player: ExoPlayer?,
        onPlay: (Song) -> Unit
    ) {
        LazyColumn {
            items(list) { song ->
                ListItem(
                    headlineContent = { Text(song.title) },
                    supportingContent = { Text(song.artist) },
                    leadingContent = { Icon(Icons.Default.MusicNote, null) },
                    trailingContent = {
                        IconButton(onClick = {
                            val item = MediaItem.fromUri(song.uri)
                            player?.setMediaItem(item)
                            player?.prepare()
                            player?.play()
                            onPlay(song)
                        }) {
                            Icon(Icons.Default.PlayArrow, null)
                        }
                    },
                    modifier = Modifier.clickable {
                        player?.setMediaItem(MediaItem.fromUri(song.uri))
                        player?.prepare()
                        player?.play()
                        onPlay(song)
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }
}
