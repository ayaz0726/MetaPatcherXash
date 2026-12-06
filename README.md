# Trueng Xash3D — Android

Xash3D FWGS, CS16Client, Metamod-FWGS ve **AMX Mod X 1.10.0.5488**, tek Android APK’sında. AMXX 1.0 dağıtımı standart yönetim eklentilerini, 12 Android native modülünü ve uygulama içinden `.amxx` / ZIP kurulumunu içerir. Pawn bytecode’u her mimaride standart **32 bit hücreler** kullanır.

Önceki `commands1` APK’sında CS 1.6, Metamod, AMXX ve yardım/dil komutlarının Redmi Pad 2 / Android 16 üzerinde çalıştığı kullanıcı tarafından doğrulandı. Yeni dağıtımın otomatik derleme ve kontrolleri aynı commit’in Actions kaydında görülür; bu kontroller her üçüncü taraf eklentinin tablette çalıştığı iddiası değildir.

## APK ve güncelleme

[Build Xash3D Android Engine](https://github.com/ayaz0726/MetaPatcherXash/actions/workflows/xash3d-android.yml) iş akışının ilgili commit için başarılı çalışmasını aç. **Trueng-Xash3D-AMXX-5488** artifact’ini indir ve ZIP içindeki `xash3d-fwgs-android.apk` dosyasını kur. `Build Android APK` adlı diğer iş akışı eski prototip arayüzünü derler.

| Özellik | Değer |
| --- | --- |
| Uygulama adı | Trueng Xash3D |
| Paket kimliği | `su.xash.engine.test` — mevcut kurulumla güncelleme uyumu için korunur |
| Sürüm adı | `0.21-trueng-amxx5488-1.0-12203a9` |
| Mimari | `armeabi-v7a`, `arm64-v8a`, `x86` |
| AMXX | Resmî 1.10.0.5488 kaynağı ve kayıtlı Android uyarlaması |

Önceki Trueng APK’sının imzası korunur. Güncellemeyi mevcut uygulamanın üzerine kur; uygulamayı kaldırmak özel AMXX verilerini siler. `valve` ve `cstrike` oyun dosyaları mevcut oyun klasöründen kullanılır; bu depoda ticari oyun verileri bulunmaz.

## Eklenti kurma

1. Oyun listesindeki **AMXX** düğmesini aç.
2. **Dosya ekle** ile derlenmiş `.amxx` dosyası veya modun ZIP paketini seç.
3. Önizlemedeki eklentileri, değişecek dosya sayısını ve bağımlılık notlarını kontrol edip **Kur** düğmesine bas.
4. **Eklentiler** sekmesindeki **Açılışta yükle** anahtarını açık bırak.
5. Counter-Strike içinde **New Game** ile bir harita başlat.

Tek `.amxx` dosyası eklenti listesine eklenir. ZIP’teki `addons/amxmodx/plugins`, `configs`, `data`, `scripting` ve standart `cstrike/models`, `sound`, `sprites`, `maps` gibi kaynak yolları işlenir. ZIP’in dışındaki paket klasörü de tanınır. Model/ses içeren paketler seçilen yazılabilir `cstrike` klasörüne kurulur. Paketin kendi `plugins-*.ini` listeleri korunur.

`.sma` kaynak kodudur; uygulama içinde derleyici bulunmaz. Kaynağı 5488 Pawn derleyicisiyle `.amxx` biçimine derle. Windows/Linux `.dll` veya `.so` dosyaları Android modülü olarak kurulmaz; APK’nın kendi modülleri kullanılır.

## Yönetim, ayarlar ve yedek

**Eklentiler** sekmesi eklentileri açıp kapatır; son oyunda kaydedilen gerçek `running`, `bad load`, `paused` gibi durumlar varsa ayrıntıda görünür. Anahtar yalnızca sonraki oyunda yükleme seçimini ifade eder. İçe aktarılan eklentiler kaldırılabilir; birlikte gelenler kapatılabilir.

**Ayarlar** sekmesinde `plugins.ini`, `modules.ini`, `users.ini`, `amxx.cfg` ve eklenti ayar dosyaları düzenlenebilir. Düzenlenen dosyalar sonraki açılışta APK varsayılanlarıyla sıfırlanmaz. Paket kurulumu öncesinde değişen dosyaların kopyası saklanır; yarıda kalan kurulum bir sonraki açılışta geri alınır.

**Yedek al**, AMXX eklentilerini, ayarlarını ve verilerini ZIP olarak seçtiğin konuma çıkarır. Bu ZIP, **Dosya ekle** ile geri alınabilir. Harici `cstrike` klasöründeki oyun modelleri/sesleri bu AMXX yedeğinin içinde değildir.

## Paketlenen bileşenler

21 standart eklenti varsayılan olarak açıktır: admin yetkileri ve komutları, yardım/dil menüsü, yönetim menüleri, harita seçme/oylama, sohbet yönetimi, anti-flood, zaman bilgisi, eklenti duraklatma ve CS istatistikleri. Opsiyonel stok eklentiler ve iki tanı eklentisiyle toplam 28 eklenti dosyası bulunur. Tanı eklentileri varsayılan olarak kapalıdır.

| Modüller | Kullanım |
| --- | --- |
| `fun`, `engine` | Oyuncu, varlık ve motor işlemleri |
| `fakemeta`, `hamsandwich` | Motor/GameDLL olayları ve sanal işlev kancaları |
| `cstrike`, `csx` | Counter-Strike özellikleri, istatistikler ve sıralama |
| `nvault` | Kalıcı anahtar/değer verileri |
| `sockets` | TCP/UDP istemci soketleri |
| `sqlite` | Yerel SQLx/DBI veritabanları |
| `json`, `regex` | JSON ve PCRE düzenli ifadeleri |
| `geoip` | Kullanıcının eklediği GeoLite2 veritabanıyla IP bilgisi |

Modüller **Modüller** sekmesinde gösterilir ve gerektiğinde yüklenir. SQLite, SQLx sağlayıcısı olarak önceden yüklenir. MySQL istemci kütüphanesi ve GeoLite2 veritabanı paketlenmez.

## Oyun içi komutlar

Yerel oyuna katıldıktan sonra konsolda:

| Komut | İşlev |
| --- | --- |
| `amxmodmenu` | Yönetim menüsü |
| `amx_help` | Yetkinin yettiği kayıtlı eklenti komutları |
| `amx_langmenu` | Kişisel AMXX ileti dili |
| `amxx plugins` | Eklentilerin gerçek çalışma/yükleme durumu |
| `amxx modules` | Oyun sürecinde yüklü modüller |
| `amxx version`, `meta list` | Çekirdek sürümü ve Metamod yükleme durumu |

Yerel listen-server oyuncusu stok admin eklentisinin yerel sunucu davranışıyla yönetici olur; uzak sunucu yetkileri `users.ini`/sunucu ayarlarına bağlıdır. AMXX başka bir sunucuya bağlanınca o sunucuya eklenti yüklemez.

Bir eklenti yüklenmezse ayrıntısını ve `amxx plugins` sonucunu kontrol et. Başlatma günlüğü seçilen oyun kökündeki `trueng-amxx.log` dosyasındadır. Yeni süreç açıldığında bu günlük yenilenebilir; sorunu gösteren dosyayı yeniden açılıştan önce sakla.

## Uyumluluk sınırları

Standart `.amxx` bytecode’u desteklemek her masaüstü native modülünü veya her oyunun özel belleğini desteklemek anlamına gelmez. ReAPI/Orpheu gibi ek native modüller bu APK’da bulunmaz. HamSandwich ve private-data erişimleri bu APK ile derlenen gerçek CS GameDLL tipleriyle çözülür; doğrulanamayan alan veya sanal işlev açık hata verir. `Ham_StartSneaking` ve `Ham_StopSneaking` bu ReGameDLL API yapısında bulunmaz.

Eski style 1 dinamik native’lerin değer parametreleri desteklenir; `param_convert` ile başka eklentinin belleğine referans/string taşıma yolu desteklenmez. Bu native sağlayıcıları style 0 `get_string`, `set_string`, `get_array` gibi API’lere uyarlanmalıdır. JIT kullanılmaz.

## Kaynak ve derleme

```bash
git clone --branch trueng/amxx-5488-android --recursive https://github.com/ayaz0726/MetaPatcherXash.git
```

Xash3D, Metamod, AMXX ve AMTL uyarlamaları ana depodaki `scripts/trueng/` yamalarında tutulur. GameDLL yardımcıları gerçek oyun hedefiyle birlikte derlenir. PCRE 8.45 kaynak alt deposu sabit commit’e bağlıdır. Betikler kaynak sürümlerini denetler ve yerel değişiklikleri sıfırlamaz.

- [AMXX entegrasyonu ve doğrulama](native/AMXX_INTEGRATION.md)
- [Native entegrasyon durumu](native/INTEGRATION_STATUS.md)
- [CS16Client katmanı](native/CS16_INTEGRATION.md)
- [Metamod katmanı](native/METAMOD_INTEGRATION.md)

Kaynak projeler: [Xash3D FWGS](https://github.com/FWGS/xash3d-fwgs), [CS16Client](https://github.com/FWGS/cs16-client), [Metamod-FWGS](https://github.com/FWGS/metamod-fwgs), [AMX Mod X](https://github.com/alliedmodders/amxmodx). Trueng bağımsız bir uyarlamadır; resmî FWGS veya AlliedModders sürümü değildir.
