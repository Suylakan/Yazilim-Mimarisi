package tr.edu.klu.yurt.model;

import java.util.Objects;

/**
 * Sisteme giriş yapabilen tüm kullanıcıların ortak atası (abstract class).
 *
 * <p>Öğrenci ve personelin ortak özellikleri (kimlik, kullanıcı adı, e-posta, ad-soyad, telefon)
 * ve ortak davranışları ({@link #getFullName()}, {@link #getDisplayName()}) burada tanımlanır.
 * Her alt sınıf kendi rolünü {@link #getRole()} ile bildirir; oturum yönetimi ve rol bazlı
 * yetkilendirme bu bilgiye dayanır. Doğrudan {@code new User(...)} ile nesne oluşturulamaz:
 * her kullanıcı mutlaka bir {@link Student} ya da {@link Staff}'tır.
 *
 * <p>Şifre bilgisi (hash/tuz) bilerek bu sınıfta tutulmaz; arayüze taşınan nesnelerde gizli
 * bilgi bulunmaz. Şifre doğrulaması yalnızca giriş servisinde yapılır.
 */
public abstract class User {

    private final long id;
    private final String username;
    private final String email;
    private final String firstName;
    private final String lastName;
    private final String phone;

    protected User(long id, String username, String email, String firstName, String lastName, String phone) {
        this.id = id;
        this.username = Objects.requireNonNull(username, "username");
        this.email = Objects.requireNonNull(email, "email");
        this.firstName = Objects.requireNonNull(firstName, "firstName");
        this.lastName = Objects.requireNonNull(lastName, "lastName");
        this.phone = phone;
    }

    /** Kullanıcının rolü; her alt sınıf kendisi belirler. */
    public abstract Role getRole();

    public String getFullName() {
        return firstName + " " + lastName;
    }

    /** Üst çubukta gösterilen metin, ör. "Ayşe Yılmaz (Personel)". */
    public String getDisplayName() {
        return getFullName() + " (" + getRole().getDisplayName() + ")";
    }

    /** Veritabanı kimliği; henüz kaydedilmemiş nesnelerde 0'dır. */
    public long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    /** Telefon numarası; girilmemişse {@code null}. */
    public String getPhone() {
        return phone;
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{id=" + id + ", username='" + username + "'}";
    }
}
