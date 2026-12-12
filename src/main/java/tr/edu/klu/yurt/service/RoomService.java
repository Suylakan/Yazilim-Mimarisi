package tr.edu.klu.yurt.service;

import tr.edu.klu.yurt.config.ConnectionProvider;
import tr.edu.klu.yurt.config.DatabaseManager;
import tr.edu.klu.yurt.dao.BuildingDao;
import tr.edu.klu.yurt.dao.RoomDao;
import tr.edu.klu.yurt.exception.DataAccessException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.Building;
import tr.edu.klu.yurt.model.Role;
import tr.edu.klu.yurt.model.Room;
import tr.edu.klu.yurt.service.search.RoomBuildingSearchStrategy;
import tr.edu.klu.yurt.service.search.RoomNumberSearchStrategy;
import tr.edu.klu.yurt.service.search.RoomSearchStrategy;
import tr.edu.klu.yurt.session.SessionManager;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Bina ve oda CRUD işlemleri ile Strategy tabanlı oda arama servisi (PRJ-2 B.5, B.6, B.13).
 *
 * <p>Tüm işlemler yalnızca {@link Role#STAFF} oturumu açıkken çalışır; iş kuralları
 * (benzersizlik, kapasite sınırları, bağlı kayıt varken silme engeli) bu katmanda denetlenir.
 */

public class RoomService {

    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");

    private final ConnectionProvider connections;
    private final BuildingDao buildingDao;
    private final RoomDao roomDao;
    private final SessionManager sessionManager;

    /** Uygulama içinde gerçek veritabanı ve oturum yöneticisiyle kullanılan kurucu. */
    public RoomService() {
        this(DatabaseManager.getInstance(), SessionManager.getInstance());
    }

    /** Testlerde geçici veritabanı ({@code TestDatabase}) ile kullanılmak üzere yardımcı kurucu. */
    public RoomService(ConnectionProvider connections, SessionManager sessionManager) {
        this(connections, new BuildingDao(connections), new RoomDao(connections), sessionManager);
    }

    public RoomService(ConnectionProvider connections, BuildingDao buildingDao,
                       RoomDao roomDao, SessionManager sessionManager) {
        this.connections = Objects.requireNonNull(connections, "connections");
        this.buildingDao = Objects.requireNonNull(buildingDao, "buildingDao");
        this.roomDao = Objects.requireNonNull(roomDao, "roomDao");
        this.sessionManager = Objects.requireNonNull(sessionManager, "sessionManager");
    }

    /** Arayüzdeki arama kriteri kutusunda sunulacak oda arama stratejileri. */
    public static List<RoomSearchStrategy> availableSearchStrategies() {
        return List.of(
                new RoomNumberSearchStrategy(),
                new RoomBuildingSearchStrategy());
    }

    // ------------------------------------------------------------------
    // Bina işlemleri
    // ------------------------------------------------------------------

    /** Tüm binaları Türkçe alfabe sırasına göre listeler. */
    public List<Building> listBuildings() {
        sessionManager.requireRole(Role.STAFF);
        Collator collator = Collator.getInstance(TURKISH);
        return buildingDao.findAll().stream()
                .sorted(Comparator.comparing(Building::getName, collator))
                .toList();
    }

    /** Yeni yurt binası / bloğu oluşturur. */
    public Building createBuilding(String name, String address) {
        sessionManager.requireRole(Role.STAFF);
        String cleanName = requireNotBlank(name, "Bina adı boş bırakılamaz.");
        String cleanAddress = normalizeOptional(address);

        return connections.inTransaction(connection -> {
            if (buildingDao.existsByName(connection, cleanName, null)) {
                throw new ValidationException("Bu isimde bir bina zaten kayıtlı.");
            }
            long id = buildingDao.insert(connection, new Building(0, cleanName, cleanAddress));
            return buildingDao.findById(connection, id)
                    .orElseThrow(() -> new DataAccessException(
                            "Eklenen bina kaydı okunamadı.", new IllegalStateException("id=" + id)));
        });
    }

    /** Mevcut binanın ad ve adres bilgilerini günceller. */
    public Building updateBuilding(long buildingId, String name, String address) {
        sessionManager.requireRole(Role.STAFF);
        String cleanName = requireNotBlank(name, "Bina adı boş bırakılamaz.");
        String cleanAddress = normalizeOptional(address);

        return connections.inTransaction(connection -> {
            buildingDao.findById(connection, buildingId)
                    .orElseThrow(() -> new ValidationException("Güncellenecek bina bulunamadı."));
            if (buildingDao.existsByName(connection, cleanName, buildingId)) {
                throw new ValidationException("Bu isimde başka bir bina zaten kayıtlı.");
            }
            buildingDao.update(connection, new Building(buildingId, cleanName, cleanAddress));
            return buildingDao.findById(connection, buildingId)
                    .orElseThrow(() -> new DataAccessException(
                            "Güncellenen bina kaydı okunamadı.", new IllegalStateException("id=" + buildingId)));
        });
    }

    /** Bağlı odası olmayan bir binayı siler. */
    public void deleteBuilding(long buildingId) {
        sessionManager.requireRole(Role.STAFF);
        connections.inTransaction(connection -> {
            buildingDao.findById(connection, buildingId)
                    .orElseThrow(() -> new ValidationException("Silinecek bina bulunamadı."));
            long roomCount = buildingDao.countRooms(connection, buildingId);
            if (roomCount > 0) {
                throw new ValidationException(
                        "Bu binaya bağlı " + roomCount + " oda bulunduğu için silinemez. Önce odaları silin veya taşıyın.");
            }
            buildingDao.deleteById(connection, buildingId);
            return null;
        });
    }

    // ------------------------------------------------------------------
    // Oda işlemleri
    // ------------------------------------------------------------------

    /** Tüm odaları önce bina adına, sonra oda numarasına göre Türkçe sıralı döndürür. */
    public List<Room> listRooms() {
        sessionManager.requireRole(Role.STAFF);
        Collator collator = Collator.getInstance(TURKISH);
        return roomDao.findAll().stream()
                .sorted(Comparator
                        .comparing((Room r) -> Objects.toString(r.getBuildingName(), ""), collator)
                        .thenComparing(Room::getRoomNo, collator))
                .toList();
    }

    /**
     * Seçilen {@link RoomSearchStrategy} nesnesiyle odalarda arama yapar (Strategy Context).
     * Kriter seçimi için {@code if-else} veya {@code switch} kullanılmaz.
     */

    public List<Room> searchRooms(RoomSearchStrategy strategy, String query) {
        sessionManager.requireRole(Role.STAFF);
        if (strategy == null) {
            throw new ValidationException("Arama kriteri seçilmelidir.");
        }
        return strategy.search(listRooms(), query);
    }

    /** Yeni oda oluşturur. */
    public Room createRoom(long buildingId, String roomNo, int capacity, String features) {
        sessionManager.requireRole(Role.STAFF);
        String cleanRoomNo = requireNotBlank(roomNo, "Oda numarası boş bırakılamaz.");
        validateCapacity(capacity);
        String cleanFeatures = normalizeOptional(features);

        return connections.inTransaction(connection -> {
            buildingDao.findById(connection, buildingId)
                    .orElseThrow(() -> new ValidationException("Seçilen bina bulunamadı."));
            if (roomDao.existsByBuildingAndRoomNo(connection, buildingId, cleanRoomNo, null)) {
                throw new ValidationException("Seçilen binada bu oda numarası zaten kayıtlı.");
            }
            long id = roomDao.insert(connection, new Room(0, buildingId, cleanRoomNo, capacity, cleanFeatures));
            return roomDao.findById(connection, id)
                    .orElseThrow(() -> new DataAccessException(
                            "Eklenen oda kaydı okunamadı.", new IllegalStateException("id=" + id)));
        });
    }

    /** Mevcut odanın bilgilerini günceller; kapasite odadaki mevcut öğrenci sayısının altına indirilemez. */
    public Room updateRoom(long roomId, long buildingId, String roomNo, int capacity, String features) {
        sessionManager.requireRole(Role.STAFF);
        String cleanRoomNo = requireNotBlank(roomNo, "Oda numarası boş bırakılamaz.");
        validateCapacity(capacity);
        String cleanFeatures = normalizeOptional(features);

        return connections.inTransaction(connection -> {
            roomDao.findById(connection, roomId)
                    .orElseThrow(() -> new ValidationException("Güncellenecek oda bulunamadı."));
            buildingDao.findById(connection, buildingId)
                    .orElseThrow(() -> new ValidationException("Seçilen bina bulunamadı."));

            int occupied = roomDao.countActivePlacements(connection, roomId);
            if (capacity < occupied) {
                throw new ValidationException(
                        "Odada şu an " + occupied + " öğrenci kalıyor; kapasite bu sayıdan küçük yapılamaz.");
            }
            if (roomDao.existsByBuildingAndRoomNo(connection, buildingId, cleanRoomNo, roomId)) {
                throw new ValidationException("Seçilen binada bu oda numarası zaten kayıtlı.");
            }

            roomDao.update(connection, new Room(roomId, buildingId, cleanRoomNo, capacity, cleanFeatures));
            return roomDao.findById(connection, roomId)
                    .orElseThrow(() -> new DataAccessException(
                            "Güncellenen oda kaydı okunamadı.", new IllegalStateException("id=" + roomId)));
        });
    }

    /** Aktif veya geçmiş yerleşim kaydı bulunmayan odayı siler. */
    public void deleteRoom(long roomId) {
        sessionManager.requireRole(Role.STAFF);
        connections.inTransaction(connection -> {
            roomDao.findById(connection, roomId)
                    .orElseThrow(() -> new ValidationException("Silinecek oda bulunamadı."));
            int activeCount = roomDao.countActivePlacements(connection, roomId);
            if (activeCount > 0) {
                throw new ValidationException(
                        "Odada şu an " + activeCount + " aktif öğrenci bulunduğu için silinemez.");
            }
            long totalPlacements = roomDao.countAllPlacements(connection, roomId);
            if (totalPlacements > 0) {
                throw new ValidationException(
                        "Bu odaya ait geçmiş yerleştirme kayıtları bulunduğu için silinemez.");
            }
            roomDao.deleteById(connection, roomId);
            return null;
        });
    }

    private static void validateCapacity(int capacity) {
        if (capacity <= 0) {
            throw new ValidationException("Oda kapasitesi en az 1 olmalıdır.");
        }
    }

    private static String requireNotBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(message);
        }
        return value.strip();
    }

    private static String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}