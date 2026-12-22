package com.vivid.feature.streaming.ui.studio.regie

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.ui.studio.tabular

/**
 * Minimal auto-hiding floating HUD shown in Immersive Fullscreen mode:
 * displays only Score, Match Clock, Period, LIVE/REPLAY badge, and a discrete Exit button.
 */
@Composable
fun RegieImmersiveHud(
    matchState: MatchState?,
    isConfirmedLive: Boolean,
    isReplaying: Boolean,
    onExitImmersive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("regie_immersive_hud"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0x99060A16),
            border = BorderStroke(0.75.dp, RegieColors.BorderSubtle),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val badgeColor = when {
                    isReplaying -> RegieColors.ReplayCyan
                    isConfirmedLive -> RegieColors.LiveRed
                    else -> Color(0xFFF59E0B)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(badgeColor),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isReplaying) "REPLAY" else if (isConfirmedLive) "LIVE" else "EN ATTENTE",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                if (matchState != null) {
                    Text(
                        text = "${matchState.homeTeam.abbreviation} ${matchState.homeScore} – ${matchState.awayScore} ${matchState.awayTeam.abbreviation}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.labelLarge.tabular(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = RegieColors.ClockNeon,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = matchState.clock.formatClock(isRace = matchState.config.sport.isRace),
                            color = RegieColors.ClockNeon,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                        )
                    }
                    Text(
                        text = matchState.clock.period.shortLabelFor(matchState.config.sport),
                        color = RegieColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Surface(
            onClick = onExitImmersive,
            shape = RoundedCornerShape(10.dp),
            color = Color(0x99060A16),
            border = BorderStroke(0.75.dp, RegieColors.BorderSubtle),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("regie_exit_immersive_button"),
        ) {
            Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.FullscreenExit,
                    contentDescription = "Retour à la régie",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
