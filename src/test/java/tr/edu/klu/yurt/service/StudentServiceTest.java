package tr.edu.klu.yurt.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.config.TestDatabase;
import tr.edu.klu.yurt.dao.UserDao;
import tr.edu.klu.yurt.exception.AccessDeniedException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.LeaveSummary;
import tr.edu.klu.yurt.model.Room;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.StudentOverview;
import tr.edu.klu.yurt.security.PasswordHasher;
import tr.edu.klu.yurt.service.search.StudentFirstNameSearchStrategy;
import tr.edu.klu.yurt.service.search.StudentLastNameSearchStrategy;
import tr.edu.klu.yurt.service.search.StudentNumberSearchStrategy;
import tr.edu.klu.yurt.service.search.StudentRoomNumberSearchStrategy;
import tr.edu.klu.yurt.session.SessionManager;

import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STAFF_PASSWORD;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STUDENT_PASSWORD;

class StudentServiceTest {

    @TempDir
    Path tempDir;

    private TestDatabase database;
    private AuthService authService;
    private RoomService roomService;
    private StudentService studentService;
    private final SessionManager session = SessionManager.getInstance();

    @BeforeEach
    void setUp() {
        database = TestDatabase.create(tempDir);
        new DemoDataSeeder(database).seedIfEmpty();
        authService = new AuthService(new UserDao(database), new PasswordHasher(), session);
        roomService = new RoomService(database, session);
        studentService = new StudentService(database, session);
        authService.login("personel", DEMO_STAFF_PASSWORD);
    }

    @AfterEach
    void tearDown() {
        session.logout();
    }

    @Test
    void createUpdateDeleteStudentAndVerifyLoginWorks() {
        StudentOverview created = studentService.createStudent(
                "ogrenci5", "ogrenci5@ornek.edu.tr", "YeniSifre1",
                "Ayşe", "Özdemir", "0555 111 22 33", "2024010005", "Bursa");
        long studentId = created.student().getId();
        assertEquals("2024010005", created.student().getStudentNo());
        assertEquals("Yerleştirilmedi", created.roomDisplay());

        // Yeni oluşturulan öğrenci kullanıcı adı, e-posta ve öğrenci no ile giriş yapabilmeli.
        session.logout();
        assertEquals(studentId, authService.login("ogrenci5", "YeniSifre1").getId());
        session.logout();
        assertEquals(studentId, authService.login("ogrenci5@ornek.edu.tr", "YeniSifre1").getId());
        session.logout();
        assertEquals(studentId, authService.login("2024010005", "YeniSifre1").getId());

        // Şifre boş bırakılarak güncelleme yapıldığında eski şifre korunur.
        session.logout();
        authService.login("personel", DEMO_STAFF_PASSWORD);
        StudentOverview updated = studentService.updateStudent(
                studentId, "ogrenci5", "ogrenci5@ornek.edu.tr", "",
                "Ayşe", "Özdemir", "0555 999 88 77", "2024010005", "İzmir");
        assertEquals("İzmir", updated.student().getAddress());

        session.logout();
        assertEquals(studentId, authService.login("ogrenci5", "YeniSifre1").getId());

        // Yeni şifre girilerek güncelleme yapıldığında yeni şifre geçerli olur.
        session.logout();
        authService.login("personel", DEMO_STAFF_PASSWORD);
        studentService.updateStudent(
                studentId, "ogrenci5", "ogrenci5@ornek.edu.tr", "Guncel99",
                "Ayşe", "Özdemir", "0555 999 88 77", "2024010005", "İzmir");
        session.logout();
        assertEquals(studentId, authService.login("ogrenci5", "Guncel99").getId());

        // Aktif yerleşimi olmayan öğrenci silinebilir.
        session.logout();
        authService.login("personel", DEMO_STAFF_PASSWORD);
        studentService.deleteStudent(studentId);
        assertTrue(studentService.listStudents().stream().noneMatch(o -> o.student().getId() == studentId));
    }

