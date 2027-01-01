package com.ldmraerher.chessreview.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ldmraerher.chessreview.chess.*
import com.ldmraerher.chessreview.services.AppViewModel
import com.ldmraerher.chessreview.services.L10n
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameReviewScreen(
    initialRecord: ChessGameRecord,
    viewModel: AppViewModel,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val games by viewModel.games.collectAsState()
    val username by viewModel.username.collectAsState()
    val depth by viewModel.analysisDepth.collectAsState()
    val boardTheme by viewModel.boardTheme.collectAsState()
    val playbackSpeed by viewModel.playbackSpeed.collectAsState()
    val appLanguage by viewModel.appLanguage.collectAsState()
    val l10n = remember(appLanguage) { L10n(appLanguage.resolvedIsTR()) }
    val coroutineScope = rememberCoroutineScope()

    val isAnalyzing by viewModel.reviewEngine.isAnalyzing.collectAsState()
    val progressCur by viewModel.reviewEngine.progressCurrent.collectAsState()
    val progressTot by viewModel.reviewEngine.progressTotal.collectAsState()
    val liveMoves by viewModel.reviewEngine.liveAnalyzedMoves.collectAsState()
    val isExploringLive by viewModel.reviewEngine.isExploringLive.collectAsState()
    val exploreEval by viewModel.reviewEngine.exploreEval.collectAsState()
    val exploreLines by viewModel.reviewEngine.exploreLines.collectAsState()

    val record = remember(games, initialRecord.id) {
        games.firstOrNull { it.id == initialRecord.id } ?: initialRecord
    }
    val parsedGame = remember(record.pgn) { PGNParser.parse(record.pgn) }
    val analyzedMoves = record.review?.analyzedMoves ?: if (isAnalyzing) liveMoves else emptyList()
    val totalPlies = parsedGame?.steps?.size ?: 0

    var currentPlyIndex by remember { mutableIntStateOf(-1) }
    var flipped by remember { mutableStateOf(false) }
    var showSummarySheet by remember { mutableStateOf(false) }
    var showBestArrow by remember { mutableStateOf(true) }
    var showMenu by remember { mutableStateOf(false) }
    var toastText by remember { mutableStateOf<String?>(null) }

    var followUpUCI by remember { mutableStateOf<List<String>>(emptyList()) }
    var followUpIndex by remember { mutableIntStateOf(0) }

    var retryTargetPly by remember { mutableStateOf<Int?>(null) }
    var retryStatus by remember { mutableIntStateOf(0) } // 0=waiting, 1=correct, 2=wrong
    var retryPlayedSan by remember { mutableStateOf("") }
    var retryHintSquare by remember { mutableStateOf<Int?>(null) }

    var customMoves by remember { mutableStateOf<List<Triple<ChessPosition, ChessMove, String>>>(emptyList()) }
    var playbackJob by remember { mutableStateOf<Job?>(null) }
    var steppingTargetPly by remember { mutableStateOf<Int?>(null) }
    var lastStepDirection by remember { mutableIntStateOf(1) }
    var followUpJob by remember { mutableStateOf<Job?>(null) }
    var isPlayingFollowUp by remember { mutableStateOf(false) }

    val inFollowUp = followUpUCI.isNotEmpty() && followUpIndex > 0
    val inRetry = retryTargetPly != null
    val inExplore = customMoves.isNotEmpty() && !inRetry

    val ribbonState = rememberLazyListState()

    LaunchedEffect(initialRecord.id) {
        val low = username.trim().lowercase()
        if (low.isNotEmpty() && record.blackName.lowercase() == low) {
            flipped = true
        }
    }

    LaunchedEffect(currentPlyIndex) {
        if (currentPlyIndex >= 0 && currentPlyIndex < totalPlies) {
            ribbonState.animateScrollToItem(maxOf(0, currentPlyIndex - 1))
        }
    }

    LaunchedEffect(toastText) {
        if (toastText != null) {
            delay(1800L)
            toastText = null
        }
    }

    fun cancelPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        steppingTargetPly = null
        followUpJob?.cancel()
        followUpJob = null
        isPlayingFollowUp = false
    }

    fun exitSubModes() {
        cancelPlayback()
        followUpUCI = emptyList()
        followUpIndex = 0
        retryTargetPly = null
        retryStatus = 0
        retryPlayedSan = ""
        retryHintSquare = null
        customMoves = emptyList()
        viewModel.reviewEngine.cancelExplore()
    }

    fun navigateStepByStep(targetPly: Int) {
        cancelPlayback()
        val clamped = targetPly.coerceIn(-1, totalPlies - 1)
        val rawDelayMs = playbackSpeed.stepDelayMs
        val stepMs = maxOf(rawDelayMs, if (playbackSpeed.glideDurationMs > 0) playbackSpeed.glideDurationMs + 150L else 0L)
        if (rawDelayMs == 0L || kotlin.math.abs(clamped - currentPlyIndex) <= 1) {
            lastStepDirection = if (clamped >= currentPlyIndex) 1 else -1
            currentPlyIndex = clamped
            return
        }
        steppingTargetPly = clamped
        playbackJob = coroutineScope.launch {
            while (currentPlyIndex != clamped) {
                val dir = if (clamped > currentPlyIndex) 1 else -1
                lastStepDirection = dir
                currentPlyIndex += dir
                if (currentPlyIndex == clamped) break
                delay(stepMs)
            }
            steppingTargetPly = null
            playbackJob = null
        }
    }

    fun toggleFollowUpAutoPlay() {
        if (isPlayingFollowUp) {
            followUpJob?.cancel()
            followUpJob = null
            isPlayingFollowUp = false
            return
        }
        if (followUpUCI.isEmpty()) return
        if (followUpIndex >= followUpUCI.size) followUpIndex = 1
        val delayMs = maxOf(260L, playbackSpeed.stepDelayMs)
        isPlayingFollowUp = true
        followUpJob = coroutineScope.launch {
            while (followUpIndex < followUpUCI.size) {
                delay(delayMs)
                if (followUpIndex < followUpUCI.size) followUpIndex++
            }
            isPlayingFollowUp = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cancelPlayback()
            viewModel.reviewEngine.cancelExplore()
        }
    }

    BackHandler {
        if (showSummarySheet) {
            showSummarySheet = false
        } else {
            cancelPlayback()
            viewModel.reviewEngine.cancelExplore()
            onClose()
        }
    }

    val currentAnalyzedMove = if (currentPlyIndex in analyzedMoves.indices) analyzedMoves[currentPlyIndex] else null

    val nextKeyMomentPly = remember(currentPlyIndex, analyzedMoves, isAnalyzing, totalPlies) {
        if (analyzedMoves.isEmpty()) null
        else {
            val start = currentPlyIndex + 1
            if (start >= analyzedMoves.size) null
            else {
                var found: Int? = null
                for (i in start until analyzedMoves.size) {
                    val cls = analyzedMoves[i].classification
                    if (cls == MoveClassification.BRILLIANT ||
                        cls == MoveClassification.GREAT ||
                        cls == MoveClassification.INACCURACY ||
                        cls == MoveClassification.MISSED ||
                        cls == MoveClassification.MISTAKE ||
                        cls == MoveClassification.BLUNDER
                    ) {
                        found = i
                        break
                    }
                }
                found ?: if (!isAnalyzing && currentPlyIndex < totalPlies - 1) totalPlies - 1 else null
            }
        }
    }

    val baseGamePos = remember(currentPlyIndex, parsedGame, record.initialFEN) {
        val steps = parsedGame?.steps
        if (currentPlyIndex >= 0 && steps != null && currentPlyIndex < steps.size) {
            ChessPosition(steps[currentPlyIndex].fenAfter)
        } else {
            ChessPosition(record.initialFEN)
        }
    }

    val displayedPos = remember(baseGamePos, inRetry, retryTargetPly, inExplore, customMoves, inFollowUp, followUpUCI, followUpIndex, currentAnalyzedMove, analyzedMoves) {
        val rPly = retryTargetPly
        when {
            rPly != null && rPly < analyzedMoves.size -> customMoves.lastOrNull()?.first ?: ChessPosition(analyzedMoves[rPly].fenBefore)
            inExplore -> customMoves.last().first
            inFollowUp -> {
                var pos = currentAnalyzedMove?.let { ChessPosition(it.fenBefore) } ?: baseGamePos
                for (i in 0 until minOf(followUpIndex, followUpUCI.size)) {
                    val res = pos.applying(followUpUCI[i]) ?: break
                    pos = res.first
                }
                pos
            }
            else -> baseGamePos
        }
    }

    val displayedEval = when {
        inExplore || inRetry -> exploreEval ?: currentAnalyzedMove?.evalAfter ?: EngineEval.START
        inFollowUp -> exploreEval ?: currentAnalyzedMove?.topLines?.firstOrNull()?.eval ?: currentAnalyzedMove?.evalBefore ?: EngineEval.START
        currentAnalyzedMove != null -> currentAnalyzedMove.evalAfter
        else -> EngineEval.START
    }

    val activeLastMove = when {
        inRetry -> customMoves.lastOrNull()?.second
        inExplore -> customMoves.lastOrNull()?.second
        inFollowUp -> ChessMove.fromUci(followUpUCI[followUpIndex - 1])
        currentPlyIndex >= 0 && parsedGame != null && currentPlyIndex < parsedGame.steps.size -> parsedGame.steps[currentPlyIndex].move
        else -> null
    }

    val arrows = remember(inRetry, retryStatus, customMoves, inExplore, inFollowUp, exploreLines, followUpUCI, followUpIndex, showBestArrow, currentAnalyzedMove) {
        val list = mutableListOf<BoardArrow>()
        when {
            inRetry -> {
                if (retryStatus == 1) {
                    customMoves.lastOrNull()?.second?.let { m ->
                        list.add(BoardArrow(m.from, m.to, Color(0xFF81B64C)))
                    }
                }
            }
            inExplore -> {
                exploreLines.firstOrNull()?.let { top ->
                    ChessMove.fromUci(top.bestMoveUCI)?.let { m ->
                        list.add(BoardArrow(m.from, m.to, Color(0xFF3692E7)))
                    }
                }
            }
            inFollowUp -> {
                if (followUpIndex < followUpUCI.size) {
                    ChessMove.fromUci(followUpUCI[followUpIndex])?.let { m ->
                        list.add(BoardArrow(m.from, m.to, Color(0xFF3692E7)))
                    }
                }
            }
            showBestArrow && currentAnalyzedMove != null &&
                currentAnalyzedMove.classification != MoveClassification.BEST &&
                currentAnalyzedMove.classification != MoveClassification.BOOK -> {
                ChessMove.fromUci(currentAnalyzedMove.bestMoveUCI)?.let { bm ->
                    if (bm.uci != currentAnalyzedMove.uci) {
                        list.add(BoardArrow(bm.from, bm.to, Color(0xFF81B64C)))
                    }
                }
            }
        }
        list
    }

    fun copyToClipboard(text: String, msg: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("chess", text))
        toastText = msg
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1E1D1A))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top compact bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                IconButton(
                    onClick = {
                        viewModel.reviewEngine.cancelExplore()
                        onClose()
                    },
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.09f))
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color.White)
                }

                Spacer(Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(l10n.gameReviewTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            "SF19",
                            color = Color.Black,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF81B64C))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    (record.review?.openingName ?: record.openingName)?.let { op ->
                        Text(op, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.11f))
                        .clickable { showSummarySheet = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.BarChart, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Text(l10n.summaryShort, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.White)
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(text = { Text(l10n.copyPGN) }, onClick = { showMenu = false; copyToClipboard(record.pgn, l10n.pgnCopied) })
                        DropdownMenuItem(text = { Text(l10n.copyFEN) }, onClick = { showMenu = false; copyToClipboard(displayedPos.toFEN(), l10n.fenCopied) })
                        DropdownMenuItem(text = { Text(if (showBestArrow) l10n.hideBestArrow else l10n.showBestArrow) }, onClick = { showMenu = false; showBestArrow = !showBestArrow })
                        DropdownMenuItem(
                            text = { Text("${l10n.reanalyze} (D$depth)") },
                            onClick = { showMenu = false; currentPlyIndex = -1; exitSubModes(); viewModel.reanalyze(record) }
                        )
                    }
                }
            }

            if (isAnalyzing) {
                val tot = maxOf(1, progressTot)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        if (l10n.isTR) "Analiz: $progressCur/$tot" else "Analyzing: $progressCur/$tot",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    LinearProgressIndicator(
                        progress = { progressCur.toFloat() / tot.toFloat() },
                        modifier = Modifier.weight(1f),
                        color = Color(0xFF81B64C),
                        trackColor = Color.White.copy(alpha = 0.12f)
                    )
                    Text(
                        l10n.stop,
                        color = Color(0xFFE6912C),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { viewModel.reviewEngine.cancelAnalysis() }
                    )
                }
            }

            // Large Board + Slim EvalBar + Compact Players
            BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
                val boardSide = minOf(maxWidth - 36.dp, maxHeight * 0.54f)
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PlayerBarRow(record, displayedPos, parsedGame, currentPlyIndex, isTop = true, flipped = flipped)

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            EvalBarView(eval = displayedEval, flipped = flipped, modifier = Modifier.height(boardSide))
                            ChessBoardView(
                                boardSize = boardSide,
                                position = displayedPos,
                                fenKey = displayedPos.toFEN(),
                                theme = boardTheme,
                                flipped = flipped,
                                lastMove = activeLastMove,
                                badgeSquare = if (!inExplore && !inFollowUp && !inRetry) currentAnalyzedMove?.toSquare else null,
                                badgeClassification = if (!inExplore && !inFollowUp && !inRetry) currentAnalyzedMove?.classification else null,
                                hintSquare = retryHintSquare,
                                arrows = arrows,
                                interactiveEnabled = true,
                                animationDurationMs = playbackSpeed.glideDurationMs,
                                shouldAnimateLastMove = lastStepDirection >= 0 || inFollowUp || inExplore || inRetry,
                                onUserMove = { move ->
                                    val rPly = retryTargetPly
                                    if (rPly != null && rPly < analyzedMoves.size) {
                                        val am = analyzedMoves[rPly]
                                        val posBefore = ChessPosition(am.fenBefore)
                                        val nextPos = posBefore.applyingUnsafe(move)
                                        val san = posBefore.san(move)
                                        customMoves = listOf(Triple(nextPos, move, san))
                                        retryHintSquare = null
                                        retryPlayedSan = san
                                        retryStatus = if (move.uci == am.bestMoveUCI) 1 else 2
                                        viewModel.reviewEngine.analyzePositionLive(nextPos.toFEN(), maxOf(12, depth - 1), 3)
                                    } else {
                                        if (inFollowUp) { followUpUCI = emptyList(); followUpIndex = 0 }
                                        val nextPos = displayedPos.applyingUnsafe(move)
                                        val san = displayedPos.san(move)
                                        customMoves = customMoves + Triple(nextPos, move, san)
                                        viewModel.reviewEngine.analyzePositionLive(nextPos.toFEN(), maxOf(12, depth - 1), 3)
                                    }
                                }
                            )
                        }

                        PlayerBarRow(record, displayedPos, parsedGame, currentPlyIndex, isTop = false, flipped = flipped)
                    }

                    // Coach Card
                    Box(modifier = Modifier.padding(horizontal = 10.dp)) {
                        when {
                            inRetry -> {
                                val accent = when (retryStatus) {
                                    1 -> Color(0xFF81B64C)
                                    2 -> Color(0xFFE6912C)
                                    else -> Color(0xFF3692E7)
                                }
                                val msg = when (retryStatus) {
                                    1 -> "$retryPlayedSan — ${l10n.retryCorrect}"
                                    2 -> "$retryPlayedSan — ${l10n.retryWrong}"
                                    else -> l10n.retryPrompt
                                }
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF2B2926))
                                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                        .padding(10.dp)
                                ) {
                                    Text(msg, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val rPly = retryTargetPly
                                        if (rPly != null && rPly < analyzedMoves.size) {
                                            ChessMove.fromUci(analyzedMoves[rPly].bestMoveUCI)?.let { bm ->
                                                Text(
                                                    l10n.hintBtn,
                                                    color = Color.Black,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(7.dp))
                                                        .background(Color(0xFFF7C631))
                                                        .clickable { retryHintSquare = bm.from }
                                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                            if (retryStatus == 1) {
                                                val am = analyzedMoves[rPly]
                                                Text(
                                                    l10n.showFollowUp,
                                                    color = Color.Black,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(7.dp))
                                                        .background(Color(0xFF81B64C))
                                                        .clickable {
                                                            exitSubModes()
                                                            followUpUCI = am.bestLineUCI
                                                            followUpIndex = 1
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            l10n.backToGame,
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(Color.White.copy(alpha = 0.14f))
                                                .clickable { exitSubModes() }
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            inExplore -> {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF283440))
                                        .padding(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(l10n.exploreMode, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                        Text(
                                            l10n.undo,
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color.White.copy(alpha = 0.15f))
                                                .clickable {
                                                    if (customMoves.isNotEmpty()) {
                                                        customMoves = customMoves.dropLast(1)
                                                        val last = customMoves.lastOrNull()
                                                        if (last != null) viewModel.reviewEngine.analyzePositionLive(last.first.toFEN(), maxOf(12, depth - 1), 3)
                                                        else viewModel.reviewEngine.cancelExplore()
                                                    }
                                                }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            l10n.backToGame,
                                            color = Color.Black,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFF81B64C))
                                                .clickable { exitSubModes() }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    if (isExploringLive) {
                                        Text(l10n.calculating, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                                    } else {
                                        exploreLines.take(2).forEach { line ->
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    line.eval.formattedLabel,
                                                    color = Color.Black,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Monospace,
                                                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.9f)).padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                                Text(
                                                    line.pvSAN.take(6).joinToString(" "),
                                                    color = Color.White.copy(alpha = 0.85f),
                                                    fontSize = 11.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            inFollowUp -> {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF2D392A))
                                        .padding(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("${l10n.followUpMode} ($followUpIndex/${followUpUCI.size})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { toggleFollowUpAutoPlay() }, modifier = Modifier.size(26.dp)) {
                                            Icon(if (isPlayingFollowUp) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                                        }
                                        IconButton(onClick = {
                                            followUpJob?.cancel(); isPlayingFollowUp = false
                                            if (followUpIndex > 1) followUpIndex-- else exitSubModes()
                                        }, modifier = Modifier.size(26.dp)) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = Color.White)
                                        }
                                        IconButton(onClick = {
                                            followUpJob?.cancel(); isPlayingFollowUp = false
                                            if (followUpIndex < followUpUCI.size) followUpIndex++
                                        }, enabled = followUpIndex < followUpUCI.size, modifier = Modifier.size(26.dp)) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White)
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            l10n.backToGame,
                                            color = Color.Black,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF81B64C)).clickable { exitSubModes() }.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    currentAnalyzedMove?.let { am ->
                                        Text("${l10n.bestLineLabel}: ${am.bestLineSAN.take(6).joinToString(" ")}", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            currentAnalyzedMove != null -> {
                                val am = currentAnalyzedMove
                                val canRetry = am.classification == MoveClassification.INACCURACY ||
                                    am.classification == MoveClassification.MISSED ||
                                    am.classification == MoveClassification.MISTAKE ||
                                    am.classification == MoveClassification.BLUNDER
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(7.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 160.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF2C2A27))
                                        .border(1.dp, am.classification.color.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        .verticalScroll(rememberScrollState())
                                        .padding(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(26.dp).clip(CircleShape).background(am.classification.color)) {
                                            Text(am.classification.badgeText, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                        }
                                        val prefix = if (am.color == PieceColor.BLACK) ".." else ""
                                        Text(
                                            "${am.moveNumber}.$prefix ${am.san} · ${am.classification.title(l10n.isTR)}",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            "${am.evalBefore.formattedLabel} → ${am.evalAfter.formattedLabel}",
                                            color = Color.White.copy(alpha = 0.85f),
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = 0.09f)).padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }

                                    Text(am.comment, color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp, lineHeight = 16.sp)

                                    am.opponentPlan?.takeIf { it.isNotBlank() }?.let { oppPlan ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.Top,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFFE6732B).copy(alpha = 0.14f))
                                                .padding(7.dp)
                                        ) {
                                            Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFF28538), modifier = Modifier.size(14.dp).padding(top = 1.dp))
                                            Text(oppPlan, color = Color(0xFFFFDBB8), fontSize = 11.sp, lineHeight = 15.sp)
                                        }
                                    }

                                    am.betterIdea?.takeIf { it.isNotBlank() }?.let { better ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.Top,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF81B64C).copy(alpha = 0.14f))
                                                .padding(7.dp)
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF81B64C), modifier = Modifier.size(14.dp).padding(top = 1.dp))
                                            Text(better, color = Color(0xFFD9F2BF), fontSize = 11.sp, lineHeight = 15.sp)
                                        }
                                    }

                                    if (canRetry || (am.bestLineUCI.isNotEmpty() && am.classification != MoveClassification.BOOK)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (canRetry) {
                                                Text(
                                                    l10n.retryMove,
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(7.dp))
                                                        .background(Color(0xFF3692E7))
                                                        .clickable {
                                                            cancelPlayback()
                                                            retryTargetPly = am.ply
                                                            retryStatus = 0
                                                            retryPlayedSan = ""
                                                            retryHintSquare = null
                                                            customMoves = emptyList()
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                            if (am.bestLineUCI.isNotEmpty() && am.classification != MoveClassification.BOOK) {
                                                Text(
                                                    l10n.showFollowUp,
                                                    color = Color.Black,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(7.dp))
                                                        .background(Color(0xFF81B64C))
                                                        .clickable {
                                                            cancelPlayback()
                                                            followUpUCI = am.bestLineUCI
                                                            followUpIndex = 1
                                                            toggleFollowUpAutoPlay()
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {
                                Text(
                                    l10n.startPosHint,
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 12.sp,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF2C2A27)).padding(10.dp)
                                )
                            }
                        }
                    }

                    // Auto-scrolling Move Ribbon
                    val steps = parsedGame?.steps ?: emptyList()
                    LazyRow(
                        state = ribbonState,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.fillMaxWidth().height(34.dp)
                    ) {
                        items(steps, key = { it.ply }) { step ->
                            val am = analyzedMoves.getOrNull(step.ply)
                            val sel = currentPlyIndex == step.ply
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) Color(0xFF81B64C).copy(alpha = 0.30f) else Color.White.copy(alpha = 0.06f))
                                    .border(1.dp, if (sel) Color(0xFF81B64C) else Color.Transparent, RoundedCornerShape(8.dp))
                                    .clickable { exitSubModes(); navigateStepByStep(step.ply) }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                if (step.color == PieceColor.WHITE) {
                                    Text("${step.moveNumber}.", color = Color.White.copy(alpha = 0.45f), fontSize = 11.sp)
                                }
                                Text(step.san, color = Color.White, fontSize = 12.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                                val cls = am?.classification
                                if (cls != null && cls != MoveClassification.GOOD && cls != MoveClassification.EXCELLENT) {
                                    Text(
                                        cls.badgeText,
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(cls.color).padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Modern Chess.com Bottom Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF171614))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                IconButton(
                    onClick = { flipped = !flipped },
                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.08f))
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                }

                IconButton(
                    onClick = {
                        cancelPlayback()
                        when {
                            inRetry -> exitSubModes()
                            inExplore -> {
                                customMoves = customMoves.dropLast(1)
                                if (customMoves.isEmpty()) viewModel.reviewEngine.cancelExplore()
                            }
                            inFollowUp -> if (followUpIndex > 1) followUpIndex-- else exitSubModes()
                            currentPlyIndex >= 0 -> {
                                lastStepDirection = -1
                                currentPlyIndex--
                            }
                        }
                    },
                    enabled = currentPlyIndex >= 0 || inExplore || inFollowUp || inRetry,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.08f))
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = Color.White)
                }

                Button(
                    onClick = {
                        val activeTarget = steppingTargetPly
                        if (activeTarget != null) {
                            cancelPlayback()
                            lastStepDirection = if (activeTarget >= currentPlyIndex) 1 else -1
                            currentPlyIndex = activeTarget
                        } else {
                            val nextKey = nextKeyMomentPly
                            if (nextKey != null) {
                                exitSubModes()
                                navigateStepByStep(nextKey)
                            } else {
                                showSummarySheet = true
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81B64C), contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(42.dp)
                ) {
                    Text(
                        when {
                            steppingTargetPly != null -> l10n.steppingStatus
                            nextKeyMomentPly != null -> l10n.nextKeyMoment
                            else -> l10n.allMovesDone
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        when {
                            steppingTargetPly != null -> Icons.Default.SkipNext
                            nextKeyMomentPly != null -> Icons.Default.FastForward
                            else -> Icons.Default.BarChart
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        cancelPlayback()
                        if (inFollowUp) {
                            if (followUpIndex < followUpUCI.size) followUpIndex++
                        } else {
                            exitSubModes()
                            lastStepDirection = 1
                            if (currentPlyIndex < totalPlies - 1) currentPlyIndex++
                        }
                    },
                    enabled = currentPlyIndex < totalPlies - 1 || (inFollowUp && followUpIndex < followUpUCI.size),
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.08f))
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White)
                }
            }
        }

        if (showSummarySheet) {
            ModalBottomSheet(
                onDismissRequest = { showSummarySheet = false },
                containerColor = Color(0xFF1E1D1A)
            ) {
                val steps = parsedGame?.steps ?: emptyList()
                val pairs = remember(steps) {
                    steps.chunked(2).mapIndexed { i, chunk -> Triple(i * 2, chunk[0], chunk.getOrNull(1)) }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp)
                ) {
                    item {
                        Text(l10n.viewSummary, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    if (analyzedMoves.isNotEmpty()) {
                        item {
                            EvalGraphView(moves = analyzedMoves, currentPlyIndex = currentPlyIndex, onSelectPly = { ply ->
                                showSummarySheet = false
                                exitSubModes()
                                navigateStepByStep(ply)
                            })
                        }
                    }
                    val rev = record.review
                    if (rev == null) {
                        item {
                            Text(l10n.waitingSummary, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                        }
                    } else {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                AccuracyCard(record.whiteName, rev.whiteStats.accuracy, l10n.whiteAccuracy, isWhite = true, modifier = Modifier.weight(1f))
                                AccuracyCard(record.blackName, rev.blackStats.accuracy, l10n.blackAccuracy, isWhite = false, modifier = Modifier.weight(1f))
                            }
                        }
                        items(MoveClassification.entries) { cls ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("${rev.whiteStats.count(cls)}", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
                                Spacer(Modifier.weight(1f))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(22.dp).clip(CircleShape).background(cls.color)) {
                                        Text(cls.badgeText, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    }
                                    Text(cls.title(l10n.isTR), color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
                                }
                                Spacer(Modifier.weight(1f))
                                Text("${rev.blackStats.count(cls)}", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
                            }
                        }
                    }
                    items(pairs, key = { it.first }) { (baseIdx, wStep, bStep) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${wStep.moveNumber}.", color = Color.White.copy(alpha = 0.45f), fontSize = 11.sp, modifier = Modifier.width(26.dp))
                            MovePill(wStep, analyzedMoves.getOrNull(baseIdx), currentPlyIndex == baseIdx, Modifier.weight(1f)) {
                                showSummarySheet = false; exitSubModes(); navigateStepByStep(baseIdx)
                            }
                            if (bStep != null) {
                                MovePill(bStep, analyzedMoves.getOrNull(baseIdx + 1), currentPlyIndex == baseIdx + 1, Modifier.weight(1f)) {
                                    showSummarySheet = false; exitSubModes(); navigateStepByStep(baseIdx + 1)
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        toastText?.let { msg ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF81B64C))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(msg, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun PlayerBarRow(
    record: ChessGameRecord,
    position: ChessPosition,
    parsed: ParsedPGNGame?,
    currentPlyIndex: Int,
    isTop: Boolean,
    flipped: Boolean
) {
    val color = if (isTop) (if (flipped) PieceColor.WHITE else PieceColor.BLACK) else (if (flipped) PieceColor.BLACK else PieceColor.WHITE)
    val name = if (color == PieceColor.WHITE) record.whiteName else record.blackName
    val elo = if (color == PieceColor.WHITE) record.whiteRating else record.blackRating
    val cap = position.capturedPieces()
    val captured = if (color == PieceColor.WHITE) cap.whiteCaptured else cap.blackCaptured
    val adv = if (color == PieceColor.WHITE) cap.whiteAdvantage else -cap.whiteAdvantage

    val clock = remember(parsed, currentPlyIndex, color) {
        val steps = parsed?.steps ?: return@remember null
        val limit = maxOf(0, currentPlyIndex)
        for (i in minOf(limit, steps.size - 1) downTo 0) {
            if (steps[i].color == color && steps[i].clockText != null) return@remember steps[i].clockText
        }
        null
    }

    val isTurnToMove = position.sideToMove == color
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (color == PieceColor.WHITE) Color.White else Color(0xFF3A3733))
                .border(
                    width = if (isTurnToMove) 2.dp else 1.dp,
                    color = if (isTurnToMove) Color(0xFF81B64C) else Color.White.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(4.dp)
                )
        )
        Spacer(Modifier.width(6.dp))
        Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (elo != null) Text(" ($elo)", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
        if (captured.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Text(
                captured.take(6).joinToString("") { pieceChar(it) } + (if (adv > 0) " +$adv" else ""),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.sp,
                maxLines = 1
            )
        }
        Spacer(Modifier.weight(1f))
        if (clock != null) {
            Text(
                clock,
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = 0.1f)).padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun MovePill(step: ParsedMoveStep, analyzed: AnalyzedMove?, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) Color(0xFF81B64C).copy(alpha = 0.30f) else Color.White.copy(alpha = 0.05f))
            .border(1.dp, if (selected) Color(0xFF81B64C) else Color.Transparent, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        analyzed?.classification?.let { cls ->
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(18.dp).clip(CircleShape).background(cls.color)) {
                Text(cls.badgeText, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black)
            }
        }
        Text(step.san, color = Color.White, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
        Spacer(Modifier.weight(1f))
        analyzed?.let {
            Text(it.evalAfter.formattedLabel, color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun AccuracyCard(name: String, accuracy: Double, subtitle: String, isWhite: Boolean, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.06f)).padding(12.dp)
    ) {
        Text(name, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            String.format(java.util.Locale.US, "%.1f%%", accuracy),
            color = if (isWhite) Color.Black else Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (isWhite) Color.White else Color(0xFF3E3B37)).padding(horizontal = 12.dp, vertical = 4.dp)
        )
        Text(subtitle, color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
    }
}

private fun pieceChar(pt: PieceType): String = when (pt) {
    PieceType.PAWN -> "♟"
    PieceType.KNIGHT -> "♞"
    PieceType.BISHOP -> "♝"
    PieceType.ROOK -> "♜"
    PieceType.QUEEN -> "♛"
    PieceType.KING -> "♚"
}
