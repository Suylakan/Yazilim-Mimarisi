# Tasarım Desenleri ve Soyut Sınıf Dokümantasyonu — PRJ-2 Yurt Yönetim Sistemi

Bu doküman, **Kırklareli Üniversitesi Mühendislik Fakültesi Yazılım Mühendisliği Bölümü — Yazılım Mimarisi ve Tasarımı** dersi kapsamında geliştirilen **PRJ-2 Yurt Yönetim Sistemi** uygulamasında kullanılan tasarım desenlerini ve soyut sınıfları (`abstract class`) yönergenin 5.2, 5.3, 5.4 ve 5.5 maddeleri doğrultusunda açıklamaktadır.

Uygulama katmanlı mimariyle geliştirilmiştir:
`ui (JavaFX) → service (İş Kuralları) → dao (JDBC) → SQLite`

---

## 1. Tasarım Desenleri Özeti

Projede toplam **6 farklı tasarım deseni** uygulanmıştır:

| # | Tasarım Deseni | Kategori | Yönerge Kapsamı | Projedeki Temel Sınıflar |
|---|---|---|---|---|
| 1 | **Singleton** | Yaratımsal | Zorunlu | `config/DatabaseManager`, `session/SessionManager` |
| 2 | **Factory / Abstract Factory** | Yaratımsal | Zorunlu | `factory/UserFactory`, `ui/factory/RoleViewFactory` ve alt sınıfları |
| 3 | **Observer** | Davranışsal | Zorunlu | `event/LeaveRequestObserver`, `LeaveRequestEvent`, `LeaveRequestEventPublisher` |
| 4 | **State** | Davranışsal | Zorunlu | `model/LeaveRequest`, `model/state/LeaveRequestState` ve 4 somut durum |
| 5 | **Strategy** | Davranışsal | Ek Desen 1 (Ekip Seçimi) | `service/search/SearchStrategy`, `StudentSearchStrategy`, `RoomSearchStrategy` |
| 6 | **Template Method** | Davranışsal | Ek Desen 2 (Ekip Seçimi) | `dao/AbstractDao<T>` ve 7 somut DAO sınıfı |

> **Yönerge 5.2 Notu:** Projede hem **Factory** (`UserFactory`) hem de **Abstract Factory** (`RoleViewFactory`) birlikte uygulanmıştır. Yönerge gereği bu iki desen zorunlu *Factory / Abstract Factory* maddesi bakımından **tek gereksinim** sayılır; ek 2 desen gereksinimi birbirinden ve zorunlu desenlerden tamamen farklı olan **Strategy** ve **Template Method** desenleriyle karşılanmıştır.

---

## 2. Tasarım Desenlerinin Ayrıntılı İncelemesi

### 2.1 Singleton Deseni

#### Amaç ve Çözdüğü Problem
Uygulama yaşam döngüsü boyunca yalnızca tek bir örnek üzerinden yönetilmesi gereken iki ortak bileşen vardır: veritabanı yapılandırması/bağlantı fabrikası (`DatabaseManager`) ve aktif kullanıcı oturumu (`SessionManager`). Bu bileşenlere tüm ekran ve servislerin tutarlı biçimde tek noktadan erişmesi gerekir.

#### Desen Kullanılmasaydı Ortaya Çıkacak Tasarım Sorunu
- Her DAO veya ekran kendi `DatabaseManager` örneğini oluşturabilseydi, şema ilk kurulumu (`SchemaInitializer`) birden fazla kez tetiklenebilir, bazı bağlantılarda SQLite'ta varsayılan olarak kapalı gelen yabancı anahtar denetimi (`PRAGMA foreign_keys = ON`) unutulabilir ve farklı dosya yollarına bağlanan tutarsız bileşenler ortaya çıkabilirdi.
- Oturum bilgisi ekranlar arasında parametre olarak taşınsaydı, bir ekranda unutulabilir, çıkış (`logout`) sonrası eski kullanıcı referansları kalabilir ve rol bazlı yetkilendirme (`requireRole`) tutarsızlaşabilirdi.

