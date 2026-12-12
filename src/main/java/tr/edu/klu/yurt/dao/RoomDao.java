package tr.edu.klu.yurt.dao;

import tr.edu.klu.yurt.config.ConnectionProvider;
import tr.edu.klu.yurt.model.Room;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * {@code rooms} tablosu için veri erişim sınıfı.
 *
 * <p>Her odayı bağlı olduğu bina adı ve güncel aktif yerleşim sayısıyla birlikte okur.
 */

public class RoomDao extends AbstractDao<Room> {

    private static final String SELECT = """
            SELECT r.id, r.building_id, b.name AS building_name, r.room_no, r.capacity, r.features,
                   (SELECT COUNT(*) FROM placements p
                     WHERE p.room_id = r.id AND p.end_date IS NULL) AS occupied_count
              FROM rooms r
              JOIN buildings b ON b.id = r.building_id""";

    public RoomDao(ConnectionProvider connections) {
        super(connections);
    }

    @Override
    protected String tableName() {
        return "rooms";
    }

    @Override
    protected String selectSql() {
        return SELECT;
    }

    @Override
    protected String selectIdColumn() {
        // JOIN'de hem rooms hem buildings tablosunda id bulunduğu için r.id belirtilir.
        return "r.id";
    }

    @Override
    protected String orderByClause() {
        return " ORDER BY b.name, r.room_no";
    }

    @Override
    protected Room mapRow(ResultSet rs) throws SQLException {
        return new Room(
                rs.getLong("id"),
                rs.getLong("building_id"),
                rs.getString("building_name"),
                rs.getString("room_no"),
                rs.getInt("capacity"),
                rs.getString("features"),
                rs.getInt("occupied_count"));
    }

    /** Belirli bir binaya ait tüm odaları döndürür. */
    public List<Room> findByBuildingId(long buildingId) {
        return withConnection(connection ->
                queryList(connection, SELECT + " WHERE r.building_id = ?" + orderByClause(), buildingId));
    }

    /** Yeni oda kaydı ekler ve üretilen birincil anahtarı döndürür. */
    public long insert(Room room) {
        return withConnection(connection -> insert(connection, room));
    }

    /** Transaction içinde kullanılmak üzere yeni oda kaydı ekler. */
    public long insert(Connection connection, Room room) {
        return executeInsert(connection,
                "INSERT INTO rooms (building_id, room_no, capacity, features) VALUES (?, ?, ?, ?)",
                room.getBuildingId(), room.getRoomNo(), room.getCapacity(), room.getFeatures());
    }

    /** Mevcut odanın bina, oda numarası, kapasite ve özellik bilgilerini günceller. */
    public boolean update(Room room) {
        return withConnection(connection -> update(connection, room));
    }

    /** Transaction içinde kullanılmak üzere mevcut odayı günceller. */
    public boolean update(Connection connection, Room room) {
        return executeUpdate(connection,
                "UPDATE rooms SET building_id = ?, room_no = ?, capacity = ?, features = ? WHERE id = ?",
                room.getBuildingId(), room.getRoomNo(), room.getCapacity(), room.getFeatures(), room.getId()) > 0;
    }

    /** Transaction içinde kullanılmak üzere verilen kimlikteki odayı siler. */
    public boolean deleteById(Connection connection, long id) {
        return executeUpdate(connection, "DELETE FROM rooms WHERE id = ?", id) > 0;
    }

    /**
     * Aynı binada aynı oda numarasına sahip başka bir oda olup olmadığını kontrol eder.
     * Güncelleme sırasında odanın kendi kaydını hariç tutmak için {@code excludeId} verilir.
     */
    public boolean existsByBuildingAndRoomNo(long buildingId, String roomNo, Long excludeId) {
        return withConnection(connection -> existsByBuildingAndRoomNo(connection, buildingId, roomNo, excludeId));
    }

    public boolean existsByBuildingAndRoomNo(Connection connection, long buildingId, String roomNo, Long excludeId) {
        if (excludeId == null) {
            return query(connection,
                    "SELECT COUNT(*) FROM rooms WHERE building_id = ? AND room_no = ? COLLATE NOCASE",
                    rs -> rs.getLong(1), buildingId, roomNo).get(0) > 0;
        }
        return query(connection,
                "SELECT COUNT(*) FROM rooms WHERE building_id = ? AND room_no = ? COLLATE NOCASE AND id <> ?",
                rs -> rs.getLong(1), buildingId, roomNo, excludeId).get(0) > 0;
    }

    /** Odada şu an aktif olarak kalan öğrenci sayısını döndürür. */
    public int countActivePlacements(long roomId) {
        return withConnection(connection -> countActivePlacements(connection, roomId));
    }

    public int countActivePlacements(Connection connection, long roomId) {
        return query(connection,
                "SELECT COUNT(*) FROM placements WHERE room_id = ? AND end_date IS NULL",
                rs -> rs.getInt(1), roomId).get(0);
    }

    /** Odaya bağlı tüm (aktif + geçmiş) yerleşim kayıtlarının sayısını döndürür. */
    public long countAllPlacements(long roomId) {
        return withConnection(connection -> countAllPlacements(connection, roomId));
    }

    public long countAllPlacements(Connection connection, long roomId) {
        return query(connection,
                "SELECT COUNT(*) FROM placements WHERE room_id = ?",
                rs -> rs.getLong(1), roomId).get(0);
    }
}