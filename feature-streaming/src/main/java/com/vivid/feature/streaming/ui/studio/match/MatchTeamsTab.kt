package com.vivid.feature.streaming.ui.studio.match

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.match.Team
import com.vivid.feature.streaming.match.TeamSide
import com.vivid.feature.streaming.ui.studio.StudioColors
import java.util.UUID

/**
 * Dedicated library tab to create, edit, save, and reuse teams with their full data
 * (name, abbreviation, logo, colors, league, coach, stadium, and player roster).
 */
@Composable
fun MatchTeamsTab(
    state: MatchState,
    onSaveTeam: (Team) -> Unit,
    onSaveCurrentTeam: (TeamSide) -> Unit,
    onDeleteTeam: (String) -> Unit,
    onApplyTeam: (Team, TeamSide) -> Unit,
    onImportSavedTeamLogo: (String, Uri) -> Unit,
) {
    var editingTeam by remember { mutableStateOf<Team?>(null) }
    var deletingTeam by remember { mutableStateOf<Team?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var pendingLogoTeamId by remember { mutableStateOf<String?>(null) }

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val teamId = pendingLogoTeamId
        pendingLogoTeamId = null
        if (uri != null && teamId != null) {
            onImportSavedTeamLogo(teamId, uri)
        }
    }

    val filteredTeams = remember(state.savedTeams, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            state.savedTeams
        } else {
            state.savedTeams.filter { team ->
                team.name.contains(q, ignoreCase = true) ||
                    team.abbreviation.contains(q, ignoreCase = true) ||
                    team.league.contains(q, ignoreCase = true) ||
                    team.coach.contains(q, ignoreCase = true)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Quick action header card
        MatchSectionCard(title = "Bibliothèque d'équipes (${state.savedTeams.size})") {
            Text(
                text = "Enregistrez vos clubs (logo, couleurs, stade, coach, joueurs) pour les charger en 1 clic dans chaque nouveau match.",
                color = StudioColors.TextSecondary,
                fontSize = 12.sp,
            )
            Surface(
                onClick = {
                    editingTeam = Team(
                        id = "team_${UUID.randomUUID().toString().take(8)}",
                        name = "",
                        abbreviation = "",
                        primaryColorHex = "#22C55E",
                        secondaryColorHex = "#FFFFFF",
                    )
                },
                shape = RoundedCornerShape(14.dp),
                color = StudioColors.VioletStart,
                border = BorderStroke(1.dp, StudioColors.VioletEnd),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("teams_add_new_button"),
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Nouvelle équipe",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = { onSaveCurrentTeam(TeamSide.HOME) },
                    shape = RoundedCornerShape(12.dp),
                    color = StudioColors.SurfaceCardAlt,
                    border = BorderStroke(1.dp, StudioColors.Border),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("teams_save_current_home_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = null,
                            tint = StudioColors.Success,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Sauver ${state.homeTeam.abbreviation}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Surface(
                    onClick = { onSaveCurrentTeam(TeamSide.AWAY) },
                    shape = RoundedCornerShape(12.dp),
                    color = StudioColors.SurfaceCardAlt,
                    border = BorderStroke(1.dp, StudioColors.Border),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("teams_save_current_away_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = null,
                            tint = StudioColors.TikTokCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Sauver ${state.awayTeam.abbreviation}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (state.savedTeams.size >= 3) {
            StudioMatchTextField(
                label = "Rechercher une équipe",
                value = searchQuery,
                onValueChange = { searchQuery = it },
                testTag = "teams_search_input",
            )
        }

        if (filteredTeams.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = StudioColors.SurfaceCard,
                border = BorderStroke(1.dp, StudioColors.Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(StudioColors.VioletSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = StudioColors.VioletEnd,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Text(
                        text = if (state.savedTeams.isEmpty()) "Aucune équipe sauvegardée" else "Aucun résultat",
                        color = StudioColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (state.savedTeams.isEmpty()) {
                            "Créez vos équipes ou sauvegardez celles du match actuel pour les réutiliser instantanément."
                        } else {
                            "Essayez un autre nom ou une autre abréviation."
                        },
                        color = StudioColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                }
            }
        } else {
            filteredTeams.forEach { team ->
                SavedTeamCard(
                    team = team,
                    onAssignHome = { onApplyTeam(team, TeamSide.HOME) },
                    onAssignAway = { onApplyTeam(team, TeamSide.AWAY) },
                    onPickLogo = {
                        pendingLogoTeamId = team.id
                        logoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onEdit = { editingTeam = team },
                    onDelete = { deletingTeam = team },
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    editingTeam?.let { initial ->
        TeamEditorDialog(
            initialTeam = initial,
            onDismiss = { editingTeam = null },
            onSave = { updated ->
                onSaveTeam(updated)
                editingTeam = null
            },
        )
    }

    deletingTeam?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingTeam = null },
            containerColor = StudioColors.SurfaceCard,
            titleContentColor = StudioColors.TextPrimary,
            textContentColor = StudioColors.TextSecondary,
            title = { Text("Supprimer l'équipe ?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "L'équipe « ${target.name} » sera retirée de votre bibliothèque sauvegardée.",
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTeam(target.id)
                        deletingTeam = null
                    },
                    modifier = Modifier.testTag("team_delete_confirm_button"),
                ) {
                    Text("Supprimer", color = StudioColors.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTeam = null }) {
                    Text("Annuler", color = StudioColors.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun SavedTeamCard(
    team: Team,
    onAssignHome: () -> Unit,
    onAssignAway: () -> Unit,
    onPickLogo: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val primary = parseHexOrDefault(team.primaryColorHex, StudioColors.VioletStart)
    val secondary = parseHexOrDefault(team.secondaryColorHex, Color.White)
    val playerCount = remember(team.players) {
        team.players
            .lines()
            .map { it.trim() }
            .count { it.isNotEmpty() }
    }
    val metaLine = listOfNotNull(
        team.league.takeIf { it.isNotBlank() },
        team.stadium.takeIf { it.isNotBlank() },
        team.coach.takeIf { it.isNotBlank() }?.let { "Coach: $it" },
        playerCount.takeIf { it > 0 }?.let { "$it joueur${if (it > 1) "s" else ""}" },
    ).joinToString(" • ")

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.SurfaceCard,
        border = BorderStroke(1.dp, StudioColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_team_card_${team.id}"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TeamLogoDot(team = team, sizeDp = 48f)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = team.name,
                            color = StudioColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = StudioColors.SurfaceCardAlt,
                            border = BorderStroke(1.dp, StudioColors.Border),
                        ) {
                            Text(
                                text = team.abbreviation,
                                color = StudioColors.TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(primary)
                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                        )
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(secondary)
                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                        )
                        if (metaLine.isNotBlank()) {
                            Text(
                                text = metaLine,
                                color = StudioColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onPickLogo,
                    modifier = Modifier.testTag("team_logo_button_${team.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = "Importer le logo",
                        tint = StudioColors.TikTokCyan,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("team_edit_button_${team.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Modifier l'équipe",
                        tint = StudioColors.TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("team_delete_button_${team.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Supprimer l'équipe",
                        tint = StudioColors.Error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = onAssignHome,
                    shape = RoundedCornerShape(10.dp),
                    color = StudioColors.SuccessSoft,
                    border = BorderStroke(1.dp, StudioColors.Success.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("team_assign_home_${team.id}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Mettre Domicile",
                            color = StudioColors.Success,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Surface(
                    onClick = onAssignAway,
                    shape = RoundedCornerShape(10.dp),
                    color = StudioColors.VioletSoft,
                    border = BorderStroke(1.dp, StudioColors.VioletAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("team_assign_away_${team.id}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Mettre Extérieur",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamEditorDialog(
    initialTeam: Team,
    onDismiss: () -> Unit,
    onSave: (Team) -> Unit,
) {
    var name by remember(initialTeam.id) { mutableStateOf(initialTeam.name) }
    var abbr by remember(initialTeam.id) { mutableStateOf(initialTeam.abbreviation) }
    var primaryHex by remember(initialTeam.id) { mutableStateOf(initialTeam.primaryColorHex) }
    var secondaryHex by remember(initialTeam.id) { mutableStateOf(initialTeam.secondaryColorHex) }
    var league by remember(initialTeam.id) { mutableStateOf(initialTeam.league) }
    var coach by remember(initialTeam.id) { mutableStateOf(initialTeam.coach) }
    var stadium by remember(initialTeam.id) { mutableStateOf(initialTeam.stadium) }
    var players by remember(initialTeam.id) { mutableStateOf(initialTeam.players) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.SurfaceCard,
        titleContentColor = StudioColors.TextPrimary,
        title = {
            Text(
                text = if (initialTeam.name.isBlank()) "Nouvelle équipe" else "Modifier l'équipe",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioMatchTextField(
                        label = "Nom du club *",
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.weight(2f),
                        testTag = "team_editor_name",
                    )
                    StudioMatchTextField(
                        label = "Abrév.",
                        value = abbr,
                        onValueChange = { abbr = it.take(4).uppercase() },
                        modifier = Modifier.weight(1f),
                        testTag = "team_editor_abbr",
                    )
                }
                ColorSwatchRow(
                    label = "Couleur principale",
                    selectedHex = primaryHex,
                    onSelect = { primaryHex = it },
                )
                ColorSwatchRow(
                    label = "Couleur secondaire",
                    selectedHex = secondaryHex,
                    onSelect = { secondaryHex = it },
                )
                StudioMatchTextField(
                    label = "Championnat / Division",
                    value = league,
                    onValueChange = { league = it },
                    testTag = "team_editor_league",
                )
                StudioMatchTextField(
                    label = "Entraîneur / Coach",
                    value = coach,
                    onValueChange = { coach = it },
                    testTag = "team_editor_coach",
                )
                StudioMatchTextField(
                    label = "Stade habituel",
                    value = stadium,
                    onValueChange = { stadium = it },
                    testTag = "team_editor_stadium",
                )
                OutlinedTextField(
                    value = players,
                    onValueChange = { players = it },
                    label = { Text("Joueurs (1 par ligne, ex: #10 Benali)", fontSize = 12.sp) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = StudioColors.SurfaceInput,
                        unfocusedContainerColor = StudioColors.SurfaceInput,
                        focusedBorderColor = StudioColors.VioletAccent,
                        unfocusedBorderColor = StudioColors.Border,
                        focusedTextColor = StudioColors.TextPrimary,
                        unfocusedTextColor = StudioColors.TextPrimary,
                        focusedLabelColor = StudioColors.VioletEnd,
                        unfocusedLabelColor = StudioColors.TextSecondary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("team_editor_players"),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    onSave(
                        initialTeam.copy(
                            name = name.trim(),
                            abbreviation = abbr.trim().ifBlank { name.trim().take(3) }.take(4).uppercase(),
                            primaryColorHex = primaryHex,
                            secondaryColorHex = secondaryHex,
                            league = league.trim(),
                            coach = coach.trim(),
                            stadium = stadium.trim(),
                            players = players.trim(),
                        ),
                    )
                },
                modifier = Modifier.testTag("team_editor_save_button"),
            ) {
                Text(
                    text = "Enregistrer",
                    color = if (name.trim().isNotEmpty()) StudioColors.Success else StudioColors.TextMuted,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = StudioColors.TextSecondary)
            }
        },
    )
}
