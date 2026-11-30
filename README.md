# İnternet Kilidi

Root gerektirmeyen, uygulama bazlı internet engelleyici (Android 8.0+).

Seçilen uygulamalar yerel bir VPN arayüzüne yönlendirilir ve paketleri hiçbir yere iletilmez.
Diğer uygulamalar VPN'e hiç girmez. Uzak sunucu yoktur, uygulamanın INTERNET izni de yoktur.

## Sınırlar
- Android aynı anda tek VPN'e izin verir.
- Başka bir uygulama/sistem servisi üzerinden gelen trafik (ör. Google Play Hizmetleri bildirimleri) engellenmez.
- Aynı kimliği (UID) paylaşan uygulamalar birlikte engellenir.
- "VPN olmadan bağlantıları engelle" ayarı kapalı olmalıdır.

APK, GitHub Actions ile derlenir (Releases bölümü).
