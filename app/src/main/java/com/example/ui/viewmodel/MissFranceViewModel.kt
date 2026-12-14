package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalEveningStore
import com.example.data.model.Candidate
import com.example.data.model.DEFAULT_CANDIDATES
import com.example.data.model.EveningState
import com.example.data.model.LastAnnouncementEvent
import com.example.data.model.LastReactionEvent
import com.example.data.model.LastValidationEvent
import com.example.data.model.MainTab
import com.example.data.model.PodiumState
import com.example.data.model.PromotionBackupPayload
import com.example.data.model.ReactionItem
import com.example.data.model.ReactionType
import com.example.data.model.VoterProfile
import com.example.data.model.extractOfficialCandidatesFromHtml
import com.example.data.model.getActiveCandidates
import com.example.data.model.getCandidateById
import com.example.data.model.getCandidateCumulativeScore
import com.example.data.model.getCandidateRoundAverage
import com.example.data.model.getQualifierTargetCount
import com.example.data.model.getVoterProfileSafe
import com.example.data.model.getVoterQualifiers
import com.example.data.model.getVoterRoundScore
import com.example.data.model.hasHalfPoint
import com.example.data.model.isVoterValidated
import com.example.data.model.normalizeRegionKey
import com.example.data.model.parseBulkCandidatesText
import com.example.data.model.renameVoterInEvening
import com.example.data.model.resolvedAdminVoter
import com.example.data.model.rtdbKey
import com.example.data.model.rtdbRegionLabel
import com.example.data.model.sanitizeCandidates
import com.example.data.model.sanitizeVoterName
import com.example.data.remote.FirestoreEveningRepository
import com.example.data.remote.GithubCandidatesRepository
import com.example.data.remote.RealtimeSalonRepository
import com.example.data.remote.RtdbLatestEvent
import com.example.data.remote.RtdbRoomEvent
import com.example.util.GalaAudioPlayer
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.util.UUID
import kotlin.math.floor
import kotlin.math.roundToInt

enum class SyncStatus {
    OFFLINE, SYNCING, CONNECTED, ERROR
}

sealed interface ActiveModal {
    data object None : ActiveModal
    data object ControlDrawer : ActiveModal
    data object SyncSalon : ActiveModal
    data object AddVoter : ActiveModal
    data class EditProfile(val voter: String) : ActiveModal
    data object RecapQualifiers : ActiveModal
    data object OfficialTvResults : ActiveModal
    data class JuryAwards(val roundKey: String) : ActiveModal
    data object CandidatesManager : ActiveModal
    data object ResetConfirm : ActiveModal
    data class PhotoLightbox(val candidateId: Int) : ActiveModal
    data class QualificationPopup(val event: LastValidationEvent) : ActiveModal
}

data class ConfettiBurst(
    val id: Long = 0L,
    val big: Boolean = false
)

data class MissFranceUiState(
    val evening: EveningState = EveningState(),
    val activeTab: MainTab = MainTab.VOTE,
    val currentCardIndex: Int = 0,
    val searchQuery: String = "",
    val filterUnvotedOnly: Boolean = false,
    val rankingFilterRound: String = "all",
    val showWelcomeScreen: Boolean = false,
    val isResolvingSession: Boolean = true,
    val linkedProfileVoter: String? = null,
    val googleAccountEmail: String = "",
    val googleAccountDisplayName: String = "",
    val googleAccountPhotoUrl: String? = null,
    val activeModal: ActiveModal = ActiveModal.None,
    val tempTvSelectedIds: List<Int> = emptyList(),
    val syncStatus: SyncStatus = SyncStatus.OFFLINE,
    val currentRoomCode: String? = null,
    val isRoomCreator: Boolean = false,
    val salonMemberCount: Int = 0,
    val toastMessage: String? = null,
    val liveReactionBanner: LastReactionEvent? = null,
    val confettiBurst: ConfettiBurst? = null,
    val cloudError: String? = null,
    val githubCandidatesUrl: String = GithubCandidatesRepository.DEFAULT_GITHUB_CANDIDATES_BLOB_URL,
    val isLoadingGithubCandidates: Boolean = false,
    val githubSyncSummary: String? = null,
    val githubSyncError: String? = null
)

