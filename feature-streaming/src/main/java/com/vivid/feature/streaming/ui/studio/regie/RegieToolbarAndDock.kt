package com.vivid.feature.streaming.ui.studio.regie

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Scoreboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.destinations.ActiveBroadcastStatus
import com.vivid.feature.streaming.destinations.BroadcastLifecyclePhase
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.ui.studio.StudioColors
import com.vivid.feature.streaming.ui.studio.tabular

/**
 * Top Broadcast Header bar matching the mockup:
 * Menu | Scoreboard Pill | Green Stopwatch + Period | LIVE/REPLAY pill | Platform | Bitrate+Battery | Lock | Stop
 */
@Composable
fun RegieTopHeader(
    status: ActiveBroadcastStatus,
    matchState: MatchState?,
    platformName: String,
    isConfirmedLive: Boolean,
    isError: Boolean,
    compactSpeedLabel: String,
    healthColor: Color,
    batteryPercent: Int?,
    batteryCharging: Boolean,
    onMenuClick: () -> Unit,
    onScoreClick: () -> Unit,
    onHealthClick: () -> Unit,
    onLockClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isReplaying = matchState?.replay?.isPlayingReplay == true
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .padding(horizontal = 8.dp)
            .testTag("regie_top_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            onClick = onMenuClick,
            shape = RoundedCornerShape(10.dp),
            color = RegieColors.PanelBg,
            border = BorderStroke(1.dp, RegieColors.BorderSlate),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("regie_menu_button"),
        ) {
            Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }

        // Unified Scoreboard + Green Stopwatch + LIVE/REPLAY + Platform capsule
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = RegieColors.PanelBg,
            border = BorderStroke(1.dp, RegieColors.BorderBlue.copy(alpha = 0.55f)),
            modifier = Modifier
                .weight(1f)
                .height(44.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Score pill
                if (matchState != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onScoreClick)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("active_live_score_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TeamShieldDot(matchState.homeTeam.abbreviation, RegieColors.BorderBlue)
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = matchState.homeTeam.abbreviation,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${matchState.homeScore} – ${matchState.awayScore}",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleMedium.tabular(),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = matchState.awayTeam.abbreviation,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(5.dp))
                        TeamShieldDot(matchState.awayTeam.abbreviation, RegieColors.BorderRed)
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(RegieColors.BorderSlate),
                    )

                    // Green Stopwatch + Period
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.testTag("regie_header_clock"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = RegieColors.ClockNeon,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = matchState.clock.formatClock(isRace = matchState.config.sport.isRace),
                                color = RegieColors.ClockNeon,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                lineHeight = 16.sp,
                            )
                            Text(
                                text = matchState.clock.period.displayLabelFor(matchState.config.sport),
                                color = RegieColors.TextSecondary,
                                fontSize = 9.sp,
                                lineHeight = 10.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // LIVE / REPLAY badge
                val badgeBg = when {
                    isReplaying -> RegieColors.VioletStart.copy(alpha = 0.85f)
                    isConfirmedLive -> RegieColors.LiveRed.copy(alpha = 0.25f)
                    isError -> StudioColors.Error.copy(alpha = 0.3f)
                    else -> StudioColors.Warning.copy(alpha = 0.25f)
                }
                val badgeBorder = when {
                    isReplaying -> RegieColors.ReplayCyan
                    isConfirmedLive -> RegieColors.LiveRed
                    isError -> StudioColors.Error
                    else -> StudioColors.Warning
                }
                val badgeText = when {
                    isReplaying -> "REPLAY"
                    status.phase == BroadcastLifecyclePhase.LIVE -> "LIVE"
                    status.phase == BroadcastLifecyclePhase.WAITING_FOR_PLATFORM -> "EN ATTENTE"
                    status.phase == BroadcastLifecyclePhase.RECONNECTING -> "RECONNEXION"
                    status.phase == BroadcastLifecyclePhase.ERROR -> "ERREUR"
                    else -> "PRÉPARATION"
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeBorder),
                    modifier = Modifier.testTag("active_live_badge"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(badgeBorder),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = badgeText,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                        )
                    }
                }

                // Platform name + Viewer count
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = platformName,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    if (isConfirmedLive && status.viewerCount != null) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "• ${status.viewerCount}",
                            color = RegieColors.TextSecondary,
                            fontSize = 11.sp,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                        )
                    }
                }
            }
        }

        // Compact speed + battery status chip (non-intrusive)
        Surface(
            onClick = onHealthClick,
            shape = RoundedCornerShape(10.dp),
            color = RegieColors.PanelBg,
            border = BorderStroke(1.dp, RegieColors.BorderSlate),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("active_live_health_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(healthColor))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = compactSpeedLabel,
                    color = healthColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                )
                if (batteryPercent != null) {
                    Spacer(Modifier.width(6.dp))
                    val batColor = when {
                        batteryCharging -> StudioColors.Success
                        batteryPercent <= 15 -> StudioColors.Error
                        batteryPercent <= 30 -> StudioColors.Warning
                        else -> Color.White
                    }
                    Icon(
                        imageVector = if (batteryCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                        contentDescription = "Batterie $batteryPercent%",
                        tint = batColor,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "$batteryPercent%",
                        color = batColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                    )
                }
            }
        }

        // Lock button
        Surface(
            onClick = onLockClick,
            shape = RoundedCornerShape(10.dp),
            color = RegieColors.PanelBg,
            border = BorderStroke(1.dp, RegieColors.BorderSlate),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("active_live_lock_button"),
        ) {
            Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Lock, contentDescription = "Verrouiller", tint = Color.White, modifier = Modifier.size(17.dp))
            }
        }

        // Stop Live button
        Surface(
            onClick = onStopClick,
            shape = RoundedCornerShape(10.dp),
            color = StudioColors.LiveStop,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("live_bar_stop_compact"),
        ) {
            Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Stop, contentDescription = "Arrêter le direct", tint = Color.White, modifier = Modifier.size(19.dp))
            }
        }
    }
}

