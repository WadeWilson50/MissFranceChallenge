package com.example.data.model

import androidx.annotation.Keep
import kotlinx.serialization.Serializable
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

const val APP_VERSION = "2.7.0"

@Keep
enum class AppRound(val key: String, val shortLabel: String) {
    TOUR1("tour1", "1. Les 31 Miss"),
    TOUR2("tour2", "2. Top 12"),
    TOUR3("tour3", "3. Top 5"),
    PODIUM("podium", "4. Sacre");

    companion object {
        fun fromKey(raw: String?): AppRound =
            entries.firstOrNull { it.key == raw } ?: TOUR1
    }
}

@Keep
enum class ReactionType(val key: String, val label: String) {
    COEUR("coeur", "Coup de Cœur"),
    CANON("canon", "Éblouissante"),
    BOF("bof", "Bad Buzz");

    companion object {
        fun fromKey(raw: String?): ReactionType =
            entries.firstOrNull { it.key == raw } ?: COEUR
    }
}

enum class MainTab(val id: String, val defaultLabel: String) {
    VOTE("vote", "Noter"),
    GRID("grid", "Les Miss"),
    QUALIFIERS("qualifiers", "Prono"),
    RANKING("ranking", "Classement"),
    PODIUM("podium", "Sacre")
}

@Keep
@Serializable
data class Candidate(
    val id: Int = 0,
    val region: String = "",
    val name: String = "",
    val age: String = "",
    val height: String = "",
    val photo: String = "",
    val slugId: String = ""
)

@Keep
@Serializable
data class VoterProfile(
    val avatar: String? = null,
    val bio: String = "Juré officiel"
)

@Keep
@Serializable
data class PodiumState(
    val missFrance: Int? = null,
    val dauphine1: Int? = null,
    val dauphine2: Int? = null,
    val dauphine3: Int? = null,
    val dauphine4: Int? = null
)

@Keep
@Serializable
data class ReactionItem(
    val voter: String = "",
    val type: String = "coeur",
    val label: String = "Coup de Cœur"
)

@Keep
@Serializable
data class LastReactionEvent(
    val id: String = "",
    val voter: String = "",
    val candidateRegion: String = "",
    val type: String = "coeur",
    val label: String = ""
)

@Keep
@Serializable
data class LastAnnouncementEvent(
    val id: Long = 0L,
    val type: String = ""
)

@Keep
@Serializable
data class LastValidationEvent(
    val id: String = "",
    val voter: String = "",
    val round: String = "tour1",
    val timestamp: Long = 0L
)

