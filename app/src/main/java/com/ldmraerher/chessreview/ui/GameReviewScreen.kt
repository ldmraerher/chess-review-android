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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import kotlinx.coroutines.delay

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
    val appLanguage by viewModel.appLanguage.collectAsState()
    val l10n = remember(appLanguage) { L10n(appLanguage.resolvedIsTR()) }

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
    var selectedTab by remember { mutableIntStateOf(0) }
    var isAutoPlaying by remember { mutableStateOf(false) }
    var showBestArrow by remember { mutableStateOf(true) }
    var showMenu by remember { mutableStateOf(false) }
    var toastText by remember { mutableStateOf<String?>(null) }

    var followUpUCI by remember { mutableStateOf<List<String>>(emptyList()) }
    var followUpIndex by remember { mutableIntStateOf(0) }
    var customMoves by remember { mutableStateOf<List<Triple<ChessPosition, ChessMove, String>>>(emptyList()) }

    val inFollowUp = followUpUCI.isNotEmpty() && followUpIndex > 0
    val inExplore = customMoves.isNotEmpty()

    LaunchedEffect(initialRecord.id) {
        val low = username.trim().lowercase()
        if (low.isNotEmpty() && record.blackName.lowercase() == low) {
            flipped = true
        }
    }

    LaunchedEffect(isAutoPlaying, currentPlyIndex, totalPlies) {
        if (isAutoPlaying) {
            delay(1000L)
            if (currentPlyIndex < totalPlies - 1) {
                currentPlyIndex++
            } else {
                isAutoPlaying = false
            }
        }
    }

    LaunchedEffect(toastText) {
        if (toastText != null) {
            delay(1800L)
            toastText = null
        }
    }

    BackHandler {
        isAutoPlaying = false
        viewModel.reviewEngine.cancelExplore()
        onClose()
    }

    val currentAnalyzedMove = if (currentPlyIndex in analyzedMoves.indices) analyzedMoves[currentPlyIndex] else null

    val baseGamePos = remember(currentPlyIndex, parsedGame, record.initialFEN) {
        val steps = parsedGame?.steps
        if (currentPlyIndex >= 0 && steps != null && currentPlyIndex < steps.size) {
            ChessPosition(steps[currentPlyIndex].fenAfter)
        } else {
            ChessPosition(record.initialFEN)
        }
    }

    val displayedPos = remember(baseGamePos, inExplore, customMoves, inFollowUp, followUpUCI, followUpIndex, currentAnalyzedMove) {
        if (inExplore) {
            customMoves.last().first
        } else if (inFollowUp) {
            var pos = currentAnalyzedMove?.let { ChessPosition(it.fenBefore) } ?: baseGamePos
            for (i in 0 until minOf(followUpIndex, followUpUCI.size)) {
                val res = pos.applying(followUpUCI[i]) ?: break
                pos = res.first
            }
            pos
        } else {
            baseGamePos
        }
    }

    val displayedEval = when {
        inExplore -> exploreEval ?: currentAnalyzedMove?.evalAfter ?: EngineEval.START
        inFollowUp -> exploreEval ?: currentAnalyzedMove?.topLines?.firstOrNull()?.eval ?: currentAnalyzedMove?.evalBefore ?: EngineEval.START
        currentAnalyzedMove != null -> currentAnalyzedMove.evalAfter
        else -> EngineEval.START
    }

    val activeLastMove = when {
        inExplore -> customMoves.lastOrNull()?.second
        inFollowUp -> ChessMove.fromUci(followUpUCI[followUpIndex - 1])
        currentPlyIndex >= 0 && parsedGame != null && currentPlyIndex < parsedGame.steps.size -> parsedGame.steps[currentPlyIndex].move
        else -> null
    }

    val arrows = remember(inExplore, inFollowUp, exploreLines, followUpUCI, followUpIndex, showBestArrow, currentAnalyzedMove) {
        val list = mutableListOf<BoardArrow>()
        if (inExplore) {
            exploreLines.firstOrNull()?.let { top ->
                ChessMove.fromUci(top.bestMoveUCI)?.let { m ->
                    list.add(BoardArrow(m.from, m.to, Color(0xFF3692E7)))
                }
            }
        } else if (inFollowUp) {
            if (followUpIndex < followUpUCI.size) {
                ChessMove.fromUci(followUpUCI[followUpIndex])?.let { m ->
                    list.add(BoardArrow(m.from, m.to, Color(0xFF3692E7)))
                }
            }
        } else if (showBestArrow && currentAnalyzedMove != null &&
            currentAnalyzedMove.classification != MoveClassification.BEST &&
            currentAnalyzedMove.classification != MoveClassification.BOOK
        ) {
            ChessMove.fromUci(currentAnalyzedMove.bestMoveUCI)?.let { bm ->
                if (bm.uci != currentAnalyzedMove.uci) {
                    list.add(BoardArrow(bm.from, bm.to, Color(0xFF81B64C)))
                }
            }
        }
        list
    }

    fun exitSubModes() {
        followUpUCI = emptyList()
        followUpIndex = 0
        customMoves = emptyList()
        viewModel.reviewEngine.cancelExplore()
    }

    fun copyToClipboard(text: String, msg: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("chess", text))
        toastText = msg
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF252320))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = {
                        isAutoPlaying = false
                        viewModel.reviewEngine.cancelExplore()
                        onClose()
                    },
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f))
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
                        Text(op, color = Color.White.copy(alpha = 0.68f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.White)
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(l10n.copyPGN) },
                            onClick = { showMenu = false; copyToClipboard(record.pgn, l10n.pgnCopied) }
                        )
                        DropdownMenuItem(
                            text = { Text(l10n.copyFEN) },
                            onClick = { showMenu = false; copyToClipboard(displayedPos.toFEN(), l10n.fenCopied) }
                        )
                        DropdownMenuItem(
                            text = { Text(if (showBestArrow) l10n.hideBestArrow else l10n.showBestArrow) },
                            onClick = { showMenu = false; showBestArrow = !showBestArrow }
                        )
                        DropdownMenuItem(
                            text = { Text("${l10n.reanalyze} (D$depth)") },
                            onClick = {
                                showMenu = false
                                currentPlyIndex = -1
                                exitSubModes()
                                viewModel.reanalyze(record)
                            }
                        )
                    }
                }
            }

            if (isAnalyzing) {
                val tot = maxOf(1, progressTot)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (l10n.isTR) "Stockfish 19: $progressCur / $tot hamle (D$depth)"
                            else "Stockfish 19: $progressCur / $tot moves (D$depth)",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            l10n.stop,
                            color = Color(0xFFE6912C),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { viewModel.reviewEngine.cancelAnalysis() }
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { progressCur.toFloat() / tot.toFloat() },
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF81B64C),
                        trackColor = Color.White.copy(alpha = 0.12f)
                    )
                }
            }

            // Board + EvalBar + Players
            Column(modifier = Modifier.padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PlayerBarRow(record, displayedPos, parsedGame, currentPlyIndex, isTop = true, flipped = flipped)

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val boardSide = minOf(maxWidth - 30.dp, 390.dp)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EvalBarView(eval = displayedEval, flipped = flipped, modifier = Modifier.height(boardSide))
                        ChessBoardView(
                            position = displayedPos,
                            fenKey = displayedPos.toFEN(),
                            theme = boardTheme,
                            flipped = flipped,
                            lastMove = activeLastMove,
                            badgeSquare = if (!inExplore && !inFollowUp) currentAnalyzedMove?.toSquare else null,
                            badgeClassification = if (!inExplore && !inFollowUp) currentAnalyzedMove?.classification else null,
                            arrows = arrows,
                            interactiveEnabled = true,
                            onUserMove = { move ->
                                isAutoPlaying = false
                                if (inFollowUp) { followUpUCI = emptyList(); followUpIndex = 0 }
                                val nextPos = displayedPos.applyingUnsafe(move)
                                val san = displayedPos.san(move)
                                customMoves = customMoves + Triple(nextPos, move, san)
                                viewModel.reviewEngine.analyzePositionLive(nextPos.toFEN(), maxOf(12, depth - 1), 3)
                            },
                            modifier = Modifier.size(boardSide)
                        )
                    }
                }

                PlayerBarRow(record, displayedPos, parsedGame, currentPlyIndex, isTop = false, flipped = flipped)
            }

            Spacer(Modifier.height(6.dp))

            // Coach / Follow-up / Explore banner
            Box(modifier = Modifier.padding(horizontal = 10.dp)) {
                when {
                    inExplore -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF283440))
                                .padding(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(l10n.exploreMode, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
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
                                                if (last != null) {
                                                    viewModel.reviewEngine.analyzePositionLive(last.first.toFEN(), maxOf(12, depth - 1), 3)
                                                } else {
                                                    viewModel.reviewEngine.cancelExplore()
                                                }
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
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color.White.copy(alpha = 0.9f))
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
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
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF2D392A))
                                .padding(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${l10n.followUpMode} ($followUpIndex/${followUpUCI.size})",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { if (followUpIndex > 1) followUpIndex-- else exitSubModes() },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = Color.White)
                                }
                                IconButton(
                                    onClick = { if (followUpIndex < followUpUCI.size) followUpIndex++ },
                                    enabled = followUpIndex < followUpUCI.size,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White)
                                }
                                Spacer(Modifier.width(4.dp))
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
                            currentAnalyzedMove?.let { am ->
                                Text(
                                    "${l10n.bestLineLabel}: ${am.bestLineSAN.take(6).joinToString(" ")}",
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    currentAnalyzedMove != null -> {
                        val am = currentAnalyzedMove
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF302E2B))
                                .padding(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.size(26.dp).clip(CircleShape).background(am.classification.color)
                                ) {
                                    Text(am.classification.badgeText, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    val prefix = if (am.color == PieceColor.BLACK) "... " else ""
                                    Text(
                                        "${am.moveNumber}. $prefix${am.san} — ${am.classification.title(l10n.isTR)}",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(am.comment, color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp, lineHeight = 14.sp)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (am.bestLineUCI.isNotEmpty()) {
                                    Text(
                                        l10n.showFollowUp,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(Color(0xFF81B64C))
                                            .clickable {
                                                followUpUCI = am.bestLineUCI
                                                followUpIndex = 1
                                            }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                if (am.topLines.size > 1) {
                                    val alt = am.topLines[1]
                                    Text(
                                        "Alt: ${alt.pvSAN.firstOrNull() ?: alt.bestMoveUCI} (${alt.eval.formattedLabel})",
                                        color = Color.White.copy(alpha = 0.9f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(Color.White.copy(alpha = 0.12f))
                                            .clickable {
                                                val res = ChessPosition(am.fenBefore).applying(alt.bestMoveUCI)
                                                if (res != null) {
                                                    customMoves = listOf(Triple(res.first, res.second, ChessPosition(am.fenBefore).san(res.second)))
                                                    viewModel.reviewEngine.analyzePositionLive(res.first.toFEN(), maxOf(12, depth - 1), 3)
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Text(
                            l10n.startPosHint,
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 11.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF302E2B))
                                .padding(10.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Segment switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(2.dp)
            ) {
                listOf(0 to l10n.viewReview, 1 to l10n.viewSummary).forEach { (idx, title) ->
                    val sel = selectedTab == idx
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (sel) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable { selectedTab = idx }
                            .padding(vertical = 6.dp)
                    ) {
                        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Content
            if (selectedTab == 0) {
                val steps = parsedGame?.steps ?: emptyList()
                val pairs = remember(steps) {
                    steps.chunked(2).mapIndexed { i, chunk ->
                        Triple(i * 2, chunk[0], chunk.getOrNull(1))
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (analyzedMoves.isNotEmpty()) {
                        item {
                            EvalGraphView(
                                moves = analyzedMoves,
                                currentPlyIndex = currentPlyIndex,
                                onSelectPly = { ply ->
                                    isAutoPlaying = false
                                    exitSubModes()
                                    currentPlyIndex = ply
                                }
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                    items(pairs, key = { it.first }) { (baseIdx, wStep, bStep) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "${wStep.moveNumber}.",
                                color = Color.White.copy(alpha = 0.45f),
                                fontSize = 11.sp,
                                modifier = Modifier.width(26.dp)
                            )
                            MovePill(
                                step = wStep,
                                analyzed = analyzedMoves.getOrNull(baseIdx),
                                selected = currentPlyIndex == baseIdx,
                                modifier = Modifier.weight(1f)
                            ) {
                                isAutoPlaying = false
                                exitSubModes()
                                currentPlyIndex = baseIdx
                            }
                            if (bStep != null) {
                                MovePill(
                                    step = bStep,
                                    analyzed = analyzedMoves.getOrNull(baseIdx + 1),
                                    selected = currentPlyIndex == baseIdx + 1,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    isAutoPlaying = false
                                    exitSubModes()
                                    currentPlyIndex = baseIdx + 1
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val rev = record.review
                    if (rev == null) {
                        item {
                            Text(l10n.waitingSummary, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp, modifier = Modifier.padding(16.dp))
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
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text("${rev.whiteStats.count(cls)}", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
                                Spacer(Modifier.weight(1f))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(22.dp).clip(CircleShape).background(cls.color)
                                    ) {
                                        Text(cls.badgeText, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                    }
                                    Text(cls.title(l10n.isTR), color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
                                }
                                Spacer(Modifier.weight(1f))
                                Text("${rev.blackStats.count(cls)}", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp))
                            }
                        }
                    }
                }
            }

            // Bottom Control Bar
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF1C1B18)).padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = { flipped = !flipped }) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                }
                IconButton(
                    onClick = { isAutoPlaying = false; exitSubModes(); currentPlyIndex = -1 },
                    enabled = currentPlyIndex >= 0 || inExplore || inFollowUp
                ) {
                    Icon(Icons.Default.FirstPage, contentDescription = null, tint = Color.White)
                }
                IconButton(
                    onClick = {
                        isAutoPlaying = false
                        when {
                            inExplore -> {
                                customMoves = customMoves.dropLast(1)
                                if (customMoves.isEmpty()) viewModel.reviewEngine.cancelExplore()
                            }
                            inFollowUp -> if (followUpIndex > 1) followUpIndex-- else exitSubModes()
                            currentPlyIndex >= 0 -> currentPlyIndex--
                        }
                    },
                    enabled = currentPlyIndex >= 0 || inExplore || inFollowUp
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = Color.White)
                }
                IconButton(onClick = {
                    if (isAutoPlaying) isAutoPlaying = false
                    else {
                        exitSubModes()
                        if (currentPlyIndex >= totalPlies - 1) currentPlyIndex = -1
                        isAutoPlaying = true
                    }
                }) {
                    Icon(
                        if (isAutoPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color(0xFF81B64C)
                    )
                }
                IconButton(
                    onClick = {
                        isAutoPlaying = false
                        if (inFollowUp) {
                            if (followUpIndex < followUpUCI.size) followUpIndex++
                        } else {
                            exitSubModes()
                            if (currentPlyIndex < totalPlies - 1) currentPlyIndex++
                        }
                    },
                    enabled = currentPlyIndex < totalPlies - 1 || (inFollowUp && followUpIndex < followUpUCI.size)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White)
                }
                IconButton(
                    onClick = { isAutoPlaying = false; exitSubModes(); currentPlyIndex = maxOf(-1, totalPlies - 1) },
                    enabled = currentPlyIndex < totalPlies - 1
                ) {
                    Icon(Icons.Default.LastPage, contentDescription = null, tint = Color.White)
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

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (color == PieceColor.WHITE) Color.White else Color(0xFF3A3733))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
        )
        Spacer(Modifier.width(6.dp))
        Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (elo != null) {
            Text(" ($elo)", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
        }
        if (captured.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Text(
                captured.take(7).joinToString("") { pieceChar(it) } + (if (adv > 0) " +$adv" else ""),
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
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.White.copy(alpha = 0.1f))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun MovePill(
    step: ParsedMoveStep,
    analyzed: AnalyzedMove?,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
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
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(18.dp).clip(CircleShape).background(cls.color)
            ) {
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
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(12.dp)
    ) {
        Text(name, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            String.format(java.util.Locale.US, "%.1f%%", accuracy),
            color = if (isWhite) Color.Black else Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (isWhite) Color.White else Color(0xFF3E3B37))
                .padding(horizontal = 12.dp, vertical = 4.dp)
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
