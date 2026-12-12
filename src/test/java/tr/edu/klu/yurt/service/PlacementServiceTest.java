package tr.edu.klu.yurt.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.config.TestDatabase;
import tr.edu.klu.yurt.dao.UserDao;
import tr.edu.klu.yurt.exception.AccessDeniedException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.OccupancySummary;
import tr.edu.klu.yurt.model.Placement;
import tr.edu.klu.yurt.model.Room;
import tr.edu.klu.yurt.model.StudentOverview;
import tr.edu.klu.yurt.security.PasswordHasher;
import tr.edu.klu.yurt.session.SessionManager;

import java.nio.file.Path;
import java.time.LocalDate;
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
        placementService = new PlacementService(database, session);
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

    private Room findRoom(String buildingName, String roomNo) {
        return placementService.listRoomsWithOccupancy().stream()
                .filter(r -> r.getBuildingName().equals(buildingName) && r.getRoomNo().equals(roomNo))
                .findFirst()
                .orElseThrow();
    }
}