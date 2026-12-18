package np.com.rebattbasnet.auramusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import np.com.rebattbasnet.auramusic.R
import np.com.rebattbasnet.auramusic.model.AuraTab
import np.com.rebattbasnet.auramusic.model.Track
import np.com.rebattbasnet.auramusic.ui.theme.AuraPurpleSoft
import np.com.rebattbasnet.auramusic.ui.theme.AuraTextSecondary
import np.com.rebattbasnet.auramusic.ui.theme.GlassBorder
import np.com.rebattbasnet.auramusic.ui.theme.GlassBorderTop
import np.com.rebattbasnet.auramusic.ui.theme.GlassBottom
import np.com.rebattbasnet.auramusic.ui.theme.GlassTop
import np.com.rebattbasnet.auramusic.ui.theme.LimePill
import np.com.rebattbasnet.auramusic.ui.theme.LimePillContent
import np.com.rebattbasnet.auramusic.ui.theme.LocalAuraPalette
import np.com.rebattbasnet.auramusic.ui.theme.ObsidianBase
import np.com.rebattbasnet.auramusic.ui.theme.ObsidianDeep
import np.com.rebattbasnet.auramusic.ui.theme.ObsidianDock
import np.com.rebattbasnet.auramusic.ui.theme.ObsidianTop

@Composable
fun AuraBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalAuraPalette.current
    val glowPrimary by animateColorAsState(palette.glowPrimary, tween(500), label = "glow1")
    val glowSecondary by animateColorAsState(palette.glowSecondary, tween(500), label = "glow2")

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianTop, ObsidianBase, ObsidianDeep)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowPrimary, Color.Transparent),
                    center = Offset(size.width * 0.86f, size.height * 0.08f),
                    radius = size.maxDimension * 0.44f
                ),
                radius = size.maxDimension * 0.44f,
                center = Offset(size.width * 0.86f, size.height * 0.08f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowSecondary, Color.Transparent),
                    center = Offset(size.width * 0.18f, size.height * 0.90f),
                    radius = size.maxDimension * 0.42f
                ),
                radius = size.maxDimension * 0.42f,
                center = Offset(size.width * 0.18f, size.height * 0.90f)
            )
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    contentPadding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(GlassTop, GlassBottom),
                    start = Offset.Zero,
                    end = Offset(400f, 600f)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(GlassBorderTop, GlassBorder)
                ),
                shape = shape
            )
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun TrackArtwork(
    track: Track,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(12.dp),
    fallbackText: String? = null
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center
    ) {
        when {
            track.localCoverRes != null -> {
                Image(
                    painter = painterResource(id = track.localCoverRes),
                    contentDescription = stringResource(R.string.cd_album_art),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            !track.coverUrl.isNullOrBlank() -> {
                AsyncImage(
                    model = track.coverUrl,
                    contentDescription = stringResource(R.string.cd_album_art),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            fallbackText != null -> {
                Text(
                    text = fallbackText,
                    style = MaterialTheme.typography.labelLarge,
                    color = AuraPurpleSoft,
                    fontWeight = FontWeight.Bold
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = stringResource(R.string.cd_album_art),
                    tint = AuraPurpleSoft,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun SpinningVinylDisc(
    track: Track,
    isPlaying: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    showFallbackTitle: Boolean = false
) {
    val palette = LocalAuraPalette.current
    val transition = rememberInfiniteTransition(label = "vinylSpin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10_000, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Restart
        ),
        label = "vinylAngle"
    )
    val rotation = if (isPlaying) angle else 0f

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = rotation }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0x28FFFFFF), Color(0xF509090E))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
            .padding(if (size >= 140.dp) 8.dp else 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(palette.accent, Color(0xFF18181B))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                track.localCoverRes != null -> {
                    Image(
                        painter = painterResource(id = track.localCoverRes),
                        contentDescription = stringResource(R.string.cd_album_art),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                !track.coverUrl.isNullOrBlank() -> {
                    AsyncImage(
                        model = track.coverUrl,
                        contentDescription = stringResource(R.string.cd_album_art),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                showFallbackTitle -> {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(top = 34.dp, start = 12.dp, end = 12.dp)
                    )
                }
            }
        }

        // Center spindle
        val spindleOuter = if (size >= 140.dp) 28.dp else 20.dp
        val spindleInner = if (size >= 140.dp) 8.dp else 6.dp
        Box(
            modifier = Modifier
                .size(spindleOuter)
                .clip(CircleShape)
                .background(Color(0xFF09090B))
                .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(spindleInner)
                    .clip(CircleShape)
                    .background(LimePill)
            )
        }
    }
}

@Composable
fun WaveformCanvas(
    bins: List<Float>,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = LocalAuraPalette.current.accent
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.36f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val barCount = bins.size.coerceAtLeast(1)
            val gap = 4.dp.toPx()
            val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2.dp.toPx())
            bins.forEachIndexed { i, raw ->
                val norm = raw.coerceIn(0.08f, 1f)
                val barHeight = (norm * size.height).coerceAtLeast(4.dp.toPx())
                val x = i * (barWidth + gap)
                val y = size.height - barHeight
                val barColor = if (i % 3 == 0) LimePill else accent
                drawRoundRect(
                    color = barColor.copy(alpha = if (isPlaying) 0.45f + norm * 0.55f else 0.35f),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth, barWidth)
                )
            }
        }
    }
}

