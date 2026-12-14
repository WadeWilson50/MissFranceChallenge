package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HowToVote
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppRound
import com.example.data.model.MainTab
import com.example.data.model.getActiveCandidates
import com.example.data.model.getVoterProfileSafe
import com.example.data.model.isAdminVoter
import com.example.data.model.isVoterValidated
import com.example.ui.components.ConfettiOverlay
import com.example.ui.components.GalaCrownBadgeIcon
import com.example.ui.components.VoterAvatarBadge
import com.example.ui.theme.GalaBgDark
import com.example.ui.theme.GalaChampagne
import com.example.ui.theme.GalaEmerald
import com.example.ui.theme.GalaEmeraldLight
import com.example.ui.theme.GalaGold
import com.example.ui.theme.GalaRoseLight
import com.example.ui.theme.GalaSlate400
import com.example.ui.theme.GoldGradientBrush
import com.example.ui.theme.LocalGalaColors
import com.example.ui.viewmodel.ActiveModal
import com.example.ui.viewmodel.MissFranceUiState
import com.example.ui.viewmodel.MissFranceViewModel
import com.example.ui.viewmodel.SyncStatus
import com.example.util.PdfExporter

@Composable
fun MainScaffoldScreen(
    uiState: MissFranceUiState,
    viewModel: MissFranceViewModel,
    onSignOut: () -> Unit
) {
    val gala = LocalGalaColors.current
    val context = LocalContext.current
    val evening = uiState.evening
    val activeRound = AppRound.fromKey(evening.round)

    val tabs = listOf(
        Triple(MainTab.VOTE, Icons.Rounded.Star, "Noter"),
        Triple(MainTab.GRID, Icons.Rounded.GridView, "Les Miss"),
        Triple(
            MainTab.QUALIFIERS,
            Icons.Rounded.HowToVote,
            when (evening.round) {
                "tour1" -> "Top 12"
                "tour2" -> "Top 5"
                "tour3" -> "Mon Podium"
                else -> "Bilan"
            }
        ),
        Triple(MainTab.RANKING, Icons.Rounded.Leaderboard, "Classement"),
        Triple(MainTab.PODIUM, Icons.Rounded.EmojiEvents, "Sacre")
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(gala.background)
    ) {
        if (uiState.isResolvingSession) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(
                    color = GalaGold,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(38.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Ouverture de votre profil...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GalaChampagne
                )
            }
            return@Box
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    GalaTopHeader(
                        uiState = uiState,
                        onOpenSync = { viewModel.openModal(ActiveModal.SyncSalon) },
                        onOpenProfile = { viewModel.openWelcomeScreen() },
                        onOpenControlDrawer = { viewModel.openModal(ActiveModal.ControlDrawer) },
                        onSelectVoter = { viewModel.setActiveVoter(it) },
                        onRemoveVoter = { viewModel.removeVoter(it) },
                        onAddVoter = { viewModel.openModal(ActiveModal.AddVoter) }
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = gala.card.copy(alpha = 0.96f),
                            tonalElevation = 0.dp,
                            modifier = Modifier.border(0.75.dp, gala.cardBorder)
                        ) {
                            tabs.forEach { (tab, icon, label) ->
                                val selected = uiState.activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.setActiveTab(tab) },
                                    icon = {
                                        Icon(icon, contentDescription = label)
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                            )
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = gala.gold,
                                        selectedTextColor = gala.gold,
                                        indicatorColor = gala.gold.copy(alpha = 0.16f),
                                        unselectedIconColor = gala.textSecondary,
                                        unselectedTextColor = gala.textSecondary
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.id}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = gala.card,
                            modifier = Modifier
                                .fillMaxHeight()
                                .border(0.75.dp, gala.cardBorder)
                        ) {
                            Spacer(Modifier.height(12.dp))
                            tabs.forEach { (tab, icon, label) ->
                                val selected = uiState.activeTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.setActiveTab(tab) },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = gala.gold,
                                        selectedTextColor = gala.gold,
                                        indicatorColor = gala.gold.copy(alpha = 0.16f),
                                        unselectedIconColor = gala.textSecondary,
                                        unselectedTextColor = gala.textSecondary
                                    ),
                                    modifier = Modifier.testTag("rail_tab_${tab.id}")
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Round Stepper + Admin TF1 Progress Bar
                        RoundStepperAndStatusBar(
                            uiState = uiState,
                            activeRound = activeRound,
                            onSelectRound = { viewModel.setRound(it.key) },
                            onOpenOfficialTv = { viewModel.openOfficialTvResultsModal() }
                        )

                        // Active Tab Content
                        when (uiState.activeTab) {
                            MainTab.VOTE -> VoteTabScreen(
                                evening = evening,
                                currentCardIndex = uiState.currentCardIndex,
                                onSelectCardIndex = { viewModel.setCurrentCardIndex(it) },
                                onStepCard = { viewModel.stepCard(it) },
                                onSetScore = { id, score -> viewModel.setRoundNote(id, score) },
                                onToggleHalfPoint = { id -> viewModel.toggleHalfPoint(id) },
                                onSendReaction = { id, type -> viewModel.sendReaction(id, type) },
                                onToggleQualifier = { id -> viewModel.toggleQualifier(id) },
                                onOpenLightbox = { id -> viewModel.openModal(ActiveModal.PhotoLightbox(id)) }
                            )

                            MainTab.GRID -> GridTabScreen(
                                evening = evening,
                                searchQuery = uiState.searchQuery,
                                filterUnvotedOnly = uiState.filterUnvotedOnly,
                                isLoadingGithub = uiState.isLoadingGithubCandidates,
                                onSearchChange = { viewModel.setSearchQuery(it) },
                                onToggleUnvoted = { viewModel.toggleFilterUnvotedOnly() },
                                onSelectCandidate = { id -> viewModel.jumpToCandidateInVote(id) },
                                onOpenLightbox = { id -> viewModel.openModal(ActiveModal.PhotoLightbox(id)) },
                                onSyncFromGithub = { viewModel.syncCandidatesFromGithub(manual = true, resetScores = false) }
                            )

                            MainTab.QUALIFIERS -> QualifiersTabScreen(
                                evening = evening,
                                onToggleQualifier = { id -> viewModel.toggleQualifier(id) },
                                onMoveOrder = { id, delta -> viewModel.moveQualifierOrder(id, delta) },
                                onAutoSelect = { viewModel.autoSelectTopQualifiers() },
                                onOpenRecap = { viewModel.openRecapModal() },
                                onUnlock = { viewModel.unlockQualificationValidation() },
                                onOpenGrandBilan = { viewModel.openModal(ActiveModal.JuryAwards("tour3")) }
                            )

                            MainTab.RANKING -> RankingTabScreen(
                                evening = evening,
                                filterRound = uiState.rankingFilterRound,
                                onFilterChange = { viewModel.setRankingFilterRound(it) },
                                onOpenLightbox = { id -> viewModel.openModal(ActiveModal.PhotoLightbox(id)) }
                            )

                            MainTab.PODIUM -> PodiumTabScreen(
                                evening = evening,
                                onOpenTvResults = { viewModel.openOfficialTvResultsModal() },
                                onOpenGrandBilan = { viewModel.openModal(ActiveModal.JuryAwards("tour3")) },
                                onSharePdf = {
                                    val ok = PdfExporter.generateAndSharePalmaresPdf(context, evening)
                                    if (!ok) viewModel.showToast("Erreur lors de la création du PDF.")
                                },
                                onOpenLightbox = { id -> viewModel.openModal(ActiveModal.PhotoLightbox(id)) }
                            )
                        }

                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
        }

        // Live Floating Reaction Banner
        AnimatedVisibility(
            visible = uiState.liveReactionBanner != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 84.dp, start = 20.dp, end = 20.dp)
        ) {
            uiState.liveReactionBanner?.let { lr ->
                Surface(
                    color = Color(0xEB0D1326),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.border(1.5.dp, GalaGold, RoundedCornerShape(999.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = GalaGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = "${lr.voter} • ${lr.label} pour ${lr.candidateRegion} !",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Floating Toast Feedback Banner
        AnimatedVisibility(
            visible = uiState.toastMessage != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp, start = 20.dp, end = 20.dp)
        ) {
            uiState.toastMessage?.let { msg ->
                Surface(
                    color = Color(0xF0141C38),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.border(1.dp, GalaGold.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelLarge,
                        color = GalaChampagne,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                    )
                }
            }
        }

        // Celebratory Confetti Overlay
        ConfettiOverlay(burst = uiState.confettiBurst)

        // Welcome Profile Screen Overlay
        if (uiState.showWelcomeScreen) {
            WelcomeProfileOverlay(
                evening = evening,
                linkedProfileVoter = uiState.linkedProfileVoter,
                googleEmail = uiState.googleAccountEmail,
                googleDisplayName = uiState.googleAccountDisplayName,
                googlePhotoUrl = uiState.googleAccountPhotoUrl,
                onSelectVoter = { viewModel.selectProfileFromWelcome(it) },
                onCreateProfile = { name, bio, avatar -> viewModel.createProfileFromWelcome(name, bio, avatar) },
                onEditProfile = { voter -> viewModel.openModal(ActiveModal.EditProfile(voter)) },
                onDismiss = { viewModel.dismissWelcomeScreen() },
                onSignOut = onSignOut
            )
        }

        // Modals Host (Control Drawer, Sync Salon, TV Results, Awards, Candidates Manager, Lightbox, etc.)
        GalaModalsHost(uiState = uiState, viewModel = viewModel)
    }
}

@Composable
private fun GalaTopHeader(
    uiState: MissFranceUiState,
    onOpenSync: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenControlDrawer: () -> Unit,
    onSelectVoter: (String) -> Unit,
    onRemoveVoter: (String) -> Unit,
    onAddVoter: () -> Unit
) {
    val gala = LocalGalaColors.current
    val evening = uiState.evening
    val poolCount = evening.getActiveCandidates().size

    Surface(
        color = gala.card.copy(alpha = 0.96f),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            // Top Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(GoldGradientBrush)
                            .border(1.dp, GalaChampagne.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_crown_icon),
                            contentDescription = "Couronne Miss France",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = evening.editionTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = gala.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val roundText = when (evening.round) {
                            "tour1" -> "Tour 1 • $poolCount Miss"
                            "tour2" -> "Tour 2 • Top 12"
                            "tour3" -> "Tour 3 • Top 5"
                            else -> "Podium Final"
                        }
                        Text(
                            text = roundText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp
                            ),
                            color = gala.gold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Salon Cloud Status Button
                    val dotColor = when (uiState.syncStatus) {
                        SyncStatus.CONNECTED -> GalaEmeraldLight
                        SyncStatus.SYNCING -> GalaGold
                        SyncStatus.ERROR -> GalaRoseLight
                        SyncStatus.OFFLINE -> GalaSlate400
                    }
                    Surface(
                        color = gala.elevated,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .border(1.dp, gala.cardBorder, RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenSync)
                            .testTag("header_sync_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = uiState.currentRoomCode ?: "Salon",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = gala.textPrimary
                            )
                        }
                    }

                    // Active Juror Profile Pill
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(GoldGradientBrush)
                            .clickable(onClick = onOpenProfile)
                            .testTag("header_active_voter_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 5.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val activeIsAdmin = evening.isAdminVoter(evening.activeVoter)
                            VoterAvatarBadge(
                                voterName = evening.activeVoter,
                                profile = evening.getVoterProfileSafe(evening.activeVoter),
                                size = 26.dp,
                                fontSize = 11.sp,
                                isAdmin = activeIsAdmin
                            )
                            if (activeIsAdmin) {
                                GalaCrownBadgeIcon(
                                    tint = GalaBgDark,
                                    contentDescription = "Administrateur",
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = evening.activeVoter,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = GalaBgDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Régie Button
                    IconButton(
                        onClick = onOpenControlDrawer,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(gala.elevated)
                            .border(1.dp, gala.cardBorder, CircleShape)
                            .testTag("header_control_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Régie de l'émission",
                            tint = gala.champagne,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = gala.cardBorder)

            // Jury Quick Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "JURY :",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = gala.textSecondary,
                    modifier = Modifier.padding(end = 2.dp)
                )

                val rk = evening.round
                evening.voters.forEach { voter ->
                    val isActive = voter == evening.activeVoter
                    val isValidated = rk != "podium" && evening.isVoterValidated(rk, voter)
                    Surface(
                        color = if (isActive) Color.Transparent else gala.elevated,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .then(
                                if (isActive) Modifier.background(GoldGradientBrush)
                                else Modifier.border(1.dp, gala.cardBorder, RoundedCornerShape(999.dp))
                            )
                            .clickable { onSelectVoter(voter) }
                            .testTag("jury_chip_$voter")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val isAdmin = evening.isAdminVoter(voter)
                            if (isValidated) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Validé",
                                    tint = if (isActive) GalaBgDark else GalaEmeraldLight,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            if (isAdmin) {
                                GalaCrownBadgeIcon(
                                    tint = if (isActive) GalaBgDark else GalaGold,
                                    contentDescription = "Administrateur",
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = voter,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold
                                ),
                                color = if (isActive) GalaBgDark else gala.textPrimary
                            )
                            if (!isActive && evening.voters.size > 1) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Retirer $voter",
                                    tint = gala.textSecondary,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable { onRemoveVoter(voter) }
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = gala.elevated,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, gala.gold.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                        .clickable(onClick = onAddVoter)
                        .testTag("jury_add_guest_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = gala.champagne, modifier = Modifier.size(14.dp))
                        Text(
                            text = "Invité",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = gala.champagne
                        )
                    }
                }
            }
            HorizontalDivider(color = gala.cardBorder)
        }
    }
}

@Composable
private fun RoundStepperAndStatusBar(
    uiState: MissFranceUiState,
    activeRound: AppRound,
    onSelectRound: (AppRound) -> Unit,
    onOpenOfficialTv: () -> Unit
) {
    val gala = LocalGalaColors.current
    val evening = uiState.evening

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 4-step Round Stepper
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AppRound.entries.forEach { step ->
                val isCurrent = step == activeRound
                val label = if (step == AppRound.TOUR1) {
                    "1. Les ${evening.candidates.size} Miss"
                } else {
                    step.shortLabel
                }
                Surface(
                    color = if (isCurrent) gala.gold.copy(alpha = 0.16f) else gala.card,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .border(
                            1.dp,
                            if (isCurrent) GalaGold.copy(alpha = 0.65f) else gala.cardBorder,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable { onSelectRound(step) }
                        .testTag("stepper_${step.key}")
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold
                        ),
                        color = if (isCurrent) gala.gold else gala.textSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Quick Admin TF1 Readiness Bar
        if (evening.round != "podium") {
            val validatedCount = evening.voters.count { evening.isVoterValidated(evening.round, it) }
            val totalVoters = evening.voters.size
            Surface(
                color = gala.card,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, gala.cardBorder, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.FormatListNumbered, contentDescription = null, tint = gala.gold, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Pronostics prêts : $validatedCount / $totalVoters",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (validatedCount == totalVoters && totalVoters > 0) GalaEmeraldLight else gala.textSecondary
                        )
                    }
                    Surface(
                        color = gala.gold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .border(1.dp, gala.gold.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenOfficialTv)
                            .testTag("quick_tf1_results_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = gala.gold, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Annonce TF1",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = gala.gold
                            )
                        }
                    }
                }
            }
        }
    }
}
