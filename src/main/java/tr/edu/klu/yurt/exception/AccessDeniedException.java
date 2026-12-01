package tr.edu.klu.yurt.exception;

/** Oturum açmamış ya da yetkisi olmayan bir kullanıcı korumalı bir işlem yapmaya çalıştığında fırlatılır. */
public class AccessDeniedException extends AppException {

    public AccessDeniedException(String message) {
        super(message);
    }
}
