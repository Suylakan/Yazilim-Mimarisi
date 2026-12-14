package tr.edu.klu.yurt.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Faz 1–4'te oluşturulmuş şema v1 veritabanının, v2 kodu tarafından örnek veri tekrar eklenmeden
 * ve kullanıcı kayıtları korunarak yükseltildiğini doğrular.
 */
class SchemaMigrationTest {

    private Connection connection;

    @BeforeEach
    void createVersion1Database() throws SQLException, IOException {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:", DatabaseManager.connectionProperties());

        // v1 şeması: güncel şemayla aynı, tek fark izin durumlarında CANCELLED olmaması.
        String v2Schema = readResource("/db/schema.sql");
        String v1Schema = v2Schema.replace(", 'CANCELLED'", "");
        assertTrue(v1Schema.length() < v2Schema.length(), "v1 şeması türetilemedi");
        execute(v1Schema);
        execute(readResource("/db/seed.sql"));

        // Faz 1–4 döneminde girilmiş örnek kullanıcı verisi.
        update("INSERT INTO users (id, username, email, password_hash, salt, role, first_name, last_name) "
                + "VALUES (10, 'eski', 'eski@ornek.edu.tr', 'h', 's', 'STUDENT', 'Eski', 'Öğrenci')");
        update("INSERT INTO students (user_id, student_no) VALUES (10, '2023000001')");
        update("INSERT INTO leave_requests (id, student_id, start_date, end_date, reason) "
                + "VALUES (7, 10, '2026-12-20', '2026-12-22', 'Aile ziyareti')");
        update("PRAGMA user_version = 1");
    }

    @AfterEach
    void close() throws SQLException {
        connection.close();
    }

    @Test
    void upgradesVersion1WithoutReseedingAndKeepsExistingRecords() throws SQLException {
        new SchemaInitializer().initialize(connection);

        assertEquals(SchemaInitializer.SCHEMA_VERSION, SchemaInitializer.readUserVersion(connection));
        assertEquals(2, count("SELECT COUNT(*) FROM buildings"), "örnek binalar tekrar eklenmemeli");
        assertEquals(5, count("SELECT COUNT(*) FROM rooms"), "örnek odalar tekrar eklenmemeli");
        assertEquals(1, count("SELECT COUNT(*) FROM leave_requests WHERE id = 7 AND student_id = 10 "
                + "AND reason = 'Aile ziyareti' AND status = 'PENDING'"), "mevcut izin talebi korunmalı");
    }

    @Test
    void upgradedTableAcceptsCancelledAndKeepsItsConstraintsAndIndexes() throws SQLException {
        new SchemaInitializer().initialize(connection);

        update("UPDATE leave_requests SET status = 'CANCELLED', decided_at = '2026-12-13 10:00:00' WHERE id = 7");
        assertEquals("CANCELLED", text("SELECT status FROM leave_requests WHERE id = 7"));

        // Eski kısıtlar yeni tabloda da geçerli.
        assertThrows(SQLException.class, () -> update("INSERT INTO leave_requests (student_id, start_date, end_date, "
                + "reason) VALUES (10, '2026-12-22', '2026-12-20', 'Ters tarih')"));
        assertThrows(SQLException.class, () -> update("INSERT INTO leave_requests (student_id, start_date, end_date, "
                + "reason) VALUES (9999, '2026-12-20', '2026-12-22', 'Olmayan öğrenci')"));
        assertEquals(2, count("SELECT COUNT(*) FROM sqlite_master WHERE type = 'index' "
                + "AND name IN ('ix_leave_requests_student', 'ix_leave_requests_status')"));

        // Yeni kayıtlar eski id'lerin üzerine yazılmaz.
        update("INSERT INTO leave_requests (student_id, start_date, end_date, reason) "
                + "VALUES (10, '2027-01-05', '2027-01-06', 'Yeni talep')");
        assertTrue(count("SELECT MAX(id) FROM leave_requests") > 7);
    }

    @Test
    void secondInitializationIsNoOp() throws SQLException {
        SchemaInitializer initializer = new SchemaInitializer();
        initializer.initialize(connection);
        initializer.initialize(connection);

        assertEquals(1, count("SELECT COUNT(*) FROM leave_requests"));
        assertEquals(SchemaInitializer.SCHEMA_VERSION, SchemaInitializer.readUserVersion(connection));
    }

    private void execute(String script) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            for (String sql : SchemaInitializer.splitStatements(script)) {
                statement.execute(sql);
            }
        }
    }

    private void update(String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.execute();
        }
    }

    private long count(String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            return rs.next() ? rs.getLong(1) : 0;
        }
    }

    private String text(String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    private static String readResource(String path) throws IOException {
        try (InputStream in = SchemaMigrationTest.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IOException(path + " bulunamadı");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
