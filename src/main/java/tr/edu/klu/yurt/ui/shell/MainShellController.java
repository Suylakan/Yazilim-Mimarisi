package tr.edu.klu.yurt.ui.shell;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.session.SessionManager;
import tr.edu.klu.yurt.ui.Navigator;
import tr.edu.klu.yurt.ui.common.Icons;
import tr.edu.klu.yurt.ui.factory.HomePage;
import tr.edu.klu.yurt.ui.factory.MenuBadge;
import tr.edu.klu.yurt.ui.factory.NavigationItem;
import tr.edu.klu.yurt.ui.factory.RoleMenu;
import tr.edu.klu.yurt.ui.factory.RoleViewFactories;
import tr.edu.klu.yurt.ui.factory.RoleViewFactory;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Giriş sonrası ana ekran: sol menü (kenar çubuğu), üst çubuk ve içerik alanı.
 *
 * <p>Abstract Factory deseninin <b>istemcisidir</b>: ana sayfayı ({@link HomePage}) ve menüyü
 * ({@link RoleMenu}) oturumdaki kullanıcının rolüne ait aynı {@link RoleViewFactory}'den alır ve
 * yalnızca bu soyut türlerle çalışır. Bu sınıfta rol kontrolü ({@code if rol == ...}) yoktur;
 * öğrenci personel ekranlarına, personel öğrenci ekranlarına ulaşamaz.
 */
public class MainShellController {

    private static final String ACTIVE_STYLE = "nav-button-active";
    private static final String HOME_TITLE = "Ana Sayfa";
    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", TURKISH);

    @FXML
    private Label greetingLabel;
    @FXML
    private Label dateLabel;
    @FXML
    private Label avatarLabel;
    @FXML
    private Label userLabel;
    @FXML
    private Label roleLabel;
    @FXML
    private Button logoutButton;
    @FXML
    private VBox menuBox;
    @FXML
    private StackPane contentArea;

    private final List<Button> menuButtons = new ArrayList<>();
    private final List<MenuBadge> activeBadges = new ArrayList<>();

    @FXML
    private void initialize() {
        Optional<User> current = SessionManager.getInstance().getCurrentUser();
        if (current.isEmpty()) {
            Platform.runLater(Navigator::showLogin);
            return;
        }
        User user = current.get();
        showUser(user);
        logoutButton.setGraphic(Icons.create(Icons.LOGOUT, "button-icon"));

        RoleViewFactory viewFactory = RoleViewFactories.forRole(user.getRole());
        HomePage homePage = viewFactory.createHomePage(user);
        RoleMenu menu = viewFactory.createMenu(user);

        Button homeButton = addMenuButton(new NavigationItem(HOME_TITLE, homePage::createView).withIcon(Icons.HOME));
        menu.getItems().forEach(this::addMenuButton);
        homeButton.fire();
    }

    /** Üst çubuktaki karşılama, tarih ve kullanıcı kartını doldurur (role bakmadan, soyut User ile). */
    private void showUser(User user) {
        LocalDateTime now = LocalDateTime.now();
        greetingLabel.setText(greeting(now.getHour()) + ", " + user.getFirstName());
        dateLabel.setText(now.format(DATE_FORMAT));
        avatarLabel.setText(initials(user));
        userLabel.setText(user.getFullName());
        roleLabel.setText(user.getRole().getDisplayName());
    }

    private static String greeting(int hour) {
        if (hour >= 5 && hour < 12) {
            return "Günaydın";
        }
        if (hour >= 12 && hour < 18) {
            return "İyi günler";
        }
        return hour >= 18 && hour < 23 ? "İyi akşamlar" : "İyi geceler";
    }

    private static String initials(User user) {
        String first = user.getFirstName().isBlank() ? "" : user.getFirstName().substring(0, 1);
        String last = user.getLastName().isBlank() ? "" : user.getLastName().substring(0, 1);
        return (first + last).toUpperCase(TURKISH);
    }

    /**
     * Menü düğmesi: soldan simge, başlık ve (varsa) sağa yaslı sayaç rozeti. Düğmenin metni
     * erişilebilirlik için korunur; görünümü bu satır (graphic) çizer.
     */
    private Button addMenuButton(NavigationItem item) {
        Button button = new Button(item.title());
        button.getStyleClass().add("nav-button");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);

        Label title = new Label(item.title());
        title.getStyleClass().add("nav-label");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        if (item.icon() != null) {
            row.getChildren().add(Icons.create(item.icon(), "nav-icon"));
        }
        row.getChildren().addAll(title, spacer);
        if (item.badge() != null) {
            row.getChildren().add(createBadge(item.badge()));
        }
        // Satır, düğmenin iç genişliğini doldurur; böylece rozet sağ kenara yaslanır.
        row.prefWidthProperty().bind(Bindings.createDoubleBinding(
                () -> Math.max(0, button.getWidth() - button.snappedLeftInset() - button.snappedRightInset()),
                button.widthProperty(), button.paddingProperty()));
        button.setGraphic(row);

        button.setOnAction(event -> open(item, button));
        menuButtons.add(button);
        menuBox.getChildren().add(button);
        return button;
    }

    /** Rozeti oluşturur ve oturum boyunca etkinleştirir. */
    private Label createBadge(MenuBadge badge) {
        Label badgeLabel = new Label();
        badgeLabel.getStyleClass().add("nav-badge");
        badgeLabel.textProperty().bind(badge.textProperty());
        badgeLabel.visibleProperty().bind(badge.textProperty().isNotEmpty());
        badgeLabel.managedProperty().bind(badgeLabel.visibleProperty());
        badge.activate();
        activeBadges.add(badge);
        return badgeLabel;
    }

    private void open(NavigationItem item, Button source) {
        contentArea.getChildren().setAll(scrollable(item.viewSupplier().get()));
        activeBadges.forEach(MenuBadge::refresh);
        menuButtons.forEach(button -> button.getStyleClass().remove(ACTIVE_STYLE));
        source.getStyleClass().add(ACTIVE_STYLE);
    }

    /**
     * Sayfayı kaydırılabilir alana koyar: pencere yeterince büyükse sayfa alanı doldurur (tablolar
     * uzar), küçükse sayfa en küçük boyutunda kalır ve dikey kaydırma çubuğu çıkar; böylece alt
     * kısımdaki düğmeler hiçbir ekran boyutunda kesilmez.
     */
    private static ScrollPane scrollable(Node page) {
        StackPane container = new StackPane(page);
        container.getStyleClass().add("page-container");
        StackPane.setAlignment(page, Pos.TOP_LEFT);
        ScrollPane scroll = new ScrollPane(container);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("page-scroll");
        return scroll;
    }

    @FXML
    private void onLogout() {
        releaseResources();
        SessionManager.getInstance().logout();
        Navigator.showLogin();
    }

    /**
     * Oturum kapanırken ana ekranın gözlemci aboneliklerini bırakır: rozetler {@link MenuBadge#dispose()}
     * ile ayrılır; açık sayfa içerik alanından çıkarılır, böylece sahnesi {@code null} olur ve izin
     * ekranlarının sahne dinleyicisi aboneliği kaldırır. Yeni sahneye geçmek ({@code setScene}) eski
     * sayfayı sahneden ayırmadığı için bu adım olmadan gözlemciler paylaşılan yayıncıda kalırdı.
     */
    public void releaseResources() {
        activeBadges.forEach(MenuBadge::dispose);
        activeBadges.clear();
        contentArea.getChildren().clear();
    }
}
