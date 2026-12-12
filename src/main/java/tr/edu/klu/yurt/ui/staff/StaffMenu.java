package tr.edu.klu.yurt.ui.staff;

import tr.edu.klu.yurt.ui.common.Views;
import tr.edu.klu.yurt.ui.factory.NavigationItem;
import tr.edu.klu.yurt.ui.factory.RoleMenu;

import java.util.List;

/** Somut ürün: personelin sol menüsü. Yer tutucular ilgili fazlarda gerçek ekranlarla değişecek. */
public class StaffMenu implements RoleMenu {

    @Override
    public List<NavigationItem> getItems() {
        return List.of(
                new NavigationItem("Öğrenciler", () -> new StudentsView().createView()),
                new NavigationItem("Odalar", () -> new RoomsView().createView()),
                new NavigationItem("Yerleştirme", () -> new PlacementsView().createView()),
                new NavigationItem("İzin Talepleri", () -> Views.placeholder("İzin Talepleri",
                        "Bekleyen izin taleplerini onaylama/reddetme ekranı Aşama 5'te eklenecek.")),
                new NavigationItem("İzinli Öğrenciler", () -> Views.placeholder("İzinli Öğrenciler",
                        "Tarih aralığına göre izinli öğrenci listesi Aşama 5'te eklenecek.")));
    }
}
