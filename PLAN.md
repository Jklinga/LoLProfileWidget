# LeagueWidget – Implementation Plan

An Android home-screen widget that shows my League of Legends ranked win rate (plus rank/LP).

## Goal (MVP)

Widget displays:
- Solo/Duo rank (e.g. `Gold II · 45 LP`)
- Win rate (e.g. `WR 53.2%`) and `W/L` (e.g. `112W 98L`)
- Last updated time

Refreshes automatically every ~30 min, plus tap-to-refresh.

---

## 1. Riot API setup

1. Log in at https://developer.riotgames.com
2. Use the **development key** for prototyping (it expires every 24h).
3. Register the app and apply for a **Personal API Key** (one that doesn't expire daily, for personal projects).
4. Write down:
   - Riot ID: `gameName#tagLine`
   - Regional route: `europe` / `americas` / `asia`
   - Platform route: `euw1` / `eun1` / `na1` / …

## 2. API calls

| Step | Endpoint | Host | Result |
|---|---|---|---|
| 1 (once) | `GET /riot/account/v1/accounts/by-riot-id/{gameName}/{tagLine}` | `{region}.api.riotgames.com` | `puuid` |
| 2 (each refresh) | `GET /lol/league/v4/entries/by-puuid/{puuid}` | `{platform}.api.riotgames.com` | ranked entries |

Auth header: `X-Riot-Token: <API_KEY>`

From the entry where `queueType == "RANKED_SOLO_5x5"`:
- `tier`, `rank`, `leaguePoints`, `wins`, `losses`
- `winRate = wins / (wins + losses) * 100`

Handle: an empty list (unranked), 403 (bad/expired key), 429 (rate limited, back off).

## 3. Architecture

**Recommended: small backend + native widget**

```
[Android widget] --(every 30 min)--> [Cloudflare Worker] --(API key)--> [Riot API]
                  <-- { tier, rank, lp, wins, losses, wr, updatedAt }
```

- The **Worker** holds the API key as a secret, calls Riot, and returns small JSON. Optionally it caches results for ~10 min.
- The **widget** only fetches that one URL. The key never sits on the phone.

*Simpler option:* skip the backend and call Riot directly from the app with the key in `local.properties`. That's fine because only I will ever install this app.

## 4. Backend (Cloudflare Worker) – optional

1. `npm create cloudflare@latest league-widget-api`
2. `wrangler secret put RIOT_API_KEY`
3. Store `PUUID`, `PLATFORM` as env vars in `wrangler.toml`
4. Handler: fetch League-V4 → pick the Solo/Duo entry → return JSON
5. `wrangler deploy` → gives `https://league-widget-api.<you>.workers.dev`
6. (Optional) require a simple shared token in a query param/header

## 5. Android app

**Stack:** Kotlin, Jetpack **Glance** (Compose-style widgets), **WorkManager**, **Ktor** or **Retrofit** + kotlinx.serialization, **DataStore** for caching.

**Project setup**
- Android Studio → New Project → Empty Activity (Compose), minSdk 26
- Dependencies: `androidx.glance:glance-appwidget`, `androidx.work:work-runtime-ktx`, networking + serialization, `androidx.datastore:datastore-preferences`

**Components**
| File | Purpose |
|---|---|
| `data/StatsApi.kt` | Fetches JSON (Worker URL or Riot directly) |
| `data/StatsRepository.kt` | Fetch + save to DataStore, compute WR |
| `widget/LeagueWidget.kt` | `GlanceAppWidget` UI: rank, WR, W/L, updated time |
| `widget/LeagueWidgetReceiver.kt` | `GlanceAppWidgetReceiver` |
| `work/RefreshWorker.kt` | `CoroutineWorker`: fetch → save → `LeagueWidget().updateAll()` |
| `MainActivity.kt` | Simple settings screen: Riot ID / region input, "Refresh now" |
| `res/xml/league_widget_info.xml` | Widget size (e.g. 2x1 / 3x2), preview, resize mode |

**Refresh logic**
- `PeriodicWorkRequest` every 30 min (the minimum is 15), with a network-connected constraint
- Enqueue it in `onEnabled` of the receiver / app start, using `ExistingPeriodicWorkPolicy.KEEP`
- Tapping the widget triggers an `actionRunCallback` → one-time refresh

**UI states:** loading · data · unranked · error (show the cached data + a "!" marker)

## 6. Milestones

1. [ ] Get dev key, test both endpoints with curl/Postman
2. [ ] (Optional) Deploy the Worker returning the JSON
3. [ ] Android project + networking: log stats from `MainActivity`
4. [ ] Glance widget showing hardcoded data
5. [ ] Wire repository + DataStore into the widget
6. [ ] WorkManager periodic refresh + tap-to-refresh
7. [ ] Error/unranked states, polish styling (rank emblem colors)
8. [ ] Apply for the Personal API key and swap it in

## 7. Nice-to-haves (later)

- Flex queue toggle
- Last 10 games W/L streak (Match-V5: `/lol/match/v5/matches/by-puuid/{puuid}/ids`)
- Rank emblem images (Data Dragon / Community Dragon)
- LP change since yesterday
- Multiple accounts

## Testing endpoints quickly

```bash
curl -H "X-Riot-Token: $KEY" \
  "https://europe.api.riotgames.com/riot/account/v1/accounts/by-riot-id/NAME/TAG"

curl -H "X-Riot-Token: $KEY" \
  "https://euw1.api.riotgames.com/lol/league/v4/entries/by-puuid/PUUID"
```
