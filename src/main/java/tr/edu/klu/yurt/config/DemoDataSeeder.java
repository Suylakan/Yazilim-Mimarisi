package tr.edu.klu.yurt.config;

import tr.edu.klu.yurt.dao.UserDao;
import tr.edu.klu.yurt.model.Staff;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.security.PasswordHasher;

import java.util.List;
import java.util.Objects;

/**
 * Veritabanında hiç kullanıcı yoksa demo hesapları ekler.
 *
 * <p>Sisteme yeni öğrenciyi yalnızca personel ekleyebildiği için ilk açılışta en az bir personel
 * hesabı bulunmalıdır. Şifre özetleri çalışma anında üretildiği için bu veri {@code seed.sql}
 * yerine burada eklenir. Hesap bilgileri CLAUDE.md §12'de belgelenir (Faz 8'de README'ye taşınacak).
 */
public final class DemoDataSeeder {

    public static final String DEMO_STAFF_PASSWORD = "Personel123";
    public static final String DEMO_STUDENT_PASSWORD = "Ogrenci123";

    private static final List<Staff> STAFF = List.of(
            new Staff(0, "personel", "personel@ornek.edu.tr", "Ayşe", "Yılmaz", "0288 000 00 01", "Yurt Müdürü"));

    private static final List<Student> STUDENTS = List.of(
            new Student(0, "ogrenci1", "ogrenci1@ornek.edu.tr", "Ahmet", "Kaya", "0555 000 00 01", "2024010001", "Kırklareli"),
            new Student(0, "ogrenci2", "ogrenci2@ornek.edu.tr", "Mehmet", "Demir", "0555 000 00 02", "2024010002", "Edirne"),
            new Student(0, "ogrenci3", "ogrenci3@ornek.edu.tr", "Zeynep", "Çelik", "0555 000 00 03", "2024010003", "Tekirdağ"),
            new Student(0, "ogrenci4", "ogrenci4@ornek.edu.tr", "Elif", "Şahin", "0555 000 00 04", "2024010004", "İstanbul"));

    private final ConnectionProvider connections;
    private final UserDao userDao;
    private final PasswordHasher passwordHasher;

    public DemoDataSeeder(ConnectionProvider connections) {
        this(connections, new UserDao(connections), new PasswordHasher());
    }

    public DemoDataSeeder(ConnectionProvider connections, UserDao userDao, PasswordHasher passwordHasher) {
        this.connections = Objects.requireNonNull(connections, "connections");
        this.userDao = Objects.requireNonNull(userDao, "userDao");
        this.passwordHasher = Objects.requireNonNull(passwordHasher, "passwordHasher");
    }

    /**
     * Kullanıcı tablosu boşsa demo personel ve öğrencileri tek transaction'da ekler.
     *
     * @return eklenen kullanıcı sayısı (tablo boş değilse 0)
     */
    public int seedIfEmpty() {
        return connections.inTransaction(connection -> {
            if (userDao.count(connection) > 0) {
                return 0;
            }
            for (Staff staff : STAFF) {
                userDao.insertStaff(connection, staff, passwordHasher.hash(DEMO_STAFF_PASSWORD));
            }
            for (Student student : STUDENTS) {
                userDao.insertStudent(connection, student, passwordHasher.hash(DEMO_STUDENT_PASSWORD));
            }
            return STAFF.size() + STUDENTS.size();
        });
    }
}
