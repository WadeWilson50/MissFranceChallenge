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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EveningState
import com.example.data.model.computeTourForecastStats
import com.example.data.model.formatScore
import com.example.data.model.getActiveCandidates
import com.example.data.model.getQualifierTargetCount
import com.example.data.model.getVoterQualifiers
import com.example.data.model.getVoterRoundScore
import com.example.data.model.isAdminVoter
import com.example.data.model.isVoterValidated
import com.example.ui.components.CandidatePortrait
import com.example.ui.components.GalaCrownBadgeIcon
import com.example.ui.theme.GalaBgDark
import com.example.ui.theme.GalaEmerald
import com.example.ui.theme.GalaEmeraldLight
import com.example.ui.theme.GalaGold
import com.example.ui.theme.GoldGradientBrush
import com.example.ui.theme.LocalGalaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QualifiersTabScreen(
    evening: EveningState,
    onToggleQualifier: (Int) -> Unit,
    onMoveOrder: (Int, Int) -> Unit,
    onAutoSelect: () -> Unit,
    onOpenRecap: () -> Unit,
    onUnlock: () -> Unit,
    onOpenGrandBilan: () -> Unit
) {
    val gala = LocalGalaColors.current
    if (evening.round == "podium") {
        val t1Stats = remember(evening) { evening.computeTourForecastStats("tour1") }
        val t2Stats = remember(evening) { evening.computeTourForecastStats("tour2") }
        val t3Stats = remember(evening) { evening.computeTourForecastStats("tour3") }

        Surface(
            color = gala.card,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .border(1.dp, gala.cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = gala.gold,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "Bilan des Pronostics du Jury",
                    style = MaterialTheme.typography.headlineSmall,
                    color = gala.textPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Score cumulé de chaque membre face aux annonces officielles TF1 :",
                    style = MaterialTheme.typography.bodyMedium,
                    color = gala.textSecondary,
                    textAlign = TextAlign.Center
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    evening.voters.forEach { v ->
                        val s1 = t1Stats?.results?.firstOrNull { it.voter == v }
                        val s2 = t2Stats?.results?.firstOrNull { it.voter == v }
                        val s3 = t3Stats?.results?.firstOrNull { it.voter == v }
                        val totalPts = (s1?.totalPoints ?: 0) + (s2?.totalPoints ?: 0) + (s3?.totalPoints ?: 0)
                        Surface(
                            color = gala.elevated,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, gala.cardBorder, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (evening.isAdminVoter(v)) {
                                        GalaCrownBadgeIcon(
                                            tint = gala.gold,
                                            contentDescription = "Administrateur",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = v,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = gala.textPrimary
                                    )
                                }
                                Text(
                                    text = "Top 12 : ${s1?.hitsCount ?: 0}/12 • Top 5 : ${s2?.hitsCount ?: 0}/5 • Finale : ${s3?.exactCount ?: 0}/5 ($totalPts pts)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = gala.gold
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onOpenGrandBilan,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(GoldGradientBrush)
                        .heightIn(min = 48.dp)
                        .testTag("open_grand_bilan_button")
                ) {
                    Text(
                        text = "Voir le Grand Bilan & Champion",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = GalaBgDark
                    )
                }
            }
        }
        return
    }

    val rk = evening.round
    val voter = evening.activeVoter
    val target = getQualifierTargetCount(rk)
    val selected = evening.getVoterQualifiers(rk, voter)
    val isLocked = evening.isVoterValidated(rk, voter)
    val isTour3 = rk == "tour3"
    val isQuotaFull = selected.size >= target
    val podiumTitles = listOf("👑 Miss France", "🥈 1ʳᵉ Dauphine", "🥉 2ᵉ Dauphine", "4. 3ᵉ Dauphine", "5. 4ᵉ Dauphine")

    val basePool = remember(evening.round, evening.candidates, evening.top15Ids, evening.top5Ids) {
        evening.getActiveCandidates()
    }
    val pool = remember(basePool, selected, isTour3) {
        if (isTour3) {
            selected.mapNotNull { id -> basePool.firstOrNull { it.id == id } } +
                basePool.filter { !selected.contains(it.id) }
        } else {
            basePool
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header & Actions
        Surface(
            color = gala.card,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, gala.cardBorder, RoundedCornerShape(22.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (evening.isAdminVoter(voter)) {
                        GalaCrownBadgeIcon(
                            tint = gala.gold,
                            contentDescription = "Administrateur",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = if (isTour3) "Mon Podium Final Ordonné ($voter)" else "Pronostic de $voter : Top $target",
                        style = MaterialTheme.typography.titleLarge,
                        color = gala.textPrimary
                    )
                }
                Text(
                    text = when {
                        isTour3 -> "Ordonnez vos 5 finalistes de Miss France à 4ᵉ Dauphine avec les flèches ↑ ↓"
                        isQuotaFull -> "Quota atteint ($target/$target) : décochez une Miss si vous souhaitez changer votre sélection."
                        else -> "Sélectionnez exactement $target candidates que vous pensez voir qualifiées sur TF1."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = gala.textSecondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    val isComplete = selected.size == target
                    Surface(
                        color = if (isComplete) GalaEmerald.copy(alpha = 0.2f) else gala.gold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.border(
                            1.dp,
                            if (isComplete) GalaEmerald.copy(alpha = 0.45f) else gala.gold.copy(alpha = 0.35f),
                            RoundedCornerShape(12.dp)
                        )
                    ) {
                        Text(
                            text = "${selected.size} / $target",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (isComplete) GalaEmeraldLight else gala.gold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }

                    if (!isLocked) {
                        Surface(
                            color = gala.elevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, gala.cardBorder, RoundedCornerShape(12.dp))
                                .clickable(onClick = onAutoSelect)
                                .testTag("auto_select_qualifiers_button")
                        ) {
                            Text(
                                text = if (isTour3) "Pré-remplir selon mes notes" else "Auto selon mes notes",
                                style = MaterialTheme.typography.labelLarge,
                                color = gala.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }

                        Surface(
                            color = if (isComplete) Color.Transparent else gala.elevated.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .then(
                                    if (isComplete) Modifier.background(GoldGradientBrush) else Modifier
                                )
                                .clickable(enabled = isComplete, onClick = onOpenRecap)
                                .testTag("validate_qualifiers_button")
                        ) {
                            Text(
                                text = if (isTour3) "Valider mon Podium" else "Valider mon pronostic",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (isComplete) GalaBgDark else gala.textSecondary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    } else {
                        Surface(
                            color = Color(0xFFF59E0B).copy(alpha = 0.2f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .clickable(onClick = onUnlock)
                                .testTag("unlock_qualifiers_button")
                        ) {
                            Text(
                                text = "Déverrouiller",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFFCD34D),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Candidate Selection List
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            pool.forEach { cand ->
                val rankIdx = selected.indexOf(cand.id)
                val checked = rankIdx >= 0
                val isBlockedCard = !checked && (isQuotaFull || isLocked)
                val mySc = evening.getVoterRoundScore(rk, voter, cand.id)

                Surface(
                    color = if (checked) gala.gold.copy(alpha = 0.14f) else gala.card,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isBlockedCard) 0.45f else 1f)
                        .clip(RoundedCornerShape(18.dp))
                        .border(
                            1.dp,
                            if (checked) GalaGold else gala.cardBorder,
                            RoundedCornerShape(18.dp)
                        )
                        .clickable(enabled = !isBlockedCard) { onToggleQualifier(cand.id) }
                        .testTag("qualifier_card_${cand.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CandidatePortrait(
                            candidate = cand,
                            width = 44.dp,
                            height = 52.dp,
                            initialsFontSize = 13.sp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            if (isTour3 && checked) {
                                Text(
                                    text = podiumTitles.getOrElse(rankIdx) { "#${rankIdx + 1}" },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = gala.gold
                                )
                            }
                            Text(
                                text = cand.region,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = MaterialTheme.typography.titleLarge.fontFamily
                                ),
                                color = if (checked) gala.gold else gala.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${cand.name} • Note : ${mySc?.let { "${formatScore(it)}/10" } ?: "—"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = gala.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isTour3 && checked && !isLocked) {
                            IconButton(
                                onClick = { onMoveOrder(cand.id, -1) },
                                enabled = rankIdx > 0,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(gala.elevated)
                                    .testTag("move_up_${cand.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Monter",
                                    tint = if (rankIdx > 0) gala.gold else gala.textSecondary.copy(alpha = 0.3f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onMoveOrder(cand.id, 1) },
                                enabled = rankIdx < selected.lastIndex,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(gala.elevated)
                                    .testTag("move_down_${cand.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Descendre",
                                    tint = if (rankIdx < selected.lastIndex) gala.gold else gala.textSecondary.copy(alpha = 0.3f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .then(
                                    if (checked) Modifier.background(GoldGradientBrush)
                                    else Modifier.border(1.5.dp, gala.cardBorder, CircleShape)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (checked) {
                                if (isTour3) {
                                    Text(
                                        text = "${rankIdx + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                                        color = GalaBgDark
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Sélectionnée",
                                        tint = GalaBgDark,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
