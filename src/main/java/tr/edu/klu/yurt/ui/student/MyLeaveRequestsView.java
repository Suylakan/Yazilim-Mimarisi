package tr.edu.klu.yurt.ui.student;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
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
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.service.LeaveRequestService;
import tr.edu.klu.yurt.session.SessionManager;
import tr.edu.klu.yurt.ui.common.Views;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Öğrencinin izin talebi oluşturduğu, mevcut taleplerini (durum ve personel açıklamasıyla)
 * takip ettiği, bekleyen taleplerini iptal edebildiği ve geçmiş izinlerini listelediği ekran
 * (PRJ-2 A.5–A.8).
 *
 * <p><b>Observer</b> deseninde somut gözlemcidir: kendi taleplerine ilişkin bir olay
 * yayınlandığında tablo ve durum sayaçlarını otomatik yeniler.
 */
public class MyLeaveRequestsView implements LeaveRequestObserver {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private static final String FILTER_ALL = "Tümü";
    private static final String FILTER_PENDING = "Beklemede";
    private static final String FILTER_APPROVED = "Onaylandı";
    private static final String FILTER_REJECTED = "Reddedildi";
    private static final String FILTER_CANCELLED = "İptal Edildi";
    private static final String FILTER_PAST = "Geçmiş İzinler";

    private final LeaveRequestService leaveRequestService;
    private final SessionManager sessionManager;

    private final Label statusLabel = new Label();
    private final Label pendingCountLabel = new Label("0");
    private final Label approvedCountLabel = new Label("0");
    private final Label rejectedCountLabel = new Label("0");
    private final Label cancelledCountLabel = new Label("0");

    private final DatePicker startDatePicker = new DatePicker(LocalDate.now().plusDays(1));
    private final DatePicker endDatePicker = new DatePicker(LocalDate.now().plusDays(3));
    private final Label dayPreviewLabel = new Label();
    private final TextArea reasonArea = new TextArea();

    private final ComboBox<String> filterBox = new ComboBox<>();
    private final Button cancelButton = new Button("Seçili Talebi İptal Et");
    private final TableView<LeaveRequest> requestTable = new TableView<>();

    private List<LeaveRequest> allMyRequests = new ArrayList<>();

    public MyLeaveRequestsView() {
        this(new LeaveRequestService(), SessionManager.getInstance());
    }

    public MyLeaveRequestsView(LeaveRequestService leaveRequestService, SessionManager sessionManager) {
        this.leaveRequestService = Objects.requireNonNull(leaveRequestService, "leaveRequestService");
        this.sessionManager = Objects.requireNonNull(sessionManager, "sessionManager");
    }

