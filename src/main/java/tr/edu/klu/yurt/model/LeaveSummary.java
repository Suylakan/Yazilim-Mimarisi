package tr.edu.klu.yurt.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Personelin öğrenci detay ekranında izin geçmişini salt okunur görüntülemesi için kullanılan
 * özet kayıt ({@code leave_requests} tablosundan okunur, PRJ-2 B.4).
 *
 * <p>İzin oluşturma ve onay/red süreçleri {@link LeaveRequest} üzerinden yürür; bu kayıt yalnızca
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

    /**
     * Veritabanındaki durum kodunun Türkçe etiketi. Etiketler tek yerde, {@link LeaveStatus}'ta
     * tutulur; burada ayrı bir {@code switch} ile tekrar edilmez.
     */
    public String statusDisplayName() {
        return LeaveStatus.fromCode(status).getDisplayName();
    }
}