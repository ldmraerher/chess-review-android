package com.ldmraerher.chessreview.services

import com.ldmraerher.chessreview.chess.*
import kotlin.math.abs

data class MoveExplanation(
    val summary: String,
    val opponentPlan: String?,
    val betterIdea: String?
)

data class PvSimulation(
    val moverCaptures: List<PieceType>,
    val netMaterialGain: Int,
    val givesCheck: Boolean,
    val deliversMate: Boolean,
    val promotedTo: PieceType?
) {
    val bestCapturedPrize: PieceType?
        get() = moverCaptures.maxByOrNull { it.materialValue }
}

object CoachExplainer {

    fun simulatePv(startPos: ChessPosition, mover: PieceColor, pvUCI: List<String>, maxPlies: Int = 6): PvSimulation {
        var pos = startPos
        val startMat = pos.materialCount(mover) - pos.materialCount(mover.opposite)
        val capturedByMover = mutableListOf<PieceType>()
        var sawCheck = false
        var sawMate = false
        var promoted: PieceType? = null

        for (uci in pvUCI.take(maxPlies)) {
            val side = pos.sideToMove
            val applied = pos.applying(uci) ?: break
            val next = applied.first
            val mv = applied.second
            if (side == mover) {
                val cap = pos.squares[mv.to]
                if (cap != null) {
                    capturedByMover.add(cap.type)
                } else if (pos.squares[mv.from]?.type == PieceType.PAWN && mv.to == pos.epSquare) {
                    capturedByMover.add(PieceType.PAWN)
                }
                if (mv.promotion != null) promoted = mv.promotion
                if (next.isInCheck(mover.opposite)) {
                    sawCheck = true
                    if (next.legalMoves().isEmpty()) sawMate = true
                }
            }
            pos = next
        }

        val endMat = pos.materialCount(mover) - pos.materialCount(mover.opposite)
        return PvSimulation(
            moverCaptures = capturedByMover,
            netMaterialGain = endMat - startMat,
            givesCheck = sawCheck,
            deliversMate = sawMate,
            promotedTo = promoted
        )
    }

    fun explain(
        step: ParsedMoveStep,
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        bestMoveUCI: String,
        bestMoveSAN: String,
        bestLineUCI: List<String>,
        bestLineSAN: List<String>,
        bestLineEval: EngineEval?,
        afterLines: List<EngineLineInfo>,
        cls: MoveClassification,
        evalBefore: EngineEval,
        evalAfter: EngineEval,
        openingName: String?,
        isTR: Boolean
    ): MoveExplanation {
        val san = step.san
        val move = step.move
        val color = step.color
        val opp = color.opposite
        val isError = cls == MoveClassification.INACCURACY ||
            cls == MoveClassification.MISSED ||
            cls == MoveClassification.MISTAKE ||
            cls == MoveClassification.BLUNDER

        if (cls == MoveClassification.BOOK) {
            val opText = if (openingName != null) " ($openingName)" else ""
            val s = if (isTR) {
                "$san bilinen açılış teorisine uygun bir hamle$opText. Merkez kontrolü ve taş gelişimi için standart yolu koruyor."
            } else {
                "$san follows established opening theory$opText, fighting for the center and developing smoothly."
            }
            return MoveExplanation(s, null, null)
        }

        if (isError) {
            val whyBad = explainWhyBad(
                san = san,
                move = move,
                color = color,
                posBefore = posBefore,
                posAfter = posAfter,
                bestMoveSAN = bestMoveSAN,
                bestLineEval = bestLineEval,
                evalBefore = evalBefore,
                evalAfter = evalAfter,
                cls = cls,
                isTR = isTR
            )
            val oppPlan = explainOpponentReply(
                posAfter = posAfter,
                oppColor = opp,
                afterLines = afterLines,
                wasMissedWin = (cls == MoveClassification.MISSED),
                isTR = isTR
            )
            val counterfactual = explainCounterfactual(
                playedSAN = san,
                posBefore = posBefore,
                mover = color,
                bestMoveUCI = bestMoveUCI,
                bestMoveSAN = bestMoveSAN,
                bestLineUCI = bestLineUCI,
                bestLineSAN = bestLineSAN,
                bestLineEval = bestLineEval,
                isMissed = (cls == MoveClassification.MISSED),
                isTR = isTR
            )
            return MoveExplanation(whyBad, oppPlan, counterfactual)
        }

        val whyGood = explainWhyGood(
            san = san,
            move = move,
            color = color,
            opp = opp,
            posBefore = posBefore,
            posAfter = posAfter,
            bestLineSAN = bestLineSAN,
            cls = cls,
            evalAfter = evalAfter,
            isTR = isTR
        )

        val altIdea = if (cls == MoveClassification.GOOD && bestMoveSAN != san) {
            explainCounterfactual(
                playedSAN = san,
                posBefore = posBefore,
                mover = color,
                bestMoveUCI = bestMoveUCI,
                bestMoveSAN = bestMoveSAN,
                bestLineUCI = bestLineUCI,
                bestLineSAN = bestLineSAN,
                bestLineEval = bestLineEval,
                isMissed = false,
                isTR = isTR
            )
        } else null

        return MoveExplanation(whyGood, null, altIdea)
    }

