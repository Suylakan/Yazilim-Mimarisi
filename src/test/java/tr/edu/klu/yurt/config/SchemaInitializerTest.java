package tr.edu.klu.yurt.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Şemanın kurulduğunu ve veritabanı kısıtlarının iş kurallarını koruduğunu doğrular. */
class SchemaInitializerTest {

    private Connection connection;

    @BeforeEach
    void setUp() throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:", DatabaseManager.connectionProperties());
        new SchemaInitializer().initialize(connection);
    }

    @AfterEach
    void tearDown() throws SQLException {
        connection.close();
    }

    @Test
    void createsAllTablesAndSetsSchemaVersion() throws SQLException {
        for (String table : List.of("users", "students", "staff", "buildings", "rooms", "placements", "leave_requests")) {
            assertEquals(1, count("SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = '" + table + "'"),
                    table + " tablosu oluşturulmalı");
        }
        assertEquals(SchemaInitializer.SCHEMA_VERSION, SchemaInitializer.readUserVersion(connection));
    }

    @Test
    void seedsSampleBuildingsAndRoomsOnlyOnce() throws SQLException {
        int rooms = count("SELECT COUNT(*) FROM rooms");
        assertTrue(rooms > 0, "örnek odalar eklenmeli");

        new SchemaInitializer().initialize(connection);

        assertEquals(rooms, count("SELECT COUNT(*) FROM rooms"), "ikinci açılışta örnek veri tekrar eklenmemeli");
    }

    @Test
    void enforcesForeignKeys() {
        assertThrows(SQLException.class,
                () -> execute("INSERT INTO rooms (building_id, room_no, capacity) VALUES (9999, '999', 2)"));
    }

    @Test
    void rejectsRoomWithZeroCapacity() {
        assertThrows(SQLException.class,
                () -> execute("INSERT INTO rooms (building_id, room_no, capacity) VALUES (1, '999', 0)"));
    }

    @Test
    void rejectsDuplicateRoomNumberInSameBuilding() {
        assertThrows(SQLException.class,
                () -> execute("INSERT INTO rooms (building_id, room_no, capacity) VALUES (1, '101', 2)"));
    }

    @Test
    void rejectsLeaveRequestWhoseStartIsAfterEnd() throws SQLException {
        long studentId = insertStudent("ogr1", "2024001");
        assertThrows(SQLException.class, () -> execute(
                "INSERT INTO leave_requests (student_id, start_date, end_date, reason) "
                        + "VALUES (" + studentId + ", '2026-12-10', '2026-12-05', 'Aile ziyareti')"));
    }

    @Test
    void allowsOnlyOneActivePlacementPerStudent() throws SQLException {
        long studentId = insertStudent("ogr2", "2024002");
        execute("INSERT INTO placements (student_id, room_id, start_date) VALUES (" + studentId + ", 1, '2026-09-01')");

        assertThrows(SQLException.class, () -> execute(
                "INSERT INTO placements (student_id, room_id, start_date) VALUES (" + studentId + ", 2, '2026-10-01')"));

        // Eski yerleştirme kapatılınca yeni odaya yerleştirme yapılabilir (oda değişikliği).
        execute("UPDATE placements SET end_date = '2026-10-01' WHERE student_id = " + studentId);
        execute("INSERT INTO placements (student_id, room_id, start_date) VALUES (" + studentId + ", 2, '2026-10-01')");
        assertEquals(2, count("SELECT COUNT(*) FROM placements WHERE student_id = " + studentId));
    }

    @Test
    void rejectsInconsistentLeaveStatusAndDecision() throws SQLException {
        long studentId = insertStudent("ogr3", "2024003");
        String insert = "INSERT INTO leave_requests (student_id, start_date, end_date, reason, status, decided_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)";

        // Sonuçlanmış (onaylanmış) talebin karar zamanı boş olamaz.
        assertRejectedBy("CHECK constraint failed",
                () -> update(insert, studentId, "2026-12-20", "2026-12-22", "Aile ziyareti", "APPROVED", null),
                "onaylanan talepte decided_at boş olamaz");
        // Bekleyen talebin karar zamanı olamaz.
        assertRejectedBy("CHECK constraint failed",
                () -> update(insert, studentId, "2026-12-20", "2026-12-22", "Aile ziyareti", "PENDING",
                        "2026-12-13 10:00:00"),
                "bekleyen talepte decided_at dolu olamaz");
        // Tanımsız durum değeri reddedilir (decided_at dolu: yalnızca durum CHECK'i devreye girer).
        assertRejectedBy("CHECK constraint failed",
                () -> update(insert, studentId, "2026-12-20", "2026-12-22", "Aile ziyareti", "UNKNOWN",
                        "2026-12-13 10:00:00"),
                "tanımsız durum kabul edilmemeli");
        // Yalnızca boşluktan oluşan neden reddedilir.
        assertRejectedBy("CHECK constraint failed",
                () -> update(insert, studentId, "2026-12-20", "2026-12-22", "   ", "PENDING", null),
                "boş neden kabul edilmemeli");
        assertEquals(0, queryLong("SELECT COUNT(*) FROM leave_requests WHERE student_id = ?", studentId),
                "reddedilen kayıtlardan hiçbiri eklenmemeli");

        // Karar zamanı dolu iptal edilmiş talep tutarlıdır ve kabul edilir.
        assertEquals(1, update(insert, studentId, "2026-12-20", "2026-12-22", "Aile ziyareti", "CANCELLED",
                "2026-12-13 10:00:00"));
        assertEquals(1, queryLong(
                "SELECT COUNT(*) FROM leave_requests WHERE student_id = ? AND status = ?", studentId, "CANCELLED"));
    }

    @Test
    void rejectsPlacementEndingBeforeStart() throws SQLException {
        long studentId = insertStudent("ogr4", "2024004");
        long roomId = roomId("A Blok", "101");

        assertRejectedBy("CHECK constraint failed", () -> update(
                "INSERT INTO placements (student_id, room_id, start_date, end_date) VALUES (?, ?, ?, ?)",
                studentId, roomId, "2026-09-10", "2026-09-01"),
                "bitişi başlangıçtan önce olan yerleştirme kabul edilmemeli");
        assertEquals(0, queryLong("SELECT COUNT(*) FROM placements WHERE student_id = ?", studentId));
    }

    @Test
    void restrictsDeletingReferencedBuildingAndRoom() throws SQLException {
        long buildingId = queryLong("SELECT id FROM buildings WHERE name = ?", "A Blok");
        long roomId = roomId("A Blok", "101");

        // Odası olan bina silinemez (ON DELETE RESTRICT).
        assertRejectedBy("FOREIGN KEY constraint failed", () -> update("DELETE FROM buildings WHERE id = ?", buildingId),
                "odası olan bina silinmemeli");
        assertEquals(1, queryLong("SELECT COUNT(*) FROM buildings WHERE id = ?", buildingId));

        // Yerleştirme kaydı olan oda silinemez (ON DELETE RESTRICT).
        long studentId = insertStudent("ogr5", "2024005");
        update("INSERT INTO placements (student_id, room_id, start_date) VALUES (?, ?, ?)",
                studentId, roomId, "2026-09-01");
        assertRejectedBy("FOREIGN KEY constraint failed", () -> update("DELETE FROM rooms WHERE id = ?", roomId),
                "yerleştirme kaydı olan oda silinmemeli");
        assertEquals(1, queryLong("SELECT COUNT(*) FROM rooms WHERE id = ?", roomId));
        assertEquals(1, queryLong("SELECT COUNT(*) FROM placements WHERE room_id = ?", roomId));
    }

    @Test
    void cascadesStudentDeletionToPlacementsAndLeaves() throws SQLException {
        long studentId = insertStudent("ogr6", "2024006");
        long otherStudentId = insertStudent("ogr7", "2024007");
        long roomId = roomId("A Blok", "102");
        for (long id : new long[] {studentId, otherStudentId}) {
            update("INSERT INTO placements (student_id, room_id, start_date) VALUES (?, ?, ?)",
                    id, roomId, "2026-09-01");
            update("INSERT INTO leave_requests (student_id, start_date, end_date, reason) VALUES (?, ?, ?, ?)",
                    id, "2026-12-20", "2026-12-22", "Aile ziyareti");
        }

        assertEquals(1, update("DELETE FROM users WHERE id = ?", studentId));

        // Kullanıcı silinince öğrenci kaydı, yerleştirmeleri ve izin talepleri de silinir (ON DELETE CASCADE).
        assertEquals(0, queryLong("SELECT COUNT(*) FROM students WHERE user_id = ?", studentId));
        assertEquals(0, queryLong("SELECT COUNT(*) FROM placements WHERE student_id = ?", studentId));
        assertEquals(0, queryLong("SELECT COUNT(*) FROM leave_requests WHERE student_id = ?", studentId));
        // Diğer öğrencinin kayıtları etkilenmez.
        assertEquals(1, queryLong("SELECT COUNT(*) FROM students WHERE user_id = ?", otherStudentId));
        assertEquals(1, queryLong("SELECT COUNT(*) FROM placements WHERE student_id = ?", otherStudentId));
        assertEquals(1, queryLong("SELECT COUNT(*) FROM leave_requests WHERE student_id = ?", otherStudentId));
    }

    @Test
    void rejectsInvalidRoleAndCaseInsensitiveDuplicateUsername() throws SQLException {
        // Yalnızca STUDENT ve STAFF rolleri geçerlidir.
        assertRejectedBy("CHECK constraint failed", () -> insertUser("yonetici", "yonetici@ornek.edu.tr", "ADMIN"),
                "tanımsız rol kabul edilmemeli");

        // Kullanıcı adı büyük/küçük harf duyarsız benzersizdir (COLLATE NOCASE).
        insertUser("Ogr9", "ogr9@ornek.edu.tr", "STUDENT");
        assertRejectedBy("UNIQUE constraint failed: users.username",
                () -> insertUser("ogr9", "baska9@ornek.edu.tr", "STUDENT"),
                "yalnızca harf büyüklüğü farklı kullanıcı adı kabul edilmemeli");

        // E-posta da büyük/küçük harf duyarsız benzersizdir.
        insertUser("ogr10", "Ogr10@Ornek.edu.tr", "STUDENT");
        assertRejectedBy("UNIQUE constraint failed: users.email",
                () -> insertUser("ogr11", "ogr10@ornek.EDU.TR", "STUDENT"),
                "yalnızca harf büyüklüğü farklı e-posta kabul edilmemeli");

        assertEquals(0, queryLong("SELECT COUNT(*) FROM users WHERE username = ?", "yonetici"));
        assertEquals(1, queryLong("SELECT COUNT(*) FROM users WHERE username = ?", "OGR9"));
        assertEquals(0, queryLong("SELECT COUNT(*) FROM users WHERE username = ?", "ogr11"));
    }

    private long insertStudent(String username, String studentNo) throws SQLException {
        long id = insertUser(username, username + "@ornek.edu.tr", "STUDENT");
        update("INSERT INTO students (user_id, student_no) VALUES (?, ?)", id, studentNo);
        return id;
    }

    private long insertUser(String username, String email, String role) throws SQLException {
        update("INSERT INTO users (username, email, password_hash, salt, role, first_name, last_name) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)", username, email, "hash", "salt", role, "Test", "Öğrenci");
        return queryLong("SELECT id FROM users WHERE username = ?", username);
    }

    private long roomId(String buildingName, String roomNo) throws SQLException {
        return queryLong("SELECT r.id FROM rooms r JOIN buildings b ON b.id = r.building_id "
                + "WHERE b.name = ? AND r.room_no = ?", buildingName, roomNo);
    }

    private int update(String sql, Object... params) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, params);
            return statement.executeUpdate();
        }
    }

    private long queryLong(String sql, Object... params) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, params);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        }
    }

    private static void bind(PreparedStatement statement, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            statement.setObject(i + 1, params[i]);
        }
    }

    /**
     * İşlemin SQLException ile ve beklenen kısıt yüzünden reddedildiğini doğrular; böylece hata başka
     * bir kısıttan (ör. NOT NULL) kaynaklansa test yanlışlıkla geçmez.
     */
    private static void assertRejectedBy(String expectedFailure, Executable action, String message) {
        SQLException e = assertThrows(SQLException.class, action, message);
        assertTrue(e.getMessage() != null && e.getMessage().contains(expectedFailure),
                message + " (beklenen: " + expectedFailure + ", gelen: " + e.getMessage() + ")");
    }

    private void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private int count(String sql) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}
