# CLAUDE.md — PRJ-2 Yurt Yönetim Sistemi

Kırklareli Üniversitesi, Yazılım Mühendisliği — **Yazılım Mimarisi ve Tasarımı** dönem projesi
(ders notunun %10'u). Kaynak: `Yazilim_Mimarisi_ve_Tasarimi_Donem_Projesi_Yonergesi.pdf`
(PRJ-2 tanımı s. 7, ortak gereksinimler s. 2–4, puanlama s. 13).

**Amaç:** Öğrencilerin profil, oda ve izin işlemlerini; yurt personelinin öğrenci, oda,
yerleştirme ve izin taleplerini yönetebildiği bir **Java** uygulaması.

---

## 1. Çalışma şekli (önemli)

- Proje **parça parça** geliştirilir. Bir oturumda yalnızca bir fazın (bkz. §10) bir parçası
  yapılır; faz bitince durulur, kullanıcıya özet verilir, **onay almadan sonraki faza geçilmez**.
- Her yeni sınıf/desen eklendiğinde §5–§7'deki tablolar ve §10'daki durum güncellenir.
- Tasarım desenleri **gerçek bir problemi çözmeli**; sadece sınıf adıyla veya `if-else`/`switch`
  ile taklit edilmiş desen kabul edilmez (yönerge 5.5). Her desen için "neden seçildi / desen
  olmasa ne sorun çıkardı" cevabı verilebilmeli.
- UML diyagramları, README ve kod **birbiriyle tutarlı** kalmalı. Kodda yapı değişirse ilgili
  diyagram da aynı adımda güncellenir.
- Git: GitHub deposu **https://github.com/Suylakan/Yazilim-Mimarisi** (remote `origin`, ana dal
  `main`). Commit/push yalnızca kullanıcı isteyince yapılır. Teslim bu depo üzerinden.

## 2. Teknoloji yığını (onaylandı)

| Konu | Seçim | Not |
|---|---|---|
| Dil | Java, `maven.compiler.release` = **21** | Makinede JDK 24 kurulu; 21 seviyesi hocanın makinesinde de çalışsın diye |
| Arayüz | **JavaFX 21.0.6** (FXML + Controller) — masaüstü | Konsol uygulaması kabul edilmez |
| Build | **Maven** (`javafx-maven-plugin` 0.0.8) | Makinede Maven 3.9 kurulu |
| Veritabanı | **SQLite 3.47.1.0** (`org.xerial:sqlite-jdbc`), saf JDBC | Kurulum gerektirmez; ilişkisel, FK + CHECK destekli. FK denetimi `DatabaseManager.connectionProperties()` ile her bağlantıda açılır |
| Şifre | PBKDF2WithHmacSHA256 (JDK yerleşik) + tuz | Düz metin şifre **asla** saklanmaz |
| Test | JUnit 5 | İş kuralları ve State geçişleri için |
| Diyagram | Class diyagramı: Mermaid, `docs/uml/class-diagram.md` (GitHub çizer, ek araç gerekmez). ER / şema / Use-Case: `docs/uml/*.png` | Mermaid sözdizimi Mermaid 10 ve 11 ile doğrulandı |

Mimari: **katmanlı** — `ui (JavaFX controller) → service (iş kuralları) → dao (JDBC) → SQLite`.
Controller'lar doğrudan SQL çalıştırmaz; iş kuralları service katmanındadır, mümkün olanlar
ayrıca DB kısıtı (UNIQUE / CHECK / FK / kısmi index) ile de korunur.

## 3. Gereksinimler (kontrol listesi)

Durum işaretleri: `[ ]` yapılmadı, `[~]` kısmen, `[x]` tamam.

### Ortak (tüm projeler — yönerge 5.1)
- [x] ORT-1 CRUD işlemleri
- [x] ORT-2 Grafik kullanıcı arayüzü (konsol yok) — giriş, rol bazlı ana ekran, personel yönetim, izin ve öğrenci portal ekranları (yer tutucu kalmadı); modern tema (`css/app.css`)
- [x] ORT-3 Kullanıcı rolleri + rol bazlı yetkilendirme; ekranlar/işlemler role göre sınırlı — menüler Abstract Factory ile role özel; tüm servislerde `SessionManager.requireRole` aktif ve `ServiceAuthorizationTest` ile metot metot test ediliyor; öğrenci öz-servis yalnızca oturumdaki kullanıcı üzerinde çalışır
- [x] ORT-4 İlişkisel veritabanında kalıcı veri (uygulama kapanıp açılınca veri korunur)
- [x] ORT-5 İş kuralları: geçersiz/çelişkili kayıt engellenir (kapasite, tek aktif yerleşim, tarih aralığı, çakışan izin, nihai durum koruması)
- [x] ORT-6 Uygun hata, doğrulama ve bilgilendirme mesajları — tüm ekran ve servis hataları anlaşılır Türkçe

