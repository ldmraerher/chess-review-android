package com.ldmraerher.chessreview.services

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ldmraerher.chessreview.chess.BoardTheme
import com.ldmraerher.chessreview.chess.ChessGameRecord
import com.ldmraerher.chessreview.chess.PGNParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.io.File

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("chessreview_prefs", Context.MODE_PRIVATE)
    private val cacheFile = File(application.filesDir, "chessreview_games_v1.json")

    val reviewEngine = ReviewEngine()

    private val _username = MutableStateFlow(prefs.getString("username", "") ?: "")
    val username: StateFlow<String> = _username.asStateFlow()

    private val _analysisDepth = MutableStateFlow(prefs.getInt("analysisDepth", 14).coerceIn(10, 20))
    val analysisDepth: StateFlow<Int> = _analysisDepth.asStateFlow()

    private val _engineThreads = MutableStateFlow(prefs.getInt("engineThreads", 2).coerceIn(1, 4))
    val engineThreads: StateFlow<Int> = _engineThreads.asStateFlow()

    private val _boardTheme = MutableStateFlow(
        runCatching { BoardTheme.valueOf(prefs.getString("boardTheme", BoardTheme.CLASSIC_GREEN.name)!!) }
            .getOrDefault(BoardTheme.CLASSIC_GREEN)
    )
    val boardTheme: StateFlow<BoardTheme> = _boardTheme.asStateFlow()

    private val _appLanguage = MutableStateFlow(
        AppLanguage.entries.firstOrNull { it.code == prefs.getString("appLanguage", AppLanguage.AUTO.code) }
            ?: AppLanguage.AUTO
    )
    val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(prefs.getBoolean("notificationsEnabled", true))
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _clipboardAutoDetect = MutableStateFlow(prefs.getBoolean("clipboardAutoDetect", true))
    val clipboardAutoDetect: StateFlow<Boolean> = _clipboardAutoDetect.asStateFlow()

    private val _games = MutableStateFlow<List<ChessGameRecord>>(emptyList())
    val games: StateFlow<List<ChessGameRecord>> = _games.asStateFlow()

    private val _isLoadingGames = MutableStateFlow(false)
    val isLoadingGames: StateFlow<Boolean> = _isLoadingGames.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _activeGame = MutableStateFlow<ChessGameRecord?>(null)
    val activeGame: StateFlow<ChessGameRecord?> = _activeGame.asStateFlow()

    private val _clipboardPGN = MutableStateFlow<String?>(null)
    val clipboardPGN: StateFlow<String?> = _clipboardPGN.asStateFlow()

    private var lastIgnoredClipText: String? = null

    val l10n: L10n get() = L10n(_appLanguage.value.resolvedIsTR())

    init {
        loadCache()
        NotificationHelper.ensureChannel(application)
        NotificationHelper.schedulePeriodicCheck(application, _notificationsEnabled.value)
    }

    fun setUsername(v: String) {
        _username.value = v
        prefs.edit().putString("username", v).apply()
    }

    fun setAnalysisDepth(d: Int) {
        val clamped = d.coerceIn(10, 20)
        _analysisDepth.value = clamped
        prefs.edit().putInt("analysisDepth", clamped).apply()
    }

    fun setEngineThreads(t: Int) {
        val clamped = t.coerceIn(1, 4)
        _engineThreads.value = clamped
        prefs.edit().putInt("engineThreads", clamped).apply()
        reviewEngine.configure(clamped)
    }

    fun setBoardTheme(theme: BoardTheme) {
        _boardTheme.value = theme
        prefs.edit().putString("boardTheme", theme.name).apply()
    }

    fun setAppLanguage(lang: AppLanguage) {
        _appLanguage.value = lang
        prefs.edit().putString("appLanguage", lang.code).apply()
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        _notificationsEnabled.value = enabled
        prefs.edit().putBoolean("notificationsEnabled", enabled).apply()
        NotificationHelper.schedulePeriodicCheck(getApplication(), enabled)
    }

    fun setClipboardAutoDetect(enabled: Boolean) {
        _clipboardAutoDetect.value = enabled
        prefs.edit().putBoolean("clipboardAutoDetect", enabled).apply()
    }

    fun fetchGames(openLatestImmediately: Boolean = false) {
        val clean = _username.value.trim()
        val isTR = l10n.isTR
        if (clean.isEmpty()) {
            _errorMessage.value = if (isTR) "Önce Chess.com kullanıcı adını girin." else "Enter your Chess.com username first."
            return
        }
        viewModelScope.launch {
            _isLoadingGames.value = true
            _errorMessage.value = null
            try {
                val fetched = ChessComApi.fetchRecentGames(clean, limit = 30, isTR = isTR)
                val existingReviews = _games.value.mapNotNull { g -> g.review?.let { g.id to it } }.toMap()
                val merged = fetched.map { g -> g.copy(review = existingReviews[g.id]) }
                val manual = _games.value.filter { it.timeClass == "pgn" }
                val combined = (merged + manual).sortedByDescending { it.endTimeEpochMs }
                _games.value = combined
                fetched.firstOrNull()?.let {
                    prefs.edit().putString("lastNotifiedGameId", it.id).apply()
                }
                saveCache()
                if (openLatestImmediately) {
                    merged.firstOrNull()?.let { openAndAnalyze(it) }
                }
            } catch (e: Exception) {
                _errorMessage.value = mapApiError(e.message, isTR)
            }
            _isLoadingGames.value = false
        }
    }

    fun importPGN(pgn: String, openImmediately: Boolean = true) {
        val isTR = l10n.isTR
        val rec = PGNParser.makeRecord(pgn = pgn, timeClass = "pgn", isTR = isTR)
        if (rec == null) {
            _errorMessage.value = l10n.invalidPGN
            return
        }
        _errorMessage.value = null
        val existing = _games.value.firstOrNull { it.id == rec.id }
        if (existing != null) {
            if (openImmediately) openAndAnalyze(existing)
            return
        }
        _games.value = listOf(rec) + _games.value
        saveCache()
        if (openImmediately) openAndAnalyze(rec)
    }

    fun openAndAnalyze(game: ChessGameRecord) {
        _activeGame.value = game
        if (game.review != null) return
        val isTR = l10n.isTR
        val depth = _analysisDepth.value
        val threads = _engineThreads.value
        viewModelScope.launch {
            val report = reviewEngine.reviewGame(game, depth, threads, isTR) ?: return@launch
            val updated = game.copy(review = report)
            val list = _games.value.toMutableList()
            val idx = list.indexOfFirst { it.id == game.id }
            if (idx >= 0) list[idx] = updated else list.add(0, updated)
            _games.value = list
            if (_activeGame.value?.id == game.id) {
                _activeGame.value = updated
            }
            saveCache()
        }
    }

    fun reanalyze(game: ChessGameRecord) {
        val cleared = game.copy(review = null)
        _games.value = _games.value.map { if (it.id == game.id) cleared else it }
        openAndAnalyze(cleared)
    }

    fun closeActiveGame() {
        reviewEngine.cancelExplore()
        _activeGame.value = null
    }

    fun deleteGame(game: ChessGameRecord) {
        _games.value = _games.value.filterNot { it.id == game.id }
        saveCache()
    }

    fun checkClipboardForPGN() {
        if (!_clipboardAutoDetect.value) return
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val text = cm.primaryClip?.getItemAt(0)?.coerceToText(getApplication())?.toString()?.trim() ?: return
        if (text.isEmpty() || text == lastIgnoredClipText) return
        if (looksLikePGN(text)) {
            _clipboardPGN.value = text
        }
    }

    fun dismissClipboardBanner() {
        lastIgnoredClipText = _clipboardPGN.value
        _clipboardPGN.value = null
    }

    fun acceptClipboardPGN() {
        val pgn = _clipboardPGN.value ?: return
        dismissClipboardBanner()
        importPGN(pgn, openImmediately = true)
    }

    fun handleIntent(intent: Intent?) {
        if (intent == null) return

        val gameId = intent.getStringExtra(NotificationHelper.EXTRA_GAME_ID)
        if (!gameId.isNullOrBlank()) {
            val found = _games.value.firstOrNull { it.id == gameId }
            if (found != null) openAndAnalyze(found) else fetchGames(openLatestImmediately = true)
            return
        }

        if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_LATEST, false)) {
            fetchGames(openLatestImmediately = true)
            return
        }

        when (intent.action) {
            Intent.ACTION_SEND -> {
                val shared = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
                if (!shared.isNullOrBlank()) {
                    if (looksLikePGN(shared)) {
                        importPGN(shared, openImmediately = true)
                    }
                }
            }
            Intent.ACTION_VIEW -> {
                val uri: Uri = intent.data ?: return
                if (uri.scheme == "chessreview") {
                    when (uri.host?.lowercase()) {
                        "latest" -> fetchGames(openLatestImmediately = true)
                        "user" -> {
                            val name = uri.path?.trim('/') ?: ""
                            if (name.isNotEmpty()) {
                                setUsername(name)
                                fetchGames(openLatestImmediately = true)
                            }
                        }
                        "analyze", "import" -> {
                            val pgn = uri.getQueryParameter("pgn") ?: uri.getQueryParameter("text")
                            if (!pgn.isNullOrBlank()) importPGN(pgn, openImmediately = true)
                        }
                    }
                } else {
                    runCatching {
                        getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()?.let { text ->
                        importPGN(text, openImmediately = true)
                    }
                }
            }
        }
    }

    private fun looksLikePGN(text: String): Boolean {
        if (text.contains("[Event ") || text.contains("[White ") || text.contains("[Site \"Chess.com")) return true
        return text.contains("1.") && (text.contains("2.") || text.contains("O-O")) && text.length >= 12
    }

    private fun mapApiError(msg: String?, isTR: Boolean): String = when (msg) {
        "PLAYER_NOT_FOUND" -> if (isTR) "Chess.com kullanıcısı bulunamadı." else "Chess.com user not found."
        "NO_GAMES" -> if (isTR) "Tamamlanmış standart satranç maçı bulunamadı." else "No completed standard chess games found."
        "INVALID_USERNAME" -> if (isTR) "Geçerli bir kullanıcı adı girin." else "Enter a valid username."
        else -> if (isTR) "Ağ hatası: ${msg ?: "Bağlantı başarısız"}" else "Network error: ${msg ?: "Connection failed"}"
    }

    private fun loadCache() {
        if (!cacheFile.exists()) return
        runCatching {
            val arr = JSONArray(cacheFile.readText())
            val list = List(arr.length()) { ChessGameRecord.fromJson(arr.getJSONObject(it)) }
            _games.value = list
        }
    }

    private fun saveCache() {
        runCatching {
            val arr = JSONArray()
            _games.value.take(60).forEach { arr.put(it.toJson()) }
            cacheFile.writeText(arr.toString())
        }
    }
}
