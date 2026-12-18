package np.com.rebattbasnet.auramusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import np.com.rebattbasnet.auramusic.R
import np.com.rebattbasnet.auramusic.data.OnlineGenre
import np.com.rebattbasnet.auramusic.model.AuraUiState
import np.com.rebattbasnet.auramusic.model.OnlineSearchState
import np.com.rebattbasnet.auramusic.model.Track
import np.com.rebattbasnet.auramusic.model.formatDurationSeconds
import np.com.rebattbasnet.auramusic.ui.components.GlassCard
import np.com.rebattbasnet.auramusic.ui.components.TrackArtwork
import np.com.rebattbasnet.auramusic.ui.theme.AuraRose
import np.com.rebattbasnet.auramusic.ui.theme.AuraTextSecondary
import np.com.rebattbasnet.auramusic.ui.theme.GlassRowBg
import np.com.rebattbasnet.auramusic.ui.theme.LimePill
import np.com.rebattbasnet.auramusic.ui.theme.LimePillContent

@Composable
fun OnlineSearchScreen(
    state: AuraUiState,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSelectGenre: (OnlineGenre) -> Unit,
    onLoadTrending: () -> Unit,
    onLoadMore: () -> Unit,
    onPlayOnlineTrack: (Track) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onPickFilesClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(state.requestSearchFocusTick) {
        if (state.requestSearchFocusTick > 0) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Search Input Glass Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            contentPadding = 12.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = LimePill,
                        modifier = Modifier.size(18.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (state.onlineQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.online_search_hint),
                                style = MaterialTheme.typography.labelLarge,
                                color = AuraTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = state.onlineQuery,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.labelLarge.copy(color = Color.White),
                            cursorBrush = SolidColor(LimePill),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    keyboardController?.hide()
                                    onSearch()
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("online_search_input")
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(LimePill)
                        .clickable {
                            keyboardController?.hide()
                            onSearch()
                        }
                        .padding(horizontal = 16.dp)
                        .testTag("online_search_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_search),
                        style = MaterialTheme.typography.labelLarge,
                        color = LimePillContent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.onlineStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = AuraTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_trending),
                    style = MaterialTheme.typography.labelLarge,
                    color = LimePill,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onLoadTrending)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("load_trending_button")
                )
            }
        }

        // Scrollable Genre / Mood Quick-Filter Chips (50 tracks per genre + Load More!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OnlineGenre.entries.forEach { genre ->
                val selected = state.onlineQuery.isBlank() && genre == state.selectedOnlineGenre
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(if (selected) LimePill else Color.White.copy(alpha = 0.08f))
                        .then(
                            if (!selected) {
                                Modifier.border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                            } else Modifier
                        )
                        .clickable { onSelectGenre(genre) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .testTag("genre_chip_${genre.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = genre.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) LimePillContent else Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Import Local Hint Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.25f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                .clickable(onClick = onPickFilesClick)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("online_import_hint_box"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.online_drop_hint),
                style = MaterialTheme.typography.bodySmall,
                color = AuraTextSecondary,
                textAlign = TextAlign.Center
            )
        }

        // Results Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            contentPadding = 12.dp
        ) {
            when (val result = state.onlineState) {
                OnlineSearchState.Idle -> {
                    Text(
                        text = stringResource(R.string.online_empty_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuraTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp, horizontal = 12.dp)
                    )
                }

                OnlineSearchState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = LimePill,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = stringResource(R.string.online_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = AuraTextSecondary
                        )
                    }
                }

                is OnlineSearchState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = result.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AuraRose,
                            textAlign = TextAlign.Center
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(LimePill)
                                .clickable(onClick = onLoadTrending)
                                .padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Retry",
                                style = MaterialTheme.typography.labelLarge,
                                color = LimePillContent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                is OnlineSearchState.Success -> {
                    if (result.tracks.isEmpty()) {
                        Text(
                            text = stringResource(R.string.online_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AuraTextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            result.tracks.forEachIndexed { idx, track ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(GlassRowBg)
                                        .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                                        .clickable { onPlayOnlineTrack(track) }
                                        .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                                        .testTag("online_result_$idx"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TrackArtwork(
                                        track = track,
                                        modifier = Modifier.size(44.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${track.artist} • ${formatDurationSeconds(track.durationSec)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AuraTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDownloadTrack(track) },
                                        modifier = Modifier.testTag("online_dl_$idx")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = stringResource(R.string.cd_download),
                                            tint = LimePill,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onPlayOnlineTrack(track) },
                                        modifier = Modifier.testTag("online_play_$idx")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(LimePill),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = stringResource(R.string.cd_play),
                                                tint = LimePillContent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (result.hasMore) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.10f))
                                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                        .clickable(enabled = !result.isLoadingMore, onClick = onLoadMore)
                                        .padding(vertical = 12.dp)
                                        .testTag("online_load_more_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (result.isLoadingMore) {
                                        CircularProgressIndicator(
                                            color = LimePill,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Text(
                                            text = stringResource(R.string.action_load_more),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = LimePill,
                                            fontWeight = FontWeight.Bold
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
