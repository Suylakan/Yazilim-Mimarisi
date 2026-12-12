package tr.edu.klu.yurt.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Öğrenci-oda yerleşim kaydı ({@code placements} tablosunun karşılığı, PRJ-2 B.7–B.9).
 *
 * <p>{@code endDate} alanı {@code null} ise öğrencinin ilgili odadaki yerleşimi aktiftir.
 * Oda değişikliğinde veya çıkışta eski yerleşime bitiş tarihi atanarak tarihçe korunur.
 */

public class Placement {

    private final long id;
    private final long studentId;
    private final String studentNo;
    private final String studentFullName;
    private final long roomId;
    private final String buildingName;
    private final String roomNo;
    private final LocalDate startDate;
    private final LocalDate endDate;

    /** Yeni yerleştirme kaydı eklerken kullanılan kısa kurucu. */
    public Placement(long id, long studentId, long roomId, LocalDate startDate, LocalDate endDate) {
        this(id, studentId, null, null, roomId, null, null, startDate, endDate);
    }

    /** Veritabanından öğrenci ve oda bilgileriyle birlikte okunan tam kurucu. */
    public Placement(long id, long studentId, String studentNo, String studentFullName,
                     long roomId, String buildingName, String roomNo,
                     LocalDate startDate, LocalDate endDate) {
        this.id = id;
        this.studentId = studentId;
        this.studentNo = studentNo;
        this.studentFullName = studentFullName;
        this.roomId = roomId;
        this.buildingName = buildingName;
        this.roomNo = roomNo;
        this.startDate = Objects.requireNonNull(startDate, "startDate");
        this.endDate = endDate;
    }

    public long getId() {
        return id;
    }

    public long getStudentId() {
        return studentId;
    }

    public String getStudentNo() {
        return studentNo;
    }

    public String getStudentFullName() {
        return studentFullName;
    }

    public long getRoomId() {
        return roomId;
    }

    public String getBuildingName() {
        return buildingName;
    }

    public String getRoomNo() {
        return roomNo;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    /** Yerleşimin bitiş tarihi; yerleşim hâlâ aktifse {@code null}. */
    public LocalDate getEndDate() {
        return endDate;
    }

    /** Yerleşim şu an aktifse ({@code endDate == null}) {@code true}. */
    public boolean isActive() {
        return endDate == null;
    }

    /** Arayüzde gösterilecek Türkçe durum etiketi. */
    public String getStatusDisplayName() {
        return isActive() ? "Aktif" : "Sonlandırıldı";
    }

    /** Bina ve oda numarasını birlikte gösterir (ör. "A Blok - 101"). */
    public String getRoomLabel() {
        if (buildingName == null || buildingName.isBlank()) {
            return roomNo == null ? "" : roomNo;
        }
        return buildingName + " - " + roomNo;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Placement other)) {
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
        return "Placement{id=" + id + ", studentId=" + studentId + ", roomId=" + roomId
                + ", startDate=" + startDate + ", endDate=" + endDate + "}";
    }
}