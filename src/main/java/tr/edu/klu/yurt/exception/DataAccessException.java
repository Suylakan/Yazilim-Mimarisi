package tr.edu.klu.yurt.exception;

import java.sql.SQLException;

/**
 * JDBC katmanındaki {@link SQLException} hatalarını sarar. Böylece üst katmanlar
 * checked exception ile uğraşmaz; kullanıcıya genel bir Türkçe mesaj gösterilir,
 * asıl hata {@link #getCause()} üzerinden loglanabilir.
 */
public class DataAccessException extends AppException {

    private static final String DEFAULT_MESSAGE = "Veritabanı işlemi sırasında bir hata oluştu.";

    public DataAccessException(SQLException cause) {
        super(DEFAULT_MESSAGE, cause);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