    private fun explainWhyBad(
        san: String,
        move: ChessMove,
        color: PieceColor,
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        bestMoveSAN: String,
        bestLineEval: EngineEval?,
        evalBefore: EngineEval,
        evalAfter: EngineEval,
        cls: MoveClassification,
        isTR: Boolean
    ): String {
        if (cls == MoveClassification.MISSED) {
            if (bestLineEval != null && bestLineEval.isMate &&
                ((color == PieceColor.WHITE && bestLineEval.mateWhite > 0) ||
                    (color == PieceColor.BLACK && bestLineEval.mateWhite < 0))
            ) {
                val m = abs(bestLineEval.mateWhite)
                return if (isTR) {
                    "Kritik mat fırsatı kaçtı! $san yerine tahtada $m hamlede zorunlu mat getiren $bestMoveSAN hamlesi vardı."
                } else {
                    "Missed checkmate! Instead of $san, $bestMoveSAN forced mate in $m."
                }
            }
            val bestLabel = bestLineEval?.formattedLabel ?: evalBefore.formattedLabel
            return if (isTR) {
                "Kaçırılan fırsat! $san oynayarak elindeki güçlü taktik/kazanç şansını kaçırdın ($bestLabel → ${evalAfter.formattedLabel})."
            } else {
                "Missed win! $san lets a strong tactical advantage slip away ($bestLabel -> ${evalAfter.formattedLabel})."
            }
        }

        val movedPiece = posAfter.squares[move.to]
        val hangingNow = hangingPieces(color, posAfter)
        val hangingBeforeSquares = hangingPieces(color, posBefore).map { it.square }.toSet()
        val newlyHanging = hangingNow
            .filter { it.square !in hangingBeforeSquares && it.type != PieceType.PAWN }
            .sortedByDescending { it.type.materialValue }
            .firstOrNull()

        val oppMate = evalAfter.isMate &&
            ((color == PieceColor.WHITE && evalAfter.mateWhite < 0) ||
                (color == PieceColor.BLACK && evalAfter.mateWhite > 0))
        if (oppMate) {
            val m = abs(evalAfter.mateWhite)
            return if (isTR) {
                "$san şah güvenliğini bozarak rakibe $m hamlede zorunlu mat ağı açıyor."
            } else {
                "$san critically weakens king safety and allows a forced mate in $m."
            }
        }

        if (newlyHanging != null) {
            val sqName = ChessMove.squareName(newlyHanging.square)
            val pName = pieceName(newlyHanging.type, isTR)
            return if (newlyHanging.square == move.to) {
                if (isTR) "$san hamlesi $pName taşını rakip kontrolündeki $sqName karesine savunmasız bırakıyor."
                else "$san places the $pName onto $sqName where it can be captured or overwhelmed."
            } else {
                if (isTR) "$san sonrası $sqName karesindeki $pName korumasız veya yetersiz savunmalı kalıyor."
                else "After $san, the $pName on $sqName is left undefended or overloaded."
            }
        }

        if (movedPiece != null && isHungryTarget(move.to, color, posAfter)) {
            val sqName = ChessMove.squareName(move.to)
            val pName = pieceName(movedPiece.type, isTR)
            return if (isTR) {
                "$san sonrası $sqName karesindeki $pName daha düşük değerli bir rakip taşının veya çift saldırının hedefi oluyor."
            } else {
                "$san exposes the $pName on $sqName to a cheaper attacker or tactical target."
            }
        }

        if (evalBefore.winProbability(color) >= 72.0 && evalAfter.winProbability(color) < 62.0) {
            return if (isTR) {
                "$san elde ettiğin net kazanç avantajını kaçırıyor; rakibe oyuna tutunma ve karşı şans yaratma imkânı tanıyor."
            } else {
                "$san lets a winning advantage slip away and gives your opponent counterplay back into the game."
            }
        }

        val severity = when (cls) {
            MoveClassification.BLUNDER -> if (isTR) "kritik bir taktik açık verip dengeyi tamamen rakibe çeviriyor"
            else "creates a decisive tactical weakness and swings the evaluation sharply"
            MoveClassification.MISTAKE -> if (isTR) "rakip taşların koordinasyon kurmasına izin vererek konumsal/taktik üstünlüğü kaybettiriyor"
            else "allows opponent pieces to seize active counterplay and worsens the position"
            else -> if (isTR) "tempoyu düşürüp rakibe daha rahat savunma/gelişim imkânı veriyor"
            else "loses initiative and gives the opponent an easier square/plan"
        }

        return if (isTR) "$san $severity (${evalBefore.formattedLabel} → ${evalAfter.formattedLabel})."
        else "$san $severity (${evalBefore.formattedLabel} -> ${evalAfter.formattedLabel})."
    }

