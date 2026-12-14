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
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import tr.edu.klu.yurt.exception.AppException;
import tr.edu.klu.yurt.model.Building;
import tr.edu.klu.yurt.model.Room;
import tr.edu.klu.yurt.service.RoomService;
import tr.edu.klu.yurt.service.search.RoomSearchStrategy;
import tr.edu.klu.yurt.ui.common.Views;

import java.util.List;

/**
 * Personelin bina ve oda CRUD işlemleri ile Strategy tabanlı oda araması yaptığı ekran
 * (PRJ-2 B.5, B.6, B.13).
 */

public class RoomsView {

    private final RoomService roomService;

    private final Label statusLabel = new Label();
    private final TableView<Room> roomTable = new TableView<>();
    private final TableView<Building> buildingTable = new TableView<>();
    private final ComboBox<RoomSearchStrategy> searchStrategyBox = new ComboBox<>();
    private final TextField searchField = new TextField();

    public RoomsView() {
        this(new RoomService());
    }

    public RoomsView(RoomService roomService) {
        this.roomService = roomService;
    }

    /** Odalar ve Binalar yönetim sayfasını oluşturur. */
    public Node createView() {
        statusLabel.setWrapText(true);
        hideMessage();

        TabPane tabs = new TabPane(createRoomsTab(), createBuildingsTab());
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox.setVgrow(tabs, Priority.ALWAYS);

        VBox page = Views.page(
                "Odalar ve Binalar",
                "Yurt binalarını ve odalarını ekleyebilir, güncelleyebilir, silebilir ve arayabilirsiniz.",
                statusLabel,
                tabs);
        page.setFillWidth(true);

        refreshAll();
        return page;
    }

    // ------------------------------------------------------------------
    // Odalar sekmesi
    // ------------------------------------------------------------------

    private Tab createRoomsTab() {
        searchStrategyBox.setItems(FXCollections.observableArrayList(RoomService.availableSearchStrategies()));
        searchStrategyBox.getSelectionModel().selectFirst();
        searchStrategyBox.setPrefWidth(130);

        searchField.setPromptText("Arama metni...");
        searchField.setPrefWidth(220);
        searchField.setOnAction(event -> runRoomSearch());

        Button searchButton = new Button("Ara");
        searchButton.getStyleClass().add("secondary-button");
        searchButton.setOnAction(event -> runRoomSearch());

        Button clearButton = new Button("Temizle");
        clearButton.getStyleClass().add("secondary-button");
        clearButton.setOnAction(event -> {
            searchField.clear();
            refreshRooms();
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button addButton = new Button("+ Yeni Oda");
        addButton.getStyleClass().add("primary-button");
        addButton.setOnAction(event -> openRoomDialog(null));

        Button editButton = new Button("Düzenle");
        editButton.getStyleClass().add("secondary-button");
        editButton.setOnAction(event -> editSelectedRoom());

        Button deleteButton = new Button("Sil");
        deleteButton.getStyleClass().add("secondary-button");
        deleteButton.setOnAction(event -> deleteSelectedRoom());

        HBox toolbar = new HBox(8, searchStrategyBox, searchField, searchButton, clearButton,
                spacer, addButton, editButton, deleteButton);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        configureRoomTable();
        VBox.setVgrow(roomTable, Priority.ALWAYS);

        VBox content = new VBox(12, toolbar, roomTable);
        content.setPadding(new Insets(12, 0, 0, 0));
        return new Tab("Odalar", content);
    }

    private void configureRoomTable() {
        roomTable.setPlaceholder(new Label("Gösterilecek oda bulunamadı."));
        roomTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<Room, String> buildingCol = new TableColumn<>("Bina");
        buildingCol.setCellValueFactory(data -> new SimpleStringProperty(Views.orDash(data.getValue().getBuildingName())));
        buildingCol.setPrefWidth(130);

        TableColumn<Room, String> roomNoCol = new TableColumn<>("Oda No");
        roomNoCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getRoomNo()));
        roomNoCol.setPrefWidth(100);

        TableColumn<Room, Number> capacityCol = new TableColumn<>("Kapasite");
        capacityCol.setCellValueFactory(data -> new SimpleIntegerProperty(data.getValue().getCapacity()));
        capacityCol.setPrefWidth(90);

        TableColumn<Room, String> occupancyCol = new TableColumn<>("Doluluk");
        occupancyCol.setCellValueFactory(data -> {
            Room room = data.getValue();
            String label = room.getOccupancyText() + (room.isFull() ? " (Dolu)" : " (" + room.getAvailableBeds() + " boş)");
            return new SimpleStringProperty(label);
        });
        occupancyCol.setPrefWidth(140);

        TableColumn<Room, String> featuresCol = new TableColumn<>("Özellikler");
        featuresCol.setCellValueFactory(data -> new SimpleStringProperty(Views.orDash(data.getValue().getFeatures())));

        roomTable.getColumns().setAll(List.of(buildingCol, roomNoCol, capacityCol, occupancyCol, featuresCol));
    }