@Composable
fun NeonSeekBar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAuraPalette.current.accent
    val currentOnSeek by androidx.compose.runtime.rememberUpdatedState(onSeek)
    var widthPx by remember { mutableFloatStateOf(1f) }
    val clamped = progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    currentOnSeek((offset.x / widthPx).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    currentOnSeek((change.position.x / widthPx).coerceIn(0f, 1f))
                }
            }
            .testTag("player_seek_bar"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
        ) {
            val trackH = 6.dp.toPx()
            val yCenter = size.height / 2f
            drawRoundRect(
                color = Color.White.copy(alpha = 0.16f),
                topLeft = Offset(0f, yCenter - trackH / 2f),
                size = Size(size.width, trackH),
                cornerRadius = CornerRadius(trackH, trackH)
            )
            val fillW = (size.width * clamped).coerceAtLeast(0f)
            drawRoundRect(
                color = LimePill,
                topLeft = Offset(0f, yCenter - trackH / 2f),
                size = Size(fillW, trackH),
                cornerRadius = CornerRadius(trackH, trackH)
            )
            val thumbRadius = 8.dp.toPx()
            val thumbX = fillW.coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius))
            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = Offset(thumbX, yCenter)
            )
            drawCircle(
                color = accent,
                radius = thumbRadius,
                center = Offset(thumbX, yCenter),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
fun FloatingCapsuleDock(
    activeTab: AuraTab,
    isPlaying: Boolean,
    onSelectTab: (AuraTab) -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playPauseLabel = if (isPlaying) {
        stringResource(R.string.cd_pause)
    } else {
        stringResource(R.string.cd_play)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(999.dp),
            color = ObsidianDock,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            shadowElevation = 18.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockTabItem(
                    icon = Icons.Rounded.Home,
                    contentDesc = stringResource(R.string.cd_tab_desk),
                    selected = activeTab == AuraTab.DESK,
                    onClick = { onSelectTab(AuraTab.DESK) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dock_tab_desk")
                )
                DockTabItem(
                    icon = Icons.Rounded.Album,
                    contentDesc = stringResource(R.string.cd_tab_player),
                    selected = activeTab == AuraTab.PLAYER,
                    onClick = { onSelectTab(AuraTab.PLAYER) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dock_tab_player")
                )
                DockTabItem(
                    icon = Icons.Rounded.Public,
                    contentDesc = stringResource(R.string.cd_tab_online),
                    selected = activeTab == AuraTab.ONLINE,
                    onClick = { onSelectTab(AuraTab.ONLINE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dock_tab_online")
                )

                // Center mini equalizer play/pause capsule button
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable(onClick = onTogglePlayPause)
                        .semantics { contentDescription = playPauseLabel }
                        .testTag("dock_mini_play_button"),
                    contentAlignment = Alignment.Center
                ) {
                    MiniEqBars(isPlaying = isPlaying)
                }

                DockTabItem(
                    icon = Icons.Rounded.Tune,
                    contentDesc = stringResource(R.string.cd_tab_eq),
                    selected = activeTab == AuraTab.EQ,
                    onClick = { onSelectTab(AuraTab.EQ) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dock_tab_eq")
                )
            }
        }
    }
}

@Composable
private fun DockTabItem(
    icon: ImageVector,
    contentDesc: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) LimePill else Color.Transparent,
        animationSpec = tween(220),
        label = "dockBg"
    )
    val tintColor by animateColorAsState(
        targetValue = if (selected) LimePillContent else AuraTextSecondary,
        animationSpec = tween(220),
        label = "dockTint"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(44.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .semantics { contentDescription = contentDesc },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tintColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun MiniEqBars(isPlaying: Boolean) {
    val transition = rememberInfiniteTransition(label = "miniEq")
    val h1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), AnimRepeatMode.Reverse),
        label = "b1"
    )
    val h2 by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(360), AnimRepeatMode.Reverse),
        label = "b2"
    )
    val h3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(490), AnimRepeatMode.Reverse),
        label = "b3"
    )

    val bars = listOf(
        (if (isPlaying) h1 else 0.30f) to LimePill,
        (if (isPlaying) h2 else 0.42f) to AuraPurpleSoft,
        (if (isPlaying) h3 else 0.28f) to LimePill
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(16.dp)
    ) {
        bars.forEach { (factor, color) ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((16f * factor).dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
fun PillSpacer(width: Dp = 6.dp) {
    Spacer(modifier = Modifier.width(width))
}
