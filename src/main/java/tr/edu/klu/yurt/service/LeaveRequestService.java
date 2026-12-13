package tr.edu.klu.yurt.service;

import tr.edu.klu.yurt.config.ConnectionProvider;
import tr.edu.klu.yurt.config.DatabaseManager;
import tr.edu.klu.yurt.dao.LeaveRequestDao;
import tr.edu.klu.yurt.event.LeaveRequestEvent;
import tr.edu.klu.yurt.event.LeaveRequestEventPublisher;
import tr.edu.klu.yurt.exception.AccessDeniedException;
import tr.edu.klu.yurt.exception.DataAccessException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.LeaveRequest;
import tr.edu.klu.yurt.model.LeaveStatus;
import tr.edu.klu.yurt.model.Role;
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.session.SessionManager;

import java.text.Collator;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Öğrenci izin talebi oluşturma, iptal etme ve personelin onay/red ile izinli öğrenci
 * listeleme işlemlerini yöneten servis (PRJ-2 A.5–A.8, B.10–B.12, C.5–C.6).
 *
 * <p>Durum geçişleri {@link LeaveRequest} üzerinden <b>State</b> desenine devredilir;
 * yazma işlemleri tek transaction içinde tamamlandıktan sonra <b>Observer</b> deseninin
 * yayıncısı ({@link LeaveRequestEventPublisher}) ile dinleyicilere bildirilir.
 */
public class LeaveRequestService {

    private static final int MAX_TEXT_LENGTH = 500;
    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final ConnectionProvider connections;
    private final LeaveRequestDao leaveRequestDao;
    private final SessionManager sessionManager;
    private final LeaveRequestEventPublisher eventPublisher;
    private final Clock clock;

    /** Uygulama içinde gerçek bağımlılıklarla kullanılan varsayılan kurucu. */
    public LeaveRequestService() {
        this(DatabaseManager.getInstance(), SessionManager.getInstance(),
                LeaveRequestEventPublisher.shared(), Clock.systemDefaultZone());
    }

    /** Testlerde geçici veritabanı, yalıtılmış yayıncı ve sabit saatle kullanılan kurucu. */
    public LeaveRequestService(ConnectionProvider connections, SessionManager sessionManager,
                               LeaveRequestEventPublisher eventPublisher, Clock clock) {
        this(connections, new LeaveRequestDao(connections), sessionManager, eventPublisher, clock);
    }

