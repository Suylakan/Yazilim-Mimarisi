package tr.edu.klu.yurt.service.search;

import tr.edu.klu.yurt.model.Room;

/** Odaları oda numarasına göre arayan somut Strategy sınıfı. */
public class RoomNumberSearchStrategy implements RoomSearchStrategy {

    @Override
    public String getDisplayName() {
        return "Oda No";
    }

    @Override
    public boolean matches(Room item, String normalizedQuery) {
        return SearchStrategy.containsNormalized(item.getRoomNo(), normalizedQuery);
    }

    @Override
    public String toString() {
        return getDisplayName();
    }
}