package com.ldmraerher.chessreview.chess

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.exp

enum class PieceColor {
    WHITE, BLACK;

    val opposite: PieceColor get() = if (this == WHITE) BLACK else WHITE
}

enum class PieceType(val materialValue: Int, val fenCharUpper: Char, val sanLetter: String, val uciPromoChar: Char) {
    PAWN(1, 'P', "", 'p'),
    KNIGHT(3, 'N', "N", 'n'),
    BISHOP(3, 'B', "B", 'b'),
    ROOK(5, 'R', "R", 'r'),
    QUEEN(9, 'Q', "Q", 'q'),
    KING(0, 'K', "K", 'k');

    companion object {
        fun fromPromoChar(ch: Char): PieceType? = when (ch.lowercaseChar()) {
            'q' -> QUEEN
            'r' -> ROOK
            'b' -> BISHOP
            'n' -> KNIGHT
            else -> null
        }
    }
}

data class ChessPiece(val color: PieceColor, val type: PieceType) {
    val fenChar: Char
        get() = if (color == PieceColor.WHITE) type.fenCharUpper else type.fenCharUpper.lowercaseChar()

    companion object {
        fun fromFenChar(ch: Char): ChessPiece? {
            val color = if (ch.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
            val type = when (ch.uppercaseChar()) {
                'P' -> PieceType.PAWN
                'N' -> PieceType.KNIGHT
                'B' -> PieceType.BISHOP
                'R' -> PieceType.ROOK
                'Q' -> PieceType.QUEEN
                'K' -> PieceType.KING
                else -> return null
            }
            return ChessPiece(color, type)
        }
    }
}

data class ChessMove(val from: Int, val to: Int, val promotion: PieceType? = null) {
    val uci: String
        get() = squareName(from) + squareName(to) + (promotion?.uciPromoChar?.toString() ?: "")

    companion object {
        fun squareName(sq: Int): String {
            val f = ('a'.code + (sq % 8)).toChar()
            val r = ('1'.code + (sq / 8)).toChar()
            return "$f$r"
        }

        fun squareIndex(name: String): Int? {
            if (name.length != 2) return null
            val f = fileIndex(name[0].lowercaseChar()) ?: return null
            val r = rankIndex(name[1]) ?: return null
            return r * 8 + f
        }

        fun fileIndex(c: Char): Int? = if (c in 'a'..'h') c.code - 'a'.code else null
        fun rankIndex(c: Char): Int? = if (c in '1'..'8') c.code - '1'.code else null

        fun fromUci(uci: String): ChessMove? {
            val s = uci.trim().lowercase()
            if (s.length < 4) return null
            val ff = fileIndex(s[0]) ?: return null
            val fr = rankIndex(s[1]) ?: return null
            val tf = fileIndex(s[2]) ?: return null
            val tr = rankIndex(s[3]) ?: return null
            val promo = if (s.length >= 5) PieceType.fromPromoChar(s[4]) else null
            return ChessMove(fr * 8 + ff, tr * 8 + tf, promo)
        }
    }
}

enum class MoveClassification(val badgeText: String, val colorLong: Long) {
    BRILLIANT("!!", 0xFF1BADA6),
    GREAT("!", 0xFF5C8BB0),
    BEST("★", 0xFF96BC4B),
    EXCELLENT("✓", 0xFF96BC4B),
    GOOD("•", 0xFF7FA650),
    BOOK("📖", 0xFFA88B63),
    INACCURACY("?!", 0xFFF7C631),
    MISSED("⊘", 0xFFE86140),
    MISTAKE("?", 0xFFE6912C),
    BLUNDER("??", 0xFFCA3431);

    val color: Color get() = Color(colorLong)

    fun title(isTR: Boolean): String = when (this) {
        BRILLIANT -> if (isTR) "Parlak" else "Brilliant"
        GREAT -> if (isTR) "Harika" else "Great"
        BEST -> if (isTR) "En İyi" else "Best"
        EXCELLENT -> if (isTR) "Mükemmel" else "Excellent"
        GOOD -> if (isTR) "İyi" else "Good"
        BOOK -> if (isTR) "Kitap" else "Book"
        INACCURACY -> if (isTR) "Kusur" else "Inaccuracy"
        MISSED -> if (isTR) "Kaçırılan Fırsat" else "Missed Win"
        MISTAKE -> if (isTR) "Hata" else "Mistake"
        BLUNDER -> if (isTR) "Büyük Hata" else "Blunder"
    }
}

data class EngineEval(val whiteCP: Int, val isMate: Boolean, val mateWhite: Int) {
    val whitePawns: Double get() = whiteCP / 100.0

