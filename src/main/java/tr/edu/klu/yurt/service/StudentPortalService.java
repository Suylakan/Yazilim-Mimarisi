package tr.edu.klu.yurt.service;

import tr.edu.klu.yurt.config.ConnectionProvider;
import tr.edu.klu.yurt.config.DatabaseManager;
import tr.edu.klu.yurt.dao.LoginCredentials;
import tr.edu.klu.yurt.dao.StudentPortalDao;
import tr.edu.klu.yurt.exception.DataAccessException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.Role;
import tr.edu.klu.yurt.model.RoommateInfo;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.StudentRoomInfo;
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.security.HashedPassword;
import tr.edu.klu.yurt.security.PasswordHasher;
import tr.edu.klu.yurt.session.SessionManager;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Oturum açmış öğrencinin kendi profilini görüntüleme/güncelleme, şifresini değiştirme ve
 * yalnızca kendi odası ile oda arkadaşlarının temel bilgilerini görüntüleme servisi
 * (PRJ-2 A.2, A.3, A.4, C.2).
 *
 * <p><b>Yetki sınırı:</b> Tüm metotlar {@link SessionManager#requireRole(Role)} ile yalnızca
 * {@link Role#STUDENT} rolüne açıktır ve dışarıdan {@code studentId} veya {@code roomId}
 * parametresi kabul etmez; her işlem yalnızca oturumdaki öğrencinin kendi kayıtları üzerinde
 * çalışır.
 */
public class StudentPortalService {

    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");
    private static final int MIN_PASSWORD_LENGTH = 6;
    private static final int MAX_EMAIL_LENGTH = 150;
    private static final int MAX_PHONE_LENGTH = 30;
    private static final int MAX_ADDRESS_LENGTH = 300;

    private final ConnectionProvider connections;
    private final StudentPortalDao portalDao;
    private final PasswordHasher passwordHasher;
    private final SessionManager sessionManager;

    /** Uygulama içinde gerçek bağımlılıklarla kullanılan varsayılan kurucu. */
    public StudentPortalService() {
        this(DatabaseManager.getInstance(), SessionManager.getInstance());
    }

    /** Testlerde geçici veritabanı ({@code TestDatabase}) ile kullanılmak üzere yardımcı kurucu. */
    public StudentPortalService(ConnectionProvider connections, SessionManager sessionManager) {
        this(connections, new StudentPortalDao(connections), new PasswordHasher(), sessionManager);
    }

    public StudentPortalService(ConnectionProvider connections, StudentPortalDao portalDao,
                                PasswordHasher passwordHasher, SessionManager sessionManager) {
        this.connections = Objects.requireNonNull(connections, "connections");
        this.portalDao = Objects.requireNonNull(portalDao, "portalDao");
        this.passwordHasher = Objects.requireNonNull(passwordHasher, "passwordHasher");
        this.sessionManager = Objects.requireNonNull(sessionManager, "sessionManager");
    }

    // ------------------------------------------------------------------
    // Profil görüntüleme, güncelleme ve şifre değişikliği (PRJ-2 A.2)
    // ------------------------------------------------------------------

    /** Oturumdaki öğrencinin güncel profil kaydını veritabanından okur ve oturumla eşitler. */
    public Student getMyProfile() {
        User current = sessionManager.requireRole(Role.STUDENT);
        Student profile = portalDao.findOwnProfile(current.getId())
                .orElseThrow(() -> new ValidationException("Öğrenci profili bulunamadı."));
        sessionManager.login(profile);
        return profile;
    }

    /**
     * Oturumdaki öğrencinin yalnızca yetkili iletişim/adres alanlarını ({@code email}, {@code phone},
     * {@code address}) günceller; ad, soyad, kullanıcı adı ve öğrenci numarası korunur.
     */
    public Student updateMyProfile(String email, String phone, String address) {
        User current = sessionManager.requireRole(Role.STUDENT);
        String cleanEmail = validateEmail(email);
        String cleanPhone = validatePhone(phone);
        String cleanAddress = validateAddress(address);

        Student updated = connections.inTransaction(connection -> {
            portalDao.findOwnProfile(connection, current.getId())
                    .orElseThrow(() -> new ValidationException("Güncellenecek öğrenci profili bulunamadı."));
            if (portalDao.existsOtherUserByEmail(connection, cleanEmail, current.getId())) {
                throw new ValidationException("Bu e-posta adresi başka bir kullanıcı tarafından kullanılıyor.");
            }
            if (!portalDao.updateOwnProfile(connection, current.getId(), cleanEmail, cleanPhone, cleanAddress)) {
                throw new ValidationException("Profil bilgileri güncellenemedi.");
            }
            return portalDao.findOwnProfile(connection, current.getId())
                    .orElseThrow(() -> new DataAccessException(
                            "Güncellenen öğrenci profili okunamadı.",
                            new IllegalStateException("id=" + current.getId())));
        });

        sessionManager.login(updated);
        return updated;
    }

    /**
     * Oturumdaki öğrencinin mevcut şifresini PBKDF2 ile doğrulayarak yeni şifre belirlemesini sağlar.
     */
    public void changeMyPassword(String currentPassword, String newPassword, String confirmPassword) {
        User current = sessionManager.requireRole(Role.STUDENT);
        if (currentPassword == null || currentPassword.isEmpty()) {
            throw new ValidationException("Mevcut şifre boş bırakılamaz.");
        }
        if (newPassword == null || newPassword.isBlank()) {
            throw new ValidationException("Yeni şifre boş bırakılamaz.");
        }
        if (newPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new ValidationException("Yeni şifre en az " + MIN_PASSWORD_LENGTH + " karakter olmalıdır.");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new ValidationException("Yeni şifre ile şifre tekrarı uyuşmuyor.");
        }
        if (newPassword.equals(currentPassword)) {
            throw new ValidationException("Yeni şifre mevcut şifreden farklı olmalıdır.");
        }

        LoginCredentials credentials = connections.inTransaction(connection ->
                portalDao.findPasswordCredentials(connection, current.getId())
                        .orElseThrow(() -> new ValidationException("Öğrenci hesabı bulunamadı.")));

        if (!passwordHasher.verify(currentPassword, credentials.passwordHash(), credentials.salt())) {
            throw new ValidationException("Mevcut şifreniz hatalı.");
        }

        // PBKDF2 özetlemesi işlemci yoğun olduğu için yazma transaction'ı açılmadan önce yapılır.
        HashedPassword newHashed = passwordHasher.hash(newPassword);
        connections.inTransaction(connection -> {
            if (!portalDao.updateOwnPassword(connection, current.getId(), newHashed)) {
                throw new ValidationException("Şifre güncellenemedi.");
            }
            return null;
        });
    }

    // ------------------------------------------------------------------
    // Aktif oda ve oda arkadaşları (PRJ-2 A.3, A.4, C.2)
    // ------------------------------------------------------------------

    /**
     * Oturumdaki öğrencinin aktif yurt/oda bilgilerini ve yalnızca kendi odasındaki diğer
     * öğrencilerin izin verilen temel bilgilerini (Türkçe soyad-ad sıralı) döndürür.
     * Öğrencinin aktif oda yerleşimi yoksa {@link Optional#empty()} döner.
     */
    public Optional<StudentRoomInfo> getMyRoomInfo() {
        User current = sessionManager.requireRole(Role.STUDENT);
        Optional<StudentPortalDao.ActiveRoomRow> activeRoomOpt =
                portalDao.findActiveRoomByStudentId(current.getId());
        if (activeRoomOpt.isEmpty()) {
            return Optional.empty();
        }

        StudentPortalDao.ActiveRoomRow row = activeRoomOpt.get();
        Collator collator = Collator.getInstance(TURKISH);
        List<RoommateInfo> roommates = portalDao.findRoommatesInRoom(row.roomId(), current.getId()).stream()
                .sorted(Comparator
                        .comparing(RoommateInfo::lastName, collator)
                        .thenComparing(RoommateInfo::firstName, collator)
                        .thenComparing(RoommateInfo::placedSince))
                .toList();

        return Optional.of(new StudentRoomInfo(
                row.roomId(),
                row.buildingName(),
                row.buildingAddress(),
                row.roomNo(),
                row.capacity(),
                row.occupiedCount(),
                row.features(),
                row.placedSince(),
                roommates));
    }

    // ------------------------------------------------------------------
    // Doğrulama yardımcıları
    // ------------------------------------------------------------------

    private static String validateEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new ValidationException("E-posta adresi boş bırakılamaz.");
        }
        String clean = email.strip();
        if (clean.length() > MAX_EMAIL_LENGTH) {
            throw new ValidationException("E-posta adresi en fazla " + MAX_EMAIL_LENGTH + " karakter olabilir.");
        }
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

    private static String validatePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        String clean = phone.strip();
        if (clean.length() > MAX_PHONE_LENGTH) {
            throw new ValidationException("Telefon numarası en fazla " + MAX_PHONE_LENGTH + " karakter olabilir.");
        }
        boolean validChars = clean.chars().allMatch(c ->
                Character.isDigit(c) || c == ' ' || c == '+' || c == '-' || c == '(' || c == ')');
        if (!validChars) {
            throw new ValidationException("Telefon numarası yalnızca rakam ve +, -, (, ) karakterlerini içerebilir.");
        }
        return clean;
    }

    private static String validateAddress(String address) {
        if (address == null || address.isBlank()) {
            return null;
        }
        String clean = address.strip();
        if (clean.length() > MAX_ADDRESS_LENGTH) {
            throw new ValidationException("Adres en fazla " + MAX_ADDRESS_LENGTH + " karakter olabilir.");
        }
        return clean;
    }
}
