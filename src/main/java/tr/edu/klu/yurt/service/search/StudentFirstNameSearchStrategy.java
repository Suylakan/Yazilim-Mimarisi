package tr.edu.klu.yurt.service.search;

import tr.edu.klu.yurt.model.StudentOverview;

/** Öğrencileri adına göre arayan somut Strategy sınıfı. */
public class StudentFirstNameSearchStrategy implements StudentSearchStrategy {

    @Override
    public String getDisplayName() {
        return "Ad";
    }

    @Override
    public boolean matches(StudentOverview item, String normalizedQuery) {
        return SearchStrategy.containsNormalized(item.student().getFirstName(), normalizedQuery);
    }

    @Override
    public String toString() {
        return getDisplayName();
    }
}