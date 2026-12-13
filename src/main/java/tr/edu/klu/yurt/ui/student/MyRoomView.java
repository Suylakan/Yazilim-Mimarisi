package tr.edu.klu.yurt.ui.student;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import tr.edu.klu.yurt.exception.AppException;
import tr.edu.klu.yurt.model.RoommateInfo;
import tr.edu.klu.yurt.model.StudentRoomInfo;
import tr.edu.klu.yurt.service.StudentPortalService;
import tr.edu.klu.yurt.ui.common.Views;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Öğrencinin kaldığı yurt/bina, oda numarası, kapasite, özellikler ve yalnızca kendi odasındaki
 * oda arkadaşlarının izin verilen temel bilgilerini görüntülediği ekran (PRJ-2 A.3, A.4, C.2).
 */
public class MyRoomView {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final StudentPortalService portalService;

    private final Label statusLabel = new Label();
    private final VBox emptyRoomCard = new VBox(8);
    private final VBox roomContentBox = new VBox(14);

    private final Label buildingValue = new Label("—");
    private final Label roomNoValue = new Label("—");
    private final Label occupancyValue = new Label("—");
    private final Label roommateCountValue = new Label("0");

    private final VBox roomDetailsContainer = new VBox();
    private final TableView<RoommateInfo> roommateTable = new TableView<>();

    public MyRoomView() {
        this(new StudentPortalService());
    }

    public MyRoomView(StudentPortalService portalService) {
        this.portalService = Objects.requireNonNull(portalService, "portalService");
    }

