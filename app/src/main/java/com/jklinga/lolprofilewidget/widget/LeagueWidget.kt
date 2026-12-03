package com.jklinga.lolprofilewidget.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.ColorFilter
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.jklinga.lolprofilewidget.R
import com.jklinga.lolprofilewidget.data.Profile
import com.jklinga.lolprofilewidget.data.StatsRepository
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

/** Maps a Riot tier ("GOLD", "MASTER", ...) to its emblem drawable, or null if unknown. */
private fun emblemFor(tier: String): Int? = when (tier.uppercase()) {
    "IRON" -> R.drawable.rank_iron
    "BRONZE" -> R.drawable.rank_bronze
    "SILVER" -> R.drawable.rank_silver
    "GOLD" -> R.drawable.rank_gold
    "PLATINUM" -> R.drawable.rank_platinum
    "EMERALD" -> R.drawable.rank_emerald
    "DIAMOND" -> R.drawable.rank_diamond
    "MASTER" -> R.drawable.rank_master
    "GRANDMASTER" -> R.drawable.rank_grandmaster
    "CHALLENGER" -> R.drawable.rank_challenger
    else -> null
}

@Composable
private fun WidgetContent(profile: Profile?) {
    val stats = profile?.stats
    val emblem = stats?.let { emblemFor(it.tier) }

    // Tapping anywhere cycles profiles; the refresh button has its own click,
    // which takes priority over the background one.
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp)
            .clickable(actionRunCallback<CycleProfileAction>()),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxSize().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (emblem != null) {
                Image(
                    provider = ImageProvider(emblem),
                    contentDescription = stats.tier,
                    contentScale = ContentScale.Fit,
                    modifier = GlanceModifier.size(56.dp),
                )
                Spacer(GlanceModifier.width(10.dp))
            }
            StatsText(profile)
        }
        Box(
            modifier = GlanceModifier.fillMaxSize().padding(4.dp),
            contentAlignment = Alignment.BottomEnd,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_refresh),
                contentDescription = "Refresh",
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant),
                // 32dp tap target with 7dp padding -> 18dp visible icon.
                modifier = GlanceModifier
                    .size(32.dp)
                    .padding(7.dp)
                    .clickable(
                        actionRunCallback<RefreshAction>(),
                        rippleOverride = R.drawable.no_ripple, // no press animation
                    ),
            )
        }
    }
}

@Composable
private fun StatsText(profile: Profile?) {
    Column(verticalAlignment = Alignment.CenterVertically) {
        val stats = profile?.stats
        if (profile != null) {
            Text(
                profile.riotId,
                style = TextStyle(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = GlanceTheme.colors.onSurface,
                ),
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

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "$tier ${stats.rank} · ${stats.lp} LP",
                    style = TextStyle(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = GlanceTheme.colors.onSurface,
                    ),
                )
                LpChangeText(profile.lpChangeToday() ?: 0)
            }
            Spacer(GlanceModifier.height(2.dp))
            Text(
                "WR $wr%  ·  ${stats.wins}W ${stats.losses}L",
                style = TextStyle(fontSize = 13.sp, color = GlanceTheme.colors.onSurface),
            )
        }
    }
}

private val LpGain = ColorProvider(Color(0xFF2EBD59))
private val LpLoss = ColorProvider(Color(0xFFE5484D))

/** Today's LP change: green when up, red when down, neutral at 0. */
@Composable
private fun LpChangeText(change: Int) {
    Text(
        when {
            change > 0 -> "  +$change"
            change < 0 -> "  $change" // already has the minus sign
            else -> "  ±0"
        },
        style = TextStyle(
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = when {
                change > 0 -> LpGain
                change < 0 -> LpLoss
                else -> GlanceTheme.colors.onSurfaceVariant
            },
        ),
    )
}
