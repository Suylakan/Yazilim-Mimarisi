package tr.edu.klu.yurt.model;

import tr.edu.klu.yurt.model.state.LeaveRequestState;
import tr.edu.klu.yurt.model.state.PendingState;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Öğrenci izin talebi kaydı ({@code leave_requests} tablosunun karşılığı, PRJ-2 A.5–A.8, B.10–B.12).
 *
 * <p><b>State deseninin bağlam (Context) sınıfıdır:</b> mevcut durumunu {@link LeaveRequestState}
 * üzerinden tutar; {@link #approve}, {@link #reject} ve {@link #cancel} çağrılarını doğrudan
 * durum nesnesine devreder.
 */
public class LeaveRequest {

    private final long id;
    private final long studentId;
    private final String studentNo;
    private final String studentFullName;
    private final String roomLabel;
    private final LocalDate startDate;
    private final LocalDate endDate;
    private final String reason;
    private LeaveRequestState state;
    private String staffNote;
    private Long decidedBy;
    private String decidedByName;
    private final LocalDateTime createdAt;
    private LocalDateTime decidedAt;

    /** Yeni bir beklemedeki izin talebi oluştururken kullanılan kısa kurucu. */
    public LeaveRequest(long studentId, LocalDate startDate, LocalDate endDate, String reason) {
        this(0, studentId, null, null, null, startDate, endDate, reason,
                new PendingState(), null, null, null, null, null);
    }

    /** Veritabanından öğrenci, oda ve karar bilgileriyle birlikte okunan tam kurucu. */
    public LeaveRequest(long id, long studentId, String studentNo, String studentFullName,
                        String roomLabel, LocalDate startDate, LocalDate endDate, String reason,
                        LeaveRequestState state, String staffNote, Long decidedBy, String decidedByName,
                        LocalDateTime createdAt, LocalDateTime decidedAt) {
        this.id = id;
        this.studentId = studentId;
        this.studentNo = studentNo;
        this.studentFullName = studentFullName;
        this.roomLabel = roomLabel;
        this.startDate = Objects.requireNonNull(startDate, "startDate");
        this.endDate = Objects.requireNonNull(endDate, "endDate");
        this.reason = Objects.requireNonNull(reason, "reason");
        this.state = Objects.requireNonNull(state, "state");
        this.staffNote = staffNote;
        this.decidedBy = decidedBy;
        this.decidedByName = decidedByName;
        this.createdAt = createdAt;
        this.decidedAt = decidedAt;
    }

    // ------------------------------------------------------------------
    // State desenine devredilen durum geçişleri
    // ------------------------------------------------------------------

    /** Talebi onaylama işlemini mevcut durum nesnesine devreder. */
    public void approve(long staffId, String staffNote, LocalDateTime decidedAt) {
        state.approve(this, staffId, staffNote, decidedAt);
    }

    /** Talebi reddetme işlemini mevcut durum nesnesine devreder. */
    public void reject(long staffId, String staffNote, LocalDateTime decidedAt) {
        state.reject(this, staffId, staffNote, decidedAt);
    }

    /** Talebi iptal etme işlemini mevcut durum nesnesine devreder. */
    public void cancel(LocalDateTime cancelledAt) {
        state.cancel(this, cancelledAt);
    }

    /**
     * Yalnızca {@link LeaveRequestState} alt sınıflarının ürettiği {@link LeaveRequestState.Transition}
     * kaydıyla durumu ve karar alanlarını günceller.
     */
    public void applyTransition(LeaveRequestState.Transition transition) {
        Objects.requireNonNull(transition, "transition");
        this.state = transition.nextState();
        this.decidedBy = transition.decidedBy();
        this.staffNote = transition.staffNote();
        this.decidedAt = transition.decidedAt();
        this.decidedByName = null;
    }

    // ------------------------------------------------------------------
    // Erişimciler ve yardımcı metotlar
    // ------------------------------------------------------------------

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

    /** Öğrencinin aktif oda etiketi (ör. "A Blok - 101"); yerleşimi yoksa {@code null}. */
    public String getRoomLabel() {
        return roomLabel;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public String getReason() {
        return reason;
    }

    public LeaveRequestState getState() {
        return state;
    }

    public LeaveStatus getStatus() {
        return state.status();
    }

    /** Arayüzde gösterilecek Türkçe durum etiketi. */
    public String getStatusDisplayName() {
        return state.getDisplayName();
    }

    /** Talep hâlâ beklemedeyse (nihai duruma geçmemişse) {@code true}. */
    public boolean isPending() {
        return !state.isFinal();
    }

    /** Talep sonuçlanmışsa (onaylandı, reddedildi veya iptal edildi) {@code true}. */
    public boolean isFinal() {
        return state.isFinal();
    }

    public String getStaffNote() {
        return staffNote;
    }

    public Long getDecidedBy() {
        return decidedBy;
    }

    public String getDecidedByName() {
        return decidedByName;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getDecidedAt() {
        return decidedAt;
    }

    /** Başlangıç ve bitiş günleri dahil toplam izin günü sayısı. */
    public long getDayCount() {
        return ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }

    /** İzin bitiş tarihi verilen günden önceyse {@code true} (geçmiş izin filtresi). */
    public boolean isPast(LocalDate referenceDate) {
        Objects.requireNonNull(referenceDate, "referenceDate");
        return endDate.isBefore(referenceDate);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof LeaveRequest other)) {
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
        return "LeaveRequest{id=" + id + ", studentId=" + studentId
                + ", startDate=" + startDate + ", endDate=" + endDate
                + ", status=" + getStatus() + "}";
    }
}
