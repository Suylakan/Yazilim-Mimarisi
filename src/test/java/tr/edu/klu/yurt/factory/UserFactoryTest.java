package tr.edu.klu.yurt.factory;

import org.junit.jupiter.api.Test;
import tr.edu.klu.yurt.model.Role;
import tr.edu.klu.yurt.model.Staff;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.User;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UserFactoryTest {

    @Test
    void createsStudentForStudentRole() {
        User user = UserFactory.create(new UserData(7, Role.STUDENT, "ogr", "ogr@ornek.edu.tr", "Ali", "Veli",
                "0555", "2024001", "Kırklareli", null));

        Student student = assertInstanceOf(Student.class, user);
        assertEquals(Role.STUDENT, student.getRole());
        assertEquals("2024001", student.getStudentNo());
        assertEquals("Kırklareli", student.getAddress());
        assertEquals("Ali Veli (Öğrenci)", student.getDisplayName());
    }

    @Test
    void createsStaffForStaffRole() {
        User user = UserFactory.create(new UserData(3, Role.STAFF, "per", "per@ornek.edu.tr", "Ayşe", "Yılmaz",
                null, null, null, "Yurt Müdürü"));

        Staff staff = assertInstanceOf(Staff.class, user);
        assertEquals(Role.STAFF, staff.getRole());
        assertEquals("Yurt Müdürü", staff.getTitle());
    }

    @Test
    void rejectsStudentWithoutStudentNumber() {
        assertThrows(IllegalArgumentException.class, () -> UserFactory.create(new UserData(1, Role.STUDENT,
                "ogr", "ogr@ornek.edu.tr", "Ali", "Veli", null, null, null, null)));
    }

    @Test
    void rejectsMissingRole() {
        assertThrows(IllegalArgumentException.class, () -> UserFactory.create(new UserData(1, null,
                "x", "x@ornek.edu.tr", "Ali", "Veli", null, null, null, null)));
    }
}
