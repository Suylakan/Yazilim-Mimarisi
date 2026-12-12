package tr.edu.klu.yurt.service;

import tr.edu.klu.yurt.config.ConnectionProvider;
import tr.edu.klu.yurt.config.DatabaseManager;
import tr.edu.klu.yurt.dao.StudentDao;
import tr.edu.klu.yurt.dao.UserDao;
import tr.edu.klu.yurt.exception.DataAccessException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.LeaveSummary;
import tr.edu.klu.yurt.model.Role;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.StudentOverview;
import tr.edu.klu.yurt.security.HashedPassword;
import tr.edu.klu.yurt.security.PasswordHasher;
import tr.edu.klu.yurt.service.search.StudentFirstNameSearchStrategy;
import tr.edu.klu.yurt.service.search.StudentLastNameSearchStrategy;
import tr.edu.klu.yurt.service.search.StudentNumberSearchStrategy;
import tr.edu.klu.yurt.service.search.StudentRoomNumberSearchStrategy;
import tr.edu.klu.yurt.service.search.StudentSearchStrategy;
import tr.edu.klu.yurt.session.SessionManager;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Personelin öğrenci CRUD, detay, izin geçmişi görüntüleme ve Strategy tabanlı arama servisi
 * (PRJ-2 B.2, B.3, B.4, B.13).
 *
 * <p>Yeni öğrenci kaydında {@code CLAUDE.md §9} gereğince giriş bilgilerinin çakışmaması için
 * kullanıcı adı (harfle başlar, {@code @} içermez), öğrenci numarası (yalnızca rakam) ve e-posta
 * ({@code @} içerir) kuralları burada doğrulanır.
 */

public class StudentService {

    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");
    private static final int MIN_USERNAME_LENGTH = 3;
    private static final int MIN_PASSWORD_LENGTH = 6;

    private final ConnectionProvider connections;
    private final UserDao userDao;
    private final StudentDao studentDao;
    private final PasswordHasher passwordHasher;
    private final SessionManager sessionManager;

    /** Uygulama içinde gerçek bağımlılıklarla kullanılan kurucu. */
    public StudentService() {
        this(DatabaseManager.getInstance(), SessionManager.getInstance());
    }

    /** Testlerde geçici veritabanı ({@code TestDatabase}) ile kullanılmak üzere yardımcı kurucu. */
    public StudentService(ConnectionProvider connections, SessionManager sessionManager) {
        this(connections, new UserDao(connections), new StudentDao(connections),
                new PasswordHasher(), sessionManager);
    }

    public StudentService(ConnectionProvider connections, UserDao userDao, StudentDao studentDao,
                          PasswordHasher passwordHasher, SessionManager sessionManager) {
        this.connections = Objects.requireNonNull(connections, "connections");
        this.userDao = Objects.requireNonNull(userDao, "userDao");
        this.studentDao = Objects.requireNonNull(studentDao, "studentDao");
        this.passwordHasher = Objects.requireNonNull(passwordHasher, "passwordHasher");
        this.sessionManager = Objects.requireNonNull(sessionManager, "sessionManager");
    }

    /** Arayüzdeki arama kriteri kutusunda sunulacak öğrenci arama stratejileri. */
    public static List<StudentSearchStrategy> availableSearchStrategies() {
        return List.of(
                new StudentFirstNameSearchStrategy(),
                new StudentLastNameSearchStrategy(),
                new StudentNumberSearchStrategy(),
                new StudentRoomNumberSearchStrategy());
    }

    /** Tüm öğrencileri soyad ve ada göre Türkçe alfabe sırasıyla listeler. */
    public List<StudentOverview> listStudents() {
        sessionManager.requireRole(Role.STAFF);
        Collator collator = Collator.getInstance(TURKISH);
        return studentDao.findAll().stream()
                .sorted(Comparator
                        .comparing((StudentOverview o) -> o.student().getLastName(), collator)
                        .thenComparing(o -> o.student().getFirstName(), collator)
                        .thenComparing(o -> o.student().getStudentNo(), collator))
                .toList();
    }

    /**
     * Seçilen {@link StudentSearchStrategy} nesnesiyle öğrencilerde arama yapar (Strategy Context).
     * Kriter seçimi için {@code if-else} veya {@code switch} kullanılmaz.
     */

