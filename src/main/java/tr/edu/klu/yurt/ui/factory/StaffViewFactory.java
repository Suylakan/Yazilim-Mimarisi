package tr.edu.klu.yurt.ui.factory;

import tr.edu.klu.yurt.model.Staff;
import tr.edu.klu.yurt.model.User;
import tr.edu.klu.yurt.ui.staff.StaffHomePage;
import tr.edu.klu.yurt.ui.staff.StaffMenu;

/** Somut fabrika: personel rolünün ekran ailesi. */
public class StaffViewFactory implements RoleViewFactory {

    @Override
    public HomePage createHomePage(User user) {
        return new StaffHomePage(requireStaff(user));
    }

    @Override
    public RoleMenu createMenu(User user) {
        requireStaff(user);
        return new StaffMenu();
    }

    private static Staff requireStaff(User user) {
        if (user instanceof Staff staff) {
            return staff;
        }
        throw new IllegalArgumentException("Personel ekranları yalnızca personel kullanıcılar için üretilebilir.");
    }
}