    private void runRoomSearch() {
        hideMessage();
        try {
            RoomSearchStrategy strategy = searchStrategyBox.getValue();
            roomTable.setItems(FXCollections.observableArrayList(
                    roomService.searchRooms(strategy, searchField.getText())));
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    private void editSelectedRoom() {
        Room selected = roomTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Düzenlemek için listeden bir oda seçin.");
            return;
        }
        openRoomDialog(selected);
    }

    private void deleteSelectedRoom() {
        hideMessage();
        Room selected = roomTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Silmek için listeden bir oda seçin.");
            return;
        }
        if (!confirm("Odayı Sil", selected.getFullLabel() + " odasını silmek istediğinize emin misiniz?")) {
            return;
        }
        try {
            roomService.deleteRoom(selected.getId());
            refreshRooms();
            showInfo(selected.getFullLabel() + " odası silindi.");
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    private void openRoomDialog(Room existing) {
        hideMessage();
        List<Building> buildings;
        try {
            buildings = roomService.listBuildings();
        } catch (AppException e) {
            showError(e.getMessage());
            return;
        }
        if (buildings.isEmpty()) {
            showError("Oda eklemek için önce 'Binalar' sekmesinden en az bir bina ekleyin.");
            return;
        }

        Dialog<Room> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Yeni Oda Ekle" : "Oda Bilgilerini Güncelle");
        ButtonType saveType = new ButtonType("Kaydet", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, Views.CANCEL);

        ComboBox<Building> buildingBox = new ComboBox<>(FXCollections.observableArrayList(buildings));
        buildingBox.setMaxWidth(Double.MAX_VALUE);
        buildingBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Building building) {
                return building == null ? "" : building.getName();
            }

            @Override
            public Building fromString(String text) {
                return null;
            }
        });

        TextField roomNoField = new TextField();
        roomNoField.setPromptText("Ör. 101");

