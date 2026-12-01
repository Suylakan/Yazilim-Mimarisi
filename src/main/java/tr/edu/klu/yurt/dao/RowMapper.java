package tr.edu.klu.yurt.dao;

import java.sql.ResultSet;
import java.sql.SQLException;

/** Sorgu sonucundaki geçerli satırı bir nesneye dönüştürür. */
@FunctionalInterface
public interface RowMapper<R> {

    R map(ResultSet rs) throws SQLException;
}