    private fun explainOpponentReply(
        posAfter: ChessPosition,
        oppColor: PieceColor,
        afterLines: List<EngineLineInfo>,
        wasMissedWin: Boolean,
        isTR: Boolean
    ): String? {
        val line = afterLines.firstOrNull() ?: return null
        val firstUCI = line.pvUCI.firstOrNull() ?: return null
        val applied = posAfter.applying(firstUCI) ?: return null
        val oppAfter = applied.first
        val oppMove = applied.second

        val oppSAN = line.pvSAN.firstOrNull() ?: posAfter.san(oppMove)
        val pvPreview = line.pvSAN.take(4).joinToString(" ")
        val sim = simulatePv(posAfter, oppColor, line.pvUCI, maxPlies = 5)

        val givesCheck = oppAfter.isInCheck(oppColor.opposite)
        val captured = posAfter.squares[oppMove.to]
        val forked = forkTargets(oppMove.to, oppColor, oppAfter)
        val oppMates = sim.deliversMate || (line.eval.isMate &&
            ((oppColor == PieceColor.WHITE && line.eval.mateWhite > 0) ||
                (oppColor == PieceColor.BLACK && line.eval.mateWhite < 0)))

        val prize = sim.bestCapturedPrize
        val motif = when {
            oppMates -> {
                val m = maxOf(1, abs(line.eval.mateWhite))
                if (isTR) "$m hamlede mat saldırısı başlatabilir" else "launches a forced mate in $m"
            }
            captured != null && captured.type != PieceType.PAWN -> {
                val capSq = ChessMove.squareName(oppMove.to)
                val pName = pieceName(captured.type, isTR)
                if (isTR) "$capSq karesindeki $pName taşını alabilir" else "wins the $pName on $capSq"
            }
            forked.size >= 2 -> {
                val t1 = pieceName(forked[0].type, isTR)
                val t2 = pieceName(forked[1].type, isTR)
                if (isTR) "$t1 ve $t2 taşlarına aynı anda çatal/çifte saldırı kurabilir" else "creates a double attack on $t1 and $t2"
            }
            prize != null && sim.netMaterialGain >= 2 -> {
                val pName = pieceName(prize, isTR)
                if (isTR) "devamında $pName veya net materyal (+${sim.netMaterialGain}) kazanabilir"
                else "wins the $pName or +${sim.netMaterialGain} material cleanly"
            }
            givesCheck -> {
                if (isTR) "şah çekerek inisiyatifi ve saldırıyı eline alabilir" else "seizes the initiative with check and keeps pressing"
            }
            captured != null && captured.type == PieceType.PAWN -> {
                val capSq = ChessMove.squareName(oppMove.to)
                if (isTR) "$capSq piyonunu ücretsiz kazanıp yapıyı dağıtabilir" else "wins the pawn on $capSq and damages the structure"
            }
            else -> {
                val th = highValueThreats(oppMove.to, oppColor, oppAfter).firstOrNull()
                if (th != null) {
                    val sqName = ChessMove.squareName(th.square)
                    val pName = pieceName(th.type, isTR)
                    if (isTR) "$sqName karesindeki $pName taşına baskı kurup oyuna tutunabilir" else "targets the $pName on $sqName to build counterplay"
                } else if (wasMissedWin) {
                    if (isTR) "bu sayede savunmayı toparlayıp oyunu dengeleyebilir" else "consolidates their defense and escapes"
                } else {
                    if (isTR) "aktif kareleri ele geçirip konumsal üstünlük kurabilir" else "seizes active squares and strengthens coordination"
                }
            }
        }

        return if (isTR) {
            "Rakip nasıl değerlendirebilir? $oppSAN oynayarak $motif ($pvPreview)."
        } else {
            "How opponent can respond: $oppSAN $motif ($pvPreview)."
        }
    }

