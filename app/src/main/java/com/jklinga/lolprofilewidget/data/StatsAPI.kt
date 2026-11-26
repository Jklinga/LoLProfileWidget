package com.jklinga.lolprofilewidget.data

import android.annotation.SuppressLint
import com.jklinga.lolprofilewidget.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext


// Dev key comes from local.properties (key=...), expires every 24h
val API_KEY: String = BuildConfig.RIOT_API_KEY
// Account puuid "qYHKPfR1xNwItXuo7xs-xVVg6jV0Htxt9FDJTsnYm9iD7Qv2RVmxdrZyR_gkBeMTJw-F-OraGH4r-Q"

/*
https://europe.api.riotgames.com/riot/account/v1/accounts/by-riot-id/
Pummi/FIN?api_key=RGAPI-519d680d-2081-4a0b-b5a1-effa7ea411a3
*/

// puuid -> rank

/*

 GET https://euw1.api.riotgames.com/lol/league/v4/
  entries/by-puuid/qYHKPfR1xNwItXuo7xs-xVVg6jV0Htxt9FDJTsnYm9iD7Qv2RVmxdrZyR_gkBeMTJw-F-OraGH4r-Q

*/

// Generic helper: send a GET request with the key, return the response text
@SuppressLint("SuspiciousIndentation")
suspend fun get(url: String, apiKey: String):
        String = withContext(Dispatchers.IO) {
    val conn = URL(url).openConnection() as
            HttpURLConnection
    conn.setRequestProperty("X-Riot-Token",
        apiKey)
    try {
        val code = conn.responseCode
        // 200 = OK, 403 = bad key, 429 = too many requests
        if (code != 200) error("Riot returned HTTP $code")
                conn.inputStream.bufferedReader().readText()
    } finally {
        conn.disconnect()
    }
}

// Call 1: Riot ID -> account (puuid + properly-cased name/tag)
data class Account(val puuid: String, val gameName: String, val tagLine: String)

suspend fun getAccount(name: String, tag: String, key: String): Account {
    val text = get("https://europe.api.riotgames.com/riot/account/v1/accounts/by-riot-id/$name/$tag", key)
    val o = JSONObject(text)
    return Account(
        puuid = o.getString("puuid"),
        gameName = o.optString("gameName", name),
        tagLine = o.optString("tagLine", tag),
    )
}


// Call 2: get the Solo/Duo entry
suspend fun getSoloStats(puuid: String, key: String): Stats? {
    val text = get("https://euw1.api.riotgames.com/lol/league/v4/entries/by-puuid/$puuid", key)
        val list = JSONArray(text)
    for (i in 0 until list.length()) {
        val e = list.getJSONObject(i)
        if (e.getString("queueType") ==
            "RANKED_SOLO_5x5") {
            return Stats(
                tier = e.getString("tier"),
                rank = e.getString("rank"),
                lp = e.getInt("leaguePoints"),
                wins = e.getInt("wins"),
                losses = e.getInt("losses"),
                updatedAt =
                    System.currentTimeMillis(),
            )
        }
    }
    return null   // empty list or no Solo/Duo entry = unranked
}

