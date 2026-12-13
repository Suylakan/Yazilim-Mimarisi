package tr.edu.klu.yurt.model;

import tr.edu.klu.yurt.model.state.ApprovedState;
import tr.edu.klu.yurt.model.state.CancelledState;
import tr.edu.klu.yurt.model.state.LeaveRequestState;
import tr.edu.klu.yurt.model.state.PendingState;
import tr.edu.klu.yurt.model.state.RejectedState;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * İzin taleplerinin yaşam döngüsü durumları ({@code leave_requests.status} sütunu).
 *
 * <p>Her durum sabiti kendi Türkçe etiketini ve karşılık gelen {@link LeaveRequestState}
 * nesnesinin üreticisini taşır; böylece veritabanı kodundan durum nesnesine dönüşüm
 * {@code if/switch} dallanması olmadan yapılır.
 */
public enum LeaveStatus {

    PENDING("Beklemede", PendingState::new),
    APPROVED("Onaylandı", ApprovedState::new),
    REJECTED("Reddedildi", RejectedState::new),
    CANCELLED("İptal Edildi", CancelledState::new);

    private final String displayName;
    private final Supplier<LeaveRequestState> stateSupplier;

    LeaveStatus(String displayName, Supplier<LeaveRequestState> stateSupplier) {
        this.displayName = displayName;
        this.stateSupplier = stateSupplier;
    }

    /** Arayüzde gösterilecek Türkçe durum adı. */
    public String getDisplayName() {
        return displayName;
    }

    /** Bu duruma karşılık gelen somut {@link LeaveRequestState} örneğini döndürür. */
    public LeaveRequestState toState() {
        return stateSupplier.get();
    }

    /** Veritabanındaki durum kodunu {@link LeaveStatus} değerine çevirir. */
    public static LeaveStatus fromCode(String code) {
        Objects.requireNonNull(code, "code");
        try {
            return LeaveStatus.valueOf(code.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Bilinmeyen izin talebi durumu: " + code, e);
        }
    }
}
