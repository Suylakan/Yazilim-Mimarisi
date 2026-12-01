package tr.edu.klu.yurt.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.klu.yurt.dao.UserDao;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DemoDataSeederTest {

    @TempDir
    Path tempDir;

    @Test
    void seedsDemoUsersOnlyWhenUserTableIsEmpty() {
        TestDatabase database = TestDatabase.create(tempDir);
        DemoDataSeeder seeder = new DemoDataSeeder(database);
        UserDao userDao = new UserDao(database);

        assertEquals(5, seeder.seedIfEmpty());
        assertEquals(5, userDao.count());

        assertEquals(0, seeder.seedIfEmpty(), "ikinci açılışta tekrar eklenmemeli");
        assertEquals(5, userDao.count());
    }
}
