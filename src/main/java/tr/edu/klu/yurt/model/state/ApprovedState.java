package tr.edu.klu.yurt.model.state;

import tr.edu.klu.yurt.model.LeaveStatus;

/**
 * Somut durum: <b>Onaylandı</b> ({@code APPROVED}).
 *
 * <p>Nihai durumdur; onaylanmış bir izin talebi tekrar onaylanamaz, reddedilemez veya iptal
 * edilemez. Bu kısıt {@link LeaveRequestState} ortak davranışıyla sağlanır.
 */
public final class ApprovedState extends LeaveRequestState {

    @Override
    public LeaveStatus status() {
        return LeaveStatus.APPROVED;
    }
}
