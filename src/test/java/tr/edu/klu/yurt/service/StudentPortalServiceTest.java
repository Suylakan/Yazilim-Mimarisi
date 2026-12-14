package tr.edu.klu.yurt.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.config.TestDatabase;
import tr.edu.klu.yurt.dao.UserDao;
import tr.edu.klu.yurt.exception.AccessDeniedException;
import tr.edu.klu.yurt.exception.AuthenticationException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.Room;
import tr.edu.klu.yurt.model.RoommateInfo;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.StudentOverview;
import tr.edu.klu.yurt.model.StudentRoomInfo;
import tr.edu.klu.yurt.security.PasswordHasher;
import tr.edu.klu.yurt.session.SessionManager;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STAFF_PASSWORD;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STUDENT_PASSWORD;

/**
 * {@link StudentPortalService} profil güncelleme, şifre değişikliği, oda/oda arkadaşı gizliliği
 * ve rol tabanlı erişim sınırlarını doğrular (PRJ-2 A.2–A.4, C.2).
 */
class StudentPortalServiceTest {

    @TempDir
    Path tempDir;

    private TestDatabase database;
    private AuthService authService;
    private StudentService studentService;
    private RoomService roomService;
    private PlacementService placementService;
    private StudentPortalService portalService;
    private final SessionManager session = SessionManager.getInstance();

    @BeforeEach
    void setUp() {
        database = TestDatabase.create(tempDir);
        new DemoDataSeeder(database).seedIfEmpty();
        authService = new AuthService(new UserDao(database), new PasswordHasher(), session);
        studentService = new StudentService(database, session);
        roomService = new RoomService(database, session);
        placementService = new PlacementService(database, session);
        portalService = new StudentPortalService(database, session);
    }

    @AfterEach
    void tearDown() {
        session.logout();
    }

    @Test
    void studentReadsAndUpdatesOwnProfileAndSyncsSession() {
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);

        Student initial = portalService.getMyProfile();
        assertEquals("Ahmet", initial.getFirstName());
        assertEquals("Kaya", initial.getLastName());
        assertEquals("2024010001", initial.getStudentNo());

        Student updated = portalService.updateMyProfile(
                "ahmet.yeni@ornek.edu.tr", " +90 555 222 33 44 ", "  Kayalı Kampüsü, Kırklareli  ");

        assertEquals("ahmet.yeni@ornek.edu.tr", updated.getEmail());
        assertEquals("+90 555 222 33 44", updated.getPhone());
        assertEquals("Kayalı Kampüsü, Kırklareli", updated.getAddress());
        // Değiştirilemeyen alanlar korunmalı
        assertEquals("ogrenci1", updated.getUsername());
        assertEquals("Ahmet", updated.getFirstName());
        assertEquals("Kaya", updated.getLastName());
        assertEquals("2024010001", updated.getStudentNo());

        // SessionManager güncel profili yansıtmalı
        Student fromSession = (Student) session.requireUser();
        assertEquals("ahmet.yeni@ornek.edu.tr", fromSession.getEmail());
        assertEquals("+90 555 222 33 44", fromSession.getPhone());

