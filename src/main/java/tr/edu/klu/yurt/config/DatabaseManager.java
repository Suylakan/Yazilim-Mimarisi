package tr.edu.klu.yurt.config;

import org.sqlite.SQLiteConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * Veritabanı erişiminin tek giriş noktası — <b>Singleton</b> deseni.
 *
 * <p><b>Neden Singleton?</b> Veritabanı dosyasının yeri, bağlantı ayarları (yabancı anahtar
 * denetimi, bekleme süresi) ve şemanın ilk kurulumu uygulama boyunca tek bir yerde ve tek kez
 * yönetilmelidir. Her ekran/DAO kendi {@code DatabaseManager} nesnesini oluşturabilseydi
 * şema birden fazla kez kurulmaya çalışılabilir, bazı bağlantılarda yabancı anahtar denetimi
 * açılmayı unutulabilir ve farklı dosyalara bağlanan nesneler oluşabilirdi.
 *
 * <p>Yapıcı {@code private} olduğu için nesne dışarıdan {@code new} ile oluşturulamaz;
 * tek örneğe {@link #getInstance()} ile erişilir.
 *
 * <p>Her {@link #getConnection()} çağrısı yeni ve aynı şekilde yapılandırılmış bir bağlantı
 * döndürür. Çağıran taraf bağlantıyı {@code try-with-resources} ile kapatmalıdır. Birden fazla
 * tabloyu değiştiren işlemler (ör. oda değişikliği) tek bağlantı üzerinde transaction ile yapılır.
 */
public final class DatabaseManager {

    private static DatabaseManager instance;

    private final Path databasePath;
    private final String jdbcUrl;
    private boolean initialized;

    private DatabaseManager(Path databasePath) {
        this.databasePath = databasePath;
        this.jdbcUrl = "jdbc:sqlite:" + databasePath;
    }

    /** Tek örneği döndürür; ilk çağrıda {@code app.properties} ayarlarıyla oluşturur. */
    public static synchronized DatabaseManager getInstance() {
        if (instance == null) {
            instance = new DatabaseManager(AppConfig.getDatabasePath());
        }
        return instance;
    }

    /**
     * Veritabanı klasörünü oluşturur ve veritabanı yeniyse şemayı + örnek veriyi kurar.
     * Uygulama açılışında bir kez çağrılır; sonraki çağrılar etkisizdir.
     */
    public synchronized void initialize() throws SQLException {
        if (initialized) {
            return;
        }
        try {
            Path parent = databasePath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (IOException e) {
            throw new SQLException("Veritabanı klasörü oluşturulamadı: " + databasePath.getParent(), e);
        }
        try (Connection connection = getConnection()) {
            new SchemaInitializer().initialize(connection);
        }
        initialized = true;
    }

    /** Yabancı anahtar denetimi açık, yeni bir bağlantı döndürür. */
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, connectionProperties());
    }

    /** Tüm bağlantılarda geçerli SQLite ayarları. */
    static Properties connectionProperties() {
        SQLiteConfig config = new SQLiteConfig();
        config.enforceForeignKeys(true);   // SQLite'ta FK denetimi varsayılan olarak kapalıdır
        config.setBusyTimeout(5_000);      // dosya kilitliyse hemen hata vermek yerine 5 sn bekle
        return config.toProperties();
    }

    public Path getDatabasePath() {
        return databasePath;
    }

    /** Kurulu şema sürümü ({@code PRAGMA user_version}). */
    public int getSchemaVersion() throws SQLException {
        try (Connection connection = getConnection()) {
            return SchemaInitializer.readUserVersion(connection);
        }
    }

    /** Veritabanındaki kullanıcı tablolarının sayısı (başlangıç ekranındaki durum bilgisi için). */
    public int countTables() throws SQLException {
        String sql = "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'";
        try (Connection connection = getConnection();
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}
