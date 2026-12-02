package com.jklinga.lolprofilewidget.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.jklinga.lolprofilewidget.data.StatsRepository
import com.jklinga.lolprofilewidget.work.RefreshWorker
import kotlinx.coroutines.flow.first

/**
 * Runs when the widget is tapped: shows the next saved profile.
 * With zero or one profile there is nothing to cycle to, so it refreshes instead.
 */
class CycleProfileAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val repo = StatsRepository(context)
        val list = repo.profiles.first()
        if (list.size <= 1) {
            RefreshWorker.refreshNow(context)
            return
        }

        val current = list.indexOfFirst { it.puuid == repo.selectedPuuid.first() }
        val next = list[(current + 1) % list.size]
        repo.selectProfile(next.puuid)
        LeagueWidget().updateAll(context)

        // Never fetched (e.g. added while offline): get its stats now.
        if (next.lastFetched == 0L) RefreshWorker.refreshNow(context)
    }
}
