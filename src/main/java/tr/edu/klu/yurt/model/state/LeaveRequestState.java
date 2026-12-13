package tr.edu.klu.yurt.model.state;

import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.LeaveRequest;
import tr.edu.klu.yurt.model.LeaveStatus;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * İzin talebi durumlarının ortak soyut sınıfı — <b>State</b> deseni ve soyut sınıf gereksinimi.
 *
 * <p><b>Problem:</b> Bir izin talebinin onaylanıp onaylanamayacağı, reddedilip reddedilemeyeceği
 * veya öğrenci tarafından iptal edilip edilemeyeceği mevcut durumuna bağlıdır. Bu kontrol
 * {@code if/switch} bloklarıyla servis ve arayüz metotlarına dağılsaydı yeni bir durum eklemek
 * her metodu değiştirmeyi gerektirir ve geçersiz durum geçişleri kolayca gözden kaçardı.
 *
 * <p><b>Çözüm:</b> {@link LeaveRequest} (context) tüm durum geçişi işlemlerini mevcut
 * {@code LeaveRequestState} nesnesine devreder. Bu soyut sınıf sonuçlanmış durumlar için ortak
 * reddetme davranışını, Türkçe etiket erişimini ve geçiş kaydı ({@link Transition}) üretimini
 * tanımlar; yalnızca {@link PendingState} geçerli geçişleri ({@code approve}, {@code reject},
 * {@code cancel}) uygular.
 */
public abstract class LeaveRequestState {

    /** Bu durumun veritabanı ve etiket karşılığı olan {@link LeaveStatus} sabiti. */
    public abstract LeaveStatus status();

    /** Arayüzde gösterilecek Türkçe durum etiketi. */
    public final String getDisplayName() {
        return status().getDisplayName();
    }

    /**
     * Durumun nihai olup olmadığını bildirir; nihai durumdaki taleplerde yeni geçiş yapılamaz.
     * Yalnızca {@link PendingState} bu metodu {@code false} döndürecek şekilde ezer.
     */
    public boolean isFinal() {
        return true;
    }

    /** Talebi onaylar; varsayılan davranış nihai durumlarda geçişi engellemektir. */
    public void approve(LeaveRequest request, long staffId, String staffNote, LocalDateTime decidedAt) {
        throw alreadyDecided("onaylanamaz");
    }

    /** Talebi reddeder; varsayılan davranış nihai durumlarda geçişi engellemektir. */
    public void reject(LeaveRequest request, long staffId, String staffNote, LocalDateTime decidedAt) {
        throw alreadyDecided("reddedilemez");
    }

    /** Talebi iptal eder; varsayılan davranış nihai durumlarda geçişi engellemektir. */
    public void cancel(LeaveRequest request, LocalDateTime cancelledAt) {
        throw alreadyDecided("iptal edilemez");
    }

    /** Sonuçlanmış bir talebe tekrar işlem yapılmak istendiğinde fırlatılacak hata. */
    protected final ValidationException alreadyDecided(String attemptedAction) {
        return new ValidationException(
                "Bu izin talebi zaten \"" + getDisplayName() + "\" durumunda; " + attemptedAction + ".");
    }

    /** Boş veya yalnızca boşluk içeren notları {@code null} olarak sadeleştirir. */
    protected static String normalizeNote(String note) {
        if (note == null) {
            return null;
        }
        String trimmed = note.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** Yalnızca {@code LeaveRequestState} alt sınıflarının üretebileceği durum geçişi kaydı. */
    protected final Transition transition(LeaveRequestState nextState, Long decidedBy,
                                          String staffNote, LocalDateTime decidedAt) {
        return new Transition(nextState, decidedBy, normalizeNote(staffNote), decidedAt);
    }

    /**
     * Bir durum geçişinin ürettiği yeni durum ve karar verileri. Kurucusu gizli olduğu için
     * dış katmanlar {@link LeaveRequest} durumunu doğrudan değiştiremez.
     */
    public static final class Transition {

        private final LeaveRequestState nextState;
        private final Long decidedBy;
        private final String staffNote;
        private final LocalDateTime decidedAt;

        private Transition(LeaveRequestState nextState, Long decidedBy,
                           String staffNote, LocalDateTime decidedAt) {
            this.nextState = Objects.requireNonNull(nextState, "nextState");
            this.decidedBy = decidedBy;
            this.staffNote = staffNote;
            this.decidedAt = Objects.requireNonNull(decidedAt, "decidedAt");
        }

        public LeaveRequestState nextState() {
            return nextState;
        }

        public Long decidedBy() {
            return decidedBy;
        }

        public String staffNote() {
            return staffNote;
        }

        public LocalDateTime decidedAt() {
            return decidedAt;
        }
    }
}
