# AMX Mod X 1.10.0.5488 Android entegrasyonu

Bu dağıtım mevcut Xash3D/CS16Client/Metamod APK’sına AMXX çekirdeğini, standart Counter-Strike eklentilerini, Android native modüllerini ve kullanıcı eklentilerini yönetme arayüzünü ekler. Kullanıcının commands1 sürümünde doğruladığı çalışan çekirdek korunur; yeni özelliklerin otomatik doğrulaması aynı kaynak commit’inin CI kaydında izlenir.

## Sabit kaynaklar

| Bileşen | Commit / sürüm |
| --- | --- |
| AMXX | `844eebd471635c197f5f4fffb71c2ea0628310fd` — resmî 1.10.0.5488 |
| AMTL | `bee3fc51a95a6aab4143779316353ed64531fbf3` |
| PCRE1 | `c52be808155d837c54fd1bfde3d2b21e4d8900f7` — 8.45 |
| Android NDK | `29.0.14206865`, API 21 tabanı |
| Pawn hücresi | 32 bit, tüm Android ABI’lerinde |
| Android ABI’leri | armeabi-v7a, arm64-v8a, x86 |

AMXX, AMTL, Metamod ve motor kaynak değişiklikleri `scripts/trueng/*-android.patch` ve `xash3d-cs16.patch` dosyalarıyla saklanır. GameDLL yardımcıları `scripts/trueng/cs16/` içinde bulunur ve gerçek regamedll hedefinin parçası olarak derlenir. Alt depoların geçmişi değiştirilmez; kaynak sürümü uyuşmazsa betikler durur.

## Dağıtım içeriği

21 standart eklenti varsayılan olarak etkindir: admin, admincmd, adminhelp, adminslots, multilingual, menufront, cmdmenu, plmenu, mapsmenu, pluginmenu, adminchat, antiflood, scrollmsg, imessage, adminvote, nextmap, mapchooser, timeleft, pausecfg, statscfg, statsx.

admin_sql, telemenu, restmenu, miscstats ve stats_logging ayrıca kurulur ve varsayılan olarak kapalıdır. Önceki iki çekirdek tanı eklentisi de kapalı olarak tutulur. Toplam 28 `.amxx` dosyasına ek olarak CSX sıralama hesabı için `data/csstats.amxx` derlenir. Derlenmiş dosyanın debug metadatası runtime belleğinden büyük olabilir; doğrulayıcı `imagesize <= memsize` varsayımı yapmaz, gerçek AMX `stp` alanını denetler.

12 kaynak kodundan derlenen modül: fun, engine, fakemeta, hamsandwich, cstrike, csx, nvault, sockets, sqlite, json, regex, geoip. Her modül `<name>_amxx` CMake hedefiyle derlenir; paket adı `lib<name>_amxx_android_<arch>.so` olur. Modül yükleyicisi `TRUENG_AMXX_MODULE_DIR` ile kurulu APK’nın native dizinini kullanır; Windows/Linux modül adlarını bir Android dosyasını çalıştırmak için kullanmaz.

SQLite SQLx/DBI sağlayıcısı olarak önden yüklenir. `sql.cfg` SQLite seçer; MySQL istemcisi paketlenmez. Regex, sabit PCRE 8.45 kaynağını UTF/UCP açık ve JIT kapalı derler. GeoIP kaynak modülü vardır, ancak GeoLite2-City.mmdb veya GeoLite2-Country.mmdb kullanıcı tarafından data dizinine eklenmelidir.

## Pawn ve host adresleri

Bytecode hücreleri ve disk kayıtları 32 bit kalır. C yorumlayıcı, bytecode adreslerini AMX görüntüsündeki ofsetlerle tutar; host native işlev adresleri AMX başına tam genişlikli ayrı tabloda saklanır. Çekirdek ve modül SDK’sının runtime AMX düzeni aynı olmalıdır; LP64 layout testi bunu denetler.

Dosya, dizin, cvar, cvar hook, dizi metni, trace, usercmd, entity_state, KeyValueData, ItemInfo ve oyun özel nesneleri gibi referanslar türü doğrulanan cell32 tanıtıcılarla taşınır. Kayıtlar sahiplik ve yaşam süresine göre çözülür. Callback’ten ödünç alınan nesneler callback bitince geçersizleşir; script tarafından serbest bırakılamaz. Entity özel verisi, bütün GameDLL/Metamod temizleme callback’leri bittikten sonra motor tarafından serbest bırakılmadan hemen önce geçersizleşir.