    /** Öğrencinin "İzin Taleplerim" sayfasını oluşturur. */
    public Node createView() {
        statusLabel.setWrapText(true);
        hideMessage();

        HBox summaryCards = createSummaryCards();
        VBox formCard = createNewRequestCard();
        HBox toolbar = createToolbar();
        configureTable();
        VBox.setVgrow(requestTable, Priority.ALWAYS);

        VBox page = Views.page(
                "İzin Taleplerim",
                "Yeni izin talebi oluşturabilir, taleplerinizin durumunu, personel açıklamasını ve geçmiş izinlerinizi görebilirsiniz.",
                statusLabel,
                summaryCards,
                formCard,
                toolbar,
                requestTable);
        page.setFillWidth(true);

        // Ekran sahneye eklenince gözlemci olur, ekrandan ayrılınca aboneliği bırakır (bellek sızıntısı önlemi).
        page.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                leaveRequestService.getEventPublisher().subscribe(this);
            } else if (oldScene != null) {
                leaveRequestService.getEventPublisher().unsubscribe(this);
            }
        });

        updateDayPreview();
        refreshData();
        return page;
    }

    @Override
    public void onLeaveRequestEvent(LeaveRequestEvent event) {
        long currentId = sessionManager.getCurrentUser().map(User::getId).orElse(-1L);
        if (event.request().getStudentId() != currentId) {
            return;
        }
        Platform.runLater(() -> {
            refreshData();
            showInfo(event.type().getDescription() + " ("
                    + event.request().getStartDate().format(DATE_FORMAT) + " – "
                    + event.request().getEndDate().format(DATE_FORMAT) + ").");
        });
    }

    // ------------------------------------------------------------------
    // Sayfa bileşenleri
    // ------------------------------------------------------------------

    private HBox createSummaryCards() {
        HBox row = new HBox(12,
                createStatCard("Beklemede", pendingCountLabel, "#b26a00"),
                createStatCard("Onaylandı", approvedCountLabel, "#1b5e20"),
                createStatCard("Reddedildi", rejectedCountLabel, "#b3261e"),
                createStatCard("İptal Edildi", cancelledCountLabel, "#5b6b7f"));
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

    private VBox createNewRequestCard() {
        Label cardTitle = new Label("Yeni İzin Talebi Oluştur");
        cardTitle.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #1f3a5f;");

        startDatePicker.setMaxWidth(Double.MAX_VALUE);
        endDatePicker.setMaxWidth(Double.MAX_VALUE);
        startDatePicker.valueProperty().addListener((obs, o, n) -> updateDayPreview());
        endDatePicker.valueProperty().addListener((obs, o, n) -> updateDayPreview());

        reasonArea.setPromptText("İzin nedeninizi kısaca açıklayın (ör. Aile ziyareti, sağlık randevusu)...");
        reasonArea.setWrapText(true);
        reasonArea.setPrefRowCount(2);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(8);

        ColumnConstraints col1 = new ColumnConstraints();
        col1.setMinWidth(115);
        ColumnConstraints col2 = new ColumnConstraints();
        col2.setHgrow(Priority.ALWAYS);
        ColumnConstraints col3 = new ColumnConstraints();
        col3.setMinWidth(90);
        ColumnConstraints col4 = new ColumnConstraints();
        col4.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(col1, col2, col3, col4);

        grid.add(new Label("Başlangıç Tarihi:"), 0, 0);
        grid.add(startDatePicker, 1, 0);
        grid.add(new Label("Bitiş Tarihi:"), 2, 0);
        grid.add(endDatePicker, 3, 0);

        grid.add(new Label("İzin Nedeni:"), 0, 1);
        grid.add(reasonArea, 1, 1, 3, 1);

        Button submitButton = new Button("Talep Oluştur");
        submitButton.getStyleClass().add("primary-button");
        submitButton.setOnAction(e -> handleCreateRequest());

        Button clearButton = new Button("Temizle");
        clearButton.getStyleClass().add("secondary-button");
        clearButton.setOnAction(e -> clearForm());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actions = new HBox(10, dayPreviewLabel, spacer, clearButton, submitButton);
        actions.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(10, cardTitle, grid, actions);
        card.setPadding(new Insets(14));
        card.setStyle("-fx-background-color: white; -fx-border-color: #dde3ea; "
                + "-fx-border-radius: 8; -fx-background-radius: 8;");
        return card;
    }

    private HBox createToolbar() {
        filterBox.setItems(FXCollections.observableArrayList(
                FILTER_ALL, FILTER_PENDING, FILTER_APPROVED, FILTER_REJECTED, FILTER_CANCELLED, FILTER_PAST));
        filterBox.getSelectionModel().selectFirst();
        filterBox.setOnAction(e -> applyFilter());

        cancelButton.getStyleClass().add("secondary-button");
        cancelButton.setDisable(true);
        cancelButton.setOnAction(e -> handleCancelSelected());

        Button refreshButton = new Button("Yenile");
        refreshButton.getStyleClass().add("secondary-button");
        refreshButton.setOnAction(e -> {
            hideMessage();
            refreshData();
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox bar = new HBox(10, new Label("Filtre:"), filterBox, spacer, cancelButton, refreshButton);
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    private void configureTable() {
        requestTable.setPlaceholder(new Label("Görüntülenecek izin talebi bulunmuyor."));
        requestTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<LeaveRequest, String> startCol = new TableColumn<>("Başlangıç");
        startCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStartDate().format(DATE_FORMAT)));
        startCol.setMinWidth(95);

        TableColumn<LeaveRequest, String> endCol = new TableColumn<>("Bitiş");
        endCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEndDate().format(DATE_FORMAT)));
        endCol.setMinWidth(95);

        TableColumn<LeaveRequest, String> daysCol = new TableColumn<>("Gün");
        daysCol.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getDayCount())));
        daysCol.setMinWidth(55);

        TableColumn<LeaveRequest, String> statusCol = new TableColumn<>("Durum");
        statusCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatusDisplayName()));
        statusCol.setMinWidth(100);

        TableColumn<LeaveRequest, String> reasonCol = new TableColumn<>("İzin Nedeni");
        reasonCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getReason()));
        reasonCol.setMinWidth(170);

        TableColumn<LeaveRequest, String> noteCol = new TableColumn<>("Personel Açıklaması");
        noteCol.setCellValueFactory(c -> new SimpleStringProperty(Views.orDash(c.getValue().getStaffNote())));
        noteCol.setMinWidth(160);

        TableColumn<LeaveRequest, String> decidedCol = new TableColumn<>("Karar / İptal Tarihi");
        decidedCol.setCellValueFactory(c -> new SimpleStringProperty(formatDateTime(c.getValue().getDecidedAt())));
        decidedCol.setMinWidth(130);

        requestTable.getColumns().setAll(List.of(
                startCol, endCol, daysCol, statusCol, reasonCol, noteCol, decidedCol));

        requestTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) ->
                cancelButton.setDisable(newSel == null || !newSel.isPending()));
    }

    // ------------------------------------------------------------------
    // İşlemler
    // ------------------------------------------------------------------

    private void handleCreateRequest() {
        hideMessage();
        try {
            LeaveRequest created = leaveRequestService.createRequest(
                    startDatePicker.getValue(), endDatePicker.getValue(), reasonArea.getText());
            reasonArea.clear();
            refreshData();
            showInfo("İzin talebiniz oluşturuldu ("
                    + created.getStartDate().format(DATE_FORMAT) + " – "
                    + created.getEndDate().format(DATE_FORMAT) + "). Personel onayı bekleniyor.");
        } catch (AppException e) {
            showError(e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();
            showError("İzin talebi oluşturulurken beklenmedik bir hata oluştu.");
        }
    }

    private void handleCancelSelected() {
        hideMessage();
        LeaveRequest selected = requestTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("İptal etmek için listeden beklemedeki bir talebi seçin.");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("İzin Talebini İptal Et");
        confirm.setHeaderText(selected.getStartDate().format(DATE_FORMAT) + " – "
                + selected.getEndDate().format(DATE_FORMAT) + " tarihli izin talebi iptal edilecek.");
        confirm.setContentText("İptal edilen talep geçmişinizde \"İptal Edildi\" olarak görünür. Devam edilsin mi?");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }

        try {
            leaveRequestService.cancelMyRequest(selected.getId());
            refreshData();
            showInfo("İzin talebiniz iptal edildi.");
        } catch (AppException e) {
            showError(e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();
            showError("İzin talebi iptal edilirken beklenmedik bir hata oluştu.");
        }
    }

    private void refreshData() {
        try {
            allMyRequests = leaveRequestService.listMyRequests();
            updateCounters();
            applyFilter();
        } catch (AppException e) {
            showError(e.getMessage());
        } catch (RuntimeException e) {
            e.printStackTrace();
            showError("İzin talepleri yüklenirken beklenmedik bir hata oluştu.");
        }
    }

    private void updateCounters() {
        long pending = 0;
        long approved = 0;
        long rejected = 0;
        long cancelled = 0;
        for (LeaveRequest req : allMyRequests) {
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

    private void applyFilter() {
        String selected = filterBox.getValue();
        LocalDate today = LocalDate.now();
        List<LeaveRequest> filtered = allMyRequests.stream()
                .filter(req -> matchesFilter(req, selected, today))
                .toList();
        requestTable.getSelectionModel().clearSelection();
        requestTable.setItems(FXCollections.observableArrayList(filtered));
        requestTable.refresh();
        cancelButton.setDisable(true);
    }

    private static boolean matchesFilter(LeaveRequest req, String filter, LocalDate today) {
        if (filter == null || FILTER_ALL.equals(filter)) {
            return true;
        }
        if (FILTER_PAST.equals(filter)) {
            return req.isPast(today);
        }
        return filter.equals(req.getStatusDisplayName());
    }

    private void updateDayPreview() {
        LocalDate start = startDatePicker.getValue();
        LocalDate end = endDatePicker.getValue();
        if (start == null || end == null) {
            dayPreviewLabel.setText("Tarih aralığı seçin.");
            dayPreviewLabel.setStyle("-fx-text-fill: #5b6b7f;");
            return;
        }
        if (start.isAfter(end)) {
            dayPreviewLabel.setText("Başlangıç tarihi bitiş tarihinden sonra olamaz.");
            dayPreviewLabel.setStyle("-fx-text-fill: #b3261e; -fx-font-weight: bold;");
            return;
        }
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        dayPreviewLabel.setText("Seçili süre: " + days + " gün");
        dayPreviewLabel.setStyle("-fx-text-fill: #1f3a5f; -fx-font-weight: bold;");
    }

    private void clearForm() {
        startDatePicker.setValue(LocalDate.now().plusDays(1));
        endDatePicker.setValue(LocalDate.now().plusDays(3));
        reasonArea.clear();
        hideMessage();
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
