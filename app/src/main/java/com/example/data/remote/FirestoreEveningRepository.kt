package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.Candidate
import com.example.data.model.EveningState
import com.example.data.model.LastAnnouncementEvent
import com.example.data.model.LastReactionEvent
import com.example.data.model.LastValidationEvent
import com.example.data.model.PodiumState
import com.example.data.model.ReactionItem
import com.example.data.model.VoterProfile
import com.example.data.model.resolvedAdminVoter
import com.example.data.model.sanitizeCandidates
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class RemoteEveningSnapshot(
    val state: EveningState,
    val lastSender: String
)

data class SalonRemoteSnapshot(
    val roomCode: String,
    val hostId: String,
    val memberUids: List<String>,
    val state: EveningState,
    val lastSender: String
)

class FirestoreEveningRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserEvening(userId: String): Flow<RemoteEveningSnapshot?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docPath = "users/$uid/evenings/current"
        emitAll(
            db.collection("users").document(uid).collection("evenings").document("current")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else decodeEveningSnapshot(snapshot)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docPath)
                    }
                    throw error
                }
        )
    }

    suspend fun saveUserEvening(userId: String, state: EveningState, senderId: String): Result<Unit> {
        val docPath = "users/$userId/evenings/current"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val docRef = db.collection("users").document(uid).collection("evenings").document("current")
            val existing = docRef.get().await()
            val sharedFields = buildSharedPayloadMap(state, senderId)
            val fullPayload = sharedFields.toMutableMap().apply {
                put("activeVoter", state.activeVoter.ifBlank { "CEDRIC" }.take(40))
                put("soundEnabled", state.soundEnabled)
                put("darkMode", state.darkMode)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            if (existing.exists()) {
                docRef.update(fullPayload).await()
            } else {
                fullPayload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(fullPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeSalon(roomCode: String): Flow<SalonRemoteSnapshot?> = flow {
        val uid = requireUserId()
        val cleanCode = roomCode.trim().uppercase()
        require(cleanCode.matches(Regex("^[A-Z0-9]{3,12}$"))) { "Code salon invalide" }
        val docPath = "salons/$cleanCode"
        emitAll(
            db.collection("salons").document(cleanCode)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else decodeSalonSnapshot(snapshot)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docPath)
                    }
                    throw error
                }
        )
    }

    fun observeUserSalons(userId: String): Flow<List<String>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        emitAll(
            db.collection("salons")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { querySnapshot -> querySnapshot.documents.map { it.id } }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, "salons")
                    }
                    throw error
                }
        )
    }

    suspend fun createSalon(roomCode: String, state: EveningState, senderId: String): Result<Unit> {
        val cleanCode = roomCode.trim().uppercase()
        val docPath = "salons/$cleanCode"
        return try {
            val uid = requireUserId()
            require(cleanCode.matches(Regex("^[A-Z0-9]{3,12}$"))) { "Code salon invalide" }
            val docRef = db.collection("salons").document(cleanCode)
            val payload = buildSharedPayloadMap(state, senderId).toMutableMap().apply {
                put("hostId", uid)
                put("memberUids", listOf(uid))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinSalon(roomCode: String): Result<SalonRemoteSnapshot> {
        val cleanCode = roomCode.trim().uppercase()
        val docPath = "salons/$cleanCode"
        return try {
            val uid = requireUserId()
            require(cleanCode.matches(Regex("^[A-Z0-9]{3,12}$"))) { "Code salon invalide" }
            val docRef = db.collection("salons").document(cleanCode)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Salon $cleanCode introuvable"))
            }
            val currentMembers = (snap.get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            if (!currentMembers.contains(uid)) {
                docRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val updatedSnap = docRef.get().await()
            val decoded = decodeSalonSnapshot(updatedSnap)
                ?: return Result.failure(IllegalStateException("Données salon invalides"))
            Result.success(decoded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushSalonUpdate(roomCode: String, state: EveningState, senderId: String): Result<Unit> {
        val cleanCode = roomCode.trim().uppercase()
        val docPath = "salons/$cleanCode"
        return try {
            requireUserId()
            require(cleanCode.matches(Regex("^[A-Z0-9]{3,12}$"))) { "Code salon invalide" }
            val payload = buildSharedPayloadMap(state, senderId).toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("salons").document(cleanCode).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveSalon(roomCode: String): Result<Unit> {
        val cleanCode = roomCode.trim().uppercase()
        val docPath = "salons/$cleanCode"
        return try {
            val uid = requireUserId()
            db.collection("salons").document(cleanCode).update(
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun buildSharedPayloadMap(state: EveningState, senderId: String): Map<String, Any> {
        val safeCandidates = sanitizeCandidates(state.candidates).take(45).map { c ->
            val safePhoto = if (c.photo.startsWith("data:") && c.photo.length > 20000) "" else c.photo
            mapOf(
                "id" to c.id,
                "region" to c.region,
                "name" to c.name,
                "age" to c.age,
                "height" to c.height,
                "photo" to safePhoto
            )
        }
        val safeVoterProfiles = state.voterProfiles.mapValues { (_, prof) ->
            val safeAvatar = prof.avatar?.let { av ->
                if (av.startsWith("data:") && av.length > 20000) null else av
            }
            mapOf(
                "bio" to prof.bio,
                "avatar" to safeAvatar
            ).filterValues { it != null }
        }
        val safePodium = mapOf(
            "missFrance" to state.podium.missFrance,
            "dauphine1" to state.podium.dauphine1,
            "dauphine2" to state.podium.dauphine2,
            "dauphine3" to state.podium.dauphine3,
            "dauphine4" to state.podium.dauphine4
        ).filterValues { it != null }

        val safeReactions = state.reactions.mapValues { (_, list) ->
            list.map { r ->
                mapOf("voter" to r.voter, "type" to r.type, "label" to r.label)
            }
        }

        val lastReactionMap = state.lastReaction?.let {
            mapOf(
                "id" to it.id,
                "voter" to it.voter,
                "candidateRegion" to it.candidateRegion,
                "type" to it.type,
                "label" to it.label
            )
        }
        val lastAnnouncementMap = state.lastAnnouncement?.let {
            mapOf("id" to it.id, "type" to it.type)
        }
        val lastValidationMap = state.lastValidationEvent?.let {
            mapOf(
                "id" to it.id,
                "voter" to it.voter,
                "round" to it.round,
                "timestamp" to it.timestamp
            )
        }

        val safeRound = if (state.round in setOf("tour1", "tour2", "tour3", "podium")) state.round else "tour1"
        val safeVoters = state.voters.ifEmpty { listOf("CEDRIC") }.take(30)

        return mapOf(
            "editionTitle" to state.editionTitle.ifBlank { "Miss France 2027" }.take(80),
            "round" to safeRound,
            "voters" to safeVoters,
            "adminVoter" to state.resolvedAdminVoter(),
            "candidates" to safeCandidates,
            "voterProfiles" to safeVoterProfiles,
            "scores" to state.scores,
            "qualifiers" to state.qualifiers,
            "validated" to state.validated,
            "officialTvResults" to state.officialTvResults,
            "top15Ids" to state.top15Ids.take(30),
            "top5Ids" to state.top5Ids.take(10),
            "podium" to safePodium,
            "reactions" to safeReactions,
            "lastReaction" to lastReactionMap,
            "lastAnnouncement" to lastAnnouncementMap,
            "lastValidationEvent" to lastValidationMap,
            "lastSender" to senderId.take(128)
        ).filterValues { it != null } as Map<String, Any>
    }

    private fun decodeEveningSnapshot(doc: DocumentSnapshot): RemoteEveningSnapshot? {
        val data = doc.data ?: return null
        val state = decodeSharedFields(data, doc)
        val activeVoter = (data["activeVoter"] as? String)?.takeIf { it.isNotBlank() } ?: state.voters.firstOrNull() ?: "CEDRIC"
        val soundEnabled = data["soundEnabled"] as? Boolean ?: true
        val darkMode = data["darkMode"] as? Boolean ?: true
        val lastSender = data["lastSender"] as? String ?: ""
        return RemoteEveningSnapshot(
            state = state.copy(
                activeVoter = activeVoter,
                soundEnabled = soundEnabled,
                darkMode = darkMode
            ),
            lastSender = lastSender
        )
    }

    private fun decodeSalonSnapshot(doc: DocumentSnapshot): SalonRemoteSnapshot? {
        val data = doc.data ?: return null
        val state = decodeSharedFields(data, doc)
        val hostId = data["hostId"] as? String ?: ""
        val memberUids = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        val lastSender = data["lastSender"] as? String ?: ""
        return SalonRemoteSnapshot(
            roomCode = doc.id,
            hostId = hostId,
            memberUids = memberUids,
            state = state,
            lastSender = lastSender
        )
    }

    private fun decodeSharedFields(data: Map<String, Any?>, doc: DocumentSnapshot): EveningState {
        val editionTitle = (data["editionTitle"] as? String)?.takeIf { it.isNotBlank() } ?: "Miss France 2027"
        val roundRaw = data["round"] as? String ?: "tour1"
        val round = if (roundRaw in setOf("tour1", "tour2", "tour3", "podium")) roundRaw else "tour1"
        val voters = (data["voters"] as? List<*>)?.mapNotNull { it as? String }?.ifEmpty { null }
            ?: listOf("CEDRIC", "LEANE", "ALICE")
        val adminVoter = (data["adminVoter"] as? String)?.takeIf { it.isNotBlank() }
            ?: voters.firstOrNull()
            ?: "CEDRIC"

        val rawCandidates = (data["candidates"] as? List<*>)?.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            Candidate(
                id = (m["id"] as? Number)?.toInt() ?: 0,
                region = m["region"] as? String ?: "",
                name = m["name"] as? String ?: "",
                age = m["age"] as? String ?: "",
                height = m["height"] as? String ?: "",
                photo = m["photo"] as? String ?: ""
            )
        }
        val candidates = sanitizeCandidates(rawCandidates)

        val profilesMap = (data["voterProfiles"] as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
            val key = k as? String ?: return@mapNotNull null
            val m = v as? Map<*, *> ?: return@mapNotNull null
            key to VoterProfile(
                avatar = m["avatar"] as? String,
                bio = m["bio"] as? String ?: "Juré officiel"
            )
        }?.toMap().orEmpty()

        val scores = (data["scores"] as? Map<*, *>)?.entries?.associate { (rk, rVal) ->
            val roundKey = rk as? String ?: ""
            val voterMap = (rVal as? Map<*, *>)?.entries?.associate { (vk, vVal) ->
                val voterName = vk as? String ?: ""
                val candMap = (vVal as? Map<*, *>)?.entries?.mapNotNull { (ck, scoreVal) ->
                    val cid = ck as? String ?: return@mapNotNull null
                    val num = (scoreVal as? Number)?.toDouble() ?: return@mapNotNull null
                    cid to num
                }?.toMap().orEmpty()
                voterName to candMap
            }.orEmpty()
            roundKey to voterMap
        }.orEmpty()

        val qualifiers = (data["qualifiers"] as? Map<*, *>)?.entries?.associate { (rk, rVal) ->
            val roundKey = rk as? String ?: ""
            val voterMap = (rVal as? Map<*, *>)?.entries?.associate { (vk, vVal) ->
                val voterName = vk as? String ?: ""
                val ids = (vVal as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }.orEmpty()
                voterName to ids
            }.orEmpty()
            roundKey to voterMap
        }.orEmpty()

        val validated = (data["validated"] as? Map<*, *>)?.entries?.associate { (rk, rVal) ->
            val roundKey = rk as? String ?: ""
            val voterMap = (rVal as? Map<*, *>)?.entries?.associate { (vk, vVal) ->
                val voterName = vk as? String ?: ""
                voterName to (vVal as? Boolean ?: false)
            }.orEmpty()
            roundKey to voterMap
        }.orEmpty()

        val officialTvResults = (data["officialTvResults"] as? Map<*, *>)?.entries?.associate { (rk, rVal) ->
            val roundKey = rk as? String ?: ""
            val ids = (rVal as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }.orEmpty()
            roundKey to ids
        }.orEmpty()

        val top15Ids = (data["top15Ids"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }.orEmpty()
        val top5Ids = (data["top5Ids"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }.orEmpty()

        val podiumMap = data["podium"] as? Map<*, *>
        val podium = PodiumState(
            missFrance = (podiumMap?.get("missFrance") as? Number)?.toInt(),
            dauphine1 = (podiumMap?.get("dauphine1") as? Number)?.toInt(),
            dauphine2 = (podiumMap?.get("dauphine2") as? Number)?.toInt(),
            dauphine3 = (podiumMap?.get("dauphine3") as? Number)?.toInt(),
            dauphine4 = (podiumMap?.get("dauphine4") as? Number)?.toInt()
        )

        val reactions = (data["reactions"] as? Map<*, *>)?.entries?.associate { (ck, listVal) ->
            val cid = ck as? String ?: ""
            val items = (listVal as? List<*>)?.mapNotNull { item ->
                val m = item as? Map<*, *> ?: return@mapNotNull null
                ReactionItem(
                    voter = m["voter"] as? String ?: "",
                    type = m["type"] as? String ?: "coeur",
                    label = m["label"] as? String ?: "Coup de Cœur"
                )
            }.orEmpty()
            cid to items
        }.orEmpty()

        val lastReaction = (data["lastReaction"] as? Map<*, *>)?.let { m ->
            LastReactionEvent(
                id = m["id"] as? String ?: "",
                voter = m["voter"] as? String ?: "",
                candidateRegion = m["candidateRegion"] as? String ?: "",
                type = m["type"] as? String ?: "coeur",
                label = m["label"] as? String ?: ""
            )
        }
        val lastAnnouncement = (data["lastAnnouncement"] as? Map<*, *>)?.let { m ->
            LastAnnouncementEvent(
                id = (m["id"] as? Number)?.toLong() ?: 0L,
                type = m["type"] as? String ?: ""
            )
        }
        val lastValidation = (data["lastValidationEvent"] as? Map<*, *>)?.let { m ->
            LastValidationEvent(
                id = m["id"] as? String ?: "",
                voter = m["voter"] as? String ?: "",
                round = m["round"] as? String ?: "tour1",
                timestamp = (m["timestamp"] as? Number)?.toLong() ?: 0L
            )
        }

        val updatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: System.currentTimeMillis()

        return EveningState(
            editionTitle = editionTitle,
            candidates = candidates,
            round = round,
            voters = voters,
            adminVoter = adminVoter,
            voterProfiles = profilesMap,
            scores = scores,
            qualifiers = qualifiers,
            validated = validated,
            officialTvResults = officialTvResults,
            top15Ids = top15Ids,
            top5Ids = top5Ids,
            podium = podium,
            reactions = reactions,
            lastReaction = lastReaction,
            lastAnnouncement = lastAnnouncement,
            lastValidationEvent = lastValidation,
            updatedAt = updatedTs
        )
    }
}
