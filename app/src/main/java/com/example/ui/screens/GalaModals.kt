package com.example.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.Candidate
import com.example.data.model.DEFAULT_CANDIDATES
import com.example.data.model.EveningState
import com.example.data.model.LastValidationEvent
import com.example.data.model.VoterProfile
import com.example.data.model.computeTourForecastStats
import com.example.data.model.getActiveCandidates
import com.example.data.model.getCandidateById
import com.example.data.model.getCandidateCumulativeScore
import com.example.data.model.getQualifierTargetCount
import com.example.data.model.getVoterProfileSafe
import com.example.data.model.getVoterQualifiers
import com.example.data.model.isAdminVoter
import com.example.data.model.isVoterValidated
import com.example.data.model.resolvedAdminVoter
import com.example.data.model.sanitizeVoterName
import com.example.ui.components.CandidatePortrait
import com.example.ui.components.GalaCrownBadgeIcon
import com.example.ui.components.VoterAvatarBadge
import com.example.ui.theme.GalaBgDark
import com.example.ui.theme.GalaChampagne
import com.example.ui.theme.GalaEmerald
import com.example.ui.theme.GalaEmeraldLight
import com.example.ui.theme.GalaGold
import com.example.ui.theme.GalaRose
import com.example.ui.theme.GalaRoseLight
import com.example.ui.theme.GalaSky
import com.example.ui.theme.GalaSlate400
import com.example.ui.theme.GoldGradientBrush
import com.example.ui.theme.LocalGalaColors
import com.example.ui.viewmodel.ActiveModal
import com.example.ui.viewmodel.MissFranceUiState
import com.example.ui.viewmodel.MissFranceViewModel
import com.example.ui.viewmodel.SyncStatus
import com.example.util.GalaAudioPlayer
import com.example.util.ImageUtils
import com.example.util.PdfExporter
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun GalaModalsHost(
    uiState: MissFranceUiState,
    viewModel: MissFranceViewModel
) {
    val modal = uiState.activeModal
    if (modal is ActiveModal.None) return

    val context = LocalContext.current

    when (modal) {
        ActiveModal.ControlDrawer -> ControlDrawerDialog(
            uiState = uiState,
            onDismiss = { viewModel.closeModal() },
            onOpenOfficialTv = {
                viewModel.closeModal()
                viewModel.openOfficialTvResultsModal()
            },
            onRoundSelected = { viewModel.setRound(it) },
            onOpenCandidatesManager = { viewModel.openModal(ActiveModal.CandidatesManager) },
            onToggleSound = { viewModel.toggleSound() },
            onPlayIntro = {
                GalaAudioPlayer.playIntroMusic(context, uiState.evening.soundEnabled)
            },
            onToggleTheme = { viewModel.toggleTheme() },
            onOpenReset = { viewModel.openModal(ActiveModal.ResetConfirm) },
            onRunSimulation = { viewModel.runFullElectionSimulation() },
            exportEveningJson = { viewModel.exportFullEveningJson() },
            importEveningJson = { viewModel.importFullEveningJson(it) },
            showToast = { viewModel.showToast(it) }
        )

        ActiveModal.SyncSalon -> SyncSalonDialog(
            uiState = uiState,
            onDismiss = { viewModel.closeModal() },
            onHostRoom = { viewModel.hostRoom() },
            onJoinRoom = { viewModel.joinRoom(it) },
            onDisconnectRoom = { viewModel.disconnectRoom() }
        )

        ActiveModal.AddVoter -> AddVoterDialog(
            onDismiss = { viewModel.closeModal() },
            onAddVoter = { viewModel.addVoter(it) }
        )

        is ActiveModal.EditProfile -> EditProfileDialog(
            voter = modal.voter,
            isAdmin = uiState.evening.isAdminVoter(modal.voter),
            isLinked = uiState.linkedProfileVoter?.equals(modal.voter, ignoreCase = true) == true,
            existingVoters = uiState.evening.voters,
            initialProfile = uiState.evening.getVoterProfileSafe(modal.voter),
            onDismiss = { viewModel.closeModal() },
            onSave = { newName, bio, avatar ->
                viewModel.saveEditedProfile(modal.voter, newName, bio, avatar)
            }
        )

        ActiveModal.RecapQualifiers -> RecapQualifiersDialog(
            evening = uiState.evening,
            onDismiss = { viewModel.closeModal() },
            onConfirm = { viewModel.confirmQualificationValidation() }
        )

        is ActiveModal.QualificationPopup -> QualificationPopupDialog(
            evening = uiState.evening,
            event = modal.event,
            onDismiss = { viewModel.closeModal() }
        )

        ActiveModal.OfficialTvResults -> OfficialTvResultsDialog(
            evening = uiState.evening,
            selectedIds = uiState.tempTvSelectedIds,
            onDismiss = { viewModel.closeModal() },
            onToggleCandidate = { id, max -> viewModel.toggleTvCandidateSelection(id, max) },
            onConfirm = { viewModel.confirmOfficialTvResults() }
        )

        is ActiveModal.JuryAwards -> JuryAwardsDialog(
            evening = uiState.evening,
            roundKey = modal.roundKey,
            onDismiss = { viewModel.closeModal() },
            onSharePdf = {
                val ok = PdfExporter.generateAndSharePalmaresPdf(context, uiState.evening)
                if (!ok) viewModel.showToast("Erreur lors de la création du PDF.")
            }
        )

        ActiveModal.CandidatesManager -> CandidatesManagerDialog(
            evening = uiState.evening,
            isLoadingOfficial = uiState.isLoadingGithubCandidates,
            officialSummary = uiState.githubSyncSummary,
            officialError = uiState.githubSyncError,
            onLoadOfficialList = { reset ->
                viewModel.syncCandidatesFromGithub(manual = true, resetScores = reset)
            },
            onDismiss = { viewModel.closeModal() },
            onSaveEditionTitle = { viewModel.saveEditionTitle(it) },
            onSaveCandidatesList = { viewModel.saveCandidatesList(it) }
        )

        ActiveModal.ResetConfirm -> ResetConfirmDialog(
            onDismiss = { viewModel.closeModal() },
            onConfirmReset = { clearGuests -> viewModel.executeFullReset(clearGuests) }
        )

        is ActiveModal.PhotoLightbox -> PhotoLightboxDialog(
            evening = uiState.evening,
            candidateId = modal.candidateId,
            onDismiss = { viewModel.closeModal() },
            onNavigate = { delta -> viewModel.navigateLightbox(delta) }
        )

        ActiveModal.None -> Unit
    }
}

