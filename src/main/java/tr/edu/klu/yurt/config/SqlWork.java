package tr.edu.klu.yurt.config;

import java.sql.Connection;
import java.sql.SQLException;

/** Bir transaction içinde, verilen bağlantı üzerinde çalışacak iş. */
@FunctionalInterface
public interface SqlWork<R> {

    R execute(Connection connection) throws SQLException;
}
