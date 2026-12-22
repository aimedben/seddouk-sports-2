package com.vivid.feature.streaming.match

import kotlinx.serialization.Serializable

@Serializable
enum class TeamSide {
    HOME,
    AWAY,
    NONE,
}

@Serializable
enum class SportCategory(
    val labelFr: String,
    val shortLabel: String,
    val sports: List<SportType>,
) {
    FOOTBALL("Football", "FOOT", listOf(SportType.FOOTBALL)),
    HANDBALL("Handball", "HAND", listOf(SportType.HANDBALL)),
    MARTIAL_ARTS("Arts martiaux", "COMBAT", listOf(SportType.JUDO, SportType.KUNG_FU, SportType.KARATE)),
    RUNNING("Course / Marathon", "COURSE", listOf(SportType.MARATHON, SportType.SEMI_MARATHON)),
}

@Serializable
enum class SportType(
    val labelFr: String,
    val shortLabel: String,
    val categoryLabelFr: String,
    val isMartialArt: Boolean = false,
    val isRace: Boolean = false,
    val defaultPeriodDurationMinutes: Int = 45,
    val defaultPeriodCount: Int = 2,
    val defaultBreakMinutes: Int = 15,
    val homeDefaultName: String = "Domicile",
    val homeDefaultAbbr: String = "DOM",
    val awayDefaultName: String = "Extérieur",
    val awayDefaultAbbr: String = "EXT",
    val homeDefaultColorHex: String = "#6B35FF",
    val awayDefaultColorHex: String = "#1877F2",
    val accentHex: String = "#2ED56E",
    val defaultReplayTitle: String = "REPLAY",
    val defaultRaceDistanceKm: Float = 0f,
) {
    FOOTBALL(
        labelFr = "Football",
        shortLabel = "FOOT",
        categoryLabelFr = "Football",
        defaultPeriodDurationMinutes = 45,
        defaultPeriodCount = 2,
        defaultBreakMinutes = 15,
        homeDefaultName = "Seddouk FC",
        homeDefaultAbbr = "SED",
        awayDefaultName = "Visiteurs",
        awayDefaultAbbr = "VIS",
        homeDefaultColorHex = "#6B35FF",
        awayDefaultColorHex = "#1877F2",
        accentHex = "#2ED56E",
    ),
    HANDBALL(
        labelFr = "Handball",
        shortLabel = "HAND",
        categoryLabelFr = "Handball",
        defaultPeriodDurationMinutes = 30,
        defaultPeriodCount = 2,
        defaultBreakMinutes = 10,
        homeDefaultName = "Équipe Domicile",
        homeDefaultAbbr = "DOM",
        awayDefaultName = "Équipe Extérieur",
        awayDefaultAbbr = "EXT",
        homeDefaultColorHex = "#0EA5E9",
        awayDefaultColorHex = "#EF4444",
        accentHex = "#38BDF8",
        defaultReplayTitle = "BUT",
    ),
    JUDO(
        labelFr = "Judo",
        shortLabel = "JUDO",
        categoryLabelFr = "Arts martiaux",
        isMartialArt = true,
        defaultPeriodDurationMinutes = 4,
        defaultPeriodCount = 1,
        defaultBreakMinutes = 0,
        homeDefaultName = "Blanc",
        homeDefaultAbbr = "BLC",
        awayDefaultName = "Bleu",
        awayDefaultAbbr = "BLE",
        homeDefaultColorHex = "#FFFFFF",
        awayDefaultColorHex = "#1D4ED8",
        accentHex = "#F59E0B",
        defaultReplayTitle = "IPPON",
    ),
    KUNG_FU(
        labelFr = "Kung-Fu",
        shortLabel = "KUNG-FU",
        categoryLabelFr = "Arts martiaux",
        isMartialArt = true,
        defaultPeriodDurationMinutes = 2,
        defaultPeriodCount = 3,
        defaultBreakMinutes = 1,
        homeDefaultName = "Coin Rouge",
        homeDefaultAbbr = "ROU",
        awayDefaultName = "Coin Noir",
        awayDefaultAbbr = "NOI",
        homeDefaultColorHex = "#EF4444",
        awayDefaultColorHex = "#111827",
        accentHex = "#EF4444",
        defaultReplayTitle = "ACTION",
    ),
    KARATE(
        labelFr = "Karaté",
        shortLabel = "KARATÉ",
        categoryLabelFr = "Arts martiaux",
        isMartialArt = true,
        defaultPeriodDurationMinutes = 3,
        defaultPeriodCount = 1,
        defaultBreakMinutes = 0,
        homeDefaultName = "Aka (Rouge)",
        homeDefaultAbbr = "AKA",
        awayDefaultName = "Ao (Bleu)",
        awayDefaultAbbr = "AO",
        homeDefaultColorHex = "#EF4444",
        awayDefaultColorHex = "#1D4ED8",
        accentHex = "#EC4899",
        defaultReplayTitle = "IPPON",
    ),
    MARATHON(
        labelFr = "Marathon",
        shortLabel = "MARATHON",
        categoryLabelFr = "Course / Marathon",
        isRace = true,
        defaultPeriodDurationMinutes = 240,
        defaultPeriodCount = 1,
        defaultBreakMinutes = 0,
        homeDefaultName = "Leader H",
        homeDefaultAbbr = "LDH",
        awayDefaultName = "Leader F",
        awayDefaultAbbr = "LDF",
        homeDefaultColorHex = "#A855F7",
        awayDefaultColorHex = "#EC4899",
        accentHex = "#A855F7",
        defaultReplayTitle = "COURSE",
        defaultRaceDistanceKm = 42.195f,
    ),
    SEMI_MARATHON(
        labelFr = "Semi-marathon",
        shortLabel = "SEMI",
        categoryLabelFr = "Course / Marathon",
        isRace = true,
        defaultPeriodDurationMinutes = 120,
        defaultPeriodCount = 1,
        defaultBreakMinutes = 0,
        homeDefaultName = "Leader H",
        homeDefaultAbbr = "LDH",
        awayDefaultName = "Leader F",
        awayDefaultAbbr = "LDF",
        homeDefaultColorHex = "#8B5CF6",
        awayDefaultColorHex = "#EC4899",
        accentHex = "#8B5CF6",
        defaultReplayTitle = "COURSE",
        defaultRaceDistanceKm = 21.1f,
    );

    val category: SportCategory
        get() = SportCategory.entries.first { this in it.sports }

    val primaryEventNounFr: String
        get() = when {
            this == JUDO -> "Ippon"
            this == KUNG_FU -> "Point"
            this == KARATE -> "Yuko"
            isRace -> "Km"
            else -> "But"
        }

    companion object {
        val MARTIAL_ARTS: List<SportType> = listOf(JUDO, KUNG_FU, KARATE)
        val RACE_SPORTS: List<SportType> = listOf(MARATHON, SEMI_MARATHON)
    }
}

