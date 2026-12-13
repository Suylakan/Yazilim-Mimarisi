package tr.edu.klu.yurt.event;

import org.junit.jupiter.api.Test;
import tr.edu.klu.yurt.model.LeaveRequest;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@link LeaveRequestEventPublisher} (Observer deseni) abonelik ve bildirim davranışını doğrular. */
class LeaveRequestEventPublisherTest {

    private static final LeaveRequest SAMPLE = new LeaveRequest(
            1L, LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 22), "Aile ziyareti");

    @Test
    void notifiesAllSubscribedObserversAndSkipsDuplicates() {
        LeaveRequestEventPublisher publisher = new LeaveRequestEventPublisher();
        List<LeaveRequestEvent> receivedFirst = new ArrayList<>();
        List<LeaveRequestEvent> receivedSecond = new ArrayList<>();

        LeaveRequestObserver first = receivedFirst::add;
        publisher.subscribe(first);
        publisher.subscribe(first); // Aynı gözlemci ikinci kez eklenmemeli
        publisher.subscribe(receivedSecond::add);

        assertEquals(2, publisher.observerCount());

        LeaveRequestEvent event = new LeaveRequestEvent(LeaveRequestEvent.Type.CREATED, SAMPLE);
        publisher.publish(event);

        assertEquals(List.of(event), receivedFirst);
        assertEquals(List.of(event), receivedSecond);
    }

    @Test
    void unsubscribedObserverStopsReceivingEvents() {
        LeaveRequestEventPublisher publisher = new LeaveRequestEventPublisher();
        List<LeaveRequestEvent> received = new ArrayList<>();
        LeaveRequestObserver observer = received::add;

        publisher.subscribe(observer);
        publisher.unsubscribe(observer);

        publisher.publish(new LeaveRequestEvent(LeaveRequestEvent.Type.APPROVED, SAMPLE));

        assertEquals(0, publisher.observerCount());
        assertTrue(received.isEmpty());
    }

    @Test
    void failingObserverDoesNotBlockOtherObservers() {
        LeaveRequestEventPublisher publisher = new LeaveRequestEventPublisher();
        List<LeaveRequestEvent> received = new ArrayList<>();

        publisher.subscribe(event -> {
            throw new IllegalStateException("Test hatası");
        });
        publisher.subscribe(received::add);

        LeaveRequestEvent event = new LeaveRequestEvent(LeaveRequestEvent.Type.CANCELLED, SAMPLE);
        publisher.publish(event);

        assertEquals(List.of(event), received);
    }
}
