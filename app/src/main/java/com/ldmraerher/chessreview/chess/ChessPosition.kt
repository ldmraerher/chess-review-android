package com.ldmraerher.chessreview.chess

import kotlin.math.abs

data class CapturedSummary(
    val whiteCaptured: List<PieceType>,
    val blackCaptured: List<PieceType>,
    val whiteAdvantage: Int
)

class ChessPosition(fen: String = START_FEN) {
    val squares: Array<ChessPiece?> = arrayOfNulls(64)
    var sideToMove: PieceColor = PieceColor.WHITE
    var castleWK: Boolean = false
    var castleWQ: Boolean = false
    var castleBK: Boolean = false
    var castleBQ: Boolean = false
    var epSquare: Int? = null
    var halfmoveClock: Int = 0
    var fullmoveNumber: Int = 1

    init {
        val parts = fen.trim().split(Regex("\\s+"))
        if (parts.isNotEmpty()) {
            var sq = 56
            for (ch in parts[0]) {
                when {
                    ch == '/' -> sq -= 16
                    ch in '1'..'8' -> sq += (ch - '0')
                    else -> {
                        val p = ChessPiece.fromFenChar(ch)
                        if (p != null && sq in 0..63) squares[sq] = p
                        sq++
                    }
                }
            }
        }
        sideToMove = if (parts.size > 1 && parts[1].lowercase() == "b") PieceColor.BLACK else PieceColor.WHITE
        val cas = if (parts.size > 2) parts[2] else "KQkq"
        castleWK = cas.contains('K')
        castleWQ = cas.contains('Q')
        castleBK = cas.contains('k')
        castleBQ = cas.contains('q')
        epSquare = if (parts.size > 3 && parts[3] != "-") ChessMove.squareIndex(parts[3]) else null
        halfmoveClock = if (parts.size > 4) (parts[4].toIntOrNull() ?: 0) else 0
        fullmoveNumber = if (parts.size > 5) maxOf(1, parts[5].toIntOrNull() ?: 1) else 1
    }

    private fun copy(): ChessPosition {
        val p = ChessPosition("")
        squares.copyInto(p.squares)
        p.sideToMove = sideToMove
        p.castleWK = castleWK
        p.castleWQ = castleWQ
        p.castleBK = castleBK
        p.castleBQ = castleBQ
        p.epSquare = epSquare
        p.halfmoveClock = halfmoveClock
        p.fullmoveNumber = fullmoveNumber
        return p
    }

    fun toFEN(): String {
        val sb = StringBuilder()
        for (r in 7 downTo 0) {
            var empty = 0
            for (f in 0..7) {
                val p = squares[r * 8 + f]
                if (p == null) {
                    empty++
                } else {
                    if (empty > 0) { sb.append(empty); empty = 0 }
                    sb.append(p.fenChar)
                }
            }
            if (empty > 0) sb.append(empty)
            if (r > 0) sb.append('/')
        }
        sb.append(if (sideToMove == PieceColor.WHITE) " w " else " b ")
        val cas = buildString {
            if (castleWK) append('K')
            if (castleWQ) append('Q')
            if (castleBK) append('k')
            if (castleBQ) append('q')
        }
        sb.append(cas.ifEmpty { "-" })
        sb.append(' ')
        sb.append(epSquare?.let { ChessMove.squareName(it) } ?: "-")
        sb.append(' ').append(halfmoveClock).append(' ').append(fullmoveNumber)
        return sb.toString()
    }

    fun kingSquare(color: PieceColor): Int? {
        for (sq in 0..63) {
            val p = squares[sq]
            if (p != null && p.color == color && p.type == PieceType.KING) return sq
        }
        return null
    }

