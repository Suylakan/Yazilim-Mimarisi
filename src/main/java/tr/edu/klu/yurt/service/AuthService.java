package tr.edu.klu.yurt.service;

import tr.edu.klu.yurt.config.DatabaseManager;
import tr.edu.klu.yurt.dao.LoginCredentials;
import tr.edu.klu.yurt.dao.UserDao;
import tr.edu.klu.yurt.exception.AuthenticationException;
import tr.edu.klu.yurt.exception.DataAccessException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.security.PasswordHasher;
import tr.edu.klu.yurt.session.SessionManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Giriş ve çıkış işlemleri. */
public class AuthService {

    static final String INVALID_CREDENTIALS = "Giriş bilgileri hatalı. Lütfen kontrol edip tekrar deneyin.";
    static final String AMBIGUOUS_IDENTIFIER =
            "Girdiğiniz bilgi birden fazla hesapla eşleşiyor. Lütfen e-posta adresinizle giriş yapın.";

    private final UserDao userDao;
    private final PasswordHasher passwordHasher;
    private final SessionManager sessionManager;

    public AuthService() {
        this(new UserDao(DatabaseManager.getInstance()), new PasswordHasher(), SessionManager.getInstance());
    }

    public AuthService(UserDao userDao, PasswordHasher passwordHasher, SessionManager sessionManager) {
        this.userDao = Objects.requireNonNull(userDao, "userDao");
        this.passwordHasher = Objects.requireNonNull(passwordHasher, "passwordHasher");
        this.sessionManager = Objects.requireNonNull(sessionManager, "sessionManager");
    }

    /**
     * Kullanıcı adı, e-posta veya öğrenci numarası ve şifre ile giriş yapar; başarılıysa
     * kullanıcıyı oturuma kaydeder.
     *
     * @throws ValidationException     alanlardan biri boşsa
     * @throws AuthenticationException bilgiler hiçbir kullanıcıyla eşleşmiyorsa veya birden fazla
     *                                 kullanıcıyla eşleşiyorsa
     */
    public User login(String identifier, String password) {
        if (identifier == null || identifier.isBlank()) {
            throw new ValidationException("Kullanıcı adı, e-posta veya öğrenci numarası boş bırakılamaz.");
        }
        if (password == null || password.isEmpty()) {
            throw new ValidationException("Şifre boş bırakılamaz.");
        }

        List<LoginCredentials> matches = new ArrayList<>();
        for (LoginCredentials candidate : userDao.findCredentialsByLoginIdentifier(identifier.strip())) {
            if (passwordHasher.verify(password, candidate.passwordHash(), candidate.salt())) {
                matches.add(candidate);
            }
        }
        if (matches.isEmpty()) {
            throw new AuthenticationException(INVALID_CREDENTIALS);
        }
        if (matches.size() > 1) {
            // Ör. bir kullanıcının adı başka bir öğrencinin numarasıyla aynı ve şifreleri de aynı:
            // hangisinin kastedildiği bilinemez, rastgele birinin hesabı açılmamalı.
            throw new AuthenticationException(AMBIGUOUS_IDENTIFIER);
        }

        long userId = matches.get(0).userId();
        User user = userDao.findById(userId)
                .orElseThrow(() -> new DataAccessException(
                        "Kullanıcı kaydı okunamadı.", new IllegalStateException("id=" + userId)));
        sessionManager.login(user);
        return user;
    }

    public void logout() {
        sessionManager.logout();
    }
}