@Serializable
data class RaceLiveState(
    val currentKm: Float = 0f,
    val leaderName: String = "",
    val leaderBib: String = "",
    val secondPlaceName: String = "",
    val secondPlaceBib: String = "",
    val categoryLabel: String = "",
) {
    fun formatLeader(): String {
        val bib = leaderBib.trim().takeIf { it.isNotEmpty() }
        val name = leaderName.trim().takeIf { it.isNotEmpty() }
        return when {
            bib != null && name != null -> "#$bib $name"
            name != null -> name
            bib != null -> "#$bib"
            else -> ""
        }
    }

    fun formatPace(elapsedSeconds: Long): String? {
        if (currentKm <= 0.1f || elapsedSeconds <= 0L) return null
        val secPerKm = elapsedSeconds.toFloat() / currentKm
        if (secPerKm < 90f || secPerKm > 1_200f) return null
        val min = (secPerKm / 60f).toInt()
        val sec = (secPerKm % 60f).toInt()
        return "%d'%02d\"/km".format(min, sec)
    }

    companion object {
        fun formatKm(km: Float): String {
            val clamped = km.coerceAtLeast(0f)
            return if (clamped % 1f == 0f) {
                "${clamped.toInt()} km"
            } else {
                "%.1f km".format(java.util.Locale.FRANCE, clamped)
            }
        }
    }
}

@Serializable
data class Team(
    val id: String = "home",
    val name: String = "Équipe Domicile",
    val abbreviation: String = "DOM",
    val logoAssetId: String? = null,
    val logoPath: String? = null,
    val primaryColorHex: String = "#1D4ED8",
    val secondaryColorHex: String = "#FFFFFF",
    val league: String = "",
    val coach: String = "",
    val stadium: String = "",
    val players: String = "",
    val sport: SportType = SportType.FOOTBALL,
)

