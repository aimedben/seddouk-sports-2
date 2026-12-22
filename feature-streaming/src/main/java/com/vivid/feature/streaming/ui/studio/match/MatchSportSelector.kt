package com.vivid.feature.streaming.ui.studio.match

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.SportsHandball
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vivid.feature.streaming.match.RaceLiveState
import com.vivid.feature.streaming.match.SportCategory
import com.vivid.feature.streaming.match.SportType
import com.vivid.feature.streaming.ui.studio.StudioColors

internal fun sportCategoryIcon(category: SportCategory): ImageVector = when (category) {
    SportCategory.FOOTBALL -> Icons.Default.SportsSoccer
    SportCategory.HANDBALL -> Icons.Default.SportsHandball
    SportCategory.MARTIAL_ARTS -> Icons.Default.SportsMartialArts
    SportCategory.RUNNING -> Icons.AutoMirrored.Filled.DirectionsRun
}

internal fun sportIcon(sport: SportType): ImageVector = sportCategoryIcon(sport.category)

/**
 * Grouped sport selector keeping Football as the primary sport while surfacing
 * Handball, Martial Arts (Judo, Kung-Fu, Karaté under ONE category), and
 * Road Running (Marathon & Semi-marathon).
 */
@Composable
fun SportCategorySelectorCard(
    selectedSport: SportType,
    onSelectSport: (SportType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeCategory = selectedSport.category
    MatchSectionCard(title = "Sport / Discipline", modifier = modifier) {
        Text(
            text = "Football par défaut. Choisissez une catégorie pour adapter automatiquement le score, le chronomètre et les événements.",
            color = StudioColors.TextSecondary,
            fontSize = 11.sp,
            lineHeight = 15.sp,
        )
        SportSelectorContent(
            selectedSport = selectedSport,
            activeCategory = activeCategory,
            onSelectSport = onSelectSport,
        )
    }
}

@Composable
internal fun SportPickerDialog(
    selectedSport: SportType,
    onSelectSport: (SportType) -> Unit,
    onDismiss: () -> Unit,
) {
    var currentSelection by remember(selectedSport) { mutableStateOf(selectedSport) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.SurfaceCard,
        titleContentColor = StudioColors.TextPrimary,
        textContentColor = StudioColors.TextSecondary,
        title = { Text("Choisir le sport", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Judo, Kung-Fu et Karaté sont regroupés sous Arts martiaux. Marathon et Semi-marathon sous Course / Marathon.",
                    fontSize = 12.sp,
                    color = StudioColors.TextSecondary,
                )
                SportSelectorContent(
                    selectedSport = currentSelection,
                    activeCategory = currentSelection.category,
                    onSelectSport = { currentSelection = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSelectSport(currentSelection)
                    onDismiss()
                },
                modifier = Modifier.testTag("sport_picker_confirm"),
            ) {
                Text("Appliquer", color = StudioColors.Success, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = StudioColors.TextSecondary)
            }
        },
    )
}

@Composable
private fun SportSelectorContent(
    selectedSport: SportType,
    activeCategory: SportCategory,
    onSelectSport: (SportType) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Primary category chips (2x2 grid so every chip has generous touch area)
        SportCategory.entries.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { category ->
                    val isSelected = activeCategory == category
                    val accent = parseHexOrDefault(category.sports.first().accentHex, StudioColors.VioletAccent)
                    Surface(
                        onClick = {
                            if (selectedSport.category != category) {
                                onSelectSport(category.sports.first())
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) accent.copy(alpha = 0.22f) else StudioColors.SurfaceCardAlt,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) accent else StudioColors.Border,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("sport_category_${category.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = sportCategoryIcon(category),
                                contentDescription = null,
                                tint = if (isSelected) accent else StudioColors.TextSecondary,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = category.labelFr,
                                color = if (isSelected) Color.White else StudioColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Sub-discipline selector when a grouped category is active (Arts martiaux or Course / Marathon)
        if (activeCategory.sports.size > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (activeCategory == SportCategory.MARTIAL_ARTS) {
                        "Discipline (Arts martiaux)"
                    } else {
                        "Format de course"
                    },
                    color = StudioColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    activeCategory.sports.forEach { sport ->
                        val active = selectedSport == sport
                        val accent = parseHexOrDefault(sport.accentHex, StudioColors.VioletAccent)
                        val label = if (sport.isRace) {
                            "${sport.labelFr} (${RaceLiveState.formatKm(sport.defaultRaceDistanceKm)})"
                        } else {
                            sport.labelFr
                        }
                        Surface(
                            onClick = { onSelectSport(sport) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) accent.copy(alpha = 0.28f) else StudioColors.SurfaceInput,
                            border = BorderStroke(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) accent else StudioColors.Border,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sport_type_${sport.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (active) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(5.dp))
                                }
                                Text(
                                    text = label,
                                    color = if (active) Color.White else StudioColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
