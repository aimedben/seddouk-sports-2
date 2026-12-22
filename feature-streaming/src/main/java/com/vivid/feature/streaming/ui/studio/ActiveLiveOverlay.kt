package com.vivid.feature.streaming.ui.studio

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.destinations.ActiveBroadcastStatus
import com.vivid.feature.streaming.destinations.BroadcastLifecyclePhase
import com.vivid.feature.streaming.destinations.LiveBroadcastViewModel
import com.vivid.feature.streaming.destinations.LivePlatform
import android.graphics.Bitmap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.vivid.feature.streaming.match.MatchEvent
import com.vivid.feature.streaming.match.MatchEventType
import com.vivid.feature.streaming.match.MatchPeriod
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.match.PhasePerformanceSnapshot
import com.vivid.feature.streaming.match.PipelineTelemetryState
import com.vivid.feature.streaming.match.RaceLiveState
import com.vivid.feature.streaming.match.ReplayDurationOption
import com.vivid.feature.streaming.match.ReplaySpeedOption
import com.vivid.feature.streaming.match.ReplayUiState
import com.vivid.feature.streaming.match.RollingReplayBuffer
import com.vivid.feature.streaming.match.SportType
import com.vivid.feature.streaming.match.TeamSide
import com.vivid.feature.streaming.ui.elapsedStreamSeconds
import com.vivid.feature.streaming.ui.studio.match.sportIcon
import com.vivid.feature.streaming.ui.studio.regie.RegieBottomToolbar
import com.vivid.feature.streaming.ui.studio.regie.RegieColors
import com.vivid.feature.streaming.ui.studio.regie.RegieCommandsPanel
import com.vivid.feature.streaming.ui.studio.regie.RegieEventCorrectionDialog
import com.vivid.feature.streaming.ui.studio.regie.RegieHistoryPanel
import com.vivid.feature.streaming.ui.studio.regie.RegieImmersiveHud
import com.vivid.feature.streaming.ui.studio.regie.RegieReplayDock
import com.vivid.feature.streaming.ui.studio.regie.RegieReplayTimelinePanel
import com.vivid.feature.streaming.ui.studio.regie.RegieTopHeader
import com.vivid.feature.streaming.ui.studio.regie.RegieVideoCornerBadges
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Seddouk Sports Live Match Broadcast Control Center rendered directly over
 * the full-screen live RootEncoder camera preview.
 *
 * Organized for one-handed smartphone operation during a live football match:
 * - Compact Top Telemetry Strip (LIVE badge, score, timer, bitrate, mic/cam, health, Lock).
 * - Group 1: Score & Goals (GOAL HOME, GOAL AWAY, CANCEL GOAL w/ confirm, UNDO/REDO).
 * - Group 2: Match Events (expandable sheet: Cards, Penalties, Offside, Substitutions,
 *            Corner, Throw-in, Free kick, Periods, Clock, Score Correction).
 * - Group 3: Replay & Graphics (REPLAY, REPEAT 1x..4x, RETURN TO LIVE, SHOW/HIDE SCOREBOARD,
 *            EVENT ANIMATIONS, SAVE CLIP).
 * - Lock / Focus Mode: collapses all controls into a minimal live indicator + deliberate unlock
 *   without ever stopping camera capture or the active stream.
 *
 * Never displays "LIVE" until platform ingestion / encoder confirms [BroadcastLifecyclePhase.LIVE].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveLiveOverlay(
    status: ActiveBroadcastStatus,
    startedAtMs: Long?,
    micMuted: Boolean,
    isStopping: Boolean,
    expanded: Boolean,
    onToggleExpanded: (Boolean) -> Unit,
    onFlipCamera: () -> Unit,
    onToggleMic: () -> Unit,
    onShare: () -> Unit,
    onMore: () -> Unit,
    onStopLive: () -> Unit,
    modifier: Modifier = Modifier,
    chatOverlaySlot: @Composable () -> Unit = {},
    matchState: MatchState? = null,
    onGoalHome: () -> Unit = {},
    onGoalAway: () -> Unit = {},
    onCancelGoal: () -> Unit = {},
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    onAdjustScore: (TeamSide, Int) -> Unit = { _, _ -> },
    onRecordEvent: (MatchEventType, TeamSide, String?) -> Unit = { _, _, _ -> },
    onTriggerGraphic: (MatchEventType) -> Unit = {},
    onToggleClock: () -> Unit = {},
    onAddStoppageMinute: () -> Unit = {},
    onSetPeriod: (MatchPeriod) -> Unit = {},
    onStartReplay: (ReplayDurationOption?) -> Unit = {},
    onSelectReplayDuration: (ReplayDurationOption) -> Unit = {},
    onSelectReplaySpeed: (ReplaySpeedOption) -> Unit = {},
    onSelectReplayRepeatCount: (Int) -> Unit = {},
    onReturnToLive: () -> Unit = {},
    onSaveReplayClip: () -> Unit = {},
    onToggleScoreboard: () -> Unit = {},
    onOpenMatchCenter: () -> Unit = {},
    onAdvanceRaceKm: (Float) -> Unit = {},
    zoomRatio: Float = 1f,
    minZoom: Float = 1f,
    maxZoom: Float = 5f,
    onZoomChange: (Float) -> Unit = {},
    nowMs: () -> Long = SystemClock::elapsedRealtime,
    resolutionLabel: String = "1080p • 30",
    streamPaused: Boolean = false,
    onTogglePauseStream: () -> Unit = {},
    onOpenClips: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onUpdateEventDetails: (String, String?, String?, String?) -> Unit = { _, _, _, _ -> },
    onDeleteEvent: (String) -> Unit = {},
    onSwapMonitor: () -> Unit = {},
    replayThumbnail: Bitmap? = null,
    replayThumbnails: List<RollingReplayBuffer.TimelineThumbnail> = emptyList(),
    onReplaySeek: (Float) -> Unit = {},
    onReplayTogglePause: () -> Unit = {},
    onReplaySkipBack: () -> Unit = {},
    onReplaySkipForward: () -> Unit = {},
    onReplayRestart: () -> Unit = {},
    onDecreaseReplayDuration: () -> Unit = {},
    onIncreaseReplayDuration: () -> Unit = {},
    onExtendReplay: () -> Unit = {},
    onNewMatch: () -> Unit = {},
    pipelineTelemetry: PipelineTelemetryState? = null,
    onStatusNotice: (String, Boolean) -> Unit = { _, _ -> },
    onVideoViewportPaddingChange: (PaddingValues) -> Unit = {},
) {
    val isConfirmedLive = status.phase == BroadcastLifecyclePhase.LIVE
    val isError = status.phase == BroadcastLifecyclePhase.ERROR
    val isReconnecting = status.phase == BroadcastLifecyclePhase.RECONNECTING
    val supportsLiveViewerCount = status.platform == LivePlatform.YOUTUBE || status.platform == LivePlatform.FACEBOOK
    val platformName = LiveBroadcastViewModel.displayName(status.platform)

    var controlsLocked by rememberSaveable { mutableStateOf(false) }
    var controlsHidden by rememberSaveable { mutableStateOf(false) }
    var immersiveHudVisible by remember { mutableStateOf(true) }
    var immersiveHudAutoHideKey by remember { mutableLongStateOf(0L) }
    var historyCollapsed by rememberSaveable { mutableStateOf(false) }
    var eventsCollapsed by rememberSaveable { mutableStateOf(false) }
    var showEventsSheet by remember { mutableStateOf(false) }
    var showGraphicsSheet by remember { mutableStateOf(false) }
    var showHealthSheet by remember { mutableStateOf(false) }
    var showStopConfirm by remember { mutableStateOf(false) }
    var showCancelGoalConfirm by remember { mutableStateOf(false) }
    var showNewMatchConfirm by remember { mutableStateOf(false) }
    var showZoomBar by remember { mutableStateOf(false) }
    var pendingPlayerEvent by remember { mutableStateOf<MatchEventType?>(null) }
    var editingEvent by remember { mutableStateOf<MatchEvent?>(null) }

    // Auto-hide temporary HUD after 4 seconds in immersive mode (safety banners remain visible)
    LaunchedEffect(controlsHidden, immersiveHudAutoHideKey) {
        if (controlsHidden) {
            immersiveHudVisible = true
            delay(4_000L)
            immersiveHudVisible = false
        } else {
            immersiveHudVisible = true
        }
    }

    var elapsedSeconds by remember(startedAtMs) {
        mutableLongStateOf(elapsedStreamSeconds(startedAtMs, nowMs()))
    }
    LaunchedEffect(startedAtMs, isConfirmedLive) {
        if (startedAtMs == null) {
            elapsedSeconds = 0L
            return@LaunchedEffect
        }
        while (true) {
            elapsedSeconds = elapsedStreamSeconds(startedAtMs, nowMs())
            delay(1000L)
        }
    }

    val bitrateKbps = status.measuredBitrateKbps
    val healthColor = when {
        isError -> StudioColors.Error
        isReconnecting -> StudioColors.Warning
        bitrateKbps == null -> StudioColors.Warning
        bitrateKbps < 800 -> StudioColors.Error
        bitrateKbps < 1500 -> StudioColors.Warning
        else -> StudioColors.Success
    }
    val compactSpeedLabel = formatCompactBitrate(bitrateKbps)

    val battery = rememberBatteryTelemetry()

    val currentZoom by rememberUpdatedState(zoomRatio)
    val currentMinZoom by rememberUpdatedState(minZoom)
    val currentMaxZoom by rememberUpdatedState(maxZoom)
    val currentOnZoomChange by rememberUpdatedState(onZoomChange)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.Escape -> {
                        when {
                            showZoomBar -> { showZoomBar = false; true }
                            controlsHidden -> { controlsHidden = false; true }
                            else -> false
                        }
                    }
                    Key.H, Key.Spacebar -> {
                        if (!controlsLocked) {
                            controlsHidden = !controlsHidden
                            if (controlsHidden) immersiveHudAutoHideKey++
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            },
    ) {
        val isLandscape = maxWidth > maxHeight
        val isTabletWide = maxWidth >= 900.dp
        val useRegieDesk = isLandscape && matchState != null && !controlsLocked && !controlsHidden
        val isReplayingInDesk = useRegieDesk && matchState?.replay?.isPlayingReplay == true

        val sideLeftWidth = when {
            !useRegieDesk || isReplayingInDesk -> 0.dp
            historyCollapsed -> 52.dp
            isTabletWide -> 236.dp
            else -> 186.dp
        }
        val sideRightWidth = when {
            !useRegieDesk || isReplayingInDesk -> 0.dp
            isTabletWide -> 286.dp
            else -> 240.dp
        }
        val regieTopInset = if (useRegieDesk) 58.dp else 0.dp
        val regieBottomInset = when {
            !useRegieDesk -> 0.dp
            isReplayingInDesk -> 128.dp
            else -> 78.dp
        }

        LaunchedEffect(useRegieDesk, isReplayingInDesk, sideLeftWidth, sideRightWidth, regieTopInset, regieBottomInset) {
            onVideoViewportPaddingChange(
                if (useRegieDesk) {
                    PaddingValues(
                        start = if (isReplayingInDesk) 8.dp else sideLeftWidth + 14.dp,
                        end = if (isReplayingInDesk) 8.dp else sideRightWidth + 14.dp,
                        top = regieTopInset,
                        bottom = regieBottomInset,
                    )
                } else {
                    PaddingValues(0.dp)
                },
            )
        }

        // Background tap-to-hide/show surface placed behind all interactive controls;
        // supports single-tap, double-tap immersive toggle, and two-finger pinch-to-zoom.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("active_live_tap_surface")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !controlsLocked,
                    onClick = {
                        controlsHidden = !controlsHidden
                        if (controlsHidden) immersiveHudAutoHideKey++
                    },
                )
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom != 1f && currentMaxZoom > currentMinZoom) {
                            currentOnZoomChange(
                                (currentZoom * zoom).coerceIn(currentMinZoom, currentMaxZoom),
                            )
                        }
                    }
                },
        )

        // Minimal floating Auto-Hide HUD in immersive fullscreen mode
        androidx.compose.animation.AnimatedVisibility(
            visible = controlsHidden && !controlsLocked && (immersiveHudVisible || isError || isReconnecting),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            RegieImmersiveHud(
                matchState = matchState,
                isConfirmedLive = isConfirmedLive,
                isReplaying = matchState?.replay?.isPlayingReplay == true,
                onExitImmersive = { controlsHidden = false },
            )
        }

        // Safety/connection banners NEVER auto-hide in immersive mode
        if (controlsHidden && !controlsLocked && !isConfirmedLive) {
            LiveTopStatusBanner(
                message = status.errorMessage ?: status.statusDetail ?: "Connexion à $platformName…",
                isError = isError,
                isLandscape = isLandscape,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (immersiveHudVisible) 52.dp else 4.dp),
            )
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = controlsLocked || !controlsHidden,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
        val showTopStatusBanner = !controlsLocked && !isConfirmedLive
        if (showTopStatusBanner) {
            LiveTopStatusBanner(
                message = status.errorMessage ?: status.statusDetail ?: "Connexion à $platformName…",
                isError = isError,
                isLandscape = isLandscape,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        // Light scrims — camera preview stays huge & clear (skipped in opaque 3-column Régie desk)
        if (!useRegieDesk) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (controlsLocked) 76.dp else if (isLandscape) 68.dp else 104.dp)
                    .background(StudioColors.TopCameraScrim)
                    .align(Alignment.TopCenter),
            )
            if (!controlsLocked && !isLandscape) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .background(StudioColors.BottomCameraScrim)
                        .align(Alignment.BottomCenter),
                )
            }
        }

        // --- TOP BAR (minimal in Lock Mode, compact telemetry in Normal Mode) ---
        if (controlsLocked) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(
                        if (isLandscape) {
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        } else {
                            WindowInsets.statusBars
                        },
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiveStatusBadge(status = status, isConfirmedLive = isConfirmedLive, isError = isError)
                Spacer(Modifier.width(8.dp))
                if (matchState != null) {
                    val msSport = matchState.config.sport
                    val pillText = if (msSport.isRace) {
                        "${RaceLiveState.formatKm(matchState.race.currentKm)} • ${matchState.clock.formatClock(isRace = true)}"
                    } else {
                        "${matchState.homeTeam.abbreviation} ${matchState.homeScore}-${matchState.awayScore} ${matchState.awayTeam.abbreviation} • ${matchState.clock.formatClock(isRace = false)}"
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StudioColors.GlassDark,
                        border = BorderStroke(1.dp, StudioColors.Success.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = pillText,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
                if (isConfirmedLive && supportsLiveViewerCount) {
                    Spacer(Modifier.width(6.dp))
                    LiveViewerCountPill(
                        viewerCount = status.viewerCount,
                        onClick = null,
                    )
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = { controlsLocked = false },
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xDD101815),
                    border = BorderStroke(1.5.dp, StudioColors.Success),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("active_live_unlock_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = "Déverrouiller les commandes",
                            tint = StudioColors.Success,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Déverrouiller",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        } else if (useRegieDesk && matchState != null) {
            // === PROFESSIONAL 3-COLUMN FOOTBALL BROADCAST CONTROL DESK ===
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Dark framed header bar
                RegieTopHeader(
                    status = status,
                    matchState = matchState,
                    platformName = platformName,
                    isConfirmedLive = isConfirmedLive,
                    isError = isError,
                    compactSpeedLabel = compactSpeedLabel,
                    healthColor = healthColor,
                    batteryPercent = battery.percent,
                    batteryCharging = battery.isCharging,
                    onMenuClick = onMore,
                    onScoreClick = onOpenMatchCenter,
                    onHealthClick = { showHealthSheet = true },
                    onLockClick = { controlsLocked = true },
                    onStopClick = { if (!isStopping) showStopConfirm = true },
                    modifier = Modifier.padding(top = if (showTopStatusBanner) 24.dp else 0.dp),
                )

                // Middle row: during LIVE shows 3 columns (History | Video | Commands).
                // During REPLAY hides both side panels so the video fills the entire width above
                // the bottom-right Replay control bar.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!isReplayingInDesk) {
                        RegieHistoryPanel(
                            matchState = matchState,
                            collapsed = historyCollapsed,
                            onToggleCollapse = { historyCollapsed = !historyCollapsed },
                            onSelectEventForEdit = { editingEvent = it },
                            onOpenFullHistory = onOpenHistory,
                            modifier = Modifier.width(sideLeftWidth),
                        )
                    }

                    // Center / Full-width video viewport (transparent interior shows single CameraPreviewHost!)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    controlsHidden = true
                                    immersiveHudAutoHideKey++
                                },
                            )
                            .testTag("regie_center_video_frame"),
                    ) {
                        Surface(
                            color = Color.Transparent,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.2.dp,
                                if (matchState.replay.isPlayingReplay) {
                                    RegieColors.LiveRed.copy(alpha = 0.85f)
                                } else {
                                    RegieColors.BorderBlue.copy(alpha = 0.65f)
                                },
                            ),
                            modifier = Modifier.matchParentSize(),
                        ) {}
                        if (streamPaused) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(Color(0xAA050814)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "DIFFUSION EN PAUSE",
                                    color = Color(0xFFF59E0B),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp,
                                )
                            }
                        }
                        RegieVideoCornerBadges(
                            resolutionLabel = resolutionLabel,
                            isConfirmedLive = isConfirmedLive,
                            isReplaying = matchState.replay.isPlayingReplay,
                            isImmersive = false,
                            onToggleImmersive = {
                                controlsHidden = true
                                immersiveHudAutoHideKey++
                            },
                            modifier = Modifier.align(Alignment.TopCenter),
                        )
                    }

                    if (!isReplayingInDesk) {
                        RegieCommandsPanel(
                            matchState = matchState,
                            eventsCollapsed = eventsCollapsed,
                            onToggleEventsCollapse = { eventsCollapsed = !eventsCollapsed },
                            onPrimaryClockAction = onToggleClock,
                            onGoalHome = onGoalHome,
                            onGoalAway = onGoalAway,
                            onUndo = onUndo,
                            onStartReplay10s = { onStartReplay(null) },
                            onReturnToLive = onReturnToLive,
                            onQuickEvent = { type ->
                                if (type.requiresPlayer) {
                                    pendingPlayerEvent = type
                                } else {
                                    onRecordEvent(type, TeamSide.NONE, null)
                                }
                            },
                            onOpenMoreEvents = { showEventsSheet = true },
                            onDisabledActionNotice = { msg -> onStatusNotice(msg, true) },
                            modifier = Modifier.width(sideRightWidth),
                        )
                    }
                }

                // Bottom row:
                // - During REPLAY: bottom toolbar & side docks are hidden; Replay control bar docks at bottom-right.
                // - During LIVE: Production Toolbar (Centre de match & Nouveau match) + Mode Replay Dock (Right).
                if (isReplayingInDesk) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        RegieReplayTimelinePanel(
                            replay = matchState.replay,
                            thumbnails = replayThumbnails,
                            onSeek = onReplaySeek,
                            onTogglePause = onReplayTogglePause,
                            onSkipBack = onReplaySkipBack,
                            onSkipForward = onReplaySkipForward,
                            onRestart = onReplayRestart,
                            onSelectSpeed = onSelectReplaySpeed,
                            onDecreaseDuration = onDecreaseReplayDuration,
                            onIncreaseDuration = onIncreaseReplayDuration,
                            onReturnToLive = onReturnToLive,
                            onExtendLookback = onExtendReplay,
                            modifier = Modifier.fillMaxWidth(if (isTabletWide) 0.72f else 0.94f),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RegieBottomToolbar(
                            micMuted = micMuted,
                            zoomActive = zoomRatio > 1.05f || showZoomBar,
                            streamPaused = streamPaused,
                            scoreboardVisible = matchState.scoreboardConfig.visible,
                            onFlipCamera = onFlipCamera,
                            onToggleMic = onToggleMic,
                            onToggleZoom = { showZoomBar = !showZoomBar },
                            onOpenAnimations = { showGraphicsSheet = true },
                            onTogglePauseStream = onTogglePauseStream,
                            onOpenMatchCenter = onOpenMatchCenter,
                            onNewMatch = { showNewMatchConfirm = true },
                            onToggleScoreboard = onToggleScoreboard,
                            modifier = Modifier.weight(1f),
                        )
                        RegieReplayDock(
                            isPlayingReplay = false,
                            progress = 0f,
                            timeLabel = matchState.replay.formatPlaybackTime(),
                            thumbnail = replayThumbnail,
                            durationSeconds = matchState.replay.effectiveDurationSeconds,
                            onSwapMonitor = onSwapMonitor,
                            onReturnToLive = onReturnToLive,
                            onStartReplay = { onStartReplay(null) },
                            modifier = Modifier.width(sideRightWidth),
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(
                        if (isLandscape) {
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        } else {
                            WindowInsets.statusBars
                        },
                    )
                    .padding(
                        start = 12.dp,
                        end = 12.dp,
                        top = if (showTopStatusBanner) 32.dp else 8.dp,
                        bottom = 8.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiveStatusBadge(status = status, isConfirmedLive = isConfirmedLive, isError = isError)
                Spacer(Modifier.width(6.dp))

                // Match score / race km + timer pill
                if (matchState != null) {
                    val msSport = matchState.config.sport
                    Surface(
                        onClick = onOpenMatchCenter,
                        shape = RoundedCornerShape(10.dp),
                        color = StudioColors.GlassDark,
                        border = BorderStroke(1.dp, StudioColors.Success.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("active_live_score_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (msSport.isRace) {
                                    "${msSport.shortLabel} ${RaceLiveState.formatKm(matchState.race.currentKm)}"
                                } else {
                                    "${matchState.homeTeam.abbreviation} ${matchState.homeScore}-${matchState.awayScore} ${matchState.awayTeam.abbreviation}"
                                },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                style = MaterialTheme.typography.labelMedium.tabular(),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = matchState.clock.formatClock(msSport.isRace),
                                color = StudioColors.Success,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                style = MaterialTheme.typography.labelSmall.tabular(),
                            )
                        }
                    }
                }

                if (isConfirmedLive && supportsLiveViewerCount) {
                    Spacer(Modifier.width(6.dp))
                    LiveViewerCountPill(
                        viewerCount = status.viewerCount,
                        onClick = { showHealthSheet = true },
                    )
                }

                Spacer(Modifier.weight(1f))

                // Compact connection speed indicator next to battery (non-intrusive, speed + color only)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 4.dp),
                ) {
                    Surface(
                        onClick = { showHealthSheet = true },
                        shape = RoundedCornerShape(8.dp),
                        color = StudioColors.GlassDark.copy(alpha = 0.72f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("active_live_health_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = if (isLandscape) 7.dp else 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(healthColor),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = compactSpeedLabel,
                                color = healthColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isLandscape) 11.sp else 10.sp,
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                maxLines = 1,
                            )
                        }
                    }

                    if (battery.percent != null) {
                        TelemetryChip(
                            icon = if (battery.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                            text = "${battery.percent}%",
                            tint = when {
                                battery.isCharging -> StudioColors.Success
                                battery.percent <= 20 -> StudioColors.Error
                                else -> Color.White
                            },
                            testTag = "active_live_battery_pill",
                        )
                    }
                }

                Spacer(Modifier.width(if (isLandscape) 6.dp else 4.dp))

                // Lock / Focus Mode button
                Surface(
                    onClick = { controlsLocked = true },
                    shape = CircleShape,
                    color = StudioColors.GlassDark,
                    border = BorderStroke(1.dp, StudioColors.BorderSubtle),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("active_live_lock_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Verrouiller les commandes",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // --- LANDSCAPE SIDE RAILS (fallback only when matchState is null) ---
        if (!controlsLocked && isLandscape && !useRegieDesk) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                    .padding(start = 12.dp, top = 58.dp, bottom = 56.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiveBarIcon(
                    icon = Icons.Default.Cameraswitch,
                    contentDescription = "Changer caméra",
                    onClick = onFlipCamera,
                    testTag = "live_bar_camera",
                )
                LiveBarIcon(
                    icon = if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = if (micMuted) "Activer micro" else "Couper micro",
                    activeTint = if (micMuted) StudioColors.Error else Color.White,
                    onClick = onToggleMic,
                    testTag = "live_bar_mic",
                )
                LiveBarIcon(
                    icon = Icons.Default.ZoomIn,
                    contentDescription = "Zoom ${formatZoomLabel(zoomRatio)}",
                    activeTint = if (zoomRatio > 1.05f || showZoomBar) StudioColors.Success else Color.White,
                    onClick = { showZoomBar = !showZoomBar },
                    testTag = "live_bar_zoom",
                )
                LiveBarIcon(
                    icon = matchState?.let { sportIcon(it.config.sport) } ?: Icons.Default.SportsSoccer,
                    contentDescription = "Centre de contrôle",
                    activeTint = StudioColors.Success,
                    onClick = onOpenMatchCenter,
                    testTag = "live_bar_match_center",
                )
                LiveBarIcon(
                    icon = Icons.Default.Share,
                    contentDescription = "Partager",
                    onClick = onShare,
                    testTag = "live_bar_share",
                )
                LiveBarIcon(
                    icon = Icons.Default.MoreHoriz,
                    contentDescription = "Menu",
                    onClick = onMore,
                    testTag = "live_bar_more",
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End))
                    .padding(end = 12.dp, top = 58.dp, bottom = 56.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Surface(
                    onClick = { if (!isStopping) showStopConfirm = true },
                    shape = RoundedCornerShape(16.dp),
                    color = StudioColors.LiveRed,
                    modifier = Modifier
                        .height(56.dp)
                        .testTag("live_bar_stop_compact"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Arrêter le direct", tint = Color.White, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isStopping) "Arrêt…" else "Arrêter",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
                if (matchState != null) {
                    val activeSport = matchState.config.sport
                    val actionIcon = sportIcon(activeSport)
                    val homePrefix = when (activeSport) {
                        SportType.JUDO -> "IPPON"
                        SportType.KUNG_FU -> "+1"
                        SportType.KARATE -> "YUKO"
                        else -> "BUT"
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("live_group_score"),
                    ) {
                        if (activeSport.isRace) {
                            LiveActionPill(
                                label = "+1 KM",
                                icon = actionIcon,
                                containerColor = StudioColors.Success.copy(alpha = 0.25f),
                                borderColor = StudioColors.Success,
                                onClick = { onAdvanceRaceKm(1f) },
                                testTag = "live_goal_home_button",
                                modifier = Modifier.height(56.dp),
                            )
                            LiveActionPill(
                                label = "POINT KM",
                                icon = Icons.Default.Flag,
                                containerColor = StudioColors.VioletSoft,
                                borderColor = StudioColors.VioletAccent,
                                onClick = { onRecordEvent(MatchEventType.RACE_CHECKPOINT, TeamSide.NONE, null) },
                                testTag = "live_goal_away_button",
                                modifier = Modifier.height(56.dp),
                            )
                        } else {
                            LiveActionPill(
                                label = "$homePrefix ${matchState.homeTeam.abbreviation}",
                                icon = actionIcon,
                                containerColor = StudioColors.Success.copy(alpha = 0.25f),
                                borderColor = StudioColors.Success,
                                onClick = onGoalHome,
                                testTag = "live_goal_home_button",
                                modifier = Modifier.height(56.dp),
                            )
                            LiveActionPill(
                                label = "$homePrefix ${matchState.awayTeam.abbreviation}",
                                icon = actionIcon,
                                containerColor = StudioColors.LivePink.copy(alpha = 0.25f),
                                borderColor = StudioColors.LivePink,
                                onClick = onGoalAway,
                                testTag = "live_goal_away_button",
                                modifier = Modifier.height(56.dp),
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (activeSport.isRace) {
                            LiveActionPill(
                                label = "Leader",
                                icon = Icons.AutoMirrored.Filled.DirectionsRun,
                                containerColor = StudioColors.WarningSoft,
                                borderColor = StudioColors.Warning,
                                onClick = { onRecordEvent(MatchEventType.RACE_LEADER_CHANGE, TeamSide.NONE, null) },
                                testTag = "live_cancel_goal_button",
                            )
                        } else {
                            LiveActionPill(
                                label = "Annuler",
                                icon = Icons.Default.Block,
                                containerColor = StudioColors.Error.copy(alpha = 0.2f),
                                borderColor = StudioColors.Error.copy(alpha = 0.75f),
                                onClick = { showCancelGoalConfirm = true },
                                testTag = "live_cancel_goal_button",
                            )
                        }
                        if (matchState.replay.isPlayingReplay) {
                            CompactLiveChip(
                                label = "DIRECT (${matchState.replay.currentLoop.coerceAtLeast(1)}/${matchState.replay.repeatCount})",
                                icon = Icons.Default.LiveTv,
                                accent = StudioColors.LiveRed,
                                active = true,
                                onClick = onReturnToLive,
                                testTag = "live_return_to_live_button",
                            )
                        } else {
                            CompactLiveChip(
                                label = "Replay ${matchState.replay.selectedDuration.seconds}s",
                                icon = Icons.Default.Replay,
                                accent = StudioColors.Success,
                                active = false,
                                onClick = { onStartReplay(null) },
                                testTag = "live_replay_button",
                            )
                        }
                    }
                }
            }

            // Compact landscape bottom action strip
            if (matchState != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Color(0xD60A0A12))
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("live_group_replay_graphics"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiveIconButton(
                        icon = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Annuler dernière action",
                        enabled = matchState.canUndo,
                        onClick = onUndo,
                        testTag = "live_undo_button",
                    )
                    LiveIconButton(
                        icon = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Rétablir dernière action",
                        enabled = matchState.canRedo,
                        onClick = onRedo,
                        testTag = "live_redo_button",
                    )
                    CompactLiveChip(
                        label = "Répét. ${matchState.replay.repeatCount}x",
                        icon = Icons.Default.Repeat,
                        accent = StudioColors.GoldPro,
                        active = matchState.replay.repeatCount > 1,
                        onClick = {
                            val next = (matchState.replay.repeatCount % ReplayUiState.MAX_REPLAY_REPEAT_COUNT) + 1
                            onSelectReplayRepeatCount(next)
                        },
                        testTag = "live_replay_repeat_button",
                    )
                    CompactLiveChip(
                        label = if (matchState.scoreboardConfig.visible) "Score ON" else "Score OFF",
                        icon = if (matchState.scoreboardConfig.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        accent = StudioColors.Success,
                        active = matchState.scoreboardConfig.visible,
                        onClick = onToggleScoreboard,
                        testTag = "live_toggle_scoreboard_button",
                    )
                    CompactLiveChip(
                        label = "Événements",
                        icon = Icons.Default.Flag,
                        accent = StudioColors.VioletAccent,
                        active = showEventsSheet,
                        onClick = { showEventsSheet = true },
                        testTag = "live_events_sheet_button",
                    )
                    CompactLiveChip(
                        label = "Animations",
                        icon = Icons.Default.AutoAwesome,
                        accent = StudioColors.GoldPro,
                        active = showGraphicsSheet,
                        onClick = { showGraphicsSheet = true },
                        testTag = "live_graphics_sheet_button",
                    )
                    CompactLiveChip(
                        label = if (matchState.clock.isRunning) "Pause" else "Chrono",
                        icon = if (matchState.clock.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        accent = StudioColors.Success,
                        active = matchState.clock.isRunning,
                        onClick = onToggleClock,
                        testTag = "live_clock_toggle_button",
                    )
                    CompactLiveChip(
                        label = "Sauver clip",
                        icon = Icons.Default.BookmarkAdd,
                        accent = Color(0xFF38BDF8),
                        active = false,
                        onClick = onSaveReplayClip,
                        testTag = "live_save_clip_button",
                    )
                }
            }
        }

        // --- PORTRAIT BOTTOM LIVE BROADCAST CONTROL CENTER (hidden when locked or landscape) ---
        AnimatedVisibility(
            visible = !controlsLocked && !isLandscape,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xE00A0A12))
                    .windowInsetsPadding(WindowInsets.navigationBars),
            ) {
                // Real chat overlay when expanded panel collapsed
                if (!expanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                    ) {
                        chatOverlaySlot()
                    }
                }

                if (matchState != null && expanded) {
                    val activeSport = matchState.config.sport
                    val actionIcon = sportIcon(activeSport)
                    val scorePrefix = when (activeSport) {
                        SportType.JUDO -> "IPPON"
                        SportType.KUNG_FU -> "+1"
                        SportType.KARATE -> "YUKO"
                        else -> "BUT"
                    }
                    if (!activeSport.isRace) {
                        val isNotStarted = !matchState.isMatchStarted
                        val isHalfTime = matchState.isHalfTime
                        val isFinished = matchState.isMatchFinished
                        val primaryLabel = when {
                            isNotStarted -> "COMMENCER LE MATCH"
                            isHalfTime -> "COMMENCER LA 2ÈME MT"
                            isFinished -> "MATCH TERMINÉ"
                            matchState.clock.isRunning -> "PAUSE / REPRENDRE"
                            else -> "REPRENDRE LE MATCH"
                        }
                        Surface(
                            onClick = onToggleClock,
                            enabled = !isFinished,
                            shape = RoundedCornerShape(12.dp),
                            color = if (isFinished) RegieColors.CardBg else RegieColors.GreenStart,
                            border = BorderStroke(
                                1.dp,
                                if (isFinished) RegieColors.BorderSubtle else RegieColors.BorderGreen,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                                .height(48.dp)
                                .testTag("regie_primary_match_button"),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = when {
                                        isFinished -> Icons.Default.Lock
                                        matchState.clock.isRunning && !isHalfTime -> Icons.Default.Pause
                                        else -> Icons.Default.PlayArrow
                                    },
                                    contentDescription = primaryLabel,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = primaryLabel,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                    // GROUP 1 — SCORE & GOALS / RACE ACTIONS
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("live_group_score"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (activeSport.isRace) {
                            LiveActionPill(
                                label = "+1 KM",
                                icon = actionIcon,
                                containerColor = StudioColors.Success.copy(alpha = 0.22f),
                                borderColor = StudioColors.Success,
                                onClick = { onAdvanceRaceKm(1f) },
                                testTag = "live_goal_home_button",
                                modifier = Modifier.weight(1.1f),
                            )
                            LiveActionPill(
                                label = "POINT KM",
                                icon = Icons.Default.Flag,
                                containerColor = StudioColors.VioletSoft,
                                borderColor = StudioColors.VioletAccent,
                                onClick = { onRecordEvent(MatchEventType.RACE_CHECKPOINT, TeamSide.NONE, null) },
                                testTag = "live_goal_away_button",
                                modifier = Modifier.weight(1.25f),
                            )
                            LiveActionPill(
                                label = "Leader",
                                icon = Icons.AutoMirrored.Filled.DirectionsRun,
                                containerColor = StudioColors.WarningSoft,
                                borderColor = StudioColors.Warning,
                                onClick = { onRecordEvent(MatchEventType.RACE_LEADER_CHANGE, TeamSide.NONE, null) },
                                testTag = "live_cancel_goal_button",
                                modifier = Modifier.weight(1.05f),
                            )
                        } else {
                            val canScore = matchState.canRecordMatchEvents
                            val blockedMsg = when {
                                !matchState.isMatchStarted -> "Démarrez d'abord le match."
                                matchState.isHalfTime -> "Mi-temps : lancez la 2ème mi-temps."
                                matchState.isMatchFinished -> "Match terminé : modifications verrouillées."
                                else -> ""
                            }
                            LiveActionPill(
                                label = "$scorePrefix ${matchState.homeTeam.abbreviation}",
                                icon = if (canScore) actionIcon else Icons.Default.Block,
                                containerColor = if (canScore) RegieColors.BlueStart.copy(alpha = 0.72f) else RegieColors.CardBgDisabled,
                                borderColor = if (canScore) RegieColors.BorderBlue else RegieColors.BorderSubtle,
                                onClick = { if (canScore) onGoalHome() else onStatusNotice(blockedMsg, true) },
                                testTag = "live_goal_home_button",
                                modifier = Modifier.weight(1.25f),
                            )
                            LiveActionPill(
                                label = "$scorePrefix ${matchState.awayTeam.abbreviation}",
                                icon = if (canScore) actionIcon else Icons.Default.Block,
                                containerColor = if (canScore) RegieColors.RedStart.copy(alpha = 0.72f) else RegieColors.CardBgDisabled,
                                borderColor = if (canScore) RegieColors.BorderRed else RegieColors.BorderSubtle,
                                onClick = { if (canScore) onGoalAway() else onStatusNotice(blockedMsg, true) },
                                testTag = "live_goal_away_button",
                                modifier = Modifier.weight(1.25f),
                            )
                            LiveActionPill(
                                label = "Annuler",
                                icon = Icons.Default.Block,
                                containerColor = StudioColors.Error.copy(alpha = 0.18f),
                                borderColor = StudioColors.Error.copy(alpha = 0.7f),
                                onClick = { showCancelGoalConfirm = true },
                                testTag = "live_cancel_goal_button",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        LiveIconButton(
                            icon = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Annuler dernière action",
                            enabled = matchState.canUndo,
                            onClick = onUndo,
                            testTag = "live_undo_button",
                        )
                        LiveIconButton(
                            icon = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Rétablir dernière action",
                            enabled = matchState.canRedo,
                            onClick = onRedo,
                            testTag = "live_redo_button",
                        )
                    }

                    if (matchState.replay.isPlayingReplay) {
                        RegieReplayTimelinePanel(
                            replay = matchState.replay,
                            thumbnails = replayThumbnails,
                            onSeek = onReplaySeek,
                            onTogglePause = onReplayTogglePause,
                            onSkipBack = onReplaySkipBack,
                            onSkipForward = onReplaySkipForward,
                            onRestart = onReplayRestart,
                            onSelectSpeed = onSelectReplaySpeed,
                            onDecreaseDuration = onDecreaseReplayDuration,
                            onIncreaseDuration = onIncreaseReplayDuration,
                            onReturnToLive = onReturnToLive,
                            onExtendLookback = onExtendReplay,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }

                    // GROUP 3 — REPLAY & GRAPHICS (one-handed scrollable row)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                            .testTag("live_group_replay_graphics"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (matchState.replay.isPlayingReplay) {
                            CompactLiveChip(
                                label = "DIRECT (${matchState.replay.currentLoop.coerceAtLeast(1)}/${matchState.replay.repeatCount})",
                                icon = Icons.Default.LiveTv,
                                accent = StudioColors.LiveRed,
                                active = true,
                                onClick = onReturnToLive,
                                testTag = "live_return_to_live_button",
                            )
                        } else {
                            CompactLiveChip(
                                label = "Replay ${matchState.replay.effectiveDurationSeconds}s",
                                icon = Icons.Default.Replay,
                                accent = StudioColors.Success,
                                active = false,
                                onClick = { onStartReplay(null) },
                                testTag = "live_replay_button",
                            )
                        }
                        CompactLiveChip(
                            label = "Répét. ${matchState.replay.repeatCount}x",
                            icon = Icons.Default.Repeat,
                            accent = StudioColors.GoldPro,
                            active = matchState.replay.repeatCount > 1,
                            onClick = {
                                val next = (matchState.replay.repeatCount % ReplayUiState.MAX_REPLAY_REPEAT_COUNT) + 1
                                onSelectReplayRepeatCount(next)
                            },
                            testTag = "live_replay_repeat_button",
                        )
                        CompactLiveChip(
                            label = if (matchState.scoreboardConfig.visible) "Score ON" else "Score OFF",
                            icon = if (matchState.scoreboardConfig.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            accent = StudioColors.Success,
                            active = matchState.scoreboardConfig.visible,
                            onClick = onToggleScoreboard,
                            testTag = "live_toggle_scoreboard_button",
                        )
                        CompactLiveChip(
                            label = "Événements",
                            icon = Icons.Default.Flag,
                            accent = StudioColors.VioletAccent,
                            active = showEventsSheet,
                            onClick = { showEventsSheet = true },
                            testTag = "live_events_sheet_button",
                        )
                        CompactLiveChip(
                            label = "Animations",
                            icon = Icons.Default.AutoAwesome,
                            accent = StudioColors.VioletAccent,
                            active = showGraphicsSheet,
                            onClick = { showGraphicsSheet = true },
                            testTag = "live_graphics_sheet_button",
                        )
                        CompactLiveChip(
                            label = if (matchState.clock.isRunning) "Pause" else "Chrono",
                            icon = if (matchState.clock.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            accent = StudioColors.Success,
                            active = matchState.clock.isRunning,
                            onClick = onToggleClock,
                            testTag = "live_clock_toggle_button",
                        )
                        CompactLiveChip(
                            label = "Sauver clip",
                            icon = Icons.Default.BookmarkAdd,
                            accent = StudioColors.TikTokCyan,
                            active = false,
                            onClick = onSaveReplayClip,
                            testTag = "live_save_clip_button",
                        )
                    }
                }

                // Bottom Utility Bar (minimal clutter, always reachable)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioColors.NavBar)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiveBarItem(
                        icon = if (expanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                        label = when {
                            expanded -> "Réduire"
                            matchState?.config?.sport?.isRace == true -> "Course"
                            else -> "Match"
                        },
                        tint = StudioColors.Success,
                        onClick = { onToggleExpanded(!expanded) },
                        testTag = "active_live_toggle_panel",
                    )
                    LiveBarItem(
                        icon = Icons.Default.Cameraswitch,
                        label = "Caméra",
                        onClick = onFlipCamera,
                        testTag = "live_bar_camera",
                    )
                    LiveBarItem(
                        icon = if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        label = "Micro",
                        tint = if (micMuted) StudioColors.Error else StudioColors.TextPrimary,
                        onClick = onToggleMic,
                        testTag = "live_bar_mic",
                    )
                    LiveBarItem(
                        icon = Icons.Default.ZoomIn,
                        label = formatZoomLabel(zoomRatio),
                        tint = if (zoomRatio > 1.05f || showZoomBar) StudioColors.Success else StudioColors.TextPrimary,
                        onClick = { showZoomBar = !showZoomBar },
                        testTag = "live_bar_zoom",
                    )
                    LiveBarItem(
                        icon = Icons.Default.Tune,
                        label = "Centre",
                        onClick = onOpenMatchCenter,
                        testTag = "live_bar_match_center",
                    )
                    LiveBarItem(
                        icon = Icons.Default.Share,
                        label = "Partager",
                        onClick = onShare,
                        testTag = "live_bar_share",
                    )
                    LiveBarItem(
                        icon = Icons.Default.MoreHoriz,
                        label = "Plus",
                        onClick = onMore,
                        testTag = "live_bar_more",
                    )
                    Surface(
                        onClick = { showStopConfirm = true },
                        enabled = !isStopping,
                        shape = RoundedCornerShape(16.dp),
                        color = StudioColors.LiveStop,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("live_bar_stop_compact"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isStopping) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Stop, contentDescription = "Arrêter le live", tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Stop", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating zoom control bar during active live (both portrait & landscape)
        AnimatedVisibility(
            visible = !controlsLocked && showZoomBar,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(
                    if (isLandscape) {
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                    } else {
                        WindowInsets.navigationBars
                    },
                )
                .padding(
                    start = if (isLandscape) 72.dp else 14.dp,
                    end = if (isLandscape) 72.dp else 14.dp,
                    bottom = when {
                        useRegieDesk && matchState?.replay?.isPlayingReplay == true -> 136.dp
                        useRegieDesk -> 86.dp
                        isLandscape -> 60.dp
                        expanded && matchState?.replay?.isPlayingReplay == true -> 412.dp
                        expanded -> 284.dp
                        else -> 82.dp
                    },
                ),
        ) {
            CameraZoomBar(
                zoomRatio = zoomRatio,
                minZoom = minZoom,
                maxZoom = maxZoom,
                onZoomChange = onZoomChange,
                onClose = { showZoomBar = false },
            )
        }
            }
        }
    }

    // --- Confirmation Dialog: Stop Live ---
    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            containerColor = StudioColors.SurfaceCard,
            title = { Text("Arrêter le direct ?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "La diffusion sur $platformName va se terminer définitivement (${formatDurationHms(elapsedSeconds)}).",
                    color = StudioColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showStopConfirm = false
                        onStopLive()
                    },
                    modifier = Modifier.testTag("confirm_stop_live_button"),
                ) {
                    Text("Arrêter", color = StudioColors.LiveStop, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirm = false }) {
                    Text("Continuer", color = StudioColors.TextPrimary)
                }
            },
        )
    }

    // --- Confirmation Dialog: New Match ---
    if (showNewMatchConfirm) {
        AlertDialog(
            onDismissRequest = { showNewMatchConfirm = false },
            containerColor = StudioColors.SurfaceCard,
            title = { Text("Nouveau match ?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Le match en cours sera archivé dans l'historique puis le score, le chrono et les événements seront remis à zéro. La diffusion continue sans coupure.",
                    color = StudioColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNewMatchConfirm = false
                        onNewMatch()
                    },
                    modifier = Modifier.testTag("confirm_new_match_button"),
                ) {
                    Text("Démarrer", color = Color(0xFFF59E0B), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewMatchConfirm = false }) {
                    Text("Annuler", color = StudioColors.TextPrimary)
                }
            },
        )
    }

    // --- Confirmation Dialog: Cancel Last Goal ---
    if (showCancelGoalConfirm) {
        val isMartial = matchState?.config?.sport?.isMartialArt == true
        AlertDialog(
            onDismissRequest = { showCancelGoalConfirm = false },
            containerColor = StudioColors.SurfaceCard,
            title = {
                Text(
                    if (isMartial) "Annuler le dernier point ?" else "Annuler le dernier but ?",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    if (isMartial) {
                        "Le score officiel sera recalculé et le bandeau « POINT ANNULÉ » sera diffusé."
                    } else {
                        "Le score officiel sera recalculé et le bandeau « BUT ANNULÉ » sera diffusé."
                    },
                    color = StudioColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelGoalConfirm = false
                        onCancelGoal()
                    },
                    modifier = Modifier.testTag("confirm_cancel_goal_button"),
                ) {
                    Text("Confirmer", color = StudioColors.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelGoalConfirm = false }) {
                    Text("Retour", color = StudioColors.TextPrimary)
                }
            },
        )
    }

    // --- Group 2 Bottom Sheet: Categorized Match Events, Clock & Score Correction ---
    if (showEventsSheet && matchState != null) {
        val activeSport = matchState.config.sport
        ModalBottomSheet(
            onDismissRequest = { showEventsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = StudioColors.BackgroundElevated.copy(alpha = 0.72f),
            scrimColor = Color.Black.copy(alpha = 0.15f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = if (activeSport.isRace) "Événements de la course (${activeSport.labelFr})" else "Événements du match (${activeSport.labelFr})",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )

                when (activeSport) {
                    SportType.FOOTBALL -> {
                        SheetCategoryTitle("Cartons & sanctions")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("Carton jaune", Icons.Default.Style, Color(0xFFFACC15), Modifier.weight(1f)) {
                                showEventsSheet = false; pendingPlayerEvent = MatchEventType.YELLOW_CARD
                            }
                            SheetEventButton("Carton rouge", Icons.Default.Style, StudioColors.Error, Modifier.weight(1f)) {
                                showEventsSheet = false; pendingPlayerEvent = MatchEventType.RED_CARD
                            }
                            SheetEventButton("Penalty", Icons.Default.SportsSoccer, StudioColors.VioletAccent, Modifier.weight(1f)) {
                                showEventsSheet = false; pendingPlayerEvent = MatchEventType.PENALTY
                            }
                        }

                        SheetCategoryTitle("Actions de jeu")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("Hors-jeu", Icons.Default.Flag, StudioColors.Warning, Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.OFFSIDE, TeamSide.NONE, null); showEventsSheet = false
                            }
                            SheetEventButton("Remplacement", Icons.Default.SwapHoriz, Color(0xFF38BDF8), Modifier.weight(1f)) {
                                showEventsSheet = false; pendingPlayerEvent = MatchEventType.SUBSTITUTION
                            }
                        }

                        SheetCategoryTitle("Coups de pied arrêtés")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("Corner", Icons.Default.Flag, StudioColors.Success, Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.CORNER, TeamSide.NONE, null); showEventsSheet = false
                            }
                            SheetEventButton("Touche", Icons.Default.SwapHoriz, StudioColors.TextSecondary, Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.THROW_IN, TeamSide.NONE, null); showEventsSheet = false
                            }
                            SheetEventButton("Coup franc", Icons.Default.SportsSoccer, StudioColors.Warning, Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.FREE_KICK, TeamSide.NONE, null); showEventsSheet = false
                            }
                        }

                        SheetCategoryTitle("Chrono & Périodes")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton(if (matchState.clock.isRunning) "Pause" else "Démarrer", if (matchState.clock.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, StudioColors.Success, Modifier.weight(1f)) {
                                onToggleClock()
                            }
                            SheetEventButton("+1' add.", Icons.Default.Timer, StudioColors.GoldPro, Modifier.weight(1f)) {
                                onAddStoppageMinute()
                            }
                            SheetEventButton("Coup d'envoi", Icons.Default.PlayArrow, StudioColors.VioletAccent, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.FIRST_HALF); onRecordEvent(MatchEventType.MATCH_START, TeamSide.NONE, null); showEventsSheet = false
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("Mi-temps", Icons.Default.Pause, StudioColors.VioletAccent, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.HALF_TIME); showEventsSheet = false
                            }
                            SheetEventButton("2ème MT", Icons.Default.PlayArrow, StudioColors.Success, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.SECOND_HALF); showEventsSheet = false
                            }
                            SheetEventButton("Fin match", Icons.Default.Stop, StudioColors.LivePink, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.FULL_TIME); showEventsSheet = false
                            }
                        }
                    }

                    SportType.HANDBALL -> {
                        SheetCategoryTitle("Actions Handball")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("Jet de 7 m", sportIcon(activeSport), StudioColors.VioletAccent, Modifier.weight(1f)) {
                                showEventsSheet = false; pendingPlayerEvent = MatchEventType.SEVEN_METER
                            }
                            SheetEventButton("Excl. 2 min", Icons.Default.Timer, StudioColors.Warning, Modifier.weight(1f)) {
                                showEventsSheet = false; pendingPlayerEvent = MatchEventType.TWO_MIN_SUSPENSION
                            }
                            SheetEventButton("Temps mort", Icons.Default.Pause, Color(0xFF38BDF8), Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.HANDBALL_TIMEOUT, TeamSide.NONE, null); showEventsSheet = false
                            }
                        }
                        SheetCategoryTitle("Sanctions")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("Jaune", Icons.Default.Style, Color(0xFFFACC15), Modifier.weight(1f)) {
                                showEventsSheet = false; pendingPlayerEvent = MatchEventType.YELLOW_CARD
                            }
                            SheetEventButton("Rouge", Icons.Default.Style, StudioColors.Error, Modifier.weight(1f)) {
                                showEventsSheet = false; pendingPlayerEvent = MatchEventType.RED_CARD
                            }
                            SheetEventButton("Bleu", Icons.Default.Style, Color(0xFF3B82F6), Modifier.weight(1f)) {
                                showEventsSheet = false; pendingPlayerEvent = MatchEventType.BLUE_CARD
                            }
                        }
                        SheetCategoryTitle("Chrono & Périodes")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton(if (matchState.clock.isRunning) "Pause" else "Démarrer", if (matchState.clock.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, StudioColors.Success, Modifier.weight(1f)) {
                                onToggleClock()
                            }
                            SheetEventButton("Mi-temps", Icons.Default.Pause, StudioColors.VioletAccent, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.HALF_TIME); showEventsSheet = false
                            }
                            SheetEventButton("2ème MT", Icons.Default.PlayArrow, StudioColors.Success, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.SECOND_HALF); showEventsSheet = false
                            }
                            SheetEventButton("Fin", Icons.Default.Stop, StudioColors.LivePink, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.FULL_TIME); showEventsSheet = false
                            }
                        }
                    }

                    SportType.JUDO -> {
                        SheetCategoryTitle("Points Judo")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("Waza ${matchState.homeTeam.abbreviation}", Icons.Default.Add, StudioColors.Success, Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.JUDO_WAZARI_HOME, TeamSide.HOME, null); showEventsSheet = false
                            }
                            SheetEventButton("Waza ${matchState.awayTeam.abbreviation}", Icons.Default.Add, Color(0xFF3B82F6), Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.JUDO_WAZARI_AWAY, TeamSide.AWAY, null); showEventsSheet = false
                            }
                        }
                        SheetCategoryTitle("Arbitrage & Pénalités")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("Shido", Icons.Default.Style, StudioColors.Warning, Modifier.weight(1f)) {
                                showEventsSheet = false; pendingPlayerEvent = MatchEventType.JUDO_SHIDO
                            }
                            SheetEventButton("Osaekomi", Icons.Default.Timer, Color(0xFF38BDF8), Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.JUDO_OSAEKOMI, TeamSide.NONE, null); showEventsSheet = false
                            }
                            SheetEventButton("Matte", Icons.Default.Pause, StudioColors.TextSecondary, Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.JUDO_MATTE, TeamSide.NONE, null); showEventsSheet = false
                            }
                        }
                        SheetCategoryTitle("Chrono & Combat")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton(if (matchState.clock.isRunning) "Pause" else "Démarrer", if (matchState.clock.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, StudioColors.Success, Modifier.weight(1f)) {
                                onToggleClock()
                            }
                            SheetEventButton("Golden Score", Icons.Default.Timer, StudioColors.Warning, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.GOLDEN_SCORE); showEventsSheet = false
                            }
                            SheetEventButton("Fin", Icons.Default.Stop, StudioColors.LivePink, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.FULL_TIME); showEventsSheet = false
                            }
                        }
                    }

                    SportType.KUNG_FU -> {
                        SheetCategoryTitle("Points Kung-Fu (+2 / +3)")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("+2 ${matchState.homeTeam.abbreviation}", Icons.Default.Add, StudioColors.Warning, Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.KF_POINT_2_HOME, TeamSide.HOME, null); showEventsSheet = false
                            }
                            SheetEventButton("+2 ${matchState.awayTeam.abbreviation}", Icons.Default.Add, StudioColors.Warning, Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.KF_POINT_2_AWAY, TeamSide.AWAY, null); showEventsSheet = false
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("+3 ${matchState.homeTeam.abbreviation}", Icons.Default.Add, StudioColors.Error, Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.KF_POINT_3_HOME, TeamSide.HOME, null); showEventsSheet = false
                            }
                            SheetEventButton("+3 ${matchState.awayTeam.abbreviation}", Icons.Default.Add, StudioColors.Error, Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.KF_POINT_3_AWAY, TeamSide.AWAY, null); showEventsSheet = false
                            }
                        }
                        SheetCategoryTitle("Arbitrage & Rounds")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("Avert.", Icons.Default.Style, StudioColors.Warning, Modifier.weight(1f)) {
                                showEventsSheet = false; pendingPlayerEvent = MatchEventType.KF_WARNING
                            }
                            SheetEventButton("Sortie", Icons.Default.Flag, StudioColors.TextSecondary, Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.KF_OUT, TeamSide.NONE, null); showEventsSheet = false
                            }
                            SheetEventButton(if (matchState.clock.isRunning) "Pause" else "Démarrer", if (matchState.clock.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, StudioColors.Success, Modifier.weight(1f)) {
                                onToggleClock()
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("R1", Icons.Default.PlayArrow, StudioColors.VioletAccent, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.ROUND_1); showEventsSheet = false
                            }
                            SheetEventButton("R2", Icons.Default.PlayArrow, StudioColors.VioletAccent, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.ROUND_2); showEventsSheet = false
                            }
                            SheetEventButton("R3", Icons.Default.PlayArrow, StudioColors.VioletAccent, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.ROUND_3); showEventsSheet = false
                            }
                            SheetEventButton("Fin", Icons.Default.Stop, StudioColors.LivePink, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.FULL_TIME); showEventsSheet = false
                            }
                        }
                    }

                    SportType.KARATE -> {
                        SheetCategoryTitle("Points Karaté (Waza-ari / Ippon)")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("Waza ${matchState.homeTeam.abbreviation}", Icons.Default.Add, Color(0xFF38BDF8), Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.KARATE_WAZARI_HOME, TeamSide.HOME, null); showEventsSheet = false
                            }
                            SheetEventButton("Waza ${matchState.awayTeam.abbreviation}", Icons.Default.Add, Color(0xFF38BDF8), Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.KARATE_WAZARI_AWAY, TeamSide.AWAY, null); showEventsSheet = false
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("Ippon ${matchState.homeTeam.abbreviation}", Icons.Default.Add, StudioColors.GoldPro, Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.KARATE_IPPON_HOME, TeamSide.HOME, null); showEventsSheet = false
                            }
                            SheetEventButton("Ippon ${matchState.awayTeam.abbreviation}", Icons.Default.Add, StudioColors.GoldPro, Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.KARATE_IPPON_AWAY, TeamSide.AWAY, null); showEventsSheet = false
                            }
                        }
                        SheetCategoryTitle("Arbitrage & Combat")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("Avert. (C)", Icons.Default.Style, StudioColors.Warning, Modifier.weight(1f)) {
                                showEventsSheet = false; pendingPlayerEvent = MatchEventType.KARATE_CHUI
                            }
                            SheetEventButton("Senshu", Icons.Default.Flag, Color(0xFFEC4899), Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.KARATE_SENSHU, TeamSide.NONE, null); showEventsSheet = false
                            }
                            SheetEventButton(if (matchState.clock.isRunning) "Pause" else "Démarrer", if (matchState.clock.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, StudioColors.Success, Modifier.weight(1f)) {
                                onToggleClock()
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("Golden Score", Icons.Default.Timer, StudioColors.Warning, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.GOLDEN_SCORE); showEventsSheet = false
                            }
                            SheetEventButton("Fin", Icons.Default.Stop, StudioColors.LivePink, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.FULL_TIME); showEventsSheet = false
                            }
                        }
                    }

                    SportType.MARATHON, SportType.SEMI_MARATHON -> {
                        SheetCategoryTitle("Progression kilométrique")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("+0.5 km", Icons.AutoMirrored.Filled.DirectionsRun, StudioColors.VioletAccent, Modifier.weight(1f)) {
                                onAdvanceRaceKm(0.5f)
                            }
                            SheetEventButton("+1 km", Icons.AutoMirrored.Filled.DirectionsRun, StudioColors.Success, Modifier.weight(1f)) {
                                onAdvanceRaceKm(1f)
                            }
                            SheetEventButton("+5 km", Icons.AutoMirrored.Filled.DirectionsRun, StudioColors.GoldPro, Modifier.weight(1f)) {
                                onAdvanceRaceKm(5f)
                            }
                        }
                        SheetCategoryTitle("Événements de course")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton("Départ", Icons.Default.PlayArrow, StudioColors.Success, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.RACE_RUNNING); showEventsSheet = false
                            }
                            SheetEventButton("Ravitail.", Icons.Default.LocalDrink, Color(0xFF38BDF8), Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.RACE_WATER_STATION, TeamSide.NONE, null); showEventsSheet = false
                            }
                            SheetEventButton("Sprint", Icons.Default.Timer, Color(0xFFEC4899), Modifier.weight(1f)) {
                                onRecordEvent(MatchEventType.RACE_SPRINT, TeamSide.NONE, null); showEventsSheet = false
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            SheetEventButton(if (matchState.clock.isRunning) "Pause" else "Chrono", if (matchState.clock.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, StudioColors.Success, Modifier.weight(1f)) {
                                onToggleClock()
                            }
                            SheetEventButton("Arrivée", Icons.Default.Stop, StudioColors.LivePink, Modifier.weight(1f)) {
                                onSetPeriod(MatchPeriod.RACE_FINISH); showEventsSheet = false
                            }
                        }
                    }
                }

                if (!activeSport.isRace) {
                    SheetCategoryTitle("Correction du score")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SheetEventButton("-1 ${matchState.homeTeam.abbreviation}", Icons.Default.Block, StudioColors.Error, Modifier.weight(1f)) {
                            onAdjustScore(TeamSide.HOME, -1)
                        }
                        SheetEventButton("+1 ${matchState.homeTeam.abbreviation}", Icons.Default.Add, StudioColors.Success, Modifier.weight(1f)) {
                            onAdjustScore(TeamSide.HOME, +1)
                        }
                        SheetEventButton("-1 ${matchState.awayTeam.abbreviation}", Icons.Default.Block, StudioColors.Error, Modifier.weight(1f)) {
                            onAdjustScore(TeamSide.AWAY, -1)
                        }
                        SheetEventButton("+1 ${matchState.awayTeam.abbreviation}", Icons.Default.Add, StudioColors.LivePink, Modifier.weight(1f)) {
                            onAdjustScore(TeamSide.AWAY, +1)
                        }
                    }
                }

                SheetCategoryTitle("Durée du Replay")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ReplayDurationOption.entries.forEach { opt ->
                        CompactLiveChip(
                            label = opt.label,
                            accent = StudioColors.Success,
                            active = matchState.replay.selectedDuration == opt,
                            onClick = { onSelectReplayDuration(opt) },
                            testTag = "live_replay_dur_${opt.seconds}",
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // --- Event Animation Trigger Sheet (never changes score!) ---
    if (showGraphicsSheet && matchState != null) {
        ModalBottomSheet(
            onDismissRequest = { showGraphicsSheet = false },
            containerColor = StudioColors.BackgroundElevated,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Animations graphiques", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Déclenche uniquement l'animation à l'antenne sans modifier le score officiel.",
                    color = StudioColors.TextSecondary,
                    fontSize = 12.sp,
                )
                val quickAnims = MatchEventType.quickGraphicsFor(matchState.config.sport)
                quickAnims.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { (type, label) ->
                            LiveActionPill(
                                label = label,
                                icon = Icons.Default.AutoAwesome,
                                containerColor = StudioColors.SurfaceCard,
                                borderColor = StudioColors.Success.copy(alpha = 0.45f),
                                onClick = {
                                    onTriggerGraphic(type)
                                    showGraphicsSheet = false
                                },
                                testTag = "live_anim_${type.name.lowercase()}",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // --- Optional Team + Shirt Number Dialog for Cards / Penalty / Substitution ---
    val pendingEv = pendingPlayerEvent
    if (pendingEv != null && matchState != null) {
        var selectedSide by remember { mutableStateOf(TeamSide.HOME) }
        var shirtText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingPlayerEvent = null },
            containerColor = StudioColors.SurfaceCard,
            title = { Text(pendingEv.labelFr, color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        CompactLiveChip(
                            label = matchState.homeTeam.abbreviation,
                            accent = StudioColors.Success,
                            active = selectedSide == TeamSide.HOME,
                            onClick = { selectedSide = TeamSide.HOME },
                            testTag = "event_team_home",
                        )
                        CompactLiveChip(
                            label = matchState.awayTeam.abbreviation,
                            accent = StudioColors.LivePink,
                            active = selectedSide == TeamSide.AWAY,
                            onClick = { selectedSide = TeamSide.AWAY },
                            testTag = "event_team_away",
                        )
                    }
                    OutlinedTextField(
                        value = shirtText,
                        onValueChange = { shirtText = it.filter(Char::isDigit).take(2) },
                        label = { Text("N° joueur (optionnel)", color = StudioColors.TextSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = StudioColors.Success,
                            unfocusedBorderColor = StudioColors.Border,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onRecordEvent(pendingEv, selectedSide, shirtText.takeIf { it.isNotBlank() })
                    pendingPlayerEvent = null
                }) {
                    Text("Valider", color = StudioColors.Success, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPlayerEvent = null }) {
                    Text("Annuler", color = StudioColors.TextSecondary)
                }
            },
        )
    }

    // --- Confirmation Dialog: Edit / Delete Event from Left History Column ---
    val targetEdit = editingEvent
    if (targetEdit != null && matchState != null) {
        RegieEventCorrectionDialog(
            event = targetEdit,
            canEditOrdinarily = !matchState.isMatchFinished,
            onDismiss = { editingEvent = null },
            onSave = { player, shirt, note ->
                onUpdateEventDetails(targetEdit.id, player, shirt, note)
                editingEvent = null
            },
            onDelete = {
                onDeleteEvent(targetEdit.id)
                editingEvent = null
            },
        )
    }

    // --- Stream Health & YouTube Latency Diagnostics Sheet ---
    if (showHealthSheet) {
        ModalBottomSheet(
            onDismissRequest = { showHealthSheet = false },
            containerColor = StudioColors.BackgroundElevated,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.NetworkCheck, contentDescription = null, tint = StudioColors.Success)
                    Spacer(Modifier.width(8.dp))
                    Text("Santé du flux & Latence", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                DiagnosticRow("Plateforme", platformName)
                DiagnosticRow("État", status.phase.name)
                DiagnosticRow(
                    "Spectateurs en simultané",
                    when {
                        !isConfirmedLive -> "Hors direct"
                        !supportsLiveViewerCount -> "Indisponible via RTMP"
                        status.viewerCount != null -> "${status.viewerCount}"
                        status.platform == LivePlatform.YOUTUBE -> "En attente (masqué si privé)"
                        else -> "En attente…"
                    },
                )
                DiagnosticRow("Débit d'envoi mesuré", status.measuredBitrateKbps?.let { "$it kbps" } ?: "En attente…")
                DiagnosticRow("Débit cible configuré", status.configuredBitrateKbps?.let { "$it kbps" } ?: "Auto")
                DiagnosticRow("Images / seconde", status.fps?.let { "$it FPS" } ?: "Auto")
                DiagnosticRow("Intervalle keyframes", "${status.keyframeIntervalSec} s (H.264 / AAC)")
                if (status.reconnectAttempt > 0) {
                    DiagnosticRow("Reconnexions", "${status.reconnectAttempt}/${status.maxReconnectAttempts}")
                }
                DiagnosticRow("Micro", if (micMuted) "Coupé" else "Actif")
                if (pipelineTelemetry != null) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StudioColors.SurfaceCard,
                        border = BorderStroke(1.dp, StudioColors.Border),
                        modifier = Modifier.testTag("health_pipeline_telemetry_card"),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                "Télémétrie pipeline & Replay",
                                color = if (pipelineTelemetry.isGlBudgetHealthy()) StudioColors.Success else StudioColors.Warning,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                            DiagnosticRow("Source active", pipelineTelemetry.mode.label)
                            DiagnosticRow("Résolution sortie", pipelineTelemetry.resolutionLabel())
                            DiagnosticRow(
                                "FPS sortie / cible",
                                if (pipelineTelemetry.outputFps > 0f) {
                                    "%.1f / %d FPS".format(Locale.US, pipelineTelemetry.outputFps, pipelineTelemetry.targetFps)
                                } else {
                                    "Mesure…"
                                },
                            )
                            DiagnosticRow(
                                "Temps GL moy. / max",
                                if (pipelineTelemetry.avgGlFrameMs > 0f) {
                                    "%.1f ms / %.1f ms".format(Locale.US, pipelineTelemetry.avgGlFrameMs, pipelineTelemetry.maxGlFrameMs)
                                } else {
                                    "Mesure…"
                                },
                            )
                            DiagnosticRow("Frames lentes (drops)", "${pipelineTelemetry.slowFramesCount}")
                            DiagnosticRow("CPU processus", "%.1f %%".format(Locale.US, pipelineTelemetry.cpuPercent))
                            DiagnosticRow(
                                "RAM Heap / Tampon",
                                "${pipelineTelemetry.ramUsedMb}/${pipelineTelemetry.ramMaxMb} Mo • Tampon %.1f Mo".format(Locale.US, pipelineTelemetry.bufferRamMb),
                            )
                            if (pipelineTelemetry.replayCaptureMs > 0f || pipelineTelemetry.replayDecodeMs > 0f) {
                                DiagnosticRow(
                                    "Capture / Décodage Replay",
                                    "%.1f ms / %.1f ms".format(Locale.US, pipelineTelemetry.replayCaptureMs, pipelineTelemetry.replayDecodeMs),
                                )
                            }
                            if (pipelineTelemetry.adaptiveThrottleSkips > 0L) {
                                DiagnosticRow(
                                    "Protection LIVE (skips Replay)",
                                    "${pipelineTelemetry.adaptiveThrottleSkips}",
                                )
                            }
                            if (pipelineTelemetry.thumbnailCacheHits + pipelineTelemetry.thumbnailCacheMisses > 0L) {
                                DiagnosticRow(
                                    "Cache miniatures (hits / miss)",
                                    "${pipelineTelemetry.thumbnailCacheHits} / ${pipelineTelemetry.thumbnailCacheMisses}",
                                )
                            }
                            if (pipelineTelemetry.liveBeforeReplay != null || pipelineTelemetry.duringReplay != null || pipelineTelemetry.liveAfterReplay != null) {
                                Spacer(Modifier.height(2.dp))
                                Text("Comparatif AVANT / PENDANT / APRÈS Replay", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                pipelineTelemetry.liveBeforeReplay?.let {
                                    DiagnosticRow("LIVE avant", formatPhaseSummary(it))
                                }
                                pipelineTelemetry.duringReplay?.let {
                                    DiagnosticRow("Pendant REPLAY", formatPhaseSummary(it))
                                }
                                pipelineTelemetry.liveAfterReplay?.let {
                                    DiagnosticRow("LIVE après", formatPhaseSummary(it))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioColors.SurfaceCard,
                    border = BorderStroke(1.dp, StudioColors.Border),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Optimisation latence YouTube", color = StudioColors.Success, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            "• Encodeur mobile (contrôlé par l'app) : H.264 + AAC, keyframes toutes les 2 s, adaptation automatique du débit.\n" +
                                "• Latence YouTube (contrôlée par YouTube) : l'app demande « low » à la création du direct. Pour activer « Ultra-faible », configurez-la dans YouTube Studio.\n" +
                                "• Mesure réelle : filmez un chronomètre ou frappez dans vos mains devant la caméra et comparez avec l'écran d'un spectateur.",
                            color = StudioColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

private fun formatPhaseSummary(snap: PhasePerformanceSnapshot): String =
    "%s • %.1f FPS • %.1f ms GL • %d Mo".format(
        Locale.US,
        snap.resolutionLabel(),
        snap.outputFps,
        snap.avgGlFrameMs,
        snap.ramUsedMb,
    )

@Composable
private fun LiveTopStatusBanner(
    message: String,
    isError: Boolean,
    isLandscape: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isError) Color(0x6B3B1319) else Color(0x5210101C),
        border = BorderStroke(
            width = 0.75.dp,
            color = if (isError) StudioColors.Error.copy(alpha = 0.50f) else StudioColors.Warning.copy(alpha = 0.35f),
        ),
        modifier = modifier
            .windowInsetsPadding(
                if (isLandscape) {
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                } else {
                    WindowInsets.statusBars
                },
            )
            .padding(top = 4.dp, start = 12.dp, end = 12.dp)
            .testTag("active_live_top_status_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isError) {
                CircularProgressIndicator(
                    modifier = Modifier.size(10.dp),
                    strokeWidth = 1.5.dp,
                    color = StudioColors.Warning.copy(alpha = 0.85f),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = message,
                color = if (isError) StudioColors.Error.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.78f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LiveStatusBadge(
    status: ActiveBroadcastStatus,
    isConfirmedLive: Boolean,
    isError: Boolean,
) {
    val badgeBg = when {
        isConfirmedLive -> StudioColors.LiveBadge
        isError -> StudioColors.Error
        else -> StudioColors.Warning
    }
    val badgeText = when (status.phase) {
        BroadcastLifecyclePhase.LIVE -> "LIVE"
        BroadcastLifecyclePhase.PREPARING_PLATFORM -> "PRÉPARATION"
        BroadcastLifecyclePhase.CONNECTING_ENCODER -> "CONNEXION"
        BroadcastLifecyclePhase.WAITING_FOR_PLATFORM -> "EN ATTENTE"
        BroadcastLifecyclePhase.RECONNECTING -> "RECONNEXION"
        BroadcastLifecyclePhase.ERROR -> "ERREUR"
        else -> "EN VEILLE"
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = badgeBg,
        modifier = Modifier.testTag("active_live_badge"),
    ) {
        Text(
            text = badgeText,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp,
            letterSpacing = 0.7.sp,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun LiveViewerCountPill(
    viewerCount: Int?,
    onClick: (() -> Unit)?,
) {
    val label = viewerCount?.toString() ?: "—"
    val description = if (viewerCount != null) {
        "$viewerCount spectateurs en direct"
    } else {
        "Spectateurs en direct en attente"
    }
    val tint = if (viewerCount != null) StudioColors.LiveRed else StudioColors.TextMuted
    val borderColor = if (viewerCount != null) StudioColors.LiveRed.copy(alpha = 0.65f) else StudioColors.BorderSubtle
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Visibility,
                contentDescription = description,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                style = MaterialTheme.typography.labelSmall.tabular(),
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(10.dp),
            color = StudioColors.GlassDark,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("active_live_viewer_pill"),
            content = content,
        )
    } else {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = StudioColors.GlassDark,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.testTag("active_live_viewer_pill"),
            content = content,
        )
    }
}

@Composable
private fun LiveActionPill(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.2.dp, borderColor),
        modifier = modifier
            .height(48.dp)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = borderColor, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(4.dp))
            Text(text = label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
        }
    }
}

@Composable
private fun LiveIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = StudioColors.SurfaceCard,
        border = BorderStroke(1.dp, if (enabled) StudioColors.Border else StudioColors.BorderSubtle),
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) Color.White else StudioColors.TextMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CompactLiveChip(
    label: String,
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    icon: ImageVector? = null,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (active) accent.copy(alpha = 0.28f) else StudioColors.SurfaceCard,
        border = BorderStroke(1.dp, if (active) accent else StudioColors.Border),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
            }
            Text(text = label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SheetCategoryTitle(title: String) {
    Text(
        text = title,
        color = StudioColors.Success,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun SheetEventButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = StudioColors.SurfaceCard.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier.height(50.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

private fun formatCompactBitrate(kbps: Int?): String = when {
    kbps == null || kbps <= 0 -> "—"
    kbps >= 1000 -> "%.1fM".format(Locale.US, kbps / 1000f)
    else -> "${kbps}k"
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = StudioColors.TextSecondary, fontSize = 13.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
private fun LiveBarIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
    activeTint: Color = Color.White,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = StudioColors.GlassCircle,
        border = BorderStroke(1.dp, StudioColors.BorderSubtle),
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = activeTint,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
private fun LiveBarItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = StudioColors.TextPrimary,
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = label,
            color = StudioColors.TextSecondary,
            fontSize = 10.sp,
            maxLines = 1,
        )
    }
}