@Serializable
data class MatchConfig(
    val matchId: String = "match_current",
    val title: String = "Match en direct",
    val competition: String = "Championnat",
    val stadium: String = "",
    val dateIso: String = "",
    val halfDurationMinutes: Int = 45,
    val periodCount: Int = 2,
    val halfTimeDurationMinutes: Int = 15,
    val sport: SportType = SportType.FOOTBALL,
    val raceDistanceKm: Float = 42.195f,
    val categoryWeightOrGroup: String = "",
)

@Serializable
enum class MatchPeriod(val shortLabel: String, val displayLabel: String) {
    NOT_STARTED("PRÉ", "Avant-match"),
    FIRST_HALF("1MT", "1ère mi-temps"),
    HALF_TIME("MT", "Mi-temps"),
    SECOND_HALF("2MT", "2ème mi-temps"),
    EXTRA_TIME_FIRST("PRO1", "Prolongation 1"),
    EXTRA_TIME_HALF_TIME("PMT", "Pause prolong."),
    EXTRA_TIME_SECOND("PRO2", "Prolongation 2"),
    FULL_TIME("FIN", "Fin de match"),
    ROUND_1("R1", "Round 1"),
    ROUND_2("R2", "Round 2"),
    ROUND_3("R3", "Round 3"),
    BREAK("PAUSE", "Pause"),
    GOLDEN_SCORE("GS", "Golden Score"),
    RACE_RUNNING("KM", "Course en cours"),
    RACE_FINISH("ARR", "Arrivée");

    fun displayLabelFor(sport: SportType): String = when {
        this == NOT_STARTED && sport.isRace -> "Avant-départ"
        this == NOT_STARTED && sport.isMartialArt -> "Avant-combat"
        this == FIRST_HALF && (sport == SportType.JUDO || sport == SportType.KARATE) -> "Combat"
        this == FULL_TIME && sport.isRace -> "Arrivée"
        this == FULL_TIME && sport.isMartialArt -> "Fin de combat"
        else -> displayLabel
    }

    fun shortLabelFor(sport: SportType): String = when {
        this == FIRST_HALF && (sport == SportType.JUDO || sport == SportType.KARATE) -> "CBT"
        this == FULL_TIME && sport.isRace -> "ARR"
        else -> shortLabel
    }

    companion object {
        fun periodsFor(sport: SportType): List<MatchPeriod> = when {
            sport == SportType.KUNG_FU -> listOf(
                ROUND_1, BREAK, ROUND_2, ROUND_3, FULL_TIME,
            )
            sport == SportType.JUDO || sport == SportType.KARATE -> listOf(
                FIRST_HALF, GOLDEN_SCORE, FULL_TIME,
            )
            sport.isRace -> listOf(
                NOT_STARTED, RACE_RUNNING, RACE_FINISH,
            )
            else -> listOf(
                FIRST_HALF, HALF_TIME, SECOND_HALF, EXTRA_TIME_FIRST, EXTRA_TIME_SECOND, FULL_TIME,
            )
        }
    }
}

@Serializable
data class MatchClockState(
    val elapsedSeconds: Long = 0L,
    val addedTimeMinutes: Int = 0,
    val period: MatchPeriod = MatchPeriod.NOT_STARTED,
    val isRunning: Boolean = false,
) {
    val minutes: Int get() = (elapsedSeconds / 60L).toInt()
    val seconds: Int get() = (elapsedSeconds % 60L).toInt()

    fun formatMmSs(): String = "%02d:%02d".format(minutes, seconds)

    fun formatHms(): String {
        val hours = elapsedSeconds / 3600L
        val mins = (elapsedSeconds % 3600L) / 60L
        val secs = elapsedSeconds % 60L
        return "%02d:%02d:%02d".format(hours, mins, secs)
    }

    fun formatClock(isRace: Boolean = false): String =
        if (isRace || elapsedSeconds >= 3600L) formatHms() else formatMmSs()

    fun formatAddedTime(): String? = if (addedTimeMinutes > 0) "+$addedTimeMinutes'" else null
}

