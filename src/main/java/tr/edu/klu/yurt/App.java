package tr.edu.klu.yurt;

import javafx.application.Application;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import tr.edu.klu.yurt.config.DatabaseManager;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.exception.AppException;
import tr.edu.klu.yurt.ui.Navigator;
import tr.edu.klu.yurt.ui.Theme;

import java.util.Locale;
import tr.edu.klu.yurt.ui.common.Views;

/** JavaFX uygulamasının giriş noktası: veritabanını hazırlar ve giriş ekranını açar. */
public class App extends Application {

    private static final String DB_ERROR_HEADER = "Veritabanı hazırlanamadı.";

    @Override
    public void start(Stage stage) {
        // Tarih seçiciler ve tarih biçimleri Türkçe olsun (gg.aa.yyyy, Türkçe ay/gün adları). Yalnızca
        // FORMAT kategorisi değiştirilir; toUpperCase() gibi metin dönüşümleri (i/İ sorunu) etkilenmez.
        Locale.setDefault(Locale.Category.FORMAT, Locale.forLanguageTag("tr-TR"));
        // Tema, ana pencere ve tüm diyaloglar (hata pencereleri dahil) için en başta kurulur.
        Theme.installForAllWindows();

        DatabaseManager database;
        try {
            database = DatabaseManager.getInstance();
        } catch (RuntimeException e) {
            // AppConfig hataları zaten Türkçe ve kullanıcıya yöneliktir (ör. eksik ayar).
            e.printStackTrace();
            showFatalError("Uygulama ayarları okunamadı.", e.getMessage());
            return;
        }

        try {
            database.initialize();
            new DemoDataSeeder(database).seedIfEmpty();
        } catch (AppException e) {
            e.printStackTrace();
            showFatalError(DB_ERROR_HEADER, e.getMessage());
            return;
        } catch (Exception e) {
            // SQLite'ın teknik (İngilizce) mesajı kullanıcıya gösterilmez; ayrıntı konsola yazılır.
            e.printStackTrace();
            showFatalError(DB_ERROR_HEADER, "Veritabanı dosyası açılamadı:\n" + database.getDatabasePath()
                    + "\n\nDosya bozuk veya erişilemiyor olabilir. Dosyayı silip uygulamayı yeniden "
                    + "başlatırsanız veritabanı örnek verilerle yeniden oluşturulur.");
            return;
        }

        try {
            Navigator.init(stage);
            Navigator.showLogin();
            stage.show();
        } catch (RuntimeException e) {
            e.printStackTrace();
            showFatalError("Uygulama ekranı yüklenemedi.",
                    "Arayüz dosyaları yüklenirken bir hata oluştu. Ayrıntılar konsola yazıldı.");
        }
    }

    private static void showFatalError(String header, String detail) {
        Alert alert = new Alert(Alert.AlertType.ERROR, detail, Views.OK);
        alert.setTitle(Navigator.APP_TITLE);
        alert.setHeaderText(header);
        alert.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
