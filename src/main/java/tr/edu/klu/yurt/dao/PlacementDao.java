package tr.edu.klu.yurt.dao;

import tr.edu.klu.yurt.config.ConnectionProvider;
import tr.edu.klu.yurt.model.Placement;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * {@code placements} tablosu için veri erişim sınıfı (PRJ-2 B.7–B.9, C.4, C.6).
 *
 * <p>Çok adımlı yerleştirme ve oda değişikliği işlemleri {@link Connection} parametreli
 * metotlarla {@code ConnectionProvider.inTransaction(...)} içinde atomik olarak yürütülür.
 */

public class PlacementDao extends AbstractDao<Placement> {

    private static final String SELECT = """
            SELECT p.id, p.student_id, s.student_no,
                   (u.first_name || ' ' || u.last_name) AS student_full_name,
                   p.room_id, b.name AS building_name, r.room_no,
                   p.start_date, p.end_date
              FROM placements p
              JOIN students s ON s.user_id = p.student_id
              JOIN users u ON u.id = s.user_id
              JOIN rooms r ON r.id = p.room_id
              JOIN buildings b ON b.id = r.building_id""";

    public PlacementDao(ConnectionProvider connections) {
        super(connections);
    }

    @Override
    protected String tableName() {
        return "placements";
    }

    @Override
    protected String selectSql() {
        return SELECT;
    }

    @Override
    protected String selectIdColumn() {
        return "p.id";
    }

    @Override
    protected String orderByClause() {
        // Önce aktif yerleşimler (end_date IS NULL), ardından en yeni başlangıç tarihine göre sıralar.
        return " ORDER BY p.end_date IS NOT NULL, p.start_date DESC, p.id DESC";
    }

    @Override
    protected Placement mapRow(ResultSet rs) throws SQLException {
        String rawEndDate = rs.getString("end_date");
        return new Placement(
                rs.getLong("id"),
                rs.getLong("student_id"),
                rs.getString("student_no"),
                rs.getString("student_full_name"),
                rs.getLong("room_id"),
                rs.getString("building_name"),
                rs.getString("room_no"),
                LocalDate.parse(rs.getString("start_date")),
                rawEndDate == null ? null : LocalDate.parse(rawEndDate));
    }

    /** Şu an aktif olan ({@code end_date IS NULL}) tüm yerleşimleri döndürür. */
    public List<Placement> findActivePlacements() {
        return withConnection(connection ->
                queryList(connection, SELECT + " WHERE p.end_date IS NULL" + orderByClause()));
    }

    /** Verilen öğrencinin aktif yerleşimini (varsa) döndürür. */
    public Optional<Placement> findActiveByStudentId(long studentId) {
        return withConnection(connection -> findActiveByStudentId(connection, studentId));
    }

    public Optional<Placement> findActiveByStudentId(Connection connection, long studentId) {
        return queryOne(connection,
                SELECT + " WHERE p.student_id = ? AND p.end_date IS NULL", studentId);
    }

    /** Verilen öğrencinin aktif ve geçmiş tüm yerleşimlerini döndürür. */
    public List<Placement> findByStudentId(long studentId) {
        return withConnection(connection ->
                queryList(connection, SELECT + " WHERE p.student_id = ?" + orderByClause(), studentId));
    }

    /** Verilen odada şu an aktif olarak kalan tüm öğrencilerin yerleşimlerini döndürür. */
    public List<Placement> findActiveByRoomId(long roomId) {
        return withConnection(connection ->
                queryList(connection, SELECT + " WHERE p.room_id = ? AND p.end_date IS NULL" + orderByClause(), roomId));
    }

    /**
     * Öğrencinin daha önce sonlandırılmış bir yerleşimi, yeni başlangıç tarihinden ({@code startDate})
     * sonra bitiyorsa tarih çakışması olduğunu bildirir (PRJ-2 B.9).
     * Aynı gün çıkış + yeni odaya giriş ({@code end_date == startDate}) çakışma sayılmaz.
     */

    public boolean hasOverlappingEndedPlacement(Connection connection, long studentId, LocalDate startDate) {
        return query(connection,
                "SELECT COUNT(*) FROM placements WHERE student_id = ? AND end_date IS NOT NULL AND end_date > ?",
                rs -> rs.getLong(1), studentId, startDate).get(0) > 0;
    }

    /** Transaction içinde yeni yerleşim kaydı ekler ve üretilen anahtarı döndürür. */
    public long insert(Connection connection, Placement placement) {
        return executeInsert(connection,
                "INSERT INTO placements (student_id, room_id, start_date, end_date) VALUES (?, ?, ?, ?)",
                placement.getStudentId(), placement.getRoomId(), placement.getStartDate(), placement.getEndDate());
    }

    /**
     * Aktif bir yerleşimi verilen bitiş tarihiyle sonlandırır (transaction içinde kullanılır).
     * Yalnızca hâlâ aktif ({@code end_date IS NULL}) olan kaydı günceller.
     */

    public boolean endPlacement(Connection connection, long placementId, LocalDate endDate) {
        return executeUpdate(connection,
                "UPDATE placements SET end_date = ? WHERE id = ? AND end_date IS NULL",
                endDate, placementId) > 0;
    }
}