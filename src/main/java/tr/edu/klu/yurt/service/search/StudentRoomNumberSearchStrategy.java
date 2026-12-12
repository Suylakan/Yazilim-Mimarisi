package tr.edu.klu.yurt.service.search;

import tr.edu.klu.yurt.model.StudentOverview;

/**
 * Öğrencileri aktif olarak kaldıkları oda numarasına göre arayan somut Strategy sınıfı.
 * Henüz bir odaya yerleştirilmemiş öğrencilerde {@code roomNo} null olacağından güvenli şekilde
 * eşleşmeme ({@code false}) döner.
 */

public class StudentRoomNumberSearchStrategy implements StudentSearchStrategy {

    @Override
    public String getDisplayName() {
        return "Oda No";
    }

    @Override
    public boolean matches(StudentOverview item, String normalizedQuery) {
        return SearchStrategy.containsNormalized(item.roomNo(), normalizedQuery);
    }

    @Override
    public String toString() {
        return getDisplayName();
    }
}