<div align="center">

<img src="assets/icon.svg" width="96" height="96" alt="Yekün logosu">

# Yekün

**Çevrimdışı çalışan, reklamsız, düz mantık gelir-gider ve kasa takip uygulaması — Android için.** İnternet yalnızca isteğe bağlı Google Drive yedeği, Ayarlar'dan kapatılabilen (varsayılan açık) uygulama içi güncelleme denetimi ve döviz çeviricinin kurları için kullanılır.

[![CI](https://github.com/lyldz/yekun/actions/workflows/ci.yml/badge.svg)](https://github.com/lyldz/yekun/actions/workflows/ci.yml)
[![Sürüm](https://img.shields.io/github/v/release/lyldz/yekun?label=s%C3%BCr%C3%BCm)](https://github.com/lyldz/yekun/releases)
![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.1.21-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)

</div>

---

## Genel Bakış

**Yekün**, günlük gelir ve giderlerini tek ekranda, hesap makinesi rahatlığıyla kaydetmek isteyenler için tasarlanmış sade bir Android uygulamasıdır. Karmaşık bütçe planları, günlük harcama limitleri veya sosyal özellikler yerine tek bir işe odaklanır: kasadaki parayı dürüst ve net biçimde göstermek.

- **Kimin için?** Günlük harcamalarını ve gelirlerini hızlıca not etmek isteyen, Buckwheat ergonomisini seven, verisini öncelikle kendi cihazında tutmayı tercih eden kullanıcılar. (Android'in otomatik bulut yedeği `allowBackup=true` ile açıktır; ayrıntılar ve kapatma için [Mahremiyet Notu](#mahremiyet-notu).)
- **Hangi sorunu çözer?** Düz mantıkla **KASADA KALAN = Toplam Gelir − Toplam Gider** hesabını tek bakışta gösterir; günlük harcama limitine bölme YOK. Hesap makinesi benzeri tuş takımıyla kuruş hassasiyetinde (`Long`) gider/gelir kaydı eklemenizi, geçmişi düzenlemenizi ve dönem raporunu görmenizi sağlar.
- **Mahremiyet ve ağ:** İşlem ve etiketler cihazdaki Room veritabanında (`yekun.db`, şema v3), ayarlar DataStore'da (`yekun_settings`), Drive bağlantı bilgileri `yekun_backup_prefs` içinde saklanır. Android'in otomatik bulut yedeği ve cihaz aktarımı `backup_rules.xml` / `data_extraction_rules.xml` ile `yekun.db`, `yekun_settings` ve `yekun_backup_prefs` dosyalarını kapsar; ayrıntılar ve kapatma için [Mahremiyet Notu](#mahremiyet-notu). Yeni cihaza taşımak için isteğe bağlı olarak Android SAF ile JSON dosyası yedeği ya da yalnızca kendi Google hesabınızın gizli `appDataFolder` alanına Google Drive yedeği alabilirsiniz; zorunlu bulut hesabı yoktur. Güncelleme denetimi başarılı olduğunda yalnızca `api.github.com/repos/lyldz/yekun/releases/latest` adresine **tek istek** atılır; REST API başarısız olursa (internet yok, zaman aşımı, 403/429, 5xx, bozuk yanıt) sürüm bilgisi `github.com/lyldz/yekun/releases/latest` yönlendirmesinden, sürüm notu ise yalnızca `releases.atom` akışından alınır. Atom başarısız olursa güncelleme yine çalışır, not boş kalır; web yönlendirmesi de başarısız olursa denetim sessizce başarısız olur. Otomatik denetim Ayarlar → Güncellemeler'den kapatılabilir (varsayılan açık); **kapalıyken açılışta güncelleme isteği yapılmaz (0 istek)**. Kullanıcı kimliği, cihaz bilgisi veya telemetri gönderilmez. Döviz çevirici kurları `open.er-api.com` (`GET /v6/latest/TRY`) adresinden alınır; bu uç nokta erişilemezse aynı sağlayıcının `api.exchangerate-api.com` (`GET /v4/latest/TRY`) yedek uç noktası kullanılır. Yalnızca çevirici açıkken çağrılır, API anahtarı, kimlik, çerez veya telemetri yoktur, girdiğiniz tutar gönderilmez. Kurlar cihazda (`yekun_rates_prefs`) önbelleklenir ve çevrimdışıyken son bilinen kurlarla hesap yapılır.

### Ekran Görüntüleri

<!-- Ekran görüntüsü buraya eklenecek -->

### Kapsam Dışı (Asla Eklenmeyecekler)

- Günlük harcama limitine bölme, kategori limitleri veya karmaşık bütçe planları
- Reklam, abonelik, takipçi, sosyal akış veya liderlik tablosu
- Zorunlu bulut hesabı, dış sunucu bağımlılığı veya yapay zekâ koç

> **Kapsam notu:** Çekirdek deneyim (kayıt, Geçmiş, Rapor, CSV/JSON yedek) tamamen çevrimdışıdır. Google Drive yedeği yalnızca kullanıcı isterse, döviz kurları yalnızca çevirici açıkken, güncelleme denetimi ise varsayılan açık olmak üzere Ayarlar'dan kapatılabilir şekilde çalışır; hiçbiri zorunlu değildir.

### Mahremiyet Notu

- **Cihazda saklama:** İşlemler, etiketler, ayarlar, kurlar ve güncelleme tercihleri cihazda kalır; hesap açmak gerekmez.
- **Android otomatik yedeği:** `AndroidManifest.xml` içinde `allowBackup="true"` tanımlıdır. `backup_rules.xml` ve `data_extraction_rules.xml` kapsamında `yekun.db`, `yekun_settings` ve `yekun_backup_prefs` (Drive dosya kimliği ile son yedek zamanı/boyutu; erişim belirteci veya e-posta **yoktur**) Android'in otomatik bulut yedeğine ve cihaz aktarımına dahildir. Bunu istemiyorsanız cihaz/Google hesabı düzeyinde Android yedeklemesini kapatın; uygulama içinde ayrı bir otomatik yedek anahtarı yoktur.
- **Google Drive:** OAuth erişim belirteci yalnızca bellekte/Google Play Hizmetleri oturumunda kullanılır ve uygulama tarafından kalıcı olarak saklanmaz; Drive'a yalnızca `appDataFolder` içindeki `yekun_backup_v1.json` yazılır. E-posta adresi uygulamada tutulmaz.
- **Güncelleme denetimi:** Varsayılan olarak açıktır; Ayarlar → Güncellemeler'den kapatılabilir. Başarılı denetimde GitHub'a tek istek gider; REST hatasında sürüm web `releases/latest` yönlendirmesinden, sürüm notu ise yalnızca `releases.atom` akışından alınır. Kullanıcı kimliği, cihaz bilgisi, çerez veya telemetri gönderilmez.
- **Döviz kurları:** Yalnızca Döviz Çevirici açıkken ve yalnızca kur verisi için çağrı yapılır; girdiğiniz tutar gönderilmez.
- **Reklam/izleme yok:** Reklam SDK'sı, analitik veya çökme raporlama servisi bulunmaz.

---

## Özellikler

### Hesap Makinesi Ana Ekranı
- 4×4 Buckwheat tuş takımı düzeni: `7 8 9 ⌫`, `4 5 6`, `1 2 3`, `0 ,` ve üç satıra yayılan `✓` onay tuşu.
- Geri silme tuşuna **uzun basarak** tüm girişi temizleme; kısa basışta son karakteri silme.
- `Long` kuruş hassasiyetiyle tutar girişi (en fazla 10 tam hane ve 2 ondalık hane), `tr-TR` biçimlendirme (binlik `.`, ondalık `,`) ve `−` / `+` işaretleri.
- Tuş basışlarında, onaylama ve silme işlemlerinde haptik geri bildirim (ayarlardan kapatılabilir).
- `Gider (−)` / `Gelir (+)` geçişi; türe göre ayrı etiket kümeleri (gider: `Market`, `Fatura`, `Yemek`, `Ulaşım`, `Kırtasiye`, `Sağlık`, `Giyim`, `Diğer`; gelir: `Maaş`, `Ek Gelir`, `Diğer Gelir`), tek dokunuşla etiket seçimi ve seçili türe uygun renk paletli özel etiket ekleme (`+`, en fazla 24 karakter). Hızlı maaş gerçek `Maaş` etiketiyle kaydedilir.
- İlk açılışta boş kasa için "Maaşını girerek başla" ipucu ve hızlı maaş ekleme; ipucu kapatılabilir.

### Temalar ve OLED Parıltı
- Üç tema modu: **Buckwheat Açık** (sıcak krem zemin, adaçayı yeşili vurgu), **OLED Koyu** (`#000000` saf siyah zemin, yüksek kontrast) ve **Sistem / Dinamik** (Android 12+ duvar kağıdı renkleriyle uyumlu Material You; alt sürümlerde sistem açık/koyu moduna göre Buckwheat/OLED).
- Açılıp kapatılabilir radial parıltı (varsayılan **kapalı**): yalnız `OLED Koyu` temada bakiye metninin arkasında geniş dış halka ve sıkı iç çekirdek ışıması, dikey degrade metin ve yumuşak gölge. Sistem/Dinamik koyu temada kapalıdır.
- Bakiye durumuna göre renk vurgusu: sağlıklı (yeşil), uyarı (kalan gelirin %20'si veya altı, sarı) ve negatif (kırmızı).
- İşlem eklendiğinde, düzenlendiğinde veya silindiğinde bakiye metninde kısa nabız animasyonu.

### Geçmiş ve 12 Aylık Arşiv
- Ana ekrandaki tutamaçtan aşağı çekerek veya dokunarak açılan Geçmiş katmanı; sağ alttaki yüzen `↓` düğmesiyle kapatılır.
- Son 12 ayı gösteren yatay ay seçici; farklı yıla ait aylarda kısa yıl son eki gösterilir.
- Dönem filtresi: **Aktif Ay**, **Son 7 Gün**, **Son 14 Gün** ve **Başlangıçtan Beri**.
- Dönem özet kartı: toplam gelir, toplam gider, kalan tutar, tarih aralığı ve geçen gün sayısı.
- Güne göre gruplanmış işlem listesi; günlük net toplam ve işlem başlığı altında isteğe bağlı not.
- İşleme dokunarak tür, tutar, etiket ve not düzenleme veya silme; silinen kayıt için Snackbar üzerinden **Geri Al**.
- Rapordaki etiket satırına dokununca gelen etiket filtresi ve başlıktaki filtre çipini kapatma.

### Bütçe, Etiket Raporu ve CSV
- Ana ekrandaki cüzdan düğmesiyle açılan **Bütçe ve Rapor** sayfası.
- Dokunma veya yatay kaydırmayla **Harcanan / Kalan** arasında geçiş yapan özet kartı; yüzde rozeti ve kalan bakiye vurgusu.
- Kalan bütçe oranını gösteren dairesel ilerleme halkası ve seçili aydaki `geçen gün / toplam gün` bilgisi.
- Gider işlemlerinin etiket dağılımı: renk noktası, işlem adedi, tutar, yüzde ve oran çubuğu; satıra tıklayınca Geçmiş ilgili etiketle filtrelenir.
- Etkileşimli 12 aylık `Canvas` sütun grafiği: gelir/gider çiftleri, seçili ay vurgusu ve aya dokunarak aktif ayı değiştirme.
- **Dönem Özeti** penceresi ve seçili dönemin özetini Android paylaşım menüsüyle metin olarak paylaşma.
- Tüm işlemlerin UTF-8 BOM'lu, noktalı virgülle ayrılmış Excel uyumlu CSV dışa aktarımı; başlık seçili para biriminin simgesini kullanır: `Tarih;Ay;Tür;Etiket;Tutar (<seçili para birimi>);Tutar (Kuruş);Not` (ör. `₺` seçiliyken `Tutar (₺)`; örnek satır: `2026-12-28 14:30;2026-12;Gider;Market;-125,50;-12550;Haftalık market`). Formül karakteriyle (`=`, `+`, `-`, `@`, sekme, satır başı) başlayan serbest metin hücreleri tek tırnakla korunur; tutar sütunları sayısal kalır. Dosya `FileProvider` ile paylaşılır.

### Döviz Çevirici
- Ana ekranın üst çubuğunda, cüzdan düğmesinin yanındaki takas simgesiyle açılan **Döviz Çevirici** sayfası.
- Tutar, hesap makinesindeki girişten doldurulur (geçerli tutar yoksa `1`); virgül veya nokta ondalık ayracı, en fazla 2 ondalık.
- 40 yaygın para birimi; varsayılan kaynak uygulamanın para birimi, hedef `USD` (kaynak `USD` ise `EUR`), tek dokunuşla takas. Kuru gelmeyen birimler "kur yok" olarak işaretlenir ve seçilemez.
- İki yönlü kur satırı (küçük kurlarda 4 anlamlı basamak), kaynak ve son güncelleme zamanı; hesaplar `BigDecimal` ile yapılır.
- Kurlar [ExchangeRate-API](https://www.exchangerate-api.com) açık uç noktasından (`open.er-api.com/v6/latest/TRY`) alınır; bu uç nokta erişilemez veya geçersiz yanıt verirse aynı sağlayıcının `api.exchangerate-api.com/v4/latest/TRY` yedek uç noktası denenir. Önbellek yoksa veya 12 saatten eskiyse sayfa açılırken yenilenir, elle de yenilenebilir.
- Çevrimdışıyken son bilinen kurlarla "Çevrimdışı: son bilinen kurlar" uyarısıyla çalışmaya devam eder.
- **Sonucu tutara aktar** ile çevrilen tutar (2 ondalık) hesap makinesi girişine yazılır; yalnızca hedef birim uygulamanın para birimiyken etkindir, 10 tam haneyi aşan sonuç aktarılmaz.

### Güvenli Yedekleme ve Geri Yükleme
- `kotlinx.serialization` ile sürümlenmiş JSON yedeği (`schemaVersion` = 1; uygulama sürümü, tarih, para birimi, tema, parıltı ayarı, etiketler ve `uuid`'li işlemler). Yedek doğrulaması tutar, tarih, `uuid`, `YYYY-AA` ay anahtarı, işlem türü ve etiket adını denetler; ileri şema sürümlerini reddeder.
- Android SAF (Storage Access Framework) ile **Dosyaya Kaydet (JSON)** ve **Dosyadan Geri Yükle (JSON)**; depolama izni istenmez, önerilen dosya adı `yekun-yedek-YYYY-MM-DD.json` biçimindedir.
- Geri yükleme öncesi önizleme (yedek tarihi, işlem/etiket/ay sayısı) ve iki adımlı onay.
- İki geri yükleme modu: varsayılan **`MERGE_MISSING`** (yalnızca eksik kayıtları ekler; `uuid` ve tarih+tutar+tür+etiket parmak iziyle tekrarları atlar) ve **`REPLACE_ALL`** (mevcut işlem ve etiketleri silip yedeği yükler, para birimi/tema/parıltı ayarlarını da uygular; etiket türleri `kind` alanıyla korunur).
- Geri yükleme `Room` `withTransaction` içinde atomiktir; herhangi bir adımda hata olursa tüm değişiklikler geri alınır. `uuid` sütunu şema v2'de benzersiz dizinle korunur.
- İsteğe bağlı Google Drive yedeği: `appDataFolder` içinde `yekun_backup_v1.json` dosyası; OkHttp ile Drive API v3, `Identity.getAuthorizationClient` ile yetkilendirme, bağlantı keserken `revokeAccess`; 401 hatasında belirteci yenileyip bir kez yeniden dener.
- Drive kartında son yedek tarihi ve dosya boyutu gösterilir; Drive'dan gelen yedek indirilip doğrulandıktan sonra aynı onay akışına sunulur.
- Etiket silme, Drive bağlantısını kesme ve mevcut Drive yedeğinin üzerine yazma işlemleri onay diyaloğu ister; Drive'daki yedekler bağlantı kesildiğinde silinmez.
- Ayarlardan iki aşamalı onayla **Tüm Verileri Sıfırla**: yalnız bu cihazdaki işlemler ve özel etiketler kalıcı olarak silinir, varsayılan etiketler geri yüklenir; Drive yedeğiniz, para birimi/tema/parıltı ayarlarınız ve döviz önbelleği korunur. Geçici paylaşım kopyaları (`cache/exports`) ve indirilen güncelleme dosyaları (`files/updates`) da temizlenir.

### Uygulama İçi Güncelleme
- Açılışta soğuk başlangıçta, arayüzü bloklamadan GitHub Releases API'sinden en son sürüm denetlenir (`api.github.com/repos/lyldz/yekun/releases/latest`). **Başarılı denetimde yalnızca tek istek** atılır. REST API internet yokluğu, zaman aşımı, 403/429 hız sınırı, 5xx veya bozuk yanıtla başarısız olursa sürüm bilgisi GitHub web `releases/latest` yönlendirmesinden alınır; sürüm notu yalnızca `releases.atom` akışından okunur (**Atom sürüm tespiti yapmaz**). Atom başarısız olursa güncelleme çalışmaya devam eder, sürüm notu boş kalır; web yönlendirmesi de başarısız olursa denetim sessizce başarısız olur. **Otomatik güncelleme denetimi kapalıysa açılışta hiçbir güncelleme isteği yapılmaz** (0 istek); manuel "Güncellemeleri Denetle" yine çalışır.
- Yeni sürüm yoksa hiçbir uyarı gösterilmez; varsa ana ekranda modal olmayan bir bilgi şeridi çıkar ("Yeni sürüm mevcut: v100.xx", ör. `v100.06`). **Daha sonra** seçimi aynı sürüm için bilgi şeridini kapatır, yeni sürümde yeniden gösterilir.
- Ayarlar → Güncellemeler bölümünde mevcut sürüm, **Güncellemeleri Denetle**, son kontrol zamanı ve varsayılanı açık olan **Otomatik güncelleme denetimi** anahtarı bulunur.
- "İndir ve Kur" akışı APK'yı `filesDir/updates/` altına indirir (iptal edilebilir), aynı release'teki `.sha256` dosyasıyla SHA-256 doğrulaması yapar ve `FileProvider` üzerinden sistem kurulum ekranını açar; sessiz kurulum yapılmaz. `REQUEST_INSTALL_PACKAGES` izni yoksa kullanıcı bilgilendirilip izin ekranına yönlendirilir.

---

## Teknoloji Yığını ve Mimari

| Katman | Teknoloji |
|---|---|
| Dil / Arayüz | Kotlin 2.1.21 · Jetpack Compose (BOM 2025.06.01) · Material 3 |
| Veri | Room 2.8.5 (KSP 2.1.21-2.0.2, şema v2) · Jetpack DataStore Preferences 1.1.1 · `kotlinx.serialization` 1.8.1 |
| Bulut / Ağ | OkHttp 4.12.0 · Google Drive API v3 (`appDataFolder`) · GitHub Releases API + web/Atom yedek (güncelleme denetimi) · ExchangeRate-API v6 + v4 yedek (döviz kurları) · `play-services-auth` 21.4.0 |
| Derleme | Android Gradle Plugin 8.11.1 · Gradle 8.14.3 (wrapper) · JDK 17 |
| Test | JUnit 4 · Robolectric 4.15.1 · AndroidX Test 1.6.1 · `kotlinx-coroutines-test` 1.10.2 |

```mermaid
flowchart TD
    UI["ui/ · Compose ekranları<br/>(Hesap Makinesi, Geçmiş, Rapor, Ayarlar)"] --> VM[YekunViewModel]
    UI --> Auth["DriveAuthManager<br/>Identity.getAuthorizationClient"]
    Auth -.->|"erişim belirteci"| VM
    UI -.->|"SAF OpenDocument / CreateDocument"| SAF["Android SAF"]
    SAF --> VM
    VM --> Repo[YekunRepository]
    VM --> Backup[BackupRepository]
    VM --> Rates[ExchangeRateRepository]
    Rates --> RatePrefs[("ExchangeRatePreferences<br/>yekun_rates_prefs")]
    Rates -.->|"GET /v6/latest/TRY"| RateApi[("open.er-api.com")]
    Rates -.->|"yedek GET /v4/latest/TRY"| RateApiV4[("api.exchangerate-api.com")]
    VM --> Update[UpdateRepository]
    Update --> UpdatePrefs[("UpdatePreferences<br/>yekun_update_prefs")]
    Update -.->|"releases/latest · APK + .sha256"| GitHub[("GitHub Releases<br/>API · web/Atom yedek")]
    VM --> Domain["domain/<br/>LedgerCalculator · TurkishCurrencyFormatter<br/>PeriodHelper · DataPortability · CurrencyConverter"]
    Repo --> DB[("Room v2 · yekun.db<br/>transactions (uuid) · tags")]
    Repo --> Settings[("SettingsDataStore<br/>yekun_settings")]
    Backup --> DB
    Backup --> Settings
    Backup --> Prefs[("BackupPreferences<br/>yekun_backup_prefs")]
    Backup --> DriveClient["GoogleDriveBackupClient<br/>OkHttp · Drive API v3"]
    DriveClient -.->|"appDataFolder"| Drive[("Google Drive")]
```

```text
yekun/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   ├── schemas/com.lyldz.yekun.data.db.YekunDatabase/2.json
│   └── src/
│       ├── main/java/com/lyldz/yekun/
│       │   ├── data/          # Room, DataStore, YekunRepository
│       │   │   ├── backup/    # BackupRepository, doğrulayıcı, Drive istemcisi/yetkilendirme
│       │   │   ├── currency/  # Döviz kurları deposu ve önbelleği
│       │   │   ├── db/        # Entities, YekunDao, YekunDatabase (v2)
│       │   │   └── update/    # Güncelleme denetimi, APK indirme/doğrulama, tercihleri
│       │   ├── domain/        # Modeller, hesaplamalar, dönem, CSV/JSON
│       │   ├── ui/            # Compose ekranları, bileşenler, tema, ViewModel
│       │   ├── MainActivity.kt
│       │   └── YekunApplication.kt
│       ├── main/res/          # Vektör ikonlar, yedekleme kuralları, metinler
│       └── test/              # JUnit + Robolectric birim testleri
├── assets/icon.svg
├── gradle/libs.versions.toml  # Sürüm kataloğu
├── .github/workflows/         # CI (ci.yml) ve release (release.yml) iş akışları
├── CHANGELOG.md               # Sürüm geçmişi
├── UPGRADE_PLAN.md            # v100.06 hedefleri, kalite kapısı ve dalga planı
├── release-notes.md           # Sıradaki sürümün Türkçe release notları
└── README.md
```

---

## Kurulum

### Önkoşullar

| Gereksinim | Sürüm |
|---|---|
| JDK | 17 |
| Android SDK | `compileSdk` / `targetSdk` 35 |
| Çalışma ortamı | Android 8.0 (API 26) ve üzeri |
| Gradle | Wrapper ile gelir (8.14.3), ayrıca kurmanız gerekmez |

### Hazır APK ile

[Releases](https://github.com/lyldz/yekun/releases) sayfasından en son APK'yı indirip kurun (sürüm geçmişi: [CHANGELOG.md](CHANGELOG.md)). İlk sürüm `v100.01` **debug imzalıdır** (`yekun-v100.01-debug.apk`) ve uygulama içi güncelleyici içermez; `v100.02` ve sonrası release anahtarıyla imzalanmıştır (`yekun-v100.xx-release.apk`). `v100.01` kurulu bir cihazda imza uyuşmazlığı nedeniyle güncelleme kurulamaz: `v100.01`'i kaldırıp `v100.02` veya üzerini kurun; `v100.02` ve sonrası aynı anahtarla imzalandığından birbirinin üzerine doğrudan kurulabilir.

### Kaynaktan derleme

```bash
git clone https://github.com/lyldz/yekun.git
cd yekun

# Debug APK
./gradlew assembleDebug
# Çıktı: app/build/outputs/apk/debug/app-debug.apk

# Birim testleri
./gradlew testDebugUnitTest

# Lint (CI'da zorunlu; 0 hata beklenir)
./gradlew lintDebug

# Release APK (R8 + kaynak küçültme + lintVital açık; KEYSTORE_* yoksa imzasız)
./gradlew assembleRelease
```

Release imzalama `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` ve `KEY_PASSWORD` ortam değişkenleriyle yapılır; `KEYSTORE_FILE` tanımlı değilse release APK imzasız (`app-release-unsigned.apk`) üretilir. `v*` etiketi push edildiğinde [release iş akışı](.github/workflows/release.yml) önce tag ↔ `versionName`/`versionCode` ve tag commit'inin `origin/main` atası olduğunu doğrular, Türkçe release notunu hazırlar, `testDebugUnitTest lintDebug assembleRelease` çalıştırır, sabit `apksigner` ile sertifikayı doğrular, `.sha256` dosyasını `sha256sum -c` ile kontrol eder ve yalnız publish job'ı `gh release create` ile GitHub Releases'e yükler. Ayrıntılar: [Sürümleme, CI ve Yayın](#sürümleme-ci-ve-yayın).

Android SDK konumu `local.properties` içindeki `sdk.dir` ile veya `ANDROID_HOME` ortam değişkeniyle tanımlanır (`local.properties` git'e eklenmez).

Kaynak filtresi: `app/build.gradle.kts` içinde `androidResources.localeFilters += "tr"` tanımlıdır; kütüphanelerden gelen `tr` dışı yerelleştirmeler APK'ya dahil edilmez. Ölçüm (2026-12-28, `v100.05` → v100.06 çalışma ağacı): imzasız release APK **2.141.472 B → 1.896.728 B** (−244.744 B, ≈ −%11,4); `resources.arsc` 302.212 B → 24.728 B; APK'daki dil yapılandırması yalnız `tr` (+ varsayılan). `unitTests.isReturnDefaultValues` kaldırılmıştır; Android'e bağımlı birim testleri Robolectric ile çalışır.

---

## Sürümleme, CI ve Yayın

### Sürümleme şeması

| Öğe | Kural | Mevcut (`v100.05`) | v100.06 hedefi |
|---|---|---|---|
| `versionName` | `app/build.gradle.kts` → `defaultConfig.versionName` | `100.05` | `100.06` |
| `versionCode` | `versionName` parçaları `* 100 + parça` (`AppVersion.versionCode`) | `10005` | `10006` |
| Git etiketi | `v<versionName>` | `v100.05` | `v100.06` |
| Release asset'leri | `yekun-v<versionName>-release.apk` + `.sha256` | `yekun-v100.05-release.apk` | `yekun-v100.06-release.apk` |
| Uygulama içi güncelleme | `tag_name` → `AppVersion`; `versionCode` tag'den türetilir, `BuildConfig.VERSION_NAME` ile karşılaştırılır | — | — |

Sürüm bump'ı `app/build.gradle.kts` içindeki `versionName` ve `versionCode`'un **birlikte** güncellenmesiyle (tek `chore: sürüm ...` commit'i) yapılır; `release.yml` ikisinin birbiriyle ve tag'le uyumlu olduğunu doğrular. `v100.01` tarihsel istisnadır: `yekun-v100.01-debug.apk` debug imzalıdır. `v100.02`–`v100.05` aynı release sertifikasıyla imzalanmıştır (sertifika SHA-256: `5844d4025d309977568db52be686ef3e2dab42ec4b9c199371844f87c651c493`).

### Tag öncesi kontrol listesi

1. `app/build.gradle.kts` içinde `versionName` ve `versionCode`'u güncelleyin (ör. `100.06` / `10006`); ayrı bir commit'le `main`'e alın.
2. `CHANGELOG.md` içindeki `[100.06]` (veya `[Unreleased] — v100.06`) bloğunu ve `release-notes.md` dosyasını Türkçe olarak güncelleyin. `release-notes.md` başlığında güncel sürüm (`## Yekün v100.06`) geçmelidir; geçmiyorsa iş akışı `CHANGELOG.md` bloğuna düşer, o da yoksa release daha build başlamadan anlaşılır hatayla durur.
3. Yerelde `./gradlew testDebugUnitTest lintDebug assembleRelease` çalıştırın (release imzasız derlenir; R8/shrink/lintVital doğrulanır).
4. `main` üzerinde CI yeşil olmalı; `release-check` job'ı imzasız release derlemesini doğrulamış olmalı.
5. `git tag -a v100.06 -m "Yekün v100.06"` (veya hafif etiket) ve `git push origin v100.06`. Tag commit'i `origin/main`'in atası değilse iş akışı reddeder.

### CI ve kalite kapısı

- **CI** ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)): `main`'e push, tüm pull request'ler ve `workflow_dispatch` ile çalışır. `build` job'ı `./gradlew testDebugUnitTest lintDebug assembleDebug --continue --stacktrace` çalıştırır; test ve lint raporları (`app/build/reports/tests/testDebugUnitTest`, `app/build/test-results/testDebugUnitTest`, `app/build/reports/lint-results-debug.*`) her durumda artefakt olarak yüklenir. `main` push ve `workflow_dispatch`'te ayrı `release-check` job'ı imzasız `assembleRelease` (R8, kaynak küçültme, `lintVitalRelease`) çalıştırır ve `app-release-unsigned.apk` üretildiğini doğrular. `concurrency` aynı ref için eski koşuyu iptal eder; `timeout-minutes` 30'dur. `feat/**` push tetikleyicisi kaldırıldı; özellik dalları PR üzerinden test edilir.
- **Release** ([`.github/workflows/release.yml`](.github/workflows/release.yml)): `v*` tag push'unda çalışır. `build` job'ı `contents: read`, `publish` job'ı yalnız yayın için `contents: write` iznine sahiptir. Build job'ı tag ↔ sürüm ve tag-in-main doğrulaması, 4 keystore secret'ının erken kontrolü, `testDebugUnitTest lintDebug assembleRelease`, sabit `$ANDROID_HOME/build-tools/35.0.0/apksigner` ile imza doğrulaması, beklenen sertifika SHA-256 assert'i (`5844d402…c651c493`), `sha256sum -c` kontrolü yapar; imzalı `app-release.apk`'in varlığını ve `app-release-unsigned.apk`'in bulunmamasını doğrular. Publish job'ı artefaktları indirip `sha256sum -c` sonrası `gh release create --notes-file ... --verify-tag --latest` ile yayınlar; mevcut bir release'in üzerine yazmaz. `generate_release_notes` kapalıdır; notlar Türkçe `release-notes.md` (veya `CHANGELOG.md` bloğu) kaynağından gelir.
- **Tedarik zinciri:** Tüm action'lar tam commit SHA'sına pinlidir (`actions/checkout` v7.0.1, `actions/setup-java` v6.3.0, `gradle/actions/setup-gradle` v5.0.2, `actions/upload-artifact` v7.0.2, `actions/download-artifact` v8.0.2); `actions/checkout` `persist-credentials: false` kullanır. `gradle/actions` v6, ticari `gradle-actions-caching` bileşeni için ek lisans şartları getirdiğinden bilinçli olarak MIT lisanslı v5.0.2'de kalınmıştır; lisans kararı sahibe aittir. `.github/dependabot.yml` ile `github-actions` ve `gradle` bağımlılıkları için haftalık Dependabot PR'ları yapılandırılmıştır; Dependabot yalnız öneri PR'ı açar, otomatik merge yapmaz.
- **Wrapper bütünlüğü:** `gradle/wrapper/gradle-wrapper.properties` içinde `distributionSha256Sum` (Gradle 8.14.3: `bd711022…2c5f3531`) tanımlıdır; Gradle indirilen dağıtımı doğrular. `gradlew` ve `gradle-wrapper.jar` bu turda değiştirilmedi; Gradle 8.14.3 şablonuyla yeniden üretilmeleri önerilir (`./gradlew wrapper --gradle-version 8.14.3`) — bu komut Gradle çalıştırır ve ayrı bir bakım PR'ında yapılmalıdır.
- **Bellek/performans:** `gradle.properties` içinde `org.gradle.jvmargs=-Xmx4g`, `org.gradle.parallel=true`, `org.gradle.caching=true` tanımlıdır; `configuration-cache` bilinçli olarak kapalıdır. 2 GB veya daha az RAM'li ortamlarda `-Xmx2g` kullanın (ör. `./gradlew ... -Dorg.gradle.jvmargs=-Xmx2g`). Not: `org.gradle.caching=true`, KGP 2.1.21'in build-cache CVE'si (B-08; düzeltme Kotlin 2.4.20+) kapatılana kadar yalnız güvenilir cache ile kullanılmalıdır; CI'da setup-gradle cache'i varsayılan olarak yalnız `main`'de yazar.
- **v100.02 olayı (tarihsel not):** `v100.02` release koşusu (run `51599874467`, 2026-12-24) "Test and assemble release" adımında başarısız oldu; log erişimi 403 olduğu için kök neden doğrulanamadı ve asset'ler workflow dışında elle yüklendi. İlk otomatik başarılı yayın `v100.03`'tür. Bu nedenle release artık build/publish olarak ayrıldı, test/lint raporları başarısızlıkta da artefakt olarak saklanır ve publish öncesi doğrulamalar sıkılaştırıldı. Başarısız bir koşu için GitHub Actions'ta **Re-run failed jobs** kullanın; yayınlanmış bir tag/release'i silip yeniden push etmeyin, gerekirse `gh release upload`/`gh release edit` ile düzeltin.

---

## Google Cloud Console OAuth Kurulumu (`appDataFolder`)

Google Drive yedeklemesi, Google Identity Authorization API ve `https://www.googleapis.com/auth/drive.appdata` kapsamıyla yalnızca uygulamanın kendi gizli Drive klasörüne (`appDataFolder`) erişir. `google-services.json` gerekmez.

1. [Google Cloud Console](https://console.cloud.google.com/) üzerinde bir proje oluşturun veya mevcut projeyi seçin.
2. **APIs & Services → Library** bölümünden **Google Drive API**'yi etkinleştirin.
3. **APIs & Services → OAuth consent screen** bölümünde uygulama adı, destek e-postası ve geliştirici bilgilerini doldurun. Kapsam olarak `https://www.googleapis.com/auth/drive.appdata` ekleyin; uygulamayı test veya yayın (production) moduna alın.
4. **APIs & Services → Credentials → Create Credentials → OAuth client ID** adımlarını izleyin ve tür olarak **Android** seçin:
   - **Package name:** `com.lyldz.yekun`
   - **SHA-1 certificate fingerprint:** aşağıdaki komutlarla aldığınız parmak izi.
5. Debug ve release imzaları farklı SHA-1 ürettiği için her biri için ayrı bir Android OAuth istemcisi oluşturun. Farklı bir makinede debug imzası değişirse yeni istemci gerekir.

### SHA-1 Parmak İzini Alma

Debug imzası için:

```bash
keytool -list -v \
  -keystore ~/.android/debug.keystore \
  -alias androiddebugkey \
  -storepass android \
  -keypass android
```

Release imzası için kendi keystore dosyanızla:

```bash
keytool -list -v \
  -keystore /yol/yekun-release.jks \
  -alias <alias-adiniz>
```

Çıktıdaki `SHA1` (veya `SHA-1`) satırındaki değeri (`AA:BB:CC:...`) Google Cloud Console'daki ilgili Android OAuth istemcisine ekleyin. Google Drive yetkilendirmesi için cihazda Google Play Hizmetleri'nin güncel ve etkin olması gerekir.

---

## Kullanım ve Yapılandırma

1. Uygulamayı açın; isterseniz "Maaşını girerek başla" ipucuyla seçili aya başlangıç geliri ekleyin ya da doğrudan `Gider (−)` / `Gelir (+)` seçip tuş takımından tutar girerek `✓` ile kaydedin.
2. Ana ekranda **KASADA KALAN** tutarını, altında toplam gelir/gideri izleyin; tutamacı aşağı çekerek **Geçmiş**'i, cüzdan düğmesiyle **Bütçe ve Rapor**'u, takas düğmesiyle **Döviz Çevirici**'yi, dişli düğmesiyle **Ayarlar**'ı açın.
3. Geçmiş'te 12 aylık şeritten ay seçin veya dönem filtresini değiştirin; bir işleme dokunarak düzenleyin ya da silin (silme sonrası **Geri Al**).

Başlıca ayarlar (varsayılanlar koddan alınmıştır):

| Ayar | Varsayılan | Aralık / Seçenekler |
|---|---|---|
| Tema | `OLED Koyu` | Buckwheat Açık, OLED Koyu, Sistem / Dinamik |
| Parıltı Efekti | Kapalı | Açık / Kapalı |
| Para Birimi | `₺` (Türk Lirası) | `₺`, `$`, `€`, `£` |
| Haptik Geri Bildirim | Açık | Açık / Kapalı |
| Otomatik Güncelleme Denetimi | Açık | Açık / Kapalı |

Ayarlar ekranındaki **Etiket Yönetimi** bölümünden etiket ekleyebilir, adını değiştirebilir veya silebilirsiniz (silinen etikete ait geçmiş kayıtlar korunur; gider ve gelir etiketleri türlerine göre ayrıdır). **Yedekleme ve Geri Yükleme** bölümünde Google Drive bağlantısı, cihaz içi SAF JSON yedeği, CSV dışa aktarımı ve iki adımlı **Tüm Verileri Sıfırla** işlemi bulunur.

### Arayüz Dili ve Metinler

Arayüz dili yalnızca **Türkçe**'dir (TR-only) ve düzen soldan sağa (LTR) kabul edilir; `values-en` gibi bir çeviri kaynağı yoktur, `supportsRtl="false"` ve `androidResources.localeFilters += "tr"` tanımlıdır. Kullanıcıya dönük metinlerin tamamına yakını Kotlin dosyalarında sabit yazılmıştır; `app/src/main/res/values/strings.xml` içinde yalnızca `app_name` bulunur (kullanılmayan 15 string ve `ic_stat_yekun.xml` kaldırıldı; `UnusedResources` 0). Yeni bir dil eklemek veya metinleri çevirmek, sabit metinlerin `stringResource`'a taşınmasını gerektirir (bkz. [UPGRADE_PLAN.md](UPGRADE_PLAN.md)).

### İzinler

`AndroidManifest.xml`'de `INTERNET` ve `REQUEST_INSTALL_PACKAGES` tanımlıdır (`ACCESS_NETWORK_STATE` kaynak manifestten kaldırıldı; kodda kullanılmıyordu). Ağ yalnızca isteğe bağlı Google Drive yedeği, varsayılan açık ve kapatılabilir güncelleme denetimi (GitHub API; yedek web/Atom uç noktaları) ve döviz çevirici kurları (`open.er-api.com`; yedek `api.exchangerate-api.com`) için kullanılır; `REQUEST_INSTALL_PACKAGES` yalnızca indirilen güncelleme APK'sını sistem kurulum ekranına açmak içindir. Depolama izni gerekmez; dosya yedekleme, CSV paylaşımı ve güncelleme APK'sının kurulum ekranına iletilmesi Android SAF ve `FileProvider` üzerinden yürür. Otomatik bulut yedeği ve cihaz aktarımı kuralları `backup_rules.xml` ve `data_extraction_rules.xml` içinde tanımlıdır; kapsam ve kapatma için [Mahremiyet Notu](#mahremiyet-notu).

---

## Yol Haritası

v100.06 hedefleri, P0/P1/P2 kapsamı, kalite kapısı ve dalga planı [UPGRADE_PLAN.md](UPGRADE_PLAN.md) dosyasındadır. Sürüm geçmişi [CHANGELOG.md](CHANGELOG.md) ve [etiketler](https://github.com/lyldz/yekun/tags) (`v100.01` – `v100.05`; `v100.06` planlanıyor) üzerinden izlenebilir.

## Katkı ve Güvenlik

- Katkı kuralları, geliştirme ortamı ve test komutları: [CONTRIBUTING.md](CONTRIBUTING.md).
- Güvenlik açığı bildirimi (özel kanal) ve kapsam: [SECURITY.md](SECURITY.md). Lütfen güvenlik sorunlarını genel issue olarak açmayın.
- Hata/öneri kayıtları için `.github/ISSUE_TEMPLATE/` şablonları kullanılır.

## Lisans

Lisans belirtilmemiş. Depoda bir `LICENSE` dosyası bulunmamaktadır.
