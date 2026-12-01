package tr.edu.klu.yurt.dao;

import tr.edu.klu.yurt.config.ConnectionProvider;
import tr.edu.klu.yurt.exception.DataAccessException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Tüm DAO sınıflarının ortak atası — <b>Template Method</b> deseni.
 *
 * <p><b>Problem:</b> Her tablo için JDBC kodu aynı adımlardan oluşur: bağlantı al → SQL'i hazırla →
 * parametreleri bağla → çalıştır → her satırı nesneye dönüştür → kaynakları kapat → hataları sar.
 * Bu adımlar her DAO'da tekrar yazılsaydı kod tekrarı olur, kaynak kapatma veya hata sarma
 * bir yerde unutulabilirdi.
 *
 * <p><b>Çözüm:</b> Algoritmanın iskeleti bu sınıftaki {@code final} metotlarda
 * ({@link #findById(long)}, {@link #findAll()}, {@link #deleteById(long)}, {@link #count()},
 * {@link #query}) sabitlenir. Tabloya göre değişen adımlar alt sınıflara bırakılır:
 * <ul>
 *   <li>{@link #tableName()} ve {@link #selectSql()} — hangi tablo / hangi sütunlar,</li>
 *   <li>{@link #mapRow(ResultSet)} — satırın hangi nesneye dönüşeceği,</li>
 *   <li>{@link #idColumn()}, {@link #selectIdColumn()}, {@link #orderByClause()} — varsayılanı olan kancalar (hook).</li>
 * </ul>
 *
 * <p>Bağlantı alan metot sürümleri ({@code Connection} parametreli) bir transaction'ın parçası
 * olarak çağrılmak içindir; bağlantıyı kapatmazlar.
 *
 * @param <T> DAO'nun yönettiği model türü
 */
public abstract class AbstractDao<T> {

    protected final ConnectionProvider connections;

    protected AbstractDao(ConnectionProvider connections) {
        this.connections = Objects.requireNonNull(connections, "connections");
    }

    // ------------------------------------------------------------------
    // Alt sınıfların tanımladığı adımlar
    // ------------------------------------------------------------------

    /** Silme ve sayma işlemlerinde kullanılan tablo adı. */
    protected abstract String tableName();

    /** {@code WHERE} ve {@code ORDER BY} içermeyen temel SELECT sorgusu (JOIN içerebilir). */
    protected abstract String selectSql();

    /** Sorgu sonucunun geçerli satırını model nesnesine dönüştürür. */
    protected abstract T mapRow(ResultSet rs) throws SQLException;

    /** Birincil anahtar sütunu (kanca). */
    protected String idColumn() {
        return "id";
    }

    /** {@link #selectSql()} içinde birincil anahtarın adı; JOIN'de takma ad kullanılıyorsa ezilir (kanca). */
    protected String selectIdColumn() {
        return idColumn();
    }

    /** {@link #findAll()} için sıralama ifadesi, ör. {@code " ORDER BY name"} (kanca). */
    protected String orderByClause() {
        return "";
    }

    // ------------------------------------------------------------------
    // Şablon metotlar (ortak CRUD)
    // ------------------------------------------------------------------

    public final Optional<T> findById(long id) {
        return withConnection(connection -> findById(connection, id));
    }

    public final Optional<T> findById(Connection connection, long id) {
        return queryOne(connection, selectSql() + " WHERE " + selectIdColumn() + " = ?", id);
    }

    public final List<T> findAll() {
        return withConnection(connection -> queryList(connection, selectSql() + orderByClause()));
    }

    public final boolean deleteById(long id) {
        return withConnection(connection ->
                executeUpdate(connection, "DELETE FROM " + tableName() + " WHERE " + idColumn() + " = ?", id) > 0);
    }

    public final long count() {
        return withConnection(this::count);
    }

    public final long count(Connection connection) {
        return query(connection, "SELECT COUNT(*) FROM " + tableName(), rs -> rs.getLong(1)).get(0);
    }

    // ------------------------------------------------------------------
    // JDBC iskeleti — alt sınıflar kendi sorgularını bunlarla çalıştırır
    // ------------------------------------------------------------------

    /** Sorguyu çalıştırır ve her satırı verilen eşleyiciyle nesneye dönüştürür. */
    protected final <R> List<R> query(Connection connection, String sql, RowMapper<R> mapper, Object... params) {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, params);
            try (ResultSet rs = statement.executeQuery()) {
                List<R> rows = new ArrayList<>();
                while (rs.next()) {
                    rows.add(mapper.map(rs));
                }
                return rows;
            }
        } catch (SQLException e) {
            throw new DataAccessException(e);
        }
    }

    protected final List<T> queryList(Connection connection, String sql, Object... params) {
        return query(connection, sql, this::mapRow, params);
    }

    protected final Optional<T> queryOne(Connection connection, String sql, Object... params) {
        List<T> rows = queryList(connection, sql, params);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    /** INSERT / UPDATE / DELETE çalıştırır, etkilenen satır sayısını döndürür. */
    protected final int executeUpdate(Connection connection, String sql, Object... params) {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, params);
            return statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException(e);
        }
    }

    /** INSERT çalıştırır ve veritabanının ürettiği birincil anahtarı döndürür. */
    protected final long executeInsert(Connection connection, String sql, Object... params) {
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, params);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Eklenen kaydın anahtarı alınamadı: " + tableName());
                }
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new DataAccessException(e);
        }
    }

    /** Yeni bir bağlantı açar, işi çalıştırır ve bağlantıyı kapatır. */
    protected final <R> R withConnection(Function<Connection, R> work) {
        try (Connection connection = connections.getConnection()) {
            return work.apply(connection);
        } catch (SQLException e) {
            throw new DataAccessException(e);
        }
    }

    private static void bind(PreparedStatement statement, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object value = params[i];
            if (value instanceof LocalDate date) {
                statement.setString(i + 1, date.toString());   // ISO-8601: yyyy-MM-dd
            } else if (value instanceof Enum<?> constant) {
                statement.setString(i + 1, constant.name());
            } else {
                statement.setObject(i + 1, value);
            }
        }
    }
}
