# Sahte Konum
Uygulama gelistirme ve test icin Android sahte konum araci (Android'in resmi test saglayicisi ile).

## Ozellikler
Harita, adres/koordinat arama, mevcut konum, isinlanma, konum ve rota kaydetme, rota uzerinde yuruyus
(tek sefer / dongu / git-gel), hiz ayari, joystick (uygulama ici ve yuzen), duraklatma, bildirimden durdurma.

Harita turleri: sokak, uydu, hibrit, arazi, gece. Kayit turleri: favori, ev, is, okul, yol.
Uygulama adi Ayarlar menusunden degistirilebilir.
Yazarken yer onerisi (Photon) ve il/ilce icinde mahalle ve onemli yer listeleri (Overpass). Veri: OpenStreetMap.

## Kurulum
Gelistirici secenekleri > Sahte konum uygulamasi > Sahte Konum.

APK: Releases sekmesinden indirilir.

Imza: signing/ altindaki herkese acik AOSP test anahtari. Yalnizca test icindir.
Yol tarifi: konumdan hedefe yol (routing.openstreetmap.de), onayla yurutme.
Kesfet butonu: ilce, il veya yakin cevrede yer turleri; mesafeye gore liste ve haritada isaretler.
20 tema rengi (Ayarlar). Yakin cevre aramasi once Photon reverse, sonra Overpass.
Adres butonu: konumun adresini kopyalama ve paylasma.
Keskin uydu goruntusu; trafik lambasi ve sabit hiz kamerasi katmanlari (OpenStreetMap).