@Serializable
enum class MatchEventType(
    val labelFr: String,
    val bannerTitle: String,
    val accentHex: String,
    val requiresPlayer: Boolean = false,
    val defaultSide: TeamSide = TeamSide.NONE,
    val pointValue: Int = 0,
) {
    // Football (primary) & shared team-sport goal events
    GOAL_HOME("But domicile", "BUT !", "#2ED56E", requiresPlayer = true, defaultSide = TeamSide.HOME, pointValue = 1),
    GOAL_AWAY("But extérieur", "BUT !", "#2ED56E", requiresPlayer = true, defaultSide = TeamSide.AWAY, pointValue = 1),
    CANCEL_GOAL("But annulé", "BUT ANNULÉ", "#EF4444", requiresPlayer = false, defaultSide = TeamSide.NONE),
    OFFSIDE("Hors-jeu", "HORS-JEU", "#F59E0B", requiresPlayer = false, defaultSide = TeamSide.NONE),
    PENALTY("Penalty", "PENALTY", "#8B5CF6", requiresPlayer = true, defaultSide = TeamSide.NONE),
    YELLOW_CARD("Carton jaune", "CARTON JAUNE", "#FACC15", requiresPlayer = true, defaultSide = TeamSide.NONE),
    RED_CARD("Carton rouge", "CARTON ROUGE", "#EF4444", requiresPlayer = true, defaultSide = TeamSide.NONE),
    SUBSTITUTION("Remplacement", "REMPLACEMENT", "#38BDF8", requiresPlayer = true, defaultSide = TeamSide.NONE),
    CORNER("Corner", "CORNER", "#2ED56E", requiresPlayer = false, defaultSide = TeamSide.NONE),
    THROW_IN("Touche", "TOUCHE", "#94A3B8", requiresPlayer = false, defaultSide = TeamSide.NONE),
    FREE_KICK("Coup franc", "COUP FRANC", "#F59E0B", requiresPlayer = false, defaultSide = TeamSide.NONE),
    MATCH_START("Coup d'envoi", "COUP D'ENVOI", "#6B35FF", requiresPlayer = false, defaultSide = TeamSide.NONE),
    HALF_TIME("Mi-temps", "MI-TEMPS", "#9340FF", requiresPlayer = false, defaultSide = TeamSide.NONE),
    SECOND_HALF_START("Début 2ème MT", "2ÈME MI-TEMPS", "#6B35FF", requiresPlayer = false, defaultSide = TeamSide.NONE),
    FULL_TIME("Fin de match", "FIN DE MATCH", "#F42A68", requiresPlayer = false, defaultSide = TeamSide.NONE),
    INSTANT_REPLAY("Replay instantané", "REPLAY", "#25F4EE", requiresPlayer = false, defaultSide = TeamSide.NONE),

    // Handball
    HANDBALL_TIMEOUT("Temps mort", "TEMPS MORT", "#38BDF8"),
    TWO_MIN_SUSPENSION("Exclusion 2 min", "EXCLUSION 2 MIN", "#F59E0B", requiresPlayer = true),
    SEVEN_METER("Jet de 7 m", "JET DE 7 M", "#8B5CF6", requiresPlayer = true),
    BLUE_CARD("Carton bleu", "CARTON BLEU", "#3B82F6", requiresPlayer = true),

    // Arts martiaux — Judo
    JUDO_IPPON_HOME("Ippon (Blanc)", "IPPON !", "#FACC15", defaultSide = TeamSide.HOME, pointValue = 10),
    JUDO_IPPON_AWAY("Ippon (Bleu)", "IPPON !", "#FACC15", defaultSide = TeamSide.AWAY, pointValue = 10),
    JUDO_WAZARI_HOME("Waza-ari (Blanc)", "WAZA-ARI !", "#2ED56E", defaultSide = TeamSide.HOME, pointValue = 1),
    JUDO_WAZARI_AWAY("Waza-ari (Bleu)", "WAZA-ARI !", "#2ED56E", defaultSide = TeamSide.AWAY, pointValue = 1),
    JUDO_SHIDO("Shido (Pénalité)", "SHIDO", "#F59E0B"),
    JUDO_OSAEKOMI("Osaekomi", "OSAEKOMI", "#38BDF8"),
    JUDO_MATTE("Matte", "MATTE", "#94A3B8"),

    // Arts martiaux — Kung-Fu (Wushu / Sanda)
    KF_POINT_1_HOME("+1 pt (Rouge)", "+1 POINT", "#2ED56E", defaultSide = TeamSide.HOME, pointValue = 1),
    KF_POINT_1_AWAY("+1 pt (Noir)", "+1 POINT", "#2ED56E", defaultSide = TeamSide.AWAY, pointValue = 1),
    KF_POINT_2_HOME("+2 pts (Rouge)", "+2 POINTS", "#F59E0B", defaultSide = TeamSide.HOME, pointValue = 2),
    KF_POINT_2_AWAY("+2 pts (Noir)", "+2 POINTS", "#F59E0B", defaultSide = TeamSide.AWAY, pointValue = 2),
    KF_POINT_3_HOME("+3 pts (Rouge)", "+3 POINTS", "#EF4444", defaultSide = TeamSide.HOME, pointValue = 3),
    KF_POINT_3_AWAY("+3 pts (Noir)", "+3 POINTS", "#EF4444", defaultSide = TeamSide.AWAY, pointValue = 3),
    KF_WARNING("Avertissement", "AVERTISSEMENT", "#FACC15"),
    KF_OUT("Sortie tapis", "SORTIE TAPIS", "#94A3B8"),

    // Arts martiaux — Karaté (Kumite)
    KARATE_YUKO_HOME("Yuko +1 (Aka)", "YUKO !", "#2ED56E", defaultSide = TeamSide.HOME, pointValue = 1),
    KARATE_YUKO_AWAY("Yuko +1 (Ao)", "YUKO !", "#2ED56E", defaultSide = TeamSide.AWAY, pointValue = 1),
    KARATE_WAZARI_HOME("Waza-ari +2 (Aka)", "WAZA-ARI !", "#38BDF8", defaultSide = TeamSide.HOME, pointValue = 2),
    KARATE_WAZARI_AWAY("Waza-ari +2 (Ao)", "WAZA-ARI !", "#38BDF8", defaultSide = TeamSide.AWAY, pointValue = 2),
    KARATE_IPPON_HOME("Ippon +3 (Aka)", "IPPON !", "#FACC15", defaultSide = TeamSide.HOME, pointValue = 3),
    KARATE_IPPON_AWAY("Ippon +3 (Ao)", "IPPON !", "#FACC15", defaultSide = TeamSide.AWAY, pointValue = 3),
    KARATE_CHUI("Avertissement (C)", "AVERTISSEMENT", "#F59E0B"),
    KARATE_SENSHU("Senshu", "SENSHU", "#EC4899"),

    // Course sur route — Marathon & Semi-marathon
    RACE_START("Départ course", "DÉPART !", "#2ED56E"),
    RACE_CHECKPOINT("Passage km", "POINT KM", "#8B5CF6"),
    RACE_LEADER_CHANGE("Nouveau leader", "NOUVEAU LEADER", "#FACC15"),
    RACE_WATER_STATION("Ravitaillement", "RAVITAILLEMENT", "#38BDF8"),
    RACE_SPRINT("Sprint final", "SPRINT FINAL", "#EC4899"),
    RACE_FINISH("Arrivée", "ARRIVÉE !", "#F42A68");

    val isScoringEvent: Boolean get() = pointValue > 0

    companion object {
        fun primaryScoreEvent(sport: SportType, side: TeamSide): MatchEventType = when (sport) {
            SportType.JUDO -> if (side == TeamSide.HOME) JUDO_IPPON_HOME else JUDO_IPPON_AWAY
            SportType.KUNG_FU -> if (side == TeamSide.HOME) KF_POINT_1_HOME else KF_POINT_1_AWAY
            SportType.KARATE -> if (side == TeamSide.HOME) KARATE_YUKO_HOME else KARATE_YUKO_AWAY
            else -> if (side == TeamSide.HOME) GOAL_HOME else GOAL_AWAY
        }

        fun quickGraphicsFor(sport: SportType): List<Pair<MatchEventType, String>> = when (sport) {
            SportType.FOOTBALL -> listOf(
                GOAL_HOME to "Animation BUT",
                OFFSIDE to "Hors-jeu",
                PENALTY to "Penalty",
                YELLOW_CARD to "Carton jaune",
                RED_CARD to "Carton rouge",
                CORNER to "Corner",
                FREE_KICK to "Coup franc",
                SUBSTITUTION to "Remplacement",
            )
            SportType.HANDBALL -> listOf(
                GOAL_HOME to "Animation BUT",
                SEVEN_METER to "Jet de 7 m",
                TWO_MIN_SUSPENSION to "Exclusion 2 min",
                HANDBALL_TIMEOUT to "Temps mort",
                YELLOW_CARD to "Carton jaune",
                RED_CARD to "Carton rouge",
                BLUE_CARD to "Carton bleu",
                SUBSTITUTION to "Remplacement",
            )
            SportType.JUDO -> listOf(
                JUDO_IPPON_HOME to "Ippon",
                JUDO_WAZARI_HOME to "Waza-ari",
                JUDO_SHIDO to "Shido",
                JUDO_OSAEKOMI to "Osaekomi",
                JUDO_MATTE to "Matte",
                FULL_TIME to "Fin combat",
            )
            SportType.KUNG_FU -> listOf(
                KF_POINT_3_HOME to "+3 Points",
                KF_POINT_2_HOME to "+2 Points",
                KF_POINT_1_HOME to "+1 Point",
                KF_WARNING to "Avertissement",
                KF_OUT to "Sortie tapis",
                FULL_TIME to "Fin combat",
            )
            SportType.KARATE -> listOf(
                KARATE_IPPON_HOME to "Ippon (+3)",
                KARATE_WAZARI_HOME to "Waza-ari (+2)",
                KARATE_YUKO_HOME to "Yuko (+1)",
                KARATE_SENSHU to "Senshu",
                KARATE_CHUI to "Avertissement",
                FULL_TIME to "Fin combat",
            )
            SportType.MARATHON, SportType.SEMI_MARATHON -> listOf(
                RACE_START to "Départ",
                RACE_CHECKPOINT to "Passage km",
                RACE_LEADER_CHANGE to "Nouveau leader",
                RACE_WATER_STATION to "Ravitaillement",
                RACE_SPRINT to "Sprint final",
                RACE_FINISH to "Arrivée",
            )
        }
    }
}

