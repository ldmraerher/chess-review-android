package com.ldmraerher.chessreview.services

import com.ldmraerher.chessreview.chess.*
import com.ldmraerher.chessreview.engine.SFAnalysisResult
import com.ldmraerher.chessreview.engine.StockfishBridge
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors
import kotlin.math.exp

class ReviewEngine {
    private val engineDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    private val _progressCurrent = MutableStateFlow(0)
    val progressCurrent: StateFlow<Int> = _progressCurrent.asStateFlow()

    private val _progressTotal = MutableStateFlow(0)
    val progressTotal: StateFlow<Int> = _progressTotal.asStateFlow()

    private val _liveAnalyzedMoves = MutableStateFlow<List<AnalyzedMove>>(emptyList())
    val liveAnalyzedMoves: StateFlow<List<AnalyzedMove>> = _liveAnalyzedMoves.asStateFlow()

    private val _isExploringLive = MutableStateFlow(false)
    val isExploringLive: StateFlow<Boolean> = _isExploringLive.asStateFlow()

    private val _exploreEval = MutableStateFlow<EngineEval?>(null)
    val exploreEval: StateFlow<EngineEval?> = _exploreEval.asStateFlow()

    private val _exploreLines = MutableStateFlow<List<EngineLineInfo>>(emptyList())
    val exploreLines: StateFlow<List<EngineLineInfo>> = _exploreLines.asStateFlow()

    private var currentJob: Job? = null
    private var exploreJob: Job? = null

    init {
        scope.launch(engineDispatcher) {
            StockfishBridge.nativeInit(2, 32)
        }
    }

    fun configure(threads: Int) {
        scope.launch(engineDispatcher) {
            StockfishBridge.nativeInit(threads, 32)
        }
    }

    fun cancelAnalysis() {
        currentJob?.cancel()
        currentJob = null
        StockfishBridge.nativeStop()
        _isAnalyzing.value = false
    }

    fun cancelExplore() {
        exploreJob?.cancel()
        exploreJob = null
        _isExploringLive.value = false
        _exploreEval.value = null
        _exploreLines.value = emptyList()
    }

    fun analyzePositionLive(fen: String, depth: Int = 14, multiPV: Int = 3) {
        exploreJob?.cancel()
        _isExploringLive.value = true
        exploreJob = scope.launch {
            val res = withContext(engineDispatcher) {
                StockfishBridge.analyzeFen(fen, depth, 900, multiPV)
            }
            if (!isActive) return@launch
            val pos = ChessPosition(fen)
            if (res.isTerminal) {
                val eval = EngineEval(
                    whiteCP = if (res.isCheckmate) (if (pos.sideToMove == PieceColor.WHITE) -30000 else 30000) else 0,
                    isMate = res.isCheckmate,
                    mateWhite = if (res.isCheckmate) (if (pos.sideToMove == PieceColor.WHITE) -1 else 1) else 0
                )
                _exploreEval.value = eval
                _exploreLines.value = emptyList()
                _isExploringLive.value = false
                return@launch
            }
            val lines = extractLines(res, pos)
            _exploreLines.value = lines
            _exploreEval.value = lines.firstOrNull()?.eval ?: _exploreEval.value
            _isExploringLive.value = false
        }
    }

