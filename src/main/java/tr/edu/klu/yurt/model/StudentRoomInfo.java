package tr.edu.klu.yurt.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Öğrencinin "Odam" ekranında görüntülediği aktif yurt/oda bilgileri ve yalnızca kendi
 * odasındaki oda arkadaşlarının temel listesi (PRJ-2 A.3, A.4, C.2).
 *
 * @param roomId          aktif odanın kimliği
 * @param buildingName    yurt / blok adı
 * @param buildingAddress yurt / blok adresi (girilmemişse {@code null})
 * @param roomNo          oda numarası
 * @param capacity        oda kapasitesi
 * @param occupiedCount   odada şu an aktif olarak kalan toplam öğrenci sayısı (kendisi dahil)
 * @param features        oda özellikleri (girilmemişse {@code null})
 * @param placedSince     öğrencinin bu odaya yerleşim başlangıç tarihi
 * @param roommates       aynı odadaki diğer öğrencilerin temel bilgileri (kendisi hariç)
 */
public record StudentRoomInfo(
        long roomId,
        String buildingName,
        String buildingAddress,
        String roomNo,
        int capacity,
        int occupiedCount,
        String features,
        LocalDate placedSince,
        List<RoommateInfo> roommates
) {

    public StudentRoomInfo {
        Objects.requireNonNull(buildingName, "buildingName");
        Objects.requireNonNull(roomNo, "roomNo");
        Objects.requireNonNull(placedSince, "placedSince");
        Objects.requireNonNull(roommates, "roommates");
        roommates = List.copyOf(roommates);
    }

    /** Bina ve oda numarasını birlikte döndürür (ör. "A Blok - 101"). */
    public String fullRoomLabel() {
        return buildingName + " - " + roomNo;
    }

    /** Oda doluluk özeti (ör. "2 / 3"). */
    public String occupancyText() {
        return occupiedCount + " / " + capacity;
    }

    /** Odadaki boş yatak sayısı. */
    public int availableBeds() {
        return Math.max(0, capacity - occupiedCount);
    }

    /** Öğrencinin kendisi hariç oda arkadaşı sayısı. */
    public int roommateCount() {
        return roommates.size();
    }
}