    fun isSquareAttacked(sq: Int, attacker: PieceColor): Boolean {
        val f = sq % 8
        val r = sq / 8

        val pawnDir = if (attacker == PieceColor.WHITE) -1 else 1
        for (df in intArrayOf(-1, 1)) {
            val pf = f + df
            val pr = r + pawnDir
            if (pf in 0..7 && pr in 0..7) {
                val p = squares[pr * 8 + pf]
                if (p != null && p.color == attacker && p.type == PieceType.PAWN) return true
            }
        }

        val kn = arrayOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
        for ((df, dr) in kn) {
            val nf = f + df; val nr = r + dr
            if (nf in 0..7 && nr in 0..7) {
                val p = squares[nr * 8 + nf]
                if (p != null && p.color == attacker && p.type == PieceType.KNIGHT) return true
            }
        }

        for (dr in -1..1) {
            for (df in -1..1) {
                if (dr == 0 && df == 0) continue
                val kf = f + df; val kr = r + dr
                if (kf in 0..7 && kr in 0..7) {
                    val p = squares[kr * 8 + kf]
                    if (p != null && p.color == attacker && p.type == PieceType.KING) return true
                }
            }
        }

        for ((df, dr) in arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
            var cf = f + df; var cr = r + dr
            while (cf in 0..7 && cr in 0..7) {
                val p = squares[cr * 8 + cf]
                if (p != null) {
                    if (p.color == attacker && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) return true
                    break
                }
                cf += df; cr += dr
            }
        }

        for ((df, dr) in arrayOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)) {
            var cf = f + df; var cr = r + dr
            while (cf in 0..7 && cr in 0..7) {
                val p = squares[cr * 8 + cf]
                if (p != null) {
                    if (p.color == attacker && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) return true
                    break
                }
                cf += df; cr += dr
            }
        }