    fun winProbability(color: PieceColor): Double {
        if (isMate) {
            if (mateWhite == 0) return 50.0
            val whiteWins = mateWhite > 0
            return if (color == PieceColor.WHITE) (if (whiteWins) 100.0 else 0.0) else (if (whiteWins) 0.0 else 100.0)
        }
        val cp = (if (color == PieceColor.WHITE) whiteCP else -whiteCP).toDouble()
        val w = 50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * cp)) - 1.0)
        return w.coerceIn(0.0, 100.0)
    }

    val formattedLabel: String
        get() {
            if (isMate) return if (mateWhite > 0) "M$mateWhite" else "-M${abs(mateWhite)}"
            val p = whitePawns
            if (abs(p) < 0.05) return "0.0"
            return String.format(java.util.Locale.US, "%+.1f", p)
        }

    val barWhiteFraction: Double
        get() {
            if (isMate) return if (mateWhite > 0) 0.97 else 0.03
            return (winProbability(PieceColor.WHITE) / 100.0).coerceIn(0.04, 0.96)
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("cp", whiteCP)
        put("mate", isMate)
        put("mw", mateWhite)
    }

    companion object {
        val START = EngineEval(20, false, 0)
        fun fromJson(o: JSONObject): EngineEval =
            EngineEval(o.optInt("cp", 0), o.optBoolean("mate", false), o.optInt("mw", 0))
    }
}

data class EngineLineInfo(
    val rank: Int,
    val bestMoveUCI: String,
    val pvUCI: List<String>,
    val pvSAN: List<String>,
    val eval: EngineEval
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("rank", rank)
        put("bm", bestMoveUCI)
        put("pvUci", JSONArray(pvUCI))
        put("pvSan", JSONArray(pvSAN))
        put("eval", eval.toJson())
    }

    companion object {
        fun fromJson(o: JSONObject): EngineLineInfo {
            val uciArr = o.optJSONArray("pvUci") ?: JSONArray()
            val sanArr = o.optJSONArray("pvSan") ?: JSONArray()
            return EngineLineInfo(
                rank = o.optInt("rank", 1),
                bestMoveUCI = o.optString("bm", ""),
                pvUCI = List(uciArr.length()) { uciArr.optString(it) },
                pvSAN = List(sanArr.length()) { sanArr.optString(it) },
                eval = EngineEval.fromJson(o.optJSONObject("eval") ?: JSONObject())
            )
        }
    }
}

