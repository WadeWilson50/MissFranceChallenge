package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import com.example.data.model.getCandidateCumulativeScore
import com.example.data.model.getCandidateRoundAverage
import com.example.ui.components.CandidatePortrait
import com.example.ui.theme.GalaBgDark
import com.example.ui.theme.GalaGold
import com.example.ui.theme.GoldGradientBrush
import com.example.ui.theme.LocalGalaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RankingTabScreen(
    evening: EveningState,
    filterRound: String,
    onFilterChange: (String) -> Unit,
    onOpenLightbox: (Int) -> Unit
) {
    val gala = LocalGalaColors.current
    val filters = listOf(
        "all" to "Cumulé",
        "tour1" to "Tour 1",
        "tour2" to "Tour 2",
        "tour3" to "Tour 3"
    )

    val ranked = remember(evening, filterRound) {
        evening.candidates.map { c ->
            val sc = if (filterRound == "all") {
                evening.getCandidateCumulativeScore(c.id)
            } else {
                evening.getCandidateRoundAverage(filterRound, c.id)
            }
            c to sc
        }.sortedByDescending { it.second }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Classement Général du Jury",
                style = MaterialTheme.typography.headlineSmall,
                color = gala.textPrimary
            )

            Surface(
                color = gala.card,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.border(1.dp, gala.cardBorder, RoundedCornerShape(999.dp))
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    filters.forEach { (id, label) ->
                        val active = filterRound == id
                        Surface(
                            color = if (active) Color.Transparent else Color.Transparent,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .then(if (active) Modifier.background(GoldGradientBrush) else Modifier)
                                .clickable { onFilterChange(id) }
                                .testTag("ranking_filter_$id")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (active) GalaBgDark else gala.textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ranked.forEachIndexed { idx, (cand, score) ->
                val isTop3 = idx < 3 && score > 0.0
                Surface(
                    color = if (isTop3) gala.gold.copy(alpha = 0.12f) else gala.card,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isTop3) GalaGold.copy(alpha = 0.45f) else gala.cardBorder,
                            RoundedCornerShape(18.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .then(
                                    if (idx == 0) Modifier.background(GoldGradientBrush)
                                    else Modifier.background(gala.elevated)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (idx == 0) GalaBgDark else gala.textPrimary
                            )
                        }

                        CandidatePortrait(
                            candidate = cand,
                            width = 44.dp,
                            height = 52.dp,
                            initialsFontSize = 13.sp,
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
                            if (cand.name.isNotBlank()) {
                                Text(
                                    text = cand.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = gala.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Text(
                            text = "${String.format("%.1f", score)} pts",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = gala.gold
                        )
                    }
                }
            }
        }
    }
}
