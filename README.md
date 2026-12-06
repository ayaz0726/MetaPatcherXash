# Trueng Xash3D — Android

Bu proje Xash3D FWGS, CS16Client, Metamod-FWGS ve **AMX Mod X 1.10.0.5488**
çekirdeğini tek Android APK'sında birleştirir. Mevcut sürüm, standart **32 bit
Pawn hücreleri** kullanan iki çekirdek deneme eklentisini ve `amx_help`,
`amx_searchcmd`, `amx_langmenu` komutlarını sağlayan iki AMXX eklentisini içerir.

Önceki APK'larda CS 1.6'nın Redmi Pad 2 / Android 16 üzerinde açıldığı ve
Metamod sürümünün görüldüğü kullanıcı tarafından doğrulandı. AMXX çekirdeği üç
Android mimarisi için derlendi. İlk AMXX paketinde CS seçilirken görülen
çökme, başlangıç ayarlarını okuyan metin ayrıştırıcısındaki 64 bit indeks
hesabına kadar izlendi. `fix1` sonrasında kullanıcı AMXX'in çalıştığını bildirdi.
`commands1`, eksik yardım ve dil menüsü eklentilerini ekler. Yeni komutların
cihazdaki davranışı ve ayrıntılı çekirdek deneme sonucu aşağıdaki adımlarla doğrulanır.

## Hangi uygulama derleniyor?

| GitHub Actions iş akışı | Çıktı |
| --- | --- |
| **Build Xash3D Android Engine** (`xash3d-android.yml`) | Xash3D + CS16Client + Metamod + AMXX 5488 deneme APK'sı |
| **Build Android APK** (`android-apk.yml`) | İlk klasör seçme/prototip arayüzü; oyun motoru içermez |

