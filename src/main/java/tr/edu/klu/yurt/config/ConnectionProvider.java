package tr.edu.klu.yurt.config;

import tr.edu.klu.yurt.exception.DataAccessException;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Veritabanı bağlantısı sağlayan bileşen. Uygulamada {@link DatabaseManager} tarafından,
 * testlerde geçici bir veritabanı dosyası tarafından uygulanır. DAO'lar somut sınıfa değil
 * bu arayüze bağımlıdır; böylece testlerde gerçek veritabanına dokunulmaz.
 */
public interface ConnectionProvider {

    /** Yeni bir bağlantı döndürür; çağıran taraf kapatmakla sorumludur. */
    Connection getConnection() throws SQLException;

    /**
     * Verilen işi tek bir transaction içinde çalıştırır: iş başarılı olursa commit,
     * herhangi bir hata olursa rollback yapılır. Birden fazla tabloyu değiştiren işlemler
     * (ör. kullanıcı + öğrenci kaydı, oda değişikliği) bu metotla yapılmalıdır.
     */
    default <R> R inTransaction(SqlWork<R> work) {
        try (Connection connection = getConnection()) {
            connection.setAutoCommit(false);
            try {
                R result = work.execute(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException(e);
        }
    }
}
