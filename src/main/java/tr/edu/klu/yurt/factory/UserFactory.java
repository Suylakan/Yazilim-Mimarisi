package tr.edu.klu.yurt.factory;

import tr.edu.klu.yurt.model.Role;
import tr.edu.klu.yurt.model.Staff;
import tr.edu.klu.yurt.model.Student;
import tr.edu.klu.yurt.model.User;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Ham kullanıcı verisinden doğru türde kullanıcı nesnesi üreten <b>Factory</b>
 * (parametreli fabrika metodu: parametre roldür).
 *
 * <p><b>Problem:</b> Veritabanındaki bir {@code users} satırı öğrenciye de personele de ait olabilir.
 * "Bu satır hangi sınıfın nesnesi olmalı?" kararı nesneye ihtiyaç duyulan her yerde ayrı ayrı
 * ({@code if (rol == ...) new Student(...) else new Staff(...)}) verilseydi karar koda dağılır;
 * bir yerde yanlış verildiğinde örneğin bir öğrenci personel nesnesi olarak yüklenebilirdi.
 *
 * <p><b>Çözüm:</b> Rol → somut sınıf kararı yalnızca bu sınıfta verilir. Veri erişim katmanı
 * ({@code UserDao.mapRow}) okuduğu satırı bu fabrikaya verir; sonucu kullanan istemciler
 * ({@code AuthService}, {@code SessionManager}, arayüz) yalnızca soyut {@link User} türünü bilir
 * ve rol için if/switch içermez. Rol → üretici eşlemesi bir {@link EnumMap} içinde tutulur.
 *
 * <p><b>Sınırı:</b> Yeni bir rol (ör. Yönetici) eklenirse {@code Role}, bu sınıftaki kayıt,
 * veri erişim katmanı ve şema değişir; ancak soyut {@code User} ile çalışan istemciler değişmez.
 */
public final class UserFactory {

    private static final Map<Role, Function<UserData, User>> CREATORS;

    static {
        Map<Role, Function<UserData, User>> creators = new EnumMap<>(Role.class);
        creators.put(Role.STUDENT, UserFactory::createStudent);
        creators.put(Role.STAFF, UserFactory::createStaff);
        CREATORS = Collections.unmodifiableMap(creators);
    }

    private UserFactory() {
    }

    /**
     * Verinin rolüne uygun kullanıcı nesnesini üretir.
     *
     * @throws IllegalArgumentException rol tanımsızsa veya role özgü zorunlu alan eksikse
     */
    public static User create(UserData data) {
        Objects.requireNonNull(data, "data");
        Function<UserData, User> creator = CREATORS.get(data.role());
        if (creator == null) {
            throw new IllegalArgumentException("Tanımsız kullanıcı rolü: " + data.role());
        }
        return creator.apply(data);
    }

    private static Student createStudent(UserData d) {
        if (d.studentNo() == null) {
            throw new IllegalArgumentException("Öğrenci kaydında öğrenci numarası eksik (kullanıcı id=" + d.id() + ").");
        }
        return new Student(d.id(), d.username(), d.email(), d.firstName(), d.lastName(), d.phone(),
                d.studentNo(), d.address());
    }

    private static Staff createStaff(UserData d) {
        return new Staff(d.id(), d.username(), d.email(), d.firstName(), d.lastName(), d.phone(), d.title());
    }
}