#### Projedeki Sınıflar ve Roller
- `tr.edu.klu.yurt.config.DatabaseManager` (`final`, `private` kurucu, `public static synchronized getInstance()`): Veritabanı dosya yolunu (`AppConfig`), `SQLiteConfig` ayarlarını (`enforceForeignKeys(true)`, `busyTimeout = 5000 ms`) ve tek seferlik şema kurulumunu (`initialize()`) yönetir. Ayrıca `ConnectionProvider` arayüzünü uygular; böylece birim testleri `TestDatabase` aracılığıyla gerçek veritabanına dokunmadan çalışır.
- `tr.edu.klu.yurt.session.SessionManager` (`final`, `private` kurucu, `public static synchronized getInstance()`): Oturumdaki `User` nesnesini tutar; `login`, `logout`, `getCurrentUser`, `requireUser` ve servis katmanında rol denetimi yapan `requireRole(Role)` metotlarını sunar.

#### Sınıflar Arası İlişkiler

```mermaid
classDiagram
    class ConnectionProvider {
        <<interface>>
        +getConnection() Connection
        +inTransaction(SqlWork) R
    }
    class DatabaseManager {
        -static DatabaseManager instance
        -Path databasePath
        -boolean initialized
        -DatabaseManager(Path)
        +static getInstance() DatabaseManager
        +initialize()
        +getConnection() Connection
    }
    class SessionManager {
        -static SessionManager instance
        -User currentUser
        -SessionManager()
        +static getInstance() SessionManager
        +login(User)
        +logout()
        +requireUser() User
        +requireRole(Role) User
    }
    ConnectionProvider <|.. DatabaseManager
```

#### Doğru Uygulama Doğrulaması (5.5)
Her iki sınıfta da kurucu `private` olarak gizlenmiştir ve dışarıdan `new` ile yeni örnek üretilmesi derleme zamanında engellenir. `getInstance()` eşzamanlı çağrılara karşı `synchronized` korumalıdır; `DatabaseManager`'ın `ConnectionProvider` arayüzü arkasına alınması ise Singleton'ın test edilebilirliği bozmasını önler.

---

### 2.2 Factory ve Abstract Factory Desenleri

#### Amaç ve Çözdüğü Problem
Sistemde iki farklı kullanıcı rolü (`STUDENT`, `STAFF`) vardır ve her rol:
1. Veri erişim katmanında farklı bir somut model sınıfına (`Student` / `Staff`) dönüştürülmelidir (**Factory**),
2. Arayüz katmanında birbiriyle uyumlu kendi ekran ailesine (`HomePage` + `RoleMenu`) sahip olmalıdır (**Abstract Factory**).

#### Desen Kullanılmasaydı Ortaya Çıkacak Tasarım Sorunu
- `if (role == Role.STUDENT) ... else if (role == Role.STAFF) ...` dallanmaları DAO, servis ve arayüz denetleyicilerine dağılırdı.
- `MainShellController` hem öğrenci hem personel ekranlarını doğrudan bilmek zorunda kalır; yanlış bir eşleşmede bir öğrencinin ana sayfasına personel menüsü takılması gibi tutarsız ürün ailesi hataları oluşabilirdi.

#### Projedeki Sınıflar ve Roller

**Factory (Parametreli Fabrika Metodu):**
- `tr.edu.klu.yurt.factory.UserData`: Veritabanından okunan ham kullanıcı satırını taşıyan `record`.
- `tr.edu.klu.yurt.factory.UserFactory`: `Role → Function<UserData, User>` eşlemesini `EnumMap` içinde tutar. `UserDao.mapRow(ResultSet)` bu fabrikayı çağırarak soyut `User` türünde doğru alt sınıfı (`Student` veya `Staff`) üretir.

