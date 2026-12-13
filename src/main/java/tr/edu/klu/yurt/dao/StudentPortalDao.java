package tr.edu.klu.yurt.dao;

import tr.edu.klu.yurt.config.ConnectionProvider;
import tr.edu.klu.yurt.model.RoommateInfo;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.security.HashedPassword;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Öğrenci öz-servis (self-service) ekranları için veri erişim sınıfı (PRJ-2 A.2–A.4, C.2).
 *
 * <p>{@link AbstractDao} şablonundan (Template Method) türeyerek tüm sorguları
 * {@code PreparedStatement} ve {@code DataAccessException} iskeletiyle yürütür.
 *
 * <p><b>Veri minimizasyonu:</b>
 * <ul>
 *   <li>Profil güncellemesi yalnızca yetkili sütunları ({@code users.email}, {@code users.phone},
 *       {@code students.address}) değiştirir; ad, soyad, kullanıcı adı, öğrenci no ve rol
 *       sütunlarına SQL düzeyinde dokunulmaz.</li>
 *   <li>Oda arkadaşı sorgusu yalnızca {@code first_name}, {@code last_name} ve {@code start_date}
 *       sütunlarını okur; giriş kimlikleri ({@code username}, {@code email}, {@code student_no})
 *       ve kişisel iletişim verileri ({@code phone}, {@code address}) veritabanından bile çekilmez.</li>
 * </ul>
 */
public class StudentPortalDao extends AbstractDao<RoommateInfo> {

    private static final String ROOMMATE_SELECT = """
            SELECT u.first_name, u.last_name, p.start_date
              FROM placements p
              JOIN students s ON s.user_id = p.student_id
              JOIN users u ON u.id = s.user_id""";

    private static final String OWN_PROFILE_SELECT = """
            SELECT u.id, u.username, u.email, u.first_name, u.last_name, u.phone,
                   s.student_no, s.address
              FROM users u
              JOIN students s ON s.user_id = u.id
             WHERE u.id = ? AND u.role = 'STUDENT'""";

    private static final String ACTIVE_ROOM_SELECT = """
            SELECT r.id AS room_id,
                   b.name AS building_name,
                   b.address AS building_address,
                   r.room_no,
                   r.capacity,
                   r.features,
                   p.start_date AS placed_since,
                   (SELECT COUNT(*) FROM placements ap
                     WHERE ap.room_id = r.id AND ap.end_date IS NULL) AS occupied_count
              FROM placements p
              JOIN rooms r ON r.id = p.room_id
              JOIN buildings b ON b.id = r.building_id
             WHERE p.student_id = ? AND p.end_date IS NULL""";

    public StudentPortalDao(ConnectionProvider connections) {
        super(connections);
    }

    @Override
    protected String tableName() {
        return "placements";
    }

    @Override
    protected String selectSql() {
        return ROOMMATE_SELECT;
    }

    @Override
    protected String selectIdColumn() {
        return "p.id";
    }

    @Override
    protected String orderByClause() {
        return " ORDER BY u.last_name, u.first_name";
    }

    @Override
    protected RoommateInfo mapRow(ResultSet rs) throws SQLException {
        return new RoommateInfo(
                rs.getString("first_name"),
                rs.getString("last_name"),
                LocalDate.parse(rs.getString("start_date")));
    }

    // ------------------------------------------------------------------
    // Öğrenci kendi profili (PRJ-2 A.2)
    // ------------------------------------------------------------------

    /** Verilen kimlikteki öğrencinin kendi profil kaydını döndürür. */
    public Optional<Student> findOwnProfile(long studentId) {
        return withConnection(connection -> findOwnProfile(connection, studentId));
    }

