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

- **Paylaş Menüsü (En Hızlı Yol):** Chess.com Android uygulamasında maç bitince **Oyunu Paylaş** diyerek **ChessReview'da Analiz Et** seçeneğine dokunun (hem Chess.com maç bağlantılarını hem PGN metin/dosyalarını anında analiz eder).
- **Pano Otomatik Algılama:** Maç bağlantısını veya PGN'i kopyalayıp ChessReview'a geçtiğinizde üstte çıkan **İncele** bildirimine dokunun.
- **Arka Plan Bildirimleri:** Ayarlar'dan bildirim izni verin. Android `WorkManager` arka planda periyodik olarak (minimum 15 dk aralıkla) yeni maçları kontrol edip bildirim gönderir.

## 4. Analiz Ekranını Kullanma

- **Sonraki Kritik An & Akıcı Oynatma:** Alt yeşil butona dokunduğunuzda taşlar ışınlanmadan hamle hamle oynayarak sonraki kritik ana (`!!`, `!`, `?!`, `?`, `??`) ilerler. Oynama hızını **Ayarlar -> Hamle Oynama Hızı** (`Yavaş`, `Normal`, `Hızlı`, `Anlık`) üzerinden değiştirebilirsiniz.
- **Detaylı Koç Anlatımı:** Hamlenin neden iyi/kötü olduğunu, hata yapıldığında rakibin bunu nasıl cezalandırabileceğini ve önerilen en iyi hamlenin mantığını gösterir.
- **Tekrar Dene & Devamını Gör:** Hatalı hamlelerde ipucu alarak en iyi hamleyi kendiniz deneyebilir veya motorun önerdiği devam yolunu tahtada oynatabilirsiniz.
- **Serbest Keşif & Özet:** Tahtada kendi hamlelerinizi oynayarak canlı Stockfish 19 değerlendirmesini görün; sağ üstteki **Özet** bölümünden doğruluk yüzdelerini inceleyin.
