package tr.edu.klu.yurt.ui.student;

import tr.edu.klu.yurt.ui.factory.NavigationItem;
import tr.edu.klu.yurt.ui.factory.RoleMenu;

import java.util.List;

/** Somut ürün: öğrencinin sol menüsü. */
public class StudentMenu implements RoleMenu {

    @Override
    public List<NavigationItem> getItems() {
        return List.of(
                new NavigationItem("Profilim", () -> new StudentProfileView().createView()),
                new NavigationItem("Odam", () -> new MyRoomView().createView()),
                new NavigationItem("İzin Taleplerim", () -> new MyLeaveRequestsView().createView()));
    }
}
