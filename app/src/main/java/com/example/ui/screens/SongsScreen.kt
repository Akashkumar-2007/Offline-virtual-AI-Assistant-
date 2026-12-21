package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DanceStyle
import com.example.data.SongTrack
import com.example.engine.SongCatalog
import com.example.ui.MainUiState
import com.example.ui.stage.MicroWaveformBar
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StageCard
import com.example.ui.theme.StageOutlineSubtle
import com.example.ui.theme.StageVoid

@Composable
fun SongsScreen(
    state: MainUiState,
    onPlaySong: (String) -> Unit,
    onStopSong: () -> Unit,
    onDanceStyleSelect: (DanceStyle) -> Unit,
    onOpenStage: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Offline Stage Setlist",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Real-time 22.05 kHz formant vocal synthesis locked to procedural dance animation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                Text(
                    text = "Choreography Style",
                    style = MaterialTheme.typography.titleSmall,
                    color = CyberCyan,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DanceStyle.entries.take(2).forEach { style ->
                        DanceChip(
                            style = style,
                            selected = state.danceStyle == style,
                            onClick = { onDanceStyleSelect(style) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DanceStyle.entries.drop(2).forEach { style ->
                        DanceChip(
                            style = style,
                            selected = state.danceStyle == style,
                            onClick = { onDanceStyleSelect(style) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            items(SongCatalog.tracks, key = { it.id }) { track ->
                val isPlayingThis = state.synth.isPlaying && state.synth.activeSongId == track.id
                SongTrackCard(
                    track = track,
                    isPlaying = isPlayingThis,
                    progress = if (isPlayingThis) state.synth.progress else 0f,
                    amplitude = if (isPlayingThis) state.synth.vocalAmplitude else 0f,
                    onPlayToggle = {
                        if (isPlayingThis) {
                            onStopSong()
                        } else {
                            onPlaySong(track.id)
                            onOpenStage()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DanceChip(
    style: DanceStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier.testTag("dance_chip_${style.name.lowercase()}"),
        label = {
            Text(
                text = style.label,
                maxLines = 1,
                softWrap = false
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = StageCard,
            selectedContainerColor = SakuraPink.copy(alpha = 0.22f),
            selectedLabelColor = SakuraPink
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = StageOutlineSubtle,
            selectedBorderColor = SakuraPink
        )
    )
}

@Composable
private fun SongTrackCard(
    track: SongTrack,
    isPlaying: Boolean,
    progress: Float,
    amplitude: Float,
    onPlayToggle: () -> Unit
) {
    val accent = Color(track.accentColorHex)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = StageCard,
        border = BorderStroke(1.dp, if (isPlaying) accent.copy(alpha = 0.72f) else StageOutlineSubtle),
        tonalElevation = if (isPlaying) 6.dp else 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPlaying) {
                        MicroWaveformBar(amplitude = amplitude, color = accent)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${track.mood} · ${track.bpm} BPM · ${track.keyLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }

                IconButton(
                    onClick = onPlayToggle,
                    modifier = Modifier.testTag("play_song_${track.id}"),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = accent,
                        contentColor = StageVoid
                    )
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) {
                            stringResource(R.string.action_stop_song)
                        } else {
                            stringResource(R.string.action_play_song)
                        },
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            if (isPlaying) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    color = accent,
                    trackColor = StageOutlineSubtle
                )
            }
        }
    }
}
