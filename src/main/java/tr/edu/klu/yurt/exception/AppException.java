package tr.edu.klu.yurt.exception;

/**
 * Kullanıcıya gösterilebilecek Türkçe bir mesaj taşıyan uygulama hatalarının ortak atası.
 * Arayüz katmanı bu türü yakalayıp {@link #getMessage()} değerini ekranda gösterir.
 */
public abstract class AppException extends RuntimeException {

    protected AppException(String message) {
        super(message);
    }

    protected AppException(String message, Throwable cause) {
        super(message, cause);
    }
}
