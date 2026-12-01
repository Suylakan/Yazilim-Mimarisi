package tr.edu.klu.yurt.model;

/** Sistemdeki kullanıcı rolleri. Veritabanında {@link #name()} değeri saklanır. */
public enum Role {

    STUDENT("Öğrenci"),
    STAFF("Personel");

    private final String displayName;

    Role(String displayName) {
        this.displayName = displayName;
    }

    /** Arayüzde gösterilen Türkçe ad. */
    public String getDisplayName() {
        return displayName;
    }
}
