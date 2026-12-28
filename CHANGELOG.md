# Değişiklik Günlüğü

Yekün'ün tüm önemli değişiklikleri bu dosyada belgelenir. Biçim [Keep a Changelog](https://keepachangelog.com/tr/1.1.0/)'a dayanır; sürümler `100.xx` şemasını kullanır (`versionName = "100.06"` ↔ `versionCode = 10006` ↔ tag `v100.06` ↔ asset `yekun-v100.06-release.apk`). Ayrıntılar: [Sürümleme, CI ve Yayın](README.md#sürümleme-ci-ve-yayın).

## [Unreleased] — v100.06 (yayınlanmadı)

### Eklenenler
- **Tutar girişi sınırları:** Tutar diyaloglarında TR/EN binlik-ondalık ayraç ayrıştırma, en fazla 10 tam hane / 2 ondalık hane ve taşma güvenli `Long` ayrıştırma (K-01/K-02/P-04).
- **Yedek doğrulama sınırları:** 10 MB dosya boyutu, işlem/etiket sayısı, `uuid`/not/etiket uzunluğu, ileri tarih, ay-tarih tutarlılığı (`2026-13`) ve tutar üst sınırı kontrolleri (K-04/K-05/K-06/K-14).
- **CSV formül enjeksiyonu koruması:** Formül karakteriyle (`=`, `+`, `-`, `@`, sekme, satır başı) başlayan serbest metin hücreleri tek tırnakla etkisizleştirilir; tutar sütunları sayısal kalır (K-17).
- **Gelir etiketi ayrımı:** Gider ve gelir etiketleri türlerine göre ayrıldı (`TagKind`); gelir varsayılanları `Maaş`, `Ek Gelir`, `Diğer Gelir`. Gelir kayıtları artık `Market` gibi gider etiketiyle açılmaz; hızlı maaş gerçek `Maaş` etiketiyle kaydedilir. Room şema v3 (2→3 migration), yedeklerde etiket `kind` alanı korunur (P-02).
- **Parıltı varsayılanı:** Yeni kurulumlarda “Parıltı Efekti” kapalıdır; yalnız `OLED Koyu` temada açılabilir (Sistem/Dinamik koyu temada uygulanmaz) (U-06).
- **DataStore bozulma kurtarma:** Ayar/tercih depolarında `ReplaceFileCorruptionHandler` ile bozuk dosyada güvenli varsayılanlara dönüş (K-08).
- **CI:** `lintDebug`; `main` push ve `workflow_dispatch` için imzasız `assembleRelease`/`release-check` job'ı; test/lint raporu artefaktları; `concurrency` + `timeout-minutes` (B-02/B-05/B-06).
- **Release:** Tag ↔ `versionName`/`versionCode` ve tag-in-main doğrulaması; Türkçe release notu (`release-notes.md` / `CHANGELOG.md`); sabit `apksigner` + beklenen sertifika SHA-256 assert'i + `sha256sum -c`; 4 keystore secret'ının erken kontrolü; build (`contents: read`) ve publish (`contents: write`, `gh release create`) job'larının ayrılması (B-01/B-03/B-04/B-12).
- **Doküman:** `CHANGELOG.md`, `UPGRADE_PLAN.md`, `release-notes.md`; README'de mahremiyet notu, sürümleme şeması, `v100.01` imza geçiş notu, CSV başlığı, güncelleme denetimi/Atom rolü, arayüz dili ve CI/release akışı (P-03/P-14/P-17/P-19/P-22/P-24/P-25).
- **Topluluk ve güvenlik dosyaları:** `SECURITY.md` (özel bildirim kanalı, kapsam), `CONTRIBUTING.md` (geliştirme ortamı, kod ilkeleri, PR akışı), hata/öneri issue şablonları ve `.github/dependabot.yml` (`github-actions` + `gradle`, haftalık) eklendi (P-23/B-14).

### Düzeltilenler
- **Drive/SAF bekleyen durum:** Ekran döndürmede bekleyen Drive/SAF işlemleri ve onay durumu ViewModel'de korunur; sessiz no-op ve takılı işlem durumu giderildi (K-09).
- **Ay dönümü / gece yarısı:** Tarih ve ay hesapları yeniden yüklendiğinde kayıtların yanlış aya düşmesi giderildi (K-07).
- **Geri yükleme/Drive hata yolları:** `Result` tabanlı hata yönetimi, bağlantı durumu ve sıralama düzeltmeleri; başarılı geri yüklemede çökme riski azaltıldı (K-13/K-15).
- **Erken onay koruması:** `isReady` öncesi onaylarda etiketsiz/yanlış para birimiyle kayıt oluşması engellendi (K-22).
- **Ana ekran düzeni:** 16:9/küçük ekran, ilk açılış ipucu, güncelleme şeridi ve yatay modda tuş takımı en az 48 dp hedefle görünür kalır; üst kart gerekli durumda kaydırılabilir, yatayda iki panelli düzene geçilir (U-01).
- **Soğuk açılış:** Pencere arka planı seçili temayla eşlenir (koyu/açık/sistem); `isReady` yükleme kapısı ile ilk karede boş/yanlış durum ve erken onay engellenir; açık temada koyu ilk kare, koyu temada açık flaş giderilir (U-02).
- **Rapor dönemi ve CSV kapsamı:** Rapor başlığı, Harcanan/Kalan, özet, etiket dağılımı ve Dönem Özeti aynı Geçmiş dönem filtresini izler; Rapor CSV'si seçili dönemi (`yekun_kasa_2026-12.csv`, `yekun_kasa_son7gun.csv`, …), Ayarlar CSV'si tüm işlemleri (`yekun_kasa_tum.csv`) aktarır (P-01/K-18).
- **Arayüz/erişilebilirlik:** Açık tema AA kontrast token'ları (`warningText`, `incomeOnColor`, `expenseColor`/`error`/`glow*`), dinamik koyu gelir onayı 10.25:1; animasyon bütçesi (sheet 240 ms, fade 180/140 ms, renk 220/200 ms, bouncy spring yok); `tnum` tüm 15 tipografi stiline eklendi; 48 dp dokunma hedefleri, `selectable`/`toggleable` seçim semantiği, `FilterChip` seçim görünürlüğü, boş durum aksiyonları, edit sheet IME/scroll, fontScale/taşma, grafik erişilebilirliği/kontrastı, `UpdateBanner` kompakt düzeni ve Ayarlar alt yazısı (U-03/U-04/U-06…U-18/P-05/P-06/P-08/P-09/P-10/P-12/U-20/U-21).
- **Güncelleyici sağlamlaştırması:** Asset URL/redirect allowlist'i (yalnız HTTPS + izinli GitHub host'ları, en fazla 4 hop); API/Atom/`.sha256` yanıt ve APK indirme boyut sınırları; indirilen APK'nın paket adı/versionCode/imza ön kontrolü; tekil `.part-<uuid>` + indirme mutex'i (K-10/K-11/K-12).
- **Sıfırlama ve yerel artıklar:** `YekunApplication.clearLocalArtifacts()` ile “Tüm Verileri Sıfırla” sonrasında `cache/exports` paylaşım kopyaları ve `files/updates` indirme artıkları temizlenir; sıfırlama onay metinleri yalnız cihazdaki işlem/etiketlerin silindiğini, Drive yedeği ve ayarların korunduğunu açıkça belirtir (K-26/P-07).
- **Yıkıcı işlem onayları:** Etiket silme (geri alınamaz uyarısıyla), Drive bağlantısını kesme ve mevcut Drive yedeğinin üzerine yazma artık onay diyaloğu ister (U-24).
- **Diyaloglar ve durumlar:** Dönem Özeti, sürüm notları ve para birimi seçici diyalogları kaydırılabilir + yükseklik sınırlıdır; kurlar yüklenmeden para birimi seçici yanıltıcı seçilebilir liste göstermez (U-19/U-29).
- **Ayarlar düzeni ve adlandırma:** Yedekleme/Geri Yükleme bölümü etiket yönetiminin üstüne alındı, bölüm başlıklarına `heading` semantiği eklendi; `Işıl Işıl OLED Koyu` → `OLED Koyu`; “Bütçe ve Rapor”/“Döviz Çevirici” adlandırmaları contentDescription'larda tutarlı hale getirildi (U-22/U-23/P-30).
- **Hata metinleri:** Sıfırlama, yedek oluşturma/geri yükleme, Drive bağlantı kesme ve paylaşım hatalarında ham `Exception.message` sızıntısı kaldırıldı; kullanıcıya sade Türkçe sabit mesajlar gösterilir (Drive katmanında yalnız kullanıcıya uygun `DriveClientException` mesajı korunur) (U-30/L-01).
- **Güncelleyici durum/akış:** İndirme sonrası SHA-256/APK kimlik doğrulaması sürerken `VERIFYING` fazı gerçekten yayılır; kurulum ve izin intent'leri `UpdateRepository.createInstallIntent`/`createInstallPermissionIntent` üzerinden üretilir; kurulum ekranı açılamazsa indirilen APK silinir (K-25).

