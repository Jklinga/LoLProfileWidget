package com.jklinga.lolprofilewidget.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.jklinga.lolprofilewidget.work.RefreshWorker

/** Runs when the widget's refresh button is tapped. */
class RefreshAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        RefreshWorker.refreshNow(context)
    }
}