**Abstract Factory (Rol Bazlı Arayüz Ailesi):**
- **Soyut Fabrika:** `tr.edu.klu.yurt.ui.factory.RoleViewFactory` (`createHomePage(User)`, `createMenu(User)`)
- **Soyut Ürünler:** `tr.edu.klu.yurt.ui.factory.HomePage`, `tr.edu.klu.yurt.ui.factory.RoleMenu` (ve `NavigationItem`)
- **Somut Fabrikalar:** `StudentViewFactory`, `StaffViewFactory`
- **Somut Ürünler:**
  - Öğrenci ailesi: `ui/student/StudentHomePage`, `ui/student/StudentMenu`
  - Personel ailesi: `ui/staff/StaffHomePage`, `ui/staff/StaffMenu`
- **Fabrika Seçici ve İstemci:** `ui/factory/RoleViewFactories.forRole(Role)` (`EnumMap` kaydı) ve istemci `ui/shell/MainShellController`.

#### Sınıflar Arası İlişkiler

```mermaid
classDiagram
    class UserFactory {
        -static Map~Role, Function~ CREATORS
        +static create(UserData) User
    }
    class User {
        <<abstract>>
    }
    UserFactory ..> User : üretir
    User <|-- Student
    User <|-- Staff

    class RoleViewFactory {
        <<interface>>
        +createHomePage(User) HomePage
        +createMenu(User) RoleMenu
    }
    class StudentViewFactory
    class StaffViewFactory
    class HomePage {
        <<interface>>
    }
    class RoleMenu {
        <<interface>>
    }
    class MainShellController

    RoleViewFactory <|.. StudentViewFactory
    RoleViewFactory <|.. StaffViewFactory
    MainShellController --> RoleViewFactory
    MainShellController --> HomePage
    MainShellController --> RoleMenu
    StudentViewFactory ..> StudentHomePage
    StudentViewFactory ..> StudentMenu
    StaffViewFactory ..> StaffHomePage
    StaffViewFactory ..> StaffMenu
    HomePage <|.. StudentHomePage
    HomePage <|.. StaffHomePage
    RoleMenu <|.. StudentMenu
    RoleMenu <|.. StaffMenu
```

#### Doğru Uygulama Doğrulaması (5.5)
Ne `UserFactory`'de ne `RoleViewFactories`'de ne de `MainShellController`'da `if (role == ...)` veya `switch (role)` bulunur. Eşlemeler `EnumMap` ile yapılır; `MainShellController` yalnızca soyut `RoleViewFactory`, `HomePage` ve `RoleMenu` arayüzleriyle çalışır. Ayrıca her somut fabrika yanlış rol türündeki bir `User` verildiğinde `IllegalArgumentException` fırlatarak ürün ailesi bütünlüğünü garanti eder (`RoleViewFactoryTest` ile doğrulanmıştır).

---

### 2.3 Observer Deseni

#### Amaç ve Çözdüğü Problem
Bir izin talebi oluşturulduğunda, onaylandığında, reddedildiğinde veya öğrenci tarafından iptal edildiğinde birden fazla ekranın (öğrencinin kendi talep listesi ve sayaçları, personelin *"Bekleyen Talepler (N)"* sekme/kart sayacı ve tabloları, tarih aralığındaki izinli öğrenci listesi) güncel kalması gerekir.

#### Desen Kullanılmasaydı Ortaya Çıkacak Tasarım Sorunu
`LeaveRequestService` veya bir ekran, diğer ekranların somut sınıflarına doğrudan referans tutup `refresh()` metotlarını çağırmak zorunda kalırdı. Bu durum hem `service → ui` yönünde katmanlı mimari ihlali yaratır hem de yeni bir bildirim bileşeni eklendiğinde servis sınıfının değiştirilmesini gerektirirdi.

