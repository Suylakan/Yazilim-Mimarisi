package tr.edu.klu.yurt.ui.student;

import tr.edu.klu.yurt.model.LeaveRequest;
import tr.edu.klu.yurt.service.LeaveRequestService;
import tr.edu.klu.yurt.ui.common.LeaveCountBadge;
import tr.edu.klu.yurt.ui.common.Views;
import tr.edu.klu.yurt.ui.factory.NavigationItem;
import tr.edu.klu.yurt.ui.factory.RoleMenu;

import java.util.List;

/** Somut ürün: öğrencinin sol menüsü. Yer tutucular ilgili fazlarda gerçek ekranlarla değişecek. */
public class StudentMenu implements RoleMenu {

    @Override
    public List<NavigationItem> getItems() {
        LeaveRequestService leaveRequests = new LeaveRequestService();
        // Öğrencinin beklemedeki taleplerinin sayısı: talep oluşturma/iptal olaylarıyla güncellenir (Observer).
        LeaveCountBadge myPendingBadge = new LeaveCountBadge(leaveRequests.getEventPublisher(),
                () -> leaveRequests.listMyRequests().stream().filter(LeaveRequest::isPending).count());
        return List.of(
                new NavigationItem("Profilim", () -> Views.placeholder("Profilim",
                        "Profil bilgilerini görüntüleme ve güncelleme ekranı Faz 6'da eklenecek.")),
                new NavigationItem("Odam", () -> Views.placeholder("Odam",
                        "Oda ve oda arkadaşı bilgileri ekranı Faz 6'da eklenecek.")),
                new NavigationItem("İzin Taleplerim", () -> new MyLeaveRequestsView().createView(), myPendingBadge));
    }
}
