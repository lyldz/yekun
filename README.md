<img src="assets/icon.svg" width="64" height="64" alt="">

# Yekün

Created in [T3 Code](https://t3.codes).

## Hakkında

Yekün, gelir ve giderlerinizi kuruş hassasiyetinde (`Long`) takip etmenizi sağlayan Android uygulamasıdır. Veriler cihazda Room ve DataStore ile saklanır. Uygulama ayrıca JSON dosyasıyla yerel yedekleme/geri yükleme ve Google Drive API v3 (`appDataFolder`) üzerinden isteğe bağlı bulut yedeklemesi sunar.

## Google Cloud Console OAuth Kurulumu

Google Drive yedeklemesi, Google Identity Authorization API ve `https://www.googleapis.com/auth/drive.appdata` kapsamıyla yalnızca uygulamanın kendi gizli Drive klasörüne (`appDataFolder`) erişir. `google-services.json` gerekmez.

1. [Google Cloud Console](https://console.cloud.google.com/) üzerinde bir proje oluşturun veya mevcut projeyi seçin.
2. **APIs & Services → Library** bölümünden **Google Drive API**'yi etkinleştirin.
3. **APIs & Services → OAuth consent screen** bölümünde uygulama adı, destek e-postası ve geliştirici bilgilerini doldurun. Kapsam olarak `https://www.googleapis.com/auth/drive.appdata` (`drive.appdata`) ekleyin; uygulamayı test veya yayın (production) moduna alın.
4. **APIs & Services → Credentials → Create Credentials → OAuth client ID** adımlarını izleyin ve tür olarak **Android** seçin:
   - **Package name:** `com.lyldz.yekun`
   - **SHA-1 certificate fingerprint:** aşağıdaki komutlarla aldığınız parmak izi.
5. Debug ve release imzaları farklı SHA-1 ürettiği için her biri için ayrı bir Android OAuth istemcisi oluşturun.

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

Çıktıdaki `SHA1` (veya `SHA-1`) satırındaki değeri (`AA:BB:CC:...`) Google Cloud Console'daki ilgili Android OAuth istemcisine ekleyin. İmza değiştiğinde (ör. farklı makine veya keystore) yeni bir OAuth istemcisi tanımlanması gerekir.