    @Test
    void studentValidationRulesEnforceLoginNamespaceAndUniqueness() {
        // Kullanıcı adı harfle başlamalı, '@' veya boşluk içermemeli.
        assertThrows(ValidationException.class, () -> studentService.createStudent(
                "123ogrenci", "a@ornek.edu.tr", "Sifre123", "Ali", "Can", null, "2024010099", null));
        assertThrows(ValidationException.class, () -> studentService.createStudent(
                "ali@veli", "a@ornek.edu.tr", "Sifre123", "Ali", "Can", null, "2024010099", null));
        assertThrows(ValidationException.class, () -> studentService.createStudent(
                "ali veli", "a@ornek.edu.tr", "Sifre123", "Ali", "Can", null, "2024010099", null));

        // Öğrenci numarası yalnızca rakam olmalı.
        assertThrows(ValidationException.class, () -> studentService.createStudent(
                "alican", "a@ornek.edu.tr", "Sifre123", "Ali", "Can", null, "2024A009", null));

        // Geçersiz e-posta ve kısa şifre engellenmeli.
        assertThrows(ValidationException.class, () -> studentService.createStudent(
                "alican", "gecersiz-mail", "Sifre123", "Ali", "Can", null, "2024010099", null));
        assertThrows(ValidationException.class, () -> studentService.createStudent(
                "alican", "a@ornek.edu.tr", "12345", "Ali", "Can", null, "2024010099", null));

        // Mükerrer kullanıcı adı, e-posta ve öğrenci numarası engellenmeli.
        assertThrows(ValidationException.class, () -> studentService.createStudent(
                "OGRENCI1", "yeni@ornek.edu.tr", "Sifre123", "Ali", "Can", null, "2024010099", null));
        assertThrows(ValidationException.class, () -> studentService.createStudent(
                "yeniuser", "ogrenci1@ornek.edu.tr", "Sifre123", "Ali", "Can", null, "2024010099", null));
        assertThrows(ValidationException.class, () -> studentService.createStudent(
                "yeniuser", "yeni@ornek.edu.tr", "Sifre123", "Ali", "Can", null, "2024010001", null));
    }

    @Test
    void turkishCollatorSortsStudentsByLastNameCorrectly() {
        studentService.createStudent("cengiz", "cengiz@ornek.edu.tr", "Sifre123",
                "Can", "Cengiz", null, "2024010010", null);

        List<String> lastNames = studentService.listStudents().stream()
                .map(o -> o.student().getLastName())
                .toList();
        // Türkçe alfabe: C -> Ç -> D -> K -> Ş
        assertEquals(List.of("Cengiz", "Çelik", "Demir", "Kaya", "Şahin"), lastNames);
    }

    @Test
    void studentSearchStrategiesFilterByAllFourCriteria() {
        Room room101 = roomService.listRooms().stream()
                .filter(r -> r.getBuildingName().equals("A Blok") && r.getRoomNo().equals("101"))
                .findFirst()
                .orElseThrow();
        StudentOverview ahmet = studentService.listStudents().stream()
                .filter(o -> o.student().getStudentNo().equals("2024010001"))
                .findFirst()
                .orElseThrow();
        insertPlacement(ahmet.student().getId(), room101.getId(), "2026-09-01", null);

        // Boş arama tüm öğrencileri döndürür.
        assertEquals(4, studentService.searchStudents(new StudentFirstNameSearchStrategy(), "").size());

        // Ad (Türkçe İ/i eşleşmesi)
        List<StudentOverview> byFirstName = studentService.searchStudents(
                new StudentFirstNameSearchStrategy(), "ELİF");
        assertEquals(1, byFirstName.size());
        assertEquals("Elif", byFirstName.get(0).student().getFirstName());

        // Soyad (Türkçe Ç/ç eşleşmesi)
        List<StudentOverview> byLastName = studentService.searchStudents(
                new StudentLastNameSearchStrategy(), "çelik");
        assertEquals(1, byLastName.size());
        assertEquals("Zeynep", byLastName.get(0).student().getFirstName());

        // Öğrenci numarası
        List<StudentOverview> byNumber = studentService.searchStudents(
                new StudentNumberSearchStrategy(), "0002");
        assertEquals(1, byNumber.size());
        assertEquals("Mehmet", byNumber.get(0).student().getFirstName());

        // Oda numarası (yerleştirilmemiş öğrencilerde hata vermeden yalnızca 101'deki öğrenci gelir)
        List<StudentOverview> byRoom = studentService.searchStudents(
                new StudentRoomNumberSearchStrategy(), "101");
        assertEquals(1, byRoom.size());
        assertEquals("Ahmet", byRoom.get(0).student().getFirstName());
        assertEquals("A Blok - 101", byRoom.get(0).roomDisplay());
    }

