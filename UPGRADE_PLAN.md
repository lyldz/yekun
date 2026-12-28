# Yekün v100.06 Yükseltme Planı

- **Dal:** `upgrade/v100.06` (izole dal; `main`'e doğrudan commit yok, release sahip onayıyla)
- **Başlangıç (baseline):** `main` `1774ce5` / `v100.05` (`d743465`); mevcut sürüm `versionName = "100.05"`, `versionCode = 10005`
- **Hedef sürüm:** `versionName = "100.06"`, `versionCode = 10006`, tag `v100.06`, asset'ler `yekun-v100.06-release.apk` + `yekun-v100.06-release.apk.sha256`
- **Kaynak denetim raporu:** `/root/dsh-workspace/yekun-denetim-raporu-2026-12-28.md` (depo dışı çalışma alanı; uzman raporları `/root/dsh-workspace/yekun-audit/{code,ui,product,build}.md`). Bulgu kimlikleri (`P-xx`, `B-xx`, `K-xx`, `U-xx`) bu raporlara atıftır.

## 1. Amaç ve ilkeler

- Yeni özellik eklemeden önce **P0 veri/çekirdek ve yayın güvenliği borcunu** kapatmak; kullanıcı verisini ve güncelleme akışını güvenilir kılmak.
- Kapsam dışı ilkelerine bağlılık: reklam, abonelik, sosyal akış, zorunlu bulut hesabı, dış sunucu bağımlılığı ve yapay zekâ koç yok. Çekirdek tamamen çevrimdışıdır; Google Drive yedeği, güncelleme denetimi (varsayılan açık, kapatılabilir) ve döviz kurları isteğe bağlıdır.
- **Özellik bütçesi:** en fazla 3 aday (F-01 → F-02 → F-03); P0/P1 düzeltmeleri bütçeden sayılmaz.
- **Kalite kapısı:** temiz build + kritik akış testleri; öncesi/sonrası boyut ve bağımlılık farkı; AI Slop denetimi; animasyonlar ≤300 ms ve reduced-motion uyumu; ≤3 yeni özellik + ölü kod temizliği + 2–3 manuel senaryo.
- Sürüm disiplini: `release.yml` tag ↔ `versionName`/`versionCode` ve tag-in-main doğrulaması yapar; sürüm bump'ı ayrı `chore: sürüm` commit'iyle `main`'e alınır; release notu Türkçe `release-notes.md` + `CHANGELOG.md` kaynağından üretilir.

## 2. Durum özeti (2026-12-28)

| Alan | Durum | Kanıt / kapsam |
|---|---|---|
| Veri güvenliği ve çekirdek P0 batch 1 | ✅ Tamamlandı (`d33dbdd`) | K-01/K-02, K-03/B-09, K-04/K-05/K-06/K-14, K-07, K-08/K-13/K-15, K-17, K-22, K-09 |
| CI/release/doküman sertleştirmesi | ✅ Tamamlandı (`7395eb5`) | B-01…B-06, B-07 (checksum), B-12; P-03/P-14/P-17/P-19/P-22/P-24/P-25 |
| UI/erişilebilirlik P1 | ✅ Tamamlandı (çalışma ağacı/commit) | U-01…U-04, U-06…U-18; P-05/P-06/P-08/P-09/P-10/P-12; U-20/U-21 |
| Rapor kapsamı + gelir etiketi | ✅ Tamamlandı | P0-3 (P-01/K-18) + P0-4 (P-02 gelir etiketi/Maaş, DB v3, yedek `kind`) |
| Güncelleyici P1 sağlamlaştırması | ✅ Tamamlandı | K-10 (URL/redirect allowlist), K-11 (boyut/APK kimlik ön kontrolü), K-12 (iptal/retry `.part` + mutex) |
| P2 temizlik/hijyen/iyileştirme | ✅ Tamamlandı (bu değişiklik seti; kalanlar §7) | K-25/K-26, K-19 (P-08 ile), U-19/U-22/U-23/U-24/U-26/U-29/U-30/U-31, P-07/P-23/P-30, B-10/B-11/B-16; B-13/B-14/B-08 ve sahip kararları ertelendi |
| Özellikler F-01…F-03 | ⏳ Dalga 3 | Aşağıda §3.3 |
| Release v100.06 | ⏳ Tag öncesi | Sürüm bump'ı (`100.06`/`10006`) henüz yapılmadı; mevcut `100.05`/`10005` |

## 3. Hedefler ve kabul kriterleri

### 3.1 P0 — yayın engelleyici (11 başlık)

| # | Hedef | Kaynak | Durum | Kabul kriteri |
|---|---|---|---|---|
| P0-1 | Tutar diyaloğu ayraç/limit/taşma güvenliği | K-01/K-02/U-05/P-04 | ✅ | TR/EN ayraç ayrıştırma; 10 tam hane/2 ondalık; 17–19 hanede çökme yok; `45.000` gibi girişler yanlış kaydedilmez; testler yeşil |
| P0-2 | Ana ekran düzeni (küçük ekran/ipucu/banner/yatay) | U-01 | ✅ | 320×568 ve 360×640'ta tuşlar ≥44 dp; yatayda kullanılabilir; ipucu/banner tuş takımını örtmez; 320×568 + 640×360 kanıtı |
| P0-3 | Rapor dönem kapsamı + CSV kapsamı/dosya adı | P-01/K-18 | ✅ | Raporun tüm bölümleri tek dönem kapsamına bağlı; başlıkta kapsam açık; Dönem Özeti aynı kaynak; CSV dosya adı kapsamı yansıtır |
| P0-4 | Gelir etiketi modeli | P-02 | ✅ | Gelir için ayrı varsayılan etiket (`Maaş`/`Ek Gelir`/`Diğer Gelir`); tür değişince etiket kümesi değişir; hızlı maaş `Maaş` etiketiyle kaydedilir; testler |
| P0-5 | Eski yıkıcı JSON yolu | K-03/P-15 | ✅ | Yol ve ölü olay/yardımcılar kaldırıldı; geri yükleme yalnız güvenli önizleme + onay akışında |
| P0-6 | Yedek doğrulama/sınır/taşma | K-04/K-05/K-06/K-14 | ✅ | `2026-13`, duplicate `uuid`, ileri tarih, 10 MB/sayı/uzunluk sınırları, `Long` taşması ve uzun not/etiket reddedilir; testler |
| P0-7 | DataStore bozulması + restore/Drive hata yolları | K-08/K-13 | ✅ | Bozuk prefs'te güvenli varsayılan; restore/Drive yazma hataları `Result.failure`; çökme yok |
| P0-8 | Ay dönümü/gece yarısı | K-07 | ✅ | Ay dönümünde timestamp↔monthKey tutarlı; state yenilenir; test |
| P0-9 | Drive/SAF bekleyen durum kaybı | K-09 | ✅ | Ekran döndürmede Drive/SAF işlemi tamamlanır; `isDriveBusy` takılı kalmaz; SAF yedeği sessizce yutulmaz |
| P0-10 | Soğuk açılış tema flaşı + yükleme kapısı | U-02/K-22 | ✅ | Pencere arka planı seçili temayla eşlenir; `isReady` yükleme kapısı ilk karede boş/yanlış durumu ve erken onayı engeller (K-22 + U-02) |
| P0-11 | Release bütünlüğü | P-03/P-32/B-01/B-03/B-04/B-05/B-12 | ✅ | Tag↔sürüm+tag-in-main; SHA-pinli action'lar ve en az yetki; sabit `apksigner` + sertifika SHA-256 assert'i + `sha256sum -c`; Türkçe release notu; `v100.02` olayı belgeli |

### 3.2 P1 — v100.06 ile birlikte

- **Güvenlik/sağlamlaştırma:** K-10 güncelleyici URL/redirect allowlist; K-11 boyut/APK kimlik ön kontrolü; K-12 iptal/retry `.part` yarışı ve çift restore; K-16 tek bozuk kurun refresh'i düşürmemesi; K-19 `REPLACE_ALL` onay kapsamı; K-20/P-31 varsayılan etiketlerin dirilmesi; K-21 locale bağımsız `monthKey`; K-24 `ACCESS_NETWORK_STATE` kararı; K-25/K-26 ölü kod ve artık dosyalar.
- **UI/erişilebilirlik:** U-03/U-04 kontrast token'ları + `ThemeContrastTest`; U-06/U-07 parıltı ve animasyon bütçesi (sahip kararı); U-08/U-09/U-10 dokunma hedefi, seçim semantiği, palet swatch; U-11 `tnum`; U-12 boş durumlar; U-13 grafik a11y/kontrast; U-14/U-15 IME ve snackbar; U-16 fontScale/taşma; U-17/P-05 Ayarlar alt yazısı; U-18 `FilterChip` seçimi.
- **Ürün/UX:** P-06 ("Çevrimdışı" etiketi), P-07/P-08 (sıfırlama/`REPLACE_ALL` onayı), P-09 ("Daha sonra"/READY_TO_INSTALL), P-10 ham teknik hata metinleri, P-11 boş durum/ilk kullanım, P-12 silinmiş etikette ölü tıklama, P-13 Kalan/Bütçe terminolojisi, P-18 Drive "Bağlandı" durumu, P-26 OAuth test kullanıcısı notu, P-27 parıltı açıklaması, P-28 küçük onay/geri bildirimler, P-29 merged izin notu, P-30 adlandırma. (P-14/P-17/P-19 README'de ✅)
- **Build/CI:** B-02 ✅ (CI/release `lintDebug`), B-05 ✅ (`release-check`), B-06 ✅ (concurrency/timeout/raporlar), B-07 ◐ (`distributionSha256Sum` ✅; wrapper dosyalarının 8.14.3 ile yenilenmesi ayrı bakım), B-13 ⏳ (test boşlukları/Compose UI testleri), B-14 ◐ (Dependabot/SECURITY/CONTRIBUTING/issue şablonları ✅; bayat `feat/*` uzak dalları, branch protection/tag ruleset, CODEOWNERS/CODE_OF_CONDUCT sahip/uzak repo işi), B-15 ✅ (`-Xmx4g`, parallel, caching), B-16 ✅ (`isReturnDefaultValues` kaldırıldı).

### 3.3 Özellik adayları (en fazla 3; kapsam dışına saygılı)

**F-01 — Yedek sağlığı ve cihaz değişimi (öncelik 1)**
- **Kapsam:** Yerel; mevcut SAF + Drive akışı. Ayarlar → Yedekleme'de "Yedek durumu" (son dosya yedeği, son Drive yedeği tarihi/boyutu, "Şimdi Yedekle"), 30 gün hatırlatması; yeni cihaz/boş durumda "Yedekten geri yükle" kısayolu; `REPLACE_ALL` önizlemesinde ayar farkları; Drive doğrulama durumu; sıfırlamada "Drive yedeği korunur" bilgisi.
- **Kabul kriterleri:** Son dosya yedeği zamanı kalıcı; Drive metadata hatasında "Bağlı" yerine "Doğrulanamadı"; boş Geçmiş'ten 2 dokunuşta geri yükleme; yeni bağımlılık yok; testler yeşil.

**F-02 — İlk kullanım ve boş durum yönlendirmesi (öncelik 2)**
- **Kapsam:** İlk açılışta kapatılabilir, modal olmayan 3 adımlı satır ("Tutar gir → Gider/Gelir seç → ✓ ile kaydet"; `quick_start_dismissed` ile kalıcı); boş Geçmiş `EmptyState` + "Kayıt ekle"; boş Rapor etiketi + "Gider ekle"; ilk kayıttan sonra tek seferlik "Geçmiş'ten düzenleyebilirsin" ipucu.
- **Kabul kriterleri:** Boş kartlar CTA içerir; CTA'lar tek dokunuşla doğru ekrana/türe götürür; ipuçları kapatılabilir/kalıcı; TalkBack; yeni animasyon yok; boş durum testleri yeşil.

**F-03 — Geçmişte hızlı arama (öncelik 3)**
- **Kapsam:** Yalnız yerel Room; yeni bağımlılık yok (FTS yok; `LIKE`/bellek içi filtre); Geçmiş başlığında arama ikonu + tek satır (not, etiket adı, tutar; Türkçe `İ/ı` duyarsız); mevcut dönem filtresiyle birleşir; sonuç sayısı + "Aramayı temizle"; boş sonuç mesajı; düzenleme/silme/Geri Al aynı.
- **Kabul kriterleri:** 10.000 kayıtta arama <300 ms (cihazda); arama durumu Geçmiş kapanınca sıfırlanır; puan/etiket filtresiyle uyum; `tnum` tutar; testler (not/etiket/tutar, Türkçe büyük-küçük harf, boş sonuç).

## 4. Kalite kapısı (STANDARDS — 5 madde)

| # | Kapı | v100.06 kapanış kanıtı |
|---|---|---|
| 1 | Temiz build & kritik akış testleri yeşil | CI'da `testDebugUnitTest` + `lintDebug` + `assembleDebug`; `main`de imzasız `release-check`; release'te imza/sertifika/`sha256sum -c` assert'leri; cihaz testi; B-13 test boşlukları |
| 2 | Öncesi/sonrası boyut + bağımlılık farkı | `v100.05` → `v100.06` release (imzalı/imzasız) boyut farkı; `localeFilters` (B-11) ölçümü; yeni bağımlılık yok |
| 3 | AI Slop denetimi | U-03/U-04 (kontrast), U-06/U-07 (parıltı/animasyon), U-09/U-11/U-12/U-13/U-18 kapanışı; parıltı için sahip kararı (bilinçli kimlik + yazılı istisna veya varsayılan kapalı) |
| 4 | Animasyonlar ≤300 ms, GPU dostu, reduced-motion | U-06/U-07 süreleri ≤300 ms; bouncy kaldırılır; uygulama-düzeyi tercih veya sistem ölçeği + statik parıltı kararı belgelenir |
| 5 | ≤3 yeni özellik + ölü kod + 2–3 manuel senaryo | F-01…F-03 bütçesi; K-03/K-25, `strings.xml` ölü kaynakları, ölü ikonlar; en az 3 cihaz senaryosu (temiz kurulum → ilk kayıt → rapor → CSV; 320×568/360×640/yatay/fontScale 2.0; SAF/Drive yedek-geri yükle; ay dönümü; koyu/açık tema) |

## 5. Dalga planı

1. **Dalga 0 — Doküman/CI/tooling (bu set):** README, `CHANGELOG.md`, `UPGRADE_PLAN.md`, `release-notes.md`; `ci.yml`/`release.yml` sertleştirmesi; `gradle-wrapper.properties` checksum; `gradle.properties` bellek/paralel/caching. ✅
2. **Dalga 1 — P0 veri/çekirdek:** `d33dbdd` batch 1 (tutar, yedek doğrulama, DataStore, ay dönümü, bekleyen durum, CSV, `isReady`) ✅; kalanlar: U-01 (ana ekran), U-02 (açılış/tema), P-01/K-18 (rapor kapsamı), P-02 (gelir etiketi), K-10/K-11/K-12 (güncelleyici).
3. **Dalga 2 — UI/UX kalite kapısı + P1 + P2 temizlik:** `dfe9455` (P1) + P2 commit'i (K-25/K-26, U-19/U-22/U-23/U-24/U-26/U-29/U-30/U-31, P-07/P-23/P-30, B-10/B-11/B-16) ✅; B-13 UI testleri ve B-08 Kotlin yükseltmesi ayrı bakım.
4. **Dalga 3 — Özellikler + kalan P2:** F-01 → F-02 → F-03; P-20 (LICENSE kararı), P-21 (ekran görüntüleri), B-08 yükseltmesi (Kotlin 2.4.20+ kararlı sürüm, ayrı bakım PR'ı); B-09 `org.json` bağımlılığı kaldırılarak kapandı.
5. **Release v100.06:** `versionName`/`versionCode` bump (`100.06`/`10006`) ayrı commit → `main` → CI yeşil + `release-check` yeşil → `release-notes.md`/`CHANGELOG.md` güncel → `v100.06` tag push → release workflow (tag/version/main doğrulaması, test+lint+imzalı build, sabit `apksigner` + sertifika SHA-256 assert'i, `sha256sum -c`, `gh release create`) → asset doğrulama (`sha256sum -c`, `apksigner verify --print-certs`, sertifika `5844d402…c651c493`) → cihaz testi sahibi onayı → `yekun.md`/pano güncelleme → 5 maddelik kapı kanıtları.

## 6. Açık kararlar / sahip onayı

- **LICENSE:** MIT/Apache-2.0 mı, "Tüm hakları saklıdır" mı? Bu turda lisans bölümüne dokunulmadı.
- **`main` koruması + tag ruleset:** `v*` etiketlerini yalnız yöneticilerin push edebilmesi için branch protection/tag ruleset gerekir; workflow tag-in-main'i zorunlu kılar ama kural seti GitHub ayarıdır (bu turda değiştirilmedi).
- **Parıltı kimliği (U-06):** ✅ Karar uygulandı — varsayılan kapalı/opt-in, yalnız `OLED Koyu` temada açılabilir, ad `OLED Koyu` olarak sadeleştirildi (U-23); `YekunMotion` bütçesi ≤300 ms, bouncy yok.
- **Gelir etiketi modeli (P-02):** ✅ Karar uygulandı — ayrı `TagKind` kümeleri; gelir varsayılanları `Maaş`/`Ek Gelir`/`Diğer Gelir`; kullanıcı etiketleri gibi `Maaş` da silinebilir/yeniden adlandırılabilir, sıfırlamada varsayılanlar geri gelir.
- **Rapor kapsamı (P-01) ve CSV kapsamı:** ✅ Karar uygulandı — Rapor tüm bölümleriyle Geçmiş dönem filtresini izler; Rapor CSV dosya adı seçili dönemi yansıtır, Ayarlar CSV'si tüm işlemleri aktarır.
- **Kotlin/KGP CVE (B-08):** Kotlin 2.4.20+ kararlı sürüme yükseltme ayrı bakım PR'ı; `org.gradle.caching=true` bu kapanana kadar yalnız güvenilir cache ile kullanılmalı. `org.json:20261213` (B-09) yükseltmesi `d33dbdd` ile bağımlılık kaldırılarak karşılandı.
- **`gradle/actions` sürümü:** v6, `gradle-actions-caching` için ticari lisans şartları getiriyor; şu an MIT lisanslı v5.0.2'de kalındı. v6'ya geçiş sahip onayı ister.
- **Dependabot (`github-actions`/`gradle`), SECURITY/CONTRIBUTING, issue şablonları (B-14/P-23):** ✅ eklendi; CODEOWNERS/CODE_OF_CONDUCT ve bayat uzak `feat/*` dallarının silinmesi sahip/uzak repo işi olarak kaldı.

## 7. P2 kapanış notları (2026-12-28)

- **Tamamlanan:** B-10 (`UnusedResources` 16 → 0), B-11 (`localeFilters`), B-16 (`isReturnDefaultValues` kaldırıldı); K-25 (kopya kurulum/izin intent'leri `UpdateRepository`'ye bağlandı, `VERIFYING` fazı yayılıyor, kurulum açılamazsa APK temizliği, ölü `ensureDefaultTags`/`markDriveConnected` kaldırıldı); K-26 (`clearLocalArtifacts` + sıfırlama); K-19 (P-08 onay metniyle kapandı); U-19 (diyalog kaydırma), U-22 (Ayarlar sırası + `heading`), U-23 (`OLED Koyu`), U-24 (etiket silme/Drive kesme/üzerine yazma onayları), U-26 (`ExtraBold` kalıntıları), U-29 (kur yokken seçici), U-30 (ham hata metinleri), U-31 (ölü ikon/görsel); P-07 (sıfırlama kapsamı), P-23 (topluluk dosyaları), P-30 (adlandırma); U-25 kararı (`supportsRtl=false`, TR-only; string refactor ertelendi).
- **Doğrulama (P2 çalışma ağacı, `dfe9455` + P2 commit'i):** `testDebugUnitTest` **224/224** (22 sınıf; 0 fail/err/skip); `lintDebug` **0 hata / 31 uyarı + 1 ipucu** (`UnusedResources` 16 → 0); `assembleDebug` **13.307.270 B**; `assembleRelease` imzasız **1.896.728 B** (önceki 2.141.472 B; −244.744 B ≈ −%11,4), `resources.arsc` 302.212 B → 24.728 B, APK'daki dil config'i yalnız `tr`; `supportsRtl=false`; APK izinleri `INTERNET` + `REQUEST_INSTALL_PACKAGES` (+ AndroidX `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`); sürüm hâlâ `100.05`/`10005` (bump yapılmadı). `lintDebug assembleDebug assembleRelease` toplam 31m11s.
- **Ertelenen / sahip kararı:** B-13 (Compose UI/enstrümantasyon testleri; cihaz/emülatör ve yeni test bağımlılığı gerekir), B-08 (Kotlin/KGP 2.4.20+ kararlı sürüme yükseltme), B-14'ün kalanı (uzak dal silme, branch/tag protection, CODEOWNERS/CODE_OF_CONDUCT), P-20 (LICENSE), P-21 (ekran görüntüleri), U-27'nin metin dışı kalan token'ları (kart kenarı/tutamaç/etiket paleti açık varyantı), U-25 string refactor, `release` sürüm bump'ı + tag/release (sahip onayı), cihaz/emülatör doğrulaması.
