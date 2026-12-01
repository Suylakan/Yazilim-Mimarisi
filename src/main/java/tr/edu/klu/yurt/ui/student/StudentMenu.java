package tr.edu.klu.yurt.ui.student;

import tr.edu.klu.yurt.ui.common.Views;
import tr.edu.klu.yurt.ui.factory.NavigationItem;
import tr.edu.klu.yurt.ui.factory.RoleMenu;

import java.util.List;

/** Somut ürün: öğrencinin sol menüsü. Yer tutucular ilgili fazlarda gerçek ekranlarla değişecek. */
public class StudentMenu implements RoleMenu {

    @Override
    public List<NavigationItem> getItems() {
        return List.of(
                new NavigationItem("Profilim", () -> Views.placeholder("Profilim",
                        "Profil bilgilerini görüntüleme ve güncelleme ekranı Faz 6'da eklenecek.")),
                new NavigationItem("Odam", () -> Views.placeholder("Odam",
                        "Oda ve oda arkadaşı bilgileri ekranı Faz 6'da eklenecek.")),
                new NavigationItem("İzin Taleplerim", () -> Views.placeholder("İzin Taleplerim",
                        "İzin talebi oluşturma ve takip ekranı Faz 5'te eklenecek.")));
    }
}
