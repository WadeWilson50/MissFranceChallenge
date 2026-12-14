package com.example

import com.example.data.model.DEFAULT_CANDIDATES
import com.example.data.model.EveningState
import com.example.data.model.PodiumState
import com.example.data.model.ReactionItem
import com.example.data.model.VoterProfile
import com.example.data.model.getVoterRoundScore
import com.example.data.model.isVoterValidated
import com.example.data.model.renameVoterInEvening
import com.example.data.remote.RealtimeSalonRepository
import com.example.data.remote.RtdbLatestEvent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RealtimeSalonSyncTest {

    private val repo = RealtimeSalonRepository()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test
    fun decodeHtmlSharedPayload_parsesTransposedScoresSlugsValidationsAndTour3Winners() {
        val htmlPayloadJson = """
            {
              "editionTitle": "Miss France 2027",
              "currentRound": "tour2",
              "voters": ["cedric", "LEANE"],
              "adminVoter": "CEDRIC",
              "candidates": [
                {
                  "id": "alsace",
                  "region": "Alsace",
                  "name": "Chiara Blazevic",
                  "age": "24 ans",
                  "height": "1,76 m",
                  "photo": "",
                  "isQualifiedTour2": true,
                  "isQualifiedTour3": false,
                  "finalRank": null
                },
                {
                  "id": "cote-d-azur",
                  "region": "Côte d'Azur",
                  "name": "May Haoues",
                  "age": "19 ans",
                  "height": "1,74 m",
                  "photo": "",
                  "isQualifiedTour2": true,
                  "isQualifiedTour3": true,
                  "finalRank": 1
                }
              ],
              "scores": {
                "tour1": {
                  "alsace": { "CEDRIC": 9, "LEANE": 8.5 },
                  "cote-d-azur": { "CEDRIC": 9.5 }
                }
              },
              "qualificationPicks": {
                "tour1": {
                  "CEDRIC": ["alsace", "cote-d-azur"]
                }
              },
              "qualificationValidations": {
                "tour1": {
                  "CEDRIC": { "count": 12, "at": "22:15" }
                }
              },
              "officialTvWinners": {
                "tour1": ["alsace", "cote-d-azur"],
                "tour2": ["cote-d-azur"],
                "tour3": ["cote-d-azur", "alsace"]
              },
              "updatedBy": "client_html_123"
            }
        """.trimIndent()

        val root = json.parseToJsonElement(htmlPayloadJson).jsonObject
        val snap = repo.decodeSharedSnapshot("A7K2", root)

        assertEquals("client_html_123", snap.lastSender)
        assertEquals("tour2", snap.state.round)
        assertEquals(listOf("CEDRIC", "LEANE"), snap.state.voters)
        assertEquals("Miss Alsace", snap.state.candidates[0].region)
        assertEquals("alsace", snap.state.candidates[0].slugId)
        assertEquals(9.0, snap.state.getVoterRoundScore("tour1", "CEDRIC", 1) ?: -1.0, 0.001)
        assertEquals(8.5, snap.state.getVoterRoundScore("tour1", "LEANE", 1) ?: -1.0, 0.001)
        assertEquals(9.5, snap.state.getVoterRoundScore("tour1", "CEDRIC", 9) ?: -1.0, 0.001)

        assertEquals(listOf(1, 9), snap.state.qualifiers["tour1"]?.get("CEDRIC"))
        assertTrue(snap.state.isVoterValidated("tour1", "CEDRIC"))
        assertFalse(snap.state.isVoterValidated("tour1", "LEANE"))

        assertEquals(listOf(1, 9), snap.state.top15Ids)
        assertEquals(listOf(9), snap.state.top5Ids)
        assertEquals(listOf(9, 1), snap.state.officialTvResults["podium"])
        assertEquals(9, snap.state.podium.missFrance)
        assertEquals(1, snap.state.podium.dauphine1)
    }

    @Test
    fun encodeSharedJson_writesWebHtmlCompatibleStructure() {
        val state = EveningState(
            editionTitle = "Miss France 2027",
            candidates = DEFAULT_CANDIDATES,
            round = "tour2",
            voters = listOf("CEDRIC", "LEANE"),
            adminVoter = "CEDRIC",
            scores = mapOf(
                "tour1" to mapOf(
                    "CEDRIC" to mapOf("1" to 9.0, "9" to 8.5),
                    "LEANE" to mapOf("1" to 7.5)
                )
            ),
            qualifiers = mapOf(
                "tour1" to mapOf("CEDRIC" to listOf(1, 9))
            ),
            validated = mapOf(
                "tour1" to mapOf("CEDRIC" to true, "LEANE" to false)
            ),
            officialTvResults = mapOf(
                "tour1" to listOf(1, 9),
                "tour2" to listOf(9),
                "podium" to listOf(9, 1)
            ),
            top15Ids = listOf(1, 9),
            top5Ids = listOf(9),
            podium = PodiumState(missFrance = 9, dauphine1 = 1)
        )

        val encoded = repo.encodeSharedJson(state, "android_sender_1")

        assertEquals("android_sender_1", encoded["updatedBy"]?.jsonPrimitive?.contentOrNull)
        assertEquals("android_sender_1", encoded["lastSender"]?.jsonPrimitive?.contentOrNull)
        assertEquals("tour2", encoded["currentRound"]?.jsonPrimitive?.contentOrNull)

        // Transposed scores: scores.tour1.alsace.CEDRIC
        val tour1Scores = encoded["scores"]!!.jsonObject["tour1"]!!.jsonObject
        assertEquals(9.0, tour1Scores["alsace"]!!.jsonObject["CEDRIC"]!!.jsonPrimitive.doubleOrNull!!, 0.001)
        assertEquals(7.5, tour1Scores["alsace"]!!.jsonObject["LEANE"]!!.jsonPrimitive.doubleOrNull!!, 0.001)
        assertEquals(8.5, tour1Scores["cote-d-azur"]!!.jsonObject["CEDRIC"]!!.jsonPrimitive.doubleOrNull!!, 0.001)

        // Slugs in qualificationPicks & officialTvWinners.tour3
        val picks = encoded["qualificationPicks"]!!.jsonObject["tour1"]!!.jsonObject["CEDRIC"]!!.jsonArray
        assertEquals(listOf("alsace", "cote-d-azur"), picks.map { it.jsonPrimitive.content })

        val tour3Winners = encoded["officialTvWinners"]!!.jsonObject["tour3"]!!.jsonArray
        assertEquals(listOf("cote-d-azur", "alsace"), tour3Winners.map { it.jsonPrimitive.content })

        // Validations encoded as { count, at } for validated, omitted for unvalidated
        val cedricVal = encoded["qualificationValidations"]!!.jsonObject["tour1"]!!.jsonObject["CEDRIC"]!!.jsonObject
        assertEquals(2, cedricVal["count"]!!.jsonPrimitive.intOrNull)
        assertNull(encoded["qualificationValidations"]!!.jsonObject["tour1"]!!.jsonObject["LEANE"])

        // Candidate metadata flags
        val cands = encoded["candidates"]!!.jsonArray
        val alsaceObj = cands.first { it.jsonObject["id"]?.jsonPrimitive?.contentOrNull == "alsace" }.jsonObject
        assertEquals("Alsace", alsaceObj["region"]?.jsonPrimitive?.contentOrNull)
        assertEquals(true, alsaceObj["isQualifiedTour2"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(false, alsaceObj["isQualifiedTour3"]?.jsonPrimitive?.booleanOrNull)
        assertEquals(2, alsaceObj["finalRank"]?.jsonPrimitive?.intOrNull)
    }

    @Test
    fun ssePatchWithSlashKeys_mergesWithoutOverwritingSiblingScores() {
        val initial = json.parseToJsonElement(
            """
            {
              "shared": {
                "voters": ["CEDRIC", "LEANE"],
                "scores": {
                  "tour1": {
                    "alsace": { "CEDRIC": 8.0 }
                  }
                }
              }
            }
            """.trimIndent()
        )

        val patchData = buildJsonObject {
            put("scores/tour1/cote-d-azur/LEANE", 9.5)
            put("updatedBy", "client_html_2")
        }

        val updated = repo.applyPathUpdate(
            current = initial,
            segments = listOf("shared"),
            isPatch = true,
            newValue = patchData
        ) as JsonObject

        val snap = repo.decodeSharedSnapshot("A7K2", updated["shared"]!!.jsonObject)
        assertEquals(8.0, snap.state.getVoterRoundScore("tour1", "CEDRIC", 1) ?: -1.0, 0.001)
        assertEquals(9.5, snap.state.getVoterRoundScore("tour1", "LEANE", 9) ?: -1.0, 0.001)
        assertEquals("client_html_2", snap.lastSender)

        // Delete score via JsonNull
        val deletePatch = buildJsonObject {
            put("scores/tour1/alsace/CEDRIC", JsonNull)
        }
        val afterDelete = repo.applyPathUpdate(
            current = updated,
            segments = listOf("shared"),
            isPatch = true,
            newValue = deletePatch
        ) as JsonObject
        val snapAfterDelete = repo.decodeSharedSnapshot("A7K2", afterDelete["shared"]!!.jsonObject)
        assertNull(snapAfterDelete.state.getVoterRoundScore("tour1", "CEDRIC", 1))
        assertEquals(9.5, snapAfterDelete.state.getVoterRoundScore("tour1", "LEANE", 9) ?: -1.0, 0.001)
    }

    @Test
    fun latestEvent_roundTripForHtmlLiveEvents() {
        val raw = json.parseToJsonElement(
            """
            {
              "id": "ev_123",
              "sender": "client_html_1",
              "type": "LIVE_REACTION",
              "voter": "leane",
              "region": "Côte d'Azur",
              "emoji": "🔥",
              "label": "Éblouissante"
            }
            """.trimIndent()
        ).jsonObject

        val decoded = repo.decodeLatestEvent(raw)
        assertNotNull(decoded)
        assertEquals("LEANE", decoded!!.voter)
        assertEquals("LIVE_REACTION", decoded.type)
        assertEquals("🔥", decoded.emoji)

        val encoded = repo.encodeLatestEventJson(
            RtdbLatestEvent(
                id = "ev_456",
                sender = "android_1",
                type = "QUALIFICATION_VALIDATED",
                voter = "CEDRIC",
                count = 12,
                round = "tour1",
                allDone = true
            )
        )
        val reDecoded = repo.decodeLatestEvent(encoded)
        assertEquals("QUALIFICATION_VALIDATED", reDecoded?.type)
        assertEquals(12, reDecoded?.count)
        assertEquals(true, reDecoded?.allDone)
    }

    @Test
    fun renameVoterInEvening_migratesAllVotesProfilesAndAdminToNewName() {
        val initial = EveningState(
            voters = listOf("CEDRIC", "LEANE"),
            activeVoter = "CEDRIC",
            adminVoter = "CEDRIC",
            voterProfiles = mapOf(
                "CEDRIC" to VoterProfile(avatar = "https://example.com/a.jpg", bio = "Président"),
                "LEANE" to VoterProfile(avatar = null, bio = "Juré")
            ),
            scores = mapOf(
                "tour1" to mapOf(
                    "CEDRIC" to mapOf("1" to 9.5, "9" to 8.0),
                    "LEANE" to mapOf("1" to 7.0)
                )
            ),
            qualifiers = mapOf(
                "tour1" to mapOf("CEDRIC" to listOf(1, 9))
            ),
            validated = mapOf(
                "tour1" to mapOf("CEDRIC" to true, "LEANE" to false)
            ),
            reactions = mapOf(
                "1" to listOf(ReactionItem(voter = "CEDRIC", type = "coeur", label = "Coup de Cœur"))
            )
        )

        val renamed = renameVoterInEvening(
            state = initial,
            oldVoter = "CEDRIC",
            newVoter = "alexandre.g",
            newBio = "Nouveau slogan",
            newAvatar = "https://example.com/b.jpg"
        )

        assertEquals(listOf("ALEXANDRE G", "LEANE"), renamed.voters)
        assertEquals("ALEXANDRE G", renamed.activeVoter)
        assertEquals("ALEXANDRE G", renamed.adminVoter)
        assertNull(renamed.voterProfiles["CEDRIC"])
        assertEquals("Nouveau slogan", renamed.voterProfiles["ALEXANDRE G"]?.bio)
        assertEquals("https://example.com/b.jpg", renamed.voterProfiles["ALEXANDRE G"]?.avatar)
        assertEquals(9.5, renamed.getVoterRoundScore("tour1", "ALEXANDRE G", 1) ?: -1.0, 0.001)
        assertNull(renamed.getVoterRoundScore("tour1", "CEDRIC", 1))
        assertEquals(listOf(1, 9), renamed.qualifiers["tour1"]?.get("ALEXANDRE G"))
        assertTrue(renamed.isVoterValidated("tour1", "ALEXANDRE G"))
        assertEquals("ALEXANDRE G", renamed.reactions["1"]?.first()?.voter)

        val encoded = repo.encodeSharedJson(renamed, "android_test")
        assertEquals("ALEXANDRE G", encoded["adminVoter"]?.jsonPrimitive?.contentOrNull)
        assertNull(encoded["scores"]!!.jsonObject["tour1"]!!.jsonObject["alsace"]!!.jsonObject["CEDRIC"])
        assertEquals(
            9.5,
            encoded["scores"]!!.jsonObject["tour1"]!!.jsonObject["alsace"]!!.jsonObject["ALEXANDRE G"]!!.jsonPrimitive.doubleOrNull!!,
            0.001
        )
    }
}