@Serializable
data class MatchEvent(
    val id: String,
    val type: MatchEventType,
    val teamSide: TeamSide,
    val matchMinute: Int,
    val stoppageMinute: Int = 0,
    val playerName: String? = null,
    val shirtNumber: String? = null,
    val note: String? = null,
    val timestampMs: Long,
    val cancelledEventId: String? = null,
    val isCancelled: Boolean = false,
    val replayClipPath: String? = null,
) {
    fun formatMinute(): String = if (stoppageMinute > 0) "${matchMinute}+$stoppageMinute'" else "${matchMinute}'"

    fun formatPlayer(): String? {
        val num = shirtNumber?.trim()?.takeIf { it.isNotEmpty() }
        val name = playerName?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            num != null && name != null -> "#$num $name"
            name != null -> name
            num != null -> "#$num"
            else -> null
        }
    }
}

@Serializable
enum class ScoreboardTemplate(val labelFr: String, val subtitleFr: String) {
    BROADCAST_PRO("Broadcast Pro", "Bandeau TV compact haut gauche"),
    COMPACT_PILL("Compact Pill", "Pilule épurée avec chronomètre"),
    DUAL_BAR("Dual Bar", "Double barre couleurs clubs"),
    GLASS_EDGE("Glass Edge", "Effet verre translucide moderne"),
    CLASSIC_CORNER("Classic Corner", "Format classique à score central"),
}

