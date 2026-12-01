package tr.edu.klu.yurt.ui.factory;

import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.ui.student.StudentHomePage;
import tr.edu.klu.yurt.ui.student.StudentMenu;

/** Somut fabrika: öğrenci rolünün ekran ailesi. */
public class StudentViewFactory implements RoleViewFactory {

    @Override
    public HomePage createHomePage(User user) {
        return new StudentHomePage(requireStudent(user));
    }

    @Override
    public RoleMenu createMenu(User user) {
        requireStudent(user);
        return new StudentMenu();
    }

    private static Student requireStudent(User user) {
        if (user instanceof Student student) {
            return student;
        }
        throw new IllegalArgumentException("Öğrenci ekranları yalnızca öğrenci kullanıcılar için üretilebilir.");
    }
}
