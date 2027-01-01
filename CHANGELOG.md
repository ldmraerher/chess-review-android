# Changelog

All notable changes, bug fixes, and improvements for **ChessReview Android** are documented here.

---

## v1.3 — Alternating Animation Fix, Missed Opportunities & Counterfactual Coach

### Fixes / Hata Düzeltmeleri
- **EN:** Synchronized frame-0 piece hiding and Animatable glide lifecycle in `ChessBoard.kt` so consecutive White/Black playback steps animate one piece cleanly per turn without flicker or overlap.
- **TR:** `ChessBoard.kt` içindeki ilk kare ve kayma animasyonu senkronize edilerek peş peşe siyah-beyaz hamlelerin birbirine karışması ve sıçrama hatası düzeltildi.

### Improvements / İyileştirmeler
- **EN:** Added dedicated **Missed Win (`⊘`)** classification and multi-ply variation simulation in Coach explanations showing *what* tactic/material/mate could have been won instead.
- **TR:** **Kaçırılan Fırsat (`⊘`)** sınıfı ve çok hamleli varyant simülasyonu eklendi; "Eğer şu yerine bunu oynasaydın şunu yapıp şu taşı kazanabilirdin" şeklinde koç açıklaması ve hamle sırası göstergesi eklendi.

---

## v1.2 — Share Sheet Game Link Import, Coach Reasoning & Animated Playback

### Features & Improvements / Yenilikler & İyileştirmeler
- **EN:** Expanded Android Share Sheet (`ACTION_SEND`) and Chess.com link handling (`ACTION_VIEW`, clipboard URLs, file streams) to automatically resolve shared Chess.com live/daily game URLs using callback + TCN decoding with PubAPI archive fallback, plus updated Home screen UI.
- **TR:** Android Paylaş menüsü (`ACTION_SEND`) ve bağlantı algılama genişletildi; Chess.com'da "Oyunu Paylaş" üzerinden gelen maç linkleri (arşiv gecikmesi beklenmeden) ve PGN dosyaları doğrudan analiz edilir hale getirildi, ana ekran yenilendi.
- **EN:** Added tactical & positional **Coach Explanations** showing *why* a move works, *why* mistakes weaken the position, *how the opponent could punish them*, and *why the best move is stronger*.
- **TR:** Hamlelerin **neden iyi/kötü olduğunu**, hatalarda **rakibin bunu nasıl değerlendirebileceğini** ve **en iyi hamlenin mantığını** açıklayan taktik/konumsal Koç anlatımı eklendi.
- **EN:** Added smooth piece glide animations and **step-by-step playback** when jumping with **Next Key Moment**, plus **Move Playback Speed** control in **Settings** (`Slow`, `Normal`, `Fast`, `Instant`).
- **TR:** **Sonraki Kritik An** butonuna basıldığında taşların adım adım akıcı oynayarak ilerlemesi ve **Ayarlar -> Hamle Oynama Hızı** (`Yavaş`, `Normal`, `Hızlı`, `Anlık`) seçeneği eklendi.

---

## v1.1 — Modern Review UI, Key Moments & Retry Mode

### Improvements / İyileştirmeler
- **EN:** Enlarged chessboard with slim eval bar, added **Next Key Moment** navigation (auto-skips routine book/good moves), **Retry Move** mode with hints for mistakes/blunders, auto-scrolling move ribbon, dedicated **Summary & Graph** bottom sheet, and faster opening evaluation.
- **TR:** Tahta büyütülüp ince değerlendirme çubuğuyla modernleştirildi; sıradan hamleleri otomatik atlayan **Sonraki Kritik An** geçişi, hatalarda ipuçlu **Tekrar Dene** modu, yatay kayan hamle şeridi, **Özet & Grafik** alt penceresi ve daha hızlı açılış analizi eklendi.

---

## v1.0 — Initial Public Release

### Features / Özellikler
- **EN:** Initial Android release powered by native Stockfish 19 (`sf_19` + NNUE, `arm64-v8a` JNI), Chess.com PubAPI sync, Share-sheet PGN receiver, clipboard auto-detect, `.pgn` file opening, `WorkManager` notifications, move classifications (`!!` to `??`), accuracy percentages, eval graph, Follow-Up viewer, live Explore mode, and EN/TR localization.
- **TR:** Yerel Stockfish 19 (`sf_19` + NNUE, `arm64-v8a` JNI), Chess.com PubAPI maç çekme, Paylaş menüsü ile PGN alma, pano algılama, `.pgn` açma, `WorkManager` bildirimleri, hamle sınıflandırma (`!!` – `??`), doğruluk yüzdesi, grafik, En İyi Devam yolu ve tam TR/EN dil desteğiyle ilk sürüm.
