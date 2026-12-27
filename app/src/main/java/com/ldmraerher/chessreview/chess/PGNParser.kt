package com.ldmraerher.chessreview.chess

data class ParsedMoveStep(
    val ply: Int,
    val color: PieceColor,
    val moveNumber: Int,
    val move: ChessMove,
    val san: String,
    val fenBefore: String,
    val fenAfter: String,
    val clockText: String?
)

data class ParsedPGNGame(
    val headers: Map<String, String>,
    val startFEN: String,
    val steps: List<ParsedMoveStep>,
    val result: String
)

object PGNParser {
    private sealed class Token {
        data class San(val text: String) : Token()
        data class Clock(val text: String) : Token()
    }

    fun parse(pgn: String): ParsedPGNGame? {
        val normalized = pgn.replace("\r\n", "\n")
        val headers = mutableMapOf<String, String>()
        val bodyLines = mutableListOf<String>()

        for (line in normalized.split('\n')) {
            val trimmed = line.trim()
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                parseHeaderLine(trimmed)?.let { (k, v) -> headers[k] = v }
            } else {
                bodyLines.add(line)
            }
        }

        val startFEN = headers["FEN"] ?: ChessPosition.START_FEN
        var pos = ChessPosition(startFEN)
        val tokens = tokenize(bodyLines.joinToString(" "))
        val steps = mutableListOf<ParsedMoveStep>()
        var ply = 0
        var lastClock: String? = null

        for (tok in tokens) {
            when (tok) {
                is Token.Clock -> {
                    if (steps.isNotEmpty()) {
                        val last = steps.removeAt(steps.lastIndex)
                        steps.add(last.copy(clockText = tok.text))
                    } else {
                        lastClock = tok.text
                    }
                }
                is Token.San -> {
                    val s = tok.text
                    if (s == "1-0" || s == "0-1" || s == "1/2-1/2" || s == "*") continue
                    val move = pos.findMoveMatchingSAN(s) ?: continue
                    val fenBefore = pos.toFEN()
                    val canonicalSAN = pos.san(move)
                    val color = pos.sideToMove
                    val moveNo = pos.fullmoveNumber
                    pos = pos.applyingUnsafe(move)
                    val fenAfter = pos.toFEN()
                    steps.add(ParsedMoveStep(ply, color, moveNo, move, canonicalSAN, fenBefore, fenAfter, lastClock))
                    lastClock = null
                    ply++
                }
            }
        }

        if (steps.isEmpty() && !headers.containsKey("FEN")) return null
        return ParsedPGNGame(headers, startFEN, steps, headers["Result"] ?: "*")
    }

    fun makeRecord(
        pgn: String,
        sourceURL: String? = null,
        timeClass: String = "pgn",
        endTimeEpochMs: Long = System.currentTimeMillis(),
        id: String? = null,
        isTR: Boolean = true
    ): ChessGameRecord? {
        val parsed = parse(pgn) ?: return null
        val ucis = parsed.steps.map { it.move.uci }
        val matched = OpeningBook.match(ucis)
        val ecoFromHeader = parsed.headers["ECOUrl"]?.substringAfterLast('/')?.replace('-', ' ')
        val opening = matched?.let { if (isTR) it.nameTR else it.nameEN } ?: ecoFromHeader

        val white = parsed.headers["White"] ?: (if (isTR) "Beyaz" else "White")
        val black = parsed.headers["Black"] ?: (if (isTR) "Siyah" else "Black")
        val wElo = parsed.headers["WhiteElo"]?.toIntOrNull()
        val bElo = parsed.headers["BlackElo"]?.toIntOrNull()
        val tc = parsed.headers["TimeControl"] ?: "-"
        val eco = parsed.headers["ECO"] ?: matched?.eco
        val stableId = id ?: sourceURL ?: "$white-$black-${pgn.hashCode()}"

        return ChessGameRecord(
            id = stableId,
            sourceURL = sourceURL ?: parsed.headers["Link"],
            whiteName = white,
            blackName = black,
            whiteRating = wElo,
            blackRating = bElo,
            result = parsed.result,
            timeClass = timeClass,
            timeControl = tc,
            endTimeEpochMs = endTimeEpochMs,
            initialFEN = parsed.startFEN,
            pgn = pgn,
            openingName = opening,
            ecoCode = eco
        )
    }

    private fun parseHeaderLine(line: String): Pair<String, String>? {
        val inner = line.drop(1).dropLast(1).trim()
        val sp = inner.indexOf(' ')
        if (sp <= 0) return null
        val key = inner.substring(0, sp)
        var valStr = inner.substring(sp + 1).trim()
        if (valStr.startsWith("\"") && valStr.endsWith("\"") && valStr.length >= 2) {
            valStr = valStr.substring(1, valStr.length - 1)
        }
        return key to valStr
    }

    private fun tokenize(body: String): List<Token> {
        val result = mutableListOf<Token>()
        var i = 0
        var parenDepth = 0

        while (i < body.length) {
            val c = body[i]
            when {
                c == '{' -> {
                    val end = body.indexOf('}', i + 1)
                    if (end < 0) break
                    if (parenDepth == 0) {
                        extractClock(body.substring(i + 1, end))?.let { result.add(Token.Clock(it)) }
                    }
                    i = end + 1
                }
                c == ';' -> {
                    val nl = body.indexOf('\n', i + 1)
                    i = if (nl < 0) body.length else nl + 1
                }
                c == '(' -> { parenDepth++; i++ }
                c == ')' -> { parenDepth = maxOf(0, parenDepth - 1); i++ }
                parenDepth > 0 || c.isWhitespace() -> i++
                else -> {
                    var end = i
                    while (end < body.length && !body[end].isWhitespace() && body[end] !in "{}();") end++
                    var word = body.substring(i, end)
                    i = end
                    if (word.startsWith("$")) continue
                    val dotIdx = word.lastIndexOf('.')
                    if (dotIdx >= 0) {
                        val after = word.substring(dotIdx + 1)
                        if (after.isEmpty()) continue
                        word = after
                    }
                    if (word.all { it.isDigit() || it == '.' }) continue
                    if (word.isNotEmpty()) result.add(Token.San(word))
                }
            }
        }
        return result
    }

    private fun extractClock(comment: String): String? {
        val m = Regex("%clk\\s+([0-9:.]+)").find(comment) ?: return null
        var s = m.groupValues[1]
        if (s.startsWith("0:") && s.length > 4) s = s.drop(2)
        val dot = s.indexOf('.')
        if (dot > 2) s = s.substring(0, dot)
        return s
    }
}
