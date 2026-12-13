package tr.edu.klu.yurt.model.state;

import tr.edu.klu.yurt.model.LeaveStatus;

/**
 * Somut durum: <b>Reddedildi</b> ({@code REJECTED}).
 *
 * <p>Nihai durumdur; reddedilmiş bir izin talebi sonradan onaylanamaz, tekrar reddedilemez veya
 * iptal edilemez.
 */
public final class RejectedState extends LeaveRequestState {

    @Override
    public LeaveStatus status() {
        return LeaveStatus.REJECTED;
    }
}
