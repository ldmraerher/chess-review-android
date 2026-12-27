# ChessReview Android

[English](README.md) | [Nasıl Kullanılır](HOW_TO_USE.tr.md) | [Değişiklik Günlüğü](CHANGELOG.md) | [iOS Sürümü](https://github.com/ldmraerher/chess-review-ios)

Cihaz içinde gömülü **Stockfish 19 (NNUE)** motoruyla (`arm64-v8a` JNI) çalışan, **resmi olmayan, tamamen ücretsiz ve açık kaynaklı** Android oyun sonu satranç analiz uygulaması. Abonelik, reklam veya harici sunucu gerektirmeden telefon üzerinden sınırsız maç incelemesi yapmanızı sağlar.

> **Bilgilendirme:** Bu proje bağımsız bir açık kaynak çalışmasıdır; **Chess.com ile hiçbir resmi bağlantısı, ortaklığı veya onayı yoktur.** Uygulama yalnızca Chess.com'un herkese açık salt okunur PubAPI arşivini ya da kendi aktardığınız PGN kayıtlarını kullanır.

---

## Özellikler

- **Sınırsız Cihaz İçi Analiz:** Stockfish 19 (`sf_19` + NNUE) doğrudan Android `arm64-v8a` yerel kütüphanesi olarak çalışır. Ekstra PC veya sunucu gerekmez.
- **Hamle Sınıflandırma & Doğruluk Yüzdesi:**
  - `!!` Parlak, `!` Harika, `★` En İyi, `✓` Mükemmel, `•` İyi, `📖` Kitap, `?!` Kusur, `?` Hata, `??` Büyük Hata
  - Beyaz ve Siyah için ayrı doğruluk (Accuracy %) skoru ve kategori dökümü
- **Adım Adım İnceleme Tahtası:**
  - En iyi hamle okları ve hedef kare rozetleri
  - Canlı **Eval Bar** ve parmakla gezilebilen **Üstünlük Grafiği**
  - **En İyi Devamı Gör:** Stockfish 19'un önerdiği devam yolunu tahtada adım adım oynatma
  - **Alternatif Hamle Modu:** Tahtada taş oynatarak canlı MultiPV değerlendirmesi ile farklı varyantları deneme
- **Sunucusuz Maç Aktarımı:**
  - Chess.com kullanıcı adına göre son maçları çekme
  - Doğrudan **Android Paylaş menüsü** desteği (Chess.com'da *Paylaş -> ChessReview*)
  - Pano PGN otomatik algılama ve `.pgn` dosyası açma
  - `WorkManager` ile arka planda periyodik maç kontrolü ve bildirim
- **Çift Dil Desteği:** **Türkçe** ve **İngilizce** arayüz.

## Kurulum

[Releases](https://github.com/ldmraerher/chess-review-android/releases) sayfasından `ChessReview-Android.apk` dosyasını indirip Android cihazınıza (Android 8.0+ / `arm64-v8a`) kurabilirsiniz.

Detaylı rehber için [HOW_TO_USE.tr.md](HOW_TO_USE.tr.md) dosyasına bakın.

## Lisans

[Stockfish](https://stockfishchess.org) bağlantısı nedeniyle **GNU General Public License v3.0 (GPL v3)** ile lisanslanmıştır. Daima ücretsiz ve açık kaynaklıdır.
