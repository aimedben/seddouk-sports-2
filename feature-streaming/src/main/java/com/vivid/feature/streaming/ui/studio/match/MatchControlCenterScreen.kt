package com.vivid.feature.streaming.ui.studio.match

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Scoreboard
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.remember
import com.vivid.feature.streaming.match.CustomAnimationEntry
import com.vivid.feature.streaming.match.MatchViewModel
import com.vivid.feature.streaming.ui.studio.StudioColors
import com.vivid.feature.streaming.ui.studio.tabular

enum class MatchControlTab(val label: String, val icon: ImageVector) {
    EVENTS("Événements", Icons.Default.SportsSoccer),
    CLOCK("Chrono", Icons.Default.Timer),
    REPLAY("Replay", Icons.Default.Replay),
    SCOREBOARD("Score", Icons.Default.Scoreboard),
    GRAPHICS("Graphismes", Icons.Default.AutoAwesome),
    TEAMS("Équipes", Icons.Default.Groups),
    SETUP("Config", Icons.Default.Tune),
    HISTORY("Historique", Icons.Default.History),
}

/**
 * Full-screen dark broadcast Match Control Center hosting all 7 match operations tabs
 * backed by the single shared [MatchViewModel] source of truth.
 */
@Composable
fun MatchControlCenterScreen(
    matchViewModel: MatchViewModel,
    onBack: () -> Unit,
    initialTab: MatchControlTab = MatchControlTab.EVENTS,
    onSelectedTabChange: (MatchControlTab) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val state by matchViewModel.state.collectAsStateWithLifecycle()
    val notice by matchViewModel.notice.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
    var previewingStinger by remember { mutableStateOf<CustomAnimationEntry?>(null) }
    var showNewMatchDialog by remember { mutableStateOf(false) }
    var showSportPickerDialog by remember { mutableStateOf(false) }
    val availableStingers = remember(state.customAnimations) {
        matchViewModel.availableReplayStingers(state)
    }
    val sport = state.config.sport

    LaunchedEffect(selectedTab) {
        onSelectedTabChange(selectedTab)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header with live mini score & clock badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("match_control_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Retour",
                        tint = StudioColors.TextPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (sport.isRace) "Course en direct" else "Centre de Match",
                            color = StudioColors.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Surface(
                            onClick = { showSportPickerDialog = true },
                            shape = RoundedCornerShape(8.dp),
                            color = parseHexOrDefault(sport.accentHex, StudioColors.VioletAccent).copy(alpha = 0.22f),
                            border = BorderStroke(
                                1.dp,
                                parseHexOrDefault(sport.accentHex, StudioColors.VioletAccent).copy(alpha = 0.65f),
                            ),
                            modifier = Modifier.testTag("match_header_sport_badge"),
                        ) {
                            Text(
                                text = sport.shortLabel,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Text(
                        text = if (sport.isRace) {
                            "${com.vivid.feature.streaming.match.RaceLiveState.formatKm(state.race.currentKm)} / ${com.vivid.feature.streaming.match.RaceLiveState.formatKm(state.config.raceDistanceKm)} • ${state.clock.formatClock(isRace = true)}"
                        } else {
                            "${state.homeTeam.abbreviation} ${state.homeScore}-${state.awayScore} ${state.awayTeam.abbreviation} • ${state.clock.period.shortLabelFor(sport)} ${state.clock.formatClock(false)}"
                        },
                        color = StudioColors.TextSecondary,
                        fontSize = 12.sp,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StudioColors.VioletSoft,
                    border = BorderStroke(1.dp, StudioColors.VioletAccent.copy(alpha = 0.55f)),
                    onClick = { showNewMatchDialog = true },
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .testTag("match_header_new_match_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Nouveau match",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Nouveau",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (state.scoreboardConfig.visible) StudioColors.SuccessSoft else StudioColors.SurfaceCardAlt,
                    border = BorderStroke(
                        1.dp,
                        if (state.scoreboardConfig.visible) StudioColors.Success.copy(alpha = 0.55f) else StudioColors.Border,
                    ),
                    onClick = matchViewModel::toggleScoreboardVisibility,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .testTag("match_header_scoreboard_toggle"),
                ) {
                    Text(
                        text = if (state.scoreboardConfig.visible) "ON AIR" else "MASQUÉ",
                        color = if (state.scoreboardConfig.visible) StudioColors.Success else StudioColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }

            // Scrollable pill tab bar for all 7 sections
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MatchControlTab.entries.forEach { tab ->
                    val active = selectedTab == tab
                    Surface(
                        onClick = { selectedTab = tab },
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) StudioColors.VioletStart else StudioColors.SurfaceCard,
                        border = BorderStroke(
                            1.dp,
                            if (active) StudioColors.VioletEnd else StudioColors.Border,
                        ),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("match_tab_${tab.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = if (active) Color.White else StudioColors.TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = tab.label,
                                color = if (active) Color.White else StudioColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            // Optional transient feedback banner
            notice?.let { (message, isError) ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isError) StudioColors.ErrorSoft else StudioColors.SuccessSoft,
                    border = BorderStroke(1.dp, if (isError) StudioColors.Error else StudioColors.Success),
                    onClick = matchViewModel::dismissNotice,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = message,
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            // Active Tab Content
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    MatchControlTab.TEAMS -> MatchTeamsTab(
                        state = state,
                        onSaveTeam = matchViewModel::saveTeamToLibrary,
                        onSaveCurrentTeam = matchViewModel::saveCurrentTeamToLibrary,
                        onDeleteTeam = matchViewModel::deleteSavedTeam,
                        onApplyTeam = matchViewModel::applySavedTeam,
                        onImportSavedTeamLogo = matchViewModel::importSavedTeamLogo,
                    )
                    MatchControlTab.SETUP -> MatchSetupTab(
                        state = state,
                        onUpdateConfig = matchViewModel::updateMatchConfig,
                        onSelectSport = matchViewModel::selectSport,
                        onUpdateRace = matchViewModel::updateRaceState,
                        onUpdateHomeTeam = matchViewModel::updateHomeTeam,
                        onUpdateAwayTeam = matchViewModel::updateAwayTeam,
                        onImportLogo = matchViewModel::importTeamLogo,
                        onRequestNewMatch = { showNewMatchDialog = true },
                        onSaveCurrentTeam = matchViewModel::saveCurrentTeamToLibrary,
                        onOpenTeamsLibrary = { selectedTab = MatchControlTab.TEAMS },
                    )
                    MatchControlTab.SCOREBOARD -> ScoreboardEditorTab(
                        state = state,
                        onUpdateConfig = matchViewModel::updateScoreboardConfig,
                        onSelectTemplate = matchViewModel::applyScoreboardTemplate,
                    )
                    MatchControlTab.CLOCK -> MatchClockTab(
                        state = state,
                        onStartOrResume = matchViewModel::startOrResumeClock,
                        onPause = matchViewModel::pauseClock,
                        onReset = matchViewModel::resetClock,
                        onSelectPeriod = matchViewModel::setPeriod,
                        onAdjustSeconds = matchViewModel::adjustClockSeconds,
                        onSetExact = matchViewModel::setClockExact,
                    )
                    MatchControlTab.EVENTS -> MatchEventsTab(
                        state = state,
                        onRecordEvent = matchViewModel::recordEvent,
                        onCancelLastGoal = { matchViewModel.cancelLastGoal() },
                        onUndo = matchViewModel::undoLastEvent,
                        onRedo = matchViewModel::redoLastEvent,
                        onSetPeriod = matchViewModel::setPeriod,
                        onRequestNewMatch = { showNewMatchDialog = true },
                        onAdvanceRaceKm = matchViewModel::advanceRaceKm,
                        onSetRaceKm = matchViewModel::setRaceKm,
                        onUpdateRace = matchViewModel::updateRaceState,
                    )
                    MatchControlTab.REPLAY -> InstantReplayTab(
                        state = state,
                        availableStingers = availableStingers,
                        resolveStingerSource = matchViewModel::resolveStingerSource,
                        onSelectDuration = matchViewModel::selectReplayDuration,
                        onSelectSpeed = matchViewModel::selectReplaySpeed,
                        onSelectRepeatCount = matchViewModel::selectReplayRepeatCount,
                        onEventTitleChange = matchViewModel::setReplayEventTitle,
                        onStartReplay = { matchViewModel.startInstantReplay() },
                        onReturnToLive = matchViewModel::returnToLive,
                        onSaveClip = matchViewModel::saveReplayClip,
                        onToggleStingerEnabled = matchViewModel::setReplayStingerEnabled,
                        onToggleStingerAudio = matchViewModel::setStingerAudioEnabled,
                        onStingerCutPointChange = matchViewModel::setStingerCutPoint,
                        onPreviewStinger = { entry -> previewingStinger = entry },
                        onOpenAnimationsTab = { selectedTab = MatchControlTab.GRAPHICS },
                        onToggleBatterySaver = matchViewModel::setBatterySaverEnabled,
                        onToggleStandbyReplay = matchViewModel::setStandbyReplayCaptureEnabled,
                    )
                    MatchControlTab.GRAPHICS -> BroadcastGraphicsTab(
                        state = state,
                        availableStingers = availableStingers,
                        resolveStingerSource = matchViewModel::resolveStingerSource,
                        onTriggerGraphic = { type -> matchViewModel.triggerGraphic(type) },
                        onHideGraphic = matchViewModel::hideActiveGraphic,
                        onDurationChange = matchViewModel::setGraphicDurationMs,
                        onStyleChange = matchViewModel::setGraphicStyle,
                        onImportAnimation = matchViewModel::importCustomAnimation,
                        onSelectStinger = matchViewModel::selectReplayStinger,
                        onDeleteAnimation = matchViewModel::deleteCustomAnimation,
                        onPreviewStinger = { entry -> previewingStinger = entry },
                    )
                    MatchControlTab.HISTORY -> MatchHistoryTab(
                        state = state,
                        onEditEvent = matchViewModel::updateEventDetails,
                        onDeleteEvent = matchViewModel::deleteEvent,
                        onSaveMatch = matchViewModel::saveCurrentMatchToHistory,
                        onRequestNewMatch = { showNewMatchDialog = true },
                        onExportSummary = {
                            val (text, _) = matchViewModel.exportMatchSummary()
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, text)
                                        },
                                        "Exporter le résumé du match",
                                    ),
                                )
                            }
                        },
                    )
                }
            }
        }

        previewingStinger?.let { entry ->
            val source = matchViewModel.resolveStingerSource(entry)
            if (source != null) {
                StingerPreviewDialog(
                    entry = entry,
                    source = source,
                    initialAudioEnabled = state.replay.stingerAudioEnabled,
                    onDismiss = { previewingStinger = null },
                )
            } else {
                previewingStinger = null
            }
        }
        if (showNewMatchDialog) {
            val hasData = state.events.isNotEmpty() || state.clock.elapsedSeconds > 0L
            NewMatchConfirmDialog(
                summary = if (sport.isRace) {
                    "${sport.labelFr} • ${com.vivid.feature.streaming.match.RaceLiveState.formatKm(state.race.currentKm)} • ${state.events.size} événements"
                } else {
                    "${state.homeTeam.abbreviation} ${state.homeScore} - ${state.awayScore} ${state.awayTeam.abbreviation} • ${state.events.size} événements"
                },
                defaultSaveCurrent = hasData,
                onDismiss = { showNewMatchDialog = false },
                onConfirm = { saveFirst, resetTeams ->
                    showNewMatchDialog = false
                    matchViewModel.startNewMatch(
                        saveCurrentFirst = saveFirst,
                        resetTeamsAndConfig = resetTeams,
                    )
                },
            )
        }
        if (showSportPickerDialog) {
            SportPickerDialog(
                selectedSport = sport,
                onSelectSport = matchViewModel::selectSport,
                onDismiss = { showSportPickerDialog = false },
            )
        }
    }
}

