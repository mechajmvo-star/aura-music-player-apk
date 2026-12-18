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
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import kotlin.math.roundToInt

@Composable
fun AuraSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val palette = LocalAuraPalette.current
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        val steps = 32
        for (i in 1..steps) {
            progress = i.toFloat() / steps
            delay(42L)
        }
        delay(220L)
        onFinished()
    }

    val stages = listOf(
        18 to "Booting Spatial Audio Engine…",
        42 to "Calibrating 5-Band Equalizer…",
        68 to "Connecting Audius Online API…",
        88 to "Synchronizing Beat-Reactive Ring…",
        100 to "Aura Spatial Engine Ready"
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
            tween(900, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "corePulse"
    )

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(520)) + scaleOut(targetScale = 1.08f, animationSpec = tween(520))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(palette.accent.copy(alpha = 0.36f), ObsidianBase),
                        center = Offset(500f, 520f),
                        radius = 1200f
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 32.dp)
            ) {
                Box(
                    modifier = Modifier.size(144.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Rotating outer blurred neon ring
                    Box(
                        modifier = Modifier
                            .size(144.dp)
                            .graphicsLayer { rotationZ = spin }
                            .blur(18.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.sweepGradient(
                                    colors = listOf(palette.accent, LimePill, AuraCyan, palette.accent)
                                )
                            )
                    )
                    // Crisp neon rim
                    Box(
                        modifier = Modifier
                            .size(128.dp)
                            .graphicsLayer { rotationZ = spin }
                            .clip(CircleShape)
                            .background(
                                Brush.sweepGradient(
                                    colors = listOf(palette.accent, LimePill, AuraCyan, palette.accent)
                                )
                            )
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(ObsidianBase)
                    )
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
                                    colors = listOf(Color(0xFF221C38), Color(0xFF07060C))
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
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

                Spacer(modifier = Modifier.height(28.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.splash_brand),
                        style = MaterialTheme.typography.displayLarge.copy(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.White, AuraPurpleSoft, LimePill)
                            )
                        ),
                        fontWeight = FontWeight.Black
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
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

                Spacer(modifier = Modifier.height(30.dp))

                Box(
                    modifier = Modifier
                        .width(220.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                ) {
                    Box(
                        modifier = Modifier
                            .width((220f * progress).dp)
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
                        text = "• Loading Engine",
                        style = MaterialTheme.typography.labelSmall,
                        color = AuraTextMuted
                    )
                }
            }
        }
    }
}
