package tr.edu.klu.yurt.service;

import tr.edu.klu.yurt.config.ConnectionProvider;
import tr.edu.klu.yurt.config.DatabaseManager;
import tr.edu.klu.yurt.dao.PlacementDao;
import tr.edu.klu.yurt.dao.RoomDao;
import tr.edu.klu.yurt.dao.StudentDao;
import tr.edu.klu.yurt.exception.DataAccessException;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.OccupancySummary;
import tr.edu.klu.yurt.model.Placement;
import tr.edu.klu.yurt.model.Role;
import tr.edu.klu.yurt.model.Room;
import tr.edu.klu.yurt.session.SessionManager;

import java.text.Collator;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Öğrenci yerleştirme, oda değişikliği, çıkış ve doluluk takibi servisi (PRJ-2 B.7–B.9, B.13, C.4, C.6).
 *
 * <p>Tüm yazma işlemleri tek bir transaction ({@code ConnectionProvider.inTransaction}) içinde
 * yürütülür; kapasite aşımı ve aynı zaman aralığında birden fazla odada aktif bulunma kuralları
 * veritabanı kısıtlarına ek olarak burada da doğrulanır.
 */

public class PlacementService {

    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final ConnectionProvider connections;
    private final PlacementDao placementDao;
    private final RoomDao roomDao;
    private final StudentDao studentDao;
    private final SessionManager sessionManager;
    private final Clock clock;

    /** Uygulama içinde gerçek bağımlılıklarla kullanılan kurucu. */
    public PlacementService() {
        this(DatabaseManager.getInstance(), SessionManager.getInstance());
    }

    /** Testlerde geçici veritabanı ({@code TestDatabase}) ile kullanılmak üzere yardımcı kurucu. */
    public PlacementService(ConnectionProvider connections, SessionManager sessionManager) {
        this(connections, sessionManager, Clock.systemDefaultZone());
    }

    /** Testlerde sabit bir "bugün" ile kullanılmak üzere kurucu. */
    public PlacementService(ConnectionProvider connections, SessionManager sessionManager, Clock clock) {
        this(connections, new PlacementDao(connections), new RoomDao(connections),
                new StudentDao(connections), sessionManager, clock);
    }

    public PlacementService(ConnectionProvider connections, PlacementDao placementDao,
                            RoomDao roomDao, StudentDao studentDao, SessionManager sessionManager) {
        this(connections, placementDao, roomDao, studentDao, sessionManager, Clock.systemDefaultZone());
    }

