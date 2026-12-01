package tr.edu.klu.yurt.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.config.TestDatabase;
import tr.edu.klu.yurt.dao.UserDao;
import tr.edu.klu.yurt.exception.AccessDeniedException;
import tr.edu.klu.yurt.exception.AuthenticationException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.Role;
import tr.edu.klu.yurt.model.Staff;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.security.PasswordHasher;
import tr.edu.klu.yurt.session.SessionManager;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STAFF_PASSWORD;
import static tr.edu.klu.yurt.config.DemoDataSeeder.DEMO_STUDENT_PASSWORD;

class AuthServiceTest {

    @TempDir
    static Path tempDir;

    private static TestDatabase database;
    private static AuthService authService;
    private final SessionManager session = SessionManager.getInstance();

    @BeforeAll
    static void setUpDatabase() {
        database = TestDatabase.create(tempDir);
        new DemoDataSeeder(database).seedIfEmpty();
        authService = new AuthService(new UserDao(database), new PasswordHasher(), SessionManager.getInstance());
    }

    @BeforeEach
    @AfterEach
    void clearSession() {
        session.logout();
    }

    @Test
    void studentCanLogInWithUsernameEmailOrStudentNumber() {
        for (String identifier : new String[]{"ogrenci1", "Ogrenci1@Ornek.edu.tr", "2024010001", "  ogrenci1  "}) {
            User user = authService.login(identifier, DEMO_STUDENT_PASSWORD);

            Student student = assertInstanceOf(Student.class, user, identifier);
            assertEquals("2024010001", student.getStudentNo());
            assertSame(user, session.getCurrentUser().orElseThrow());
            session.logout();
        }
    }

    @Test
    void staffCanLogIn() {
        User user = authService.login("personel", DEMO_STAFF_PASSWORD);

        assertInstanceOf(Staff.class, user);
        assertEquals(Role.STAFF, session.requireUser().getRole());
    }

    @Test
    void wrongPasswordOrUnknownUserIsRejectedWithoutOpeningSession() {
        AuthenticationException wrongPassword = assertThrows(AuthenticationException.class,
                () -> authService.login("ogrenci1", "yanlis"));
        AuthenticationException unknownUser = assertThrows(AuthenticationException.class,
                () -> authService.login("yok", DEMO_STUDENT_PASSWORD));

        // Aynı mesaj: hangi bilginin yanlış olduğu saldırgana söylenmez.
        assertEquals(wrongPassword.getMessage(), unknownUser.getMessage());
        assertFalse(session.isLoggedIn());
    }

    @Test
    void ambiguousIdentifierDoesNotOpenAnyAccount() {
        PasswordHasher hasher = new PasswordHasher();
        UserDao userDao = new UserDao(database);
        // Personelin kullanıcı adı başka bir öğrencinin numarasıyla aynı ve ikisinin şifresi de aynı.
        database.inTransaction(connection -> {
            userDao.insertStaff(connection, new Staff(0, "2024019999", "cakisma1@ornek.edu.tr", "Can", "Ak",
                    null, null), hasher.hash("Ortak123"));
            userDao.insertStudent(connection, new Student(0, "cakisma2", "cakisma2@ornek.edu.tr", "Cem", "Ak",
                    null, "2024019999", null), hasher.hash("Ortak123"));
            return null;
        });

        AuthenticationException e = assertThrows(AuthenticationException.class,
                () -> authService.login("2024019999", "Ortak123"));
        assertEquals(AuthService.AMBIGUOUS_IDENTIFIER, e.getMessage());
        assertFalse(session.isLoggedIn());

        // E-posta benzersiz olduğu için onunla giriş belirsiz değildir.
        assertInstanceOf(Student.class, authService.login("cakisma2@ornek.edu.tr", "Ortak123"));
    }

    @Test
    void blankFieldsAreValidationErrors() {
        assertThrows(ValidationException.class, () -> authService.login("  ", DEMO_STUDENT_PASSWORD));
        assertThrows(ValidationException.class, () -> authService.login(null, DEMO_STUDENT_PASSWORD));
        assertThrows(ValidationException.class, () -> authService.login("ogrenci1", ""));
        assertFalse(session.isLoggedIn());
    }

    @Test
    void logoutClearsSession() {
        authService.login("personel", DEMO_STAFF_PASSWORD);
        assertTrue(session.isLoggedIn());

        authService.logout();

        assertFalse(session.isLoggedIn());
        assertThrows(AccessDeniedException.class, session::requireUser);
    }

    @Test
    void requireRoleEnforcesRoleBasedAccess() {
        authService.login("ogrenci2", DEMO_STUDENT_PASSWORD);

        assertEquals("ogrenci2", session.requireRole(Role.STUDENT).getUsername());
        assertThrows(AccessDeniedException.class, () -> session.requireRole(Role.STAFF));
    }
}
