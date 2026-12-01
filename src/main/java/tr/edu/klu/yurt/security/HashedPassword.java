package tr.edu.klu.yurt.security;

/** Veritabanında saklanan şifre özeti ve tuzu (ikisi de Base64). */
public record HashedPassword(String hash, String salt) {
}
