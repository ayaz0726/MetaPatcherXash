# Trueng: Metamod Android deneme sürümü

Bu aşama, çalıştığı kullanıcı tarafından doğrulanan birleşik Xash3D/CS16Client
APK'sına Metamod-FWGS ekler. Amaç Redmi Pad 2 / Android 16 üzerinde Metamod'un
gerçek CS oyun sunucusunu yüklemesini, YaPB'yi isteğe bağlı eklenti olarak
çalıştırmasını ve **New Game** ile harita açılmasını doğrulamaktır.

Metamod sürümünün tablette görüldüğü kullanıcı tarafından doğrulandı. Güncel
APK, bu katmanın üzerine **AMX Mod X 1.10.0.5488** çekirdeği, iki deneme eklentisi
ve yardım/dil komutlarını ekler. Dört Pawn eklentisi de standart 32 bit hücreler
kullanır. AMXX cihaz testi ve kapsam sınırları
[AMXX_INTEGRATION.md](AMXX_INTEGRATION.md) içinde açıklanır.

## Kaynak ve derleme

Metamod kaynağı [FWGS/metamod-fwgs](https://github.com/FWGS/metamod-fwgs)
alt deposudur; kullanılan commit:

```text
7cb9a6cc94c1b0248080691137a6adfb55a468c2
```

`scripts/trueng/build_metamod_android.sh`, kaynak commit'ini doğrular,
`scripts/trueng/metamod-android.patch` yamasını uygular ve Metamod'u derler.
Yama zaten uygulanmışsa yeniden kullanılabilir; uyuşmayan yerel değişiklikler
sessizce silinmez.

GitHub Actions sırası CS16Client → Metamod → AMXX → Xash3D APK → APK içerik kontrolüdür.
Tam akış [CS16_INTEGRATION.md](CS16_INTEGRATION.md) içinde açıklanır. Başarılı
iş akışı **Trueng-Xash3D-AMXX-5488** artifact'ini üretir; APK adı
`xash3d-fwgs-android.apk` olarak kalır.

Derleme NDK **29.0.14206865**, Android API **21** tabanı ve `c++_static` kullanır.
Üretilen kütüphaneler motorun `android/app/src/main/jniLibs/<ABI>/` dizinine
yerleştirilir:

| Android ABI | Metamod dosyası | Gerçek CS GameDLL |
| --- | --- | --- |
| `armeabi-v7a` | `libmetamod_android_armv7l.so` | `libcs_android_armv7l.so` |
| `arm64-v8a` | `libmetamod_android_arm64.so` | `libcs_android_arm64.so` |
| `x86` | `libmetamod_android_i386.so` | `libcs_android_i386.so` |

## Başlatıcı ve özel ayarlar

Oyun listesindeki paketlenmiş `cstrike` seçimi aşağıdaki seçeneklerle başlar:

```text
-dll @metamod -clientlib @trueng_csclient -menulib @trueng_csmenu -log trueng-amxx.log
```

Bu seçenekler mevcut kullanıcı argümanlarından önce yer alır. Motor ilk eşleşen
seçeneği kullandığı için Metamod yolu ve deneme günlüğünün adı korunur.
Başlatıcı `-console` seçeneğini sağlar, `+meta version +meta list +amxx version` komutlarını
ekler; `-dev` seviyesini yükseltmez.

`gamelibdir`, Android'in bu uygulama süreci için seçtiği `nativeLibraryDir`
dizinidir. Metamod kütüphanesi yoksa oyun hazırlığı açıklayıcı hatayla durur.
Başlatıcı her açılışta aşağıdaki dosyaları IO iş parçacığında atomik olarak
yeniler:

| Özel dosya | İçerik |
| --- | --- |
| `<filesDir>/trueng/metamod/config.ini` | `gamedll` ile bu kurulumun mutlak CS GameDLL yolu |
| `<filesDir>/trueng/metamod/plugins.ini` | Bu kurulumun mutlak AMXX yolu; bot ayarı açıksa ayrıca YaPB yolu |

ARM64 için üretilen satırların biçimi şöyledir; `<nativeLibraryDir>` çalışma
anında bulunan gerçek dizini temsil eder:

```ini
; config.ini
gamedll <nativeLibraryDir>/libcs_android_arm64.so
```

```ini
; plugins.ini, AMXX ve YaPB açıkken
linux <nativeLibraryDir>/libamxmodx_android_arm64.so
linux <nativeLibraryDir>/libyapb_android_arm64.so
```

Botlar kapalıyken `plugins.ini` yalnızca AMXX kütüphanesini yükler. Bu deneme sürümündeki
eklenti listesi başlatıcı tarafından yönetilir ve her açılışta yeniden üretilir.
Kullanıcının `cstrike/addons` dosyaları değiştirilmez.

XashActivity aşağıdaki ortam değişkenlerini native başlangıçtan önce aktarır:

| Değişken | Anlamı |
| --- | --- |
| `TRUENG_METAMOD_CONFIG` | Özel `config.ini` dosyasının mutlak yolu |
| `TRUENG_METAMOD_PLUGINS` | Özel `plugins.ini` dosyasının mutlak yolu |
| `XASH3D_BUNDLED_GAME_EXTRAS` | Mevcut CS ek kaynak arşivinin özel kopyası |
| `TRUENG_AMXX_ROOT` | AMXX kaynaklarının hazırlandığı uygulamaya özel kök |

Metamod yaması başlatıcı ayarlarını başlangıç komutlarından önce okur. Bu açık
yollar eksikse hata verir; ortak oyun klasöründeki başka ayarlara sessizce
geçmez. Başlatıcı ayarı varken eski `mm_gamedll` localinfo değeri paketlenmiş
GameDLL yolunu değiştiremez. YaPB doğrudan GameDLL olarak değil, Metamod
eklentisi olarak yüklenir; diğer oyunların başlatma yolu korunur.

## Android ve ABI değişiklikleri

Yama Android'de ayrı `pthread` kütüphanesiyle bağlamayı kaldırır ve
`RTLD_DEEPBIND` seçeneğini yalnızca tanımlı olduğu platformlarda kullanır.
Modül adresi tespiti hata kontrollerini düzeltir; `/proc/<pid>/maps` adreslerini
işaretçi genişliğine uygun `SCNxPTR` biçimiyle okur.

Metamod'un motor arayüzü Xash3D/ReGameDLL ile eşleştirilir:
`pfnPvAllocEntPrivateData` boyutu `long`, `pfnFunctionFromName` sonucu ve
`pfnNameForFunction` argümanı `void *` olur. Böylece ARM64 işaretçileri bu
çağrı noktalarında 32 bit tamsayıya daraltılmaz; ilgili Metamod sarmalayıcıları
da aynı imzaları kullanır.

## Tamamlanan kontroller

- Metamod üç ABI için NDK ile başarıyla derlendi.
- ELF sınıfı/mimarisi, SONAME, gerekli dışa aktarımlar ve yalnızca Android sistem
  kütüphanelerine olan dinamik bağımlılıklar incelendi. ARM64 LOAD bölümlerinin
  16 KiB hizalaması kontrol edildi.
- Xash3D, yamalı Metamod ve ReGameDLL arasındaki ortak yapı boyutları,
  hizalamalar ve alan ofsetleri üç ABI için gerçek NDK derleyicisiyle karşılaştırıldı.
- APK doğrulama betiği tüm ABI'lerde Metamod dosyasını da zorunlu tutacak şekilde
  güncellendi.

APK CI sonucu ilgili GitHub Actions çalışmasından ayrıca kontrol edilir.
Yapı düzeni, ELF ve APK kontrollerinden sonra gerçek cihazda yükleme, eklenti
başlatma ve oyun testi tamamlanmalıdır.

## Günlük ve cihaz testi

1. Başarılı CI çıktısından `xash3d-fwgs-android.apk` dosyasını kur. Uygulama adı
   **Trueng Xash3D (Test)**, sürüm adı `0.21-trueng-amxx5488-commands1-12203a9` olmalıdır.
   Önceki Trueng continuous derlemesinin `su.xash.engine.test` paket kimliği ve
   debug imzası korunur.
2. Mevcut oyun kökünü seç, **Counter-Strike 1.6**'yı aç ve **New Game** ile bir
   haritaya gir. Menünün görünmesine ek olarak oynanabilir harita açılışını kontrol et.
3. Uygulamadan çıktıktan sonra seçili oyun kökündeki `trueng-amxx.log` dosyasını
   incele. Oyun kökü `xash` ise yol `xash/trueng-amxx.log` olur.
4. YaPB açıkken eklenti listesinde YaPB için `RUN` durumunu ve haritada botların
   çalışmasını kontrol et. Botlar kapalıyken YaPB yüklenmemeli; yerel harita
   yine açılmalıdır.
5. Her denemenin günlüğünü kaydet; uygulamayı yeniden başlatıp aynı testi tekrar
   et ve Half-Life'ın mevcut çalışmasını da kontrol et.

Başlatıcı otomatik olarak `meta version`, `meta list` ve `amxx version` çalıştırır. Kayıtlı
motor sürümünde `SV_InitGame`, bu başlangıç komutları yürütülmeden önce çağrılır.
Native yükleyici ayrıca kendi başlangıç kontrol noktasında şu satırı, sürüm
bilgisini, gerçek GameDLL yolunu ve eklenti tablosunu yazdırır:

```text
[Trueng] Metamod loader initialized; plugin status follows.
```

Bu satır yükleyicinin o noktaya ulaştığını gösterir. Eklentilerin başarılı
olduğunu veya bir haritanın açıldığını tek başına bildirmez; tabloda `fail` veya
`badf` görülebilir. GameDLL satırında kurulu APK'nın `libcs_android_<arch>.so`
yolu beklenir. Güncel AMXX sürümünde YaPB kapalıyken eklenti listesinde AMXX
bulunmalı; YaPB bulunmamalıdır.

Günlük normal yeni süreç başlangıcında `w+` moduyla yenilenir; motor içinden
oyun değiştirildiğinde ekleme modu kullanılabilir. Sonuçları kaybetmemek için
her denemenin dosyasını sonraki açılıştan önce sakla. Sorun olduğunda bu metin
dosyasını paylaşmak yeterlidir; ekran görüntüsü veya elle konsol komutu gerekmez.
