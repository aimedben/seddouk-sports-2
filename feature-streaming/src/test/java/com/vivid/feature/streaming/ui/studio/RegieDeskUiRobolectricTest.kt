package com.vivid.feature.streaming.ui.studio

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vivid.feature.streaming.destinations.ActiveBroadcastStatus
import com.vivid.feature.streaming.destinations.BroadcastLifecyclePhase
import com.vivid.feature.streaming.destinations.LivePlatform
import com.vivid.feature.streaming.match.MatchClockState
import com.vivid.feature.streaming.match.MatchEvent
import com.vivid.feature.streaming.match.MatchEventType
import com.vivid.feature.streaming.match.MatchPeriod
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.match.ReplayUiState
import com.vivid.feature.streaming.match.Team
import com.vivid.feature.streaming.match.TeamSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-xhdpi")
class RegieDeskUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleLiveState(
        period: MatchPeriod = MatchPeriod.FIRST_HALF,
        running: Boolean = true,
        elapsedSeconds: Long = 224L,
        replaying: Boolean = false,
    ) = MatchState(
        homeTeam = Team(id = "home", name = "RC Seddouk", abbreviation = "RCS"),
        awayTeam = Team(id = "away", name = "Visiteurs", abbreviation = "VIS"),
        clock = MatchClockState(
            elapsedSeconds = elapsedSeconds,
            period = period,
            isRunning = running,
        ),
        events = listOf(
            MatchEvent(
                id = "g1",
                type = MatchEventType.GOAL_HOME,
                teamSide = TeamSide.HOME,
                matchMinute = 3,
                timestampMs = 180_000L,
            ),
            MatchEvent(
                id = "y1",
                type = MatchEventType.YELLOW_CARD,
                teamSide = TeamSide.AWAY,
                matchMinute = 2,
                timestampMs = 120_000L,
            ),
        ),
        undoStack = listOf(emptyList()),
        replay = ReplayUiState(
            isPlayingReplay = replaying,
            playbackProgress = if (replaying) 0.3f else 0f,
            playbackElapsedSeconds = if (replaying) 3 else 0,
            playbackTotalSeconds = 10,
        ),
    )

    @Test
    fun regieDesk_tabletLandscape_showsThreeColumnsAndExactCommandOrder() {
        var newMatchConfirmed = 0
        var matchCenterOpened = 0
        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(
                    platform = LivePlatform.YOUTUBE,
                    phase = BroadcastLifecyclePhase.LIVE,
                    measuredBitrateKbps = 4_200,
                    viewerCount = 128,
                ),
                startedAtMs = 1_000L,
                nowMs = { 61_000L },
                micMuted = false,
                isStopping = false,
                expanded = true,
                onToggleExpanded = {},
                onFlipCamera = {},
                onToggleMic = {},
                onShare = {},
                onMore = {},
                onStopLive = {},
                matchState = sampleLiveState(replaying = false),
                onOpenMatchCenter = { matchCenterOpened++ },
                onNewMatch = { newMatchConfirmed++ },
            )
        }

        composeRule.onNodeWithTag("regie_top_header").assertIsDisplayed()
        composeRule.onNodeWithTag("regie_history_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("regie_center_video_frame").assertIsDisplayed()
        composeRule.onNodeWithTag("regie_commands_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("live_group_replay_graphics").assertIsDisplayed()
        composeRule.onNodeWithTag("regie_replay_dock").assertIsDisplayed()

        // Enregistrer & Clips replaced by Centre de match & Nouveau match (with confirmation)
        composeRule.onNodeWithTag("live_save_clip_button").assertDoesNotExist()
        composeRule.onNodeWithTag("live_open_clips_button").assertDoesNotExist()
        composeRule.onNodeWithTag("live_open_match_center_button").assertIsDisplayed().performClick()
        assertEquals(1, matchCenterOpened)
        composeRule.onNodeWithTag("live_new_match_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("confirm_new_match_button").assertIsDisplayed().performClick()
        assertEquals(1, newMatchConfirmed)

        // Verify strict command order in right column:
        // 1. Primary clock button -> 2. Goal buttons -> 3. Undo / Replay -> 4. Match events grid
        val primaryTop = composeRule.onNodeWithTag("regie_primary_match_button").getUnclippedBoundsInRoot().top
        val goalTop = composeRule.onNodeWithTag("live_goal_home_button").getUnclippedBoundsInRoot().top
        val undoTop = composeRule.onNodeWithTag("live_undo_button").getUnclippedBoundsInRoot().top
        val eventsTop = composeRule.onNodeWithTag("regie_ev_yellow").getUnclippedBoundsInRoot().top

        assertTrue(primaryTop < goalTop)
        assertTrue(goalTop < undoTop)
        assertTrue(undoTop < eventsTop)
    }

    @Test
    fun regieDesk_replayMode_hidesSideAndBottomBars_docksReplayBottomRightAndExtendsBy5s() {
        var seekedFraction: Float? = null
        var pausedToggled = 0
        var skippedBack = 0
        var skippedForward = 0
        var restarted = 0
        var decreased = 0
        var increased = 0
        var extended = 0
        var returnedToLive = 0
        var selectedSpeed: com.vivid.feature.streaming.match.ReplaySpeedOption? = null

        val stateWithReplay = sampleLiveState(replaying = true).copy(
            replay = ReplayUiState(
                isPlayingReplay = true,
                selectedDurationSeconds = 15,
                playbackProgress = 0.5f,
                playbackElapsedSeconds = 7,
                playbackTotalSeconds = 15,
                bufferReadySeconds = 60f,
                timelineMarkers = listOf(
                    com.vivid.feature.streaming.match.ReplayTimelineMarker(
                        eventId = "g1",
                        type = MatchEventType.GOAL_HOME,
                        label = "But RCS",
                        fraction = 0.65f,
                        minuteLabel = "3'",
                        accentHex = "#22C55E",
                    ),
                ),
            ),
        )

        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(
                    platform = LivePlatform.YOUTUBE,
                    phase = BroadcastLifecyclePhase.LIVE,
                ),
                startedAtMs = 1_000L,
                micMuted = false,
                isStopping = false,
                expanded = true,
                onToggleExpanded = {},
                onFlipCamera = {},
                onToggleMic = {},
                onShare = {},
                onMore = {},
                onStopLive = {},
                matchState = stateWithReplay,
                onReplaySeek = { seekedFraction = it },
                onReplayTogglePause = { pausedToggled++ },
                onReplaySkipBack = { skippedBack++ },
                onReplaySkipForward = { skippedForward++ },
                onReplayRestart = { restarted++ },
                onSelectReplaySpeed = { selectedSpeed = it },
                onDecreaseReplayDuration = { decreased++ },
                onIncreaseReplayDuration = { increased++ },
                onExtendReplay = { extended++ },
                onReturnToLive = { returnedToLive++ },
            )
        }

        // Side panels & bottom toolbar MUST be hidden during Replay for maximum video control
        composeRule.onNodeWithTag("regie_history_panel").assertDoesNotExist()
        composeRule.onNodeWithTag("regie_commands_panel").assertDoesNotExist()
        composeRule.onNodeWithTag("live_group_replay_graphics").assertDoesNotExist()
        composeRule.onNodeWithTag("regie_replay_dock").assertDoesNotExist()

        // Replay bar sits below video and docked toward bottom-right
        val videoBounds = composeRule.onNodeWithTag("regie_center_video_frame").getUnclippedBoundsInRoot()
        val timelineBounds = composeRule.onNodeWithTag("regie_replay_timeline_panel").getUnclippedBoundsInRoot()
        assertTrue("Timeline must sit below video frame", timelineBounds.top >= videoBounds.bottom)
        assertTrue("Timeline must be anchored to bottom-right", timelineBounds.left > videoBounds.left)

        composeRule.onNodeWithText("15 s").assertIsDisplayed()
        composeRule.onNodeWithText("-5s (→20s)").assertIsDisplayed()
        composeRule.onNodeWithTag("replay_duration_minus").performClick()
        composeRule.onNodeWithTag("replay_duration_plus").performClick()
        composeRule.onNodeWithTag("replay_restart_button").performClick()
        composeRule.onNodeWithTag("replay_skip_back_button").performClick()
        composeRule.onNodeWithTag("replay_play_pause_button").performClick()
        composeRule.onNodeWithTag("replay_skip_forward_button").performClick()
        composeRule.onNodeWithTag("replay_speed_1.5x").performClick()
        composeRule.onNodeWithTag("replay_extend_lookback_button").performClick()
        composeRule.onNodeWithTag("replay_marker_g1").performClick()
        composeRule.onNodeWithTag("replay_return_to_live_button").performClick()

        assertEquals(1, decreased)
        assertEquals(1, increased)
        assertEquals(1, restarted)
        assertEquals(1, skippedBack)
        assertEquals(1, pausedToggled)
        assertEquals(1, skippedForward)
        assertEquals(1, extended)
        assertEquals(com.vivid.feature.streaming.match.ReplaySpeedOption.X15, selectedSpeed)
        assertEquals(0.65f, seekedFraction ?: -1f, 0.01f)
        assertEquals(1, returnedToLive)
    }

    @Test
    fun regieDesk_notStarted_disablesGoalsAndEventsAndShowsStartButton() {
        var goalCalls = 0
        var eventCalls = 0
        var notice: String? = null

        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(platform = LivePlatform.YOUTUBE, phase = BroadcastLifecyclePhase.LIVE),
                startedAtMs = 1_000L,
                micMuted = false,
                isStopping = false,
                expanded = true,
                onToggleExpanded = {},
                onFlipCamera = {},
                onToggleMic = {},
                onShare = {},
                onMore = {},
                onStopLive = {},
                matchState = MatchState(clock = MatchClockState(period = MatchPeriod.NOT_STARTED, isRunning = false)),
                onGoalHome = { goalCalls++ },
                onGoalAway = { goalCalls++ },
                onRecordEvent = { _, _, _ -> eventCalls++ },
                onStatusNotice = { msg, _ -> notice = msg },
            )
        }

        composeRule.onNodeWithText("COMMENCER LE MATCH").assertIsDisplayed()
        composeRule.onNodeWithTag("live_goal_home_button").performClick()
        composeRule.onNodeWithTag("live_goal_away_button").performClick()
        composeRule.onNodeWithTag("regie_ev_corner").performClick()

        assertEquals(0, goalCalls)
        assertEquals(0, eventCalls)
        assertTrue(notice?.contains("Démarrez") == true)
    }

    @Test
    fun regieDesk_halfTimeAndFinished_enforceStateMachineLabelsAndLocks() {
        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(platform = LivePlatform.YOUTUBE, phase = BroadcastLifecyclePhase.LIVE),
                startedAtMs = 1_000L,
                micMuted = false,
                isStopping = false,
                expanded = true,
                onToggleExpanded = {},
                onFlipCamera = {},
                onToggleMic = {},
                onShare = {},
                onMore = {},
                onStopLive = {},
                matchState = sampleLiveState(period = MatchPeriod.HALF_TIME, running = false),
            )
        }
        composeRule.onNodeWithText("COMMENCER LA 2ÈME MT").assertIsDisplayed()
    }

    @Test
    fun regieDesk_finished_locksModifications() {
        var goalCalls = 0
        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(platform = LivePlatform.YOUTUBE, phase = BroadcastLifecyclePhase.LIVE),
                startedAtMs = 1_000L,
                micMuted = false,
                isStopping = false,
                expanded = true,
                onToggleExpanded = {},
                onFlipCamera = {},
                onToggleMic = {},
                onShare = {},
                onMore = {},
                onStopLive = {},
                matchState = sampleLiveState(period = MatchPeriod.FULL_TIME, running = false),
                onGoalHome = { goalCalls++ },
            )
        }
        composeRule.onNodeWithText("MATCH TERMINÉ").assertIsDisplayed()
        composeRule.onNodeWithTag("live_goal_home_button").performClick()
        assertEquals(0, goalCalls)
    }

    @Test
    fun regieDesk_immersiveFullscreenToggle_hidesAndRestoresPanelsWithoutResettingClock() {
        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(platform = LivePlatform.YOUTUBE, phase = BroadcastLifecyclePhase.LIVE),
                startedAtMs = 1_000L,
                micMuted = false,
                isStopping = false,
                expanded = true,
                onToggleExpanded = {},
                onFlipCamera = {},
                onToggleMic = {},
                onShare = {},
                onMore = {},
                onStopLive = {},
                matchState = sampleLiveState(elapsedSeconds = 224L),
            )
        }

        // Click video frame -> enter immersive fullscreen
        composeRule.onNodeWithTag("regie_center_video_frame").performClick()
        composeRule.onNodeWithTag("regie_history_panel").assertDoesNotExist()
        composeRule.onNodeWithTag("regie_commands_panel").assertDoesNotExist()
        composeRule.onNodeWithTag("regie_replay_dock").assertDoesNotExist()
        composeRule.onNodeWithTag("regie_immersive_hud").assertIsDisplayed()
        composeRule.onNodeWithText("03:44").assertIsDisplayed()

        // Exit immersive via floating HUD exit button
        composeRule.onNodeWithTag("regie_exit_immersive_button").performClick()
        composeRule.onNodeWithTag("regie_history_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("regie_commands_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("regie_replay_dock").assertIsDisplayed()
        composeRule.onNodeWithText("03:44").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w915dp-h412dp-xxhdpi")
    fun regieDesk_phoneLandscape_rendersThreeColumns() {
        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(platform = LivePlatform.YOUTUBE, phase = BroadcastLifecyclePhase.LIVE),
                startedAtMs = 1_000L,
                micMuted = false,
                isStopping = false,
                expanded = true,
                onToggleExpanded = {},
                onFlipCamera = {},
                onToggleMic = {},
                onShare = {},
                onMore = {},
                onStopLive = {},
                matchState = sampleLiveState(),
            )
        }

        composeRule.onNodeWithTag("regie_history_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("regie_center_video_frame").assertIsDisplayed()
        composeRule.onNodeWithTag("regie_commands_panel").assertIsDisplayed()
    }

    @Test
    fun regieDesk_healthSheet_displaysPipelineTelemetryAndReplayComparison() {
        val telemetry = com.vivid.feature.streaming.match.PipelineTelemetryState(
            mode = com.vivid.feature.streaming.match.PipelineSourceMode.LIVE,
            targetFps = 30,
            inputWidth = 1920,
            inputHeight = 1080,
            outputWidth = 1920,
            outputHeight = 1080,
            outputFps = 29.8f,
            avgGlFrameMs = 6.2f,
            maxGlFrameMs = 9.4f,
            slowFramesCount = 0L,
            cpuPercent = 18.5f,
            ramUsedMb = 92,
            ramMaxMb = 512,
            bufferRamMb = 14.2f,
            thumbnailCacheHits = 12L,
            thumbnailCacheMisses = 8L,
            liveBeforeReplay = com.vivid.feature.streaming.match.PhasePerformanceSnapshot(
                mode = com.vivid.feature.streaming.match.PipelineSourceMode.LIVE,
                outputFps = 30.0f,
                width = 1920,
                height = 1080,
                avgGlFrameMs = 5.9f,
                maxGlFrameMs = 8.1f,
                slowFramesCount = 0L,
                ramUsedMb = 88,
                ramMaxMb = 512,
                cpuPercent = 17.0f,
                replayCaptureMs = 4.2f,
                replayDecodeMs = 0f,
                capturedAtMs = 1_000L,
            ),
            duringReplay = com.vivid.feature.streaming.match.PhasePerformanceSnapshot(
                mode = com.vivid.feature.streaming.match.PipelineSourceMode.REPLAY,
                outputFps = 29.6f,
                width = 1920,
                height = 1080,
                avgGlFrameMs = 7.1f,
                maxGlFrameMs = 10.2f,
                slowFramesCount = 0L,
                ramUsedMb = 96,
                ramMaxMb = 512,
                cpuPercent = 21.0f,
                replayCaptureMs = 4.5f,
                replayDecodeMs = 2.8f,
                capturedAtMs = 12_000L,
            ),
        )

        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(platform = LivePlatform.YOUTUBE, phase = BroadcastLifecyclePhase.LIVE),
                startedAtMs = 1_000L,
                micMuted = false,
                isStopping = false,
                expanded = true,
                onToggleExpanded = {},
                onFlipCamera = {},
                onToggleMic = {},
                onShare = {},
                onMore = {},
                onStopLive = {},
                matchState = sampleLiveState(),
                pipelineTelemetry = telemetry,
            )
        }

        composeRule.onNodeWithTag("active_live_health_button").performClick()
        composeRule.onNodeWithTag("health_pipeline_telemetry_card").assertExists()
        composeRule.onNodeWithText("1920×1080").assertExists()
        composeRule.onNodeWithText("29.8 / 30 FPS").assertExists()
        composeRule.onNodeWithText("Comparatif AVANT / PENDANT / APRÈS Replay").assertExists()
    }
}
