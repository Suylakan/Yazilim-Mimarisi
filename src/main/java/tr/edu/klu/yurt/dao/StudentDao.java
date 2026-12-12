package tr.edu.klu.yurt.dao;

import tr.edu.klu.yurt.config.ConnectionProvider;
import tr.edu.klu.yurt.model.LeaveSummary;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.StudentOverview;
import tr.edu.klu.yurt.security.HashedPassword;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * {@code students} ve {@code users} tabloları üzerinden öğrenci listeleme, güncelleme, silme
 * ve izin geçmişi okuma işlemleri.
 *
 * <p>Yeni öğrenci ekleme işlemi, kod tekrarını önlemek için {@link UserDao#insertStudent} üzerinden
 * çağrılır.
 */
public class StudentDao extends AbstractDao<StudentOverview> {

    private static final String SELECT = """
            SELECT u.id, u.username, u.email, u.first_name, u.last_name, u.phone,
                   s.student_no, s.address,
                   r.id AS room_id, b.name AS building_name, r.room_no
              FROM students s
              JOIN users u ON u.id = s.user_id
              LEFT JOIN placements p ON p.student_id = s.user_id AND p.end_date IS NULL
              LEFT JOIN rooms r ON r.id = p.room_id
              LEFT JOIN buildings b ON b.id = r.building_id""";

    public StudentDao(ConnectionProvider connections) {
        super(connections);
    }

    @Override
    protected String tableName() {
        return "students";
    }

    @Override
    protected String idColumn() {
        return "user_id";
    }

    @Override
    protected String selectSql() {
        return SELECT;
    }

    @Override
    protected String selectIdColumn() {
        return "s.user_id";
    }

    @Override
    protected String orderByClause() {
        return " ORDER BY u.last_name, u.first_name";
    }

    @Override
    protected StudentOverview mapRow(ResultSet rs) throws SQLException {
        Student student = new Student(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("email"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("phone"),
                rs.getString("student_no"),
                rs.getString("address"));

        // Aktif yerleşimi olmayan öğrencide room_id SQL NULL gelir; wasNull() ile ayırt edilir.
        long rawRoomId = rs.getLong("room_id");
        Long activeRoomId = rs.wasNull() ? null : rawRoomId;

        return new StudentOverview(
                student,
                activeRoomId,
                rs.getString("building_name"),
                rs.getString("room_no"));
    }

    /**
     * Öğrencinin {@code users} ve {@code students} tablolarındaki bilgilerini günceller.
     * Bir transaction içinde çağrılmalıdır.
     */
    public boolean updateStudent(Connection connection, Student student) {
        int updatedUsers = executeUpdate(connection, """
                        UPDATE users
                           SET username = ?, email = ?, first_name = ?, last_name = ?, phone = ?
                         WHERE id = ? AND role = 'STUDENT'""",
                student.getUsername(), student.getEmail(), student.getFirstName(),
                student.getLastName(), student.getPhone(), student.getId());
        if (updatedUsers == 0) {
            return false;
        }
        int updatedStudents = executeUpdate(connection,
                "UPDATE students SET student_no = ?, address = ? WHERE user_id = ?",
                student.getStudentNo(), student.getAddress(), student.getId());
        return updatedStudents > 0;
    }

    /** Öğrencinin şifre özetini ve tuzunu günceller (isteğe bağlı şifre sıfırlama için). */
    public boolean updatePassword(Connection connection, long studentId, HashedPassword password) {
        return executeUpdate(connection,
                "UPDATE users SET password_hash = ?, salt = ? WHERE id = ? AND role = 'STUDENT'",
                password.hash(), password.salt(), studentId) > 0;
    }

    /**
     * Öğrenciyi {@code users} tablosundan siler; {@code ON DELETE CASCADE} sayesinde bağlı
     * {@code students} satırı da otomatik silinir. {@code role = 'STUDENT'} kısıtı personel
     * kayıtlarının yanlışlıkla silinmesini önler.
     */
    public boolean deleteStudent(Connection connection, long studentId) {
        return executeUpdate(connection,
                "DELETE FROM users WHERE id = ? AND role = 'STUDENT'", studentId) > 0;
    }

    /** Öğrencinin şu an aktif (bitiş tarihi boş) bir oda yerleşimi olup olmadığını döndürür. */
    public boolean hasActivePlacement(Connection connection, long studentId) {
        return query(connection,
                "SELECT COUNT(*) FROM placements WHERE student_id = ? AND end_date IS NULL",
                rs -> rs.getLong(1), studentId).get(0) > 0;
    }

    /** Aynı kullanıcı adına sahip başka bir kullanıcı (öğrenci veya personel) var mı kontrol eder. */
    public boolean existsByUsername(Connection connection, String username, Long excludeUserId) {
        if (excludeUserId == null) {
            return query(connection,
                    "SELECT COUNT(*) FROM users WHERE username = ? COLLATE NOCASE",
                    rs -> rs.getLong(1), username).get(0) > 0;
        }
        return query(connection,
                "SELECT COUNT(*) FROM users WHERE username = ? COLLATE NOCASE AND id <> ?",
                rs -> rs.getLong(1), username, excludeUserId).get(0) > 0;
    }

    /** Aynı e-posta adresine sahip başka bir kullanıcı var mı kontrol eder. */
    public boolean existsByEmail(Connection connection, String email, Long excludeUserId) {
        if (excludeUserId == null) {
            return query(connection,
                    "SELECT COUNT(*) FROM users WHERE email = ? COLLATE NOCASE",
                    rs -> rs.getLong(1), email).get(0) > 0;
        }
        return query(connection,
                "SELECT COUNT(*) FROM users WHERE email = ? COLLATE NOCASE AND id <> ?",
                rs -> rs.getLong(1), email, excludeUserId).get(0) > 0;
    }

    /** Aynı öğrenci numarasına sahip başka bir öğrenci var mı kontrol eder. */
    public boolean existsByStudentNo(Connection connection, String studentNo, Long excludeUserId) {
        if (excludeUserId == null) {
            return query(connection,
                    "SELECT COUNT(*) FROM students WHERE student_no = ?",
                    rs -> rs.getLong(1), studentNo).get(0) > 0;
        }
        return query(connection,
                "SELECT COUNT(*) FROM students WHERE student_no = ? AND user_id <> ?",
                rs -> rs.getLong(1), studentNo, excludeUserId).get(0) > 0;
    }

    /** Öğrencinin geçmiş ve mevcut tüm izin taleplerini en yeniden eskiye sıralı döndürür (PRJ-2 B.4). */
    public List<LeaveSummary> findLeaveHistory(long studentId) {
        String sql = """
                SELECT id, start_date, end_date, reason, status, staff_note, created_at, decided_at
                  FROM leave_requests
                 WHERE student_id = ?
                 ORDER BY start_date DESC, id DESC""";
        return withConnection(connection -> query(connection, sql,
                rs -> new LeaveSummary(
                        rs.getLong("id"),
                        LocalDate.parse(rs.getString("start_date")),
                        LocalDate.parse(rs.getString("end_date")),
                        rs.getString("reason"),
                        rs.getString("status"),
                        rs.getString("staff_note"),
                        rs.getString("created_at"),
                        rs.getString("decided_at")),
                studentId));
    }
}