@Serializable
enum class GraphicAnimationStyle(val labelFr: String) {
    SLIDE("Glissement"),
    ZOOM_BURST("Zoom impact"),
    WIPE("Balayage"),
    FADE("Fondu"),
}

@Serializable
data class ScoreboardConfig(
    val visible: Boolean = true,
    val template: ScoreboardTemplate = ScoreboardTemplate.BROADCAST_PRO,
    /** Normalized anchor (0f = left/top, 1f = right/bottom). */
    val positionX: Float = 0.04f,
    val positionY: Float = 0.04f,
    val scale: Float = 1.0f,
    val backgroundColorHex: String = "#0E0E18",
    val accentColorHex: String = "#6B35FF",
    val textColorHex: String = "#FFFFFF",
    val backgroundAlpha: Float = 0.92f,
    val cornerRadiusDp: Float = 10f,
    val logoSizePx: Int = 44,
    val boldTypography: Boolean = true,
    val showClock: Boolean = true,
    val showPeriod: Boolean = true,
    val showAddedTime: Boolean = true,
    val animationStyle: GraphicAnimationStyle = GraphicAnimationStyle.SLIDE,
)

@Serializable
data class CustomAnimationEntry(
    val id: String,
    val name: String,
    val assetId: String,
    val relativePath: String,
    val mimeType: String,
    val durationMs: Long = 3_500L,
    val isBundled: Boolean = false,
) {
    val isVideo: Boolean
        get() = mimeType.startsWith("video/", ignoreCase = true) ||
            relativePath.endsWith(".mp4", ignoreCase = true) ||
            relativePath.endsWith(".webm", ignoreCase = true)

    companion object {
        const val BUNDLED_DEFAULT_STINGER_ID = "bundled_default_stinger"
        const val BUNDLED_DEFAULT_STINGER_DURATION_MS = 1_234L

        fun bundledDefault(): CustomAnimationEntry = CustomAnimationEntry(
            id = BUNDLED_DEFAULT_STINGER_ID,
            name = "Transition Replay (Défaut)",
            assetId = BUNDLED_DEFAULT_STINGER_ID,
            relativePath = "raw/default_replay_stinger.mp4",
            mimeType = "video/mp4",
            durationMs = BUNDLED_DEFAULT_STINGER_DURATION_MS,
            isBundled = true,
        )
    }
}

