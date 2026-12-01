package tr.edu.klu.yurt.factory;

import tr.edu.klu.yurt.model.Role;

/**
 * Veritabanından okunan, henüz türü belirlenmemiş ham kullanıcı verisi.
 * Role özgü alanlar (öğrenci no, adres, unvan) ilgili rol değilse {@code null}'dır.
 */
public record UserData(
        long id,
        Role role,
        String username,
        String email,
        String firstName,
        String lastName,
        String phone,
        String studentNo,
        String address,
        String title) {
}
