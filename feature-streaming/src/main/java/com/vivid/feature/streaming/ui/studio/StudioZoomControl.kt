package com.vivid.feature.streaming.ui.studio

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/**
 * Reusable floating zoom control bar for Sports Live Studio (idle and active live).
 * Provides quick hardware-safe preset buttons, -/+ 0.5x steppers, and a smooth slider.
 */
@Composable
internal fun CameraZoomBar(
    zoomRatio: Float,
    minZoom: Float,
    maxZoom: Float,
    onZoomChange: (Float) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeMin = minZoom.coerceAtLeast(0.5f)
    val safeMax = maxZoom.coerceAtLeast(safeMin + 0.5f)
    val clampedZoom = zoomRatio.coerceIn(safeMin, safeMax)
    val step = 0.5f
    val presets = buildList {
        if (safeMin <= 0.65f) add(0.5f)
        add(1.0f)
        if (safeMax >= 2.0f) add(2.0f)
        if (safeMax >= 3.0f) add(3.0f)
        if (safeMax >= 5.0f) add(5.0f)
    }.filter { it in safeMin..safeMax }.ifEmpty { listOf(safeMin) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = StudioColors.GlassDark,
        border = BorderStroke(1.dp, StudioColors.BorderSubtle),
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .testTag("camera_zoom_bar"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.ZoomIn,
                    contentDescription = null,
                    tint = StudioColors.Success,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = formatZoomLabel(clampedZoom),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .testTag("camera_zoom_value_label"),
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    presets.forEach { preset ->
                        val selected = abs(clampedZoom - preset) < 0.12f
                        val label = formatZoomPreset(preset)
                        Surface(
                            onClick = { onZoomChange(preset) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) StudioColors.Success.copy(alpha = 0.28f) else StudioColors.GlassCircle,
                            border = BorderStroke(
                                1.dp,
                                if (selected) StudioColors.Success else StudioColors.BorderSubtle,
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("zoom_preset_${label.replace('.', '_')}"),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) StudioColors.Success else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                )
                            }
                        }
                    }
                }
                Surface(
                    onClick = onClose,
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("camera_zoom_close_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Fermer le zoom",
                            tint = StudioColors.TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    onClick = { onZoomChange((clampedZoom - step).coerceAtLeast(safeMin)) },
                    shape = CircleShape,
                    color = StudioColors.GlassCircle,
                    border = BorderStroke(1.dp, StudioColors.BorderSubtle),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("camera_zoom_out_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Dézoomer",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Slider(
                    value = clampedZoom,
                    onValueChange = { onZoomChange(it.coerceIn(safeMin, safeMax)) },
                    valueRange = safeMin..safeMax,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = StudioColors.Success,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("camera_zoom_slider"),
                )

                Surface(
                    onClick = { onZoomChange((clampedZoom + step).coerceAtLeast(safeMin).coerceAtMost(safeMax)) },
                    shape = CircleShape,
                    color = StudioColors.GlassCircle,
                    border = BorderStroke(1.dp, StudioColors.BorderSubtle),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("camera_zoom_in_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Zoomer",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(1.dp))
        }
    }
}

internal fun formatZoomLabel(zoom: Float): String = "${"%.1f".format(zoom)}x"

private fun formatZoomPreset(preset: Float): String =
    if (preset % 1f == 0f) "${preset.toInt()}x" else "${"%.1f".format(preset)}x"
