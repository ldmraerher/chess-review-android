package com.ldmraerher.chessreview.engine

data class SFLineResult(
    val bestMove: String,
    val depth: Int,
    val scoreCP: Int,
    val isMate: Boolean,
    val mateIn: Int,
    val pv: String
)

data class SFAnalysisResult(
    val lines: List<SFLineResult>,
    val isTerminal: Boolean,
    val isCheckmate: Boolean,
    val isStalemate: Boolean,
    val cancelled: Boolean,
    val ok: Boolean
)

object StockfishBridge {
    init {
        System.loadLibrary("stockfish_jni")
    }

    external fun nativeInit(threads: Int, hashMB: Int)
    external fun nativeNewGame()
    external fun nativeStop()
    external fun nativeFenLegal(fen: String): Boolean
    external fun nativeAnalyzeFen(fen: String, depth: Int, movetimeMs: Int, multipv: Int): String

    fun analyzeFen(fen: String, depth: Int, movetimeMs: Int, multipv: Int): SFAnalysisResult {
        val raw = nativeAnalyzeFen(fen, depth, movetimeMs, multipv)
        if (!raw.startsWith("OK|")) {
            return SFAnalysisResult(emptyList(), isTerminal = false, isCheckmate = false, isStalemate = false, cancelled = false, ok = false)
        }
        val rows = raw.split("\n").filter { it.isNotBlank() }
        if (rows.isEmpty()) {
            return SFAnalysisResult(emptyList(), isTerminal = false, isCheckmate = false, isStalemate = false, cancelled = false, ok = false)
        }
        val hdr = rows[0].split("|")
        if (hdr.size < 6) {
            return SFAnalysisResult(emptyList(), isTerminal = false, isCheckmate = false, isStalemate = false, cancelled = false, ok = false)
        }
        val isTerminal = hdr[1] == "1"
        val isCheckmate = hdr[2] == "1"
        val isStalemate = hdr[3] == "1"
        val cancelled = hdr[4] == "1"
        if (isTerminal) {
            return SFAnalysisResult(emptyList(), isTerminal = true, isCheckmate = isCheckmate, isStalemate = isStalemate, cancelled = cancelled, ok = true)
        }

        val lines = mutableListOf<SFLineResult>()
        for (i in 1 until rows.size) {
            val parts = rows[i].split("|", limit = 6)
            if (parts.size < 6) continue
            lines.add(
                SFLineResult(
                    bestMove = parts[0],
                    depth = parts[1].toIntOrNull() ?: 0,
                    scoreCP = parts[2].toIntOrNull() ?: 0,
                    isMate = parts[3] == "1",
                    mateIn = parts[4].toIntOrNull() ?: 0,
                    pv = parts[5]
                )
            )
        }
        return SFAnalysisResult(lines, isTerminal = false, isCheckmate = false, isStalemate = false, cancelled = cancelled, ok = lines.isNotEmpty())
    }
}
