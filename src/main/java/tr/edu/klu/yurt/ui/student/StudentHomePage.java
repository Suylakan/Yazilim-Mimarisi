package tr.edu.klu.yurt.ui.student;

import javafx.scene.Node;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.ui.common.Views;
import tr.edu.klu.yurt.ui.factory.HomePage;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Somut ürün: öğrencinin ana sayfası. */
public class StudentHomePage implements HomePage {

    private final Student student;

    public StudentHomePage(Student student) {
        this.student = Objects.requireNonNull(student, "student");
    }

    @Override
    public Node createView() {
        Map<String, String> info = new LinkedHashMap<>();
        info.put("Ad Soyad", student.getFullName());
        info.put("Öğrenci No", student.getStudentNo());
        info.put("Kullanıcı Adı", student.getUsername());
        info.put("E-posta", student.getEmail());
        info.put("Telefon", student.getPhone());
        return Views.page("Hoş geldin, " + student.getFirstName() + "!", "Öğrenci paneli",
                Views.infoGrid(info),
                Views.note("Oda ve izin bilgilerin sonraki adımlarda bu sayfaya eklenecek."));
    }
}
