package np.com.rebattbasnet.auramusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import np.com.rebattbasnet.auramusic.R
import np.com.rebattbasnet.auramusic.model.AuraUiState
import np.com.rebattbasnet.auramusic.model.EqPreset
import np.com.rebattbasnet.auramusic.ui.components.GlassCard
import np.com.rebattbasnet.auramusic.ui.theme.AuraPurpleSoft
import np.com.rebattbasnet.auramusic.ui.theme.AuraTextSecondary
import np.com.rebattbasnet.auramusic.ui.theme.GlassRowBg
import np.com.rebattbasnet.auramusic.ui.theme.LimePill
import np.com.rebattbasnet.auramusic.ui.theme.LocalAuraPalette
import kotlin.math.roundToInt

@Composable
fun EqualizerScreen(
    state: AuraUiState,
    onSelectPreset: (EqPreset) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onBassChange: (Float) -> Unit,
    onTrebleChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var presetMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            contentPadding = 16.dp
        ) {
            // Header + Preset Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.eq_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.eq_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = AuraTextSecondary
                    )
                }

                Box {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(Color(0xFF18181B))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                            .clickable { presetMenuExpanded = true }
                            .padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp)
                            .testTag("eq_preset_button"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.eqPreset.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = presetMenuExpanded,
                        onDismissRequest = { presetMenuExpanded = false },
                        containerColor = Color(0xFF18181B)
                    ) {
                        EqPreset.entries.forEach { preset ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = preset.label,
                                        color = if (preset == state.eqPreset) LimePill else Color.White,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                onClick = {
                                    onSelectPreset(preset)
                                    presetMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 5-Band Vertical Sliders
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EqPreset.EQ_LABELS.forEachIndexed { idx, label ->
                    val gain = state.eqBandGains.getOrElse(idx) { 0f }
                    VerticalEqBandCard(
                        label = label,
                        gainDb = gain,
                        onGainChange = { onBandChange(idx, it) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("eq_band_$idx")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
            Spacer(modifier = Modifier.height(12.dp))

            // Bass & Treble Dual Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Bass
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(GlassRowBg)
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.eq_bass),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                        Text(
                            text = "${formatDb(state.bassDb)} dB",
                            style = MaterialTheme.typography.labelMedium,
                            color = LimePill
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Slider(
                        value = state.bassDb,
                        onValueChange = { onBassChange((it * 2f).roundToInt() / 2f) },
                        valueRange = 0f..12f,
                        colors = SliderDefaults.colors(
                            thumbColor = LimePill,
                            activeTrackColor = LimePill,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier.testTag("bass_slider")
                    )
                }

                // Treble
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(GlassRowBg)
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.eq_treble),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                        val tPrefix = if (state.trebleDb > 0f) "+" else ""
                        Text(
                            text = "$tPrefix${formatDb(state.trebleDb)} dB",
                            style = MaterialTheme.typography.labelMedium,
                            color = AuraPurpleSoft
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Slider(
                        value = state.trebleDb,
                        onValueChange = { onTrebleChange((it * 2f).roundToInt() / 2f) },
                        valueRange = -6f..10f,
                        colors = SliderDefaults.colors(
                            thumbColor = LimePill,
                            activeTrackColor = AuraPurpleSoft,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier.testTag("treble_slider")
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalEqBandCard(
    label: String,
    gainDb: Float,
    onGainChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAuraPalette.current.accent
    val currentOnGainChange by androidx.compose.runtime.rememberUpdatedState(onGainChange)
    val normalized = ((gainDb + 10f) / 20f).coerceIn(0f, 1f)
    var trackHeightPx by remember { mutableFloatStateOf(1f) }
    val dbInt = gainDb.roundToInt()
    val readout = if (dbInt > 0) "+${dbInt}dB" else "${dbInt}dB"

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(GlassRowBg)
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = readout,
            style = MaterialTheme.typography.labelSmall,
            color = LimePill
        )

        // Vertical interactive slider track
        Box(
            modifier = Modifier
                .width(48.dp)
                .height(128.dp)
                .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val ratio = 1f - (offset.y / trackHeightPx).coerceIn(0f, 1f)
                        currentOnGainChange(((ratio * 20f) - 10f).roundToInt().toFloat())
                    }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val ratio = 1f - (change.position.y / trackHeightPx).coerceIn(0f, 1f)
                        currentOnGainChange(((ratio * 20f) - 10f).roundToInt().toFloat())
                    }
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            // Track background
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(128.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
            )
            // Filled portion
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height((128f * normalized).dp.coerceAtLeast(6.dp))
                    .clip(CircleShape)
                    .background(accent)
            )
            // Thumb
            Box(
                modifier = Modifier
                    .padding(bottom = (112f * normalized).dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(LimePill)
                    .border(2.dp, Color(0xFF09090B), CircleShape)
            )
        }

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AuraTextSecondary
        )
    }
}

private fun formatDb(value: Float): String {
    return if (value % 1f == 0f) value.roundToInt().toString() else value.toString()
}