    @Test
    void studentWithActivePlacementCannotBeDeleted() {
        Room room101 = roomService.listRooms().get(0);
        StudentOverview student = studentService.listStudents().get(0);
        insertPlacement(student.student().getId(), room101.getId(), "2026-09-01", null);

        assertThrows(ValidationException.class,
                () -> studentService.deleteStudent(student.student().getId()));
    }

    @Test
    void staffCanViewStudentLeaveHistory() {
        long studentId = studentService.listStudents().get(0).student().getId();
        insertLeaveRequest(studentId, "2026-04-10", "2026-04-12", "Aile ziyareti",
                "APPROVED", "İyi yolculuklar", "2026-04-08 14:00:00");
        insertLeaveRequest(studentId, "2026-05-01", "2026-05-03", "Sağlık kontrolü",
                "PENDING", null, null);

        List<LeaveSummary> history = studentService.getStudentLeaveHistory(studentId);
        assertEquals(2, history.size());
        assertEquals("Beklemede", history.get(0).statusDisplayName());
        assertEquals("Onaylandı", history.get(1).statusDisplayName());
        assertEquals("İyi yolculuklar", history.get(1).staffNote());
    }

    @Test
    void studentOrLoggedOutUserCannotManageStudents() {
        session.logout();
        assertThrows(AccessDeniedException.class, studentService::listStudents);

        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        assertThrows(AccessDeniedException.class, studentService::listStudents);
        assertThrows(AccessDeniedException.class, () -> studentService.deleteStudent(1L));
    }

    @Test
    void updateStudentRejectsConflictsAndKeepsRecordUnchanged() {
        // PER-2, CLAUDE.md §9: Güncellemede de giriş bilgileri başka bir hesapla çakışamaz.
        StudentOverview mehmet = findByStudentNo("2024010002");
        long id = mehmet.student().getId();
        Student before = mehmet.student();

        // Kullanıcı adı büyük/küçük harf duyarsız benzersizdir.
        assertValidation("Bu kullanıcı adı zaten kullanılıyor.", () -> studentService.updateStudent(
                id, "OGRENCI1", "ogrenci2@ornek.edu.tr", "",
                "Mehmet", "Demir", "0555 000 00 02", "2024010002", "Edirne"));
        assertValidation("Bu e-posta adresi zaten kayıtlı.", () -> studentService.updateStudent(
                id, "ogrenci2", "ogrenci1@ornek.edu.tr", "",
                "Mehmet", "Demir", "0555 000 00 02", "2024010002", "Edirne"));
        assertValidation("Bu e-posta adresi zaten kayıtlı.", () -> studentService.updateStudent(
                id, "ogrenci2", "OGRENCI1@ornek.edu.tr", "",
                "Mehmet", "Demir", "0555 000 00 02", "2024010002", "Edirne"));
        assertValidation("Bu öğrenci numarası zaten kayıtlı.", () -> studentService.updateStudent(
                id, "ogrenci2", "ogrenci2@ornek.edu.tr", "",
                "Mehmet", "Demir", "0555 000 00 02", "2024010001", "Edirne"));
        // Yeni şifre girildiyse en az 6 karakter olmalı (diğer alanlar değişse bile hiçbiri kaydedilmez).
        assertValidation("Şifre en az 6 karakter olmalıdır.", () -> studentService.updateStudent(
                id, "mehmet", "mehmet@ornek.edu.tr", "12345",
                "Mehmet", "Demir", "0555 999 99 99", "2024010002", "Ankara"));
        // Olmayan öğrenci.
        assertValidation("Güncellenecek öğrenci bulunamadı.", () -> studentService.updateStudent(
                9999L, "hayalet", "hayalet@ornek.edu.tr", "",
                "Hayalet", "Öğrenci", null, "2024019999", null));

        // Reddedilen güncellemelerden sonra kayıt aynen korunmalı.
        Student after = studentService.getStudentDetail(id).student();
        assertEquals(before.getUsername(), after.getUsername());
        assertEquals(before.getEmail(), after.getEmail());
        assertEquals(before.getFirstName(), after.getFirstName());
        assertEquals(before.getLastName(), after.getLastName());
        assertEquals(before.getPhone(), after.getPhone());
        assertEquals(before.getStudentNo(), after.getStudentNo());
        assertEquals(before.getAddress(), after.getAddress());
        assertEquals("ogrenci2", after.getUsername());
        assertEquals("Edirne", after.getAddress());

        // Şifre de değişmemiş olmalı: eski şifreyle giriş hâlâ çalışır.
        session.logout();
        assertEquals(id, authService.login("ogrenci2", DEMO_STUDENT_PASSWORD).getId());
    }