    public LeaveRequestService(ConnectionProvider connections, LeaveRequestDao leaveRequestDao,
                               SessionManager sessionManager, LeaveRequestEventPublisher eventPublisher,
                               Clock clock) {
        this.connections = Objects.requireNonNull(connections, "connections");
        this.leaveRequestDao = Objects.requireNonNull(leaveRequestDao, "leaveRequestDao");
        this.sessionManager = Objects.requireNonNull(sessionManager, "sessionManager");
        this.eventPublisher = Objects.requireNonNull(eventPublisher, "eventPublisher");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Ekranların abone olabileceği olay yayıncısını döndürür. */
    public LeaveRequestEventPublisher getEventPublisher() {
        return eventPublisher;
    }

    // ------------------------------------------------------------------
    // Öğrenci işlemleri (PRJ-2 A.5–A.8)
    // ------------------------------------------------------------------

    /** Oturumdaki öğrenci adına yeni bir beklemedeki izin talebi oluşturur. */
    public LeaveRequest createRequest(LocalDate startDate, LocalDate endDate, String reason) {
        User currentUser = sessionManager.requireRole(Role.STUDENT);
        validateDateRange(startDate, endDate);

        LocalDate today = LocalDate.now(clock);
        if (startDate.isBefore(today)) {
            throw new ValidationException("Geçmiş bir tarih için izin talebi oluşturulamaz.");
        }

        String normalizedReason = validateReason(reason);

        LeaveRequest created = connections.inTransaction(connection -> {
            Optional<LeaveRequest> conflict = leaveRequestDao.findOverlappingActiveRequest(
                    connection, currentUser.getId(), startDate, endDate);
            if (conflict.isPresent()) {
                LeaveRequest existing = conflict.get();
                throw new ValidationException(
                        "Bu tarihlerle çakışan \"" + existing.getStatusDisplayName()
                                + "\" durumunda bir izin talebiniz zaten var ("
                                + existing.getStartDate().format(DATE_FORMAT) + " – "
                                + existing.getEndDate().format(DATE_FORMAT) + ").");
            }

            long id = leaveRequestDao.insert(connection,
                    new LeaveRequest(currentUser.getId(), startDate, endDate, normalizedReason));
            return leaveRequestDao.findById(connection, id)
                    .orElseThrow(() -> new DataAccessException(
                            "Oluşturulan izin talebi okunamadı.", new IllegalStateException("id=" + id)));
        });

        // Olay yalnızca transaction commit edildikten sonra yayınlanır.
        eventPublisher.publish(new LeaveRequestEvent(LeaveRequestEvent.Type.CREATED, created));
        return created;
    }

    /** Oturumdaki öğrencinin yalnızca kendisine ait tüm izin taleplerini döndürür. */
    public List<LeaveRequest> listMyRequests() {
        User currentUser = sessionManager.requireRole(Role.STUDENT);
        return leaveRequestDao.findByStudentId(currentUser.getId());
    }

    /**
     * Oturumdaki öğrencinin kendi beklemedeki izin talebini iptal eder ({@code CANCELLED}).
     * Başka bir öğrencinin talebine veya sonuçlanmış talebe işlem yapılamaz.
     */
    public LeaveRequest cancelMyRequest(long requestId) {
        User currentUser = sessionManager.requireRole(Role.STUDENT);
        LocalDateTime now = LocalDateTime.now(clock).withNano(0);

        LeaveRequest updated = connections.inTransaction(connection -> {
            LeaveRequest request = leaveRequestDao.findById(connection, requestId)
                    .orElseThrow(() -> new ValidationException("İzin talebi bulunamadı."));

            if (request.getStudentId() != currentUser.getId()) {
                throw new AccessDeniedException("Yalnızca kendi izin taleplerinizi iptal edebilirsiniz.");
            }

            request.cancel(now);
            if (!leaveRequestDao.updateDecision(connection, request)) {
                throw new ValidationException("Bu izin talebi artık beklemede değil; iptal edilemez.");
            }
            return leaveRequestDao.findById(connection, requestId)
                    .orElseThrow(() -> new DataAccessException(
                            "İptal edilen izin talebi okunamadı.", new IllegalStateException("id=" + requestId)));
        });

        eventPublisher.publish(new LeaveRequestEvent(LeaveRequestEvent.Type.CANCELLED, updated));
        return updated;
    }

    // ------------------------------------------------------------------
    // Personel işlemleri (PRJ-2 B.10–B.12)
    // ------------------------------------------------------------------

    /** Bekleyen izin taleplerini en eski başvurudan başlayarak listeler. */
    public List<LeaveRequest> listPendingRequests() {
        sessionManager.requireRole(Role.STAFF);
        return leaveRequestDao.findPendingOldestFirst();
    }

    /** Tüm izin taleplerini en yeniden eskiye sıralı listeler. */
    public List<LeaveRequest> listAllRequests() {
        sessionManager.requireRole(Role.STAFF);
        return leaveRequestDao.findAll();
    }

    /** Belirli bir durumdaki talepleri listeler; {@code status == null} ise tüm talepleri döndürür. */
    public List<LeaveRequest> listRequestsByStatus(LeaveStatus status) {
        sessionManager.requireRole(Role.STAFF);
        if (status == null) {
            return leaveRequestDao.findAll();
        }
        return leaveRequestDao.findByStatus(status);
    }

    /** Bekleyen izin talebi sayısını döndürür. */
    public long countPendingRequests() {
        sessionManager.requireRole(Role.STAFF);
        return leaveRequestDao.countByStatus(LeaveStatus.PENDING);
    }

    /** Beklemedeki bir izin talebini isteğe bağlı personel açıklamasıyla onaylar. */
    public LeaveRequest approveRequest(long requestId, String staffNote) {
        return decide(requestId, staffNote,
                (request, staffId, note, decidedAt) -> request.approve(staffId, note, decidedAt),
                LeaveRequestEvent.Type.APPROVED);
    }

    /** Beklemedeki bir izin talebini isteğe bağlı personel açıklamasıyla reddeder. */
    public LeaveRequest rejectRequest(long requestId, String staffNote) {
        return decide(requestId, staffNote,
                (request, staffId, note, decidedAt) -> request.reject(staffId, note, decidedAt),
                LeaveRequestEvent.Type.REJECTED);
    }

    /**
     * Verilen tarih aralığıyla kesişen onaylı izin taleplerini başlangıç tarihi ve Türkçe öğrenci
     * adına göre sıralı döndürür (PRJ-2 B.12).
     */
    public List<LeaveRequest> listApprovedStudentsInRange(LocalDate fromDate, LocalDate toDate) {
        sessionManager.requireRole(Role.STAFF);
        validateDateRange(fromDate, toDate);

        Collator collator = Collator.getInstance(TURKISH);
        return leaveRequestDao.findApprovedOverlapping(fromDate, toDate).stream()
                .sorted(Comparator
                        .comparing(LeaveRequest::getStartDate)
                        .thenComparing(r -> Objects.toString(r.getStudentFullName(), ""), collator)
                        .thenComparing(LeaveRequest::getEndDate))
                .toList();
    }

    // ------------------------------------------------------------------
    // İç yardımcılar
    // ------------------------------------------------------------------

    private LeaveRequest decide(long requestId, String staffNote,
                                DecisionAction decisionAction, LeaveRequestEvent.Type eventType) {
        User staff = sessionManager.requireRole(Role.STAFF);
        validateStaffNote(staffNote);
        LocalDateTime now = LocalDateTime.now(clock).withNano(0);

        LeaveRequest updated = connections.inTransaction(connection -> {
            LeaveRequest request = leaveRequestDao.findById(connection, requestId)
                    .orElseThrow(() -> new ValidationException("İzin talebi bulunamadı."));

            decisionAction.apply(request, staff.getId(), staffNote, now);
            if (!leaveRequestDao.updateDecision(connection, request)) {
                throw new ValidationException("Bu izin talebi zaten sonuçlandırılmış; karar değiştirilemez.");
            }
            return leaveRequestDao.findById(connection, requestId)
                    .orElseThrow(() -> new DataAccessException(
                            "Güncellenen izin talebi okunamadı.", new IllegalStateException("id=" + requestId)));
        });

        eventPublisher.publish(new LeaveRequestEvent(eventType, updated));
        return updated;
    }

    private static void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null) {
            throw new ValidationException("Başlangıç tarihi boş bırakılamaz.");
        }
        if (endDate == null) {
            throw new ValidationException("Bitiş tarihi boş bırakılamaz.");
        }
        if (startDate.isAfter(endDate)) {
            throw new ValidationException("Başlangıç tarihi bitiş tarihinden sonra olamaz.");
        }
    }

    private static String validateReason(String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new ValidationException("İzin nedeni boş bırakılamaz.");
        }
        String trimmed = reason.trim();
        if (trimmed.length() > MAX_TEXT_LENGTH) {
            throw new ValidationException("İzin nedeni en fazla " + MAX_TEXT_LENGTH + " karakter olabilir.");
        }
        return trimmed;
    }

    private static void validateStaffNote(String staffNote) {
        if (staffNote != null && staffNote.trim().length() > MAX_TEXT_LENGTH) {
            throw new ValidationException("Personel açıklaması en fazla " + MAX_TEXT_LENGTH + " karakter olabilir.");
        }
    }

    @FunctionalInterface
    private interface DecisionAction {
        void apply(LeaveRequest request, long staffId, String staffNote, LocalDateTime decidedAt);
    }
}
