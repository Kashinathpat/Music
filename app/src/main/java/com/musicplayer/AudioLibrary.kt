package com.musicplayer

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

/**
 * Shared MediaStore audio query and MediaItem builder used by both
 * [MusicViewModel] and [PlaybackService] (for headless playback resumption).
 */
object AudioLibrary {
    fun readAudioPermission(): String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    fun hasReadAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, readAudioPermission()) == PackageManager.PERMISSION_GRANTED

    fun albumArtUri(albumId: Long): Uri? = if (albumId >= 0) {
        ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
    } else {
        null
    }

    fun queryAudio(context: Context): List<Song> {
        if (!hasReadAudioPermission(context)) return emptyList()
        val audioList = mutableListOf<Song>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION
        )
        // The scanner leaves IS_MUSIC NULL on some files, and NULL != 0 is NULL in SQL
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.IS_MUSIC} IS NULL"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)

                while (cursor.moveToNext()) {
                    val title = cursor.getString(titleColumn) ?: "Unknown Title"
                    val artist = cursor.getString(artistColumn) ?: "Unknown Artist"
                    audioList.add(
                        Song(
                            id = cursor.getLong(idColumn).toString(),
                            title = title,
                            artist = artist,
                            album = cursor.getString(albumColumn) ?: "Unknown Album",
                            dur = (cursor.getInt(durationColumn) / 1000).coerceAtLeast(1),
                            // Replaced later by colors extracted from real album art, if any
                            palette = CoverArtGenerator.generatePalette(title, artist),
                            albumId = cursor.getLong(albumIdColumn)
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        }
        return audioList
    }

    fun buildMediaItems(songs: List<Song>): List<MediaItem> = songs.mapNotNull { song ->
        val mediaId = song.id.toLongOrNull() ?: return@mapNotNull null
        MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist)
                    .setAlbumTitle(song.album)
                    .setArtworkUri(albumArtUri(song.albumId))
                    .build()
            )
            .build()
    }
}
