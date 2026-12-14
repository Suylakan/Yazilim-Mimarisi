package tr.edu.klu.yurt.ui.shell;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.session.SessionManager;
import tr.edu.klu.yurt.ui.Navigator;
import tr.edu.klu.yurt.ui.factory.HomePage;
import tr.edu.klu.yurt.ui.factory.MenuBadge;
import tr.edu.klu.yurt.ui.factory.NavigationItem;
import tr.edu.klu.yurt.ui.factory.RoleMenu;
import tr.edu.klu.yurt.ui.factory.RoleViewFactories;
import tr.edu.klu.yurt.ui.factory.RoleViewFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Giriş sonrası ana ekran: üst çubuk, sol menü ve içerik alanı.
 *
 * <p>Abstract Factory deseninin <b>istemcisidir</b>: ana sayfayı ({@link HomePage}) ve menüyü
 * ({@link RoleMenu}) oturumdaki kullanıcının rolüne ait aynı {@link RoleViewFactory}'den alır ve
 * yalnızca bu soyut türlerle çalışır. Bu sınıfta rol kontrolü ({@code if rol == ...}) yoktur;
 * öğrenci personel ekranlarına, personel öğrenci ekranlarına ulaşamaz.
 */
public class MainShellController {

    private static final String ACTIVE_STYLE = "nav-button-active";
    private static final String HOME_TITLE = "Ana Sayfa";

    @FXML
    private Label userLabel;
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
        userLabel.setText(user.getDisplayName());

        RoleViewFactory viewFactory = RoleViewFactories.forRole(user.getRole());
        HomePage homePage = viewFactory.createHomePage(user);
        RoleMenu menu = viewFactory.createMenu(user);

        Button homeButton = addMenuButton(new NavigationItem(HOME_TITLE, homePage::createView));
        menu.getItems().forEach(this::addMenuButton);
        homeButton.fire();
    }

    private Button addMenuButton(NavigationItem item) {
        Button button = new Button(item.title());
        button.getStyleClass().add("nav-button");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(event -> open(item, button));
        if (item.badge() != null) {
            attachBadge(button, item.badge());
        }
        menuButtons.add(button);
        menuBox.getChildren().add(button);
        return button;
    }

    /** Rozeti düğmenin sağında gösterir ve oturum boyunca etkinleştirir. */
    private void attachBadge(Button button, MenuBadge badge) {
        Label badgeLabel = new Label();
        badgeLabel.getStyleClass().add("nav-badge");
        badgeLabel.textProperty().bind(badge.textProperty());
        badgeLabel.visibleProperty().bind(badge.textProperty().isNotEmpty());
        button.setGraphic(badgeLabel);
        button.setContentDisplay(ContentDisplay.RIGHT);
        button.setGraphicTextGap(8);
        badge.activate();
        activeBadges.add(badge);
    }

    private void open(NavigationItem item, Button source) {
        contentArea.getChildren().setAll(item.viewSupplier().get());
        activeBadges.forEach(MenuBadge::refresh);
        menuButtons.forEach(button -> button.getStyleClass().remove(ACTIVE_STYLE));
        source.getStyleClass().add(ACTIVE_STYLE);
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
