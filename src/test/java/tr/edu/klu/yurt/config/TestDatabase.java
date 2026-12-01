package tr.edu.klu.yurt.config;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Testler için geçici klasörde, şeması kurulmuş bir SQLite veritabanı.
 * Gerçek uygulama veritabanına ({@link DatabaseManager}) dokunmaz.
 */
public final class TestDatabase implements ConnectionProvider {

    private final String url;

    private TestDatabase(Path file) {
        this.url = "jdbc:sqlite:" + file.toAbsolutePath();
    }

    /** Verilen klasörde yeni bir veritabanı oluşturur ve şema + örnek bina/oda verisini kurar. */
    public static TestDatabase create(Path directory) {
        TestDatabase database = new TestDatabase(directory.resolve("test.db"));
        try (Connection connection = database.getConnection()) {
            new SchemaInitializer().initialize(connection);
        } catch (SQLException e) {
            throw new IllegalStateException("Test veritabanı kurulamadı.", e);
        }
        return database;
    }

    @Override
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, DatabaseManager.connectionProperties());
    }
}
