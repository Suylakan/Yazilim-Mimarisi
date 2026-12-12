package tr.edu.klu.yurt.service.search;

import tr.edu.klu.yurt.model.Room;

/** Odaları bağlı oldukları bina / blok adına göre arayan somut Strategy sınıfı. */
public class RoomBuildingSearchStrategy implements RoomSearchStrategy {

    @Override
    public String getDisplayName() {
        return "Bina";
    }

    @Override
    public boolean matches(Room item, String normalizedQuery) {
        return SearchStrategy.containsNormalized(item.getBuildingName(), normalizedQuery);
    }

    @Override
    public String toString() {
        return getDisplayName();
    }
}