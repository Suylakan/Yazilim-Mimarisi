package tr.edu.klu.yurt.ui.student;

import javafx.scene.Node;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.session.SessionManager;
import tr.edu.klu.yurt.ui.common.Icons;
import tr.edu.klu.yurt.ui.common.Views;
import tr.edu.klu.yurt.ui.factory.HomePage;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Somut ürün: öğrencinin ana sayfası. */
public class StudentHomePage implements HomePage {

    private final Student fallbackStudent;

    public StudentHomePage(Student student) {
        this.fallbackStudent = Objects.requireNonNull(student, "student");
    }

    @Override
    public Node createView() {
        Student current = SessionManager.getInstance().getCurrentUser()
                .filter(Student.class::isInstance)
                .map(Student.class::cast)
                .orElse(fallbackStudent);

        Map<String, String> info = new LinkedHashMap<>();
        info.put("Ad Soyad", current.getFullName());
        info.put("Öğrenci No", current.getStudentNo());
        info.put("Kullanıcı Adı", current.getUsername());
        info.put("E-posta", current.getEmail());
        info.put("Telefon", current.getPhone());
        info.put("Adres", current.getAddress());
        return Views.homePage("Hoş geldin, " + current.getFirstName() + "!",
                "Öğrenci paneli · Profil, oda/oda arkadaşı ve izin talebi işlemlerini soldaki menüden yönetebilirsin.",
                Icons.PROFILE,
                Views.sectionTitle("Hesap bilgilerim"),
                Views.infoGrid(info));
    }
}
