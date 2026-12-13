package tr.edu.klu.yurt.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.config.TestDatabase;
import tr.edu.klu.yurt.model.Placement;
import tr.edu.klu.yurt.model.RoommateInfo;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.security.PasswordHasher;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@link StudentPortalDao} profil güncelleme, aktif oda ve oda arkadaşı gizlilik sorgularını doğrular. */
class StudentPortalDaoTest {

    @TempDir
    Path tempDir;

    private TestDatabase database;
    private StudentPortalDao portalDao;
    private PlacementDao placementDao;
    private long student1Id;
    private long student2Id;
    private long student3Id;
    private long staffId;

    @BeforeEach
    void setUp() {
        database = TestDatabase.create(tempDir);
        new DemoDataSeeder(database).seedIfEmpty();
        portalDao = new StudentPortalDao(database);
        placementDao = new PlacementDao(database);

        List<User> users = new UserDao(database).findAll();
        student1Id = idOf(users, "ogrenci1");
        student2Id = idOf(users, "ogrenci2");
        student3Id = idOf(users, "ogrenci3");
        staffId = idOf(users, "personel");
    }

    @Test
    void updatesOnlyAllowedProfileFieldsAndProtectsStaffAccounts() {
        boolean updated = database.inTransaction(conn -> portalDao.updateOwnProfile(
                conn, student1Id, "yeni.ahmet@ornek.edu.tr", "0555 111 22 33", "Kırklareli Merkez"));
        assertTrue(updated);

        Student refreshed = portalDao.findOwnProfile(student1Id).orElseThrow();
        assertEquals("yeni.ahmet@ornek.edu.tr", refreshed.getEmail());
        assertEquals("0555 111 22 33", refreshed.getPhone());
        assertEquals("Kırklareli Merkez", refreshed.getAddress());
        // Kimlik alanları değişmeden korunmalı
        assertEquals("ogrenci1", refreshed.getUsername());
        assertEquals("Ahmet", refreshed.getFirstName());
        assertEquals("Kaya", refreshed.getLastName());
        assertEquals("2024010001", refreshed.getStudentNo());

        // Personel hesabı student profili olarak okunamaz/güncellenemez
        assertTrue(portalDao.findOwnProfile(staffId).isEmpty());
        boolean staffUpdated = database.inTransaction(conn ->
                portalDao.updateOwnProfile(conn, staffId, "x@ornek.edu.tr", null, null));
        assertFalse(staffUpdated);

        // E-posta çakışma kontrolü (kendisi hariç, büyük/küçük harf duyarsız)
        boolean ownEmailConflict = database.inTransaction(conn ->
                portalDao.existsOtherUserByEmail(conn, "YENI.AHMET@ORNEK.EDU.TR", student1Id));
        boolean otherEmailConflict = database.inTransaction(conn ->
                portalDao.existsOtherUserByEmail(conn, "ogrenci2@ornek.edu.tr", student1Id));
        assertFalse(ownEmailConflict);
        assertTrue(otherEmailConflict);
    }

    @Test
    void readsAndUpdatesOwnPasswordCredentials() {
        PasswordHasher hasher = new PasswordHasher();
        LoginCredentials before = database.inTransaction(conn ->
                portalDao.findPasswordCredentials(conn, student1Id)).orElseThrow();
        assertTrue(hasher.verify(DemoDataSeeder.DEMO_STUDENT_PASSWORD, before.passwordHash(), before.salt()));

        var newHashed = hasher.hash("YeniSifre123");
        boolean changed = database.inTransaction(conn ->
                portalDao.updateOwnPassword(conn, student1Id, newHashed));
        assertTrue(changed);

        LoginCredentials after = database.inTransaction(conn ->
                portalDao.findPasswordCredentials(conn, student1Id)).orElseThrow();
        assertTrue(hasher.verify("YeniSifre123", after.passwordHash(), after.salt()));
    }

    @Test
    void returnsActiveRoomAndOnlyCurrentRoommatesExcludingSelfEndedAndOtherRooms() {
        // Başlangıçta yerleşim yok
        assertTrue(portalDao.findActiveRoomByStudentId(student1Id).isEmpty());

        // student1 ve student2 aynı odada (room 1 = A Blok 101); student3 başka odada (room 2 = A Blok 102)
        // ayrıca student3'ün room 1'de bitmiş eski bir yerleşimi olsun
        database.inTransaction(conn -> {
            placementDao.insert(conn, new Placement(0, student1Id, 1L, LocalDate.of(2026, 9, 10), null));
            placementDao.insert(conn, new Placement(0, student2Id, 1L, LocalDate.of(2026, 9, 12), null));
            placementDao.insert(conn, new Placement(0, student3Id, 1L, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 5)));
            placementDao.insert(conn, new Placement(0, student3Id, 2L, LocalDate.of(2026, 9, 6), null));
            return null;
        });

        Optional<StudentPortalDao.ActiveRoomRow> roomOpt = portalDao.findActiveRoomByStudentId(student1Id);
        assertTrue(roomOpt.isPresent());
        StudentPortalDao.ActiveRoomRow room = roomOpt.get();
        assertEquals(1L, room.roomId());
        assertEquals("A Blok", room.buildingName());
        assertEquals("101", room.roomNo());
        assertEquals(2, room.capacity());
        assertEquals(2, room.occupiedCount());
        assertEquals(LocalDate.of(2026, 9, 10), room.placedSince());

        // Oda arkadaşları listesinde yalnızca student2 olmalı (ne student1'in kendisi ne de student3)
        List<RoommateInfo> roommates = portalDao.findRoommatesInRoom(room.roomId(), student1Id);
        assertEquals(1, roommates.size());
        assertEquals("Mehmet Demir", roommates.get(0).fullName());
        assertEquals(LocalDate.of(2026, 9, 12), roommates.get(0).placedSince());
    }

    private static long idOf(List<User> users, String username) {
        return users.stream()
                .filter(u -> username.equals(u.getUsername()))
                .findFirst()
                .orElseThrow()
                .getId();
    }
}
