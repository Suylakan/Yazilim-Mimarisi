package tr.edu.klu.yurt.dao;

import tr.edu.klu.yurt.config.ConnectionProvider;
import tr.edu.klu.yurt.model.Building;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * {@code buildings} tablosu için veri erişim sınıfı.
 *
 * <p>{@link AbstractDao} şablonundan (Template Method) türediği için {@code findById},
 * {@code findAll}, {@code deleteById} ve {@code count} işlemleri üst sınıftan hazır gelir;
 * bu sınıf yalnızca bina tablosuna özgü sorguları ve satır eşlemesini tanımlar.
 */

public class BuildingDao extends AbstractDao<Building> {

    public BuildingDao(ConnectionProvider connections) {
        super(connections);
    }

    @Override
    protected String tableName() {
        return "buildings";
    }

    @Override
    protected String selectSql() {
        return "SELECT id, name, address FROM buildings";
    }

    @Override
    protected String orderByClause() {
        return " ORDER BY name";
    }

    @Override
    protected Building mapRow(ResultSet rs) throws SQLException {
        return new Building(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("address"));
    }

    /** Yeni bina kaydı ekler ve veritabanının ürettiği birincil anahtarı döndürür. */
    public long insert(Building building) {
        return withConnection(connection -> insert(connection, building));
    }

    /** Transaction içinde kullanılmak üzere yeni bina kaydı ekler. */
    public long insert(Connection connection, Building building) {
        return executeInsert(connection,
                "INSERT INTO buildings (name, address) VALUES (?, ?)",
                building.getName(), building.getAddress());
    }

    /** Mevcut binanın ad ve adres bilgisini günceller; kayıt bulunduysa {@code true} döner. */
    public boolean update(Building building) {
        return withConnection(connection -> update(connection, building));
    }

    /** Transaction içinde kullanılmak üzere mevcut binayı günceller. */
    public boolean update(Connection connection, Building building) {
        return executeUpdate(connection,
                "UPDATE buildings SET name = ?, address = ? WHERE id = ?",
                building.getName(), building.getAddress(), building.getId()) > 0;
    }

    /** Transaction içinde kullanılmak üzere verilen kimlikteki binayı siler. */
    public boolean deleteById(Connection connection, long id) {
        return executeUpdate(connection, "DELETE FROM buildings WHERE id = ?", id) > 0;
    }

    /**
     * Aynı isimde başka bir bina olup olmadığını kontrol eder (büyük/küçük harf duyarsız).
     * Güncelleme sırasında binanın kendi kaydını hariç tutmak için {@code excludeId} verilir.
     */
    public boolean existsByName(String name, Long excludeId) {
        return withConnection(connection -> existsByName(connection, name, excludeId));
    }

    public boolean existsByName(Connection connection, String name, Long excludeId) {
        if (excludeId == null) {
            return query(connection,
                    "SELECT COUNT(*) FROM buildings WHERE name = ? COLLATE NOCASE",
                    rs -> rs.getLong(1), name).get(0) > 0;
        }
        return query(connection,
                "SELECT COUNT(*) FROM buildings WHERE name = ? COLLATE NOCASE AND id <> ?",
                rs -> rs.getLong(1), name, excludeId).get(0) > 0;
    }

    /** Binaya bağlı oda sayısını döndürür (silme öncesi iş kuralı kontrolü için). */
    public long countRooms(long buildingId) {
        return withConnection(connection -> countRooms(connection, buildingId));
    }

    public long countRooms(Connection connection, long buildingId) {
        return query(connection,
                "SELECT COUNT(*) FROM rooms WHERE building_id = ?",
                rs -> rs.getLong(1), buildingId).get(0);
    }
}