package com.example.data.remote

import com.example.data.model.Candidate
import com.example.data.model.normalizeRegionKey
import com.example.data.model.sanitizeCandidates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class GithubCandidatesResult(
    val candidates: List<Candidate>,
    val editionTitle: String? = null,
    val resolvedUrl: String
)

class GithubCandidatesRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun fetchCandidates(
        sourceUrl: String = DEFAULT_GITHUB_CANDIDATES_BLOB_URL
    ): Result<GithubCandidatesResult> = withContext(Dispatchers.IO) {
        try {
            val rawUrl = resolveRawGithubUrl(sourceUrl)
            require(rawUrl.startsWith("https://") || rawUrl.startsWith("http://")) {
                "Adresse de la liste officielle invalide."
            }
            val baseDirUrl = rawUrl.substringBeforeLast('/', missingDelimiterValue = rawUrl) + "/"

            val conn = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/json, text/plain, */*")
                setRequestProperty("Cache-Control", "no-cache")
            }

            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    val msg = when (code) {
                        404 -> "Liste officielle momentanément introuvable."
                        else -> "Liste officielle momentanément indisponible (erreur $code)."
                    }
                    return@withContext Result.failure(IOException(msg))
                }

                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (body.isBlank()) {
                    return@withContext Result.failure(IOException("La liste officielle est vide."))
                }

                val parsed = parseCandidatesJson(body, baseDirUrl)
                if (parsed.candidates.isEmpty()) {
                    return@withContext Result.failure(
                        IllegalStateException("Aucune candidate trouvée dans la liste officielle.")
                    )
                }

                Result.success(parsed.copy(resolvedUrl = rawUrl))
            } finally {
                conn.disconnect()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IOException(e.message ?: "Impossible de charger la liste officielle.", e))
        }
    }

    internal fun parseCandidatesJson(rawJson: String, baseDirUrl: String): GithubCandidatesResult {
        val root = json.parseToJsonElement(rawJson)
        var editionTitle: String? = null
        val arrayElement: JsonArray = when (root) {
            is JsonArray -> root
            is JsonObject -> {
                editionTitle = root.firstString("editionTitle", "title", "edition", "annee", "year")
                val arr = root["candidates"] ?: root["miss"] ?: root["items"] ?: root["data"]
                arr as? JsonArray ?: JsonArray(emptyList())
            }
            else -> JsonArray(emptyList())
        }

        val parsed = arrayElement.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val rawRegion = obj.firstString("region", "titre", "title", "comite", "committee").orEmpty().trim()
            if (rawRegion.isBlank() || normalizeRegionKey(rawRegion) == "france") {
                return@mapIndexedNotNull null
            }
            val region = if (rawRegion.startsWith("miss ", ignoreCase = true)) {
                rawRegion
            } else {
                "Miss $rawRegion"
            }

            val rawIdStr = obj.firstString("id")
            val id = obj.firstInt("id", "numero", "num", "number", "rank") ?: (idx + 1)
            val slugId = rawIdStr?.takeIf { it.isNotBlank() && !it.all { ch -> ch.isDigit() } }.orEmpty()

            val fullName = obj.firstString("name", "nomComplet", "fullName")
                ?: listOfNotNull(
                    obj.firstString("prenom", "firstName"),
                    obj.firstString("nom", "lastName")
                ).joinToString(" ").trim()

            val rawAge = obj.firstString("age").orEmpty().trim()
            val age = when {
                rawAge.isBlank() -> ""
                rawAge.all { it.isDigit() } -> "$rawAge ans"
                else -> rawAge
            }

            val rawHeight = obj.firstString("height", "taille").orEmpty().trim()
            val height = when {
                rawHeight.isBlank() -> ""
                Regex("^\\d[.,]\\d{2}$").matches(rawHeight) -> "${rawHeight.replace('.', ',')} m"
                else -> rawHeight
            }

            val rawPhoto = obj.firstString(
                "photo",
                "photoUrl",
                "image",
                "imageUrl",
                "portrait",
                "avatar",
                "img",
                "url"
            ).orEmpty().trim()

            val photo = resolvePhotoUrl(rawPhoto, baseDirUrl)

            Candidate(
                id = id,
                region = region,
                name = fullName,
                age = age,
                height = height,
                photo = photo,
                slugId = slugId
            )
        }

        return GithubCandidatesResult(
            candidates = if (parsed.isEmpty()) emptyList() else sanitizeCandidates(parsed),
            editionTitle = editionTitle,
            resolvedUrl = baseDirUrl
        )
    }

    private fun JsonObject.firstString(vararg keys: String): String? {
        for (key in keys) {
            val el: JsonElement = this[key] ?: continue
            if (el is JsonPrimitive) {
                val content = el.contentOrNull?.trim()
                if (!content.isNullOrEmpty() && content != "null") {
                    return content
                }
            }
        }
        return null
    }

    private fun JsonObject.firstInt(vararg keys: String): Int? {
        for (key in keys) {
            val el = this[key] ?: continue
            if (el is JsonPrimitive) {
                el.intOrNull?.let { return it }
                el.contentOrNull?.trim()?.toIntOrNull()?.let { return it }
            }
        }
        return null
    }

    companion object {
        const val DEFAULT_GITHUB_CANDIDATES_BLOB_URL =
            "https://github.com/WadeWilson50/MISSFRANCE-APP/blob/main/candidates.json"

        fun resolveRawGithubUrl(input: String): String {
            val trimmed = input.trim().ifBlank { DEFAULT_GITHUB_CANDIDATES_BLOB_URL }
            val blobRegex = Regex("^https?://github\\.com/([^/]+)/([^/]+)/(?:blob|raw)/([^/]+)/(.+)$")
            val match = blobRegex.find(trimmed)
            return if (match != null) {
                val (owner, repo, branch, path) = match.destructured
                "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
            } else {
                trimmed
            }
        }

        private fun resolvePhotoUrl(rawPhoto: String, baseDirUrl: String): String {
            if (rawPhoto.isBlank()) return ""
            if (rawPhoto.startsWith("data:image", ignoreCase = true)) return rawPhoto
            if (rawPhoto.startsWith("http://", ignoreCase = true) || rawPhoto.startsWith("https://", ignoreCase = true)) {
                return resolveRawGithubUrl(rawPhoto)
            }
            val cleanRelative = rawPhoto.removePrefix("./").removePrefix("/")
            return baseDirUrl + cleanRelative
        }
    }
}
