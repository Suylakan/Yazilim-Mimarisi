package tr.edu.klu.yurt.ui.staff;

import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import tr.edu.klu.yurt.exception.AppException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.OccupancySummary;
import tr.edu.klu.yurt.model.Placement;
import tr.edu.klu.yurt.model.Room;
import tr.edu.klu.yurt.model.StudentOverview;
import tr.edu.klu.yurt.service.PlacementService;
import tr.edu.klu.yurt.service.StudentService;
import tr.edu.klu.yurt.ui.common.Views;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Personelin öğrenci yerleştirme, oda değişikliği, odadan çıkarma ve oda doluluk takibi yaptığı
 * ekran (PRJ-2 B.7–B.9, B.13, C.4, C.6).
 */

public class PlacementsView {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final PlacementService placementService;
    private final StudentService studentService;

    private final Label statusLabel = new Label();
    private final Label totalRoomsValue = new Label("0");
    private final Label fullRoomsSubLabel = new Label("0 dolu oda");
    private final Label capacityValue = new Label("0");
    private final Label occupiedValue = new Label("0");
    private final Label availableValue = new Label("0 (%0,0)");

    private final CheckBox showHistoryCheck = new CheckBox("Geçmiş yerleşimleri de göster");
    private final TableView<Placement> placementTable = new TableView<>();
    private final TableView<Room> occupancyTable = new TableView<>();
    private final Label selectedRoomOccupantsLabel = new Label("Odadaki öğrencileri görmek için listeden bir oda seçin.");

    public PlacementsView() {
        this(new PlacementService(), new StudentService());
    }

    public PlacementsView(PlacementService placementService, StudentService studentService) {
        this.placementService = placementService;
        this.studentService = studentService;
    }

    /** Yerleştirme ve oda doluluk sayfasını oluşturur. */
    public Node createView() {
        statusLabel.setWrapText(true);
        hideMessage();

        HBox summaryCards = createSummaryCards();

        TabPane tabs = new TabPane(createPlacementsTab(), createOccupancyTab());
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs, Priority.ALWAYS);

        VBox page = Views.page(
                "Yerleştirme ve Doluluk",
                "Öğrencileri odalara yerleştirebilir, oda değişikliği yapabilir ve yurt doluluk durumunu izleyebilirsiniz.",
                statusLabel,
                summaryCards,
                tabs);
        page.setFillWidth(true);