    private fun explainCounterfactual(
        playedSAN: String,
        posBefore: ChessPosition,
        mover: PieceColor,
        bestMoveUCI: String,
        bestMoveSAN: String,
        bestLineUCI: List<String>,
        bestLineSAN: List<String>,
        bestLineEval: EngineEval?,
        isMissed: Boolean,
        isTR: Boolean
    ): String? {
        val applied = posBefore.applying(bestMoveUCI)
            ?: return if (isTR) "$playedSAN yerine $bestMoveSAN daha güçlüydü." else "Instead of $playedSAN, $bestMoveSAN was stronger."
        val afterBest = applied.first
        val bm = applied.second

        val sim = simulatePv(posBefore, mover, if (bestLineUCI.isEmpty()) listOf(bestMoveUCI) else bestLineUCI, maxPlies = 6)
        val firstMotif = corePositiveMotif(bm, posBefore, afterBest, mover, isTR).replaceFirstChar { it.lowercaseChar() }
        val pvText = bestLineSAN.take(5).joinToString(" ")

        val isMateLine = sim.deliversMate || (bestLineEval?.isMate == true &&
            ((mover == PieceColor.WHITE && bestLineEval.mateWhite > 0) ||
                (mover == PieceColor.BLACK && bestLineEval.mateWhite < 0)))

        val prize = sim.bestCapturedPrize
        val directCap = posBefore.squares[bm.to]
        val promo = sim.promotedTo

        val prizeClause = when {
            isMateLine -> {
                val m = maxOf(1, abs(bestLineEval?.mateWhite ?: 3))
                if (isTR) "rakip şaha karşı $m hamlede zorunlu mat yapabilirdin"
                else "you could force checkmate in $m moves"
            }
            promo != null -> {
                val pName = pieceName(promo, isTR)
                if (isTR) "piyonunu $pName olarak terfi ettirip oyunu koparabilirdin"
                else "you could promote a pawn to a $pName and win decisively"
            }
            prize != null && sim.netMaterialGain >= 2 -> {
                val pName = pieceName(prize, isTR)
                if (isTR) "$firstMotif — devamında net olarak rakibin $pName taşını kazanabilirdin (+${sim.netMaterialGain} puan)"
                else "$firstMotif — winning the opponent's $pName cleanly (+${sim.netMaterialGain} material)"
            }
            directCap != null -> {
                val pName = pieceName(directCap.type, isTR)
                val sqName = ChessMove.squareName(bm.to)
                if (isTR) "$sqName karesindeki $pName taşını alıp somut kazanç elde edebilirdin"
                else "you could capture the $pName on $sqName for a concrete advantage"
            }
            else -> {
                if (isTR) "$firstMotif ve konumda ${if (isMissed) "kazandıran" else "belirgin"} üstünlük kurabilirdin"
                else "you could $firstMotif and seize a clear advantage"
            }
        }

        return if (isTR) {
            "Eğer $playedSAN yerine $bestMoveSAN oynasaydın: $prizeClause ($pvText)."
        } else {
            "If you played $bestMoveSAN instead of $playedSAN: $prizeClause ($pvText)."
        }
    }

