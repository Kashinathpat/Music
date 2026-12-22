package com.musicplayer.ui.components

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.musicplayer.AudioLibrary
import com.musicplayer.Song
import com.musicplayer.SongInfo
import com.musicplayer.ui.theme.AppType
import com.musicplayer.ui.theme.LocalMusicTokens
import com.musicplayer.ui.theme.MorphShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongInfoSheet(
    song: Song,
    cover: ImageBitmap?,
    onDismiss: () -> Unit,
    preloadedInfo: SongInfo? = null
) {
    val tokens = LocalMusicTokens.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val squircleShape = remember { MorphShapes.staticShape(MorphShapes.squircle) }

    var info by remember(song.id, preloadedInfo) { mutableStateOf(preloadedInfo) }
    var loading by remember(song.id, preloadedInfo) { mutableStateOf(preloadedInfo == null) }

    LaunchedEffect(song.id, preloadedInfo) {
        if (preloadedInfo != null) {
            info = preloadedInfo
            loading = false
            return@LaunchedEffect
        }
        loading = true
        val loaded = withContext(Dispatchers.IO) {
            AudioLibrary.loadSongInfo(context, song)
        }
        info = loaded
        loading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.c1,
        contentColor = tokens.on,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(tokens.on2.copy(alpha = 0.4f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            // Track summary header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(squircleShape)
                ) {
                    CoverArtBox(
                        cover = cover,
                        fallbackColor = tokens.c2,
                        contentDescription = song.album,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = AppType.rowTitle,
                        color = tokens.on,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append(song.artist)
                            if (song.album.isNotBlank()) {
                                append(" · ")
                                append(song.album)
                            }
                        },
                        style = AppType.cardSub,
                        color = tokens.on2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = fmtTime(song.dur.toFloat()),
                    style = AppType.rowDuration,
                    color = tokens.on2
                )
            }

            // Segmented metadata rows matching app card geometry
            val currentInfo = info
            val formatValue = when {
                loading -> "Reading file..."
                currentInfo == null -> "Unknown"
                else -> buildList {
                    add(currentInfo.format)
                    currentInfo.sampleRateHz?.let { add(AudioLibrary.formatSampleRate(it)) }
                    currentInfo.fileSizeBytes?.let { add(AudioLibrary.formatFileSize(it)) }
                }.joinToString(" · ")
            }
            val bitrateValue = when {
                loading -> "Reading file..."
                currentInfo?.bitrateKbps != null -> {
                    val prefix = if (currentInfo.estimatedBitrate) "~" else ""
                    "$prefix${currentInfo.bitrateKbps} kbps"
                }
                else -> "Unknown"
            }
            val pathValue = when {
                loading -> "Reading file..."
                currentInfo != null -> currentInfo.filePath
                else -> song.folder.ifBlank { "Unknown" }
            }

            InfoFieldCard(
                label = "File path",
                value = pathValue,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            InfoFieldCard(
                label = "Format",
                value = formatValue,
                shape = RoundedCornerShape(6.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            InfoFieldCard(
                label = "Bitrate",
                value = bitrateValue,
                shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            val shareUri = AudioLibrary.songContentUri(song.id)
            val shareEnabled = shareUri != null
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(27.dp))
                    .background(tokens.pri.copy(alpha = if (shareEnabled) 1f else 0.5f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = shareEnabled,
                        role = Role.Button
                    ) {
                        val uri = shareUri ?: return@clickable
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = currentInfo?.mimeType ?: "audio/*"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share ${song.title}"))
                        onDismiss()
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                Icon(
                    imageVector = AppIcons.Share,
                    contentDescription = null,
                    tint = tokens.onPri,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Share audio",
                    style = AppType.ctaLabel,
                    color = tokens.onPri
                )
            }
        }
    }
}

@Composable
private fun InfoFieldCard(
    label: String,
    value: String,
    shape: RoundedCornerShape
) {
    val tokens = LocalMusicTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tokens.c2)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            style = AppType.sectionLabel,
            color = tokens.pri
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = AppType.cardSub,
            color = tokens.on
        )
    }
}
