![Java 21](https://img.shields.io/badge/Java-21-ED8B00?style=flat&logo=openjdk&logoColor=white)
![JavaFX 21](https://img.shields.io/badge/JavaFX-21-007396?style=flat)
![Maven](https://img.shields.io/badge/Maven-3.9%2B-C71A36?style=flat&logo=apachemaven&logoColor=white)
![SQLite](https://img.shields.io/badge/SQLite-3-003B57?style=flat&logo=sqlite&logoColor=white)
![JUnit 5](https://img.shields.io/badge/JUnit-5-25A162?style=flat&logo=junit5&logoColor=white)
# Yurt Yönetim Sistemi (PRJ-2)

Kırklareli Üniversitesi Mühendislik Fakültesi, Yazılım Mühendisliği Bölümü —
**Yazılım Mimarisi ve Tasarımı** dersi dönem projesi.

Yurt öğrencilerinin profil, oda ve izin işlemlerini; yurt personelinin ise öğrenci, oda,
yerleştirme ve izin taleplerini yönetebildiği bir Java masaüstü uygulamasıdır.

> **Proje Durumu:** Geliştirme sürüyor. Aşama 1-5 (altyapı, veritabanı, giriş, rol bazlı ana ekranlar, bina/oda ve öğrenci CRUD, Strategy araması, yerleştirme, oda değişikliği, doluluk takibi, izin talepleri, State/Observer desenleri ve izinli öğrenci listesi) ve Aşama 7 (test tamamlama ve entegrasyon: 175 otomatik test, şema yükseltme) tamamlandı. Class, ER, veritabanı şeması ve Use-Case diyagramları hazır. Öğrenci profil/oda ekranları (Aşama 6) ve Sequence diyagramı üzerinde çalışılıyor.

## Ekip Üyeleri (Ekip 15)

| Ad Soyad | GitHub |
|---|---|
| Harun Berke Öztürk | [@Suylakan](https://github.com/Suylakan) |
| Enes Karaküp | [@AgileFaith07](https://github.com/AgileFaith07) |
| Muhammed İsmail Darı | [@muhammed-ismail-dari](https://github.com/muhammed-ismail-dari) |

## Roller ve Temel Özellikler

### Öğrenci
- Kullanıcı adı, e-posta veya öğrenci numarası ve şifre ile giriş yapma
- Kendi profil bilgilerini (telefon, e-posta, adres vb.) görüntüleme ve güncelleme
- Kaldığı yurt, oda numarası, oda kapasitesi ve yalnızca kendi oda arkadaşlarının temel bilgilerini görme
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
| **Harun Berke Öztürk** | Aşama 1–2 (altyapı, veritabanı, giriş, rol bazlı ana ekran) + Aşama 7 (test koordinasyonu, son entegrasyon) | Singleton, Factory / Abstract Factory, Template Method, Abstract class (`User`, `AbstractDao`) | Class diagram |
| **Enes Karaküp** | Aşama 3 (bina/oda + öğrenci CRUD, arama) + Aşama 4 (yerleştirme, oda değişikliği, kapasite ve tek aktif yerleşim kuralları, doluluk) | Strategy, CRUD, veritabanı işlemleri, iş kuralları | ER diagram, Veritabanı şeması, Use-Case diagram |
| **Muhammed İsmail Darı** | Aşama 5 (izin talepleri: öğrenci talebi, personel onay/red, izinli öğrenciler) + Aşama 6 (öğrenci profil ve oda arkadaşı ekranları, yetki sınırları) | State, Observer, abstract `LeaveRequestState` | Sequence diagram, tasarım deseni dokümanı |

Arayüz geliştirme, UML diyagramları ve README dokümantasyonu ekipçe ortak yürütülmektedir.

### Yol haritası

| Aşama | İçerik | Sorumlu | Durum |
|---|---|---|---|
| 1 | Maven/JavaFX iskeleti, SQLite şeması, veritabanı bağlantısı (Singleton) | Harun Berke Öztürk | ✅ Tamamlandı |
| 2 | Kullanıcı modeli, giriş, oturum, rol bazlı ana ekranlar (Factory, Abstract Factory, Template Method) | Harun Berke Öztürk | ✅ Tamamlandı |
| 3 | Bina/oda ve öğrenci CRUD, arama (Strategy) | Enes Karaküp | ✅ Tamamlandı |
| 4 | Yerleştirme, oda değişikliği, kapasite ve aktif yerleşim kuralları, doluluk | Enes Karaküp | ✅ Tamamlandı |
| 5 | İzin talepleri (State, Observer), iptal/onay/red ve izinli öğrenci listesi | Muhammed İsmail Darı | ✅ Tamamlandı |
| 6 | Öğrenci profil ve oda arkadaşı ekranları, yetki sınırları | Muhammed İsmail Darı | ⏳ Devam ediyor |
| 7 | Eksik testlerin tamamlanması ve son entegrasyon | Harun Berke Öztürk | ✅ Tamamlandı (Aşama 6 birleşince son kontrol) |
| 8 | UML diyagramları, tasarım deseni dokümanı, README, sunum hazırlığı | Tüm ekip | ⏳ Devam ediyor |

## Kullanılan teknolojiler

| Konu | Teknoloji |
|---|---|
| Dil | Java 21 |
| Arayüz | JavaFX 21 (FXML) — masaüstü uygulaması |
| Build | Maven |
| Veritabanı | SQLite (ilişkisel, `sqlite-jdbc` ile saf JDBC) |
| Test | JUnit 5 |

Uygulama katmanlı mimariyle geliştirilmektedir:
`Arayüz (JavaFX Controller) -> Servis (İş Kuralları) -> DAO (JDBC) -> SQLite`

## Tasarım desenleri (özet)

| Desen | Durum | Projedeki Yeri |
|---|---|---|
| Singleton | ✅ Uygulandı | `DatabaseManager`, `SessionManager` |
| Factory / Abstract Factory | ✅ Uygulandı | `UserFactory`, `RoleViewFactory` |
| Template Method | ✅ Uygulandı | `AbstractDao` |
| Strategy | ✅ Uygulandı | `StudentSearchStrategy`, `RoomSearchStrategy` |
| State | ✅ Uygulandı | `LeaveRequest`, `LeaveRequestState` (`PendingState`, `ApprovedState`, `RejectedState`, `CancelledState`) |
| Observer | ✅ Uygulandı | `LeaveRequestObserver`, `LeaveRequestEventPublisher`, `LeaveRequestEvent`; gözlemciler: menüdeki bekleyen talep sayacı (`LeaveCountBadge`) ve izin ekranları |

Desenlerin hangi sınıflarla uygulandığı [Class Diyagramı](docs/uml/class-diagram.md) dokümanında desen desen gösterilir. Her desenin amacı ve çözdüğü problem Aşama 8'de ayrı bir dokümanda detaylandırılacaktır.

## UML diyagramları ve veritabanı şeması

| Diyagram | Durum | Sorumlu | Dosya |
|---|---|---|---|
| Class Diyagramı | ✅ Hazır | Harun Berke Öztürk | [class-diagram.md](docs/uml/class-diagram.md) (GitHub'da çizilmiş olarak görünür) |
| ER Diyagramı (Kavramsal) | ✅ Hazır | Enes Karaküp | [er-diagram.png](docs/uml/er-diagram.png) |
| Veritabanı Şeması (İlişkisel) | ✅ Hazır | Enes Karaküp | [database-schema.png](docs/uml/database-schema.png) |
| Use-Case Diyagramı | ✅ Hazır | Enes Karaküp | [use-case.png](docs/uml/use-case.png) |
| Sequence Diyagramı | ⏳ Devam ediyor | Muhammed İsmail Darı | — |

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

`mvn test` 175 otomatik testi çalıştırır. Testler gerçek veritabanına dokunmaz; her test geçici
bir SQLite dosyası kullanır. Kapsanan başlıca konular:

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

### Çalışma Kuralları

- Her ekip üyesi **kendi GitHub hesabından** commit atar.
- Her aşama ayrı bir branch üzerinde geliştirilir (ör. `asama-3-oda-ogrenci`) ve Pull Request ile `main` dalına alınır; PR başka bir ekip üyesi tarafından incelenir.
- Yeni ekranlar ilgili rol menüsündeki yer tutucular değiştirilerek eklenir (`ui/staff/StaffMenu`, `ui/student/StudentMenu`).
- Ayrıntılı kurallar, gereksinim listesi ve desen planı: [CLAUDE.md](CLAUDE.md).
