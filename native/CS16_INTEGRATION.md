# Trueng: Xash3D ve CS16Client aynı APK içinde

Bu entegrasyon CS16Client'in istemci, menü, ReGameDLL ve YaPB bileşenlerini
Xash3D Android APK'sına ekler. Önceki birleşik APK'da CS 1.6'nın mevcut `valve`
ve `cstrike` oyun dosyalarıyla Redmi Pad 2 / Android 16 üzerinde çalıştığı
kullanıcı tarafından doğrulandı.

Güncel aşama aynı APK'ya AMX Mod X **1.10.0.5488** çekirdeği, iki deneme ve iki
yardım/dil eklentisi eklenmesidir; Pawn hücreleri standart 32 bit kalır. Metamod sürümünün tablette görüldüğü
kullanıcı tarafından doğrulandı. Yeni testin kapsamı ve cihaz adımları
[AMXX entegrasyonunda](AMXX_INTEGRATION.md), sunucu yükleme yolu
[Metamod entegrasyonunda](METAMOD_INTEGRATION.md) açıklanır.

## Derleme

GitHub Actions'ta **Build Xash3D Android Engine** iş akışı kullanılır.
`android-apk.yml` ayrı başlangıç arayüzünü derler; bu entegrasyon o uygulamada
değildir.

İş akışı sırasıyla:

1. Ana projeyi ve kayıtlı alt depo sürümlerini indirir.
2. `scripts/trueng/prepare_engine.py` ile Xash3D değişikliklerini uygular.
3. Mevcut Xash3D betiğiyle Android SDK, NDK ve diğer bağımlılıkları hazırlar.
4. `scripts/trueng/build_cs16_android.sh` ile CS16Client'i derler.
5. `scripts/trueng/build_metamod_android.sh` ile kayıtlı Metamod kaynağına Android
   yamasını uygular ve Metamod'u aynı ABI'ler için derler.
6. `scripts/trueng/build_amxx_android.sh` ile AMXX çekirdeğini, host 5488
   derleyicisiyle dört Pawn eklentisini derler ve kaynakları hazırlar.
7. Xash3D'nin mevcut Gradle/Waf derlemesiyle tek APK oluşturur.
8. `scripts/trueng/verify_apk.py` ile oyun, Metamod ve AMXX kütüphanelerini,
   ELF mimarilerini, CS arşivini ve standart 32 bit Pawn çıktısını doğrular.

Başarılı iş akışının çıktısı: **Trueng-Xash3D-AMXX-5488** artifact'i içindeki
`xash3d-fwgs-android.apk`.

### Yerel Linux derlemesi

Xash3D'nin `scripts/gha/deps_android.sh` hazırlığı tamamlandıktan sonra proje
kökünde:

```bash
python3 scripts/trueng/prepare_engine.py
bash scripts/trueng/build_cs16_android.sh
bash scripts/trueng/build_metamod_android.sh
bash scripts/trueng/build_amxx_android.sh
bash scripts/trueng/build_amxx_compiler.sh
python3 scripts/trueng/prepare_amxx_assets.py
```

Ardından Xash3D'nin mevcut `scripts/gha/build_android.sh` betiği kendi kaynak
dizininde ve `GITHUB_WORKSPACE` o dizini gösterecek şekilde çalıştırılır.

Varsayılan mimariler `armeabi-v7a`, `arm64-v8a` ve `x86`; CS, Metamod ve AMXX bileşenleri
motorla aynı NDK 29.0.14206865 ve Android API 21 tabanıyla derlenir.
`TRUENG_ABIS`, `TRUENG_JOBS`, `TRUENG_ANDROID_NDK` ve `TRUENG_CMAKE` değişkenleri
yerel derlemeyi uyarlamak için kullanılabilir. APK'da motorun sunduğu her ABI
için CS, Metamod ve AMXX kütüphaneleri de bulunmalıdır.

## Nasıl çalışır?