    private fun explainWhyGood(
        san: String,
        move: ChessMove,
        color: PieceColor,
        opp: PieceColor,
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        bestLineSAN: List<String>,
        cls: MoveClassification,
        evalAfter: EngineEval,
        isTR: Boolean
    ): String {
        val userMate = evalAfter.isMate &&
            ((color == PieceColor.WHITE && evalAfter.mateWhite > 0) ||
                (color == PieceColor.BLACK && evalAfter.mateWhite < 0))
        if (posAfter.isInCheck(opp) && posAfter.legalMoves().isEmpty()) {
            return if (isTR) "$san şah mat ile oyunu bitiriyor!" else "$san delivers checkmate!"
        }
        if (userMate) {
            val m = abs(evalAfter.mateWhite)
            return if (isTR) "$san rakip şaha karşı $m hamlede zorunlu mat yolunu açıyor." else "$san forces checkmate in $m moves."
        }

        val reason = corePositiveMotif(move, posBefore, posAfter, color, isTR)
        val pvHint = if (bestLineSAN.size >= 2) " (${bestLineSAN.take(4).joinToString(" ")})" else ""
        val lowerReason = reason.replaceFirstChar { it.lowercaseChar() }

        return when (cls) {
            MoveClassification.BRILLIANT -> if (isTR) {
                "$san!! Materyal feda ederek $lowerReason — rakibin savunmasını parçalayan parlak hamle$pvHint."
            } else {
                "$san!! Sacrifices material to $lowerReason — crushing tactical compensation$pvHint."
            }
            MoveClassification.GREAT -> if (isTR) {
                "$san! Konumu ayakta tutan veya kazancı koruyan tek hamle: $reason$pvHint."
            } else {
                "$san! The only strong move here: $reason$pvHint."
            }
            else -> "$san: $reason$pvHint."
        }
    }

    private fun corePositiveMotif(
        move: ChessMove,
        posBefore: ChessPosition,
        posAfter: ChessPosition,
        mover: PieceColor,
        isTR: Boolean
    ): String {
        val opp = mover.opposite
        val piece = posBefore.squares[move.from]
        val captured = posBefore.squares[move.to]
        val givesCheck = posAfter.isInCheck(opp)
        val forks = forkTargets(move.to, mover, posAfter)
        val threats = highValueThreats(move.to, mover, posAfter)

        if (piece != null && piece.type == PieceType.KING && abs((move.to % 8) - (move.from % 8)) == 2) {
            return if (isTR) "Şahı güvenli kanada alıp kaleyi merkez mücadelesine sokuyor"
            else "Castles to safety and brings the rook into play"
        }

        if (move.promotion != null) {
            val pName = pieceName(move.promotion, isTR)
            return if (isTR) "Piyonu $pName olarak terfi ettirip belirleyici materyal üstünlüğü kuruyor"
            else "Promotes the pawn to a $pName for decisive material advantage"
        }

        if (givesCheck && forks.isNotEmpty()) {
            val t = pieceName(forks[0].type, isTR)
            return if (isTR) "Şah çekerek aynı anda rakibin $t taşını tehdit eden çifte saldırı kuruyor"
            else "Gives check while simultaneously attacking the enemy $t"
        }

        if (forks.size >= 2) {
            val t1 = pieceName(forks[0].type, isTR)
            val t2 = pieceName(forks[1].type, isTR)
            return if (isTR) "Aynı anda $t1 ve $t2 taşlarına çatal atarak materyal veya tempo kazanıyor"
            else "Forks the enemy $t1 and $t2 at the same time"
        }

        if (captured != null) {
            val capSq = ChessMove.squareName(move.to)
            val vName = pieceName(captured.type, isTR)
            return if (givesCheck) {
                if (isTR) "$capSq karesindeki $vName taşını şah çekerek alıp girişimi sürdürüyor"
                else "Captures the $vName on $capSq with check to maintain initiative"
            } else {
                if (isTR) "$capSq karesindeki $vName taşını alıp konumda somut üstünlük sağlıyor"
                else "Captures the $vName on $capSq to gain a concrete edge"
            }
        }

        val wasHung = hangingPieces(mover, posBefore).any { it.square == move.from && it.type != PieceType.PAWN }
        val safeNow = !isHungryTarget(move.to, mover, posAfter)
        if (wasHung && safeNow && piece != null) {
            val pName = pieceName(piece.type, isTR)
            val toName = ChessMove.squareName(move.to)
            return if (isTR) "Tehdit altındaki $pName taşını güvenli $toName karesine çekip taş kaybını önlüyor"
            else "Saves the threatened $pName by moving it safely to $toName"
        }

        if (givesCheck) {
            return if (isTR) "Şah çekerek rakip şahın koordinasyonunu bozup tempo kazanıyor"
            else "Delivers check to disrupt the opponent's king and gain tempo"
        }

        val firstThreat = threats.firstOrNull()
        if (firstThreat != null) {
            val sqName = ChessMove.squareName(firstThreat.square)
            val tName = pieceName(firstThreat.type, isTR)
            return if (isTR) "$sqName karesindeki $tName taşına baskı kurarak rakibi savunmaya zorluyor"
            else "Pressures the $tName on $sqName, forcing the opponent to defend"
        }

        if (move.to in setOf(27, 28, 35, 36)) {
            return if (isTR) "Merkez karesini kontrol ederek taşlara daha geniş hareket alanı açıyor"
            else "Controls key central squares and opens lines for active pieces"
        }

        if (piece != null && (piece.type == PieceType.KNIGHT || piece.type == PieceType.BISHOP)) {
            val startRank = if (mover == PieceColor.WHITE) 0 else 7
            if (move.from / 8 == startRank) {
                return if (isTR) "Hafif taşı geliştirip merkezdeki etkiyi artırıyor"
                else "Develops a minor piece toward active central squares"
            }
        }

        if (piece != null && piece.type == PieceType.ROOK) {
            val toRank = move.to / 8
            return if ((mover == PieceColor.WHITE && toRank == 6) || (mover == PieceColor.BLACK && toRank == 1)) {
                if (isTR) "Kaleyi 7. yataya indirerek rakip piyonlara ve şaha doğrudan baskı kuruyor"
                else "Invades the 7th rank with the rook to pressure pawns and king"
            } else {
                if (isTR) "Kaleyi açık/yarı-açık hatta getirerek dikey baskıyı artırıyor"
                else "Activates the rook onto a more open file"
            }
        }

        return if (isTR) "Taş uyumunu güçlendirip konumdaki dengeyi/üstünlüğü sağlamlaştırıyor"
        else "Improves piece coordination and consolidates the position"
    }