### A. Öğrenci işlemleri
- [x] OGR-1 Kullanıcı adı **veya** e-posta **veya** öğrenci no + şifre ile giriş (belirsiz eşleşmede giriş reddedilir)
- [x] OGR-2 Kendi profilini görüntüleme; yetkili alanları (e-posta, telefon, adres) ve şifresini güncelleme
- [x] OGR-3 Yurt/bina, oda no, oda kapasitesi/doluluk/özellikler ve oda arkadaşlarının temel bilgilerini görme
- [x] OGR-4 **Yalnızca kendi odasındaki** öğrencilerin izin verilen temel bilgilerini görme (yalnızca ad-soyad ve yerleşim tarihi; giriş kimlikleri ve iletişim bilgileri gizli)
- [x] OGR-5 İzin talebi oluşturma (başlangıç, bitiş tarihi, neden; geçmiş tarih ve çakışma engellenir)
- [x] OGR-6 Kendi taleplerini ve durumlarını görme (Beklemede / Onaylandı / Reddedildi / İptal Edildi) ve bekleyen talebini iptal etme
- [x] OGR-7 Onaylanan/reddedilen taleplerde personel açıklamasını görme
- [x] OGR-8 Geçmiş izin taleplerini listeleme

### B. Personel işlemleri
- [x] PER-1 Giriş
- [x] PER-2 Yeni öğrenci kaydı (ad, soyad, öğrenci no, iletişim, yurt/oda bilgisi)
- [x] PER-3 Tüm öğrencileri listeleme; ad, soyad, öğrenci no veya oda no ile arama
- [x] PER-4 Öğrenci detayı + öğrencinin izin geçmişi
- [x] PER-5 Yeni oda oluşturma (oda no, kapasite, yurt/bina, özellikler)
- [x] PER-6 Oda güncelleme, listeleme; oda no / bina ile arama
- [x] PER-7 Öğrenciyi odaya yerleştirme ve oda değiştirme
- [x] PER-8 Oda doluysa yerleştirme engellenir + bilgilendirme mesajı
- [x] PER-9 Öğrenci aynı zaman aralığında birden fazla odada aktif olamaz
- [x] PER-10 Bekleyen izin taleplerini listeleme, detay, onay/red
- [x] PER-11 Karara isteğe bağlı açıklama girme
- [x] PER-12 Belirli tarih aralığında izinli öğrencileri listeleme
- [x] PER-13 Oda listesi, öğrenci listesi ve oda doluluk bilgisi

### C. Sistem ve güvenlik
- [x] SYS-1 Öğrenci ve Personel rolleri
- [x] SYS-2 Öğrenci yalnızca kendi kaydına + oda arkadaşlarının izinli temel bilgilerine erişir (`StudentPortalService` / `LeaveRequestService` dışarıdan kimlik/oda parametresi almaz; yalnızca oturumdaki kullanıcıyla sınırlı)
- [x] SYS-3 Personel öğrenci, oda, yerleştirme ve izin işlemlerini yönetir
- [x] SYS-4 Oda kapasitesi ve aktif yerleşim kuralları kontrol edilir
- [x] SYS-5 İzinde başlangıç tarihi bitiş tarihinden sonra olamaz
- [x] SYS-6 İzin kararları ve yerleştirme değişiklikleri DB'de tutarlı (transaction) güncellenir

## 4. Puanlama (100 puan)

| # | Kriter | Puan |
|---|---|---|
| 1 | Sunum saatinde hazır bulunma | 5 |
| 2 | GitHub deposu + README yeterliliği | 5 |
| 3 | CRUD işlemleri | **10** |
| 4 | Kullanıcı arayüzünün yeterliliği ve işlevselliği | **10** |
| 5 | Veritabanı işlemleri ve kalıcı veri | 5 |
| 6 | UML diyagramları ve dokümantasyon | 5 |
| 7 | Sunumda sorulara cevap | 5 |
| 8 | Ekip üyelerinin projeye hâkimiyeti | 5 |
| 9 | Abstract Class kullanımı | 5 |
| 10 | Singleton | 5 |
| 11 | Factory / Abstract Factory | **10** |
| 12 | Observer | **10** |
| 13 | State | **10** |
| 14 | Ekip deseni 1 | 5 |
| 15 | Ekip deseni 2 | 5 |

## 5. Tasarım desenleri planı (en az 6 farklı desen)

