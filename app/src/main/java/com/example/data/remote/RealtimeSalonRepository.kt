package com.example.data.remote

import com.example.data.model.Candidate
import com.example.data.model.DEFAULT_CANDIDATES
import com.example.data.model.EveningState
import com.example.data.model.LastAnnouncementEvent
import com.example.data.model.LastReactionEvent
import com.example.data.model.LastValidationEvent
import com.example.data.model.PodiumState
import com.example.data.model.ReactionItem
import com.example.data.model.VoterProfile
import com.example.data.model.getQualifierTargetCount
import com.example.data.model.resolveCandidateIdFromRtdb
import com.example.data.model.resolvedAdminVoter
import com.example.data.model.rtdbKey
import com.example.data.model.rtdbRegionLabel
import com.example.data.model.sanitizeCandidates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RtdbSalonSnapshot(
    val roomCode: String,
    val state: EveningState,
    val lastSender: String,
    val hasExplicitCandidates: Boolean = true
)

data class RtdbLatestEvent(
    val id: String,
    val sender: String,
    val type: String,
    val voter: String = "",
    val region: String = "",
    val emoji: String = "",
    val label: String = "",
    val count: Int = 0,
    val round: String = "tour1",
    val allDone: Boolean = false
)

sealed interface RtdbRoomEvent {
    data class SharedSnapshot(val snapshot: RtdbSalonSnapshot) : RtdbRoomEvent
    data class LiveEvent(val event: RtdbLatestEvent) : RtdbRoomEvent
    data object RoomDeleted : RtdbRoomEvent
}

class RealtimeSalonRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun createSalon(roomCode: String, state: EveningState, senderId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val cleanCode = sanitizeRoomCode(roomCode)
                val payload = encodeSharedJson(state, senderId)
                sendJsonRequest(
                    url = sharedUrl(cleanCode),
                    method = "PUT",
                    body = payload.toString()
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IOException(e.message ?: "Impossible de créer le salon.", e))
            }
        }

    suspend fun joinSalon(
        roomCode: String,
        fallbackCandidates: List<Candidate> = DEFAULT_CANDIDATES
    ): Result<RtdbSalonSnapshot> =
        withContext(Dispatchers.IO) {
            try {
                val cleanCode = sanitizeRoomCode(roomCode)
                val raw = getJsonString(sharedUrl(cleanCode))
                if (raw.isBlank() || raw.trim() == "null") {
                    return@withContext Result.failure(IllegalStateException("Salon $cleanCode introuvable."))
                }
                val root = json.parseToJsonElement(raw)
                val obj = root as? JsonObject
                    ?: return@withContext Result.failure(IllegalStateException("Données du salon invalides."))
                Result.success(decodeSharedSnapshot(cleanCode, obj, fallbackCandidates))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IOException(e.message ?: "Impossible de rejoindre le salon.", e))
            }
        }

    suspend fun pushSalonUpdate(roomCode: String, state: EveningState, senderId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val cleanCode = sanitizeRoomCode(roomCode)
                val payload = encodeSharedJson(state, senderId)
                sendJsonRequest(
                    url = sharedUrl(cleanCode),
                    method = "PATCH",
                    body = payload.toString()
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IOException(e.message ?: "Erreur de synchronisation du salon.", e))
            }
        }

    suspend fun patchSharedPaths(
        roomCode: String,
        updates: Map<String, JsonElement>,
        senderId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanCode = sanitizeRoomCode(roomCode)
            val payload = buildJsonObject {
                updates.forEach { (path, value) ->
                    put(path, value)
                }
                put("updatedBy", senderId.take(128))
                put("lastSender", senderId.take(128))
                put("updatedAt", serverTimestampJson())
            }
            sendJsonRequest(
                url = sharedUrl(cleanCode),
                method = "PATCH",
                body = payload.toString()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IOException(e.message ?: "Erreur de synchronisation du salon.", e))
        }
    }

    suspend fun emitRoomEvent(roomCode: String, event: RtdbLatestEvent): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val cleanCode = sanitizeRoomCode(roomCode)
                val payload = encodeLatestEventJson(event)
                sendJsonRequest(
                    url = latestEventUrl(cleanCode),
                    method = "PUT",
                    body = payload.toString()
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IOException(e.message ?: "Impossible d'envoyer l'événement en direct.", e))
            }
        }

    fun observeSalonEvents(
        roomCode: String,
        fallbackCandidatesProvider: () -> List<Candidate> = { DEFAULT_CANDIDATES }
    ): Flow<RtdbRoomEvent> = flow {
        val cleanCode = sanitizeRoomCode(roomCode)
        var currentTree: JsonElement = JsonObject(emptyMap())
        var lastProcessedEventId: String? = null
        var isInitialConnect = true

        while (currentCoroutineContext().isActive) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(roomUrl(cleanCode)).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 45_000
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "text/event-stream")
                    setRequestProperty("Cache-Control", "no-cache")
                }

                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IOException("Salon indisponible (HTTP $code)")
                }

                val reader = conn.inputStream.bufferedReader(Charsets.UTF_8)
                var eventName = ""
                val dataLines = StringBuilder()

                while (currentCoroutineContext().isActive) {
                    val line = reader.readLine() ?: break
                    when {
                        line.startsWith("event:") -> {
                            eventName = line.removePrefix("event:").trim()
                        }
                        line.startsWith("data:") -> {
                            if (dataLines.isNotEmpty()) dataLines.append('\n')
                            dataLines.append(line.removePrefix("data:").trimStart())
                        }
                        line.isBlank() -> {
                            val rawData = dataLines.toString().trim()
                            dataLines.setLength(0)
                            val evt = eventName
                            eventName = ""

                            if ((evt == "put" || evt == "patch") && rawData.isNotEmpty() && rawData != "null") {
                                val envelope = runCatching { json.parseToJsonElement(rawData) as? JsonObject }.getOrNull()
                                if (envelope != null) {
                                    val path = (envelope["path"] as? JsonPrimitive)?.contentOrNull ?: "/"
                                    val subData = envelope["data"] ?: JsonNull
                                    val segments = path.split('/').filter { it.isNotEmpty() }
                                    currentTree = applyPathUpdate(
                                        current = currentTree,
                                        segments = segments,
                                        isPatch = (evt == "patch"),
                                        newValue = subData
                                    )

                                    val rootObj = currentTree as? JsonObject
                                    if (rootObj == null || currentTree is JsonNull) {
                                        isInitialConnect = false
                                        emit(RtdbRoomEvent.RoomDeleted)
                                    } else {
                                        val topKey = segments.firstOrNull()
                                        if (segments.isEmpty()) {
                                            val initialEv = decodeLatestEvent(rootObj["latestEvent"] as? JsonObject)
                                            if (isInitialConnect) {
                                                if (initialEv != null && initialEv.id.isNotBlank()) {
                                                    lastProcessedEventId = initialEv.id
                                                }
                                                isInitialConnect = false
                                            }
                                            val sharedObj = rootObj["shared"] as? JsonObject
                                            if (sharedObj != null) {
                                                emit(
                                                    RtdbRoomEvent.SharedSnapshot(
                                                        decodeSharedSnapshot(
                                                            cleanCode,
                                                            sharedObj,
                                                            fallbackCandidatesProvider()
                                                        )
                                                    )
                                                )
                                            } else {
                                                emit(RtdbRoomEvent.RoomDeleted)
                                            }
                                        } else if (topKey == "shared") {
                                            isInitialConnect = false
                                            val sharedObj = rootObj["shared"] as? JsonObject
                                            if (sharedObj != null) {
                                                emit(
                                                    RtdbRoomEvent.SharedSnapshot(
                                                        decodeSharedSnapshot(
                                                            cleanCode,
                                                            sharedObj,
                                                            fallbackCandidatesProvider()
                                                        )
                                                    )
                                                )
                                            } else {
                                                emit(RtdbRoomEvent.RoomDeleted)
                                            }
                                        } else if (topKey == "latestEvent") {
                                            val ev = decodeLatestEvent(rootObj["latestEvent"] as? JsonObject)
                                            if (isInitialConnect) {
                                                if (ev != null && ev.id.isNotBlank()) {
                                                    lastProcessedEventId = ev.id
                                                }
                                                isInitialConnect = false
                                            } else if (ev != null && ev.id.isNotBlank() && ev.id != lastProcessedEventId) {
                                                lastProcessedEventId = ev.id
                                                emit(RtdbRoomEvent.LiveEvent(ev))
                                            }
                                        }
                                    }
                                }
                            } else if (evt == "cancel" || evt == "auth_revoked") {
                                throw IOException("Flux temps réel interrompu ($evt)")
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                runCatching {
                    val fallbackRaw = getJsonString(roomUrl(cleanCode))
                    if (fallbackRaw.isNotBlank() && fallbackRaw.trim() != "null") {
                        val rootObj = json.parseToJsonElement(fallbackRaw) as? JsonObject
                        if (rootObj != null) {
                            currentTree = rootObj
                            val ev = decodeLatestEvent(rootObj["latestEvent"] as? JsonObject)
                            if (isInitialConnect) {
                                if (ev != null && ev.id.isNotBlank()) {
                                    lastProcessedEventId = ev.id
                                }
                                isInitialConnect = false
                            } else if (ev != null && ev.id.isNotBlank() && ev.id != lastProcessedEventId) {
                                lastProcessedEventId = ev.id
                                emit(RtdbRoomEvent.LiveEvent(ev))
                            }
                            val sharedObj = rootObj["shared"] as? JsonObject
                            if (sharedObj != null) {
                                emit(
                                    RtdbRoomEvent.SharedSnapshot(
                                        decodeSharedSnapshot(
                                            cleanCode,
                                            sharedObj,
                                            fallbackCandidatesProvider()
                                        )
                                    )
                                )
                            }
                        }
                    }
                }
            } finally {
                runCatching { conn?.disconnect() }
            }
            if (currentCoroutineContext().isActive) {
                delay(2_000)
            }
        }
    }.flowOn(Dispatchers.IO)

    internal fun applyPathUpdate(
        current: JsonElement,
        segments: List<String>,
        isPatch: Boolean,
        newValue: JsonElement
    ): JsonElement {
        if (segments.isEmpty()) {
            return if (isPatch && current is JsonObject && newValue is JsonObject) {
                var acc: JsonElement = current
                newValue.forEach { (k, v) ->
                    if (k.contains('/')) {
                        val subSegments = k.split('/').filter { it.isNotEmpty() }
                        acc = applyPathUpdate(acc, subSegments, isPatch = false, newValue = v)
                    } else {
                        val map = (acc as JsonObject).toMutableMap()
                        if (v is JsonNull) map.remove(k) else map[k] = v
                        acc = JsonObject(map)
                    }
                }
                acc
            } else {
                newValue
            }
        }

        val head = segments.first()
        val tail = segments.drop(1)
        val baseMap = when (current) {
            is JsonObject -> current.toMutableMap()
            is JsonArray -> current.mapIndexed { idx, el -> idx.toString() to el }.toMap().toMutableMap()
            else -> mutableMapOf()
        }

        val existingChild = baseMap[head] ?: JsonObject(emptyMap())
        val updatedChild = applyPathUpdate(existingChild, tail, isPatch, newValue)
        if (updatedChild is JsonNull) {
            baseMap.remove(head)
        } else {
            baseMap[head] = updatedChild
        }
        return JsonObject(baseMap)
    }

    internal fun encodeSharedJson(state: EveningState, senderId: String): JsonObject {
        val safeRound = if (state.round in setOf("tour1", "tour2", "tour3", "podium")) state.round else "tour1"
        val safeVoters = state.voters.map { normalizeVoterKey(it) }.filter { it.isNotBlank() }.distinct()
            .ifEmpty { listOf("CEDRIC") }.take(30)
        val safeCandidates = sanitizeCandidates(state.candidates).take(45)
        val candKeyById = safeCandidates.associate { it.id to it.rtdbKey() }
        val officialPodiumIds = state.officialTvResults["podium"].orEmpty().ifEmpty {
            listOfNotNull(
                state.podium.missFrance,
                state.podium.dauphine1,
                state.podium.dauphine2,
                state.podium.dauphine3,
                state.podium.dauphine4
            )
        }
        val officialTour1Ids = state.officialTvResults["tour1"].orEmpty().ifEmpty { state.top15Ids }
        val officialTour2Ids = state.officialTvResults["tour2"].orEmpty().ifEmpty { state.top5Ids }
        val timeLabel = formatCurrentTimeHHmm()

        return buildJsonObject {
            put("editionTitle", state.editionTitle.ifBlank { "Miss France 2027" }.take(80))
            put("currentRound", safeRound)
            put("adminVoter", normalizeVoterKey(state.resolvedAdminVoter()))
            put("voters", buildJsonArray { safeVoters.forEach { add(JsonPrimitive(it)) } })

            put("candidates", encodeCandidatesJsonArray(state, safeCandidates))

            put("voterProfiles", buildJsonObject {
                state.voterProfiles.forEach { (rawVoter, prof) ->
                    val vk = normalizeVoterKey(rawVoter)
                    if (vk.isNotBlank()) {
                        put(vk, buildJsonObject {
                            put("bio", prof.bio)
                            val av = prof.avatar
                            if (av != null && !(av.startsWith("data:") && av.length > 40_000)) {
                                put("avatar", av)
                            }
                        })
                    }
                }
            })

            // Web HTML format: scores[roundKey][candidateSlugId][VOTER_UPPER] = score
            put("scores", buildJsonObject {
                listOf("tour1", "tour2", "tour3").forEach { rk ->
                    val roundVoterMap = state.scores[rk].orEmpty()
                    val byCand = linkedMapOf<String, MutableMap<String, Double>>()
                    roundVoterMap.forEach { (rawVoter, candScoreMap) ->
                        val vk = normalizeVoterKey(rawVoter)
                        if (vk.isNotBlank()) {
                            candScoreMap.forEach { (rawCid, score) ->
                                val resolvedId = resolveCandidateIdFromRtdb(safeCandidates, rawCid)
                                val rtdbCandKey = resolvedId?.let { candKeyById[it] } ?: rawCid
                                byCand.getOrPut(rtdbCandKey) { linkedMapOf() }[vk] = score
                            }
                        }
                    }
                    put(rk, buildJsonObject {
                        byCand.forEach { (candKey, vMap) ->
                            put(candKey, buildJsonObject {
                                vMap.forEach { (vk, sc) -> put(vk, sc) }
                            })
                        }
                    })
                }
            })

            put("qualificationPicks", buildJsonObject {
                listOf("tour1", "tour2", "tour3").forEach { rk ->
                    val voterMap = state.qualifiers[rk].orEmpty()
                    put(rk, buildJsonObject {
                        voterMap.forEach { (rawVoter, ids) ->
                            val vk = normalizeVoterKey(rawVoter)
                            if (vk.isNotBlank()) {
                                put(vk, buildJsonArray {
                                    ids.forEach { cid ->
                                        add(JsonPrimitive(candKeyById[cid] ?: cid.toString()))
                                    }
                                })
                            }
                        }
                    })
                }
            })

            put("qualificationValidations", buildJsonObject {
                listOf("tour1", "tour2", "tour3").forEach { rk ->
                    val voterMap = state.validated[rk].orEmpty()
                    put(rk, buildJsonObject {
                        voterMap.forEach { (rawVoter, ok) ->
                            val vk = normalizeVoterKey(rawVoter)
                            if (vk.isNotBlank() && ok) {
                                val pickCount = state.qualifiers[rk]?.get(rawVoter)?.size
                                    ?: state.qualifiers[rk]?.get(vk)?.size
                                    ?: getQualifierTargetCount(rk)
                                put(vk, buildValidationObject(pickCount, timeLabel))
                            }
                        }
                    })
                }
            })

            put("officialTvWinners", buildJsonObject {
                put("tour1", buildJsonArray {
                    officialTour1Ids.forEach { cid -> add(JsonPrimitive(candKeyById[cid] ?: cid.toString())) }
                })
                put("tour2", buildJsonArray {
                    officialTour2Ids.forEach { cid -> add(JsonPrimitive(candKeyById[cid] ?: cid.toString())) }
                })
                put("tour3", buildJsonArray {
                    officialPodiumIds.forEach { cid -> add(JsonPrimitive(candKeyById[cid] ?: cid.toString())) }
                })
            })

            put("top15Ids", buildJsonArray {
                state.top15Ids.take(30).forEach { cid ->
                    add(JsonPrimitive(candKeyById[cid] ?: cid.toString()))
                }
            })
            put("top5Ids", buildJsonArray {
                state.top5Ids.take(10).forEach { cid ->
                    add(JsonPrimitive(candKeyById[cid] ?: cid.toString()))
                }
            })

            put("podium", buildJsonObject {
                state.podium.missFrance?.let { put("missFrance", candKeyById[it] ?: it.toString()) }
                state.podium.dauphine1?.let { put("dauphine1", candKeyById[it] ?: it.toString()) }
                state.podium.dauphine2?.let { put("dauphine2", candKeyById[it] ?: it.toString()) }
                state.podium.dauphine3?.let { put("dauphine3", candKeyById[it] ?: it.toString()) }
                state.podium.dauphine4?.let { put("dauphine4", candKeyById[it] ?: it.toString()) }
            })

            put("reactions", buildJsonObject {
                state.reactions.forEach { (cid, items) ->
                    val resolvedId = resolveCandidateIdFromRtdb(safeCandidates, cid)
                    val rtdbCandKey = resolvedId?.let { candKeyById[it] } ?: cid
                    put(rtdbCandKey, buildJsonArray {
                        items.forEach { item ->
                            add(buildJsonObject {
                                put("voter", normalizeVoterKey(item.voter))
                                put("type", item.type)
                                put("label", item.label)
                            })
                        }
                    })
                }
            })

            state.lastReaction?.let { lr ->
                put("lastReaction", buildJsonObject {
                    put("id", lr.id)
                    put("voter", lr.voter)
                    put("candidateRegion", lr.candidateRegion)
                    put("type", lr.type)
                    put("label", lr.label)
                })
            }

            state.lastAnnouncement?.let { la ->
                put("lastAnnouncement", buildJsonObject {
                    put("id", la.id)
                    put("type", la.type)
                })
            }

            state.lastValidationEvent?.let { lv ->
                put("lastValidationEvent", buildJsonObject {
                    put("id", lv.id)
                    put("voter", lv.voter)
                    put("round", lv.round)
                    put("timestamp", lv.timestamp)
                })
            }

            put("updatedBy", senderId.take(128))
            put("lastSender", senderId.take(128))
            put("updatedAt", serverTimestampJson())
        }
    }

    internal fun encodeCandidatesJsonArray(
        state: EveningState,
        safeCandidates: List<Candidate> = sanitizeCandidates(state.candidates).take(45)
    ): JsonArray {
        val officialPodium = state.officialTvResults["podium"].orEmpty().ifEmpty {
            listOfNotNull(
                state.podium.missFrance,
                state.podium.dauphine1,
                state.podium.dauphine2,
                state.podium.dauphine3,
                state.podium.dauphine4
            )
        }
        val qualifiedT2 = state.top15Ids.ifEmpty { state.officialTvResults["tour1"].orEmpty() }.toSet()
        val qualifiedT3 = state.top5Ids.ifEmpty { state.officialTvResults["tour2"].orEmpty() }.toSet()

        return buildJsonArray {
            safeCandidates.forEach { c ->
                val safePhoto = if (c.photo.startsWith("data:") && c.photo.length > 40_000) "" else c.photo
                val rank = officialPodium.indexOf(c.id).takeIf { it >= 0 }?.plus(1)
                add(buildJsonObject {
                    put("id", c.rtdbKey())
                    put("region", c.rtdbRegionLabel())
                    put("name", c.name)
                    put("age", c.age)
                    put("height", c.height)
                    put("photo", safePhoto)
                    put("isQualifiedTour2", qualifiedT2.contains(c.id))
                    put("isQualifiedTour3", qualifiedT3.contains(c.id))
                    if (rank != null) put("finalRank", rank) else put("finalRank", JsonNull)
                })
            }
        }
    }

    internal fun decodeSharedSnapshot(
        roomCode: String,
        obj: JsonObject,
        fallbackCandidates: List<Candidate> = DEFAULT_CANDIDATES
    ): RtdbSalonSnapshot {
        val editionTitle = (obj["editionTitle"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: "Miss France 2027"

        val roundRaw = (obj["currentRound"] as? JsonPrimitive)?.contentOrNull
            ?: (obj["round"] as? JsonPrimitive)?.contentOrNull
            ?: "tour1"
        val round = if (roundRaw in setOf("tour1", "tour2", "tour3", "podium")) roundRaw else "tour1"

        val voters = obj["voters"].toStringList()
            .map { normalizeVoterKey(it) }
            .filter { it.isNotBlank() }
            .distinct()
            .ifEmpty { listOf("CEDRIC", "LEANE", "ALICE") }

        val adminVoter = normalizeVoterKey(
            (obj["adminVoter"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: (obj["hostVoter"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: (obj["creator"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: (obj["admin"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: voters.firstOrNull()
                ?: "CEDRIC"
        )

        val decodedCandidates = obj["candidates"].toDecodedCandidates()
        val rawCandidateList = decodedCandidates.map { it.candidate }
        val candidates = if (rawCandidateList.isNotEmpty()) {
            sanitizeCandidates(rawCandidateList)
        } else {
            sanitizeCandidates(fallbackCandidates)
        }

        val voterProfiles = (obj["voterProfiles"] as? JsonObject)?.entries?.mapNotNull { (k, v) ->
            val vk = normalizeVoterKey(k)
            val m = v as? JsonObject ?: return@mapNotNull null
            if (vk.isBlank()) return@mapNotNull null
            vk to VoterProfile(
                avatar = (m["avatar"] as? JsonPrimitive)?.contentOrNull,
                bio = (m["bio"] as? JsonPrimitive)?.contentOrNull ?: "Juré officiel"
            )
        }?.toMap().orEmpty()

        val scores = obj["scores"].toScoresMap(candidates, voters)
        val extraVotersFromScores = scores.values.flatMap { it.keys }.map { normalizeVoterKey(it) }
        val mergedVoters = (voters + extraVotersFromScores).distinct()

        val qualifiers = (obj["qualificationPicks"] ?: obj["qualifiers"]).toQualifiersMap(candidates)
        val validated = (obj["qualificationValidations"] ?: obj["validated"]).toValidatedMap()
        val officialTvResultsRaw = (obj["officialTvWinners"] ?: obj["officialTvResults"]).toOfficialWinnersMap(candidates)

        // Fallback flags encoded on individual candidates in Web HTML
        val candQualifiedT2 = mutableListOf<Int>()
        val candQualifiedT3 = mutableListOf<Int>()
        val candFinalRanks = mutableListOf<Pair<Int, Int>>()
        decodedCandidates.forEachIndexed { idx, dec ->
            val resolvedId = resolveCandidateIdFromRtdb(
                candidates,
                dec.candidate.slugId.ifBlank { dec.candidate.region }
            ) ?: candidates.getOrNull(idx)?.id ?: return@forEachIndexed
            if (dec.isQualifiedTour2) candQualifiedT2.add(resolvedId)
            if (dec.isQualifiedTour3) candQualifiedT3.add(resolvedId)
            dec.finalRank?.let { r -> candFinalRanks.add(r to resolvedId) }
        }
        val rankedPodiumFromFlags = candFinalRanks.sortedBy { it.first }.map { it.second }

        val officialTour1 = officialTvResultsRaw["tour1"].orEmpty()
            .ifEmpty { obj["top15Ids"].toResolvedIntList(candidates) }
            .ifEmpty { candQualifiedT2 }
        val officialTour2 = officialTvResultsRaw["tour2"].orEmpty()
            .ifEmpty { obj["top5Ids"].toResolvedIntList(candidates) }
            .ifEmpty { candQualifiedT3 }
        val officialPodiumList = officialTvResultsRaw["tour3"].orEmpty()
            .ifEmpty { officialTvResultsRaw["podium"].orEmpty() }
            .ifEmpty { rankedPodiumFromFlags }

        val officialTvResults = buildMap {
            put("tour1", officialTour1)
            put("tour2", officialTour2)
            put("podium", officialPodiumList)
        }

        val top15Ids = obj["top15Ids"].toResolvedIntList(candidates)
            .ifEmpty { officialTour1 }
        val top5Ids = obj["top5Ids"].toResolvedIntList(candidates)
            .ifEmpty { officialTour2 }

        val podiumObj = obj["podium"] as? JsonObject
        val podium = PodiumState(
            missFrance = resolvePodiumSlot(podiumObj?.get("missFrance"), candidates)
                ?: officialPodiumList.getOrNull(0),
            dauphine1 = resolvePodiumSlot(podiumObj?.get("dauphine1"), candidates)
                ?: officialPodiumList.getOrNull(1),
            dauphine2 = resolvePodiumSlot(podiumObj?.get("dauphine2"), candidates)
                ?: officialPodiumList.getOrNull(2),
            dauphine3 = resolvePodiumSlot(podiumObj?.get("dauphine3"), candidates)
                ?: officialPodiumList.getOrNull(3),
            dauphine4 = resolvePodiumSlot(podiumObj?.get("dauphine4"), candidates)
                ?: officialPodiumList.getOrNull(4)
        )

        val reactions = obj["reactions"].toReactionsMap(candidates)

        val lastReaction = (obj["lastReaction"] as? JsonObject)?.let { m ->
            LastReactionEvent(
                id = (m["id"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                voter = (m["voter"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                candidateRegion = (m["candidateRegion"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                type = (m["type"] as? JsonPrimitive)?.contentOrNull ?: "coeur",
                label = (m["label"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            )
        }

        val lastAnnouncement = (obj["lastAnnouncement"] as? JsonObject)?.let { m ->
            LastAnnouncementEvent(
                id = (m["id"] as? JsonPrimitive)?.longOrNull ?: 0L,
                type = (m["type"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            )
        }

        val lastValidation = (obj["lastValidationEvent"] as? JsonObject)?.let { m ->
            LastValidationEvent(
                id = (m["id"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                voter = (m["voter"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                round = (m["round"] as? JsonPrimitive)?.contentOrNull ?: "tour1",
                timestamp = (m["timestamp"] as? JsonPrimitive)?.longOrNull ?: 0L
            )
        }

        val lastSender = (obj["updatedBy"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: (obj["lastSender"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val updatedAt = (obj["updatedAt"] as? JsonPrimitive)?.longOrNull ?: System.currentTimeMillis()

        val state = EveningState(
            editionTitle = editionTitle,
            candidates = candidates,
            round = round,
            voters = mergedVoters,
            adminVoter = adminVoter,
            voterProfiles = voterProfiles,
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
            updatedAt = updatedAt
        )
        return RtdbSalonSnapshot(
            roomCode = roomCode,
            state = state,
            lastSender = lastSender,
            hasExplicitCandidates = rawCandidateList.isNotEmpty()
        )
    }

    internal fun encodeLatestEventJson(event: RtdbLatestEvent): JsonObject = buildJsonObject {
        put("id", event.id)
        put("sender", event.sender)
        put("type", event.type)
        if (event.voter.isNotBlank()) put("voter", event.voter)
        if (event.region.isNotBlank()) put("region", event.region)
        if (event.emoji.isNotBlank()) put("emoji", event.emoji)
        if (event.label.isNotBlank()) put("label", event.label)
        if (event.count > 0) put("count", event.count)
        if (event.round.isNotBlank()) put("round", event.round)
        if (event.type == "QUALIFICATION_VALIDATED") put("allDone", event.allDone)
    }

    internal fun decodeLatestEvent(obj: JsonObject?): RtdbLatestEvent? {
        if (obj == null) return null
        val id = (obj["id"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val type = (obj["type"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        return RtdbLatestEvent(
            id = id,
            sender = (obj["sender"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            type = type,
            voter = normalizeVoterKey((obj["voter"] as? JsonPrimitive)?.contentOrNull.orEmpty()),
            region = (obj["region"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            emoji = (obj["emoji"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            label = (obj["label"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            count = (obj["count"] as? JsonPrimitive)?.intOrNull ?: 0,
            round = (obj["round"] as? JsonPrimitive)?.contentOrNull ?: "tour1",
            allDone = (obj["allDone"] as? JsonPrimitive)?.booleanOrNull ?: false
        )
    }

    private data class DecodedCandidateRow(
        val candidate: Candidate,
        val isQualifiedTour2: Boolean,
        val isQualifiedTour3: Boolean,
        val finalRank: Int?
    )

    private fun JsonElement?.toStringList(): List<String> = when (this) {
        is JsonArray -> mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
        is JsonObject -> entries
            .sortedBy { it.key.toIntOrNull() ?: Int.MAX_VALUE }
            .mapNotNull { (_, v) -> (v as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
        else -> emptyList()
    }

    private fun JsonElement?.toResolvedIntList(candidates: List<Candidate>): List<Int> {
        val rawTokens: List<String> = when (this) {
            is JsonArray -> mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { s -> s.isNotEmpty() } }
            is JsonObject -> entries
                .sortedBy { it.key.toIntOrNull() ?: Int.MAX_VALUE }
                .mapNotNull { (_, v) -> (v as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { s -> s.isNotEmpty() } }
            else -> emptyList()
        }
        return rawTokens.mapNotNull { token ->
            resolveCandidateIdFromRtdb(candidates, token) ?: token.toIntOrNull()
        }.distinct()
    }

    private fun resolvePodiumSlot(elem: JsonElement?, candidates: List<Candidate>): Int? {
        val token = (elem as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return resolveCandidateIdFromRtdb(candidates, token) ?: token.toIntOrNull()
    }

    private fun JsonElement?.toDecodedCandidates(): List<DecodedCandidateRow> {
        val rawItems: List<JsonElement> = when (this) {
            is JsonArray -> this
            is JsonObject -> entries.sortedBy { it.key.toIntOrNull() ?: Int.MAX_VALUE }.map { it.value }
            else -> emptyList()
        }
        return rawItems.mapIndexedNotNull { idx, elem ->
            val m = elem as? JsonObject ?: return@mapIndexedNotNull null
            val rawId = (m["id"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val intId = rawId.toIntOrNull() ?: 0
            val slugId = rawId.takeIf { it.isNotBlank() && !it.all { ch -> ch.isDigit() } }.orEmpty()
            DecodedCandidateRow(
                candidate = Candidate(
                    id = intId,
                    region = (m["region"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                    name = (m["name"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                    age = (m["age"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                    height = (m["height"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                    photo = (m["photo"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                    slugId = slugId
                ),
                isQualifiedTour2 = (m["isQualifiedTour2"] as? JsonPrimitive)?.booleanOrNull == true,
                isQualifiedTour3 = (m["isQualifiedTour3"] as? JsonPrimitive)?.booleanOrNull == true,
                finalRank = (m["finalRank"] as? JsonPrimitive)?.let { it.intOrNull ?: it.contentOrNull?.toIntOrNull() }
            )
        }
    }

    private fun JsonElement?.toScoresMap(
        candidates: List<Candidate>,
        voters: List<String>
    ): Map<String, Map<String, Map<String, Double>>> {
        val roundsObj = this as? JsonObject ?: return emptyMap()
        val normalizedVoters = voters.map { normalizeVoterKey(it) }.toSet()

        return roundsObj.entries.associate { (rk, rVal) ->
            val roundObj = rVal as? JsonObject
            val voterResult = linkedMapOf<String, MutableMap<String, Double>>()

            roundObj?.entries?.forEach { (outerKey, outerVal) ->
                when (outerVal) {
                    is JsonObject -> {
                        val candIdFromOuter = resolveCandidateIdFromRtdb(candidates, outerKey)
                        val outerUpper = normalizeVoterKey(outerKey)
                        val looksLikeLegacyVoterFirst =
                            (candIdFromOuter == null && outerUpper in normalizedVoters) ||
                                (candIdFromOuter == null && outerVal.keys.any { resolveCandidateIdFromRtdb(candidates, it) != null })

                        if (looksLikeLegacyVoterFirst) {
                            outerVal.entries.forEach { (ckRaw, scoreEl) ->
                                val num = parseScoreElement(scoreEl) ?: return@forEach
                                val cid = resolveCandidateIdFromRtdb(candidates, ckRaw)?.toString() ?: ckRaw
                                voterResult.getOrPut(outerUpper) { linkedMapOf() }[cid] = num
                            }
                        } else {
                            // Web HTML standard: scores[roundKey][candidateSlug][VOTER] = number
                            val cidStr = candIdFromOuter?.toString() ?: outerKey
                            outerVal.entries.forEach { (vkRaw, scoreEl) ->
                                val vk = normalizeVoterKey(vkRaw)
                                val num = parseScoreElement(scoreEl) ?: return@forEach
                                if (vk.isNotBlank()) {
                                    voterResult.getOrPut(vk) { linkedMapOf() }[cidStr] = num
                                }
                            }
                        }
                    }
                    is JsonArray -> {
                        // Sparse/sequential integer-indexed scores under legacy voter key
                        val outerUpper = normalizeVoterKey(outerKey)
                        outerVal.forEachIndexed { idx, scoreEl ->
                            val num = parseScoreElement(scoreEl) ?: return@forEachIndexed
                            val cid = resolveCandidateIdFromRtdb(candidates, idx.toString())?.toString() ?: idx.toString()
                            voterResult.getOrPut(outerUpper) { linkedMapOf() }[cid] = num
                        }
                    }
                    else -> Unit
                }
            }
            rk to voterResult
        }
    }

    private fun parseScoreElement(el: JsonElement): Double? {
        val prim = el as? JsonPrimitive ?: return null
        return prim.doubleOrNull ?: prim.contentOrNull?.replace(',', '.')?.toDoubleOrNull()
    }

    private fun JsonElement?.toQualifiersMap(
        candidates: List<Candidate>
    ): Map<String, Map<String, List<Int>>> {
        val roundsObj = this as? JsonObject ?: return emptyMap()
        return roundsObj.entries.associate { (rk, rVal) ->
            val votersObj = rVal as? JsonObject
            val voterMap = votersObj?.entries?.mapNotNull { (vkRaw, vVal) ->
                val vk = normalizeVoterKey(vkRaw)
                if (vk.isBlank()) return@mapNotNull null
                vk to vVal.toResolvedIntList(candidates)
            }?.toMap().orEmpty()
            rk to voterMap
        }
    }

    private fun JsonElement?.toValidatedMap(): Map<String, Map<String, Boolean>> {
        val roundsObj = this as? JsonObject ?: return emptyMap()
        return roundsObj.entries.associate { (rk, rVal) ->
            val votersObj = rVal as? JsonObject
            val voterMap = votersObj?.entries?.mapNotNull { (vkRaw, vVal) ->
                val vk = normalizeVoterKey(vkRaw)
                if (vk.isBlank()) return@mapNotNull null
                val isValidated = when (vVal) {
                    is JsonObject -> vVal.isNotEmpty()
                    is JsonPrimitive -> vVal.booleanOrNull == true ||
                        vVal.contentOrNull.equals("true", ignoreCase = true)
                    else -> false
                }
                vk to isValidated
            }?.toMap().orEmpty()
            rk to voterMap
        }
    }

    private fun JsonElement?.toOfficialWinnersMap(candidates: List<Candidate>): Map<String, List<Int>> {
        val obj = this as? JsonObject ?: return emptyMap()
        return obj.entries.associate { (rk, rVal) ->
            rk to rVal.toResolvedIntList(candidates)
        }
    }

    private fun JsonElement?.toReactionsMap(candidates: List<Candidate>): Map<String, List<ReactionItem>> {
        val entries: List<Pair<String, JsonElement>> = when (this) {
            is JsonObject -> this.entries.map { it.key to it.value }
            is JsonArray -> this.mapIndexedNotNull { idx, el ->
                if (el is JsonNull) null else idx.toString() to el
            }
            else -> emptyList()
        }
        return entries.associate { (rawCid, listEl) ->
            val cid = resolveCandidateIdFromRtdb(candidates, rawCid)?.toString() ?: rawCid
            val rawList = when (listEl) {
                is JsonArray -> listEl
                is JsonObject -> listEl.entries.sortedBy { it.key.toIntOrNull() ?: Int.MAX_VALUE }.map { it.value }
                else -> emptyList()
            }
            val items = rawList.mapNotNull { item ->
                val m = item as? JsonObject ?: return@mapNotNull null
                ReactionItem(
                    voter = normalizeVoterKey((m["voter"] as? JsonPrimitive)?.contentOrNull.orEmpty()),
                    type = (m["type"] as? JsonPrimitive)?.contentOrNull ?: "coeur",
                    label = (m["label"] as? JsonPrimitive)?.contentOrNull ?: "Coup de Cœur"
                )
            }
            cid to items
        }
    }

    private fun sanitizeRoomCode(raw: String): String {
        val clean = raw.trim().uppercase()
        require(clean.matches(Regex("^[A-Z0-9]{3,12}$"))) { "Code salon invalide." }
        return clean
    }

    private fun roomUrl(roomCode: String): String =
        "$RTDB_BASE_URL/salons/$roomCode.json"

    private fun sharedUrl(roomCode: String): String =
        "$RTDB_BASE_URL/salons/$roomCode/shared.json"

    private fun latestEventUrl(roomCode: String): String =
        "$RTDB_BASE_URL/salons/$roomCode/latestEvent.json"

    private fun getJsonString(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IOException("Erreur serveur ($code)")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun sendJsonRequest(url: String, method: String, body: String) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            if (method == "PATCH") {
                requestMethod = "POST"
                setRequestProperty("X-HTTP-Method-Override", "PATCH")
            } else {
                requestMethod = method
            }
            connectTimeout = 10_000
            readTimeout = 12_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
        }
        try {
            conn.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val errMsg = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() } }.getOrNull().orEmpty()
                throw IOException("Erreur de synchronisation ($code) ${errMsg.take(60)}".trim())
            }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val RTDB_BASE_URL = "https://miss-france-famille-default-rtdb.europe-west1.firebasedatabase.app"

        fun normalizeVoterKey(raw: String): String = raw.trim().uppercase()

        fun formatCurrentTimeHHmm(): String =
            SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date())

        fun buildValidationObject(count: Int, timeLabel: String = formatCurrentTimeHHmm()): JsonObject =
            buildJsonObject {
                put("count", count)
                put("at", timeLabel)
            }

        fun serverTimestampJson(): JsonObject = buildJsonObject {
            put(".sv", "timestamp")
        }
    }
}
