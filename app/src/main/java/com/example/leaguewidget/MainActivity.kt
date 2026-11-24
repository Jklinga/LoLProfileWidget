package com.example.leaguewidget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.leaguewidget.data.StatsRepository
import com.example.leaguewidget.work.RefreshWorker
import java.util.Locale

/** Regular Compose screen (not the widget). Later: settings for Riot ID / region. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Scaffold { padding ->
                    val repo = remember { StatsRepository(applicationContext) }
                    val stats by repo.stats.collectAsState(initial = null)

                    Column(
                        modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("LeagueWidget", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            stats?.let {
                                val wr = String.format(Locale.US, "%.1f", it.winRate)
                                "${it.tier} ${it.rank} · ${it.lp} LP\nWR $wr% · ${it.wins}W ${it.losses}L"
                            } ?: "No data yet"
                        )
                        Button(onClick = { RefreshWorker.refreshNow(applicationContext) }) {
                            Text("Refresh now")
                        }
                        Button(
                            onClick = {

                            }
                        ){

                        }
                        Text(
                            "Add the widget: long-press your home screen → Widgets → LeagueWidget.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}