        // Spinner yerine yalnızca rakam kabul eden alan: Spinner aralık dışı değeri (ör. 0 veya 30)
        // sessizce sınıra yuvarladığı için servisin Türkçe doğrulama mesajı hiç görünmüyordu.
        TextField capacityField = new TextField(String.valueOf(existing == null ? 2 : existing.getCapacity()));
        capacityField.setPromptText("Ör. 2");
        capacityField.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().matches("\\d{0,4}") ? change : null));

        TextField featuresField = new TextField();
        featuresField.setPromptText("Ör. Balkonlu, Çalışma masası");

        if (existing != null) {
            buildings.stream()
                    .filter(b -> b.getId() == existing.getBuildingId())
                    .findFirst()
                    .ifPresent(buildingBox::setValue);
            roomNoField.setText(existing.getRoomNo());
            featuresField.setText(existing.getFeatures() == null ? "" : existing.getFeatures());
        } else {
            buildingBox.getSelectionModel().selectFirst();
        }

        Label dialogError = createDialogErrorLabel();

        GridPane form = createFormGrid();
        form.addRow(0, new Label("Bina:"), buildingBox);
        form.addRow(1, new Label("Oda No:"), roomNoField);
        form.addRow(2, new Label("Kapasite:"), capacityField);
        form.addRow(3, new Label("Özellikler:"), featuresField);

        VBox body = new VBox(10, form, dialogError);
        body.setPrefWidth(380);
        dialog.getDialogPane().setContent(body);

        // Hatalı girişte pencerenin kapanmaması için Kaydet butonunu filtreliyoruz.
        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveType);
        final Room[] savedResult = new Room[1];
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                Building selectedBuilding = buildingBox.getValue();
                if (selectedBuilding == null) {
                    throw new tr.edu.klu.yurt.exception.ValidationException("Lütfen bir bina seçin.");
                }
                int capacity = parseCapacity(capacityField);
                if (existing == null) {
                    savedResult[0] = roomService.createRoom(
                            selectedBuilding.getId(), roomNoField.getText(), capacity, featuresField.getText());
                } else {
                    savedResult[0] = roomService.updateRoom(
                            existing.getId(), selectedBuilding.getId(), roomNoField.getText(), capacity, featuresField.getText());
                }
            } catch (AppException e) {
                showDialogError(dialogError, e.getMessage());
                event.consume();
            }
        });

        dialog.setResultConverter(button -> button == saveType ? savedResult[0] : null);
        dialog.showAndWait().ifPresent(saved -> {
            refreshRooms();
            showInfo(existing == null
                    ? saved.getFullLabel() + " odası eklendi."
                    : saved.getFullLabel() + " odası güncellendi.");
        });
    }

    // ------------------------------------------------------------------
    // Binalar sekmesi
    // ------------------------------------------------------------------

    private Tab createBuildingsTab() {
        Button addButton = new Button("+ Yeni Bina");
        addButton.getStyleClass().add("primary-button");
        addButton.setOnAction(event -> openBuildingDialog(null));

        Button editButton = new Button("Düzenle");
        editButton.getStyleClass().add("secondary-button");
        editButton.setOnAction(event -> editSelectedBuilding());

        Button deleteButton = new Button("Sil");
        deleteButton.getStyleClass().add("secondary-button");
        deleteButton.setOnAction(event -> deleteSelectedBuilding());

        HBox toolbar = new HBox(8, addButton, editButton, deleteButton);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        configureBuildingTable();
        VBox.setVgrow(buildingTable, Priority.ALWAYS);

        VBox content = new VBox(12, toolbar, buildingTable);
        content.setPadding(new Insets(12, 0, 0, 0));
        return new Tab("Binalar", content);
    }

    private void configureBuildingTable() {
        buildingTable.setPlaceholder(new Label("Kayıtlı bina bulunamadı."));
        buildingTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<Building, String> nameCol = new TableColumn<>("Bina Adı");
        nameCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getName()));
        nameCol.setPrefWidth(180);

        TableColumn<Building, String> addressCol = new TableColumn<>("Adres");
        addressCol.setCellValueFactory(data -> new SimpleStringProperty(Views.orDash(data.getValue().getAddress())));

        buildingTable.getColumns().setAll(List.of(nameCol, addressCol));
    }

    private void editSelectedBuilding() {
        Building selected = buildingTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Düzenlemek için listeden bir bina seçin.");
            return;
        }
        openBuildingDialog(selected);
    }

    private void deleteSelectedBuilding() {
        hideMessage();
        Building selected = buildingTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Silmek için listeden bir bina seçin.");
            return;
        }
        if (!confirm("Binayı Sil", "'" + selected.getName() + "' binasını silmek istediğinize emin misiniz?")) {
            return;
        }
        try {
            roomService.deleteBuilding(selected.getId());
            refreshAll();
            showInfo("'" + selected.getName() + "' binası silindi.");
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    private void openBuildingDialog(Building existing) {
        hideMessage();
        Dialog<Building> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Yeni Bina Ekle" : "Bina Bilgilerini Güncelle");
        ButtonType saveType = new ButtonType("Kaydet", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, Views.CANCEL);

        TextField nameField = new TextField(existing == null ? "" : existing.getName());
        nameField.setPromptText("Ör. C Blok");

        TextField addressField = new TextField(
                existing == null || existing.getAddress() == null ? "" : existing.getAddress());
        addressField.setPromptText("Ör. Kayalı Kampüsü, Kırklareli");

        Label dialogError = createDialogErrorLabel();

        GridPane form = createFormGrid();
        form.addRow(0, new Label("Bina Adı:"), nameField);
        form.addRow(1, new Label("Adres:"), addressField);

        VBox body = new VBox(10, form, dialogError);
        body.setPrefWidth(360);
        dialog.getDialogPane().setContent(body);

        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveType);
        final Building[] savedResult = new Building[1];
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                if (existing == null) {
                    savedResult[0] = roomService.createBuilding(nameField.getText(), addressField.getText());
                } else {
                    savedResult[0] = roomService.updateBuilding(
                            existing.getId(), nameField.getText(), addressField.getText());
                }
            } catch (AppException e) {
                showDialogError(dialogError, e.getMessage());
                event.consume();
            }
        });

        dialog.setResultConverter(button -> button == saveType ? savedResult[0] : null);
        dialog.showAndWait().ifPresent(saved -> {
            refreshAll();
            showInfo(existing == null
                    ? "'" + saved.getName() + "' binası eklendi."
                    : "'" + saved.getName() + "' binası güncellendi.");
        });
    }

    // ------------------------------------------------------------------
    // Yardımcı metotlar
    // ------------------------------------------------------------------

    private void refreshAll() {
        refreshBuildings();
        refreshRooms();
    }

    private void refreshBuildings() {
        try {
            buildingTable.setItems(FXCollections.observableArrayList(roomService.listBuildings()));
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    private void refreshRooms() {
        try {
            String query = searchField.getText();
            if (query != null && !query.isBlank() && searchStrategyBox.getValue() != null) {
                roomTable.setItems(FXCollections.observableArrayList(
                        roomService.searchRooms(searchStrategyBox.getValue(), query)));
            } else {
                roomTable.setItems(FXCollections.observableArrayList(roomService.listRooms()));
            }
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    /** Kapasite alanını tam sayıya çevirir; alt sınır (en az 1) kontrolü serviste yapılır. */
    private static int parseCapacity(TextField field) {
        String text = field.getText() == null ? "" : field.getText().strip();
        if (text.isEmpty()) {
            throw new tr.edu.klu.yurt.exception.ValidationException("Kapasite boş bırakılamaz.");
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new tr.edu.klu.yurt.exception.ValidationException("Kapasite geçerli bir tam sayı olmalıdır.");
        }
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

    private static boolean confirm(String title, String message) {
        return Views.confirm(title, null, message);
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