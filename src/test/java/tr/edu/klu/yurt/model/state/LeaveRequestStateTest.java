package tr.edu.klu.yurt.model.state;

import org.junit.jupiter.api.Test;
import tr.edu.klu.yurt.exception.ValidationException;
import tr.edu.klu.yurt.model.LeaveRequest;
import tr.edu.klu.yurt.model.LeaveStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link LeaveRequestState} (State deseni) durum geçişlerini ve nihai durum kısıtlarını doğrular.
 */
class LeaveRequestStateTest {

    private static final LocalDate START = LocalDate.of(2026, 12, 20);
    private static final LocalDate END = LocalDate.of(2026, 12, 22);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 13, 10, 30, 0);

    @Test
    void newRequestStartsInPendingState() {
        LeaveRequest request = pendingRequest();

        assertInstanceOf(PendingState.class, request.getState());
        assertEquals(LeaveStatus.PENDING, request.getStatus());
        assertEquals("Beklemede", request.getStatusDisplayName());
        assertTrue(request.isPending());
        assertFalse(request.isFinal());
        assertNull(request.getDecidedBy());
        assertNull(request.getDecidedAt());
        assertNull(request.getStaffNote());
    }

    @Test
    void pendingRequestCanBeApproved() {
        LeaveRequest request = pendingRequest();

        request.approve(2L, "  İyi yolculuklar  ", NOW);

        assertInstanceOf(ApprovedState.class, request.getState());
        assertEquals(LeaveStatus.APPROVED, request.getStatus());
        assertEquals("Onaylandı", request.getStatusDisplayName());
        assertFalse(request.isPending());
        assertTrue(request.isFinal());
        assertEquals(2L, request.getDecidedBy());
        assertEquals("İyi yolculuklar", request.getStaffNote());
        assertEquals(NOW, request.getDecidedAt());
    }

    @Test
    void pendingRequestCanBeRejectedAndBlankNoteBecomesNull() {
        LeaveRequest request = pendingRequest();

        request.reject(2L, "   ", NOW);

        assertInstanceOf(RejectedState.class, request.getState());
        assertEquals(LeaveStatus.REJECTED, request.getStatus());
        assertEquals("Reddedildi", request.getStatusDisplayName());
        assertTrue(request.isFinal());
        assertEquals(2L, request.getDecidedBy());
        assertNull(request.getStaffNote());
        assertEquals(NOW, request.getDecidedAt());
    }

    @Test
    void pendingRequestCanBeCancelledByStudent() {
        LeaveRequest request = pendingRequest();

        request.cancel(NOW);

        assertInstanceOf(CancelledState.class, request.getState());
        assertEquals(LeaveStatus.CANCELLED, request.getStatus());
        assertEquals("İptal Edildi", request.getStatusDisplayName());
        assertTrue(request.isFinal());
        assertNull(request.getDecidedBy());
        assertNull(request.getStaffNote());
        assertEquals(NOW, request.getDecidedAt());
    }

    @Test
    void approveAndRejectRequireValidStaffId() {
        LeaveRequest request = pendingRequest();

        assertThrows(ValidationException.class, () -> request.approve(0L, null, NOW));
        assertThrows(ValidationException.class, () -> request.reject(-1L, null, NOW));
        assertEquals(LeaveStatus.PENDING, request.getStatus());
    }

    @Test
    void approvedRequestRejectsFurtherTransitions() {
        LeaveRequest request = pendingRequest();
        request.approve(2L, "Onay", NOW);

        LocalDateTime later = NOW.plusHours(1);
        assertThrows(ValidationException.class, () -> request.approve(3L, "Tekrar", later));
        assertThrows(ValidationException.class, () -> request.reject(3L, "Vazgeçtim", later));
        assertThrows(ValidationException.class, () -> request.cancel(later));

        assertEquals(LeaveStatus.APPROVED, request.getStatus());
        assertEquals(2L, request.getDecidedBy());
        assertEquals("Onay", request.getStaffNote());
        assertEquals(NOW, request.getDecidedAt());
    }

    @Test
    void rejectedRequestRejectsFurtherTransitions() {
        LeaveRequest request = pendingRequest();
        request.reject(2L, "Eksik bilgi", NOW);

        LocalDateTime later = NOW.plusHours(1);
        assertThrows(ValidationException.class, () -> request.approve(3L, "Onay", later));
        assertThrows(ValidationException.class, () -> request.reject(3L, "Tekrar", later));
        assertThrows(ValidationException.class, () -> request.cancel(later));

        assertEquals(LeaveStatus.REJECTED, request.getStatus());
        assertEquals("Eksik bilgi", request.getStaffNote());
    }

    @Test
    void cancelledRequestRejectsFurtherTransitions() {
        LeaveRequest request = pendingRequest();
        request.cancel(NOW);

        LocalDateTime later = NOW.plusHours(1);
        assertThrows(ValidationException.class, () -> request.approve(2L, "Onay", later));
        assertThrows(ValidationException.class, () -> request.reject(2L, "Red", later));
        assertThrows(ValidationException.class, () -> request.cancel(later));

        assertEquals(LeaveStatus.CANCELLED, request.getStatus());
        assertNull(request.getDecidedBy());
    }

    @Test
    void statusEnumMapsCodesToConcreteStatesWithoutSwitch() {
        assertInstanceOf(PendingState.class, LeaveStatus.fromCode("PENDING").toState());
        assertInstanceOf(ApprovedState.class, LeaveStatus.fromCode("APPROVED").toState());
        assertInstanceOf(RejectedState.class, LeaveStatus.fromCode("REJECTED").toState());
        assertInstanceOf(CancelledState.class, LeaveStatus.fromCode("CANCELLED").toState());
        assertEquals("İptal Edildi", LeaveStatus.CANCELLED.getDisplayName());
        assertThrows(IllegalArgumentException.class, () -> LeaveStatus.fromCode("UNKNOWN"));
    }

    @Test
    void calculatesInclusiveDayCountAndPastCheck() {
        LeaveRequest multiDay = new LeaveRequest(1L, START, END, "Aile ziyareti");
        assertEquals(3L, multiDay.getDayCount());
        assertFalse(multiDay.isPast(END));
        assertTrue(multiDay.isPast(END.plusDays(1)));

        LeaveRequest singleDay = new LeaveRequest(1L, START, START, "Hastane randevusu");
        assertEquals(1L, singleDay.getDayCount());
    }

    private static LeaveRequest pendingRequest() {
        return new LeaveRequest(1L, START, END, "Aile ziyareti");
    }
}
