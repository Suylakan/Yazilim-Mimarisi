package tr.edu.klu.yurt.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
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

    private long insertStudent(String username, String studentNo) throws SQLException {
        execute("INSERT INTO users (username, email, password_hash, salt, role, first_name, last_name) "
                + "VALUES ('" + username + "', '" + username + "@ornek.edu.tr', 'hash', 'salt', 'STUDENT', 'Test', 'Öğrenci')");
        long id = count("SELECT id FROM users WHERE username = '" + username + "'");
        execute("INSERT INTO students (user_id, student_no) VALUES (" + id + ", '" + studentNo + "')");
        return id;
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
