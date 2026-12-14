package tr.edu.klu.yurt.ui.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.config.TestDatabase;
import tr.edu.klu.yurt.dao.UserDao;
import tr.edu.klu.yurt.event.LeaveRequestEventPublisher;
import tr.edu.klu.yurt.model.LeaveRequest;
import tr.edu.klu.yurt.security.PasswordHasher;
import tr.edu.klu.yurt.service.AuthService;
import tr.edu.klu.yurt.service.LeaveRequestService;
import tr.edu.klu.yurt.session.SessionManager;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STAFF_PASSWORD;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STUDENT_PASSWORD;

/**
 * Observer: menü rozeti, işlemi yapan ekrandan bağımsız bir gözlemci olarak servisin yayınladığı
 * olaylarla güncellenir ve çıkışta aboneliğini bırakır. JavaFX başlatılmadan çalışır.
 */
class LeaveCountBadgeTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);
    private static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");
    private static final Clock CLOCK = Clock.fixed(TODAY.atTime(10, 0).atZone(ZONE).toInstant(), ZONE);

    @TempDir
    Path tempDir;

    private final SessionManager session = SessionManager.getInstance();
    private TestDatabase database;
    private LeaveRequestEventPublisher publisher;
    private LeaveRequestService service;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        database = TestDatabase.create(tempDir);
        new DemoDataSeeder(database).seedIfEmpty();
        publisher = new LeaveRequestEventPublisher();
        service = new LeaveRequestService(database, session, publisher, CLOCK);
        authService = new AuthService(new UserDao(database), new PasswordHasher(), session);
    }

    @AfterEach
    void tearDown() {
        session.logout();
    }

    @Test
    void staffPendingBadgeFollowsDecisionsMadeElsewhereAndUnsubscribesOnDispose() {
        LeaveRequest first = createRequestAs("ogrenci1", TODAY.plusDays(2));
        LeaveRequest second = createRequestAs("ogrenci2", TODAY.plusDays(3));

        authService.login("personel", DEMO_STAFF_PASSWORD);
        LeaveCountBadge badge = new LeaveCountBadge(publisher, service::countPendingRequests);
        badge.activate();
        assertEquals("2", badge.textProperty().get());
        assertEquals(1, publisher.observerCount());

        // Karar "İzin Talepleri" ekranından servis üzerinden verilir; ne servis ne ekran rozeti tanır,
        // rozet yalnızca yayınlanan olayla güncellenir.
        service.approveRequest(first.getId(), null);
        assertEquals("1", badge.textProperty().get());
        service.rejectRequest(second.getId(), "Sınav haftası");
        assertEquals("", badge.textProperty().get(), "bekleyen talep kalmayınca rozet gizlenir");

        badge.dispose();
        assertEquals(0, publisher.observerCount(), "çıkışta abonelik bırakılmalı");
        assertEquals("", badge.textProperty().get());
    }

    @Test
    void studentBadgeCountsOnlyOwnPendingRequests() {
        LeaveRequest own = createRequestAs("ogrenci1", TODAY.plusDays(2));
        createRequestAs("ogrenci2", TODAY.plusDays(2));

        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        LeaveCountBadge badge = new LeaveCountBadge(publisher,
                () -> service.listMyRequests().stream().filter(LeaveRequest::isPending).count());
        badge.activate();
        assertEquals("1", badge.textProperty().get());

        service.createRequest(TODAY.plusDays(10), TODAY.plusDays(11), "Sınav sonrası");
        assertEquals("2", badge.textProperty().get());

        service.cancelMyRequest(own.getId());
        assertEquals("1", badge.textProperty().get());
        badge.dispose();
    }

    @Test
    void badgeHidesItselfWhenCountCannotBeRead() {
        createRequestAs("ogrenci1", TODAY.plusDays(2));
        authService.login("personel", DEMO_STAFF_PASSWORD);
        LeaveCountBadge badge = new LeaveCountBadge(publisher, service::countPendingRequests);
        badge.activate();
        assertEquals("1", badge.textProperty().get());

        // Personel oturumu kapandıktan sonra gelen olayda sayı okunamaz (AccessDeniedException):
        // rozet hata yaymadan gizlenir.
        session.logout();
        createRequestAs("ogrenci2", TODAY.plusDays(5));
        assertEquals("", badge.textProperty().get());
        badge.dispose();
    }

    @Test
    void refreshRereadsCountWithoutAnEventOnlyWhileActive() {
        LeaveRequest request = createRequestAs("ogrenci1", TODAY.plusDays(2));
        authService.login("personel", DEMO_STAFF_PASSWORD);
        LeaveCountBadge badge = new LeaveCountBadge(publisher, service::countPendingRequests);
        badge.activate();
        assertEquals("1", badge.textProperty().get());

        // Olay yayınlamayan bir değişiklik (ör. öğrenci silinince talebin de silinmesi): ayrı bir
        // yayıncıyla yapılan karar bu rozete olay göndermez; menü geçişindeki refresh() sayıyı düzeltir.
        new LeaveRequestService(database, session, new LeaveRequestEventPublisher(), CLOCK)
                .approveRequest(request.getId(), null);
        assertEquals("1", badge.textProperty().get(), "olay gelmeden rozet değişmez");
        badge.refresh();
        assertEquals("", badge.textProperty().get());

        badge.dispose();
        badge.refresh();
        assertEquals("", badge.textProperty().get(), "dispose sonrası refresh etkisiz");
    }

    private LeaveRequest createRequestAs(String username, LocalDate start) {
        authService.login(username, DEMO_STUDENT_PASSWORD);
        LeaveRequest created = service.createRequest(start, start.plusDays(1), "Aile ziyareti");
        session.logout();
        return created;
    }
}
