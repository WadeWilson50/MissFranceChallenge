package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.EveningState
import com.example.data.model.sanitizeCandidates
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

private val Context.eveningDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "miss_france_evening_prefs"
)

class LocalEveningStore(context: Context) {
    private val appContext = context.applicationContext
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun stateKey(userId: String) = stringPreferencesKey("evening_state_$userId")
    private fun roomKey(userId: String) = stringPreferencesKey("active_room_$userId")
    private fun linkedProfileKey(userId: String) = stringPreferencesKey("linked_profile_$userId")

    suspend fun loadState(userId: String): EveningState? {
        val prefs = appContext.eveningDataStore.data.first()
        val raw = prefs[stateKey(userId)] ?: return null
        return try {
            val parsed = json.decodeFromString<EveningState>(raw)
            parsed.copy(candidates = sanitizeCandidates(parsed.candidates))
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveState(userId: String, state: EveningState) {
        val serialized = json.encodeToString(state)
        appContext.eveningDataStore.edit { prefs ->
            prefs[stateKey(userId)] = serialized
        }
    }

    suspend fun loadActiveRoom(userId: String): String? {
        val prefs = appContext.eveningDataStore.data.first()
        return prefs[roomKey(userId)]?.takeIf { it.isNotBlank() }
    }

    suspend fun saveActiveRoom(userId: String, roomCode: String?) {
        appContext.eveningDataStore.edit { prefs ->
            if (roomCode.isNullOrBlank()) {
                prefs.remove(roomKey(userId))
            } else {
                prefs[roomKey(userId)] = roomCode.uppercase()
            }
        }
    }

    suspend fun loadLinkedProfile(userId: String): String? {
        val prefs = appContext.eveningDataStore.data.first()
        return prefs[linkedProfileKey(userId)]?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
    }

    suspend fun saveLinkedProfile(userId: String, voterName: String?) {
        appContext.eveningDataStore.edit { prefs ->
            val clean = voterName?.trim()?.uppercase()
            if (clean.isNullOrBlank()) {
                prefs.remove(linkedProfileKey(userId))
            } else {
                prefs[linkedProfileKey(userId)] = clean
            }
        }
    }

    fun exportStateJson(state: EveningState): String = json.encodeToString(state)

    fun importStateJson(raw: String): EveningState? = try {
        val parsed = json.decodeFromString<EveningState>(raw)
        if (parsed.candidates.isEmpty() || parsed.voters.isEmpty()) null
        else parsed.copy(candidates = sanitizeCandidates(parsed.candidates))
    } catch (_: Exception) {
        null
    }
}
