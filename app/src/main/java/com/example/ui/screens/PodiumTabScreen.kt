package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.EveningState
import com.example.data.model.getCandidateById
import com.example.data.model.getCandidateCumulativeScore
import com.example.ui.components.CandidatePortrait
import com.example.ui.theme.GalaBgDark
import com.example.ui.theme.GalaGold
import com.example.ui.theme.GoldGradientBrush
import com.example.ui.theme.LocalGalaColors

@Composable
fun PodiumTabScreen(
    evening: EveningState,
    onOpenTvResults: () -> Unit,
    onOpenGrandBilan: () -> Unit,
    onSharePdf: () -> Unit,
    onOpenLightbox: (Int) -> Unit
) {
    val gala = LocalGalaColors.current
    val ranked = remember(evening) {
        evening.candidates.sortedByDescending { evening.getCandidateCumulativeScore(it.id) }
    }
    val slots = listOf(
        Triple("Miss France", evening.podium.missFrance, ranked.getOrNull(0)),
        Triple("1ère Dauphine", evening.podium.dauphine1, ranked.getOrNull(1)),
        Triple("2ème Dauphine", evening.podium.dauphine2, ranked.getOrNull(2)),
        Triple("3ème Dauphine", evening.podium.dauphine3, ranked.getOrNull(3)),
        Triple("4ème Dauphine", evening.podium.dauphine4, ranked.getOrNull(4))
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Gala Hero Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, GalaGold.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_gala_banner),
                contentDescription = "Scène finale Miss France",
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(GalaBgDark.copy(alpha = 0.35f), GalaBgDark.copy(alpha = 0.92f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_crown_icon),
                    contentDescription = "Couronne",
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Crop
                )
                Text(
                    text = evening.editionTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Le Podium Sacré & Récapitulatif de la Soirée",
                    style = MaterialTheme.typography.labelSmall,
                    color = gala.champagne,
                    textAlign = TextAlign.Center
                )
            }
        }

        // 5 Podium Cards
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            slots.forEachIndexed { idx, (title, officialId, fallback) ->
                val cand = evening.getCandidateById(officialId) ?: fallback
                val isWinner = idx == 0
                Surface(
                    color = if (isWinner) gala.gold.copy(alpha = 0.16f) else gala.card,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            if (isWinner) 1.5.dp else 1.dp,
                            if (isWinner) GalaGold else gala.cardBorder,
                            RoundedCornerShape(22.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (cand != null) {
                            CandidatePortrait(
                                candidate = cand,
                                width = if (isWinner) 64.dp else 48.dp,
                                height = if (isWinner) 80.dp else 60.dp,
                                initialsFontSize = if (isWinner) 18.sp else 14.sp,
                                enableZoom = true,
                                onZoomClick = { onOpenLightbox(cand.id) }
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 1.6.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = if (isWinner) gala.gold else gala.textSecondary
                            )
                            Text(
                                text = cand?.region ?: "À définir",
                                style = if (isWinner) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                                color = gala.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (cand != null && cand.name.isNotBlank()) {
                                Text(
                                    text = cand.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = gala.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (cand != null) {
                            Text(
                                text = "${String.format("%.1f", evening.getCandidateCumulativeScore(cand.id))} pts",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = gala.gold
                            )
                        }
                    }
                }
            }
        }

        // Action Buttons
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenTvResults,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = gala.elevated,
                        contentColor = gala.textPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .border(1.dp, gala.cardBorder, RoundedCornerShape(16.dp))
                        .testTag("podium_edit_tv_button")
                ) {
                    Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = gala.gold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Modifier Podium TV", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }

                Button(
                    onClick = onOpenGrandBilan,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = gala.elevated,
                        contentColor = gala.textPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .border(1.dp, gala.cardBorder, RoundedCornerShape(16.dp))
                        .testTag("podium_grand_bilan_button")
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = gala.gold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Grand Bilan", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }
            }

            Button(
                onClick = onSharePdf,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(GoldGradientBrush)
                    .testTag("share_palmares_pdf_button")
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, tint = GalaBgDark, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Partager Bilan PDF",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = GalaBgDark
                )
            }
        }
    }
}
