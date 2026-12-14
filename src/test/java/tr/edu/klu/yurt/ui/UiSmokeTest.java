package tr.edu.klu.yurt.ui;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.klu.yurt.config.DatabaseManager;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.event.LeaveRequestEventPublisher;
import tr.edu.klu.yurt.model.LeaveRequest;
import tr.edu.klu.yurt.model.Staff;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.service.AuthService;
import tr.edu.klu.yurt.service.LeaveRequestService;
import tr.edu.klu.yurt.session.SessionManager;
import tr.edu.klu.yurt.ui.factory.StaffViewFactory;
import tr.edu.klu.yurt.ui.factory.StudentViewFactory;
import tr.edu.klu.yurt.ui.shell.MainShellController;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STAFF_PASSWORD;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STUDENT_PASSWORD;

/**
 * Ekranların (FXML + controller + rol fabrikaları + menüdeki tüm sayfalar) hatasız yüklendiğini ve
 * çıkışta gözlemci aboneliklerinin bırakıldığını doğrular.
 *
 * <p>Sayfalar varsayılan servisleri, yani {@link DatabaseManager} tekil örneğini kullanır. Gerçek
 * veritabanına dokunmamak için tekil örnek {@code yurt.db.path} ile geçici bir dosyaya yönlendirilir.
 * Ekranı olmayan bir ortamda JavaFX başlatılamazsa testler atlanır.
 */
class UiSmokeTest {