    public List<StudentOverview> searchStudents(StudentSearchStrategy strategy, String query) {
        sessionManager.requireRole(Role.STAFF);
        if (strategy == null) {
            throw new ValidationException("Arama kriteri seçilmelidir.");
        }
        return strategy.search(listStudents(), query);
    }

    /** Tek bir öğrencinin detay ve aktif oda bilgisini döndürür. */
    public StudentOverview getStudentDetail(long studentId) {
        sessionManager.requireRole(Role.STAFF);
        return studentDao.findById(studentId)
                .orElseThrow(() -> new ValidationException("Öğrenci kaydı bulunamadı."));
    }

    /** Öğrencinin geçmiş ve mevcut tüm izin taleplerini döndürür (PRJ-2 B.4). */
    public List<LeaveSummary> getStudentLeaveHistory(long studentId) {
        sessionManager.requireRole(Role.STAFF);
        studentDao.findById(studentId)
                .orElseThrow(() -> new ValidationException("Öğrenci kaydı bulunamadı."));
        return studentDao.findLeaveHistory(studentId);
    }

    /**
     * Yeni öğrenci hesabı oluşturur ({@code users} + {@code students} tek transaction'da).
     * Şifre {@link PasswordHasher} ile özetlenerek saklanır.
     */

    public StudentOverview createStudent(String username, String email, String password,
                                         String firstName, String lastName, String phone,
                                         String studentNo, String address) {
        sessionManager.requireRole(Role.STAFF);
        String cleanUsername = validateUsername(username);
        String cleanEmail = validateEmail(email);
        validatePassword(password);
        String cleanFirstName = requireNotBlank(firstName, "Ad boş bırakılamaz.");
        String cleanLastName = requireNotBlank(lastName, "Soyad boş bırakılamaz.");
        String cleanStudentNo = validateStudentNo(studentNo);
        String cleanPhone = normalizeOptional(phone);
        String cleanAddress = normalizeOptional(address);

        // PBKDF2 özetlemesi işlemci yoğun olduğu için transaction açılmadan önce yapılır.
        HashedPassword hashedPassword = passwordHasher.hash(password);
        Student student = new Student(0, cleanUsername, cleanEmail, cleanFirstName, cleanLastName,
                cleanPhone, cleanStudentNo, cleanAddress);

        return connections.inTransaction(connection -> {
            ensureUniqueIdentifiers(connection, cleanUsername, cleanEmail, cleanStudentNo, null);
            long id = userDao.insertStudent(connection, student, hashedPassword);
            return studentDao.findById(connection, id)
                    .orElseThrow(() -> new DataAccessException(
                            "Eklenen öğrenci kaydı okunamadı.", new IllegalStateException("id=" + id)));
        });
    }

    /**
     * Mevcut öğrencinin bilgilerini günceller. {@code newPassword} boş veya {@code null} ise
     * öğrencinin mevcut şifresi korunur; doluysa yeni şifre özetlenerek güncellenir.
     */

    public StudentOverview updateStudent(long studentId, String username, String email, String newPassword,
                                         String firstName, String lastName, String phone,
                                         String studentNo, String address) {
        sessionManager.requireRole(Role.STAFF);
        String cleanUsername = validateUsername(username);
        String cleanEmail = validateEmail(email);
        HashedPassword updatedPassword = null;
        if (newPassword != null && !newPassword.isEmpty()) {
            validatePassword(newPassword);
            updatedPassword = passwordHasher.hash(newPassword);
        }
        String cleanFirstName = requireNotBlank(firstName, "Ad boş bırakılamaz.");
        String cleanLastName = requireNotBlank(lastName, "Soyad boş bırakılamaz.");
        String cleanStudentNo = validateStudentNo(studentNo);
        String cleanPhone = normalizeOptional(phone);
        String cleanAddress = normalizeOptional(address);

        Student updatedStudent = new Student(studentId, cleanUsername, cleanEmail, cleanFirstName, cleanLastName,
                cleanPhone, cleanStudentNo, cleanAddress);
        HashedPassword passwordToSave = updatedPassword;

        return connections.inTransaction(connection -> {
            studentDao.findById(connection, studentId)
                    .orElseThrow(() -> new ValidationException("Güncellenecek öğrenci bulunamadı."));
            ensureUniqueIdentifiers(connection, cleanUsername, cleanEmail, cleanStudentNo, studentId);
            studentDao.updateStudent(connection, updatedStudent);
            if (passwordToSave != null) {
                studentDao.updatePassword(connection, studentId, passwordToSave);
            }
            return studentDao.findById(connection, studentId)
                    .orElseThrow(() -> new DataAccessException(
                            "Güncellenen öğrenci kaydı okunamadı.", new IllegalStateException("id=" + studentId)));
        });
    }

