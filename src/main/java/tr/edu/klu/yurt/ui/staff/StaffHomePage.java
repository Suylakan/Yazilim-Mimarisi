package tr.edu.klu.yurt.ui.staff;

import javafx.scene.Node;
import tr.edu.klu.yurt.model.Staff;
import tr.edu.klu.yurt.ui.common.Icons;
import tr.edu.klu.yurt.ui.common.Views;
import tr.edu.klu.yurt.ui.factory.HomePage;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Somut ürün: personelin ana sayfası. */
public class StaffHomePage implements HomePage {

    private final Staff staff;

    public StaffHomePage(Staff staff) {
        this.staff = Objects.requireNonNull(staff, "staff");
    }

    @Override
    public Node createView() {
        Map<String, String> info = new LinkedHashMap<>();
        info.put("Ad Soyad", staff.getFullName());
        info.put("Unvan", staff.getTitle());
        info.put("Kullanıcı Adı", staff.getUsername());
        info.put("E-posta", staff.getEmail());
        info.put("Telefon", staff.getPhone());
        return Views.homePage("Hoş geldiniz, " + staff.getFullName(),
                "Personel paneli · Öğrenci, oda, yerleştirme ve izin işlemlerini soldaki menüden yönetebilirsiniz.",
                Icons.BUILDING,
                Views.sectionTitle("Hesap bilgileri"),
                Views.infoGrid(info));
    }
}
