package com.musicplayer

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import java.util.Locale

data class AudioFolder(
    val path: String,
    val displayName: String,
    val count: Int
)

data class LibraryScanResult(
    val songs: List<Song>,
    val folders: List<AudioFolder>,
    val totalCount: Int
)

data class SongInfo(
    val filePath: String,
    val format: String,
    val bitrateKbps: Int? = null,
    val estimatedBitrate: Boolean = false,
    val sampleRateHz: Int? = null,
    val fileSizeBytes: Long? = null,
    val mimeType: String? = null
)

/**
 * Shared MediaStore audio query, filtering, metadata inspection, and MediaItem
 * builder used by [MusicViewModel], [PlaybackService], and the song info sheet.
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

    fun songContentUri(songId: String): Uri? =
        songId.toLongOrNull()?.let {
            ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, it)
        }

    fun normalizeFolder(dataPath: String?, relativePath: String?): String {
        val rel = relativePath?.trim()?.trim('/')?.replace('\\', '/')
        if (!rel.isNullOrEmpty()) return rel
        val data = dataPath?.trim()?.replace('\\', '/') ?: return ""
        val lastSlash = data.lastIndexOf('/')
        if (lastSlash <= 0) return ""
        val parent = data.substring(0, lastSlash)
        return parent.removePrefix("/storage/emulated/0/").trim('/')
    }

    fun folderDisplayName(folderPath: String): String {
        if (folderPath.isBlank()) return "Internal storage"
        val clean = folderPath.trim('/')
        return clean.substringAfterLast('/', clean).ifBlank { clean }
    }

    fun applyFilter(songs: List<Song>, filter: LibraryFilter): List<Song> {
        val minDur = filter.minDurationSec.coerceAtLeast(0)
        val excluded = filter.excludedFolders
        if (minDur == 0 && excluded.isEmpty()) return songs
        return songs.filter { song ->
            (minDur == 0 || song.dur >= minDur) &&
                (excluded.isEmpty() || song.folder !in excluded)
        }
    }

    fun scanLibrary(context: Context, filter: LibraryFilter): LibraryScanResult {
        if (!hasReadAudioPermission(context)) {
            return LibraryScanResult(emptyList(), emptyList(), 0)
        }
        val allSongs = mutableListOf<Song>()
        val folderCounts = linkedMapOf<String, Int>()
        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            @Suppress("DEPRECATION")
            MediaStore.Audio.Media.DATA
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
        // The scanner leaves IS_MUSIC NULL on some files, and NULL != 0 is NULL in SQL
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.IS_MUSIC} IS NULL"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projectionList.toTypedArray(),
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
                @Suppress("DEPRECATION")
                val dataColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val title = cursor.getString(titleColumn) ?: "Unknown Title"
                    val artist = cursor.getString(artistColumn) ?: "Unknown Artist"
                    val dataPath = if (dataColumn >= 0) cursor.getString(dataColumn) else null
                    val relPath = if (relColumn >= 0) cursor.getString(relColumn) else null
                    val folder = normalizeFolder(dataPath, relPath)
                    folderCounts[folder] = (folderCounts[folder] ?: 0) + 1

                    allSongs.add(
                        Song(
                            id = cursor.getLong(idColumn).toString(),
                            title = title,
                            artist = artist,
                            album = cursor.getString(albumColumn) ?: "Unknown Album",
                            dur = (cursor.getInt(durationColumn) / 1000).coerceAtLeast(1),
                            // Replaced later by colors extracted from real album art, if any
                            palette = CoverArtGenerator.generatePalette(title, artist),
                            albumId = cursor.getLong(albumIdColumn),
                            folder = folder
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return LibraryScanResult(emptyList(), emptyList(), 0)
        }

        val folders = folderCounts.entries
            .map { (path, count) ->
                AudioFolder(
                    path = path,
                    displayName = folderDisplayName(path),
                    count = count
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.path })

        return LibraryScanResult(
            songs = applyFilter(allSongs, filter),
            folders = folders,
            totalCount = allSongs.size
        )
    }

    fun queryAudio(context: Context): List<Song> =
        scanLibrary(context, PlaybackStore.loadFilter(context)).songs

    fun formatLabel(mimeType: String?, filePath: String?): String {
        val ext = filePath?.substringAfterLast('.', "")
            ?.takeIf { it.isNotBlank() && !it.contains('/') && it.length <= 5 }
            ?.uppercase(Locale.ROOT)
        return when (mimeType?.lowercase(Locale.ROOT)) {
            "audio/mpeg", "audio/mp3" -> "MP3"
            "audio/flac", "audio/x-flac" -> "FLAC"
            "audio/mp4", "audio/m4a", "audio/x-m4a", "audio/aac" -> ext ?: "M4A"
            "audio/ogg", "application/ogg" -> ext ?: "OGG"
            "audio/opus" -> "OPUS"
            "audio/wav", "audio/x-wav", "audio/wave" -> "WAV"
            "audio/amr" -> "AMR"
            "audio/webm" -> "WEBM"
            else -> ext ?: mimeType?.substringAfter('/')?.uppercase(Locale.ROOT) ?: "Audio"
        }
    }

    fun loadSongInfo(context: Context, song: Song): SongInfo {
        val uri = songContentUri(song.id)
            ?: return SongInfo(filePath = song.folder.ifBlank { "Unknown" }, format = "Audio")

        var filePath: String? = null
        var mimeType: String? = null
        var sizeBytes: Long? = null
        var bitrateKbps: Int? = null
        var sampleRateHz: Int? = null

        val projectionList = mutableListOf(
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
            @Suppress("DEPRECATION")
            MediaStore.Audio.Media.DATA
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projectionList.add(MediaStore.Audio.Media.BITRATE)
        }

        try {
            context.contentResolver.query(uri, projectionList.toTypedArray(), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                    @Suppress("DEPRECATION")
                    val dataIdx = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                    val relIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                    } else -1
                    val brIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                    } else -1

                    val displayName = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    val data = if (dataIdx >= 0) cursor.getString(dataIdx) else null
                    val rel = if (relIdx >= 0) cursor.getString(relIdx) else null
                    filePath = when {
                        !data.isNullOrBlank() -> data
                        !rel.isNullOrBlank() && !displayName.isNullOrBlank() -> "${rel.trimEnd('/')}/$displayName"
                        !displayName.isNullOrBlank() -> displayName
                        else -> song.folder.ifBlank { "Unknown" }
                    }
                    mimeType = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                    sizeBytes = if (sizeIdx >= 0) cursor.getLong(sizeIdx).takeIf { it > 0L } else null
                    if (brIdx >= 0) {
                        val br = cursor.getInt(brIdx)
                        if (br > 0) bitrateKbps = (br / 1000).coerceAtLeast(1)
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to MediaMetadataRetriever where possible
        }

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            if (bitrateKbps == null) {
                val br = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
                if (br != null && br > 0) bitrateKbps = (br / 1000).coerceAtLeast(1)
            }
            val sr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
            if (sr != null && sr > 0) sampleRateHz = sr
            if (mimeType.isNullOrBlank()) {
                mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
            }
        } catch (_: Exception) {
            // Keep MediaStore metadata if extractor cannot open the stream
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        val (resolvedBitrate, estimated) = resolveBitrateKbps(
            reportedKbps = bitrateKbps,
            fileSizeBytes = sizeBytes,
            durationSec = song.dur
        )

        return SongInfo(
            filePath = filePath ?: song.folder.ifBlank { "Unknown" },
            format = formatLabel(mimeType, filePath),
            bitrateKbps = resolvedBitrate,
            estimatedBitrate = estimated,
            sampleRateHz = sampleRateHz,
            fileSizeBytes = sizeBytes,
            mimeType = mimeType
        )
    }

    /**
     * Android's MediaMetadataRetriever reports the first frame header bitrate on
     * some VBR MP3 files (often a 32 kbps Xing/silence frame). Fall back to the
     * average file bitrate when the reported value is missing or clearly bogus.
     */
    fun resolveBitrateKbps(
        reportedKbps: Int?,
        fileSizeBytes: Long?,
        durationSec: Int
    ): Pair<Int?, Boolean> {
        val approxAvg = if (fileSizeBytes != null && fileSizeBytes > 0L && durationSec > 1) {
            ((fileSizeBytes * 8L) / (durationSec.toLong() * 1000L)).toInt()
                .takeIf { it in 32..3000 }
        } else {
            null
        }
        return when {
            reportedKbps == null || reportedKbps <= 0 -> approxAvg to (approxAvg != null)
            reportedKbps < 64 && approxAvg != null && approxAvg > reportedKbps * 2 -> approxAvg to true
            else -> reportedKbps to false
        }
    }

    fun formatFileSize(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            String.format(Locale.US, "%d KB", (bytes / 1024L).coerceAtLeast(1L))
        }
    }

    fun formatSampleRate(hz: Int): String =
        if (hz % 1000 == 0) "${hz / 1000} kHz"
        else String.format(Locale.US, "%.1f kHz", hz / 1000.0)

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
