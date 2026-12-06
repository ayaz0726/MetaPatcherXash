# Trueng: AMX Mod X 1.10.0.5488 Android çekirdek testi

Bu aşama mevcut Xash3D + CS16Client + Metamod APK'sına AMXX **1.10.0.5488**
çekirdeğini, iki küçük Pawn deneme eklentisini ve yardım/dil komutlarını ekler. Önceki sürümde CS 1.6'nın
çalışması ve Metamod sürümünün tablette görülmesi kullanıcı tarafından
bildirildi. `fix1` sonrasında kullanıcı AMXX'in çalıştığını da bildirdi.
Çekirdek denemesinin cihazdaki ölçütü, bir harita açıldıktan sonra
gerçek kontrollerden üretilen `TRUENG_AMXX_SMOKE PASS` kaydıdır.

## Kaynak sürümleri ve çıktı

| Bileşen | Sabit kaynak |
| --- | --- |
| AMXX | [Resmî 1.10.0.5488 kaynağı](https://github.com/alliedmodders/amxmodx/tree/844eebd471635c197f5f4fffb71c2ea0628310fd) |
| AMXX commit'i | `844eebd471635c197f5f4fffb71c2ea0628310fd` |
| AMTL alt deposu | `bee3fc51a95a6aab4143779316353ed64531fbf3` |
| Android NDK / API tabanı | `29.0.14206865` / API 21 |
| Pawn hücresi | 32 bit; `.amxx` içinde 4 bayt hücreli standart görüntü |

AMXX değişiklikleri `scripts/trueng/amxx-android.patch`, AMTL değişiklikleri
`scripts/trueng/amtl-android.patch` ile kayıtlı kaynaklara uygulanır. Derleme
betiği kaynak commit'lerini denetler; uyuşmayan çalışma kopyasını sessizce sıfırlamaz.

İş akışı **Build Xash3D Android Engine**, artifact **Trueng-Xash3D-AMXX-5488**,
APK dosyası `xash3d-fwgs-android.apk` adındadır. Uygulama **Trueng Xash3D (Test)**
olarak görünür; sürümü `0.21-trueng-amxx5488-commands1-12203a9` olur. Paket kimliği
`su.xash.engine.test` ve önceki Trueng continuous debug imzası korunur.
Güncel CI sonucu için [aynı commit'in iş akışı kaydı](https://github.com/ayaz0726/MetaPatcherXash/actions/workflows/xash3d-android.yml)
kontrol edilir.

## Derleme araçları

Pipeline önce host Pawn derleyicisini, deneme eklentilerini ve sanitizer
kontrollerini çalıştırır. Ardından CS16Client, Metamod, AMXX ve Xash3D APK'sını
derler. AMXX için ek araçlar şunlardır:

| Araç | Görevi |
| --- | --- |
| `scripts/trueng/build_amxx_android.sh` | Sabit AMXX/AMTL kaynaklarına yamaları uygular ve üç Android ABI için çekirdeği derler |
| `scripts/trueng/amxx/CMakeLists.txt` | Resmî çekirdek kaynaklarını C yorumlayıcı ve Android SDK bağdaştırmasıyla derler |
| `scripts/trueng/build_amxx_compiler.sh` | Aynı 5488 sürümünün host Pawn derleyicisini hazırlar |
| `scripts/trueng/prepare_amxx_assets.py` | Dört `.sma` dosyasını derler, 32 bit hücreli çıktıyı denetler ve yönetilen kaynakları APK assets dizinine hazırlar |
| `scripts/trueng/verify_amxx_vm.py` | Gerçek yamalı yorumlayıcıyı standart 5488 derleyici çıktısıyla host üzerinde çalıştırır |
| `scripts/trueng/test_pawn_handles.sh` | Gerçek çekirdek tanıtıcı kayıt yapısını host AddressSanitizer/UndefinedBehaviorSanitizer ile sınar |
| `scripts/trueng/verify_apk.py` | APK'daki ELF mimarilerini, AMXX kütüphanelerini, dört standart Pawn eklentisini, yükleme sırasını ve gerekli dil sözlüklerini denetler |

Pawn derleyicisi standart 32 bit hücreli bytecode üretir. Host derlemesinde
eski kaynakların `constexpr` işlev adıyla uyumlu GNU C11 seçilir; 64 bit Linux
üzerinde `cellmax` ve `cellmin` sabitleri açıkça `INT32_MAX`/`INT32_MIN` ile
tanımlanır. Bu host uyumluluk düzeltmeleri de kaynak yamasında kayıtlıdır ve
sabitlerin üretilen eklentideki değerleri test edilir. Android çekirdeği bu
standart çıktıyı çalıştıracak şekilde uyarlanır; Pawn hücreleri 32 bit kalır.

| Android ABI | AMXX kütüphanesi |
| --- | --- |
| `armeabi-v7a` | `libamxmodx_android_armv7l.so` |
| `arm64-v8a` | `libamxmodx_android_arm64.so` |
| `x86` | `libamxmodx_android_i386.so` |

Kütüphaneler motorun `jniLibs/<ABI>/` dizinine yerleştirilir. Her ABI'de motor,
CS16Client, Metamod ve AMXX birlikte bulunmalıdır.

## 32 bit Pawn ile 64 bit host adresleri

Bu portta Pawn değişkenleri, bytecode ve diskteki işlev kayıtları 32 bit kalır.
JIT ve x86 assembler yorumlayıcı kullanılmaz; C yorumlayıcı kod adreslerini
AMX görüntüsündeki ofsetler olarak işler. Native işlev adresleri hücreye
yazılmak yerine her AMX örneğine ait tam genişlikli yan tabloda tutulur ve
örnek temizlenirken serbest bırakılır.

Çekirdek native'lerinde dosya, dizin, cvar, cvar hook, dizi metni ve debugger
trace referansları türü denetlenen tamsayı tanıtıcılarla taşınır. Kapatılan
veya yaşam süresi biten kayıtlar silinir; aynı sayı başka bir nesneye yeniden
verilmez. Dosya/dizin kaynakları eklenti kaldırılırken, kalan kayıtlar harita ve
Metamod detach temizliğinde bırakılır. Kayıt yapısının kendisi global destructor
sırasına bağlı değildir; sonradan gelen yönetici temizliği boş duruma güvenle bakar.

`ArrayGetStringHandle` ve `%a` bir dizi elemanını çözerek çalışır; yapısal dizi
değişiklikleri eski metin tanıtıcılarını geçersiz kılar. C++ forward çağrıları
host işaretçilerini `intptr_t` ile taşır ve yalnızca Pawn'a aktarılan değerleri
hücreye dönüştürür. Style 0 dinamik native'ler normal C dispatch yolunu kullanır.

## Özel AMXX dizini ve başlatma

Başlatıcı AMXX kaynaklarını her açılışta APK assets içinden atomik dosya
yazımlarıyla şu özel köke hazırlar:

```text
<filesDir>/trueng/amxx-1.10.0.5488
```

Bu kök `TRUENG_AMXX_ROOT` ile native başlangıca aktarılır. Çekirdeğin localinfo
çözümleyicisi `amxx_`/`amx_` yol anahtarlarını bu köke yönlendirir; uzun Android
yollarını motorun küçük localinfo metin alanına sığdırmaya çalışmaz. Pawn
`get_localinfo` native'i de aynı çözümleyiciyi kullandığından stok
`get_datadir`, `get_configsdir` ve `get_pluginsdir` yardımcıları bu dizinleri görür.

| Dizin/dosya | Kullanımı |
| --- | --- |
| `configs/plugins.ini` | Sırasıyla provider, smoke, adminhelp ve multilingual eklentileri |
| `configs/modules.ini` | Bu aşamada ek native AMXX modülü yüklemez |
| `configs/core.ini`, `configs/amxx.cfg` | Yönetilen çekirdek ayarları |
| `plugins/` | İki deneme eklentisi ve iki komut eklentisi; tümü standart 32 bit `.amxx` |
| `data/`, `data/gamedata/`, `data/lang/` | Yazılabilir veri alanı ve paketlenen kaynaklar |
| `logs/`, `modules/`, `custom/` | Çekirdeğin beklediği özel dizinler; ek modül paketi sağlamaz |

Özel Metamod `plugins.ini` dosyası önce kurulu APK'daki mutlak AMXX kütüphanesi
yolunu, YaPB ayarı açıksa ardından YaPB yolunu içerir. Gerçek CS GameDLL'i
Metamod yükler. Kullanıcının `cstrike/addons` dosyaları değiştirilmez.

Bu deneme paketinin eklenti listesi başlatıcı tarafından yönetilir ve yeniden
hazırlanır. Kullanıcının kendi `.amxx` dosyalarını içe aktarması ve yönetmesi
henüz bir uygulama özelliği değildir.

## Paketlenen eklentiler

| Dosya | Görev |
| --- | --- |
| `trueng_native_provider.amxx` | Çekirdek denemesi için style 0 native sağlayıcısı |
| `trueng_amxx_smoke.amxx` | Gerçek çekirdek işlemlerini sınayan deneme |
| `adminhelp.amxx` | `amx_help` ve `amx_searchcmd` |
| `multilingual.amxx` | `amx_langmenu` ve kişisel AMXX ileti dili |

### Çekirdek denemeleri

`trueng_native_provider.amxx`, style 0 ile toplama ve eklentiler arası metin
kopyalama native'lerini kaydeder. `trueng_amxx_smoke.amxx` bir harita başladıktan
sonra aşağıdakileri gerçekten çalıştırır:

- Özyinelemeli işlev çağrıları ve float işlemleri.
- Provider eklentisine dinamik native çağrısı ve metnin diğer AMX örneğine kopyalanması.
- Metin ve referans parametresi taşıyan forward oluşturma, çalıştırma ve kapatma.
- Cvar kaydı ile pcvar get/set turu.
- Dizi metni `%a` ve trie işlemleri.
- `get_datadir()` altında dosya yazma, kapatma, yeniden okuma ve silme.
- Çekirdek sürümünün tam olarak `1.10.0.5488` olması.

Kontrollerin hepsi geçerse `TRUENG_AMXX_SMOKE PASS` yazılır. İlk başarısız adım
`TRUENG_AMXX_SMOKE FAIL step=...` olarak bildirilir; bir native çalışma hatası
ayrıca AMXX hata kaydı üretip denemenin tamamlanmasını engelleyebilir.
`plugin initialized` ve `core attached` iletileri yalnızca başlangıç aşamalarını
bildirir; bunlar başarı satırının yerine geçmez.

### Yardım ve dil komutları (`commands1`)

İki komut eklentisi de kayıtlı resmî 5488 kaynağından derlenir. `adminhelp.sma`,
özel motor detour'u gerektiren cvar bind işlemleri yerine `register_cvar` ve
normal `get_pcvar_*` çağrılarını kullanır; değerleri komut veya bildirim anında
okur. İki eklenti de bağlantı kapanınca görev temizliği için desteklenen eski
`client_disconnect` forward'ını kullanır. Derleyicinin bu callback için verdiği
deprecated uyarısı bu Android uyarlamasında beklenir.

Eski `show_menu` ve yeni `menu_display` yolları, Android'de CS oyuncu alanlarını
masaüstü gamedata ofsetlerinden okumaz. `scripts/trueng/cs16/trueng_menu_bridge.cpp`
gerçek ReGameDLL hedefinin parçası olarak derlenir ve
`Trueng_AMXX_PrepareMenu_v1` C işlevini dışa aktarır. Bu işlev oyuncuyu kendi
`CBasePlayer` sınıfı üzerinden doğrular, katılımın tamamlandığını denetler ve
`m_iMenu` alanını `Menu_OFF` yapar.

AMXX bağdaştırıcısı, Metamod'un verdiği orijinal GameDLL `pfnSpawn` adresinden
kütüphaneyi bulur. İşlevin aynı kütüphaneden geldiğini doğrular ve detach
temizliğine kadar yükleyici referansını tutar. İşlev bulunamazsa veya oyuncu
henüz katılmadıysa menü native'i açıklayıcı hata verir; masaüstü ofsetlerine
geri dönüş yoktur. Android dışındaki menü yolu değişmez.

Bu iki eklenti ek AMXX native modülü veya yönetici yetkisi gerektirmez.
`adminhelp.txt`, `multilingual.txt`, `common.txt` ve `languages.txt` sözlükleri
İngilizce/Türkçe bölümleriyle paketlenir. Dil menüsünü **New Game** ile haritaya
girip takım/oyuncu seçimini tamamladıktan sonra aç. **1** sonraki dili seçer,
**2** kaydeder, **0** çıkar. Dilin tekrar açılıştaki kalıcılığı cihazda sınanır.

## Tamamlanan kontroller ve kapsam sınırları

AMXX çekirdeği üç Android ABI için derlendi ve bağlandı. ELF mimarileri, gerekli
Metamod/AMXX dışa aktarımları, Android sistem bağımlılıkları ve ARM64 LOAD
hizalaması incelendi. Dört eklenti 5488 host derleyicisiyle standart 32
bit hücreli çıktı olarak derlendi. Yeni menü bağdaştırıcısıyla AMXX üç ABI için
derlendi; GameDLL simgesinin son APK'da da bulunması kontrol edilir.
Gerçek VM host testi ile tanıtıcı yaşam
süresi, tür denetimi, eski ID ve global cleanup kontrolleri geçti.

Bu host kontrolleri Android/GoldSrc harita yaşam döngüsünü çalıştırmaz.
Tablette AMXX attach, Pawn eklenti yükleme, tekrar açılış ve harita değişimi
ayrıca test edilir. Şu özellikler bu sürümde sınırlıdır:

| Özellik | Durum |
| --- | --- |
| Normal cvar kaydı ve get/set, standart dosya I/O | Çekirdek testinin parçası |
| `register_native` style 0 | Taşınabilir dispatch yolu uygulanır |
| Style 1 dinamik native ve `param_convert` | Açık native hatasıyla reddedilir |
| Özel HLDS bellek detour'ları | Tüm Android ABI'lerinde, x86 dahil kapalı; Xash'ın özel yapı düzeni aynı varsayılmaz |
| Cvar hook/bind/bounds | Motor hook desteği yoksa native hatası verir |
| Yeni disconnect/remove forward'ları | Gerekli motor detour'u yoksa kullanılamadığı raporlanır |
| Valve `filesystem_stdio` istekleri | Arayüz bulunmadığında açık hata; standart dosya yolunu kullanmak gerekir |
| `GameConfGetAddress` ile 32 bit hücreye sığmayan ham adres | Kesilmiş veya sahte adres vermek yerine native hatası |
| Ek AMXX modülleri ve rastgele mevcut eklentiler | Paketlenmedi; modül ve native bağımlılıkları ayrı port/doğrulama gerektirir |

## CS açılışındaki çökme için fix1

İlk AMXX paketinin cihaz kaydı, CS seçilirken `Meta_Attach` içinden çağrılan
`TextParsers::ParseStream_SMC` işlevinde çöktüğünü gösterdi. Okunan dosya,
APK ile gelen 82.825 baytlık `common.games/master.games.txt` idi. Tampon yeniden
doldurulurken sıfır olabilen işaretsiz indeksin bir eksiği kullanılıyordu.
64 bit sistemde bu hesap, saklanan önceki karakter yerine uzak bir bellek
adresine erişiyordu.

Düzeltme mevcut sınır kontrolünü korur ve önceki karakteri doğrudan geçerli
karakter işaretçisine göre okur. Hatanın dosyadaki tampon geçişi kaynak üzerinden
incelendi; bu değişiklik için ayrı bir host ayrıştırıcı çalıştırma testi
tamamlanmadı. Mevcut VM/handle testleri bu başlangıç ayrıştırma yolunu kapsamaz.
`fix1` sonrasında kullanıcı çalıştığını bildirdi. Ayrıntılı deneme PASS satırı,
yeni yardım/dil menüsü ve harita/uygulama yeniden açılışı aşağıdaki adımlarla
ayrıca doğrulanmalıdır.

## Tablette test adımları

1. Doğru commit'in başarılı CI kaydından **Trueng-Xash3D-AMXX-5488** artifact'ini
   indirip `xash3d-fwgs-android.apk` dosyasını kur.
2. Mevcut oyun kökünü seç, Counter-Strike'ı aç ve **New Game** ile bir haritaya
   gir. Birkaç saniye sonra otomatik deneme çalışır.
3. Seçilen oyun kökündeki `trueng-amxx.log` dosyasını incele. Kök `xash` ise
   dosya `xash/trueng-amxx.log` olur.
4. `amxx version` için **1.10.0.5488**, `meta list` içinde çalışan AMXX ve
   `amxx plugins` içinde **Trueng Native Provider**, **Trueng AMXX Smoke**,
   **Admin Help** ve **Multi-Lingual System** beklenir.
5. Günlükte `TRUENG_AMXX_SMOKE PASS core=1.10.0.5488 cellbits=32` başlangıcını
   doğrula. Konsolda `trueng_amxx_test` ile aynı kontroller yeniden çalıştırılabilir.
6. Takım/oyuncu seçimini tamamla. `amx_help`, `amx_searchcmd lang` ve
   `amx_langmenu` komutlarını dene; menüde Türkçe seçip kaydet.
7. Haritayı ve ardından uygulamayı yeniden başlatıp denemeyi tekrarla. YaPB açık/
   kapalı yerel oyunları ve Half-Life'ı da kontrol et.

Başlatıcı `+meta version +meta list +amxx version` komutlarını otomatik ekler.
Pawn eklentileri harita başladığında yüklenir; smoke eklentisi testten sonra
`amxx plugins` çıktısını da ister. Başlatma argümanlarında
`-log trueng-amxx.log` kullanıcı argümanlarından önce yer alır.

Normal yeni süreç başlangıcında günlük dosyası yenilenir; süreç içindeki oyun
değişiminde ekleme modu kullanılabilir. Her denemenin günlüğünü bir sonraki
açılıştan önce sakla. Sorun durumunda bu metin dosyası yeterlidir; ekran
görüntüsü veya bütün konsol çıktısını elle yazmak gerekmez.

## Yerel çekirdek kontrolleri

SDK/NDK hazırlığı ve kaynak yamaları uygulandıktan sonra proje kökünde:

```bash
bash scripts/trueng/build_amxx_android.sh
bash scripts/trueng/build_amxx_compiler.sh
python3 scripts/trueng/prepare_amxx_assets.py
python3 scripts/trueng/verify_amxx_vm.py
bash scripts/trueng/test_pawn_handles.sh
```

Host VM testi bağımsız yorumlayıcı testidir; Android kütüphanesini Linux'ta
GoldSrc gibi çalıştırdığını iddia etmez. Cihaz sonucu, test APK'sının gerçek
günlüğünden doğrulanır.