@Serializable
enum class StingerPhase {
    NONE,
    INTRO_TO_REPLAY,
    OUTRO_TO_LIVE,
}

data class ActiveGraphicOverlay(
    val id: String,
    val type: MatchEventType,
    val title: String,
    val subtitle: String = "",
    val accentColorHex: String = type.accentHex,
    val style: GraphicAnimationStyle = GraphicAnimationStyle.SLIDE,
    val startedAtMs: Long,
    val durationMs: Long = 3_800L,
    val teamSide: TeamSide = TeamSide.NONE,
    val persistent: Boolean = false,
) {
    fun progressAt(nowMs: Long): Float {
        if (durationMs <= 0L) return 1f
        val elapsed = (nowMs - startedAtMs).coerceAtLeast(0L)
        return (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun isExpired(nowMs: Long): Boolean = !persistent && (nowMs - startedAtMs) >= durationMs
}

@Serializable
enum class ReplayDurationOption(val seconds: Int, val label: String) {
    S10(10, "10 s"),
    S15(15, "15 s"),
    S20(20, "20 s"),
    S30(30, "30 s"),
    S45(45, "45 s"),
    S60(60, "60 s"),
    S90(90, "90 s"),
    S120(120, "120 s");

    companion object {
        val ALL_SECONDS: List<Int> = entries.map { it.seconds }

        fun nearest(seconds: Int): ReplayDurationOption =
            entries.minByOrNull { kotlin.math.abs(it.seconds - seconds) } ?: S10

        fun stepDown(currentSeconds: Int): ReplayDurationOption =
            entries.lastOrNull { it.seconds < currentSeconds } ?: entries.first()

        fun stepUp(currentSeconds: Int): ReplayDurationOption =
            entries.firstOrNull { it.seconds > currentSeconds } ?: entries.last()
    }
}

@Serializable
enum class ReplaySpeedOption(val factor: Float, val label: String) {
    X05(0.5f, "0.5x"),
    X1(1.0f, "1x"),
    X15(1.5f, "1.5x"),
    X2(2.0f, "2x"),
    X025(0.25f, "0.25x");

    companion object {
        val STUDIO_SPEEDS: List<ReplaySpeedOption> = listOf(X05, X1, X15, X2)
    }
}

data class ReplayTimelineMarker(
    val eventId: String,
    val type: MatchEventType,
    val label: String,
    val fraction: Float,
    val minuteLabel: String,
    val accentHex: String,
)

data class ReplayUiState(
    val bufferReadySeconds: Float = 0f,
    val maxBufferSeconds: Int = 120,
    val isCapturingBuffer: Boolean = false,
    val isPlayingReplay: Boolean = false,
    val isPaused: Boolean = false,
    val selectedDuration: ReplayDurationOption = ReplayDurationOption.S15,
    val selectedDurationSeconds: Int = 15,
    val selectedSpeed: ReplaySpeedOption = ReplaySpeedOption.X1,
    val repeatCount: Int = DEFAULT_REPLAY_REPEAT_COUNT,
    val currentLoop: Int = 0,
    val eventTitle: String = "REPLAY",
    val playbackProgress: Float = 0f,
    val playbackElapsedSeconds: Int = 0,
    val playbackTotalSeconds: Int = 0,
    val timelineMarkers: List<ReplayTimelineMarker> = emptyList(),
    val lastSavedClipPath: String? = null,
    val statusMessage: String? = null,
    val stingerEnabled: Boolean = true,
    val selectedStingerId: String = CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_ID,
    val stingerCutPointFraction: Float = 0.55f,
    val stingerAudioEnabled: Boolean = false,
    val stingerPhase: StingerPhase = StingerPhase.NONE,
    val stingerProgress: Float = 0f,
    val monitorSwapped: Boolean = false,
) {
    val isStingerActive: Boolean get() = stingerPhase != StingerPhase.NONE

    val effectiveDurationSeconds: Int
        get() = selectedDurationSeconds.coerceIn(5, maxBufferSeconds)

    fun formatPlaybackTime(): String {
        val total = if (playbackTotalSeconds > 0) playbackTotalSeconds else effectiveDurationSeconds
        return "${formatSecMmSs(playbackElapsedSeconds)} / ${formatSecMmSs(total)}"
    }

    companion object {
        const val DEFAULT_REPLAY_SECONDS = 15
        const val DEFAULT_REPLAY_REPEAT_COUNT = 4
        const val MAX_REPLAY_REPEAT_COUNT = 4

        private fun formatSecMmSs(sec: Int): String {
            val safe = sec.coerceAtLeast(0)
            return "%02d:%02d".format(safe / 60, safe % 60)
        }
    }
}

@Serializable
data class SavedMatchRecord(
    val matchId: String,
    val config: MatchConfig,
    val homeTeam: Team,
    val awayTeam: Team,
    val homeScore: Int,
    val awayScore: Int,
    val events: List<MatchEvent>,
    val scoreboardConfig: ScoreboardConfig,
    val savedAtMs: Long,
)

data class MatchState(
    val config: MatchConfig = MatchConfig(),
    val homeTeam: Team = Team(
        id = "home",
        name = "Seddouk FC",
        abbreviation = "SED",
        primaryColorHex = "#6B35FF",
        secondaryColorHex = "#FFFFFF",
    ),
    val awayTeam: Team = Team(
        id = "away",
        name = "Visiteurs",
        abbreviation = "VIS",
        primaryColorHex = "#1877F2",
        secondaryColorHex = "#FFFFFF",
    ),
    val clock: MatchClockState = MatchClockState(),
    val events: List<MatchEvent> = emptyList(),
    val undoStack: List<List<MatchEvent>> = emptyList(),
    val redoStack: List<List<MatchEvent>> = emptyList(),
    val scoreboardConfig: ScoreboardConfig = ScoreboardConfig(),
    val graphicDurationMs: Long = 3_800L,
    val graphicStyle: GraphicAnimationStyle = GraphicAnimationStyle.SLIDE,
    val activeGraphic: ActiveGraphicOverlay? = null,
    val customAnimations: List<CustomAnimationEntry> = emptyList(),
    val replay: ReplayUiState = ReplayUiState(),
    val savedMatches: List<SavedMatchRecord> = emptyList(),
    val savedTeams: List<Team> = emptyList(),
    val race: RaceLiveState = RaceLiveState(),
    val batterySaverEnabled: Boolean = true,
    val standbyReplayCaptureEnabled: Boolean = false,
) {
    /** Official scores are ALWAYS derived from non-cancelled scoring events so no double-count can occur. */
    val homeScore: Int get() = computeScore(events, TeamSide.HOME)
    val awayScore: Int get() = computeScore(events, TeamSide.AWAY)
    val homePenaltyCount: Int get() = computePenaltyCount(events, TeamSide.HOME, config.sport)
    val awayPenaltyCount: Int get() = computePenaltyCount(events, TeamSide.AWAY, config.sport)
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val isMatchStarted: Boolean get() = clock.period != MatchPeriod.NOT_STARTED
    val isMatchFinished: Boolean get() = clock.period == MatchPeriod.FULL_TIME || clock.period == MatchPeriod.RACE_FINISH
    val isHalfTime: Boolean get() = clock.period == MatchPeriod.HALF_TIME || clock.period == MatchPeriod.BREAK
    val canRecordMatchEvents: Boolean get() = isMatchStarted && !isMatchFinished && !isHalfTime

    companion object {
        fun computeScore(events: List<MatchEvent>, side: TeamSide): Int {
            if (side == TeamSide.NONE) return 0
            val cancelledIds = events
                .filter { it.type == MatchEventType.CANCEL_GOAL && !it.isCancelled }
                .mapNotNull { it.cancelledEventId }
                .toSet()
            return events.sumOf { event ->
                if (event.type.pointValue > 0 &&
                    event.type.defaultSide == side &&
                    !event.isCancelled &&
                    event.id !in cancelledIds
                ) {
                    event.type.pointValue
                } else {
                    0
                }
            }
        }

        fun computePenaltyCount(
            events: List<MatchEvent>,
            side: TeamSide,
            sport: SportType,
        ): Int {
            val penaltyTypes = when (sport) {
                SportType.JUDO -> setOf(MatchEventType.JUDO_SHIDO)
                SportType.KUNG_FU -> setOf(MatchEventType.KF_WARNING)
                SportType.KARATE -> setOf(MatchEventType.KARATE_CHUI)
                SportType.HANDBALL -> setOf(MatchEventType.TWO_MIN_SUSPENSION)
                else -> setOf(MatchEventType.YELLOW_CARD, MatchEventType.RED_CARD)
            }
            return events.count { !it.isCancelled && it.teamSide == side && it.type in penaltyTypes }
        }
    }
}
