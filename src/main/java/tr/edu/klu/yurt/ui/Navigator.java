package tr.edu.klu.yurt.ui;

import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.stage.Screen;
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

    /** Pencere kenarlığı ve başlık çubuğu için ekrandan bırakılan pay. */
    private static final double WINDOW_MARGIN_X = 40;
    private static final double WINDOW_MARGIN_Y = 70;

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
        show(load(LOGIN_VIEW), 980, 620);
        applyMinSize(760, 560);
    }

    public static void showMainShell() {
        show(load(MAIN_SHELL_VIEW), 1240, 780);
        applyMinSize(1000, 620);
    }

    /** Ekranın kullanılabilir alanı (görev çubuğu hariç); pencere boyutları buna göre sınırlanır. */
    private static Rectangle2D workArea() {
        return Screen.getPrimary().getVisualBounds();
    }

    private static void applyMinSize(double width, double height) {
        Rectangle2D area = workArea();
        stage.setMinWidth(Math.min(width, area.getWidth() - WINDOW_MARGIN_X));
        stage.setMinHeight(Math.min(height, area.getHeight() - WINDOW_MARGIN_Y));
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
        // Küçük ekranlarda (ör. 1366x768, %150 ölçek) pencere ekrana sığsın ve başlık çubuğu dışarı taşmasın.
        Rectangle2D area = workArea();
        Scene scene = new Scene(root,
                Math.min(width, area.getWidth() - WINDOW_MARGIN_X),
                Math.min(height, area.getHeight() - WINDOW_MARGIN_Y));
        Theme.apply(scene);
        stage.setScene(scene);
        stage.sizeToScene();
        stage.centerOnScreen();
    }

    private static URL resource(String path) {
        return Objects.requireNonNull(Navigator.class.getResource(path), path + " bulunamadı");
    }
}
