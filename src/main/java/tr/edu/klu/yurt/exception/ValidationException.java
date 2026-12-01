package tr.edu.klu.yurt.exception;

/** Kullanıcının girdiği verinin eksik veya hatalı olduğunu bildirir (ör. boş alan, hatalı tarih). */
public class ValidationException extends AppException {

    public ValidationException(String message) {
        super(message);
    }
}
