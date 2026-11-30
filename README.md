# İnternet Kilidi

Root gerektirmeyen, uygulama bazlı internet engelleyici (Android 8.0+).

Seçilen uygulamalar yerel bir VPN arayüzüne yönlendirilir ve paketleri hiçbir yere iletilmez.
Diğer uygulamalar VPN'e hiç girmez. Uzak sunucu yoktur, uygulamanın INTERNET izni de yoktur.

## Uygulama kilidi
Korunan uygulama açılınca seçilen başka bir uygulama öne getirilir (Erişilebilirlik hizmeti; ekran içeriği okunmaz).
Bildirimden veya uygulama içinden PIN / parmak izi ile 1 dakikalığına açılır.
Bu bir caydırıcıdır: korunan ekran kısa süre görünebilir, son uygulamalar önizlemesi ve bildirimler gizlenmez,
telefon ayarlarından hizmet kapatılabilir veya uygulama kaldırılabilir.

## Sınırlar
- Android aynı anda tek VPN'e izin verir.
- Başka bir uygulama/sistem servisi üzerinden gelen trafik (ör. Google Play Hizmetleri bildirimleri) engellenmez.
- Aynı kimliği (UID) paylaşan uygulamalar birlikte engellenir.
- "VPN olmadan bağlantıları engelle" ayarı kapalı olmalıdır.

APK, GitHub Actions ile derlenir (Releases bölümü).

## İmza
`signing/` altındaki anahtar, herkese açık AOSP test anahtarıdır. Güncellemelerin üst üste kurulabilmesi için kullanılır;
APK'nın kimden geldiğini kanıtlamaz. APK'yı yalnızca bu deponun Releases bölümünden indirin.
