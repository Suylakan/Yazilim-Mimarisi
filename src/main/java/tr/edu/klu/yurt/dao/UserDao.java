package tr.edu.klu.yurt.dao;

import tr.edu.klu.yurt.config.ConnectionProvider;
import tr.edu.klu.yurt.factory.UserData;
import tr.edu.klu.yurt.factory.UserFactory;
import tr.edu.klu.yurt.model.Role;
import tr.edu.klu.yurt.model.Staff;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.security.HashedPassword;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * {@code users}, {@code students} ve {@code staff} tablolarına erişim.
 * Okunan her satır {@link UserFactory} ile doğru türde ({@link Student} / {@link Staff}) nesneye dönüştürülür.
 */
public class UserDao extends AbstractDao<User> {

    private static final String SELECT = """
            SELECT u.id, u.role, u.username, u.email, u.first_name, u.last_name, u.phone,
                   s.student_no, s.address, st.title
              FROM users u
              LEFT JOIN students s ON s.user_id = u.id
              LEFT JOIN staff st ON st.user_id = u.id""";

    public UserDao(ConnectionProvider connections) {
        super(connections);
    }

    @Override
    protected String tableName() {
        return "users";
    }

    @Override
    protected String selectSql() {
        return SELECT;
    }

    @Override
    protected String selectIdColumn() {
        return "u.id";
    }

    @Override
    protected String orderByClause() {
        return " ORDER BY u.last_name, u.first_name";
    }

    @Override
    protected User mapRow(ResultSet rs) throws SQLException {
        return UserFactory.create(new UserData(
                rs.getLong("id"),
                Role.valueOf(rs.getString("role")),
                rs.getString("username"),
                rs.getString("email"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("phone"),
                rs.getString("student_no"),
                rs.getString("address"),
                rs.getString("title")));
    }

    /**
     * Kullanıcı adı, e-posta (büyük/küçük harf duyarsız) veya öğrenci numarası verilen değere eşit
     * olan kullanıcıların şifre bilgilerini döndürür. Farklı kullanıcıların farklı alanları aynı
     * değere sahip olabileceği için birden fazla aday dönebilir; doğru kişi şifreyle belirlenir.
     */
    public List<LoginCredentials> findCredentialsByLoginIdentifier(String identifier) {
        String sql = """
                SELECT u.id, u.password_hash, u.salt
                  FROM users u
                  LEFT JOIN students s ON s.user_id = u.id
                 WHERE u.username = ? OR u.email = ? OR s.student_no = ?""";
        return withConnection(connection -> query(connection, sql,
                rs -> new LoginCredentials(rs.getLong("id"), rs.getString("password_hash"), rs.getString("salt")),
                identifier, identifier, identifier));
    }

    /** {@code users} + {@code students} satırlarını ekler. Bir transaction içinde çağrılmalıdır. */
    public long insertStudent(Connection connection, Student student, HashedPassword password) {
        long id = insertUserRow(connection, student, password);
        executeUpdate(connection, "INSERT INTO students (user_id, student_no, address) VALUES (?, ?, ?)",
                id, student.getStudentNo(), student.getAddress());
        return id;
    }

    /** {@code users} + {@code staff} satırlarını ekler. Bir transaction içinde çağrılmalıdır. */
    public long insertStaff(Connection connection, Staff staff, HashedPassword password) {
        long id = insertUserRow(connection, staff, password);
        executeUpdate(connection, "INSERT INTO staff (user_id, title) VALUES (?, ?)", id, staff.getTitle());
        return id;
    }

    private long insertUserRow(Connection connection, User user, HashedPassword password) {
        return executeInsert(connection, """
                        INSERT INTO users (username, email, password_hash, salt, role, first_name, last_name, phone)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
                user.getUsername(), user.getEmail(), password.hash(), password.salt(), user.getRole(),
                user.getFirstName(), user.getLastName(), user.getPhone());
    }
}
