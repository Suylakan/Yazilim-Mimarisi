package tr.edu.klu.yurt.service.search;

import java.util.List;
import java.util.Locale;

/**
 * Arama kriterlerini birbirinin yerine geçebilir stratejiler olarak modelleyen genel
 * <b>Strategy</b> arayüzü.
 *
 * <p><b>Problem:</b> Öğrenci (ad, soyad, öğrenci no, oda no) ve oda (oda no, bina) aramaları tek
 * bir metot içinde {@code if-else} veya {@code switch} dallarıyla yazılsaydı, her yeni arama
 * kriterinde mevcut servis sınıfı değiştirilmek zorunda kalır (Open/Closed prensibi ihlali) ve
 * kod büyüdükçe bakımı zorlaşırdı.
 *
 * <p><b>Çözüm:</b> Her arama kriteri bu arayüzü uygulayan bağımsız bir somut strateji sınıfı
 * olarak tanımlanır. Servis ve arayüz katmanı yalnızca bu soyut türe bağımlıdır; yeni bir arama
 * kriteri eklemek için mevcut sınıflara dokunmadan yeni bir strateji sınıfı eklemek yeterlidir.
 *
 * @param <T> üzerinde arama yapılan öğe türü
 */

public interface SearchStrategy<T> {

    /** Türkçe büyük/küçük harf dönüşümleri için yerel ayar (İ/i, I/ı doğruluğu). */
    Locale TURKISH = Locale.forLanguageTag("tr-TR");

    /** Arayüzdeki arama kriteri seçim kutusunda (ComboBox) gösterilecek Türkçe ad. */
    String getDisplayName();

    /** Verilen öğenin, boşlukları temizlenmiş ve küçük harfe çevrilmiş sorguyla eşleşip eşleşmediği. */
    boolean matches(T item, String normalizedQuery);

    /**
     * Verilen listeyi bu stratejiye göre filtreler.
     * Arama metni boşsa tüm öğeleri olduğu gibi döndürür.
     */
    default List<T> search(List<T> items, String query) {
        if (query == null || query.isBlank()) {
            return List.copyOf(items);
        }
        String normalizedQuery = normalize(query);
        return items.stream()
                .filter(item -> matches(item, normalizedQuery))
                .toList();
    }

    /** Metni boşluklarından arındırıp Türkçe kurallarına göre küçük harfe çevirir. */
    static String normalize(String text) {
        return text.strip().toLowerCase(TURKISH);
    }

    /** Alan değeri null değilse, normalize edilmiş sorguyu içerip içermediğini kontrol eder. */
    static boolean containsNormalized(String fieldValue, String normalizedQuery) {
        if (fieldValue == null || fieldValue.isBlank()) {
            return false;
        }
        return fieldValue.toLowerCase(TURKISH).contains(normalizedQuery);
    }
}