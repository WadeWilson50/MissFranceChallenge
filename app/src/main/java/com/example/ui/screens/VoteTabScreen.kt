package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.model.EveningState
import com.example.data.model.ReactionType
import com.example.data.model.formatScore
import com.example.data.model.getActiveCandidates
import com.example.data.model.getCandidateRoundAverage
import com.example.data.model.getQualifierTargetCount
import com.example.data.model.getVoterQualifiers
import com.example.data.model.getVoterRoundScore
import com.example.data.model.hasHalfPoint
import com.example.data.model.isAdminVoter
import com.example.data.model.isVoterValidated
import com.example.ui.components.CandidatePortrait
import com.example.ui.components.GalaCrownBadgeIcon
import com.example.ui.theme.GalaBgDark
import com.example.ui.theme.GalaChampagne
import com.example.ui.theme.GalaEmerald
import com.example.ui.theme.GalaEmeraldLight
import com.example.ui.theme.GalaGold
import com.example.ui.theme.GalaRose
import com.example.ui.theme.GalaRoseLight
import com.example.ui.theme.GalaSlate400
import com.example.ui.theme.GoldGradientBrush
import com.example.ui.theme.LocalGalaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoteTabScreen(
    evening: EveningState,
    currentCardIndex: Int,
    onSelectCardIndex: (Int) -> Unit,
    onStepCard: (Int) -> Unit,
    onSetScore: (Int, Double?) -> Unit,
    onToggleHalfPoint: (Int) -> Unit,
    onSendReaction: (Int, ReactionType) -> Unit,
    onToggleQualifier: (Int) -> Unit,
    onOpenLightbox: (Int) -> Unit
) {
    val gala = LocalGalaColors.current
    val pool = remember(evening.round, evening.candidates, evening.top15Ids, evening.top5Ids) {
        evening.getActiveCandidates()
    }
    if (pool.isEmpty()) return

    val safeIndex = currentCardIndex.coerceIn(0, pool.lastIndex)
    val cand = pool[safeIndex]
    val rk = evening.round
    val voter = evening.activeVoter
    val myScore = evening.getVoterRoundScore(rk, voter, cand.id)
    val t1Score = if (rk != "tour1") evening.getVoterRoundScore("tour1", voter, cand.id) else null
    val groupAvg = evening.getCandidateRoundAverage(rk, cand.id)
    val myQualList = evening.getVoterQualifiers(rk, voter)
    val isQualified = myQualList.contains(cand.id)
    val pickPos = myQualList.indexOf(cand.id)
    val podiumShort = listOf("Miss France", "1ʳᵉ Dauph.", "2ᵉ Dauph.", "3ᵉ Dauph.", "4ᵉ Dauph.")
    val candReactions = evening.reactions[cand.id.toString()].orEmpty()
    val hasHalf = myScore?.hasHalfPoint() == true
    val qualTarget = getQualifierTargetCount(rk)
    val isQuotaReached = qualTarget > 0 && myQualList.size >= qualTarget
    val isLockedVote = evening.isVoterValidated(rk, voter)

    var dropdownExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 620.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Candidate Selector + Progress
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { dropdownExpanded = true }
                        .border(1.dp, gala.cardBorder, RoundedCornerShape(14.dp))
                        .testTag("candidate_selector_dropdown"),
                    color = gala.card,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val scoreLabel = myScore?.let { " (${formatScore(it)}/10)" } ?: ""
                        Text(
                            text = "${safeIndex + 1}. ${cand.region}$scoreLabel",
                            style = MaterialTheme.typography.labelLarge,
                            color = gala.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "Choisir une candidate",
                            tint = gala.gold
                        )
                    }
                }
                DropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false },
                    modifier = Modifier
                        .background(gala.card)
                        .heightIn(max = 360.dp)
                ) {
                    pool.forEachIndexed { idx, item ->
                        val sc = evening.getVoterRoundScore(rk, voter, item.id)
                        val scStr = sc?.let { " (${formatScore(it)}/10)" } ?: ""
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "${idx + 1}. ${item.region}$scStr",
                                    color = if (idx == safeIndex) gala.gold else gala.textPrimary,
                                    fontWeight = if (idx == safeIndex) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                dropdownExpanded = false
                                onSelectCardIndex(idx)
                            }
                        )
                    }
                }
            }

            Surface(
                color = gala.gold.copy(alpha = 0.15f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.border(1.dp, gala.gold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            ) {
                Text(
                    text = "${safeIndex + 1} / ${pool.size}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = gala.gold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }

        // Main Candidate Gala Card
        Surface(
            color = gala.card,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, gala.cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Row: Portrait + Identity + Score
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    CandidatePortrait(
                        candidate = cand,
                        width = 86.dp,
                        height = 104.dp,
                        initialsFontSize = 22.sp,
                        enableZoom = true,
                        onZoomClick = { onOpenLightbox(cand.id) },
                        modifier = Modifier.testTag("vote_candidate_portrait")
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "CANDIDATE N°${cand.id}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.8.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = gala.gold
                        )
                        Text(
                            text = cand.region,
                            style = MaterialTheme.typography.headlineSmall,
                            color = gala.textPrimary
                        )
                        val infoParts = listOf(cand.name, cand.age, cand.height)
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")
                        if (infoParts.isNotBlank()) {
                            Text(
                                text = infoParts,
                                style = MaterialTheme.typography.bodyMedium,
                                color = gala.textSecondary
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = myScore?.let { formatScore(it) } ?: "—",
                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = gala.gold
                            )
                            Text(
                                text = "/10",
                                style = MaterialTheme.typography.labelSmall,
                                color = gala.textSecondary,
                                modifier = Modifier.padding(bottom = 4.dp, start = 2.dp)
                            )
                        }
                        Text(
                            text = "Moy. jury : ${if (groupAvg > 0) String.format("%.1f", groupAvg) else "—"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = gala.textSecondary
                        )
                    }
                }

                // Tour 1 score recall banner on Tour 2 / Tour 3
                if (t1Score != null) {
                    Surface(
                        color = gala.gold.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, gala.gold.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Note Tour 1 : ${formatScore(t1Score)}/10",
                                style = MaterialTheme.typography.labelLarge,
                                color = gala.champagne
                            )
                            if (myScore == null) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(GoldGradientBrush)
                                        .clickable { onSetScore(cand.id, t1Score) }
                                        .testTag("reuse_t1_score_button")
                                ) {
                                    Text(
                                        text = "Reprendre",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = GalaBgDark,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Reactions
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReactionChipButton(
                            label = "Coup de Cœur",
                            icon = Icons.Rounded.Favorite,
                            tint = GalaRoseLight,
                            containerColor = GalaRose.copy(alpha = 0.16f),
                            borderColor = GalaRose.copy(alpha = 0.35f),
                            onClick = { onSendReaction(cand.id, ReactionType.COEUR) },
                            testTag = "reaction_coeur_button"
                        )
                        ReactionChipButton(
                            label = "Éblouissante",
                            icon = Icons.Rounded.AutoAwesome,
                            tint = gala.gold,
                            containerColor = gala.gold.copy(alpha = 0.16f),
                            borderColor = gala.gold.copy(alpha = 0.35f),
                            onClick = { onSendReaction(cand.id, ReactionType.CANON) },
                            testTag = "reaction_canon_button"
                        )
                        ReactionChipButton(
                            label = "Bad Buzz",
                            icon = Icons.Rounded.ThumbDown,
                            tint = gala.textSecondary,
                            containerColor = gala.elevated,
                            borderColor = gala.cardBorder,
                            onClick = { onSendReaction(cand.id, ReactionType.BOF) },
                            testTag = "reaction_bof_button"
                        )
                    }
                    if (candReactions.isNotEmpty()) {
                        Text(
                            text = candReactions.joinToString(" • ") { "${it.voter}: ${it.label}" },
                            style = MaterialTheme.typography.labelSmall,
                            color = gala.champagne
                        )
                    }
                }

                // Scoring Pad 0..10 + 0.5pt
                Surface(
                    color = gala.background,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, gala.cardBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (evening.isAdminVoter(voter)) {
                                    GalaCrownBadgeIcon(
                                        tint = gala.gold,
                                        contentDescription = "Administrateur",
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Text(
                                    text = "NOTE DE $voter (/10)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = gala.textSecondary
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (hasHalf) Color.Transparent else gala.elevated,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .then(
                                            if (hasHalf) Modifier.background(GoldGradientBrush)
                                            else Modifier.border(1.dp, gala.cardBorder, RoundedCornerShape(10.dp))
                                        )
                                        .clickable { onToggleHalfPoint(cand.id) }
                                        .testTag("half_point_button")
                                ) {
                                    Text(
                                        text = "+ 0,5 pt",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = if (hasHalf) GalaBgDark else gala.champagne,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                if (myScore != null) {
                                    Text(
                                        text = "Effacer",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = GalaRoseLight,
                                        modifier = Modifier
                                            .clickable { onSetScore(cand.id, null) }
                                            .padding(horizontal = 4.dp, vertical = 4.dp)
                                            .testTag("clear_score_button")
                                    )
                                }
                            }
                        }

                        // Row 0..5
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (0..5).forEach { n ->
                                val active = myScore == n.toDouble() || myScore == n + 0.5
                                ScoreNumberButton(
                                    number = n,
                                    active = active,
                                    onClick = { onSetScore(cand.id, n.toDouble()) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Row 6..10
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (6..10).forEach { n ->
                                val active = myScore == n.toDouble() || myScore == n + 0.5
                                ScoreNumberButton(
                                    number = n,
                                    active = active,
                                    onClick = { onSetScore(cand.id, n.toDouble()) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Other Jurors' scores row
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "JURY :",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = gala.textSecondary,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    evening.voters.forEach { v ->
                        val s = evening.getVoterRoundScore(rk, v, cand.id)
                        val isMe = v == voter
                        val isAdmin = evening.isAdminVoter(v)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isMe) gala.gold.copy(alpha = 0.20f) else gala.elevated,
                            modifier = Modifier.border(
                                1.dp,
                                if (isMe) gala.gold.copy(alpha = 0.45f) else gala.cardBorder,
                                RoundedCornerShape(999.dp)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isAdmin) {
                                    GalaCrownBadgeIcon(
                                        tint = if (isMe) gala.champagne else gala.gold,
                                        contentDescription = "Administrateur",
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Text(
                                    text = "$v : ${s?.let { formatScore(it) } ?: "—"}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isMe) FontWeight.ExtraBold else FontWeight.SemiBold
                                    ),
                                    color = if (isMe) gala.champagne else if (s != null) gala.textPrimary else GalaSlate400
                                )
                            }
                        }
                    }
                }

                // Qualifier / Podium quick-toggle button (hidden only in podium final)
                if (qualTarget > 0) {
                    val enabled = isQualified || (!isQuotaReached && !isLockedVote)
                    val label = when {
                        isQualified && rk == "tour3" ->
                            "Dans mon Podium (${podiumShort.getOrElse(pickPos) { "#${pickPos + 1}" }}) • ${myQualList.size}/$qualTarget"
                        isQualified ->
                            "Dans mon pronostic ${if (rk == "tour1") "Top 12" else "Top 5"} (${myQualList.size}/$qualTarget)"
                        isLockedVote -> "Pronostic verrouillé"
                        isQuotaReached -> "Quota complet ($qualTarget/$qualTarget) — Retirez une Miss pour modifier"
                        rk == "tour3" -> "Ajouter à mon Podium Top 5 (${myQualList.size}/$qualTarget)"
                        else -> "Ajouter à mon pronostic ${if (rk == "tour1") "Top 12" else "Top 5"} (${myQualList.size}/$qualTarget)"
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            isQualified -> GalaEmerald.copy(alpha = 0.18f)
                            !enabled -> gala.elevated.copy(alpha = 0.45f)
                            else -> gala.elevated
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                1.dp,
                                when {
                                    isQualified -> GalaEmerald.copy(alpha = 0.5f)
                                    else -> gala.cardBorder
                                },
                                RoundedCornerShape(16.dp)
                            )
                            .clickable(enabled = enabled) { onToggleQualifier(cand.id) }
                            .testTag("toggle_qualifier_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when {
                                    isQualified -> Icons.Rounded.CheckCircle
                                    !enabled -> Icons.Rounded.Lock
                                    else -> Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = null,
                                tint = when {
                                    isQualified -> GalaEmeraldLight
                                    !enabled -> GalaSlate400
                                    else -> gala.textPrimary
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = when {
                                    isQualified -> GalaEmeraldLight
                                    !enabled -> GalaSlate400
                                    else -> gala.textPrimary
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Previous / Next Navigation
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = { onStepCard(-1) },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = gala.card,
                    contentColor = gala.textPrimary
                ),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .border(1.dp, gala.cardBorder, RoundedCornerShape(18.dp))
                    .testTag("prev_candidate_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Précédente", style = MaterialTheme.typography.labelLarge)
            }

            Button(
                onClick = { onStepCard(1) },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = GalaBgDark
                ),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(GoldGradientBrush)
                    .testTag("next_candidate_button")
            ) {
                Text(
                    "Suivante",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = GalaBgDark
                )
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = GalaBgDark)
            }
        }
    }
}

@Composable
private fun ScoreNumberButton(
    number: Int,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gala = LocalGalaColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) Color.Transparent else gala.elevated,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (active) Modifier.background(GoldGradientBrush)
                else Modifier.border(1.dp, gala.cardBorder, RoundedCornerShape(12.dp))
            )
            .clickable(onClick = onClick)
            .testTag("score_btn_$number")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = if (active) GalaBgDark else gala.textPrimary
            )
        }
    }
}

@Composable
private fun ReactionChipButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    containerColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .border(1.dp, borderColor, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = tint
            )
        }
    }
}
