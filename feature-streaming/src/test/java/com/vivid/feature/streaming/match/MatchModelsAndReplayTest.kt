package com.vivid.feature.streaming.match

import com.vivid.feature.streaming.destinations.BroadcastQuality
import com.vivid.feature.streaming.storage.AssetRepository
import com.vivid.feature.streaming.youtube.YouTubeFrameRate
import com.vivid.feature.streaming.youtube.YouTubeResolution
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class MatchModelsAndReplayTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun event(
        id: String,
        type: MatchEventType,
        side: TeamSide = type.defaultSide,
        minute: Int = 10,
        cancelledEventId: String? = null,
        isCancelled: Boolean = false,
    ) = MatchEvent(
        id = id,
        type = type,
        teamSide = side,
        matchMinute = minute,
        timestampMs = minute * 60_000L,
        cancelledEventId = cancelledEventId,
        isCancelled = isCancelled,
    )

    @Test
    fun computeScore_excludesCancelledGoalsAndNeverDoubleCounts() {
        val events = listOf(
            event("g1", MatchEventType.GOAL_HOME, TeamSide.HOME, 12),
            event("g2", MatchEventType.GOAL_HOME, TeamSide.HOME, 24),
            event("c1", MatchEventType.CANCEL_GOAL, TeamSide.HOME, 25, cancelledEventId = "g2"),
            event("g3", MatchEventType.GOAL_AWAY, TeamSide.AWAY, 40),
            event("y1", MatchEventType.YELLOW_CARD, TeamSide.AWAY, 42),
            event("g4", MatchEventType.GOAL_AWAY, TeamSide.AWAY, 55, isCancelled = true),
        )

        assertEquals(1, MatchState.computeScore(events, TeamSide.HOME))
        assertEquals(1, MatchState.computeScore(events, TeamSide.AWAY))
    }

    @Test
    fun computeScore_cancelGoalWithoutTargetDoesNotCorruptScore() {
        val events = listOf(
            event("g1", MatchEventType.GOAL_HOME, TeamSide.HOME, 5),
            event("c1", MatchEventType.CANCEL_GOAL, TeamSide.HOME, 6, cancelledEventId = "missing"),
        )
        assertEquals(1, MatchState.computeScore(events, TeamSide.HOME))
    }

    @Test
    fun matchClockState_formatsRegularAndAddedTimeCorrectly() {
        val clock = MatchClockState(
            elapsedSeconds = 45 * 60L + 12L,
            addedTimeMinutes = 4,
            period = MatchPeriod.FIRST_HALF,
            isRunning = true,
        )
        assertEquals("45:12", clock.formatMmSs())
        assertEquals("+4'", clock.formatAddedTime())

        val noStoppage = clock.copy(addedTimeMinutes = 0)
        assertNull(noStoppage.formatAddedTime())
    }

    @Test
    fun matchEvent_formatsMinuteAndPlayer() {
        val ev = MatchEvent(
            id = "e1",
            type = MatchEventType.GOAL_HOME,
            teamSide = TeamSide.HOME,
            matchMinute = 90,
            stoppageMinute = 3,
            playerName = "Benali",
            shirtNumber = "10",
            timestampMs = 1_000L,
        )
        assertEquals("90+3'", ev.formatMinute())
        assertEquals("#10 Benali", ev.formatPlayer())
    }

    @Test
    fun rollingReplayBuffer_evictsOldFramesBeyond30Seconds() {
        val repo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val buffer = RollingReplayBuffer(repo)

        // Push 40 seconds of frames (1 frame per second = 41 frames)
        for (sec in 0..40) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(
                    timestampMs = sec * 1_000L,
                    jpegBytes = byteArrayOf(sec.toByte()),
                    width = 640,
                    height = 360,
                ),
            )
        }

        assertTrue(buffer.bufferedDurationSeconds() <= RollingReplayBuffer.MAX_BUFFER_SECONDS.toFloat())
        assertTrue(buffer.bufferedDurationSeconds() >= 29f)
    }

    @Test
    fun rollingReplayBuffer_respectsLookbackSpeedAndReturnToLive() {
        val repo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val buffer = RollingReplayBuffer(repo)

        // 20 seconds of frames at 1 fps (0s .. 20s)
        for (sec in 0..20) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(
                    timestampMs = sec * 1_000L,
                    jpegBytes = byteArrayOf(sec.toByte()),
                    width = 320,
                    height = 180,
                ),
            )
        }

        // Start 10-second replay at 0.5x slow motion starting at wall time 100_000ms
        assertTrue(buffer.startPlayback(seconds = 10, speed = 0.5f, nowMs = 100_000L))
        assertTrue(buffer.isPlaying)

        // At +4s wall time with 0.5x speed -> +2s virtual time into the 10s..20s window (frame 12)
        val sample = buffer.samplePlaybackData(nowMs = 104_000L)
        assertNotNull(sample)
        assertEquals(12.toByte(), sample!!.first.jpegBytes[0])
        assertEquals(0.2f, sample.second, 0.05f)

        // Return to live immediately stops playback
        buffer.returnToLive()
        assertFalse(buffer.isPlaying)
        assertNull(buffer.samplePlaybackData(nowMs = 105_000L))
    }

    @Test
    fun setPieceEvents_existAndDoNotAffectScore() {
        val events = listOf(
            event("e1", MatchEventType.CORNER, TeamSide.HOME, 10),
            event("e2", MatchEventType.THROW_IN, TeamSide.AWAY, 14),
            event("e3", MatchEventType.FREE_KICK, TeamSide.HOME, 22),
            event("g1", MatchEventType.GOAL_HOME, TeamSide.HOME, 23),
        )
        assertEquals(1, MatchState.computeScore(events, TeamSide.HOME))
        assertEquals(0, MatchState.computeScore(events, TeamSide.AWAY))
    }

    @Test
    fun broadcastQuality_hd720p60_mapsToCorrectYouTubeProfile() {
        val q = BroadcastQuality.HD_720P_60
        assertEquals(60, q.fps)
        assertEquals(YouTubeResolution.HD_720P, q.toYouTubeResolution())
        assertEquals(YouTubeFrameRate.FPS_60, q.toYouTubeFrameRate())
    }

    @Test
    fun rollingReplayBuffer_prepareSnapshotPreservesGoalFramesDuringIntroStinger() {
        val repo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val buffer = RollingReplayBuffer(repo)

        // Buffer 30 seconds of live footage (0s .. 30s)
        for (sec in 0..30) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(
                    timestampMs = sec * 1_000L,
                    jpegBytes = byteArrayOf(sec.toByte()),
                    width = 320,
                    height = 180,
                ),
            )
        }

        // Cameraman taps Replay at t=30s with 10s lookback -> snapshot must capture 20s..30s
        assertTrue(buffer.prepareSnapshot(seconds = 10, speed = 1.0f))
        assertTrue(buffer.isPrepared)
        assertFalse(buffer.isPlaying)

        // While the ~3s intro stinger plays, live camera keeps pushing frames (31s..35s)
        for (sec in 31..35) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(
                    timestampMs = sec * 1_000L,
                    jpegBytes = byteArrayOf(sec.toByte()),
                    width = 320,
                    height = 180,
                ),
            )
        }

        // At stinger cut point (wall time 200_000ms), activate the prepared snapshot
        assertTrue(buffer.beginPreparedPlayback(nowMs = 200_000L))
        assertFalse(buffer.isPrepared)
        assertTrue(buffer.isPlaying)

        // First frame must be frame 20 (NOT shifted to frame 25!)
        val startFrame = buffer.samplePlaybackData(nowMs = 200_000L)
        assertNotNull(startFrame)
        assertEquals(20.toByte(), startFrame!!.first.jpegBytes[0])

        // At +5s -> frame 25
        val midFrame = buffer.samplePlaybackData(nowMs = 205_000L)
        assertNotNull(midFrame)
        assertEquals(25.toByte(), midFrame!!.first.jpegBytes[0])
    }

    @Test
    fun matchRepository_keepsOnlyBundledDefaultStingerAndPreservesSettings() {
        val assetRepo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val backupMgr = com.vivid.feature.streaming.storage.BackupManager(assetRepo)
        val matchRepo = MatchRepository(assetRepo, backupMgr)

        val uploaded = CustomAnimationEntry(
            id = "anim_custom_1",
            name = "Intro But Club",
            assetId = "asset_1",
            relativePath = "Animations/intro_but.mp4",
            mimeType = "video/mp4",
            durationMs = 3_200L,
        )
        val state = MatchState(
            customAnimations = listOf(uploaded),
            replay = ReplayUiState(
                stingerEnabled = true,
                selectedStingerId = uploaded.id,
                stingerCutPointFraction = 0.62f,
                stingerAudioEnabled = true,
            ),
        )
        matchRepo.persistState(state, triggerAutoBackup = false)

        val reloaded = matchRepo.loadState()
        assertTrue(reloaded.customAnimations.isEmpty())
        assertEquals(CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_ID, reloaded.replay.selectedStingerId)
        assertTrue(reloaded.replay.stingerEnabled)
        assertTrue(reloaded.replay.stingerAudioEnabled)
        assertEquals(0.62f, reloaded.replay.stingerCutPointFraction, 0.001f)
    }

    @Test
    fun rollingReplayBuffer_prepareSnapshotFallsBackToRecentFramesOnGap() {
        val repo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val buffer = RollingReplayBuffer(repo)
        buffer.pushCompressedFrame(RollingReplayBuffer.BufferedFrame(1_000L, byteArrayOf(1), 320, 180))
        buffer.pushCompressedFrame(RollingReplayBuffer.BufferedFrame(25_000L, byteArrayOf(2), 320, 180))

        assertTrue(buffer.prepareSnapshot(seconds = 5, speed = 1.0f, repeatCount = 1))
        assertTrue(buffer.beginPreparedPlayback(nowMs = 26_000L))
        assertNotNull(buffer.samplePlaybackData(nowMs = 26_000L))
    }

    @Test
    fun rollingReplayBuffer_usesEcoCaptureDefaultsAndClampsRange() {
        val repo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val buffer = RollingReplayBuffer(repo)

        assertEquals(RollingReplayBuffer.ECO_CAPTURE_FPS, buffer.targetCaptureFps)
        assertEquals(RollingReplayBuffer.ECO_JPEG_QUALITY, buffer.jpegQuality)
        assertEquals(200L, buffer.currentCaptureIntervalMs())

        buffer.targetCaptureFps = 100
        assertEquals(RollingReplayBuffer.TARGET_CAPTURE_FPS, buffer.targetCaptureFps)
        assertEquals(125L, buffer.currentCaptureIntervalMs())

        buffer.targetCaptureFps = 1
        assertEquals(2, buffer.targetCaptureFps)
        assertEquals(500L, buffer.currentCaptureIntervalMs())
    }

    @Test
    fun matchRepository_persistsBatteryOptimizationFlags() {
        val assetRepo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val backupMgr = com.vivid.feature.streaming.storage.BackupManager(assetRepo)
        val matchRepo = MatchRepository(assetRepo, backupMgr)

        val defaultState = matchRepo.loadState()
        assertTrue(defaultState.batterySaverEnabled)
        assertFalse(defaultState.standbyReplayCaptureEnabled)

        matchRepo.persistState(
            defaultState.copy(
                batterySaverEnabled = false,
                standbyReplayCaptureEnabled = true,
            ),
            triggerAutoBackup = false,
        )

        val reloaded = matchRepo.loadState()
        assertFalse(reloaded.batterySaverEnabled)
        assertTrue(reloaded.standbyReplayCaptureEnabled)
    }

    @Test
    fun rollingReplayBuffer_loopsUpToFourTimesAtNormalSpeedThenStops() {
        val repo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val buffer = RollingReplayBuffer(repo)

        // 10s clip (0..10s)
        for (sec in 0..10) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(
                    timestampMs = sec * 1_000L,
                    jpegBytes = byteArrayOf(sec.toByte()),
                    width = 320,
                    height = 180,
                ),
            )
        }

        assertTrue(
            buffer.startPlayback(
                seconds = 10,
                speed = 1.0f,
                repeatCount = RollingReplayBuffer.DEFAULT_REPEAT_COUNT,
                nowMs = 100_000L,
            ),
        )
        assertEquals(4, buffer.activeLoopTotal)

        // Loop 1 at +2s -> frame 2
        val loop1 = buffer.samplePlaybackData(nowMs = 102_000L)
        assertNotNull(loop1)
        assertEquals(2.toByte(), loop1!!.first.jpegBytes[0])
        assertEquals(1, buffer.activeLoop)

        // Loop 2 at +12s -> wraps to frame 2
        val loop2 = buffer.samplePlaybackData(nowMs = 112_000L)
        assertNotNull(loop2)
        assertEquals(2.toByte(), loop2!!.first.jpegBytes[0])
        assertEquals(2, buffer.activeLoop)

        // Loop 3 at +25s -> wraps to frame 5
        val loop3 = buffer.samplePlaybackData(nowMs = 125_000L)
        assertNotNull(loop3)
        assertEquals(5.toByte(), loop3!!.first.jpegBytes[0])
        assertEquals(3, buffer.activeLoop)

        // Loop 4 at +38s -> wraps to frame 8
        val loop4 = buffer.samplePlaybackData(nowMs = 138_000L)
        assertNotNull(loop4)
        assertEquals(8.toByte(), loop4!!.first.jpegBytes[0])
        assertEquals(4, buffer.activeLoop)

        // Past 4 full passes (+41s) -> automatically stops & returns to live
        val done = buffer.samplePlaybackData(nowMs = 141_000L)
        assertNull(done)
        assertFalse(buffer.isPlaying)
        assertEquals(0, buffer.activeLoop)
    }

    @Test
    fun matchRepository_persistsSavedTeamsAndReplayRepeatCount() {
        val assetRepo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val backupMgr = com.vivid.feature.streaming.storage.BackupManager(assetRepo)
        val matchRepo = MatchRepository(assetRepo, backupMgr)

        val savedTeam = Team(
            id = "team_seddouk",
            name = "RC Seddouk",
            abbreviation = "RCS",
            primaryColorHex = "#16A34A",
            secondaryColorHex = "#FFFFFF",
            league = "Régionale 1",
            coach = "Karim B.",
            stadium = "Stade Communal",
            players = "1 - Ali\n10 - Karim",
        )
        val state = MatchState(
            savedTeams = listOf(savedTeam),
            replay = ReplayUiState(
                selectedSpeed = ReplaySpeedOption.X05,
                repeatCount = 4,
            ),
        )
        matchRepo.persistState(state, triggerAutoBackup = false)

        val reloaded = matchRepo.loadState()
        assertEquals(1, reloaded.savedTeams.size)
        assertEquals("RC Seddouk", reloaded.savedTeams.first().name)
        assertEquals("Régionale 1", reloaded.savedTeams.first().league)
        assertEquals("Karim B.", reloaded.savedTeams.first().coach)
        assertEquals("Stade Communal", reloaded.savedTeams.first().stadium)
        assertEquals("1 - Ali\n10 - Karim", reloaded.savedTeams.first().players)
        assertEquals(ReplaySpeedOption.X1, reloaded.replay.selectedSpeed)
        assertEquals(4, reloaded.replay.repeatCount)
    }

    @Test
    fun sportCategories_groupMartialArtsAndRunningWithFootballDefault() {
        assertEquals(SportType.FOOTBALL, MatchConfig().sport)
        assertEquals(
            listOf(SportType.JUDO, SportType.KUNG_FU, SportType.KARATE),
            SportCategory.MARTIAL_ARTS.sports,
        )
        assertEquals(
            listOf(SportType.MARATHON, SportType.SEMI_MARATHON),
            SportCategory.RUNNING.sports,
        )
        assertEquals(listOf(SportType.HANDBALL), SportCategory.HANDBALL.sports)
    }

    @Test
    fun computeScore_supportsMartialArtsAndHandballAndExcludesCancelled() {
        // Judo: Ippon (10) + Waza-ari (1) - cancelled Ippon
        val judoEvents = listOf(
            event("j1", MatchEventType.JUDO_IPPON_HOME, TeamSide.HOME, 2),
            event("j2", MatchEventType.JUDO_WAZARI_HOME, TeamSide.HOME, 3),
            event("j3", MatchEventType.JUDO_WAZARI_AWAY, TeamSide.AWAY, 3),
            event("j4", MatchEventType.JUDO_IPPON_AWAY, TeamSide.AWAY, 4),
            event("jc", MatchEventType.CANCEL_GOAL, TeamSide.AWAY, 4, cancelledEventId = "j4"),
        )
        assertEquals(11, MatchState.computeScore(judoEvents, TeamSide.HOME))
        assertEquals(1, MatchState.computeScore(judoEvents, TeamSide.AWAY))

        // Kung-Fu: +1, +2, +3
        val kfEvents = listOf(
            event("k1", MatchEventType.KF_POINT_1_HOME, TeamSide.HOME, 1),
            event("k2", MatchEventType.KF_POINT_2_HOME, TeamSide.HOME, 1),
            event("k3", MatchEventType.KF_POINT_3_AWAY, TeamSide.AWAY, 2),
            event("kw", MatchEventType.KF_WARNING, TeamSide.AWAY, 2),
        )
        assertEquals(3, MatchState.computeScore(kfEvents, TeamSide.HOME))
        assertEquals(3, MatchState.computeScore(kfEvents, TeamSide.AWAY))
        assertEquals(1, MatchState.computePenaltyCount(kfEvents, TeamSide.AWAY, SportType.KUNG_FU))

        // Karaté: Yuko (1) + Waza-ari (2) + Ippon (3)
        val karateEvents = listOf(
            event("r1", MatchEventType.KARATE_YUKO_HOME, TeamSide.HOME, 1),
            event("r2", MatchEventType.KARATE_WAZARI_HOME, TeamSide.HOME, 2),
            event("r3", MatchEventType.KARATE_IPPON_AWAY, TeamSide.AWAY, 2),
        )
        assertEquals(3, MatchState.computeScore(karateEvents, TeamSide.HOME))
        assertEquals(3, MatchState.computeScore(karateEvents, TeamSide.AWAY))
    }

    @Test
    fun raceFormatting_formatsHmsClockDistanceAndPace() {
        val clock = MatchClockState(elapsedSeconds = 2 * 3600L + 15 * 60L + 30L)
        assertEquals("02:15:30", clock.formatClock(isRace = true))
        assertEquals("42,2 km", RaceLiveState.formatKm(42.195f))
        assertEquals("10 km", RaceLiveState.formatKm(10f))

        val race = RaceLiveState(currentKm = 10f, leaderName = "Amine", leaderBib = "42")
        assertEquals("#42 Amine", race.formatLeader())
        assertEquals("4'00\"/km", race.formatPace(2400L))
        assertNull(race.copy(currentKm = 0f).formatPace(2400L))
    }

    @Test
    fun matchRepository_persistsSportAndRaceState() {
        val assetRepo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val backupMgr = com.vivid.feature.streaming.storage.BackupManager(assetRepo)
        val matchRepo = MatchRepository(assetRepo, backupMgr)

        val state = MatchState(
            config = MatchConfig(
                sport = SportType.SEMI_MARATHON,
                raceDistanceKm = 21.1f,
                title = "Semi-marathon de Seddouk",
            ),
            race = RaceLiveState(
                currentKm = 12.5f,
                leaderName = "Yacine",
                leaderBib = "108",
            ),
        )
        matchRepo.persistState(state, triggerAutoBackup = false)

        val reloaded = matchRepo.loadState()
        assertEquals(SportType.SEMI_MARATHON, reloaded.config.sport)
        assertEquals(21.1f, reloaded.config.raceDistanceKm, 0.01f)
        assertEquals(12.5f, reloaded.race.currentKm, 0.01f)
        assertEquals("Yacine", reloaded.race.leaderName)
        assertEquals("108", reloaded.race.leaderBib)
    }

    @Test
    fun matchState_machineFlagsEnforceKickoffHalfTimeAndFinishedRules() {
        val notStarted = MatchState(clock = MatchClockState(period = MatchPeriod.NOT_STARTED))
        assertFalse(notStarted.isMatchStarted)
        assertFalse(notStarted.isHalfTime)
        assertFalse(notStarted.isMatchFinished)
        assertFalse(notStarted.canRecordMatchEvents)

        val firstHalf = MatchState(clock = MatchClockState(period = MatchPeriod.FIRST_HALF, isRunning = true))
        assertTrue(firstHalf.isMatchStarted)
        assertFalse(firstHalf.isHalfTime)
        assertFalse(firstHalf.isMatchFinished)
        assertTrue(firstHalf.canRecordMatchEvents)

        val halfTime = MatchState(clock = MatchClockState(period = MatchPeriod.HALF_TIME, isRunning = false))
        assertTrue(halfTime.isMatchStarted)
        assertTrue(halfTime.isHalfTime)
        assertFalse(halfTime.isMatchFinished)
        assertFalse(halfTime.canRecordMatchEvents)

        val secondHalf = MatchState(clock = MatchClockState(period = MatchPeriod.SECOND_HALF, isRunning = true))
        assertTrue(secondHalf.isMatchStarted)
        assertFalse(secondHalf.isHalfTime)
        assertFalse(secondHalf.isMatchFinished)
        assertTrue(secondHalf.canRecordMatchEvents)

        val finished = MatchState(clock = MatchClockState(period = MatchPeriod.FULL_TIME, isRunning = false))
        assertTrue(finished.isMatchStarted)
        assertFalse(finished.isHalfTime)
        assertTrue(finished.isMatchFinished)
        assertFalse(finished.canRecordMatchEvents)
    }

    @Test
    fun matchRepository_persistsClockPeriodAndElapsedWithStoppedRunningFlag() {
        val assetRepo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val backupMgr = com.vivid.feature.streaming.storage.BackupManager(assetRepo)
        val matchRepo = MatchRepository(assetRepo, backupMgr)

        val state = MatchState(
            clock = MatchClockState(
                elapsedSeconds = 2_745L,
                addedTimeMinutes = 2,
                period = MatchPeriod.SECOND_HALF,
                isRunning = true,
            ),
        )
        matchRepo.persistState(state, triggerAutoBackup = false)

        val reloaded = matchRepo.loadState()
        assertEquals(MatchPeriod.SECOND_HALF, reloaded.clock.period)
        assertEquals(2_745L, reloaded.clock.elapsedSeconds)
        assertEquals(2, reloaded.clock.addedTimeMinutes)
        assertFalse(reloaded.clock.isRunning)
    }

    @Test
    fun replayUiStateAndBuffer_formatAndReportPlaybackProgressSnapshot() {
        val ui = ReplayUiState(playbackElapsedSeconds = 3, playbackTotalSeconds = 10)
        assertEquals("00:03 / 00:10", ui.formatPlaybackTime())

        val repo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val buffer = RollingReplayBuffer(repo)
        for (sec in 0..12) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(sec * 1_000L, byteArrayOf(sec.toByte()), 320, 180),
            )
        }
        assertTrue(buffer.startPlayback(seconds = 10, speed = 1.0f, repeatCount = 1, nowMs = 50_000L))
        val snap = buffer.playbackProgressSnapshot(nowMs = 53_000L)
        assertNotNull(snap)
        val (progress, elapsedVirtualMs, durationVirtualMs) = snap
        assertEquals(0.3f, progress, 0.02f)
        assertEquals(3_000L, elapsedVirtualMs)
        assertEquals(10_000L, durationVirtualMs)
    }

    @Test
    fun rollingReplayBuffer_supportsConfigurableWindows10To120SecondsAndEvictsBeyond120() {
        val repo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val buffer = RollingReplayBuffer(repo)

        // Push 140 seconds of live footage (0..140s)
        for (sec in 0..140) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(sec * 1_000L, byteArrayOf((sec and 0xFF).toByte()), 640, 360),
            )
        }
        assertTrue(buffer.bufferedDurationSeconds() <= 120f)
        assertTrue(buffer.bufferedDurationSeconds() >= 119f)

        val expectedWindows = listOf(10, 20, 30, 60, 120)
        for (windowSec in expectedWindows) {
            assertTrue(buffer.startPlayback(seconds = windowSec, speed = 1.0f, repeatCount = 1, nowMs = 500_000L))
            val start = buffer.samplePlaybackData(nowMs = 500_000L)
            assertNotNull(start)
            val expectedStartSec = (140 - windowSec).coerceAtLeast(20)
            assertEquals(expectedStartSec.toByte(), start!!.first.jpegBytes[0])
            val bounds = buffer.activeSnapshotBoundsMs()
            assertNotNull(bounds)
            assertEquals((140 - expectedStartSec) * 1_000L, bounds!!.second - bounds.first)
        }

        // Dynamic heap budget is clamped safely between 32 MiB and 96 MiB
        assertEquals(32L * 1024L * 1024L, RollingReplayBuffer.computeDeviceBufferBudgetBytes(64L * 1024L * 1024L))
        assertEquals(64L * 1024L * 1024L, RollingReplayBuffer.computeDeviceBufferBudgetBytes(320L * 1024L * 1024L))
        assertEquals(96L * 1024L * 1024L, RollingReplayBuffer.computeDeviceBufferBudgetBytes(1024L * 1024L * 1024L))
    }

    @Test
    fun rollingReplayBuffer_switchWindowDurationReslicesLiveBuffer() {
        val repo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val buffer = RollingReplayBuffer(repo)
        for (sec in 0..60) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(sec * 1_000L, byteArrayOf(sec.toByte()), 640, 360),
            )
        }

        assertTrue(buffer.startPlayback(seconds = 10, speed = 1.0f, nowMs = 10_000L))
        assertEquals(50.toByte(), buffer.samplePlaybackData(nowMs = 10_000L)!!.first.jpegBytes[0])

        assertTrue(buffer.switchWindowDuration(seconds = 30, nowMs = 12_000L))
        assertTrue(buffer.isPlaying)
        assertEquals(30.toByte(), buffer.samplePlaybackData(nowMs = 12_000L)!!.first.jpegBytes[0])

        assertTrue(buffer.switchWindowDuration(seconds = 60, nowMs = 14_000L))
        assertEquals(0.toByte(), buffer.samplePlaybackData(nowMs = 14_000L)!!.first.jpegBytes[0])
    }

    @Test
    fun rollingReplayBuffer_keepsCapturingNewLiveFramesDuringReplayWithoutCorruptingSnapshot() {
        val repo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val buffer = RollingReplayBuffer(repo)
        for (sec in 0..30) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(sec * 1_000L, byteArrayOf(sec.toByte()), 640, 360),
            )
        }

        assertTrue(buffer.startPlayback(seconds = 10, speed = 1.0f, repeatCount = 1, nowMs = 100_000L))
        val initialFrameCount = buffer.frameCount()

        // Simulate background live camera continuing to feed the buffer while Replay plays
        for (sec in 31..40) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(sec * 1_000L, byteArrayOf(sec.toByte()), 640, 360),
            )
        }

        assertEquals(initialFrameCount + 10, buffer.frameCount())
        assertEquals(40.toByte(), buffer.peekLatestFrameData()!!.jpegBytes[0])
        // Active replay snapshot MUST remain locked on 20..30s
        assertEquals(20.toByte(), buffer.samplePlaybackData(nowMs = 100_000L)!!.first.jpegBytes[0])
        assertEquals(25.toByte(), buffer.samplePlaybackData(nowMs = 105_000L)!!.first.jpegBytes[0])

        // Returning to live and launching replay again includes the newly captured frames (30..40s)
        buffer.returnToLive()
        assertTrue(buffer.startPlayback(seconds = 10, speed = 1.0f, repeatCount = 1, nowMs = 120_000L))
        assertEquals(30.toByte(), buffer.samplePlaybackData(nowMs = 120_000L)!!.first.jpegBytes[0])
    }

    @Test
    fun rollingReplayBuffer_supportsPauseResumeSeekSkipRestartAndLiveSpeedChanges() {
        val repo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val buffer = RollingReplayBuffer(repo)
        for (sec in 0..30) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(sec * 1_000L, byteArrayOf(sec.toByte()), 640, 360),
            )
        }

        // Start 20s replay (10..30s) at 1.0x
        assertTrue(buffer.startPlayback(seconds = 20, speed = 1.0f, repeatCount = 1, nowMs = 100_000L))

        // Seek to 50% -> frame 20
        buffer.seekToProgress(0.5f, nowMs = 100_000L)
        assertEquals(20.toByte(), buffer.samplePlaybackData(nowMs = 100_000L)!!.first.jpegBytes[0])

        // Skip back 5s -> frame 15
        buffer.skipBySeconds(-5, nowMs = 100_000L)
        assertEquals(15.toByte(), buffer.samplePlaybackData(nowMs = 100_000L)!!.first.jpegBytes[0])

        // Skip forward 5s -> frame 20
        buffer.skipBySeconds(5, nowMs = 100_000L)
        assertEquals(20.toByte(), buffer.samplePlaybackData(nowMs = 100_000L)!!.first.jpegBytes[0])

        // Pause freezes exact frame across elapsed wall time
        assertTrue(buffer.togglePause(nowMs = 100_000L))
        assertTrue(buffer.isPaused)
        assertEquals(20.toByte(), buffer.samplePlaybackData(nowMs = 115_000L)!!.first.jpegBytes[0])

        // Resume continues from paused timestamp
        assertFalse(buffer.togglePause(nowMs = 115_000L))
        assertFalse(buffer.isPaused)
        assertEquals(22.toByte(), buffer.samplePlaybackData(nowMs = 117_000L)!!.first.jpegBytes[0])

        // Live speed changes: 0.5x, 1.5x, 2x must not jump current frame at switch moment
        buffer.setPlaybackSpeed(0.5f, nowMs = 117_000L)
        assertEquals(22.toByte(), buffer.samplePlaybackData(nowMs = 117_000L)!!.first.jpegBytes[0])
        assertEquals(24.toByte(), buffer.samplePlaybackData(nowMs = 121_000L)!!.first.jpegBytes[0]) // +4s @ 0.5x = +2s

        buffer.setPlaybackSpeed(2.0f, nowMs = 121_000L)
        assertEquals(24.toByte(), buffer.samplePlaybackData(nowMs = 121_000L)!!.first.jpegBytes[0])
        assertEquals(28.toByte(), buffer.samplePlaybackData(nowMs = 123_000L)!!.first.jpegBytes[0]) // +2s @ 2x = +4s

        // Restart jumps cleanly back to start (frame 10)
        buffer.restartFromBeginning(nowMs = 123_000L)
        assertEquals(10.toByte(), buffer.samplePlaybackData(nowMs = 123_000L)!!.first.jpegBytes[0])
    }

    @Test
    fun replayDurationAndSpeedOptions_exposeStudioSteppingAndChoices() {
        val defaultReplay = ReplayUiState()
        assertEquals(15, defaultReplay.selectedDurationSeconds)
        assertEquals(ReplayDurationOption.S15, defaultReplay.selectedDuration)
        assertEquals(15, defaultReplay.effectiveDurationSeconds)

        assertEquals(15, ReplayDurationOption.stepUp(10).seconds)
        assertEquals(20, ReplayDurationOption.stepUp(15).seconds)
        assertEquals(30, ReplayDurationOption.stepUp(20).seconds)
        assertEquals(45, ReplayDurationOption.stepUp(30).seconds)
        assertEquals(60, ReplayDurationOption.stepUp(45).seconds)
        assertEquals(90, ReplayDurationOption.stepUp(60).seconds)
        assertEquals(120, ReplayDurationOption.stepUp(90).seconds)
        assertEquals(120, ReplayDurationOption.stepUp(120).seconds)

        assertEquals(10, ReplayDurationOption.stepDown(10).seconds)
        assertEquals(10, ReplayDurationOption.stepDown(15).seconds)
        assertEquals(90, ReplayDurationOption.stepDown(120).seconds)

        assertEquals(
            listOf(ReplaySpeedOption.X05, ReplaySpeedOption.X1, ReplaySpeedOption.X15, ReplaySpeedOption.X2),
            ReplaySpeedOption.STUDIO_SPEEDS,
        )
    }
}