CS16Client ayrı bir Android uygulaması olarak Gradle projesine eklenmez.
CMake ile üretilen dört CS kütüphanesi Xash3D'nin `jniLibs` dizinine eklenir.
ReGameDLL hedefi ayrıca `scripts/trueng/cs16/trueng_menu_bridge.cpp` dosyasını
derler. Dışa aktarılan `Trueng_AMXX_PrepareMenu_v1` işlevi AMXX menülerini
gerçek oyuncu sınıfı üzerinden hazırlar; Android için masaüstü private-data
ofsetleri kullanılmaz.

Half-Life ve CS'nin istemci dosya adları çakıştığı için CS hedeflerinin gerçek
çıktı adları değiştirilir:

| Bileşen | ARM64 dosya adı |
| --- | --- |
| CS istemci | `libtrueng_csclient_android_arm64.so` |
| CS menü | `libtrueng_csmenu_android_arm64.so` |
| CS oyun sunucusu | `libcs_android_arm64.so` |
| YaPB botları | `libyapb_android_arm64.so` |

Oyun listesinden `cstrike` seçildiğinde başlatıcı bu dört kütüphaneyi kendi
paketinde bulur ve `-clientlib @trueng_csclient -menulib @trueng_csmenu`
parametrelerini kullanır. Güncel deneme sürümünde `-dll @metamod` seçilir;
Metamod gerçek CS oyun sunucusunu ve AMXX çekirdeğini yükler. YaPB bot ayarı
açıksa YaPB de Metamod eklentisi olarak yüklenir. Metamod eksikse hazırlık aşaması açıklayıcı hata verir.
Diğer oyunlar mevcut başlatma yolunu kullanır.

CS ek kaynakları `assets/trueng/cs16-extras.pk3` içinde tutulur. Başlatıcı arşivi
uygulamanın özel dizinine atomik olarak kopyalar. Dosya sistemi arşivi yalnızca
`cstrike` için, motor kaynaklarının üstünde ve kullanıcının oyun dosyalarının
altında öncelikle bağlar. Başlatıcının CS arşivi ve ürettiği Metamod ayarları
uygulamanın özel dizinindedir; oyun verisi klasörlerine kurulum ayarı yazılmaz.

Paket kimliği ve mevcut debug imza yapılandırması korunur. CI'nın continuous
derlemesi tablette **Trueng Xash3D (Test)** adıyla görünür; sürüm adı
`0.21-trueng-amxx5488-commands1-12203a9` olur. Paket kimliği `su.xash.engine.test` kalır.
Standart FWGS güncelleyicisi bu özel derlemeyi tekrar standart motor APK'sıyla
değiştirmemesi için kapalıdır.

## Doğrulama ve cihaz testi

Kaynak yaması, kayıtlı Xash3D sürümünün temiz kopyasına uygulanabilmelidir.
`prepare_engine.py` farklı bir kaynak düzeninde sessizce dosya değiştirmek
yerine açıklayıcı hata verir; tamamen uygulanmış yamayı da tanır.

Önceki CS16 APK'sı için kullanıcıdan çalışma doğrulaması alındı. Yeni AMXX
sürümünde kurulumdan sonra:

1. Oyun klasörü olarak mevcut `xash` dizinini seç.
2. **Counter-Strike 1.6** seç: ayrı CS16Client indirme isteği gelmemeli.
3. Ana menüye gir ve **New Game** ile bir harita aç.
4. `xash/trueng-amxx.log` içindeki Metamod/AMXX sürümlerini, gerçek GameDLL
   yolunu ve `TRUENG_AMXX_SMOKE PASS` kaydını kontrol et. Seçilen oyun kökü farklıysa günlük o dizindedir.
5. YaPB açık ve kapalıyken yerel oyun oluşturmayı kontrol et; açıkken eklenti
   listesinde YaPB'nin `RUN` durumunu ve oyunda botların çalışmasını doğrula.
6. Uygulamadan çıkıp Half-Life'ı aç; mevcut oyunun ve menüsünün çalıştığını doğrula.

Günlük normal yeni başlatmada yenilendiği için her denemenin kaydını sonraki
başlatmadan önce sakla. Bir sorun olursa bu günlük veya uygulamanın çökme kaydı
incelenir. Native derleme ve paket kontrolünden sonra Android çalışma testi
ayrıca tamamlanmalıdır. Oyun verileri kullanıcı tarafından sağlanır; bu depo
ticari oyun dosyaları içermez.
