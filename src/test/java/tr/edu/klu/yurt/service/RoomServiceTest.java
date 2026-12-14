package tr.edu.klu.yurt.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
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

    @Test
    void roomWithOnlyHistoricalPlacementsCannotBeDeleted() {
        // ORT-1, ORT-5: Aktif öğrencisi olmayan ama geçmiş yerleşim kaydı bulunan oda silinemez;
        // aksi halde öğrencinin yerleşim geçmişi (FK ile bağlı kayıtlar) kaybolurdu.
        Building cBlok = roomService.createBuilding("C Blok", null);
        Room room = roomService.createRoom(cBlok.getId(), "301", 2, null);
        long studentId = new StudentDao(database).findAll().get(0).student().getId();

        // Sonlandırılmış (bitiş tarihi dolu) bir yerleşim kaydı ekle.
        insertPlacement(studentId, room.getId(), "2026-09-01", "2026-09-10");

        Room reloaded = findRoom(room.getId());
        assertEquals(0, reloaded.getOccupiedCount());

        assertValidation("Bu odaya ait geçmiş yerleştirme kayıtları bulunduğu için silinemez.",
                () -> roomService.deleteRoom(room.getId()));
        assertTrue(roomService.listRooms().stream().anyMatch(r -> r.getId() == room.getId()));

        // Odası silinemeyen bina da silinemez.
        assertValidation("Bu binaya bağlı 1 oda bulunduğu için silinemez. Önce odaları silin veya taşıyın.",
                () -> roomService.deleteBuilding(cBlok.getId()));
        assertTrue(roomService.listBuildings().stream().anyMatch(b -> b.getId() == cBlok.getId()));
    }

    @Test
    void updatesRejectDuplicatesAndMissingRecords() {
        // PER-5 / PER-6: Güncellemede benzersizlik ve kayıt varlığı denetlenir.
        Building aBlok = findBuilding("A Blok");
        Building cBlok = roomService.createBuilding("C Blok", "Kampüs");
        Room r301 = roomService.createRoom(cBlok.getId(), "301", 2, null);
        Room r302 = roomService.createRoom(cBlok.getId(), "302", 2, "Balkonlu");

        String duplicateRoomNo = "Seçilen binada bu oda numarası zaten kayıtlı.";
        // Aynı binada başka bir odanın numarasına geçilemez.
        assertValidation(duplicateRoomNo,
                () -> roomService.updateRoom(r302.getId(), cBlok.getId(), "301", 2, null));
        // Başka binaya taşınırken o binadaki mevcut oda numarası da kullanılamaz (A Blok'ta 101 var).
        assertValidation(duplicateRoomNo,
                () -> roomService.updateRoom(r302.getId(), aBlok.getId(), "101", 2, null));

        // Olmayan oda / olmayan bina.
        assertValidation("Güncellenecek oda bulunamadı.",
                () -> roomService.updateRoom(9999L, cBlok.getId(), "999", 2, null));
        assertValidation("Seçilen bina bulunamadı.",
                () -> roomService.updateRoom(r302.getId(), 9999L, "302", 2, null));
        assertValidation("Seçilen bina bulunamadı.",
                () -> roomService.createRoom(9999L, "1", 1, null));

        // Bina adı büyük/küçük harf duyarsız benzersizdir.
        assertValidation("Bu isimde başka bir bina zaten kayıtlı.",
                () -> roomService.updateBuilding(cBlok.getId(), "b blok", null));
        // Binanın kendi adıyla güncellenmesi çakışma sayılmaz.
        Building updatedBuilding = roomService.updateBuilding(cBlok.getId(), "C Blok", "Yeni");
        assertEquals("C Blok", updatedBuilding.getName());
        assertEquals("Yeni", updatedBuilding.getAddress());

        // Kapasite güncellemede de en az 1 olmalıdır.
        assertValidation("Oda kapasitesi en az 1 olmalıdır.",
                () -> roomService.updateRoom(r302.getId(), cBlok.getId(), "302", 0, null));

        // Reddedilen güncellemeler odaları değiştirmemiş olmalı.
        Room unchanged302 = findRoom(r302.getId());
        assertEquals(cBlok.getId(), unchanged302.getBuildingId());
        assertEquals("302", unchanged302.getRoomNo());
        assertEquals(2, unchanged302.getCapacity());
        assertEquals("Balkonlu", unchanged302.getFeatures());
        assertEquals("301", findRoom(r301.getId()).getRoomNo());
    }

    @Test
    void listRoomsUsesTurkishCollationForBuildings() {
        // CLAUDE.md §9: SQLite ikili sıralar ("Ç" en sona düşer); liste Java'da Türkçe Collator ile sıralanmalı.
        for (String name : List.of("D Blok", "Ç Blok", "C Blok")) {
            Building building = roomService.createBuilding(name, null);
            roomService.createRoom(building.getId(), "101", 2, null);
        }

        List<String> buildingNames = roomService.listRooms().stream()
                .map(Room::getBuildingName)
                .distinct()
                .toList();
        assertEquals(List.of("A Blok", "B Blok", "C Blok", "Ç Blok", "D Blok"), buildingNames);
    }

    private Building findBuilding(String name) {
        return roomService.listBuildings().stream()
                .filter(b -> b.getName().equals(name))
                .findFirst()
                .orElseThrow();
    }

    private Room findRoom(long roomId) {
        return roomService.listRooms().stream()
                .filter(r -> r.getId() == roomId)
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
}