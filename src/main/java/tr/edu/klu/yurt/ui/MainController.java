package tr.edu.klu.yurt.ui;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import tr.edu.klu.yurt.config.DatabaseManager;

import java.sql.SQLException;

/**
 * Faz 1 başlangıç ekranı: veritabanı bağlantısının çalıştığını gösterir.
 * Faz 2'de giriş ekranıyla değiştirilecek.
 */
public class MainController {

    @FXML
    private Label databasePathLabel;
    @FXML
    private Label schemaVersionLabel;
    @FXML
    private Label tableCountLabel;
    @FXML
    private Label statusLabel;

    @FXML
    private void initialize() {
        DatabaseManager db = DatabaseManager.getInstance();
        databasePathLabel.setText(db.getDatabasePath().toString());
        try {
            schemaVersionLabel.setText(String.valueOf(db.getSchemaVersion()));
            tableCountLabel.setText(String.valueOf(db.countTables()));
            statusLabel.setText("Veritabanı bağlantısı başarılı.");
            statusLabel.getStyleClass().add("status-ok");
        } catch (SQLException e) {
            statusLabel.setText("Veritabanına bağlanılamadı: " + e.getMessage());
            statusLabel.getStyleClass().add("status-error");
        }
    }
}
