package com.example.leaguewidget.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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

class StatsRepository(private val context: Context) {

    private object Keys {
        val TIER = stringPreferencesKey("tier")
        val RANK = stringPreferencesKey("rank")
        val LP = intPreferencesKey("lp")
        val WINS = intPreferencesKey("wins")
        val LOSSES = intPreferencesKey("losses")
        val UPDATED = longPreferencesKey("updated")
    }

    /** Emits the latest saved stats, or null if nothing has been fetched yet. */
    val stats: Flow<Stats?> = context.statsStore.data.map { p ->
        val tier = p[Keys.TIER] ?: return@map null
        Stats(
            tier = tier,
            rank = p[Keys.RANK] ?: "",
            lp = p[Keys.LP] ?: 0,
            wins = p[Keys.WINS] ?: 0,
            losses = p[Keys.LOSSES] ?: 0,
            updatedAt = p[Keys.UPDATED] ?: 0L,
        )
    }

    suspend fun save(s: Stats) {
        context.statsStore.edit { p ->
            p[Keys.TIER] = s.tier
            p[Keys.RANK] = s.rank
            p[Keys.LP] = s.lp
            p[Keys.WINS] = s.wins
            p[Keys.LOSSES] = s.losses
            p[Keys.UPDATED] = s.updatedAt
        }
    }

    /**
     * Fetch fresh stats and save them.
     *
     * TODO (milestone 5): replace the fake data with a real call to the Riot API
     *  (or your Cloudflare Worker). For now it makes up numbers so you can see
     *  tap-to-refresh working on the widget.
     */
    suspend fun refresh() {
        save(
            Stats(
                tier = "GOLD",
                rank = "II",
                lp = (0..99).random(),
                wins = (100..130).random(),
                losses = (90..120).random(),
                updatedAt = System.currentTimeMillis(),
            )
        )
    }
}