    private data class PieceSq(val square: Int, val type: PieceType)

    private fun forkTargets(fromSq: Int, moverColor: PieceColor, pos: ChessPosition): List<PieceSq> {
        val piece = pos.squares[fromSq] ?: return emptyList()
        if (piece.color != moverColor) return emptyList()
        val attacked = squaresControlledByPiece(fromSq, piece, pos)
        return attacked.mapNotNull { sq ->
            val target = pos.squares[sq] ?: return@mapNotNull null
            if (target.color != moverColor && (target.type == PieceType.KING || target.type.materialValue >= 3)) {
                PieceSq(sq, target.type)
            } else null
        }.sortedByDescending { if (it.type == PieceType.KING) 100 else it.type.materialValue }
    }

    private fun highValueThreats(fromSq: Int, moverColor: PieceColor, pos: ChessPosition): List<PieceSq> {
        val piece = pos.squares[fromSq] ?: return emptyList()
        if (piece.color != moverColor) return emptyList()
        return squaresControlledByPiece(fromSq, piece, pos).mapNotNull { sq ->
            val target = pos.squares[sq] ?: return@mapNotNull null
            if (target.color != moverColor && target.type != PieceType.KING) {
                val undefended = !pos.isSquareAttacked(sq, target.color)
                if (target.type.materialValue > piece.type.materialValue || undefended) {
                    PieceSq(sq, target.type)
                } else null
            } else null
        }.sortedByDescending { it.type.materialValue }
    }

    private fun hangingPieces(color: PieceColor, pos: ChessPosition): List<PieceSq> {
        val out = mutableListOf<PieceSq>()
        val opp = color.opposite
        for (sq in 0..63) {
            val p = pos.squares[sq] ?: continue
            if (p.color == color && p.type != PieceType.KING && isHungryTarget(sq, color, pos, opp)) {
                out.add(PieceSq(sq, p.type))
            }
        }
        return out
    }

    private fun isHungryTarget(sq: Int, moverColor: PieceColor, pos: ChessPosition, attacker: PieceColor = moverColor.opposite): Boolean {
        val p = pos.squares[sq] ?: return false
        if (p.color != moverColor || p.type == PieceType.KING) return false
        if (!pos.isSquareAttacked(sq, attacker)) return false
        val defended = pos.isSquareAttacked(sq, moverColor)
        if (!defended) return true
        return lowestAttackerValue(sq, attacker, pos) < p.type.materialValue
    }

