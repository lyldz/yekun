# Katkı Rehberi

Yekün'e katkı sağladığınız için teşekkürler. Proje; sade, çevrimdışı öncelikli,
reklamsız bir gelir-gider/kasa takip uygulamasıdır ve arayüz dili Türkçe'dir.

## Geliştirme ortamı

- JDK **17**, Android SDK `compileSdk`/`targetSdk` **35**.
- Gradle wrapper (8.14.3) ile gelir; ayrıca kurulum gerekmez.
- Android SDK yolu `local.properties` içindeki `sdk.dir` veya `ANDROID_HOME` ile
  belirtilir (`local.properties` sürüm kontrolüne eklenmez).

```bash
./gradlew testDebugUnitTest   # birim testleri (Robolectric)
./gradlew lintDebug           # Android lint (0 hata hedefi)
./gradlew assembleDebug       # debug APK
./gradlew assembleRelease     # imzasız release (R8 + shrink + lintVital)
```

Release imzalama yalnızca sürüm sahibinin ortamında yapılır (`KEYSTORE_*` ortam
değişkenleri); PR'larda version bump veya tag oluşturulmaz. Ayrıntılar:
[README](README.md#sürümleme-ci-ve-yayın).

## İş akışı

1. Güncel `main` üzerinden kısa ömürlü bir dal açın (`feat/...`, `fix/...`, `chore/...`).
   `main` korumalıdır; doğrudan push edilmez.
2. Değişikliği odaklı ve küçük commit'lerle hazırlayın. Commit başlıkları depodaki
   geleneğe uygun olsun (`feat:`, `fix:`, `ci:`, `docs:`, `test:`, `chore:`).
3. PR açmadan önce `testDebugUnitTest` ve `lintDebug` yeşil olmalı;
   `assembleDebug` (ve mümkünse `assembleRelease`) çalıştırılmalıdır.
4. PR şablonundaki doğrulama listesini doldurun; UI değişikliklerinde ekran görüntüsü
   veya kısa ekran kaydı ekleyin.

## Kod ilkeleri

- **Kotlin + Jetpack Compose (Material 3)**: 4×4 hesap makinesi düzeni, Buckwheat
  ergonomisi ve tek ekranlık sade yapı korunur.
- **Para ve tarih:** Tutarlar `Long` kuruş olarak tutulur; biçimlendirme
  `tr-TR`/`Locale.ROOT` kurallarına uyar (`TurkishCurrencyFormatter`, `PeriodHelper`).
  `Double`/`Float` ile para hesabı yapılmaz.
- **Veri katmanı:** Room şeması değiştiğinde migrasyon eklenir ve
  `app/schemas/.../<sürüm>.json` commit edilir; eski veriler kaybolmaz. Hata yolları
  `Result`/`runCatching` ile ele alınır, hata mesajları kullanıcıya sade Türkçe
  sunulur (ham `Exception.message` sızdırılmaz).
- **Güvenlik:** Yedek doğrulama sınırları, CSV formül enjeksiyonu koruması,
  `BackupValidator` ve güncelleme URL/allowlist + SHA-256 + APK kimlik kontrolleri
  korunmalıdır. Yeni ağ uç noktası eklemek README'deki mahremiyet notu ve allowlist
  güncellemesini gerektirir.
- **Arayüz:** Renkler `YekunTheme.colors` token'larından, yazı tipleri
  `MaterialTheme.typography`'den gelir; sayısal metinlerde `tnum` korunur. Dokunma
  hedefleri en az 48 dp, seçim durumları `selectable`/`toggleable` + semantik
  etiketlerle, animasyonlar `YekunMotion` bütçesiyle (<= 300 ms, bouncy yok) yapılır.
- **Metinler:** Arayüz Türkçe'dir (`strings.xml` yalnızca `app_name`; kaynaklar
  `localeFilters += "tr"` ile filtrelenir, `supportsRtl="false"`). Yeni kullanıcı
  metinleri Kotlin dosyalarında sabit tutulur; çeviri altyapısına geçiş ayrı bir
  refactor işidir.
- **Testler:** Davranış değişikliğinde birim testi ekleyin/güncelleyin. Testler
  Robolectric ile JVM üzerinde çalışır; cihaz/emülatör gerekmez. Yeni test
  davranışını `testDebugUnitTest` yeşil olmadan PR açmayın.

## Güvenlik

Güvenlik açıklarını genel issue olarak değil, [SECURITY.md](SECURITY.md) içindeki
özel kanaldan bildirin.

## Lisans

Depoda henüz bir `LICENSE` dosyası yoktur (bkz. README "Lisans"); lisans kararı
sahibin onayına tabidir. Katkı göndererek kodunuzun proje içinde kullanılmasına izin
vermiş olursunuz.
