package tr.edu.klu.yurt.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.config.TestDatabase;
import tr.edu.klu.yurt.dao.StudentDao;
import tr.edu.klu.yurt.exception.AccessDeniedException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.Building;
import tr.edu.klu.yurt.model.Room;
import tr.edu.klu.yurt.model.StudentOverview;
import tr.edu.klu.yurt.service.search.RoomBuildingSearchStrategy;
import tr.edu.klu.yurt.service.search.RoomNumberSearchStrategy;
import tr.edu.klu.yurt.session.SessionManager;

import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STAFF_PASSWORD;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STUDENT_PASSWORD;

class RoomServiceTest {

    @TempDir
    Path tempDir;

    private TestDatabase database;
    private AuthService authService;
    private RoomService roomService;
    private final SessionManager session = SessionManager.getInstance();

    @BeforeEach
    void setUp() {
        database = TestDatabase.create(tempDir);
        new DemoDataSeeder(database).seedIfEmpty();
        authService = new AuthService(
                new tr.edu.klu.yurt.dao.UserDao(database),
                new tr.edu.klu.yurt.security.PasswordHasher(),
                session);
        roomService = new RoomService(database, session);
        authService.login("personel", DEMO_STAFF_PASSWORD);
    }

    @AfterEach
    void tearDown() {
        session.logout();
    }

    @Test
    void buildingCrudAndTurkishSortingWork() {
        Building cBlok = roomService.createBuilding("Ç Blok", "Kuzey Kampüs");
        Building dBlok = roomService.createBuilding("D Blok", "Güney Kampüs");
        roomService.createBuilding("C Blok", "Merkez");

        List<String> names = roomService.listBuildings().stream().map(Building::getName).toList();
        // Türkçe sıralamada Ç, C ile D arasında yer almalıdır.
        assertEquals(List.of("A Blok", "B Blok", "C Blok", "Ç Blok", "D Blok"), names);

        Building updated = roomService.updateBuilding(cBlok.getId(), "Çınar Blok", "Yeni Adres");
        assertEquals("Çınar Blok", updated.getName());
        assertEquals("Yeni Adres", updated.getAddress());

        roomService.deleteBuilding(dBlok.getId());
        assertEquals(4, roomService.listBuildings().size());
    }

    @Test
    void duplicateBuildingNameAndDeletingBuildingWithRoomsAreRejected() {
        // seed.sql zaten "A Blok" ve odalarını ekler.
        assertThrows(ValidationException.class, () -> roomService.createBuilding("a blok", "Adres"));

        Building aBlok = roomService.listBuildings().stream()
                .filter(b -> b.getName().equals("A Blok"))
                .findFirst()
                .orElseThrow();

        assertThrows(ValidationException.class, () -> roomService.deleteBuilding(aBlok.getId()));
    }

    @Test
    void roomCrudAndDuplicateRoomNoCheckWork() {
        Building cBlok = roomService.createBuilding("C Blok", "Kampüs");

        Room created = roomService.createRoom(cBlok.getId(), "301", 3, "Balkonlu, Çalışma masası");
        assertEquals("C Blok", created.getBuildingName());
        assertEquals("301", created.getRoomNo());
        assertEquals(3, created.getCapacity());
        assertEquals(0, created.getOccupiedCount());

        // Aynı binada aynı oda numarası engellenir.
        assertThrows(ValidationException.class,
                () -> roomService.createRoom(cBlok.getId(), "301", 2, null));

        // Kapasite en az 1 olmalıdır.
        assertThrows(ValidationException.class,
                () -> roomService.createRoom(cBlok.getId(), "302", 0, null));

        Room updated = roomService.updateRoom(created.getId(), cBlok.getId(), "301A", 4, "Banyolu");
        assertEquals("301A", updated.getRoomNo());
        assertEquals(4, updated.getCapacity());
        assertEquals("Banyolu", updated.getFeatures());

        roomService.deleteRoom(created.getId());
        assertTrue(roomService.listRooms().stream().noneMatch(r -> r.getId() == created.getId()));
    }

    @Test
    void roomCapacityCannotDropBelowOccupiedCountAndOccupiedRoomCannotBeDeleted() {
        Room targetRoom = roomService.listRooms().stream()
                .filter(r -> r.getBuildingName().equals("A Blok") && r.getRoomNo().equals("102"))
                .findFirst()
                .orElseThrow();
        List<StudentOverview> students = new StudentDao(database).findAll();

        // İki öğrenciyi odaya aktif olarak yerleştir.
        insertPlacement(students.get(0).student().getId(), targetRoom.getId(), "2026-09-01", null);
        insertPlacement(students.get(1).student().getId(), targetRoom.getId(), "2026-09-01", null);

        // Odada 2 aktif öğrenci varken kapasite 1'e indirilemez.
        assertThrows(ValidationException.class,
                () -> roomService.updateRoom(targetRoom.getId(), targetRoom.getBuildingId(), "102", 1, "Özellik"));

        // Kapasite 2'ye indirmek (mevcut doluluğa eşit) geçerlidir.
        Room updated = roomService.updateRoom(targetRoom.getId(), targetRoom.getBuildingId(), "102", 2, "Özellik");
        assertEquals(2, updated.getCapacity());
        assertEquals(2, updated.getOccupiedCount());
        assertTrue(updated.isFull());

        // Aktif öğrencisi bulunan oda silinemez.
        assertThrows(ValidationException.class, () -> roomService.deleteRoom(targetRoom.getId()));
    }

    @Test
    void roomSearchStrategiesFilterByRoomNoAndBuilding() {
        List<Room> allRooms = roomService.searchRooms(new RoomNumberSearchStrategy(), "   ");
        assertEquals(5, allRooms.size());

        List<Room> byRoomNo = roomService.searchRooms(new RoomNumberSearchStrategy(), "101");
        assertEquals(2, byRoomNo.size());

        List<Room> byBuilding = roomService.searchRooms(new RoomBuildingSearchStrategy(), "a blok");
        assertEquals(3, byBuilding.size());
        assertTrue(byBuilding.stream().allMatch(r -> r.getBuildingName().equals("A Blok")));
    }

    @Test
    void studentOrLoggedOutUserCannotManageRooms() {
        session.logout();
        assertThrows(AccessDeniedException.class, roomService::listRooms);

        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        assertThrows(AccessDeniedException.class, roomService::listRooms);
        assertThrows(AccessDeniedException.class, () -> roomService.createBuilding("X Blok", null));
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
}