data class AnalyzedMove(
    val ply: Int,
    val color: PieceColor,
    val moveNumber: Int,
    val san: String,
    val uci: String,
    val fromSquare: Int,
    val toSquare: Int,
    val fenBefore: String,
    val fenAfter: String,
    val clockText: String?,
    val evalBefore: EngineEval,
    val evalAfter: EngineEval,
    val bestMoveUCI: String,
    val bestMoveSAN: String,
    val bestLineUCI: List<String>,
    val bestLineSAN: List<String>,
    val topLines: List<EngineLineInfo>,
    val winPctLoss: Double,
    val accuracy: Double,
    val classification: MoveClassification,
    val comment: String,
    val opponentPlan: String? = null,
    val betterIdea: String? = null,
    val openingName: String?
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("ply", ply)
        put("color", color.name)
        put("mn", moveNumber)
        put("san", san)
        put("uci", uci)
        put("from", fromSquare)
        put("to", toSquare)
        put("fenBefore", fenBefore)
        put("fenAfter", fenAfter)
        if (clockText != null) put("clk", clockText)
        put("evalBefore", evalBefore.toJson())
        put("evalAfter", evalAfter.toJson())
        put("bmUci", bestMoveUCI)
        put("bmSan", bestMoveSAN)
        put("blUci", JSONArray(bestLineUCI))
        put("blSan", JSONArray(bestLineSAN))
        put("top", JSONArray().apply { topLines.forEach { put(it.toJson()) } })
        put("wl", winPctLoss)
        put("acc", accuracy)
        put("cls", classification.name)
        put("cmt", comment)
        if (opponentPlan != null) put("oppPlan", opponentPlan)
        if (betterIdea != null) put("betterIdea", betterIdea)
        if (openingName != null) put("op", openingName)
    }

    companion object {
        fun fromJson(o: JSONObject): AnalyzedMove {
            val blUci = o.optJSONArray("blUci") ?: JSONArray()
            val blSan = o.optJSONArray("blSan") ?: JSONArray()
            val topArr = o.optJSONArray("top") ?: JSONArray()
            return AnalyzedMove(
                ply = o.getInt("ply"),
                color = PieceColor.valueOf(o.getString("color")),
                moveNumber = o.getInt("mn"),
                san = o.getString("san"),
                uci = o.getString("uci"),
                fromSquare = o.getInt("from"),
                toSquare = o.getInt("to"),
                fenBefore = o.getString("fenBefore"),
                fenAfter = o.getString("fenAfter"),
                clockText = if (o.has("clk")) o.getString("clk") else null,
                evalBefore = EngineEval.fromJson(o.getJSONObject("evalBefore")),
                evalAfter = EngineEval.fromJson(o.getJSONObject("evalAfter")),
                bestMoveUCI = o.getString("bmUci"),
                bestMoveSAN = o.getString("bmSan"),
                bestLineUCI = List(blUci.length()) { blUci.optString(it) },
                bestLineSAN = List(blSan.length()) { blSan.optString(it) },
                topLines = List(topArr.length()) { EngineLineInfo.fromJson(topArr.getJSONObject(it)) },
                winPctLoss = o.optDouble("wl", 0.0),
                accuracy = o.optDouble("acc", 100.0),
                classification = MoveClassification.valueOf(o.getString("cls")),
                comment = o.optString("cmt", ""),
                opponentPlan = if (o.has("oppPlan")) o.optString("oppPlan").takeIf { it.isNotBlank() } else null,
                betterIdea = if (o.has("betterIdea")) o.optString("betterIdea").takeIf { it.isNotBlank() } else null,
                openingName = if (o.has("op")) o.getString("op") else null
            )
        }
    }
}

data class SideReviewStats(
    val accuracy: Double,
    val counts: Map<String, Int>
) {
    fun count(cls: MoveClassification): Int = counts[cls.name] ?: 0

    fun toJson(): JSONObject = JSONObject().apply {
        put("acc", accuracy)
        val mapObj = JSONObject()
        counts.forEach { (k, v) -> mapObj.put(k, v) }
        put("counts", mapObj)
    }

    companion object {
        fun fromJson(o: JSONObject): SideReviewStats {
            val map = mutableMapOf<String, Int>()
            val c = o.optJSONObject("counts") ?: JSONObject()
            c.keys().forEach { k -> map[k] = c.optInt(k, 0) }
            return SideReviewStats(o.optDouble("acc", 0.0), map)
        }
    }
}

data class GameReviewReport(
    val depth: Int,
    val whiteStats: SideReviewStats,
    val blackStats: SideReviewStats,
    val analyzedMoves: List<AnalyzedMove>,
    val openingName: String?
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("depth", depth)
        put("w", whiteStats.toJson())
        put("b", blackStats.toJson())
        put("moves", JSONArray().apply { analyzedMoves.forEach { put(it.toJson()) } })
        if (openingName != null) put("op", openingName)
    }

    companion object {
        fun fromJson(o: JSONObject): GameReviewReport {
            val arr = o.optJSONArray("moves") ?: JSONArray()
            return GameReviewReport(
                depth = o.optInt("depth", 14),
                whiteStats = SideReviewStats.fromJson(o.getJSONObject("w")),
                blackStats = SideReviewStats.fromJson(o.getJSONObject("b")),
                analyzedMoves = List(arr.length()) { AnalyzedMove.fromJson(arr.getJSONObject(it)) },
                openingName = if (o.has("op")) o.getString("op") else null
            )
        }
    }
}