    /** Aktif oda yerleşimi bulunmayan bir öğrenciyi sistemden siler. */
    public void deleteStudent(long studentId) {
        sessionManager.requireRole(Role.STAFF);
        connections.inTransaction(connection -> {
            studentDao.findById(connection, studentId)
                    .orElseThrow(() -> new ValidationException("Silinecek öğrenci bulunamadı."));
            if (studentDao.hasActivePlacement(connection, studentId)) {
                throw new ValidationException(
                        "Aktif oda yerleşimi bulunan öğrenci silinemez. Önce öğrencinin oda kaydını sonlandırın.");
            }
            studentDao.deleteStudent(connection, studentId);
            return null;
        });
    }

    // ------------------------------------------------------------------
    // Doğrulama yardımcıları
    // ------------------------------------------------------------------

    private void ensureUniqueIdentifiers(java.sql.Connection connection, String username, String email,
                                         String studentNo, Long excludeUserId) {
        if (studentDao.existsByUsername(connection, username, excludeUserId)) {
            throw new ValidationException("Bu kullanıcı adı zaten kullanılıyor.");
        }
        if (studentDao.existsByEmail(connection, email, excludeUserId)) {
            throw new ValidationException("Bu e-posta adresi zaten kayıtlı.");
        }
        if (studentDao.existsByStudentNo(connection, studentNo, excludeUserId)) {
            throw new ValidationException("Bu öğrenci numarası zaten kayıtlı.");
        }
    }

    private static String validateUsername(String username) {
        String clean = requireNotBlank(username, "Kullanıcı adı boş bırakılamaz.");
        if (clean.length() < MIN_USERNAME_LENGTH) {
            throw new ValidationException("Kullanıcı adı en az " + MIN_USERNAME_LENGTH + " karakter olmalıdır.");
        }
        if (clean.contains("@")) {
            throw new ValidationException("Kullanıcı adı '@' karakteri içeremez.");
        }
        if (clean.chars().anyMatch(Character::isWhitespace)) {
            throw new ValidationException("Kullanıcı adı boşluk içeremez.");
        }
        if (!Character.isLetter(clean.charAt(0))) {
            throw new ValidationException("Kullanıcı adı bir harf ile başlamalıdır.");
        }
        return clean;
    }

    private static String validateEmail(String email) {
        String clean = requireNotBlank(email, "E-posta adresi boş bırakılamaz.");
        if (clean.chars().anyMatch(Character::isWhitespace)) {
            throw new ValidationException("E-posta adresi boşluk içeremez.");
        }
        int atIndex = clean.indexOf('@');
        if (atIndex <= 0 || atIndex != clean.lastIndexOf('@') || atIndex == clean.length() - 1) {
            throw new ValidationException("Geçerli bir e-posta adresi girin.");
        }
        String domain = clean.substring(atIndex + 1);
        if (!domain.contains(".") || domain.startsWith(".") || domain.endsWith(".")) {
            throw new ValidationException("Geçerli bir e-posta adresi girin.");
        }
        return clean;
    }

    private static String validateStudentNo(String studentNo) {
        String clean = requireNotBlank(studentNo, "Öğrenci numarası boş bırakılamaz.");
        if (!clean.chars().allMatch(Character::isDigit)) {
            throw new ValidationException("Öğrenci numarası yalnızca rakamlardan oluşmalıdır.");
        }
        return clean;
    }

    private static void validatePassword(String password) {
        if (password == null || password.isBlank()) {
            throw new ValidationException("Şifre boş bırakılamaz.");
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new ValidationException("Şifre en az " + MIN_PASSWORD_LENGTH + " karakter olmalıdır.");
        }
    }

    private static String requireNotBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(message);
        }
        return value.strip();
    }

    private static String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}