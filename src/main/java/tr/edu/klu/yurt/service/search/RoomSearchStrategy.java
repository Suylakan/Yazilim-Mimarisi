package tr.edu.klu.yurt.service.search;

import tr.edu.klu.yurt.model.Room;

/**
 * Personelin oda listesinde kullandığı arama stratejilerinin ortak arayüzü
 * (oda numarası, bina adı — PRJ-2 B.6).
 */

public interface RoomSearchStrategy extends SearchStrategy<Room> {
}