### Değiştirilenler
- **CI/release tedarik zinciri:** Tüm action'lar tam commit SHA'sına pinlendi; `actions/checkout` `persist-credentials: false`; CI `contents: read`; release'te `contents: write` yalnız publish job'ında. `setup-java` güncel major'a yükseltildi; `upload-artifact`/`download-artifact` güncel major'larına geçildi (Node 24).
- **Gradle:** `distributionSha256Sum` (Gradle 8.14.3) eklendi; `gradle.properties` içinde `-Xmx4g`, `org.gradle.parallel=true`, `org.gradle.caching=true` (configuration cache bilinçli olarak kapalı).
- **Tema/tipografi:** `YekunMotion` sabitleri (`ui/theme/Motion.kt`), `GlowingBalanceText` parıltısı yalnız OLED temada ve daha sakin (pulse 1.04, shadow 16 px); `Type.kt` tüm M3 stilleri; parıltı varsayılanı kapalı.
- **Build/temizlik:** `androidResources.localeFilters += "tr"` eklendi (kütüphane kaynaklarındaki `tr` dışı yerelleştirmeler APK'ya girmez); `unitTests.isReturnDefaultValues` kaldırıldı; `ExtraBold` kalıntıları `Bold`'a çekildi (B-11/B-16/U-26).
- **Arayüz dili/RTL kararı:** Uygulama yalnız Türkçe/LTR olduğundan `supportsRtl="false"` yapıldı; çeviri altyapısı ayrı refactor işi olarak belgelendi (U-25).
- **README:** Güncelleme denetimi anlatımı (başarılı denetimde tek istek; REST hatasında web `releases/latest` + `releases.atom` yalnız not; Atom hatası güncellemeyi bozmaz; otomatik denetim kapalıyken 0 istek), CSV başlığı `Tutar (<seçili para birimi>)`, `v100.xx` sürüm biçimi ve sürümleme bölümü, mahremiyet notu, arayüz dili (Türkçe/`strings.xml`) notu.

### Kaldırılanlar
- Eski yıkıcı JSON içe aktarma yolu, ölü olay/efektler ve kullanılmayan `org.json` test bağımlılığı (K-03/K-25/B-09).
- Ölü kaynaklar: kullanılmayan `Sparkle`/`Chart`/`Calendar` ikonları, referanssız `ic_stat_yekun.xml`, `strings.xml` içindeki 15 kullanılmayan string (`app_name` dışındakiler); kullanılmayan `YekunRepository.ensureDefaultTags` ve `BackupRepository.markDriveConnected` (B-10/U-31/K-25).

### Güvenlik
- Release sertifikası her yayında beklenen SHA-256 (`5844d4025d309977568db52be686ef3e2dab42ec4b9c199371844f87c651c493`) ile karşılaştırılır; `.sha256` dosyası `sha256sum -c` ile doğrulanır.
- CI/release izinleri en az yetkiye indirildi; tüm action'lar tam commit SHA'sına sabitlendi.

## [100.05] - 2026-12-25
### Düzeltilenler
- Güncelleme ve döviz kurları için yedek uç noktalar eklendi (`1d98d68`): REST API hatasında GitHub web `releases/latest` + `releases.atom`; kurlarda `api.exchangerate-api.com` v4 yedeği.
- Sürüm: `versionName = "100.05"`, `versionCode = 10005`.

## [100.04] - 2026-12-25
### Eklenenler
- Canlı kurlu Döviz Çevirici (PR #3; `8f2a0f8`, `ca4e60c`): 40 para birimi, iki yönlü kur, önbellek, "Sonucu tutara aktar".
- Sürüm: `versionName = "100.04"`, `versionCode = 10004`.

## [100.03] - 2026-12-24
### Eklenenler
- Uygulama içi güncelleme denetimi ve kurulum akışı (PR #2): GitHub Releases denetimi, sürüm notları şeridi, APK indirme + `.sha256` doğrulaması, sistem kurulum ekranı.
- Sürüm: `versionName = "100.03"`, `versionCode = 10003`.

## [100.02] - 2026-12-24
### Eklenenler
- İlk imzalı release APK (`yekun-v100.02-release.apk`), R8 + kaynak küçültme, `ci.yml` ve `release.yml`.
- Google Drive 403 hata ayrıştırma ve Türkçe yönlendirme mesajları.
- Sürüm: `versionName = "100.02"`, `versionCode = 10002`.

### Notlar
- `v100.02` release workflow koşusu (run `51599874467`) "Test and assemble release" adımında başarısız oldu; log erişimi 403 olduğu için kök neden doğrulanamadı ve asset'ler workflow dışında elle yüklendi. İlk otomatik başarılı yayın `v100.03`'tür (P-32).

## [100.01] - 2026-12-24
### Eklenenler
- İlk sürüm: çevrimdışı gelir-gider/kasa takip uygulaması, 4×4 hesap makinesi tuş takımı, 3 tema, Geçmiş + 12 aylık arşiv, Bütçe ve Rapor, CSV, JSON/SAF ve Google Drive yedeği.
- Asset: `yekun-v100.01-debug.apk` (**debug imzalı**; `v100.02` öncesinde kaldırılması gerekir).
- Sürüm: `versionName = "100.01"`, `versionCode = 10001`.

[Unreleased]: https://github.com/lyldz/yekun/compare/v100.05...HEAD
[100.05]: https://github.com/lyldz/yekun/compare/v100.04...v100.05
[100.04]: https://github.com/lyldz/yekun/compare/v100.03...v100.04
[100.03]: https://github.com/lyldz/yekun/compare/v100.02...v100.03
[100.02]: https://github.com/lyldz/yekun/compare/v100.01...v100.02
[100.01]: https://github.com/lyldz/yekun/releases/tag/v100.01
