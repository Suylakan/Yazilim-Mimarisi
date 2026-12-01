package tr.edu.klu.yurt.session;

import tr.edu.klu.yurt.exception.AccessDeniedException;
import tr.edu.klu.yurt.model.Role;
import tr.edu.klu.yurt.model.User;

import java.util.Objects;
import java.util.Optional;

/**
 * Oturum açmış kullanıcıyı tutan <b>Singleton</b>.
 *
 * <p><b>Neden Singleton?</b> Uygulamada aynı anda yalnızca bir oturum vardır ve her ekran /
 * servis "şu an kim giriş yaptı, rolü ne?" sorusuna aynı cevabı almalıdır. Oturum bilgisi
 * ekrandan ekrana parametre olarak taşınsaydı bir yerde unutulabilir veya farklı ekranlar
 * farklı kullanıcı bilgisi tutabilirdi.
 *
 * <p>Rol bazlı yetkilendirme {@link #requireRole(Role)} ile servis katmanında da yapılır;
 * menüde bir ekranın gizlenmesi tek başına yeterli sayılmaz.
 */
public final class SessionManager {

    private static SessionManager instance;

    private User currentUser;

    private SessionManager() {
    }

    public static synchronized SessionManager getInstance() {
        if (instance == null) {
            instance = new SessionManager();
        }
        return instance;
    }

    public synchronized void login(User user) {
        this.currentUser = Objects.requireNonNull(user, "user");
    }

    public synchronized void logout() {
        this.currentUser = null;
    }

    public synchronized boolean isLoggedIn() {
        return currentUser != null;
    }

    public synchronized Optional<User> getCurrentUser() {
        return Optional.ofNullable(currentUser);
    }

    /** Oturumdaki kullanıcıyı döndürür; oturum yoksa {@link AccessDeniedException} fırlatır. */
    public synchronized User requireUser() {
        if (currentUser == null) {
            throw new AccessDeniedException("Bu işlem için önce giriş yapmalısınız.");
        }
        return currentUser;
    }

    /** Oturumdaki kullanıcının verilen role sahip olmasını şart koşar. */
    public synchronized User requireRole(Role role) {
        User user = requireUser();
        if (user.getRole() != role) {
            throw new AccessDeniedException("Bu işlem yalnızca " + role.getDisplayName() + " rolüne açıktır.");
        }
        return user;
    }
}
