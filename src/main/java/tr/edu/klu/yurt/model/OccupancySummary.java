package tr.edu.klu.yurt.model;

import java.util.Locale;

/**
 * Yurt genelindeki oda ve yatak doluluk özetini taşıyan salt okunur kayıt (PRJ-2 B.13).
 */

public record OccupancySummary(
        int totalRooms,
        int fullRooms,
        int totalCapacity,
        int occupiedBeds
) {

    /** Boş yatak sayısı (negatif değer dönmez). */
    public int availableBeds() {
        return Math.max(0, totalCapacity - occupiedBeds);
    }

    /** Yüzdelik doluluk oranı (0 ile 100 arası). */
    public double occupancyRatePercent() {
        if (totalCapacity <= 0) {
            return 0.0;
        }
        return (occupiedBeds * 100.0) / totalCapacity;
    }

    /** Ekranda gösterim için Türkçe biçimli yüzde (ör. "%41,7"). */
    public String formattedRate() {
        return String.format(Locale.forLanguageTag("tr-TR"), "%%%.1f", occupancyRatePercent());
    }
}