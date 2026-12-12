package tr.edu.klu.yurt.service.search;

import tr.edu.klu.yurt.model.StudentOverview;

/** Öğrencileri soyadına göre arayan somut Strategy sınıfı. */
public class StudentLastNameSearchStrategy implements StudentSearchStrategy {

    @Override
    public String getDisplayName() {
        return "Soyad";
    }

    @Override
    public boolean matches(StudentOverview item, String normalizedQuery) {
        return SearchStrategy.containsNormalized(item.student().getLastName(), normalizedQuery);
    }

    @Override
    public String toString() {
        return getDisplayName();
    }
}