        refreshAll();
        return page;
    }

    // ------------------------------------------------------------------
    // Üst doluluk özet kartları
    // ------------------------------------------------------------------

    private HBox createSummaryCards() {
        VBox roomsCard = createStatCard("Toplam Oda", totalRoomsValue, fullRoomsSubLabel);
        VBox capacityCard = createStatCard("Toplam Kapasite", capacityValue, new Label("toplam yatak"));
        VBox occupiedCard = createStatCard("Dolu Yatak", occupiedValue, new Label("aktif öğrenci"));
        VBox availableCard = createStatCard("Boş Yatak / Oran", availableValue, new Label("doluluk durumu"));

        HBox row = new HBox(12, roomsCard, capacityCard, occupiedCard, availableCard);
        for (Node card : row.getChildren()) {
            HBox.setHgrow(card, Priority.ALWAYS);
        }
        return row;
    }

    private static VBox createStatCard(String title, Label valueLabel, Label subLabel) {
        Label titleLabel = new Label(title);
        titleLabel.setStyle("-fx-text-fill: #5b6b7f; -fx-font-size: 12px; -fx-font-weight: bold;");

        valueLabel.setStyle("-fx-text-fill: #1f3a5f; -fx-font-size: 20px; -fx-font-weight: bold;");
        subLabel.setStyle("-fx-text-fill: #6c7a89; -fx-font-size: 12px;");

        VBox card = new VBox(4, titleLabel, valueLabel, subLabel);
        card.setStyle("-fx-background-color: white; -fx-border-color: #dde3ea; -fx-border-radius: 8;"
                + " -fx-background-radius: 8; -fx-padding: 12 14;");
        return card;
    }

    // ------------------------------------------------------------------
    // Sekme 1: Aktif Yerleştirmeler ve İşlemler
    // ------------------------------------------------------------------

    private Tab createPlacementsTab() {
        Button assignButton = new Button("+ Öğrenci Yerleştir");
        assignButton.getStyleClass().add("primary-button");
        assignButton.setOnAction(event -> openAssignDialog());

        Button transferButton = new Button("Oda Değiştir");
        transferButton.getStyleClass().add("secondary-button");
        transferButton.setOnAction(event -> openTransferDialog());

        Button endButton = new Button("Odadan Çıkar");
        endButton.getStyleClass().add("secondary-button");
        endButton.setOnAction(event -> openEndPlacementDialog());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        showHistoryCheck.setOnAction(event -> refreshPlacements());

        HBox toolbar = new HBox(8, assignButton, transferButton, endButton, spacer, showHistoryCheck);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        configurePlacementTable();
        VBox.setVgrow(placementTable, Priority.ALWAYS);

        VBox content = new VBox(12, toolbar, placementTable);
        content.setPadding(new Insets(12, 0, 0, 0));
        return new Tab("Yerleştirmeler", content);
    }

    private void configurePlacementTable() {
        placementTable.setPlaceholder(new Label("Gösterilecek yerleştirme kaydı bulunamadı."));
        placementTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<Placement, String> noCol = new TableColumn<>("Öğrenci No");
        noCol.setCellValueFactory(d -> new SimpleStringProperty(Views.orDash(d.getValue().getStudentNo())));
        noCol.setPrefWidth(115);

        TableColumn<Placement, String> nameCol = new TableColumn<>("Ad Soyad");
        nameCol.setCellValueFactory(d -> new SimpleStringProperty(Views.orDash(d.getValue().getStudentFullName())));
        nameCol.setPrefWidth(165);

        TableColumn<Placement, String> roomCol = new TableColumn<>("Oda");
        roomCol.setCellValueFactory(d -> new SimpleStringProperty(Views.orDash(d.getValue().getRoomLabel())));
        roomCol.setPrefWidth(140);

        TableColumn<Placement, String> startCol = new TableColumn<>("Başlangıç");
        startCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStartDate().format(DATE_FORMAT)));
        startCol.setPrefWidth(105);

        TableColumn<Placement, String> endCol = new TableColumn<>("Bitiş");
        endCol.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getEndDate() == null ? "—" : d.getValue().getEndDate().format(DATE_FORMAT)));
        endCol.setPrefWidth(105);

        TableColumn<Placement, String> statusCol = new TableColumn<>("Durum");
        statusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getStatusDisplayName()));

        placementTable.getColumns().setAll(List.of(noCol, nameCol, roomCol, startCol, endCol, statusCol));
    }

    // ------------------------------------------------------------------
    // Sekme 2: Oda Doluluk Durumu
    // ------------------------------------------------------------------

    private Tab createOccupancyTab() {
        configureOccupancyTable();
        VBox.setVgrow(occupancyTable, Priority.ALWAYS);

        selectedRoomOccupantsLabel.setWrapText(true);
        selectedRoomOccupantsLabel.setStyle(
                "-fx-background-color: white; -fx-border-color: #dde3ea; -fx-border-radius: 6;"
                        + " -fx-background-radius: 6; -fx-padding: 10 12; -fx-text-fill: #33475b;");
        selectedRoomOccupantsLabel.setMaxWidth(Double.MAX_VALUE);

        VBox content = new VBox(12, occupancyTable, selectedRoomOccupantsLabel);
        content.setPadding(new Insets(12, 0, 0, 0));
        return new Tab("Oda Doluluk Durumu", content);
    }

    private void configureOccupancyTable() {
        occupancyTable.setPlaceholder(new Label("Kayıtlı oda bulunamadı."));
        occupancyTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        occupancyTable.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, selected) ->
                showOccupantsForRoom(selected));

        TableColumn<Room, String> buildingCol = new TableColumn<>("Bina");
        buildingCol.setCellValueFactory(d -> new SimpleStringProperty(Views.orDash(d.getValue().getBuildingName())));
        buildingCol.setPrefWidth(120);

        TableColumn<Room, String> roomNoCol = new TableColumn<>("Oda No");
        roomNoCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getRoomNo()));
        roomNoCol.setPrefWidth(90);

        TableColumn<Room, Number> capCol = new TableColumn<>("Kapasite");
        capCol.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getCapacity()));
        capCol.setPrefWidth(80);

        TableColumn<Room, Number> occCol = new TableColumn<>("Dolu");
        occCol.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getOccupiedCount()));
        occCol.setPrefWidth(70);

        TableColumn<Room, Number> freeCol = new TableColumn<>("Boş");
        freeCol.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().getAvailableBeds()));
        freeCol.setPrefWidth(70);

        TableColumn<Room, String> stateCol = new TableColumn<>("Durum");
        stateCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().isFull() ? "Dolu" : "Müsait"));
        stateCol.setPrefWidth(90);

        TableColumn<Room, String> featuresCol = new TableColumn<>("Özellikler");
        featuresCol.setCellValueFactory(d -> new SimpleStringProperty(Views.orDash(d.getValue().getFeatures())));

        occupancyTable.getColumns().setAll(List.of(buildingCol, roomNoCol, capCol, occCol, freeCol, stateCol, featuresCol));
    }

    private void showOccupantsForRoom(Room room) {
        if (room == null) {
            selectedRoomOccupantsLabel.setText("Odadaki öğrencileri görmek için listeden bir oda seçin.");
            return;
        }
        try {
            List<Placement> occupants = placementService.listActivePlacementsByRoom(room.getId());
            if (occupants.isEmpty()) {
                selectedRoomOccupantsLabel.setText(room.getFullLabel() + " odasında şu an kalan öğrenci yok.");
                return;
            }
            String names = occupants.stream()
                    .map(p -> p.getStudentFullName() + " (" + p.getStudentNo() + ")")
                    .collect(Collectors.joining(", "));
            selectedRoomOccupantsLabel.setText(
                    room.getFullLabel() + " (" + room.getOccupancyText() + ") — Kalanlar: " + names);
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // İşlem pencereleri (Yerleştir / Oda Değiştir / Odadan Çıkar)
    // ------------------------------------------------------------------

    private void openAssignDialog() {
        hideMessage();
        List<StudentOverview> students;
        List<Room> rooms;
        try {
            // Henüz aktif odası olmayan öğrencileri listenin üstünde gösteriyoruz.
            students = studentService.listStudents().stream()
                    .sorted(Comparator.comparing(StudentOverview::hasActiveRoom))
                    .toList();
            rooms = placementService.listRoomsWithOccupancy();
        } catch (AppException e) {
            showError(e.getMessage());
            return;
        }

        if (students.isEmpty()) {
            showError("Yerleştirme yapmak için önce öğrenci kaydı oluşturun.");
            return;
        }
        if (rooms.isEmpty()) {
            showError("Yerleştirme yapmak için önce oda oluşturun.");
            return;
        }

        Dialog<Placement> dialog = new Dialog<>();
        dialog.setTitle("Öğrenciyi Odaya Yerleştir");
        ButtonType saveType = new ButtonType("Yerleştir", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, ButtonType.CANCEL);

        ComboBox<StudentOverview> studentBox = new ComboBox<>(FXCollections.observableArrayList(students));
        studentBox.setMaxWidth(Double.MAX_VALUE);
        studentBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(StudentOverview o) {
                if (o == null) {
                    return "";
                }
                String base = o.student().getFullName() + " (" + o.student().getStudentNo() + ")";
                return o.hasActiveRoom() ? base + " — Aktif: " + o.roomDisplay() : base;
            }

            @Override
            public StudentOverview fromString(String s) {
                return null;
            }
        });
        studentBox.getSelectionModel().selectFirst();

        ComboBox<Room> roomBox = createRoomComboBox(rooms);
        DatePicker startDatePicker = new DatePicker(LocalDate.now());
        startDatePicker.setMaxWidth(Double.MAX_VALUE);

        Label dialogError = createDialogErrorLabel();

        GridPane form = createFormGrid();
        form.addRow(0, new Label("Öğrenci:"), studentBox);
        form.addRow(1, new Label("Oda:"), roomBox);
        form.addRow(2, new Label("Başlangıç Tarihi:"), startDatePicker);

        VBox body = new VBox(10, form, dialogError);
        body.setPrefWidth(440);
        dialog.getDialogPane().setContent(body);

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveType);
        final Placement[] resultHolder = new Placement[1];
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                StudentOverview chosenStudent = studentBox.getValue();
                Room chosenRoom = roomBox.getValue();
                if (chosenStudent == null) {
                    throw new ValidationException("Lütfen bir öğrenci seçin.");
                }
                if (chosenRoom == null) {
                    throw new ValidationException("Lütfen bir oda seçin.");
                }
                resultHolder[0] = placementService.assignStudentToRoom(
                        chosenStudent.student().getId(), chosenRoom.getId(), startDatePicker.getValue());
            } catch (AppException e) {
                showDialogError(dialogError, e.getMessage());
                event.consume();
            }
        });

        dialog.setResultConverter(btn -> btn == saveType ? resultHolder[0] : null);
        dialog.showAndWait().ifPresent(created -> {
            refreshAll();
            showInfo(created.getStudentFullName() + ", " + created.getRoomLabel() + " odasına yerleştirildi.");
        });
    }

    private void openTransferDialog() {
        hideMessage();
        Placement selected = placementTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Oda değişikliği için listeden aktif bir yerleşim seçin.");
            return;
        }
        if (!selected.isActive()) {
            showError("Yalnızca aktif yerleşimi bulunan öğrenciler için oda değişikliği yapılabilir.");
            return;
        }

        List<Room> rooms;
        try {
            rooms = placementService.listRoomsWithOccupancy();
        } catch (AppException e) {
            showError(e.getMessage());
            return;
        }

        Dialog<Placement> dialog = new Dialog<>();
        dialog.setTitle("Oda Değişikliği");
        ButtonType saveType = new ButtonType("Odayı Değiştir", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, ButtonType.CANCEL);

        Label studentLabel = new Label(selected.getStudentFullName() + " (" + selected.getStudentNo() + ")");
        Label currentRoomLabel = new Label(selected.getRoomLabel());

        ComboBox<Room> targetRoomBox = createRoomComboBox(rooms);
        // Varsayılan olarak mevcut odadan farklı ve müsait ilk odayı seç.
        rooms.stream()
                .filter(r -> r.getId() != selected.getRoomId() && !r.isFull())
                .findFirst()
                .ifPresent(targetRoomBox::setValue);

        DatePicker transferDatePicker = new DatePicker(LocalDate.now());
        transferDatePicker.setMaxWidth(Double.MAX_VALUE);

        Label dialogError = createDialogErrorLabel();

        GridPane form = createFormGrid();
        form.addRow(0, new Label("Öğrenci:"), studentLabel);
        form.addRow(1, new Label("Mevcut Oda:"), currentRoomLabel);
        form.addRow(2, new Label("Yeni Oda:"), targetRoomBox);
        form.addRow(3, new Label("Değişiklik Tarihi:"), transferDatePicker);

        VBox body = new VBox(10, form, dialogError);
        body.setPrefWidth(430);
        dialog.getDialogPane().setContent(body);

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveType);
        final Placement[] resultHolder = new Placement[1];
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                Room target = targetRoomBox.getValue();
                if (target == null) {
                    throw new ValidationException("Lütfen hedef bir oda seçin.");
                }
                resultHolder[0] = placementService.transferStudent(
                        selected.getStudentId(), target.getId(), transferDatePicker.getValue());
            } catch (AppException e) {
                showDialogError(dialogError, e.getMessage());
                event.consume();
            }
        });

        dialog.setResultConverter(btn -> btn == saveType ? resultHolder[0] : null);
        dialog.showAndWait().ifPresent(moved -> {
            refreshAll();
            showInfo(moved.getStudentFullName() + ", " + selected.getRoomLabel()
                    + " odasından " + moved.getRoomLabel() + " odasına taşındı.");
        });
    }

    private void openEndPlacementDialog() {
        hideMessage();
        Placement selected = placementTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Odadan çıkarmak için listeden aktif bir yerleşim seçin.");
            return;
        }
        if (!selected.isActive()) {
            showError("Bu yerleşim zaten sonlandırılmış.");
            return;
        }

        Dialog<Placement> dialog = new Dialog<>();
        dialog.setTitle("Yerleşimi Sonlandır (Odadan Çıkar)");
        ButtonType saveType = new ButtonType("Sonlandır", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, ButtonType.CANCEL);

        DatePicker endDatePicker = new DatePicker(LocalDate.now());
        endDatePicker.setMaxWidth(Double.MAX_VALUE);

        Label dialogError = createDialogErrorLabel();

        GridPane form = createFormGrid();
        form.addRow(0, new Label("Öğrenci:"), new Label(selected.getStudentFullName()));
        form.addRow(1, new Label("Oda:"), new Label(selected.getRoomLabel()));
        form.addRow(2, new Label("Çıkış Tarihi:"), endDatePicker);

        VBox body = new VBox(10, form, dialogError);
        body.setPrefWidth(390);
        dialog.getDialogPane().setContent(body);

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveType);
        final Placement[] resultHolder = new Placement[1];
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                resultHolder[0] = placementService.endActivePlacement(
                        selected.getStudentId(), endDatePicker.getValue());
            } catch (AppException e) {
                showDialogError(dialogError, e.getMessage());
                event.consume();
            }
        });

        dialog.setResultConverter(btn -> btn == saveType ? resultHolder[0] : null);
        dialog.showAndWait().ifPresent(ended -> {
            refreshAll();
            showInfo(ended.getStudentFullName() + " öğrencisinin " + ended.getRoomLabel()
                    + " odasındaki yerleşimi sonlandırıldı.");
        });
    }

    // ------------------------------------------------------------------
    // Veri yenileme ve yardımcı metotlar
    // ------------------------------------------------------------------

    private void refreshAll() {
        refreshSummary();
        refreshPlacements();
        refreshOccupancy();
    }

    private void refreshSummary() {
        try {
            OccupancySummary summary = placementService.getOccupancySummary();
            totalRoomsValue.setText(String.valueOf(summary.totalRooms()));
            fullRoomsSubLabel.setText(summary.fullRooms() + " dolu oda");
            capacityValue.setText(String.valueOf(summary.totalCapacity()));
            occupiedValue.setText(String.valueOf(summary.occupiedBeds()));
            availableValue.setText(summary.availableBeds() + " (" + summary.formattedRate() + ")");
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    private void refreshPlacements() {
        try {
            List<Placement> rows = showHistoryCheck.isSelected()
                    ? placementService.listAllPlacements()
                    : placementService.listActivePlacements();
            placementTable.setItems(FXCollections.observableArrayList(rows));
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    private void refreshOccupancy() {
        try {
            Room previousSelection = occupancyTable.getSelectionModel().getSelectedItem();
            List<Room> rooms = placementService.listRoomsWithOccupancy();
            occupancyTable.setItems(FXCollections.observableArrayList(rooms));
            if (previousSelection != null) {
                rooms.stream()
                        .filter(r -> r.getId() == previousSelection.getId())
                        .findFirst()
                        .ifPresent(r -> occupancyTable.getSelectionModel().select(r));
            } else {
                selectedRoomOccupantsLabel.setText("Odadaki öğrencileri görmek için listeden bir oda seçin.");
            }
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    private static ComboBox<Room> createRoomComboBox(List<Room> rooms) {
        ComboBox<Room> box = new ComboBox<>(FXCollections.observableArrayList(rooms));
        box.setMaxWidth(Double.MAX_VALUE);
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Room r) {
                if (r == null) {
                    return "";
                }
                String suffix = r.isFull() ? " — DOLU" : "";
                return r.getFullLabel() + " (" + r.getOccupancyText() + suffix + ")";
            }

            @Override
            public Room fromString(String s) {
                return null;
            }
        });
        box.getSelectionModel().selectFirst();
        return box;
    }

    private static GridPane createFormGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(8, 0, 4, 0));
        return grid;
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