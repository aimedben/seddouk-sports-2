package com.vivid.feature.streaming.match

import com.vivid.feature.streaming.storage.AssetKind
import com.vivid.feature.streaming.storage.AssetRepository
import com.vivid.feature.streaming.storage.BackupManager
import com.vivid.feature.streaming.storage.StorageFolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists teams, match config, scoreboard templates, custom animations, and saved
 * match history inside `Documents/SeddoukSports/` and triggers debounced portable
 * ZIP backups whenever configuration/assets change.
 */
@Singleton
class MatchRepository @Inject constructor(
    private val assetRepository: AssetRepository,
    private val backupManager: BackupManager,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val backupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var autoBackupJob: Job? = null

    @Serializable
    private data class PersistedStudioMatchState(
        val config: MatchConfig = MatchConfig(),
        val homeTeam: Team = Team(),
        val awayTeam: Team = Team(id = "away", name = "Visiteurs", abbreviation = "VIS", primaryColorHex = "#1877F2"),
        val scoreboardConfig: ScoreboardConfig = ScoreboardConfig(),
        val events: List<MatchEvent> = emptyList(),
        val graphicDurationMs: Long = 3_800L,
        val graphicStyle: GraphicAnimationStyle = GraphicAnimationStyle.SLIDE,
        val customAnimations: List<CustomAnimationEntry> = emptyList(),
        val replayStingerEnabled: Boolean = true,
        val selectedReplayStingerId: String = CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_ID,
        val stingerCutPointFraction: Float = 0.55f,
        val stingerAudioEnabled: Boolean = false,
        val replayRepeatCount: Int = ReplayUiState.DEFAULT_REPLAY_REPEAT_COUNT,
        val batterySaverEnabled: Boolean = true,
        val standbyReplayCaptureEnabled: Boolean = false,
        val race: RaceLiveState = RaceLiveState(),
        val clock: MatchClockState = MatchClockState(),
    )

    @Volatile
    private var cachedSavedMatchCount: Int = 0

    companion object {
        private const val ACTIVE_MATCH_FILE = "active_match.json"
        private const val HOME_TEAM_FILE = "home_team.json"
        private const val AWAY_TEAM_FILE = "away_team.json"
        private const val SAVED_TEAMS_FILE = "saved_teams.json"
        private const val SCOREBOARD_FILE = "scoreboard_config.json"
        private const val GRAPHICS_SETTINGS_FILE = "graphics_settings.json"
        private const val AUTO_BACKUP_DEBOUNCE_MS = 15_000L
    }

    fun loadState(): MatchState {
        val raw = assetRepository.readMetadataJson(StorageFolder.MATCHES, ACTIVE_MATCH_FILE)
        val persisted = raw?.let {
            runCatching { json.decodeFromString<PersistedStudioMatchState>(it) }
                .onFailure { err -> Timber.w(err, "Failed to parse active_match.json") }
                .getOrNull()
        }
        val homeTeam = persisted?.homeTeam ?: loadTeam(HOME_TEAM_FILE) ?: MatchState().homeTeam
        val awayTeam = persisted?.awayTeam ?: loadTeam(AWAY_TEAM_FILE) ?: MatchState().awayTeam
        val scoreboard = persisted?.scoreboardConfig ?: loadScoreboard() ?: ScoreboardConfig()
        val savedMatches = loadSavedMatches()
        val savedTeams = loadSavedTeams().map(::reconcileAssetPath)
        cachedSavedMatchCount = savedMatches.size
        assetRepository.setCounts(teamCount = maxOf(2, savedTeams.size), matchCount = savedMatches.size)
        val repeatCount = (persisted?.replayRepeatCount ?: ReplayUiState.DEFAULT_REPLAY_REPEAT_COUNT)
            .coerceIn(1, ReplayUiState.MAX_REPLAY_REPEAT_COUNT)
        val restoredClock = (persisted?.clock ?: MatchClockState()).copy(isRunning = false)
        return MatchState(
            config = persisted?.config ?: MatchConfig(),
            homeTeam = reconcileAssetPath(homeTeam),
            awayTeam = reconcileAssetPath(awayTeam),
            clock = restoredClock,
            scoreboardConfig = scoreboard,
            events = persisted?.events.orEmpty(),
            graphicDurationMs = persisted?.graphicDurationMs ?: 3_800L,
            graphicStyle = persisted?.graphicStyle ?: GraphicAnimationStyle.SLIDE,
            customAnimations = emptyList(),
            replay = ReplayUiState(
                selectedSpeed = ReplaySpeedOption.X1,
                repeatCount = repeatCount,
                stingerEnabled = persisted?.replayStingerEnabled ?: true,
                selectedStingerId = CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_ID,
                stingerCutPointFraction = (persisted?.stingerCutPointFraction ?: 0.55f).coerceIn(0.35f, 0.80f),
                stingerAudioEnabled = persisted?.stingerAudioEnabled ?: false,
            ),
            savedMatches = savedMatches,
            savedTeams = savedTeams,
            race = persisted?.race ?: RaceLiveState(),
            batterySaverEnabled = persisted?.batterySaverEnabled ?: true,
            standbyReplayCaptureEnabled = persisted?.standbyReplayCaptureEnabled ?: false,
        )
    }

    private fun reconcileAssetPath(team: Team): Team {
        val resolved = assetRepository.resolveAssetFile(team.logoAssetId)?.absolutePath
        return if (resolved != null) {
            team.copy(logoPath = resolved)
        } else {
            val existingDirect = team.logoPath?.let(::File)?.takeIf { it.isFile }?.absolutePath
            team.copy(logoPath = existingDirect)
        }
    }

    private fun loadTeam(fileName: String): Team? =
        assetRepository.readMetadataJson(StorageFolder.TEAMS, fileName)?.let {
            runCatching { json.decodeFromString<Team>(it) }.getOrNull()
        }

    private fun loadScoreboard(): ScoreboardConfig? =
        assetRepository.readMetadataJson(StorageFolder.SCOREBOARD, SCOREBOARD_FILE)?.let {
            runCatching { json.decodeFromString<ScoreboardConfig>(it) }.getOrNull()
        }

    fun persistState(state: MatchState, triggerAutoBackup: Boolean = true) {
        val snapshot = PersistedStudioMatchState(
            config = state.config,
            homeTeam = state.homeTeam,
            awayTeam = state.awayTeam,
            scoreboardConfig = state.scoreboardConfig,
            events = state.events,
            graphicDurationMs = state.graphicDurationMs,
            graphicStyle = state.graphicStyle,
            customAnimations = emptyList(),
            replayStingerEnabled = state.replay.stingerEnabled,
            selectedReplayStingerId = CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_ID,
            stingerCutPointFraction = state.replay.stingerCutPointFraction,
            stingerAudioEnabled = state.replay.stingerAudioEnabled,
            replayRepeatCount = state.replay.repeatCount.coerceIn(1, ReplayUiState.MAX_REPLAY_REPEAT_COUNT),
            batterySaverEnabled = state.batterySaverEnabled,
            standbyReplayCaptureEnabled = state.standbyReplayCaptureEnabled,
            race = state.race,
            clock = state.clock,
        )
        runCatching {
            assetRepository.writeMetadataJson(
                StorageFolder.TEAMS,
                HOME_TEAM_FILE,
                json.encodeToString(state.homeTeam),
                AssetKind.OTHER,
            )
            assetRepository.writeMetadataJson(
                StorageFolder.TEAMS,
                AWAY_TEAM_FILE,
                json.encodeToString(state.awayTeam),
                AssetKind.OTHER,
            )
            assetRepository.writeMetadataJson(
                StorageFolder.TEAMS,
                SAVED_TEAMS_FILE,
                json.encodeToString(state.savedTeams),
                AssetKind.OTHER,
            )
            assetRepository.writeMetadataJson(
                StorageFolder.SCOREBOARD,
                SCOREBOARD_FILE,
                json.encodeToString(state.scoreboardConfig),
                AssetKind.SCOREBOARD_TEMPLATE,
            )
            assetRepository.writeMetadataJson(
                StorageFolder.SETTINGS,
                GRAPHICS_SETTINGS_FILE,
                json.encodeToString(
                    mapOf(
                        "graphicDurationMs" to state.graphicDurationMs.toString(),
                        "graphicStyle" to state.graphicStyle.name,
                    ),
                ),
                AssetKind.SETTINGS,
            )
            assetRepository.writeMetadataJson(
                StorageFolder.MATCHES,
                ACTIVE_MATCH_FILE,
                json.encodeToString(snapshot),
                AssetKind.MATCH_DATA,
            )
            assetRepository.setCounts(teamCount = maxOf(2, state.savedTeams.size), matchCount = cachedSavedMatchCount)
        }.onFailure {
            Timber.w(it, "Failed to persist match state")
        }
        if (triggerAutoBackup && !state.batterySaverEnabled) {
            scheduleAutoBackup()
        }
    }

    fun loadSavedTeams(): List<Team> {
        val raw = assetRepository.readMetadataJson(StorageFolder.TEAMS, SAVED_TEAMS_FILE) ?: return emptyList()
        return runCatching {
            json.decodeFromString<List<Team>>(raw)
        }.onFailure {
            Timber.w(it, "Failed to parse saved_teams.json")
        }.getOrDefault(emptyList())
    }

    fun persistSavedTeams(teams: List<Team>) {
        runCatching {
            assetRepository.writeMetadataJson(
                StorageFolder.TEAMS,
                SAVED_TEAMS_FILE,
                json.encodeToString(teams),
                AssetKind.OTHER,
            )
            assetRepository.setCounts(teamCount = maxOf(2, teams.size), matchCount = cachedSavedMatchCount)
        }.onFailure {
            Timber.w(it, "Failed to persist saved teams library")
        }
    }

    fun saveMatchRecord(state: MatchState): SavedMatchRecord {
        val now = System.currentTimeMillis()
        val id = state.config.matchId.ifBlank { "match_$now" }
        val record = SavedMatchRecord(
            matchId = id,
            config = state.config.copy(matchId = id),
            homeTeam = state.homeTeam,
            awayTeam = state.awayTeam,
            homeScore = state.homeScore,
            awayScore = state.awayScore,
            events = state.events,
            scoreboardConfig = state.scoreboardConfig,
            savedAtMs = now,
        )
        assetRepository.writeMetadataJson(
            StorageFolder.MATCHES,
            "match_${AssetRepository.sanitizeFileName(id)}.json",
            json.encodeToString(record),
            AssetKind.MATCH_DATA,
        )
        val count = loadSavedMatches().size
        cachedSavedMatchCount = count
        assetRepository.setCounts(teamCount = 2, matchCount = count)
        scheduleAutoBackup()
        return record
    }

    fun loadSavedMatches(): List<SavedMatchRecord> {
        val dir = assetRepository.folder(StorageFolder.MATCHES)
        return dir.listFiles { f ->
            f.isFile && f.extension.equals("json", true) && f.name != ACTIVE_MATCH_FILE
        }.orEmpty().mapNotNull { file ->
            runCatching {
                json.decodeFromString<SavedMatchRecord>(file.readText(Charsets.UTF_8))
            }.getOrNull()
        }.sortedByDescending { it.savedAtMs }
    }

    /** Formats a human-readable match report and writes it into `SeddoukSports/Matches/`. */
    fun exportMatchSummaryText(state: MatchState): Pair<String, File> {
        val dateStr = state.config.dateIso.ifBlank {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date())
        }
        val sb = StringBuilder()
        val sport = state.config.sport
        sb.appendLine("=== SPORTS LIVE STUDIO — RÉSUMÉ (${sport.labelFr.uppercase()}) ===")
        sb.appendLine("Événement : ${state.config.title}")
        sb.appendLine("Discipline : ${sport.categoryLabelFr} — ${sport.labelFr}")
        if (state.config.categoryWeightOrGroup.isNotBlank()) {
            sb.appendLine("Catégorie : ${state.config.categoryWeightOrGroup}")
        }
        if (state.config.competition.isNotBlank()) sb.appendLine("Compétition : ${state.config.competition}")
        if (state.config.stadium.isNotBlank()) sb.appendLine("Lieu : ${state.config.stadium}")
        sb.appendLine("Date : $dateStr")
        sb.appendLine()
        if (sport.isRace) {
            sb.appendLine("DISTANCE : ${RaceLiveState.formatKm(state.race.currentKm)} / ${RaceLiveState.formatKm(state.config.raceDistanceKm)}")
            sb.appendLine("TEMPS : ${state.clock.formatClock(isRace = true)}")
            state.race.formatLeader().takeIf { it.isNotBlank() }?.let { sb.appendLine("LEADER : $it") }
            state.race.formatPace(state.clock.elapsedSeconds)?.let { sb.appendLine("ALLURE : $it") }
        } else {
            sb.appendLine("SCORE FINAL : ${state.homeTeam.name} ${state.homeScore} - ${state.awayScore} ${state.awayTeam.name}")
            sb.appendLine("Période : ${state.clock.period.displayLabelFor(sport)} (${state.clock.formatClock(false)})")
        }
        sb.appendLine()
        sb.appendLine("--- CHRONOLOGIE ---")
        if (state.events.isEmpty()) {
            sb.appendLine("Aucun événement enregistré.")
        } else {
            state.events.sortedBy { it.timestampMs }.forEach { ev ->
                val teamLabel = when (ev.teamSide) {
                    TeamSide.HOME -> state.homeTeam.abbreviation
                    TeamSide.AWAY -> state.awayTeam.abbreviation
                    TeamSide.NONE -> "-"
                }
                val player = ev.formatPlayer()?.let { " • $it" }.orEmpty()
                val cancelled = if (ev.isCancelled) " [ANNULÉ]" else ""
                val replay = if (!ev.replayClipPath.isNullOrBlank()) " [REPLAY]" else ""
                sb.appendLine("${ev.formatMinute()} | ${ev.type.labelFr} ($teamLabel)$player$cancelled$replay")
            }
        }
        val text = sb.toString()
        val file = File(
            assetRepository.folder(StorageFolder.MATCHES),
            "summary_${AssetRepository.sanitizeFileName(state.config.matchId)}.txt",
        )
        file.writeText(text, Charsets.UTF_8)
        return text to file
    }

    private fun scheduleAutoBackup() {
        autoBackupJob?.cancel()
        autoBackupJob = backupScope.launch {
            delay(AUTO_BACKUP_DEBOUNCE_MS)
            backupManager.createBackup(includeRecordings = false)
        }
    }
}
