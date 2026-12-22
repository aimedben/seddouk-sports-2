package com.vivid.feature.streaming.ui.studio.regie

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.match.MatchEventType
import com.vivid.feature.streaming.match.MatchPeriod
import com.vivid.feature.streaming.match.MatchState

/**
 * Right Column — Professional broadcast command desk ordered strictly as specified:
 * 1. Primary green state-machine button (COMMENCER LE MATCH / PAUSE / REPRENDRE / 2ÈME MT / TERMINÉ)
 * 2. Large side-by-side BUT HOME (blue) & BUT AWAY (red) buttons (disabled before kickoff / finished)
 * 3. Annuler & Replay 10 s (or Retour au direct)
 * 4. Compact 4x2 Match Events grid
 */
@Composable
fun RegieCommandsPanel(
    matchState: MatchState,
    eventsCollapsed: Boolean,
    onToggleEventsCollapse: () -> Unit,
    onPrimaryClockAction: () -> Unit,
    onGoalHome: () -> Unit,
    onGoalAway: () -> Unit,
    onUndo: () -> Unit,
    onStartReplay10s: () -> Unit,
    onReturnToLive: () -> Unit,
    onQuickEvent: (MatchEventType) -> Unit,
    onOpenMoreEvents: () -> Unit,
    onDisabledActionNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val canRecord = matchState.canRecordMatchEvents
    val isNotStarted = !matchState.isMatchStarted
    val isHalfTime = matchState.isHalfTime
    val isFinished = matchState.isMatchFinished

    val disabledReason = when {
        isNotStarted -> "Démarrez d'abord le match."
        isHalfTime -> "Mi-temps : lancez la 2ème mi-temps."
        isFinished -> "Match terminé : modifications verrouillées."
        else -> ""
    }

    val primaryTitle = when {
        isNotStarted -> "COMMENCER LE MATCH"
        isHalfTime -> "COMMENCER LA 2ÈME MT"
        isFinished -> "MATCH TERMINÉ"
        matchState.clock.isRunning -> "PAUSE / REPRENDRE"
        else -> "REPRENDRE LE MATCH"
    }
    val primarySubtitle = when {
        isNotStarted -> "Lancer le chronomètre (00:00)"
        isHalfTime -> "Score conservé • Reprendre le jeu"
        isFinished -> "Score final verrouillé"
        matchState.clock.isRunning -> "Arrêter ou relancer le match"
        else -> "Chronomètre en pause"
    }
    val primaryIcon = when {
        isFinished -> Icons.Default.Lock
        matchState.clock.isRunning && !isHalfTime -> Icons.Default.Pause
        else -> Icons.Default.PlayArrow
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .testTag("regie_commands_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. Primary green state-machine button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (isFinished) {
                        Brush.horizontalGradient(listOf(RegieColors.CardBg, RegieColors.CardBgAlt))
                    } else {
                        RegieColors.StartGreenBrush
                    },
                )
                .clickable(enabled = !isFinished, onClick = onPrimaryClockAction)
                .testTag("regie_primary_match_button"),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = primaryIcon,
                    contentDescription = primaryTitle,
                    tint = Color.White,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = primaryTitle,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = primarySubtitle,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // 2. Large side-by-side Goal Buttons (BLUE & RED)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("live_group_score"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RegieGoalButton(
                label = "BUT ${matchState.homeTeam.abbreviation}",
                brush = RegieColors.GoalBlueBrush,
                borderColor = RegieColors.BorderBlue,
                enabled = canRecord,
                onClick = {
                    if (canRecord) onGoalHome() else onDisabledActionNotice(disabledReason)
                },
                testTag = "live_goal_home_button",
                modifier = Modifier.weight(1f),
            )
            RegieGoalButton(
                label = "BUT ${matchState.awayTeam.abbreviation}",
                brush = RegieColors.GoalRedBrush,
                borderColor = RegieColors.BorderRed,
                enabled = canRecord,
                onClick = {
                    if (canRecord) onGoalAway() else onDisabledActionNotice(disabledReason)
                },
                testTag = "live_goal_away_button",
                modifier = Modifier.weight(1f),
            )
        }

        // 3. Undo & Replay 10 s
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                onClick = onUndo,
                enabled = matchState.canUndo,
                shape = RoundedCornerShape(12.dp),
                color = if (matchState.canUndo) RegieColors.CardBg else RegieColors.CardBgDisabled,
                border = BorderStroke(1.dp, if (matchState.canUndo) RegieColors.BorderSlate else RegieColors.BorderSubtle),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("live_undo_button"),
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Annuler dernière action",
                        tint = if (matchState.canUndo) Color.White else RegieColors.TextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Annuler",
                        color = if (matchState.canUndo) Color.White else RegieColors.TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }

            if (matchState.replay.isPlayingReplay) {
                Surface(
                    onClick = onReturnToLive,
                    shape = RoundedCornerShape(12.dp),
                    color = RegieColors.VioletStart,
                    border = BorderStroke(1.dp, RegieColors.BorderViolet),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("live_return_to_live_button"),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.LiveTv,
                            contentDescription = "Retour au direct",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Direct",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            } else {
                Surface(
                    onClick = onStartReplay10s,
                    shape = RoundedCornerShape(12.dp),
                    color = RegieColors.CardBg,
                    border = BorderStroke(1.dp, RegieColors.BorderSlate),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("live_replay_button"),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = "Replay ${matchState.replay.effectiveDurationSeconds} secondes",
                            tint = RegieColors.ReplayCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Replay ${matchState.replay.effectiveDurationSeconds} s",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // 4. Match Events compact 4x2 grid
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = RegieColors.PanelBg,
            border = BorderStroke(1.dp, RegieColors.BorderSlate),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onToggleEventsCollapse)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Événements du match",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Icon(
                        imageVector = if (eventsCollapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        contentDescription = null,
                        tint = RegieColors.TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (!eventsCollapsed) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        RegieEventGridTile(
                            label = "Carton\njaune",
                            tint = RegieColors.YellowCard,
                            isCardTile = true,
                            enabled = canRecord,
                            onClick = { if (canRecord) onQuickEvent(MatchEventType.YELLOW_CARD) else onDisabledActionNotice(disabledReason) },
                            testTag = "regie_ev_yellow",
                            modifier = Modifier.weight(1f),
                        )
                        RegieEventGridTile(
                            label = "Carton\nrouge",
                            tint = RegieColors.BorderRed,
                            isCardTile = true,
                            enabled = canRecord,
                            onClick = { if (canRecord) onQuickEvent(MatchEventType.RED_CARD) else onDisabledActionNotice(disabledReason) },
                            testTag = "regie_ev_red",
                            modifier = Modifier.weight(1f),
                        )
                        RegieEventGridTile(
                            label = "Penalty",
                            icon = Icons.Default.SportsSoccer,
                            tint = Color.White,
                            enabled = canRecord,
                            onClick = { if (canRecord) onQuickEvent(MatchEventType.PENALTY) else onDisabledActionNotice(disabledReason) },
                            testTag = "regie_ev_penalty",
                            modifier = Modifier.weight(1f),
                        )
                        RegieEventGridTile(
                            label = "Corner",
                            icon = Icons.Default.Flag,
                            tint = RegieColors.YellowCard,
                            enabled = canRecord,
                            onClick = { if (canRecord) onQuickEvent(MatchEventType.CORNER) else onDisabledActionNotice(disabledReason) },
                            testTag = "regie_ev_corner",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        RegieEventGridTile(
                            label = "Hors-jeu",
                            icon = Icons.Default.Flag,
                            tint = RegieColors.BorderRed,
                            enabled = canRecord,
                            onClick = { if (canRecord) onQuickEvent(MatchEventType.OFFSIDE) else onDisabledActionNotice(disabledReason) },
                            testTag = "regie_ev_offside",
                            modifier = Modifier.weight(1f),
                        )
                        RegieEventGridTile(
                            label = "Remplace-\nment",
                            icon = Icons.Default.SwapHoriz,
                            tint = RegieColors.BorderGreen,
                            enabled = canRecord,
                            onClick = { if (canRecord) onQuickEvent(MatchEventType.SUBSTITUTION) else onDisabledActionNotice(disabledReason) },
                            testTag = "regie_ev_sub",
                            modifier = Modifier.weight(1f),
                        )
                        RegieEventGridTile(
                            label = "Coup franc",
                            icon = Icons.Default.SportsSoccer,
                            tint = Color.White,
                            enabled = canRecord,
                            onClick = { if (canRecord) onQuickEvent(MatchEventType.FREE_KICK) else onDisabledActionNotice(disabledReason) },
                            testTag = "regie_ev_freekick",
                            modifier = Modifier.weight(1f),
                        )
                        RegieEventGridTile(
                            label = "Plus\nd'options",
                            icon = Icons.Default.MoreHoriz,
                            tint = RegieColors.TextPrimary,
                            enabled = true,
                            onClick = onOpenMoreEvents,
                            testTag = "live_events_sheet_button",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RegieGoalButton(
    label: String,
    brush: Brush,
    borderColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(54.dp)
            .alpha(if (enabled) 1f else 0.42f)
            .clip(RoundedCornerShape(12.dp))
            .background(brush)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = Color.Transparent,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, borderColor.copy(alpha = 0.85f)),
            modifier = Modifier.matchParentSize(),
        ) {}
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(
                imageVector = if (enabled) Icons.Default.SportsSoccer else Icons.Default.Block,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RegieEventGridTile(
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isCardTile: Boolean = false,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) RegieColors.CardBg else RegieColors.CardBgDisabled,
        border = BorderStroke(1.dp, if (enabled) RegieColors.BorderSlate else RegieColors.BorderSubtle),
        modifier = modifier
            .height(54.dp)
            .alpha(if (enabled) 1f else 0.42f)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (isCardTile) {
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(tint),
                )
            } else if (icon != null) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                color = if (enabled) Color.White else RegieColors.TextMuted,
                fontSize = 8.5.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
