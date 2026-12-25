# English word with lock screen

Lokma: Ekran her açıldığında kilit ekranının ortasında bir İngilizce kelime gösteren kişisel Android uygulaması.

- Karta ilk dokunuş Türkçesini açar, ikincisi kartı kapatır. Kilit açılınca kart kendiliğinden gider.
- 8.498 kelime, A2, B1, B2 ve C1 etiketli. Kilit ekranında hangi seviyelerin çıkacağı seçilebilir.
- Her kelime kilit ekranında en fazla 3 kez çıkar.
- Uygulamada kaydırmalı çalışma, arama, filtre ve kendi kelimeni ekleme var.
- Bildirim göndermez, internete bağlanmaz.

Çeviriler ve seviyeler yapay zekâyla hazırlandı, resmî bir listeyle karşılaştırılmadı.

## Derleme

Android 12 (API 31) ve üstü. JDK 17, Gradle 8.9 ve Android SDK 34 gerekir.

```
gradle :app:assembleDebug :app:testDebugUnitTest
```

Kurduktan sonra telefonun erişilebilirlik ayarlarından Lokma'yı aç. Kart, kilit ekranının üstünde bu izinle gösterilir.
