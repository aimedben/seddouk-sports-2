package com.vivid.feature.streaming.match

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vivid.feature.streaming.StreamingEngine
import com.vivid.feature.streaming.storage.AssetKind
import com.vivid.feature.streaming.storage.AssetRepository
import com.vivid.feature.streaming.storage.BackupIntegrityReport
import com.vivid.feature.streaming.storage.BackupManager
import com.vivid.feature.streaming.storage.ImportMode
import com.vivid.feature.streaming.storage.RestoreResult
import com.vivid.feature.streaming.storage.StorageFolder
import com.vivid.feature.streaming.storage.StorageSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

/**
 * Single source of truth for the entire Sports Live Studio Match Control Center,
 * scoreboard editor, animated broadcast graphics, rolling instant replay buffer,
 * full-screen stinger transitions, dual-monitor PiP swap, and SeddoukSports storage.
 */
@HiltViewModel
class MatchViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val matchRepository: MatchRepository,
    val assetRepository: AssetRepository,
    val backupManager: BackupManager,
    val overlayController: BroadcastOverlayController,
    private val streamingEngine: StreamingEngine,
) : ViewModel() {

    private val _state = MutableStateFlow(matchRepository.loadState())
    val state: StateFlow<MatchState> = _state.asStateFlow()

    val storageSummary: StateFlow<StorageSummary> = assetRepository.summary

    private val _notice = MutableStateFlow<Pair<String, Boolean>?>(null)
    val notice: StateFlow<Pair<String, Boolean>?> = _notice.asStateFlow()

    private val _integrityReport = MutableStateFlow<BackupIntegrityReport?>(null)
    val integrityReport: StateFlow<BackupIntegrityReport?> = _integrityReport.asStateFlow()

    private var clockAnchorElapsedMs: Long = 0L
    private var clockAnchorBaseSeconds: Long = 0L
    private var lastScoringEventAtMs: Long = 0L
    private var clockJob: Job? = null
    private var replayPollJob: Job? = null
    private var graphicExpiryJob: Job? = null
    private var persistJob: Job? = null

    @Volatile private var powerIsLive: Boolean = false
    @Volatile private var powerIsReplayVisible: Boolean = false
    @Volatile private var powerIsForeground: Boolean = true

    init {
        val initial = _state.value
        overlayController.setEcoMode(initial.batterySaverEnabled)
        overlayController.setBufferCaptureEnabled(initial.standbyReplayCaptureEnabled)
        overlayController.bindSceneWidgetSink(streamingEngine::publishSceneWidget)
        streamingEngine.attachBroadcastOverlayFilter {
            overlayController.createFilterRender()
        }
        overlayController.publishState(initial)
        applyPowerPolicy()
        viewModelScope.launch {
            overlayController.monitorSwapped.collect { swapped ->
                _state.update { s ->
                    if (s.replay.monitorSwapped == swapped) s
                    else s.copy(replay = s.replay.copy(monitorSwapped = swapped))
                }
            }
        }
    }

    override fun onCleared() {
        clockJob?.cancel()
        replayPollJob?.cancel()
        graphicExpiryJob?.cancel()
        persistJob?.cancel()
        super.onCleared()
    }

    fun dismissNotice() {
        _notice.value = null
    }

    fun dismissIntegrityReport() {
        _integrityReport.value = null
    }

    private fun showNotice(message: String, isError: Boolean = false) {
        _notice.value = message to isError
    }

    private fun updateAndPersist(
        persist: Boolean = true,
        immediatePersist: Boolean = false,
        transform: (MatchState) -> MatchState,
    ) {
        _state.update(transform)
        val current = _state.value
        overlayController.publishState(current)
        if (persist) {
            if (immediatePersist) {
                persistJob?.cancel()
                viewModelScope.launch(Dispatchers.IO) {
                    matchRepository.persistState(current, triggerAutoBackup = !current.batterySaverEnabled)
                }
            } else {
                scheduleDebouncedPersist(current)
            }
        }
    }

    private fun scheduleDebouncedPersist(snapshot: MatchState) {
        persistJob?.cancel()
        persistJob = viewModelScope.launch(Dispatchers.IO) {
            delay(800L)
            matchRepository.persistState(snapshot, triggerAutoBackup = !snapshot.batterySaverEnabled)
        }
    }

    // --- BATTERY & POWER POLICY ---

    fun setBatterySaverEnabled(enabled: Boolean) {
        overlayController.setEcoMode(enabled)
        updateAndPersist(immediatePersist = true) { it.copy(batterySaverEnabled = enabled) }
        applyPowerPolicy()
        showNotice(
            if (enabled) "Mode éco batterie activé" else "Mode qualité maximale activé",
        )
    }

    fun setStandbyReplayCaptureEnabled(enabled: Boolean) {
        updateAndPersist(immediatePersist = true) { it.copy(standbyReplayCaptureEnabled = enabled) }
        applyPowerPolicy()
        showNotice(
            if (enabled) "Capture replay en veille activée" else "Capture replay en veille coupée (éco batterie)",
        )
    }

    fun syncPowerPolicy(
        isLive: Boolean,
        isReplayPanelVisible: Boolean,
        isForeground: Boolean,
    ) {
        if (powerIsLive == isLive &&
            powerIsReplayVisible == isReplayPanelVisible &&
            powerIsForeground == isForeground
        ) {
            return
        }
        powerIsLive = isLive
        powerIsReplayVisible = isReplayPanelVisible
        powerIsForeground = isForeground
        applyPowerPolicy()
    }

    private fun applyPowerPolicy() {
        val current = _state.value
        overlayController.setEcoMode(current.batterySaverEnabled)
        val shouldCapture = current.replay.isPlayingReplay ||
            current.replay.isStingerActive ||
            (isCaptureAllowed() && (powerIsLive || (powerIsForeground && (current.standbyReplayCaptureEnabled || powerIsReplayVisible))))
        overlayController.setBufferCaptureEnabled(shouldCapture)

        if (shouldCapture || current.replay.isPlayingReplay || current.replay.isStingerActive) {
            if (replayPollJob?.isActive != true) {
                startReplayBufferMonitor()
            }
        } else {
            replayPollJob?.cancel()
            replayPollJob = null
            if (current.replay.isCapturingBuffer) {
                _state.update { s ->
                    s.copy(replay = s.replay.copy(isCapturingBuffer = false))
                }
            }
        }

        // Pause/resume UI clock ticks cleanly when app goes to background while idle
        if (current.clock.isRunning && (powerIsForeground || powerIsLive)) {
            if (clockJob?.isActive != true) startClockTicker()
        } else if (!powerIsForeground && !powerIsLive) {
            clockJob?.cancel()
            clockJob = null
        }
    }

    private fun isCaptureAllowed(): Boolean = powerIsForeground || powerIsLive

    // --- NEW MATCH RESET ---

    fun startNewMatch(
        saveCurrentFirst: Boolean = true,
        resetTeamsAndConfig: Boolean = true,
    ) {
        val current = _state.value
        val hasData = current.events.isNotEmpty() || current.clock.elapsedSeconds > 0L
        val archived = if (saveCurrentFirst && hasData) {
            matchRepository.saveMatchRecord(current)
        } else {
            null
        }

        clockJob?.cancel()
        clockJob = null
        graphicExpiryJob?.cancel()
        graphicExpiryJob = null
        overlayController.cancelStinger()
        overlayController.replayBuffer.returnToLive()
        overlayController.replayBuffer.clear()
        overlayController.setMonitorSwapped(false)
        clockAnchorBaseSeconds = 0L
        clockAnchorElapsedMs = SystemClock.elapsedRealtime()

        val nowMs = System.currentTimeMillis()
        val today = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(Date(nowMs))
        val sport = current.config.sport
        val defaults = MatchState()
        val nextConfig = if (resetTeamsAndConfig) {
            defaults.config.copy(
                matchId = "match_$nowMs",
                dateIso = today,
                sport = sport,
                title = when {
                    sport.isRace -> "${sport.labelFr} en direct"
                    sport.isMartialArt -> "Combat ${sport.labelFr}"
                    else -> "Match en direct"
                },
                halfDurationMinutes = sport.defaultPeriodDurationMinutes,
                periodCount = sport.defaultPeriodCount,
                halfTimeDurationMinutes = sport.defaultBreakMinutes,
                raceDistanceKm = if (sport.isRace) sport.defaultRaceDistanceKm else current.config.raceDistanceKm,
            )
        } else {
            current.config.copy(
                matchId = "match_$nowMs",
                dateIso = today,
            )
        }

        val nextHome = if (resetTeamsAndConfig) {
            defaults.homeTeam.copy(
                name = sport.homeDefaultName,
                abbreviation = sport.homeDefaultAbbr,
                primaryColorHex = sport.homeDefaultColorHex,
                sport = sport,
            )
        } else {
            current.homeTeam
        }
        val nextAway = if (resetTeamsAndConfig) {
            defaults.awayTeam.copy(
                name = sport.awayDefaultName,
                abbreviation = sport.awayDefaultAbbr,
                primaryColorHex = sport.awayDefaultColorHex,
                sport = sport,
            )
        } else {
            current.awayTeam
        }

        if (resetTeamsAndConfig) {
            overlayController.onTeamsChanged()
        }

        val updatedSavedMatches = if (archived != null) {
            matchRepository.loadSavedMatches()
        } else {
            current.savedMatches
        }

        updateAndPersist(immediatePersist = true) { s ->
            s.copy(
                config = nextConfig,
                homeTeam = nextHome,
                awayTeam = nextAway,
                clock = MatchClockState(),
                events = emptyList(),
                undoStack = emptyList(),
                redoStack = emptyList(),
                activeGraphic = null,
                race = RaceLiveState(),
                replay = s.replay.copy(
                    bufferReadySeconds = 0f,
                    isPlayingReplay = false,
                    playbackProgress = 0f,
                    eventTitle = sport.defaultReplayTitle,
                    lastSavedClipPath = null,
                    statusMessage = null,
                    stingerPhase = StingerPhase.NONE,
                    stingerProgress = 0f,
                    monitorSwapped = false,
                ),
                savedMatches = updatedSavedMatches,
            )
        }
        applyPowerPolicy()
        showNotice(
            if (archived != null) {
                "Match archivé (${archived.homeScore}-${archived.awayScore}) • Nouveau match prêt"
            } else {
                "Nouveau match prêt (0 - 0)"
            },
        )
    }

    // --- MATCH & TEAM SETUP ---

    fun updateMatchConfig(config: MatchConfig) {
        updateAndPersist { it.copy(config = config) }
    }

    fun selectSport(sport: SportType) {
        val current = _state.value
        val previousSport = current.config.sport
        if (previousSport == sport) return

        val shouldUpdateHome = current.homeTeam.name == previousSport.homeDefaultName ||
            current.homeTeam.abbreviation == previousSport.homeDefaultAbbr
        val shouldUpdateAway = current.awayTeam.name == previousSport.awayDefaultName ||
            current.awayTeam.abbreviation == previousSport.awayDefaultAbbr

        val nextHome = if (shouldUpdateHome) {
            current.homeTeam.copy(
                name = sport.homeDefaultName,
                abbreviation = sport.homeDefaultAbbr,
                primaryColorHex = sport.homeDefaultColorHex,
                sport = sport,
            )
        } else {
            current.homeTeam.copy(sport = sport)
        }
        val nextAway = if (shouldUpdateAway) {
            current.awayTeam.copy(
                name = sport.awayDefaultName,
                abbreviation = sport.awayDefaultAbbr,
                primaryColorHex = sport.awayDefaultColorHex,
                sport = sport,
            )
        } else {
            current.awayTeam.copy(sport = sport)
        }

        val nextTitle = when {
            current.config.title.isBlank() ||
                current.config.title == "Match en direct" ||
                current.config.title.startsWith("Combat ") ||
                current.config.title.endsWith(" en direct") -> when {
                sport.isRace -> "${sport.labelFr} en direct"
                sport.isMartialArt -> "Combat ${sport.labelFr}"
                else -> "Match en direct"
            }
            else -> current.config.title
        }

        overlayController.onTeamsChanged()
        updateAndPersist(immediatePersist = true) { s ->
            s.copy(
                config = s.config.copy(
                    sport = sport,
                    title = nextTitle,
                    halfDurationMinutes = sport.defaultPeriodDurationMinutes,
                    periodCount = sport.defaultPeriodCount,
                    halfTimeDurationMinutes = sport.defaultBreakMinutes,
                    raceDistanceKm = if (sport.isRace) sport.defaultRaceDistanceKm else s.config.raceDistanceKm,
                ),
                homeTeam = nextHome,
                awayTeam = nextAway,
                clock = s.clock.copy(period = MatchPeriod.NOT_STARTED),
                replay = s.replay.copy(eventTitle = sport.defaultReplayTitle),
                scoreboardConfig = s.scoreboardConfig.copy(accentColorHex = sport.accentHex),
            )
        }
        val categoryNote = if (sport.isMartialArt) " (${sport.categoryLabelFr})" else ""
        showNotice("Sport sélectionné : ${sport.labelFr}$categoryNote")
    }

    fun updateRaceState(transform: (RaceLiveState) -> RaceLiveState) {
        updateAndPersist { s -> s.copy(race = transform(s.race)) }
    }

    fun advanceRaceKm(deltaKm: Float) {
        val maxKm = _state.value.config.raceDistanceKm.coerceAtLeast(1f)
        val nextKm = (_state.value.race.currentKm + deltaKm).coerceIn(0f, maxKm)
        updateAndPersist { s -> s.copy(race = s.race.copy(currentKm = nextKm)) }
    }

    fun setRaceKm(km: Float) {
        val maxKm = _state.value.config.raceDistanceKm.coerceAtLeast(1f)
        updateAndPersist { s -> s.copy(race = s.race.copy(currentKm = km.coerceIn(0f, maxKm))) }
    }

    fun updateHomeTeam(team: Team) {
        overlayController.onTeamsChanged()
        updateAndPersist { it.copy(homeTeam = team) }
    }

    fun updateAwayTeam(team: Team) {
        overlayController.onTeamsChanged()
        updateAndPersist { it.copy(awayTeam = team) }
    }

    fun importTeamLogo(side: TeamSide, uri: Uri) {
        viewModelScope.launch {
            val result = assetRepository.importFromUri(uri, StorageFolder.TEAMS, AssetKind.TEAM_LOGO)
            result.onSuccess { asset ->
                val resolvedPath = assetRepository.resolveFile(asset.relativePath)?.absolutePath
                overlayController.onTeamsChanged()
                updateAndPersist { s ->
                    if (side == TeamSide.HOME) {
                        s.copy(homeTeam = s.homeTeam.copy(logoAssetId = asset.id, logoPath = resolvedPath))
                    } else {
                        s.copy(awayTeam = s.awayTeam.copy(logoAssetId = asset.id, logoPath = resolvedPath))
                    }
                }
                showNotice("Logo importé : ${asset.fileName}")
            }.onFailure { err ->
                showNotice(err.message ?: "Échec de l'import du logo", isError = true)
            }
        }
    }

    // --- SAVED TEAMS LIBRARY ---

    fun saveTeamToLibrary(team: Team) {
        val cleanName = team.name.trim()
        if (cleanName.isEmpty()) {
            showNotice("Entrez un nom d'équipe avant de sauvegarder.", isError = true)
            return
        }
        val cleanAbbr = team.abbreviation.trim().ifBlank {
            cleanName.take(3)
        }.take(4).uppercase(Locale.FRANCE)
        val normalizedId = team.id.takeIf { it.isNotBlank() && it != "home" && it != "away" }
            ?: "team_${UUID.randomUUID().toString().take(8)}"
        val entry = team.copy(
            id = normalizedId,
            name = cleanName,
            abbreviation = cleanAbbr,
            league = team.league.trim(),
            coach = team.coach.trim(),
            stadium = team.stadium.trim(),
            players = team.players.trim(),
        )
        updateAndPersist(immediatePersist = true) { s ->
            val idx = s.savedTeams.indexOfFirst { it.id == entry.id }
            val updated = if (idx >= 0) {
                s.savedTeams.toMutableList().apply { set(idx, entry) }
            } else {
                listOf(entry) + s.savedTeams
            }
            s.copy(savedTeams = updated)
        }
        showNotice("Équipe sauvegardée : ${entry.name} (${entry.abbreviation})")
    }

    fun saveCurrentTeamToLibrary(side: TeamSide) {
        val source = if (side == TeamSide.HOME) _state.value.homeTeam else _state.value.awayTeam
        val existingByName = _state.value.savedTeams.firstOrNull {
            it.name.equals(source.name.trim(), ignoreCase = true)
        }
        val targetId = existingByName?.id ?: "team_${UUID.randomUUID().toString().take(8)}"
        saveTeamToLibrary(source.copy(id = targetId, sport = _state.value.config.sport))
    }

    fun deleteSavedTeam(teamId: String) {
        val target = _state.value.savedTeams.firstOrNull { it.id == teamId } ?: return
        updateAndPersist(immediatePersist = true) { s ->
            s.copy(savedTeams = s.savedTeams.filterNot { it.id == teamId })
        }
        showNotice("Équipe supprimée : ${target.name}")
    }

    fun applySavedTeam(team: Team, side: TeamSide) {
        if (side == TeamSide.NONE) return
        overlayController.onTeamsChanged()
        val applied = team.copy(id = if (side == TeamSide.HOME) "home" else "away")
        updateAndPersist(immediatePersist = true) { s ->
            if (side == TeamSide.HOME) s.copy(homeTeam = applied) else s.copy(awayTeam = applied)
        }
        showNotice(
            "${team.name} assignée à ${if (side == TeamSide.HOME) "Domicile" else "Extérieur"}",
        )
    }

    fun importSavedTeamLogo(teamId: String, uri: Uri) {
        viewModelScope.launch {
            val result = assetRepository.importFromUri(uri, StorageFolder.TEAMS, AssetKind.TEAM_LOGO)
            result.onSuccess { asset ->
                val resolvedPath = assetRepository.resolveFile(asset.relativePath)?.absolutePath
                updateAndPersist(immediatePersist = true) { s ->
                    s.copy(
                        savedTeams = s.savedTeams.map { team ->
                            if (team.id == teamId) {
                                team.copy(logoAssetId = asset.id, logoPath = resolvedPath)
                            } else {
                                team
                            }
                        },
                    )
                }
                showNotice("Logo enregistré : ${asset.fileName}")
            }.onFailure { err ->
                showNotice(err.message ?: "Échec de l'import du logo", isError = true)
            }
        }
    }

    /** Only the bundled default replay transition is kept. */
    fun availableReplayStingers(current: MatchState = _state.value): List<CustomAnimationEntry> =
        listOf(CustomAnimationEntry.bundledDefault())

    fun resolveStingerEntry(id: String?, current: MatchState = _state.value): CustomAnimationEntry =
        CustomAnimationEntry.bundledDefault()

    fun resolveStingerSource(entry: CustomAnimationEntry): StingerSource =
        StingerTransitionPlayer.defaultBundledSource()

    fun importCustomAnimation(uri: Uri) {
        showNotice("Seule la transition replay par défaut est activée.")
    }

    fun selectReplayStinger(id: String) {
        updateAndPersist { s ->
            s.copy(
                customAnimations = emptyList(),
                replay = s.replay.copy(
                    selectedStingerId = CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_ID,
                    stingerEnabled = true,
                ),
            )
        }
        val label = CustomAnimationEntry.bundledDefault().name
        showNotice("Transition replay sélectionnée : $label")
    }

    fun deleteCustomAnimation(id: String) {
        val current = _state.value
        val target = current.customAnimations.firstOrNull { it.id == id } ?: return
        assetRepository.removeAsset(target.assetId)
        updateAndPersist { s ->
            s.copy(
                customAnimations = emptyList(),
                replay = s.replay.copy(selectedStingerId = CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_ID),
            )
        }
        showNotice("Animation supprimée : ${target.name}")
    }

    fun setReplayStingerEnabled(enabled: Boolean) {
        updateAndPersist { s -> s.copy(replay = s.replay.copy(stingerEnabled = enabled)) }
    }

    fun setStingerAudioEnabled(enabled: Boolean) {
        updateAndPersist { s -> s.copy(replay = s.replay.copy(stingerAudioEnabled = enabled)) }
    }

    fun setStingerCutPoint(fraction: Float) {
        val clamped = fraction.coerceIn(0.35f, 0.80f)
        updateAndPersist { s -> s.copy(replay = s.replay.copy(stingerCutPointFraction = clamped)) }
    }

    fun toggleMonitorSwap() {
        overlayController.toggleMonitorSwap()
    }

    fun setMonitorSwapped(swapped: Boolean) {
        overlayController.setMonitorSwapped(swapped)
    }

    // --- SCOREBOARD EDITOR ---

    fun updateScoreboardConfig(config: ScoreboardConfig) {
        // publishState() pushes the updated overlay bitmap directly without rebuilding the GL chain
        updateAndPersist { it.copy(scoreboardConfig = config) }
    }

    fun toggleScoreboardVisibility() {
        updateAndPersist {
            it.copy(scoreboardConfig = it.scoreboardConfig.copy(visible = !it.scoreboardConfig.visible))
        }
    }

    fun applyScoreboardTemplate(template: ScoreboardTemplate) {
        updateAndPersist {
            it.copy(scoreboardConfig = it.scoreboardConfig.copy(template = template))
        }
    }

    // --- MATCH CLOCK (monotonic, survives screen navigation) ---

    fun startOrResumeClock() {
        val current = _state.value.clock
        if (current.isRunning) return
        val sport = _state.value.config.sport
        val nextPeriod = when (current.period) {
            MatchPeriod.NOT_STARTED -> when {
                sport.isRace -> MatchPeriod.RACE_RUNNING
                sport == SportType.KUNG_FU -> MatchPeriod.ROUND_1
                else -> MatchPeriod.FIRST_HALF
            }
            MatchPeriod.HALF_TIME -> MatchPeriod.SECOND_HALF
            else -> current.period
        }
        clockAnchorBaseSeconds = current.elapsedSeconds
        clockAnchorElapsedMs = SystemClock.elapsedRealtime()
        updateAndPersist(persist = true) {
            it.copy(clock = it.clock.copy(isRunning = true, period = nextPeriod))
        }
        if (current.period == MatchPeriod.NOT_STARTED) {
            val startType = if (sport.isRace) MatchEventType.RACE_START else MatchEventType.MATCH_START
            recordEventInternal(startType, TeamSide.NONE, showGraphic = true)
        } else if (current.period == MatchPeriod.HALF_TIME) {
            recordEventInternal(MatchEventType.SECOND_HALF_START, TeamSide.NONE, showGraphic = true)
        }
        startClockTicker()
    }

    fun pauseClock() {
        clockJob?.cancel()
        clockJob = null
        updateAndPersist(persist = true) {
            it.copy(clock = it.clock.copy(isRunning = false))
        }
    }

    fun startSecondHalf() = setPeriod(MatchPeriod.SECOND_HALF)

    fun goToHalfTime() = setPeriod(MatchPeriod.HALF_TIME)

    fun finishMatch() = setPeriod(MatchPeriod.FULL_TIME)

    fun setPeriod(period: MatchPeriod) {
        val pausedPeriods = setOf(
            MatchPeriod.HALF_TIME,
            MatchPeriod.FULL_TIME,
            MatchPeriod.NOT_STARTED,
            MatchPeriod.BREAK,
            MatchPeriod.RACE_FINISH,
        )
        val running = period !in pausedPeriods
        val halfDurSec = _state.value.config.halfDurationMinutes * 60L
        val adjustedSeconds = when (period) {
            MatchPeriod.NOT_STARTED -> 0L
            MatchPeriod.FIRST_HALF -> if (_state.value.clock.elapsedSeconds > halfDurSec) 0L else _state.value.clock.elapsedSeconds
            MatchPeriod.SECOND_HALF -> maxOf(_state.value.clock.elapsedSeconds, halfDurSec)
            else -> _state.value.clock.elapsedSeconds
        }
        clockAnchorBaseSeconds = adjustedSeconds
        clockAnchorElapsedMs = SystemClock.elapsedRealtime()
        updateAndPersist(persist = true) {
            it.copy(
                clock = it.clock.copy(
                    period = period,
                    elapsedSeconds = adjustedSeconds,
                    isRunning = running,
                ),
            )
        }
        if (running) startClockTicker() else {
            clockJob?.cancel()
            clockJob = null
        }
        when (period) {
            MatchPeriod.HALF_TIME -> recordEventInternal(MatchEventType.HALF_TIME, TeamSide.NONE, showGraphic = true)
            MatchPeriod.SECOND_HALF -> recordEventInternal(MatchEventType.SECOND_HALF_START, TeamSide.NONE, showGraphic = true)
            MatchPeriod.FULL_TIME -> recordEventInternal(MatchEventType.FULL_TIME, TeamSide.NONE, showGraphic = true)
            MatchPeriod.RACE_RUNNING -> recordEventInternal(MatchEventType.RACE_START, TeamSide.NONE, showGraphic = true)
            MatchPeriod.RACE_FINISH -> recordEventInternal(MatchEventType.RACE_FINISH, TeamSide.NONE, showGraphic = true)
            else -> Unit
        }
    }

    fun adjustClockSeconds(deltaSeconds: Long) {
        val current = _state.value.clock
        val next = (current.elapsedSeconds + deltaSeconds).coerceAtLeast(0L)
        clockAnchorBaseSeconds = next
        clockAnchorElapsedMs = SystemClock.elapsedRealtime()
        updateAndPersist(persist = false) {
            it.copy(clock = it.clock.copy(elapsedSeconds = next))
        }
    }

    fun setClockExact(minutes: Int, seconds: Int, addedTimeMinutes: Int) {
        val total = (minutes.coerceAtLeast(0) * 60L) + seconds.coerceIn(0, 59)
        clockAnchorBaseSeconds = total
        clockAnchorElapsedMs = SystemClock.elapsedRealtime()
        updateAndPersist(persist = false) {
            it.copy(
                clock = it.clock.copy(
                    elapsedSeconds = total,
                    addedTimeMinutes = addedTimeMinutes.coerceIn(0, 20),
                ),
            )
        }
    }

    fun resetClock() {
        clockJob?.cancel()
        clockJob = null
        clockAnchorBaseSeconds = 0L
        clockAnchorElapsedMs = SystemClock.elapsedRealtime()
        updateAndPersist(persist = false) {
            it.copy(clock = MatchClockState())
        }
    }

    private fun startClockTicker() {
        clockJob?.cancel()
        clockJob = viewModelScope.launch {
            while (isActive && _state.value.clock.isRunning && (powerIsForeground || powerIsLive)) {
                val elapsedMs = (SystemClock.elapsedRealtime() - clockAnchorElapsedMs).coerceAtLeast(0L)
                val deltaSec = elapsedMs / 1000L
                val nextSeconds = clockAnchorBaseSeconds + deltaSec
                if (nextSeconds != _state.value.clock.elapsedSeconds) {
                    _state.update { s -> s.copy(clock = s.clock.copy(elapsedSeconds = nextSeconds)) }
                    val updated = _state.value
                    if (updated.scoreboardConfig.visible && updated.scoreboardConfig.showClock) {
                        overlayController.publishState(updated)
                    }
                }
                val delayToNextSec = (1_000L - (elapsedMs % 1_000L)).coerceIn(100L, 1_000L)
                delay(delayToNextSec)
            }
        }
    }

    // --- MATCH EVENTS (Undo / Redo / Cancel Goal / Score Sync) ---

    fun recordEvent(
        type: MatchEventType,
        teamSide: TeamSide = type.defaultSide,
        playerName: String? = null,
        shirtNumber: String? = null,
        note: String? = null,
    ) {
        val current = _state.value
        val isLifecycleEvent = type == MatchEventType.MATCH_START ||
            type == MatchEventType.RACE_START ||
            type == MatchEventType.INSTANT_REPLAY ||
            type == MatchEventType.HALF_TIME ||
            type == MatchEventType.SECOND_HALF_START ||
            type == MatchEventType.FULL_TIME ||
            type == MatchEventType.RACE_FINISH
        if (!isLifecycleEvent) {
            if (!current.isMatchStarted) {
                showNotice("Démarrez d'abord le match pour enregistrer cet événement.", isError = true)
                return
            }
            if (current.isMatchFinished) {
                showNotice("Match terminé : les modifications sont verrouillées.", isError = true)
                return
            }
            if (current.isHalfTime) {
                showNotice("Mi-temps : lancez la 2ème mi-temps pour enregistrer un événement.", isError = true)
                return
            }
        }
        if (type.isScoringEvent) {
            val nowMs = SystemClock.elapsedRealtime()
            if (nowMs - lastScoringEventAtMs in 1..600L) {
                return
            }
            lastScoringEventAtMs = nowMs
        }
        recordEventInternal(
            type = type,
            teamSide = teamSide,
            playerName = playerName,
            shirtNumber = shirtNumber,
            note = note,
            showGraphic = true,
        )
    }

    private fun recordEventInternal(
        type: MatchEventType,
        teamSide: TeamSide,
        playerName: String? = null,
        shirtNumber: String? = null,
        note: String? = null,
        showGraphic: Boolean,
    ) {
        val current = _state.value
        val minute = current.clock.minutes + 1
        val eventId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val event = MatchEvent(
            id = eventId,
            type = type,
            teamSide = teamSide,
            matchMinute = minute,
            stoppageMinute = current.clock.addedTimeMinutes,
            playerName = playerName?.trim()?.takeIf { it.isNotEmpty() },
            shirtNumber = shirtNumber?.trim()?.takeIf { it.isNotEmpty() },
            note = note?.trim()?.takeIf { it.isNotEmpty() },
            timestampMs = now,
        )
        updateAndPersist { s ->
            s.copy(
                events = s.events + event,
                undoStack = (s.undoStack + listOf(s.events)).takeLast(30),
                redoStack = emptyList(),
            )
        }
        if (showGraphic) {
            val teamLabel = when (teamSide) {
                TeamSide.HOME -> _state.value.homeTeam.name
                TeamSide.AWAY -> _state.value.awayTeam.name
                TeamSide.NONE -> ""
            }
            val sub = listOfNotNull(
                teamLabel.takeIf { it.isNotBlank() },
                event.formatPlayer(),
                event.formatMinute(),
            ).joinToString(" • ")
            triggerGraphic(type, title = type.bannerTitle, subtitle = sub, teamSide = teamSide)
        }
    }

    /** Cancels the most recent uncancelled goal/point without ever incrementing the score. */
    fun cancelLastGoal(teamSide: TeamSide? = null) {
        val current = _state.value
        val sport = current.config.sport
        val lastGoal = current.events.lastOrNull { ev ->
            !ev.isCancelled &&
                ev.type.isScoringEvent &&
                (teamSide == null || ev.teamSide == teamSide)
        }
        if (lastGoal == null) {
            showNotice(
                if (sport.isMartialArt) "Aucun point récent à annuler." else "Aucun but récent à annuler.",
                isError = true,
            )
            return
        }
        val cancelTitle = if (sport.isMartialArt) "POINT ANNULÉ" else "BUT ANNULÉ"
        val cancelEvent = MatchEvent(
            id = UUID.randomUUID().toString(),
            type = MatchEventType.CANCEL_GOAL,
            teamSide = lastGoal.teamSide,
            matchMinute = current.clock.minutes + 1,
            stoppageMinute = current.clock.addedTimeMinutes,
            note = "Annulation : ${lastGoal.type.labelFr} (${lastGoal.formatMinute()})",
            timestampMs = System.currentTimeMillis(),
            cancelledEventId = lastGoal.id,
        )
        updateAndPersist { s ->
            val updated = s.events.map { ev ->
                if (ev.id == lastGoal.id) ev.copy(isCancelled = true) else ev
            } + cancelEvent
            s.copy(
                events = updated,
                undoStack = (s.undoStack + listOf(s.events)).takeLast(30),
                redoStack = emptyList(),
            )
        }
        triggerGraphic(
            MatchEventType.CANCEL_GOAL,
            title = cancelTitle,
            subtitle = "Score mis à jour : ${_state.value.homeScore} - ${_state.value.awayScore}",
            teamSide = lastGoal.teamSide,
        )
    }

    /** Deterministic score adjustment backed by real sport scoring / cancel events. */
    fun adjustScore(teamSide: TeamSide, delta: Int) {
        if (teamSide == TeamSide.NONE || delta == 0) return
        val sport = _state.value.config.sport
        if (delta > 0) {
            repeat(delta.coerceAtMost(5)) {
                val type = MatchEventType.primaryScoreEvent(sport, teamSide)
                recordEventInternal(type, teamSide, note = "Correction score", showGraphic = false)
            }
            showNotice("Score corrigé : ${_state.value.homeScore} - ${_state.value.awayScore}")
        } else {
            repeat((-delta).coerceAtMost(5)) {
                cancelLastGoal(teamSide)
            }
        }
    }

    fun deleteEvent(eventId: String) {
        updateAndPersist { s ->
            val remaining = s.events.filterNot { it.id == eventId }
            s.copy(
                events = remaining,
                undoStack = (s.undoStack + listOf(s.events)).takeLast(30),
                redoStack = emptyList(),
            )
        }
    }

    fun updateEventDetails(eventId: String, playerName: String?, shirtNumber: String?, note: String?) {
        updateAndPersist { s ->
            s.copy(
                events = s.events.map { ev ->
                    if (ev.id == eventId) {
                        ev.copy(
                            playerName = playerName?.trim()?.takeIf { it.isNotEmpty() },
                            shirtNumber = shirtNumber?.trim()?.takeIf { it.isNotEmpty() },
                            note = note?.trim()?.takeIf { it.isNotEmpty() },
                        )
                    } else {
                        ev
                    }
                },
                undoStack = (s.undoStack + listOf(s.events)).takeLast(30),
                redoStack = emptyList(),
            )
        }
    }

    fun undoLastEvent() {
        val current = _state.value
        val previous = current.undoStack.lastOrNull() ?: return
        updateAndPersist { s ->
            s.copy(
                events = previous,
                undoStack = s.undoStack.dropLast(1),
                redoStack = (s.redoStack + listOf(s.events)).takeLast(30),
            )
        }
        showNotice("Dernier événement annulé")
    }

    fun redoLastEvent() {
        val current = _state.value
        val next = current.redoStack.lastOrNull() ?: return
        updateAndPersist { s ->
            s.copy(
                events = next,
                redoStack = s.redoStack.dropLast(1),
                undoStack = (s.undoStack + listOf(s.events)).takeLast(30),
            )
        }
        showNotice("Événement rétabli")
    }

    // --- ANIMATED BROADCAST GRAPHICS (never modify score!) ---

    fun setGraphicDurationMs(durationMs: Long) {
        updateAndPersist { it.copy(graphicDurationMs = durationMs.coerceIn(1_500L, 12_000L)) }
    }

    fun setGraphicStyle(style: GraphicAnimationStyle) {
        updateAndPersist { it.copy(graphicStyle = style) }
    }

    fun triggerGraphic(
        type: MatchEventType,
        title: String = type.bannerTitle,
        subtitle: String = "",
        teamSide: TeamSide = TeamSide.NONE,
        durationMs: Long = _state.value.graphicDurationMs,
        style: GraphicAnimationStyle = _state.value.graphicStyle,
    ) {
        val overlay = ActiveGraphicOverlay(
            id = UUID.randomUUID().toString(),
            type = type,
            title = title,
            subtitle = subtitle,
            accentColorHex = type.accentHex,
            style = style,
            startedAtMs = System.currentTimeMillis(),
            durationMs = durationMs,
            teamSide = teamSide,
        )
        _state.update { it.copy(activeGraphic = overlay) }
        overlayController.publishState(_state.value)
        streamingEngine.refreshBroadcastOverlay()

        graphicExpiryJob?.cancel()
        graphicExpiryJob = viewModelScope.launch {
            val startAt = overlay.startedAtMs
            val dur = overlay.durationMs.coerceAtLeast(300L)
            val enterEndAt = startAt + (dur * 0.16f).toLong()
            val exitStartAt = startAt + (dur * 0.82f).toLong()
            val endAt = startAt + dur

            while (isActive) {
                val now = System.currentTimeMillis()
                overlayController.publishState(_state.value, now)
                if (now >= endAt) {
                    _state.update { s -> if (s.activeGraphic?.id == overlay.id) s.copy(activeGraphic = null) else s }
                    overlayController.publishState(_state.value, now)
                    break
                }
                val nextDelay = when {
                    now < enterEndAt -> 55L
                    now < exitStartAt -> (exitStartAt - now).coerceAtLeast(55L)
                    else -> 55L
                }
                delay(nextDelay)
            }
        }
    }

    fun hideActiveGraphic() {
        graphicExpiryJob?.cancel()
        _state.update { it.copy(activeGraphic = null) }
        overlayController.publishState(_state.value)
    }

    // --- INSTANT REPLAY (continuous rolling buffer, camera & stream stay live) ---

    fun selectReplayDuration(option: ReplayDurationOption) {
        setReplayDurationSeconds(option.seconds)
    }

    fun stepReplayDurationDown() {
        val next = ReplayDurationOption.stepDown(_state.value.replay.effectiveDurationSeconds)
        setReplayDurationSeconds(next.seconds)
    }

    fun stepReplayDurationUp() {
        val next = ReplayDurationOption.stepUp(_state.value.replay.effectiveDurationSeconds)
        setReplayDurationSeconds(next.seconds)
    }

    fun setReplayDurationSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(10, RollingReplayBuffer.MAX_BUFFER_SECONDS)
        val nearest = ReplayDurationOption.nearest(clamped)
        val wasPlaying = overlayController.replayBuffer.isPlaying
        _state.update {
            it.copy(
                replay = it.replay.copy(
                    selectedDuration = nearest,
                    selectedDurationSeconds = clamped,
                ),
            )
        }
        if (wasPlaying) {
            val switched = overlayController.replayBuffer.switchWindowDuration(clamped)
            if (switched) {
                overlayController.invalidateReplayFrameCache()
                overlayController.refreshTimelineThumbnails(count = 8)
                val markers = computeTimelineMarkersForActiveSnapshot()
                val (_, elapsedMs, totalMs) = overlayController.replayBuffer.playbackProgressSnapshot()
                _state.update {
                    it.copy(
                        replay = it.replay.copy(
                            isPaused = false,
                            playbackProgress = 0f,
                            playbackElapsedSeconds = (elapsedMs / 1_000L).toInt(),
                            playbackTotalSeconds = ((totalMs + 999L) / 1_000L).toInt(),
                            timelineMarkers = markers,
                            statusMessage = "Replay ${clamped} s (${it.replay.selectedSpeed.label})",
                        ),
                    )
                }
            }
        }
    }

    fun selectReplaySpeed(option: ReplaySpeedOption) {
        overlayController.replayBuffer.setPlaybackSpeed(option.factor)
        _state.update {
            it.copy(
                replay = it.replay.copy(
                    selectedSpeed = option,
                    statusMessage = if (it.replay.isPlayingReplay) {
                        "Replay ${it.replay.effectiveDurationSeconds} s (${option.label})"
                    } else {
                        it.replay.statusMessage
                    },
                ),
            )
        }
    }

    fun toggleReplayPause() {
        val paused = overlayController.replayBuffer.togglePause()
        val (progress, elapsedMs, totalMs) = overlayController.replayBuffer.playbackProgressSnapshot()
        _state.update {
            it.copy(
                replay = it.replay.copy(
                    isPaused = paused,
                    playbackProgress = progress,
                    playbackElapsedSeconds = (elapsedMs / 1_000L).toInt(),
                    playbackTotalSeconds = ((totalMs + 999L) / 1_000L).toInt(),
                ),
            )
        }
    }

    fun seekReplayTo(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        overlayController.replayBuffer.seekToProgress(clamped)
        overlayController.invalidateReplayFrameCache()
        val (progress, elapsedMs, totalMs) = overlayController.replayBuffer.playbackProgressSnapshot()
        _state.update {
            it.copy(
                replay = it.replay.copy(
                    playbackProgress = progress,
                    playbackElapsedSeconds = (elapsedMs / 1_000L).toInt(),
                    playbackTotalSeconds = ((totalMs + 999L) / 1_000L).toInt(),
                ),
            )
        }
    }

    fun skipReplayBy(deltaSeconds: Int) {
        overlayController.replayBuffer.skipBySeconds(deltaSeconds)
        overlayController.invalidateReplayFrameCache()
        val (progress, elapsedMs, totalMs) = overlayController.replayBuffer.playbackProgressSnapshot()
        _state.update {
            it.copy(
                replay = it.replay.copy(
                    playbackProgress = progress,
                    playbackElapsedSeconds = (elapsedMs / 1_000L).toInt(),
                    playbackTotalSeconds = ((totalMs + 999L) / 1_000L).toInt(),
                ),
            )
        }
    }

    fun restartReplay() {
        overlayController.replayBuffer.restartFromBeginning()
        overlayController.invalidateReplayFrameCache()
        val (progress, elapsedMs, totalMs) = overlayController.replayBuffer.playbackProgressSnapshot()
        _state.update {
            it.copy(
                replay = it.replay.copy(
                    currentLoop = 1,
                    playbackProgress = progress,
                    playbackElapsedSeconds = (elapsedMs / 1_000L).toInt(),
                    playbackTotalSeconds = ((totalMs + 999L) / 1_000L).toInt(),
                ),
            )
        }
    }

    fun selectReplayRepeatCount(count: Int) {
        val clamped = count.coerceIn(1, ReplayUiState.MAX_REPLAY_REPEAT_COUNT)
        updateAndPersist { it.copy(replay = it.replay.copy(repeatCount = clamped)) }
    }

    fun setReplayEventTitle(title: String) {
        _state.update { it.copy(replay = it.replay.copy(eventTitle = title.take(24))) }
    }

    private fun computeTimelineMarkersForActiveSnapshot(): List<ReplayTimelineMarker> {
        val bounds = overlayController.replayBuffer.activeSnapshotBoundsMs() ?: return emptyList()
        val (startTs, endTs) = bounds
        val span = (endTs - startTs).coerceAtLeast(1L).toFloat()
        val interesting = setOf(
            MatchEventType.GOAL_HOME,
            MatchEventType.GOAL_AWAY,
            MatchEventType.YELLOW_CARD,
            MatchEventType.RED_CARD,
            MatchEventType.BLUE_CARD,
            MatchEventType.CORNER,
            MatchEventType.PENALTY,
            MatchEventType.SUBSTITUTION,
        )
        return _state.value.events
            .filter { !it.isCancelled && it.type in interesting && it.timestampMs in startTs..endTs }
            .map { ev ->
                ReplayTimelineMarker(
                    eventId = ev.id,
                    type = ev.type,
                    label = ev.type.labelFr,
                    fraction = ((ev.timestampMs - startTs).toFloat() / span).coerceIn(0f, 1f),
                    minuteLabel = ev.formatMinute(),
                    accentHex = ev.type.accentHex,
                )
            }
    }

    /** Extends the active replay lookback window deeper by [extraSeconds] (default +5s: 15→20→25…). */
    fun extendReplayLookbackBy(extraSeconds: Int = 5) {
        val current = _state.value.replay
        if (current.stingerPhase != StingerPhase.NONE) return
        if (!current.isPlayingReplay) {
            startInstantReplay(null)
            return
        }
        val nextSeconds = (current.effectiveDurationSeconds + extraSeconds.coerceAtLeast(1))
            .coerceIn(ReplayUiState.DEFAULT_REPLAY_SECONDS, RollingReplayBuffer.MAX_BUFFER_SECONDS)
        if (nextSeconds == current.effectiveDurationSeconds) {
            showNotice("Durée maximale atteinte (${RollingReplayBuffer.MAX_BUFFER_SECONDS} s).", isError = false)
            return
        }
        val nearest = ReplayDurationOption.nearest(nextSeconds)
        val switched = overlayController.replayBuffer.switchWindowDuration(nextSeconds)
        if (!switched) {
            showNotice("Tampon insuffisant pour remonter plus loin.", isError = true)
            return
        }
        overlayController.invalidateReplayFrameCache()
        overlayController.refreshTimelineThumbnails(count = 8)
        val markers = computeTimelineMarkersForActiveSnapshot()
        val (progress, elapsedMs, totalMs) = overlayController.replayBuffer.playbackProgressSnapshot()
        _state.update {
            it.copy(
                replay = it.replay.copy(
                    selectedDuration = nearest,
                    selectedDurationSeconds = nextSeconds,
                    isPaused = false,
                    playbackProgress = progress,
                    playbackElapsedSeconds = (elapsedMs / 1_000L).toInt(),
                    playbackTotalSeconds = ((totalMs + 999L) / 1_000L).toInt(),
                    timelineMarkers = markers,
                    statusMessage = "Replay -${nextSeconds} s (${it.replay.selectedSpeed.label})",
                ),
            )
        }
        overlayController.publishState(_state.value)
    }

    fun startInstantReplay(overrideDuration: ReplayDurationOption? = null) {
        val currentState = _state.value
        val current = currentState.replay
        if (current.stingerPhase != StingerPhase.NONE) return
        // Second click while already in Replay extends lookback by another 5s (15→20→25…)
        if (current.isPlayingReplay && overrideDuration == null) {
            extendReplayLookbackBy(5)
            return
        }
        val targetSeconds = (overrideDuration?.seconds ?: current.effectiveDurationSeconds)
            .coerceIn(10, RollingReplayBuffer.MAX_BUFFER_SECONDS)
        val dur = ReplayDurationOption.nearest(targetSeconds)
        val speed = current.selectedSpeed
        val repeats = current.repeatCount.coerceIn(1, ReplayUiState.MAX_REPLAY_REPEAT_COUNT)

        // Snapshot immediately at click time preserving the chosen duration (10s..120s) & speed
        // while the camera continues capturing live frames in the background.
        val prepared = overlayController.replayBuffer.prepareSnapshot(
            seconds = targetSeconds,
            speed = speed.factor,
            repeatCount = repeats,
        )
        if (!prepared) {
            showNotice("Tampon replay en cours de remplissage. Réessayez dans quelques secondes.", isError = true)
            _state.update {
                it.copy(
                    replay = it.replay.copy(
                        statusMessage = "Tampon insuffisant (${"%.1f".format(overlayController.replayBuffer.bufferedDurationSeconds())}s)",
                    ),
                )
            }
            return
        }

        val markers = computeTimelineMarkersForActiveSnapshot()
        overlayController.invalidateReplayFrameCache()
        overlayController.refreshTimelineThumbnails(count = 8)

        val stingerEntry = resolveStingerEntry(current.selectedStingerId, currentState)
        val stingerSource = if (current.stingerEnabled && stingerEntry.isVideo) {
            resolveStingerSource(stingerEntry)
        } else {
            null
        }

        if (stingerSource != null) {
            _state.update {
                it.copy(
                    replay = it.replay.copy(
                        selectedDuration = dur,
                        selectedDurationSeconds = targetSeconds,
                        selectedSpeed = speed,
                        isPaused = false,
                        currentLoop = 1,
                        playbackProgress = 0f,
                        timelineMarkers = markers,
                        stingerPhase = StingerPhase.INTRO_TO_REPLAY,
                        stingerProgress = 0f,
                        statusMessage = "Transition replay • ${stingerEntry.name}",
                    ),
                )
            }
            overlayController.publishState(_state.value)
            streamingEngine.refreshBroadcastOverlay()

            overlayController.playStingerTransition(
                context = appContext,
                phase = StingerPhase.INTRO_TO_REPLAY,
                source = stingerSource,
                audioEnabled = current.stingerAudioEnabled,
                cutPointFraction = current.stingerCutPointFraction,
                onCutPoint = {
                    val activated = overlayController.replayBuffer.beginPreparedPlayback()
                    val (_, _, totalMs) = overlayController.replayBuffer.playbackProgressSnapshot()
                    _state.update { s ->
                        s.copy(
                            replay = s.replay.copy(
                                isPlayingReplay = activated,
                                isPaused = false,
                                currentLoop = if (activated) 1 else 0,
                                playbackTotalSeconds = ((totalMs + 999L) / 1_000L).toInt(),
                                timelineMarkers = markers,
                                statusMessage = if (activated) {
                                    "Replay ${targetSeconds} s • 1/$repeats (${speed.label})"
                                } else {
                                    "Direct actif"
                                },
                            ),
                        )
                    }
                    overlayController.publishState(_state.value)
                },
                onProgress = { progress ->
                    _state.update { s -> s.copy(replay = s.replay.copy(stingerProgress = progress)) }
                },
                onFinished = {
                    _state.update { s ->
                        s.copy(
                            replay = s.replay.copy(
                                stingerPhase = StingerPhase.NONE,
                                stingerProgress = 0f,
                            ),
                        )
                    }
                    overlayController.publishState(_state.value)
                },
            )
        } else {
            val activated = overlayController.replayBuffer.beginPreparedPlayback()
            if (!activated) return
            val (_, _, totalMs) = overlayController.replayBuffer.playbackProgressSnapshot()
            _state.update {
                it.copy(
                    replay = it.replay.copy(
                        isPlayingReplay = true,
                        isPaused = false,
                        selectedDuration = dur,
                        selectedDurationSeconds = targetSeconds,
                        selectedSpeed = speed,
                        currentLoop = 1,
                        playbackProgress = 0f,
                        playbackTotalSeconds = ((totalMs + 999L) / 1_000L).toInt(),
                        timelineMarkers = markers,
                        stingerPhase = StingerPhase.NONE,
                        stingerProgress = 0f,
                        statusMessage = "Replay ${targetSeconds} s • 1/$repeats (${speed.label})",
                    ),
                )
            }
            overlayController.publishState(_state.value)
            streamingEngine.refreshBroadcastOverlay()
        }
    }

    fun returnToLive() {
        val currentState = _state.value
        val current = currentState.replay
        if (current.stingerPhase == StingerPhase.OUTRO_TO_LIVE) return

        val stingerEntry = resolveStingerEntry(current.selectedStingerId, currentState)
        val stingerSource = if (current.stingerEnabled && current.isPlayingReplay && stingerEntry.isVideo) {
            resolveStingerSource(stingerEntry)
        } else {
            null
        }

        if (stingerSource != null) {
            _state.update {
                it.copy(
                    replay = it.replay.copy(
                        stingerPhase = StingerPhase.OUTRO_TO_LIVE,
                        stingerProgress = 0f,
                        statusMessage = "Retour au direct…",
                    ),
                )
            }
            overlayController.publishState(_state.value)
            streamingEngine.refreshBroadcastOverlay()

            overlayController.playStingerTransition(
                context = appContext,
                phase = StingerPhase.OUTRO_TO_LIVE,
                source = stingerSource,
                audioEnabled = current.stingerAudioEnabled,
                cutPointFraction = current.stingerCutPointFraction,
                onCutPoint = {
                    overlayController.replayBuffer.returnToLive()
                    overlayController.invalidateReplayFrameCache()
                    overlayController.clearTimelineThumbnails()
                    overlayController.setMonitorSwapped(false)
                    _state.update { s ->
                        s.copy(
                            replay = s.replay.copy(
                                isPlayingReplay = false,
                                isPaused = false,
                                selectedDuration = ReplayDurationOption.S15,
                                selectedDurationSeconds = ReplayUiState.DEFAULT_REPLAY_SECONDS,
                                playbackProgress = 0f,
                                playbackElapsedSeconds = 0,
                                playbackTotalSeconds = 0,
                                timelineMarkers = emptyList(),
                                monitorSwapped = false,
                                statusMessage = "Direct actif",
                            ),
                        )
                    }
                    overlayController.publishState(_state.value)
                },
                onProgress = { progress ->
                    _state.update { s -> s.copy(replay = s.replay.copy(stingerProgress = progress)) }
                },
                onFinished = {
                    _state.update { s ->
                        s.copy(
                            replay = s.replay.copy(
                                stingerPhase = StingerPhase.NONE,
                                stingerProgress = 0f,
                                statusMessage = "Direct actif",
                            ),
                        )
                    }
                    overlayController.publishState(_state.value)
                },
            )
        } else {
            overlayController.cancelStinger()
            overlayController.replayBuffer.returnToLive()
            overlayController.invalidateReplayFrameCache()
            overlayController.clearTimelineThumbnails()
            overlayController.setMonitorSwapped(false)
            _state.update {
                it.copy(
                    replay = it.replay.copy(
                        isPlayingReplay = false,
                        isPaused = false,
                        selectedDuration = ReplayDurationOption.S15,
                        selectedDurationSeconds = ReplayUiState.DEFAULT_REPLAY_SECONDS,
                        playbackProgress = 0f,
                        playbackElapsedSeconds = 0,
                        playbackTotalSeconds = 0,
                        timelineMarkers = emptyList(),
                        stingerPhase = StingerPhase.NONE,
                        stingerProgress = 0f,
                        monitorSwapped = false,
                        statusMessage = "Direct actif",
                    ),
                )
            }
            overlayController.publishState(_state.value)
        }
    }

    fun saveReplayClip() {
        val current = _state.value
        val label = current.replay.eventTitle.ifBlank { "moment" }
        viewModelScope.launch {
            val result = overlayController.replayBuffer.saveClip(
                eventLabel = label,
                seconds = current.replay.selectedDuration.seconds,
            )
            result.onSuccess { file ->
                _state.update { s ->
                    val updatedEvents = if (s.events.isNotEmpty()) {
                        s.events.dropLast(1) + s.events.last().copy(replayClipPath = file.absolutePath)
                    } else {
                        s.events
                    }
                    s.copy(
                        events = updatedEvents,
                        replay = s.replay.copy(
                            lastSavedClipPath = file.absolutePath,
                            statusMessage = "Clip enregistré : ${file.name}",
                        ),
                    )
                }
                matchRepository.persistState(_state.value, triggerAutoBackup = false)
                showNotice("Clip sauvegardé dans SeddoukSports/Recordings/")
            }.onFailure { err ->
                showNotice(err.message ?: "Impossible d'enregistrer le clip", isError = true)
            }
        }
    }

    private fun startReplayBufferMonitor() {
        replayPollJob?.cancel()
        replayPollJob = viewModelScope.launch {
            while (isActive) {
                val buf = overlayController.replayBuffer
                val rawBuffered = buf.bufferedDurationSeconds()
                val buffered = (rawBuffered * 2f).toInt() / 2f
                val playing = buf.isPlaying
                val capturing = overlayController.isBufferCaptureEnabled()
                val current = _state.value.replay
                val prevPlaying = current.isPlayingReplay
                val transitioning = current.stingerPhase != StingerPhase.NONE

                val paused = buf.isPaused
                if (prevPlaying && !playing && !transitioning) {
                    if (current.stingerEnabled) {
                        returnToLive()
                    } else {
                        overlayController.invalidateReplayFrameCache()
                        overlayController.clearTimelineThumbnails()
                        overlayController.setMonitorSwapped(false)
                        _state.update { s ->
                            s.copy(
                                replay = s.replay.copy(
                                    bufferReadySeconds = buffered,
                                    isCapturingBuffer = capturing,
                                    isPlayingReplay = false,
                                    isPaused = false,
                                    selectedDuration = ReplayDurationOption.S15,
                                    selectedDurationSeconds = ReplayUiState.DEFAULT_REPLAY_SECONDS,
                                    playbackProgress = 0f,
                                    playbackElapsedSeconds = 0,
                                    playbackTotalSeconds = 0,
                                    timelineMarkers = emptyList(),
                                    monitorSwapped = false,
                                    statusMessage = "Retour au direct",
                                ),
                            )
                        }
                        overlayController.publishState(_state.value)
                    }
                } else {
                    val effectivePlaying = if (transitioning) current.isPlayingReplay else playing
                    val liveLoop = if (effectivePlaying) buf.activeLoop.coerceAtLeast(1) else 0
                    val (progress, elapsedMs, totalMs) = if (effectivePlaying) {
                        buf.playbackProgressSnapshot()
                    } else {
                        Triple(0f, 0L, 0L)
                    }
                    val elapsedSec = (elapsedMs / 1_000L).toInt()
                    val totalSec = ((totalMs + 999L) / 1_000L).toInt()
                    val loopStatus = if (effectivePlaying && !transitioning) {
                        "Replay ${current.effectiveDurationSeconds} s • $liveLoop/${buf.activeLoopTotal} (${current.selectedSpeed.label})"
                    } else {
                        current.statusMessage
                    }
                    if (buffered != current.bufferReadySeconds ||
                        capturing != current.isCapturingBuffer ||
                        effectivePlaying != current.isPlayingReplay ||
                        paused != current.isPaused ||
                        liveLoop != current.currentLoop ||
                        kotlin.math.abs(progress - current.playbackProgress) >= 0.01f ||
                        elapsedSec != current.playbackElapsedSeconds ||
                        totalSec != current.playbackTotalSeconds
                    ) {
                        _state.update { s ->
                            s.copy(
                                replay = s.replay.copy(
                                    bufferReadySeconds = buffered,
                                    isCapturingBuffer = capturing,
                                    isPlayingReplay = effectivePlaying,
                                    isPaused = paused,
                                    currentLoop = liveLoop,
                                    playbackProgress = progress,
                                    playbackElapsedSeconds = elapsedSec,
                                    playbackTotalSeconds = totalSec,
                                    statusMessage = loopStatus,
                                ),
                            )
                        }
                    }
                }
                if (!capturing && !playing && !transitioning) break
                delay(if (playing && !paused) 120L else if (playing) 250L else 1_000L)
            }
        }
    }

    // --- MATCH HISTORY & SUMMARY ---

    fun saveCurrentMatchToHistory() {
        val record = matchRepository.saveMatchRecord(_state.value)
        _state.update { it.copy(savedMatches = matchRepository.loadSavedMatches()) }
        showNotice("Match enregistré (${record.homeScore} - ${record.awayScore})")
    }

    fun exportMatchSummary(): Pair<String, File> {
        val pair = matchRepository.exportMatchSummaryText(_state.value)
        showNotice("Résumé exporté : ${pair.second.name}")
        return pair
    }

    // --- BACKUP & RESTORE ---

    fun exportFullBackup(destinationUri: Uri? = null) {
        viewModelScope.launch {
            val result = if (destinationUri != null) {
                backupManager.exportBackupToUri(destinationUri)
            } else {
                backupManager.createBackup(includeRecordings = false)
            }
            result.onSuccess { file ->
                showNotice("Sauvegarde créée : ${file.name}")
            }.onFailure { err ->
                showNotice(err.message ?: "Échec de la sauvegarde", isError = true)
            }
        }
    }

    fun checkLatestBackupIntegrity(uri: Uri? = null) {
        viewModelScope.launch {
            val report = when {
                uri != null -> backupManager.verifyBackupUri(uri)
                else -> backupManager.latestBackupFile()?.let { backupManager.verifyBackup(it) }
                    ?: BackupIntegrityReport(
                        valid = false,
                        checkedEntries = 0,
                        message = "Aucune sauvegarde locale trouvée dans SeddoukSports/Backups/.",
                    )
            }
            _integrityReport.value = report
        }
    }

    fun restoreFromBackup(uri: Uri, mode: ImportMode) {
        viewModelScope.launch {
            val result: RestoreResult = backupManager.restoreBackupUri(uri, mode)
            if (result.success) {
                val reloaded = matchRepository.loadState()
                overlayController.onTeamsChanged()
                _state.value = reloaded
                overlayController.publishState(reloaded)
                showNotice(result.message)
            } else {
                showNotice(result.message, isError = true)
            }
        }
    }

    fun restoreLatestLocalBackup(mode: ImportMode) {
        val latest = backupManager.latestBackupFile()
        if (latest == null) {
            showNotice("Aucune sauvegarde locale disponible.", isError = true)
            return
        }
        viewModelScope.launch {
            val result = backupManager.restoreBackup(latest, mode)
            if (result.success) {
                val reloaded = matchRepository.loadState()
                overlayController.onTeamsChanged()
                _state.value = reloaded
                overlayController.publishState(reloaded)
                showNotice(result.message)
            } else {
                showNotice(result.message, isError = true)
            }
        }
    }
}
