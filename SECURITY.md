# Güvenlik Politikası

Yekün kullanıcı verisini öncelikle cihazda tutar; yedekleme, güncelleme ve döviz kurları
yalnızca kullanıcının tetiklediği veya açıkça kapattığı akışlarda ağa çıkar. Güvenlik
açıklarını sorumlu biçimde bildirmenizi rica ederiz.

## Desteklenen sürümler

| Sürüm | Güvenlik düzeltmeleri |
|---|---|
| `v100.06` (geliştirme / yayınlanacak sürüm) | ✅ |
| `v100.05` ve öncesi | ❌ (desteklenmiyor; en son sürüme güncelleyin) |

## Açık bildirimi

- **Genel issue açmayın.** Açığı GitHub'ın özel güvenlik danışmanlığı akışıyla bildirin:
  depodaki **Security → Report a vulnerability** (veya
  <https://github.com/lyldz/yekun/security/advisories/new>).
- Bildirimde etkilenen sürüm, konu, tekrar üretme adımları ve varsa kavram kanıtı
  (PoC) bulunsun. Gerçek kullanıcı verilerini, erişim belirteçlerini veya keystore
  parolalarını eklemeyin.
- Raporu özel kanalda tutup düzeltme yayınlanana kadar kamuya açıklamamanızı rica ederiz.

## Kapsam

Kapsam içi:

- Uygulama kodu (`app/src/main`), veritabanı migrasyonları, yedek/geri yükleme
  doğrulaması (`BackupValidator`, `BackupRepository`) ve CSV/JSON dışa aktarımı.
- Güncelleme akışı: URL/redirect allowlist'i, SHA-256 doğrulaması, indirilen APK'nın
  paket adı/sürüm kodu/imza ön kontrolü ve kurulum intent'i.
- Ağ uç noktaları: GitHub Releases/API/Atom, Google Drive `appDataFolder`,
  `open.er-api.com` ve yedek `api.exchangerate-api.com`.
- CI/release iş akışları (`.github/workflows/`), bağımlılık/wrapper doğrulaması ve
  release sertifika kontrolü.

Kapsam dışı:

- Google, GitHub veya döviz kuru sağlayıcılarının kendi altyapılarındaki sorunlar.
- Yalnızca root'lu/ele geçirilmiş cihaz, fiziksel erişim veya kullanıcı hesabının
  ele geçirilmesiyle mümkün olan saldırılar.
- Sosyal mühendislik, oltalama ve üçüncü taraf uygulamalar.

## Süreç ve beklentiler

- İlk yanıt için en iyi çaba: **7 gün**; düzeltme süresi önem derecesine ve
  kullanılabilirliğe göre belirlenir.
- Onaylanan açıklar için düzeltme, test ve sürüm notu hazırlanır; koordineli
  açıklama zamanı sizinle birlikte belirlenir.
- Bu proje gönüllü/bireysel bir projedir; ödül (bug bounty) programı yoktur.

## Güvenli liman

İyi niyetle, kendi cihazınızda/hesabınızda ve kullanıcı verilerine erişmeden yaptığınız
güvenlik araştırmaları için yasal adım atmayacağız. Kuralları aşan testler
(hizmet aksatma, başkalarının verisine erişim, izinsiz otomatik tarama) bu kapsam
dışındadır.
