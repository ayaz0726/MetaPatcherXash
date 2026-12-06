# Trueng: Xash3D ve CS16Client aynı APK içinde

Bu değişiklik CS16Client'in istemci, menü, ReGameDLL ve YaPB bileşenlerini mevcut
Xash3D Android APK'sına ekler. Hedef ilk cihaz testi, Redmi Pad 2 üzerinde mevcut
`valve` ve `cstrike` oyun dosyalarıyla CS 1.6 açılmasıdır.

Metamod ve AMX Mod X bu aşamada dahil değildir. AMXX 1.10.0.5488 uyarlaması,
yerel CS oyunu doğrulandıktan sonraki ayrı geliştirme aşamasıdır.

## Derleme

GitHub Actions'ta **Build Xash3D Android Engine** iş akışı kullanılır.
`android-apk.yml` ayrı başlangıç arayüzünü derler; bu entegrasyon o uygulamada
değildir.

İş akışı sırasıyla:

1. Ana projeyi ve kayıtlı alt depo sürümlerini indirir.
2. `scripts/trueng/prepare_engine.py` ile Xash3D değişikliklerini uygular.
3. Mevcut Xash3D betiğiyle Android SDK, NDK ve diğer bağımlılıkları hazırlar.
4. `scripts/trueng/build_cs16_android.sh` ile CS16Client'i derler.
5. Xash3D'nin mevcut Gradle/Waf derlemesiyle tek APK oluşturur.
6. `scripts/trueng/verify_apk.py` ile gerekli oyun kütüphanelerinin, ABI'lerin ve
   CS ek kaynak arşivinin APK'da bulunduğunu doğrular.

Çıktı: **Trueng-Xash3D-Android** artifact'i içindeki
`xash3d-fwgs-android.apk`.

### Yerel Linux derlemesi

Xash3D'nin `scripts/gha/deps_android.sh` hazırlığı tamamlandıktan sonra proje
kökünde:

```bash
python3 scripts/trueng/prepare_engine.py
bash scripts/trueng/build_cs16_android.sh
```

Ardından Xash3D'nin mevcut `scripts/gha/build_android.sh` betiği kendi kaynak
dizininde ve `GITHUB_WORKSPACE` o dizini gösterecek şekilde çalıştırılır.

Varsayılan mimariler `armeabi-v7a`, `arm64-v8a` ve `x86`; tüm CS bileşenleri
motorla aynı NDK 29.0.14206865 ve Android API 21 tabanıyla derlenir.
`TRUENG_ABIS`, `TRUENG_JOBS`, `TRUENG_ANDROID_NDK` ve `TRUENG_CMAKE` değişkenleri
yerel derlemeyi uyarlamak için kullanılabilir. APK'da motorun sunduğu her ABI
için CS kütüphaneleri de bulunmalıdır.

## Nasıl çalışır?

CS16Client ayrı bir Android uygulaması olarak Gradle projesine eklenmez.
CMake ile üretilen dört native kütüphane Xash3D'nin `jniLibs` dizinine eklenir.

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
parametrelerini kullanır. Bot ayarına göre `-dll @yapb` veya `-dll @cs` seçilir.
Diğer oyunlar mevcut başlatma yolunu kullanır.

CS ek kaynakları `assets/trueng/cs16-extras.pk3` içinde tutulur. Başlatıcı arşivi
uygulamanın özel dizinine atomik olarak kopyalar. Dosya sistemi arşivi yalnızca
`cstrike` için, motor kaynaklarının üstünde ve kullanıcının oyun dosyalarının
altında öncelikle bağlar. `valve` veya `cstrike` dizinine kurulum dosyası yazılmaz.

Paket kimliği ve mevcut debug imza yapılandırması korunur. CI'nın continuous
derlemesi, bu varyantın kaynakları nedeniyle tablette **Xash3D FWGS (Test)**
adıyla görünür; sürüm adı `0.21-trueng-cs16-12203a9` olur. Standart FWGS
güncelleyicisi bu özel derlemeyi tekrar standart motor APK'sıyla değiştirmemesi
için kapalıdır.

## Doğrulama ve cihaz testi

Kaynak yaması, kayıtlı Xash3D sürümünün temiz kopyasına uygulanabilmelidir.
`prepare_engine.py` farklı bir kaynak düzeninde sessizce dosya değiştirmek
yerine açıklayıcı hata verir; tamamen uygulanmış yamayı da tanır.

Paket kontrolü Android'de oyunun çalıştığını kanıtlamaz. Kurulumdan sonra:

1. Oyun klasörü olarak mevcut `xash` dizinini seç.
2. **Counter-Strike 1.6** seç: ayrı CS16Client indirme isteği gelmemeli.
3. Ana menüye gir ve **New Game** ile bir harita aç.
4. YaPB açık ve kapalıyken yerel oyun oluşturmayı kontrol et.
5. Uygulamadan çıkıp Half-Life'ı aç; mevcut oyunun ve menüsünün çalıştığını doğrula.

Bir sorun olursa oyunun başlatma günlüğü veya uygulamanın çökme kaydı gerekir.
Oyun verileri kullanıcı tarafından sağlanır; bu depo ticari oyun dosyaları içermez.
