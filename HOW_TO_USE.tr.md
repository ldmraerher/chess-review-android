# Nasıl Kullanılır — ChessReview Android

[English Guide](HOW_TO_USE.md) | [Ana Sayfaya Dön](README.tr.md)

## 1. APK Kurulumu

1. [Son sürümden](https://github.com/ldmraerher/chess-review-android/releases/latest) `ChessReview-Android.apk` dosyasını indirin.
2. İndirdiğiniz APK dosyasına dokunun (Android 8.0 ve üzeri, `arm64-v8a` cihazlar).
3. Gerekirse tarayıcınız veya dosya yöneticiniz için "Bilinmeyen kaynaklardan uygulama yükleme" iznini onaylayın.

## 2. Chess.com Maçlarını İnceleme

1. **ChessReview** uygulamasını açın ve **Maçlar** veya **Ayarlar** sekmesine Chess.com kullanıcı adınızı girin.
2. **Getir** veya **Son Maçı Analiz Et** butonuna dokunun.
3. Listeden bir maça bastığınızda Stockfish 19 telefonun içinde analize başlar.

> **Bilgi:** Chess.com'un herkese açık arşivi (`PubAPI`) biten bir canlı maçı birkaç dakika gecikmeli yayınlayabilir. Hiç beklemeden incelemek için aşağıdaki **Paylaş** yöntemini kullanabilirsiniz.

## 3. Beklemeden Anlık İnceleme (Paylaş Menüsü & Pano)

- **Paylaş Menüsü (En Hızlı Yol):** Chess.com Android uygulamasında maç bitince **Paylaş -> PGN Paylaş** diyerek **ChessReview** uygulamasını seçin; analiz ekranı anında açılır.
- **Pano Otomatik Algılama:** PGN'i kopyalayıp ChessReview'a geçtiğinizde üstte çıkan **Analiz Et** bildirimine dokunun.
- **Arka Plan Bildirimleri:** Ayarlar'dan bildirim izni verin. Android `WorkManager` arka planda periyodik olarak (minimum 15 dk aralıkla) yeni maçları kontrol edip bildirim gönderir.

## 4. Analiz Ekranını Kullanma

- **Alt Kontroller:** Tahtayı çevir, başa sar, geri, otomatik oynat, ileri, sona git.
- **En İyi Devamı Gör:** Stockfish'in önerdiği devam yolunu tahtada adım adım oynatın.
- **Alternatif Hamle Dene:** Tahtada kendi istediğiniz hamleleri oynayarak canlı Stockfish 19 değerlendirmesini görün; **Ana Maça Dön** ile geri dönün.
- **Özet & Doğruluk:** Beyaz ve Siyah doğruluk yüzdesini ve tüm `!! / ! / ★ / ?! / ? / ??` dağılımını inceleyin.
