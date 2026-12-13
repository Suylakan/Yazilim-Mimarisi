package tr.edu.klu.yurt.dao;

import tr.edu.klu.yurt.config.ConnectionProvider;
import tr.edu.klu.yurt.model.LeaveRequest;
import tr.edu.klu.yurt.model.LeaveStatus;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * {@code leave_requests} tablosu için veri erişim sınıfı (PRJ-2 A.5–A.8, B.10–B.12, C.5–C.6).
 *
 * <p>{@link AbstractDao} şablon metodlarını (Template Method) genişletir. Tüm sorgular
 * {@code PreparedStatement} kullanır; yazma işlemleri {@link Connection} parametresiyle
 * servis katmanındaki transaction içinde yürütülür.
 */
public class LeaveRequestDao extends AbstractDao<LeaveRequest> {

    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String SELECT = """
            SELECT lr.id,
                   lr.student_id,
                   s.student_no,
                   (su.first_name || ' ' || su.last_name) AS student_full_name,
                   CASE
                       WHEN r.id IS NULL THEN NULL
                       ELSE (b.name || ' - ' || r.room_no)
                   END AS room_label,
                   lr.start_date,
                   lr.end_date,
                   lr.reason,
                   lr.status,
                   lr.staff_note,
                   lr.decided_by,
                   CASE
                       WHEN du.id IS NULL THEN NULL
                       ELSE (du.first_name || ' ' || du.last_name)
                   END AS decided_by_name,
                   lr.created_at,
                   lr.decided_at
              FROM leave_requests lr
              JOIN students s ON s.user_id = lr.student_id
              JOIN users su ON su.id = s.user_id
              LEFT JOIN placements p ON p.student_id = lr.student_id AND p.end_date IS NULL
              LEFT JOIN rooms r ON r.id = p.room_id
              LEFT JOIN buildings b ON b.id = r.building_id
              LEFT JOIN users du ON du.id = lr.decided_by""";

    public LeaveRequestDao(ConnectionProvider connections) {
        super(connections);
    }

    @Override
    protected String tableName() {
        return "leave_requests";
    }

    @Override
    protected String selectSql() {
        return SELECT;
    }

    @Override
    protected String selectIdColumn() {
        return "lr.id";
    }

    @Override
    protected String orderByClause() {
        return " ORDER BY lr.created_at DESC, lr.id DESC";
    }

    @Override
    protected LeaveRequest mapRow(ResultSet rs) throws SQLException {
        LeaveStatus status = LeaveStatus.fromCode(rs.getString("status"));
        long decidedByRaw = rs.getLong("decided_by");
        Long decidedBy = rs.wasNull() ? null : decidedByRaw;

        return new LeaveRequest(
                rs.getLong("id"),
                rs.getLong("student_id"),
                rs.getString("student_no"),
                rs.getString("student_full_name"),
                rs.getString("room_label"),
                LocalDate.parse(rs.getString("start_date")),
                LocalDate.parse(rs.getString("end_date")),
                rs.getString("reason"),
                status.toState(),
                rs.getString("staff_note"),
                decidedBy,
                rs.getString("decided_by_name"),
                parseDateTime(rs.getString("created_at")),
                parseDateTime(rs.getString("decided_at")));
    }

    /** Verilen öğrencinin tüm izin taleplerini en yeni başlangıç tarihine göre sıralı döndürür. */
    public List<LeaveRequest> findByStudentId(long studentId) {
        return withConnection(connection -> queryList(connection,
                SELECT + " WHERE lr.student_id = ? ORDER BY lr.start_date DESC, lr.id DESC",
                studentId));
    }

    /** Verilen durumdaki tüm izin taleplerini döndürür. */
    public List<LeaveRequest> findByStatus(LeaveStatus status) {
        return withConnection(connection -> queryList(connection,
                SELECT + " WHERE lr.status = ?" + orderByClause(),
                status));
    }

    /** Bekleyen izin taleplerini en eski başvurudan başlayarak döndürür (personel kuyruğu). */
    public List<LeaveRequest> findPendingOldestFirst() {
        return withConnection(connection -> queryList(connection,
                SELECT + " WHERE lr.status = ? ORDER BY lr.created_at ASC, lr.id ASC",
                LeaveStatus.PENDING));
    }

    /** Verilen durumdaki izin taleplerinin sayısını döndürür. */
    public long countByStatus(LeaveStatus status) {
        return withConnection(connection -> query(connection,
                "SELECT COUNT(*) FROM leave_requests WHERE status = ?",
                rs -> rs.getLong(1), status).get(0));
    }

    /**
     * Öğrencinin verilen tarih aralığıyla kesişen beklemede veya onaylı bir izin talebi varsa
     * ilkini döndürür (çelişkili kayıt kontrolü). Reddedilen veya iptal edilen talepler engel değildir.
     */
    public Optional<LeaveRequest> findOverlappingActiveRequest(Connection connection, long studentId,
                                                               LocalDate startDate, LocalDate endDate) {
        return queryOne(connection,
                SELECT + " WHERE lr.student_id = ?"
                        + " AND lr.status IN ('PENDING', 'APPROVED')"
                        + " AND lr.start_date <= ?"
                        + " AND lr.end_date >= ?"
                        + " ORDER BY lr.start_date ASC, lr.id ASC LIMIT 1",
                studentId, endDate, startDate);
    }

    /**
     * Verilen tarih aralığıyla kesişen tüm onaylı izin taleplerini döndürür (PRJ-2 B.12).
     * Kesişim kuralı: {@code start_date <= toDate AND end_date >= fromDate}.
     */
    public List<LeaveRequest> findApprovedOverlapping(LocalDate fromDate, LocalDate toDate) {
        return withConnection(connection -> queryList(connection,
                SELECT + " WHERE lr.status = ?"
                        + " AND lr.start_date <= ?"
                        + " AND lr.end_date >= ?"
                        + " ORDER BY lr.start_date ASC, lr.id ASC",
                LeaveStatus.APPROVED, toDate, fromDate));
    }

    /** Transaction içinde yeni izin talebi ekler ve üretilen kimliği döndürür. */
    public long insert(Connection connection, LeaveRequest request) {
        return executeInsert(connection,
                "INSERT INTO leave_requests (student_id, start_date, end_date, reason, status) "
                        + "VALUES (?, ?, ?, ?, ?)",
                request.getStudentId(),
                request.getStartDate(),
                request.getEndDate(),
                request.getReason(),
                request.getStatus());
    }

    /**
     * Beklemedeki bir izin talebinin kararını (onay, red veya iptal) transaction içinde yazar.
     * {@code WHERE status = 'PENDING'} koşulu eşzamanlı ikinci karar yazımını engeller.
     */
    public boolean updateDecision(Connection connection, LeaveRequest request) {
        return executeUpdate(connection,
                "UPDATE leave_requests "
                        + "SET status = ?, staff_note = ?, decided_by = ?, decided_at = ? "
                        + "WHERE id = ? AND status = ?",
                request.getStatus(),
                request.getStaffNote(),
                request.getDecidedBy(),
                formatDateTime(request.getDecidedAt()),
                request.getId(),
                LeaveStatus.PENDING) > 0;
    }

    private static String formatDateTime(LocalDateTime dateTime) {
        return dateTime == null ? null : dateTime.format(DATE_TIME_FORMAT);
    }

    private static LocalDateTime parseDateTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.contains("T")) {
            return LocalDateTime.parse(trimmed);
        }
        return LocalDateTime.parse(trimmed, DATE_TIME_FORMAT);
    }
}
