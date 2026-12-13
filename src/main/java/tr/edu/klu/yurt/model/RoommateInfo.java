package tr.edu.klu.yurt.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Bir öğrencinin kendi odasındaki oda arkadaşına ait <b>izin verilen temel bilgiler</b>
 * (PRJ-2 A.3, A.4, C.2).
 *
 * <p><b>Gizlilik ve güvenlik kuralı:</b> Kullanıcı adı, e-posta ve öğrenci numarası sisteme
 * giriş kimliği olarak kullanılabildiği için; telefon ve adres ise kişisel iletişim verisi
 * olduğu için bu kayıtta bilinçli olarak yer almaz. Yalnızca ad-soyad ve odaya yerleşim tarihi
 * taşınır.
 *
 * @param firstName   oda arkadaşının adı
 * @param lastName    oda arkadaşının soyadı
 * @param placedSince bu odaya yerleşim başlangıç tarihi
 */
public record RoommateInfo(
        String firstName,
        String lastName,
        LocalDate placedSince
) {

    public RoommateInfo {
        Objects.requireNonNull(firstName, "firstName");
        Objects.requireNonNull(lastName, "lastName");
        Objects.requireNonNull(placedSince, "placedSince");
    }

    /** Oda arkadaşının ad ve soyadını birlikte döndürür. */
    public String fullName() {
        return firstName + " " + lastName;
    }
}
