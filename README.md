# VoiceReader

Android için **Jetpack Compose** ile geliştirilmiş modern, Türkçe arayüzlü, uyarlanabilir (katlanabilir ekran destekli) sesli kitap okuyucu uygulaması.

## Özellikler (v2.2.0)

- **Yalnızca 2 TTS Motoru**:
  - **Telefon TTS**: Cihazdaki sistem ses motorları (**YerelSes TTS** kuruluysa `"Yerel AI · %100 Çevrimdışı (Önerilen)"` olarak vurgulanır).
  - **Gemini 3.8 TTS**: Google `v1beta/interactions` API üzerinden `gemini-3.8-flash-tts` ve `gemini-3.8-flash-lite-tts` desteği, canlı akış (`audio/l16`), WAV önbellekleme, konuşma tarzı (`speech_metadata`) ön ayarları ve 30+ ses seçeneği.
- **Kota Dostu Uzun Blok Modu**: Birden fazla paragrafı (~3.200 karakter / 15 paragraf) tek Gemini API isteğinde seslendirir.
- **Otomatik Çevrimdışı Yedek**: Gemini API hatası, 429 kota aşımı veya eksik anahtar durumunda otomatik olarak **YerelSes TTS** / **Telefon TTS** motoruna geçer.
- **Uyku Zamanlayıcısı**: Kapalı / 15 dk / 30 dk / 45 dk / Bölüm Sonu seçenekleri, son 10 saniyede kademeli ses kısma (fade-out) ve `AudioDock` üzerinde canlı geri sayım rozeti.
- **Yer İmleri & Kitap İçi Arama**:
  - Paragrafa uzun basarak yer imi ekleme/kaldırma ve altın renkli yer imi rozeti.
  - Tüm bölümlerde Türkçe büyük/küçük harf duyarsız hızlı arama (ilk 80 eşleşme) ve tek dokunuşla atlama.
- **Okuma Görünümü & Kütüphane**:
  - 3 tema: **Gece**, **Kağıt**, **Sepya**.
  - 3 yazı tipi: **Serif · Kitap**, **Sans · Modern**, **Mono · Teknik**.
  - Yazı boyutu (`13–26 sp`) ve satır aralığı (`1.30×–2.00×`) ayarları.
  - EPUB, PDF (`pdfbox-android`), TXT ve yapıştırılan metin içe aktarma; her kitap için `%` ilerleme çubuğu.
  - `gemini-helium` ile canlı Türkçe çeviri ve çift dilli görünüm.
- **Katlanabilir Ekran (Oppo Find N5) & Performans**:
  - `enableEdgeToEdge()`, `WindowInsets`, `maxWidth = 680.dp` okuma sütunu ve geniş ekranda (≥600dp) çift panelli bölüm listesi.
  - Tüm butonlarda yaylı basma animasyonu (spring press bounce) ve 60+ FPS çizim.

## Proje Yapısı

```text
app/src/main/java/com/voicestudio/reader/
├── MainActivity.kt
├── model/ReaderModels.kt
├── data/
│   ├── SettingsStore.kt
│   ├── BookRepository.kt
│   ├── GeminiTtsClient.kt
│   └── GeminiTranslator.kt
├── audio/
│   ├── ExpressiveNarrator.kt
│   ├── DeviceTtsPlayer.kt
│   ├── GeminiAudioPlayer.kt
│   ├── PlaybackForegroundService.kt
│   └── UnifiedAudioController.kt
└── ui/
    ├── ReaderViewModel.kt
    ├── theme/ReaderPalette.kt
    ├── components/
    │   ├── AudioDock.kt
    │   └── ReaderAnimations.kt
    └── screens/
        ├── ReaderScreen.kt
        ├── TtsSettingsSheet.kt
        ├── LibraryAndChaptersSheet.kt
        └── SearchAndBookmarksSheet.kt
```

## Derleme ve Kurulum

Gereksinimler: **JDK 17**, **Android SDK (API 35)**, **Gradle 8.11.1** (wrapper dahil).

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> **Gizlilik / Güvenlik Notu:** Gemini API anahtarı kaynak kodunda yer almaz; yalnızca uygulama içi ayarlardan cihazdaki `SharedPreferences` alanına kaydedilir.