#### Projedeki Sınıflar ve Roller
- **Olay (Event):** `tr.edu.klu.yurt.event.LeaveRequestEvent` (`record`: `Type` = `CREATED`, `APPROVED`, `REJECTED`, `CANCELLED` + güncel `LeaveRequest`).
- **Gözlemci Arayüzü (Observer):** `tr.edu.klu.yurt.event.LeaveRequestObserver` (`void onLeaveRequestEvent(LeaveRequestEvent event)`).
- **Konu / Yayıncı (Subject):** `tr.edu.klu.yurt.event.LeaveRequestEventPublisher` — `subscribe`, `unsubscribe`, `publish` metotları; `CopyOnWriteArrayList` ile güvenli yineleme; bir gözlemcinin hatası diğerlerini durdurmaz. Uygulamada paylaşılan `shared()` örneği, testlerde yalıtılmış `new LeaveRequestEventPublisher()` kullanılır.
- **Somut Gözlemciler:**
  - `ui/student/MyLeaveRequestsView`: Yalnızca oturumdaki öğrencinin kendi talebine ait olaylarda tabloyu ve sayaçları yeniler.
  - `ui/staff/LeaveRequestsView`: Tüm olaylarda bekleyen talep sayacını, sekme başlığını ve tabloları yeniler.
  - `ui/staff/OnLeaveStudentsView`: `APPROVED` olayında seçili tarih aralığındaki izinli öğrenci listesini yeniler.
  - `ui/common/LeaveCountBadge` (Aşama 7): Menüdeki "İzin Talepleri" (personel) ve "İzin Taleplerim" (öğrenci) düğmelerinde bekleyen talep sayısını gösteren rozet. Ekranlardan bağımsızdır ve oturum boyunca yaşar: hangi ekranda karar verilirse verilsin, olayı yayıncıdan alır ve sayısını yeniden okur. `MenuBadge` arayüzüyle `NavigationItem`'a takılır; `MainShellController` ana ekran açılınca `activate()`, menü geçişlerinde `refresh()`, çıkışta `dispose()` çağırır.

İzin ekranları kendi işlemlerinden (talep oluşturma/iptal, onay/red) sonra tabloyu doğrudan yenilemez; servisin yayınladığı olayla yenilenir. Böylece işlemi yapan ekran, menü sayacı ve diğer gözlemciler aynı yoldan, birbirini tanımadan güncellenir.

#### Sınıflar Arası İlişkiler

```mermaid
classDiagram
    class LeaveRequestService
    class LeaveRequestEventPublisher {
        -CopyOnWriteArrayList~LeaveRequestObserver~ observers
        +subscribe(LeaveRequestObserver)
        +unsubscribe(LeaveRequestObserver)
        +publish(LeaveRequestEvent)
    }
    class LeaveRequestObserver {
        <<interface>>
        +onLeaveRequestEvent(LeaveRequestEvent)
    }
    class LeaveRequestEvent {
        <<record>>
        +Type type
        +LeaveRequest request
    }

    LeaveRequestService --> LeaveRequestEventPublisher : COMMIT sonrası yayınlar
    LeaveRequestEventPublisher o-- LeaveRequestObserver
    LeaveRequestEventPublisher ..> LeaveRequestEvent
    LeaveRequestObserver <|.. MyLeaveRequestsView
    LeaveRequestObserver <|.. LeaveRequestsView
    LeaveRequestObserver <|.. OnLeaveStudentsView
    LeaveRequestObserver <|.. LeaveCountBadge
    MenuBadge <|.. LeaveCountBadge
    MainShellController --> MenuBadge : activate / refresh / dispose
```

