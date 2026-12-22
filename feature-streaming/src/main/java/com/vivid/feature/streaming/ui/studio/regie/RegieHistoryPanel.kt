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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.match.MatchEvent
import com.vivid.feature.streaming.match.MatchEventType
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.match.TeamSide
import com.vivid.feature.streaming.ui.studio.tabular
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val EVENT_TIME_FORMAT = SimpleDateFormat("HH:mm", Locale.FRANCE)

/**
 * Independent Left Column — Chronological match event history with vertical timeline rail,
 * exact match minute, recorded wall-clock time, team, optional animation badge, and
 * confirmation-protected correction/deletion dialog.
 */
@Composable
fun RegieHistoryPanel(
    matchState: MatchState,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onSelectEventForEdit: (MatchEvent) -> Unit,
    onOpenFullHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAll by remember { mutableStateOf(false) }
    val sortedEvents = remember(matchState.events) {
        matchState.events.sortedByDescending { it.timestampMs }
    }
    val displayedEvents = if (showAll) sortedEvents else sortedEvents.take(6)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = RegieColors.PanelBg,
        border = BorderStroke(1.dp, RegieColors.BorderSlate),
        modifier = modifier
            .fillMaxHeight()
            .testTag("regie_history_panel"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onToggleCollapse),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = RegieColors.TextPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Historique du match",
                        color = RegieColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = if (collapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                    contentDescription = if (collapsed) "Ouvrir l'historique" else "Réduire l'historique",
                    tint = RegieColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }

            if (!collapsed) {
                Spacer(Modifier.height(4.dp))
                if (displayedEvents.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.SportsSoccer,
                                contentDescription = null,
                                tint = RegieColors.TextMuted,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Aucun événement",
                                color = RegieColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Les buts, cartons et actions\napparaîtront ici.",
                                color = RegieColors.TextMuted,
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        itemsIndexed(displayedEvents, key = { _, ev -> ev.id }) { index, event ->
                            val isLatest = index == 0 && !event.isCancelled
                            RegieTimelineRow(
                                event = event,
                                matchState = matchState,
                                highlighted = isLatest,
                                onClick = { onSelectEventForEdit(event) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        onClick = {
                            if (sortedEvents.size > 6) {
                                showAll = !showAll
                            } else {
                                onOpenFullHistory()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = RegieColors.CardBg,
                        border = BorderStroke(1.dp, RegieColors.BorderSlate),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .testTag("regie_history_more_button"),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (showAll && sortedEvents.size > 6) "Réduire" else "Voir plus",
                                color = RegieColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = if (showAll && sortedEvents.size > 6) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = RegieColors.TextSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegieTimelineRow(
    event: MatchEvent,
    matchState: MatchState,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val dotColor = eventAccentColor(event.type)
    val teamLabel = when (event.teamSide) {
        TeamSide.HOME -> matchState.homeTeam.abbreviation
        TeamSide.AWAY -> matchState.awayTeam.abbreviation
        TeamSide.NONE -> ""
    }
    val wallTime = remember(event.timestampMs) {
        runCatching { EVENT_TIME_FORMAT.format(Date(event.timestampMs)) }.getOrDefault("")
    }
    val cardBg = if (highlighted) {
        Color(0x3316A34A)
    } else {
        Color.Transparent
    }
    val border = if (highlighted) {
        BorderStroke(1.dp, RegieColors.BorderGreen.copy(alpha = 0.65f))
    } else {
        null
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = cardBg,
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("regie_event_${event.id}"),
    ) {
        Row(
            modifier = Modifier
                .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(12.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .fillMaxHeight()
                        .background(RegieColors.BorderSlate.copy(alpha = 0.7f)),
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (event.isCancelled) RegieColors.TextMuted else dotColor),
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = event.formatMinute(),
                color = if (event.isCancelled) RegieColors.TextMuted else RegieColors.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelSmall.tabular(),
                modifier = Modifier.width(30.dp),
            )
            EventBadgeIcon(type = event.type, tint = dotColor)
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildString {
                        append(event.type.labelFr)
                        if (teamLabel.isNotBlank()) append(" $teamLabel")
                    },
                    color = if (event.isCancelled) RegieColors.TextMuted else RegieColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (event.isCancelled) TextDecoration.LineThrough else TextDecoration.None,
                )
                val meta = listOfNotNull(
                    event.formatPlayer(),
                    event.note?.takeIf { it.isNotBlank() },
                    wallTime.takeIf { it.isNotBlank() },
                    if (!event.replayClipPath.isNullOrBlank()) "Replay" else null,
                    if (event.isCancelled) "Annulé" else null,
                ).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        color = RegieColors.TextSecondary,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun EventBadgeIcon(type: MatchEventType, tint: Color) {
    when (type) {
        MatchEventType.YELLOW_CARD, MatchEventType.RED_CARD, MatchEventType.BLUE_CARD -> {
            Box(
                modifier = Modifier
                    .width(9.dp)
                    .height(13.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(tint),
            )
        }
        MatchEventType.SUBSTITUTION -> {
            Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        }
        MatchEventType.CORNER, MatchEventType.OFFSIDE -> {
            Icon(Icons.Default.Flag, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        }
        MatchEventType.INSTANT_REPLAY -> {
            Icon(Icons.Default.Replay, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        }
        MatchEventType.MATCH_START, MatchEventType.HALF_TIME, MatchEventType.SECOND_HALF_START, MatchEventType.FULL_TIME -> {
            Icon(Icons.Default.Timer, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        }
        else -> {
            Icon(Icons.Default.SportsSoccer, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        }
    }
}

fun eventAccentColor(type: MatchEventType): Color = when (type) {
    MatchEventType.GOAL_HOME, MatchEventType.GOAL_AWAY, MatchEventType.CORNER -> RegieColors.BorderGreen
    MatchEventType.YELLOW_CARD -> RegieColors.YellowCard
    MatchEventType.RED_CARD, MatchEventType.CANCEL_GOAL, MatchEventType.FULL_TIME -> RegieColors.BorderRed
    MatchEventType.SUBSTITUTION -> Color(0xFF38BDF8)
    MatchEventType.PENALTY -> RegieColors.BorderViolet
    MatchEventType.OFFSIDE, MatchEventType.FREE_KICK -> Color(0xFFF59E0B)
    MatchEventType.INSTANT_REPLAY -> RegieColors.ReplayCyan
    else -> RegieColors.BorderBlue
}

/**
 * Confirmation-guarded correction dialog for editing or deleting a past timeline event.
 */
@Composable
fun RegieEventCorrectionDialog(
    event: MatchEvent,
    canEditOrdinarily: Boolean,
    onDismiss: () -> Unit,
    onSave: (playerName: String?, shirtNumber: String?, note: String?) -> Unit,
    onDelete: () -> Unit,
) {
    var shirtText by remember(event.id) { mutableStateOf(event.shirtNumber.orEmpty()) }
    var noteText by remember(event.id) { mutableStateOf(event.note.orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RegieColors.CardBg,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Edit, contentDescription = null, tint = RegieColors.BorderBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${event.type.labelFr} (${event.formatMinute()})",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (confirmDelete) {
                    Text(
                        text = "Confirmer la suppression définitive de cet événement ?",
                        color = RegieColors.BorderRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                } else {
                    if (!canEditOrdinarily) {
                        Text(
                            text = "Match terminé : correction enregistrée avec confirmation.",
                            color = RegieColors.YellowCard,
                            fontSize = 11.sp,
                        )
                    }
                    OutlinedTextField(
                        value = shirtText,
                        onValueChange = { shirtText = it.filter(Char::isDigit).take(2) },
                        label = { Text("N° joueur", color = RegieColors.TextSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RegieColors.BorderBlue,
                            unfocusedBorderColor = RegieColors.BorderSlate,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                        ),
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(60) },
                        label = { Text("Note / commentaire", color = RegieColors.TextSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RegieColors.BorderBlue,
                            unfocusedBorderColor = RegieColors.BorderSlate,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                        ),
                    )
                }
            }
        },
        confirmButton = {
            if (confirmDelete) {
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("regie_confirm_delete_event"),
                ) {
                    Text("Supprimer", color = RegieColors.BorderRed, fontWeight = FontWeight.Bold)
                }
            } else {
                TextButton(
                    onClick = { onSave(event.playerName, shirtText.takeIf { it.isNotBlank() }, noteText.takeIf { it.isNotBlank() }) },
                    modifier = Modifier.testTag("regie_confirm_save_event"),
                ) {
                    Text("Enregistrer", color = RegieColors.BorderGreen, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!confirmDelete) {
                    TextButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.testTag("regie_delete_event_trigger"),
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = RegieColors.BorderRed, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Supprimer", color = RegieColors.BorderRed, fontSize = 12.sp)
                    }
                }
                TextButton(onClick = { if (confirmDelete) confirmDelete = false else onDismiss() }) {
                    Text("Annuler", color = RegieColors.TextSecondary)
                }
            }
        },
    )
}
