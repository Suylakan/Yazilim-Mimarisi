package tr.edu.klu.yurt.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Personelin öğrenci detay ekranında izin geçmişini salt okunur görüntülemesi için kullanılan
 * özet kayıt ({@code leave_requests} tablosundan okunur, PRJ-2 B.4).
 *
 * <p>İzin oluşturma ve onay/red süreçleri Aşama 5'te geliştirilecektir; bu kayıt yalnızca mevcut
 * izin geçmişinin listelenmesini sağlar.
 */

public record LeaveSummary(
        long id,
        LocalDate startDate,
        LocalDate endDate,
        String reason,
        String status,
        String staffNote,
        String createdAt,
        String decidedAt
) {

    public LeaveSummary {
        Objects.requireNonNull(startDate, "startDate");
        Objects.requireNonNull(endDate, "endDate");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(status, "status");
    }

    /** Veritabanındaki durum kodunu ekranda gösterilecek Türkçe etikete çevirir. */
    public String statusDisplayName() {
        return switch (status) {
            case "PENDING" -> "Beklemede";
            case "APPROVED" -> "Onaylandı";
            case "REJECTED" -> "Reddedildi";
            case "CANCELLED" -> "İptal Edildi";
            default -> status;
        };
    }
}