package tr.edu.klu.yurt.ui;

import javafx.collections.ListChangeListener;
import javafx.scene.Scene;
import javafx.stage.Window;

import java.net.URL;
import java.util.Objects;

/**
 * Uygulamanın görsel temasını ({@code css/app.css}) sahnelere uygular.
 *
 * <p>JavaFX'te diyaloglar ({@code Alert}, {@code Dialog}) kendi pencerelerini ve sahnelerini
 * oluşturur; ana sahnenin stil dosyası onlara geçmez. {@link #installForAllWindows()} açılan her
 * pencereyi dinleyerek temayı diyaloglara da uygular; böylece ekranların her diyaloğa ayrıca
 * stil eklemesi gerekmez.
 */
public final class Theme {

    private static final String STYLESHEET = "/css/app.css";
    private static boolean installed;

    private Theme() {
    }

    /** Temayı verilen sahneye ekler (zaten ekliyse bir şey yapmaz). */
    public static void apply(Scene scene) {
        String css = stylesheetUrl();
        if (!scene.getStylesheets().contains(css)) {
            scene.getStylesheets().add(css);
        }
    }

    /** Bundan sonra açılan tüm pencerelere (diyaloglar dahil) temayı otomatik uygular. */
    public static synchronized void installForAllWindows() {
        if (installed) {
            return;
        }
        installed = true;
        Window.getWindows().addListener((ListChangeListener<Window>) change -> {
            while (change.next()) {
                for (Window window : change.getAddedSubList()) {
                    if (window.getScene() != null) {
                        apply(window.getScene());
                    }
                    window.sceneProperty().addListener((obs, oldScene, newScene) -> {
                        if (newScene != null) {
                            apply(newScene);
                        }
                    });
                }
            }
        });
    }

    public static String stylesheetUrl() {
        URL url = Objects.requireNonNull(Theme.class.getResource(STYLESHEET), STYLESHEET + " bulunamadı");
        return url.toExternalForm();
    }
}