@Composable
private fun NewMatchConfirmDialog(
    summary: String,
    defaultSaveCurrent: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (saveCurrentFirst: Boolean, resetTeamsAndConfig: Boolean) -> Unit,
) {
    var saveCurrentFirst by remember(defaultSaveCurrent) { mutableStateOf(defaultSaveCurrent) }
    var resetTeamsAndConfig by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.SurfaceCard,
        titleContentColor = StudioColors.TextPrimary,
        textContentColor = StudioColors.TextSecondary,
        title = { Text("Nouveau match", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Match actuel : $summary",
                    color = StudioColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Le score (0 - 0), le chronomètre, la période, les événements et le tampon replay seront réinitialisés.",
                    color = StudioColors.TextSecondary,
                    fontSize = 12.sp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Sauvegarder le match dans l'historique",
                        color = StudioColors.TextPrimary,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = saveCurrentFirst,
                        onCheckedChange = { saveCurrentFirst = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = StudioColors.Success,
                        ),
                        modifier = Modifier.testTag("new_match_save_switch"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Réinitialiser équipes & infos du match",
                        color = StudioColors.TextPrimary,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = resetTeamsAndConfig,
                        onCheckedChange = { resetTeamsAndConfig = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = StudioColors.VioletStart,
                        ),
                        modifier = Modifier.testTag("new_match_reset_teams_switch"),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(saveCurrentFirst, resetTeamsAndConfig) },
                modifier = Modifier.testTag("new_match_confirm_button"),
            ) {
                Text("Nouveau match", color = StudioColors.Success, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("new_match_cancel_button"),
            ) {
                Text("Annuler", color = StudioColors.TextSecondary)
            }
        },
    )
}