    public PlacementService(ConnectionProvider connections, PlacementDao placementDao,
                            RoomDao roomDao, StudentDao studentDao, SessionManager sessionManager, Clock clock) {
        this.connections = Objects.requireNonNull(connections, "connections");
        this.placementDao = Objects.requireNonNull(placementDao, "placementDao");
        this.roomDao = Objects.requireNonNull(roomDao, "roomDao");
        this.studentDao = Objects.requireNonNull(studentDao, "studentDao");
        this.sessionManager = Objects.requireNonNull(sessionManager, "sessionManager");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    // ------------------------------------------------------------------
    // Listeleme ve doluluk bilgileri
    // ------------------------------------------------------------------

    /** Aktif yerleşimleri bina, oda numarası ve öğrenci adına göre Türkçe sıralı döndürür. */
    public List<Placement> listActivePlacements() {
        sessionManager.requireRole(Role.STAFF);
        Collator collator = Collator.getInstance(TURKISH);
        return placementDao.findActivePlacements().stream()
                .sorted(Comparator
                        .comparing((Placement p) -> Objects.toString(p.getBuildingName(), ""), collator)
                        .thenComparing(p -> Objects.toString(p.getRoomNo(), ""), collator)
                        .thenComparing(p -> Objects.toString(p.getStudentFullName(), ""), collator))
                .toList();
    }

    /** Aktif ve geçmiş tüm yerleşim kayıtlarını döndürür (aktifler ve en yeniler üstte). */
    public List<Placement> listAllPlacements() {
        sessionManager.requireRole(Role.STAFF);
        return placementDao.findAll();
    }

    /** Belirli bir odada şu an aktif olarak kalan öğrencilerin yerleşimlerini döndürür. */
    public List<Placement> listActivePlacementsByRoom(long roomId) {
        sessionManager.requireRole(Role.STAFF);
        Collator collator = Collator.getInstance(TURKISH);
        return placementDao.findActiveByRoomId(roomId).stream()
                .sorted(Comparator.comparing(p -> Objects.toString(p.getStudentFullName(), ""), collator))
                .toList();
    }

    /** Belirli bir öğrencinin aktif ve geçmiş tüm yerleşim kayıtlarını döndürür. */
    public List<Placement> listPlacementsByStudent(long studentId) {
        sessionManager.requireRole(Role.STAFF);
        return placementDao.findByStudentId(studentId);
    }

    /** Tüm odaları güncel doluluk sayılarıyla birlikte Türkçe sıralı döndürür. */
    public List<Room> listRoomsWithOccupancy() {
        sessionManager.requireRole(Role.STAFF);
        Collator collator = Collator.getInstance(TURKISH);
        return roomDao.findAll().stream()
                .sorted(Comparator
                        .comparing((Room r) -> Objects.toString(r.getBuildingName(), ""), collator)
                        .thenComparing(Room::getRoomNo, collator))
                .toList();
    }

    /** Yurt genelindeki toplam oda, dolu oda, kapasite ve dolu/boş yatak özetini hesaplar (PRJ-2 B.13). */
    public OccupancySummary getOccupancySummary() {
        sessionManager.requireRole(Role.STAFF);
        List<Room> rooms = roomDao.findAll();
        int totalRooms = rooms.size();
        int fullRooms = 0;
        int totalCapacity = 0;
        int occupiedBeds = 0;
        for (Room room : rooms) {
            if (room.isFull()) {
                fullRooms++;
            }
            totalCapacity += room.getCapacity();
            occupiedBeds += room.getOccupiedCount();
        }
        return new OccupancySummary(totalRooms, fullRooms, totalCapacity, occupiedBeds);
    }

    // ------------------------------------------------------------------
    // Yerleştirme, oda değişikliği ve odadan çıkarma (atomik transaction)
    // ------------------------------------------------------------------

    /**
     * Öğrenciyi belirtilen odaya yerleştirir (PRJ-2 B.7, B.8, B.9).
     *
     * @throws ValidationException oda kapasitesi doluysa, öğrencinin zaten aktif bir odası varsa
     *                             veya başlangıç tarihi geçmiş yerleşimiyle çakışıyorsa
     */

    public Placement assignStudentToRoom(long studentId, long roomId, LocalDate startDate) {
        sessionManager.requireRole(Role.STAFF);
        if (startDate == null) {
            throw new ValidationException("Yerleştirme başlangıç tarihi boş bırakılamaz.");
        }
        // Yerleşim kayıtları gerçekleştiği gün tutulur: ileri tarihli bir yerleşim bugünden yatak
        // işgal eder ve başlamadan önce sonlandırılamaz (çıkış/oda değişikliği de ileri tarihli olamaz).
        if (startDate.isAfter(LocalDate.now(clock))) {
            throw new ValidationException(
                    "Yerleştirme başlangıç tarihi bugünden sonraki bir gün olamaz; yerleştirmeyi öğrencinin odaya "
                            + "geçtiği gün kaydedin.");
        }

        return connections.inTransaction(connection -> {
            studentDao.findById(connection, studentId)
                    .orElseThrow(() -> new ValidationException("Seçilen öğrenci bulunamadı."));
            Room room = roomDao.findById(connection, roomId)
                    .orElseThrow(() -> new ValidationException("Seçilen oda bulunamadı."));

            // PRJ-2 B.9: Öğrenci aynı anda birden fazla odada aktif bulunamaz.
            Optional<Placement> existingActive = placementDao.findActiveByStudentId(connection, studentId);
            if (existingActive.isPresent()) {
                throw new ValidationException(
                        "Bu öğrenci zaten " + existingActive.get().getRoomLabel()
                                + " odasında aktif olarak kalıyor. Oda değiştirmek için 'Oda Değiştir' işlemini kullanın.");
            }
            if (placementDao.hasOverlappingEndedPlacement(connection, studentId, startDate)) {
                throw new ValidationException(
                        "Seçilen başlangıç tarihi, öğrencinin daha önceki bir oda yerleşimiyle çakışıyor.");
            }

            // PRJ-2 B.8: Oda kapasitesi doluysa yeni öğrenci yerleştirilemez.
            int occupied = roomDao.countActivePlacements(connection, roomId);
            if (occupied >= room.getCapacity()) {
                throw new ValidationException(
                        room.getFullLabel() + " odasının kapasitesi dolu (" + occupied + "/" + room.getCapacity()
                                + "). Yeni öğrenci yerleştirilemez.");
            }

            long id = placementDao.insert(connection, new Placement(0, studentId, roomId, startDate, null));
            return placementDao.findById(connection, id)
                    .orElseThrow(() -> new DataAccessException(
                            "Eklenen yerleştirme kaydı okunamadı.", new IllegalStateException("id=" + id)));
        });
    }

    /**
     * Aktif bir yerleşimi bulunan öğrenciyi tek transaction içinde başka bir odaya taşır (PRJ-2 B.7, C.6).
     * Eski yerleşime bitiş tarihi yazılır ve yeni yerleşim açılır; hata olursa her iki adım geri alınır.
     */

    public Placement transferStudent(long studentId, long targetRoomId, LocalDate transferDate) {
        sessionManager.requireRole(Role.STAFF);
        if (transferDate == null) {
            throw new ValidationException("Oda değişikliği tarihi boş bırakılamaz.");
        }

        return connections.inTransaction(connection -> {
            Placement currentActive = placementDao.findActiveByStudentId(connection, studentId)
                    .orElseThrow(() -> new ValidationException(
                            "Öğrencinin aktif bir oda yerleşimi bulunmuyor. Önce odaya yerleştirme yapın."));

            // Aktif yerleşim "bitiş tarihi boş" demektir; ileri tarihli bitiş yatağı hemen boşaltır ve
            // kapasite kuralının (PRJ-2 B.8) aşılmasına yol açar. Bu yüzden değişiklik en geç bugün kaydedilir.
            if (transferDate.isAfter(latestClosingDate(currentActive))) {
                throw new ValidationException(
                        "Oda değişikliği tarihi bugünden sonraki bir gün olamaz; değişikliği gerçekleştiği gün kaydedin.");
            }

            Room targetRoom = roomDao.findById(connection, targetRoomId)
                    .orElseThrow(() -> new ValidationException("Hedef oda bulunamadı."));

            if (currentActive.getRoomId() == targetRoomId) {
                throw new ValidationException(
                        "Öğrenci zaten " + targetRoom.getFullLabel() + " odasında kalıyor.");
            }
            if (transferDate.isBefore(currentActive.getStartDate())) {
                throw new ValidationException(
                        "Oda değişikliği tarihi mevcut yerleşimin başlangıç tarihinden ("
                                + currentActive.getStartDate().format(DATE_FORMAT) + ") önce olamaz.");
            }
            if (placementDao.hasOverlappingEndedPlacement(connection, studentId, transferDate)) {
                throw new ValidationException(
                        "Seçilen değişiklik tarihi öğrencinin geçmiş yerleşim tarihleriyle çakışıyor.");
            }

            int targetOccupied = roomDao.countActivePlacements(connection, targetRoomId);
            if (targetOccupied >= targetRoom.getCapacity()) {
                throw new ValidationException(
                        targetRoom.getFullLabel() + " odasının kapasitesi dolu ("
                                + targetOccupied + "/" + targetRoom.getCapacity() + "). Oda değişikliği yapılamaz.");
            }

            // Eski yerleşimi kapatıp yeni yerleşimi aynı transaction'da açıyoruz (atomik işlem).
            placementDao.endPlacement(connection, currentActive.getId(), transferDate);
            long newId = placementDao.insert(connection, new Placement(0, studentId, targetRoomId, transferDate, null));
            return placementDao.findById(connection, newId)
                    .orElseThrow(() -> new DataAccessException(
                            "Yeni yerleştirme kaydı okunamadı.", new IllegalStateException("id=" + newId)));
        });
    }

    /**
     * Bir yerleşimin kapatılabileceği en geç tarih: normalde bugün. Henüz başlamamış (başlangıcı
     * ileri tarihli) eski bir kayıt varsa, başlangıç gününde kapatılabilmesi için o gün.
     */
    private LocalDate latestClosingDate(Placement placement) {
        LocalDate today = LocalDate.now(clock);
        return placement.getStartDate().isAfter(today) ? placement.getStartDate() : today;
    }

    /** Öğrencinin mevcut aktif oda yerleşimini verilen bitiş tarihiyle sonlandırır (odadan çıkarma). */
    public Placement endActivePlacement(long studentId, LocalDate endDate) {
        sessionManager.requireRole(Role.STAFF);
        if (endDate == null) {
            throw new ValidationException("Çıkış tarihi boş bırakılamaz.");
        }

        return connections.inTransaction(connection -> {
            Placement currentActive = placementDao.findActiveByStudentId(connection, studentId)
                    .orElseThrow(() -> new ValidationException("Öğrencinin aktif bir oda yerleşimi bulunmuyor."));

            // İleri tarihli çıkış yatağı hemen boşaltıp kapasite kuralını delerdi (bkz. transferStudent).
            if (endDate.isAfter(latestClosingDate(currentActive))) {
                throw new ValidationException(
                        "Çıkış tarihi bugünden sonraki bir gün olamaz; çıkışı gerçekleştiği gün kaydedin.");
            }

            if (endDate.isBefore(currentActive.getStartDate())) {
                throw new ValidationException(
                        "Çıkış tarihi yerleşim başlangıç tarihinden ("
                                + currentActive.getStartDate().format(DATE_FORMAT) + ") önce olamaz.");
            }

            placementDao.endPlacement(connection, currentActive.getId(), endDate);
            return placementDao.findById(connection, currentActive.getId())
                    .orElseThrow(() -> new DataAccessException(
                            "Sonlandırılan yerleşim kaydı okunamadı.",
                            new IllegalStateException("id=" + currentActive.getId())));
        });
    }
}