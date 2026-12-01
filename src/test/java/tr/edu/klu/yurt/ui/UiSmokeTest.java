package tr.edu.klu.yurt.ui;

import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tr.edu.klu.yurt.model.Staff;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.session.SessionManager;
import tr.edu.klu.yurt.ui.factory.StaffViewFactory;
import tr.edu.klu.yurt.ui.factory.StudentViewFactory;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.Callable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Ekranların (FXML + controller + rol fabrikaları) hatasız yüklendiğini doğrular.
 * Ekranı olmayan bir ortamda JavaFX başlatılamazsa testler atlanır.
 */
class UiSmokeTest {

    private static final Student STUDENT = new Student(1, "ogrenci1", "ogrenci1@ornek.edu.tr", "Ahmet", "Kaya",
            null, "2024010001", null);
    private static final Staff STAFF = new Staff(2, "personel", "personel@ornek.edu.tr", "Ayşe", "Yılmaz",
            null, "Yurt Müdürü");

    @BeforeAll
    static void startJavaFx() {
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
    void clearSession() {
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
        assertMenu(STUDENT, List.of("Ana Sayfa", "Profilim", "Odam", "İzin Taleplerim"));
    }

    @Test
    void staffShellShowsOnlyStaffMenu() throws Exception {
        assertMenu(STAFF, List.of("Ana Sayfa", "Öğrenciler", "Odalar", "Yerleştirme", "İzin Talepleri",
                "İzinli Öğrenciler"));
    }

    @Test
    void homePagesBuildForBothRoles() throws Exception {
        onFxThread(() -> {
            assertNotNull(new StudentViewFactory().createHomePage(STUDENT).createView());
            assertNotNull(new StaffViewFactory().createHomePage(STAFF).createView());
            return null;
        });
    }

    private static void assertMenu(User user, List<String> expectedTitles) throws Exception {
        SessionManager.getInstance().login(user);
        onFxThread(() -> {
            Parent root = Navigator.load("/fxml/main-shell.fxml");
            Pane menu = (Pane) root.lookup("#menuBox");
            Pane content = (Pane) root.lookup("#contentArea");
            List<String> titles = menu.getChildren().stream().map(node -> ((Button) node).getText()).toList();
            assertEquals(expectedTitles, titles);
            assertEquals(user.getDisplayName(), ((Label) root.lookup("#userLabel")).getText());

            // Her menü öğesi açılabilmeli ve içerik alanına tek bir görünüm koymalı.
            for (var node : menu.getChildren()) {
                ((Button) node).fire();
                assertEquals(1, content.getChildren().size());
                assertTrue(node.getStyleClass().contains("nav-button-active"));
            }
            return null;
        });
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
