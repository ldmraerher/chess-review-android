package com.ldmraerher.chessreview.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ldmraerher.chessreview.chess.BoardTheme
import com.ldmraerher.chessreview.chess.PlaybackSpeed
import com.ldmraerher.chessreview.services.AppLanguage
import com.ldmraerher.chessreview.services.AppViewModel
import com.ldmraerher.chessreview.services.L10n
import com.ldmraerher.chessreview.services.NotificationHelper

@Composable
fun SettingsScreen(viewModel: AppViewModel) {
    val context = LocalContext.current
    val username by viewModel.username.collectAsState()
    val depth by viewModel.analysisDepth.collectAsState()
    val threads by viewModel.engineThreads.collectAsState()
    val boardTheme by viewModel.boardTheme.collectAsState()
    val playbackSpeed by viewModel.playbackSpeed.collectAsState()
    val lang by viewModel.appLanguage.collectAsState()
    val notifs by viewModel.notificationsEnabled.collectAsState()
    val clipDetect by viewModel.clipboardAutoDetect.collectAsState()
    val l10n = remember(lang) { L10n(lang.resolvedIsTR()) }

    var usernameDraft by remember(username) { mutableStateOf(username) }
    var hasNotifPerm by remember { mutableStateOf(NotificationHelper.hasPermission(context)) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasNotifPerm = granted
        if (granted) NotificationHelper.sendTestNotification(context, l10n.isTR)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1E1D1A))
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            Text(l10n.settingsTab, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        }

        item {
            SectionCard(l10n.accountSection) {
                OutlinedTextField(
                    value = usernameDraft,
                    onValueChange = {
                        usernameDraft = it
                        viewModel.setUsername(it.trim())
                    },
                    label = { Text(l10n.usernamePlaceholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF81B64C),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                    )
                )
            }
        }

        item {
            SectionCard(l10n.engineSection) {
                Text(l10n.languageLabel, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AppLanguage.entries.forEach { opt ->
                        val sel = lang == opt
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) Color(0xFF81B64C) else Color.White.copy(alpha = 0.1f))
                                .clickable { viewModel.setAppLanguage(opt) }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(opt.displayName(l10n.isTR), color = if (sel) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${l10n.depthLabel}: $depth", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.setAnalysisDepth(depth - 1) }) { Text("-", color = Color.White, fontSize = 18.sp) }
                    TextButton(onClick = { viewModel.setAnalysisDepth(depth + 1) }) { Text("+", color = Color.White, fontSize = 18.sp) }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${l10n.threadsLabel}: $threads", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.setEngineThreads(threads - 1) }) { Text("-", color = Color.White, fontSize = 18.sp) }
                    TextButton(onClick = { viewModel.setEngineThreads(threads + 1) }) { Text("+", color = Color.White, fontSize = 18.sp) }
                }

                Text(l10n.boardThemeLabel, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BoardTheme.entries.forEach { t ->
                        val sel = boardTheme == t
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) Color(0xFF81B64C).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f))
                                .clickable { viewModel.setBoardTheme(t) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Box(Modifier.size(16.dp).background(t.lightColor))
                            Box(Modifier.size(16.dp).background(t.darkColor))
                            Spacer(Modifier.width(10.dp))
                            Text(t.displayName(l10n.isTR), color = Color.White, fontSize = 13.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(l10n.moveSpeedLabel, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    PlaybackSpeed.entries.forEach { sp ->
                        val sel = playbackSpeed == sp
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) Color(0xFF81B64C) else Color.White.copy(alpha = 0.1f))
                                .clickable { viewModel.setPlaybackSpeed(sp) }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                sp.displayName(l10n.isTR),
                                color = if (sel) Color.Black else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
                Text("${l10n.engineFooter} ${l10n.moveSpeedFooter}", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
            }
        }

        item {
            SectionCard(l10n.notifSection) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(l10n.bgNotifToggle, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(checked = notifs, onCheckedChange = { viewModel.setNotificationsEnabled(it) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(l10n.clipToggle, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(checked = clipDetect, onCheckedChange = { viewModel.setClipboardAutoDetect(it) })
                }
                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            NotificationHelper.sendTestNotification(context, l10n.isTR)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81B64C), contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(l10n.sendTestNotif, fontWeight = FontWeight.Bold)
                }
                Text(
                    if (l10n.isTR) "İpucu: Chess.com Android uygulamasında maç bitince Paylaş → ChessReview seçerek beklemeden anında analiz açabilirsin."
                    else "Tip: In the Chess.com Android app, tap Share -> ChessReview after a match for instant zero-delay analysis.",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp
                )
            }
        }

        item {
            SectionCard(l10n.aboutSection) {
                Text("Engine: Stockfish 19 (NNUE, arm64-v8a)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("License: GPL v3 (Free & Open Source)", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                Text(l10n.unofficialNote, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF302E2B))
            .padding(14.dp)
    ) {
        Text(title.uppercase(), color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
        content()
    }
}
