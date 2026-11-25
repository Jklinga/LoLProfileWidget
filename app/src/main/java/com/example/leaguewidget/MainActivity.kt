package com.example.leaguewidget

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.leaguewidget.data.API_KEY
import com.example.leaguewidget.data.StatsRepository
import com.example.leaguewidget.data.getPuuid
import com.example.leaguewidget.work.RefreshWorker
import java.util.Locale
import kotlinx.coroutines.launch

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
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {

                        Text("LeagueWidget", style = MaterialTheme.typography.headlineMedium)

                        var gameName by rememberSaveable { mutableStateOf("") }
                        var tagLine by rememberSaveable { mutableStateOf("") }
                        var puuidResult by remember { mutableStateOf<String?>(null) }
                        val scope = rememberCoroutineScope()

                        Text("Add a profile:",
                            style = MaterialTheme.typography.headlineSmall,)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = gameName,
                                onValueChange = { gameName = it },
                                label = { Text("Name") },
                                singleLine = true,
                                modifier = Modifier.weight(2f),
                            )
                            Text("#", style = MaterialTheme.typography.titleLarge)
                            OutlinedTextField(
                                value = tagLine,
                                onValueChange = { tagLine = it },
                                label = { Text("Tag") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    puuidResult = try {
                                        getPuuid(
                                            Uri.encode(gameName.trim()),
                                            Uri.encode(tagLine.trim()),
                                            API_KEY,
                                        )
                                    } catch (e: Exception) {
                                        "Error: ${e.message}"
                                    }
                                }
                            }
                        ){
                            Text("Add profile")
                        }
                        puuidResult?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        Text(
                            stats?.let {
                                val wr = String.format(Locale.US, "%.1f", it.winRate)
                                "${it.tier} ${it.rank} · ${it.lp} LP\nWR $wr% · ${it.wins}W ${it.losses}L"
                            } ?: "No data yet"
                        )
                        Button(onClick = { RefreshWorker.refreshNow(applicationContext) }) {
                            Text("Refresh now")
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
