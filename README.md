# Trueng Xash3D — Android

Bu proje, Xash3D FWGS motorunu, CS16Client bileşenlerini ve Metamod-FWGS'yi tek
Android APK'sında birleştirir. **Mevcut aşama Metamod deneme sürümüdür; AMX Mod X
henüz dahil değildir.** Sonraki AMXX uyarlamasının hedef sürümü **1.10.0.5488**'dir.

Önceki birleşik CS16Client APK'sında CS 1.6'nın Redmi Pad 2 / Android 16 üzerinde
çalıştığı kullanıcı tarafından doğrulandı. Metamod'un üç Android mimarisi için
native derleme ve ABI kontrolleri tamamlandı. APK sonucu ilgili GitHub Actions
çalışmasından, Metamod ile yerel oyun ise tablette ayrıca doğrulanır.

## Hangi uygulama derleniyor?

| GitHub Actions iş akışı | Çıktı |
| --- | --- |
| **Build Xash3D Android Engine** (`xash3d-android.yml`) | Xash3D, CS16Client ve Metamod deneme APK'sı |
| **Build Android APK** (`android-apk.yml`) | İlk klasör seçme/prototip arayüzü; oyun motoru içermez |

Oyun için **Build Xash3D Android Engine** iş akışını kullan.
İş akışı başarıyla tamamlandığında **Trueng-Xash3D-Metamod** artifact'ini indirip
ZIP'i aç; kurulacak dosya yine `xash3d-fwgs-android.apk` adındadır.

| Özellik | Bu deneme sürümü |
| --- | --- |
| Tablette görünen uygulama adı | `Trueng Xash3D (Test)` |
| Paket kimliği | `su.xash.engine.test` |
| Sürüm adı | `0.21-trueng-metamod-12203a9` |

Önceki Trueng continuous derlemesinin paket kimliği ve debug imzası korunur.
Mevcut `valve` ve `cstrike` oyun dosyaları kullanıcı tarafından sağlanır.
Bu depo ticari oyun dosyalarını içermez.

## Tablette Metamod testi

1. Uygulamada mevcut `xash` oyun klasörünü seç ve **Counter-Strike 1.6**'yı aç.
2. **New Game** ile bir harita başlat; oyuna girildiğini kontrol et.
3. Uygulamadan çıktıktan sonra `xash/trueng-metamod.log` dosyasını aç veya paylaş.
   Farklı bir oyun kökü seçtiysen günlük o köktedir.
4. YaPB açıkken günlükte bot eklentisinin `RUN` durumunu kontrol et; botları
   kapatıp yerel oyunu yeniden dene. Her denemenin günlüğünü yeniden açmadan
   önce sakla; normal yeni başlatmada aynı günlük dosyası yenilenir.

`meta version` ve `meta list` komutları otomatik çalıştırılır. Günlükteki
`[Trueng] Metamod loader initialized; plugin status follows.` satırı yükleyicinin
başlatıldığını gösterir; haritanın açılması ve eklenti durumu ayrıca kontrol edilir.
Ekran görüntüsü yerine günlük dosyası yeterlidir.

Ayrıntılar: [Metamod entegrasyonu ve test adımları](native/METAMOD_INTEGRATION.md).

## CS16Client ve Metamod entegrasyonu

CS istemcisi, CS menüsü, ReGameDLL ve YaPB botları motor APK'sına paketlenir.
Half-Life ile CS kütüphanelerinin çakışmasını önlemek için CS istemci/menü
çıktıları ayrı adlarla derlenir. Oyun listesindeki `cstrike` seçimi bu bileşenleri
uygulamanın kendi paketinden yükler. Bu sürümde sunucu Metamod üzerinden
başlatılır; Metamod gerçek ReGameDLL'i, bot ayarı açıksa YaPB eklentisini yükler.
Başlatıcının ürettiği Metamod ayarları uygulamanın özel dizininde tutulur.

Derleme ve kaynak yapısı: [CS16 entegrasyonu](native/CS16_INTEGRATION.md).

## AMXX durumu

**AMX Mod X 1.10.0.5488 henüz bu APK'ya eklenmedi.** Metamod cihaz testi
tamamlandıktan sonra AMXX çekirdeği ve küçük bir `.amxx` deneme eklentisiyle
ayrı doğrulama yapılacaktır. AMXX modülleri ve mevcut Pawn eklentileri için
Android uyumluluğu bu aşamada doğrulanmış değildir.

Aşamalar: [Native entegrasyon durumu](native/INTEGRATION_STATUS.md).

## Kaynakları alma

```bash
git clone --branch trueng/metamod-android --recursive https://github.com/ayaz0726/MetaPatcherXash.git
```

Var olan bir çalışma kopyasında alt depoları tamamlamak için:

```bash
git submodule update --init --recursive
```

Xash3D kaynak değişiklikleri `scripts/trueng/xash3d-cs16.patch`, Metamod
değişiklikleri `scripts/trueng/metamod-android.patch` içinde tutulur. Derleme
betikleri bu yamaları kayıtlı alt depo sürümlerine uygular.

## Kaynak projeler

- [Xash3D FWGS](https://github.com/FWGS/xash3d-fwgs)
- [CS16Client](https://github.com/FWGS/cs16-client)
- [Metamod-FWGS](https://github.com/FWGS/metamod-fwgs)
- [AMX Mod X](https://github.com/alliedmodders/amxmodx)

Bu bağımsız bir geliştirme projesidir; resmî FWGS veya AlliedModders ürünü değildir.
