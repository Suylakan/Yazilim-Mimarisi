package tr.edu.klu.yurt.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.config.TestDatabase;
import tr.edu.klu.yurt.dao.UserDao;
import tr.edu.klu.yurt.event.LeaveRequestEvent;
import tr.edu.klu.yurt.event.LeaveRequestEventPublisher;
import tr.edu.klu.yurt.exception.AccessDeniedException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.LeaveRequest;
import tr.edu.klu.yurt.model.LeaveStatus;
import tr.edu.klu.yurt.model.LeaveSummary;
import tr.edu.klu.yurt.security.PasswordHasher;
import tr.edu.klu.yurt.session.SessionManager;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STAFF_PASSWORD;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STUDENT_PASSWORD;

/**
 * {@link LeaveRequestService} iş kurallarını, rol denetimini, State geçişlerini,
 * Observer bildirimlerini ve {@link StudentService#getStudentLeaveHistory(long)} entegrasyonunu doğrular.
 */
class LeaveRequestServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-13T09:00:00Z"), ZONE);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);

    @TempDir
    Path tempDir;

    private TestDatabase database;
    private AuthService authService;
    private StudentService studentService;
    private LeaveRequestService leaveRequestService;
    private LeaveRequestEventPublisher publisher;
    private List<LeaveRequestEvent> events;
    private final SessionManager session = SessionManager.getInstance();

    @BeforeEach
    void setUp() {
        database = TestDatabase.create(tempDir);
        new DemoDataSeeder(database).seedIfEmpty();
        authService = new AuthService(new UserDao(database), new PasswordHasher(), session);
        studentService = new StudentService(database, session);
        publisher = new LeaveRequestEventPublisher();
        events = new ArrayList<>();
        publisher.subscribe(events::add);
        leaveRequestService = new LeaveRequestService(database, session, publisher, FIXED_CLOCK);
    }

    @AfterEach
    void tearDown() {
        session.logout();
    }

    @Test
    void studentCreatesRequestAndPublishesCreatedEvent() {
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);

        LeaveRequest created = leaveRequestService.createRequest(
                TODAY.plusDays(2), TODAY.plusDays(5), "  Aile ziyareti  ");

        assertTrue(created.getId() > 0);
        assertEquals(LeaveStatus.PENDING, created.getStatus());
        assertEquals("Aile ziyareti", created.getReason());
        assertEquals("2024010001", created.getStudentNo());
        assertEquals(4L, created.getDayCount());
        assertEquals(1, events.size());
        assertEquals(LeaveRequestEvent.Type.CREATED, events.get(0).type());
        assertEquals(created.getId(), events.get(0).request().getId());
    }

    @Test
    void rejectsInvalidDatesEmptyReasonAndOverlappingRequestsWithoutPublishingEvent() {
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);

        // Başlangıç > bitiş (SYS-5)
        assertThrows(ValidationException.class, () ->
                leaveRequestService.createRequest(TODAY.plusDays(5), TODAY.plusDays(2), "Neden"));
        // Geçmiş tarih (K4)
        assertThrows(ValidationException.class, () ->
                leaveRequestService.createRequest(TODAY.minusDays(1), TODAY.plusDays(1), "Neden"));
        // Boş neden
        assertThrows(ValidationException.class, () ->
                leaveRequestService.createRequest(TODAY.plusDays(1), TODAY.plusDays(2), "   "));
        // Çok uzun neden
        assertThrows(ValidationException.class, () ->
                leaveRequestService.createRequest(TODAY.plusDays(1), TODAY.plusDays(2), "a".repeat(501)));
        assertTrue(events.isEmpty());

        // İlk geçerli talep
        leaveRequestService.createRequest(TODAY.plusDays(5), TODAY.plusDays(8), "İlk talep");
        assertEquals(1, events.size());

        // Çakışan ikinci talep reddedilmeli ve yeni olay yayınlanmamalı
        assertThrows(ValidationException.class, () ->
                leaveRequestService.createRequest(TODAY.plusDays(7), TODAY.plusDays(10), "Çakışan"));
        assertEquals(1, events.size());
    }

    @Test
    void enforcesRoleBoundariesForStudentAndStaffOperations() {
        // Giriş yapmadan erişim reddedilir
        assertThrows(AccessDeniedException.class, () -> leaveRequestService.listMyRequests());
        assertThrows(AccessDeniedException.class, () -> leaveRequestService.listPendingRequests());

        // Personel öğrenci işlemi yapamaz
        authService.login("personel", DEMO_STAFF_PASSWORD);
        assertThrows(AccessDeniedException.class, () ->
                leaveRequestService.createRequest(TODAY.plusDays(1), TODAY.plusDays(2), "Deneme"));
        assertThrows(AccessDeniedException.class, () -> leaveRequestService.listMyRequests());

        // Öğrenci personel işlemi yapamaz
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        LeaveRequest req = leaveRequestService.createRequest(TODAY.plusDays(1), TODAY.plusDays(2), "Ziyaret");
        assertThrows(AccessDeniedException.class, () -> leaveRequestService.listPendingRequests());
        assertThrows(AccessDeniedException.class, () -> leaveRequestService.approveRequest(req.getId(), "Tamam"));
        assertThrows(AccessDeniedException.class, () -> leaveRequestService.rejectRequest(req.getId(), "Hayır"));
        assertThrows(AccessDeniedException.class, () ->
                leaveRequestService.listApprovedStudentsInRange(TODAY, TODAY.plusDays(7)));
    }

    @Test
    void staffApprovesAndRejectsWithNotesAndPreventsSecondDecision() {
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        LeaveRequest first = leaveRequestService.createRequest(TODAY.plusDays(2), TODAY.plusDays(4), "Aile ziyareti");
        LeaveRequest second = leaveRequestService.createRequest(TODAY.plusDays(10), TODAY.plusDays(12), "Etkinlik");
        events.clear();

        authService.login("personel", DEMO_STAFF_PASSWORD);
        assertEquals(2L, leaveRequestService.countPendingRequests());

        LeaveRequest approved = leaveRequestService.approveRequest(first.getId(), "İyi yolculuklar");
        assertEquals(LeaveStatus.APPROVED, approved.getStatus());
        assertEquals("İyi yolculuklar", approved.getStaffNote());
        assertEquals("Ayşe Yılmaz", approved.getDecidedByName());
        assertNotNull(approved.getDecidedAt());

        LeaveRequest rejected = leaveRequestService.rejectRequest(second.getId(), "Sınav haftası");
        assertEquals(LeaveStatus.REJECTED, rejected.getStatus());
        assertEquals("Sınav haftası", rejected.getStaffNote());
        assertEquals(0L, leaveRequestService.countPendingRequests());

        assertEquals(2, events.size());
        assertEquals(LeaveRequestEvent.Type.APPROVED, events.get(0).type());
        assertEquals(LeaveRequestEvent.Type.REJECTED, events.get(1).type());

        // Sonuçlanmış taleplere tekrar karar verilemez (State koruması)
        assertThrows(ValidationException.class, () -> leaveRequestService.rejectRequest(first.getId(), "Değiştir"));
        assertThrows(ValidationException.class, () -> leaveRequestService.approveRequest(second.getId(), "Değiştir"));
        assertEquals(2, events.size());
    }

    @Test
    void studentCancelsOwnPendingRequestCannotCancelOthersOrDecidedRequests() {
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        LeaveRequest req1 = leaveRequestService.createRequest(TODAY.plusDays(3), TODAY.plusDays(5), "Kişisel iş");
        LeaveRequest req2 = leaveRequestService.createRequest(TODAY.plusDays(10), TODAY.plusDays(11), "Konferans");
        events.clear();

        // Başka öğrenci iptal edemez (SYS-2)
        authService.login("ogrenci2", DEMO_STUDENT_PASSWORD);
        assertThrows(AccessDeniedException.class, () -> leaveRequestService.cancelMyRequest(req1.getId()));
        assertTrue(leaveRequestService.listMyRequests().isEmpty());

        // Kendi öğrencisi iptal edebilir
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        LeaveRequest cancelled = leaveRequestService.cancelMyRequest(req1.getId());
        assertEquals(LeaveStatus.CANCELLED, cancelled.getStatus());
        assertEquals("İptal Edildi", cancelled.getStatusDisplayName());
        assertNull(cancelled.getDecidedBy());
        assertNotNull(cancelled.getDecidedAt());
        assertEquals(1, events.size());
        assertEquals(LeaveRequestEvent.Type.CANCELLED, events.get(0).type());

        // İptal edilen tarihler için yeniden talep açılabilir
        LeaveRequest recreated = leaveRequestService.createRequest(TODAY.plusDays(3), TODAY.plusDays(5), "Yeni plan");
        assertEquals(LeaveStatus.PENDING, recreated.getStatus());

        // Personel onayladıktan sonra öğrenci iptal edemez
        authService.login("personel", DEMO_STAFF_PASSWORD);
        leaveRequestService.approveRequest(req2.getId(), null);

        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        assertThrows(ValidationException.class, () -> leaveRequestService.cancelMyRequest(req2.getId()));

        // Personelin öğrenci detayındaki izin geçmişi iptal edilen talebi "İptal Edildi" olarak görür
        authService.login("personel", DEMO_STAFF_PASSWORD);
        List<LeaveSummary> history = studentService.getStudentLeaveHistory(req1.getStudentId());
        assertTrue(history.stream().anyMatch(h ->
                h.id() == req1.getId() && "İptal Edildi".equals(h.statusDisplayName())));
    }

    @Test
    void listsOnlyApprovedStudentsOverlappingGivenDateRangeInTurkishOrder() {
        // Elif Şahin ve Ahmet Kaya onaylı, Mehmet Demir beklemede
        authService.login("ogrenci4", DEMO_STUDENT_PASSWORD);
        LeaveRequest elifReq = leaveRequestService.createRequest(TODAY.plusDays(2), TODAY.plusDays(5), "İzin");

        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        LeaveRequest ahmetReq = leaveRequestService.createRequest(TODAY.plusDays(2), TODAY.plusDays(4), "İzin");

        authService.login("ogrenci2", DEMO_STUDENT_PASSWORD);
        leaveRequestService.createRequest(TODAY.plusDays(2), TODAY.plusDays(4), "Bekleyen");

        authService.login("personel", DEMO_STAFF_PASSWORD);
        leaveRequestService.approveRequest(elifReq.getId(), null);
        leaveRequestService.approveRequest(ahmetReq.getId(), null);

        // Geçersiz aralık reddedilir
        assertThrows(ValidationException.class, () ->
                leaveRequestService.listApprovedStudentsInRange(TODAY.plusDays(5), TODAY.plusDays(2)));

        // Kesişen aralık: hem Ahmet hem Elif gelmeli, aynı başlangıç tarihinde alfabetik sırada (Ahmet önce)
        List<LeaveRequest> inRange = leaveRequestService.listApprovedStudentsInRange(
                TODAY.plusDays(1), TODAY.plusDays(3));
        assertEquals(2, inRange.size());
        assertEquals("Ahmet Kaya", inRange.get(0).getStudentFullName());
        assertEquals("Elif Şahin", inRange.get(1).getStudentFullName());

        // Sadece 5. günde yalnızca Elif izinli
        List<LeaveRequest> dayFiveOnly = leaveRequestService.listApprovedStudentsInRange(
                TODAY.plusDays(5), TODAY.plusDays(6));
        assertEquals(1, dayFiveOnly.size());
        assertEquals("Elif Şahin", dayFiveOnly.get(0).getStudentFullName());
    }
}