    private fun lowestAttackerValue(sq: Int, attacker: PieceColor, pos: ChessPosition): Int {
        var minVal = 99
        val f = sq % 8
        val r = sq / 8

        val pawnDir = if (attacker == PieceColor.WHITE) -1 else 1
        for (df in intArrayOf(-1, 1)) {
            val pf = f + df; val pr = r + pawnDir
            if (pf in 0..7 && pr in 0..7) {
                val p = pos.squares[pr * 8 + pf]
                if (p != null && p.color == attacker && p.type == PieceType.PAWN) minVal = minOf(minVal, 1)
            }
        }

        for ((df, dr) in arrayOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)) {
            val nf = f + df; val nr = r + dr
            if (nf in 0..7 && nr in 0..7) {
                val p = pos.squares[nr * 8 + nf]
                if (p != null && p.color == attacker && p.type == PieceType.KNIGHT) minVal = minOf(minVal, 3)
            }
        }

        for ((df, dr) in arrayOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)) {
            var cf = f + df; var cr = r + dr
            while (cf in 0..7 && cr in 0..7) {
                val p = pos.squares[cr * 8 + cf]
                if (p != null) {
                    if (p.color == attacker && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) {
                        minVal = minOf(minVal, p.type.materialValue)
                    }
                    break
                }
                cf += df; cr += dr
            }
        }

        for ((df, dr) in arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
            var cf = f + df; var cr = r + dr
            while (cf in 0..7 && cr in 0..7) {
                val p = pos.squares[cr * 8 + cf]
                if (p != null) {
                    if (p.color == attacker && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
                        minVal = minOf(minVal, p.type.materialValue)
                    }
                    break
                }
                cf += df; cr += dr
            }
        }

        return minVal
    }

    private fun squaresControlledByPiece(sq: Int, piece: ChessPiece, pos: ChessPosition): List<Int> {
        val res = mutableListOf<Int>()
        val f = sq % 8; val r = sq / 8
        when (piece.type) {
            PieceType.PAWN -> {
                val nr = r + if (piece.color == PieceColor.WHITE) 1 else -1
                if (nr in 0..7) {
                    for (df in intArrayOf(-1, 1)) {
                        val nf = f + df
                        if (nf in 0..7) res.add(nr * 8 + nf)
                    }
                }
            }
            PieceType.KNIGHT -> {
                for ((df, dr) in arrayOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)) {
                    val nf = f + df; val nr = r + dr
                    if (nf in 0..7 && nr in 0..7) res.add(nr * 8 + nf)
                }
            }
            PieceType.KING -> {
                for (dr in -1..1) {
                    for (df in -1..1) {
                        if (dr == 0 && df == 0) continue
                        val nf = f + df; val nr = r + dr
                        if (nf in 0..7 && nr in 0..7) res.add(nr * 8 + nf)
                    }
                }
            }
            PieceType.BISHOP -> collectRay(f, r, arrayOf(1 to 1, 1 to -1, -1 to 1, -1 to -1), pos, res)
            PieceType.ROOK -> collectRay(f, r, arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1), pos, res)
            PieceType.QUEEN -> collectRay(f, r, arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, 1 to -1, -1 to 1, -1 to -1), pos, res)
        }
        return res
    }

    private fun collectRay(f: Int, r: Int, dirs: Array<Pair<Int, Int>>, pos: ChessPosition, res: MutableList<Int>) {
        for ((df, dr) in dirs) {
            var cf = f + df; var cr = r + dr
            while (cf in 0..7 && cr in 0..7) {
                val sq = cr * 8 + cf
                res.add(sq)
                if (pos.squares[sq] != null) break
                cf += df; cr += dr
            }
        }
    }

    private fun pieceName(type: PieceType, isTR: Boolean): String = when (type) {
        PieceType.PAWN -> if (isTR) "Piyon" else "Pawn"
        PieceType.KNIGHT -> if (isTR) "At" else "Knight"
        PieceType.BISHOP -> if (isTR) "Fil" else "Bishop"
        PieceType.ROOK -> if (isTR) "Kale" else "Rook"
        PieceType.QUEEN -> if (isTR) "Vezir" else "Queen"
        PieceType.KING -> if (isTR) "Şah" else "King"
    }
}
