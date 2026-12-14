package tr.edu.klu.yurt.ui.staff;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import tr.edu.klu.yurt.event.LeaveRequestEvent;
import tr.edu.klu.yurt.event.LeaveRequestObserver;
import tr.edu.klu.yurt.exception.AppException;
import tr.edu.klu.yurt.model.LeaveRequest;
import tr.edu.klu.yurt.model.LeaveStatus;
import tr.edu.klu.yurt.service.LeaveRequestService;
import tr.edu.klu.yurt.ui.common.Views;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Yurt personelinin bekleyen izin taleplerini incelediği, isteğe bağlı açıklama girerek
 * onayladığı veya reddettiği ekran (PRJ-2 B.10–B.11).
 *
 * <p><b>Observer</b> deseninde somut gözlemcidir: izin talebi olaylarında bekleyen talep
 * sayacını, sekme başlığını ve tabloları otomatik günceller. Kendi onay/red işleminden sonra da
 * tabloları doğrudan yenilemez; servisin yayınladığı olayla, menüdeki sayaçla birlikte güncellenir.
 */
public class LeaveRequestsView implements LeaveRequestObserver {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private static final String FILTER_ALL = "Tümü";

    private final LeaveRequestService leaveRequestService;

    private final Label statusLabel = new Label();
    private final Label pendingCountLabel = new Label("0");
    private final Label approvedCountLabel = new Label("0");
    private final Label rejectedCountLabel = new Label("0");
    private final Label cancelledCountLabel = new Label("0");

    private final Tab pendingTab = new Tab("Bekleyen Talepler (0)");
    private final Tab allTab = new Tab("Tüm Talepler");
    private final TableView<LeaveRequest> pendingTable = new TableView<>();
    private final TableView<LeaveRequest> allTable = new TableView<>();
    private final ComboBox<String> statusFilterBox = new ComboBox<>();

    private final Label detailStudentLabel = new Label("—");
    private final Label detailDatesLabel = new Label("—");
    private final Label detailStatusLabel = new Label("—");
    private final Label detailReasonLabel = new Label("—");
    private final Label detailDecisionLabel = new Label("—");
    private final TextArea staffNoteArea = new TextArea();
    private final Button approveButton = new Button("Onayla");
    private final Button rejectButton = new Button("Reddet");

    private List<LeaveRequest> allRequests = new ArrayList<>();
    private LeaveRequest selectedRequest;
    private TabPane tabPane;

    public LeaveRequestsView() {
        this(new LeaveRequestService());
    }

    public LeaveRequestsView(LeaveRequestService leaveRequestService) {
        this.leaveRequestService = Objects.requireNonNull(leaveRequestService, "leaveRequestService");
    }