C++ forward taşıması host pointer parametrelerini tam genişlikte, Float parametrelerini C varargs yükseltme kurallarına göre taşır. Pawn’a geçişte hücre değerlerine dönüştürülür. Style 0 dinamik native’ler taşınabilir C dispatch kullanır. Style 1 değer parametreleri, Float sonuçları ve iç içe çağrılar da aynı dispatch ile çalışır. `param_convert` başka bir AMX’in belleğini 32 bit bir adres farkına sığdırmaya çalışmaz; açık hata verir. Referans/string/array sağlayıcıları style 0 API’lerini kullanmalıdır.

## Gerçek motor ve GameDLL ile bağ

### Motor callback’leri

Motor `Trueng_AMXX_SetCvarHook_v1`, `Trueng_AMXX_SetDropHooks_v1` ve `Trueng_AMXX_SetPrivateFreeHook_v1` kaynak API’lerini dışa aktarır. AMXX, değişmeden aktarılan orijinal `pfnCvar_DirectSet` adresinin DSO’sunu bulur; yardımcıların aynı DSO’dan geldiğini doğrular ve detach’e kadar yükleyici referansını tutar.

Cvar değişikliği gerçek setter’ın typed devam işlevini çağırır; AMXX’nin normal min/max, bind ve change-forward davranışı kullanılır. Konsol ve engine kaynaklı değişiklikler aynı setter’dan geçer. Disconnect callback’i gerçek edict’i geçirir; HLDS `client_t` ofseti okunmaz. Xash’ın drop işleminin reason parametresi olmadığından disconnect reason boş, yazılabilir uzunluğu sıfırdır. Kanca kapatma ve detach sıralaması callback pointer’larının modül boşaltıldıktan sonra tutulmasını önler.

`sv_visiblemaxplayers`, sunucu sorgularındaki ilan edilen kapasiteyi değiştirir; gerçek slot tahsisini ve sign-on kapasitesini değiştirmez. Böylece standart adminslots eklentisinin gizli slot davranışı gerçek bir etkiye sahiptir.

### GameDLL tip bilgileri

GameDLL `Trueng_AMXX_GetField_v1` ve `Trueng_AMXX_ResolveLegacyField_v1` üzerinden gerçek derleyicinin ürettiği alan ofsetlerini, tipleri, eleman boyutlarını ve dizi sayılarını bildirir. Adlandırılmış gamedata sorguları bu kaynağı kullanır. Eski sayısal pdata erişimleri yalnızca doğrulanmış bir alan ve nesne sınıfıyla eşleşirse çevrilir; bilinmeyen veya belirsiz ofsetler açık native hatası üretir. 64 bit pointer ve EHANDLE alanlarına masaüstü 4 bayt varsayımı uygulanmaz.

HamSandwich sanal slotları `Trueng_AMXX_HamSlot_v1`, `Trueng_AMXX_HamEntitySlot_v1` ve `Trueng_AMXX_EntityLayout_v1` ile gerçek sınıflardan öğrenir. Hedef entity’nin sınıfı doğrulanır. ARM ve x86 member-function gösterimleri gerçek NDK ABI’sine göre çözümlenir. Typed C++ trampoline’leri gerçek argüman ve Vector dönüş ABI’siyle derlenir; çalıştırılabilir bellek içine x86 kodu üretilmez. Her imza için 256 eşzamanlı slot vardır; kapasite aşımı açık hatadır. İç içe çağrılar Hook pointer’ını doğrudan taşır.

Sabit CS listesindeki 118 Ham işlevi kullanılabilir. StartSneaking/StopSneaking, REGAMEDLL_API yapısında OnCreate/OnDestroy ile değiştiğinden yanlış işleve bağlanmaz. Diğer oyunlara ait Ham kimlikleri CS desteği olarak sunulmaz.

Menüler `Trueng_AMXX_PrepareMenu_v1` üzerinden gerçek CBasePlayer alanlarıyla hazırlanır. CStrike, bundled ReGameDLL hookchain’lerini ve typed alanlarını kullanır; Android model değişikliği kamuya açık userinfo/model API’sinden geçer. Engine modülünün LightStyle olayı kamuya açık Metamod callback’ine bağlanır.

## Kalıcı dosya düzeni

AMXX kökü `<filesDir>/trueng/amxx-1.10.0.5488` olur. Başlatıcı `TRUENG_AMXX_ROOT` ortam değişkenini geçirir. Localinfo yol yardımcıları, Pawn `get_configsdir/get_datadir/get_pluginsdir` ve standart göreli `addons/amxmodx/...` dosya yolları bu özel köke çözülür. Normal oyun kaynakları oyun dizininde kalır. CSX’in `csstats` ve `csstats_score` engine localinfo değerleri de özel veri dizinine ayarlanır.