data class ChessGameRecord(
    val id: String,
    val sourceURL: String?,
    val whiteName: String,
    val blackName: String,
    val whiteRating: Int?,
    val blackRating: Int?,
    val result: String,
    val timeClass: String,
    val timeControl: String,
    val endTimeEpochMs: Long,
    val initialFEN: String,
    val pgn: String,
    val openingName: String?,
    val ecoCode: String?,
    val review: GameReviewReport? = null
) {
    fun perspectiveResult(username: String, isTR: Boolean): String {
        val low = username.trim().lowercase()
        if (low.isEmpty()) return result
        val isW = whiteName.lowercase() == low
        val isB = blackName.lowercase() == low
        if (!isW && !isB) return result
        if (result == "1/2-1/2") return if (isTR) "Berabere" else "Draw"
        if (result == "1-0") return if (isW) (if (isTR) "Kazandın" else "Won") else (if (isTR) "Kaybettin" else "Lost")
        if (result == "0-1") return if (isB) (if (isTR) "Kazandın" else "Won") else (if (isTR) "Kaybettin" else "Lost")
        return result
    }

    fun userWon(username: String): Boolean? {
        val low = username.trim().lowercase()
        if (low.isEmpty() || result == "1/2-1/2") return null
        if (whiteName.lowercase() == low) return result == "1-0"
        if (blackName.lowercase() == low) return result == "0-1"
        return null
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        if (sourceURL != null) put("url", sourceURL)
        put("w", whiteName)
        put("b", blackName)
        if (whiteRating != null) put("we", whiteRating)
        if (blackRating != null) put("be", blackRating)
        put("res", result)
        put("tcClass", timeClass)
        put("tc", timeControl)
        put("end", endTimeEpochMs)
        put("fen", initialFEN)
        put("pgn", pgn)
        if (openingName != null) put("op", openingName)
        if (ecoCode != null) put("eco", ecoCode)
        if (review != null) put("rev", review.toJson())
    }

    companion object {
        fun fromJson(o: JSONObject): ChessGameRecord = ChessGameRecord(
            id = o.getString("id"),
            sourceURL = if (o.has("url")) o.getString("url") else null,
            whiteName = o.getString("w"),
            blackName = o.getString("b"),
            whiteRating = if (o.has("we")) o.getInt("we") else null,
            blackRating = if (o.has("be")) o.getInt("be") else null,
            result = o.getString("res"),
            timeClass = o.getString("tcClass"),
            timeControl = o.getString("tc"),
            endTimeEpochMs = o.getLong("end"),
            initialFEN = o.getString("fen"),
            pgn = o.getString("pgn"),
            openingName = if (o.has("op")) o.getString("op") else null,
            ecoCode = if (o.has("eco")) o.getString("eco") else null,
            review = if (o.has("rev")) GameReviewReport.fromJson(o.getJSONObject("rev")) else null
        )
    }
}

enum class BoardTheme(val lightLong: Long, val darkLong: Long) {
    CLASSIC_GREEN(0xFFEEEED2, 0xFF769656),
    TOURNAMENT_BLUE(0xFFEAEFF4, 0xFF4B7399),
    WALNUT(0xFFF0D9B5, 0xFFB58863),
    DARK_SLATE(0xFFA8AFB7, 0xFF5E6873);

    val lightColor: Color get() = Color(lightLong)
    val darkColor: Color get() = Color(darkLong)

    fun displayName(isTR: Boolean): String = when (this) {
        CLASSIC_GREEN -> if (isTR) "Klasik Yeşil" else "Classic Green"
        TOURNAMENT_BLUE -> if (isTR) "Turnuva Mavi" else "Tournament Blue"
        WALNUT -> if (isTR) "Ahşap" else "Wood"
        DARK_SLATE -> if (isTR) "Koyu Taş" else "Dark Slate"
    }
}

enum class PlaybackSpeed(val code: String, val stepDelayMs: Long, val glideDurationMs: Int) {
    SLOW("slow", 900L, 380),
    NORMAL("normal", 560L, 240),
    FAST("fast", 310L, 130),
    INSTANT("instant", 0L, 0);

    fun displayName(isTR: Boolean): String = when (this) {
        SLOW -> if (isTR) "Yavaş" else "Slow"
        NORMAL -> if (isTR) "Normal" else "Normal"
        FAST -> if (isTR) "Hızlı" else "Fast"
        INSTANT -> if (isTR) "Anlık" else "Instant"
    }
}
