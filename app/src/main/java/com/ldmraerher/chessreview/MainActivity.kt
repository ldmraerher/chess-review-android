package com.ldmraerher.chessreview

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.ldmraerher.chessreview.services.AppViewModel
import com.ldmraerher.chessreview.services.L10n
import com.ldmraerher.chessreview.ui.GameReviewScreen
import com.ldmraerher.chessreview.ui.HomeScreen
import com.ldmraerher.chessreview.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.handleIntent(intent)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF81B64C),
                    background = Color(0xFF252320),
                    surface = Color(0xFF302E2B)
                )
            ) {
                val activeGame by viewModel.activeGame.collectAsState()
                val lang by viewModel.appLanguage.collectAsState()
                val l10n = remember(lang) { L10n(lang.resolvedIsTR()) }
                var selectedTab by remember { mutableIntStateOf(0) }

                val currentActive = activeGame
                if (currentActive != null) {
                    GameReviewScreen(
                        initialRecord = currentActive,
                        viewModel = viewModel,
                        onClose = { viewModel.closeActiveGame() }
                    )
                } else {
                    Scaffold(
                        containerColor = Color(0xFF252320),
                        bottomBar = {
                            NavigationBar(containerColor = Color(0xFF1C1B18)) {
                                NavigationBarItem(
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    icon = { Icon(Icons.Default.GridOn, contentDescription = null) },
                                    label = { Text(l10n.gamesTab) }
                                )
                                NavigationBarItem(
                                    selected = selectedTab == 1,
                                    onClick = { selectedTab = 1 },
                                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                    label = { Text(l10n.settingsTab) }
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            if (selectedTab == 0) {
                                HomeScreen(viewModel)
                            } else {
                                SettingsScreen(viewModel)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkClipboardForPGN()
    }
}
