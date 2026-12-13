package tr.edu.klu.yurt.model.state;

import tr.edu.klu.yurt.model.LeaveStatus;

/**
 * Somut durum: <b>İptal Edildi</b> ({@code CANCELLED}).
 *
 * <p>Öğrencinin beklemedeki talebini geri çekmesiyle ulaşılır. Nihai durumdur; iptal edilen
 * talep sonradan onaylanamaz, reddedilemez veya yeniden iptal edilemez.
 */
public final class CancelledState extends LeaveRequestState {

    @Override
    public LeaveStatus status() {
        return LeaveStatus.CANCELLED;
    }
}
