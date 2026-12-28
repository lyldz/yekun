## Yekün v100.06

> Bu sürümde yeni özellik eklenmedi; veri güvenliği, çekirdek sağlamlaştırma ve yayın/CI süreci iyileştirildi.

### Veri güvenliği ve çekirdek düzeltmeler
- **Tutar girişi güvenliği:** Tutar diyaloglarında `1.234,56` / `1,234.56` gibi binlik-ondalık ayraçlar doğru ayrıştırılır; en fazla 10 tam hane ve 2 ondalık hane sınırı uygulanır. 17+ haneli girişlerde çökme ve `45.000` gibi girişlerin `45,00` olarak kaydedilmesi riski giderildi.
- **Yedek doğrulama sıkılaştırması:** 10 MB dosya boyutu, işlem/etiket sayısı, `uuid`/not/etiket uzunluğu, ileri tarih, ay-tarih tutarlılığı (`2026-13` gibi geçersiz aylar) ve tutar üst sınırı kontrolleri eklendi; geri yükleme atomik kalır.
- **DataStore ve hata yolları:** Bozuk ayar dosyalarında güvenli varsayılanlara dönüş, geri yükleme/Drive yazma hatalarında hata yönetimi ve Drive bağlantı durumunun doğrulanması iyileştirildi.
- **CSV formül enjeksiyonu koruması:** `=`, `+`, `-`, `@`, sekme veya satır başıyla başlayan serbest metin hücreleri Excel uyumlu biçimde etkisizleştirilir; tutar sütunları sayısal kalır.
- **Gelir etiketleri:** Gider ve gelir etiketleri ayrıldı; gelir kayıtları `Maaş`, `Ek Gelir`, `Diğer Gelir` varsayılanlarıyla gelir, hızlı maaş gerçek `Maaş` etiketiyle kaydedilir. Mevcut kurulumlar şema v3'e otomatik geçer; yedekler etiket türünü korur.
- **Parıltı varsayılanı:** Yeni kurulumlarda parıltı kapalıdır; isteğe bağlı olarak yalnız OLED koyu temada açılır.
- **Ay dönümü ve gece yarısı:** Tarih/ay hesapları yenilendiğinde kayıtların yanlış aya düşmesi riski azaltıldı; yükleme tamamlanmadan onaylanan kayıtların etiketsiz/yanlış para birimiyle oluşması engellendi.
- **Drive/SAF bekleyen işlemler:** Ekran döndürmede bekleyen Drive/SAF işlemleri ve onay durumu korunur; sessizce yok sayılan işlem ve takılı "işlem sürüyor" durumu giderildi.
- **Temizlik:** Kullanılmayan eski yıkıcı JSON içe aktarma yolu, ölü olay/efektler ve kullanılmayan `org.json` test bağımlılığı kaldırıldı. Yedekleme yalnızca Android SAF JSON dosyası ve isteğe bağlı Google Drive (`appDataFolder`) üzerinden yürür.
- **Ana ekran düzeni:** Küçük ekran/16:9/yatay modda tuş takımı en az 48 dp yükseklikle erişilebilir kalır; üst kart gerekirse kaydırılabilir, ipucu/güncelleme şeridi tuşları sıkıştırmaz.
- **Soğuk açılış:** Pencere arka planı tema ile eşlenir ve yükleme ekranı gösterilir; açık/koyu tema ilk kare flaşı giderilir.
- **Rapor ve CSV:** Rapor ekranının tüm bölümleri aynı dönem filtresini izler; Rapor CSV'si seçili dönemi, Ayarlar CSV'si tüm işlemleri aktarır.
- **Arayüz ve erişilebilirlik:** Açık tema kontrastı iyileştirildi; dinamik koyu temada gelir onay tuşu okunur; animasyonlar 240 ms altına indirildi, bouncy spring kaldırıldı; tüm sayısal stiller `tnum`; 48 dp dokunma hedefleri, seçim durumu semantiği, görünür `FilterChip` seçimi, boş durum aksiyonları, düzenleme sheet'inde klavye uyumu ve büyük yazı tipi taşma düzeltmeleri.
- **Güncelleyici güvenliği:** Güncelleme indirmeleri yalnız izinli GitHub HTTPS adreslerinden ve sınırlı boyutta yapılır; APK'nın paket adı, sürüm kodu ve imzası kurulumdan önce doğrulanır; iptal/yeniden deneme yarışları giderildi.
- **Onaylar ve sıfırlama:** Etiket silme, Drive bağlantısını kesme ve mevcut Drive yedeğinin üzerine yazma artık onay ister. “Tüm Verileri Sıfırla” yalnız bu cihazdaki işlem ve özel etiketleri siler (varsayılan etiketler geri gelir); Drive yedeğiniz ve ayarlarınız korunur, geçici paylaşım kopyaları ile indirilen güncelleme dosyaları temizlenir.
- **Diyaloglar:** Dönem Özeti, sürüm notları ve para birimi listesi küçük ekranlarda/büyük yazı tipinde kaydırılabilir; kurlar yüklenmeden para birimi seçici yanıltıcı seçim sunmaz.
- **Güncelleme durumu:** İndirme sonrası doğrulama sırasında “doğrulanıyor” durumu gösterilir; kurulum ekranı açılamazsa indirilen APK temizlenir.
- **Ayarlar ve adlandırma:** Yedekleme bölümü ayarlarda daha üstte; tema adı `OLED Koyu`; ekran okuyucu etiketleri başlıklarla tutarlı; hata mesajları sade Türkçe.
- **Temizlik:** Kullanılmayan ikon, string ve bildirim görseli kaldırıldı; release kaynakları yalnız `tr` ile filtrelenir; arayüz Türkçe/LTR olduğu için `supportsRtl` kapatıldı.

