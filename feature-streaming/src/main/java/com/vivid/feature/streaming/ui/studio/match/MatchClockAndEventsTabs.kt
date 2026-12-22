package com.vivid.feature.streaming.ui.studio.match

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SportsHandball
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.match.MatchEventType
import com.vivid.feature.streaming.match.MatchPeriod
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.match.RaceLiveState
import com.vivid.feature.streaming.match.SportType
import com.vivid.feature.streaming.match.TeamSide
import com.vivid.feature.streaming.ui.studio.StudioColors
import com.vivid.feature.streaming.ui.studio.tabular

@Composable
fun MatchClockTab(
    state: MatchState,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onSelectPeriod: (MatchPeriod) -> Unit,
    onAdjustSeconds: (Long) -> Unit,
    onSetExact: (minutes: Int, seconds: Int, addedMinutes: Int) -> Unit,
) {
    val sport = state.config.sport
    var manualMin by remember(state.clock.elapsedSeconds) { mutableStateOf(state.clock.minutes.toString()) }
    var manualSec by remember(state.clock.elapsedSeconds) { mutableStateOf(state.clock.seconds.toString()) }
    var addedTime by remember(state.clock.addedTimeMinutes) { mutableIntStateOf(state.clock.addedTimeMinutes) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Big broadcast clock card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = StudioColors.SurfaceCard,
            border = BorderStroke(
                1.2.dp,
                if (state.clock.isRunning) StudioColors.Success.copy(alpha = 0.65f) else StudioColors.Border,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (state.clock.isRunning) StudioColors.SuccessSoft else StudioColors.VioletSoft,
                ) {
                    Text(
                        text = state.clock.period.displayLabelFor(sport).uppercase(),
                        color = if (state.clock.isRunning) StudioColors.Success else StudioColors.VioletEnd,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = state.clock.formatClock(sport.isRace),
                        style = MaterialTheme.typography.displayLarge.tabular().copy(
                            color = Color.White,
                            fontSize = if (sport.isRace || state.clock.elapsedSeconds >= 3600L) 42.sp else 54.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        modifier = Modifier.testTag("match_clock_display"),
                    )
                    if (!sport.isRace && !sport.isMartialArt) {
                        state.clock.formatAddedTime()?.let { extra ->
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = extra,
                                color = StudioColors.Warning,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (state.clock.isRunning) StudioColors.Warning else StudioColors.Success,
                            )
                            .clickable {
                                if (state.clock.isRunning) onPause() else onStartOrResume()
                            }
                            .testTag("match_clock_toggle_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (state.clock.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (state.clock.isRunning) "Pause" else if (state.clock.elapsedSeconds > 0L) "Reprendre" else "Démarrer",
                                color = Color.Black,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Surface(
                        onClick = onReset,
                        shape = RoundedCornerShape(14.dp),
                        color = StudioColors.SurfaceCardAlt,
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("match_clock_reset_button"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Réinitialiser",
                                tint = StudioColors.TextPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }

        MatchSectionCard(
            title = when {
                sport.isRace -> "Statut de la course"
                sport.isMartialArt -> "Rounds / Périodes (${sport.labelFr})"
                else -> "Périodes du match"
            },
        ) {
            val periods = MatchPeriod.periodsFor(sport)
            periods.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { period ->
                        val active = state.clock.period == period
                        Surface(
                            onClick = { onSelectPeriod(period) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) StudioColors.VioletStart else StudioColors.SurfaceCardAlt,
                            border = BorderStroke(1.dp, if (active) StudioColors.VioletEnd else StudioColors.Border),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("match_period_${period.name.lowercase()}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = period.displayLabelFor(sport),
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                    if (row.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        if (!sport.isRace && !sport.isMartialArt) {
            MatchSectionCard(title = "Temps additionnel (+)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(0, 1, 2, 3, 4, 5, 6, 8).forEach { min ->
                        val selected = addedTime == min
                        Surface(
                            onClick = {
                                addedTime = min
                                onSetExact(state.clock.minutes, state.clock.seconds, min)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) StudioColors.Warning else StudioColors.SurfaceCardAlt,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (min == 0) "0" else "+$min'",
                                    color = if (selected) Color.Black else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }

        MatchSectionCard(title = "Ajustement manuel") {
            val steps = if (sport.isRace) {
                listOf(-300L to "-5 min", -60L to "-1 min", 60L to "+1 min", 300L to "+5 min")
            } else {
                listOf(-60L to "-1 min", -10L to "-10 s", 10L to "+10 s", 60L to "+1 min")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                steps.forEach { (delta, label) ->
                    Surface(
                        onClick = { onAdjustSeconds(delta) },
                        shape = RoundedCornerShape(10.dp),
                        color = StudioColors.SurfaceCardAlt,
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudioMatchTextField(
                    label = "Minutes",
                    value = manualMin,
                    onValueChange = { manualMin = it },
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
                StudioMatchTextField(
                    label = "Secondes",
                    value = manualSec,
                    onValueChange = { manualSec = it },
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .height(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.PrimaryVioletBrush)
                        .clickable {
                            onSetExact(
                                manualMin.toIntOrNull() ?: state.clock.minutes,
                                manualSec.toIntOrNull() ?: state.clock.seconds,
                                addedTime,
                            )
                        }
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Appliquer", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun MatchEventsTab(
    state: MatchState,
    onRecordEvent: (MatchEventType, TeamSide, String?, String?) -> Unit,
    onCancelLastGoal: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSetPeriod: (MatchPeriod) -> Unit,
    onRequestNewMatch: () -> Unit = {},
    onAdvanceRaceKm: (Float) -> Unit = {},
    onSetRaceKm: (Float) -> Unit = {},
    onUpdateRace: ((RaceLiveState) -> RaceLiveState) -> Unit = {},
) {
    val sport = state.config.sport
    var pendingEvent by remember { mutableStateOf<Pair<MatchEventType, TeamSide>?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Live score / race telemetry header strip + Undo / Redo
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = StudioColors.SurfaceCard,
            border = BorderStroke(1.dp, StudioColors.Border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (sport.isRace) {
                    val pace = state.race.formatPace(state.clock.elapsedSeconds)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sport.labelFr.uppercase(),
                                color = parseHexOrDefault(sport.accentHex, StudioColors.VioletAccent),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${RaceLiveState.formatKm(state.race.currentKm)} / ${RaceLiveState.formatKm(state.config.raceDistanceKm)}",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleLarge.tabular(),
                                modifier = Modifier.testTag("match_score_display"),
                            )
                            val leaderLine = listOfNotNull(
                                state.race.formatLeader().takeIf { it.isNotEmpty() },
                                pace?.let { "Allure $it" },
                            ).joinToString(" • ")
                            if (leaderLine.isNotEmpty()) {
                                Text(leaderLine, color = StudioColors.TextSecondary, fontSize = 11.sp)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StudioColors.VioletSoft,
                        ) {
                            Text(
                                text = state.clock.formatClock(isRace = true),
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleMedium.tabular(),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TeamLogoDot(state.homeTeam, 30f)
                            Spacer(Modifier.width(8.dp))
                            Text(state.homeTeam.abbreviation, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent,
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(StudioColors.PrimaryVioletBrush)
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .testTag("match_score_display"),
                            ) {
                                Text(
                                    text = "${state.homeScore}  -  ${state.awayScore}",
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.titleLarge.tabular(),
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(state.awayTeam.abbreviation, color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            TeamLogoDot(state.awayTeam, 30f)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = onUndo,
                        enabled = state.canUndo,
                        shape = RoundedCornerShape(12.dp),
                        color = StudioColors.SurfaceCardAlt,
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("match_undo_button"),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Annuler",
                                tint = if (state.canUndo) Color.White else StudioColors.TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Annuler",
                                color = if (state.canUndo) Color.White else StudioColors.TextMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    Surface(
                        onClick = onRedo,
                        enabled = state.canRedo,
                        shape = RoundedCornerShape(12.dp),
                        color = StudioColors.SurfaceCardAlt,
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("match_redo_button"),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Rétablir",
                                tint = if (state.canRedo) Color.White else StudioColors.TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Rétablir",
                                color = if (state.canRedo) Color.White else StudioColors.TextMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                EventActionButton(
                    label = when {
                        sport.isRace -> "NOUVELLE COURSE (0 km)"
                        sport.isMartialArt -> "NOUVEAU COMBAT (0 - 0)"
                        else -> "NOUVEAU MATCH (0 - 0)"
                    },
                    icon = Icons.Default.RestartAlt,
                    bgColor = StudioColors.VioletSoft,
                    contentColor = Color.White,
                    borderColor = StudioColors.VioletAccent.copy(alpha = 0.6f),
                    onClick = onRequestNewMatch,
                    testTag = "event_new_match_button",
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                )
            }
        }

        when (sport) {
            SportType.FOOTBALL -> FootballEventsControls(
                state = state,
                onPromptEvent = { type, side -> pendingEvent = type to side },
                onRecordEvent = onRecordEvent,
                onCancelLastGoal = onCancelLastGoal,
                onSetPeriod = onSetPeriod,
            )
            SportType.HANDBALL -> HandballEventsControls(
                state = state,
                onPromptEvent = { type, side -> pendingEvent = type to side },
                onRecordEvent = onRecordEvent,
                onCancelLastGoal = onCancelLastGoal,
                onSetPeriod = onSetPeriod,
            )
            SportType.JUDO -> JudoEventsControls(
                state = state,
                onRecordEvent = onRecordEvent,
                onCancelLastPoint = onCancelLastGoal,
                onSetPeriod = onSetPeriod,
            )
            SportType.KUNG_FU -> KungFuEventsControls(
                state = state,
                onRecordEvent = onRecordEvent,
                onCancelLastPoint = onCancelLastGoal,
                onSetPeriod = onSetPeriod,
            )
            SportType.KARATE -> KarateEventsControls(
                state = state,
                onRecordEvent = onRecordEvent,
                onCancelLastPoint = onCancelLastGoal,
                onSetPeriod = onSetPeriod,
            )
            SportType.MARATHON, SportType.SEMI_MARATHON -> RaceEventsControls(
                state = state,
                onAdvanceRaceKm = onAdvanceRaceKm,
                onSetRaceKm = onSetRaceKm,
                onUpdateRace = onUpdateRace,
                onRecordEvent = onRecordEvent,
                onSetPeriod = onSetPeriod,
            )
        }
        Spacer(Modifier.height(16.dp))
    }

    pendingEvent?.let { (type, defaultSide) ->
        EventPlayerDialog(
            state = state,
            type = type,
            initialSide = defaultSide,
            onDismiss = { pendingEvent = null },
            onConfirm = { side, playerName, shirt ->
                onRecordEvent(type, side, playerName, shirt)
                pendingEvent = null
            },
        )
    }
}

@Composable
private fun FootballEventsControls(
    state: MatchState,
    onPromptEvent: (MatchEventType, TeamSide) -> Unit,
    onRecordEvent: (MatchEventType, TeamSide, String?, String?) -> Unit,
    onCancelLastGoal: () -> Unit,
    onSetPeriod: (MatchPeriod) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        EventActionButton(
            label = "BUT ${state.homeTeam.abbreviation}",
            icon = Icons.Default.SportsSoccer,
            bgColor = StudioColors.Success,
            contentColor = Color.Black,
            onClick = { onPromptEvent(MatchEventType.GOAL_HOME, TeamSide.HOME) },
            testTag = "event_goal_home",
            modifier = Modifier.weight(1f).height(64.dp),
        )
        EventActionButton(
            label = "BUT ${state.awayTeam.abbreviation}",
            icon = Icons.Default.SportsSoccer,
            bgColor = StudioColors.FacebookBlue,
            contentColor = Color.White,
            onClick = { onPromptEvent(MatchEventType.GOAL_AWAY, TeamSide.AWAY) },
            testTag = "event_goal_away",
            modifier = Modifier.weight(1f).height(64.dp),
        )
    }

    EventActionButton(
        label = "ANNULER LE DERNIER BUT",
        icon = Icons.Default.Cancel,
        bgColor = StudioColors.ErrorSoft,
        contentColor = StudioColors.Error,
        borderColor = StudioColors.Error.copy(alpha = 0.55f),
        onClick = onCancelLastGoal,
        testTag = "event_cancel_goal",
        modifier = Modifier.fillMaxWidth().height(52.dp),
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Hors-jeu",
            icon = Icons.Default.Flag,
            bgColor = StudioColors.WarningSoft,
            contentColor = StudioColors.Warning,
            borderColor = StudioColors.Warning.copy(alpha = 0.45f),
            onClick = { onRecordEvent(MatchEventType.OFFSIDE, TeamSide.NONE, null, null) },
            testTag = "event_offside",
            modifier = Modifier.weight(1f).height(54.dp),
        )
        EventActionButton(
            label = "Penalty",
            icon = Icons.Default.SportsSoccer,
            bgColor = StudioColors.VioletSoft,
            contentColor = StudioColors.VioletEnd,
            borderColor = StudioColors.VioletAccent.copy(alpha = 0.45f),
            onClick = { onPromptEvent(MatchEventType.PENALTY, TeamSide.HOME) },
            testTag = "event_penalty",
            modifier = Modifier.weight(1f).height(54.dp),
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Carton jaune",
            icon = Icons.Default.Style,
            bgColor = Color(0x29FACC15),
            contentColor = Color(0xFFFACC15),
            borderColor = Color(0x80FACC15),
            onClick = { onPromptEvent(MatchEventType.YELLOW_CARD, TeamSide.HOME) },
            testTag = "event_yellow_card",
            modifier = Modifier.weight(1f).height(54.dp),
        )
        EventActionButton(
            label = "Carton rouge",
            icon = Icons.Default.Style,
            bgColor = StudioColors.ErrorSoft,
            contentColor = StudioColors.Error,
            borderColor = StudioColors.Error.copy(alpha = 0.5f),
            onClick = { onPromptEvent(MatchEventType.RED_CARD, TeamSide.HOME) },
            testTag = "event_red_card",
            modifier = Modifier.weight(1f).height(54.dp),
        )
    }
    EventActionButton(
        label = "Remplacement",
        icon = Icons.Default.SwapHoriz,
        bgColor = Color(0x2438BDF8),
        contentColor = Color(0xFF38BDF8),
        borderColor = Color(0x7038BDF8),
        onClick = { onPromptEvent(MatchEventType.SUBSTITUTION, TeamSide.HOME) },
        testTag = "event_substitution",
        modifier = Modifier.fillMaxWidth().height(54.dp),
    )

    MatchSectionCard(title = "Transitions de période") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EventActionButton(
                label = "Mi-temps",
                icon = Icons.Default.Timer,
                bgColor = StudioColors.SurfaceCardAlt,
                contentColor = Color.White,
                borderColor = StudioColors.Border,
                onClick = { onSetPeriod(MatchPeriod.HALF_TIME) },
                testTag = "event_half_time",
                modifier = Modifier.weight(1f).height(50.dp),
            )
            EventActionButton(
                label = "2ème MT",
                icon = Icons.Default.PlayArrow,
                bgColor = StudioColors.SurfaceCardAlt,
                contentColor = Color.White,
                borderColor = StudioColors.Border,
                onClick = { onSetPeriod(MatchPeriod.SECOND_HALF) },
                testTag = "event_second_half",
                modifier = Modifier.weight(1f).height(50.dp),
            )
            EventActionButton(
                label = "Fin",
                icon = Icons.Default.Flag,
                bgColor = Color(0x2DF42A68),
                contentColor = StudioColors.LivePink,
                borderColor = StudioColors.LivePink.copy(alpha = 0.5f),
                onClick = { onSetPeriod(MatchPeriod.FULL_TIME) },
                testTag = "event_full_time",
                modifier = Modifier.weight(1f).height(50.dp),
            )
        }
    }
}

@Composable
private fun HandballEventsControls(
    state: MatchState,
    onPromptEvent: (MatchEventType, TeamSide) -> Unit,
    onRecordEvent: (MatchEventType, TeamSide, String?, String?) -> Unit,
    onCancelLastGoal: () -> Unit,
    onSetPeriod: (MatchPeriod) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "BUT ${state.homeTeam.abbreviation}",
            icon = Icons.Default.SportsHandball,
            bgColor = StudioColors.Success,
            contentColor = Color.Black,
            onClick = { onPromptEvent(MatchEventType.GOAL_HOME, TeamSide.HOME) },
            testTag = "event_goal_home",
            modifier = Modifier.weight(1f).height(64.dp),
        )
        EventActionButton(
            label = "BUT ${state.awayTeam.abbreviation}",
            icon = Icons.Default.SportsHandball,
            bgColor = StudioColors.FacebookBlue,
            contentColor = Color.White,
            onClick = { onPromptEvent(MatchEventType.GOAL_AWAY, TeamSide.AWAY) },
            testTag = "event_goal_away",
            modifier = Modifier.weight(1f).height(64.dp),
        )
    }

    EventActionButton(
        label = "ANNULER LE DERNIER BUT",
        icon = Icons.Default.Cancel,
        bgColor = StudioColors.ErrorSoft,
        contentColor = StudioColors.Error,
        borderColor = StudioColors.Error.copy(alpha = 0.55f),
        onClick = onCancelLastGoal,
        testTag = "event_cancel_goal",
        modifier = Modifier.fillMaxWidth().height(52.dp),
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Jet de 7 m",
            icon = Icons.Default.SportsHandball,
            bgColor = StudioColors.VioletSoft,
            contentColor = StudioColors.VioletEnd,
            borderColor = StudioColors.VioletAccent.copy(alpha = 0.45f),
            onClick = { onPromptEvent(MatchEventType.SEVEN_METER, TeamSide.HOME) },
            testTag = "event_seven_meter",
            modifier = Modifier.weight(1f).height(54.dp),
        )
        EventActionButton(
            label = "Exclusion 2 min",
            icon = Icons.Default.Timer,
            bgColor = StudioColors.WarningSoft,
            contentColor = StudioColors.Warning,
            borderColor = StudioColors.Warning.copy(alpha = 0.45f),
            onClick = { onPromptEvent(MatchEventType.TWO_MIN_SUSPENSION, TeamSide.HOME) },
            testTag = "event_two_min",
            modifier = Modifier.weight(1f).height(54.dp),
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Temps mort",
            icon = Icons.Default.Pause,
            bgColor = Color(0x2438BDF8),
            contentColor = Color(0xFF38BDF8),
            borderColor = Color(0x7038BDF8),
            onClick = { onRecordEvent(MatchEventType.HANDBALL_TIMEOUT, TeamSide.NONE, null, null) },
            testTag = "event_handball_timeout",
            modifier = Modifier.weight(1f).height(54.dp),
        )
        EventActionButton(
            label = "Carton jaune",
            icon = Icons.Default.Style,
            bgColor = Color(0x29FACC15),
            contentColor = Color(0xFFFACC15),
            borderColor = Color(0x80FACC15),
            onClick = { onPromptEvent(MatchEventType.YELLOW_CARD, TeamSide.HOME) },
            testTag = "event_yellow_card",
            modifier = Modifier.weight(1f).height(54.dp),
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Carton rouge",
            icon = Icons.Default.Style,
            bgColor = StudioColors.ErrorSoft,
            contentColor = StudioColors.Error,
            borderColor = StudioColors.Error.copy(alpha = 0.5f),
            onClick = { onPromptEvent(MatchEventType.RED_CARD, TeamSide.HOME) },
            testTag = "event_red_card",
            modifier = Modifier.weight(1f).height(54.dp),
        )
        EventActionButton(
            label = "Carton bleu",
            icon = Icons.Default.Style,
            bgColor = Color(0x293B82F6),
            contentColor = Color(0xFF60A5FA),
            borderColor = Color(0x803B82F6),
            onClick = { onPromptEvent(MatchEventType.BLUE_CARD, TeamSide.HOME) },
            testTag = "event_blue_card",
            modifier = Modifier.weight(1f).height(54.dp),
        )
    }
    MatchSectionCard(title = "Transitions de période (2×30 min)") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EventActionButton(
                label = "Mi-temps",
                icon = Icons.Default.Timer,
                bgColor = StudioColors.SurfaceCardAlt,
                contentColor = Color.White,
                borderColor = StudioColors.Border,
                onClick = { onSetPeriod(MatchPeriod.HALF_TIME) },
                testTag = "event_half_time",
                modifier = Modifier.weight(1f).height(50.dp),
            )
            EventActionButton(
                label = "2ème MT",
                icon = Icons.Default.PlayArrow,
                bgColor = StudioColors.SurfaceCardAlt,
                contentColor = Color.White,
                borderColor = StudioColors.Border,
                onClick = { onSetPeriod(MatchPeriod.SECOND_HALF) },
                testTag = "event_second_half",
                modifier = Modifier.weight(1f).height(50.dp),
            )
            EventActionButton(
                label = "Fin",
                icon = Icons.Default.Flag,
                bgColor = Color(0x2DF42A68),
                contentColor = StudioColors.LivePink,
                borderColor = StudioColors.LivePink.copy(alpha = 0.5f),
                onClick = { onSetPeriod(MatchPeriod.FULL_TIME) },
                testTag = "event_full_time",
                modifier = Modifier.weight(1f).height(50.dp),
            )
        }
    }
}

@Composable
private fun JudoEventsControls(
    state: MatchState,
    onRecordEvent: (MatchEventType, TeamSide, String?, String?) -> Unit,
    onCancelLastPoint: () -> Unit,
    onSetPeriod: (MatchPeriod) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "IPPON ${state.homeTeam.abbreviation}",
            icon = Icons.Default.SportsMartialArts,
            bgColor = Color(0xFFFACC15),
            contentColor = Color.Black,
            onClick = { onRecordEvent(MatchEventType.JUDO_IPPON_HOME, TeamSide.HOME, null, null) },
            testTag = "event_goal_home",
            modifier = Modifier.weight(1f).height(62.dp),
        )
        EventActionButton(
            label = "IPPON ${state.awayTeam.abbreviation}",
            icon = Icons.Default.SportsMartialArts,
            bgColor = Color(0xFF1D4ED8),
            contentColor = Color.White,
            onClick = { onRecordEvent(MatchEventType.JUDO_IPPON_AWAY, TeamSide.AWAY, null, null) },
            testTag = "event_goal_away",
            modifier = Modifier.weight(1f).height(62.dp),
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Waza-ari ${state.homeTeam.abbreviation}",
            icon = Icons.Default.Add,
            bgColor = StudioColors.SuccessSoft,
            contentColor = StudioColors.Success,
            borderColor = StudioColors.Success.copy(alpha = 0.55f),
            onClick = { onRecordEvent(MatchEventType.JUDO_WAZARI_HOME, TeamSide.HOME, null, null) },
            testTag = "event_judo_wazari_home",
            modifier = Modifier.weight(1f).height(54.dp),
        )
        EventActionButton(
            label = "Waza-ari ${state.awayTeam.abbreviation}",
            icon = Icons.Default.Add,
            bgColor = Color(0x293B82F6),
            contentColor = Color(0xFF60A5FA),
            borderColor = Color(0x803B82F6),
            onClick = { onRecordEvent(MatchEventType.JUDO_WAZARI_AWAY, TeamSide.AWAY, null, null) },
            testTag = "event_judo_wazari_away",
            modifier = Modifier.weight(1f).height(54.dp),
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Shido ${state.homeTeam.abbreviation}",
            icon = Icons.Default.Style,
            bgColor = StudioColors.WarningSoft,
            contentColor = StudioColors.Warning,
            borderColor = StudioColors.Warning.copy(alpha = 0.5f),
            onClick = { onRecordEvent(MatchEventType.JUDO_SHIDO, TeamSide.HOME, null, null) },
            testTag = "event_judo_shido_home",
            modifier = Modifier.weight(1f).height(50.dp),
        )
        EventActionButton(
            label = "Shido ${state.awayTeam.abbreviation}",
            icon = Icons.Default.Style,
            bgColor = StudioColors.WarningSoft,
            contentColor = StudioColors.Warning,
            borderColor = StudioColors.Warning.copy(alpha = 0.5f),
            onClick = { onRecordEvent(MatchEventType.JUDO_SHIDO, TeamSide.AWAY, null, null) },
            testTag = "event_judo_shido_away",
            modifier = Modifier.weight(1f).height(50.dp),
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Osaekomi",
            icon = Icons.Default.Timer,
            bgColor = Color(0x2438BDF8),
            contentColor = Color(0xFF38BDF8),
            borderColor = Color(0x7038BDF8),
            onClick = { onRecordEvent(MatchEventType.JUDO_OSAEKOMI, TeamSide.NONE, null, null) },
            testTag = "event_judo_osaekomi",
            modifier = Modifier.weight(1f).height(50.dp),
        )
        EventActionButton(
            label = "Matte",
            icon = Icons.Default.Pause,
            bgColor = StudioColors.SurfaceCardAlt,
            contentColor = Color.White,
            borderColor = StudioColors.Border,
            onClick = { onRecordEvent(MatchEventType.JUDO_MATTE, TeamSide.NONE, null, null) },
            testTag = "event_judo_matte",
            modifier = Modifier.weight(1f).height(50.dp),
        )
    }
    EventActionButton(
        label = "ANNULER LE DERNIER POINT",
        icon = Icons.Default.Cancel,
        bgColor = StudioColors.ErrorSoft,
        contentColor = StudioColors.Error,
        borderColor = StudioColors.Error.copy(alpha = 0.55f),
        onClick = onCancelLastPoint,
        testTag = "event_cancel_goal",
        modifier = Modifier.fillMaxWidth().height(50.dp),
    )
    MatchSectionCard(title = "Transitions Judo") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EventActionButton(
                label = "Combat",
                icon = Icons.Default.PlayArrow,
                bgColor = StudioColors.SurfaceCardAlt,
                contentColor = Color.White,
                borderColor = StudioColors.Border,
                onClick = { onSetPeriod(MatchPeriod.FIRST_HALF) },
                testTag = "event_judo_start",
                modifier = Modifier.weight(1f).height(48.dp),
            )
            EventActionButton(
                label = "Golden Score",
                icon = Icons.Default.Timer,
                bgColor = StudioColors.WarningSoft,
                contentColor = StudioColors.Warning,
                borderColor = StudioColors.Warning.copy(alpha = 0.5f),
                onClick = { onSetPeriod(MatchPeriod.GOLDEN_SCORE) },
                testTag = "event_golden_score",
                modifier = Modifier.weight(1f).height(48.dp),
            )
            EventActionButton(
                label = "Fin",
                icon = Icons.Default.Flag,
                bgColor = Color(0x2DF42A68),
                contentColor = StudioColors.LivePink,
                borderColor = StudioColors.LivePink.copy(alpha = 0.5f),
                onClick = { onSetPeriod(MatchPeriod.FULL_TIME) },
                testTag = "event_full_time",
                modifier = Modifier.weight(1f).height(48.dp),
            )
        }
    }
}

@Composable
private fun KungFuEventsControls(
    state: MatchState,
    onRecordEvent: (MatchEventType, TeamSide, String?, String?) -> Unit,
    onCancelLastPoint: () -> Unit,
    onSetPeriod: (MatchPeriod) -> Unit,
) {
    val home = state.homeTeam.abbreviation
    val away = state.awayTeam.abbreviation
    listOf(
        Triple("+1 pt", MatchEventType.KF_POINT_1_HOME, MatchEventType.KF_POINT_1_AWAY),
        Triple("+2 pts", MatchEventType.KF_POINT_2_HOME, MatchEventType.KF_POINT_2_AWAY),
        Triple("+3 pts", MatchEventType.KF_POINT_3_HOME, MatchEventType.KF_POINT_3_AWAY),
    ).forEachIndexed { idx, (label, hType, aType) ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EventActionButton(
                label = "$label $home",
                icon = Icons.Default.SportsMartialArts,
                bgColor = Color(0x29EF4444),
                contentColor = Color(0xFFFCA5A5),
                borderColor = Color(0x99EF4444),
                onClick = { onRecordEvent(hType, TeamSide.HOME, null, null) },
                testTag = if (idx == 0) "event_goal_home" else "event_kf_h_${idx + 1}",
                modifier = Modifier.weight(1f).height(54.dp),
            )
            EventActionButton(
                label = "$label $away",
                icon = Icons.Default.SportsMartialArts,
                bgColor = StudioColors.SurfaceCardAlt,
                contentColor = Color.White,
                borderColor = StudioColors.Border,
                onClick = { onRecordEvent(aType, TeamSide.AWAY, null, null) },
                testTag = if (idx == 0) "event_goal_away" else "event_kf_a_${idx + 1}",
                modifier = Modifier.weight(1f).height(54.dp),
            )
        }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Avert. $home",
            icon = Icons.Default.Style,
            bgColor = StudioColors.WarningSoft,
            contentColor = StudioColors.Warning,
            borderColor = StudioColors.Warning.copy(alpha = 0.5f),
            onClick = { onRecordEvent(MatchEventType.KF_WARNING, TeamSide.HOME, null, null) },
            testTag = "event_kf_warn_home",
            modifier = Modifier.weight(1f).height(50.dp),
        )
        EventActionButton(
            label = "Avert. $away",
            icon = Icons.Default.Style,
            bgColor = StudioColors.WarningSoft,
            contentColor = StudioColors.Warning,
            borderColor = StudioColors.Warning.copy(alpha = 0.5f),
            onClick = { onRecordEvent(MatchEventType.KF_WARNING, TeamSide.AWAY, null, null) },
            testTag = "event_kf_warn_away",
            modifier = Modifier.weight(1f).height(50.dp),
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Sortie tapis",
            icon = Icons.Default.Flag,
            bgColor = StudioColors.SurfaceCardAlt,
            contentColor = StudioColors.TextSecondary,
            borderColor = StudioColors.Border,
            onClick = { onRecordEvent(MatchEventType.KF_OUT, TeamSide.NONE, null, null) },
            testTag = "event_kf_out",
            modifier = Modifier.weight(1f).height(50.dp),
        )
        EventActionButton(
            label = "Annuler point",
            icon = Icons.Default.Cancel,
            bgColor = StudioColors.ErrorSoft,
            contentColor = StudioColors.Error,
            borderColor = StudioColors.Error.copy(alpha = 0.55f),
            onClick = onCancelLastPoint,
            testTag = "event_cancel_goal",
            modifier = Modifier.weight(1f).height(50.dp),
        )
    }
    MatchSectionCard(title = "Rounds Kung-Fu (Wushu / Sanda)") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                MatchPeriod.ROUND_1 to "R1",
                MatchPeriod.BREAK to "Pause",
                MatchPeriod.ROUND_2 to "R2",
                MatchPeriod.ROUND_3 to "R3",
                MatchPeriod.FULL_TIME to "Fin",
            ).forEach { (period, label) ->
                val active = state.clock.period == period
                Surface(
                    onClick = { onSetPeriod(period) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) StudioColors.VioletStart else StudioColors.SurfaceCardAlt,
                    border = BorderStroke(1.dp, if (active) StudioColors.VioletEnd else StudioColors.Border),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun KarateEventsControls(
    state: MatchState,
    onRecordEvent: (MatchEventType, TeamSide, String?, String?) -> Unit,
    onCancelLastPoint: () -> Unit,
    onSetPeriod: (MatchPeriod) -> Unit,
) {
    val home = state.homeTeam.abbreviation
    val away = state.awayTeam.abbreviation
    listOf(
        Triple("Yuko +1", MatchEventType.KARATE_YUKO_HOME, MatchEventType.KARATE_YUKO_AWAY),
        Triple("Waza-ari +2", MatchEventType.KARATE_WAZARI_HOME, MatchEventType.KARATE_WAZARI_AWAY),
        Triple("Ippon +3", MatchEventType.KARATE_IPPON_HOME, MatchEventType.KARATE_IPPON_AWAY),
    ).forEachIndexed { idx, (label, hType, aType) ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EventActionButton(
                label = "$label $home",
                icon = Icons.Default.SportsMartialArts,
                bgColor = Color(0x29EF4444),
                contentColor = Color(0xFFFCA5A5),
                borderColor = Color(0x99EF4444),
                onClick = { onRecordEvent(hType, TeamSide.HOME, null, null) },
                testTag = if (idx == 0) "event_goal_home" else "event_karate_h_${idx + 1}",
                modifier = Modifier.weight(1f).height(54.dp),
            )
            EventActionButton(
                label = "$label $away",
                icon = Icons.Default.SportsMartialArts,
                bgColor = Color(0x293B82F6),
                contentColor = Color(0xFF93C5FD),
                borderColor = Color(0x993B82F6),
                onClick = { onRecordEvent(aType, TeamSide.AWAY, null, null) },
                testTag = if (idx == 0) "event_goal_away" else "event_karate_a_${idx + 1}",
                modifier = Modifier.weight(1f).height(54.dp),
            )
        }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Avert. (C) $home",
            icon = Icons.Default.Style,
            bgColor = StudioColors.WarningSoft,
            contentColor = StudioColors.Warning,
            borderColor = StudioColors.Warning.copy(alpha = 0.5f),
            onClick = { onRecordEvent(MatchEventType.KARATE_CHUI, TeamSide.HOME, null, null) },
            testTag = "event_karate_chui_home",
            modifier = Modifier.weight(1f).height(50.dp),
        )
        EventActionButton(
            label = "Avert. (C) $away",
            icon = Icons.Default.Style,
            bgColor = StudioColors.WarningSoft,
            contentColor = StudioColors.Warning,
            borderColor = StudioColors.Warning.copy(alpha = 0.5f),
            onClick = { onRecordEvent(MatchEventType.KARATE_CHUI, TeamSide.AWAY, null, null) },
            testTag = "event_karate_chui_away",
            modifier = Modifier.weight(1f).height(50.dp),
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Senshu",
            icon = Icons.Default.Flag,
            bgColor = Color(0x29EC4899),
            contentColor = Color(0xFFF472B6),
            borderColor = Color(0x80EC4899),
            onClick = { onRecordEvent(MatchEventType.KARATE_SENSHU, TeamSide.NONE, null, null) },
            testTag = "event_karate_senshu",
            modifier = Modifier.weight(1f).height(50.dp),
        )
        EventActionButton(
            label = "Annuler point",
            icon = Icons.Default.Cancel,
            bgColor = StudioColors.ErrorSoft,
            contentColor = StudioColors.Error,
            borderColor = StudioColors.Error.copy(alpha = 0.55f),
            onClick = onCancelLastPoint,
            testTag = "event_cancel_goal",
            modifier = Modifier.weight(1f).height(50.dp),
        )
    }
    MatchSectionCard(title = "Transitions Karaté (Kumite)") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EventActionButton(
                label = "Combat",
                icon = Icons.Default.PlayArrow,
                bgColor = StudioColors.SurfaceCardAlt,
                contentColor = Color.White,
                borderColor = StudioColors.Border,
                onClick = { onSetPeriod(MatchPeriod.FIRST_HALF) },
                testTag = "event_karate_start",
                modifier = Modifier.weight(1f).height(48.dp),
            )
            EventActionButton(
                label = "Golden Score",
                icon = Icons.Default.Timer,
                bgColor = StudioColors.WarningSoft,
                contentColor = StudioColors.Warning,
                borderColor = StudioColors.Warning.copy(alpha = 0.5f),
                onClick = { onSetPeriod(MatchPeriod.GOLDEN_SCORE) },
                testTag = "event_golden_score",
                modifier = Modifier.weight(1f).height(48.dp),
            )
            EventActionButton(
                label = "Fin",
                icon = Icons.Default.Flag,
                bgColor = Color(0x2DF42A68),
                contentColor = StudioColors.LivePink,
                borderColor = StudioColors.LivePink.copy(alpha = 0.5f),
                onClick = { onSetPeriod(MatchPeriod.FULL_TIME) },
                testTag = "event_full_time",
                modifier = Modifier.weight(1f).height(48.dp),
            )
        }
    }
}

@Composable
private fun RaceEventsControls(
    state: MatchState,
    onAdvanceRaceKm: (Float) -> Unit,
    onSetRaceKm: (Float) -> Unit,
    onUpdateRace: ((RaceLiveState) -> RaceLiveState) -> Unit,
    onRecordEvent: (MatchEventType, TeamSide, String?, String?) -> Unit,
    onSetPeriod: (MatchPeriod) -> Unit,
) {
    var exactKmText by remember(state.race.currentKm) {
        mutableStateOf(
            if (state.race.currentKm % 1f == 0f) state.race.currentKm.toInt().toString()
            else "%.1f".format(state.race.currentKm),
        )
    }

    MatchSectionCard(title = "Suivi kilométrique en direct") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(-0.5f to "-0.5 km", 0.5f to "+0.5 km", 1f to "+1 km", 5f to "+5 km").forEach { (delta, label) ->
                Surface(
                    onClick = { onAdvanceRaceKm(delta) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (delta > 0f) StudioColors.VioletSoft else StudioColors.SurfaceCardAlt,
                    border = BorderStroke(
                        1.dp,
                        if (delta > 0f) StudioColors.VioletAccent.copy(alpha = 0.6f) else StudioColors.Border,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("race_km_delta_${delta.toString().replace('.', '_')}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioMatchTextField(
                label = "Km exact (max ${RaceLiveState.formatKm(state.config.raceDistanceKm)})",
                value = exactKmText,
                onValueChange = { exactKmText = it },
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
                testTag = "race_exact_km_input",
            )
            Surface(
                onClick = {
                    val parsed = exactKmText.replace(',', '.').toFloatOrNull()
                    if (parsed != null) onSetRaceKm(parsed)
                },
                shape = RoundedCornerShape(12.dp),
                color = StudioColors.Success,
                modifier = Modifier.height(52.dp).testTag("race_exact_km_apply"),
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Text("Appliquer", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    MatchSectionCard(title = "Tête de course (Leader)") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioMatchTextField(
                label = "Dossard",
                value = state.race.leaderBib,
                onValueChange = { bib -> onUpdateRace { it.copy(leaderBib = bib.take(8)) } },
                modifier = Modifier.weight(0.35f),
                testTag = "race_leader_bib_input",
            )
            StudioMatchTextField(
                label = "Nom du leader",
                value = state.race.leaderName,
                onValueChange = { name -> onUpdateRace { it.copy(leaderName = name) } },
                modifier = Modifier.weight(0.65f),
                testTag = "race_leader_name_input",
            )
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Départ course",
            icon = Icons.AutoMirrored.Filled.DirectionsRun,
            bgColor = StudioColors.Success,
            contentColor = Color.Black,
            onClick = { onSetPeriod(MatchPeriod.RACE_RUNNING) },
            testTag = "event_race_start",
            modifier = Modifier.weight(1f).height(56.dp),
        )
        EventActionButton(
            label = "Passage km",
            icon = Icons.Default.Flag,
            bgColor = StudioColors.VioletSoft,
            contentColor = Color.White,
            borderColor = StudioColors.VioletAccent.copy(alpha = 0.6f),
            onClick = { onRecordEvent(MatchEventType.RACE_CHECKPOINT, TeamSide.NONE, null, null) },
            testTag = "event_race_checkpoint",
            modifier = Modifier.weight(1f).height(56.dp),
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Nouveau leader",
            icon = Icons.AutoMirrored.Filled.DirectionsRun,
            bgColor = StudioColors.WarningSoft,
            contentColor = StudioColors.Warning,
            borderColor = StudioColors.Warning.copy(alpha = 0.55f),
            onClick = {
                onRecordEvent(
                    MatchEventType.RACE_LEADER_CHANGE,
                    TeamSide.NONE,
                    state.race.leaderName.ifBlank { null },
                    state.race.leaderBib.ifBlank { null },
                )
            },
            testTag = "event_race_leader",
            modifier = Modifier.weight(1f).height(52.dp),
        )
        EventActionButton(
            label = "Ravitaillement",
            icon = Icons.Default.LocalDrink,
            bgColor = Color(0x2438BDF8),
            contentColor = Color(0xFF38BDF8),
            borderColor = Color(0x7038BDF8),
            onClick = { onRecordEvent(MatchEventType.RACE_WATER_STATION, TeamSide.NONE, null, null) },
            testTag = "event_race_water",
            modifier = Modifier.weight(1f).height(52.dp),
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EventActionButton(
            label = "Sprint final",
            icon = Icons.Default.Timer,
            bgColor = Color(0x29EC4899),
            contentColor = Color(0xFFF472B6),
            borderColor = Color(0x80EC4899),
            onClick = { onRecordEvent(MatchEventType.RACE_SPRINT, TeamSide.NONE, null, null) },
            testTag = "event_race_sprint",
            modifier = Modifier.weight(1f).height(52.dp),
        )
        EventActionButton(
            label = "Arrivée",
            icon = Icons.Default.Flag,
            bgColor = Color(0x2DF42A68),
            contentColor = StudioColors.LivePink,
            borderColor = StudioColors.LivePink.copy(alpha = 0.6f),
            onClick = { onSetPeriod(MatchPeriod.RACE_FINISH) },
            testTag = "event_race_finish",
            modifier = Modifier.weight(1f).height(52.dp),
        )
    }
}

@Composable
private fun EventActionButton(
    label: String,
    icon: ImageVector,
    bgColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    borderColor: Color = Color.Transparent,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null,
        modifier = modifier.testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EventPlayerDialog(
    state: MatchState,
    type: MatchEventType,
    initialSide: TeamSide,
    onDismiss: () -> Unit,
    onConfirm: (TeamSide, String?, String?) -> Unit,
) {
    var side by remember { mutableStateOf(initialSide) }
    var playerName by remember { mutableStateOf("") }
    var shirtNumber by remember { mutableStateOf("") }
    val sport = state.config.sport
    val showTeamSelector = !(type.isScoringEvent && type.defaultSide != TeamSide.NONE)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.SurfaceCard,
        titleContentColor = StudioColors.TextPrimary,
        textContentColor = StudioColors.TextSecondary,
        title = { Text(type.labelFr, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (showTeamSelector) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            TeamSide.HOME to state.homeTeam.abbreviation,
                            TeamSide.AWAY to state.awayTeam.abbreviation,
                        ).forEach { (candidate, abbr) ->
                            val selected = side == candidate
                            Surface(
                                onClick = { side = candidate },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) StudioColors.VioletStart else StudioColors.SurfaceCardAlt,
                                modifier = Modifier.weight(1f).height(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(abbr, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                StudioMatchTextField(
                    label = if (sport.isMartialArt) "Nom du combattant (optionnel)" else "Nom du joueur (optionnel)",
                    value = playerName,
                    onValueChange = { playerName = it },
                    testTag = "event_dialog_player_name",
                )
                StudioMatchTextField(
                    label = if (sport.isMartialArt) "N° / Catégorie (optionnel)" else "Numéro de maillot (optionnel)",
                    value = shirtNumber,
                    onValueChange = { shirtNumber = it.take(3) },
                    keyboardType = KeyboardType.Number,
                    testTag = "event_dialog_shirt_number",
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(side, playerName.ifBlank { null }, shirtNumber.ifBlank { null }) },
                modifier = Modifier.testTag("event_dialog_confirm"),
            ) {
                Text("Valider", color = StudioColors.Success, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = StudioColors.TextSecondary)
            }
        },
    )
}
