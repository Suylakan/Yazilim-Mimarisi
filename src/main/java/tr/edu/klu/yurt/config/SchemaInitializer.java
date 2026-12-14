package tr.edu.klu.yurt.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Veritabanı şemasını kurar veya eski bir sürümden güncel sürüme yükseltir.
 *
 * <p>Şema sürümü SQLite'ın {@code PRAGMA user_version} değeriyle izlenir:
 * <ul>
 *   <li><b>0</b> — veritabanı yenidir: güncel şema ({@code db/schema.sql}) ve örnek veri
 *       ({@code db/seed.sql}) kurulur.</li>
 *   <li><b>1 … {@link #SCHEMA_VERSION}−1</b> — eski bir sürümdür: yalnızca eksik sürümlerin göç
 *       betikleri ({@code db/migrations/V&lt;n&gt;__*.sql}) sırayla çalıştırılır. Örnek veri tekrar
 *       eklenmez; kullanıcının girdiği kayıtlar korunur.</li>
 *   <li><b>{@link #SCHEMA_VERSION}</b> — güncel: hiçbir şey yapılmaz.</li>
 * </ul>
 * Kurulum veya yükseltme tek transaction içinde yapılır; bir hata olursa yarım kalmış değişiklik
 * bırakılmaz.
 *
 * <p><b>Şema değişirse:</b> {@code schema.sql} güncellenir, {@link #SCHEMA_VERSION} artırılır ve
 * eski sürümden yeni sürüme geçiren betik {@link #MIGRATIONS} tablosuna eklenir.
 */
final class SchemaInitializer {

    static final int SCHEMA_VERSION = 2;

    private static final String SCHEMA_SCRIPT = "/db/schema.sql";
    private static final String SEED_SCRIPT = "/db/seed.sql";

    /** Hedef sürüm → bir önceki sürümden o sürüme yükselten göç betiği. */
    private static final Map<Integer, String> MIGRATIONS = Map.of(
            2, "/db/migrations/V2__leave_requests_cancelled.sql");

    /** Veritabanı yeniyse kurar, eskiyse yükseltir, güncelse hiçbir şey yapmaz. */
    void initialize(Connection connection) throws SQLException {
        int currentVersion = readUserVersion(connection);
        if (currentVersion >= SCHEMA_VERSION) {
            return;
        }
        boolean previousAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            if (currentVersion == 0) {
                runScript(connection, SCHEMA_SCRIPT);
                runScript(connection, SEED_SCRIPT);
            } else {
                migrate(connection, currentVersion);
            }
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA user_version = " + SCHEMA_VERSION);
            }
            connection.commit();
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(previousAutoCommit);
        }
    }

    /** {@code fromVersion}'dan {@link #SCHEMA_VERSION}'a kadar eksik göç betiklerini sırayla çalıştırır. */
    private void migrate(Connection connection, int fromVersion) throws SQLException {
        for (int target = fromVersion + 1; target <= SCHEMA_VERSION; target++) {
            String script = MIGRATIONS.get(target);
            if (script == null) {
                throw new IllegalStateException("Veritabanı şema sürüm " + fromVersion + "'den " + SCHEMA_VERSION
                        + "'ye yükseltilemiyor (sürüm " + target + " için göç betiği yok). Geliştirme veritabanını "
                        + "silip uygulamayı yeniden başlatın.");
            }
            runScript(connection, script);
        }
    }

    static int readUserVersion(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("PRAGMA user_version")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private void runScript(Connection connection, String resource) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            for (String sql : splitStatements(readResource(resource))) {
                statement.execute(sql);
            }
        }
    }

    /** Yorum satırlarını atar ve betiği ';' karakterine göre ifadelere böler. */
    static List<String> splitStatements(String script) {
        StringBuilder withoutComments = new StringBuilder();
        for (String line : script.split("\\R")) {
            if (!line.strip().startsWith("--")) {
                withoutComments.append(line).append('\n');
            }
        }
        List<String> statements = new ArrayList<>();
        for (String part : withoutComments.toString().split(";")) {
            String sql = part.strip();
            if (!sql.isEmpty()) {
                statements.add(sql);
            }
        }
        return statements;
    }

    private static String readResource(String resource) {
        try (InputStream in = SchemaInitializer.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException(resource + " bulunamadı.");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(resource + " okunamadı.", e);
        }
    }
}
