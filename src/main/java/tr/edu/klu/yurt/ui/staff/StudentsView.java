package tr.edu.klu.yurt.ui.staff;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import tr.edu.klu.yurt.exception.AppException;
import tr.edu.klu.yurt.model.LeaveSummary;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.StudentOverview;
import tr.edu.klu.yurt.service.StudentService;
import tr.edu.klu.yurt.service.search.StudentSearchStrategy;
import tr.edu.klu.yurt.ui.common.Views;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Personelin öğrenci CRUD, detay/izin geçmişi görüntüleme ve Strategy tabanlı arama yaptığı ekran
 * (PRJ-2 B.2, B.3, B.4, B.13).
 */

public class StudentsView {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final StudentService studentService;

    private final Label statusLabel = new Label();
    private final TableView<StudentOverview> studentTable = new TableView<>();
    private final ComboBox<StudentSearchStrategy> searchStrategyBox = new ComboBox<>();
    private final TextField searchField = new TextField();

    public StudentsView() {
        this(new StudentService());
    }

    public StudentsView(StudentService studentService) {
        this.studentService = studentService;
    }

    /** Öğrenci yönetim sayfasını oluşturur. */
    public Node createView() {
        statusLabel.setWrapText(true);
        hideMessage();

        searchStrategyBox.setItems(FXCollections.observableArrayList(StudentService.availableSearchStrategies()));
        searchStrategyBox.getSelectionModel().selectFirst();
        searchStrategyBox.setPrefWidth(135);

        searchField.setPromptText("Arama metni...");
        searchField.setPrefWidth(210);
        searchField.setOnAction(event -> runSearch());

        Button searchButton = new Button("Ara");
        searchButton.getStyleClass().add("secondary-button");
        searchButton.setOnAction(event -> runSearch());

        Button clearButton = new Button("Temizle");
        clearButton.getStyleClass().add("secondary-button");
        clearButton.setOnAction(event -> {
            searchField.clear();
            refreshStudents();
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button addButton = new Button("+ Yeni Öğrenci");
        addButton.getStyleClass().add("primary-button");
        addButton.setOnAction(event -> openStudentDialog(null));

        Button detailButton = new Button("Detay");
        detailButton.getStyleClass().add("secondary-button");
        detailButton.setOnAction(event -> showSelectedStudentDetail());

        Button editButton = new Button("Düzenle");
        editButton.getStyleClass().add("secondary-button");
        editButton.setOnAction(event -> editSelectedStudent());

        Button deleteButton = new Button("Sil");
        deleteButton.getStyleClass().add("secondary-button");
        deleteButton.setOnAction(event -> deleteSelectedStudent());

        HBox toolbar = new HBox(8, searchStrategyBox, searchField, searchButton, clearButton,
                spacer, addButton, detailButton, editButton, deleteButton);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        configureTable();
        VBox.setVgrow(studentTable, Priority.ALWAYS);

        VBox page = Views.page(
                "Öğrenciler",
                "Öğrenci kaydı oluşturabilir, bilgileri güncelleyebilir, arama yapabilir ve öğrenci detaylarını inceleyebilirsiniz.",
                statusLabel,
                toolbar,
                studentTable,
                Views.note("İpucu: Bir öğrencinin detaylarını ve izin geçmişini görmek için satıra çift tıklayabilirsiniz."));
        page.setFillWidth(true);

        refreshStudents();
        return page;
    }

    private void configureTable() {
        studentTable.setPlaceholder(new Label("Gösterilecek öğrenci bulunamadı."));
        studentTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        // Satıra çift tıklayınca öğrenci detayı ve izin geçmişi penceresi açılır.
        studentTable.setRowFactory(tv -> {
            TableRow<StudentOverview> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    openDetailDialog(row.getItem());
                }
            });
            return row;
        });

