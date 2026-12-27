package com.ldmraerher.chessreview.chess

data class OpeningEntry(val uciPrefix: String, val eco: String, val nameTR: String, val nameEN: String)

object OpeningBook {
    private val entries = listOf(
        OpeningEntry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 f1a4 g8f6 e1g1 f8e7", "C84", "İspanyol Açılışı (Ruy Lopez), Kapalı", "Ruy Lopez, Closed"),
        OpeningEntry("e2e4 e7e5 g1f3 b8c6 f1b5 g8f6", "C65", "İspanyol Açılışı, Berlin Savunması", "Ruy Lopez, Berlin Defense"),
        OpeningEntry("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6", "C70", "İspanyol Açılışı (Morphy)", "Ruy Lopez, Morphy Defense"),
        OpeningEntry("e2e4 e7e5 g1f3 b8c6 f1b5", "C60", "İspanyol Açılışı (Ruy Lopez)", "Ruy Lopez"),
        OpeningEntry("e2e4 e7e5 g1f3 b8c6 f1c4 f8c5", "C50", "İtalyan Açılışı, Giuoco Piano", "Italian Game, Giuoco Piano"),
        OpeningEntry("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6", "C55", "İtalyan Açılışı, İki At Savunması", "Italian Game, Two Knights"),
        OpeningEntry("e2e4 e7e5 g1f3 b8c6 f1c4", "C50", "İtalyan Açılışı", "Italian Game"),
        OpeningEntry("e2e4 e7e5 g1f3 b8c6 d2d4", "C44", "İskoç Açılışı", "Scotch Game"),
        OpeningEntry("e2e4 e7e5 g1f3 b8c6 b1c3 g8f6", "C47", "Dört At Açılışı", "Four Knights Game"),
        OpeningEntry("e2e4 e7e5 g1f3 g8f6", "C42", "Petrov Savunması", "Petrov Defense"),
        OpeningEntry("e2e4 e7e5 g1f3 d7d6", "C41", "Philidor Savunması", "Philidor Defense"),
        OpeningEntry("e2e4 e7e5 b1c3", "C25", "Viyana Açılışı", "Vienna Game"),
        OpeningEntry("e2e4 e7e5 f2f4", "C30", "Şah Gambiti", "King's Gambit"),
        OpeningEntry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6", "B90", "Sicilya Savunması, Najdorf", "Sicilian Defense, Najdorf"),
        OpeningEntry("e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 g7g6", "B70", "Sicilya Savunması, Ejderha", "Sicilian Defense, Dragon"),
        OpeningEntry("e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4", "B32", "Sicilya Savunması, Açık", "Sicilian Defense, Open"),
        OpeningEntry("e2e4 c7c5 c2c3", "B22", "Sicilya Savunması, Alapin", "Sicilian Defense, Alapin"),
        OpeningEntry("e2e4 c7c5 b1c3", "B23", "Sicilya Savunması, Kapalı", "Sicilian Defense, Closed"),
        OpeningEntry("e2e4 c7c5", "B20", "Sicilya Savunması", "Sicilian Defense"),
        OpeningEntry("e2e4 e7e6 d2d4 d7d5 b1c3", "C11", "Fransız Savunması, Klasik", "French Defense, Classical"),
        OpeningEntry("e2e4 e7e6 d2d4 d7d5 e4e5", "C02", "Fransız Savunması, İlerleme", "French Defense, Advance"),
        OpeningEntry("e2e4 e7e6", "C00", "Fransız Savunması", "French Defense"),
        OpeningEntry("e2e4 c7c6 d2d4 d7d5 b1c3", "B12", "Caro-Kann Savunması", "Caro-Kann Defense"),
        OpeningEntry("e2e4 c7c6", "B10", "Caro-Kann Savunması", "Caro-Kann Defense"),
        OpeningEntry("e2e4 d7d5", "B01", "İskandinav Savunması", "Scandinavian Defense"),
        OpeningEntry("e2e4 d7d6", "B07", "Pirc Savunması", "Pirc Defense"),
        OpeningEntry("e2e4 g8f6", "B02", "Alekhine Savunması", "Alekhine Defense"),
        OpeningEntry("d2d4 d7d5 c2c4 e7e6", "D30", "Vezir Gambiti Reddedilmiş", "Queen's Gambit Declined"),
        OpeningEntry("d2d4 d7d5 c2c4 c7c6", "D10", "Slav Savunması", "Slav Defense"),
        OpeningEntry("d2d4 d7d5 c2c4 d5c4", "D20", "Vezir Gambiti Kabul Edilmiş", "Queen's Gambit Accepted"),
        OpeningEntry("d2d4 d7d5 c2c4", "D06", "Vezir Gambiti", "Queen's Gambit"),
        OpeningEntry("d2d4 d7d5 c1f4", "D02", "Londra Sistemi", "London System"),
        OpeningEntry("d2d4 g8f6 c2c4 g7g6 b1c3 d7d5", "D85", "Grünfeld Savunması", "Grünfeld Defense"),
        OpeningEntry("d2d4 g8f6 c2c4 g7g6 b1c3 f8g7", "E60", "Şah Hint Savunması", "King's Indian Defense"),
        OpeningEntry("d2d4 g8f6 c2c4 e7e6 b1c3 f8b4", "E20", "Nimzo-Hint Savunması", "Nimzo-Indian Defense"),
        OpeningEntry("d2d4 g8f6 c1f4", "A45", "Londra Sistemi", "London System"),
        OpeningEntry("d2d4 g8f6", "A45", "Hint Savunması", "Indian Defense"),
        OpeningEntry("d2d4 f7f5", "A80", "Hollanda Savunması", "Dutch Defense"),
        OpeningEntry("c2c4 e7e5", "A20", "İngiliz Açılışı, Ters Sicilya", "English Opening"),
        OpeningEntry("c2c4", "A10", "İngiliz Açılışı", "English Opening"),
        OpeningEntry("g1f3 d7d5 c2c4", "A09", "Réti Açılışı", "Réti Opening"),
        OpeningEntry("g1f3", "A04", "Zukertort Açılışı", "Zukertort Opening"),
        OpeningEntry("e2e4", "B00", "Şah Piyonu Açılışı", "King's Pawn Opening"),
        OpeningEntry("d2d4", "A40", "Vezir Piyonu Açılışı", "Queen's Pawn Opening")
    )

    fun match(uciMoves: List<String>): OpeningEntry? {
        val joined = uciMoves.joinToString(" ")
        var best: OpeningEntry? = null
        var bestLen = 0
        for (e in entries) {
            if (joined == e.uciPrefix || joined.startsWith(e.uciPrefix + " ")) {
                if (e.uciPrefix.length > bestLen) {
                    best = e
                    bestLen = e.uciPrefix.length
                }
            }
        }
        return best
    }
}
