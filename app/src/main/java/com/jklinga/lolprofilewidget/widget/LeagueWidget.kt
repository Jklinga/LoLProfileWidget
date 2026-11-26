package com.jklinga.lolprofilewidget.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.jklinga.lolprofilewidget.data.Profile
import com.jklinga.lolprofilewidget.data.StatsRepository
import java.text.DateFormat
import java.util.Date
import java.util.Locale

// NOTE: In this file, only use androidx.glance.* UI imports.
// androidx.compose.foundation / material3 composables do NOT work in widgets.
// (dp, sp and runtime things like collectAsState are fine.)

class LeagueWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = StatsRepository(context)

        provideContent {
            // Collect the Flow so the widget recomposes whenever new data is saved.
            val profile by repo.selectedProfile.collectAsState(initial = null)

            GlanceTheme {
                WidgetContent(profile)
            }
        }
    }
}

@Composable
private fun WidgetContent(profile: Profile?) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp)
            .padding(12.dp)
            .clickable(actionRunCallback<RefreshAction>()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val stats = profile?.stats
        if (profile != null) {
            Text(
                profile.riotId,
                style = TextStyle(fontSize = 11.sp, color = GlanceTheme.colors.onSurfaceVariant),
            )
        }
        if (stats == null) {
            Text(
                when {
                    profile == null -> "No profile"
                    profile.lastFetched > 0 -> "Unranked"
                    else -> "No data yet"
                },
                style = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = GlanceTheme.colors.onSurface,
                ),
            )
            Text(
                if (profile == null) "Add one in the app" else "Tap to refresh",
                style = TextStyle(fontSize = 12.sp, color = GlanceTheme.colors.onSurfaceVariant),
            )
        } else {
            val tier = stats.tier.lowercase().replaceFirstChar { it.uppercase() }
            val wr = String.format(Locale.US, "%.1f", stats.winRate)
            val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(stats.updatedAt))

            Text(
                "$tier ${stats.rank} · ${stats.lp} LP",
                style = TextStyle(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = GlanceTheme.colors.onSurface,
                ),
            )
            Spacer(GlanceModifier.height(2.dp))
            Text(
                "WR $wr%  ·  ${stats.wins}W ${stats.losses}L",
                style = TextStyle(fontSize = 13.sp, color = GlanceTheme.colors.onSurface),
            )
            Spacer(GlanceModifier.height(2.dp))
            Text(
                "Updated $time",
                style = TextStyle(fontSize = 11.sp, color = GlanceTheme.colors.onSurfaceVariant),
            )
        }
    }
}
