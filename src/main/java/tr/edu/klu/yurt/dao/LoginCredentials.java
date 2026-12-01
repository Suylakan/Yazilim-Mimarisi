package tr.edu.klu.yurt.dao;

/** Giriş denemesinde şifre doğrulaması için okunan kayıt. Arayüz katmanına taşınmaz. */
public record LoginCredentials(long userId, String passwordHash, String salt) {
}