    private static final Student STUDENT = new Student(1, "ogrenci1", "ogrenci1@ornek.edu.tr", "Ahmet", "Kaya",
            null, "2024010001", null);
    private static final Staff STAFF = new Staff(2, "personel", "personel@ornek.edu.tr", "Ayşe", "Yılmaz",
            null, "Yurt Müdürü");

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void prepareDatabaseAndJavaFx() throws Exception {
        Path testDb = tempDir.resolve("ui-smoke.db").toAbsolutePath().normalize();
        System.setProperty("yurt.db.path", testDb.toString());
        DatabaseManager database = DatabaseManager.getInstance();
        assumeTrue(database.getDatabasePath().equals(testDb),
                "DatabaseManager daha önce başka bir yolla oluşturulmuş; gerçek veritabanına dokunmamak için atlanıyor");
        database.initialize();
        new DemoDataSeeder(database).seedIfEmpty();

        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException alreadyStarted) {
            // Toolkit başka bir testte başlatılmış olabilir.
        } catch (RuntimeException | UnsatisfiedLinkError e) {
            assumeTrue(false, "JavaFX başlatılamadı: " + e);
        }
        Platform.setImplicitExit(false);
    }

    @AfterEach
    void clearSession() throws Exception {
        // Gözlemcilerin Platform.runLater ile kuyruğa koyduğu yenilemeler, oturum ve geçici veritabanı
        // hâlâ geçerliyken bitsin diye önce JavaFX kuyruğu boşaltılır.
        onFxThread(() -> null);
        SessionManager.getInstance().logout();
    }

    @Test
    void loginViewLoads() throws Exception {
        Parent root = onFxThread(() -> Navigator.load("/fxml/login.fxml"));
        assertNotNull(root.lookup("#identifierField"));
        assertNotNull(root.lookup("#passwordField"));
    }

    @Test
    void studentShellShowsOnlyStudentMenu() throws Exception {
        assertMenu("ogrenci1", DEMO_STUDENT_PASSWORD, List.of("Ana Sayfa", "Profilim", "Odam", "İzin Taleplerim"));
    }

    @Test
    void staffShellShowsOnlyStaffMenu() throws Exception {
        assertMenu("personel", DEMO_STAFF_PASSWORD, List.of("Ana Sayfa", "Öğrenciler", "Odalar", "Yerleştirme",
                "İzin Talepleri", "İzinli Öğrenciler"));
    }

    @Test
    void homePagesBuildForBothRoles() throws Exception {
        onFxThread(() -> {
            assertNotNull(new StudentViewFactory().createHomePage(STUDENT).createView());
            assertNotNull(new StaffViewFactory().createHomePage(STAFF).createView());
            return null;
        });
    }

    @Test
    void pendingBadgeUpdatesAndLogoutReleasesAllLeaveObservers() throws Exception {
        AuthService auth = new AuthService();
        auth.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        LeaveRequestService leaveRequests = new LeaveRequestService();
        LeaveRequest request = leaveRequests.createRequest(
                LocalDate.now().plusDays(40), LocalDate.now().plusDays(41), "Arayüz testi");
        auth.login("personel", DEMO_STAFF_PASSWORD);

        LeaveRequestEventPublisher shared = LeaveRequestEventPublisher.shared();
        int before = shared.observerCount();
        onFxThread(() -> {
            Shell shell = loadShell();
            new Scene(shell.root()); // gerçek uygulamadaki gibi: sayfa sahneye girince abone olur
            Button leaveButton = shell.menuButton("İzin Talepleri");
            Label badge = (Label) leaveButton.getGraphic().lookup(".nav-badge");
            assertEquals("1", badge.getText());
            assertTrue(badge.isVisible());

            leaveButton.fire();
            // Sayfa kaydırma alanının içinde: ScrollPane içeriğini sahneye ilk CSS/yerleşim adımında
            // ekler. Gerçek uygulamada bu, kullanıcı tıklayamadan bir sonraki çizim adımında olur.
            shell.root().applyCss();
            shell.root().layout();
            assertEquals(before + 2, shared.observerCount(), "rozet + açık İzin Talepleri sayfası");

            // Karar başka bir bileşenden (servis) verilir; rozet yalnızca olayla güncellenir.
            leaveRequests.approveRequest(request.getId(), null);
            assertFalse(badge.isVisible());

            shell.controller().releaseResources();
            assertEquals(before, shared.observerCount(), "çıkışta tüm gözlemciler bırakılmalı");
            return null;
        });
    }

    private static void assertMenu(String username, String password, List<String> expectedTitles) throws Exception {
        User user = new AuthService().login(username, password);
        onFxThread(() -> {
            Shell shell = loadShell();
            Pane menu = (Pane) shell.root().lookup("#menuBox");
            Pane content = (Pane) shell.root().lookup("#contentArea");
            List<String> titles = menu.getChildren().stream().map(node -> ((Button) node).getText()).toList();
            assertEquals(expectedTitles, titles);
            assertEquals(user.getFullName(), ((Label) shell.root().lookup("#userLabel")).getText());
            assertEquals(user.getRole().getDisplayName(), ((Label) shell.root().lookup("#roleLabel")).getText());

            // Her menü öğesi açılabilmeli ve içerik alanına tek bir görünüm koymalı.
            for (var node : menu.getChildren()) {
                ((Button) node).fire();
                assertEquals(1, content.getChildren().size());
                assertTrue(node.getStyleClass().contains("nav-button-active"));
            }
            shell.controller().releaseResources();
            return null;
        });
    }

    private record Shell(Parent root, MainShellController controller) {
        Button menuButton(String title) {
            Pane menu = (Pane) root.lookup("#menuBox");
            return menu.getChildren().stream()
                    .map(node -> (Button) node)
                    .filter(button -> button.getText().equals(title))
                    .findFirst()
                    .orElseThrow();
        }
    }

    private static Shell loadShell() throws Exception {
        FXMLLoader loader = new FXMLLoader(Navigator.class.getResource("/fxml/main-shell.fxml"));
        Parent root = loader.load();
        return new Shell(root, loader.getController());
    }

    /** İşi JavaFX uygulama iş parçacığında çalıştırır ve sonucunu/hatasını döndürür. */
    private static <T> T onFxThread(Callable<T> work) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                result.set(work.call());
            } catch (Throwable t) {
                error.set(t);
            } finally {
                done.countDown();
            }
        });
        assertTrue(done.await(15, TimeUnit.SECONDS), "JavaFX işi zaman aşımına uğradı");
        if (error.get() instanceof Exception e) {
            throw e;
        }
        if (error.get() instanceof Error e) {
            throw e;
        }
        return result.get();
    }
}
