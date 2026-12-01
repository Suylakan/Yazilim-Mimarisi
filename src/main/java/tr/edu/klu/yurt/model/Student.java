package tr.edu.klu.yurt.model;

import java.util.Objects;

/** Yurtta kalan öğrenci. */
public class Student extends User {

    private final String studentNo;
    private final String address;

    public Student(long id, String username, String email, String firstName, String lastName, String phone,
                   String studentNo, String address) {
        super(id, username, email, firstName, lastName, phone);
        this.studentNo = Objects.requireNonNull(studentNo, "studentNo");
        this.address = address;
    }

    @Override
    public Role getRole() {
        return Role.STUDENT;
    }

    public String getStudentNo() {
        return studentNo;
    }

    /** Adres; girilmemişse {@code null}. */
    public String getAddress() {
        return address;
    }
}
