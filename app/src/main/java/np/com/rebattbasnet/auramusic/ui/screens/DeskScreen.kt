package np.com.rebattbasnet.auramusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import np.com.rebattbasnet.auramusic.R
import np.com.rebattbasnet.auramusic.model.AuraUiState
import np.com.rebattbasnet.auramusic.model.Track
import np.com.rebattbasnet.auramusic.model.formatDurationSeconds
import np.com.rebattbasnet.auramusic.ui.components.GlassCard
import np.com.rebattbasnet.auramusic.ui.components.SpinningVinylDisc
import np.com.rebattbasnet.auramusic.ui.components.TrackArtwork
import np.com.rebattbasnet.auramusic.ui.theme.AuraRose
import np.com.rebattbasnet.auramusic.ui.theme.AuraTextSecondary
import np.com.rebattbasnet.auramusic.ui.theme.GlassRowBg
import np.com.rebattbasnet.auramusic.ui.theme.LavenderDeep
import np.com.rebattbasnet.auramusic.ui.theme.LavenderLight
import np.com.rebattbasnet.auramusic.ui.theme.LavenderMid
import np.com.rebattbasnet.auramusic.ui.theme.LimePill
import np.com.rebattbasnet.auramusic.ui.theme.LimePillContent

@Composable
fun DeskScreen(
    state: AuraUiState,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onPlayTrackAt: (Int) -> Unit,
    onPlayAllFavorites: () -> Unit,
    onJumpToOnline: () -> Unit,
    modifier: Modifier = Modifier
) {
    val current = state.currentTrack
    val isCurrentFav = current.id in state.favorites
    val favItems = state.favoriteTracksWithIndex
    val filteredItems = state.filteredTracksWithIndex

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Curated & Now Playing Spotlight
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.desk_curated_heading),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White
                )
                Text(
                    text = "${state.tracks.size} tracks",
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraTextSecondary
                )
            }

            // Lavender Gradient Spotlight Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(16.dp, RoundedCornerShape(26.dp))
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(LavenderLight, LavenderMid, LavenderDeep)
                        )
                    )
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.desk_spotlight_label),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = Color(0xBF18181B)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = LimePillContent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = current.spotlightSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xCC18181B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Play/Pause dark circle button
                            val playCd = stringResource(if (state.isPlaying) R.string.cd_pause else R.string.cd_play)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(LimePillContent)
                                    .clickable(onClick = onTogglePlayPause)
                                    .semantics { contentDescription = playCd }
                                    .testTag("spotlight_play_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            // Favorite button
                            val favCd = stringResource(R.string.cd_favorite)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.48f))
                                    .clickable { onToggleFavorite(current.id) }
                                    .semantics { contentDescription = favCd }
                                    .testTag("spotlight_fav_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isCurrentFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = null,
                                    tint = if (isCurrentFav) Color(0xFFE11D48) else LimePillContent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            // Download button (only for online tracks)
                            if (current.isOnline) {
                                val dlCd = stringResource(R.string.cd_download)
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.48f))
                                        .clickable { onDownloadTrack(current) }
                                        .semantics { contentDescription = dlCd }
                                        .testTag("spotlight_download_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = LimePillContent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Next pill button
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.36f))
                                    .clickable(onClick = onNextTrack)
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                                    .testTag("spotlight_next_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.action_next),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LimePillContent,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = null,
                                    tint = LimePillContent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    SpinningVinylDisc(
                        track = current,
                        isPlaying = state.isPlaying,
                        size = 92.dp
                    )
                }
            }
        }

        // Favorite Songs Glass Card
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(AuraRose.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = AuraRose,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.desk_favorites_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(LimePill)
                        .clickable(onClick = onPlayAllFavorites)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("play_all_favs_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Play Favs (${state.favorites.size})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = LimePillContent
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (favItems.isEmpty()) {
                Text(
                    text = stringResource(R.string.desk_favorites_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = AuraTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    favItems.forEach { (idx, track) ->
                        val active = idx == state.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) Color.White.copy(alpha = 0.14f) else GlassRowBg)
                                .border(
                                    1.dp,
                                    if (active) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { onPlayTrackAt(idx) }
                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (active) LimePill else Color.White.copy(alpha = 0.10f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = if (active) LimePillContent else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.labelLarge,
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
                            IconButton(
                                onClick = { onToggleFavorite(track.id) },
                                modifier = Modifier.testTag("fav_remove_${track.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = stringResource(R.string.cd_favorite),
                                    tint = AuraRose,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Tracks & Playlists Section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.desk_top_tracks),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White
                )
                Text(
                    text = stringResource(R.string.action_search_online),
                    style = MaterialTheme.typography.labelLarge,
                    color = LimePill,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onJumpToOnline)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("jump_to_online_button")
                )
            }

            if (filteredItems.isEmpty()) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.desk_empty_filter),
                        style = MaterialTheme.typography.bodySmall,
                        color = AuraTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filteredItems.forEach { (idx, track) ->
                        val active = idx == state.currentIndex
                        val isFav = track.id in state.favorites
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlayTrackAt(idx) }
                                .testTag("track_row_$idx"),
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = 10.dp
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TrackArtwork(
                                    track = track,
                                    modifier = Modifier.size(44.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    fallbackText = "${idx + 1}"
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (active) LimePill else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val meta = when {
                                        track.isOnline -> "${track.artist} • Online"
                                        track.durationSec > 0 -> "${track.artist} • ${formatDurationSeconds(track.durationSec)}"
                                        else -> "${track.artist} • Audio"
                                    }
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AuraTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (track.isOnline) {
                                    IconButton(
                                        onClick = { onDownloadTrack(track) },
                                        modifier = Modifier.testTag("row_dl_$idx")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = stringResource(R.string.cd_download),
                                            tint = LimePill,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = { onToggleFavorite(track.id) },
                                    modifier = Modifier.testTag("row_fav_$idx")
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = stringResource(R.string.cd_favorite),
                                        tint = if (isFav) AuraRose else AuraTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { onPlayTrackAt(idx) },
                                    modifier = Modifier.testTag("row_play_$idx")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(if (active) LimePill else Color.White.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (active && state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = stringResource(R.string.cd_play),
                                            tint = if (active) LimePillContent else Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
