package com.jklinga.lolprofilewidget

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.glance.appwidget.updateAll
import com.jklinga.lolprofilewidget.data.Profile
import com.jklinga.lolprofilewidget.data.StatsRepository
import com.jklinga.lolprofilewidget.widget.LeagueWidget
import com.jklinga.lolprofilewidget.work.RefreshWorker
import java.util.Locale
import kotlinx.coroutines.launch

/** Regular Compose screen (not the widget): manage profiles, pick which one the widget shows. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Scaffold { padding ->
                    val repo = remember { StatsRepository(applicationContext) }
                    val profiles by repo.profiles.collectAsState(initial = emptyList())
                    val selected by repo.selectedPuuid.collectAsState(initial = null)
                    val scope = rememberCoroutineScope()

                    var gameName by rememberSaveable { mutableStateOf("") }
                    var tagLine by rememberSaveable { mutableStateOf("") }
                    var busy by remember { mutableStateOf(false) }
                    var message by remember { mutableStateOf<String?>(null) }

                    // Persisted data changed -> redraw the home-screen widget(s) too.
                    suspend fun updateWidget() = LeagueWidget().updateAll(applicationContext)

                    Column(
                        modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("LeagueWidget", style = MaterialTheme.typography.headlineMedium)

                        Text("Add a profile:", style = MaterialTheme.typography.headlineSmall)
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
                            enabled = !busy && gameName.isNotBlank() && tagLine.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    busy = true
                                    message = try {
                                        val p = repo.addProfile(
                                            Uri.encode(gameName.trim()),
                                            Uri.encode(tagLine.trim()),
                                        )
                                        gameName = ""
                                        tagLine = ""
                                        updateWidget()
                                        "Added ${p.riotId}"
                                    } catch (e: Exception) {
                                        "Error: ${e.message}"
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                        ) {
                            Text(if (busy) "Adding…" else "Add profile")
                        }
                        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Profiles",
                                style = MaterialTheme.typography.headlineSmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                enabled = profiles.isNotEmpty(),
                                onClick = { RefreshWorker.refreshNow(applicationContext) },
                            ) { Text("Refresh all") }
                        }

                        if (profiles.isEmpty()) {
                            Text("No profiles yet", style = MaterialTheme.typography.bodyMedium)
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(profiles, key = { it.puuid }) { profile ->
                                ProfileCard(
                                    profile = profile,
                                    isSelected = profile.puuid == selected,
                                    onSelect = {
                                        scope.launch {
                                            repo.selectProfile(profile.puuid)
                                            updateWidget()
                                        }
                                    },
                                    onRemove = {
                                        scope.launch {
                                            repo.removeProfile(profile.puuid)
                                            updateWidget()
                                        }
                                    },
                                )
                            }
                        }

                        Text(
                            "Tap a profile to show it on the widget. Add the widget: " +
                                "long-press your home screen → Widgets → LeagueWidget.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(
    profile: Profile,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect),
        colors = if (isSelected) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = isSelected, onClick = onSelect)
            Column(modifier = Modifier.weight(1f)) {
                Text(profile.riotId, style = MaterialTheme.typography.titleMedium)
                val s = profile.stats
                Text(
                    when {
                        s != null -> {
                            val wr = String.format(Locale.US, "%.1f", s.winRate)
                            "${s.tier} ${s.rank} · ${s.lp} LP\nWR $wr% · ${s.wins}W ${s.losses}L"
                        }
                        profile.lastFetched > 0 -> "Unranked (Solo/Duo)"
                        else -> "No data yet"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            TextButton(onClick = onRemove) { Text("Remove") }
        }
    }
}