#### Doğru Uygulama Doğrulaması (5.5)
JavaFX'in hazır property dinleyicileri yerine kendi açık `LeaveRequestObserver` / `LeaveRequestEventPublisher` bileşenlerimiz tanımlanmıştır. Olaylar **yalnızca SQLite transaction'ı commit edildikten sonra** yayınlanır (geri alınan işlemlerde sahte bildirim gitmez). Her ekran `sceneProperty` dinleyicisiyle sahneye eklendiğinde `subscribe`, ekrandan ayrıldığında `unsubscribe` olarak bellek sızıntısını önler. Çıkışta `MainShellController.releaseResources()` açık sayfayı içerik alanından ayırır ve rozetleri `dispose()` eder; böylece oturum kapandıktan sonra paylaşılan yayıncıda gözlemci kalmaz (`LeaveRequestEventPublisherTest`, `LeaveRequestServiceTest`, `LeaveCountBadgeTest` ve `UiSmokeTest` ile doğrulanmıştır).

---

### 2.4 State Deseni

#### Amaç ve Çözdüğü Problem
Bir izin talebinin (`LeaveRequest`) yaşam döngüsünde dört durum vardır: **Beklemede (`PENDING`)**, **Onaylandı (`APPROVED`)**, **Reddedildi (`REJECTED`)** ve **İptal Edildi (`CANCELLED`)**. Yalnızca *Beklemede* olan bir talep personel tarafından onaylanabilir/reddedilebilir veya öğrenci tarafından iptal edilebilir; nihai duruma geçen bir talep üzerinde tekrar işlem yapılamaz.

#### Desen Kullanılmasaydı Ortaya Çıkacak Tasarım Sorunu
`approve()`, `reject()`, `cancel()` ve arayüz buton denetimlerinde `if (status == PENDING) ... else if (status == APPROVED) ...` blokları koda dağılırdı. Yeni bir durum (ör. `CANCELLED`) eklendiğinde tüm servis ve model metotları tek tek değiştirilmek zorunda kalır, geçersiz durum geçişlerinin gözden kaçma riski artardı.

#### Projedeki Sınıflar ve Roller
- **Bağlam (Context):** `tr.edu.klu.yurt.model.LeaveRequest` — mevcut durumu `LeaveRequestState` referansında tutar; `approve(...)`, `reject(...)`, `cancel(...)` çağrılarını doğrudan durum nesnesine devreder.
- **Soyut Durum (Abstract State):** `tr.edu.klu.yurt.model.state.LeaveRequestState` (`abstract class`) — nihai durumlar için ortak reddetme davranışını (`alreadyDecided` → `ValidationException`), `getDisplayName()`, `isFinal()`, not temizleme (`normalizeNote`) ve kurucusu `private` olan `Transition` kaydını tanımlar.
- **Somut Durumlar:**
  - `PendingState`: `isFinal() = false`; geçerli `approve` → `ApprovedState`, `reject` → `RejectedState` ve `cancel` → `CancelledState` geçişlerini gerçekleştirir.
  - `ApprovedState`, `RejectedState`, `CancelledState`: `isFinal() = true`; geçiş metotlarını ezmez, dolayısıyla herhangi bir ikinci karar denemesi soyut üst sınıftaki ortak davranışla `ValidationException` fırlatarak engellenir.
- **Veritabanı Eşlemesi:** `tr.edu.klu.yurt.model.LeaveStatus` enum'u her sabitte Türkçe etiketi ve `Supplier<LeaveRequestState>` üreticisini taşır (`PENDING("Beklemede", PendingState::new)` vb.); DAO veritabanından okurken `LeaveStatus.fromCode(code).toState()` çağırır.

#### Sınıflar Arası İlişkiler

```mermaid
classDiagram
    class LeaveRequest {
        -LeaveRequestState state
        +approve(staffId, note, at)
        +reject(staffId, note, at)
        +cancel(at)
        +applyTransition(Transition)
    }
    class LeaveRequestState {
        <<abstract>>
        +status()* LeaveStatus
        +isFinal() boolean
        +approve(ctx, staffId, note, at)
        +reject(ctx, staffId, note, at)
        +cancel(ctx, at)
        +getDisplayName() String
    }
    class PendingState
    class ApprovedState
    class RejectedState
    class CancelledState

    LeaveRequest --> LeaveRequestState : devreder
    LeaveRequestState <|-- PendingState
    LeaveRequestState <|-- ApprovedState
    LeaveRequestState <|-- RejectedState
    LeaveRequestState <|-- CancelledState
```

