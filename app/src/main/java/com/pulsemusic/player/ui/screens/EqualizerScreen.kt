package com.pulsemusic.player.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsemusic.player.dsp.EqPreset
import com.pulsemusic.player.dsp.EqSettings
import com.pulsemusic.player.ui.theme.PulseBg
import com.pulsemusic.player.ui.theme.PulseCyan
import com.pulsemusic.player.ui.theme.PulsePink
import com.pulsemusic.player.ui.theme.PulseSurface
import com.pulsemusic.player.ui.theme.PulseSurfaceAlt
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun EqualizerScreen(
    settings: EqSettings,
    systemVolumePercent: Int,
    isPlaying: Boolean,
    isProDspActive: Boolean,
    onToggleDsp: (Boolean) -> Unit,
    onSystemVolumeChange: (Int) -> Unit,
    onVolumeBoostChange: (Int) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onBassChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onLoudnessChange: (Int) -> Unit,
    onCompressorToggle: (Boolean) -> Unit,
    onLimiterToggle: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // SUPER TURBO VOLUME BOOSTER CARD (100% -> 200% Above Max System Volume)
        VolumeBoosterCard(
            systemVolumePercent = systemVolumePercent,
            boostPercent = settings.volumeBoostPercent,
            onSystemVolumeChange = onSystemVolumeChange,
            onVolumeBoostChange = onVolumeBoostChange
        )

        // Header + Master DSP Switch (tap the title to open / close the sound profiles)
        var dspExpanded by remember { mutableStateOf(false) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PulseSurface)
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PulseSurface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { dspExpanded = !dspExpanded }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Studio DSP Equalizer",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (dspExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = "Toggle Sound Profiles",
                    tint = PulseCyan,
                    modifier = Modifier.size(22.dp)
                )
                }
                Text(
                    text = if (isProDspActive) {
                        "10-Band Dynamics + Multi-Band Compressor Active"
                    } else {
                        "TikTok Mastering Sound Engine Ready"
                    },
                    color = PulseCyan,
                    fontSize = 11.5.sp
                )
            }
            Switch(
                checked = settings.enabled,
                onCheckedChange = onToggleDsp,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = PulseCyan
                )
            )
        }

        AnimatedVisibility(visible = dspExpanded) {
        Column(
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        // Animated Spectrum Bar Card
        SpectrumVisualizerCard(
            bandsDb = settings.bandsDb,
            isActive = settings.enabled && isPlaying
        )

        // Presets Row
        Column {
            Text(
                text = "Sound Profiles",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EqPreset.entries.forEach { preset ->
                    val selected = settings.preset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectPreset(preset) },
                        label = {
                            Text(
                                text = preset.displayName,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (preset == EqPreset.TIKTOK_PUNCH) PulsePink else PulseCyan,
                            selectedLabelColor = if (preset == EqPreset.TIKTOK_PUNCH) Color.White else Color.Black,
                            containerColor = PulseSurface,
                            labelColor = Color(0xFFCBD5E1)
                        )
                    )
                }
            }
        }
        }
        }
        }

        // 10-Band Vertical Graphic Equalizer (Collapsible with Preset Dropdown!)
        var eqExpanded by remember { mutableStateOf(false) }
        var showEqPresetDropdown by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PulseSurface)
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { eqExpanded = !eqExpanded },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("10-Band Equalizer", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (eqExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = "Toggle Equalizer",
                        tint = PulseCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Equalizer Preset Dropdown Button
                Box {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PulseSurfaceAlt,
                        border = BorderStroke(1.dp, PulseCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.clickable { showEqPresetDropdown = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = settings.preset.displayName,
                                color = PulseCyan,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "EQ Preset Dropdown",
                                tint = PulseCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showEqPresetDropdown,
                        onDismissRequest = { showEqPresetDropdown = false },
                        modifier = Modifier.background(PulseSurfaceAlt)
                    ) {
                        EqPreset.entries.forEach { preset ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = preset.displayName,
                                        color = if (settings.preset == preset) PulseCyan else Color.White,
                                        fontWeight = if (settings.preset == preset) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    showEqPresetDropdown = false
                                    onSelectPreset(preset)
                                }
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = eqExpanded) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        EqSettings.BAND_LABELS.forEachIndexed { idx, freqLabel ->
                            val gain = settings.bandsDb.getOrElse(idx) { 0f }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "${if (gain > 0f) "+" else ""}${gain.roundToInt()}",
                                    color = if (gain >= 0f) PulseCyan else PulsePink,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                VerticalEqSlider(
                                    value = gain,
                                    enabled = settings.enabled,
                                    onValueChange = { onBandChange(idx, it) }
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = freqLabel,
                                    color = Color(0xFF94A3B8),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // TikTok Punch & Mastering FX Card (collapsible, closed by default)
        var fxExpanded by remember { mutableStateOf(false) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PulseSurface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { fxExpanded = !fxExpanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TikTok Mastering & Surround FX",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (fxExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = "Toggle Mastering FX",
                    tint = PulseCyan,
                    modifier = Modifier.size(22.dp)
                )
            }

            AnimatedVisibility(visible = fxExpanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

            DspSliderRow(
                label = "Deep Bass Punch",
                valueText = "${settings.bassBoostStrength / 10}%",
                value = settings.bassBoostStrength.toFloat(),
                range = 0f..1000f,
                enabled = settings.enabled,
                accentColor = PulsePink,
                onValueChange = { onBassChange(it.roundToInt()) }
            )

            DspSliderRow(
                label = "Loudness & Punch Gain",
                valueText = "+${String.format(Locale.US, "%.1f", settings.loudnessGainMb / 100f)} dB",
                value = settings.loudnessGainMb.toFloat(),
                range = 0f..1000f,
                enabled = settings.enabled,
                accentColor = PulseCyan,
                onValueChange = { onLoudnessChange(it.roundToInt()) }
            )

            DspSliderRow(
                label = "3D Stereo Surround",
                valueText = "${settings.virtualizerStrength / 10}%",
                value = settings.virtualizerStrength.toFloat(),
                range = 0f..1000f,
                enabled = settings.enabled,
                accentColor = Color(0xFFA855F7),
                onValueChange = { onVirtualizerChange(it.roundToInt()) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Multi-Band Compressor", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    Text("Balances tight bass with crystal-clear vocals", color = Color(0xFF94A3B8), fontSize = 11.sp)
                }
                Switch(
                    checked = settings.compressorEnabled,
                    enabled = settings.enabled,
                    onCheckedChange = onCompressorToggle
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Zero-Clip Peak Limiter", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    Text("Prevents speaker distortion at high volume", color = Color(0xFF94A3B8), fontSize = 11.sp)
                }
                Switch(
                    checked = settings.limiterEnabled,
                    enabled = settings.enabled,
                    onCheckedChange = onLimiterToggle
                )
            }
            }
            }
        }

        Spacer(modifier = Modifier.height(68.dp))
    }
}

@Composable
fun VolumeBoosterCard(
    systemVolumePercent: Int,
    boostPercent: Int,
    onSystemVolumeChange: (Int) -> Unit,
    onVolumeBoostChange: (Int) -> Unit
) {
    var boosterExpanded by remember { mutableStateOf(false) }
    var showBoostDropdown by remember { mutableStateOf(false) }

    val totalPercent = 100 + boostPercent.coerceIn(0, 100)
    val isBoosted = boostPercent > 0
    val accent = when {
        totalPercent >= 175 -> PulsePink
        totalPercent > 100 -> Color(0xFFF59E0B)
        else -> PulseCyan
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF17132B), Color(0xFF10192D))
                )
            )
            .border(1.5.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable { boosterExpanded = !boosterExpanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.VolumeUp,
                    contentDescription = "Volume Booster",
                    tint = accent,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = "MN Volume Booster Pro",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBoosted) "Zero-Clip Booster Active ($totalPercent%)" else "Clean boost up to 200% above max",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.5.sp
                    )
                }
            }

            // Dropdown Selector + Collapse Toggle Button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, accent),
                        modifier = Modifier.clickable { showBoostDropdown = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$totalPercent%",
                                color = accent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Select Boost Level",
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showBoostDropdown,
                        onDismissRequest = { showBoostDropdown = false },
                        modifier = Modifier.background(PulseSurfaceAlt)
                    ) {
                        listOf(
                            0 to "100% (Normal)",
                            25 to "125% (Clean Boost)",
                            50 to "150% (Loud Boost)",
                            75 to "175% (High Power)",
                            100 to "200% (MAX Clean Boost)"
                        ).forEach { (pct, label) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = label,
                                        color = if (boostPercent == pct) accent else Color.White,
                                        fontWeight = if (boostPercent == pct) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    showBoostDropdown = false
                                    if (pct > 0 && systemVolumePercent < 100) {
                                        onSystemVolumeChange(100)
                                    }
                                    onVolumeBoostChange(pct)
                                }
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { boosterExpanded = !boosterExpanded },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = if (boosterExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = "Expand/Collapse Booster",
                        tint = Color.White
                    )
                }
            }
        }

        AnimatedVisibility(visible = boosterExpanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Extra Overdrive Volume Booster Slider (100% -> 200%)
                DspSliderRow(
                    label = "Extra Boost Level (Above Max)",
                    valueText = if (boostPercent == 0) "100% (Normal)" else "$totalPercent% CLEAN",
                    value = boostPercent.toFloat(),
                    range = 0f..100f,
                    enabled = true,
                    accentColor = accent,
                    onValueChange = { onVolumeBoostChange(it.roundToInt()) }
                )

                // System Phone Media Volume Slider (0% -> 100%)
                DspSliderRow(
                    label = "Device Media Volume",
                    valueText = "$systemVolumePercent%",
                    value = systemVolumePercent.toFloat(),
                    range = 0f..100f,
                    enabled = true,
                    accentColor = PulseCyan,
                    onValueChange = { onSystemVolumeChange(it.roundToInt()) }
                )

                // Quick 1-Tap Turbo Presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        0 to "100%",
                        25 to "125%",
                        50 to "150%",
                        75 to "175%",
                        100 to "200% MAX"
                    ).forEach { (presetPct, label) ->
                        val isSelected = boostPercent == presetPct
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (presetPct > 0 && systemVolumePercent < 100) {
                                        onSystemVolumeChange(100)
                                    }
                                    onVolumeBoostChange(presetPct)
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) accent else PulseSurfaceAlt
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected && accent == PulseCyan) Color.Black else Color.White,
                                    fontSize = 10.5.sp,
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

