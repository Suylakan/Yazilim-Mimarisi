package tr.edu.klu.yurt.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.config.TestDatabase;
import tr.edu.klu.yurt.dao.LeaveRequestDao;
import tr.edu.klu.yurt.dao.UserDao;
import tr.edu.klu.yurt.event.LeaveRequestEvent;
import tr.edu.klu.yurt.event.LeaveRequestEventPublisher;
import tr.edu.klu.yurt.exception.AccessDeniedException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.LeaveRequest;
import tr.edu.klu.yurt.model.LeaveStatus;
import tr.edu.klu.yurt.model.LeaveSummary;
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.security.PasswordHasher;
import tr.edu.klu.yurt.session.SessionManager;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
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

    @Test
    void studentSeesOwnRequestsWithDecisionNotesAndPastHistory() throws SQLException {
        // OGR-6/7/8, SYS-2: öğrenci yalnızca kendi taleplerini, durumlarını, personel açıklamalarını
        // ve geçmiş taleplerini görür.
        User ahmet = authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        LeaveRequest requestA = leaveRequestService.createRequest(TODAY.plusDays(2), TODAY.plusDays(4), "Aile ziyareti");
        LeaveRequest requestB = leaveRequestService.createRequest(TODAY.plusDays(10), TODAY.plusDays(12), "Etkinlik");

        authService.login("ogrenci2", DEMO_STUDENT_PASSWORD);
        LeaveRequest requestC = leaveRequestService.createRequest(TODAY.plusDays(2), TODAY.plusDays(3), "Bayram");

        User staff = authService.login("personel", DEMO_STAFF_PASSWORD);
        // Geçmişte onaylanmış bir talep doğrudan veritabanına eklenir (servis geçmiş tarihe izin vermez).
        LocalDateTime pastDecidedAt = LocalDateTime.of(2026, 10, 28, 9, 30, 0);
        long pastId = insertDecidedRequest(ahmet.getId(), TODAY.minusDays(40), TODAY.minusDays(37),
                "Kurban Bayramı", LeaveStatus.APPROVED, "Geçmiş onay", staff.getId(),
                LocalDateTime.of(2026, 10, 27, 10, 0, 0), pastDecidedAt);

        leaveRequestService.approveRequest(requestA.getId(), "İyi yolculuklar");
        leaveRequestService.rejectRequest(requestB.getId(), "Sınav haftası");

        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        List<LeaveRequest> mine = leaveRequestService.listMyRequests();

        assertEquals(3, mine.size());
        assertTrue(mine.stream().allMatch(r -> r.getStudentId() == ahmet.getId()));
        assertTrue(mine.stream().noneMatch(r -> r.getId() == requestC.getId()));
        // LeaveRequestDao.findByStudentId: ORDER BY start_date DESC, id DESC (en yeni izin önce)
        assertEquals(List.of(requestB.getId(), requestA.getId(), pastId),
                mine.stream().map(LeaveRequest::getId).toList());

        LeaveRequest rejected = mine.get(0);
        assertEquals(LeaveStatus.REJECTED, rejected.getStatus());
        assertEquals("Reddedildi", rejected.getStatusDisplayName());
        assertEquals("Sınav haftası", rejected.getStaffNote());
        assertEquals("Ayşe Yılmaz", rejected.getDecidedByName());
        assertNotNull(rejected.getDecidedAt());

        LeaveRequest approved = mine.get(1);
        assertEquals(LeaveStatus.APPROVED, approved.getStatus());
        assertEquals("Onaylandı", approved.getStatusDisplayName());
        assertEquals("İyi yolculuklar", approved.getStaffNote());
        assertEquals("Ayşe Yılmaz", approved.getDecidedByName());

        LeaveRequest past = mine.get(2);
        assertEquals(LeaveStatus.APPROVED, past.getStatus());
        assertTrue(past.isPast(TODAY));
        assertEquals("Kurban Bayramı", past.getReason());
        assertEquals("Geçmiş onay", past.getStaffNote());
        assertEquals("Ayşe Yılmaz", past.getDecidedByName());
        assertEquals(pastDecidedAt, past.getDecidedAt());

        // Diğer öğrenci yalnızca kendi bekleyen talebini görür (SYS-2)
        authService.login("ogrenci2", DEMO_STUDENT_PASSWORD);
        List<LeaveRequest> mehmetRequests = leaveRequestService.listMyRequests();
        assertEquals(List.of(requestC.getId()), mehmetRequests.stream().map(LeaveRequest::getId).toList());
        assertEquals(LeaveStatus.PENDING, mehmetRequests.get(0).getStatus());
        assertNull(mehmetRequests.get(0).getStaffNote());
        assertNull(mehmetRequests.get(0).getDecidedByName());
    }

    @Test
    void pendingQueueListsOldestFirstAndExcludesFinalRequests() {
        // PER-10/11: bekleyen kuyruk en eski başvurudan başlar; iptal edilen talep kuyrukta yer almaz
        // ve veritabanından okunan "İptal Edildi" durumu (State) yeni karara izin vermez.
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        LeaveRequest r1 = leaveRequestService.createRequest(TODAY.plusDays(2), TODAY.plusDays(3), "Aile ziyareti");
        authService.login("ogrenci2", DEMO_STUDENT_PASSWORD);
        LeaveRequest r2 = leaveRequestService.createRequest(TODAY.plusDays(4), TODAY.plusDays(6), "Sağlık kontrolü");
        authService.login("ogrenci3", DEMO_STUDENT_PASSWORD);
        LeaveRequest r3 = leaveRequestService.createRequest(TODAY.plusDays(1), TODAY.plusDays(2), "Konser");
        leaveRequestService.cancelMyRequest(r3.getId());
        events.clear();

        authService.login("personel", DEMO_STAFF_PASSWORD);
        List<LeaveRequest> pending = leaveRequestService.listPendingRequests();
        assertEquals(List.of(r1.getId(), r2.getId()), pending.stream().map(LeaveRequest::getId).toList());
        assertEquals(List.of("Ahmet Kaya", "Mehmet Demir"),
                pending.stream().map(LeaveRequest::getStudentFullName).toList());

        assertEquals(List.of(r3.getId()), leaveRequestService.listRequestsByStatus(LeaveStatus.CANCELLED)
                .stream().map(LeaveRequest::getId).toList());
        assertEquals(3, leaveRequestService.listRequestsByStatus(null).size());
        assertEquals(3, leaveRequestService.listAllRequests().size());
        assertEquals(2L, leaveRequestService.countPendingRequests());

        // İptal edilmiş talep onaylanamaz (CancelledState)
        ValidationException error = assertThrows(ValidationException.class, () ->
                leaveRequestService.approveRequest(r3.getId(), "x"));
        assertEquals("Bu izin talebi zaten \"İptal Edildi\" durumunda; onaylanamaz.", error.getMessage());

        LeaveRequest stored = new LeaveRequestDao(database).findById(r3.getId()).orElseThrow();
        assertEquals(LeaveStatus.CANCELLED, stored.getStatus());
        assertNull(stored.getDecidedBy());
        assertNull(stored.getStaffNote());
        assertEquals(2L, leaveRequestService.countPendingRequests());
        assertTrue(events.isEmpty());
    }

    @Test
    void overlapRuleConsidersApprovedBlocksRejectedFreesAndIsInclusive() {
        // OGR-5, ORT-5: onaylı talep çakışmayı engeller (sınır günleri dahil), reddedilen talep engellemez.
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        LeaveRequest requestA = leaveRequestService.createRequest(TODAY.plusDays(5), TODAY.plusDays(8), "Aile ziyareti");
        LeaveRequest requestB = leaveRequestService.createRequest(TODAY.plusDays(20), TODAY.plusDays(22), "Yarışma");

        authService.login("personel", DEMO_STAFF_PASSWORD);
        leaveRequestService.approveRequest(requestA.getId(), null);
        leaveRequestService.rejectRequest(requestB.getId(), "Uygun değil");
        events.clear();

        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        // Bitiş günü (TODAY+8) onaylı talebin son günüyle aynı: kesişim kapsayıcıdır
        ValidationException endBoundary = assertThrows(ValidationException.class, () ->
                leaveRequestService.createRequest(TODAY.plusDays(8), TODAY.plusDays(9), "Uzatma"));
        assertTrue(endBoundary.getMessage().contains("Onaylandı"));
        assertEquals("Bu tarihlerle çakışan \"Onaylandı\" durumunda bir izin talebiniz zaten var "
                + "(18.12.2026 – 21.12.2026).", endBoundary.getMessage());
        // Başlangıç günü (TODAY+5) onaylı talebin ilk günüyle aynı
        assertThrows(ValidationException.class, () ->
                leaveRequestService.createRequest(TODAY.plusDays(3), TODAY.plusDays(5), "Erken çıkış"));

        // Onaylı talebin ertesi günü başlayan talep çakışmaz
        LeaveRequest adjacent = leaveRequestService.createRequest(TODAY.plusDays(9), TODAY.plusDays(10), "Uzatma");
        assertEquals(LeaveStatus.PENDING, adjacent.getStatus());

        // Reddedilen talebin tarihleri yeniden kullanılabilir
        LeaveRequest overRejected = leaveRequestService.createRequest(TODAY.plusDays(21), TODAY.plusDays(23), "Yarışma");
        assertEquals(LeaveStatus.PENDING, overRejected.getStatus());

        assertEquals(2, events.size());
        assertTrue(events.stream().allMatch(e -> e.type() == LeaveRequestEvent.Type.CREATED));
        assertEquals(List.of(adjacent.getId(), overRejected.getId()),
                events.stream().map(e -> e.request().getId()).toList());
    }

    @Test
    void acceptsSingleDayAndTodayAndRejectsNullDatesWithTurkishMessages() {
        // SYS-5: başlangıç = bitiş (tek gün) ve bugünden başlayan talepler geçerlidir.
        authService.login("ogrenci1", DEMO_STUDENT_PASSWORD);
        LeaveRequest today = leaveRequestService.createRequest(TODAY, TODAY, "Doktor randevusu");
        assertEquals(1L, today.getDayCount());
        assertEquals(LeaveStatus.PENDING, today.getStatus());
        assertEquals(TODAY, today.getStartDate());

        LeaveRequest later = leaveRequestService.createRequest(TODAY.plusDays(30), TODAY.plusDays(30), "Sınav");
        assertEquals(1L, later.getDayCount());
        assertEquals(LeaveStatus.PENDING, later.getStatus());

        ValidationException nullStart = assertThrows(ValidationException.class, () ->
                leaveRequestService.createRequest(null, TODAY.plusDays(2), "Neden"));
        assertEquals("Başlangıç tarihi boş bırakılamaz.", nullStart.getMessage());

        ValidationException nullEnd = assertThrows(ValidationException.class, () ->
                leaveRequestService.createRequest(TODAY.plusDays(2), null, "Neden"));
        assertEquals("Bitiş tarihi boş bırakılamaz.", nullEnd.getMessage());

        ValidationException reversed = assertThrows(ValidationException.class, () ->
                leaveRequestService.createRequest(TODAY.plusDays(3), TODAY.plusDays(2), "Neden"));
        assertEquals("Başlangıç tarihi bitiş tarihinden sonra olamaz.", reversed.getMessage());
        assertEquals(2, events.size());

        // Tek günlük aralık personel listesinde de geçerlidir
        authService.login("personel", DEMO_STAFF_PASSWORD);
        List<LeaveRequest> beforeApproval = assertDoesNotThrow(() ->
                leaveRequestService.listApprovedStudentsInRange(TODAY, TODAY));
        assertTrue(beforeApproval.isEmpty());

        leaveRequestService.approveRequest(today.getId(), null);
        List<LeaveRequest> afterApproval = leaveRequestService.listApprovedStudentsInRange(TODAY, TODAY);
        assertEquals(List.of(today.getId()), afterApproval.stream().map(LeaveRequest::getId).toList());
    }

    @Test
    void approvedRangeUsesTurkishCollation() {
        // CLAUDE.md §9: binary sıralamada "Çağla" en sona düşer; Türkçe sıralamada C < Ç < D.
        authService.login("personel", DEMO_STAFF_PASSWORD);
        String password = "Sifre123";
        studentService.createStudent("cemak", "cem.ak@ornek.edu.tr", password,
                "Cem", "Ak", null, "2024020001", null);
        studentService.createStudent("caglaak", "cagla.ak@ornek.edu.tr", password,
                "Çağla", "Ak", null, "2024020002", null);
        studentService.createStudent("denizak", "deniz.ak@ornek.edu.tr", password,
                "Deniz", "Ak", null, "2024020003", null);

        // Talepler ters sırada açılır: DAO'nun id sırası (Deniz, Çağla, Cem) beklenen sırayla
        // örtüşmesin; sonucu yalnızca servisin Türkçe sıralaması doğru verebilsin.
        List<Long> requestIds = new ArrayList<>();
        for (String username : List.of("denizak", "caglaak", "cemak")) {
            authService.login(username, password);
            requestIds.add(leaveRequestService.createRequest(
                    TODAY.plusDays(2), TODAY.plusDays(4), "Hafta sonu").getId());
        }

        authService.login("personel", DEMO_STAFF_PASSWORD);
        for (long id : requestIds) {
            leaveRequestService.approveRequest(id, null);
        }

        Set<String> newStudents = Set.of("Cem Ak", "Çağla Ak", "Deniz Ak");
        List<String> names = leaveRequestService.listApprovedStudentsInRange(TODAY.plusDays(1), TODAY.plusDays(5))
                .stream()
                .map(LeaveRequest::getStudentFullName)
                .filter(newStudents::contains)
                .toList();
        assertEquals(List.of("Cem Ak", "Çağla Ak", "Deniz Ak"), names);
    }

    /** Servisin izin vermediği geçmiş tarihli, sonuçlanmış bir talebi doğrudan veritabanına ekler. */
    private long insertDecidedRequest(long studentId, LocalDate startDate, LocalDate endDate, String reason,
                                      LeaveStatus status, String staffNote, long staffId,
                                      LocalDateTime createdAt, LocalDateTime decidedAt) throws SQLException {
        String sql = "INSERT INTO leave_requests (student_id, start_date, end_date, reason, status, "
                + "staff_note, decided_by, created_at, decided_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        DateTimeFormatter dateTimeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, studentId);
            statement.setString(2, startDate.toString());
            statement.setString(3, endDate.toString());
            statement.setString(4, reason);
            statement.setString(5, status.name());
            statement.setString(6, staffNote);
            statement.setLong(7, staffId);
            statement.setString(8, createdAt.format(dateTimeFormat));
            statement.setString(9, decidedAt.format(dateTimeFormat));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                assertTrue(keys.next());
                return keys.getLong(1);
            }
        }
    }
}