Motorun ayrıcalıklı `exec` yolu yalnızca bu kökün canonical `configs` dizinindeki özel dosyaları açabilir; `..` ve symlink ile dışarı çıkılamaz. Aynı kontrol mutlak özel yollar ve standart göreli `addons/amxmodx/configs/` yolları için geçerlidir. Global filesystem direct-path izni açılmaz. Normal config command-buffer sınırı korunur; büyük dosya açık hata verir.

`AmxxRepository`, APK dosyalarının önceki hash’lerini kaydeder. İlk kullanımda eksik dosyalar kurulur; güncellemede değişmemiş paket dosyaları yenilenir, kullanıcı düzenlemeleri korunur. commands1’in eski dört eklentili yönetilen ayarları yedeklenerek yeni varsayılanlara geçirilir. Diğer özel listeler zorla sıfırlanmaz.

## Dosya ekleme ve yönetim

Android Storage Access Framework ile `.amxx` veya ZIP seçilir. Önizleme aşamasında dosyalar cache’e açılır; yol sınırları, çakışan hedefler, boyutlar ve bytecode biçimi denetlenir. Kurulum öncesi hedeflerin ve staging dosyalarının hash’leri yeniden kontrol edilir. Değişecek dosyalar yedeklenir; atomik dosya yazımları ve journal kesintide geri alma sağlar.

Standart AMXX klasörleri özel köke, oyun modelleri/sesleri/haritaları seçilmiş `cstrike` dizinine gider. Masaüstü native dosyalar atlanır ve önizlemede bildirilir. Bilinen modüllerde olmayan bir library gereksinimi uyarıdır; başka bir Pawn eklentisinin sağlayabileceği bağımlılık otomatik olarak başarısız sayılmaz. `.sma` derleme özelliği yoktur.

Aç/kapat işlemi ana ve haritaya özel plugin listelerini günceller; yorumları, sırayı ve `debug` bayraklarını korur. Eklenti kaldırmak ortak modelleri/sesleri silmez. Config editörü eski dosyanın kopyasını saklar. ZIP yedeği AMXX dosyalarını kapsar, harici oyun kaynaklarını kapsamaz.

`data/trueng-status.json`, gerçek CPlugin durumlarını ve hata metnini atomik olarak yazar. Sadece değişen kayıt diske yazılır. UI bunu “Son oyun” olarak gösterir; yükleme anahtarı veya APK’da modül bulunması gerçek çalışma durumu yerine kullanılmaz.

## Otomatik doğrulama

| Kontrol | Kapsam |
| --- | --- |
| `verify_amxx_vm.py --sanitize` | Pinned compiler + üretim VM/natives.cpp; -d0/-d3, toplam 544 kontrol |
| `test_pawn_handles.sh` | Gerçek kayıt yapısı, tür/sahiplik/yaşam süresi, stale handle denetimi |
| `test_ham_thunks.sh` | Gerçek SDK Vector ABI’si, scalar/pointer parametreleri, nested context, slot kapasitesi ve reuse |
| `verify_amxx_modules.py` | nVault, sockets, JSON, regex, SQLite gerçek native yolları ve LP64 SDK/core düzeni |
| `test_amxx_installer.sh` | Gerçek 5488 bytecode, ZIP/tek dosya, rollback/recovery, plugin listeleri, disabled kayıtları ve debug görüntüsü; 27 kontrol |
| Android CMake/Waf | Üç ABI için gerçek motor, GameDLL, çekirdek ve modül derlemeleri |
| `verify_apk.py` | APK CRC, ELF mimarisi ve dinamik export’lar, 12 modül, 28 cell32 eklenti, CSX score, varsayılan liste ve sözlükler |

Sanitizer CI kapıları AddressSanitizer, tam UndefinedBehaviorSanitizer ve varsayılan leak kontrolünü kullanır. Yerel ptrace ortamında LeakSanitizer çalışamıyorsa yalnızca bunun için belgelendirilmiş no-leak seçeneği vardır. Host testi Android oyun oturumu değildir; cihazdaki belirli bir eklenti ve kombinasyonu gerçek oyun günlüğüyle değerlendirilir. Önceki parser düzeltmesi korunur; özel parser çalıştırma testi eklenmiş gibi gösterilmez.

APK: `xash3d-fwgs-android.apk`; paket `su.xash.engine.test`; önceki imza korunur. Build artifact ve kaynak commit’i [Actions kaydından](https://github.com/ayaz0726/MetaPatcherXash/actions/workflows/xash3d-android.yml) eşleştirilir. MySQL/ReAPI/Orpheu, bilinmeyen özel alanlar ve style1 referans dönüşümü destek kapsamının dışındadır.
