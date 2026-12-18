package np.com.rebattbasnet.auramusic.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import np.com.rebattbasnet.auramusic.R
import np.com.rebattbasnet.auramusic.model.AuraUiState
import np.com.rebattbasnet.auramusic.model.RepeatMode
import np.com.rebattbasnet.auramusic.model.Track
import np.com.rebattbasnet.auramusic.model.formatDurationMs
import np.com.rebattbasnet.auramusic.ui.components.GlassCard
import np.com.rebattbasnet.auramusic.ui.components.NeonSeekBar
import np.com.rebattbasnet.auramusic.ui.components.SpinningVinylDisc
import np.com.rebattbasnet.auramusic.ui.components.WaveformCanvas
import np.com.rebattbasnet.auramusic.ui.theme.AuraRose
import np.com.rebattbasnet.auramusic.ui.theme.AuraTextSecondary
import np.com.rebattbasnet.auramusic.ui.theme.LimePill
import np.com.rebattbasnet.auramusic.ui.theme.LimePillContent
import np.com.rebattbasnet.auramusic.ui.theme.LocalAuraPalette
import kotlin.math.roundToInt

@Composable
fun PlayerScreen(
    state: AuraUiState,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onToggleWakeLock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAuraPalette.current
    val track = state.currentTrack
    val isFav = track.id in state.favorites
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Main Visualizer & Vinyl Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            contentPadding = 16.dp
        ) {
            // Top source badge + download + fav row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = track.sourceBadge,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (track.isOnline) {
                        IconButton(
                            onClick = { onDownloadTrack(track) },
                            modifier = Modifier.testTag("player_download_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = stringResource(R.string.cd_download),
                                tint = LimePill,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { onToggleFavorite(track.id) },
                        modifier = Modifier.testTag("player_fav_button")
                    ) {
                        Icon(
                            imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = stringResource(R.string.cd_favorite),
                            tint = if (isFav) AuraRose else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Beat-reactive neon halo + progress arc + spinning vinyl disc
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.size(226.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val haloScale = 1f + state.bassEnergy * 0.12f
                    val haloAlpha = if (state.isPlaying) 0.35f + state.bassEnergy * 0.65f else 0.22f

                    // Pulsing Beat Halo Ring
                    Box(
                        modifier = Modifier
                            .size(208.dp)
                            .graphicsLayer {
                                scaleX = haloScale
                                scaleY = haloScale
                                alpha = haloAlpha
                            }
                            .clip(CircleShape)
                            .border(2.5.dp, palette.accent, CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(palette.accent.copy(alpha = 0.28f), Color.Transparent)
                                )
                            )
                    )

                    // Circular Neon Progress Ring
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 3.5.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.08f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(palette.accent, LimePill, palette.accent)
                            ),
                            startAngle = -90f,
                            sweepAngle = progress * 360f,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }

                    // Spinning Vinyl Disc with Artwork
                    SpinningVinylDisc(
                        track = track,
                        isPlaying = state.isPlaying,
                        size = 178.dp,
                        showFallbackTitle = true
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Live 26-Bar Waveform Spectrum
            WaveformCanvas(
                bins = state.spectrumBins,
                isPlaying = state.isPlaying
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Track Info + Wake Lock Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = AuraTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val wakeCd = stringResource(R.string.cd_wake_lock)
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(if (state.wakeLockEnabled) LimePill else Color.White.copy(alpha = 0.10f))
                        .clickable(onClick = onToggleWakeLock)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .semantics { contentDescription = wakeCd }
                        .testTag("wake_lock_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = if (state.wakeLockEnabled) LimePillContent else Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_awake),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.wakeLockEnabled) LimePillContent else Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Interactive Seek Bar + Monospace Timestamps
            NeonSeekBar(
                progress = progress,
                onSeek = onSeek
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDurationMs(state.positionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraTextSecondary
                )
                Text(
                    text = formatDurationMs(state.durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraTextSecondary
                )
            }
        }

        // Transport Controls & Volume Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            contentPadding = 16.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Shuffle
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (state.isShuffle) LimePill else Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onToggleShuffle)
                        .testTag("shuffle_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.cd_shuffle),
                        tint = if (state.isShuffle) LimePillContent else AuraTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Previous
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onPrevious)
                        .testTag("prev_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Main Play/Pause
                val playCd = stringResource(if (state.isPlaying) R.string.cd_pause else R.string.cd_play)
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(LimePill)
                        .clickable(onClick = onTogglePlayPause)
                        .semantics { contentDescription = playCd }
                        .testTag("main_play_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = LimePillContent,
                        modifier = Modifier.size(32.dp)
                    )
                }

                // Next
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onNext)
                        .testTag("next_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.cd_next),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Repeat
                val repeatActive = state.repeatMode != RepeatMode.OFF
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (repeatActive) LimePill else Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onCycleRepeat)
                        .testTag("repeat_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatMode.ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        contentDescription = stringResource(R.string.cd_repeat),
                        tint = if (repeatActive) LimePillContent else AuraTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.cd_volume),
                    tint = AuraTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Slider(
                    value = state.volume,
                    onValueChange = onVolumeChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = LimePill,
                        activeTrackColor = LimePill,
                        inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("volume_slider")
                )
                Text(
                    text = "${(state.volume * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(40.dp)
                )
            }
        }
    }
}