@Keep
@Serializable
data class EveningState(
    val editionTitle: String = "Miss France 2027",
    val candidates: List<Candidate> = DEFAULT_CANDIDATES,
    val round: String = "tour1",
    val voters: List<String> = listOf("CEDRIC", "LEANE", "ALICE"),
    val activeVoter: String = "CEDRIC",
    val adminVoter: String = "CEDRIC",
    val voterProfiles: Map<String, VoterProfile> = DEFAULT_VOTER_PROFILES,
    val scores: Map<String, Map<String, Map<String, Double>>> = mapOf(
        "tour1" to emptyMap(),
        "tour2" to emptyMap(),
        "tour3" to emptyMap()
    ),
    val qualifiers: Map<String, Map<String, List<Int>>> = mapOf(
        "tour1" to emptyMap(),
        "tour2" to emptyMap(),
        "tour3" to emptyMap()
    ),
    val validated: Map<String, Map<String, Boolean>> = mapOf(
        "tour1" to emptyMap(),
        "tour2" to emptyMap(),
        "tour3" to emptyMap()
    ),
    val officialTvResults: Map<String, List<Int>> = mapOf(
        "tour1" to emptyList(),
        "tour2" to emptyList(),
        "podium" to emptyList()
    ),
    val top15Ids: List<Int> = emptyList(),
    val top5Ids: List<Int> = emptyList(),
    val podium: PodiumState = PodiumState(),
    val reactions: Map<String, List<ReactionItem>> = emptyMap(),
    val lastReaction: LastReactionEvent? = null,
    val lastAnnouncement: LastAnnouncementEvent? = null,
    val lastValidationEvent: LastValidationEvent? = null,
    val soundEnabled: Boolean = true,
    val darkMode: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class PromotionBackupPayload(
    val editionTitle: String = "Miss France 2027",
    val candidates: List<Candidate> = emptyList(),
    val exportedAt: String = ""
)

data class VoterForecastResult(
    val voter: String,
    val isTour3: Boolean,
    val hitsCount: Int,
    val exactCount: Int,
    val errorsCount: Int,
    val foundMissFrance: Boolean,
    val totalPoints: Int,
    val hitIds: List<Int>,
    val missIds: List<Int>
)

data class TourForecastStats(
    val officialIds: List<Int>,
    val results: List<VoterForecastResult>
)

val DEFAULT_VOTER_PROFILES: Map<String, VoterProfile> = mapOf(
    "CEDRIC" to VoterProfile(avatar = null, bio = "Président du jury familial"),
    "LEANE" to VoterProfile(avatar = null, bio = "Experte défilé & robes de soirée"),
    "ALICE" to VoterProfile(avatar = null, bio = "Inflexible sur l’éloquence")
)

val DEFAULT_CANDIDATES: List<Candidate> = listOf(
    Candidate(1, "Miss Alsace", "Chiara Blazevic", "24 ans", "1,76 m", "", "alsace"),
    Candidate(2, "Miss Aquitaine", "Solène Videau", "22 ans", "1,74 m", "", "aquitaine"),
    Candidate(3, "Miss Auvergne", "Lina Berthelier", "24 ans", "1,73 m", "", "auvergne"),
    Candidate(4, "Miss Bourgogne", "Ilona Perrot", "23 ans", "1,76 m", "", "bourgogne"),
    Candidate(5, "Miss Bretagne", "Margot Ferré-Bernard", "20 ans", "1,71 m", "", "bretagne"),
    Candidate(6, "Miss Centre-Val de Loire", "Justine Bourrelier", "26 ans", "1,76 m", "", "centre-val-de-loire"),
    Candidate(7, "Miss Champagne-Ardenne", "Céline Leduc", "24 ans", "1,83 m", "", "champagne-ardenne"),
    Candidate(8, "Miss Corse", "Satine Nomary", "20 ans", "1,76 m", "", "corse"),
    Candidate(9, "Miss Côte d'Azur", "May Haoues", "19 ans", "1,74 m", "", "cote-d-azur"),
    Candidate(10, "Miss Franche-Comté", "Emma Ninot", "21 ans", "1,74 m", "", "franche-comte"),
    Candidate(11, "Miss Guadeloupe", "Julia Désirée", "20 ans", "1,81 m", "", "guadeloupe"),
    Candidate(12, "Miss Guyane", "Sandra Justine", "23 ans", "1,77 m", "", "guyane"),
    Candidate(13, "Miss Île-de-France", "Camilla Alash", "24 ans", "1,81 m", "", "ile-de-france"),
    Candidate(14, "Miss Languedoc", "Candice Gauch", "29 ans", "1,76 m", "", "languedoc"),
    Candidate(15, "Miss Limousin", "Élise Escuriol", "22 ans", "1,74 m", "", "limousin"),
    Candidate(16, "Miss Lorraine", "Léane Froment", "21 ans", "1,72 m", "", "lorraine"),
    Candidate(17, "Miss Martinique", "Maureen-Alycia Lucéa-Merlin", "24 ans", "1,76 m", "", "martinique"),
    Candidate(18, "Miss Mayotte", "Emma Saïd Issouf", "24 ans", "1,76 m", "", "mayotte"),
    Candidate(19, "Miss Midi-Pyrénées", "Carla Rachail", "23 ans", "1,73 m", "", "midi-pyrenees"),
    Candidate(20, "Miss Nord-Pas-de-Calais", "Shana Mendes", "18 ans", "1,75 m", "", "nord-pas-de-calais"),
    Candidate(21, "Miss Normandie", "Pauline Gourlez", "22 ans", "1,71 m", "", "normandie"),
    Candidate(22, "Miss Nouvelle-Calédonie", "Lana Prost", "18 ans", "1,75 m", "", "nouvelle-caledonie"),
    Candidate(23, "Miss Pays de la Loire", "Maëlle Hamon", "23 ans", "1,72 m", "", "pays-de-la-loire"),
    Candidate(24, "Miss Picardie", "Marie Villez", "26 ans", "1,73 m", "", "picardie"),
    Candidate(25, "Miss Poitou-Charentes", "Mandy Goudal", "38 ans", "1,74 m", "", "poitou-charentes"),
    Candidate(26, "Miss Provence", "Ophélie Vitalbo", "28 ans", "1,71 m", "", "provence"),
    Candidate(27, "Miss Réunion", "Laetitia Roguet", "21 ans", "1,72 m", "", "reunion"),
    Candidate(28, "Miss Rhône-Alpes", "Julia Grid-Costantino", "23 ans", "1,74 m", "", "rhone-alpes"),
    Candidate(29, "Miss Roussillon", "Juliette Gauthier", "23 ans", "1,74 m", "", "roussillon"),
    Candidate(30, "Miss Saint-Martin et Saint-Barthélemy", "Naïla Parotte", "22 ans", "1,83 m", "", "saint-martin-saint-barthelemy"),
    Candidate(31, "Miss Tahiti", "Leia Diard", "22 ans", "1,72 m", "", "tahiti")
)

fun normalizeRegionKey(str: String?): String {
    val nfd = Normalizer.normalize(str.orEmpty().lowercase(), Normalizer.Form.NFD)
    return nfd
        .replace(Regex("[\\u0300-\\u036f]"), "")
        .replace(Regex("^miss\\s+"), "")
        .replace(Regex("[^a-z0-9]"), "")
}

fun slugifyRegionForRtdb(region: String, fallbackIdx: Int = 0): String {
    val nfd = Normalizer.normalize(region.lowercase(), Normalizer.Form.NFD)
    val stripped = nfd
        .replace(Regex("[\\u0300-\\u036f]"), "")
        .replace(Regex("^miss\\s+"), "")
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
    if (stripped.contains("saint-martin") && stripped.contains("barth")) {
        return "saint-martin-saint-barthelemy"
    }
    return stripped.ifBlank { "miss-$fallbackIdx" }
}

fun Candidate.rtdbKey(): String =
    slugId.takeIf { it.isNotBlank() } ?: slugifyRegionForRtdb(region, id)

fun Candidate.rtdbRegionLabel(): String =
    region.replace(Regex("^Miss\\s+", RegexOption.IGNORE_CASE), "").trim().ifBlank { region }

fun findDefaultCandidateMatch(regionOrSlug: String?): Candidate? {
    val norm = normalizeRegionKey(regionOrSlug)
    if (norm.isBlank()) return null
    return DEFAULT_CANDIDATES.firstOrNull { def ->
        normalizeRegionKey(def.region) == norm ||
            normalizeRegionKey(def.slugId) == norm ||
            (norm.contains("saintmartin") && normalizeRegionKey(def.region).contains("saintmartin"))
    }
}

fun resolveCandidateIdFromRtdb(candidates: List<Candidate>, rawId: String?): Int? {
    val clean = rawId?.trim().orEmpty()
    if (clean.isEmpty()) return null

    candidates.firstOrNull { it.slugId.equals(clean, ignoreCase = true) }?.let { return it.id }

    clean.toIntOrNull()?.let { numeric ->
        candidates.firstOrNull { it.id == numeric }?.let { return it.id }
    }

    val norm = normalizeRegionKey(clean)
    if (norm.isNotEmpty()) {
        candidates.firstOrNull { c ->
            normalizeRegionKey(c.slugId) == norm ||
                normalizeRegionKey(c.region) == norm ||
                (norm.contains("saintmartin") && normalizeRegionKey(c.region).contains("saintmartin"))
        }?.let { return it.id }
    }
    return null
}

fun sanitizeCandidates(list: List<Candidate>?): List<Candidate> {
    if (list.isNullOrEmpty()) return DEFAULT_CANDIDATES
    val usedIds = mutableSetOf<Int>()
    var nextFallbackId = 1
    val cleaned = list
        .filter { normalizeRegionKey(it.region) != "france" && it.region.isNotBlank() }
        .mapIndexed { idx, c ->
            var photo = c.photo.trim()
            if (photo.contains("upload.wikimedia.org/wikipedia/commons/thumb/5/53/Miss_France_2025")) {
                photo = ""
            }
            val defMatch = findDefaultCandidateMatch(c.slugId.ifBlank { c.region })
                ?: findDefaultCandidateMatch(c.region)
            val isOld2026 = c.name == "Julie Decroix" || c.name == "Hinaupoko Devèze"
            val trimmedRegion = c.region.trim()
            val normalizedRegion = when {
                defMatch != null -> defMatch.region
                trimmedRegion.startsWith("miss ", ignoreCase = true) -> trimmedRegion
                else -> "Miss $trimmedRegion"
            }
            var assignedId = when {
                c.id > 0 && !usedIds.contains(c.id) -> c.id
                defMatch != null && !usedIds.contains(defMatch.id) -> defMatch.id
                else -> {
                    while (usedIds.contains(nextFallbackId)) nextFallbackId++
                    nextFallbackId
                }
            }
            if (assignedId <= 0) {
                while (usedIds.contains(nextFallbackId)) nextFallbackId++
                assignedId = nextFallbackId
            }
            usedIds.add(assignedId)

            val resolvedSlug = c.slugId.trim()
                .takeIf { it.isNotBlank() && !it.all { ch -> ch.isDigit() } }
                ?: defMatch?.slugId
                ?: slugifyRegionForRtdb(normalizedRegion, idx + 1)

            Candidate(
                id = assignedId,
                region = normalizedRegion,
                name = if (!isOld2026 && c.name.isNotBlank()) c.name.trim() else defMatch?.name.orEmpty(),
                age = if (!isOld2026 && c.age.isNotBlank()) c.age.trim() else defMatch?.age.orEmpty(),
                height = if (!isOld2026 && c.height.isNotBlank()) c.height.trim() else defMatch?.height.orEmpty(),
                photo = photo,
                slugId = resolvedSlug
            )
        }
    return cleaned.ifEmpty { DEFAULT_CANDIDATES }
}

fun EveningState.getCandidateById(id: Int?): Candidate? =
    if (id == null) null else candidates.firstOrNull { it.id == id }

fun EveningState.getActiveCandidates(): List<Candidate> {
    return when (round) {
        "tour1" -> candidates
        "tour2" -> {
            val list = top15Ids.mapNotNull { getCandidateById(it) }
            list.ifEmpty { candidates.take(15) }
        }
        else -> {
            val list = top5Ids.mapNotNull { getCandidateById(it) }
            list.ifEmpty { candidates.take(5) }
        }
    }
}

fun EveningState.getVoterProfileSafe(voter: String): VoterProfile =
    voterProfiles[voter] ?: VoterProfile(avatar = null, bio = "Juré officiel")

fun EveningState.resolvedAdminVoter(): String =
    adminVoter.takeIf { it.isNotBlank() }
        ?.let { target -> voters.firstOrNull { it.equals(target, ignoreCase = true) } ?: target }
        ?: voters.firstOrNull()
        ?: "CEDRIC"

fun EveningState.isAdminVoter(voter: String): Boolean =
    voter.isNotBlank() && voter.equals(resolvedAdminVoter(), ignoreCase = true)

fun EveningState.getVoterRoundScore(roundKey: String, voter: String, candidateId: Int): Double? =
    scores[roundKey]?.get(voter)?.get(candidateId.toString())

fun EveningState.hasVoterScoredCandidate(roundKey: String, voter: String, candidateId: Int): Boolean =
    getVoterRoundScore(roundKey, voter, candidateId) != null

fun EveningState.getCandidateRoundAverage(roundKey: String, candidateId: Int): Double {
    val active = voters.mapNotNull { getVoterRoundScore(roundKey, it, candidateId) }
    if (active.isEmpty()) return 0.0
    return active.sum() / active.size
}

fun EveningState.getCandidateCumulativeScore(candidateId: Int): Double =
    getCandidateRoundAverage("tour1", candidateId) +
        getCandidateRoundAverage("tour2", candidateId) +
        getCandidateRoundAverage("tour3", candidateId)

fun getQualifierTargetCount(roundKey: String): Int = when (roundKey) {
    "tour1" -> 12
    "tour2", "tour3" -> 5
    else -> 0
}

fun EveningState.getVoterQualifiers(roundKey: String, voter: String): List<Int> {
    val raw = qualifiers[roundKey]?.get(voter).orEmpty()
    val maxAllowed = getQualifierTargetCount(roundKey)
    val clean = raw.distinct().filter { getCandidateById(it) != null }
    return if (maxAllowed > 0 && clean.size > maxAllowed) clean.take(maxAllowed) else clean
}

fun EveningState.isVoterValidated(roundKey: String, voter: String): Boolean =
    validated[roundKey]?.get(voter) == true

fun Double.hasHalfPoint(): Boolean = abs((this % 1.0) - 0.5) < 0.01

fun formatScore(score: Double): String {
    val roundedHalf = (score * 2.0).roundToInt() / 2.0
    return if (abs(roundedHalf - floor(roundedHalf)) < 0.01) {
        roundedHalf.toInt().toString()
    } else {
        roundedHalf.toString().replace('.', ',')
    }
}

fun EveningState.computeTourForecastStats(roundKey: String): TourForecastStats? {
    val officialIds = when (roundKey) {
        "tour3" -> officialTvResults["podium"].orEmpty()
        "tour1" -> officialTvResults["tour1"].orEmpty().ifEmpty { top15Ids }
        "tour2" -> officialTvResults["tour2"].orEmpty().ifEmpty { top5Ids }
        else -> emptyList()
    }
    if (officialIds.isEmpty()) return null

    val results = voters.map { voter ->
        val picks = getVoterQualifiers(roundKey, voter)
        if (roundKey == "tour3") {
            var exactCount = 0
            var foundMissFrance = false
            var totalPoints = 0
            picks.forEachIndexed { idx, id ->
                if (officialIds.getOrNull(idx) == id) {
                    exactCount += 1
                    if (idx == 0) {
                        foundMissFrance = true
                        totalPoints += 5
                    } else {
                        totalPoints += 3
                    }
                } else if (officialIds.contains(id)) {
                    totalPoints += 1
                }
            }
            VoterForecastResult(
                voter = voter,
                isTour3 = true,
                hitsCount = exactCount,
                exactCount = exactCount,
                errorsCount = maxOf(0, officialIds.size - exactCount),
                foundMissFrance = foundMissFrance,
                totalPoints = totalPoints,
                hitIds = picks.filterIndexed { idx, id -> officialIds.getOrNull(idx) == id },
                missIds = picks.filterIndexed { idx, id -> officialIds.getOrNull(idx) != id }
            )
        } else {
            val hits = picks.filter { officialIds.contains(it) }
            val misses = picks.filter { !officialIds.contains(it) }
            VoterForecastResult(
                voter = voter,
                isTour3 = false,
                hitsCount = hits.size,
                exactCount = hits.size,
                errorsCount = misses.size,
                foundMissFrance = false,
                totalPoints = hits.size * 2,
                hitIds = hits,
                missIds = misses
            )
        }
    }
    return TourForecastStats(officialIds = officialIds, results = results)
}

fun parseBulkCandidatesText(raw: String): List<Candidate> {
    val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val parsed = mutableListOf<Candidate>()
    lines.forEachIndexed { idx, line ->
        val cleaned = line.replace(Regex("^\\d+[.\\)\\-:\\s]+"), "").trim()
        val urlMatch = Regex("(https?://\\S+|data:image/\\S+)", RegexOption.IGNORE_CASE).find(cleaned)
        val photo = urlMatch?.value?.trim().orEmpty()
        val withoutUrl = if (photo.isNotEmpty()) {
            cleaned.replace(photo, "").replace(Regex("[\\-|;,\\s]+$"), "").trim()
        } else {
            cleaned
        }
        val parts = withoutUrl.split(Regex("\\s*(?:\\s-\\s|\\||;|\\t)\\s*"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (parts.isEmpty()) return@forEachIndexed
        var region = parts[0]
        if (!region.startsWith("miss ", ignoreCase = true)) {
            region = "Miss $region"
        }
        if (normalizeRegionKey(region) == "france") return@forEachIndexed

        var name = ""
        var age = ""
        var height = ""
        parts.drop(1).forEach { part ->
            when {
                Regex("\\b\\d{2}\\s*ans\\b", RegexOption.IGNORE_CASE).containsMatchIn(part) ||
                    Regex("^\\d{2}$").matches(part) -> {
                    age = if (part.contains("ans", ignoreCase = true)) part else "$part ans"
                }
                Regex("1[,.]\\d{2}\\s*m?", RegexOption.IGNORE_CASE).containsMatchIn(part) -> {
                    height = if (part.endsWith("m", ignoreCase = true)) part else "$part m"
                }
                name.isEmpty() -> name = part
            }
        }
        parsed.add(
            Candidate(
                id = idx + 1,
                region = region,
                name = name,
                age = age,
                height = height,
                photo = photo
            )
        )
    }
    return parsed
}

fun extractOfficialCandidatesFromHtml(rawHtml: String): List<Candidate> {
    val imgRegex = Regex("<img\\b[^>]*>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    val altRegex = Regex("""alt\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    val dataSrcRegex = Regex("""data-src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    val dataLazyRegex = Regex("""data-lazy-src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    val srcRegex = Regex("""\bsrc\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    val officialPattern = Regex("^Portrait\\s+de\\s+(.+?)\\s*[—–-]\\s*(.+)$", RegexOption.IGNORE_CASE)

    val officialParsed = mutableListOf<Candidate>()
    imgRegex.findAll(rawHtml).forEach { match ->
        val tag = match.value
        val alt = altRegex.find(tag)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        var src = (
            dataSrcRegex.find(tag)?.groupValues?.getOrNull(1)
                ?: dataLazyRegex.find(tag)?.groupValues?.getOrNull(1)
                ?: srcRegex.find(tag)?.groupValues?.getOrNull(1)
                ?: ""
            ).trim()
        if (src.startsWith("/")) src = "https://miss-france.fr$src"
        val officialMatch = officialPattern.find(alt)
        if (officialMatch != null && src.startsWith("http", ignoreCase = true)) {
            val fullName = officialMatch.groupValues[1].trim()
            var regionRaw = officialMatch.groupValues[2].trim()
            if (regionRaw.contains("saint-martin", ignoreCase = true)) {
                regionRaw = "Saint-Martin et Saint-Barthélemy"
            }
            val region = if (regionRaw.startsWith("miss ", ignoreCase = true)) regionRaw else "Miss $regionRaw"
            val defMatch = DEFAULT_CANDIDATES.firstOrNull {
                normalizeRegionKey(it.region) == normalizeRegionKey(region)
            }
            officialParsed.add(
                Candidate(
                    id = officialParsed.size + 1,
                    region = region,
                    name = fullName,
                    age = defMatch?.age.orEmpty(),
                    height = defMatch?.height.orEmpty(),
                    photo = src
                )
            )
        }
    }
    return officialParsed
}

fun sanitizeVoterName(raw: String): String =
    raw.replace(Regex("[.#$\\[\\]/]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .uppercase()
        .take(30)

fun renameVoterInEvening(
    state: EveningState,
    oldVoter: String,
    newVoter: String,
    newBio: String,
    newAvatar: String?
): EveningState {
    val oldKey = oldVoter.trim().uppercase()
    val newKey = sanitizeVoterName(newVoter)
    if (newKey.isBlank()) return state

    if (newKey.equals(oldKey, ignoreCase = true)) {
        val updatedProfiles = state.voterProfiles.toMutableMap().apply {
            entries.filter { it.key.equals(oldKey, ignoreCase = true) }.map { it.key }.forEach { remove(it) }
            put(newKey, VoterProfile(avatar = newAvatar, bio = newBio.trim()))
        }
        return state.copy(voterProfiles = updatedProfiles)
    }

    val updatedVoters = state.voters.map { v ->
        if (v.equals(oldKey, ignoreCase = true)) newKey else v
    }.let { list ->
        if (list.any { it.equals(newKey, ignoreCase = true) }) list.distinctBy { it.uppercase() }
        else list + newKey
    }

    val updatedActive = if (state.activeVoter.equals(oldKey, ignoreCase = true)) newKey else state.activeVoter
    val updatedAdmin = if (state.adminVoter.equals(oldKey, ignoreCase = true)) newKey else state.adminVoter

    val updatedProfiles = linkedMapOf<String, VoterProfile>()
    state.voterProfiles.forEach { (k, prof) ->
        if (!k.equals(oldKey, ignoreCase = true) && !k.equals(newKey, ignoreCase = true)) {
            updatedProfiles[k] = prof
        }
    }
    updatedProfiles[newKey] = VoterProfile(avatar = newAvatar, bio = newBio.trim())

    val updatedScores = state.scores.mapValues { (_, voterMap) ->
        val nextMap = linkedMapOf<String, Map<String, Double>>()
        var migrated: MutableMap<String, Double>? = null
        voterMap.forEach { (vKey, candMap) ->
            if (vKey.equals(oldKey, ignoreCase = true) || vKey.equals(newKey, ignoreCase = true)) {
                val acc = migrated ?: linkedMapOf<String, Double>().also { migrated = it }
                acc.putAll(candMap)
            } else {
                nextMap[vKey] = candMap
            }
        }
        migrated?.let { nextMap[newKey] = it }
        nextMap
    }

    val updatedQualifiers = state.qualifiers.mapValues { (_, voterMap) ->
        val nextMap = linkedMapOf<String, List<Int>>()
        var migrated: List<Int>? = null
        voterMap.forEach { (vKey, ids) ->
            if (vKey.equals(oldKey, ignoreCase = true) || vKey.equals(newKey, ignoreCase = true)) {
                if (migrated == null || vKey.equals(oldKey, ignoreCase = true)) {
                    migrated = ids
                }
            } else {
                nextMap[vKey] = ids
            }
        }
        migrated?.let { nextMap[newKey] = it }
        nextMap
    }

    val updatedValidated = state.validated.mapValues { (_, voterMap) ->
        val nextMap = linkedMapOf<String, Boolean>()
        var migrated = false
        var hasEntry = false
        voterMap.forEach { (vKey, ok) ->
            if (vKey.equals(oldKey, ignoreCase = true) || vKey.equals(newKey, ignoreCase = true)) {
                hasEntry = true
                migrated = migrated || ok
            } else {
                nextMap[vKey] = ok
            }
        }
        if (hasEntry) nextMap[newKey] = migrated
        nextMap
    }

    val updatedReactions = state.reactions.mapValues { (_, items) ->
        items.map { item ->
            if (item.voter.equals(oldKey, ignoreCase = true)) item.copy(voter = newKey) else item
        }
    }

    val updatedLastReaction = state.lastReaction?.let { lr ->
        if (lr.voter.equals(oldKey, ignoreCase = true)) lr.copy(voter = newKey) else lr
    }
    val updatedLastValidation = state.lastValidationEvent?.let { lv ->
        if (lv.voter.equals(oldKey, ignoreCase = true)) lv.copy(voter = newKey) else lv
    }

    return state.copy(
        voters = updatedVoters,
        activeVoter = updatedActive,
        adminVoter = updatedAdmin,
        voterProfiles = updatedProfiles,
        scores = updatedScores,
        qualifiers = updatedQualifiers,
        validated = updatedValidated,
        reactions = updatedReactions,
        lastReaction = updatedLastReaction,
        lastValidationEvent = updatedLastValidation
    )
}

