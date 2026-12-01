package tr.edu.klu.yurt.ui;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.Objects;

/** Ana pencerede giriş ekranı ile ana ekran arasında geçişi yönetir. */
public final class Navigator {

    public static final String APP_TITLE = "Yurt Yönetim Sistemi";

    private static final String STYLESHEET = "/css/app.css";
    private static final String LOGIN_VIEW = "/fxml/login.fxml";
    private static final String MAIN_SHELL_VIEW = "/fxml/main-shell.fxml";

    private static Stage stage;

    private Navigator() {
    }

    /** Uygulama açılışında ana pencere ile bir kez çağrılır. */
    public static void init(Stage primaryStage) {
        stage = Objects.requireNonNull(primaryStage, "primaryStage");
        stage.setTitle(APP_TITLE);
    }

    public static void showLogin() {
        stage.setMinWidth(0);
        stage.setMinHeight(0);
        show(load(LOGIN_VIEW), 480, 520);
    }

    public static void showMainShell() {
        show(load(MAIN_SHELL_VIEW), 1100, 700);
        stage.setMinWidth(900);
        stage.setMinHeight(560);
    }

    /** FXML dosyasını yükler; dosya bulunamaz veya hatalıysa {@link UncheckedIOException} fırlatır. */
    public static Parent load(String fxmlPath) {
        try {
            return FXMLLoader.load(resource(fxmlPath));
        } catch (IOException e) {
            throw new UncheckedIOException(fxmlPath + " yüklenemedi.", e);
        }
    }

    private static void show(Parent root, double width, double height) {
        if (stage == null) {
            throw new IllegalStateException("Navigator.init(...) çağrılmadan ekran gösterilemez.");
        }
        Scene scene = new Scene(root, width, height);
        scene.getStylesheets().add(resource(STYLESHEET).toExternalForm());
        stage.setScene(scene);
        stage.sizeToScene();
        stage.centerOnScreen();
    }

    private static URL resource(String path) {
        return Objects.requireNonNull(Navigator.class.getResource(path), path + " bulunamadı");
    }
}