        // Boş telefon ve adres null olarak kaydedilmeli
        Student cleared = portalService.updateMyProfile("ahmet.yeni@ornek.edu.tr", "   ", "");
        assertNull(cleared.getPhone());
        assertNull(cleared.getAddress());
    }

    @Test
    void rejectsInvalidEmailDuplicateEmailInvalidPhoneAndLongAddress() {
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);

        assertThrows(ValidationException.class, () ->
                portalService.updateMyProfile("gecersiz-eposta", null, null));
        assertThrows(ValidationException.class, () ->
                portalService.updateMyProfile("bosluk var@ornek.edu.tr", null, null));
        // Başka bir öğrencinin e-postası kullanılamaz
        assertThrows(ValidationException.class, () ->
                portalService.updateMyProfile("ogrenci2@ornek.edu.tr", null, null));
        // Personelin e-postası kullanılamaz
        assertThrows(ValidationException.class, () ->
                portalService.updateMyProfile("personel@ornek.edu.tr", null, null));
        // Geçersiz telefon karakteri
        assertThrows(ValidationException.class, () ->
                portalService.updateMyProfile("ogrenci1@ornek.edu.tr", "0555-abc", null));
        // Çok uzun adres
        assertThrows(ValidationException.class, () ->
                portalService.updateMyProfile("ogrenci1@ornek.edu.tr", null, "a".repeat(301)));
    }

    @Test
    void studentChangesOwnPasswordAndLogsInWithNewPassword() {
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);

        // Hatalı mevcut şifre, kısa şifre, eşleşmeyen tekrar ve aynı şifre reddedilir
        assertThrows(ValidationException.class, () ->
                portalService.changeMyPassword("Yanlis123", "YeniSifre1", "YeniSifre1"));
        assertThrows(ValidationException.class, () ->
                portalService.changeMyPassword(DEMO_STUDENT_PASSWORD, "12345", "12345"));
        assertThrows(ValidationException.class, () ->
                portalService.changeMyPassword(DEMO_STUDENT_PASSWORD, "YeniSifre1", "Farkli123"));
        assertThrows(ValidationException.class, () ->
                portalService.changeMyPassword(DEMO_STUDENT_PASSWORD, DEMO_STUDENT_PASSWORD, DEMO_STUDENT_PASSWORD));

        // Geçerli şifre değişikliği
        portalService.changeMyPassword(DEMO_STUDENT_PASSWORD, "YeniGuclu99", "YeniGuclu99");
        session.logout();

        // Eski şifre artık reddedilir, yeni şifre ile giriş yapılır
        assertThrows(AuthenticationException.class, () -> authService.login("ogrenci1", DEMO_STUDENT_PASSWORD));
        assertEquals("ogrenci1", authService.login("ogrenci1", "YeniGuclu99").getUsername());
    }

    @Test
    void studentSeesOnlyOwnRoomAndOwnRoommatesInTurkishOrder() {
        // Personel yerleştirme yapıyor:
        // A Blok - 102 (kapasite 3): ogrenci1 (Ahmet Kaya), ogrenci3 (Zeynep Çelik), ogrenci4 (Elif Şahin)
        // A Blok - 101 (kapasite 2): ogrenci2 (Mehmet Demir) -> başka oda, görünmemeli
        authService.login("personel", DEMO_STAFF_PASSWORD);
        List<StudentOverview> students = studentService.listStudents();
        long s1 = studentIdByUsername(students, "ogrenci1");
        long s2 = studentIdByUsername(students, "ogrenci2");
        long s3 = studentIdByUsername(students, "ogrenci3");
        long s4 = studentIdByUsername(students, "ogrenci4");

        List<Room> rooms = roomService.listRooms();
        long room101 = roomIdByNo(rooms, "A Blok", "101");
        long room102 = roomIdByNo(rooms, "A Blok", "102");

        placementService.assignStudentToRoom(s1, room102, LocalDate.of(2026, 9, 10));
        placementService.assignStudentToRoom(s3, room102, LocalDate.of(2026, 9, 11));
        placementService.assignStudentToRoom(s4, room102, LocalDate.of(2026, 9, 12));
        placementService.assignStudentToRoom(s2, room101, LocalDate.of(2026, 9, 10));

        // ogrenci1 yalnızca A Blok - 102'yi ve diğer 2 oda arkadaşını (Türkçe soyad sırasıyla: Çelik, Şahin) görür
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        StudentRoomInfo info = portalService.getMyRoomInfo().orElseThrow();
        assertEquals("A Blok - 102", info.fullRoomLabel());
        assertEquals(3, info.capacity());
        assertEquals(3, info.occupiedCount());
        assertEquals(0, info.availableBeds());
        assertEquals(2, info.roommateCount());
        assertEquals(List.of("Zeynep Çelik", "Elif Şahin"),
                info.roommates().stream().map(RoommateInfo::fullName).toList());

        // ogrenci4 odadan ayrıldığında ogrenci1 artık onu oda arkadaşı olarak görmez
        authService.login("personel", DEMO_STAFF_PASSWORD);
        placementService.endActivePlacement(s4, LocalDate.of(2026, 10, 1));

        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        StudentRoomInfo afterLeave = portalService.getMyRoomInfo().orElseThrow();
        assertEquals(2, afterLeave.occupiedCount());
        assertEquals(1, afterLeave.availableBeds());
        assertEquals(List.of("Zeynep Çelik"),
                afterLeave.roommates().stream().map(RoommateInfo::fullName).toList());

        // Yerleşimi sonlanan ogrenci4 artık boş oda bilgisi görür
        authService.login("ogrenci4", DEMO_STUDENT_PASSWORD);
        assertEquals(Optional.empty(), portalService.getMyRoomInfo());
    }

    @Test
    void enforcesStudentRoleForAllPortalOperations() {
        // Oturumsuz erişim reddedilir
        assertThrows(AccessDeniedException.class, () -> portalService.getMyProfile());
        assertThrows(AccessDeniedException.class, () -> portalService.updateMyProfile("a@b.com", null, null));
        assertThrows(AccessDeniedException.class, () -> portalService.changeMyPassword("a", "123456", "123456"));
        assertThrows(AccessDeniedException.class, () -> portalService.getMyRoomInfo());

        // Personel öğrenci portalı metotlarına erişemez
        authService.login("personel", DEMO_STAFF_PASSWORD);
        assertThrows(AccessDeniedException.class, () -> portalService.getMyProfile());
        assertThrows(AccessDeniedException.class, () -> portalService.updateMyProfile("a@b.com", null, null));
        assertThrows(AccessDeniedException.class, () -> portalService.changeMyPassword("a", "123456", "123456"));
        assertThrows(AccessDeniedException.class, () -> portalService.getMyRoomInfo());
    }

    private static long studentIdByUsername(List<StudentOverview> students, String username) {
        return students.stream()
                .map(StudentOverview::student)
                .filter(s -> username.equals(s.getUsername()))
                .findFirst()
                .orElseThrow()
                .getId();
    }

    private static long roomIdByNo(List<Room> rooms, String buildingName, String roomNo) {
        return rooms.stream()
                .filter(r -> buildingName.equals(r.getBuildingName()) && roomNo.equals(r.getRoomNo()))
                .findFirst()
                .orElseThrow()
                .getId();
    }
}
