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

/**
 * Boş bir veritabanına şemayı ({@code db/schema.sql}) ve örnek veriyi ({@code db/seed.sql}) kurar.
 *
 * <p>Kurulumun yapılıp yapılmadığı SQLite'ın {@code PRAGMA user_version} değeriyle izlenir:
 * değer 0 ise veritabanı yenidir. Tüm kurulum tek transaction içinde yapılır; bir hata olursa
 * yarım kalmış tablo bırakılmaz.
 *
 * <p>Geliştirme sırasında şema değişirse {@link #SCHEMA_VERSION} artırılır ve eski veritabanı
 * dosyası silinerek yeniden oluşturulur.
 */
final class SchemaInitializer {

    static final int SCHEMA_VERSION = 2;

    private static final String SCHEMA_SCRIPT = "/db/schema.sql";
    private static final String SEED_SCRIPT = "/db/seed.sql";

    /** Veritabanı yeniyse şemayı ve örnek veriyi kurar; zaten kuruluysa hiçbir şey yapmaz. */
    void initialize(Connection connection) throws SQLException {
        if (readUserVersion(connection) >= SCHEMA_VERSION) {
            return;
        }
        boolean previousAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            runScript(connection, SCHEMA_SCRIPT);
            runScript(connection, SEED_SCRIPT);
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