    suspend fun reviewGame(record: ChessGameRecord, depth: Int, threads: Int, isTR: Boolean): GameReviewReport? {
        cancelAnalysis()
        val parsed = PGNParser.parse(record.pgn) ?: return null
        if (parsed.steps.isEmpty()) return null

        val steps = parsed.steps
        _isAnalyzing.value = true
        _progressCurrent.value = 0
        _progressTotal.value = steps.size
        _liveAnalyzedMoves.value = emptyList()

        val deferred = CompletableDeferred<GameReviewReport?>()
        currentJob = scope.launch {
            try {
                withContext(engineDispatcher) {
                    StockfishBridge.nativeInit(threads, 32)
                    StockfishBridge.nativeNewGame()
                }
                if (!isActive) { deferred.complete(null); return@launch }

                val startPos = ChessPosition(parsed.startFEN)
                val startRaw = withContext(engineDispatcher) {
                    StockfishBridge.analyzeFen(parsed.startFEN, depth, 1200, 3)
                }
                if (!isActive) { deferred.complete(null); return@launch }

                var currentLines = extractLines(startRaw, startPos)
                var currentEval = currentLines.firstOrNull()?.eval ?: EngineEval.START

                val analyzed = ArrayList<AnalyzedMove>(steps.size)
                val uciHistory = mutableListOf<String>()
                var latestOpening = record.openingName

                for ((idx, step) in steps.withIndex()) {
                    if (!isActive) { deferred.complete(null); return@launch }

                    uciHistory.add(step.move.uci)
                    val matchedOp = OpeningBook.match(uciHistory)
                    if (matchedOp != null) {
                        latestOpening = if (isTR) matchedOp.nameTR else matchedOp.nameEN
                    }

                    val posBefore = ChessPosition(step.fenBefore)
                    val posAfter = ChessPosition(step.fenAfter)

                    val isEarlyBook = (idx < 8) && (matchedOp != null)
                    val stepDepth = if (isEarlyBook) minOf(depth, 9) else depth
                    val stepTime = if (isEarlyBook) 300 else 1200

                    val afterRaw = withContext(engineDispatcher) {
                        StockfishBridge.analyzeFen(step.fenAfter, stepDepth, stepTime, 3)
                    }
                    if (!isActive) { deferred.complete(null); return@launch }

                    val afterLines: List<EngineLineInfo>
                    val evalAfter: EngineEval

                    if (afterRaw.isTerminal) {
                        afterLines = emptyList()
                        evalAfter = if (afterRaw.isCheckmate) {
                            val whiteWins = step.color == PieceColor.WHITE
                            EngineEval(if (whiteWins) 30000 else -30000, true, if (whiteWins) 1 else -1)
                        } else {
                            EngineEval(0, false, 0)
                        }
                    } else {
                        afterLines = extractLines(afterRaw, posAfter)
                        evalAfter = afterLines.firstOrNull()?.eval ?: currentEval
                    }

                    val bestLine = currentLines.firstOrNull()
                    val secondLine = currentLines.getOrNull(1)
                    val bestMoveUCI = bestLine?.bestMoveUCI ?: step.move.uci
                    val bestMoveSAN = posBefore.applying(bestMoveUCI)?.let { posBefore.san(it.second) } ?: step.san

                    val evalBefore = currentEval
                    val winBefore = evalBefore.winProbability(step.color)
                    val winAfter = evalAfter.winProbability(step.color)
                    val winBest = bestLine?.eval?.winProbability(step.color) ?: winBefore
                    val winSecond = secondLine?.eval?.winProbability(step.color) ?: winBest

                    val refWin = maxOf(winBefore, winBest)
                    val winLoss = maxOf(0.0, refWin - winAfter)
                    val acc = moveAccuracy(winLoss)

                    val matBefore = posBefore.materialCount(step.color) - posBefore.materialCount(step.color.opposite)
                    val matAfter = posAfter.materialCount(step.color) - posAfter.materialCount(step.color.opposite)
                    val sacrificed = (matAfter <= matBefore - 2) && (winBefore < 88.0)

                    val isBook = (idx < 14) && (matchedOp != null) && (winLoss <= 2.5)
                    val playedBest = (step.move.uci == bestMoveUCI) || (winLoss <= 0.45)
                    val onlyGood = (secondLine != null) && ((winBest - winSecond) >= 12.0) && (winBest in 20.0..88.0)
                    val deliveredMate = evalAfter.isMate &&
                        ((step.color == PieceColor.WHITE && evalAfter.mateWhite > 0) ||
                            (step.color == PieceColor.BLACK && evalAfter.mateWhite < 0))

                    val cls = classify(isBook, winLoss, playedBest, onlyGood, sacrificed, deliveredMate)
                    val openingLabel = matchedOp?.let { if (isTR) it.nameTR else it.nameEN }
                    val comment = makeComment(step.san, bestMoveSAN, cls, evalBefore, evalAfter, openingLabel, isTR)

                    val item = AnalyzedMove(
                        ply = step.ply,
                        color = step.color,
                        moveNumber = step.moveNumber,
                        san = step.san,
                        uci = step.move.uci,
                        fromSquare = step.move.from,
                        toSquare = step.move.to,
                        fenBefore = step.fenBefore,
                        fenAfter = step.fenAfter,
                        clockText = step.clockText,
                        evalBefore = evalBefore,
                        evalAfter = evalAfter,
                        bestMoveUCI = bestMoveUCI,
                        bestMoveSAN = bestMoveSAN,
                        bestLineUCI = bestLine?.pvUCI ?: listOf(bestMoveUCI),
                        bestLineSAN = bestLine?.pvSAN ?: listOf(bestMoveSAN),
                        topLines = currentLines,
                        winPctLoss = winLoss,
                        accuracy = acc,
                        classification = cls,
                        comment = comment,
                        openingName = openingLabel
                    )

                    analyzed.add(item)
                    _liveAnalyzedMoves.value = analyzed.toList()
                    _progressCurrent.value = idx + 1

                    currentLines = afterLines
                    currentEval = evalAfter
                }

                val report = GameReviewReport(
                    depth = depth,
                    whiteStats = computeStats(analyzed.filter { it.color == PieceColor.WHITE }),
                    blackStats = computeStats(analyzed.filter { it.color == PieceColor.BLACK }),
                    analyzedMoves = analyzed,
                    openingName = latestOpening
                )
                deferred.complete(report)
            } catch (_: CancellationException) {
                deferred.complete(null)
            } finally {
                _isAnalyzing.value = false
            }
        }
        return deferred.await()
    }

