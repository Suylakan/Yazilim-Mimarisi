package tr.edu.klu.yurt.model;

/** Yurt personeli. */
public class Staff extends User {

    private final String title;

    public Staff(long id, String username, String email, String firstName, String lastName, String phone,
                 String title) {
        super(id, username, email, firstName, lastName, phone);
        this.title = title;
    }

    @Override
    public Role getRole() {
        return Role.STAFF;
    }

    /** Unvan (ör. "Yurt Müdürü"); girilmemişse {@code null}. */
    public String getTitle() {
        return title;
    }
}
