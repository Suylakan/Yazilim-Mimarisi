package tr.edu.klu.yurt.ui.student;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import tr.edu.klu.yurt.exception.AppException;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.service.StudentPortalService;
import tr.edu.klu.yurt.ui.common.Views;

import java.util.Objects;

/**
 * Öğrencinin kendi profil bilgilerini görüntülediği, yetkili alanları (e-posta, telefon, adres)
 * güncellediği ve mevcut şifresini doğrulayarak şifre değiştirebildiği ekran (PRJ-2 A.2, C.2).
 */
public class StudentProfileView {

    private final StudentPortalService portalService;

    private final Label statusLabel = new Label();

    // Salt okunur kimlik alanları
    private final Label fullNameValue = valueLabel();
    private final Label studentNoValue = valueLabel();
    private final Label usernameValue = valueLabel();

    // Düzenlenebilir iletişim/adres alanları
    private final TextField emailField = new TextField();
    private final TextField phoneField = new TextField();
    private final TextArea addressArea = new TextArea();

    // Şifre değiştirme alanları
    private final PasswordField currentPasswordField = new PasswordField();
    private final PasswordField newPasswordField = new PasswordField();
    private final PasswordField confirmPasswordField = new PasswordField();

    private Student loadedProfile;

    public StudentProfileView() {
        this(new StudentPortalService());
    }

    public StudentProfileView(StudentPortalService portalService) {
        this.portalService = Objects.requireNonNull(portalService, "portalService");
    }

    /** Öğrencinin "Profilim" sayfasını oluşturur. */
    public Node createView() {
        statusLabel.setWrapText(true);
        hideMessage();

        VBox identityCard = createIdentityCard();
        VBox contactCard = createContactCard();
        VBox passwordCard = createPasswordCard();

        VBox page = Views.page(
                "Profilim",
                "Kişisel bilgilerinizi görüntüleyebilir, iletişim/adres bilgilerinizi ve şifrenizi güncelleyebilirsiniz.",
                statusLabel,
                identityCard,
                contactCard,
                passwordCard);
        page.setFillWidth(true);

        ScrollPane scrollPane = new ScrollPane(page);
        scrollPane.setFitToWidth(true);
        scrollPane.setStyle("-fx-background-color: transparent; -fx-background: #f5f7fa;");

        loadProfile();
        return scrollPane;
    }

    // ------------------------------------------------------------------
    // Kart bileşenleri
    // ------------------------------------------------------------------

    private VBox createIdentityCard() {
        Label title = sectionTitle("Kimlik Bilgileri");

        GridPane grid = createTwoColumnGrid(145);
        grid.addRow(0, keyLabel("Ad Soyad:"), fullNameValue);
        grid.addRow(1, keyLabel("Öğrenci No:"), studentNoValue);
        grid.addRow(2, keyLabel("Kullanıcı Adı:"), usernameValue);

        Label note = Views.note("Kimlik, kullanıcı adı ve öğrenci numarası bilgileri yalnızca yurt personeli tarafından güncellenebilir.");

        return card(title, grid, note);
    }

    private VBox createContactCard() {
        Label title = sectionTitle("İletişim ve Adres Bilgileri");

        emailField.setPromptText("ornek@ogrenci.edu.tr");
        phoneField.setPromptText("Örn. 0555 123 45 67");
        addressArea.setPromptText("İkamet adresinizi girebilirsiniz...");
        addressArea.setWrapText(true);
        addressArea.setPrefRowCount(2);

        GridPane grid = createTwoColumnGrid(145);
        grid.addRow(0, keyLabel("E-posta *:"), emailField);
        grid.addRow(1, keyLabel("Telefon:"), phoneField);
        grid.addRow(2, keyLabel("Adres:"), addressArea);

        Button resetButton = new Button("Değişiklikleri Geri Al");
        resetButton.getStyleClass().add("secondary-button");
        resetButton.setOnAction(e -> {
            hideMessage();
            fillContactFields();
        });

        Button saveButton = new Button("Değişiklikleri Kaydet");
        saveButton.getStyleClass().add("primary-button");
        saveButton.setOnAction(e -> handleSaveProfile());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actions = new HBox(10, spacer, resetButton, saveButton);
        actions.setAlignment(Pos.CENTER_RIGHT);

        return card(title, grid, actions);
    }

