<div align="center">

<img src="assets/icon.svg" width="96" height="96" alt="Yekün logosu">

# Yekün

**Çevrimdışı çalışan, reklamsız, düz mantık gelir-gider ve kasa takip uygulaması — Android için.** İnternet yalnızca isteğe bağlı Google Drive yedeği, Ayarlar'dan kapatılabilen uygulama içi güncelleme denetimi ve döviz çeviricinin kurları için kullanılır.

[![CI](https://github.com/lyldz/yekun/actions/workflows/ci.yml/badge.svg)](https://github.com/lyldz/yekun/actions/workflows/ci.yml)
[![Sürüm](https://img.shields.io/github/v/release/lyldz/yekun?label=s%C3%BCr%C3%BCm)](https://github.com/lyldz/yekun/releases)
![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.1.21-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)

</div>

---

## Genel Bakış

**Yekün**, günlük gelir ve giderlerini tek ekranda, hesap makinesi rahatlığıyla kaydetmek isteyenler için tasarlanmış sade bir Android uygulamasıdır. Karmaşık bütçe planları, günlük harcama limitleri veya sosyal özellikler yerine tek bir işe odaklanır: kasadaki parayı dürüst ve net biçimde göstermek.

- **Kimin için?** Günlük harcamalarını ve gelirlerini hızlıca not etmek isteyen, Buckwheat ergonomisini seven, verisini kendi cihazında tutmayı tercih eden kullanıcılar.
- **Hangi sorunu çözer?** Düz mantıkla **KASADA KALAN = Toplam Gelir − Toplam Gider** hesabını tek bakışta gösterir; günlük harcama limitine bölme YOK. Hesap makinesi benzeri tuş takımıyla kuruş hassasiyetinde (`Long`) gider/gelir kaydı eklemenizi, geçmişi düzenlemenizi ve dönem raporunu görmenizi sağlar.
- **Mahremiyet:** İşlem ve etiketler cihazdaki Room veritabanında (`yekun.db`, şema v2), ayarlar DataStore'da (`yekun_settings`), Drive bağlantı bilgileri ise cihaza özgü `yekun_backup_prefs` içinde saklanır. `yekun.db` ve `yekun_settings`, `backup_rules.xml` ve `data_extraction_rules.xml` ile Android'in otomatik bulut yedeği ve cihaz aktarımı kapsamına dahildir; cihaza özgü OAuth oturum/bağlantı bilgilerini taşıyan `yekun_backup_prefs` bu kapsamın dışındadır. Yeni cihaza taşımak için isteğe bağlı olarak Android SAF ile JSON dosyası yedeği ya da yalnızca kendi Google hesabınızın gizli `appDataFolder` alanına Google Drive yedeği alabilirsiniz; zorunlu bulut hesabı yoktur. Uygulama açılışta yalnızca yeni sürüm var mı diye `api.github.com/repos/lyldz/yekun/releases/latest` adresine tek bir istek atar; REST API yanıt vermezse aynı sürüm bilgisi için `github.com/lyldz/yekun/releases/latest` ve `releases.atom` yedek uç noktaları denenir; bu denetim Ayarlar → Güncellemeler'den kapatılabilir, kullanıcı kimliği, cihaz bilgisi veya telemetri gönderilmez. Döviz çevirici kurları `open.er-api.com` (`GET /v6/latest/TRY`) adresinden alınır; bu uç nokta erişilemezse aynı sağlayıcının `api.exchangerate-api.com` (`GET /v4/latest/TRY`) yedek uç noktası kullanılır. Yalnızca çevirici açıkken çağrılır, API anahtarı, kimlik, çerez veya telemetri yoktur, girdiğiniz tutar gönderilmez. Kurlar cihazda (`yekun_rates_prefs`) önbelleklenir ve çevrimdışıyken son bilinen kurlarla hesap yapılır.

### Ekran Görüntüleri

<!-- Ekran görüntüsü buraya eklenecek -->

### Kapsam Dışı (Asla Eklenmeyecekler)

- Günlük harcama limitine bölme, kategori limitleri veya karmaşık bütçe planları
- Reklam, abonelik, takipçi, sosyal akış veya liderlik tablosu
- Zorunlu bulut hesabı, dış sunucu bağımlılığı veya yapay zekâ koç

---

## Özellikler

### Hesap Makinesi Ana Ekranı
- 4×4 Buckwheat tuş takımı düzeni: `7 8 9 ⌫`, `4 5 6`, `1 2 3`, `0 ,` ve üç satıra yayılan `✓` onay tuşu.
- Geri silme tuşuna **uzun basarak** tüm girişi temizleme; kısa basışta son karakteri silme.
- `Long` kuruş hassasiyetiyle tutar girişi (en fazla 10 tam hane ve 2 ondalık hane), `tr-TR` biçimlendirme (binlik `.`, ondalık `,`) ve `−` / `+` işaretleri.
- Tuş basışlarında, onaylama ve silme işlemlerinde haptik geri bildirim (ayarlardan kapatılabilir).
- `Gider (−)` / `Gelir (+)` geçişi; tek dokunuşla etiket seçimi ve renk paletli özel etiket ekleme (`+`, en fazla 24 karakter).
- İlk açılışta boş kasa için "Maaşını girerek başla" ipucu ve hızlı maaş ekleme; ipucu kapatılabilir.

### Temalar ve OLED Parıltı
- Üç tema modu: **Buckwheat Açık** (sıcak krem zemin, adaçayı yeşili vurgu), **Işıl Işıl OLED Koyu** (`#000000` saf siyah zemin, parlayan bakiye) ve **Sistem / Dinamik** (Android 12+ duvar kağıdı renkleriyle uyumlu Material You; alt sürümlerde sistem açık/koyu moduna göre Buckwheat/OLED).
- Açılıp kapatılabilir radial parıltı: koyu temada bakiye metninin arkasında geniş dış halka ve sıkı iç çekirdek ışıması, dikey degrade metin ve yumuşak gölge.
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
- Tüm işlemlerin UTF-8 BOM'lu, noktalı virgülle ayrılmış Excel uyumlu CSV dışa aktarımı (`Tarih;Ay;Tür;Etiket;Tutar (₺);Tutar (Kuruş);Not`) ve `FileProvider` ile paylaşım.

### Döviz Çevirici
- Ana ekranın üst çubuğunda, cüzdan düğmesinin yanındaki takas simgesiyle açılan **Döviz Çevirici** sayfası.
- Tutar, hesap makinesindeki girişten doldurulur (geçerli tutar yoksa `1`); virgül veya nokta ondalık ayracı, en fazla 2 ondalık.
- 40 yaygın para birimi; varsayılan kaynak uygulamanın para birimi, hedef `USD` (kaynak `USD` ise `EUR`), tek dokunuşla takas. Kuru gelmeyen birimler "kur yok" olarak işaretlenir ve seçilemez.
- İki yönlü kur satırı (küçük kurlarda 4 anlamlı basamak), kaynak ve son güncelleme zamanı; hesaplar `BigDecimal` ile yapılır.
- Kurlar [ExchangeRate-API](https://www.exchangerate-api.com) açık uç noktasından (`open.er-api.com/v6/latest/TRY`) alınır; bu uç nokta erişilemez veya geçersiz yanıt verirse aynı sağlayıcının `api.exchangerate-api.com/v4/latest/TRY` yedek uç noktası denenir. Önbellek yoksa veya 12 saatten eskiyse sayfa açılırken yenilenir, elle de yenilenebilir.
- Çevrimdışıyken son bilinen kurlarla "Çevrimdışı: son bilinen kurlar" uyarısıyla çalışmaya devam eder.
- **Sonucu tutara aktar** ile çevrilen tutar (2 ondalık) hesap makinesi girişine yazılır; yalnızca hedef birim uygulamanın para birimiyken etkindir, 10 tam haneyi aşan sonuç aktarılmaz.

### Güvenli Yedekleme ve Geri Yükleme
- `kotlinx.serialization` ile sürümlenmiş JSON yedeği (`schemaVersion` = 1; uygulama sürümü, tarih, para birimi, tema, parıltı ayarı, etiketler ve `uuid`'li işlemler). Yedek doğrulaması tutar, tarih, `uuid` (boş, boşluklu veya tekrar eden reddedilir), `YYYY-AA` ay anahtarı (01–12), işlem türü, para birimi, tema ve etiket adını denetler; ileri şema sürümlerini reddeder.
- Android SAF (Storage Access Framework) ile **Dosyaya Kaydet (JSON)** ve **Dosyadan Geri Yükle (JSON)**; depolama izni istenmez, önerilen dosya adı `yekun-yedek-YYYY-MM-DD.json` biçimindedir.
- Geri yükleme öncesi önizleme (yedek tarihi, işlem/etiket/ay sayısı) ve iki adımlı onay.
- İki geri yükleme modu: varsayılan **`MERGE_MISSING`** (yalnızca eksik kayıtları ekler; `uuid` ve tarih+tutar+etiket+tür parmak iziyle tekrarları atlar) ve **`REPLACE_ALL`** (mevcut işlem ve etiketleri silip yedeği yükler, para birimi/tema/parıltı ayarlarını da uygular).
- Geri yükleme `Room` `withTransaction` içinde atomiktir; herhangi bir adımda hata olursa tüm değişiklikler geri alınır. `uuid` sütunu şema v2'de benzersiz dizinle korunur.
- İsteğe bağlı Google Drive yedeği: `appDataFolder` içinde `yekun_backup_v1.json` dosyası; OkHttp ile Drive API v3, `Identity.getAuthorizationClient` ile yetkilendirme, bağlantı keserken `revokeAccess`; 401 hatasında belirteci yenileyip bir kez yeniden dener.
- Drive kartında son yedek tarihi ve dosya boyutu gösterilir; Drive'dan gelen yedek indirilip doğrulandıktan sonra aynı onay akışına sunulur.
- Ayarlardan iki aşamalı onayla **Tüm Verileri Sıfırla** (işlemleri ve özel etiketleri kalıcı olarak siler).

### Uygulama İçi Güncelleme
- Açılışta soğuk başlangıçta, arayüzü bloklamadan GitHub Releases API'sinden en son sürüm denetlenir (`api.github.com/repos/lyldz/yekun/releases/latest`); REST API internet yokluğu, zaman aşımı, 403/429 hız sınırı, 5xx veya bozuk yanıtla başarısız olursa GitHub web `releases/latest` yönlendirmesi ve `releases.atom` akışı yedek olarak kullanılır. İki yol da başarısızsa hata sessizce yutulur.
- Yeni sürüm yoksa hiçbir uyarı gösterilmez; varsa ana ekranda modal olmayan bir bilgi şeridi çıkar ("Yeni sürüm mevcut: vX.YY"). **Daha sonra** seçimi aynı sürüm için bilgi şeridini kapatır, yeni sürümde yeniden gösterilir.
- Ayarlar → Güncellemeler bölümünde mevcut sürüm, **Güncellemeleri Denetle**, son kontrol zamanı ve varsayılanı açık olan **Otomatik güncelleme denetimi** anahtarı bulunur.
- "İndir ve Kur" akışı APK'yı `filesDir/updates/` altına indirir (iptal edilebilir), aynı release'teki `.sha256` dosyasıyla SHA-256 doğrulaması yapar, indirilen APK'nın paket adı ve sürüm kodunu beklenen release ile karşılaştırır ve `FileProvider` üzerinden sistem kurulum ekranını açar; sessiz kurulum yapılmaz. Tüm güncelleme adresleri HTTPS olmaya zorunludur. `REQUEST_INSTALL_PACKAGES` izni yoksa kullanıcı bilgilendirilip izin ekranına yönlendirilir.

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
│       │   │   ├── network/   # Ortak OkHttp istemcileri ve awaitResponse köprüsü
│       │   │   └── update/    # Güncelleme denetimi, APK indirme/doğrulama, tercihleri
│       │   ├── domain/        # Modeller, hesaplamalar, dönem, CSV
│       │   ├── ui/            # Compose ekranları, bileşenler, tema, ViewModel ve state holder'lar
│       │   ├── MainActivity.kt
│       │   └── YekunApplication.kt
│       ├── main/res/          # Vektör ikonlar, yedekleme kuralları, metinler
│       └── test/              # JUnit + Robolectric birim testleri
├── assets/icon.svg
├── gradle/libs.versions.toml  # Sürüm kataloğu
└── README.md
```

---

## Kurulum

### Önkoşullar

| Gereksinim | Sürüm |
|---|---|
| JDK | 17 |
| Android SDK | `compileSdk` / `targetSdk` 36 |
| Çalışma ortamı | Android 8.0 (API 26) ve üzeri |
| Gradle | Wrapper ile gelir (8.14.3), ayrıca kurmanız gerekmez |

### Hazır APK ile

[Releases](https://github.com/lyldz/yekun/releases) sayfasından en son APK'yı indirip kurun (ilk sürüm `v100.01`).

### Kaynaktan derleme

```bash
git clone https://github.com/lyldz/yekun.git
cd yekun

# Debug APK
./gradlew assembleDebug
# Çıktı: app/build/outputs/apk/debug/app-debug.apk

# Birim testleri
./gradlew testDebugUnitTest

# Release APK (R8 küçültme açık)
./gradlew assembleRelease
```

Release imzalama `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` ve `KEY_PASSWORD` ortam değişkenleriyle yapılır; `KEYSTORE_FILE` tanımlı değilse release APK imzasız üretilir. `v*` etiketi push edildiğinde [release iş akışı](.github/workflows/release.yml) testleri çalıştırır, imzalı APK'yı ve `.sha256` dosyasını GitHub Releases'e yükler.

Android SDK konumu `local.properties` içindeki `sdk.dir` ile veya `ANDROID_HOME` ortam değişkeniyle tanımlanır (`local.properties` git'e eklenmez).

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
| Tema | `Işıl Işıl OLED Koyu` | Buckwheat Açık, Işıl Işıl OLED Koyu, Sistem / Dinamik |
| Parıltı Efekti | Açık | Açık / Kapalı |
| Para Birimi | `₺` (Türk Lirası) | `₺`, `$`, `€`, `£` |
| Haptik Geri Bildirim | Açık | Açık / Kapalı |
| Otomatik Güncelleme Denetimi | Açık | Açık / Kapalı |

Ayarlar ekranındaki **Etiket Yönetimi** bölümünden etiket ekleyebilir, adını değiştirebilir veya silebilirsiniz (silinen etikete ait geçmiş kayıtlar korunur). **Yedekleme ve Geri Yükleme** bölümünde Google Drive bağlantısı, cihaz içi SAF JSON yedeği, CSV dışa aktarımı ve iki adımlı **Tüm Verileri Sıfırla** işlemi bulunur.

### İzinler

`AndroidManifest.xml`'de `INTERNET`, `ACCESS_NETWORK_STATE` ve `REQUEST_INSTALL_PACKAGES` tanımlıdır. Ağ yalnızca isteğe bağlı Google Drive yedeği, kapatılabilir güncelleme denetimi (GitHub API; yedek web/Atom uç noktaları) ve döviz çevirici kurları (`open.er-api.com`; yedek `api.exchangerate-api.com`) için kullanılır; `REQUEST_INSTALL_PACKAGES` yalnızca indirilen güncelleme APK'sını sistem kurulum ekranına açmak içindir. Depolama izni gerekmez; dosya yedekleme, CSV paylaşımı ve güncelleme APK'sının kurulum ekranına iletilmesi Android SAF ve `FileProvider` üzerinden yürür. Otomatik bulut yedeği ve cihaz aktarımı kuralları `backup_rules.xml` ve `data_extraction_rules.xml` içinde tanımlıdır.

---

## Yol Haritası

Depoda belgelenmiş açık bir yol haritası bulunmamaktadır. Geliştirme geçmişi için [etiketlere](https://github.com/lyldz/yekun/tags) (`v100.01` – `v100.08`) ve commit geçmişine bakabilirsiniz.

## Lisans

Lisans belirtilmemiş. Depoda bir `LICENSE` dosyası bulunmamaktadır.