@Composable
private fun TeamShieldDot(abbr: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.25f),
        border = BorderStroke(1.dp, color),
        modifier = Modifier.size(22.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = abbr.take(1).uppercase(),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

/**
 * Bottom production toolbar (`Outils de réalisation`):
 * Caméra | Micro | Zoom | Animations | Pause diffusion | Centre de match | Nouveau match | Afficher le score
 */
@Composable
fun RegieBottomToolbar(
    micMuted: Boolean,
    zoomActive: Boolean,
    streamPaused: Boolean,
    scoreboardVisible: Boolean,
    onFlipCamera: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleZoom: () -> Unit,
    onOpenAnimations: () -> Unit,
    onTogglePauseStream: () -> Unit,
    onOpenMatchCenter: () -> Unit,
    onNewMatch: () -> Unit,
    onToggleScoreboard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = RegieColors.PanelBg,
        border = BorderStroke(1.dp, RegieColors.BorderSlate),
        modifier = modifier
            .height(66.dp)
            .testTag("live_group_replay_graphics"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            RegieToolButton(
                label = "Caméra",
                icon = Icons.Default.Cameraswitch,
                active = false,
                onClick = onFlipCamera,
                testTag = "live_bar_camera",
            )
            RegieToolButton(
                label = if (micMuted) "Muet" else "Micro",
                icon = if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                active = micMuted,
                activeColor = RegieColors.BorderRed,
                onClick = onToggleMic,
                testTag = "live_bar_mic",
            )
            RegieToolButton(
                label = "Zoom",
                icon = Icons.Default.ZoomIn,
                active = zoomActive,
                activeColor = RegieColors.BorderBlue,
                onClick = onToggleZoom,
                testTag = "live_bar_zoom",
            )
            RegieToolButton(
                label = "Animations",
                icon = Icons.Default.AutoAwesome,
                active = true,
                activeColor = RegieColors.BorderViolet,
                onClick = onOpenAnimations,
                testTag = "live_graphics_button",
            )
            RegieToolButton(
                label = if (streamPaused) "Reprendre" else "Pause\ndiffusion",
                icon = if (streamPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                active = streamPaused,
                activeColor = Color(0xFFF59E0B),
                onClick = onTogglePauseStream,
                testTag = "live_bar_pause_stream",
            )
            RegieToolButton(
                label = "Centre\nmatch",
                icon = Icons.Default.SportsSoccer,
                iconTint = RegieColors.ReplayCyan,
                active = false,
                onClick = onOpenMatchCenter,
                testTag = "live_open_match_center_button",
            )
            RegieToolButton(
                label = "Nouveau\nmatch",
                icon = Icons.Default.AddCircle,
                iconTint = Color(0xFFF59E0B),
                active = false,
                onClick = onNewMatch,
                testTag = "live_new_match_button",
            )
            RegieToolButton(
                label = if (scoreboardVisible) "Score\naffiché" else "Afficher\nle score",
                icon = Icons.Default.Scoreboard,
                active = scoreboardVisible,
                activeColor = RegieColors.BorderGreen,
                onClick = onToggleScoreboard,
                testTag = "live_toggle_scoreboard_button",
            )
        }
    }
}

@Composable
private fun RegieToolButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    activeColor: Color = RegieColors.BorderViolet,
    iconTint: Color = Color.White,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) activeColor.copy(alpha = 0.28f) else RegieColors.CardBg,
        border = BorderStroke(
            width = if (active) 1.2.dp else 1.dp,
            color = if (active) activeColor else RegieColors.BorderSlate,
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .width(66.dp)
            .fillMaxHeight()
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label.replace('\n', ' '),
                tint = if (active) Color.White else iconTint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 8.5.sp,
                lineHeight = 10.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Bottom-right Mode Replay dock showing thumbnail preview, real elapsed/total time,
 * red progress bar, monitor swap button, and purple Return to Live button.
 */
@Composable
fun RegieReplayDock(
    isPlayingReplay: Boolean,
    progress: Float,
    timeLabel: String,
    thumbnail: Bitmap?,
    onSwapMonitor: () -> Unit,
    onReturnToLive: () -> Unit,
    onStartReplay: () -> Unit,
    durationSeconds: Int = 15,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = RegieColors.PanelBg,
        border = BorderStroke(
            width = 1.2.dp,
            color = if (isPlayingReplay) RegieColors.BorderViolet else RegieColors.BorderSlate,
        ),
        modifier = modifier
            .height(66.dp)
            .testTag("regie_replay_dock"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Preview thumbnail
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(RegieColors.CardBg)
                    .clickable { if (isPlayingReplay) onSwapMonitor() else onStartReplay() },
                contentAlignment = Alignment.Center,
            ) {
                if (thumbnail != null && !thumbnail.isRecycled) {
                    Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = "Aperçu replay",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.LiveTv,
                        contentDescription = null,
                        tint = if (isPlayingReplay) RegieColors.ReplayCyan else RegieColors.TextMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isPlayingReplay) RegieColors.LiveRed else RegieColors.TextMuted),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isPlayingReplay) "Mode Replay" else "Replay prêt",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = timeLabel,
                        color = RegieColors.TextSecondary,
                        fontSize = 9.5.sp,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                    )
                }
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { if (isPlayingReplay) progress.coerceIn(0f, 1f) else 0f },
                    color = RegieColors.LiveRed,
                    trackColor = RegieColors.CardBgAlt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                )
                Spacer(Modifier.height(4.dp))
                if (isPlayingReplay) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(RegieColors.ReplayVioletBrush)
                            .clickable(onClick = onReturnToLive)
                            .testTag("regie_dock_return_live_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Retour au direct",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(RegieColors.CardBgAlt)
                            .clickable(onClick = onStartReplay),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Lancer $durationSeconds s",
                            color = RegieColors.ReplayCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Corner HUD inside the live center video viewport (resolution badge, LIVE/REPLAY pill,
 * discrete fullscreen toggle). Clicking any button never bubbles to the video tap surface.
 */
@Composable
fun RegieVideoCornerBadges(
    resolutionLabel: String,
    isConfirmedLive: Boolean,
    isReplaying: Boolean,
    isImmersive: Boolean,
    onToggleImmersive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color(0x99060A16),
        ) {
            Text(
                text = resolutionLabel,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isReplaying || isConfirmedLive) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isReplaying) RegieColors.VioletStart else RegieColors.LiveRed,
                ) {
                    Text(
                        text = if (isReplaying) "REPLAY" else "LIVE",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
            Surface(
                onClick = onToggleImmersive,
                shape = RoundedCornerShape(8.dp),
                color = Color(0x99060A16),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("regie_fullscreen_toggle_button"),
            ) {
                Box(modifier = Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isImmersive) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                        contentDescription = if (isImmersive) "Quitter le plein écran" else "Plein écran",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
