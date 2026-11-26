package com.jklinga.lolprofilewidget.data

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

/** One DataStore file shared by the app, the widget and the worker. */
private val Context.statsStore by preferencesDataStore(name = "stats")

data class Stats(
    val tier: String,
    val rank: String,
    val lp: Int,
    val wins: Int,
    val losses: Int,
    val updatedAt: Long,
) {
    val winRate: Double
        get() = if (wins + losses == 0) 0.0 else wins * 100.0 / (wins + losses)
}

/** A saved Riot account. [stats] is null until fetched, or if the player is unranked. */
data class Profile(
    val puuid: String,
    val gameName: String,
    val tagLine: String,
    val stats: Stats? = null,
    val lastFetched: Long = 0L,
) {
    val riotId: String get() = "$gameName#$tagLine"
}

class StatsRepository(private val context: Context) {

    private object Keys {
        val PROFILES = stringPreferencesKey("profiles")       // JSON array of Profile
        val SELECTED = stringPreferencesKey("selected_puuid") // profile shown on the widget
    }

    /** All saved profiles, in the order they were added. */
    val profiles: Flow<List<Profile>> = context.statsStore.data.map { readProfiles(it) }

    /** puuid of the profile the widget shows (falls back to the first profile). */
    val selectedPuuid: Flow<String?> = context.statsStore.data.map { p ->
        val list = readProfiles(p)
        p[Keys.SELECTED]?.takeIf { sel -> list.any { it.puuid == sel } } ?: list.firstOrNull()?.puuid
    }

    /** The profile the widget shows, or null if there are none. */
    val selectedProfile: Flow<Profile?> = context.statsStore.data.map { p ->
        val list = readProfiles(p)
        list.firstOrNull { it.puuid == p[Keys.SELECTED] } ?: list.firstOrNull()
    }

    /**
     * Looks up the Riot ID, fetches its Solo/Duo stats and saves it.
     * Re-adding an existing account just updates it. Throws on network/API errors.
     */
    suspend fun addProfile(gameName: String, tagLine: String): Profile {
        val account = getAccount(gameName, tagLine, API_KEY)
        val stats = getSoloStats(account.puuid, API_KEY)
        val profile = Profile(
            puuid = account.puuid,
            gameName = account.gameName,
            tagLine = account.tagLine,
            stats = stats,
            lastFetched = System.currentTimeMillis(),
        )
        upsert(profile)
        return profile
    }

    suspend fun removeProfile(puuid: String) {
        context.statsStore.edit { p ->
            writeProfiles(p, readProfiles(p).filterNot { it.puuid == puuid })
            if (p[Keys.SELECTED] == puuid) p.remove(Keys.SELECTED)
        }
    }

    suspend fun selectProfile(puuid: String) {
        context.statsStore.edit { p -> p[Keys.SELECTED] = puuid }
    }

    /** Re-fetches stats for every saved profile. Throws if every fetch failed. */
    suspend fun refreshAll() {
        val list = profiles.first()
        var lastError: Exception? = null
        var anySuccess = false
        for (profile in list) {
            try {
                val stats = getSoloStats(profile.puuid, API_KEY)
                upsert(profile.copy(stats = stats, lastFetched = System.currentTimeMillis()))
                anySuccess = true
            } catch (e: Exception) {
                Log.w(TAG, "Refresh failed for ${profile.riotId}", e)
                lastError = e
            }
        }
        if (!anySuccess && lastError != null) throw lastError
    }

    /** Insert or replace by puuid, keeping the original position in the list. */
    private suspend fun upsert(profile: Profile) {
        context.statsStore.edit { p ->
            val list = readProfiles(p)
            val i = list.indexOfFirst { it.puuid == profile.puuid }
            writeProfiles(p, if (i >= 0) list.toMutableList().also { it[i] = profile } else list + profile)
        }
    }

    // ---- JSON (de)serialization ----

    private fun readProfiles(p: Preferences): List<Profile> {
        val raw = p[Keys.PROFILES] ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { profileFromJson(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            Log.e(TAG, "Corrupt profile data, ignoring", e)
            emptyList()
        }
    }

    private fun writeProfiles(p: MutablePreferences, list: List<Profile>) {
        p[Keys.PROFILES] = JSONArray().apply { list.forEach { put(profileToJson(it)) } }.toString()
    }

    private fun profileToJson(pr: Profile) = JSONObject().apply {
        put("puuid", pr.puuid)
        put("gameName", pr.gameName)
        put("tagLine", pr.tagLine)
        put("lastFetched", pr.lastFetched)
        pr.stats?.let { s ->
            put("stats", JSONObject().apply {
                put("tier", s.tier)
                put("rank", s.rank)
                put("lp", s.lp)
                put("wins", s.wins)
                put("losses", s.losses)
                put("updatedAt", s.updatedAt)
            })
        }
    }

    private fun profileFromJson(o: JSONObject) = Profile(
        puuid = o.getString("puuid"),
        gameName = o.getString("gameName"),
        tagLine = o.getString("tagLine"),
        lastFetched = o.optLong("lastFetched", 0L),
        stats = o.optJSONObject("stats")?.let { s ->
            Stats(
                tier = s.getString("tier"),
                rank = s.getString("rank"),
                lp = s.getInt("lp"),
                wins = s.getInt("wins"),
                losses = s.getInt("losses"),
                updatedAt = s.getLong("updatedAt"),
            )
        },
    )

    private companion object {
        const val TAG = "StatsRepository"
    }
}
