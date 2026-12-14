package tr.edu.klu.yurt.ui.student;

import tr.edu.klu.yurt.model.LeaveRequest;
import tr.edu.klu.yurt.service.LeaveRequestService;
import tr.edu.klu.yurt.ui.common.Icons;
import tr.edu.klu.yurt.ui.common.LeaveCountBadge;
import tr.edu.klu.yurt.ui.factory.NavigationItem;
import tr.edu.klu.yurt.ui.factory.RoleMenu;

import java.util.List;

/** Somut ürün: öğrencinin sol menüsü. */
public class StudentMenu implements RoleMenu {

    @Override
    public List<NavigationItem> getItems() {
        LeaveRequestService leaveRequests = new LeaveRequestService();
        // Öğrencinin beklemedeki taleplerinin sayısı: talep oluşturma/iptal olaylarıyla güncellenir (Observer).
        LeaveCountBadge myPendingBadge = new LeaveCountBadge(leaveRequests.getEventPublisher(),
                () -> leaveRequests.listMyRequests().stream().filter(LeaveRequest::isPending).count());
        return List.of(
                new NavigationItem("Profilim", () -> new StudentProfileView().createView()).withIcon(Icons.PROFILE),
                new NavigationItem("Odam", () -> new MyRoomView().createView()).withIcon(Icons.MY_ROOM),
                new NavigationItem("İzin Taleplerim", () -> new MyLeaveRequestsView().createView(), myPendingBadge)
                        .withIcon(Icons.LEAVE_REQUESTS));
    }
}