class MissFranceViewModel(
    private val repository: FirestoreEveningRepository,
    private val localStore: LocalEveningStore,
    private val currentUserId: String,
    private val googleDisplayName: String = "",
    private val googleEmail: String = "",
    private val googlePhotoUrl: String? = null,
    private val githubRepository: GithubCandidatesRepository = GithubCandidatesRepository(),
    private val rtdbSalonRepository: RealtimeSalonRepository = RealtimeSalonRepository()
) : ViewModel() {

    private val clientId = "android_${currentUserId.take(6)}_${UUID.randomUUID().toString().take(6)}"
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    private val _uiState = MutableStateFlow(
        MissFranceUiState(
            googleAccountEmail = googleEmail.trim(),
            googleAccountDisplayName = googleDisplayName.trim(),
            googleAccountPhotoUrl = googlePhotoUrl?.takeIf { it.isNotBlank() }
        )
    )
    val uiState: StateFlow<MissFranceUiState> = _uiState.asStateFlow()

    private var salonObserveJob: Job? = null
    private var userEveningObserveJob: Job? = null
    private var toastJob: Job? = null
    private var reactionBannerJob: Job? = null
    private val initialCloudResolved = CompletableDeferred<Boolean>()

    private var lastKnownReactionId: String? = null
    private var lastKnownAnnouncementId: Long? = null
    private var lastKnownValidationId: String? = null

    init {
        viewModelScope.launch {
            val savedLinked = localStore.loadLinkedProfile(currentUserId)
            val cached = localStore.loadState(currentUserId)
            val resolvedLocalLink = savedLinked ?: cached?.activeVoter?.trim()?.uppercase()?.takeIf { it.isNotBlank() }

            if (savedLinked == null && resolvedLocalLink != null) {
                localStore.saveLinkedProfile(currentUserId, resolvedLocalLink)
            }

            if (cached != null) {
                val restored = if (resolvedLocalLink != null) {
                    applyLinkedProfileToState(cached, resolvedLocalLink)
                } else {
                    cached
                }
                _uiState.update { it.copy(evening = restored) }
            }

            if (resolvedLocalLink != null) {
                _uiState.update {
                    it.copy(
                        linkedProfileVoter = resolvedLocalLink,
                        showWelcomeScreen = false,
                        isResolvingSession = false
                    )
                }
            }

            val savedRoom = localStore.loadActiveRoom(currentUserId)
            if (savedRoom != null) {
                attachSalonObserver(savedRoom)
            }

            observeUserEveningCloud()
            syncCandidatesFromGithub(manual = false, resetScores = false)

            if (resolvedLocalLink == null) {
                withTimeoutOrNull(1600) { initialCloudResolved.await() }
                if (_uiState.value.linkedProfileVoter == null) {
                    _uiState.update {
                        it.copy(
                            isResolvingSession = false,
                            showWelcomeScreen = true
                        )
                    }
                }
            }
        }
    }

    private fun applyLinkedProfileToState(state: EveningState, linkedVoter: String): EveningState {
        val clean = linkedVoter.trim().uppercase()
        val updatedVoters = if (state.voters.any { it.equals(clean, ignoreCase = true) }) {
            state.voters
        } else {
            state.voters + clean
        }
        val existingProf = state.voterProfiles[clean]
            ?: state.voterProfiles.entries.firstOrNull { it.key.equals(clean, ignoreCase = true) }?.value
            ?: VoterProfile(avatar = null, bio = "Juré officiel")
        val updatedProf = if (existingProf.avatar.isNullOrBlank() && !googlePhotoUrl.isNullOrBlank()) {
            existingProf.copy(avatar = googlePhotoUrl)
        } else {
            existingProf
        }
        val updatedProfiles = state.voterProfiles.toMutableMap().apply {
            put(clean, updatedProf)
        }
        val exactVoter = updatedVoters.first { it.equals(clean, ignoreCase = true) }
        return state.copy(
            voters = updatedVoters,
            voterProfiles = updatedProfiles,
            activeVoter = exactVoter
        )
    }

    private fun observeUserEveningCloud() {
        userEveningObserveJob?.cancel()
        userEveningObserveJob = viewModelScope.launch {
            repository.observeUserEvening(currentUserId)
                .catch { error ->
                    initialCloudResolved.complete(false)
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    _uiState.update { it.copy(cloudError = root.message) }
                }
                .collect { remote ->
                    initialCloudResolved.complete(remote != null)
                    if (remote != null) {
                        val currentLinked = _uiState.value.linkedProfileVoter
                        if (currentLinked == null && remote.state.activeVoter.isNotBlank()) {
                            val cloudLinked = remote.state.activeVoter.trim().uppercase()
                            localStore.saveLinkedProfile(currentUserId, cloudLinked)
                            val restored = applyLinkedProfileToState(remote.state, cloudLinked)
                            _uiState.update {
                                it.copy(
                                    evening = if (_uiState.value.currentRoomCode == null) restored else it.evening.copy(activeVoter = cloudLinked),
                                    linkedProfileVoter = cloudLinked,
                                    showWelcomeScreen = false,
                                    isResolvingSession = false
                                )
                            }
                            if (_uiState.value.currentRoomCode == null) {
                                localStore.saveState(currentUserId, restored)
                            }
                        } else if (remote.lastSender != clientId && _uiState.value.currentRoomCode == null) {
                            val currentLocal = _uiState.value.evening
                            if (remote.state.updatedAt >= currentLocal.updatedAt) {
                                val nextState = if (currentLinked != null) {
                                    applyLinkedProfileToState(remote.state, currentLinked)
                                } else {
                                    remote.state
                                }
                                _uiState.update { it.copy(evening = nextState) }
                                localStore.saveState(currentUserId, nextState)
                            }
                        }
                    }
                }
        }
    }

    private fun attachSalonObserver(roomCode: String) {
        salonObserveJob?.cancel()
        _uiState.update {
            it.copy(
                currentRoomCode = roomCode,
                syncStatus = SyncStatus.SYNCING
            )
        }
        salonObserveJob = viewModelScope.launch {
            rtdbSalonRepository.observeSalonEvents(
                roomCode = roomCode,
                fallbackCandidatesProvider = { _uiState.value.evening.candidates }
            )
                .catch { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            syncStatus = SyncStatus.ERROR,
                            cloudError = error.message
                        )
                    }
                }
                .collect { roomEvent ->
                    when (roomEvent) {
                        RtdbRoomEvent.RoomDeleted -> {
                            _uiState.update { it.copy(syncStatus = SyncStatus.ERROR) }
                        }
                        is RtdbRoomEvent.SharedSnapshot -> {
                            val salon = roomEvent.snapshot
                            _uiState.update {
                                it.copy(
                                    syncStatus = SyncStatus.CONNECTED,
                                    salonMemberCount = salon.state.voters.size,
                                    cloudError = null
                                )
                            }
                            if (salon.lastSender != clientId) {
                                val effectiveState = if (salon.hasExplicitCandidates) {
                                    salon.state
                                } else {
                                    salon.state.copy(candidates = _uiState.value.evening.candidates)
                                }
                                applyRemoteSalonState(effectiveState)
                            }
                        }
                        is RtdbRoomEvent.LiveEvent -> {
                            val ev = roomEvent.event
                            if (ev.sender != clientId) {
                                handleIncomingLiveEvent(ev)
                            }
                        }
                    }
                }
        }
    }

    private fun handleIncomingLiveEvent(ev: RtdbLatestEvent) {
        val current = _uiState.value.evening
        when (ev.type) {
            "LIVE_REACTION" -> {
                if (ev.id == lastKnownReactionId) return
                lastKnownReactionId = ev.id
                val reactionType = when {
                    ev.emoji == "🍅" || ev.label.contains("bad", ignoreCase = true) || ev.label.contains("bof", ignoreCase = true) -> ReactionType.BOF
                    ev.emoji == "🔥" || ev.label.contains("éblou", ignoreCase = true) || ev.label.contains("canon", ignoreCase = true) -> ReactionType.CANON
                    else -> ReactionType.COEUR
                }
                val displayRegion = when {
                    ev.region.isBlank() -> "une candidate"
                    ev.region.startsWith("miss ", ignoreCase = true) -> ev.region
                    else -> "Miss ${ev.region}"
                }
                val bannerEvent = LastReactionEvent(
                    id = ev.id,
                    voter = ev.voter,
                    candidateRegion = displayRegion,
                    type = reactionType.key,
                    label = ev.label.ifBlank { reactionType.label }
                )
                GalaAudioPlayer.playEffect(if (reactionType == ReactionType.BOF) "buzzer" else "ding", current.soundEnabled)
                triggerLiveReactionBanner(bannerEvent)
            }
            "QUALIFICATION_VALIDATED" -> {
                if (ev.id == lastKnownValidationId) return
                lastKnownValidationId = ev.id
                val normalizedRound = if (ev.round == "podium") "tour3" else ev.round
                val valEvent = LastValidationEvent(
                    id = ev.id,
                    voter = ev.voter,
                    round = normalizedRound,
                    timestamp = System.currentTimeMillis()
                )
                if (!ev.voter.equals(current.activeVoter, ignoreCase = true)) {
                    triggerValidationPopup(valEvent, current)
                }
            }
            "TV_RESULTS_VALIDATED" -> {
                val rk = ev.round.ifBlank { "tour1" }
                GalaAudioPlayer.playEffect("fanfare", current.soundEnabled)
                triggerConfetti(big = (rk == "tour3" || rk == "podium"))
                val targetModalRound = if (rk == "podium") "tour3" else rk
                _uiState.update { it.copy(activeModal = ActiveModal.JuryAwards(targetModalRound)) }
            }
        }
    }

    private fun applyRemoteSalonState(remote: EveningState) {
        val current = _uiState.value.evening
        remote.lastReaction?.let { lr ->
            if (lr.id.isNotBlank() && lr.id != lastKnownReactionId) {
                lastKnownReactionId = lr.id
                triggerLiveReactionBanner(lr)
            }
        }
        remote.lastValidationEvent?.let { lv ->
            if (lv.id.isNotBlank() && lv.id != lastKnownValidationId) {
                lastKnownValidationId = lv.id
                if (!lv.voter.equals(current.activeVoter, ignoreCase = true)) {
                    triggerValidationPopup(lv, remote)
                }
            }
        }
        remote.lastAnnouncement?.let { la ->
            if (la.id > 0L && la.id != lastKnownAnnouncementId) {
                lastKnownAnnouncementId = la.id
                GalaAudioPlayer.playEffect("fanfare", current.soundEnabled)
                triggerConfetti(big = true)
                val msg = when (la.type) {
                    "top15" -> "TF1 : Les 12 demi-finalistes officielles sont publiées !"
                    "top5" -> "TF1 : Les 5 finalistes officielles sont publiées !"
                    "podium" -> "Le sacre officiel de Miss France est publié !"
                    else -> null
                }
                if (msg != null) showToast(msg)
            }
        }

        val preservedActive = (_uiState.value.linkedProfileVoter ?: current.activeVoter).trim().uppercase()
        val nextActive = when {
            remote.voters.any { it.equals(preservedActive, ignoreCase = true) } ->
                remote.voters.first { it.equals(preservedActive, ignoreCase = true) }
            else -> remote.voters.firstOrNull() ?: "CEDRIC"
        }

        val merged = remote.copy(
            activeVoter = nextActive,
            soundEnabled = current.soundEnabled,
            darkMode = current.darkMode
        )
        val roundChanged = merged.round != current.round
        _uiState.update {
            it.copy(
                evening = merged,
                currentCardIndex = if (roundChanged) 0 else it.currentCardIndex,
                activeTab = if (roundChanged && merged.round == "podium") MainTab.PODIUM else it.activeTab
            )
        }
        viewModelScope.launch {
            localStore.saveState(currentUserId, merged)
        }
    }

    private fun updateEvening(
        pushToCloud: Boolean = true,
        syncRtdb: Boolean = true,
        rtdbPatch: ((EveningState) -> Map<String, JsonElement>)? = null,
        transform: (EveningState) -> EveningState
    ) {
        val next = transform(_uiState.value.evening).copy(updatedAt = System.currentTimeMillis())
        _uiState.update { it.copy(evening = next) }
        viewModelScope.launch {
            localStore.saveState(currentUserId, next)
            if (pushToCloud) {
                repository.saveUserEvening(currentUserId, next, clientId)
                val room = _uiState.value.currentRoomCode
                if (room != null && syncRtdb) {
                    _uiState.update { it.copy(syncStatus = SyncStatus.SYNCING) }
                    val res = if (rtdbPatch != null) {
                        val patchMap = rtdbPatch(next)
                        if (patchMap.isEmpty()) {
                            Result.success(Unit)
                        } else {
                            rtdbSalonRepository.patchSharedPaths(room, patchMap, clientId)
                        }
                    } else {
                        rtdbSalonRepository.pushSalonUpdate(room, next, clientId)
                    }
                    _uiState.update {
                        it.copy(
                            syncStatus = if (res.isSuccess) SyncStatus.CONNECTED else SyncStatus.ERROR
                        )
                    }
                }
            }
        }
    }

    fun showToast(msg: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = msg) }
        toastJob = viewModelScope.launch {
            delay(3200)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    private fun triggerLiveReactionBanner(event: LastReactionEvent) {
        reactionBannerJob?.cancel()
        _uiState.update { it.copy(liveReactionBanner = event) }
        reactionBannerJob = viewModelScope.launch {
            delay(3200)
            _uiState.update { it.copy(liveReactionBanner = null) }
        }
    }

    private fun triggerConfetti(big: Boolean) {
        _uiState.update { it.copy(confettiBurst = ConfettiBurst(System.nanoTime(), big)) }
    }

    fun openWelcomeScreen() = _uiState.update { it.copy(showWelcomeScreen = true) }

    fun dismissWelcomeScreen() {
        val currentState = _uiState.value
        if (!currentState.linkedProfileVoter.isNullOrBlank()) {
            _uiState.update { it.copy(showWelcomeScreen = false) }
        } else {
            val fallback = currentState.evening.activeVoter
                .ifBlank { currentState.evening.voters.firstOrNull() ?: "CEDRIC" }
            selectProfileFromWelcome(fallback)
        }
    }

    fun selectProfileFromWelcome(name: String) {
        val cleanName = name.trim().uppercase()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            localStore.saveLinkedProfile(currentUserId, cleanName)
        }
        val before = _uiState.value.evening
        val hadVoter = before.voters.any { it.equals(cleanName, ignoreCase = true) }
        val existingAvatar = before.voterProfiles[cleanName]?.avatar
        val shouldAttachGooglePhoto = existingAvatar.isNullOrBlank() && !googlePhotoUrl.isNullOrBlank()

        updateEvening(
            syncRtdb = !hadVoter || shouldAttachGooglePhoto,
            rtdbPatch = { next ->
                val prof = next.getVoterProfileSafe(cleanName)
                buildMap {
                    if (!hadVoter) {
                        put("voters", buildJsonArray { next.voters.forEach { add(JsonPrimitive(it)) } })
                    }
                    put("voterProfiles/$cleanName", encodeVoterProfileJson(prof))
                }
            }
        ) { st ->
            applyLinkedProfileToState(st, cleanName)
        }
        _uiState.update {
            it.copy(
                linkedProfileVoter = cleanName,
                showWelcomeScreen = false,
                isResolvingSession = false
            )
        }
        showToast("Profil $cleanName associé à votre compte Google !")
    }

    fun createProfileFromWelcome(rawName: String, rawBio: String, avatarDataUrl: String?) {
        val cleanName = rawName.trim().uppercase()
        if (cleanName.isBlank()) {
            showToast("Entrez votre prénom.")
            return
        }
        viewModelScope.launch {
            localStore.saveLinkedProfile(currentUserId, cleanName)
        }
        val effectiveAvatar = avatarDataUrl ?: googlePhotoUrl?.takeIf { it.isNotBlank() }
        updateEvening(
            rtdbPatch = { next ->
                val prof = next.getVoterProfileSafe(cleanName)
                buildMap {
                    put("voters", buildJsonArray { next.voters.forEach { add(JsonPrimitive(it)) } })
                    put("voterProfiles/$cleanName", encodeVoterProfileJson(prof))
                }
            }
        ) { st ->
            val newVoters = if (st.voters.any { it.equals(cleanName, ignoreCase = true) }) {
                st.voters
            } else {
                st.voters + cleanName
            }
            val existingProf = st.getVoterProfileSafe(cleanName)
            val newProfiles = st.voterProfiles.toMutableMap().apply {
                put(
                    cleanName,
                    VoterProfile(
                        avatar = effectiveAvatar ?: existingProf.avatar,
                        bio = rawBio.trim().ifBlank { existingProf.bio }
                    )
                )
            }
            st.copy(voters = newVoters, voterProfiles = newProfiles, activeVoter = cleanName)
        }
        _uiState.update {
            it.copy(
                linkedProfileVoter = cleanName,
                showWelcomeScreen = false,
                isResolvingSession = false
            )
        }
        showToast("Profil $cleanName associé à votre compte Google !")
    }

    fun saveEditedProfile(oldVoter: String, rawNewName: String, bio: String, avatar: String?) {
        val oldKey = oldVoter.trim().uppercase()
        val newKey = sanitizeVoterName(rawNewName)
        if (newKey.isBlank()) {
            showToast("Entrez un nom de profil.")
            return
        }

        val currentEvening = _uiState.value.evening
        val collision = currentEvening.voters.any {
            !it.equals(oldKey, ignoreCase = true) && it.equals(newKey, ignoreCase = true)
        }
        if (collision) {
            showToast("Un juré nommé $newKey existe déjà.")
            return
        }

        val isRenaming = !newKey.equals(oldKey, ignoreCase = true)
        val wasLinked = _uiState.value.linkedProfileVoter?.equals(oldKey, ignoreCase = true) == true
        if (isRenaming && wasLinked) {
            _uiState.update { it.copy(linkedProfileVoter = newKey) }
            viewModelScope.launch {
                localStore.saveLinkedProfile(currentUserId, newKey)
            }
        }

        updateEvening(
            rtdbPatch = if (isRenaming) {
                null
            } else {
                { next ->
                    val prof = next.getVoterProfileSafe(newKey)
                    mapOf("voterProfiles/$newKey" to encodeVoterProfileJson(prof))
                }
            }
        ) { st ->
            renameVoterInEvening(
                state = st,
                oldVoter = oldKey,
                newVoter = newKey,
                newBio = bio,
                newAvatar = avatar
            )
        }
        closeModal()
        showToast(if (isRenaming) "Profil renommé en $newKey !" else "Profil de $newKey mis à jour !")
    }

    fun setActiveVoter(voter: String) {
        updateEvening(syncRtdb = false) { it.copy(activeVoter = voter.trim().uppercase()) }
    }

    fun addVoter(rawName: String) {
        val clean = rawName.trim().uppercase()
        if (clean.isBlank()) return
        updateEvening(
            rtdbPatch = { next ->
                val prof = next.getVoterProfileSafe(clean)
                mapOf(
                    "voters" to buildJsonArray { next.voters.forEach { add(JsonPrimitive(it)) } },
                    "voterProfiles/$clean" to encodeVoterProfileJson(prof)
                )
            }
        ) { st ->
            val voters = if (st.voters.contains(clean)) st.voters else st.voters + clean
            val profiles = st.voterProfiles.toMutableMap()
            if (!profiles.containsKey(clean)) {
                profiles[clean] = VoterProfile(avatar = null, bio = "Juré invité")
            }
            st.copy(voters = voters, voterProfiles = profiles, activeVoter = clean)
        }
        closeModal()
        showToast("$clean a rejoint le jury !")
    }

    fun removeVoter(voter: String) {
        val current = _uiState.value.evening
        if (current.voters.size <= 1) return
        updateEvening(
            rtdbPatch = { next ->
                mapOf(
                    "voters" to buildJsonArray { next.voters.forEach { add(JsonPrimitive(it)) } },
                    "adminVoter" to JsonPrimitive(next.resolvedAdminVoter())
                )
            }
        ) { st ->
            val remaining = st.voters.filter { !it.equals(voter, ignoreCase = true) }
            val nextActive = if (st.activeVoter.equals(voter, ignoreCase = true)) remaining.first() else st.activeVoter
            val nextAdmin = if (st.adminVoter.equals(voter, ignoreCase = true)) nextActive else st.adminVoter
            st.copy(voters = remaining, activeVoter = nextActive, adminVoter = nextAdmin)
        }
    }

    fun setActiveTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun toggleFilterUnvotedOnly() {
        _uiState.update { it.copy(filterUnvotedOnly = !it.filterUnvotedOnly) }
    }

    fun setRankingFilterRound(roundKey: String) {
        _uiState.update { it.copy(rankingFilterRound = roundKey) }
    }

    fun setCurrentCardIndex(index: Int) {
        val poolSize = _uiState.value.evening.getActiveCandidates().size.coerceAtLeast(1)
        val wrapped = ((index % poolSize) + poolSize) % poolSize
        _uiState.update { it.copy(currentCardIndex = wrapped) }
    }

    fun stepCard(delta: Int) {
        setCurrentCardIndex(_uiState.value.currentCardIndex + delta)
    }

    fun jumpToCandidateInVote(candidateId: Int) {
        val pool = _uiState.value.evening.getActiveCandidates()
        val idx = pool.indexOfFirst { it.id == candidateId }.coerceAtLeast(0)
        _uiState.update { it.copy(currentCardIndex = idx, activeTab = MainTab.VOTE) }
    }

    fun setRound(newRound: String) {
        updateEvening(
            rtdbPatch = { next ->
                val candKeyById = next.candidates.associate { it.id to it.rtdbKey() }
                mapOf(
                    "currentRound" to JsonPrimitive(next.round),
                    "top15Ids" to buildJsonArray { next.top15Ids.forEach { add(JsonPrimitive(candKeyById[it] ?: it.toString())) } },
                    "top5Ids" to buildJsonArray { next.top5Ids.forEach { add(JsonPrimitive(candKeyById[it] ?: it.toString())) } },
                    "candidates" to rtdbSalonRepository.encodeCandidatesJsonArray(next)
                )
            }
        ) { st ->
            var top15 = st.top15Ids
            var top5 = st.top5Ids
            if (newRound == "tour2" && top15.isEmpty()) {
                top15 = st.candidates
                    .sortedByDescending { st.getCandidateRoundAverage("tour1", it.id) }
                    .take(12)
                    .map { it.id }
            }
            if (newRound == "tour3" && top5.isEmpty()) {
                val pool = st.copy(round = "tour2", top15Ids = top15).getActiveCandidates()
                top5 = pool
                    .sortedByDescending { st.getCandidateCumulativeScore(it.id) }
                    .take(5)
                    .map { it.id }
            }
            st.copy(round = newRound, top15Ids = top15, top5Ids = top5)
        }
        _uiState.update {
            it.copy(
                currentCardIndex = 0,
                activeTab = if (newRound == "podium") MainTab.PODIUM else it.activeTab
            )
        }
    }

    fun setRoundNote(candidateId: Int, value: Double?) {
        val st = _uiState.value.evening
        if (st.round == "podium") return
        val rk = st.round
        val voter = st.activeVoter.trim().uppercase()
        val candKey = st.getCandidateById(candidateId)?.rtdbKey() ?: candidateId.toString()
        val clampedValue = value?.coerceIn(0.0, 10.0)

        updateEvening(
            rtdbPatch = {
                mapOf(
                    "scores/$rk/$candKey/$voter" to (clampedValue?.let { JsonPrimitive(it) } ?: JsonNull)
                )
            }
        ) { prev ->
            val roundScores = prev.scores[rk].orEmpty().toMutableMap()
            val voterScores = roundScores[voter].orEmpty().toMutableMap()
            if (clampedValue == null) {
                voterScores.remove(candidateId.toString())
            } else {
                voterScores[candidateId.toString()] = clampedValue
                val sound = when {
                    clampedValue < 5.0 -> "buzzer"
                    clampedValue >= 8.5 -> "ding"
                    else -> "star"
                }
                GalaAudioPlayer.playEffect(sound, prev.soundEnabled)
            }
            roundScores[voter] = voterScores
            val allScores = prev.scores.toMutableMap().apply { put(rk, roundScores) }
            prev.copy(scores = allScores)
        }
    }

    fun toggleHalfPoint(candidateId: Int) {
        val st = _uiState.value.evening
        if (st.round == "podium") return
        val current = st.getVoterRoundScore(st.round, st.activeVoter, candidateId)
        if (current == null) {
            setRoundNote(candidateId, 5.5)
            return
        }
        if (current >= 10.0) return
        val nextVal = if (current.hasHalfPoint()) floor(current) else minOf(10.0, floor(current) + 0.5)
        setRoundNote(candidateId, nextVal)
    }

    fun sendReaction(candidateId: Int, reactionType: ReactionType) {
        val st = _uiState.value.evening
        val cand = st.getCandidateById(candidateId) ?: return
        val voter = st.activeVoter.trim().uppercase()
        val eventObj = LastReactionEvent(
            id = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
            voter = voter,
            candidateRegion = cand.region,
            type = reactionType.key,
            label = reactionType.label
        )
        lastKnownReactionId = eventObj.id
        GalaAudioPlayer.playEffect(if (reactionType == ReactionType.BOF) "buzzer" else "ding", st.soundEnabled)
        triggerLiveReactionBanner(eventObj)

        val emoji = when (reactionType) {
            ReactionType.COEUR -> "❤️"
            ReactionType.CANON -> "🔥"
            ReactionType.BOF -> "🍅"
        }
        val candKey = cand.rtdbKey()

        updateEvening(
            rtdbPatch = { next ->
                val list = next.reactions[candidateId.toString()].orEmpty()
                mapOf(
                    "reactions/$candKey" to buildJsonArray {
                        list.forEach { item ->
                            add(buildJsonObject {
                                put("voter", item.voter)
                                put("type", item.type)
                                put("label", item.label)
                            })
                        }
                    },
                    "lastReaction" to buildJsonObject {
                        put("id", eventObj.id)
                        put("voter", eventObj.voter)
                        put("candidateRegion", eventObj.candidateRegion)
                        put("type", eventObj.type)
                        put("label", eventObj.label)
                    }
                )
            }
        ) { prev ->
            val currentList = prev.reactions[candidateId.toString()].orEmpty()
                .filter { !it.voter.equals(voter, ignoreCase = true) } +
                ReactionItem(voter = voter, type = reactionType.key, label = reactionType.label)
            val updatedReactions = prev.reactions.toMutableMap().apply {
                put(candidateId.toString(), currentList)
            }
            prev.copy(reactions = updatedReactions, lastReaction = eventObj)
        }

        val room = _uiState.value.currentRoomCode
        if (room != null) {
            viewModelScope.launch {
                rtdbSalonRepository.emitRoomEvent(
                    roomCode = room,
                    event = RtdbLatestEvent(
                        id = eventObj.id,
                        sender = clientId,
                        type = "LIVE_REACTION",
                        voter = voter,
                        region = cand.rtdbRegionLabel(),
                        emoji = emoji,
                        label = reactionType.label
                    )
                )
            }
        }
    }

    fun toggleQualifier(candidateId: Int) {
        val st = _uiState.value.evening
        val rk = st.round
        if (rk != "tour1" && rk != "tour2" && rk != "tour3") return
        val voter = st.activeVoter.trim().uppercase()
        if (st.isVoterValidated(rk, voter)) {
            showToast("Pronostic déjà verrouillé ! Cliquez sur Déverrouiller pour le modifier.")
            return
        }
        val list = st.getVoterQualifiers(rk, voter).toMutableList()
        val target = getQualifierTargetCount(rk)
        if (list.contains(candidateId)) {
            list.remove(candidateId)
        } else {
            if (list.size >= target) {
                GalaAudioPlayer.playEffect("buzzer", st.soundEnabled)
                showToast("Quota atteint ($target/$target) ! Décochez une candidate avant d'en ajouter une autre.")
                return
            }
            list.add(candidateId)
            GalaAudioPlayer.playEffect("star", st.soundEnabled)
        }
        updateEvening(
            rtdbPatch = { next ->
                val candKeyById = next.candidates.associate { it.id to it.rtdbKey() }
                mapOf(
                    "qualificationPicks/$rk/$voter" to buildJsonArray {
                        list.forEach { cid -> add(JsonPrimitive(candKeyById[cid] ?: cid.toString())) }
                    }
                )
            }
        ) { prev ->
            val roundQual = prev.qualifiers[rk].orEmpty().toMutableMap().apply { put(voter, list) }
            val allQual = prev.qualifiers.toMutableMap().apply { put(rk, roundQual) }
            prev.copy(qualifiers = allQual)
        }
    }

    fun moveQualifierOrder(candidateId: Int, delta: Int) {
        val st = _uiState.value.evening
        if (st.round != "tour3") return
        val voter = st.activeVoter.trim().uppercase()
        if (st.isVoterValidated("tour3", voter)) {
            showToast("Podium verrouillé ! Déverrouillez-le pour changer l’ordre.")
            return
        }
        val list = st.getVoterQualifiers("tour3", voter).toMutableList()
        val idx = list.indexOf(candidateId)
        val targetIdx = idx + delta
        if (idx < 0 || targetIdx !in list.indices) return
        val tmp = list[idx]
        list[idx] = list[targetIdx]
        list[targetIdx] = tmp
        GalaAudioPlayer.playEffect("star", st.soundEnabled)

        updateEvening(
            rtdbPatch = { next ->
                val candKeyById = next.candidates.associate { it.id to it.rtdbKey() }
                mapOf(
                    "qualificationPicks/tour3/$voter" to buildJsonArray {
                        list.forEach { cid -> add(JsonPrimitive(candKeyById[cid] ?: cid.toString())) }
                    }
                )
            }
        ) { prev ->
            val roundQual = prev.qualifiers["tour3"].orEmpty().toMutableMap().apply { put(voter, list) }
            val allQual = prev.qualifiers.toMutableMap().apply { put("tour3", roundQual) }
            prev.copy(qualifiers = allQual)
        }
    }

    fun autoSelectTopQualifiers() {
        val st = _uiState.value.evening
        val rk = st.round
        val voter = st.activeVoter.trim().uppercase()
        if (st.isVoterValidated(rk, voter)) {
            showToast("Pronostic déjà verrouillé !")
            return
        }
        val target = getQualifierTargetCount(rk)
        val pool = st.getActiveCandidates()
        val sorted = pool.sortedWith(
            compareByDescending<Candidate> { st.getVoterRoundScore(rk, voter, it.id) ?: -1.0 }
                .thenByDescending { st.getCandidateRoundAverage(rk, it.id) }
        )
        val picks = sorted.take(target).map { it.id }
        GalaAudioPlayer.playEffect("ding", st.soundEnabled)
        updateEvening(
            rtdbPatch = { next ->
                val candKeyById = next.candidates.associate { it.id to it.rtdbKey() }
                mapOf(
                    "qualificationPicks/$rk/$voter" to buildJsonArray {
                        picks.forEach { cid -> add(JsonPrimitive(candKeyById[cid] ?: cid.toString())) }
                    }
                )
            }
        ) { prev ->
            val roundQual = prev.qualifiers[rk].orEmpty().toMutableMap().apply { put(voter, picks) }
            val allQual = prev.qualifiers.toMutableMap().apply { put(rk, roundQual) }
            prev.copy(qualifiers = allQual)
        }
        showToast(
            if (rk == "tour3") "Podium pré-rempli selon vos notes ! Ajustez l’ordre avec ↑ ↓"
            else "Top $target pré-rempli selon vos notes !"
        )
    }

    fun openRecapModal() {
        val st = _uiState.value.evening
        val rk = st.round
        val list = st.getVoterQualifiers(rk, st.activeVoter)
        val target = getQualifierTargetCount(rk)
        if (list.size != target) {
            showToast("Vous devez sélectionner exactement $target candidates (${list.size}/$target).")
            return
        }
        _uiState.update { it.copy(activeModal = ActiveModal.RecapQualifiers) }
    }

    fun confirmQualificationValidation() {
        val st = _uiState.value.evening
        val rk = if (st.round == "podium") "tour3" else st.round
        val voter = st.activeVoter.trim().uppercase()
        val picksCount = st.getVoterQualifiers(rk, voter).size
        val valEvent = LastValidationEvent(
            id = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
            voter = voter,
            round = rk,
            timestamp = System.currentTimeMillis()
        )
        lastKnownValidationId = valEvent.id

        val updatedValidated = st.validated.toMutableMap().apply {
            val roundMap = this[rk].orEmpty().toMutableMap().apply { put(voter, true) }
            put(rk, roundMap)
        }
        val nextState = st.copy(validated = updatedValidated, lastValidationEvent = valEvent)
        val validatedCount = nextState.voters.count { nextState.isVoterValidated(rk, it) }
        val allReady = validatedCount == nextState.voters.size && nextState.voters.isNotEmpty()

        updateEvening(
            rtdbPatch = {
                mapOf(
                    "qualificationValidations/$rk/$voter" to RealtimeSalonRepository.buildValidationObject(picksCount),
                    "lastValidationEvent" to buildJsonObject {
                        put("id", valEvent.id)
                        put("voter", valEvent.voter)
                        put("round", valEvent.round)
                        put("timestamp", valEvent.timestamp)
                    },
                    "latestAlert" to buildJsonObject {
                        put("voter", voter)
                        put("count", picksCount)
                        put("round", rk)
                        put("allDone", allReady)
                    }
                )
            }
        ) { nextState }

        val room = _uiState.value.currentRoomCode
        if (room != null) {
            viewModelScope.launch {
                rtdbSalonRepository.emitRoomEvent(
                    roomCode = room,
                    event = RtdbLatestEvent(
                        id = valEvent.id,
                        sender = clientId,
                        type = "QUALIFICATION_VALIDATED",
                        voter = voter,
                        count = picksCount,
                        round = rk,
                        allDone = allReady
                    )
                )
            }
        }
        triggerValidationPopup(valEvent, nextState)
    }

    private fun triggerValidationPopup(eventData: LastValidationEvent, targetState: EveningState) {
        val rk = if (eventData.round == "podium") "tour3" else eventData.round
        val normalizedEvent = if (eventData.round == rk) eventData else eventData.copy(round = rk)
        val validatedCount = targetState.voters.count { targetState.isVoterValidated(rk, it) }
        val allReady = validatedCount == targetState.voters.size && targetState.voters.isNotEmpty()
        GalaAudioPlayer.playEffect(if (allReady) "fanfare" else "ding", targetState.soundEnabled)
        triggerConfetti(big = allReady)
        _uiState.update { it.copy(activeModal = ActiveModal.QualificationPopup(normalizedEvent)) }
    }

    fun unlockQualificationValidation() {
        val st = _uiState.value.evening
        val rk = if (st.round == "podium") "tour3" else st.round
        val voter = st.activeVoter.trim().uppercase()
        updateEvening(
            rtdbPatch = {
                mapOf("qualificationValidations/$rk/$voter" to JsonNull)
            }
        ) { prev ->
            val roundMap = prev.validated[rk].orEmpty().toMutableMap().apply { put(voter, false) }
            val allVal = prev.validated.toMutableMap().apply { put(rk, roundMap) }
            prev.copy(validated = allVal)
        }
    }

    fun openOfficialTvResultsModal() {
        val st = _uiState.value.evening
        val initialSelection = when (st.round) {
            "tour1" -> st.officialTvResults["tour1"].orEmpty().ifEmpty { st.top15Ids }.take(12)
            "tour2" -> st.officialTvResults["tour2"].orEmpty().ifEmpty { st.top5Ids }.take(5)
            else -> st.officialTvResults["podium"].orEmpty()
        }
        _uiState.update {
            it.copy(
                tempTvSelectedIds = initialSelection,
                activeModal = ActiveModal.OfficialTvResults
            )
        }
    }

    fun toggleTvCandidateSelection(candidateId: Int, max: Int) {
        val current = _uiState.value.tempTvSelectedIds.toMutableList()
        if (current.contains(candidateId)) {
            current.remove(candidateId)
        } else {
            if (current.size >= max) {
                showToast("Maximum $max candidates.")
                return
            }
            current.add(candidateId)
            GalaAudioPlayer.playEffect("star", _uiState.value.evening.soundEnabled)
        }
        _uiState.update { it.copy(tempTvSelectedIds = current) }
    }

    fun confirmOfficialTvResults() {
        val st = _uiState.value.evening
        val selected = _uiState.value.tempTvSelectedIds
        val rk = st.round
        val emittedRound: String
        when (rk) {
            "tour1" -> {
                if (selected.size != 12) {
                    showToast("Sélectionnez exactement 12 candidates (${selected.size}/12).")
                    return
                }
                emittedRound = "tour1"
                val ann = LastAnnouncementEvent(System.currentTimeMillis(), "top15")
                lastKnownAnnouncementId = ann.id
                updateEvening(
                    rtdbPatch = { next ->
                        val candKeyById = next.candidates.associate { it.id to it.rtdbKey() }
                        val slugs = buildJsonArray { selected.forEach { add(JsonPrimitive(candKeyById[it] ?: it.toString())) } }
                        mapOf(
                            "officialTvWinners/tour1" to slugs,
                            "top15Ids" to slugs,
                            "candidates" to rtdbSalonRepository.encodeCandidatesJsonArray(next),
                            "currentRound" to JsonPrimitive("tour2"),
                            "lastAnnouncement" to buildJsonObject {
                                put("id", ann.id)
                                put("type", ann.type)
                            },
                            "latestAlert" to buildJsonObject {
                                put("voter", "VERDICT TV")
                                put("count", selected.size)
                                put("round", "tour1")
                            }
                        )
                    }
                ) { prev ->
                    val official = prev.officialTvResults.toMutableMap().apply { put("tour1", selected) }
                    prev.copy(
                        officialTvResults = official,
                        top15Ids = selected,
                        lastAnnouncement = ann,
                        round = "tour2"
                    )
                }
                GalaAudioPlayer.playEffect("fanfare", st.soundEnabled)
                triggerConfetti(big = true)
                _uiState.update {
                    it.copy(
                        currentCardIndex = 0,
                        activeModal = ActiveModal.JuryAwards("tour1")
                    )
                }
            }
            "tour2" -> {
                if (selected.size != 5) {
                    showToast("Sélectionnez exactement 5 finalistes (${selected.size}/5).")
                    return
                }
                emittedRound = "tour2"
                val ann = LastAnnouncementEvent(System.currentTimeMillis(), "top5")
                lastKnownAnnouncementId = ann.id
                updateEvening(
                    rtdbPatch = { next ->
                        val candKeyById = next.candidates.associate { it.id to it.rtdbKey() }
                        val slugs = buildJsonArray { selected.forEach { add(JsonPrimitive(candKeyById[it] ?: it.toString())) } }
                        mapOf(
                            "officialTvWinners/tour2" to slugs,
                            "top5Ids" to slugs,
                            "candidates" to rtdbSalonRepository.encodeCandidatesJsonArray(next),
                            "currentRound" to JsonPrimitive("tour3"),
                            "lastAnnouncement" to buildJsonObject {
                                put("id", ann.id)
                                put("type", ann.type)
                            },
                            "latestAlert" to buildJsonObject {
                                put("voter", "VERDICT TV")
                                put("count", selected.size)
                                put("round", "tour2")
                            }
                        )
                    }
                ) { prev ->
                    val official = prev.officialTvResults.toMutableMap().apply { put("tour2", selected) }
                    prev.copy(
                        officialTvResults = official,
                        top5Ids = selected,
                        lastAnnouncement = ann,
                        round = "tour3"
                    )
                }
                GalaAudioPlayer.playEffect("fanfare", st.soundEnabled)
                triggerConfetti(big = true)
                _uiState.update {
                    it.copy(
                        currentCardIndex = 0,
                        activeModal = ActiveModal.JuryAwards("tour2")
                    )
                }
            }
            else -> {
                if (selected.isEmpty()) {
                    showToast("Sélectionnez au moins Miss France dans l’ordre.")
                    return
                }
                emittedRound = "tour3"
                val ann = LastAnnouncementEvent(System.currentTimeMillis(), "podium")
                lastKnownAnnouncementId = ann.id
                updateEvening(
                    rtdbPatch = { next ->
                        val candKeyById = next.candidates.associate { it.id to it.rtdbKey() }
                        val slugs = buildJsonArray { selected.forEach { add(JsonPrimitive(candKeyById[it] ?: it.toString())) } }
                        mapOf(
                            "officialTvWinners/tour3" to slugs,
                            "candidates" to rtdbSalonRepository.encodeCandidatesJsonArray(next),
                            "currentRound" to JsonPrimitive("podium"),
                            "podium" to buildJsonObject {
                                next.podium.missFrance?.let { put("missFrance", candKeyById[it] ?: it.toString()) }
                                next.podium.dauphine1?.let { put("dauphine1", candKeyById[it] ?: it.toString()) }
                                next.podium.dauphine2?.let { put("dauphine2", candKeyById[it] ?: it.toString()) }
                                next.podium.dauphine3?.let { put("dauphine3", candKeyById[it] ?: it.toString()) }
                                next.podium.dauphine4?.let { put("dauphine4", candKeyById[it] ?: it.toString()) }
                            },
                            "lastAnnouncement" to buildJsonObject {
                                put("id", ann.id)
                                put("type", ann.type)
                            },
                            "latestAlert" to buildJsonObject {
                                put("voter", "MISS FRANCE ÉLUE")
                                put("count", selected.size)
                                put("round", "tour3")
                            }
                        )
                    }
                ) { prev ->
                    val official = prev.officialTvResults.toMutableMap().apply { put("podium", selected) }
                    prev.copy(
                        officialTvResults = official,
                        podium = PodiumState(
                            missFrance = selected.getOrNull(0),
                            dauphine1 = selected.getOrNull(1),
                            dauphine2 = selected.getOrNull(2),
                            dauphine3 = selected.getOrNull(3),
                            dauphine4 = selected.getOrNull(4)
                        ),
                        round = "podium",
                        lastAnnouncement = ann
                    )
                }
                GalaAudioPlayer.playEffect("fanfare", st.soundEnabled)
                triggerConfetti(big = true)
                _uiState.update {
                    it.copy(
                        activeTab = MainTab.PODIUM,
                        activeModal = ActiveModal.JuryAwards("tour3")
                    )
                }
            }
        }

        val room = _uiState.value.currentRoomCode
        if (room != null) {
            viewModelScope.launch {
                rtdbSalonRepository.emitRoomEvent(
                    roomCode = room,
                    event = RtdbLatestEvent(
                        id = "${System.currentTimeMillis()}_tv_${UUID.randomUUID().toString().take(4)}",
                        sender = clientId,
                        type = "TV_RESULTS_VALIDATED",
                        round = emittedRound
                    )
                )
            }
        }
    }

    fun toggleSound() {
        updateEvening(syncRtdb = false) { it.copy(soundEnabled = !it.soundEnabled) }
    }

    fun toggleTheme() {
        updateEvening(syncRtdb = false) { it.copy(darkMode = !it.darkMode) }
    }

    fun executeFullReset(clearGuests: Boolean) {
        val linkedKeeper = _uiState.value.linkedProfileVoter
        updateEvening { st ->
            val keeper = (linkedKeeper ?: st.activeVoter).trim().uppercase().ifBlank { "CEDRIC" }
            st.copy(
                round = "tour1",
                activeVoter = keeper,
                voters = if (clearGuests) listOf(keeper) else st.voters,
                adminVoter = if (clearGuests) keeper else st.adminVoter,
                scores = mapOf("tour1" to emptyMap(), "tour2" to emptyMap(), "tour3" to emptyMap()),
                qualifiers = mapOf("tour1" to emptyMap(), "tour2" to emptyMap(), "tour3" to emptyMap()),
                validated = mapOf("tour1" to emptyMap(), "tour2" to emptyMap(), "tour3" to emptyMap()),
                officialTvResults = mapOf("tour1" to emptyList(), "tour2" to emptyList(), "podium" to emptyList()),
                top15Ids = emptyList(),
                top5Ids = emptyList(),
                podium = PodiumState(),
                reactions = emptyMap(),
                lastReaction = null,
                lastAnnouncement = null,
                lastValidationEvent = null
            )
        }
        _uiState.update {
            it.copy(
                currentCardIndex = 0,
                activeTab = MainTab.VOTE,
                activeModal = ActiveModal.None
            )
        }
        showToast("Nouvelle soirée prête !")
    }

    fun runFullElectionSimulation() {
        val current = _uiState.value.evening
        val activeVoter = current.activeVoter.ifBlank { "CEDRIC" }
        val simVoters = (listOf(activeVoter, "LEANE", "ALICE", "MAMIE")).distinct()
        val candidates = current.candidates.ifEmpty { DEFAULT_CANDIDATES }

        val t1Scores = mutableMapOf<String, Map<String, Double>>()
        val t1Quals = mutableMapOf<String, List<Int>>()
        val t1Val = mutableMapOf<String, Boolean>()

        simVoters.forEachIndexed { vIdx, v ->
            val vMap = mutableMapOf<String, Double>()
            candidates.forEachIndexed { cIdx, c ->
                val raw = 5.5 + ((cIdx * 7 + vIdx * 3) % 5) + (if (vIdx == 1) -1.0 else 0.0)
                val rounded = ((raw * 2.0).roundToInt() / 2.0).coerceIn(2.0, 10.0)
                vMap[c.id.toString()] = rounded
            }
            t1Scores[v] = vMap
            t1Quals[v] = candidates.sortedByDescending { vMap[it.id.toString()] ?: 0.0 }.take(12).map { it.id }
            t1Val[v] = true
        }

        val tempT1State = current.copy(voters = simVoters, scores = mapOf("tour1" to t1Scores))
        val top12 = candidates.sortedByDescending { tempT1State.getCandidateRoundAverage("tour1", it.id) }
            .take(12).map { it.id }

        val t2Scores = mutableMapOf<String, Map<String, Double>>()
        val t2Quals = mutableMapOf<String, List<Int>>()
        val t2Val = mutableMapOf<String, Boolean>()
        simVoters.forEachIndexed { vIdx, v ->
            val vMap = mutableMapOf<String, Double>()
            top12.forEachIndexed { idx, id ->
                val prev = t1Scores[v]?.get(id.toString()) ?: 7.0
                vMap[id.toString()] = minOf(10.0, prev + if ((idx + vIdx) % 2 == 0) 0.5 else 0.0)
            }
            t2Scores[v] = vMap
            t2Quals[v] = top12.sortedByDescending { vMap[it.toString()] ?: 0.0 }.take(5)
            t2Val[v] = true
        }

        val tempT2State = tempT1State.copy(scores = mapOf("tour1" to t1Scores, "tour2" to t2Scores))
        val top5 = top12.sortedByDescending { tempT2State.getCandidateCumulativeScore(it) }.take(5)

        val t3Scores = mutableMapOf<String, Map<String, Double>>()
        val t3Quals = mutableMapOf<String, List<Int>>()
        val t3Val = mutableMapOf<String, Boolean>()
        simVoters.forEachIndexed { vIdx, v ->
            val vMap = mutableMapOf<String, Double>()
            top5.forEachIndexed { idx, id ->
                val prev = t2Scores[v]?.get(id.toString()) ?: 8.0
                vMap[id.toString()] = minOf(10.0, prev + if (idx == vIdx) 0.5 else 0.0)
            }
            t3Scores[v] = vMap
            t3Quals[v] = top5.sortedByDescending { vMap[it.toString()] ?: 0.0 }
            t3Val[v] = true
        }

        val finalState = tempT2State.copy(
            round = "podium",
            top15Ids = top12,
            top5Ids = top5,
            scores = mapOf("tour1" to t1Scores, "tour2" to t2Scores, "tour3" to t3Scores),
            qualifiers = mapOf("tour1" to t1Quals, "tour2" to t2Quals, "tour3" to t3Quals),
            validated = mapOf("tour1" to t1Val, "tour2" to t2Val, "tour3" to t3Val)
        )
        val finalFive = top5.sortedByDescending { finalState.getCandidateCumulativeScore(it) }

        val completed = finalState.copy(
            officialTvResults = mapOf("tour1" to top12, "tour2" to top5, "podium" to finalFive),
            podium = PodiumState(
                missFrance = finalFive.getOrNull(0),
                dauphine1 = finalFive.getOrNull(1),
                dauphine2 = finalFive.getOrNull(2),
                dauphine3 = finalFive.getOrNull(3),
                dauphine4 = finalFive.getOrNull(4)
            )
        )

        updateEvening { completed }
        _uiState.update {
            it.copy(
                activeTab = MainTab.PODIUM,
                activeModal = ActiveModal.None
            )
        }
        GalaAudioPlayer.playEffect("fanfare", completed.soundEnabled)
        triggerConfetti(big = true)
        showToast("Simulation complète générée ! Découvrez le Podium et le Bilan PDF.")
    }

    fun saveEditionTitle(title: String) {
        val clean = title.trim()
        if (clean.isBlank()) return
        updateEvening(
            rtdbPatch = { next -> mapOf("editionTitle" to JsonPrimitive(next.editionTitle)) }
        ) { it.copy(editionTitle = clean.take(80)) }
        showToast("Titre mis à jour : $clean")
    }

    fun saveCandidatesList(updated: List<Candidate>) {
        if (updated.isEmpty()) {
            showToast("Il faut au moins une candidate.")
            return
        }
        val clean = sanitizeCandidates(updated)
        updateEvening(
            rtdbPatch = { next -> mapOf("candidates" to rtdbSalonRepository.encodeCandidatesJsonArray(next)) }
        ) { it.copy(candidates = clean) }
        closeModal()
        showToast("Liste sauvegardée (${clean.size} candidates) !")
    }

    fun applyBulkTextImport(rawText: String, resetScores: Boolean) {
        val parsed = parseBulkCandidatesText(rawText)
        if (parsed.isEmpty()) {
            showToast("Aucune candidate valide détectée dans le texte.")
            return
        }
        applyImportedCandidates(parsed, resetScores)
        showToast("${parsed.size} candidates importées avec succès !")
    }

    fun applyHtmlImport(rawHtml: String, resetScores: Boolean) {
        val parsed = extractOfficialCandidatesFromHtml(rawHtml)
        if (parsed.size >= 10) {
            applyImportedCandidates(parsed, resetScores)
            showToast("${parsed.size} candidates officielles et leurs portraits importés !")
        } else {
            showToast("Aucune fiche officielle reconnue. Collez le code source de miss-france.fr/concours/candidates.")
        }
    }

    private fun applyImportedCandidates(parsed: List<Candidate>, resetScores: Boolean) {
        updateEvening(
            rtdbPatch = if (resetScores) null else { next ->
                mapOf("candidates" to rtdbSalonRepository.encodeCandidatesJsonArray(next))
            }
        ) { st ->
            if (resetScores) {
                st.copy(
                    candidates = parsed,
                    round = "tour1",
                    scores = mapOf("tour1" to emptyMap(), "tour2" to emptyMap(), "tour3" to emptyMap()),
                    qualifiers = mapOf("tour1" to emptyMap(), "tour2" to emptyMap(), "tour3" to emptyMap()),
                    validated = mapOf("tour1" to emptyMap(), "tour2" to emptyMap(), "tour3" to emptyMap()),
                    officialTvResults = mapOf("tour1" to emptyList(), "tour2" to emptyList(), "podium" to emptyList()),
                    top15Ids = emptyList(),
                    top5Ids = emptyList(),
                    podium = PodiumState(),
                    reactions = emptyMap()
                )
            } else {
                st.copy(candidates = parsed)
            }
        }
        _uiState.update { it.copy(currentCardIndex = 0) }
    }

    fun setGithubCandidatesUrl(url: String) {
        _uiState.update { it.copy(githubCandidatesUrl = url) }
    }

    fun syncCandidatesFromGithub(
        urlOverride: String? = null,
        manual: Boolean = true,
        resetScores: Boolean = false
    ) {
        val targetUrl = (urlOverride ?: _uiState.value.githubCandidatesUrl)
            .trim()
            .ifBlank { GithubCandidatesRepository.DEFAULT_GITHUB_CANDIDATES_BLOB_URL }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    githubCandidatesUrl = targetUrl,
                    isLoadingGithubCandidates = true,
                    githubSyncError = null
                )
            }

            val result = githubRepository.fetchCandidates(targetUrl)
            result.onSuccess { fetched ->
                val remoteList = fetched.candidates
                val remoteTitle = fetched.editionTitle?.takeIf { it.isNotBlank() }?.take(80)
                val current = _uiState.value.evening

                if (manual) {
                    applyImportedCandidates(remoteList, resetScores)
                    if (remoteTitle != null) {
                        updateEvening(
                            rtdbPatch = { next -> mapOf("editionTitle" to JsonPrimitive(next.editionTitle)) }
                        ) { it.copy(editionTitle = remoteTitle) }
                    }
                    showToast("${remoteList.size} candidates officielles chargées !")
                } else if (!hasEveningProgress(current)) {
                    val nextTitle = remoteTitle ?: current.editionTitle
                    if (current.candidates != remoteList || current.editionTitle != nextTitle) {
                        updateEvening(
                            rtdbPatch = { next ->
                                mapOf(
                                    "editionTitle" to JsonPrimitive(next.editionTitle),
                                    "candidates" to rtdbSalonRepository.encodeCandidatesJsonArray(next)
                                )
                            }
                        ) {
                            it.copy(
                                editionTitle = nextTitle,
                                candidates = remoteList
                            )
                        }
                    }
                } else {
                    val merged = current.candidates.map { existing ->
                        val match = remoteList.firstOrNull { it.slugId.isNotBlank() && it.slugId == existing.slugId }
                            ?: remoteList.firstOrNull { it.id == existing.id }
                            ?: remoteList.firstOrNull {
                                normalizeRegionKey(it.region) == normalizeRegionKey(existing.region)
                            }
                        if (match != null) {
                            existing.copy(
                                region = match.region.ifBlank { existing.region },
                                name = match.name.ifBlank { existing.name },
                                age = match.age.ifBlank { existing.age },
                                height = match.height.ifBlank { existing.height },
                                photo = match.photo.ifBlank { existing.photo },
                                slugId = match.slugId.ifBlank { existing.slugId }
                            )
                        } else {
                            existing
                        }
                    }
                    if (merged != current.candidates) {
                        updateEvening(
                            rtdbPatch = { next ->
                                mapOf("candidates" to rtdbSalonRepository.encodeCandidatesJsonArray(next))
                            }
                        ) { it.copy(candidates = merged) }
                    }
                }

                _uiState.update {
                    it.copy(
                        isLoadingGithubCandidates = false,
                        githubSyncSummary = "${remoteList.size} Miss officielles à jour",
                        githubSyncError = null
                    )
                }
            }.onFailure { err ->
                val msg = err.message ?: "Impossible de charger la liste officielle pour le moment."
                _uiState.update {
                    it.copy(
                        isLoadingGithubCandidates = false,
                        githubSyncError = msg
                    )
                }
                if (manual) {
                    showToast(msg)
                }
            }
        }
    }

    private fun hasEveningProgress(state: EveningState): Boolean {
        val hasScores = state.scores.values.any { roundMap -> roundMap.values.any { it.isNotEmpty() } }
        val hasQualifiers = state.qualifiers.values.any { roundMap -> roundMap.values.any { it.isNotEmpty() } }
        val hasOfficial = state.officialTvResults.values.any { it.isNotEmpty() }
        return hasScores || hasQualifiers || hasOfficial || state.podium.missFrance != null
    }

    fun exportFullEveningJson(): String = localStore.exportStateJson(_uiState.value.evening)

    fun importFullEveningJson(raw: String) {
        val imported = localStore.importStateJson(raw)
        if (imported == null) {
            showToast("Fichier de sauvegarde non reconnu.")
            return
        }
        updateEvening { imported }
        closeModal()
        showToast("Soirée restaurée avec succès !")
    }

    fun exportPromotionJson(): String {
        val st = _uiState.value.evening
        return json.encodeToString(
            PromotionBackupPayload(
                editionTitle = st.editionTitle,
                candidates = st.candidates,
                exportedAt = Instant.now().toString()
            )
        )
    }

    fun importPromotionJson(raw: String) {
        try {
            val payload = json.decodeFromString<PromotionBackupPayload>(raw)
            val clean = sanitizeCandidates(payload.candidates)
            updateEvening { st ->
                st.copy(
                    editionTitle = payload.editionTitle.ifBlank { st.editionTitle },
                    candidates = clean
                )
            }
            showToast("Promotion chargée (${clean.size} candidates) !")
        } catch (_: Exception) {
            showToast("Impossible de lire le fichier de promotion.")
        }
    }

    fun hostRoom() {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val code = (1..4).map { chars.random() }.joinToString("")
        val current = _uiState.value.evening
        val creatorName = current.activeVoter.ifBlank { current.voters.firstOrNull() ?: "CEDRIC" }
        val hostState = current.copy(
            adminVoter = creatorName,
            updatedAt = System.currentTimeMillis()
        )
        _uiState.update { it.copy(evening = hostState, syncStatus = SyncStatus.SYNCING) }
        viewModelScope.launch {
            localStore.saveState(currentUserId, hostState)
            val res = rtdbSalonRepository.createSalon(code, hostState, clientId)
            if (res.isSuccess) {
                localStore.saveActiveRoom(currentUserId, code)
                _uiState.update {
                    it.copy(
                        isRoomCreator = true,
                        salonMemberCount = hostState.voters.size
                    )
                }
                attachSalonObserver(code)
                showToast("Salon Cloud $code actif et prêt !")
            } else {
                _uiState.update { it.copy(syncStatus = SyncStatus.ERROR) }
                showToast(res.exceptionOrNull()?.message ?: "Impossible de créer le salon Cloud.")
            }
        }
    }

    fun joinRoom(rawCode: String) {
        val code = rawCode.trim().uppercase()
        if (code.length < 3) {
            showToast("Entrez un code de salon valide.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(syncStatus = SyncStatus.SYNCING) }
            val localBefore = _uiState.value.evening
            val res = rtdbSalonRepository.joinSalon(code, localBefore.candidates)
            res.onSuccess { salon ->
                localStore.saveActiveRoom(currentUserId, code)
                val localVoter = (_uiState.value.linkedProfileVoter ?: localBefore.activeVoter).trim().uppercase()
                val alreadyInRoom = salon.state.voters.any { it.equals(localVoter, ignoreCase = true) }

                val effectiveCandidates = if (salon.hasExplicitCandidates) {
                    salon.state.candidates
                } else {
                    localBefore.candidates
                }

                val mergedVoters = if (localVoter.isNotBlank() && !alreadyInRoom) {
                    (salon.state.voters + localVoter).distinct()
                } else {
                    salon.state.voters
                }
                val mergedProfiles = salon.state.voterProfiles.toMutableMap().apply {
                    if (localVoter.isNotBlank() && !containsKey(localVoter)) {
                        val localProf = localBefore.getVoterProfileSafe(localVoter)
                        val enriched = if (localProf.avatar.isNullOrBlank() && !googlePhotoUrl.isNullOrBlank()) {
                            localProf.copy(avatar = googlePhotoUrl)
                        } else {
                            localProf
                        }
                        put(localVoter, enriched)
                    }
                }
                val effectiveState = salon.state.copy(
                    candidates = effectiveCandidates,
                    voters = mergedVoters,
                    voterProfiles = mergedProfiles
                )

                _uiState.update {
                    it.copy(
                        isRoomCreator = effectiveState.resolvedAdminVoter().equals(localVoter, ignoreCase = true),
                        salonMemberCount = effectiveState.voters.size
                    )
                }
                applyRemoteSalonState(effectiveState)
                attachSalonObserver(code)

                if (localVoter.isNotBlank() && !alreadyInRoom) {
                    val prof = mergedProfiles[localVoter] ?: VoterProfile()
                    rtdbSalonRepository.patchSharedPaths(
                        roomCode = code,
                        updates = mapOf(
                            "voters" to buildJsonArray { mergedVoters.forEach { add(JsonPrimitive(it)) } },
                            "voterProfiles/$localVoter" to encodeVoterProfileJson(prof)
                        ),
                        senderId = clientId
                    )
                }
                showToast("Salon Cloud $code connecté !")
            }.onFailure { err ->
                _uiState.update { it.copy(syncStatus = SyncStatus.ERROR) }
                showToast(err.message ?: "Salon $code introuvable.")
            }
        }
    }

    fun disconnectRoom() {
        salonObserveJob?.cancel()
        salonObserveJob = null
        viewModelScope.launch {
            localStore.saveActiveRoom(currentUserId, null)
            _uiState.update {
                it.copy(
                    currentRoomCode = null,
                    isRoomCreator = false,
                    salonMemberCount = 0,
                    syncStatus = SyncStatus.OFFLINE
                )
            }
            showToast("Déconnecté du salon.")
        }
    }

    fun openModal(modal: ActiveModal) {
        _uiState.update { it.copy(activeModal = modal) }
    }

    fun closeModal() {
        _uiState.update { it.copy(activeModal = ActiveModal.None) }
    }

    fun navigateLightbox(delta: Int) {
        val modal = _uiState.value.activeModal
        if (modal !is ActiveModal.PhotoLightbox) return
        val pool = _uiState.value.evening.getActiveCandidates()
        if (pool.isEmpty()) return
        val idx = pool.indexOfFirst { it.id == modal.candidateId }
        val nextIdx = if (idx >= 0) ((idx + delta + pool.size) % pool.size) else 0
        _uiState.update { it.copy(activeModal = ActiveModal.PhotoLightbox(pool[nextIdx].id)) }
    }

    private fun encodeVoterProfileJson(profile: VoterProfile): JsonElement = buildJsonObject {
        put("bio", profile.bio)
        val av = profile.avatar
        if (av != null && !(av.startsWith("data:") && av.length > 40_000)) {
            put("avatar", av)
        } else {
            put("avatar", JsonNull)
        }
    }
}