    private fun extractLines(res: SFAnalysisResult, position: ChessPosition): List<EngineLineInfo> {
        if (!res.ok) return emptyList()
        val stmWhite = position.sideToMove == PieceColor.WHITE
        return res.lines.mapIndexed { i, raw ->
            val ucis = raw.pv.split(' ').filter { it.isNotBlank() }.ifEmpty { listOf(raw.bestMove) }
            val sans = position.sanLine(ucis).ifEmpty { ucis }
            val whiteCP = if (stmWhite) raw.scoreCP else -raw.scoreCP
            val mateWhite = if (raw.isMate) (if (stmWhite) raw.mateIn else -raw.mateIn) else 0
            EngineLineInfo(
                rank = i + 1,
                bestMoveUCI = raw.bestMove,
                pvUCI = ucis,
                pvSAN = sans,
                eval = EngineEval(whiteCP, raw.isMate, mateWhite)
            )
        }
    }

    private fun moveAccuracy(winLoss: Double): Double {
        val wl = maxOf(0.0, winLoss)
        return (103.1668 * exp(-0.04354 * wl) - 3.1669).coerceIn(0.0, 100.0)
    }

    private fun classify(
        isBook: Boolean,
        winLoss: Double,
        playedBest: Boolean,
        onlyGood: Boolean,
        sacrificed: Boolean,
        deliveredMate: Boolean
    ): MoveClassification {
        if (isBook) return MoveClassification.BOOK
        if (deliveredMate) return if (playedBest) MoveClassification.BEST else MoveClassification.EXCELLENT
        if (sacrificed && winLoss <= 2.2) return MoveClassification.BRILLIANT
        if (playedBest && onlyGood) return MoveClassification.GREAT
        if (playedBest || winLoss <= 0.5) return MoveClassification.BEST
        if (winLoss <= 2.0) return MoveClassification.EXCELLENT
        if (winLoss <= 5.0) return MoveClassification.GOOD
        if (winLoss <= 10.0) return MoveClassification.INACCURACY
        if (winLoss <= 20.0) return MoveClassification.MISTAKE
        return MoveClassification.BLUNDER
    }

    private fun computeStats(moves: List<AnalyzedMove>): SideReviewStats {
        val counts = mutableMapOf<String, Int>()
        MoveClassification.entries.forEach { counts[it.name] = 0 }
        var sum = 0.0
        for (m in moves) {
            counts[m.classification.name] = (counts[m.classification.name] ?: 0) + 1
            sum += m.accuracy
        }
        val avg = if (moves.isEmpty()) 0.0 else sum / moves.size
        return SideReviewStats(avg, counts)
    }

    private fun makeComment(
        san: String,
        bestSAN: String,
        cls: MoveClassification,
        evalBefore: EngineEval,
        evalAfter: EngineEval,
        openingName: String?,
        isTR: Boolean
    ): String {
        if (!isTR) {
            return when (cls) {
                MoveClassification.BOOK -> if (openingName != null) "$san is a book move ($openingName)." else "$san is a known opening move."
                MoveClassification.BRILLIANT -> "$san!! Brilliant sacrifice that keeps the advantage."
                MoveClassification.GREAT -> "$san! Great move — the only move that holds the position."
                MoveClassification.BEST -> "$san is the best move."
                MoveClassification.EXCELLENT -> "$san is an excellent move."
                MoveClassification.GOOD -> "$san is solid ($bestSAN was slightly stronger)."
                MoveClassification.INACCURACY -> "$san?! is an inaccuracy — $bestSAN was better (${evalBefore.formattedLabel} -> ${evalAfter.formattedLabel})."
                MoveClassification.MISTAKE -> "$san? is a mistake — $bestSAN was best (${evalBefore.formattedLabel} -> ${evalAfter.formattedLabel})."
                MoveClassification.BLUNDER -> "$san?? is a blunder — $bestSAN was much better (${evalBefore.formattedLabel} -> ${evalAfter.formattedLabel})."
            }
        }
        return when (cls) {
            MoveClassification.BOOK -> if (openingName != null) "$san teori hamlesi ($openingName)." else "$san bilinen bir açılış hamlesi."
            MoveClassification.BRILLIANT -> "$san!! Parlak fedakârlık — üstünlüğü koruyan yaratıcı hamle."
            MoveClassification.GREAT -> "$san! Harika — konumu tutan tek kritik hamle."
            MoveClassification.BEST -> "$san motorun seçtiği en iyi hamle."
            MoveClassification.EXCELLENT -> "$san çok güçlü bir hamle."
            MoveClassification.GOOD -> "$san sağlam bir hamle ($bestSAN biraz daha iyiydi)."
            MoveClassification.INACCURACY -> "$san?! küçük bir kusur — en iyi devam $bestSAN idi (${evalBefore.formattedLabel} → ${evalAfter.formattedLabel})."
            MoveClassification.MISTAKE -> "$san? hata — $bestSAN oynanmalıydı (${evalBefore.formattedLabel} → ${evalAfter.formattedLabel})."
            MoveClassification.BLUNDER -> "$san?? büyük hata! $bestSAN çok daha iyiydi (${evalBefore.formattedLabel} → ${evalAfter.formattedLabel})."
        }
    }
}