@Composable
private fun VerticalEqSlider(
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = -12f..12f,
        enabled = enabled,
        colors = SliderDefaults.colors(
            thumbColor = PulseCyan,
            activeTrackColor = PulsePink,
            inactiveTrackColor = PulseSurfaceAlt
        ),
        modifier = Modifier
            .graphicsLayer {
                rotationZ = 270f
                transformOrigin = TransformOrigin(0.5f, 0.5f)
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints(
                        minWidth = constraints.minHeight,
                        maxWidth = constraints.maxHeight,
                        minHeight = constraints.minWidth,
                        maxHeight = constraints.maxHeight
                    )
                )
                layout(placeable.height, placeable.width) {
                    placeable.place(
                        x = -(placeable.width / 2 - placeable.height / 2),
                        y = -(placeable.height / 2 - placeable.width / 2)
                    )
                }
            }
            .width(150.dp)
            .height(28.dp)
    )
}

@Composable
private fun DspSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = Color(0xFFE2E8F0), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(valueText, color = accentColor, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = PulseSurfaceAlt
            )
        )
    }
}

@Composable
private fun SpectrumVisualizerCard(
    bandsDb: List<Float>,
    isActive: Boolean
) {
    val phase = if (isActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "spectrum")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 6.28318f,
            animationSpec = infiniteRepeatable(
                animation = tween(1100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase"
        ).value
    } else {
        0f
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF0F172A), Color(0xFF17132B), Color(0xFF0F172A))
                )
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (i in 0 until 20) {
            val eqBandGain = bandsDb.getOrElse(i / 2) { 0f }
            val normalizedEq = ((eqBandGain + 12f) / 24f).coerceIn(0.15f, 1f)
            val animWave = if (isActive) {
                (0.45f + 0.55f * ((sin(phase * 2f + i * 0.65f) + 1f) / 2f))
            } else {
                0.35f
            }
            val barFraction = (normalizedEq * animWave).coerceIn(0.12f, 1f)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height((50f * barFraction).dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(PulseCyan, PulsePink)
                        )
                    )
            )
        }
    }
}
