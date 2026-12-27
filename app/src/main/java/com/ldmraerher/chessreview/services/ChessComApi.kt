package com.ldmraerher.chessreview.services

import com.ldmraerher.chessreview.chess.ChessGameRecord
import com.ldmraerher.chessreview.chess.PGNParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object ChessComApi {
    private const val USER_AGENT = "ChessReviewAndroid/1.0 (https://github.com/ldmraerher/chess-review-android)"

    private fun fetchJsonString(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 20000
            useCaches = false
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            if (code == 404) throw IllegalStateException("PLAYER_NOT_FOUND")
            if (code >= 400) throw IllegalStateException("HTTP_$code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    suspend fun fetchRecentGames(username: String, limit: Int = 30, isTR: Boolean = true): List<ChessGameRecord> =
        withContext(Dispatchers.IO) {
            val clean = username.trim().lowercase()
            if (clean.isEmpty()) throw IllegalArgumentException("INVALID_USERNAME")

            val archRaw = fetchJsonString("https://api.chess.com/pub/player/$clean/games/archives")
            val archivesArr = JSONObject(archRaw).optJSONArray("archives")
                ?: throw IllegalStateException("NO_GAMES")
            if (archivesArr.length() == 0) throw IllegalStateException("NO_GAMES")

            val archiveUrls = mutableListOf<String>()
            val start = maxOf(0, archivesArr.length() - 2)
            for (i in archivesArr.length() - 1 downTo start) {
                archiveUrls.add(archivesArr.getString(i))
            }

            val out = mutableListOf<ChessGameRecord>()
            for (url in archiveUrls) {
                val monthRaw = runCatching { fetchJsonString(url) }.getOrNull() ?: continue
                val gamesArr = JSONObject(monthRaw).optJSONArray("games") ?: continue
                for (i in gamesArr.length() - 1 downTo 0) {
                    val g = gamesArr.getJSONObject(i)
                    if (g.optString("rules", "chess") != "chess") continue
                    val pgn = g.optString("pgn", "")
                    if (pgn.isBlank()) continue
                    val gameUrl = g.optString("url", "")
                    val timeClass = g.optString("time_class", "live")
                    val timeControl = g.optString("time_control", "-")
                    val endSec = g.optLong("end_time", System.currentTimeMillis() / 1000L)
                    val wObj = g.optJSONObject("white")
                    val bObj = g.optJSONObject("black")

                    val rec = PGNParser.makeRecord(
                        pgn = pgn,
                        sourceURL = gameUrl,
                        timeClass = timeClass,
                        endTimeEpochMs = endSec * 1000L,
                        id = gameUrl,
                        isTR = isTR
                    ) ?: continue

                    out.add(
                        rec.copy(
                            whiteName = wObj?.optString("username", rec.whiteName) ?: rec.whiteName,
                            blackName = bObj?.optString("username", rec.blackName) ?: rec.blackName,
                            whiteRating = if (wObj != null && wObj.has("rating")) wObj.getInt("rating") else rec.whiteRating,
                            blackRating = if (bObj != null && bObj.has("rating")) bObj.getInt("rating") else rec.blackRating,
                            timeControl = timeControl
                        )
                    )
                    if (out.size >= limit) break
                }
                if (out.size >= limit) break
            }

            if (out.isEmpty()) throw IllegalStateException("NO_GAMES")
            out
        }
}
