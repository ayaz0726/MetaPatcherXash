# Trueng Xash3D — Android

Bu proje, Xash3D FWGS motorunu ve CS16Client bileşenlerini tek Android APK'sında
birleştirmeyi hedefler. Sonraki aşama Android için Metamod ve AMX Mod X
**1.10.0.5488** uyarlamasıdır.

## Hangi uygulama derleniyor?

| GitHub Actions iş akışı | Çıktı |
| --- | --- |
| **Build Xash3D Android Engine** (`xash3d-android.yml`) | Xash3D motoru ve bu daldaki CS16Client entegrasyonu |
| **Build Android APK** (`android-apk.yml`) | İlk klasör seçme/prototip arayüzü; oyun motoru içermez |

Oyun için **Build Xash3D Android Engine** iş akışını kullan.
Başarılı çalışmadaki **Trueng-Xash3D-Android** artifact'ini indirip ZIP'i aç;
kurulacak dosya `xash3d-fwgs-android.apk` adındadır.

Mevcut `valve` ve `cstrike` oyun dosyaları kullanıcı tarafından sağlanır.
Bu depo ticari oyun dosyalarını içermez.

## CS16Client entegrasyonu

CS istemcisi, CS menüsü, ReGameDLL ve YaPB botları motor APK'sına paketlenir.
Half-Life ile CS kütüphanelerinin çakışmasını önlemek için CS istemci/menü
çıktıları ayrı adlarla derlenir. Oyun listesindeki `cstrike` seçimi bu bileşenleri
uygulamanın kendi paketinden yükler.

Derleme, kaynak yapısı ve cihaz testi adımları:
[CS16 entegrasyonu](native/CS16_INTEGRATION.md).

## AMXX durumu

**Metamod ve AMX Mod X henüz bu APK'ya eklenmedi.** CS1.6'nın yerel oyunda
çalışması doğrulandıktan sonra Android/ARM uyarlamasına geçilecektir.
Masaüstü `.dll` veya `.so` dosyaları Android portunun yerini tutmaz.

Aşamalar: [Native entegrasyon durumu](native/INTEGRATION_STATUS.md).

## Kaynakları alma

```bash
git clone --recursive https://github.com/ayaz0726/MetaPatcherXash.git
```

Var olan bir çalışma kopyasında alt depoları tamamlamak için:

```bash
git submodule update --init --recursive
```

Xash3D kaynak değişiklikleri ana depodaki `scripts/trueng/xash3d-cs16.patch`
dosyasında tutulur ve CI tarafından uygulanır. Böylece başkasının alt deposuna
ayrıca commit/push yapmak gerekmez.

## Kaynak projeler

- [Xash3D FWGS](https://github.com/FWGS/xash3d-fwgs)
- [CS16Client](https://github.com/FWGS/cs16-client)
- [AMX Mod X](https://github.com/alliedmodders/amxmodx)

Bu bağımsız bir geliştirme projesidir; resmî FWGS veya AlliedModders ürünü değildir.
