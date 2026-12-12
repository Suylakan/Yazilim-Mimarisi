package tr.edu.klu.yurt.service.search;

import tr.edu.klu.yurt.model.StudentOverview;

/** Öğrencileri öğrenci numarasına göre arayan somut Strategy sınıfı. */
public class StudentNumberSearchStrategy implements StudentSearchStrategy {

    @Override
    public String getDisplayName() {
        return "Öğrenci No";
    }

    @Override
    public boolean matches(StudentOverview item, String normalizedQuery) {
        return SearchStrategy.containsNormalized(item.student().getStudentNo(), normalizedQuery);
    }

    @Override
    public String toString() {
        return getDisplayName();
    }
}