package tr.edu.klu.yurt.ui.factory;

import org.junit.jupiter.api.Test;
import tr.edu.klu.yurt.model.Role;
import tr.edu.klu.yurt.model.Staff;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.ui.staff.StaffHomePage;
import tr.edu.klu.yurt.ui.staff.StaffMenu;
import tr.edu.klu.yurt.ui.student.StudentHomePage;
import tr.edu.klu.yurt.ui.student.StudentMenu;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Abstract Factory: her rol için tutarlı bir ürün ailesi üretildiğini doğrular (JavaFX gerekmez). */
class RoleViewFactoryTest {

    private static final Student STUDENT = new Student(1, "ogrenci1", "ogrenci1@ornek.edu.tr", "Ahmet", "Kaya",
            null, "2024010001", null);
    private static final Staff STAFF = new Staff(2, "personel", "personel@ornek.edu.tr", "Ayşe", "Yılmaz",
            null, "Yurt Müdürü");

    @Test
    void studentFactoryProducesStudentFamily() {
        RoleViewFactory factory = RoleViewFactories.forRole(Role.STUDENT);

        assertInstanceOf(StudentViewFactory.class, factory);
        assertInstanceOf(StudentHomePage.class, factory.createHomePage(STUDENT));
        assertInstanceOf(StudentMenu.class, factory.createMenu(STUDENT));
    }

    @Test
    void staffFactoryProducesStaffFamily() {
        RoleViewFactory factory = RoleViewFactories.forRole(Role.STAFF);

        assertInstanceOf(StaffViewFactory.class, factory);
        assertInstanceOf(StaffHomePage.class, factory.createHomePage(STAFF));
        assertInstanceOf(StaffMenu.class, factory.createMenu(STAFF));
    }

    @Test
    void factoriesRefuseUsersOfAnotherRole() {
        assertThrows(IllegalArgumentException.class, () -> new StudentViewFactory().createHomePage(STAFF));
        assertThrows(IllegalArgumentException.class, () -> new StudentViewFactory().createMenu(STAFF));
        assertThrows(IllegalArgumentException.class, () -> new StaffViewFactory().createHomePage(STUDENT));
        assertThrows(IllegalArgumentException.class, () -> new StaffViewFactory().createMenu(STUDENT));
    }

    @Test
    void unknownRoleHasNoFactory() {
        assertThrows(IllegalArgumentException.class, () -> RoleViewFactories.forRole(null));
    }
}