@Composable
private fun ControlDrawerDialog(
    uiState: MissFranceUiState,
    onDismiss: () -> Unit,
    onOpenOfficialTv: () -> Unit,
    onRoundSelected: (String) -> Unit,
    onOpenCandidatesManager: () -> Unit,
    onToggleSound: () -> Unit,
    onPlayIntro: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenReset: () -> Unit,
    onRunSimulation: () -> Unit,
    exportEveningJson: () -> String,
    importEveningJson: (String) -> Unit,
    showToast: (String) -> Unit
) {
    val gala = LocalGalaColors.current
    val context = LocalContext.current
    val evening = uiState.evening
    var roundMenuOpen by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(exportEveningJson().toByteArray(Charsets.UTF_8))
                }
                showToast("Sauvegarde exportée !")
            } catch (_: Exception) {
                showToast("Impossible d'exporter le fichier.")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!raw.isNullOrBlank()) {
                    importEveningJson(raw)
                }
            } catch (_: Exception) {
                showToast("Impossible de lire le fichier de sauvegarde.")
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)
        Surface(
            color = gala.card,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .border(1.dp, gala.cardBorder, RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = gala.gold)
                        Text(
                            text = "Régie de l'Émission",
                            style = MaterialTheme.typography.titleLarge,
                            color = gala.textPrimary
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_control_drawer")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = gala.textSecondary)
                    }
                }

                HorizontalDivider(color = gala.cardBorder)

                // Official TV Results Primary CTA
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(GoldGradientBrush)
                        .clickable(onClick = onOpenOfficialTv)
                        .testTag("control_official_tv_button")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = GalaBgDark,
                                modifier = Modifier.size(26.dp)
                            )
                            Column {
                                Text(
                                    text = "Résultats Officiels TV (Admin)",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = GalaBgDark
                                )
                                Text(
                                    text = "Admin : ${evening.resolvedAdminVoter()} • Valider les annonces TF1",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GalaBgDark.copy(alpha = 0.8f)
                                )
                            }
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = GalaBgDark)
                    }
                }

                // Round selector
                val roundLabels = listOf(
                    "tour1" to "Tour 1 (${evening.candidates.size} Miss)",
                    "tour2" to "Tour 2 (Top 12)",
                    "tour3" to "Tour 3 (Top 5)",
                    "podium" to "Podium Final (Sacre)"
                )
                val currentRoundLabel = roundLabels.firstOrNull { it.first == evening.round }?.second ?: "Tour 1"

                Box {
                    Surface(
                        color = gala.elevated,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, gala.cardBorder, RoundedCornerShape(16.dp))
                            .clickable { roundMenuOpen = true }
                            .testTag("control_round_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Layers, contentDescription = null, tint = gala.gold, modifier = Modifier.size(18.dp))
                                Text("Étape en cours", style = MaterialTheme.typography.bodyMedium, color = gala.textPrimary)
                            }
                            Text(
                                text = currentRoundLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = gala.gold
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = roundMenuOpen,
                        onDismissRequest = { roundMenuOpen = false },
                        modifier = Modifier.background(gala.card)
                    ) {
                        roundLabels.forEach { (rk, label) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = label,
                                        color = if (rk == evening.round) gala.gold else gala.textPrimary
                                    )
                                },
                                onClick = {
                                    roundMenuOpen = false
                                    onRoundSelected(rk)
                                }
                            )
                        }
                    }
                }

                // Promotion & Year
                DrawerActionRow(
                    icon = Icons.Rounded.Groups,
                    title = "Promotion & Année (${evening.candidates.size} Miss)",
                    subtitle = "Modifier les candidates, photos et l'année",
                    onClick = onOpenCandidatesManager,
                    testTag = "control_candidates_manager"
                )

                // Sound Toggle + Intro audio preview
                Surface(
                    color = gala.elevated,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, gala.cardBorder, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (evening.soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                    contentDescription = null,
                                    tint = gala.gold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Sons & Effets TV", style = MaterialTheme.typography.bodyMedium, color = gala.textPrimary)
                            }
                            Switch(
                                checked = evening.soundEnabled,
                                onCheckedChange = { onToggleSound() },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = GalaBgDark,
                                    checkedTrackColor = GalaGold
                                ),
                                modifier = Modifier.testTag("control_sound_switch")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = onPlayIntro) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = gala.champagne, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Lancer le thème d'ouverture", color = gala.champagne, style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(onClick = { GalaAudioPlayer.stopIntroMusic() }) {
                                Text("Stop", color = gala.textSecondary, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Theme Toggle
                Surface(
                    color = gala.elevated,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, gala.cardBorder, RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (evening.darkMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                contentDescription = null,
                                tint = gala.gold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (evening.darkMode) "Thème Nuit Velours" else "Thème Lumière Ivoire",
                                style = MaterialTheme.typography.bodyMedium,
                                color = gala.textPrimary
                            )
                        }
                        Switch(
                            checked = evening.darkMode,
                            onCheckedChange = { onToggleTheme() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = GalaBgDark,
                                checkedTrackColor = GalaGold
                            ),
                            modifier = Modifier.testTag("control_theme_switch")
                        )
                    }
                }

                // Simulation Mode (Test full evening)
                DrawerActionRow(
                    icon = Icons.Rounded.AutoFixHigh,
                    title = "Lancer une simulation complète",
                    subtitle = "Générer des notes & le podium pour tester le Bilan PDF",
                    onClick = onRunSimulation,
                    testTag = "control_simulation_button"
                )

                // Evening Backup & Restore via SAF
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { exportLauncher.launch("miss-france-soiree.json") },
                        colors = ButtonDefaults.buttonColors(containerColor = gala.elevated, contentColor = gala.textPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .border(1.dp, gala.cardBorder, RoundedCornerShape(14.dp))
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sauvegarder", style = MaterialTheme.typography.labelSmall)
                    }
                    Button(
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = gala.elevated, contentColor = gala.textPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .border(1.dp, gala.cardBorder, RoundedCornerShape(14.dp))
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restaurer", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Full Reset
                DrawerActionRow(
                    icon = Icons.Rounded.RestartAlt,
                    title = "Remise à Zéro de la Soirée",
                    subtitle = "Effacer notes, pronostics et réinitialiser au Tour 1",
                    tint = GalaRoseLight,
                    onClick = onOpenReset,
                    testTag = "control_reset_button"
                )
            }
        }
    }
}

