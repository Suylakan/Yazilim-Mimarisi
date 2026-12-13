package tr.edu.klu.yurt.event;

import tr.edu.klu.yurt.model.LeaveRequest;

import java.util.Objects;

/**
 * Bir izin talebi yaşam döngüsü olayını taşıyan değişmez (immutable) veri kaydı.
 *
 * <p><b>Observer</b> deseninde {@link LeaveRequestEventPublisher} tarafından abonelere
 * ({@link LeaveRequestObserver}) iletilir.
 *
 * @param type    gerçekleşen olayın türü
 * @param request olayın ilgili olduğu güncel izin talebi
 */
public record LeaveRequestEvent(Type type, LeaveRequest request) {

    public LeaveRequestEvent {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(request, "request");
    }

    /** İzin talebi üzerinde gerçekleşebilecek olay türleri. */
    public enum Type {
        CREATED("Yeni izin talebi oluşturuldu"),
        APPROVED("İzin talebi onaylandı"),
        REJECTED("İzin talebi reddedildi"),
        CANCELLED("İzin talebi iptal edildi");

        private final String description;

        Type(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }
}