    /** Personelin "İzin Talepleri" yönetim ekranını oluşturur. */
    public Node createView() {
        statusLabel.setWrapText(true);
        hideMessage();

        HBox summaryCards = createSummaryCards();
        TabPane tabs = createTabs();
        VBox.setVgrow(tabs, Priority.ALWAYS);
        VBox detailPanel = createDetailPanel();

        VBox page = Views.page(
                "İzin Talepleri",
                "Bekleyen öğrenci izin taleplerini inceleyebilir, isteğe bağlı açıklama ile onaylayabilir veya reddedebilirsiniz.",
                statusLabel,
                summaryCards,
                tabs,
                detailPanel);
        page.setFillWidth(true);

        page.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                leaveRequestService.getEventPublisher().subscribe(this);
            } else if (oldScene != null) {
                leaveRequestService.getEventPublisher().unsubscribe(this);
            }
        });

        refreshAll();
        return page;
    }

    @Override
    public void onLeaveRequestEvent(LeaveRequestEvent event) {
        Platform.runLater(this::refreshAll);
    }

    // ------------------------------------------------------------------
    // Sayfa bileşenleri
    // ------------------------------------------------------------------

    private HBox createSummaryCards() {
        HBox row = new HBox(12,
                createStatCard("Bekleyen Talep", pendingCountLabel, "#b26a00"),
                createStatCard("Onaylanan", approvedCountLabel, "#1b5e20"),
                createStatCard("Reddedilen", rejectedCountLabel, "#b3261e"),
                createStatCard("İptal Edilen", cancelledCountLabel, "#5b6b7f"));
        for (Node card : row.getChildren()) {
            HBox.setHgrow(card, Priority.ALWAYS);
        }
        return row;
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

    private TabPane createTabs() {
        configurePendingTable();
        configureAllTable();

        Button refreshPendingBtn = new Button("Yenile");
        refreshPendingBtn.getStyleClass().add("secondary-button");
        refreshPendingBtn.setOnAction(e -> {
            hideMessage();
            refreshAll();
        });
        HBox pendingBar = new HBox(10, new Label("En eski başvuru üstte listelenir."), new Region(), refreshPendingBtn);
        HBox.setHgrow(pendingBar.getChildren().get(1), Priority.ALWAYS);
        pendingBar.setAlignment(Pos.CENTER_LEFT);

        VBox pendingContent = new VBox(10, pendingBar, pendingTable);
        pendingContent.setPadding(new Insets(10, 0, 0, 0));
        VBox.setVgrow(pendingTable, Priority.ALWAYS);
        pendingTab.setContent(pendingContent);

        statusFilterBox.setItems(FXCollections.observableArrayList(
                FILTER_ALL,
                LeaveStatus.PENDING.getDisplayName(),
                LeaveStatus.APPROVED.getDisplayName(),
                LeaveStatus.REJECTED.getDisplayName(),
                LeaveStatus.CANCELLED.getDisplayName()));
        statusFilterBox.getSelectionModel().selectFirst();
        statusFilterBox.setOnAction(e -> applyAllFilter());

        Button refreshAllBtn = new Button("Yenile");
        refreshAllBtn.getStyleClass().add("secondary-button");
        refreshAllBtn.setOnAction(e -> {
            hideMessage();
            refreshAll();
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox allBar = new HBox(10, new Label("Durum:"), statusFilterBox, spacer, refreshAllBtn);
        allBar.setAlignment(Pos.CENTER_LEFT);

        VBox allContent = new VBox(10, allBar, allTable);
        allContent.setPadding(new Insets(10, 0, 0, 0));
        VBox.setVgrow(allTable, Priority.ALWAYS);
        allTab.setContent(allContent);

        TabPane tabs = new TabPane(pendingTab, allTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
            if (newTab == pendingTab) {
                selectRequest(pendingTable.getSelectionModel().getSelectedItem());
            } else {
                selectRequest(allTable.getSelectionModel().getSelectedItem());
            }
        });
        tabPane = tabs;
        return tabs;
    }

    private void configurePendingTable() {
        pendingTable.setPlaceholder(new Label("Bekleyen izin talebi bulunmuyor."));
        pendingTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        pendingTable.getColumns().setAll(List.of(
                column("Öğrenci No", r -> Views.orDash(r.getStudentNo()), 105),
                column("Ad Soyad", r -> Views.orDash(r.getStudentFullName()), 140),
                column("Oda", r -> Views.orDash(r.getRoomLabel()), 105),
                column("Başlangıç", r -> r.getStartDate().format(DATE_FORMAT), 95),
                column("Bitiş", r -> r.getEndDate().format(DATE_FORMAT), 95),
                column("Gün", r -> String.valueOf(r.getDayCount()), 50),
                column("İzin Nedeni", LeaveRequest::getReason, 170),
                column("Başvuru Tarihi", r -> formatDateTime(r.getCreatedAt()), 125)));

        pendingTable.getSelectionModel().selectedItemProperty().addListener((obs, o, selected) -> {
            if (selected != null) {
                selectRequest(selected);
            }
        });
    }

    private void configureAllTable() {
        allTable.setPlaceholder(new Label("Kayıtlı izin talebi bulunmuyor."));
        allTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        allTable.getColumns().setAll(List.of(
                column("Öğrenci No", r -> Views.orDash(r.getStudentNo()), 105),
                column("Ad Soyad", r -> Views.orDash(r.getStudentFullName()), 135),
                column("Oda", r -> Views.orDash(r.getRoomLabel()), 100),
                column("Başlangıç", r -> r.getStartDate().format(DATE_FORMAT), 90),
                column("Bitiş", r -> r.getEndDate().format(DATE_FORMAT), 90),
                column("Durum", LeaveRequest::getStatusDisplayName, 95),
                column("İzin Nedeni", LeaveRequest::getReason, 150),
                column("Personel Açıklaması", r -> Views.orDash(r.getStaffNote()), 150),
                column("Karar Tarihi", r -> formatDateTime(r.getDecidedAt()), 125)));

        allTable.getSelectionModel().selectedItemProperty().addListener((obs, o, selected) -> {
            if (selected != null) {
                selectRequest(selected);
            }
        });
    }

    private VBox createDetailPanel() {
        Label title = new Label("Seçili Talep Detayı ve Karar");
        title.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #1f3a5f;");

        detailReasonLabel.setWrapText(true);
        detailDecisionLabel.setWrapText(true);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(6);

        ColumnConstraints keyCol = new ColumnConstraints();
        keyCol.setMinWidth(120);
        ColumnConstraints valCol = new ColumnConstraints();
        valCol.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(keyCol, valCol);

        grid.addRow(0, boldLabel("Öğrenci:"), detailStudentLabel);
        grid.addRow(1, boldLabel("Tarih / Süre:"), detailDatesLabel);
        grid.addRow(2, boldLabel("Durum:"), detailStatusLabel);
        grid.addRow(3, boldLabel("İzin Nedeni:"), detailReasonLabel);
        grid.addRow(4, boldLabel("Karar Bilgisi:"), detailDecisionLabel);

        staffNoteArea.setPromptText("İsteğe bağlı personel açıklaması girebilirsiniz...");
        staffNoteArea.setWrapText(true);
        staffNoteArea.setPrefRowCount(2);
        staffNoteArea.setDisable(true);

        approveButton.getStyleClass().add("primary-button");
        approveButton.setDisable(true);
        approveButton.setOnAction(e -> handleDecision(true));

        rejectButton.getStyleClass().add("secondary-button");
        rejectButton.setStyle("-fx-border-color: #b3261e; -fx-text-fill: #b3261e; -fx-font-weight: bold;");
        rejectButton.setDisable(true);
        rejectButton.setOnAction(e -> handleDecision(false));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox buttonRow = new HBox(10, spacer, rejectButton, approveButton);
        buttonRow.setAlignment(Pos.CENTER_RIGHT);

        VBox card = new VBox(10, title, grid, new Label("Personel Açıklaması (isteğe bağlı):"), staffNoteArea, buttonRow);
        card.setPadding(new Insets(14));
        card.setStyle("-fx-background-color: white; -fx-border-color: #dde3ea; "
                + "-fx-border-radius: 8; -fx-background-radius: 8;");
        return card;
    }

    // ------------------------------------------------------------------
    // İşlemler
    // ------------------------------------------------------------------

    private void handleDecision(boolean approve) {
        hideMessage();
        if (selectedRequest == null) {
            showError("Lütfen önce listeden bir izin talebi seçin.");
            return;
        }

        String actionWord = approve ? "onaylanacak" : "reddedilecek";
        boolean confirmed = Views.confirm(
                approve ? "İzin Talebini Onayla" : "İzin Talebini Reddet",
                selectedRequest.getStudentFullName() + " öğrencisinin "
                        + selectedRequest.getStartDate().format(DATE_FORMAT) + " – "
                        + selectedRequest.getEndDate().format(DATE_FORMAT) + " izin talebi " + actionWord + ".",
                "Bu karar kaydedildikten sonra değiştirilemez. Devam edilsin mi?");
        if (!confirmed) {
            return;
        }

        String note = staffNoteArea.getText();
        try {
            LeaveRequest result = approve
                    ? leaveRequestService.approveRequest(selectedRequest.getId(), note)
                    : leaveRequestService.rejectRequest(selectedRequest.getId(), note);
            staffNoteArea.clear();
            // Tablolar ve sayaçlar burada ayrıca yenilenmez: servis karar sonrası olay yayınlar ve bu
            // ekran (gözlemci olarak) onLeaveRequestEvent ile yenilenir; menüdeki sayaç da aynı olayla güncellenir.
            showInfo(result.getStudentFullName() + " öğrencisinin izin talebi \""
                    + result.getStatusDisplayName() + "\" olarak güncellendi.");
        } catch (AppException e) {
            showError(e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();
            showError("İzin kararı kaydedilirken beklenmedik bir hata oluştu.");
        }
    }

    private void refreshAll() {
        try {
            List<LeaveRequest> pending = leaveRequestService.listPendingRequests();
            allRequests = leaveRequestService.listAllRequests();

            long previousId = selectedRequest == null ? -1 : selectedRequest.getId();

            pendingTable.setItems(FXCollections.observableArrayList(pending));
            pendingTable.refresh();
            pendingTab.setText("Bekleyen Talepler (" + pending.size() + ")");
            updateCounters();
            applyAllFilter();

            // Detay paneli yalnızca görünen sekmedeki seçimi gösterir; gizli sekmeden otomatik seçim
            // yapılmaz (aksi hâlde Onayla/Reddet görünmeyen bir talebe uygulanabilirdi).
            if (tabPane != null && tabPane.getSelectionModel().getSelectedItem() == allTab) {
                restoreSelection(allTable, previousId, false);
            } else {
                restoreSelection(pendingTable, previousId, true);
            }
        } catch (AppException e) {
            showError(e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();
            showError("İzin talepleri yüklenirken beklenmedik bir hata oluştu.");
        }
    }

    /**
     * Tablodaki seçimi aynı id'li talebe geri yükler. Talep artık listede yoksa
     * {@code fallbackToFirst} ise ilk satır, değilse hiçbir satır seçilmez.
     */
    private void restoreSelection(TableView<LeaveRequest> table, long previousId, boolean fallbackToFirst) {
        LeaveRequest target = table.getItems().stream()
                .filter(r -> r.getId() == previousId)
                .findFirst()
                .orElse(fallbackToFirst && !table.getItems().isEmpty() ? table.getItems().get(0) : null);
        if (target == null) {
            table.getSelectionModel().clearSelection();
        } else {
            table.getSelectionModel().select(target);
        }
        selectRequest(target);
    }

    private void updateCounters() {
        long pending = 0;
        long approved = 0;
        long rejected = 0;
        long cancelled = 0;
        for (LeaveRequest req : allRequests) {
            LeaveStatus status = req.getStatus();
            if (status == LeaveStatus.PENDING) {
                pending++;
            } else if (status == LeaveStatus.APPROVED) {
                approved++;
            } else if (status == LeaveStatus.REJECTED) {
                rejected++;
            } else if (status == LeaveStatus.CANCELLED) {
                cancelled++;
            }
        }
        pendingCountLabel.setText(String.valueOf(pending));
        approvedCountLabel.setText(String.valueOf(approved));
        rejectedCountLabel.setText(String.valueOf(rejected));
        cancelledCountLabel.setText(String.valueOf(cancelled));
    }

    private void applyAllFilter() {
        String selected = statusFilterBox.getValue();
        List<LeaveRequest> filtered = allRequests.stream()
                .filter(req -> selected == null || FILTER_ALL.equals(selected)
                        || selected.equals(req.getStatusDisplayName()))
                .toList();
        allTable.setItems(FXCollections.observableArrayList(filtered));
        allTable.refresh();
    }

    private void selectRequest(LeaveRequest request) {
        this.selectedRequest = request;
        if (request == null) {
            detailStudentLabel.setText("—");
            detailDatesLabel.setText("—");
            detailStatusLabel.setText("—");
            detailReasonLabel.setText("—");
            detailDecisionLabel.setText("—");
            staffNoteArea.clear();
            staffNoteArea.setDisable(true);
            approveButton.setDisable(true);
            rejectButton.setDisable(true);
            return;
        }

        String roomInfo = request.getRoomLabel() == null ? "Yerleştirilmedi" : request.getRoomLabel();
        detailStudentLabel.setText(Views.orDash(request.getStudentFullName())
                + " (" + Views.orDash(request.getStudentNo()) + ") — " + roomInfo);
        detailDatesLabel.setText(request.getStartDate().format(DATE_FORMAT) + " – "
                + request.getEndDate().format(DATE_FORMAT) + " (" + request.getDayCount() + " gün)");
        detailStatusLabel.setText(request.getStatusDisplayName());
        detailReasonLabel.setText(request.getReason());

        if (request.isFinal()) {
            String who = request.getDecidedByName() != null
                    ? request.getDecidedByName()
                    : (request.getStatus() == LeaveStatus.CANCELLED ? "Öğrenci tarafından iptal edildi" : "—");
            String note = request.getStaffNote() == null ? "" : " | Not: " + request.getStaffNote();
            detailDecisionLabel.setText(who + " (" + formatDateTime(request.getDecidedAt()) + ")" + note);
            staffNoteArea.setText(request.getStaffNote() == null ? "" : request.getStaffNote());
            staffNoteArea.setDisable(true);
            approveButton.setDisable(true);
            rejectButton.setDisable(true);
        } else {
            detailDecisionLabel.setText("Henüz karara bağlanmadı (Başvuru: " + formatDateTime(request.getCreatedAt()) + ")");
            staffNoteArea.clear();
            staffNoteArea.setDisable(false);
            approveButton.setDisable(false);
            rejectButton.setDisable(false);
        }
    }

    private static TableColumn<LeaveRequest, String> column(
            String title, java.util.function.Function<LeaveRequest, String> extractor, double minWidth) {
        TableColumn<LeaveRequest, String> col = new TableColumn<>(title);
        col.setCellValueFactory(cell -> new SimpleStringProperty(extractor.apply(cell.getValue())));
        col.setMinWidth(minWidth);
        return col;
    }

    private static Label boldLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("info-key");
        return label;
    }

    private static String formatDateTime(LocalDateTime dateTime) {
        return dateTime == null ? "—" : dateTime.format(DATE_TIME_FORMAT);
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
