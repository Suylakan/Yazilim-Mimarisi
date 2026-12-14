package tr.edu.klu.yurt.ui.staff;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import tr.edu.klu.yurt.event.LeaveRequestEvent;
import tr.edu.klu.yurt.event.LeaveRequestObserver;
import tr.edu.klu.yurt.exception.AppException;
import tr.edu.klu.yurt.model.LeaveRequest;
import tr.edu.klu.yurt.service.LeaveRequestService;
import tr.edu.klu.yurt.ui.common.Views;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

/**
 * Personelin belirli bir tarih aralığında onaylı izni bulunan öğrencileri listelediği ekran
 * (PRJ-2 B.12).
 *
 * <p><b>Observer</b> deseninde somut gözlemcidir: yeni bir izin talebi onaylandığında
 * ({@link LeaveRequestEvent.Type#APPROVED}) ekrandaki listeyi otomatik yeniler.
 */
public class OnLeaveStudentsView implements LeaveRequestObserver {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final LeaveRequestService leaveRequestService;

    private final Label statusLabel = new Label();
    private final DatePicker fromPicker = new DatePicker(LocalDate.now());
    private final DatePicker toPicker = new DatePicker(LocalDate.now().plusDays(7));
    private final Label countLabel = new Label("0 kayıt");
    private final TableView<LeaveRequest> table = new TableView<>();

    public OnLeaveStudentsView() {
        this(new LeaveRequestService());
    }

    public OnLeaveStudentsView(LeaveRequestService leaveRequestService) {
        this.leaveRequestService = Objects.requireNonNull(leaveRequestService, "leaveRequestService");
    }