    /** Öğrencinin "Odam" sayfasını oluşturur. */
    public Node createView() {
        statusLabel.setWrapText(true);
        hideMessage();

        configureEmptyCard();
        configureRoomContent();

        Button refreshButton = new Button("Yenile");
        refreshButton.getStyleClass().add("secondary-button");
        refreshButton.setOnAction(e -> {
            hideMessage();
            refreshRoom();
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox toolbar = new HBox(10, spacer, refreshButton);
        toolbar.setAlignment(Pos.CENTER_RIGHT);

        VBox.setVgrow(roomContentBox, Priority.ALWAYS);

        VBox page = Views.page(
                "Odam",
                "Kaldığınız yurt, oda bilgileri ve oda arkadaşlarınızın temel bilgilerini görüntüleyebilirsiniz.",
                statusLabel,
                toolbar,
                emptyRoomCard,
                roomContentBox);
        page.setFillWidth(true);

        refreshRoom();
        return page;
    }

    // ------------------------------------------------------------------
    // Sayfa bileşenleri
    // ------------------------------------------------------------------

    private void configureEmptyCard() {
        Label title = new Label("Henüz bir odaya yerleştirilmediniz");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #1f3a5f;");
        Label detail = new Label(
                "Aktif bir oda yerleşiminiz bulunmuyor. Oda yerleştirme işlemleri için yurt personeliyle iletişime geçebilirsiniz.");
        detail.setWrapText(true);
        detail.setStyle("-fx-text-fill: #5b6b7f;");

        emptyRoomCard.getChildren().setAll(title, detail);
        emptyRoomCard.setPadding(new Insets(20));
        emptyRoomCard.setMaxWidth(640);
        emptyRoomCard.setStyle("-fx-background-color: white; -fx-border-color: #dde3ea; "
                + "-fx-border-radius: 8; -fx-background-radius: 8;");
        setSectionVisible(emptyRoomCard, false);
    }

    private void configureRoomContent() {
        HBox summaryCards = new HBox(12,
                createStatCard("Yurt / Blok", buildingValue, "#1f3a5f"),
                createStatCard("Oda Numarası", roomNoValue, "#1f5fa8"),
                createStatCard("Oda Doluluğu", occupancyValue, "#1b5e20"),
                createStatCard("Oda Arkadaşı", roommateCountValue, "#5b6b7f"));
        for (Node card : summaryCards.getChildren()) {
            HBox.setHgrow(card, Priority.ALWAYS);
        }

        Label roommatesTitle = new Label("Oda Arkadaşlarım");
        roommatesTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #1f3a5f;");

        configureRoommateTable();
        VBox.setVgrow(roommateTable, Priority.ALWAYS);

        Label privacyNote = Views.note(
                "Gizlilik ve güvenlik gereği yalnızca kendi odanızdaki öğrencilerin ad-soyad ve yerleşim tarihi bilgileri gösterilir.");

        roomContentBox.getChildren().setAll(
                summaryCards,
                roomDetailsContainer,
                roommatesTitle,
                roommateTable,
                privacyNote);
        setSectionVisible(roomContentBox, false);
    }

    private void configureRoommateTable() {
        roommateTable.setPlaceholder(new Label("Bu odada şu an başka öğrenci bulunmuyor."));
        roommateTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<RoommateInfo, String> nameCol = new TableColumn<>("Ad Soyad");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().fullName()));
        nameCol.setMinWidth(200);

        TableColumn<RoommateInfo, String> placedCol = new TableColumn<>("Odaya Yerleşim Tarihi");
        placedCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().placedSince().format(DATE_FORMAT)));
        placedCol.setMinWidth(160);

        roommateTable.getColumns().setAll(List.of(nameCol, placedCol));
    }

    private static VBox createStatCard(String title, Label valueLabel, String accentColor) {
        Label titleLabel = new Label(title);
        titleLabel.setStyle("-fx-text-fill: #5b6b7f; -fx-font-size: 12px; -fx-font-weight: bold;");
        valueLabel.setStyle("-fx-text-fill: " + accentColor + "; -fx-font-size: 20px; -fx-font-weight: bold;");

        VBox card = new VBox(4, titleLabel, valueLabel);
        card.setPadding(new Insets(10, 14, 10, 14));
        card.setStyle("-fx-background-color: white; -fx-border-color: #dde3ea; "
                + "-fx-border-radius: 8; -fx-background-radius: 8;");
        return card;
    }

    // ------------------------------------------------------------------
    // Veri yükleme
    // ------------------------------------------------------------------

    private void refreshRoom() {
        try {
            Optional<StudentRoomInfo> roomOpt = portalService.getMyRoomInfo();
            if (roomOpt.isEmpty()) {
                setSectionVisible(emptyRoomCard, true);
                setSectionVisible(roomContentBox, false);
                return;
            }

            StudentRoomInfo info = roomOpt.get();
            buildingValue.setText(info.buildingName());
            roomNoValue.setText(info.roomNo());
            occupancyValue.setText(info.occupancyText());
            roommateCountValue.setText(String.valueOf(info.roommateCount()));

            Map<String, String> details = new LinkedHashMap<>();
            details.put("Yurt / Bina", info.buildingName());
            details.put("Bina Adresi", info.buildingAddress());
            details.put("Oda Numarası", info.roomNo());
            details.put("Kapasite / Doluluk", info.occupancyText() + " (" + info.availableBeds() + " boş yatak)");
            details.put("Oda Özellikleri", info.features());
            details.put("Yerleşim Tarihim", info.placedSince().format(DATE_FORMAT));
            roomDetailsContainer.getChildren().setAll(Views.infoGrid(details));

            roommateTable.setItems(FXCollections.observableArrayList(info.roommates()));
            roommateTable.refresh();

            setSectionVisible(emptyRoomCard, false);
            setSectionVisible(roomContentBox, true);
        } catch (AppException e) {
            setSectionVisible(emptyRoomCard, false);
            setSectionVisible(roomContentBox, false);
            showError(e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();
            setSectionVisible(emptyRoomCard, false);
            setSectionVisible(roomContentBox, false);
            showError("Oda bilgileri yüklenirken beklenmedik bir hata oluştu.");
        }
    }

    private static void setSectionVisible(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    private void showError(String message) {
        statusLabel.setText(message);
        statusLabel.setStyle("-fx-text-fill: #b3261e; -fx-background-color: #fdecea; -fx-background-radius: 6; -fx-padding: 8 10;");
        statusLabel.setVisible(true);
        statusLabel.setManaged(true);
    }

    private void hideMessage() {
        statusLabel.setText("");
        statusLabel.setVisible(false);
        statusLabel.setManaged(false);
    }
}