        TableColumn<StudentOverview, String> noCol = new TableColumn<>("Öğrenci No");
        noCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().student().getStudentNo()));
        noCol.setPrefWidth(120);

        TableColumn<StudentOverview, String> nameCol = new TableColumn<>("Ad Soyad");
        nameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().student().getFullName()));
        nameCol.setPrefWidth(160);

        TableColumn<StudentOverview, String> userCol = new TableColumn<>("Kullanıcı Adı");
        userCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().student().getUsername()));
        userCol.setPrefWidth(120);

        TableColumn<StudentOverview, String> emailCol = new TableColumn<>("E-posta");
        emailCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().student().getEmail()));
        emailCol.setPrefWidth(190);

        TableColumn<StudentOverview, String> phoneCol = new TableColumn<>("Telefon");
        phoneCol.setCellValueFactory(d -> new SimpleStringProperty(Views.orDash(d.getValue().student().getPhone())));
        phoneCol.setPrefWidth(130);

        TableColumn<StudentOverview, String> roomCol = new TableColumn<>("Oda");
        roomCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().roomDisplay()));

        studentTable.getColumns().setAll(List.of(noCol, nameCol, userCol, emailCol, phoneCol, roomCol));
    }

    private void runSearch() {
        hideMessage();
        try {
            StudentSearchStrategy strategy = searchStrategyBox.getValue();
            studentTable.setItems(FXCollections.observableArrayList(
                    studentService.searchStudents(strategy, searchField.getText())));
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    private void showSelectedStudentDetail() {
        hideMessage();
        StudentOverview selected = studentTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Detay görmek için listeden bir öğrenci seçin.");
            return;
        }
        openDetailDialog(selected);
    }

    private void editSelectedStudent() {
        hideMessage();
        StudentOverview selected = studentTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Düzenlemek için listeden bir öğrenci seçin.");
            return;
        }
        openStudentDialog(selected);
    }

    private void deleteSelectedStudent() {
        hideMessage();
        StudentOverview selected = studentTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Silmek için listeden bir öğrenci seçin.");
            return;
        }
        Student student = selected.student();
        if (!confirm("Öğrenciyi Sil",
                student.getFullName() + " (" + student.getStudentNo() + ") kaydını silmek istediğinize emin misiniz?")) {
            return;
        }
        try {
            studentService.deleteStudent(student.getId());
            refreshStudents();
            showInfo(student.getFullName() + " kaydı silindi.");
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Öğrenci ekleme / güncelleme penceresi
    // ------------------------------------------------------------------

    private void openStudentDialog(StudentOverview existingOverview) {
        hideMessage();
        Student existing = existingOverview == null ? null : existingOverview.student();

        Dialog<StudentOverview> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Yeni Öğrenci Kaydı" : "Öğrenci Bilgilerini Güncelle");
        ButtonType saveType = new ButtonType("Kaydet", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, ButtonType.CANCEL);

        TextField firstNameField = new TextField(existing == null ? "" : existing.getFirstName());
        TextField lastNameField = new TextField(existing == null ? "" : existing.getLastName());
        TextField studentNoField = new TextField(existing == null ? "" : existing.getStudentNo());
        studentNoField.setPromptText("Sadece rakam, ör. 2024010005");

        TextField usernameField = new TextField(existing == null ? "" : existing.getUsername());
        usernameField.setPromptText("Harfle başlar, ör. ogrenci5");

        TextField emailField = new TextField(existing == null ? "" : existing.getEmail());
        emailField.setPromptText("ör. ogrenci5@ornek.edu.tr");

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText(existing == null ? "En az 6 karakter" : "Değiştirmek istemiyorsanız boş bırakın");

        TextField phoneField = new TextField(existing == null || existing.getPhone() == null ? "" : existing.getPhone());
        phoneField.setPromptText("İsteğe bağlı");

        TextField addressField = new TextField(existing == null || existing.getAddress() == null ? "" : existing.getAddress());
        addressField.setPromptText("İsteğe bağlı");

        Label dialogError = createDialogErrorLabel();

        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(10);
        form.setPadding(new Insets(8, 0, 4, 0));
        form.addRow(0, new Label("Ad:"), firstNameField);
        form.addRow(1, new Label("Soyad:"), lastNameField);
        form.addRow(2, new Label("Öğrenci No:"), studentNoField);
        form.addRow(3, new Label("Kullanıcı Adı:"), usernameField);
        form.addRow(4, new Label("E-posta:"), emailField);
        form.addRow(5, new Label(existing == null ? "Şifre:" : "Yeni Şifre:"), passwordField);
        form.addRow(6, new Label("Telefon:"), phoneField);
        form.addRow(7, new Label("Adres:"), addressField);

        VBox body = new VBox(10, form, dialogError);
        body.setPrefWidth(420);
        dialog.getDialogPane().setContent(body);

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveType);
        final StudentOverview[] savedResult = new StudentOverview[1];
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                if (existing == null) {
                    savedResult[0] = studentService.createStudent(
                            usernameField.getText(),
                            emailField.getText(),
                            passwordField.getText(),
                            firstNameField.getText(),
                            lastNameField.getText(),
                            phoneField.getText(),
                            studentNoField.getText(),
                            addressField.getText());
                } else {
                    savedResult[0] = studentService.updateStudent(
                            existing.getId(),
                            usernameField.getText(),
                            emailField.getText(),
                            passwordField.getText(),
                            firstNameField.getText(),
                            lastNameField.getText(),
                            phoneField.getText(),
                            studentNoField.getText(),
                            addressField.getText());
                }
            } catch (AppException e) {
                showDialogError(dialogError, e.getMessage());
                event.consume();
            }
        });

        dialog.setResultConverter(button -> button == saveType ? savedResult[0] : null);
        dialog.showAndWait().ifPresent(saved -> {
            refreshStudents();
            showInfo(existing == null
                    ? saved.student().getFullName() + " sisteme kaydedildi."
                    : saved.student().getFullName() + " bilgileri güncellendi.");
        });
    }

    // ------------------------------------------------------------------
    // Öğrenci detayı ve izin geçmişi penceresi (PRJ-2 B.4)
    // ------------------------------------------------------------------

    private void openDetailDialog(StudentOverview selected) {
        StudentOverview freshDetail;
        List<LeaveSummary> leaveHistory;
        try {
            freshDetail = studentService.getStudentDetail(selected.student().getId());
            leaveHistory = studentService.getStudentLeaveHistory(selected.student().getId());
        } catch (AppException e) {
            showError(e.getMessage());
            return;
        }

        Student student = freshDetail.student();
        Map<String, String> info = new LinkedHashMap<>();
        info.put("Ad Soyad", student.getFullName());
        info.put("Öğrenci No", student.getStudentNo());
        info.put("Kullanıcı Adı", student.getUsername());
        info.put("E-posta", student.getEmail());
        info.put("Telefon", student.getPhone());
        info.put("Adres", student.getAddress());
        info.put("Kaldığı Oda", freshDetail.roomDisplay());

        Label historyTitle = new Label("İzin Geçmişi");
        historyTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #1f3a5f;");

        TableView<LeaveSummary> leaveTable = new TableView<>(FXCollections.observableArrayList(leaveHistory));
        leaveTable.setPlaceholder(new Label("Bu öğrenciye ait izin talebi bulunmuyor."));
        leaveTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        leaveTable.setPrefHeight(190);

        TableColumn<LeaveSummary, String> startCol = new TableColumn<>("Başlangıç");
        startCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().startDate().format(DATE_FORMAT)));
        startCol.setPrefWidth(95);

        TableColumn<LeaveSummary, String> endCol = new TableColumn<>("Bitiş");
        endCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().endDate().format(DATE_FORMAT)));
        endCol.setPrefWidth(95);

        TableColumn<LeaveSummary, String> statusCol = new TableColumn<>("Durum");
        statusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().statusDisplayName()));
        statusCol.setPrefWidth(100);

        TableColumn<LeaveSummary, String> reasonCol = new TableColumn<>("Neden");
        reasonCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().reason()));

        TableColumn<LeaveSummary, String> noteCol = new TableColumn<>("Personel Notu");
        noteCol.setCellValueFactory(d -> new SimpleStringProperty(Views.orDash(d.getValue().staffNote())));

        leaveTable.getColumns().setAll(List.of(startCol, endCol, statusCol, reasonCol, noteCol));

        VBox content = new VBox(12, Views.infoGrid(info), historyTitle, leaveTable);
        content.setPrefWidth(620);

        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Öğrenci Detayı — " + student.getFullName());
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.getDialogPane().setContent(content);
        dialog.showAndWait();
    }

    // ------------------------------------------------------------------
    // Yardımcı metotlar
    // ------------------------------------------------------------------

    private void refreshStudents() {
        try {
            String query = searchField.getText();
            if (query != null && !query.isBlank() && searchStrategyBox.getValue() != null) {
                studentTable.setItems(FXCollections.observableArrayList(
                        studentService.searchStudents(searchStrategyBox.getValue(), query)));
            } else {
                studentTable.setItems(FXCollections.observableArrayList(studentService.listStudents()));
            }
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    private static Label createDialogErrorLabel() {
        Label label = new Label();
        label.setWrapText(true);
        label.setStyle("-fx-text-fill: #b3261e; -fx-background-color: #fdecea; -fx-background-radius: 6; -fx-padding: 8 10;");
        label.setVisible(false);
        label.setManaged(false);
        return label;
    }

    private static void showDialogError(Label label, String message) {
        label.setText(message);
        label.setVisible(true);
        label.setManaged(true);
    }

    private static boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL);
        alert.setTitle(title);
        alert.setHeaderText(null);
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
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