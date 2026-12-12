package tr.edu.klu.yurt.model;

import java.util.Objects;

/**
 * Personel ekranlarında öğrenciyi mevcut aktif oda bilgisiyle birlikte göstermek için kullanılan
 * salt okunur özet kaydı.
 *
 * <p>Öğrenci aramasında "oda numarasına göre arama" kriterinin (PRJ-2 B.3) ve personel öğrenci
 * listesinin tek sorguda, ek veritabanı çağrısı olmadan çalışmasını sağlar.
 *
 * @param student      öğrenci temel bilgileri
 * @param activeRoomId öğrencinin aktif odasının kimliği; yerleşimi yoksa {@code null}
 * @param buildingName aktif odanın bulunduğu bina adı; yerleşimi yoksa {@code null}
 * @param roomNo       aktif oda numarası; yerleşimi yoksa {@code null}
 */

public record StudentOverview(
        Student student,
        Long activeRoomId,
        String buildingName,
        String roomNo
) {

    public StudentOverview {
        Objects.requireNonNull(student, "student");
    }

    /** Öğrencinin şu an aktif bir oda yerleşimi varsa {@code true}. */
    public boolean hasActiveRoom() {
        return activeRoomId != null;
    }

    /** Tabloda ve detay ekranında gösterilecek oda etiketi (ör. "A Blok - 101" veya "Yerleştirilmedi"). */
    public String roomDisplay() {
        if (!hasActiveRoom()) {
            return "Yerleştirilmedi";
        }
        if (buildingName == null || buildingName.isBlank()) {
            return roomNo;
        }
        return buildingName + " - " + roomNo;
    }
}
