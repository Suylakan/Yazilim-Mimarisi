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
                new NavigationItem("Öğrenciler", () -> Views.placeholder("Öğrenciler",
                        "Öğrenci kaydı, listeleme ve arama ekranı Faz 3'te eklenecek.")),
                new NavigationItem("Odalar", () -> Views.placeholder("Odalar",
                        "Oda oluşturma, güncelleme ve arama ekranı Faz 3'te eklenecek.")),
                new NavigationItem("Yerleştirme", () -> Views.placeholder("Yerleştirme",
                        "Öğrenci yerleştirme ve oda değişikliği ekranı Faz 4'te eklenecek.")),
                new NavigationItem("İzin Talepleri", () -> Views.placeholder("İzin Talepleri",
                        "Bekleyen izin taleplerini onaylama/reddetme ekranı Faz 5'te eklenecek.")),
                new NavigationItem("İzinli Öğrenciler", () -> Views.placeholder("İzinli Öğrenciler",
                        "Tarih aralığına göre izinli öğrenci listesi Faz 5'te eklenecek.")));
    }
}
