package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EveningState
import com.example.data.model.formatScore
import com.example.data.model.getActiveCandidates
import com.example.data.model.getCandidateRoundAverage
import com.example.data.model.getVoterRoundScore
import com.example.data.model.hasVoterScoredCandidate
import com.example.ui.components.CandidatePortrait
import com.example.ui.theme.GalaBgDark
import com.example.ui.theme.GoldGradientBrush
import com.example.ui.theme.LocalGalaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GridTabScreen(
    evening: EveningState,
    searchQuery: String,
    filterUnvotedOnly: Boolean,
    isLoadingGithub: Boolean = false,
    onSearchChange: (String) -> Unit,
    onToggleUnvoted: () -> Unit,
    onSelectCandidate: (Int) -> Unit,
    onOpenLightbox: (Int) -> Unit,
    onSyncFromGithub: () -> Unit = {}
) {
    val gala = LocalGalaColors.current
    val rk = if (evening.round == "podium") "tour3" else evening.round
    val voter = evening.activeVoter
    val pool = remember(evening.round, evening.candidates, evening.top15Ids, evening.top5Ids) {
        evening.getActiveCandidates()
    }
    val filtered = remember(pool, searchQuery, filterUnvotedOnly, evening.scores, voter, rk) {
        pool.filter { c ->
            val matchSearch = searchQuery.isBlank() ||
                c.region.contains(searchQuery, ignoreCase = true) ||
                c.name.contains(searchQuery, ignoreCase = true)
            val matchUnvoted = !filterUnvotedOnly || !evening.hasVoterScoredCandidate(rk, voter, c.id)
            matchSearch && matchUnvoted
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text("Rechercher une région ou un prénom...", style = MaterialTheme.typography.bodyMedium)
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = gala.textSecondary)
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = gala.card,
                    unfocusedContainerColor = gala.card,
                    focusedBorderColor = gala.gold,
                    unfocusedBorderColor = gala.cardBorder,
                    focusedTextColor = gala.textPrimary,
                    unfocusedTextColor = gala.textPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .widthIn(min = 220.dp)
                    .testTag("grid_search_input")
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (filterUnvotedOnly) Color.Transparent else gala.card,
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .then(
                        if (filterUnvotedOnly) Modifier.background(GoldGradientBrush)
                        else Modifier.border(1.dp, gala.cardBorder, RoundedCornerShape(16.dp))
                    )
                    .clickable(onClick = onToggleUnvoted)
                    .testTag("filter_unvoted_button")
            ) {
                Text(
                    text = "Non notées uniquement",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (filterUnvotedOnly) GalaBgDark else gala.textPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = gala.card,
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, gala.gold.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .clickable(enabled = !isLoadingGithub, onClick = onSyncFromGithub)
                    .testTag("grid_sync_official_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isLoadingGithub) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = gala.gold,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = "Actualiser la liste officielle",
                            tint = gala.gold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = if (isLoadingGithub) "Chargement..." else "Liste officielle",
                        style = MaterialTheme.typography.labelLarge,
                        color = gala.gold
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Surface(
                color = gala.card,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, gala.cardBorder, RoundedCornerShape(20.dp))
            ) {
                Text(
                    text = "Aucune candidate ne correspond à votre filtre.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = gala.textSecondary,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                filtered.forEach { cand ->
                    val mySc = evening.getVoterRoundScore(rk, voter, cand.id)
                    val avgSc = evening.getCandidateRoundAverage(rk, cand.id)
                    Surface(
                        color = gala.card,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, gala.cardBorder, RoundedCornerShape(18.dp))
                            .clickable { onSelectCandidate(cand.id) }
                            .testTag("grid_candidate_card_${cand.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CandidatePortrait(
                                candidate = cand,
                                width = 48.dp,
                                height = 56.dp,
                                initialsFontSize = 14.sp,
                                enableZoom = true,
                                onZoomClick = { onOpenLightbox(cand.id) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cand.region,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = MaterialTheme.typography.titleLarge.fontFamily
                                    ),
                                    color = gala.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = cand.name.ifBlank { "Candidate" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = gala.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = mySc?.let { "${formatScore(it)}/10" } ?: "—/10",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (mySc != null) gala.gold else gala.textSecondary
                                )
                                Text(
                                    text = "Moy: ${if (avgSc > 0) String.format("%.1f", avgSc) else "—"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = gala.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
