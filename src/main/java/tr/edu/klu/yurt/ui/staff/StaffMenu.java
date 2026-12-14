package tr.edu.klu.yurt.ui.staff;

import tr.edu.klu.yurt.service.LeaveRequestService;
import tr.edu.klu.yurt.ui.common.LeaveCountBadge;
import tr.edu.klu.yurt.ui.factory.NavigationItem;
import tr.edu.klu.yurt.ui.factory.RoleMenu;

import java.util.List;

/** Somut ürün: personelin sol menüsü. */
public class StaffMenu implements RoleMenu {

    @Override
    public List<NavigationItem> getItems() {
        LeaveRequestService leaveRequests = new LeaveRequestService();
        // Bekleyen talep sayacı: herhangi bir ekranda izin talebi değişince Observer ile güncellenir.
        LeaveCountBadge pendingBadge = new LeaveCountBadge(
                leaveRequests.getEventPublisher(), leaveRequests::countPendingRequests);
        return List.of(
                new NavigationItem("Öğrenciler", () -> new StudentsView().createView()),
                new NavigationItem("Odalar", () -> new RoomsView().createView()),
                new NavigationItem("Yerleştirme", () -> new PlacementsView().createView()),
                new NavigationItem("İzin Talepleri", () -> new LeaveRequestsView().createView(), pendingBadge),
                new NavigationItem("İzinli Öğrenciler", () -> new OnLeaveStudentsView().createView()));
    }
}
