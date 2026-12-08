package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.prefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "anesthassist_prefs")
private val Context.recordDataStore: DataStore<Preferences> by preferencesDataStore(name = "anesthassist_record")

const val RECORD_MAX_AGE_MS: Long = 24L * 60L * 60L * 1000L

@Serializable
data class RecordEntry(
    val id: String,
    val section: String,
    val atMs: Long,
    val text: String,
)

data class RecordSnapshot(
    val startedAtMs: Long? = null,
    val entries: List<RecordEntry> = emptyList(),
)

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    DARK("dark", "Dark"),
    LIGHT("light", "Light");

    companion object {
        fun fromKey(k: String?): ThemeMode = entries.firstOrNull { it.key == k } ?: SYSTEM
    }
}

data class PersistedPrefs(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val guidelineSet: String = "international",
    val preferredScalar: String = "auto",
    val concentrationChoice: Map<String, Double> = emptyMap(),
    val ventScenarioId: String = "ards",
    val recents: List<String> = emptyList(),
    val checks: Map<String, Boolean> = emptyMap(),
    val audioEnabled: Boolean = true,
    val creatinineUnit: String = "mgdl",
    val disclaimerAccepted: Boolean = false,
)

class PreferencesStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val GUIDELINE_SET = stringPreferencesKey("guideline_set")
        val PREFERRED_SCALAR = stringPreferencesKey("preferred_scalar")
        val CONC_CHOICE = stringPreferencesKey("concentration_choice")
        val VENT_SCENARIO = stringPreferencesKey("vent_scenario_id")
        val RECENTS = stringPreferencesKey("recents")
        val MH_CONTACT = stringPreferencesKey("mh_contact")
        val CHECKS = stringPreferencesKey("checks")
        val AUDIO_ENABLED = booleanPreferencesKey("audio_enabled")
        val CREATININE_UNIT = stringPreferencesKey("creatinine_unit")
        val DISCLAIMER_ACCEPTED = booleanPreferencesKey("disclaimer_accepted")

        val RECORD_STARTED_AT = longPreferencesKey("record_started_at_ms")
        val RECORD_ENTRIES = stringPreferencesKey("record_entries_json")
    }

    val prefsFlow: Flow<PersistedPrefs> = context.prefsDataStore.data.map { readPrefs(it) }

    private fun readPrefs(p: Preferences): PersistedPrefs =
        PersistedPrefs(
            themeMode = ThemeMode.fromKey(p[Keys.THEME]),
            guidelineSet = if (p[Keys.GUIDELINE_SET] == "local") "local" else "international",
            preferredScalar = p[Keys.PREFERRED_SCALAR] ?: "auto",
            concentrationChoice = runCatching {
                p[Keys.CONC_CHOICE]?.let { json.decodeFromString<Map<String, Double>>(it) }
            }.getOrNull() ?: emptyMap(),
            ventScenarioId = p[Keys.VENT_SCENARIO] ?: "ards",
            recents = runCatching {
                p[Keys.RECENTS]?.let { json.decodeFromString<List<String>>(it) }
            }.getOrNull() ?: emptyList(),
            checks = runCatching {
                p[Keys.CHECKS]?.let { json.decodeFromString<Map<String, Boolean>>(it) }
            }.getOrNull() ?: emptyMap(),
            audioEnabled = p[Keys.AUDIO_ENABLED] ?: true,
            creatinineUnit = if (p[Keys.CREATININE_UNIT] == "umol") "umol" else "mgdl",
            disclaimerAccepted = p[Keys.DISCLAIMER_ACCEPTED] ?: false,
        )

    val recordFlow: Flow<RecordSnapshot> = context.recordDataStore.data.map { readRecord(it) }

    private fun readRecord(p: Preferences): RecordSnapshot {
        val started = p[Keys.RECORD_STARTED_AT]
        val entries = runCatching {
            p[Keys.RECORD_ENTRIES]?.let { json.decodeFromString<List<RecordEntry>>(it) }
        }.getOrNull() ?: emptyList()
        return if (started == null || entries.isEmpty()) {
            RecordSnapshot()
        } else {
            RecordSnapshot(startedAtMs = started, entries = entries)
        }
    }

    suspend fun updatePrefs(transform: (PersistedPrefs) -> PersistedPrefs) {
        context.prefsDataStore.edit { p ->
            val next = transform(readPrefs(p))
            p[Keys.THEME] = next.themeMode.key
            p[Keys.GUIDELINE_SET] = next.guidelineSet
            p[Keys.PREFERRED_SCALAR] = next.preferredScalar
            p[Keys.CONC_CHOICE] = json.encodeToString(next.concentrationChoice)
            p[Keys.VENT_SCENARIO] = next.ventScenarioId
            p[Keys.RECENTS] = json.encodeToString(next.recents)
            p.remove(Keys.MH_CONTACT)
            p[Keys.CHECKS] = json.encodeToString(next.checks)
            p[Keys.AUDIO_ENABLED] = next.audioEnabled
            p[Keys.CREATININE_UNIT] = next.creatinineUnit
            p[Keys.DISCLAIMER_ACCEPTED] = next.disclaimerAccepted
        }
    }

    /** Earlier versions saved the MH contact; delete that copy. */
    suspend fun removeSavedMhContact() {
        context.prefsDataStore.edit { it.remove(Keys.MH_CONTACT) }
    }

    suspend fun eraseAllSettings() {
        context.prefsDataStore.edit { it.clear() }
        clearRecord()
    }

    suspend fun updateRecord(transform: (RecordSnapshot) -> RecordSnapshot) {
        context.recordDataStore.edit { p ->
            val snapshot = transform(readRecord(p))
            if (snapshot.startedAtMs == null || snapshot.entries.isEmpty()) {
                p.clear()
            } else {
                p[Keys.RECORD_STARTED_AT] = snapshot.startedAtMs
                p[Keys.RECORD_ENTRIES] = json.encodeToString(snapshot.entries)
            }
        }
    }

    suspend fun clearRecord() {
        context.recordDataStore.edit { it.clear() }
    }
}
