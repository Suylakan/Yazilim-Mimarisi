package tr.edu.klu.yurt.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.config.TestDatabase;
import tr.edu.klu.yurt.dao.PlacementDao;
import tr.edu.klu.yurt.dao.RoomDao;
import tr.edu.klu.yurt.dao.StudentDao;
import tr.edu.klu.yurt.dao.UserDao;
import tr.edu.klu.yurt.exception.AccessDeniedException;
import tr.edu.klu.yurt.exception.DataAccessException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.Building;
import tr.edu.klu.yurt.model.OccupancySummary;
import tr.edu.klu.yurt.model.Placement;
import tr.edu.klu.yurt.model.Room;
import tr.edu.klu.yurt.model.StudentOverview;
import tr.edu.klu.yurt.security.PasswordHasher;
import tr.edu.klu.yurt.session.SessionManager;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STAFF_PASSWORD;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STUDENT_PASSWORD;

class PlacementServiceTest {

    /** Testlerin bugünü: gerçek tarihten bağımsız, deterministik. */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);
    private static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");
    private static final Clock FIXED_CLOCK = Clock.fixed(TODAY.atTime(10, 0).atZone(ZONE).toInstant(), ZONE);

    @TempDir
    Path tempDir;

    private TestDatabase database;
    private AuthService authService;
    private StudentService studentService;
    private PlacementService placementService;
    private final SessionManager session = SessionManager.getInstance();

    @BeforeEach
    void setUp() {
        database = TestDatabase.create(tempDir);
        new DemoDataSeeder(database).seedIfEmpty();
        authService = new AuthService(new UserDao(database), new PasswordHasher(), session);
        studentService = new StudentService(database, session);
        placementService = new PlacementService(database, session, FIXED_CLOCK);
        authService.login("personel", DEMO_STAFF_PASSWORD);
    }

    @AfterEach
    void tearDown() {
        session.logout();
    }

    @Test
    void assignStudentAndVerifyOccupancySummaryUpdates() {
        OccupancySummary initial = placementService.getOccupancySummary();
        assertEquals(5, initial.totalRooms());
        assertEquals(0, initial.fullRooms());
        assertEquals(12, initial.totalCapacity());
        assertEquals(0, initial.occupiedBeds());

        Room singleRoom = findRoom("B Blok", "102"); // kapasite 1
        Room doubleRoom = findRoom("A Blok", "101"); // kapasite 2
        List<StudentOverview> students = studentService.listStudents();

        Placement p1 = placementService.assignStudentToRoom(
                students.get(0).student().getId(), singleRoom.getId(), LocalDate.of(2026, 9, 1));
        Placement p2 = placementService.assignStudentToRoom(
                students.get(1).student().getId(), doubleRoom.getId(), LocalDate.of(2026, 9, 1));

        assertTrue(p1.isActive());
        assertEquals("B Blok - 102", p1.getRoomLabel());
        assertEquals(2, placementService.listActivePlacements().size());
        assertEquals(1, placementService.listActivePlacementsByRoom(singleRoom.getId()).size());
        assertEquals(1, placementService.listActivePlacementsByRoom(doubleRoom.getId()).size());

        OccupancySummary after = placementService.getOccupancySummary();
        assertEquals(1, after.fullRooms());
        assertEquals(2, after.occupiedBeds());
        assertEquals(10, after.availableBeds());
        assertNotNull(p2.getStudentFullName());
    }

    @Test
    void assignToFullRoomIsRejected() {
        Room singleRoom = findRoom("B Blok", "102"); // kapasite 1
        List<StudentOverview> students = studentService.listStudents();

        placementService.assignStudentToRoom(
                students.get(0).student().getId(), singleRoom.getId(), LocalDate.of(2026, 9, 1));

        // Kapasitesi dolu odaya ikinci öğrenci yerleştirilemez (PRJ-2 B.8).
        ValidationException ex = assertThrows(ValidationException.class, () ->
                placementService.assignStudentToRoom(
                        students.get(1).student().getId(), singleRoom.getId(), LocalDate.of(2026, 9, 2)));
        assertTrue(ex.getMessage().contains("kapasitesi dolu"));
        assertEquals(1, placementService.listActivePlacementsByRoom(singleRoom.getId()).size());
    }

    @Test
    void studentCannotBeActiveInTwoRoomsAtOnce() {
        Room roomA = findRoom("A Blok", "101");
        Room roomB = findRoom("A Blok", "102");
        long studentId = studentService.listStudents().get(0).student().getId();

        placementService.assignStudentToRoom(studentId, roomA.getId(), LocalDate.of(2026, 9, 1));

        // Aktif yerleşimi olan öğrenci ikinci bir odaya doğrudan yerleştirilemez (PRJ-2 B.9).
        assertThrows(ValidationException.class, () ->
                placementService.assignStudentToRoom(studentId, roomB.getId(), LocalDate.of(2026, 9, 5)));
    }

    @Test
    void overlappingDateWithEndedPlacementIsRejected() {
        Room roomA = findRoom("A Blok", "101");
        Room roomB = findRoom("A Blok", "102");
        long studentId = studentService.listStudents().get(0).student().getId();

        placementService.assignStudentToRoom(studentId, roomA.getId(), LocalDate.of(2026, 9, 1));
        placementService.endActivePlacement(studentId, LocalDate.of(2026, 9, 20));

        // 01-20 Eylül aralığıyla çakışan 15 Eylül başlangıçlı yerleştirme reddedilir (PRJ-2 B.9).
        assertThrows(ValidationException.class, () ->
                placementService.assignStudentToRoom(studentId, roomB.getId(), LocalDate.of(2026, 9, 15)));

        // Çıkış gününde veya sonrasında yeni yerleştirme geçerlidir.
        Placement next = placementService.assignStudentToRoom(studentId, roomB.getId(), LocalDate.of(2026, 9, 20));
        assertTrue(next.isActive());
        assertEquals(roomB.getId(), next.getRoomId());
    }

    @Test
    void transferStudentAtomicallyMovesStudentAndUpdatesBothRooms() {
        Room singleRoom = findRoom("B Blok", "102"); // kapasite 1
        Room targetRoom = findRoom("A Blok", "101"); // kapasite 2
        List<StudentOverview> students = studentService.listStudents();
        long s1 = students.get(0).student().getId();
        long s2 = students.get(1).student().getId();

        placementService.assignStudentToRoom(s1, singleRoom.getId(), LocalDate.of(2026, 9, 1));

        // Aynı odaya veya başlangıçtan önceki tarihe transfer reddedilir.
        assertThrows(ValidationException.class, () ->
                placementService.transferStudent(s1, singleRoom.getId(), LocalDate.of(2026, 10, 1)));
        assertThrows(ValidationException.class, () ->
                placementService.transferStudent(s1, targetRoom.getId(), LocalDate.of(2026, 8, 15)));

        // Atomik oda değişikliği: eski oda boşalır, yeni oda dolar.
        Placement moved = placementService.transferStudent(s1, targetRoom.getId(), LocalDate.of(2026, 10, 1));
        assertTrue(moved.isActive());
        assertEquals(targetRoom.getId(), moved.getRoomId());
        assertEquals(0, placementService.listActivePlacementsByRoom(singleRoom.getId()).size());
        assertEquals(1, placementService.listActivePlacementsByRoom(targetRoom.getId()).size());

        // Öğrencinin tarihçesinde 1 aktif + 1 sonlandırılmış kayıt bulunur.
        List<Placement> history = placementService.listPlacementsByStudent(s1);
        assertEquals(2, history.size());
        assertNull(history.get(0).getEndDate());
        assertEquals(LocalDate.of(2026, 10, 1), history.get(1).getEndDate());

        // Dolu odaya transfer reddedilir ve öğrencinin mevcut yerleşimi bozulmaz.
        placementService.assignStudentToRoom(s2, singleRoom.getId(), LocalDate.of(2026, 10, 2));
        assertThrows(ValidationException.class, () ->
                placementService.transferStudent(s1, singleRoom.getId(), LocalDate.of(2026, 10, 5)));
        assertEquals(targetRoom.getId(), placementService.listActivePlacementsByRoom(targetRoom.getId()).get(0).getRoomId());
    }

    @Test
    void endActivePlacementFreesRoomAndAllowsReassignment() {
        Room room = findRoom("A Blok", "101");
        long studentId = studentService.listStudents().get(0).student().getId();

        placementService.assignStudentToRoom(studentId, room.getId(), LocalDate.of(2026, 9, 1));

        // Başlangıç tarihinden önceki çıkış tarihi reddedilir.
        assertThrows(ValidationException.class, () ->
                placementService.endActivePlacement(studentId, LocalDate.of(2026, 8, 31)));

        Placement ended = placementService.endActivePlacement(studentId, LocalDate.of(2026, 9, 10));
        assertFalse(ended.isActive());
        assertEquals(LocalDate.of(2026, 9, 10), ended.getEndDate());
        assertEquals(0, placementService.listActivePlacementsByRoom(room.getId()).size());
    }

    @Test
    void studentOrLoggedOutUserCannotManagePlacements() {
        session.logout();
        assertThrows(AccessDeniedException.class, placementService::listActivePlacements);

        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        assertThrows(AccessDeniedException.class, placementService::listActivePlacements);
        assertThrows(AccessDeniedException.class, placementService::getOccupancySummary);
    }

    @Test
    void futureExitOrTransferDateIsRejectedSoCapacityCannotBeBypassed() {
        Room doubleRoom = findRoom("A Blok", "101"); // kapasite 2
        Room otherRoom = findRoom("A Blok", "102");
        List<StudentOverview> students = studentService.listStudents();
        long s1 = students.get(0).student().getId();
        long s2 = students.get(1).student().getId();
        long s3 = students.get(2).student().getId();
        placementService.assignStudentToRoom(s1, doubleRoom.getId(), LocalDate.of(2026, 12, 1));
        placementService.assignStudentToRoom(s2, doubleRoom.getId(), LocalDate.of(2026, 12, 1));

        // İleri tarihli çıkış/oda değişikliği yatağı bugünden boşaltırdı (PRJ-2 B.8 / SYS-4).
        ValidationException exit = assertThrows(ValidationException.class,
                () -> placementService.endActivePlacement(s1, TODAY.plusDays(30)));
        assertTrue(exit.getMessage().contains("bugünden sonraki"));
        assertThrows(ValidationException.class,
                () -> placementService.transferStudent(s1, otherRoom.getId(), TODAY.plusDays(1)));

        // Oda hâlâ 2/2 dolu: üçüncü öğrenci yerleştirilemez.
        assertEquals(2, placementService.listActivePlacementsByRoom(doubleRoom.getId()).size());
        ValidationException full = assertThrows(ValidationException.class,
                () -> placementService.assignStudentToRoom(s3, doubleRoom.getId(), TODAY));
        assertTrue(full.getMessage().contains("kapasitesi dolu"));

        // Bugün kaydedilen çıkış geçerlidir ve yatağı boşaltır.
        Placement ended = placementService.endActivePlacement(s1, TODAY);
        assertEquals(TODAY, ended.getEndDate());
        assertTrue(placementService.assignStudentToRoom(s3, doubleRoom.getId(), TODAY).isActive());
    }

    @Test
    void futureStartIsRejectedAndLegacyFuturePlacementCanBeClosedOnItsStartDate() {
        Room room = findRoom("A Blok", "101");
        List<StudentOverview> students = studentService.listStudents();
        long sid = students.get(0).student().getId();

        // Yerleştirme de "gerçekleştiği gün" kaydedilir: ileri tarihli başlangıç reddedilir, bugün geçerlidir.
        ValidationException future = assertThrows(ValidationException.class,
                () -> placementService.assignStudentToRoom(sid, room.getId(), TODAY.plusDays(1)));
        assertTrue(future.getMessage().contains("bugünden sonraki"));
        assertTrue(placementService.assignStudentToRoom(sid, room.getId(), TODAY).isActive());

        // Kural eklenmeden önce kaydedilmiş, başlangıcı ileri tarihli bir yerleşim: başlangıç gününde
        // kapatılabilmeli (aksi hâlde o güne kadar ne sonlandırılabilir ne de taşınabilirdi).
        long other = students.get(1).student().getId();
        LocalDate legacyStart = TODAY.plusDays(10);
        database.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO placements (student_id, room_id, start_date) VALUES (?, ?, ?)")) {
                statement.setLong(1, other);
                statement.setLong(2, room.getId());
                statement.setString(3, legacyStart.toString());
                return statement.executeUpdate();
            }
        });
        assertThrows(ValidationException.class,
                () -> placementService.endActivePlacement(other, legacyStart.plusDays(1)));
        Placement closed = placementService.endActivePlacement(other, legacyStart);
        assertEquals(legacyStart, closed.getEndDate());
        assertEquals(1, placementService.listActivePlacementsByRoom(room.getId()).size(), "yalnızca bugünkü yerleşim kalır");
    }

    @Test
    void transferIsRolledBackWhenSecondStepFails() {
        Room source = findRoom("A Blok", "101");
        Room target = findRoom("B Blok", "101");
        long s1 = studentService.listStudents().get(0).student().getId();
        placementService.assignStudentToRoom(s1, source.getId(), LocalDate.of(2026, 9, 1));

        // Yeni yerleşim kaydı eklenirken hata veren DAO: eski yerleşimin kapatılması da geri alınmalı (SYS-6).
        PlacementDao failingDao = new PlacementDao(database) {
            @Override
            public long insert(Connection connection, Placement placement) {
                throw new DataAccessException("Test: ekleme başarısız", new SQLException("boom"));
            }
        };
        PlacementService failing = new PlacementService(database, failingDao, new RoomDao(database),
                new StudentDao(database), session, FIXED_CLOCK);

        assertThrows(DataAccessException.class,
                () -> failing.transferStudent(s1, target.getId(), LocalDate.of(2026, 10, 1)));

        List<Placement> history = placementService.listPlacementsByStudent(s1);
        assertEquals(1, history.size());
        assertNull(history.get(0).getEndDate(), "eski yerleşim açık kalmalı");
        assertEquals(source.getId(), history.get(0).getRoomId());
        assertEquals(1, placementService.listActivePlacementsByRoom(source.getId()).size());
        assertEquals(0, placementService.listActivePlacementsByRoom(target.getId()).size());
    }

    @Test
    void placementOperationsRejectInvalidInputWithTurkishMessages() {
        Room room101 = findRoom("A Blok", "101");
        Room room102 = findRoom("A Blok", "102");
        long sid = studentService.listStudents().get(0).student().getId();
        LocalDate day = LocalDate.of(2026, 9, 1);

        assertMessage("Seçilen öğrenci bulunamadı.", () -> placementService.assignStudentToRoom(9999, room101.getId(), day));
        assertMessage("Seçilen oda bulunamadı.", () -> placementService.assignStudentToRoom(sid, 9999, day));
        assertMessage("Yerleştirme başlangıç tarihi boş bırakılamaz.",
                () -> placementService.assignStudentToRoom(sid, room101.getId(), null));
        ValidationException noActive = assertThrows(ValidationException.class,
                () -> placementService.transferStudent(sid, room102.getId(), day));
        assertTrue(noActive.getMessage().contains("aktif bir oda yerleşimi bulunmuyor"));
        assertThrows(ValidationException.class, () -> placementService.endActivePlacement(sid, day));
        assertMessage("Çıkış tarihi boş bırakılamaz.", () -> placementService.endActivePlacement(sid, null));

        placementService.assignStudentToRoom(sid, room101.getId(), day);
        assertMessage("Hedef oda bulunamadı.", () -> placementService.transferStudent(sid, 9999, day.plusDays(5)));
        assertMessage("Oda değişikliği tarihi boş bırakılamaz.",
                () -> placementService.transferStudent(sid, room102.getId(), null));

        // 01–20 Eylül konaklamasından ÖNCE başlayan açık uçlu yerleşim de çakışır (PRJ-2 B.9).
        placementService.endActivePlacement(sid, LocalDate.of(2026, 9, 20));
        int before = placementService.listAllPlacements().size();
        assertThrows(ValidationException.class,
                () -> placementService.assignStudentToRoom(sid, room102.getId(), LocalDate.of(2026, 8, 1)));
        assertEquals(before, placementService.listAllPlacements().size());
    }

    @Test
    void activePlacementsAreSortedWithTurkishCollation() {
        RoomService roomService = new RoomService(database, session);
        List<StudentOverview> students = studentService.listStudents();
        String[] buildings = {"D Blok", "Ç Blok", "C Blok"};
        for (int i = 0; i < buildings.length; i++) {
            Building building = roomService.createBuilding(buildings[i], null);
            Room room = roomService.createRoom(building.getId(), "101", 1, null);
            placementService.assignStudentToRoom(students.get(i).student().getId(), room.getId(),
                    LocalDate.of(2026, 9, 1));
        }

        // İkili (binary) sıralama Ç'yi D'den sonraya koyardı.
        List<String> order = placementService.listActivePlacements().stream()
                .map(Placement::getBuildingName)
                .toList();
        assertEquals(List.of("C Blok", "Ç Blok", "D Blok"), order);
    }

    private static void assertMessage(String expected, Executable call) {
        ValidationException ex = assertThrows(ValidationException.class, call);
        assertEquals(expected, ex.getMessage());
    }

    private Room findRoom(String buildingName, String roomNo) {
        return placementService.listRoomsWithOccupancy().stream()
                .filter(r -> r.getBuildingName().equals(buildingName) && r.getRoomNo().equals(roomNo))
                .findFirst()
                .orElseThrow();
    }
}