#### Doğru Uygulama Doğrulaması (5.5)
Durum geçişlerinde tek bir `if/switch` yoktur; davranış tamamen polimorfik olarak durum alt sınıflarına aittir. Veritabanındaki durum metninden durum nesnesi üretimi dahi `LeaveStatus` enum üreticisiyle `switch` olmadan yapılır. Ayrıca `LeaveRequestState.Transition` kurucusu `private` olduğundan, servis veya arayüz katmanı `LeaveRequest` durumunu doğrudan değiştiremez — durum değişikliği yalnızca `LeaveRequestState` alt sınıflarından geçebilir (`LeaveRequestStateTest` içinde 10 birim testiyle doğrulanmıştır).

---

### 2.5 Strategy Deseni *(Ek Desen 1)*

#### Amaç ve Çözdüğü Problem
Yurt personeli öğrencileri **ad**, **soyad**, **öğrenci numarası** veya **oda numarası** kriterlerine göre; odaları ise **oda numarası** veya **bina adı** kriterlerine göre arayabilmelidir (PRJ-2 B.3, B.6). Arama kriteri çalışma zamanında kullanıcı seçimine göre değişir.

#### Desen Kullanılmasaydı Ortaya Çıkacak Tasarım Sorunu
`StudentService.searchStudents` ve `RoomService.searchRooms` metotları içinde uzun `if-else` / `switch` blokları oluşur; yeni bir arama kriteri (ör. telefon veya bina adresi) eklemek için mevcut servis metotları değiştirilmek zorunda kalır (Açık/Kapalı Prensibi — OCP ihlali) ve her kriterin bağımsız birim testi zorlaşırdı.

#### Projedeki Sınıflar ve Roller
- **Genel Strateji Arayüzü:** `tr.edu.klu.yurt.service.search.SearchStrategy<T>` (`getDisplayName()`, `matches(T, String)`, varsayılan `search(List<T>, String)` ve Türkçe `tr-TR` normalizasyon yardımcıları).
- **Öğrenci Arama Stratejileri:** `StudentSearchStrategy` (`extends SearchStrategy<StudentOverview>`) →
  - `StudentFirstNameSearchStrategy`
  - `StudentLastNameSearchStrategy`
  - `StudentNumberSearchStrategy`
  - `StudentRoomNumberSearchStrategy`
- **Oda Arama Stratejileri:** `RoomSearchStrategy` (`extends SearchStrategy<Room>`) →
  - `RoomNumberSearchStrategy`
  - `RoomBuildingSearchStrategy`
- **Bağlamlar (Context):** `StudentService.searchStudents(StudentSearchStrategy, String)` ve `RoomService.searchRooms(RoomSearchStrategy, String)`.

#### Sınıflar Arası İlişkiler

```mermaid
classDiagram
    class SearchStrategy~T~ {
        <<interface>>
        +getDisplayName() String
        +matches(T, String) boolean
        +search(List~T~, String) List~T~
    }
    class StudentSearchStrategy {
        <<interface>>
    }
    class RoomSearchStrategy {
        <<interface>>
    }
    SearchStrategy <|-- StudentSearchStrategy
    SearchStrategy <|-- RoomSearchStrategy
    StudentSearchStrategy <|.. StudentFirstNameSearchStrategy
    StudentSearchStrategy <|.. StudentLastNameSearchStrategy
    StudentSearchStrategy <|.. StudentNumberSearchStrategy
    StudentSearchStrategy <|.. StudentRoomNumberSearchStrategy
    RoomSearchStrategy <|.. RoomNumberSearchStrategy
    RoomSearchStrategy <|.. RoomBuildingSearchStrategy
    StudentService --> StudentSearchStrategy
    RoomService --> RoomSearchStrategy
```