        return false
    }

    fun isInCheck(color: PieceColor): Boolean {
        val kSq = kingSquare(color) ?: return false
        return isSquareAttacked(kSq, color.opposite)
    }

    fun legalMoves(): List<ChessMove> {
        val moves = ArrayList<ChessMove>(40)
        val us = sideToMove
        val them = us.opposite

        for (sq in 0..63) {
            val piece = squares[sq] ?: continue
            if (piece.color != us) continue
            val f = sq % 8
            val r = sq / 8

            when (piece.type) {
                PieceType.PAWN -> {
                    val dir = if (us == PieceColor.WHITE) 1 else -1
                    val startRank = if (us == PieceColor.WHITE) 1 else 6
                    val promoRank = if (us == PieceColor.WHITE) 7 else 0
                    val oneRank = r + dir
                    if (oneRank in 0..7) {
                        val fwd = oneRank * 8 + f
                        if (squares[fwd] == null) {
                            if (oneRank == promoRank) {
                                for (pt in listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)) {
                                    appendIfLegal(ChessMove(sq, fwd, pt), moves)
                                }
                            } else {
                                appendIfLegal(ChessMove(sq, fwd), moves)
                                if (r == startRank) {
                                    val twoSq = (r + 2 * dir) * 8 + f
                                    if (squares[twoSq] == null) appendIfLegal(ChessMove(sq, twoSq), moves)
                                }
                            }
                        }
                        for (df in intArrayOf(-1, 1)) {
                            val cf = f + df
                            if (cf !in 0..7) continue
                            val capSq = oneRank * 8 + cf
                            val target = squares[capSq]
                            if (target != null && target.color == them) {
                                if (oneRank == promoRank) {
                                    for (pt in listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)) {
                                        appendIfLegal(ChessMove(sq, capSq, pt), moves)
                                    }
                                } else {
                                    appendIfLegal(ChessMove(sq, capSq), moves)
                                }
                            } else if (epSquare == capSq) {
                                appendIfLegal(ChessMove(sq, capSq), moves)
                            }
                        }
                    }
                }
                PieceType.KNIGHT -> {
                    val kn = arrayOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
                    for ((df, dr) in kn) {
                        val nf = f + df; val nr = r + dr
                        if (nf in 0..7 && nr in 0..7) {
                            val to = nr * 8 + nf
                            if (squares[to]?.color != us) appendIfLegal(ChessMove(sq, to), moves)
                        }
                    }
                }
                PieceType.BISHOP -> addSliding(sq, arrayOf(1 to 1, 1 to -1, -1 to 1, -1 to -1), us, moves)
                PieceType.ROOK -> addSliding(sq, arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1), us, moves)
                PieceType.QUEEN -> addSliding(sq, arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, 1 to -1, -1 to 1, -1 to -1), us, moves)
                PieceType.KING -> {
                    for (dr in -1..1) {
                        for (df in -1..1) {
                            if (dr == 0 && df == 0) continue
                            val nf = f + df; val nr = r + dr
                            if (nf in 0..7 && nr in 0..7) {
                                val to = nr * 8 + nf
                                if (squares[to]?.color != us) appendIfLegal(ChessMove(sq, to), moves)
                            }
                        }
                    }
                    if (us == PieceColor.WHITE && sq == 4) {
                        if (castleWK && squares[5] == null && squares[6] == null &&
                            squares[7] == ChessPiece(PieceColor.WHITE, PieceType.ROOK) &&
                            !isSquareAttacked(4, PieceColor.BLACK) && !isSquareAttacked(5, PieceColor.BLACK) && !isSquareAttacked(6, PieceColor.BLACK)) {
                            moves.add(ChessMove(4, 6))
                        }
                        if (castleWQ && squares[3] == null && squares[2] == null && squares[1] == null &&
                            squares[0] == ChessPiece(PieceColor.WHITE, PieceType.ROOK) &&
                            !isSquareAttacked(4, PieceColor.BLACK) && !isSquareAttacked(3, PieceColor.BLACK) && !isSquareAttacked(2, PieceColor.BLACK)) {
                            moves.add(ChessMove(4, 2))
                        }
                    } else if (us == PieceColor.BLACK && sq == 60) {
                        if (castleBK && squares[61] == null && squares[62] == null &&
                            squares[63] == ChessPiece(PieceColor.BLACK, PieceType.ROOK) &&
                            !isSquareAttacked(60, PieceColor.WHITE) && !isSquareAttacked(61, PieceColor.WHITE) && !isSquareAttacked(62, PieceColor.WHITE)) {
                            moves.add(ChessMove(60, 62))
                        }
                        if (castleBQ && squares[59] == null && squares[58] == null && squares[57] == null &&
                            squares[56] == ChessPiece(PieceColor.BLACK, PieceType.ROOK) &&
                            !isSquareAttacked(60, PieceColor.WHITE) && !isSquareAttacked(59, PieceColor.WHITE) && !isSquareAttacked(58, PieceColor.WHITE)) {
                            moves.add(ChessMove(60, 58))
                        }
                    }
                }
            }
        }
        return moves
    }

    private fun addSliding(sq: Int, dirs: Array<Pair<Int, Int>>, us: PieceColor, moves: MutableList<ChessMove>) {
        val f = sq % 8; val r = sq / 8
        for ((df, dr) in dirs) {
            var cf = f + df; var cr = r + dr
            while (cf in 0..7 && cr in 0..7) {
                val to = cr * 8 + cf
                val p = squares[to]
                if (p != null) {
                    if (p.color != us) appendIfLegal(ChessMove(sq, to), moves)
                    break
                } else {
                    appendIfLegal(ChessMove(sq, to), moves)
                }
                cf += df; cr += dr
            }
        }
    }

    private fun appendIfLegal(move: ChessMove, moves: MutableList<ChessMove>) {
        val next = applyingUnsafe(move)
        if (!next.isInCheck(sideToMove)) moves.add(move)
    }

    fun applyingUnsafe(move: ChessMove): ChessPosition {
        val next = copy()
        val piece = next.squares[move.from] ?: return next
        val captured = next.squares[move.to]
        val isEp = piece.type == PieceType.PAWN && move.to == epSquare && captured == null

        next.squares[move.from] = null
        if (isEp) {
            val capSq = if (piece.color == PieceColor.WHITE) move.to - 8 else move.to + 8
            if (capSq in 0..63) next.squares[capSq] = null
        }

        if (piece.type == PieceType.KING) {
            when {
                move.from == 4 && move.to == 6 -> { next.squares[5] = next.squares[7]; next.squares[7] = null }
                move.from == 4 && move.to == 2 -> { next.squares[3] = next.squares[0]; next.squares[0] = null }
                move.from == 60 && move.to == 62 -> { next.squares[61] = next.squares[63]; next.squares[63] = null }
                move.from == 60 && move.to == 58 -> { next.squares[59] = next.squares[56]; next.squares[56] = null }
            }
            if (piece.color == PieceColor.WHITE) { next.castleWK = false; next.castleWQ = false }
            else { next.castleBK = false; next.castleBQ = false }
        }

        if (move.from == 0 || move.to == 0) next.castleWQ = false
        if (move.from == 7 || move.to == 7) next.castleWK = false
        if (move.from == 56 || move.to == 56) next.castleBQ = false
        if (move.from == 63 || move.to == 63) next.castleBK = false

        next.squares[move.to] = if (move.promotion != null && piece.type == PieceType.PAWN) {
            ChessPiece(piece.color, move.promotion)
        } else piece

        next.epSquare = if (piece.type == PieceType.PAWN && abs(move.to - move.from) == 16) (move.from + move.to) / 2 else null
        next.halfmoveClock = if (piece.type == PieceType.PAWN || captured != null || isEp) 0 else next.halfmoveClock + 1
        if (sideToMove == PieceColor.BLACK) next.fullmoveNumber++
        next.sideToMove = sideToMove.opposite
        return next
    }

    fun applying(uci: String): Pair<ChessPosition, ChessMove>? {
        val target = ChessMove.fromUci(uci) ?: return null
        val match = legalMoves().firstOrNull { it.from == target.from && it.to == target.to && it.promotion == target.promotion }
            ?: return null
        return applyingUnsafe(match) to match
    }

    fun san(move: ChessMove): String {
        val piece = squares[move.from] ?: return move.uci
        val next = applyingUnsafe(move)
        val inCheck = next.isInCheck(next.sideToMove)
        val hasReply = next.legalMoves().isNotEmpty()
        val suffix = if (inCheck) (if (hasReply) "+" else "#") else ""

        if (piece.type == PieceType.KING && abs((move.to % 8) - (move.from % 8)) == 2) {
            return (if ((move.to % 8) == 6) "O-O" else "O-O-O") + suffix
        }

        val isCapture = (squares[move.to] != null) || (piece.type == PieceType.PAWN && move.to == epSquare)
        val sb = StringBuilder()
        if (piece.type == PieceType.PAWN) {
            if (isCapture) sb.append(('a'.code + (move.from % 8)).toChar())
        } else {
            sb.append(piece.type.sanLetter)
            val peers = legalMoves().filter { it.to == move.to && it.from != move.from && squares[it.from] == piece }
            if (peers.isNotEmpty()) {
                val sameFile = peers.any { (it.from % 8) == (move.from % 8) }
                val sameRank = peers.any { (it.from / 8) == (move.from / 8) }
                if (!sameFile) sb.append(('a'.code + (move.from % 8)).toChar())
                else if (!sameRank) sb.append(('1'.code + (move.from / 8)).toChar())
                else sb.append(ChessMove.squareName(move.from))
            }
        }
        if (isCapture) sb.append('x')
        sb.append(ChessMove.squareName(move.to))
        if (move.promotion != null) sb.append('=').append(move.promotion.fenCharUpper)
        sb.append(suffix)
        return sb.toString()
    }

    fun sanLine(ucis: List<String>): List<String> {
        var pos = this
        val out = mutableListOf<String>()
        for (u in ucis) {
            val (next, move) = pos.applying(u) ?: break
            out.add(pos.san(move))
            pos = next
        }
        return out
    }

    fun materialCount(color: PieceColor): Int =
        squares.sumOf { p -> if (p != null && p.color == color) p.type.materialValue else 0 }

    fun capturedPieces(): CapturedSummary {
        val starting = mapOf(PieceType.QUEEN to 1, PieceType.ROOK to 2, PieceType.BISHOP to 2, PieceType.KNIGHT to 2, PieceType.PAWN to 8)
        val curW = mutableMapOf<PieceType, Int>()
        val curB = mutableMapOf<PieceType, Int>()
        for (p in squares) {
            if (p == null || p.type == PieceType.KING) continue
            if (p.color == PieceColor.WHITE) curW[p.type] = (curW[p.type] ?: 0) + 1
            else curB[p.type] = (curB[p.type] ?: 0) + 1
        }
        val whiteCaptured = mutableListOf<PieceType>()
        val blackCaptured = mutableListOf<PieceType>()
        for (t in listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT, PieceType.PAWN)) {
            repeat(maxOf(0, (starting[t] ?: 0) - (curB[t] ?: 0))) { whiteCaptured.add(t) }
            repeat(maxOf(0, (starting[t] ?: 0) - (curW[t] ?: 0))) { blackCaptured.add(t) }
        }
        val adv = materialCount(PieceColor.WHITE) - materialCount(PieceColor.BLACK)
        return CapturedSummary(whiteCaptured, blackCaptured, adv)
    }

    fun findMoveMatchingSAN(rawSan: String): ChessMove? {
        var cleaned = rawSan.trim()
        while (cleaned.isNotEmpty() && cleaned.last() in "+#!?") {
            cleaned = cleaned.dropLast(1)
        }
        cleaned = cleaned.replace("0-0-0", "O-O-O").replace("0-0", "O-O")

        val allLegal = legalMoves()
        if (cleaned == "O-O") {
            val from = if (sideToMove == PieceColor.WHITE) 4 else 60
            val to = if (sideToMove == PieceColor.WHITE) 6 else 62
            return allLegal.firstOrNull { it.from == from && it.to == to }
        }
        if (cleaned == "O-O-O") {
            val from = if (sideToMove == PieceColor.WHITE) 4 else 60
            val to = if (sideToMove == PieceColor.WHITE) 2 else 58
            return allLegal.firstOrNull { it.from == from && it.to == to }
        }

        var promo: PieceType? = null
        val eqIdx = cleaned.indexOf('=')
        if (eqIdx >= 0) {
            if (eqIdx + 1 < cleaned.length) promo = PieceType.fromPromoChar(cleaned[eqIdx + 1])
            cleaned = cleaned.substring(0, eqIdx)
        } else if (cleaned.length >= 3 && cleaned.last() in "QRBN") {
            promo = PieceType.fromPromoChar(cleaned.last())
            cleaned = cleaned.dropLast(1)
        }

        cleaned = cleaned.replace("x", "")
        if (cleaned.length < 2) return null
        val toSq = ChessMove.squareIndex(cleaned.takeLast(2)) ?: return null
        var prefix = cleaned.dropLast(2)

        val pieceType: PieceType
        if (prefix.isNotEmpty() && prefix[0] in "KQRBN") {
            pieceType = when (prefix[0]) {
                'K' -> PieceType.KING
                'Q' -> PieceType.QUEEN
                'R' -> PieceType.ROOK
                'B' -> PieceType.BISHOP
                else -> PieceType.KNIGHT
            }
            prefix = prefix.drop(1)
        } else {
            pieceType = PieceType.PAWN
        }

        var reqFile: Int? = null
        var reqRank: Int? = null
        for (ch in prefix) {
            ChessMove.fileIndex(ch)?.let { reqFile = it } ?: ChessMove.rankIndex(ch)?.let { reqRank = it }
        }

        return allLegal.firstOrNull { m ->
            val p = squares[m.from]
            m.to == toSq &&
                p != null && p.color == sideToMove && p.type == pieceType &&
                m.promotion == promo &&
                (reqFile == null || (m.from % 8) == reqFile) &&
                (reqRank == null || (m.from / 8) == reqRank)
        }
    }

    companion object {
        const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
    }
}