@Composable
private fun DrawerActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tint: Color? = null,
    onClick: () -> Unit,
    testTag: String
) {
    val gala = LocalGalaColors.current
    val accent = tint ?: gala.gold
    Surface(
        color = gala.elevated,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, gala.cardBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = tint ?: gala.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = gala.textSecondary)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = gala.textSecondary)
        }
    }
}

@Composable
private fun SyncSalonDialog(
    uiState: MissFranceUiState,
    onDismiss: () -> Unit,
    onHostRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onDisconnectRoom: () -> Unit
) {
    val gala = LocalGalaColors.current
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }
    val roomCode = uiState.currentRoomCode

    Dialog(onDismissRequest = onDismiss) {
        BackHandler(onBack = onDismiss)
        Surface(
            color = gala.card,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .border(1.dp, gala.cardBorder, RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = GalaEmeraldLight)
                        Text("Salon Cloud en Direct", style = MaterialTheme.typography.titleLarge, color = gala.textPrimary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = gala.textSecondary)
                    }
                }

                if (roomCode != null) {
                    Surface(
                        color = GalaEmerald.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GalaEmerald.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "CODE DU SALON",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                                color = GalaEmeraldLight
                            )
                            Text(
                                text = roomCode,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 4.sp
                                ),
                                color = gala.textPrimary
                            )
                            Text(
                                text = "${uiState.evening.voters.size} juré(s) dans le salon • " +
                                    when (uiState.syncStatus) {
                                        SyncStatus.CONNECTED -> "Synchronisé en temps réel"
                                        SyncStatus.SYNCING -> "Synchronisation..."
                                        SyncStatus.ERROR -> "Erreur réseau"
                                        SyncStatus.OFFLINE -> "Hors ligne"
                                    },
                                style = MaterialTheme.typography.labelSmall,
                                color = gala.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Rejoins mon jury ${uiState.evening.editionTitle} ! Code du Salon Cloud : $roomCode"
                                    )
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Partager le code du salon"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(GoldGradientBrush)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = GalaBgDark, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Partager", color = GalaBgDark, fontWeight = FontWeight.ExtraBold)
                        }

                        Button(
                            onClick = onDisconnectRoom,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GalaRose.copy(alpha = 0.16f),
                                contentColor = GalaRoseLight
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .border(1.dp, GalaRose.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        ) {
                            Text("Quitter")
                        }
                    }
                } else {
                    Text(
                        text = "Partagez notes, pronostics, réactions et résultats officiels TF1 en direct entre tous les téléphones de la famille.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = gala.textSecondary
                    )

                    Button(
                        onClick = onHostRoom,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(GoldGradientBrush)
                            .testTag("create_salon_button")
                    ) {
                        Text(
                            text = "Créer un nouveau salon Cloud",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = GalaBgDark
                        )
                    }

                    HorizontalDivider(color = gala.cardBorder)

                    Text(
                        text = "REJOINDRE UN SALON EXISTANT",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                        color = gala.gold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it.uppercase().take(12) },
                            placeholder = { Text("Code (ex: 4X9B)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = gala.background,
                                unfocusedContainerColor = gala.background,
                                focusedBorderColor = gala.gold,
                                unfocusedBorderColor = gala.cardBorder,
                                focusedTextColor = gala.textPrimary,
                                unfocusedTextColor = gala.textPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("join_salon_code_input")
                        )

                        Button(
                            onClick = { onJoinRoom(codeInput) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = gala.elevated, contentColor = gala.champagne),
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .border(1.dp, gala.gold.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                .testTag("join_salon_button")
                        ) {
                            Text("Rejoindre", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddVoterDialog(
    onDismiss: () -> Unit,
    onAddVoter: (String) -> Unit
) {
    val gala = LocalGalaColors.current
    var name by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        BackHandler(onBack = onDismiss)
        Surface(
            color = gala.card,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, gala.cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Ajouter un membre du jury", style = MaterialTheme.typography.titleLarge, color = gala.textPrimary)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Prénom de l'invité") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = gala.background,
                        unfocusedContainerColor = gala.background,
                        focusedBorderColor = gala.gold,
                        unfocusedBorderColor = gala.cardBorder,
                        focusedTextColor = gala.textPrimary,
                        unfocusedTextColor = gala.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_voter_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Annuler", color = gala.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onAddVoter(name) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(GoldGradientBrush)
                            .testTag("confirm_add_voter_button")
                    ) {
                        Text("Ajouter", color = GalaBgDark, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditProfileDialog(
    voter: String,
    isAdmin: Boolean,
    isLinked: Boolean,
    existingVoters: List<String>,
    initialProfile: VoterProfile,
    onDismiss: () -> Unit,
    onSave: (newName: String, bio: String, avatar: String?) -> Unit
) {
    val gala = LocalGalaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember(voter) { mutableStateOf(voter) }
    var bio by remember(voter) { mutableStateOf(initialProfile.bio) }
    var avatar by remember(voter) { mutableStateOf(initialProfile.avatar) }

    val cleanCandidateName = sanitizeVoterName(name)
    val isDuplicateName = cleanCandidateName.isNotBlank() && existingVoters.any {
        !it.equals(voter, ignoreCase = true) && it.equals(cleanCandidateName, ignoreCase = true)
    }
    val canSave = cleanCandidateName.isNotBlank() && !isDuplicateName

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                ImageUtils.compressUriToDataUrl(context, uri, maxSize = 240)?.let { avatar = it }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        BackHandler(onBack = onDismiss)
        Surface(
            color = gala.card,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, gala.cardBorder, RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isAdmin) {
                        GalaCrownBadgeIcon(
                            tint = gala.gold,
                            contentDescription = "Administrateur",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "Profil de ${cleanCandidateName.ifBlank { voter }}",
                        style = MaterialTheme.typography.titleLarge,
                        color = gala.textPrimary
                    )
                }

                if (isAdmin) {
                    Surface(
                        color = GalaGold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.border(1.dp, GalaGold.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            GalaCrownBadgeIcon(
                                tint = GalaGold,
                                contentDescription = "Administrateur",
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Administrateur & Créateur du salon",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = GalaChampagne
                            )
                        }
                    }
                }

                if (isLinked) {
                    Surface(
                        color = GalaEmerald.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.border(1.dp, GalaEmeraldLight.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Associé au compte Google",
                                tint = GalaEmeraldLight,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Associé à votre compte Google",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = GalaEmeraldLight
                            )
                        }
                    }
                }

                VoterAvatarBadge(
                    voterName = cleanCandidateName.ifBlank { voter },
                    profile = VoterProfile(avatar = avatar, bio = bio),
                    size = 76.dp,
                    fontSize = 26.sp,
                    isAdmin = isAdmin
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Rounded.AddAPhoto, contentDescription = null, tint = gala.gold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Changer la photo", color = gala.gold)
                    }
                    if (avatar != null) {
                        TextButton(onClick = { avatar = null }) {
                            Text("Retirer", color = GalaRoseLight)
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom du profil") },
                    placeholder = { Text("Ex : CEDRIC, MAMAN...") },
                    singleLine = true,
                    isError = isDuplicateName,
                    supportingText = if (isDuplicateName) {
                        {
                            Text(
                                text = "Ce nom est déjà utilisé par un autre juré.",
                                color = GalaRoseLight
                            )
                        }
                    } else null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = gala.background,
                        unfocusedContainerColor = gala.background,
                        focusedBorderColor = gala.gold,
                        unfocusedBorderColor = gala.cardBorder,
                        focusedTextColor = gala.textPrimary,
                        unfocusedTextColor = gala.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_name_input")
                )

                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Slogan / spécialité du juré") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = gala.background,
                        unfocusedContainerColor = gala.background,
                        focusedBorderColor = gala.gold,
                        unfocusedBorderColor = gala.cardBorder,
                        focusedTextColor = gala.textPrimary,
                        unfocusedTextColor = gala.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_bio_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Annuler", color = gala.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(name, bio, avatar) },
                        enabled = canSave,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            disabledContainerColor = gala.elevated
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .then(if (canSave) Modifier.background(GoldGradientBrush) else Modifier)
                            .testTag("edit_profile_save_button")
                    ) {
                        Text(
                            text = "Enregistrer",
                            color = if (canSave) GalaBgDark else gala.textSecondary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapQualifiersDialog(
    evening: EveningState,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val gala = LocalGalaColors.current
    val rk = evening.round
    val voter = evening.activeVoter
    val picks = evening.getVoterQualifiers(rk, voter)
    val podiumTitles = listOf("Miss France", "1ère Dauphine", "2ème Dauphine", "3ème Dauphine", "4ème Dauphine")

    Dialog(onDismissRequest = onDismiss) {
        BackHandler(onBack = onDismiss)
        Surface(
            color = gala.card,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GalaGold.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (rk == "tour3") "Confirmer mon Podium Final" else "Valider mon pronostic (${picks.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = gala.textPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (evening.isAdminVoter(voter)) {
                        GalaCrownBadgeIcon(
                            tint = gala.gold,
                            contentDescription = "Administrateur",
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = "Juré : $voter • Une fois validé, votre pronostic est verrouillé et partagé avec la famille.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = gala.textSecondary
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    picks.forEachIndexed { idx, id ->
                        val cand = evening.getCandidateById(id) ?: return@forEachIndexed
                        val prefix = if (rk == "tour3") podiumTitles.getOrElse(idx) { "#${idx + 1}" } else "#${idx + 1}"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(gala.elevated)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$prefix • ${cand.region}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (rk == "tour3" && idx == 0) gala.gold else gala.textPrimary
                            )
                            if (cand.name.isNotBlank()) {
                                Text(cand.name, style = MaterialTheme.typography.labelSmall, color = gala.textSecondary)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Modifier", color = gala.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(GoldGradientBrush)
                            .testTag("confirm_recap_validation_button")
                    ) {
                        Text("Valider définitivement", color = GalaBgDark, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun QualificationPopupDialog(
    evening: EveningState,
    event: LastValidationEvent,
    onDismiss: () -> Unit
) {
    val gala = LocalGalaColors.current
    val rk = event.round
    val validatedCount = evening.voters.count { evening.isVoterValidated(rk, it) }
    val allReady = validatedCount == evening.voters.size && evening.voters.isNotEmpty()
    val isMe = event.voter == evening.activeVoter

    Dialog(onDismissRequest = onDismiss) {
        BackHandler(onBack = onDismiss)
        Surface(
            color = gala.card,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, GalaGold.copy(alpha = 0.55f), RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VoterAvatarBadge(
                    voterName = event.voter,
                    profile = evening.getVoterProfileSafe(event.voter),
                    size = 56.dp,
                    fontSize = 20.sp,
                    isAdmin = evening.isAdminVoter(event.voter)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (evening.isAdminVoter(event.voter)) {
                        GalaCrownBadgeIcon(
                            tint = gala.gold,
                            contentDescription = "Administrateur",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = when {
                            allReady -> "Tout le jury a voté !"
                            isMe -> "Pronostic validé !"
                            else -> "${event.voter} a validé son pronostic !"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = gala.textPrimary,
                        textAlign = TextAlign.Center
                    )
                }
                Text(
                    text = "$validatedCount / ${evening.voters.size} membres prêts pour cette étape.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = gala.champagne,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(GoldGradientBrush)
                ) {
                    Text("Continuer", color = GalaBgDark, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun OfficialTvResultsDialog(
    evening: EveningState,
    selectedIds: List<Int>,
    onDismiss: () -> Unit,
    onToggleCandidate: (Int, Int) -> Unit,
    onConfirm: () -> Unit
) {
    val gala = LocalGalaColors.current
    val rk = evening.round
    val targetCount = when (rk) {
        "tour1" -> 12
        "tour2" -> 5
        else -> 5
    }
    val pool = when (rk) {
        "tour1" -> evening.candidates
        "tour2" -> evening.getActiveCandidates()
        else -> evening.getActiveCandidates()
    }
    val podiumLabels = listOf("Miss France", "1ère Dauphine", "2ème Dauphine", "3ème Dauphine", "4ème Dauphine")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)
        Surface(
            color = gala.card,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .border(1.dp, GalaGold.copy(alpha = 0.45f), RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (rk) {
                                "tour1" -> "Annonce TF1 : Top 12 Officiel"
                                "tour2" -> "Annonce TF1 : Top 5 Finalistes"
                                else -> "Annonce TF1 : Le Sacre Officiel"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = gala.textPrimary
                        )
                        Text(
                            text = if (rk == "tour1" || rk == "tour2") {
                                "Cochez les $targetCount candidates qualifiées (${selectedIds.size}/$targetCount)"
                            } else {
                                "Cliquez dans l'ordre du sacre (Miss France puis Dauphines) • ${selectedIds.size}/$targetCount"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = gala.gold
                        )
                        Row(
                            modifier = Modifier.padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            GalaCrownBadgeIcon(
                                tint = gala.gold,
                                contentDescription = "Administrateur",
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Validation par l'administrateur : ${evening.resolvedAdminVoter()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = gala.champagne
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = gala.textSecondary)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(pool, key = { _, c -> c.id }) { _, cand ->
                        val orderIdx = selectedIds.indexOf(cand.id)
                        val isSelected = orderIdx >= 0
                        Surface(
                            color = if (isSelected) GalaEmerald.copy(alpha = 0.16f) else gala.elevated,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    1.dp,
                                    if (isSelected) GalaEmerald.copy(alpha = 0.55f) else gala.cardBorder,
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { onToggleCandidate(cand.id, targetCount) }
                                .testTag("tv_candidate_${cand.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CandidatePortrait(candidate = cand, width = 42.dp, height = 48.dp, initialsFontSize = 13.sp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cand.region, style = MaterialTheme.typography.labelLarge, color = gala.textPrimary)
                                    if (cand.name.isNotBlank()) {
                                        Text(cand.name, style = MaterialTheme.typography.labelSmall, color = gala.textSecondary)
                                    }
                                }
                                if (isSelected) {
                                    Surface(
                                        color = GalaEmerald,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = if (rk == "tour3" || rk == "podium") podiumLabels.getOrElse(orderIdx) { "#${orderIdx + 1}" } else "Qualifiée",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(GoldGradientBrush)
                        .testTag("confirm_official_tv_button")
                ) {
                    Text(
                        text = if (rk == "tour1") "Valider le Top 12 & Passer au Tour 2"
                        else if (rk == "tour2") "Valider le Top 5 & Passer au Tour 3"
                        else "Publier le Podium Officiel",
                        color = GalaBgDark,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun JuryAwardsDialog(
    evening: EveningState,
    roundKey: String,
    onDismiss: () -> Unit,
    onSharePdf: () -> Unit
) {
    val gala = LocalGalaColors.current
    val stats = remember(evening, roundKey) { evening.computeTourForecastStats(roundKey) }
    val allT1 = remember(evening) { evening.computeTourForecastStats("tour1") }
    val allT2 = remember(evening) { evening.computeTourForecastStats("tour2") }
    val allT3 = remember(evening) { evening.computeTourForecastStats("tour3") }

    val cumulRanking = remember(evening) {
        evening.voters.map { v ->
            val p1 = allT1?.results?.firstOrNull { it.voter == v }?.totalPoints ?: 0
            val p2 = allT2?.results?.firstOrNull { it.voter == v }?.totalPoints ?: 0
            val p3 = allT3?.results?.firstOrNull { it.voter == v }?.totalPoints ?: 0
            v to (p1 + p2 + p3)
        }.sortedByDescending { it.second }
    }

    val voterAverages = remember(evening) {
        evening.voters.map { v ->
            val vals = evening.scores.values.flatMap { it[v]?.values.orEmpty() }
            val avg = if (vals.isEmpty()) 0.0 else vals.sum() / vals.size
            v to avg
        }
    }
    val softest = voterAverages.maxByOrNull { it.second }
    val strictest = voterAverages.minByOrNull { it.second }
    val roundSorted = stats?.results?.sortedByDescending { it.totalPoints }.orEmpty()
    val topProno = roundSorted.firstOrNull()
    val flopProno = roundSorted.lastOrNull()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)
        Surface(
            color = gala.card,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .border(1.dp, GalaGold.copy(alpha = 0.5f), RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = gala.gold)
                        Text(
                            text = when (roundKey) {
                                "tour1" -> "Verdict Top 12 & Scores du Jury"
                                "tour2" -> "Verdict Top 5 & Scores du Jury"
                                else -> "Bilan Final & Trophées du Jury"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = gala.textPrimary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = gala.textSecondary)
                    }
                }

                // Grand Champion Banner
                cumulRanking.firstOrNull()?.let { (champ, pts) ->
                    Surface(
                        color = gala.gold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GalaGold.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VoterAvatarBadge(
                                voterName = champ,
                                profile = evening.getVoterProfileSafe(champ),
                                size = 48.dp,
                                isAdmin = evening.isAdminVoter(champ)
                            )
                            Column {
                                Text(
                                    text = "GRAND CHAMPION DU SALON",
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                                    color = gala.gold
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (evening.isAdminVoter(champ)) {
                                        GalaCrownBadgeIcon(
                                            tint = gala.gold,
                                            contentDescription = "Administrateur",
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = "$champ — $pts points cumulés",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = gala.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Standings per juror
                if (roundSorted.isNotEmpty()) {
                    Text(
                        text = "RÉSULTATS DES PRONOSTICS (${roundKey.uppercase()})",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                        color = gala.gold
                    )
                    roundSorted.forEachIndexed { idx, res ->
                        val hitNames = res.hitIds.mapNotNull { evening.getCandidateById(it)?.region?.removePrefix("Miss ") }
                        Surface(
                            color = gala.elevated,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, gala.cardBorder, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        if (evening.isAdminVoter(res.voter)) {
                                            GalaCrownBadgeIcon(
                                                tint = gala.gold,
                                                contentDescription = "Administrateur",
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        Text(
                                            text = "#${idx + 1} ${res.voter}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = gala.textPrimary
                                        )
                                    }
                                    Text(
                                        text = "+${res.totalPoints} pts (${res.hitsCount} exactes)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = GalaEmeraldLight
                                    )
                                }
                                if (hitNames.isNotEmpty()) {
                                    Text(
                                        text = "Trouvées : ${hitNames.joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = gala.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Humorous Jury Medals
                Text(
                    text = "MÉDAILLES DU JURY",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                    color = gala.gold
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    topProno?.let {
                        MedalRow(
                            title = "Madame Irma",
                            holder = it.voter,
                            isAdmin = evening.isAdminVoter(it.voter),
                            desc = "Meilleur flair de cette étape (${it.totalPoints} pts)"
                        )
                    }
                    if (flopProno != null && flopProno.voter != topProno?.voter) {
                        MedalRow(
                            title = "Dans le Brouillard",
                            holder = flopProno.voter,
                            isAdmin = evening.isAdminVoter(flopProno.voter),
                            desc = "Surprise totale face au verdict TF1 (${flopProno.totalPoints} pts)"
                        )
                    }
                    softest?.let { (v, avg) ->
                        MedalRow(
                            title = "Cœur d'Artichaut",
                            holder = v,
                            isAdmin = evening.isAdminVoter(v),
                            desc = "Le juré le plus généreux (moy. ${String.format(Locale.FRANCE, "%.1f", avg)}/10)"
                        )
                    }
                    if (strictest != null && strictest.first != softest?.first) {
                        MedalRow(
                            title = "Juge Impitoyable",
                            holder = strictest.first,
                            isAdmin = evening.isAdminVoter(strictest.first),
                            desc = "Notes les plus sévères (moy. ${String.format(Locale.FRANCE, "%.1f", strictest.second)}/10)"
                        )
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
                        .testTag("awards_share_pdf_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = GalaBgDark, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Partager le Bilan PDF", color = GalaBgDark, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun MedalRow(title: String, holder: String, isAdmin: Boolean, desc: String) {
    val gala = LocalGalaColors.current
    Surface(
        color = gala.elevated,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, gala.cardBorder, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = gala.gold)
                Text(desc, style = MaterialTheme.typography.labelSmall, color = gala.textSecondary)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (isAdmin) {
                    GalaCrownBadgeIcon(
                        tint = gala.gold,
                        contentDescription = "Administrateur",
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(holder, style = MaterialTheme.typography.titleMedium, color = gala.champagne)
            }
        }
    }
}

@Composable
private fun CandidatesManagerDialog(
    evening: EveningState,
    isLoadingOfficial: Boolean,
    officialSummary: String?,
    officialError: String?,
    onLoadOfficialList: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSaveEditionTitle: (String) -> Unit,
    onSaveCandidatesList: (List<Candidate>) -> Unit
) {
    val gala = LocalGalaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var titleInput by remember(evening.editionTitle) { mutableStateOf(evening.editionTitle) }
    var resetScoresOnImport by remember { mutableStateOf(false) }

    val editableList = remember(evening.candidates) {
        mutableStateListOf<Candidate>().apply { addAll(evening.candidates) }
    }
    var pickingPhotoIndex by remember { mutableStateOf<Int?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val idx = pickingPhotoIndex
        if (uri != null && idx != null && idx in editableList.indices) {
            scope.launch {
                val dataUrl = ImageUtils.compressUriToDataUrl(context, uri, maxSize = 360)
                if (dataUrl != null) {
                    editableList[idx] = editableList[idx].copy(photo = dataUrl)
                }
            }
        }
        pickingPhotoIndex = null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)
        Surface(
            color = gala.card,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .padding(14.dp)
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .heightIn(max = 760.dp)
                .border(1.dp, gala.cardBorder, RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Promotion & Candidates (${editableList.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = gala.textPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = gala.textSecondary)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        // Edition Title editor
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = titleInput,
                                onValueChange = { titleInput = it },
                                label = { Text("Nom de l'édition") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = gala.background,
                                    unfocusedContainerColor = gala.background,
                                    focusedBorderColor = gala.gold,
                                    unfocusedBorderColor = gala.cardBorder,
                                    focusedTextColor = gala.textPrimary,
                                    unfocusedTextColor = gala.textPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { onSaveEditionTitle(titleInput) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = gala.elevated, contentColor = gala.gold),
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .border(1.dp, gala.gold.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            ) {
                                Text("OK")
                            }
                        }
                    }

                    item {
                        // Official Remote List Loader (Grand Public - URL hidden)
                        Surface(
                            color = gala.elevated,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, GalaGold.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = gala.gold, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "PROMOTION OFFICIELLE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = gala.gold
                                    )
                                }
                                Text(
                                    text = "Actualisez la liste officielle des candidates et leurs portraits en un clic.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = gala.textSecondary
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = resetScoresOnImport,
                                        onCheckedChange = { resetScoresOnImport = it },
                                        colors = CheckboxDefaults.colors(checkedColor = GalaGold, checkmarkColor = GalaBgDark)
                                    )
                                    Text(
                                        text = "Remettre les notes à zéro après chargement",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = gala.textSecondary
                                    )
                                }
                                if (!officialSummary.isNullOrBlank()) {
                                    Text(
                                        text = officialSummary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GalaEmeraldLight
                                    )
                                }
                                if (!officialError.isNullOrBlank()) {
                                    Text(
                                        text = officialError,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GalaRoseLight
                                    )
                                }
                                Button(
                                    onClick = { onLoadOfficialList(resetScoresOnImport) },
                                    enabled = !isLoadingOfficial,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(GoldGradientBrush)
                                        .testTag("load_official_candidates_button")
                                ) {
                                    if (isLoadingOfficial) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = GalaBgDark,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Chargement en cours...", color = GalaBgDark, fontWeight = FontWeight.Bold)
                                    } else {
                                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = GalaBgDark, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Charger la liste officielle", color = GalaBgDark, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(onClick = {
                                for (i in editableList.indices) {
                                    editableList[i] = editableList[i].copy(photo = "")
                                }
                            }) {
                                Text("Vider les photos", color = GalaRoseLight, style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(onClick = {
                                editableList.clear()
                                editableList.addAll(DEFAULT_CANDIDATES)
                            }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = gala.champagne, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Liste par défaut", color = gala.champagne, style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(onClick = {
                                val nextId = (editableList.maxOfOrNull { it.id } ?: 0) + 1
                                editableList.add(Candidate(id = nextId, region = "Miss Invitée $nextId"))
                            }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = gala.gold, modifier = Modifier.size(15.dp))
                                Text("Ajouter", color = gala.gold, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    itemsIndexed(editableList, key = { idx, c -> "${c.id}_$idx" }) { idx, cand ->
                        Surface(
                            color = gala.elevated,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, gala.cardBorder, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.clickable {
                                            pickingPhotoIndex = idx
                                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        }
                                    ) {
                                        CandidatePortrait(candidate = cand, width = 46.dp, height = 56.dp, initialsFontSize = 14.sp)
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(
                                            value = cand.region,
                                            onValueChange = { editableList[idx] = cand.copy(region = it) },
                                            label = { Text("Région") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = cand.name,
                                            onValueChange = { editableList[idx] = cand.copy(name = it) },
                                            label = { Text("Prénom Nom") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    IconButton(onClick = {
                                        if (editableList.size > 1) editableList.removeAt(idx)
                                    }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", tint = GalaRoseLight)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = cand.age,
                                        onValueChange = { editableList[idx] = cand.copy(age = it) },
                                        label = { Text("Âge") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = cand.height,
                                        onValueChange = { editableList[idx] = cand.copy(height = it) },
                                        label = { Text("Taille") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = { onSaveCandidatesList(editableList.toList()) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(GoldGradientBrush)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, tint = GalaBgDark, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Enregistrer la promotion", color = GalaBgDark, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun ResetConfirmDialog(
    onDismiss: () -> Unit,
    onConfirmReset: (Boolean) -> Unit
) {
    val gala = LocalGalaColors.current
    var clearGuests by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        BackHandler(onBack = onDismiss)
        Surface(
            color = gala.card,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GalaRose.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Nouvelle Soirée ?", style = MaterialTheme.typography.titleLarge, color = gala.textPrimary)
                Text(
                    text = "Cette action effacera toutes les notes, pronostics et le podium en cours pour recommencer au Tour 1.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = gala.textSecondary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = clearGuests,
                        onCheckedChange = { clearGuests = it },
                        colors = CheckboxDefaults.colors(checkedColor = GalaRose, checkmarkColor = Color.White)
                    )
                    Text(
                        text = "Retirer également les autres jurés",
                        style = MaterialTheme.typography.bodyMedium,
                        color = gala.textPrimary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Annuler", color = gala.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirmReset(clearGuests) },
                        colors = ButtonDefaults.buttonColors(containerColor = GalaRose, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Tout réinitialiser", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoLightboxDialog(
    evening: EveningState,
    candidateId: Int,
    onDismiss: () -> Unit,
    onNavigate: (Int) -> Unit
) {
    val cand = evening.getCandidateById(candidateId) ?: return
    val bitmap = remember(cand.photo) {
        if (cand.photo.startsWith("data:image")) {
            val comma = cand.photo.indexOf(',')
            if (comma > 0) {
                runCatching {
                    val bytes = Base64.decode(cand.photo.substring(comma + 1), Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }.getOrNull()
            } else null
        } else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xEB04060E))
                .clickable(onClick = onDismiss)
                .padding(16.dp)
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Fermer le portrait", tint = Color.White)
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .clickable(enabled = false) {},
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color(0xFF0D1326))
                        .border(1.dp, GalaGold.copy(alpha = 0.5f), RoundedCornerShape(26.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        bitmap != null -> Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = cand.region,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                        cand.photo.startsWith("http", ignoreCase = true) -> AsyncImage(
                            model = cand.photo,
                            contentDescription = cand.region,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                        else -> Text(
                            text = cand.region.removePrefix("Miss ").take(2).uppercase(),
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 52.sp),
                            color = GalaGold
                        )
                    }
                }

                Text(cand.region, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                val sub = listOf(cand.name, cand.age, cand.height).filter { it.isNotBlank() }.joinToString(" • ")
                if (sub.isNotBlank()) {
                    Text(sub, style = MaterialTheme.typography.bodyMedium, color = GalaChampagne)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    IconButton(
                        onClick = { onNavigate(-1) },
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Précédente", tint = Color.White)
                    }
                    IconButton(
                        onClick = { onNavigate(1) },
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(GoldGradientBrush)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Suivante", tint = GalaBgDark)
                    }
                }
            }
        }
    }
}