| Desen | Zorunlu mu | Planlanan uygulama | Çözdüğü problem |
|---|---|---|---|
| Singleton | Evet | ✅ `config/DatabaseManager` (DB yolu, bağlantı ayarları, tek seferlik şema kurulumu). ✅ `session/SessionManager` (oturumdaki kullanıcı, `requireUser` / `requireRole`) | Birden fazla bağlantı/oturum nesnesi tutarsızlığı, şemanın tekrar kurulması, FK denetiminin unutulması, ekranların farklı oturum bilgisi tutması |
| Factory / Abstract Factory | Evet | ✅ Factory: `factory/UserFactory.create(UserData)` — role göre `Student` / `Staff` (EnumMap kaydı, if/switch yok; çağıran `UserDao.mapRow`). ✅ Abstract Factory: `ui/factory/RoleViewFactory` → somut fabrikalar `StudentViewFactory`, `StaffViewFactory`; soyut ürünler `HomePage`, `RoleMenu`; somut ürünler `ui/student/StudentHomePage`, `StudentMenu`, `ui/staff/StaffHomePage`, `StaffMenu`; istemci `MainShellController`; seçim `RoleViewFactories` | Rol → sınıf ve rol → ekran kararının her yere `if (rol == ...)` olarak dağılması; öğrenci/personel ekranlarının karışması |
| Observer | Evet | ✅ `event/LeaveRequestObserver`, `LeaveRequestEvent`, `LeaveRequestEventPublisher` (Subject). Somut gözlemciler: **`ui/common/LeaveCountBadge`** (menüdeki "İzin Talepleri" / "İzin Taleplerim" bekleyen talep sayacı; oturum boyunca yaşar, ekranlardan bağımsızdır — `MenuBadge` arayüzüyle `NavigationItem`'a takılır, `MainShellController` `activate()`/`dispose()` eder), `ui/student/MyLeaveRequestsView`, `ui/staff/LeaveRequestsView`, `ui/staff/OnLeaveStudentsView`. Olaylar yalnızca transaction commit sonrası yayınlanır; ekranlar kendi işlemlerinden sonra tabloyu doğrudan değil olayla yeniler. Çıkışta `MainShellController.releaseResources()` tüm abonelikleri bırakır | Ekranların/sayaçların birbirini doğrudan çağırması (sıkı bağlılık) ve `service → ui` ters bağımlılığı |
| State | Evet | ✅ `model/LeaveRequest` (context) içinde `model/state/LeaveRequestState` (abstract) → `PendingState`, `ApprovedState`, `RejectedState`, `CancelledState`. `approve()/reject()/cancel()` geçişleri state nesnelerinde; `LeaveStatus` enum'u `if/switch` olmadan state üretir; nihai talebe tekrar işlem yapılamaz | Durum kontrolünün `switch` ile her metoda dağılması |
| **Ek 1** Strategy | Ekip seçimi | ✅ `service/search/SearchStrategy`, `StudentSearchStrategy` (ad, soyad, öğrenci no, oda no) ve `RoomSearchStrategy` (oda no, bina) | Arama kriterlerinin tek metotta `if-else` yığını olması |
| **Ek 2** Template Method | Ekip seçimi | ✅ `dao/AbstractDao<T>`: `final` şablon metotlar (`findById`, `findAll`, `deleteById`, `count`, `query`) iskeleti sabitler; alt sınıf `tableName`, `selectSql`, `mapRow` adımlarını + `idColumn`/`selectIdColumn`/`orderByClause` kancalarını doldurur. Somut: `UserDao`, `BuildingDao`, `RoomDao`, `StudentDao`, `PlacementDao`, `LeaveRequestDao`, `StudentPortalDao` | Her DAO'da tekrar eden JDBC kodu; kaynak kapatma / hata sarmanın unutulması |

> Ek desenler (Strategy + Template Method) onaylandı. Factory ve Abstract Factory birlikte
> kullanılsa da tek gereksinim sayılır — ek desen yerine geçmez. Desen açıklamaları (problem /
> çözüm / sınır) ilgili sınıfların javadoc'unda; Faz 8'de `docs/design-patterns.md`'ye taşınacak.

## 6. Abstract class planı (en az 2; class diagram'da gösterilecek)

| Abstract class | Somut alt sınıflar | Ortak davranış/özellik |
|---|---|---|
| ✅ `model/User` | `Student`, `Staff` | id, kullanıcı adı, e-posta, ad-soyad, telefon; `getFullName()`, `getDisplayName()`, abstract `getRole()`. Şifre hash'i bilerek modelde **yok** (yalnızca `UserDao.LoginCredentials`) |
| ✅ `dao/AbstractDao<T>` | `UserDao`, `BuildingDao`, `RoomDao`, `StudentDao`, `PlacementDao`, `LeaveRequestDao`, `StudentPortalDao` | CRUD şablonu (Template Method) |
| ✅ `model/state/LeaveRequestState` | `PendingState`, `ApprovedState`, `RejectedState`, `CancelledState` | `approve()`, `reject()`, `cancel()`, `getDisplayName()`, `isFinal()`, `Transition` üretimi |

Ayrıca `exception/AppException` (abstract) kullanıcıya gösterilebilir Türkçe mesajlı hataların atası:
`ValidationException`, `AuthenticationException`, `AccessDeniedException`, `DataAccessException`.

## 7. Veri modeli taslağı (ER diyagramının temeli)

- `users` (id PK, username UQ, email UQ, password_hash, salt, role CHECK IN ('STUDENT','STAFF'), first_name, last_name, phone, created_at)
- `students` (user_id PK/FK→users, student_no UQ, address)
- `staff` (user_id PK/FK→users, title)
- `buildings` (id PK, name UQ, address)
- `rooms` (id PK, building_id FK→buildings, room_no, capacity CHECK > 0, features; UQ(building_id, room_no))
- `placements` (id PK, student_id FK, room_id FK, start_date, end_date NULL) — `end_date IS NULL` = aktif.
  Kısmi unique index: öğrenci başına tek aktif yerleşim. Kapasite kontrolü service'te transaction içinde.
- `leave_requests` (id PK, student_id FK, start_date, end_date, reason, status CHECK IN ('PENDING','APPROVED','REJECTED','CANCELLED'), staff_note NULL, decided_by FK→staff NULL, created_at, decided_at NULL; CHECK(start_date <= end_date)) (`SCHEMA_VERSION = 2`)

Tarihler SQLite'ta ISO-8601 `TEXT` (`yyyy-MM-dd`), Java'da `LocalDate`.

Gerçek şema: `src/main/resources/db/schema.sql` (yukarıdaki taslak burada uygulandı; ayrıca
`leave_requests` için "PENDING ↔ decided_at boş" tutarlılık CHECK'i var). Örnek bina/oda verisi:
`db/seed.sql`. Demo kullanıcılar şifre hash'i gerektirdiği için `config/DemoDataSeeder` ile
`users` tablosu boşken (ilk açılış) Java'dan eklenir — hesaplar §12'de.

**Şema kurulumu ve yükseltme:** `SchemaInitializer` `PRAGMA user_version` değerine bakar. Değer
0 ise (yeni DB) `schema.sql` + `seed.sql`'i tek transaction'da çalıştırır. 1 … `SCHEMA_VERSION`−1
ise yalnızca eksik göç betiklerini (`db/migrations/V<n>__*.sql`) sırayla çalıştırır; örnek veri
tekrar eklenmez, kayıtlar korunur. Sonunda sürüm `SCHEMA_VERSION`'a çekilir. SQL dosyalarında yorumlar
satır başında `--` ile yazılır ve `;` içermez (betik `;` ile bölünüyor).
**Şema değişirse:** (1) `schema.sql` güncellenir (yeni kurulum), (2) `SCHEMA_VERSION` artırılır,
(3) eski sürümden yeni sürüme geçiren `db/migrations/V<yeni>__açıklama.sql` yazılır ve
`SchemaInitializer.MIGRATIONS`'a eklenir, (4) `SchemaMigrationTest`'e yükseltme testi eklenir.
SQLite CHECK kısıtını `ALTER TABLE` ile değiştiremez; tablo yeniden kurulup veriler kopyalanır
(örnek: `V2__leave_requests_cancelled.sql`). Mevcut: v1 → v2 (izin durumlarına `CANCELLED`).

## 8. Klasör/paket yapısı (✅ = mevcut)

```
pom.xml
src/main/java/tr/edu/klu/yurt/
    App.java, Launcher.java   ✅ JavaFX giriş noktası (IDE için Launcher)
    config/                   ✅ DatabaseManager (Singleton), ConnectionProvider, SqlWork, AppConfig,
                                 SchemaInitializer, DemoDataSeeder
    exception/                ✅ AppException (abstract) + alt türler
    model/                    ✅ Role, User (abstract), Student, Staff, Building, Room, Placement,
                                 StudentOverview, OccupancySummary, LeaveSummary, LeaveStatus, LeaveRequest,
                                 RoommateInfo, StudentRoomInfo
    model/state/              ✅ LeaveRequestState (abstract), PendingState, ApprovedState, RejectedState, CancelledState
    dao/                      ✅ AbstractDao<T>, RowMapper, UserDao, LoginCredentials, BuildingDao,
                                 RoomDao, StudentDao, PlacementDao, LeaveRequestDao, StudentPortalDao
    factory/                  ✅ UserFactory, UserData
    security/                 ✅ PasswordHasher (PBKDF2), HashedPassword
    session/                  ✅ SessionManager (Singleton)
    service/                  ✅ AuthService, StudentService, RoomService, PlacementService, LeaveRequestService,
                                 StudentPortalService
    service/search/           ✅ SearchStrategy, StudentSearchStrategy + 4 strateji, RoomSearchStrategy + 2 strateji
    event/                    ✅ LeaveRequestEvent, LeaveRequestObserver, LeaveRequestEventPublisher
    ui/                       ✅ Navigator (ekran geçişi), Theme (CSS temasını ana pencere + tüm diyaloglara uygular)
    ui/login/, ui/shell/      ✅ LoginController, MainShellController
    ui/factory/               ✅ RoleViewFactory (Abstract Factory) + HomePage, RoleMenu, NavigationItem,
                                 MenuBadge, StudentViewFactory, StaffViewFactory, RoleViewFactories
    ui/student/, ui/staff/    ✅ HomePage/Menu + StudentsView, RoomsView, PlacementsView, LeaveRequestsView,
                                 OnLeaveStudentsView, MyLeaveRequestsView, StudentProfileView, MyRoomView
    ui/common/                ✅ Views (sayfa, ana sayfa bandı, bilgi kartı, mesaj/ton stilleri, Türkçe diyalog
                                 düğmeleri, confirm), Icons (CSS simge sınıfları), LeaveCountBadge (Observer: menü sayacı)
src/main/resources/
    fxml/ (login, main-shell)  css/app.css  db/schema.sql (v2)  db/seed.sql  db/migrations/  app.properties
src/test/java/...             ✅ JUnit 5 (193 test; UiSmokeTest JavaFX'i başlatır, ekran yoksa atlanır)
docs/uml/                     ✅ class-diagram.md (Mermaid) + class-diagram.pdf, uml-diyagramlari.pdf (tüm diyagramlar),
                                 er-diagram.png, database-schema.png, use-case.png, sequence-diagram.png
docs/design-patterns.md       ✅ 6 tasarım deseni + 4 abstract class dokümanı
README.md                     ✅ ekip, görev dağılımı, yol haritası, desenler, UML, çalıştırma, testler, demo hesaplar
tools/uml-pdf/                ✅ uml-pdf.ps1 (tek komutla PDF), build_pdf_html.py (Markdown + PNG → yazdırılabilir HTML)
```

**Yeni ekran ekleme:** İlgili rolün `StudentMenu` / `StaffMenu` sınıfındaki yer tutucu
`NavigationItem` gerçek görünümle değiştirilir; `MainShellController`'a dokunulmaz.

## 9. Kodlama kuralları

- Kod tanımlayıcıları (sınıf, metot, değişken, tablo) **İngilizce**; arayüz metinleri, hata/bilgi
  mesajları ve dokümantasyon **Türkçe** (ç, ğ, ı, ö, ş, ü doğru yazılır).
- Kaynak dosyalar UTF-8 (`project.build.sourceEncoding = UTF-8`).
- SQL'de daima `PreparedStatement`; string birleştirerek sorgu yok.
- Rol kontrolü hem ekran açılırken hem service metodunda yapılır (UI gizlemek tek başına yetmez).
- Çok adımlı DB değişiklikleri (yerleştirme/oda değişikliği, izin kararı) tek transaction'da.
- Kullanıcıya gösterilen hatalar anlaşılır Türkçe mesaj; stack trace kullanıcıya gösterilmez.
- DB dosyası git'e eklenmez; şema ve örnek veri `schema.sql` / `seed.sql` ile uygulama ilk
  açılışta otomatik kurulur.
- DB varsayılan olarak **proje dışında** `~/.yurt-yonetim/yurt.db` konumunda (proje klasörü
  OneDrive içinde; senkronizasyon SQLite dosyasını kilitleyebilir). Yol `app.properties`
  (`db.path`) veya `-Dyurt.db.path=...` ile değiştirilebilir.
- Testler gerçek DB dosyasına dokunmaz: şema testi `jdbc:sqlite::memory:`, DAO/servis testleri
  `@TempDir` içinde `TestDatabase` (src/test/.../config) kullanır. Varsayılan servisleri kullanan
  `UiSmokeTest`, `DatabaseManager` tekil örneğini `yurt.db.path` sistem özelliğiyle geçici dosyaya
  yönlendirir; başka bir test singleton'ı önceden gerçek yolla oluşturduysa kendini atlar.
- "Bugün"e bağlı kurallar (izin başlangıcı, çıkış / oda değişikliği tarihi) servise enjekte edilen
  `Clock` ile çalışır; testler sabit saat (`Clock.fixed`) kullanır. Yerleşim kuralı: çıkış ve oda
  değişikliği tarihi bugünden ileri olamaz (aktif yerleşim = `end_date IS NULL`; ileri tarihli bitiş
  yatağı hemen boşaltıp kapasite kuralını delerdi).
- **Tasarım (modern tema):** Görünüm yalnızca `css/app.css`'tedir; renkler `.root` üzerinde
  `-color-*` değişkenleridir (indigo vurgu, slate griler). Ekranlarda satır içi `setStyle` kullanılmaz
  (tek istisna: istatistik kartı vurgu rengi). Hazır sınıflar: `card`, `stat-card/stat-title/stat-value/stat-sub`,
  `section-title`, `soft-panel`, `primary-button`, `secondary-button`, `danger-button`, `text-muted/strong/danger`.
  Mesaj kutuları `Views.styleAsError(label)` / `Views.styleAsSuccess(label)`, ton değişimi `Views.setTone(...)`.
  Menü simgesi `NavigationItem.withIcon(Icons.X)`; yeni simge = `Icons`'a sabit + CSS'e `-fx-shape` (SVG yolu).
  Ana ekran her sayfayı kaydırma alanına koyar; tablolar en az 170 px yüksekliktedir. Tarih biçimi için
  `App` yalnızca `Locale.Category.FORMAT`'ı tr-TR yapar (metin dönüşümleri etkilenmez).
- Diyaloglarda JavaFX'in hazır `ButtonType.OK/CANCEL/CLOSE` düğmeleri kullanılmaz (Türkçe çevirileri
  yok, "OK/Cancel" görünür): `Views.YES`, `Views.CANCEL`, `Views.CLOSE`, `Views.OK` ve onay için
  `Views.confirm(başlık, üst metin, mesaj)` kullanılır.
- Her yeni servis metodu `SessionManager.requireRole(...)` ile başlar ve `ServiceAuthorizationTest`
  matrisine eklenir (test, matrisin tüm public metotları kapsadığını da denetler).
- DAO'lar somut `DatabaseManager`'a değil `ConnectionProvider`'a bağımlıdır. Birden fazla tabloya
  yazan işlemler `connections.inTransaction(conn -> ...)` içinde, DAO'nun `Connection` alan
  metotlarıyla yapılır. DAO'lar `SQLException` yerine `DataAccessException` (unchecked) fırlatır.
- Servisler varsayılan kurucuda gerçek bağımlılıkları (`DatabaseManager.getInstance()` vb.) kurar;
  testler için bağımlılık alan ikinci bir kurucu sunar (bkz. `AuthService`).
- Arayüz, `AppException` yakalayıp `getMessage()` gösterir; diğer hatalar konsola yazılır,
  kullanıcıya genel Türkçe mesaj gösterilir.
- **Giriş bilgisi ad alanları (Faz 3'te öğrenci/personel kaydında doğrulanacak):** kullanıcı adı
  harfle başlar ve `@` içermez (yalnızca rakam olamaz), öğrenci no yalnızca rakam, e-posta `@` içerir.
  Böylece bir giriş bilgisi tek bir sütunla eşleşir. `AuthService` ayrıca birden fazla hesap
  eşleşirse girişi reddeder.
- **Türkçe sıralama:** SQLite `ORDER BY` ikili (binary) sıralar; Ç, Ş, Ö, Ü, İ yanlış yere düşer.
  Kullanıcıya gösterilen listeler (Faz 3+) Java'da `Collator.getInstance(Locale.forLanguageTag("tr-TR"))`
  ile sıralanmalı.

## 10. Yol haritası (fazlar)

| Faz | İçerik | Sorumlu | Durum |
|---|---|---|---|
| 0 | Yönerge analizi, CLAUDE.md, kararların netleşmesi | Suylakan | ✅ |
| 1 | Maven iskeleti, JavaFX başlangıç penceresi, `DatabaseManager` (Singleton), `schema.sql` + `seed.sql`, `.gitignore`, git init + remote, şema testleri (7) | Suylakan | ✅ commit `49eb7c0`, push edildi |
| 2 | Model + `User`/`AbstractDao` abstract sınıfları, `UserFactory` + `RoleViewFactory` (Abstract Factory), PBKDF2 şifreleme, `AuthService`, `SessionManager`, demo hesaplar, giriş ekranı, rol bazlı ana ekran (menüde sonraki fazlar için yer tutucular); bağımsız inceleme (workflow) bulguları düzeltildi; 35 test | Suylakan | ✅ commit `92e01a9`, push edildi |
| 3 | Personel: bina/oda CRUD + öğrenci CRUD + arama (Strategy) | Enes Karaküp | ✅ PR #1 (`c9ef562`) |
| 4 | Yerleştirme ve oda değişikliği; kapasite + tek aktif yerleşim kuralları; doluluk görünümü | Enes Karaküp | ✅ PR #2 (`bed69d6`) |
| 5 | İzin talepleri: State + Observer; öğrenci talep/iptal ekranı, personel onay/red, tarih aralığında izinliler; şema v2 (`CANCELLED`); 22 yeni test (toplam 77) | Muhammed İsmail Darı | ✅ PR #3 (`e51c7f8`) |
| 6 | Öğrenci profil/şifre ve oda/oda arkadaşı ekranları (`StudentPortalService`, `StudentPortalDao`), sıkı yetki/gizlilik sınırları, `StudentHomePage` cilası; 8 yeni test (toplam 85) | Muhammed İsmail Darı | ✅ PR #5 (`fffe06f`) |
| 7 | Testler: herkes kendi fazının testlerini o fazda yazar; Faz 7'de eksik iş kuralı / state testleri tamamlanır, tüm paket yeşil, son entegrasyon | Suylakan (koordinasyon) | ✅ dal `asama-7-8-test-class-diagram`: iki bağımsız denetim (24 + 7 doğrulanmış bulgu) → 77 → 193 test (yetki matrisi Aşama 6 dahil, rollback, sınır tarihleri, Türkçe sıralama, DB kısıtları, şema göçü, Observer yaşam döngüsü); entegrasyon düzeltmeleri: şema v1→v2 göçü, Observer menü sayacı (`LeaveCountBadge`), çıkışta gözlemci sızıntısı, yerleşim tarih kuralı (ileri tarihli yerleştirme/çıkış/değişiklik yok), Türkçe diyalog düğmeleri, kapasite alanı, izin ekranında görünmeyen talebe karar, `LeaveSummary` switch'i, UiSmokeTest'in gerçek DB'ye dokunması; Aşama 6 birleştirildi; **modern arayüz teması** (`css/app.css`, `ui/Theme`, `ui/common/Icons`, iki bölmeli giriş, koyu kenar çubuğu, kaydırılabilir sayfalar, Türkçe tarih biçimi) |
| 8 | UML + doküman: Class diagram + README (Suylakan), ER + Veritabanı + Use-Case (Enes), Sequence + `docs/design-patterns.md` (Muhammed); sunum provası | Üçü | 🔄 Tüm diyagramlar ✅ (Class: `docs/uml/class-diagram.md` + PDF; ER, Veritabanı, Use-Case, Sequence; tümü `docs/uml/uml-diyagramlari.pdf`), `design-patterns.md` ✅, README ✅; sunum provası kaldı |

Sequence diagram adayı: **Personelin izin talebini onaylaması**
(Controller → LeaveRequestService → LeaveRequest/State → LeaveRequestDao → Observer'lar).

## 11. Açık kararlar (kullanıcıya sorulacak)

1. ~~Platform/teknoloji~~ → JavaFX + SQLite + Maven (onaylandı)
2. ~~Ek 2 desen~~ → Strategy + Template Method (onaylandı)
3. ~~Kod dili~~ → İngilizce tanımlayıcı + Türkçe arayüz (onaylandı)
4. ~~Ekip üyeleri, GitHub kullanıcı adları ve görev dağılımı~~ → §14
5. ~~GitHub deposu~~ → https://github.com/Suylakan/Yazilim-Mimarisi

## 12. Komutlar

| Amaç | Komut |
|---|---|
| Uygulamayı çalıştır | `mvn javafx:run` |
| Testleri çalıştır | `mvn test` |
| Temiz derleme | `mvn clean compile` |
| IDE'den çalıştırma | `tr.edu.klu.yurt.Launcher` sınıfını Run et (`App` değil) |
| UML PDF'lerini yeniden üret | `powershell -ExecutionPolicy Bypass -File tools/uml-pdf/uml-pdf.ps1` (Python 3 + Edge veya Chrome; Mermaid CDN'den yüklendiği için internet gerekir). `docs/uml/class-diagram.pdf` ve `docs/uml/uml-diyagramlari.pdf` üretilir; class diyagramı veya PNG diyagramlar değişince PDF'ler aynı commit'te güncellenir |
| Geliştirme DB'sini sıfırla | `~/.yurt-yonetim/yurt.db` dosyasını sil, uygulamayı yeniden aç |

### Demo hesaplar (`DemoDataSeeder`, yalnızca `users` tablosu boşken eklenir)

| Rol | Kullanıcı adı | E-posta | Öğrenci no | Şifre |
|---|---|---|---|---|
| Personel (Ayşe Yılmaz, Yurt Müdürü) | `personel` | personel@ornek.edu.tr | — | `Personel123` |
| Öğrenci (Ahmet Kaya) | `ogrenci1` | ogrenci1@ornek.edu.tr | 2024010001 | `Ogrenci123` |
| Öğrenci (Mehmet Demir) | `ogrenci2` | ogrenci2@ornek.edu.tr | 2024010002 | `Ogrenci123` |
| Öğrenci (Zeynep Çelik) | `ogrenci3` | ogrenci3@ornek.edu.tr | 2024010003 | `Ogrenci123` |
| Öğrenci (Elif Şahin) | `ogrenci4` | ogrenci4@ornek.edu.tr | 2024010004 | `Ogrenci123` |

Bunlar yalnızca demo/test hesaplarıdır; README'ye Faz 8'de taşınacak.

JDK 24 ile çalışırken görülen `sun.misc.Unsafe` / `--enable-native-access` **WARNING** satırları
Maven, JavaFX ve sqlite-jdbc kütüphanelerinden gelir; zararsızdır. JDK 21'i bozmamak için
bastırma bayrağı eklenmedi.

## 13. Teslim kontrol listesi (yönerge 7–8)

- [x] GitHub deposu (https://github.com/Suylakan/Yazilim-Mimarisi); ekip üyelerinin katkıları commit geçmişinde ve PR'larda görünür
- [x] README: amaç, roller ve özellikler, teknolojiler, mimari ve arayüz, DB kurulumu, kurulum/çalıştırma, testler, UML (+ PDF), ekip üyeleri + GitHub linkleri, demo hesaplar
- [x] Kullanıcı rolleri ve yetkiler — README "Roller ve Temel Özellikler" + Use-Case diyagramı; yetki matrisi `ServiceAuthorizationTest`
- [x] Use-Case, ER, Veritabanı, Sequence, Class (≥2 abstract class) diyagramları — `docs/uml/*.png`, `class-diagram.md` + PDF, tümü `uml-diyagramlari.pdf`
- [x] Desen açıklamaları (amaç, sınıflar, ilişkiler, §5.5 doğrulaması) — `docs/design-patterns.md`
- [ ] Sunum: uygulama çalıştırılarak arayüz, işlevler, kod yapısı, DB ilişkileri, desenler anlatılır;
      her ekip üyesi projenin tamamına hâkim olmalı

## 14. Ekip (3 kişi)

| Üye (README'deki ad) | GitHub | Rol |
|---|---|---|
| Harun Berke Öztürk | [Suylakan](https://github.com/Suylakan) | Depo sahibi |
| Enes Karaküp | [AgileFaith07](https://github.com/AgileFaith07) | Collaborator |
| Muhammed İsmail Darı | [muhammed-ismail-dari](https://github.com/muhammed-ismail-dari) | Collaborator |

### Görev dağılımı (eşit iş yükü)

| Üye | Fazlar (kod + o fazın testleri) | Sunumda sahiplendiği desen / puan maddeleri | Faz 8 dokümanı |
|---|---|---|---|
| **Suylakan** | Faz 0–2 ✅ (altyapı, veritabanı, giriş, rol bazlı ana ekran) + Faz 7 (test koordinasyonu, son entegrasyon) | Singleton (5), Factory / Abstract Factory (10), Template Method (5), Abstract class `User` + `AbstractDao` (5) = **25** | Class diagram, README |
| **Enes Karaküp** | Faz 3 (bina/oda + öğrenci CRUD, arama) + Faz 4 (yerleştirme, oda değişikliği, kapasite + tek aktif yerleşim kuralları, doluluk) | Strategy (5), CRUD (10), veritabanı işlemleri (5), iş kuralları = **20+** | ER diagram, Use-Case diagram |
| **Muhammed İsmail Darı** | Faz 5 (izin talepleri: öğrenci talebi, personel onay/red, izinli öğrenciler) + Faz 6 (öğrenci profil + oda arkadaşı ekranları, yetki sınırları) | State (10), Observer (10), abstract `LeaveRequestState` = **20+** | Sequence diagram (izin onayı), `docs/design-patterns.md` |

Dengeleme mantığı: Suylakan'ın Faz 0–2'si tamamlandığı için kalan işte en hafif payı (Faz 7 +
iki doküman) alır; Enes ve Muhammed kalan dört kod fazını ikişer ikişer paylaşır. Puan değeri
olarak her kişi ~20–25 puanlık maddeyi sahiplenir. Arayüz (10) ve UML (5) herkesin ortak işidir.

**Sıra ve bağımlılıklar:**
- Faz 3 (Enes) ve Faz 5 (Muhammed) **paralel** başlayabilir: izin talepleri yalnızca Faz 2'de
  hazır olan öğrenci/oturum altyapısına dayanır.
- Faz 4, Faz 3'ün oda/öğrenci DAO'larına; Faz 6'nın "Odam / oda arkadaşlarım" ekranı Faz 4'ün
  yerleştirme verisine bağlıdır.
- Her üye ekranını yalnızca kendi rol menüsündeki yer tutucuyu değiştirerek ekler
  (`StaffMenu` / `StudentMenu`); aynı dosyaya iki kişi aynı anda dokunuyorsa önceden konuşulur.

**Çalışma kuralları:**
- Yönerge: katkılar **GitHub'da takip edilebilir** olmalı → herkes kendi hesabından commit atar.
- Öneri: her faz ayrı dalda (ör. `faz-3-oda-ogrenci`) geliştirilir ve PR ile `main`'e alınır;
  PR'ı başka bir üye inceler. Böylece herkes diğerlerinin kodunu da görmüş olur.
- Sunumda her üyeye projenin tamamından soru sorulabilir: herkes kendi desenlerini ayrıntılı,
  diğerlerinkini "amaç + sınıflar" düzeyinde anlatabilmeli.
- README'de her üyenin adı ve GitHub profil linki zorunlu.
- Ekip, görev dağılımı ve yol haritası **README.md'de de** yer alır. Bunlardan biri ya da bir
  fazın durumu değişirse CLAUDE.md (§10, §14) ve README.md aynı commit'te güncellenir.
