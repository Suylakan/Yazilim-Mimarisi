package tr.edu.klu.yurt.ui.staff;

import tr.edu.klu.yurt.ui.factory.NavigationItem;
import tr.edu.klu.yurt.ui.factory.RoleMenu;

import java.util.List;

/** Somut ürün: personelin sol menüsü. */
public class StaffMenu implements RoleMenu {

    @Override
    public List<NavigationItem> getItems() {
        return List.of(
                new NavigationItem("Öğrenciler", () -> new StudentsView().createView()),
                new NavigationItem("Odalar", () -> new RoomsView().createView()),
                new NavigationItem("Yerleştirme", () -> new PlacementsView().createView()),
                new NavigationItem("İzin Talepleri", () -> new LeaveRequestsView().createView()),
                new NavigationItem("İzinli Öğrenciler", () -> new OnLeaveStudentsView().createView()));
    }
}
