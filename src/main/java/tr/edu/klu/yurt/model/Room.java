package tr.edu.klu.yurt.model;

import java.util.Objects;

/**
 * Yurt odası modeli ({@code rooms} tablosunun karşılığı).
 *
 * <p>Oda listesi ve doluluk ekranlarında ek sorgu gerektirmemesi için bağlı olduğu binanın adı
 * ({@code buildingName}) ve odadaki mevcut aktif öğrenci sayısı ({@code occupiedCount}) da
 * okuma sırasında bu nesneye doldurulur.
 */

public class Room {

    private final long id;
    private final long buildingId;
    private final String buildingName;
    private final String roomNo;
    private final int capacity;
    private final String features;
    private final int occupiedCount;

    /** Yeni oda ekleme veya güncelleme sırasında kullanılan kısa kurucu. */
    public Room(long id, long buildingId, String roomNo, int capacity, String features) {
        this(id, buildingId, null, roomNo, capacity, features, 0);
    }

    /** Veritabanından bina adı ve doluluk bilgisiyle birlikte okunan tam kurucu. */
    public Room(long id, long buildingId, String buildingName, String roomNo,
                int capacity, String features, int occupiedCount) {
        this.id = id;
        this.buildingId = buildingId;
        this.buildingName = buildingName;
        this.roomNo = Objects.requireNonNull(roomNo, "roomNo");
        this.capacity = capacity;
        this.features = features;
        this.occupiedCount = occupiedCount;
    }

    public long getId() {
        return id;
    }

    public long getBuildingId() {
        return buildingId;
    }

    /** Odanın bulunduğu bina adı; yalnızca ID ile oluşturulmuşsa {@code null}. */
    public String getBuildingName() {
        return buildingName;
    }

    public String getRoomNo() {
        return roomNo;
    }

    public int getCapacity() {
        return capacity;
    }

    /** Oda özellikleri (ör. "Balkonlu, Çalışma masası"); girilmemişse {@code null}. */
    public String getFeatures() {
        return features;
    }

    /** Odada şu an aktif olarak kalan öğrenci sayısı. */
    public int getOccupiedCount() {
        return occupiedCount;
    }

    /** Odadaki boş yatak sayısı (negatif değer dönmez). */
    public int getAvailableBeds() {
        return Math.max(0, capacity - occupiedCount);
    }

    /** Oda kapasitesi doluysa {@code true}. */
    public boolean isFull() {
        return occupiedCount >= capacity;
    }

    /** Ekranda gösterim için doluluk özeti (ör. "2 / 4"). */
    public String getOccupancyText() {
        return occupiedCount + " / " + capacity;
    }

    /** Bina ve oda numarasını birlikte gösteren etiket (ör. "A Blok - 101"). */
    public String getFullLabel() {
        return buildingName == null || buildingName.isBlank()
                ? roomNo
                : buildingName + " - " + roomNo;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Room other)) {
            return false;
        }
        return id != 0 && id == other.id;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(id);
    }

    @Override
    public String toString() {
        return "Room{id=" + id + ", buildingId=" + buildingId + ", roomNo='" + roomNo + "'}";
    }
}
