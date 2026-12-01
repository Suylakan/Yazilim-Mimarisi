package tr.edu.klu.yurt.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Properties;

/**
 * {@code app.properties} dosyasındaki ayarları okur.
 * Bir ayar, aynı isimli JVM sistem özelliğiyle (ör. {@code -Dyurt.db.path=...}) geçersiz kılınabilir.
 */
public final class AppConfig {

    private static final String RESOURCE = "/app.properties";
    private static final String DB_PATH_KEY = "db.path";
    private static final String DB_PATH_OVERRIDE = "yurt.db.path";

    private AppConfig() {
    }

    /** Veritabanı dosyasının mutlak yolunu döndürür. */
    public static Path getDatabasePath() {
        String value = System.getProperty(DB_PATH_OVERRIDE);
        if (value == null || value.isBlank()) {
            value = load().getProperty(DB_PATH_KEY);
        }
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("app.properties içinde '" + DB_PATH_KEY + "' ayarı bulunamadı.");
        }
        return Path.of(value.replace("${user.home}", System.getProperty("user.home")))
                .toAbsolutePath()
                .normalize();
    }

    private static Properties load() {
        Properties properties = new Properties();
        try (InputStream in = AppConfig.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException(RESOURCE + " dosyası bulunamadı.");
            }
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(RESOURCE + " okunamadı.", e);
        }
        return properties;
    }
}
