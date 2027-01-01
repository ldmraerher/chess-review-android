package com.ldmraerher.chessreview.services

import com.ldmraerher.chessreview.chess.ChessGameRecord
import com.ldmraerher.chessreview.chess.ChessMove
import com.ldmraerher.chessreview.chess.ChessPosition
import com.ldmraerher.chessreview.chess.PGNParser
import com.ldmraerher.chessreview.chess.PieceColor
import com.ldmraerher.chessreview.chess.PieceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object ChessComApi {
    private const val USER_AGENT = "ChessReviewAndroid/1.1 (https://github.com/ldmraerher/chess-review-android)"
    private val CHESS_URL_REGEX = Regex("""https?://(?:www\.|m\.|link\.)?chess\.com/[^\s<>"]+""", RegexOption.IGNORE_CASE)

    fun extractChessComGameURL(text: String): String? {
        val m = CHESS_URL_REGEX.find(text) ?: return null
        return m.value.trimEnd('.', ',', ';', ':', '!', '?', ')')
    }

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

    private fun resolveRedirectUrl(rawUrl: String): String {
        return runCatching {
            val conn = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                requestMethod = "GET"
                connectTimeout = 12000
                readTimeout = 12000
                setRequestProperty("User-Agent", USER_AGENT)
            }
            conn.responseCode
            val resolved = conn.url?.toString() ?: rawUrl
            conn.disconnect()
            resolved
        }.getOrDefault(rawUrl)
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

    suspend fun fetchGameFromSharedText(
        rawText: String,
        usernameFallback: String = "",
        isTR: Boolean = true
    ): ChessGameRecord = withContext(Dispatchers.IO) {
        var urlStr = extractChessComGameURL(rawText) ?: throw IllegalStateException("NO_GAMES")
        if (urlStr.contains("link.chess.com", ignoreCase = true)) {
            urlStr = resolveRedirectUrl(urlStr)
        }

        val uri = URL(urlStr)
        val path = uri.path ?: ""
        val parsed = extractKindAndId(path) ?: throw IllegalStateException("NO_GAMES")
        val kinds = if (parsed.third) listOf(parsed.first)
        else listOf(parsed.first, if (parsed.first == "live") "daily" else "live")

        for (k in kinds) {
            val cbRaw = runCatching { fetchJsonString("https://www.chess.com/callback/$k/game/${parsed.second}") }.getOrNull()
                ?: continue
            val root = runCatching { JSONObject(cbRaw) }.getOrNull() ?: continue
            val gameObj = root.optJSONObject("game") ?: continue
            val rec = buildFromCallback(gameObj, root, k, parsed.second, isTR)
            if (rec != null) return@withContext rec
        }

        val candidates = mutableListOf<String>()
        val trimmed = usernameFallback.trim()
        if (trimmed.isNotEmpty()) candidates.add(trimmed)
        uri.query?.split("&")?.forEach { pair ->
            val kv = pair.split("=", limit = 2)
            if (kv.size == 2 && (kv[0].equals("username", true) || kv[0].equals("player", true))) {
                candidates.add(kv[1])
            }
        }
        val vsMatch = Regex("""([A-Za-z0-9_-]{2,})\s+vs\.?\s+([A-Za-z0-9_-]{2,})""", RegexOption.IGNORE_CASE).find(rawText)
        if (vsMatch != null) {
            candidates.add(vsMatch.groupValues[1])
            candidates.add(vsMatch.groupValues[2])
        }

        for (cand in candidates.distinct()) {
            val games = runCatching { fetchRecentGames(cand, limit = 40, isTR = isTR) }.getOrNull() ?: continue
            val match = games.firstOrNull { it.id.contains(parsed.second) || it.pgn.contains(parsed.second) }
            if (match != null) return@withContext match
        }

        throw IllegalStateException("NO_GAMES")
    }

    private fun extractKindAndId(path: String): Triple<String, String, Boolean>? {
        val patterns = listOf(
            Regex("""/(live|daily)/game/([a-zA-Z0-9-]+)""", RegexOption.IGNORE_CASE),
            Regex("""/game/(live|daily)/([a-zA-Z0-9-]+)""", RegexOption.IGNORE_CASE),
            Regex("""/analysis/game/(live|daily)/([a-zA-Z0-9-]+)""", RegexOption.IGNORE_CASE)
        )
        for (rx in patterns) {
            val m = rx.find(path)
            if (m != null) {
                return Triple(m.groupValues[1].lowercase(), m.groupValues[2], true)
            }
        }
        val generic = Regex("""/game/([a-zA-Z0-9-]+)""", RegexOption.IGNORE_CASE).find(path)
        if (generic != null) {
            return Triple("live", generic.groupValues[1], false)
        }
        return null
    }

    private fun buildFromCallback(
        gameObj: JSONObject,
        root: JSONObject,
        kind: String,
        originalId: String,
        isTR: Boolean
    ): ChessGameRecord? {
        val headers = gameObj.optJSONObject("pgnHeaders") ?: JSONObject()
        val players = root.optJSONObject("players")
        val topP = players?.optJSONObject("top")
        val botP = players?.optJSONObject("bottom")

        var whiteName = headers.optString("White", "")
        var blackName = headers.optString("Black", "")
        var whiteElo: Int? = headers.optInt("WhiteElo", -1).takeIf { it > 0 }
        var blackElo: Int? = headers.optInt("BlackElo", -1).takeIf { it > 0 }

        for (p in listOfNotNull(topP, botP)) {
            val c = p.optString("color", "").lowercase()
            val uname = p.optString("username", "")
            val rating = p.optInt("rating", -1).takeIf { it > 0 }
            if (c == "white") {
                if (whiteName.isEmpty()) whiteName = uname
                if (whiteElo == null) whiteElo = rating
            } else if (c == "black") {
                if (blackName.isEmpty()) blackName = uname
                if (blackElo == null) blackElo = rating
            }
        }

        val numId = if (gameObj.has("id")) gameObj.optString("id", originalId) else originalId
        val uuidStr = gameObj.optString("uuid", "")
        val dateStr = headers.optString("Date", "")
        val dateParts = dateStr.split(".")

        if (dateParts.size >= 2) {
            val yyyy = dateParts[0]
            val mm = dateParts[1]
            for (cand in listOf(whiteName, blackName)) {
                if (cand.isBlank()) continue
                val monthRaw = runCatching {
                    fetchJsonString("https://api.chess.com/pub/player/${cand.lowercase()}/games/$yyyy/$mm")
                }.getOrNull() ?: continue
                val arr = JSONObject(monthRaw).optJSONArray("games") ?: continue
                for (i in arr.length() - 1 downTo 0) {
                    val g = arr.getJSONObject(i)
                    val u = g.optString("url", "")
                    val pgn = g.optString("pgn", "")
                    val matched = u.contains(numId) || u.contains(originalId) ||
                        (uuidStr.isNotEmpty() && (pgn.contains(uuidStr) || u.contains(uuidStr)))
                    if (matched && pgn.isNotBlank()) {
                        val tc = g.optString("time_class", kind)
                        val tCtrl = g.optString("time_control", kind)
                        val endMs = g.optLong("end_time", System.currentTimeMillis() / 1000L) * 1000L
                        val wObj = g.optJSONObject("white")
                        val bObj = g.optJSONObject("black")
                        val rec = PGNParser.makeRecord(pgn, sourceURL = u, timeClass = tc, endTimeEpochMs = endMs, id = u, isTR = isTR)
                        if (rec != null) {
                            return rec.copy(
                                whiteName = wObj?.optString("username", rec.whiteName) ?: rec.whiteName,
                                blackName = bObj?.optString("username", rec.blackName) ?: rec.blackName,
                                whiteRating = if (wObj != null && wObj.has("rating")) wObj.getInt("rating") else rec.whiteRating,
                                blackRating = if (bObj != null && bObj.has("rating")) bObj.getInt("rating") else rec.blackRating,
                                timeControl = tCtrl
                            )
                        }
                    }
                }
            }
        }

        val moveList = gameObj.optString("moveList", "")
        if (moveList.isBlank()) return null
        val setup = gameObj.optString("initialSetup", "").trim()
        val effectiveFEN = when {
            setup.isNotEmpty() -> setup
            headers.has("FEN") -> headers.optString("FEN", ChessPosition.START_FEN)
            else -> ChessPosition.START_FEN
        }
        val movesText = decodeTcnToSanMoves(moveList, effectiveFEN) ?: return null
        val resultStr = headers.optString("Result", "*")
        val tcRaw = headers.optString("TimeControl", gameObj.optString("timeControl", kind))
        val typeName = gameObj.optString("typeName", kind).lowercase()
        val timeClass = when {
            typeName.contains("bullet") || typeName.contains("lightning") -> "bullet"
            typeName.contains("blitz") -> "blitz"
            typeName.contains("rapid") -> "rapid"
            typeName.contains("daily") -> "daily"
            else -> kind
        }
        val endMs = gameObj.optLong("endTime", System.currentTimeMillis() / 1000L) * 1000L
        val canonicalURL = "https://www.chess.com/game/$kind/$numId"

        val pgn = buildString {
            appendLine("[Event \"${headers.optString("Event", "Chess.com Game")}\"]")
            appendLine("[Site \"Chess.com\"]")
            appendLine("[Date \"${headers.optString("Date", "")}\"]")
            appendLine("[White \"${whiteName.ifBlank { "White" }}\"]")
            appendLine("[Black \"${blackName.ifBlank { "Black" }}\"]")
            appendLine("[Result \"$resultStr\"]")
            if (whiteElo != null) appendLine("[WhiteElo \"$whiteElo\"]")
            if (blackElo != null) appendLine("[BlackElo \"$blackElo\"]")
            if (effectiveFEN != ChessPosition.START_FEN) {
                appendLine("[SetUp \"1\"]")
                appendLine("[FEN \"$effectiveFEN\"]")
            }
            appendLine()
            append("$movesText $resultStr")
        }

        return PGNParser.makeRecord(
            pgn = pgn,
            sourceURL = canonicalURL,
            timeClass = timeClass,
            endTimeEpochMs = endMs,
            id = canonicalURL,
            isTR = isTR
        )?.copy(timeControl = tcRaw)
    }

    fun decodeTcnToSanMoves(tcn: String, startFEN: String = ChessPosition.START_FEN): String? {
        val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!?{~}(^)[_]@#\$,./&-*++="
        val promos = charArrayOf('q', 'n', 'r', 'b', 'k', 'p')
        if (tcn.length < 2) return null

        var pos = ChessPosition(startFEN)
        val tokens = mutableListOf<String>()
        var i = 0
        while (i + 1 < tcn.length) {
            val c1 = alphabet.indexOf(tcn[i])
            var c2 = alphabet.indexOf(tcn[i + 1])
            if (c1 < 0 || c2 < 0) return null
            i += 2

            var promoChar: Char? = null
            if (c2 > 63) {
                val promoIdx = (c2 - 64) / 3
                if (promoIdx in promos.indices) promoChar = promos[promoIdx]
                val offset = ((c2 - 1) % 3) - 1
                val dir = if (c1 < 16) -8 else 8
                c2 = c1 + dir + offset
            }
            if (c1 !in 0..63 || c2 !in 0..63) return null
            val uci = ChessMove.squareName(c1) + ChessMove.squareName(c2) + (promoChar?.toString() ?: "")
            val applied = pos.applying(uci) ?: return null
            val san = pos.san(applied.second)
            if (pos.sideToMove == PieceColor.WHITE) {
                tokens.add("${pos.fullmoveNumber}. $san")
            } else if (tokens.isEmpty()) {
                tokens.add("${pos.fullmoveNumber}... $san")
            } else {
                tokens.add(san)
            }
            pos = applied.first
        }
        return if (tokens.isEmpty()) null else tokens.joinToString(" ")
    }
}
