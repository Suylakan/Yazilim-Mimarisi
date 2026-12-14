# Class Diyagramı — Yurt Yönetim Sistemi

Bu doküman projenin sınıf yapısını **koddaki gerçek sınıf, alan ve metot adlarıyla** gösterir.
Diyagramlar [Mermaid](https://mermaid.js.org/syntax/classDiagram.html) ile yazılmıştır; GitHub bu
dosyayı açınca diyagramları otomatik çizer. Yönergenin istediği **en az iki abstract class ve ilgili
sınıflar** ilk diyagramdadır; sonraki diyagramlar her tasarım desenini ayrıntılı gösterir.

**Gösterim:** `<<abstract>>` / `<<interface>>` sınıf türü · `*` ile biten metot abstract ·
`$` ile biten üye static · `+` public, `-` private, `#` protected, `~` paket ·
`<|--` kalıtım · `<|..` arayüz gerçekleştirme · `*--` bileşim (composition) ·
`o--` toplama (aggregation) · `-->` ilişki · `..>` bağımlılık / oluşturma.

---

## 1. Genel bakış: abstract sınıflar ve alt sınıfları

Projede dört abstract sınıf vardır. `User`, `AbstractDao` ve `LeaveRequestState` iş mantığının
merkezindedir; `AppException` kullanıcıya gösterilebilir Türkçe hataların ortak atasıdır.

```mermaid
classDiagram
    direction TB

    class User {
        <<abstract>>
        -long id
        -String username
        -String email
        -String firstName
        -String lastName
        -String phone
        +getRole()* Role
        +getFullName() String
        +getDisplayName() String
    }
    class Student {
        -String studentNo
        -String address
        +getRole() Role
        +getStudentNo() String
    }
    class Staff {
        -String title
        +getRole() Role
        +getTitle() String
    }
    User <|-- Student
    User <|-- Staff

    class AbstractDao~T~ {
        <<abstract>>
        #ConnectionProvider connections
        #tableName()* String
        #selectSql()* String
        #mapRow(ResultSet rs)* T
        +findById(long id) Optional~T~
        +findAll() List~T~
        +deleteById(long id) boolean
        +count() long
    }
    AbstractDao <|-- UserDao
    AbstractDao <|-- BuildingDao
    AbstractDao <|-- RoomDao
    AbstractDao <|-- StudentDao
    AbstractDao <|-- PlacementDao
    AbstractDao <|-- LeaveRequestDao
    AbstractDao <|-- StudentPortalDao

    class LeaveRequestState {
        <<abstract>>
        +status()* LeaveStatus
        +getDisplayName() String
        +isFinal() boolean
        +approve(LeaveRequest r, long staffId, String note, LocalDateTime at) void
        +reject(LeaveRequest r, long staffId, String note, LocalDateTime at) void
        +cancel(LeaveRequest r, LocalDateTime at) void
    }
    LeaveRequestState <|-- PendingState
    LeaveRequestState <|-- ApprovedState
    LeaveRequestState <|-- RejectedState
    LeaveRequestState <|-- CancelledState
    LeaveRequest *-- LeaveRequestState : state

    class AppException {
        <<abstract>>
    }
    AppException <|-- ValidationException
    AppException <|-- AuthenticationException
    AppException <|-- AccessDeniedException
    AppException <|-- DataAccessException

    UserDao ..> UserFactory : satırı nesneye çevirir
    UserFactory ..> User : üretir
    LeaveRequestDao ..> LeaveRequest : üretir
    SessionManager --> "0..1" User : currentUser
```

| Abstract sınıf | Ortak özellik / davranış | Somut alt sınıflar |
|---|---|---|
| `model.User` | Kimlik, kullanıcı adı, e-posta, ad-soyad, telefon; `getFullName()`, `getDisplayName()`; her alt sınıf rolünü `getRole()` ile bildirir | `Student`, `Staff` |
| `dao.AbstractDao<T>` | JDBC iskeleti (bağlantı → hazırla → bağla → çalıştır → eşle → kapat → hata sar) `final` metotlarda sabittir — **Template Method** | `UserDao`, `BuildingDao`, `RoomDao`, `StudentDao`, `PlacementDao`, `LeaveRequestDao`, `StudentPortalDao` |
| `model.state.LeaveRequestState` | İzin talebinin durumuna göre değişen davranış; varsayılan olarak her işlem reddedilir — **State** | `PendingState`, `ApprovedState`, `RejectedState`, `CancelledState` |
| `exception.AppException` | Kullanıcıya gösterilebilir Türkçe mesaj taşıyan hataların ortak atası | `ValidationException`, `AuthenticationException`, `AccessDeniedException`, `DataAccessException` |

---

## 2. Kullanıcı modeli, Factory ve Singleton

`UserDao` veritabanı satırını `UserData` olarak `UserFactory`'ye verir; fabrika role göre doğru alt
sınıfı üretir (rol → üretici eşlemesi `EnumMap`, if/switch yok). `DatabaseManager` ve
`SessionManager` uygulama boyunca tek örnekle çalışır (**Singleton**).

```mermaid
classDiagram
    class Role {
        <<enumeration>>
        STUDENT
        STAFF
        +getDisplayName() String
    }
    class UserData {
        <<record>>
        +long id
        +Role role
        +String username
        +String studentNo
        +String title
    }
    class UserFactory {
        -Map CREATORS$
        +create(UserData data)$ User
        -createStudent(UserData d)$ Student
        -createStaff(UserData d)$ Staff
    }
    class User {
        <<abstract>>
        +getRole()* Role
    }
    User <|-- Student
    User <|-- Staff
    UserFactory ..> UserData : girdi
    UserFactory ..> Student : oluşturur
    UserFactory ..> Staff : oluşturur
    UserDao ..> UserFactory : mapRow()
    User ..> Role

    class DatabaseManager {
        <<Singleton>>
        -DatabaseManager instance$
        -Path databasePath
        -DatabaseManager(Path databasePath)
        +getInstance()$ DatabaseManager
        +initialize() void
        +getConnection() Connection
    }
    class ConnectionProvider {
        <<interface>>
        +getConnection()* Connection
        +inTransaction(SqlWork work) R
    }
    ConnectionProvider <|.. DatabaseManager
    DatabaseManager ..> SchemaInitializer : şemayı kurar / yükseltir

    class SessionManager {
        <<Singleton>>
        -SessionManager instance$
        -User currentUser
        -SessionManager()
        +getInstance()$ SessionManager
        +login(User user) void
        +logout() void
        +requireUser() User
        +requireRole(Role role) User
    }
    SessionManager --> "0..1" User : currentUser

    class AuthService {
        +login(String identifier, String password) User
        +logout() void
    }
    AuthService --> UserDao
    AuthService --> PasswordHasher
    AuthService --> SessionManager
```

---

## 3. Template Method: `AbstractDao`

Şablon metotlar (`findById`, `findAll`, `deleteById`, `count`, `query`) `final`'dır ve algoritmanın
iskeletini sabitler. Alt sınıflar yalnızca değişen adımları (`tableName`, `selectSql`, `mapRow`)
ve isterse varsayılanı olan kancaları (`idColumn`, `selectIdColumn`, `orderByClause`) doldurur.

```mermaid
classDiagram
    direction LR
    class AbstractDao~T~ {
        <<abstract>>
        #ConnectionProvider connections
        #tableName()* String
        #selectSql()* String
        #mapRow(ResultSet rs)* T
        #idColumn() String
        #selectIdColumn() String
        #orderByClause() String
        +findById(long id) Optional~T~
        +findAll() List~T~
        +deleteById(long id) boolean
        +count() long
        #query(Connection c, String sql, RowMapper mapper, Object[] params) List
        #executeUpdate(Connection c, String sql, Object[] params) int
        #executeInsert(Connection c, String sql, Object[] params) long
    }
    class RowMapper~R~ {
        <<interface>>
        +map(ResultSet rs)* R
    }
    class ConnectionProvider {
        <<interface>>
        +getConnection()* Connection
        +inTransaction(SqlWork work) R
    }
    AbstractDao o-- ConnectionProvider : connections
    AbstractDao ..> RowMapper : query()

    class UserDao {
        #tableName() String
        #selectSql() String
        #mapRow(ResultSet rs) User
        +findCredentialsByLoginIdentifier(String identifier) List~LoginCredentials~
        +insertStudent(Connection c, Student s, HashedPassword p) long
        +insertStaff(Connection c, Staff s, HashedPassword p) long
    }
    class RoomDao {
        #mapRow(ResultSet rs) Room
        +countActivePlacements(Connection c, long roomId) int
    }
    class PlacementDao {
        #mapRow(ResultSet rs) Placement
        +findActiveByStudentId(Connection c, long studentId) Optional~Placement~
        +insert(Connection c, Placement p) long
        +endPlacement(Connection c, long id, LocalDate endDate) boolean
    }
    class LeaveRequestDao {
        #mapRow(ResultSet rs) LeaveRequest
        +findPendingOldestFirst() List~LeaveRequest~
        +updateDecision(Connection c, LeaveRequest r) boolean
    }
    AbstractDao <|-- UserDao
    AbstractDao <|-- BuildingDao
    AbstractDao <|-- RoomDao
    AbstractDao <|-- StudentDao
    AbstractDao <|-- PlacementDao
    AbstractDao <|-- LeaveRequestDao
    AbstractDao <|-- StudentPortalDao
```

---

## 4. State: izin talebinin yaşam döngüsü

`LeaveRequest` (context) davranışı o anki `LeaveRequestState` nesnesine devreder. Yalnızca
`PendingState` onay/red/iptal işlemlerine izin verir; sonuçlanmış durumlar (`isFinal() = true`)
abstract sınıfın varsayılanıyla her işlemi Türkçe hata vererek reddeder. Veritabanındaki durum
kodu `LeaveStatus` enum'u ile if/switch olmadan durum nesnesine çevrilir.

```mermaid
classDiagram
    class LeaveRequest {
        -long id
        -long studentId
        -LocalDate startDate
        -LocalDate endDate
        -String reason
        -LeaveRequestState state
        -String staffNote
        -LocalDateTime decidedAt
        +approve(long staffId, String note, LocalDateTime at) void
        +reject(long staffId, String note, LocalDateTime at) void
        +cancel(LocalDateTime at) void
        +applyTransition(Transition t) void
        +getStatus() LeaveStatus
        +isPending() boolean
        +isFinal() boolean
    }
    class LeaveRequestState {
        <<abstract>>
        +status()* LeaveStatus
        +getDisplayName() String
        +isFinal() boolean
        +approve(LeaveRequest r, long staffId, String note, LocalDateTime at) void
        +reject(LeaveRequest r, long staffId, String note, LocalDateTime at) void
        +cancel(LeaveRequest r, LocalDateTime at) void
        #alreadyDecided(String action) ValidationException
        #transition(LeaveRequestState next, Long by, String note, LocalDateTime at) Transition
    }
    class PendingState {
        +status() LeaveStatus
        +isFinal() boolean
        +approve(LeaveRequest r, long staffId, String note, LocalDateTime at) void
        +reject(LeaveRequest r, long staffId, String note, LocalDateTime at) void
        +cancel(LeaveRequest r, LocalDateTime at) void
    }
    class ApprovedState {
        +status() LeaveStatus
    }
    class RejectedState {
        +status() LeaveStatus
    }
    class CancelledState {
        +status() LeaveStatus
    }
    class LeaveStatus {
        <<enumeration>>
        PENDING
        APPROVED
        REJECTED
        CANCELLED
        +getDisplayName() String
        +toState() LeaveRequestState
        +fromCode(String code)$ LeaveStatus
    }
    LeaveRequest *-- LeaveRequestState : state
    LeaveRequestState <|-- PendingState
    LeaveRequestState <|-- ApprovedState
    LeaveRequestState <|-- RejectedState
    LeaveRequestState <|-- CancelledState
    PendingState ..> ApprovedState : approve()
    PendingState ..> RejectedState : reject()
    PendingState ..> CancelledState : cancel()
    LeaveStatus ..> LeaveRequestState : toState()
    LeaveRequestDao ..> LeaveStatus : fromCode()
```

---

## 5. Observer: izin talebi olayları

`LeaveRequestService` her yazma işleminden sonra (transaction commit edildikten sonra) olayı
`LeaveRequestEventPublisher`'a yayınlar; servis gözlemcileri tanımaz. Gözlemciler:

- **`LeaveCountBadge`**: Menüdeki "İzin Talepleri" (personel) ve "İzin Taleplerim" (öğrenci) düğmelerinde bekleyen talep sayısını gösterir. Oturum boyunca yaşar; ana ekran açılınca `activate()`, çıkışta `dispose()` ile abone olur ve ayrılır. Ana ekran her menü geçişinde ayrıca `refresh()` çağırır.
- **İzin ekranları**: Ekran sahneye eklenince abone olur, sahneden ayrılınca ayrılır.

```mermaid
classDiagram
    class LeaveRequestObserver {
        <<interface>>
        +onLeaveRequestEvent(LeaveRequestEvent event)* void
    }
    class LeaveRequestEventPublisher {
        -List~LeaveRequestObserver~ observers
        +shared()$ LeaveRequestEventPublisher
        +subscribe(LeaveRequestObserver o) void
        +unsubscribe(LeaveRequestObserver o) void
        +publish(LeaveRequestEvent event) void
    }
    class LeaveRequestEvent {
        <<record>>
        +Type type
        +LeaveRequest request
    }
    class LeaveRequestService {
        +createRequest(LocalDate start, LocalDate end, String reason) LeaveRequest
        +cancelMyRequest(long id) LeaveRequest
        +approveRequest(long id, String note) LeaveRequest
        +rejectRequest(long id, String note) LeaveRequest
        +countPendingRequests() long
    }
    class MenuBadge {
        <<interface>>
        +textProperty()* ReadOnlyStringProperty
        +activate()* void
        +refresh()* void
        +dispose()* void
    }
    class LeaveCountBadge {
        -LongSupplier counter
        +activate() void
        +refresh() void
        +dispose() void
        +onLeaveRequestEvent(LeaveRequestEvent event) void
    }
    LeaveRequestService --> LeaveRequestEventPublisher : commit sonrası publish()
    LeaveRequestEventPublisher o-- "0..*" LeaveRequestObserver : observers
    LeaveRequestEventPublisher ..> LeaveRequestEvent : iletir
    LeaveRequestObserver <|.. LeaveCountBadge
    LeaveRequestObserver <|.. LeaveRequestsView
    LeaveRequestObserver <|.. MyLeaveRequestsView
    LeaveRequestObserver <|.. OnLeaveStudentsView
    MenuBadge <|.. LeaveCountBadge
    MainShellController --> "0..*" MenuBadge : activate() / refresh() / dispose()
```

---

## 6. Strategy: öğrenci ve oda arama

Arama kriteri bir strateji nesnesidir. `StudentService.searchStudents(strategy, query)` ve
`RoomService.searchRooms(strategy, query)` bağlamdır (context); hangi alana göre arandığını
bilmezler. Ortak filtreleme algoritması `SearchStrategy.search()` varsayılan metodundadır.

```mermaid
classDiagram
    class SearchStrategy~T~ {
        <<interface>>
        +getDisplayName()* String
        +matches(T item, String normalizedQuery)* boolean
        +search(List~T~ items, String query) List~T~
        +normalize(String text)$ String
        +containsNormalized(String value, String query)$ boolean
    }
    class StudentSearchStrategy {
        <<interface>>
    }
    class RoomSearchStrategy {
        <<interface>>
    }
    SearchStrategy <|-- StudentSearchStrategy : T = StudentOverview
    SearchStrategy <|-- RoomSearchStrategy : T = Room
    StudentSearchStrategy <|.. StudentFirstNameSearchStrategy
    StudentSearchStrategy <|.. StudentLastNameSearchStrategy
    StudentSearchStrategy <|.. StudentNumberSearchStrategy
    StudentSearchStrategy <|.. StudentRoomNumberSearchStrategy
    RoomSearchStrategy <|.. RoomNumberSearchStrategy
    RoomSearchStrategy <|.. RoomBuildingSearchStrategy
    class StudentService {
        +availableSearchStrategies()$ List~StudentSearchStrategy~
        +searchStudents(StudentSearchStrategy s, String query) List~StudentOverview~
    }
    class RoomService {
        +availableSearchStrategies()$ List~RoomSearchStrategy~
        +searchRooms(RoomSearchStrategy s, String query) List~Room~
    }
    StudentService ..> StudentSearchStrategy : bağlam
    RoomService ..> RoomSearchStrategy : bağlam
```

---

## 7. Abstract Factory: rol bazlı ekran ailesi

`MainShellController` (istemci) yalnızca soyut fabrikayı (`RoleViewFactory`) ve soyut ürünleri
(`HomePage`, `RoleMenu`) bilir. Fabrika oturumdaki rolün `RoleViewFactories` kaydından seçilir;
iki ürün aynı fabrikadan geldiği için öğrenci ve personel ekranları birbirine karışmaz.

```mermaid
classDiagram
    class RoleViewFactory {
        <<interface>>
        +createHomePage(User user)* HomePage
        +createMenu(User user)* RoleMenu
    }
    class HomePage {
        <<interface>>
        +createView()* Node
    }
    class RoleMenu {
        <<interface>>
        +getItems()* List~NavigationItem~
    }
    class NavigationItem {
        <<record>>
        +String title
        +Supplier viewSupplier
        +MenuBadge badge
        +String icon
        +withIcon(String icon) NavigationItem
    }
    class RoleViewFactories {
        -Map FACTORIES$
        +forRole(Role role)$ RoleViewFactory
    }
    class MainShellController {
        -List~MenuBadge~ activeBadges
        -initialize() void
        -open(NavigationItem item, Button source) void
        +releaseResources() void
    }
    RoleViewFactory <|.. StudentViewFactory
    RoleViewFactory <|.. StaffViewFactory
    HomePage <|.. StudentHomePage
    HomePage <|.. StaffHomePage
    RoleMenu <|.. StudentMenu
    RoleMenu <|.. StaffMenu
    StudentViewFactory ..> StudentHomePage : oluşturur
    StudentViewFactory ..> StudentMenu : oluşturur
    StaffViewFactory ..> StaffHomePage : oluşturur
    StaffViewFactory ..> StaffMenu : oluşturur
    RoleViewFactories o-- RoleViewFactory : Role → fabrika
    MainShellController ..> RoleViewFactories : forRole()
    MainShellController ..> RoleViewFactory : istemci
    RoleMenu ..> NavigationItem
    NavigationItem --> "0..1" MenuBadge : badge
```

---

## Desen → sınıf özeti

| Desen | Sınıflar | Diyagram |
|---|---|---|
| Singleton | `DatabaseManager`, `SessionManager` | 2 |
| Factory | `UserFactory` (+ `UserData`), istemci `UserDao` | 2 |
| Abstract Factory | `RoleViewFactory`, `StudentViewFactory`, `StaffViewFactory`, `HomePage`, `RoleMenu`, somut ürünler, `RoleViewFactories`, istemci `MainShellController` | 7 |
| Template Method | `AbstractDao<T>` ve 7 alt sınıfı | 3 |
| Strategy | `SearchStrategy<T>`, `StudentSearchStrategy`, `RoomSearchStrategy` ve 6 somut strateji | 6 |
| State | `LeaveRequest`, `LeaveRequestState` ve 4 somut durum, `LeaveStatus` | 4 |
| Observer | `LeaveRequestEventPublisher`, `LeaveRequestObserver`, `LeaveRequestEvent`, `LeaveCountBadge`, izin ekranları | 5 |

> Diyagramlar kodla tutarlı tutulmalıdır. Bir sınıfın adı, alanı veya ilişkisi
> değişirse bu dosya aynı commit'te güncellenir.