### CI, release ve tedarik zinciri
- Release iş akışı tag (`v100.xx`) ile `versionName`/`versionCode` eşleşmesini ve tag commit'inin `origin/main` atası olduğunu doğrular; yanlış tag'te kalıcı güncelleme döngüsü riski kapatıldı.
- CI'da `lintDebug`, `main` push'unda imzasız `assembleRelease`/`release-check` (R8, kaynak küçültme, `lintVitalRelease`) eklendi; test/lint raporları başarısızlıkta da artefakt olarak saklanır. `concurrency` ve `timeout-minutes` eklendi.
- Release'te sabit `apksigner` (`build-tools/35.0.0`), beklenen sertifika SHA-256 assert'i (`5844d402…c651c493`), `sha256sum -c`, 4 keystore secret'ının erken kontrolü ve imzalı APK assert'i eklendi.
- Action'lar tam commit SHA'sına pinlendi; CI `contents: read`, release'te yalnız publish job'ı `contents: write` kullanır; `actions/checkout` `persist-credentials: false`.
- Release notları artık Türkçe `release-notes.md` / `CHANGELOG.md` kaynağından üretilir; `generate_release_notes` kapatıldı. Gradle wrapper dağıtımı `distributionSha256Sum` ile doğrulanır.

### Dokümantasyon
- `CHANGELOG.md` ve `UPGRADE_PLAN.md` eklendi; README'de güncelleme denetimi/ağ anlatımı, CSV başlığı, sürümleme şeması, `v100.01` imza geçiş notu, mahremiyet notu, arayüz dili ve CI/release akışı güncellendi.

### Geçiş notları
- `v100.01` debug imzalı olduğu için `v100.02` öncesinde kaldırılması gerekir; `v100.02` ve sonrası aynı release anahtarıyla imzalanır.
- `v100.05`'ten geçiş doğrudan yapılabilir; veritabanı şeması v2'den v3'e otomatik geçer (gelir etiketi `kind` sütunu ve gelir varsayılanları; ek işlem gerekmez).