Oyun için **Build Xash3D Android Engine** iş akışını kullan.
[Güncel iş akışı sonuçlarında](https://github.com/ayaz0726/MetaPatcherXash/actions/workflows/xash3d-android.yml)
kurmak istediğin commit'in başarılı çalışmasını seç. **Trueng-Xash3D-AMXX-5488**
artifact'ini indirip ZIP'i aç; APK adı `xash3d-fwgs-android.apk` olarak kalır.

| Özellik | Bu deneme sürümü |
| --- | --- |
| Tablette görünen uygulama adı | `Trueng Xash3D (Test)` |
| Paket kimliği | `su.xash.engine.test` |
| Sürüm adı | `0.21-trueng-amxx5488-commands1-12203a9` |
| AMXX çekirdeği | `1.10.0.5488`, C yorumlayıcı, 32 bit Pawn hücreleri |

Önceki Trueng continuous derlemesinin paket kimliği ve debug imzası korunur.
Mevcut `valve` ve `cstrike` oyun dosyaları kullanıcı tarafından sağlanır;
bu depo ticari oyun dosyalarını içermez.

## Tablette AMXX testi

1. Mevcut `xash` oyun klasörünü seç ve **Counter-Strike 1.6**'yı aç.
2. **New Game** ile bir haritaya gir ve birkaç saniye bekle. Deneme eklentisi
   kontrolleri harita başladıktan sonra otomatik çalıştırır.
3. Uygulamadan çıktıktan sonra `xash/trueng-amxx.log` dosyasını aç veya paylaş.
   Farklı bir oyun kökü seçtiysen günlük o köktedir.
4. Günlükte şu başlangıca sahip satırı ara:

```text
TRUENG_AMXX_SMOKE PASS core=1.10.0.5488 cellbits=32
```

`PASS` yalnızca deneme kontrolleri tamamlanırsa yazılır. `FAIL step=...`, bir
native hatası veya uygulamanın kapanması durumunda günlükteki ayrıntı incelenir.
AMXX sürümünün veya `plugin initialized` satırının görünmesi tek başına bu
kontrollerin geçtiği anlamına gelmez.

Konsoldan ayrıca `amxx version`, `meta list`, `amxx plugins` ve harita açıldıktan
sonra `trueng_amxx_test` çalıştırılabilir. Beklenen dört Pawn eklentisi **Trueng
Native Provider**, **Trueng AMXX Smoke**, **Admin Help** ve **Multi-Lingual System**'dır.
Ekran görüntüsü gerekmez; günlük
metni yeterlidir. Her denemenin günlüğünü sonraki açılıştan önce sakla, çünkü
normal yeni süreç başlangıcında aynı dosya yenilenir.

## Yardım ve dil menüsü

**New Game** ile haritayı aç, takım/oyuncu seçimini tamamla ve oyun içi konsolu kullan:

| Komut | Beklenen sonuç |
| --- | --- |
| `amx_help` | Yüklü eklentilerin erişilebilir komutlarını listeler |
| `amx_searchcmd lang` | Yardım listesindeki dil komutlarını arar |
| `amx_langmenu` | AMXX eklenti iletileri için kişisel dil menüsünü açar |
| `amxx plugins` | Dört paketlenmiş Pawn eklentisinin durumunu gösterir |

Dil menüsünde **1** sonraki dili seçer, **2** kaydeder, **0** kapatır. Türkçe
sözlükler pakettedir. Bu komutlar için ayrıca yönetici hesabı gerekmez.
Dil menüsü bir oyuncu komutudur; yerel haritaya katıldıktan sonra denenmelidir.
Seçimin uygulamayı yeniden açınca korunması ayrıca cihazda kontrol edilir.

`commands1`, CS menüsünü hazırlarken oyuncu alanlarına gerçek ReGameDLL sınıfı
üzerinden erişir. Android AMXX bu işlem için masaüstü private-data ofsetlerini
kullanmaz. Yardım eklentisi de cvar değerlerini desteklenen normal get/set yolu
üzerinden okur.

## Bu aşamanın kapsamı

Bu aşama AMXX çekirdeğini, iki test eklentisini, yardım/dil komutlarını ve mevcut
oyunla birlikte çalışmalarını kapsar. Dosya/cvar tanıtıcıları, dizi metinleri, forward argümanları ve
VM native adresleri 64 bit Android işaretçilerini 32 bit Pawn hücresine
sıkıştırmadan taşır. Testler cvar ve dosya işlemlerini, dizi/trie verisini,
forward çağrılarını, float/özyineleme işlemlerini ve eklentiler arası style 0
native çağrısını kapsar.

AMXX dosyaları uygulamanın özel dizinine hazırlanır. **Kullanıcının kendi
`.amxx` eklentilerini içe aktarması için arayüz ve ek AMXX native modülleri henüz
bu aşamanın parçası değildir.** JIT kullanılmaz; style 1 dinamik native'ler
hata verir. Özel HLDS bellek kancalarına bağımlı özellikler tüm Android
mimarilerinde kapalıdır; normal cvar kaydı ve get/set işlemleri kullanılabilir.

Derleme, sınırlar ve testlerin ayrıntıları:

- [AMXX 1.10.0.5488 entegrasyonu](native/AMXX_INTEGRATION.md)
- [CS16Client entegrasyonu](native/CS16_INTEGRATION.md)
- [Metamod entegrasyonu](native/METAMOD_INTEGRATION.md)
- [Native entegrasyon durumu](native/INTEGRATION_STATUS.md)

## Kaynakları alma

```bash
git clone --branch trueng/amxx-5488-android --recursive https://github.com/ayaz0726/MetaPatcherXash.git
```

Var olan çalışma kopyasında:

```bash
git submodule update --init --recursive
```

Xash3D, Metamod, AMXX ve AMTL değişiklikleri ana depodaki
`scripts/trueng/` yamalarında tutulur. Derleme betikleri bunları kayıtlı kaynak
sürümlerine uygular. AMXX kaynağı resmî 1.10.0.5488 commit'ine sabittir;
Android uyarlaması ve test derlemesi bu kaynak üzerine eklenir.

## Kaynak projeler

- [Xash3D FWGS](https://github.com/FWGS/xash3d-fwgs)
- [CS16Client](https://github.com/FWGS/cs16-client)
- [Metamod-FWGS](https://github.com/FWGS/metamod-fwgs)
- [AMX Mod X](https://github.com/alliedmodders/amxmodx)

Bu bağımsız bir geliştirme projesidir; resmî FWGS veya AlliedModders ürünü değildir.
