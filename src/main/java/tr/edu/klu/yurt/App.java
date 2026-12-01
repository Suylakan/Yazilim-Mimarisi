package tr.edu.klu.yurt;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import tr.edu.klu.yurt.config.DatabaseManager;

import java.io.IOException;
import java.net.URL;
import java.sql.SQLException;
import java.util.Objects;

/** JavaFX uygulamasının giriş noktası. */
public class App extends Application {

    public static final String TITLE = "Yurt Yönetim Sistemi";

    @Override
    public void start(Stage stage) {
        try {
            DatabaseManager.getInstance().initialize();
        } catch (SQLException e) {
            e.printStackTrace();
            showFatalError("Veritabanı hazırlanamadı.", e.getMessage());
            return;
        }

        try {
            Parent root = FXMLLoader.load(resource("/fxml/main.fxml"));
            Scene scene = new Scene(root, 720, 440);
            scene.getStylesheets().add(resource("/css/app.css").toExternalForm());
            stage.setTitle(TITLE);
            stage.setScene(scene);
            stage.show();
        } catch (IOException e) {
            e.printStackTrace();
            showFatalError("Ana ekran yüklenemedi.", e.getMessage());
        }
    }

    private static URL resource(String path) {
        return Objects.requireNonNull(App.class.getResource(path), path + " bulunamadı");
    }

    private static void showFatalError(String header, String detail) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(TITLE);
        alert.setHeaderText(header);
        alert.setContentText(detail);
        alert.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
