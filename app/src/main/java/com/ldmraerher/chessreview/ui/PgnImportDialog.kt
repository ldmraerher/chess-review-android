package com.ldmraerher.chessreview.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ldmraerher.chessreview.chess.PGNParser
import com.ldmraerher.chessreview.services.ChessComApi
import com.ldmraerher.chessreview.services.L10n

@Composable
fun PgnImportDialog(
    l10n: L10n,
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    val context = LocalContext.current
    var pgnText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF262421),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text(l10n.importTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(l10n.importDesc, fontSize = 13.sp, color = Color.White.copy(alpha = 0.78f))
                OutlinedTextField(
                    value = pgnText,
                    onValueChange = { pgnText = it; errorText = null },
                    modifier = Modifier.fillMaxWidth().height(170.dp),
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color.White),
                    placeholder = { Text("[Event \"...\"]\n1. e4 e5 ...", color = Color.White.copy(alpha = 0.35f)) }
                )
                errorText?.let {
                    Text(it, color = Color(0xFFE5534B), fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val s = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                        if (!s.isNullOrBlank()) pgnText = s
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(l10n.pasteFromClip, color = Color.White)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val isLink = ChessComApi.extractChessComGameURL(pgnText) != null
                    if (!isLink && PGNParser.parse(pgnText) == null) {
                        errorText = l10n.invalidPGN
                    } else {
                        onImport(pgnText)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81B64C), contentColor = Color.Black)
            ) {
                Text(l10n.analyzeNow, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(l10n.close, color = Color.White.copy(alpha = 0.75f))
            }
        }
    )
}
