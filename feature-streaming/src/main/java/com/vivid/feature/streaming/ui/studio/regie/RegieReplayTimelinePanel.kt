package com.vivid.feature.streaming.ui.studio.regie

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.match.ReplaySpeedOption
import com.vivid.feature.streaming.match.ReplayTimelineMarker
import com.vivid.feature.streaming.match.ReplayUiState
import com.vivid.feature.streaming.match.RollingReplayBuffer
import com.vivid.feature.streaming.ui.studio.tabular
import kotlin.math.roundToInt

/**
 * Professional central Replay Timeline & Transport Control deck positioned directly
 * underneath the central Program Output viewport while Replay is active.
 *
 * Keeps left History and right Commands panels visible, uses pre-extracted low-res
 * thumbnails for zero-lag scrubbing, renders real timestamped match event markers,
 * exposes a configurable 10s–120s duration stepper, and offers a prominent blue
 * "RETOUR AU DIRECT" switch back to the live camera source.
 */
@Composable
fun RegieReplayTimelinePanel(
    replay: ReplayUiState,
    thumbnails: List<RollingReplayBuffer.TimelineThumbnail>,
    onSeek: (Float) -> Unit,
    onTogglePause: () -> Unit,
    onSkipBack: () -> Unit,
    onSkipForward: () -> Unit,
    onRestart: () -> Unit,
    onSelectSpeed: (ReplaySpeedOption) -> Unit,
    onDecreaseDuration: () -> Unit,
    onIncreaseDuration: () -> Unit,
    onReturnToLive: () -> Unit,
    onExtendLookback: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val currentOnSeek by rememberUpdatedState(onSeek)
    var draggingFraction by remember { mutableStateOf<Float?>(null) }
    val displayFraction = (draggingFraction ?: replay.playbackProgress).coerceIn(0f, 1f)
    val totalSec = replay.playbackTotalSeconds.coerceAtLeast(replay.effectiveDurationSeconds)
    val elapsedSec = if (draggingFraction != null) {
        (displayFraction * totalSec).roundToInt()
    } else {
        replay.playbackElapsedSeconds
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = RegieColors.PanelBg,
        border = BorderStroke(1.2.dp, RegieColors.LiveRed.copy(alpha = 0.72f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("regie_replay_timeline_panel"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            // Header row: Red REPLAY pill | current / total time | Duration stepper [−] XX s [+]
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = RegieColors.LiveRed,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Replay,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = if (replay.isPaused) "REPLAY • PAUSE" else "REPLAY",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp,
                            )
                        }
                    }
                    Text(
                        text = "${formatMmSs(elapsedSec)} / ${formatMmSs(totalSec)}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        modifier = Modifier.testTag("replay_timeline_time"),
                    )
                    if (replay.bufferReadySeconds > 0f) {
                        Text(
                            text = "Tampon ${replay.bufferReadySeconds.roundToInt()}s",
                            color = RegieColors.TextMuted,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                        )
                    }
                }

                // Configurable Replay Duration Stepper (10s .. 120s)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.testTag("replay_duration_stepper"),
                ) {
                    Text(
                        text = "DURÉE",
                        color = RegieColors.TextSecondary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Surface(
                        onClick = onDecreaseDuration,
                        enabled = replay.effectiveDurationSeconds > 10,
                        shape = RoundedCornerShape(6.dp),
                        color = RegieColors.CardBgAlt,
                        border = BorderStroke(1.dp, RegieColors.BorderSlate),
                        modifier = Modifier
                            .size(width = 30.dp, height = 26.dp)
                            .testTag("replay_duration_minus"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Diminuer la durée du replay",
                                tint = if (replay.effectiveDurationSeconds > 10) Color.White else RegieColors.TextMuted,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = RegieColors.CardBg,
                        border = BorderStroke(1.dp, RegieColors.BorderBlue.copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = "${replay.effectiveDurationSeconds} s",
                            color = RegieColors.ReplayCyan,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("replay_duration_value"),
                        )
                    }
                    Surface(
                        onClick = onIncreaseDuration,
                        enabled = replay.effectiveDurationSeconds < replay.maxBufferSeconds,
                        shape = RoundedCornerShape(6.dp),
                        color = RegieColors.CardBgAlt,
                        border = BorderStroke(1.dp, RegieColors.BorderSlate),
                        modifier = Modifier
                            .size(width = 30.dp, height = 26.dp)
                            .testTag("replay_duration_plus"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Augmenter la durée du replay",
                                tint = if (replay.effectiveDurationSeconds < replay.maxBufferSeconds) Color.White else RegieColors.TextMuted,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            // Interactive Thumbnail Filmstrip Timeline with real match event markers & luminous playhead
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(RegieColors.CardBg)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val w = size.width.coerceAtLeast(1)
                            val frac = (offset.x / w).coerceIn(0f, 1f)
                            currentOnSeek(frac)
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val w = size.width.coerceAtLeast(1)
                                val frac = (offset.x / w).coerceIn(0f, 1f)
                                draggingFraction = frac
                                currentOnSeek(frac)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val w = size.width.coerceAtLeast(1)
                                val frac = (change.position.x / w).coerceIn(0f, 1f)
                                draggingFraction = frac
                                currentOnSeek(frac)
                            },
                            onDragEnd = { draggingFraction = null },
                            onDragCancel = { draggingFraction = null },
                        )
                    }
                    .testTag("replay_timeline_scrubber"),
            ) {
                val widthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)

                // Horizontal low-resolution thumbnails filmstrip
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    if (thumbnails.isEmpty()) {
                        repeat(8) { idx ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(if (idx % 2 == 0) RegieColors.CardBgAlt else RegieColors.CardBg),
                            )
                        }
                    } else {
                        thumbnails.forEachIndexed { idx, thumb ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(3.dp))
                                    .clickable { currentOnSeek(thumb.fraction) }
                                    .testTag("replay_thumb_$idx"),
                            ) {
                                if (!thumb.bitmap.isRecycled) {
                                    Image(
                                        bitmap = thumb.bitmap.asImageBitmap(),
                                        contentDescription = "Miniature ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }

                // Subtle green/blue progress fill overlay on elapsed portion
                Box(
                    modifier = Modifier
                        .fillMaxWidth(displayFraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    RegieColors.BorderGreen.copy(alpha = 0.24f),
                                    RegieColors.BorderBlue.copy(alpha = 0.28f),
                                ),
                            ),
                        ),
                )

                // Bottom progress rail
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color(0x99050814)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(displayFraction)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(RegieColors.BorderGreen, RegieColors.BorderBlue),
                                ),
                            ),
                    )
                }

                // Real match event markers positioned by actual timestamp
                replay.timelineMarkers.forEach { marker ->
                    val xPx = (marker.fraction.coerceIn(0f, 1f) * widthPx - 5f).roundToInt()
                    val markerColor = parseMarkerColor(marker)
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(xPx, 3) }
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(markerColor)
                            .clickable { currentOnSeek(marker.fraction) }
                            .testTag("replay_marker_${marker.eventId}"),
                    )
                }

                // Luminous vertical playhead cursor
                val cursorXPx = (displayFraction * widthPx - 2f).roundToInt()
                Box(
                    modifier = Modifier
                        .offset { IntOffset(cursorXPx, 0) }
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(Color.White),
                )
            }

            // Compact Transport & Speed Controls Bar + Prominent Blue "RETOUR AU DIRECT"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                ReplayTransportChip(
                    icon = Icons.Default.SkipPrevious,
                    contentDescription = "Retour au début",
                    label = null,
                    active = false,
                    onClick = onRestart,
                    testTag = "replay_restart_button",
                )
                ReplayTransportChip(
                    icon = Icons.Default.FastRewind,
                    contentDescription = "Reculer 5 secondes",
                    label = "-5s",
                    active = false,
                    onClick = onSkipBack,
                    testTag = "replay_skip_back_button",
                )
                ReplayTransportChip(
                    icon = if (replay.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = if (replay.isPaused) "Reprendre la lecture" else "Mettre en pause",
                    label = if (replay.isPaused) "Lire" else "Pause",
                    active = replay.isPaused,
                    accent = RegieColors.BorderGreen,
                    onClick = onTogglePause,
                    testTag = "replay_play_pause_button",
                )
                ReplayTransportChip(
                    icon = Icons.Default.FastForward,
                    contentDescription = "Avancer 5 secondes",
                    label = "+5s",
                    active = false,
                    onClick = onSkipForward,
                    testTag = "replay_skip_forward_button",
                )

                Spacer(Modifier.width(4.dp))

                // Speed selector (0.5x | 1x | 1.5x | 2x)
                ReplaySpeedOption.STUDIO_SPEEDS.forEach { speed ->
                    val selected = replay.selectedSpeed == speed
                    Surface(
                        onClick = { onSelectSpeed(speed) },
                        shape = RoundedCornerShape(7.dp),
                        color = if (selected) RegieColors.BorderBlue.copy(alpha = 0.35f) else RegieColors.CardBg,
                        border = BorderStroke(
                            1.dp,
                            if (selected) RegieColors.BorderBlue else RegieColors.BorderSlate,
                        ),
                        modifier = Modifier
                            .height(30.dp)
                            .testTag("replay_speed_${speed.label}"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = speed.label,
                                color = if (selected) Color.White else RegieColors.TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            )
                        }
                    }
                }

                Spacer(Modifier.width(4.dp))

                // Extend Replay lookback by another 5s (e.g. 15s -> 20s -> 25s…)
                val nextLookbackSec = (replay.effectiveDurationSeconds + 5).coerceAtMost(replay.maxBufferSeconds)
                val canExtend = replay.effectiveDurationSeconds < replay.maxBufferSeconds
                Surface(
                    onClick = onExtendLookback,
                    enabled = canExtend,
                    shape = RoundedCornerShape(7.dp),
                    color = if (canExtend) RegieColors.BorderViolet.copy(alpha = 0.28f) else RegieColors.CardBg,
                    border = BorderStroke(
                        1.dp,
                        if (canExtend) RegieColors.BorderViolet else RegieColors.BorderSlate,
                    ),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("replay_extend_lookback_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = "Remonter de 5 secondes supplémentaires",
                            tint = if (canExtend) Color.White else RegieColors.TextMuted,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (canExtend) "-5s (→${nextLookbackSec}s)" else "Max ${replay.maxBufferSeconds}s",
                            color = if (canExtend) Color.White else RegieColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                    }
                }

                Spacer(Modifier.width(4.dp))

                // Large Blue "RETOUR AU DIRECT" button
                Box(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(RegieColors.GoalBlueBrush)
                        .clickable(onClick = onReturnToLive)
                        .padding(horizontal = 12.dp)
                        .testTag("replay_return_to_live_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LiveTv,
                            contentDescription = "Retour au direct",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "RETOUR AU DIRECT",
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplayTransportChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    label: String?,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    accent: Color = RegieColors.ReplayCyan,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(7.dp),
        color = if (active) accent.copy(alpha = 0.28f) else RegieColors.CardBg,
        border = BorderStroke(1.dp, if (active) accent else RegieColors.BorderSlate),
        modifier = Modifier
            .height(30.dp)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) accent else Color.White,
                modifier = Modifier.size(15.dp),
            )
            if (label != null) {
                Spacer(Modifier.width(3.dp))
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun parseMarkerColor(marker: ReplayTimelineMarker): Color = runCatching {
    Color(AndroidColor.parseColor(marker.accentHex))
}.getOrDefault(RegieColors.YellowCard)

private fun formatMmSs(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    return "%02d:%02d".format(safe / 60, safe % 60)
}
