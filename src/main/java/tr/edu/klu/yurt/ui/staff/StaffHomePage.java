package tr.edu.klu.yurt.ui.staff;

import javafx.scene.Node;
import tr.edu.klu.yurt.model.Staff;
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
        return Views.page("Hoş geldiniz, " + staff.getFullName(), "Personel paneli",
                Views.infoGrid(info),
                Views.note("Öğrenci, oda, yerleştirme ve izin işlemleri soldaki menüden yönetilir."));
    }
}