    @Test
    void createStudentNamespaceEdgeCases() {
        // CLAUDE.md §9: kullanıcı adı / e-posta / öğrenci no ad alanları ayrık kalmalı; her ihlal
        // DB kısıtına (DataAccessException) düşmeden servis katmanında ValidationException ile yakalanmalı.

        // Kullanıcı adı: en az 3 karakter.
        assertValidation("Kullanıcı adı en az 3 karakter olmalıdır.", () -> studentService.createStudent(
                "ab", "ab@ornek.edu.tr", "Sifre123", "Ali", "Can", null, "2024010099", null));
        // Personel hesabının kullanıcı adı (büyük/küçük harf duyarsız) öğrenciye verilemez.
        assertValidation("Bu kullanıcı adı zaten kullanılıyor.", () -> studentService.createStudent(
                "PERSONEL", "yeni@ornek.edu.tr", "Sifre123", "Ali", "Can", null, "2024010099", null));
        // Yalnızca rakamdan oluşan kullanıcı adı öğrenci no ile karışırdı.
        assertValidation("Kullanıcı adı bir harf ile başlamalıdır.", () -> studentService.createStudent(
                "2024010099", "yeni@ornek.edu.tr", "Sifre123", "Ali", "Can", null, "2024010099", null));
        // '@' içeren kullanıcı adı e-posta ile karışırdı.
        assertValidation("Kullanıcı adı '@' karakteri içeremez.", () -> studentService.createStudent(
                "ali@can", "yeni@ornek.edu.tr", "Sifre123", "Ali", "Can", null, "2024010099", null));

        // Personelin e-postası (büyük/küçük harf duyarsız) öğrenciye verilemez.
        assertValidation("Bu e-posta adresi zaten kayıtlı.", () -> studentService.createStudent(
                "alican", "PERSONEL@ornek.edu.tr", "Sifre123", "Ali", "Can", null, "2024010099", null));
        // Biçimce hatalı e-postalar.
        for (String badEmail : List.of("a@@b.com", "@ornek.edu.tr", "a@ornek", "a@ornek.")) {
            assertValidation("Geçerli bir e-posta adresi girin.", () -> studentService.createStudent(
                    "alican", badEmail, "Sifre123", "Ali", "Can", null, "2024010099", null));
        }

        // Öğrenci numarası boşluk içeremez (yalnızca rakam).
        assertValidation("Öğrenci numarası yalnızca rakamlardan oluşmalıdır.", () -> studentService.createStudent(
                "alican", "yeni@ornek.edu.tr", "Sifre123", "Ali", "Can", null, "2024 0100", null));

        // Hiçbir geçersiz kayıt eklenmemiş olmalı.
        assertEquals(4, studentService.listStudents().size());
    }

    private StudentOverview findByStudentNo(String studentNo) {
        return studentService.listStudents().stream()
                .filter(o -> o.student().getStudentNo().equals(studentNo))
                .findFirst()
                .orElseThrow();
    }

    private static void assertValidation(String expectedMessage, Executable action) {
        ValidationException e = assertThrows(ValidationException.class, action);
        assertEquals(expectedMessage, e.getMessage());
    }

    private void insertPlacement(long studentId, long roomId, String startDate, String endDate) {
        database.inTransaction(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement(
                    "INSERT INTO placements (student_id, room_id, start_date, end_date) VALUES (?, ?, ?, ?)")) {
                stmt.setLong(1, studentId);
                stmt.setLong(2, roomId);
                stmt.setString(3, startDate);
                stmt.setString(4, endDate);
                stmt.executeUpdate();
            }
            return null;
        });
    }

    private void insertLeaveRequest(long studentId, String startDate, String endDate, String reason,
                                    String status, String staffNote, String decidedAt) {
        database.inTransaction(connection -> {
            try (PreparedStatement stmt = connection.prepareStatement("""
                    INSERT INTO leave_requests (student_id, start_date, end_date, reason, status, staff_note, decided_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?)""")) {
                stmt.setLong(1, studentId);
                stmt.setString(2, startDate);
                stmt.setString(3, endDate);
                stmt.setString(4, reason);
                stmt.setString(5, status);
                stmt.setString(6, staffNote);
                stmt.setString(7, decidedAt);
                stmt.executeUpdate();
            }
            return null;
        });
    }
}