package tr.edu.klu.yurt.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.config.TestDatabase;
import tr.edu.klu.yurt.exception.DataAccessException;
import tr.edu.klu.yurt.model.Role;
import tr.edu.klu.yurt.model.Staff;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.security.HashedPassword;
import tr.edu.klu.yurt.security.PasswordHasher;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserDaoTest {

    @TempDir
    Path tempDir;

    private TestDatabase database;
    private UserDao userDao;

    @BeforeEach
    void setUp() {
        database = TestDatabase.create(tempDir);
        userDao = new UserDao(database);
        new DemoDataSeeder(database).seedIfEmpty();
    }

    @Test
    void findAllReturnsConcreteTypesSortedByLastName() {
        List<User> users = userDao.findAll();

        assertEquals(5, users.size());
        assertEquals(1, users.stream().filter(u -> u instanceof Staff).count());
        assertEquals(4, users.stream().filter(u -> u instanceof Student).count());
        // Soyada göre sıralı: Demir, Kaya, Yılmaz, Çelik, Şahin (SQLite ikili sıralama)
        assertEquals("Demir", users.get(0).getLastName());
    }

    @Test
    void findByIdMapsRoleSpecificColumns() {
        long id = userDao.findCredentialsByLoginIdentifier("ogrenci3").get(0).userId();

        Student student = assertInstanceOf(Student.class, userDao.findById(id).orElseThrow());
        assertEquals("2024010003", student.getStudentNo());
        assertEquals("Zeynep Çelik", student.getFullName());
        assertEquals(Role.STUDENT, student.getRole());
    }

    @Test
    void findsCredentialsByUsernameEmailOrStudentNumber() {
        long byUsername = userDao.findCredentialsByLoginIdentifier("ogrenci1").get(0).userId();

        assertEquals(byUsername, userDao.findCredentialsByLoginIdentifier("OGRENCI1@ORNEK.EDU.TR").get(0).userId());
        assertEquals(byUsername, userDao.findCredentialsByLoginIdentifier("2024010001").get(0).userId());
        assertTrue(userDao.findCredentialsByLoginIdentifier("olmayan-kullanici").isEmpty());
    }

    @Test
    void rollsBackUserRowWhenStudentInsertFails() {
        long before = userDao.count();
        HashedPassword password = new PasswordHasher().hash("Sifre123");
        Student duplicateStudentNo = new Student(0, "yeni", "yeni@ornek.edu.tr", "Yeni", "Öğrenci", null,
                "2024010001", null);

        assertThrows(DataAccessException.class, () -> database.inTransaction(connection ->
                userDao.insertStudent(connection, duplicateStudentNo, password)));

        assertEquals(before, userDao.count(), "users satırı geri alınmalı");
        assertTrue(userDao.findCredentialsByLoginIdentifier("yeni").isEmpty());
    }

    @Test
    void deletingUserCascadesToStudentRow() {
        long id = userDao.findCredentialsByLoginIdentifier("ogrenci4").get(0).userId();

        assertTrue(userDao.deleteById(id));

        assertFalse(userDao.findById(id).isPresent());
        assertTrue(userDao.findCredentialsByLoginIdentifier("2024010004").isEmpty(), "students satırı da silinmeli");
        assertFalse(userDao.deleteById(id), "olmayan kayıt silinemez");
    }
}