    public Optional<Student> findOwnProfile(Connection connection, long studentId) {
        List<Student> rows = query(connection, OWN_PROFILE_SELECT,
                rs -> new Student(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("email"),
                        rs.getString("first_name"),
                        rs.getString("last_name"),
                        rs.getString("phone"),
                        rs.getString("student_no"),
                        rs.getString("address")),
                studentId);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    /** Verilen e-posta adresini kullanan başka bir kullanıcı (öğrenci veya personel) var mı? */
    public boolean existsOtherUserByEmail(Connection connection, String email, long excludeStudentId) {
        return query(connection,
                "SELECT COUNT(*) FROM users WHERE email = ? COLLATE NOCASE AND id <> ?",
                rs -> rs.getLong(1), email, excludeStudentId).get(0) > 0;
    }

    /**
     * Öğrencinin yalnızca yetkili profil alanlarını ({@code email}, {@code phone}, {@code address})
     * tek transaction içinde günceller.
     */
    public boolean updateOwnProfile(Connection connection, long studentId,
                                    String email, String phone, String address) {
        int updatedUser = executeUpdate(connection,
                "UPDATE users SET email = ?, phone = ? WHERE id = ? AND role = 'STUDENT'",
                email, phone, studentId);
        if (updatedUser == 0) {
            return false;
        }
        int updatedStudent = executeUpdate(connection,
                "UPDATE students SET address = ? WHERE user_id = ?",
                address, studentId);
        return updatedStudent > 0;
    }

    /** Şifre değişikliğinde mevcut şifreyi doğrulamak için öğrencinin şifre özetini okur. */
    public Optional<LoginCredentials> findPasswordCredentials(Connection connection, long studentId) {
        List<LoginCredentials> rows = query(connection,
                "SELECT id, password_hash, salt FROM users WHERE id = ? AND role = 'STUDENT'",
                rs -> new LoginCredentials(rs.getLong("id"), rs.getString("password_hash"), rs.getString("salt")),
                studentId);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    /** Öğrencinin kendi şifre özetini ve tuzunu günceller. */
    public boolean updateOwnPassword(Connection connection, long studentId, HashedPassword password) {
        return executeUpdate(connection,
                "UPDATE users SET password_hash = ?, salt = ? WHERE id = ? AND role = 'STUDENT'",
                password.hash(), password.salt(), studentId) > 0;
    }

    // ------------------------------------------------------------------
    // Öğrenci aktif odası ve oda arkadaşları (PRJ-2 A.3, A.4, C.2)
    // ------------------------------------------------------------------

    /** Öğrencinin şu an aktif olan oda yerleşimi ve bina detaylarını döndürür. */
    public Optional<ActiveRoomRow> findActiveRoomByStudentId(long studentId) {
        return withConnection(connection -> {
            List<ActiveRoomRow> rows = query(connection, ACTIVE_ROOM_SELECT,
                    rs -> new ActiveRoomRow(
                            rs.getLong("room_id"),
                            rs.getString("building_name"),
                            rs.getString("building_address"),
                            rs.getString("room_no"),
                            rs.getInt("capacity"),
                            rs.getInt("occupied_count"),
                            rs.getString("features"),
                            LocalDate.parse(rs.getString("placed_since"))),
                    studentId);
            return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
        });
    }

    /**
     * Verilen odada şu an aktif olarak kalan ve {@code excludeStudentId} dışındaki öğrencilerin
     * yalnızca izin verilen temel bilgilerini döndürür.
     */
    public List<RoommateInfo> findRoommatesInRoom(long roomId, long excludeStudentId) {
        return withConnection(connection -> queryList(connection,
                ROOMMATE_SELECT
                        + " WHERE p.room_id = ? AND p.end_date IS NULL AND p.student_id <> ?"
                        + orderByClause(),
                roomId, excludeStudentId));
    }

    /** {@link #findActiveRoomByStudentId(long)} sorgusunun ham sonuç kaydı. */
    public record ActiveRoomRow(
            long roomId,
            String buildingName,
            String buildingAddress,
            String roomNo,
            int capacity,
            int occupiedCount,
            String features,
            LocalDate placedSince
    ) {
        public ActiveRoomRow {
            Objects.requireNonNull(buildingName, "buildingName");
            Objects.requireNonNull(roomNo, "roomNo");
            Objects.requireNonNull(placedSince, "placedSince");
        }
    }
}