#### Doğru Uygulama Doğrulaması (5.5)
Arayüzdeki `ComboBox` doğrudan strateji nesnelerini taşır (`availableSearchStrategies()`); seçilen nesne doğrudan servis metoduna iletilir ve `strategy.search(...)` çağrılır. Kriter seçimi için ne servis katmanında ne arayüzde `if-else` veya `switch` vardır.

---

### 2.6 Template Method Deseni *(Ek Desen 2)*

#### Amaç ve Çözdüğü Problem
Projede 7 farklı veri erişim sınıfı (DAO) saf JDBC ile SQLite'a erişmektedir. Her DAO'da bağlantı alma, `PreparedStatement` hazırlama, parametre bağlama (`LocalDate`, `Enum`), `ResultSet` dolaşma, kaynak kapatma ve `SQLException`'ı `DataAccessException`'a sarma adımları aynı algoritma iskeletini izler; yalnızca tablo adı, SQL sorgusu ve satır → model eşlemesi değişir.

#### Desen Kullanılmasaydı Ortaya Çıkacak Tasarım Sorunu
Her DAO sınıfında onlarca satır tekrar eden `try-with-resources` / `PreparedStatement` / `catch (SQLException)` kodu yazılırdı. Bir DAO'da kaynak kapatma, `LocalDate` biçimlendirme veya hata sarma unutulabilir; ortak bir değişiklik tüm DAO'ları tek tek düzenlemeyi gerektirirdi.

#### Projedeki Sınıflar ve Roller
- **Soyut Şablon Sınıfı:** `tr.edu.klu.yurt.dao.AbstractDao<T>` (`abstract class`):
  - **`final` şablon metotlar (değişmeyen iskelet):** `findById`, `findAll`, `deleteById`, `count`, `query`, `queryList`, `queryOne`, `executeUpdate`, `executeInsert`, `withConnection`.
  - **Soyut adımlar (alt sınıfların doldurması zorunlu):** `tableName()`, `selectSql()`, `mapRow(ResultSet)`.
  - **Kanca metotlar (hook — varsayılanı olan isteğe bağlı adımlar):** `idColumn()`, `selectIdColumn()`, `orderByClause()`.
- **Somut Alt Sınıflar (7 DAO):** `UserDao`, `BuildingDao`, `RoomDao`, `StudentDao`, `PlacementDao`, `LeaveRequestDao`, `StudentPortalDao`.

#### Sınıflar Arası İlişkiler

```mermaid
classDiagram
    class AbstractDao~T~ {
        <<abstract>>
        #ConnectionProvider connections
        +final findById(long) Optional~T~
        +final findAll() List~T~
        +final deleteById(long) boolean
        +final count() long
        #tableName()* String
        #selectSql()* String
        #mapRow(ResultSet)* T
        #idColumn() String
        #selectIdColumn() String
        #orderByClause() String
    }
    AbstractDao <|-- UserDao
    AbstractDao <|-- BuildingDao
    AbstractDao <|-- RoomDao
    AbstractDao <|-- StudentDao
    AbstractDao <|-- PlacementDao
    AbstractDao <|-- LeaveRequestDao
    AbstractDao <|-- StudentPortalDao
```

#### Doğru Uygulama Doğrulaması (5.5)
Algoritmanın iskeleti `AbstractDao<T>` içindeki `final` metotlarda sabitlenmiştir; alt sınıflar bu akışı bozamaz, yalnızca tabloya özgü soyut adımları ve kancaları uygular. Tüm DAO sınıfları bu tek şablondan türeyerek projede sıfır ham JDBC tekrarı sağlar.

---

## 3. Abstract Class Gereksinimi (Yönerge 5.3)

Yönerge en az **2 farklı soyut sınıf** ve her birinin en az bir somut alt sınıf tarafından genişletilmesini şart koşmaktadır. Projede bu gereksinimi fazlasıyla karşılayan **4 anlamlı soyut sınıf** bulunmaktadır:

| # | Soyut Sınıf (`abstract class`) | Somut Alt Sınıflar | Ortak Özellik / Davranış ve Neden Abstract Class? |
|---|---|---|---|
| 1 | `model/User` | `Student`, `Staff` | Tüm kullanıcıların ortak değişmez alanları (`id`, `username`, `email`, `firstName`, `lastName`, `phone`), ortak `getFullName()` / `getDisplayName()` metotları ve alt sınıfların tanımladığı `abstract getRole()`. Doğrudan `new User(...)` engellenir; ortak durum (field) tuttuğu için `interface` yerine `abstract class` seçilmiştir. |
| 2 | `dao/AbstractDao<T>` | `UserDao`, `BuildingDao`, `RoomDao`, `StudentDao`, `PlacementDao`, `LeaveRequestDao`, `StudentPortalDao` | Ortak `ConnectionProvider` alanı, `final` JDBC şablon metotları (Template Method), soyut tablo/eşleme adımları ve kanca metotlar. `final` şablon akışı ve korumalı `connections` alanı yalnızca `abstract class` ile sağlanır. |
| 3 | `model/state/LeaveRequestState` | `PendingState`, `ApprovedState`, `RejectedState`, `CancelledState` | Nihai durumlar için ortak geçiş reddetme davranışı (`approve`/`reject`/`cancel` → `ValidationException`), ortak `getDisplayName()`, `isFinal()`, `normalizeNote()` ve `protected final transition(...)` üreticisi. Ortak varsayılan hata mantığını ve korumalı geçiş üretimini paylaşmak için `abstract class` seçilmiştir. |
| 4 | `exception/AppException` | `ValidationException`, `AuthenticationException`, `AccessDeniedException`, `DataAccessException` | Kullanıcıya gösterilebilir Türkçe hata mesajlarının ortak çalışma zamanı istisna atası (`extends RuntimeException`). Arayüz katmanı tek `catch (AppException e)` bloğuyla tüm beklenen iş/yetki hatalarını kullanıcıya güvenli biçimde sunar. |

---

## 4. Desenlerin Birlikte Çalışması (Uçtan Uca İş Akışı)

Projede tasarım desenleri birbirinden kopuk örnekler değil, aynı iş akışı içinde birlikte çalışan mimari parçalardır. Örneğin **personelin bir izin talebini onaylaması** akışında dört desen sırayla devreye girer:

1. **Singleton (`SessionManager`):** `LeaveRequestService.approveRequest`, işlemi yalnızca `Role.STAFF` rolündeki oturum sahibine açar.
2. **Template Method (`AbstractDao` → `LeaveRequestDao`):** `connections.inTransaction(...)` içinde talep `findById` şablon metoduyla okunur ve `LeaveStatus.fromCode(...).toState()` ile `PendingState` durumunda nesneleştirilir.
3. **State (`LeaveRequest` → `PendingState` → `ApprovedState`):** Durum geçişi polimorfik olarak yürütülür; talep daha önce sonuçlanmışsa nihai durum `ValidationException` fırlatır, transaction geri alınır (`ROLLBACK`) ve olay yayınlanmaz. Geçiş başarılıysa `updateDecision` (`WHERE status = 'PENDING'`) ile veritabanı güncellenip `COMMIT` edilir.
4. **Observer (`LeaveRequestEventPublisher` → menü sayacı + 3 ekran):** Yalnızca commit başarılı olduktan sonra `LeaveRequestEvent(APPROVED, updated)` yayınlanır; kayıtlı gözlemciler — menüdeki bekleyen talep sayacı (`LeaveCountBadge`) ve ekranlar (`LeaveRequestsView`, `OnLeaveStudentsView`, `MyLeaveRequestsView`, `Platform.runLater(...)` ile) — otomatik güncellenir.

Bu akışın ayrıntılı nesne etkileşimleri [Sequence Diyagramı](uml/sequence-diagram.png) üzerinde gösterilmiştir.
