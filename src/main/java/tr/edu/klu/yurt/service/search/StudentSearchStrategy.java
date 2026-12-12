package tr.edu.klu.yurt.service.search;

import tr.edu.klu.yurt.model.StudentOverview;

/**
 * Personelin öğrenci listesinde kullandığı arama stratejilerinin ortak arayüzü
 * (ad, soyad, öğrenci numarası, oda numarası — PRJ-2 B.3).
 */

public interface StudentSearchStrategy extends SearchStrategy<StudentOverview> {
}