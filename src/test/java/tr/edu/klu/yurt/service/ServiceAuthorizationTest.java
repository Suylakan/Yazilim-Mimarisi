package tr.edu.klu.yurt.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.config.TestDatabase;
import tr.edu.klu.yurt.dao.UserDao;
import tr.edu.klu.yurt.event.LeaveRequestEvent;
import tr.edu.klu.yurt.event.LeaveRequestEventPublisher;
import tr.edu.klu.yurt.exception.AccessDeniedException;
import tr.edu.klu.yurt.model.LeaveStatus;
import tr.edu.klu.yurt.security.PasswordHasher;
import tr.edu.klu.yurt.service.search.RoomNumberSearchStrategy;
import tr.edu.klu.yurt.service.search.StudentFirstNameSearchStrategy;
import tr.edu.klu.yurt.session.SessionManager;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STAFF_PASSWORD;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STUDENT_PASSWORD;

/**
 * Servis katmanındaki rol bazlı yetkilendirmeyi uçtan uca doğrular (ORT-3, SYS-2, SYS-3,
 * CLAUDE.md §9 "Rol kontrolü hem ekran açılırken hem service metodunda yapılır").
 *
 * <p>{@link StudentService}, {@link RoomService}, {@link PlacementService} ve
 * {@link LeaveRequestService} sınıflarının veriye dokunan <b>her</b> public metodu, yanlış rolle
 * ve oturum açılmadan çağrıldığında {@link AccessDeniedException} fırlatmalı ve veritabanında
 * hiçbir değişiklik yapmamalıdır. Arayüzde menünün gizlenmesi tek başına yeterli sayılmaz.
 *
 * <p>Sınıf {@link TestInstance.Lifecycle#PER_CLASS} ile çalışır: böylece {@code @MethodSource}
 * fabrika metotları statik olmak zorunda kalmaz ve {@link Executable} lambdaları her çağrıda
 * {@link #setUp(Path)} ile yeniden kurulan servis ve kimlik alanlarını okur. Her test (ve her
 * parametreli çağrı) yine de kendi geçici veritabanını kullanır.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ServiceAuthorizationTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-13T09:00:00Z"), ZONE);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);

    /** {@link SessionManager#requireRole} mesajları (oturum yok / yanlış rol). */
    private static final String NOT_LOGGED_IN_MESSAGE = "Bu işlem için önce giriş yapmalısınız.";
    private static final String STAFF_ONLY_MESSAGE = "Bu işlem yalnızca Personel rolüne açıktır.";
    private static final String STUDENT_ONLY_MESSAGE = "Bu işlem yalnızca Öğrenci rolüne açıktır.";

    /** Veriye dokunmadığı için rol denetimi gerektirmeyen public örnek metotlar. */
    private static final Set<String> NO_ROLE_REQUIRED = Set.of("LeaveRequestService.getEventPublisher");

    /** Reddedilen çağrılardan sonra içeriği birebir aynı kalması gereken tablolar. */
    private static final List<String> SNAPSHOT_QUERIES = List.of(
            "SELECT * FROM users ORDER BY id",
            "SELECT * FROM students ORDER BY user_id",
            "SELECT * FROM staff ORDER BY user_id",
            "SELECT * FROM buildings ORDER BY id",
            "SELECT * FROM rooms ORDER BY id",
            "SELECT * FROM placements ORDER BY id",
            "SELECT * FROM leave_requests ORDER BY id");

    /**
     * Temiz veritabanında (hiç izin talebi yokken) onay/red/iptal için kullanılan talep kimliği;
     * {@link #givenEveryPreconditionIsMet()} bunu gerçek bir beklemedeki taleple değiştirir.
     */
    private static final long ANY_REQUEST_ID = 1L;

    private TestDatabase database;
    private AuthService authService;
    private StudentService studentService;
    private RoomService roomService;
    private PlacementService placementService;
    private LeaveRequestService leaveRequestService;
    private StudentPortalService studentPortalService;
    private List<LeaveRequestEvent> events;
    private final SessionManager session = SessionManager.getInstance();

    // Demo veriden bulunan kimlikler (her testte yeniden okunur).
    private long ahmetId;
    private long mehmetId;
    private long zeynepId;
    private long elifId;
    private long aBlokId;
    private long bBlokId;
    private long roomA101Id;
    private long roomA102Id;
    private long roomB102Id;

    // Temiz veritabanında varsayılan değerler; givenEveryPreconditionIsMet() geçerli kayıtlarla değiştirir.
    private long emptyBuildingId;
    private long pendingRequestId;

    @BeforeEach
    void setUp(@TempDir Path tempDir) {
        session.logout();
        database = TestDatabase.create(tempDir);
        new DemoDataSeeder(database).seedIfEmpty();
        authService = new AuthService(new UserDao(database), new PasswordHasher(), session);
        studentService = new StudentService(database, session);
        roomService = new RoomService(database, session);
        placementService = new PlacementService(database, session, FIXED_CLOCK);
        studentPortalService = new StudentPortalService(database, session);
        LeaveRequestEventPublisher publisher = new LeaveRequestEventPublisher();
        events = new ArrayList<>();
        publisher.subscribe(events::add);
        leaveRequestService = new LeaveRequestService(database, session, publisher, FIXED_CLOCK);

        // Kimlikler oturum açmadan, doğrudan SQL ile okunur; böylece kurulum yetki denetimine takılmaz.
        ahmetId = findId("SELECT user_id FROM students WHERE student_no = ?", "2024010001");
        mehmetId = findId("SELECT user_id FROM students WHERE student_no = ?", "2024010002");
        zeynepId = findId("SELECT user_id FROM students WHERE student_no = ?", "2024010003");
        elifId = findId("SELECT user_id FROM students WHERE student_no = ?", "2024010004");
        aBlokId = findId("SELECT id FROM buildings WHERE name = ?", "A Blok");
        bBlokId = findId("SELECT id FROM buildings WHERE name = ?", "B Blok");
        roomA101Id = findRoomId("A Blok", "101");
        roomA102Id = findRoomId("A Blok", "102");
        roomB102Id = findRoomId("B Blok", "102");

        // Örnek veride iki binanın da odası var ve hiç izin talebi yok: rol denetimi geçilseydi
        // bu çağrılar doğrulama hatası verirdi. deniedCallsChangeNothing bu temiz durumu kullanır.
        emptyBuildingId = bBlokId;
        pendingRequestId = ANY_REQUEST_ID;
    }

    @AfterEach
    void tearDown() {
        session.logout();
    }

    // ------------------------------------------------------------------
    // Testler
    // ------------------------------------------------------------------

    /**
     * Personel metotları öğrenci oturumunda ve oturum yokken reddedilir (SYS-2, SYS-3).
     * Tüm ön koşullar sağlandığı için (bkz. {@link #staffOnlyMethodsSucceedForStaffWithSameArguments})
     * çağrıyı yalnızca rol denetimi durdurabilir; mesaj kontrolü de reddin rol denetiminden
     * geldiğini kanıtlar. Ret sonrasında tablolar ve izin olayları değişmemelidir.
     */
    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("staffOnlyOperations")
    void staffOnlyMethodsDenyStudentAndAnonymous(Executable call) {
        givenEveryPreconditionIsMet();
        List<String> before = snapshot();

        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        AccessDeniedException asStudent = assertThrows(AccessDeniedException.class, call,
                "öğrenci oturumunda personel işlemi reddedilmeli");
        assertEquals(STAFF_ONLY_MESSAGE, asStudent.getMessage());

        session.logout();
        AccessDeniedException anonymous = assertThrows(AccessDeniedException.class, call,
                "oturum yokken personel işlemi reddedilmeli");
        assertEquals(NOT_LOGGED_IN_MESSAGE, anonymous.getMessage());

        assertEquals(before, snapshot(), "reddedilen çağrı tablo içeriğini değiştirmemeli");
        assertTrue(events.isEmpty(), "reddedilen çağrı izin olayı yayınlamamalı: " + events);
    }

    /**
     * Öğrenci metotları personel oturumunda ve oturum yokken {@link AccessDeniedException} ile
     * reddedilir; tarih/neden ya da "talep bulunamadı" gibi {@code ValidationException} hataları
     * ve "Yalnızca kendi izin taleplerinizi..." sahiplik denetimi rol denetiminden önce çalışmaz.
     */
    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("studentOnlyOperations")
    void studentOnlyMethodsDenyStaffAndAnonymous(Executable call) {
        givenEveryPreconditionIsMet();
        List<String> before = snapshot();

        authService.login("personel", DEMO_STAFF_PASSWORD);
        AccessDeniedException asStaff = assertThrows(AccessDeniedException.class, call,
                "personel oturumunda öğrenci işlemi reddedilmeli");
        assertEquals(STUDENT_ONLY_MESSAGE, asStaff.getMessage());

        session.logout();
        AccessDeniedException anonymous = assertThrows(AccessDeniedException.class, call,
                "oturum yokken öğrenci işlemi reddedilmeli");
        assertEquals(NOT_LOGGED_IN_MESSAGE, anonymous.getMessage());

        assertEquals(before, snapshot(), "reddedilen çağrı tablo içeriğini değiştirmemeli");
        assertTrue(events.isEmpty(), "reddedilen çağrı izin olayı yayınlamamalı: " + events);
    }

    /**
     * Reddedilen tüm çağrılardan sonra (temiz örnek veri üzerinde) kayıt sayıları ve tablo
     * içerikleri değişmez; izin olayları da yayınlanmaz (Observer dinleyicileri tetiklenmez).
     */
    @Test
    void deniedCallsChangeNothing() {
        assertExpectedCounts();
        List<String> before = snapshot();

        List<String> notDenied = new ArrayList<>();
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        runExpectingDenial(staffOnlyOperations(), notDenied);
        session.logout();
        runExpectingDenial(staffOnlyOperations(), notDenied);

        authService.login("personel", DEMO_STAFF_PASSWORD);
        runExpectingDenial(studentOnlyOperations(), notDenied);
        session.logout();
        runExpectingDenial(studentOnlyOperations(), notDenied);

        assertExpectedCounts();
        assertAll(
                () -> assertEquals(before, snapshot(), "reddedilen çağrılar tablo içeriğini değiştirmemeli"),
                () -> assertTrue(events.isEmpty(), "reddedilen çağrılar izin olayı yayınlamamalı: " + events),
                () -> assertEquals(List.of(), notDenied, "AccessDeniedException fırlatmayan çağrılar"));
    }

    /**
     * Kontrol testi: aynı argümanlarla personel oturumunda her çağrı başarılı olur. Böylece
     * {@link #staffOnlyMethodsDenyStudentAndAnonymous} içindeki reddin tek nedeni roldür.
     */
    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("staffOnlyOperations")
    void staffOnlyMethodsSucceedForStaffWithSameArguments(Executable call) {
        givenEveryPreconditionIsMet();
        authService.login("personel", DEMO_STAFF_PASSWORD);

        assertDoesNotThrow(call);
    }

    /** Kontrol testi: aynı argümanlarla talep sahibi öğrenci oturumunda her çağrı başarılı olur. */
    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("studentOnlyOperations")
    void studentOnlyMethodsSucceedForOwnerStudentWithSameArguments(Executable call) {
        givenEveryPreconditionIsMet();
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);

        assertDoesNotThrow(call);
    }

    /**
     * Yetki matrisinin eksiksiz olduğunu güvenceye alır: servislere yeni bir public metot
     * eklenip aşağıdaki listelere eklenmezse bu test kırılır.
     */
    @Test
    void authorizationMatrixCoversEveryPublicServiceMethod() {
        Set<String> publicMethods = Stream.of(
                        StudentService.class, RoomService.class, PlacementService.class, LeaveRequestService.class,
                        StudentPortalService.class)
                .flatMap(type -> Arrays.stream(type.getDeclaredMethods())
                        .filter(ServiceAuthorizationTest::isPublicInstanceMethod)
                        .map(method -> type.getSimpleName() + "." + method.getName()))
                .filter(name -> !NO_ROLE_REQUIRED.contains(name))
                .collect(Collectors.toCollection(TreeSet::new));

        Set<String> covered = Stream.concat(staffOnlyOperations(), studentOnlyOperations())
                .map(Named::getName)
                .collect(Collectors.toCollection(TreeSet::new));

        assertEquals(publicMethods, covered);
    }

    // ------------------------------------------------------------------
    // Yetki matrisi (MethodSource)
    // ------------------------------------------------------------------

    /**
     * Yalnızca personelin çağırabileceği tüm public servis metotları. Argümanlar,
     * {@link #givenEveryPreconditionIsMet()} sonrasında personel oturumunda her çağrının başarılı
     * olacağı şekilde seçilmiştir (kontrol: {@link #staffOnlyMethodsSucceedForStaffWithSameArguments}).
     */
    Stream<Named<Executable>> staffOnlyOperations() {
        return Stream.of(
                // StudentService
                op("StudentService.listStudents", () -> studentService.listStudents()),
                op("StudentService.searchStudents",
                        () -> studentService.searchStudents(new StudentFirstNameSearchStrategy(), "Mehmet")),
                op("StudentService.getStudentDetail", () -> studentService.getStudentDetail(mehmetId)),
                op("StudentService.getStudentLeaveHistory", () -> studentService.getStudentLeaveHistory(ahmetId)),
                op("StudentService.createStudent", () -> studentService.createStudent(
                        "ogrenci5", "ogrenci5@ornek.edu.tr", "YeniSifre1",
                        "Ayşe", "Özdemir", "0555 111 22 33", "2024010005", "Bursa")),
                op("StudentService.updateStudent", () -> studentService.updateStudent(
                        mehmetId, "ogrenci2", "ogrenci2@ornek.edu.tr", "YeniSifre1",
                        "Mehmet", "Demir", "0555 999 88 77", "2024010002", "İzmir")),
                op("StudentService.deleteStudent", () -> studentService.deleteStudent(elifId)),

                // RoomService
                op("RoomService.listBuildings", () -> roomService.listBuildings()),
                op("RoomService.createBuilding", () -> roomService.createBuilding("C Blok", "Kuzey Kampüs")),
                op("RoomService.updateBuilding",
                        () -> roomService.updateBuilding(aBlokId, "A Blok", "Yeni Adres")),
                op("RoomService.deleteBuilding", () -> roomService.deleteBuilding(emptyBuildingId)),
                op("RoomService.listRooms", () -> roomService.listRooms()),
                op("RoomService.searchRooms",
                        () -> roomService.searchRooms(new RoomNumberSearchStrategy(), "101")),
                op("RoomService.createRoom", () -> roomService.createRoom(aBlokId, "301", 2, "Balkonlu")),
                op("RoomService.updateRoom",
                        () -> roomService.updateRoom(roomA101Id, aBlokId, "101", 3, "Balkonlu, yeni dolap")),
                op("RoomService.deleteRoom", () -> roomService.deleteRoom(roomB102Id)),

                // PlacementService
                op("PlacementService.listActivePlacements", () -> placementService.listActivePlacements()),
                op("PlacementService.listAllPlacements", () -> placementService.listAllPlacements()),
                op("PlacementService.listActivePlacementsByRoom",
                        () -> placementService.listActivePlacementsByRoom(roomA101Id)),
                op("PlacementService.listPlacementsByStudent",
                        () -> placementService.listPlacementsByStudent(mehmetId)),
                op("PlacementService.listRoomsWithOccupancy", () -> placementService.listRoomsWithOccupancy()),
                op("PlacementService.getOccupancySummary", () -> placementService.getOccupancySummary()),
                op("PlacementService.assignStudentToRoom",
                        () -> placementService.assignStudentToRoom(zeynepId, roomA101Id, TODAY)),
                op("PlacementService.transferStudent",
                        () -> placementService.transferStudent(mehmetId, roomA102Id, TODAY)),
                op("PlacementService.endActivePlacement",
                        () -> placementService.endActivePlacement(mehmetId, TODAY)),

                // LeaveRequestService (personel tarafı)
                op("LeaveRequestService.listPendingRequests", () -> leaveRequestService.listPendingRequests()),
                op("LeaveRequestService.listAllRequests", () -> leaveRequestService.listAllRequests()),
                op("LeaveRequestService.listRequestsByStatus",
                        () -> leaveRequestService.listRequestsByStatus(LeaveStatus.PENDING)),
                op("LeaveRequestService.countPendingRequests", () -> leaveRequestService.countPendingRequests()),
                op("LeaveRequestService.approveRequest",
                        () -> leaveRequestService.approveRequest(pendingRequestId, "Uygundur")),
                op("LeaveRequestService.rejectRequest",
                        () -> leaveRequestService.rejectRequest(pendingRequestId, "Sınav haftası")),
                op("LeaveRequestService.listApprovedStudentsInRange",
                        () -> leaveRequestService.listApprovedStudentsInRange(TODAY, TODAY.plusDays(7))));
    }

    /** Yalnızca öğrencinin (kendi adına) çağırabileceği public servis metotları. */
    Stream<Named<Executable>> studentOnlyOperations() {
        return Stream.of(
                op("LeaveRequestService.createRequest", () -> leaveRequestService.createRequest(
                        TODAY.plusDays(1), TODAY.plusDays(3), "Aile ziyareti")),
                op("LeaveRequestService.listMyRequests", () -> leaveRequestService.listMyRequests()),
                op("LeaveRequestService.cancelMyRequest",
                        () -> leaveRequestService.cancelMyRequest(pendingRequestId)),
                // StudentPortalService (Aşama 6): öğrenci yalnızca kendi profil/oda bilgisine erişir
                op("StudentPortalService.getMyProfile", () -> studentPortalService.getMyProfile()),
                op("StudentPortalService.updateMyProfile", () -> studentPortalService.updateMyProfile(
                        "ahmet.kaya@ornek.edu.tr", "0555 111 22 33", "Kırklareli")),
                op("StudentPortalService.changeMyPassword", () -> studentPortalService.changeMyPassword(
                        DEMO_STUDENT_PASSWORD, "YeniSifre123", "YeniSifre123")),
                op("StudentPortalService.getMyRoomInfo", () -> studentPortalService.getMyRoomInfo()));
    }

    // ------------------------------------------------------------------
    // Yardımcılar
    // ------------------------------------------------------------------

    /**
     * Rol denetimi geçilseydi her çağrının başarılı olabilmesi için gereken kayıtları servisleri
     * kullanmadan (oturum gerektirmeden) doğrudan SQL ile ekler:
     * odasız bir bina (bina silme), Mehmet Demir'in A Blok 101'deki aktif yerleşimi (oda değişikliği /
     * çıkış) ve Ahmet Kaya'nın beklemedeki izin talebi (onay / red / iptal).
     */
    private void givenEveryPreconditionIsMet() {
        database.inTransaction(connection -> {
            emptyBuildingId = insert(connection,
                    "INSERT INTO buildings (name, address) VALUES (?, ?)", "D Blok", "Güney Kampüs");
            insert(connection,
                    "INSERT INTO placements (student_id, room_id, start_date, end_date) VALUES (?, ?, ?, ?)",
                    mehmetId, roomA101Id, "2026-09-01", null);
            pendingRequestId = insert(connection, """
                            INSERT INTO leave_requests (student_id, start_date, end_date, reason, status)
                            VALUES (?, ?, ?, ?, ?)""",
                    ahmetId, TODAY.plusDays(10).toString(), TODAY.plusDays(12).toString(), "Konferans", "PENDING");
            return null;
        });
    }

    private static long insert(Connection connection, String sql, Object... params) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < params.length; i++) {
                stmt.setObject(i + 1, params[i]);
            }
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                assertTrue(keys.next(), "eklenen kaydın kimliği okunamadı: " + sql);
                return keys.getLong(1);
            }
        }
    }

    private static Named<Executable> op(String name, Executable call) {
        return Named.of(name, call);
    }

    private static boolean isPublicInstanceMethod(Method method) {
        int modifiers = method.getModifiers();
        return Modifier.isPublic(modifiers) && !Modifier.isStatic(modifiers) && !method.isSynthetic();
    }

    /** Her çağrıyı çalıştırır; {@link AccessDeniedException} dışındaki her sonucu listeye yazar. */
    private static void runExpectingDenial(Stream<Named<Executable>> operations, List<String> notDenied) {
        operations.forEach(operation -> {
            try {
                operation.getPayload().execute();
                notDenied.add(operation.getName() + " -> hata fırlatmadı");
            } catch (AccessDeniedException expected) {
                // Beklenen sonuç: rol denetimi çağrıyı reddetti.
            } catch (Throwable other) {
                notDenied.add(operation.getName() + " -> " + other);
            }
        });
    }

    private void assertExpectedCounts() {
        assertAll(
                () -> assertEquals(5, count("SELECT COUNT(*) FROM users"), "users"),
                () -> assertEquals(2, count("SELECT COUNT(*) FROM buildings"), "buildings"),
                () -> assertEquals(5, count("SELECT COUNT(*) FROM rooms"), "rooms"),
                () -> assertEquals(0, count("SELECT COUNT(*) FROM placements"), "placements"),
                () -> assertEquals(0, count("SELECT COUNT(*) FROM leave_requests"), "leave_requests"));
    }

    private long count(String sql) {
        return database.inTransaction(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(sql);
                 ResultSet rs = stmt.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        });
    }

    /** Tabloların tüm satır ve sütunlarını (şifre özetleri dahil) metin olarak döndürür. */
    private List<String> snapshot() {
        return database.inTransaction(connection -> {
            List<String> rows = new ArrayList<>();
            for (String sql : SNAPSHOT_QUERIES) {
                rows.addAll(readRows(connection, sql));
            }
            return rows;
        });
    }

    private static List<String> readRows(Connection connection, String sql) throws SQLException {
        List<String> rows = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            int columnCount = rs.getMetaData().getColumnCount();
            while (rs.next()) {
                StringBuilder row = new StringBuilder(sql).append(" ->");
                for (int column = 1; column <= columnCount; column++) {
                    row.append(" | ").append(rs.getString(column));
                }
                rows.add(row.toString());
            }
        }
        return rows;
    }

    private long findId(String sql, String value) {
        return database.inTransaction(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(sql)) {
                stmt.setString(1, value);
                try (ResultSet rs = stmt.executeQuery()) {
                    assertTrue(rs.next(), "örnek veride bulunamadı: " + value);
                    return rs.getLong(1);
                }
            }
        });
    }

    private long findRoomId(String buildingName, String roomNo) {
        return database.inTransaction(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement("""
                    SELECT r.id FROM rooms r JOIN buildings b ON b.id = r.building_id
                    WHERE b.name = ? AND r.room_no = ?""")) {
                stmt.setString(1, buildingName);
                stmt.setString(2, roomNo);
                try (ResultSet rs = stmt.executeQuery()) {
                    assertTrue(rs.next(), "örnek veride oda bulunamadı: " + buildingName + " - " + roomNo);
                    return rs.getLong(1);
                }
            }
        });
    }
}
