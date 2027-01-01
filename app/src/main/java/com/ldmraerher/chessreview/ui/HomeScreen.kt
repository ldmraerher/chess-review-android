package com.ldmraerher.chessreview.ui

import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ldmraerher.chessreview.chess.ChessGameRecord
import com.ldmraerher.chessreview.services.AppViewModel
import com.ldmraerher.chessreview.services.L10n

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(viewModel: AppViewModel) {
    val username by viewModel.username.collectAsState()
    val games by viewModel.games.collectAsState()
    val isLoading by viewModel.isLoadingGames.collectAsState()
    val err by viewModel.errorMessage.collectAsState()
    val clipPGN by viewModel.clipboardPGN.collectAsState()
    val lang by viewModel.appLanguage.collectAsState()
    val l10n = remember(lang) { L10n(lang.resolvedIsTR()) }

    var usernameDraft by remember(username) { mutableStateOf(username) }
    var showImport by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1E1D1A))
            .padding(horizontal = 14.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                "ChessReview",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { viewModel.fetchGames() }, enabled = !isLoading) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            if (clipPGN != null) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF354230))
                            .border(1.dp, Color(0xFF81B64C).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, tint = Color(0xFF81B64C))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(l10n.clipboardDetected, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(l10n.clipboardSub, color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp)
                        }
                        Button(
                            onClick = { viewModel.acceptClipboardPGN() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81B64C), contentColor = Color.Black),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(l10n.analyzeNow, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        IconButton(onClick = { viewModel.dismissClipboardBanner() }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = null, tint = Color.White.copy(alpha = 0.6f))
                        }
                    }
                }
            }

            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF2D2B28))
                        .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = Color(0xFF81B64C),
                            modifier = Modifier.size(24.dp)
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (usernameDraft.isEmpty()) {
                                Text(
                                    if (l10n.isTR) "Chess.com kullanıcı adı (ör. hikaru)" else "Chess.com username (e.g. hikaru)",
                                    color = Color.White.copy(alpha = 0.38f),
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = usernameDraft,
                                onValueChange = { usernameDraft = it },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                                cursorBrush = SolidColor(Color(0xFF81B64C)),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    viewModel.setUsername(usernameDraft.trim())
                                    viewModel.fetchGames()
                                }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(enabled = !isLoading) {
                                    viewModel.setUsername(usernameDraft.trim())
                                    viewModel.fetchGames()
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(l10n.fetchBtn, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF94C959), Color(0xFF73A640))
                                    )
                                )
                                .alpha(if (isLoading) 0.6f else 1f)
                                .clickable(enabled = !isLoading) {
                                    viewModel.setUsername(usernameDraft.trim())
                                    viewModel.fetchGames(openLatestImmediately = true)
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.Bolt, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                Text(
                                    l10n.analyzeLatest,
                                    color = Color.Black,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .clickable { showImport = true }
                                .padding(vertical = 12.dp, horizontal = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                                Text(
                                    l10n.pastePGN,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            err?.let { msg ->
                item {
                    Text(
                        msg,
                        color = Color(0xFFF07870),
                        fontSize = 12.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Red.copy(alpha = 0.14f))
                            .padding(10.dp)
                    )
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(l10n.gamesHeader, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color(0xFF81B64C), strokeWidth = 2.dp)
                    }
                }
            }

            if (games.isEmpty()) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .padding(24.dp)
                    ) {
                        Icon(
                            Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = Color(0xFF81B64C),
                            modifier = Modifier.size(34.dp)
                        )
                        Text(l10n.emptyTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(l10n.emptyDesc, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                }
            } else {
                items(games, key = { it.id }) { game ->
                    GameRowCard(
                        game = game,
                        username = username,
                        l10n = l10n,
                        onClick = { viewModel.openAndAnalyze(game) },
                        onDelete = { viewModel.deleteGame(game) }
                    )
                }
            }
        }
    }

    if (showImport) {
        PgnImportDialog(
            l10n = l10n,
            onDismiss = { showImport = false },
            onImport = { raw -> viewModel.importFromInput(raw, openImmediately = true) }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GameRowCard(
    game: ChessGameRecord,
    username: String,
    l10n: L10n,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val won = game.userWon(username)
    val badgeColor = when (won) {
        true -> Color(0xFF81B64C)
        false -> Color(0xFFC9403B)
        null -> Color.Gray
    }
    var showDeleteMenu by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF2D2B28))
                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
                .combinedClickable(onClick = onClick, onLongClick = { showDeleteMenu = true })
                .padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(64.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(badgeColor)
            )
            Spacer(Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        timeClassLabel(game.timeClass, l10n.isTR),
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(game.perspectiveResult(username, l10n.isTR), color = badgeColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text(
                        DateUtils.getRelativeTimeSpanString(game.endTimeEpochMs).toString(),
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 10.sp
                    )
                }

                Text(
                    "${game.whiteName} (${game.whiteRating ?: "?"})  vs  ${game.blackName} (${game.blackRating ?: "?"})",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                (game.review?.openingName ?: game.openingName)?.let { op ->
                    Text(op, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                val rev = game.review
                if (rev != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            String.format(java.util.Locale.US, "%s %.1f%%", if (l10n.isTR) "Beyaz" else "White", rev.whiteStats.accuracy),
                            color = Color.Black,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.9f)).padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        Text(
                            String.format(java.util.Locale.US, "%s %.1f%%", if (l10n.isTR) "Siyah" else "Black", rev.blackStats.accuracy),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0xFF403D39)).padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Text(l10n.tapToReview, color = Color(0xFF81B64C), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        DropdownMenu(expanded = showDeleteMenu, onDismissRequest = { showDeleteMenu = false }) {
            DropdownMenuItem(
                text = { Text(l10n.deleteGame) },
                onClick = { showDeleteMenu = false; onDelete() }
            )
        }
    }
}

private fun timeClassLabel(tc: String, isTR: Boolean): String = when (tc.lowercase()) {
    "bullet" -> "⚡ Bullet"
    "blitz" -> "🔥 Blitz"
    "rapid" -> "⏱ Rapid"
    "daily" -> if (isTR) "☀️ Günlük" else "☀️ Daily"
    else -> "♟ PGN"
}