    private VBox createPasswordCard() {
        Label title = sectionTitle("Şifre Değiştir");

        currentPasswordField.setPromptText("Mevcut şifreniz");
        newPasswordField.setPromptText("En az 6 karakter");
        confirmPasswordField.setPromptText("Yeni şifrenizi tekrar girin");

        GridPane grid = createTwoColumnGrid(145);
        grid.addRow(0, keyLabel("Mevcut Şifre:"), currentPasswordField);
        grid.addRow(1, keyLabel("Yeni Şifre:"), newPasswordField);
        grid.addRow(2, keyLabel("Yeni Şifre (Tekrar):"), confirmPasswordField);

        Button clearBtn = new Button("Temizle");
        clearBtn.getStyleClass().add("secondary-button");
        clearBtn.setOnAction(e -> {
            clearPasswordFields();
            hideMessage();
        });

        Button updatePasswordBtn = new Button("Şifreyi Güncelle");
        updatePasswordBtn.getStyleClass().add("primary-button");
        updatePasswordBtn.setOnAction(e -> handleChangePassword());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actions = new HBox(10, spacer, clearBtn, updatePasswordBtn);
        actions.setAlignment(Pos.CENTER_RIGHT);

        return card(title, grid, actions);
    }

    // ------------------------------------------------------------------
    // İşlemler
    // ------------------------------------------------------------------

    private void loadProfile() {
        try {
            loadedProfile = portalService.getMyProfile();
            fullNameValue.setText(Views.orDash(loadedProfile.getFullName()));
            studentNoValue.setText(Views.orDash(loadedProfile.getStudentNo()));
            usernameValue.setText(Views.orDash(loadedProfile.getUsername()));
            fillContactFields();
        } catch (AppException e) {
            showError(e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();
            showError("Profil bilgileri yüklenirken beklenmedik bir hata oluştu.");
        }
    }

    private void fillContactFields() {
        if (loadedProfile == null) {
            return;
        }
        emailField.setText(loadedProfile.getEmail() == null ? "" : loadedProfile.getEmail());
        phoneField.setText(loadedProfile.getPhone() == null ? "" : loadedProfile.getPhone());
        addressArea.setText(loadedProfile.getAddress() == null ? "" : loadedProfile.getAddress());
    }

    private void handleSaveProfile() {
        hideMessage();
        try {
            loadedProfile = portalService.updateMyProfile(
                    emailField.getText(), phoneField.getText(), addressArea.getText());
            fillContactFields();
            showInfo("Profil bilgileriniz başarıyla güncellendi.");
        } catch (AppException e) {
            showError(e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();
            showError("Profil güncellenirken beklenmedik bir hata oluştu.");
        }
    }

    private void handleChangePassword() {
        hideMessage();
        try {
            portalService.changeMyPassword(
                    currentPasswordField.getText(),
                    newPasswordField.getText(),
                    confirmPasswordField.getText());
            clearPasswordFields();
            showInfo("Şifreniz başarıyla güncellendi. Sonraki girişlerinizde yeni şifrenizi kullanabilirsiniz.");
        } catch (AppException e) {
            showError(e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();
            showError("Şifre güncellenirken beklenmedik bir hata oluştu.");
        }
    }

    private void clearPasswordFields() {
        currentPasswordField.clear();
        newPasswordField.clear();
        confirmPasswordField.clear();
    }

    // ------------------------------------------------------------------
    // Stil yardımcıları
    // ------------------------------------------------------------------

    private static VBox card(Node... children) {
        VBox box = new VBox(10, children);
        box.setPadding(new Insets(16));
        box.setMaxWidth(680);
        box.setStyle("-fx-background-color: white; -fx-border-color: #dde3ea; "
                + "-fx-border-radius: 8; -fx-background-radius: 8;");
        return box;
    }

    private static GridPane createTwoColumnGrid(double keyMinWidth) {
        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(10);
        ColumnConstraints keyCol = new ColumnConstraints();
        keyCol.setMinWidth(keyMinWidth);
        ColumnConstraints valCol = new ColumnConstraints();
        valCol.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(keyCol, valCol);
        return grid;
    }

    private static Label sectionTitle(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #1f3a5f;");
        return label;
    }

    private static Label keyLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("info-key");
        return label;
    }

    private static Label valueLabel() {
        Label label = new Label("—");
        label.setStyle("-fx-text-fill: #1f2937;");
        label.setWrapText(true);
        return label;
    }

    private void showError(String message) {
        statusLabel.setText(message);
        statusLabel.setStyle("-fx-text-fill: #b3261e; -fx-background-color: #fdecea; -fx-background-radius: 6; -fx-padding: 8 10;");
        statusLabel.setVisible(true);
        statusLabel.setManaged(true);
    }

    private void showInfo(String message) {
        statusLabel.setText(message);
        statusLabel.setStyle("-fx-text-fill: #1b5e20; -fx-background-color: #e8f5e9; -fx-background-radius: 6; -fx-padding: 8 10;");
        statusLabel.setVisible(true);
        statusLabel.setManaged(true);
    }

    private void hideMessage() {
        statusLabel.setText("");
        statusLabel.setVisible(false);
        statusLabel.setManaged(false);
    }
}