    /** Personelin "İzinli Öğrenciler" ekranını oluşturur. */
    public Node createView() {
        statusLabel.setWrapText(true);
        hideMessage();

        VBox filterCard = createFilterBar();
        configureTable();
        VBox.setVgrow(table, Priority.ALWAYS);

        VBox page = Views.page(
                "İzinli Öğrenciler",
                "Belirli bir tarih aralığında onaylı izni bulunan öğrencileri listeleyebilirsiniz.",
                statusLabel,
                filterCard,
                table);
        page.setFillWidth(true);

        page.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                leaveRequestService.getEventPublisher().subscribe(this);
            } else if (oldScene != null) {
                leaveRequestService.getEventPublisher().unsubscribe(this);
            }
        });

        loadRange();
        return page;
    }

    @Override
    public void onLeaveRequestEvent(LeaveRequestEvent event) {
        if (event.type() == LeaveRequestEvent.Type.APPROVED) {
            Platform.runLater(this::loadRange);
        }
    }

    // ------------------------------------------------------------------
    // Sayfa bileşenleri
    // ------------------------------------------------------------------

    private VBox createFilterBar() {
        fromPicker.setPrefWidth(138);
        toPicker.setPrefWidth(138);

        Label fromLabel = new Label("Başlangıç:");
        fromLabel.setMinWidth(Region.USE_PREF_SIZE);
        Label toLabel = new Label("Bitiş:");
        toLabel.setMinWidth(Region.USE_PREF_SIZE);

        Button listButton = new Button("Listele");
        listButton.getStyleClass().add("primary-button");
        listButton.setMinWidth(Region.USE_PREF_SIZE);
        listButton.setOnAction(e -> {
            hideMessage();
            loadRange();
        });

        Button todayButton = new Button("Bugün");
        todayButton.getStyleClass().add("secondary-button");
        todayButton.setMinWidth(Region.USE_PREF_SIZE);
        todayButton.setOnAction(e -> {
            LocalDate today = LocalDate.now();
            fromPicker.setValue(today);
            toPicker.setValue(today);
            hideMessage();
            loadRange();
        });

        Button weekButton = new Button("Önümüzdeki 7 Gün");
        weekButton.getStyleClass().add("secondary-button");
        weekButton.setMinWidth(Region.USE_PREF_SIZE);
        weekButton.setOnAction(e -> {
            LocalDate today = LocalDate.now();
            fromPicker.setValue(today);
            toPicker.setValue(today.plusDays(7));
            hideMessage();
            loadRange();
        });

        countLabel.getStyleClass().add("text-strong");
        countLabel.setMinWidth(Region.USE_PREF_SIZE);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox topRow = new HBox(10, fromLabel, fromPicker, toLabel, toPicker, listButton, spacer, countLabel);
        topRow.setAlignment(Pos.CENTER_LEFT);

        Label quickLabel = new Label("Hızlı aralık:");
        quickLabel.getStyleClass().add("text-muted");
        quickLabel.setMinWidth(Region.USE_PREF_SIZE);

        HBox quickRow = new HBox(8, quickLabel, todayButton, weekButton);
        quickRow.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(8, topRow, quickRow);
        card.setPadding(new Insets(12, 14, 12, 14));
        card.getStyleClass().add("card");
        return card;
    }

    private void configureTable() {
        table.setPlaceholder(new Label("Seçili tarih aralığında onaylı izinli öğrenci bulunmuyor."));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<LeaveRequest, String> noCol = new TableColumn<>("Öğrenci No");
        noCol.setCellValueFactory(c -> new SimpleStringProperty(Views.orDash(c.getValue().getStudentNo())));
        noCol.setMinWidth(90);

        TableColumn<LeaveRequest, String> nameCol = new TableColumn<>("Ad Soyad");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(Views.orDash(c.getValue().getStudentFullName())));
        nameCol.setMinWidth(115);

        TableColumn<LeaveRequest, String> roomCol = new TableColumn<>("Oda");
        roomCol.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getRoomLabel() == null ? "Yerleştirilmedi" : c.getValue().getRoomLabel()));
        roomCol.setMinWidth(85);

        TableColumn<LeaveRequest, String> startCol = new TableColumn<>("İzin Başlangıç");
        startCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStartDate().format(DATE_FORMAT)));
        startCol.setMinWidth(90);

        TableColumn<LeaveRequest, String> endCol = new TableColumn<>("İzin Bitiş");
        endCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEndDate().format(DATE_FORMAT)));
        endCol.setMinWidth(90);

        TableColumn<LeaveRequest, String> daysCol = new TableColumn<>("Gün");
        daysCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getDayCount())));
        daysCol.setMinWidth(45);

        TableColumn<LeaveRequest, String> reasonCol = new TableColumn<>("İzin Nedeni");
        reasonCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getReason()));
        reasonCol.setMinWidth(110);

        TableColumn<LeaveRequest, String> noteCol = new TableColumn<>("Personel Açıklaması");
        noteCol.setCellValueFactory(c -> new SimpleStringProperty(Views.orDash(c.getValue().getStaffNote())));
        noteCol.setMinWidth(110);

        table.getColumns().setAll(List.of(
                noCol, nameCol, roomCol, startCol, endCol, daysCol, reasonCol, noteCol));
    }

    private void loadRange() {
        try {
            List<LeaveRequest> results = leaveRequestService.listApprovedStudentsInRange(
                    fromPicker.getValue(), toPicker.getValue());
            table.setItems(FXCollections.observableArrayList(results));
            table.refresh();
            countLabel.setText(results.size() + " izinli kayıt");
        } catch (AppException e) {
            table.setItems(FXCollections.observableArrayList());
            countLabel.setText("0 izinli kayıt");
            showError(e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();
            showError("İzinli öğrenciler listelenirken beklenmedik bir hata oluştu.");
        }
    }

    private void showError(String message) {
        statusLabel.setText(message);
        Views.styleAsError(statusLabel);
        statusLabel.setVisible(true);
        statusLabel.setManaged(true);
    }

    private void hideMessage() {
        statusLabel.setText("");
        statusLabel.setVisible(false);
        statusLabel.setManaged(false);
    }
}
