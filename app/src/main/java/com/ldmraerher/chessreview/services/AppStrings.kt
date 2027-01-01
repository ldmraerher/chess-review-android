package com.ldmraerher.chessreview.services

import java.util.Locale

enum class AppLanguage(val code: String) {
    AUTO("auto"),
    TURKISH("tr"),
    ENGLISH("en");

    fun resolvedIsTR(): Boolean = when (this) {
        TURKISH -> true
        ENGLISH -> false
        AUTO -> Locale.getDefault().language == "tr"
    }

    fun displayName(isTR: Boolean): String = when (this) {
        AUTO -> if (isTR) "Sistem Dili" else "System Default"
        TURKISH -> "Türkçe"
        ENGLISH -> "English"
    }
}

class L10n(val isTR: Boolean) {
    val gamesTab: String get() = if (isTR) "Maçlar" else "Games"
    val settingsTab: String get() = if (isTR) "Ayarlar" else "Settings"
    val analyzeLatest: String get() = if (isTR) "Son Maçı İncele" else "Review Latest"
    val pastePGN: String get() = if (isTR) "PGN Yapıştır" else "Paste PGN"
    val gamesHeader: String get() = if (isTR) "Son Maçlar" else "Recent Games"
    val chessComUser: String get() = if (isTR) "Chess.com Kullanıcı Adı" else "Chess.com Username"
    val fetchBtn: String get() = if (isTR) "Getir" else "Fetch"
    val emptyTitle: String get() = if (isTR) "Sınırsız Oyun İncelemesi" else "Unlimited Game Review"
    val emptyDesc: String get() = if (isTR)
        "Chess.com kullanıcı adını girip maçlarını çekebilir, Paylaş menüsünden ChessReview'u seçebilir veya PGN/link yapıştırarak Stockfish 19 ile sınırsız analiz yapabilirsin."
    else
        "Enter your Chess.com username, choose ChessReview from Share menu, or paste a PGN/game link for unlimited on-device Stockfish 19 reviews."
    val tapToReview: String get() = if (isTR) "İncelemek için dokun →" else "Tap to review →"
    val deleteGame: String get() = if (isTR) "Maçı Sil" else "Delete Game"
    val clipboardDetected: String get() = if (isTR) "Panoda maç/PGN algılandı" else "Game/PGN detected on clipboard"
    val clipboardSub: String get() = if (isTR) "Stockfish 19 ile hemen incele." else "Review immediately with Stockfish 19."
    val analyzeNow: String get() = if (isTR) "İncele" else "Review"

    val gameReviewTitle: String get() = if (isTR) "Oyun İncelemesi" else "Game Review"
    val copyPGN: String get() = if (isTR) "PGN Kopyala" else "Copy PGN"
    val copyFEN: String get() = if (isTR) "Konum FEN Kopyala" else "Copy Position FEN"
    val pgnCopied: String get() = if (isTR) "PGN panoya kopyalandı" else "PGN copied to clipboard"
    val fenCopied: String get() = if (isTR) "FEN panoya kopyalandı" else "FEN copied to clipboard"
    val hideBestArrow: String get() = if (isTR) "En İyi Okunu Gizle" else "Hide Best Arrow"
    val showBestArrow: String get() = if (isTR) "En İyi Okunu Göster" else "Show Best Arrow"
    val reanalyze: String get() = if (isTR) "Yeniden Analiz Et" else "Re-analyze"
    val stop: String get() = if (isTR) "Durdur" else "Stop"
    val viewSummary: String get() = if (isTR) "Özet & Grafik" else "Summary & Graph"
    val summaryShort: String get() = if (isTR) "Özet" else "Summary"
    val whiteAccuracy: String get() = if (isTR) "Beyaz Doğruluk" else "White Accuracy"
    val blackAccuracy: String get() = if (isTR) "Siyah Doğruluk" else "Black Accuracy"
    val waitingSummary: String get() = if (isTR)
        "Analiz tamamlandığında doğruluk oranları ve hamle dökümü burada görünecek."
    else
        "Accuracy scores and move breakdown will appear once analysis completes."
    val startPosHint: String get() = if (isTR)
        "Önemli anlara atlamak için alttaki yeşil butona bas veya hamle seç."
    else
        "Tap the green button below to jump to key moments, or step move by move."
    val nextKeyMoment: String get() = if (isTR) "Sonraki Kritik An" else "Next Key Move"
    val allMovesDone: String get() = if (isTR) "Maç Özeti" else "Game Summary"
    val showFollowUp: String get() = if (isTR) "Devamını Gör" else "Show Follow-Up"
    val retryMove: String get() = if (isTR) "Tekrar Dene" else "Retry"
    val hintBtn: String get() = if (isTR) "İpucu" else "Hint"
    val retryPrompt: String get() = if (isTR) "Daha iyi bir hamle bul!" else "Find a better move!"
    val retryCorrect: String get() = if (isTR) "Harika! En iyi hamleyi buldun." else "Great! You found the best move."
    val retryWrong: String get() = if (isTR) "Daha iyisi var — tekrar dene veya İpucu'na bas." else "There's a stronger move — try again or tap Hint."
    val bestLineLabel: String get() = if (isTR) "Önerilen hat" else "Best line"
    val followUpMode: String get() = if (isTR) "En İyi Devam" else "Best Follow-Up"
    val backToGame: String get() = if (isTR) "Maça Dön" else "Back"
    val exploreMode: String get() = if (isTR) "Serbest Keşif" else "Explore Line"
    val undo: String get() = if (isTR) "Geri Al" else "Undo"
    val calculating: String get() = if (isTR) "Hesaplanıyor..." else "Evaluating..."

