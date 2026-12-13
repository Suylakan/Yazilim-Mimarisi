package tr.edu.klu.yurt.model.state;

import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.LeaveRequest;
import tr.edu.klu.yurt.model.LeaveStatus;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Somut durum: <b>Beklemede</b> ({@code PENDING}).
 *
 * <p>Personel tarafından onaylanabilir veya reddedilebilir; öğrenci tarafından iptal edilebilir.
 * Geçerli bir geçiş sonrası talep ilgili nihai duruma geçer.
 */
public final class PendingState extends LeaveRequestState {

    @Override
    public LeaveStatus status() {
        return LeaveStatus.PENDING;
    }

    @Override
    public boolean isFinal() {
        return false;
    }

    @Override
    public void approve(LeaveRequest request, long staffId, String staffNote, LocalDateTime decidedAt) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(decidedAt, "decidedAt");
        validateStaffId(staffId);
        request.applyTransition(transition(new ApprovedState(), staffId, staffNote, decidedAt));
    }

    @Override
    public void reject(LeaveRequest request, long staffId, String staffNote, LocalDateTime decidedAt) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(decidedAt, "decidedAt");
        validateStaffId(staffId);
        request.applyTransition(transition(new RejectedState(), staffId, staffNote, decidedAt));
    }

    @Override
    public void cancel(LeaveRequest request, LocalDateTime cancelledAt) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(cancelledAt, "cancelledAt");
        request.applyTransition(transition(new CancelledState(), null, null, cancelledAt));
    }

    private static void validateStaffId(long staffId) {
        if (staffId <= 0) {
            throw new ValidationException("Karar veren personel bilgisi geçersiz.");
        }
    }
}
