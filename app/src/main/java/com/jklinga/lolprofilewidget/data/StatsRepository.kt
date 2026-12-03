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
import java.time.LocalDate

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

    /**
     * Position on the whole ladder in LP, so promotions/demotions count correctly
     * (Gold II 90 LP -> Gold I 10 LP is +20). Each division is 100 LP; Master and
     * above share one base because their LP just keeps counting up.
     */
    val ladderLp: Int
        get() {
            val t = TIERS.indexOf(tier.uppercase())
            if (t < 0) return 4 * 7 * 100 + lp // MASTER / GRANDMASTER / CHALLENGER
            val d = DIVISIONS.indexOf(rank.uppercase()).coerceAtLeast(0)
            return (t * 4 + d) * 100 + lp
        }

    private companion object {
        val TIERS = listOf("IRON", "BRONZE", "SILVER", "GOLD", "PLATINUM", "EMERALD", "DIAMOND")
        val DIVISIONS = listOf("IV", "III", "II", "I")
    }
}

/** Today's date as yyyy-MM-dd in the phone's time zone. */
fun today(): String = LocalDate.now().toString()

/** A saved Riot account. [stats] is null until fetched, or if the player is unranked. */
data class Profile(
    val puuid: String,
    val gameName: String,
    val tagLine: String,
    val stats: Stats? = null,
    val lastFetched: Long = 0L,
    /** Day ([today] format) that [dayStartLadderLp] belongs to. */
    val dayStartDate: String? = null,
    /** [Stats.ladderLp] at the first fetch of [dayStartDate]. */
    val dayStartLadderLp: Int? = null,
) {
    val riotId: String get() = "$gameName#$tagLine"

    /** LP gained (+) or lost (-) today, or null if unranked. Starts at 0 each day. */
    fun lpChangeToday(day: String = today()): Int? {
        val s = stats ?: return null
        if (dayStartDate != day || dayStartLadderLp == null) return 0
        return s.ladderLp - dayStartLadderLp
    }

    /** Copy with new stats, resetting the daily baseline if it is from another day. */
    fun withStats(newStats: Stats?, day: String = today()): Profile {
        val keepBaseline = dayStartDate == day && dayStartLadderLp != null
        return copy(
            stats = newStats,
            lastFetched = System.currentTimeMillis(),
            dayStartDate = if (newStats == null) null else day,
            dayStartLadderLp = when {
                newStats == null -> null
                keepBaseline -> dayStartLadderLp
                else -> newStats.ladderLp
            },
        )
    }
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
        // Re-adding an existing account keeps today's LP baseline.
        val existing = profiles.first().firstOrNull { it.puuid == account.puuid }
        val profile = (existing ?: Profile(account.puuid, account.gameName, account.tagLine))
            .copy(gameName = account.gameName, tagLine = account.tagLine)
            .withStats(stats)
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
                upsert(profile.withStats(stats))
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
        pr.dayStartDate?.let { put("dayStartDate", it) }
        pr.dayStartLadderLp?.let { put("dayStartLadderLp", it) }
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
        dayStartDate = o.optString("dayStartDate").ifEmpty { null },
        dayStartLadderLp = if (o.has("dayStartLadderLp")) o.getInt("dayStartLadderLp") else null,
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
