package np.com.rebattbasnet.auramusic.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import np.com.rebattbasnet.auramusic.R
import np.com.rebattbasnet.auramusic.ui.theme.AuraCyan
import np.com.rebattbasnet.auramusic.ui.theme.AuraPurpleSoft
import np.com.rebattbasnet.auramusic.ui.theme.AuraTextMuted
import np.com.rebattbasnet.auramusic.ui.theme.AuraTextSecondary
import np.com.rebattbasnet.auramusic.ui.theme.LimePill
import np.com.rebattbasnet.auramusic.ui.theme.LocalAuraPalette
import np.com.rebattbasnet.auramusic.ui.theme.ObsidianBase
import np.com.rebattbasnet.auramusic.ui.theme.ObsidianTop
import kotlin.math.roundToInt

/**
 * GPU-safe animated opening overlay without RenderEffect blur() so older GPUs
 * and Android 12-16 emulators/phones never flash or stall on a black frame.
 */
@Composable
fun AuraSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val palette = LocalAuraPalette.current
    var progress by remember { mutableFloatStateOf(0.08f) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        val steps = 22
        for (i in 1..steps) {
            progress = i.toFloat() / steps
            delay(36L)
        }
        delay(120L)
        onFinished()
    }

    val stages = listOf(
        25 to "Booting Audio Engine…",
        55 to "Calibrating 5-Band Equalizer…",
        85 to "Connecting Audius Catalog…",
        100 to "Aura Ready"
    )
    val percent = (progress * 100f).roundToInt().coerceIn(0, 100)
    val statusMsg = stages.firstOrNull { percent <= it.first }?.second ?: stages.last().second

    val transition = rememberInfiniteTransition(label = "splash")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "ringSpin"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            tween(850, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "corePulse"
    )

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(340))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(ObsidianTop, ObsidianBase)))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onFinished
                ),
            contentAlignment = Alignment.Center
        ) {
            // Responsive GPU-safe atmospheric radial glow (no hardcoded pixel center, no blur modifier)
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.accent.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.36f),
                        radius = size.maxDimension * 0.48f
                    ),
                    radius = size.maxDimension * 0.48f,
                    center = Offset(size.width * 0.5f, size.height * 0.36f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(LimePill.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.25f, size.height * 0.78f),
                        radius = size.maxDimension * 0.36f
                    ),
                    radius = size.maxDimension * 0.36f,
                    center = Offset(size.width * 0.25f, size.height * 0.78f)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 32.dp)
            ) {
                Box(
                    modifier = Modifier.size(144.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // GPU-safe soft outer glow using radial gradient (replaces .blur())
                    Canvas(modifier = Modifier.size(156.dp)) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    palette.accent.copy(alpha = 0.50f),
                                    LimePill.copy(alpha = 0.22f),
                                    Color.Transparent
                                )
                            )
                        )
                    }
                    // Rotating sweep neon ring
                    Canvas(
                        modifier = Modifier
                            .size(126.dp)
                            .graphicsLayer { rotationZ = spin }
                    ) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(palette.accent, LimePill, AuraCyan, palette.accent)
                            ),
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    // Pulsing vinyl core
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .graphicsLayer {
                                scaleX = pulse
                                scaleY = pulse
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0xFF282042), Color(0xFF0B0912))
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = null,
                            tint = LimePill,
                            modifier = Modifier
                                .size(46.dp)
                                .graphicsLayer { rotationZ = spin * 1.4f }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.splash_brand),
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Black
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.splash_badge).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                            color = LimePill
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = statusMsg,
                    style = MaterialTheme.typography.labelMedium,
                    color = AuraTextSecondary
                )

                Spacer(modifier = Modifier.height(28.dp))

                Box(
                    modifier = Modifier
                        .width(220.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Box(
                        modifier = Modifier
                            .width((220f * progress).dp.coerceAtLeast(8.dp))
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(palette.accent, LimePill, AuraCyan)
                                )
                            )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$percent%",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                    Text(
                        text = "• Tap to skip",
                        style = MaterialTheme.typography.labelSmall,
                        color = AuraTextMuted
                    )
                }
            }
        }
    }
}
