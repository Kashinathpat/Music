package com.musicplayer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class RepeatMode {
    OFF, ALL, ONE
}

val EQ_PRESETS = mapOf(
    "Flat" to listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f),
    "Bass" to listOf(0.86f, 0.68f, 0.5f, 0.46f, 0.56f),
    "Vocal" to listOf(0.42f, 0.5f, 0.78f, 0.7f, 0.54f),
    "Live" to listOf(0.6f, 0.55f, 0.62f, 0.66f, 0.72f)
)

val EQ_HZ = listOf("60", "230", "910", "3k", "14k")
val SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

class MusicViewModel : ViewModel() {
    var screen by mutableStateOf("songs") // "songs", "settings"
    var currentIdx by mutableIntStateOf(0)
    var playing by mutableStateOf(false)
    var progress by mutableFloatStateOf(0f)
    var npOpen by mutableStateOf(false)
    var sheet by mutableStateOf<String?>(null) // "lyrics", "audio", null
    var shuffle by mutableStateOf(false)
    var repeat by mutableStateOf(RepeatMode.OFF)
    var speed by mutableFloatStateOf(1f)
    var preset by mutableStateOf("Flat")
    var bands by mutableStateOf(EQ_PRESETS["Flat"]!!)
    var started by mutableStateOf(false)

    // Preference settings
    var gapless by mutableStateOf(true)
    var autoplay by mutableStateOf(true)
    var dynamic by mutableStateOf(true)
    var mono by mutableStateOf(false)
    var wifiOnly by mutableStateOf(true)

    val defaultTemplate = MusicDatabase.TEMPLATES[0]
    val dummySong = Song("dummy", "Loading Library...", "Please wait", "", 1, defaultTemplate.palette, defaultTemplate.spots, defaultTemplate.motif)

    var songs by mutableStateOf(listOf(dummySong))

    val currentSong: Song
        get() = songs.getOrNull(currentIdx) ?: dummySong

    val currentLyrics: List<LyricLine>
        get() = emptyList() // local files have no synced lyrics yet

    init {
        // Playback ticker simulation loop
        viewModelScope.launch {
            var lastTime = System.currentTimeMillis()
            while (isActive) {
                delay(120)
                val now = System.currentTimeMillis()
                val elapsed = (now - lastTime) / 1000f
                lastTime = now

                if (playing) {
                    val song = currentSong
                    val nextProgress = progress + elapsed * speed
                    if (nextProgress >= song.dur - 0.04f) {
                        advance(1, auto = true)
                    } else {
                        progress = nextProgress
                    }
                }
            }
        }
    }

    fun advance(dir: Int, auto: Boolean = false) {
        if (auto && repeat == RepeatMode.ONE) {
            progress = 0f
            return
        }

        var nextIdx = currentIdx
        if (shuffle && dir > 0) {
            if (songs.size > 1) {
                do {
                    nextIdx = (0 until songs.size).random()
                } while (nextIdx == currentIdx)
            }
        } else {
            nextIdx = currentIdx + dir
        }

        if (nextIdx >= songs.size) {
            if (auto && repeat == RepeatMode.OFF) {
                playing = false
                progress = currentSong.dur.toFloat()
                return
            }
            nextIdx = 0
        }

        if (nextIdx < 0) {
            nextIdx = songs.size - 1
        }

        currentIdx = nextIdx
        progress = 0f
    }

    fun playSong(id: String, open: Boolean = true) {
        val i = songs.indexOfFirst { it.id == id }
        if (i != -1) {
            currentIdx = i
            progress = 0f
            playing = true
            started = true
            if (open) {
                npOpen = true
            }
        }
    }

    fun shuffleAll() {
        shuffle = true
        val i = (0 until songs.size).random()
        currentIdx = i
        progress = 0f
        playing = true
        started = true
        npOpen = true
    }

    fun toggle() {
        playing = !playing
        started = true
    }

    fun cycleRepeat() {
        repeat = when (repeat) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
    }

    fun setBandValue(index: Int, value: Float) {
        val list = bands.toMutableList()
        if (index in list.indices) {
            list[index] = value
            bands = list
            preset = "Custom"
        }
    }

    fun applyPreset(name: String) {
        val pr = EQ_PRESETS[name]
        if (pr != null) {
            preset = name
            bands = pr
        }
    }

    fun seekTo(seconds: Float) {
        progress = seconds.coerceIn(0f, currentSong.dur.toFloat())
    }

    fun loadLocalAudio(context: android.content.Context) {
        val audioList = mutableListOf<Song>()
        val projection = arrayOf(
            android.provider.MediaStore.Audio.Media._ID,
            android.provider.MediaStore.Audio.Media.TITLE,
            android.provider.MediaStore.Audio.Media.ARTIST,
            android.provider.MediaStore.Audio.Media.ALBUM,
            android.provider.MediaStore.Audio.Media.DURATION
        )
        val selection = "${android.provider.MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${android.provider.MediaStore.Audio.Media.TITLE} ASC"
        
        context.contentResolver.query(
            android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.ALBUM)
            val durationColumn = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.DURATION)
            
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn).toString()
                val title = cursor.getString(titleColumn) ?: "Unknown Title"
                val artist = cursor.getString(artistColumn) ?: "Unknown Artist"
                val album = cursor.getString(albumColumn) ?: "Unknown Album"
                val duration = cursor.getInt(durationColumn) / 1000 // Convert ms to seconds
                
                // Randomly pick a template from our predefined ones to maintain the beautiful UI
                val template = MusicDatabase.TEMPLATES.random()
                
                audioList.add(Song(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    dur = duration.coerceAtLeast(1),
                    palette = template.palette,
                    spots = template.spots,
                    motif = template.motif
                ))
            }
        }
        
        if (audioList.isNotEmpty()) {
            songs = audioList.toList()
            currentIdx = 0
            progress = 0f
        }
    }

    fun updateSongPalette(songId: String, newPalette: MusicPalette) {
        songs = songs.map {
            if (it.id == songId) {
                it.copy(palette = newPalette)
            } else {
                it
            }
        }
    }
}
