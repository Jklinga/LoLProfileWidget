package com.jklinga.lolprofilewidget.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.jklinga.lolprofilewidget.work.RefreshWorker

/** Registered in AndroidManifest.xml. The launcher sends widget events here. */
class LeagueWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = LeagueWidget()

    /** First instance of the widget placed on the home screen. */
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        RefreshWorker.schedulePeriodic(context)
        RefreshWorker.refreshNow(context)
    }

    /** Last instance of the widget removed. */
    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        RefreshWorker.cancelPeriodic(context)
    }
}
