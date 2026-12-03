# Connected2.me 3.397 — karşılaştırmalı test planı

Bu depo Morphe **Patcher 2.6.0** ile iki *ayrı ve varsayılan kapalı* yama derler.

## A — Normal / Filtreli Shuffle tanılaması

**Seçilecek patch:** `Connected2.me — Normal vs Filterli Shuffle v4`

1. Girdi olarak **orijinal imzalı, temiz** `Connected2.me_3.397_apkcube.apks` kullan.
2. Mevcut hxreborn yamalarını istiyorsan ayrıca seç. `Remove screenshot restriction` sürümünde önceki fingerprint hatası bulunduğunu unutma.
3. **Yalnız bu tanılama patch'ini** etkinleştir; yerel anahtar kelime patch'ini ilk testte etkinleştirme.
4. Filtreyi sıfırla/temizle; normal Shuffle listesini yenile. Açılan `C2 Shuffle A/B Diagnostic` penceresini kaydet. Satır `/b/shuffle` olmalı.
5. Sonra filtre uygulamayı dene (örnek: `gender=f`, yaş 18–29, `TR`), Shuffle listesini yenile. Bu kez `/b/shuffle_filter` beklenir. İkinci tanılama penceresini kaydet.
6. Her iki ekran görüntüsünü karşılaştırmak üzere paylaş.

Gösterilenler: yol (**tam URL değil**), HTTP durum kodu, yaş/cinsiyet/ülke/bölge sorgu parametreleri, JSON `status` ve `result`, `count` alanının varlığı/değeri, `online_users` sayısı ve **ilk profilin alan adlarının bulunup bulunmadığı**. Oturum anahtarı, API token, profil adı veya biyografi değeri gösterilmez.

| Normal | Filtreli | Sonuç |
|---|---|---|
| `HTTP 200`, `status` normal, `users > 0` | `HTTP 200`, `err_authentication`, `users: MISSING` | Filtreli uç noktaya özgü yetki/oturum kontrolü; yalnızca yerel UI değişimi yetmez. Plus yetkisi mi, istek kimlik doğrulaması mı olduğunu tek başına ayırmaz. |
| İkisi de `err_authentication` | İkisi de hatalı | Genel oturum/imza yapılandırması da araştırılmalı. |
| İkisi de başarılı ve kullanıcı listesi mevcut | Listeler farklı olabilir | Sunucu yanıtı geldi; sunucunun gerçek demografik alanlara göre filtrelediği ayrıca doğrulanmalı. |
| `users: MISSING` | `users: MISSING` | Beklenen `online_users` alanı yok; ekranda eski kullanıcılar kalabilir. |

**Önemli:** `HTTP 200`, JSON `status: err_authentication` ise başarı demek değildir. `count: MISSING` ile `count: 0` birbirinden ayrı gösterilir.

## B — Sunucudan gelen verilerle gerçek yerel anahtar kelime filtresi

**Seçilecek patch:** `Connected2.me — Local nick/bio/tags keyword filter`

Bu ayrı yama sunucunun **normal Shuffle** cevabında gönderdiği profillerin `nick`, `bio`, `tags` alanlarında anahtar kelime arar. *Yaş, cinsiyet veya şehir bilgisi üretmez*. Sunucudaki `/b/shuffle_filter` kimlik doğrulamasını etkilemez.

- Morphe'de patch seçeneklerinden `Yerel filtre anahtar kelimesi` gir (örnek: `müzik`). Boş bırakılırsa patch işlemi bilinçli olarak reddedilir.
- Filtre ekranında Plus yaş/cinsiyet/şehir kısıtlamalarını **temizle**, böylece normal `/b/shuffle` cevabı alınır.
- Gelen her `online_users` öğesinin kullanıcı adı, biyografisi ve etiketleri kontrol edilir; eşleşmeyenler istemcide listeden çıkarılır.
- Çok dar kelime seçersen sıfır eşleşme görebilirsin. Sıfır eşleşmede uygulama önceki ekran kartını anlık koruyabilir; bu durum sunucu filtresi değildir.
- Test etmeden günlük kullanımda kalıcı tutma; Dalvik kodu derlenmiş olsa da gerçek cihazda henüz doğrulanmamıştır.

## Uyarılar

- İki patch **tek `.mpp` paketinde**, fakat **ayrı ayrı** seçilebilir. A/B testinde yalnız A'yı seçmen tavsiye edilir.
- Plus aboneliği veya satın alma kaydı değiştirilmez; sunucu yetkisi atlatılmaz.
- Giriş/oturum anahtarını ya da tam istek URL'sini paylaşma. Tanılama pencereleri kişisel kimlikleri içermez.
