# Yurt Yönetim Sistemi (PRJ-2)
![Java 21](https://img.shields.io/badge/Java-21-ED8B00?style=flat&logo=openjdk&logoColor=white)
![JavaFX 21](https://img.shields.io/badge/JavaFX-21-007396?style=flat)
![Maven](https://img.shields.io/badge/Maven-3.9%2B-C71A36?style=flat&logo=apachemaven&logoColor=white)
![SQLite](https://img.shields.io/badge/SQLite-3-003B57?style=flat&logo=sqlite&logoColor=white)
![JUnit 5](https://img.shields.io/badge/JUnit-5-25A162?style=flat&logo=junit5&logoColor=white)
![draw.io](https://img.shields.io/badge/draw.io-UML%20%26%20ER-F08705?style=flat&logo=diagramsdotnet&logoColor=white)

Kırklareli Üniversitesi Mühendislik Fakültesi, Yazılım Mühendisliği Bölümü —
**Yazılım Mimarisi ve Tasarımı** dersi dönem projesi.

Yurt öğrencilerinin profil, oda ve izin işlemlerini; yurt personelinin ise öğrenci, oda,
yerleştirme ve izin taleplerini yönetebildiği bir Java masaüstü uygulamasıdır.

> **Proje Durumu:** Tüm aşamalar (Aşama 1–8) tamamlandı — veritabanı ve otomatik şema yükseltme, rol bazlı arayüz ve modern tema, bina/oda/öğrenci CRUD ve Strategy araması, atomik yerleştirme/oda değişikliği, izin talepleri (State/Observer), öğrenci profil/oda arkadaşı ekranları, 193 otomatik JUnit 5 testi, tüm UML diyagramları ve tasarım deseni dokümanı hazır.

## Ekip Üyeleri (Ekip 15)

| Ad Soyad | GitHub |
|---|---|
| Harun Berke Öztürk | [@Suylakan](https://github.com/Suylakan) |
| Enes Karaküp | [@AgileFaith07](https://github.com/AgileFaith07) |
| Muhammed İsmail Darı | [@muhammed-ismail-dari](https://github.com/muhammed-ismail-dari) |

## Roller ve Temel Özellikler

### Öğrenci
- Kullanıcı adı, e-posta veya öğrenci numarası ve şifre ile giriş yapma
- Kendi profil bilgilerini (e-posta, telefon, adres) görüntüleme, güncelleme ve mevcut şifre doğrulamalı şifre değiştirme
- Kaldığı yurt, oda numarası, oda kapasitesi/özellikleri ve yalnızca kendi oda arkadaşlarının izin verilen temel bilgilerini (ad-soyad, yerleşim tarihi) görme
- İzin talebi oluşturma, bekleyen talebini iptal etme; taleplerinin durumunu (`Beklemede`, `Onaylandı`, `Reddedildi`, `İptal Edildi`), personel açıklamasını ve geçmiş izinlerini listeleme

### Yurt Personeli
- Sisteme giriş yapma
- Öğrenci kaydı oluşturma, güncelleme, silme, listeleme; ad, soyad, öğrenci no veya oda numarasına göre arama
- Öğrenci detaylarını ve öğrencinin izin geçmişini görüntüleme
- Bina ve oda oluşturma, güncelleme, silme, listeleme; oda numarası veya bina bilgisine göre arama
- Öğrencileri odalara yerleştirme, oda değişikliği yapma, kapasite ve aktif yerleşim kurallarını denetleme, oda doluluk bilgilerini görme
- Bekleyen izin taleplerini inceleyip isteğe bağlı açıklama ile onaylama veya reddetme; belirli tarih aralığında izinli öğrencileri listeleme

## Görev Dağılımı

| Üye | Aşamalar (Kod + Testler) | Sorumlu Olduğu Desenler ve Konular | Aşama 8 Dokümanı |
|---|---|---|---|
| **Harun Berke Öztürk** | Aşama 1–2 (altyapı, veritabanı, giriş, rol bazlı ana ekran) + Aşama 7 (test koordinasyonu, son entegrasyon) | Singleton, Factory / Abstract Factory, Template Method, Abstract class (`User`, `AbstractDao`) | Class diagram, README oluşturma |
| **Enes Karaküp** | Aşama 3 (bina/oda + öğrenci CRUD, arama) + Aşama 4 (yerleştirme, oda değişikliği, kapasite ve tek aktif yerleşim kuralları, doluluk) | Strategy, CRUD, veritabanı işlemleri, iş kuralları | ER diagram, Veritabanı şeması, Use-Case diagram |
| **Muhammed İsmail Darı** | Aşama 5 (izin talepleri: öğrenci talebi, personel onay/red, izinli öğrenciler) + Aşama 6 (öğrenci profil ve oda arkadaşı ekranları, yetki sınırları) | State, Observer, abstract `LeaveRequestState` | Sequence diagram, tasarım deseni dokümanını oluşturma |

Arayüz geliştirme, UML diyagramları ve README güncellemeleri ekipçe ortak yürütülmektedir.

### Yol haritası

| Aşama | İçerik | Sorumlu | Durum |
|---|---|---|---|
| 1 | Maven/JavaFX iskeleti, SQLite şeması, veritabanı bağlantısı (Singleton) | Harun Berke Öztürk | ✅ Tamamlandı |
| 2 | Kullanıcı modeli, giriş, oturum, rol bazlı ana ekranlar (Factory, Abstract Factory, Template Method) | Harun Berke Öztürk | ✅ Tamamlandı |
| 3 | Bina/oda ve öğrenci CRUD, arama (Strategy) | Enes Karaküp | ✅ Tamamlandı |
| 4 | Yerleştirme, oda değişikliği, kapasite ve aktif yerleşim kuralları, doluluk | Enes Karaküp | ✅ Tamamlandı |
| 5 | İzin talepleri (State, Observer), iptal/onay/red ve izinli öğrenci listesi | Muhammed İsmail Darı | ✅ Tamamlandı |
| 6 | Öğrenci profil/şifre ve oda arkadaşı ekranları, yetki sınırları | Muhammed İsmail Darı | ✅ Tamamlandı |
| 7 | Eksik testlerin tamamlanması ve son entegrasyon | Harun Berke Öztürk | ✅ Tamamlandı |
| 8 | UML diyagramları, tasarım deseni dokümanı, README, sunum hazırlığı | Tüm ekip | ✅ Tamamlandı |

## Kullanılan teknolojiler

| Konu | Teknoloji |
|---|---|
| Dil | Java 21 |
| Arayüz | JavaFX 21 (FXML) — masaüstü uygulaması, ortak CSS teması (`css/app.css`) |
| Build | Maven |
| Veritabanı | SQLite (ilişkisel, `sqlite-jdbc` ile saf JDBC) |
| Test | JUnit 5 |

Uygulama katmanlı mimariyle geliştirilmiştir:
`Arayüz (JavaFX Controller) -> Servis (İş Kuralları) -> DAO (JDBC) -> SQLite`

**Arayüz:** Koyu kenar çubuğu ve simgeli menü, kullanıcı kartlı üst çubuk, karşılama bandı, kart ve tablo bileşenleri; iki bölmeli giriş ekranı. Bekleyen izin talepleri menüde sayaçla gösterilir (Observer). Renkler ve bileşen stilleri tek bir tema dosyasındadır; diyaloglar dahil tüm pencerelere `ui/Theme` uygular, tarihler Türkçe biçimde (gg.aa.yyyy) gösterilir.

## Tasarım desenleri (özet)

| Desen | Durum | Projedeki Yeri |
|---|---|---|
| Singleton | ✅ Uygulandı | `DatabaseManager`, `SessionManager` |
| Factory / Abstract Factory | ✅ Uygulandı | `UserFactory`, `RoleViewFactory` |
| Template Method | ✅ Uygulandı | `AbstractDao` |
| Strategy | ✅ Uygulandı | `StudentSearchStrategy`, `RoomSearchStrategy` |
| State | ✅ Uygulandı | `LeaveRequest`, `LeaveRequestState` (`PendingState`, `ApprovedState`, `RejectedState`, `CancelledState`) |
| Observer | ✅ Uygulandı | `LeaveRequestObserver`, `LeaveRequestEventPublisher`, `LeaveRequestEvent`; gözlemciler: menüdeki bekleyen talep sayacı (`LeaveCountBadge`) ve izin ekranları |

Her desenin amacı, çözdüğü problem, projedeki sınıfları, sınıf ilişkileri ve soyut sınıf açıklamaları [docs/design-patterns.md](docs/design-patterns.md) dokümanında detaylandırılmıştır. Desenlerin sınıf yapısı [Class Diyagramı](docs/uml/class-diagram.md) dokümanında desen desen gösterilir.

## UML diyagramları ve veritabanı şeması

| Diyagram | Durum | Sorumlu | Dosya |
|---|---|---|---|
| Class Diyagramı | ✅ Hazır | Harun Berke Öztürk | [class-diagram.md](docs/uml/class-diagram.md) · [PDF](docs/uml/class-diagram.pdf) |
| ER Diyagramı (Kavramsal) | ✅ Hazır | Enes Karaküp | [er-diagram.png](docs/uml/er-diagram.png) |
| Veritabanı Şeması (İlişkisel) | ✅ Hazır | Enes Karaküp | [database-schema.png](docs/uml/database-schema.png) |
| Use-Case Diyagramı | ✅ Hazır | Enes Karaküp | [use-case.png](docs/uml/use-case.png) |
| Sequence Diyagramı | ✅ Hazır | Muhammed İsmail Darı | [sequence-diagram.png](docs/uml/sequence-diagram.png) |

<details>
<summary>ER Diyagramı önizlemesi</summary>

![ER Diyagramı](docs/uml/er-diagram.png)

</details>

<details>
<summary>Veritabanı Şeması önizlemesi</summary>

![Veritabanı Şeması](docs/uml/database-schema.png)

</details>

<details>
<summary>Use-Case Diyagramı önizlemesi</summary>

![Use-Case Diyagramı](docs/uml/use-case.png)

</details>

<details>
<summary>Sequence Diyagramı önizlemesi</summary>

![Sequence Diyagramı](docs/uml/sequence-diagram.png)

</details>

> **Toplu PDF:** Tüm UML diyagramları ve veritabanı şeması tek kitapçıkta → [uml-diyagramlari.pdf](docs/uml/uml-diyagramlari.pdf)

## Kurulum ve çalıştırma

**Gereksinimler:** JDK 21 veya üzeri, Maven 3.9 veya üzeri. Veritabanı için ayrıca kurulum
gerekmez.

```bash
git clone https://github.com/Suylakan/Yazilim-Mimarisi.git
cd Yazilim-Mimarisi
mvn javafx:run      # uygulamayı başlatır
mvn test            # testleri çalıştırır
```

- **IDE'den çalıştırma:** `tr.edu.klu.yurt.Launcher` sınıfını çalıştırın (`App` değil).
- **Veritabanı:** İlk açılışta `~/.yurt-yonetim/yurt.db` dosyası otomatik oluşturulur; şema
  (`src/main/resources/db/schema.sql`) ve örnek veriler yüklenir. Önceki bir sürümle oluşturulmuş
  veritabanı açılışta otomatik yükseltilir (`src/main/resources/db/migrations/`); kayıtlar korunur.
  Sıfırlamak için bu dosyayı silip uygulamayı yeniden açın. Konum
  `src/main/resources/app.properties` içindeki `db.path` ayarıyla değiştirilebilir.

### Testler

`mvn test` 193 otomatik testi çalıştırır. Testler gerçek veritabanına dokunmaz: şema testleri bellek içi SQLite,
DAO/servis/arayüz testleri geçici bir veritabanı dosyası kullanır. Kapsanan başlıca konular:

- Tüm iş kuralları: oda kapasitesi, tek aktif yerleşim, oda değişikliğinin atomik olması (hata
  olursa geri alınması), izin tarih kuralları, çakışan izin, sonuçlanmış talebin değiştirilememesi
- Rol bazlı yetki: her servis metodunun yanlış rolü ve oturumsuz kullanıcıyı reddetmesi
- Veritabanı kısıtları ve eski şemadan yükseltme
- Tasarım desenleri: State geçişleri, Observer bildirimleri ve abonelik yaşam döngüsü,
  Abstract Factory ürün aileleri, Factory
- Arayüz duman testi: giriş ekranı ve iki rolün tüm menü ekranları hatasız açılıyor (ekransız
  ortamda atlanır)

### Demo hesaplar

Giriş; kullanıcı adı, e-posta veya öğrenci numarasıyla yapılabilir.

| Rol | Kullanıcı adı | Öğrenci no | Şifre |
|---|---|---|---|
| Personel | `personel` | — | `Personel123` |
| Öğrenci | `ogrenci1` … `ogrenci4` | 2024010001 … 2024010004 | `Ogrenci123` |

## Çalışma Kuralları

- Her ekip üyesi **kendi GitHub hesabından** commit atar.
- Her aşama ayrı bir branch üzerinde geliştirilir (ör. `asama-3-oda-ogrenci`) ve Pull Request ile `main` dalına alınır; PR başka bir ekip üyesi tarafından incelenir.

## Gelecek Geliştirmeler

Mevcut katmanlı mimari ve tasarım desenleri korunarak sonraki sürümlerde eklenebilecek planlı iyileştirmeler:

- **Kurulum Paketi (Executable):** `jpackage` ile ayrıca Java kurulumu gerektirmeyen Windows (`.exe` / `.msi`) ve macOS/Linux paketlerinin üretilip GitHub Releases üzerinden dağıtılması
- **Öğrenci Profil Fotoğrafı / Avatar Seçimi:** Öğrencilerin profil ekranından fotoğraf yükleyebilmesi veya hazır avatar seçebilmesi
- **Rapor Dışa Aktarma:** Oda doluluk oranları, öğrenci listeleri ve izin kayıtlarının PDF / Excel (`.xlsx`) formatında dışa aktarılması
- **Otomatik Bildirimler:** İzin talebi sonuçlandığında mevcut Observer altyapısına yeni bir gözlemci eklenerek e-posta veya masaüstü bildirimi gönderilmesi
- **Veritabanı Yedekleme ve Geri Yükleme:** Personel panelinden tek tıkla SQLite veritabanı yedeği alma ve geri yükleme