# Developer Assistant Pro

Android için yüzen ikonlu geliştirici inceleme aracı (Chrome DevTools benzeri). Root gerekmez.

## Özellikler
- Yüzen sürüklenebilir `</>` baloncuğu ve menü
- İncele: sınıf, ID, metin, boyut (dp/px), konum, üst öğeye göre boşluklar, yazı boyutu (Android 13+)
- Yerleşim sınırları, 8dp ızgara, sürükleyerek cetvel
- Renk seçici (ekran görüntüsünden HEX/RGB, Android 11+)
- Görünüm ağacı (Compose/Flutter dahil, erişilebilirlik bilgisi kadar)
- Uygulama bilgisi, sistem/ağ izleme, logcat, metin raporu paylaşma

## GitHub'da derleme
1. Bu klasörün tüm içeriğini (`.github` dahil) bir GitHub deposuna yükleyin.
2. **Actions → APK Derle** çalışır (push ile otomatik, ya da *Run workflow*).
3. Bitince çalıştırmanın altındaki **Artifacts → DeveloperAssistantPro-debug** dosyasını indirin, içindeki APK'yı kurun.
4. `v1.0.0` gibi bir etiket (tag) atarsanız APK ayrıca **Releases** bölümüne eklenir.

Yerelde: `gradle assembleDebug` (Gradle 8.9, JDK 17, Android SDK 34).

## Kurulum sonrası
Ayarlar → Erişilebilirlik → Developer Assistant Pro → Aç.
Android 13+ için gerekirse: Uygulama bilgisi → ⋮ → *Kısıtlı ayarlara izin ver*.

Tüm logcat: `adb shell pm grant com.devassist.pro android.permission.READ_LOGS`
