package tr.edu.klu.yurt.exception;

/** Giriş bilgileri (kullanıcı adı / e-posta / öğrenci no + şifre) doğrulanamadığında fırlatılır. */
public class AuthenticationException extends AppException {

    public AuthenticationException(String message) {
        super(message);
    }
}