    val importTitle: String get() = if (isTR) "PGN veya Bağlantı Aktar" else "Import PGN or Link"
    val importDesc: String get() = if (isTR)
        "Chess.com maç bağlantısını (https://www.chess.com/game/...) veya PGN metnini yapıştır. Analiz cihaz içinde ücretsiz çalışır."
    else
        "Paste a Chess.com game URL (https://www.chess.com/game/...) or PGN text. All analysis runs locally on your device."
    val pasteFromClip: String get() = if (isTR) "Panodan Yapıştır" else "Paste Clipboard"
    val close: String get() = if (isTR) "Kapat" else "Close"
    val invalidPGN: String get() = if (isTR) "Geçerli PGN veya Chess.com maç bağlantısı algılanamadı." else "No valid PGN or Chess.com game link found."
    val steppingStatus: String get() = if (isTR) "İlerleniyor... (Dokun = Geç)" else "Stepping... (Tap = Skip)"
    val moveSpeedLabel: String get() = if (isTR) "Hamle Oynama Hızı" else "Move Playback Speed"
    val moveSpeedFooter: String get() = if (isTR)
        "Sonraki Kritik An'a geçerken taşların hamle hamle oynama hızını belirler."
    else
        "Controls piece movement and step-by-step speed when advancing to key moments."

    val accountSection: String get() = if (isTR) "Chess.com Hesabı" else "Chess.com Account"
    val usernamePlaceholder: String get() = if (isTR) "Kullanıcı Adı" else "Username"
    val engineSection: String get() = if (isTR) "Stockfish 19 (Cihaz İçi)" else "Stockfish 19 (On-Device)"
    val depthLabel: String get() = if (isTR) "Analiz Derinliği" else "Analysis Depth"
    val threadsLabel: String get() = if (isTR) "İş Parçacığı (Threads)" else "Engine Threads"
    val boardThemeLabel: String get() = if (isTR) "Tahta Teması" else "Board Theme"
    val languageLabel: String get() = if (isTR) "Dil / Language" else "Language"
    val engineFooter: String get() = if (isTR)
        "Derinlik 12–14 mobilde hızlı (~10-20 sn), 16–18 daha yüksek doğruluk sağlar."
    else
        "Depth 12–14 is fast on mobile (~10-20s); 16–18 provides deeper accuracy."
    val notifSection: String get() = if (isTR) "Bildirimler & Paylaşım" else "Notifications & Sharing"
    val bgNotifToggle: String get() = if (isTR) "Arka Plan Maç Bildirimleri" else "Background Match Alerts"
    val clipToggle: String get() = if (isTR) "Pano PGN Otomatik Algılama" else "Clipboard PGN Auto-Detect"
    val sendTestNotif: String get() = if (isTR) "Test Bildirimi Gönder" else "Send Test Notification"
    val aboutSection: String get() = if (isTR) "Hakkında" else "About"
    val unofficialNote: String get() = if (isTR)
        "Resmi olmayan, ücretsiz ve açık kaynaklı (GPL v3) bir projedir. Chess.com ile bağlantısı yoktur."
    else
        "Unofficial, free, open-source (GPL v3) project. Not affiliated with or endorsed by Chess.com."
}
