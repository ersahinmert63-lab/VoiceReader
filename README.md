# VoiceReader

Android için **Jetpack Compose** ile geliştirilmiş modern, Türkçe arayüzlü, uyarlanabilir (katlanabilir ekran destekli) sesli kitap okuyucu uygulaması.

## Özellikler (v2.4.0)

- **120 FPS Animasyon & Haptik Deneyim (v2.4.0)**: `AudioDock` arkasında harmonik `LivingAudioRibbon` dalgası, üst çubukta yaylı `ReadingProgressRail`, şekil değiştiren (circle → squircle) + sonar halkalı Oynat/Durdur butonu, kayan hız/paragraf sayaçları, aktif paragrafta nefes alan kenar ışıması, sıçrayan yer imi rozeti ve dokunsal (haptic) geri bildirim.

- **Yalnızca 2 TTS Motoru**:
  - **Telefon TTS**: Cihazdaki sistem ses motorları (**YerelSes TTS** kuruluysa `"Yerel AI · %100 Çevrimdışı (Önerilen)"` olarak vurgulanır).
  - **Gemini 3.8 TTS**: Google `v1beta/interactions` API üzerinden `gemini-3.8-flash-tts` ve `gemini-3.8-flash-lite-tts` desteği, canlı akış (`audio/l16`), WAV önbellekleme, konuşma tarzı (`speech_metadata`) ön ayarları ve 30+ ses seçeneği.
- **Nerede Kaldım? (AI Bölüm Özeti)**: `gemini-helium` ile spoiler vermeden son okunan bölümleri 3 kısa Türkçe madde halinde özetler.
- **Bluetooth & Kilit Ekranı Medya Kontrolü (`MediaSessionCompat`)**: Kulaklıktan tek/çift dokunuşla oynat/duraklat ve sonraki/önceki paragrafa geçiş; kilit ekranında gerçek medya kartı.
- **Alıntı, Kişisel Not & Markdown Dışa Aktarma**: Paragrafa uzun basarak yer imi ekleme, kişisel not düzenleme ve tüm notları `.md` dosyası olarak kaydetme veya paylaşma.
- **Okuma İstatistikleri & Günlük Hedef**: Günlük dinleme süresi, hedef çubuğu (`10 / 20 / 30 / 45 dk`), seri (streak), toplam süre ve aktif hıza göre kalan bölüm/kitap süresi.
- **Otomatik TR ↔ EN Dil Geçişi (YerelSes TTS)**: Metnin dilini algılayıp otomatik `yerelses-tr-m1` veya `yerelses-en-f1` sesine geçiş.
- **Aktif Cümle Vurgusu & Odak Modu**: Katmanlı cümle/kelime vurgusu ve üst/alt çubukları gizleyen tam ekran dikkatsiz okuma modu.
- **Kota Dostu Uzun Blok Modu & Otomatik Çevrimdışı Yedek**: Gemini API hatası/`429` kota aşımında otomatik **YerelSes TTS** / **Telefon TTS** geçişi.
- **Uyku Zamanlayıcısı, Yazı Tipi & Satır Aralığı**: Kapalı / 15 / 30 / 45 dk / Bölüm Sonu, son 10 saniyede kademeli ses kısma, `Serif / Sans / Mono`, `1.30×–2.00×`.
- **Kütüphane & Canlı Çeviri**: EPUB, PDF (`pdfbox-android`), TXT, yapıştırılan metin, `%` ilerleme çubukları, `gemini-helium` ile çift dilli Türkçe çeviri.
- **Katlanabilir Ekran (Oppo Find N5)**: `enableEdgeToEdge()`, `WindowInsets`, `maxWidth = 680.dp` okuma sütunu ve geniş ekranda çift panelli bölüm listesi.

## Otomatik Release APK (GitHub Actions)

`v*` etiketli her push işleminde (ör. `git tag v2.3.0 && git push origin v2.3.0`), [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml) otomatik olarak APK derler ve Releases sayfasına yükler.

## Derleme ve Kurulum

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> **Gizlilik / Güvenlik Notu:** Gemini API anahtarı kaynak kodunda yer almaz; yalnızca cihazdaki `SharedPreferences` alanında saklanır.
