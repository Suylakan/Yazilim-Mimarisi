package tr.edu.klu.yurt.dao;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tr.edu.klu.yurt.config.DemoDataSeeder;
import tr.edu.klu.yurt.config.TestDatabase;
import tr.edu.klu.yurt.model.LeaveRequest;
import tr.edu.klu.yurt.model.LeaveStatus;
import tr.edu.klu.yurt.model.Placement;
import tr.edu.klu.yurt.model.User;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@link LeaveRequestDao} CRUD, durum güncelleme, çakışma ve tarih aralığı sorgularını doğrular. */
class LeaveRequestDaoTest {

    @TempDir
    Path tempDir;

    private TestDatabase database;
    private LeaveRequestDao leaveRequestDao;
    private PlacementDao placementDao;
    private long studentId;
    private long staffId;

    @BeforeEach
    void setUp() {
        database = TestDatabase.create(tempDir);
        new DemoDataSeeder(database).seedIfEmpty();
        leaveRequestDao = new LeaveRequestDao(database);
        placementDao = new PlacementDao(database);

        UserDao userDao = new UserDao(database);
        List<User> users = userDao.findAll();
        studentId = users.stream().filter(u -> "ogrenci1".equals(u.getUsername())).findFirst().orElseThrow().getId();
        staffId = users.stream().filter(u -> "personel".equals(u.getUsername())).findFirst().orElseThrow().getId();
    }

    @Test
    void insertsReadsWithRoomLabelAndUpdatesDecision() {
        database.inTransaction(conn ->
                placementDao.insert(conn, new Placement(0, studentId, 1L, LocalDate.of(2026, 9, 1), null)));

        LeaveRequest newRequest = new LeaveRequest(
                studentId, LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 23), "Aile ziyareti");
        long id = database.inTransaction(conn -> leaveRequestDao.insert(conn, newRequest));

        LeaveRequest loaded = leaveRequestDao.findById(id).orElseThrow();
        assertEquals("2024010001", loaded.getStudentNo());
        assertEquals("Ahmet Kaya", loaded.getStudentFullName());
        assertEquals("A Blok - 101", loaded.getRoomLabel());
        assertEquals(LeaveStatus.PENDING, loaded.getStatus());
        assertNotNull(loaded.getCreatedAt());
        assertNull(loaded.getDecidedAt());

        LocalDateTime decidedAt = LocalDateTime.of(2026, 12, 13, 14, 0, 0);
        loaded.approve(staffId, "Onaylandı", decidedAt);
        boolean updated = database.inTransaction(conn -> leaveRequestDao.updateDecision(conn, loaded));
        assertTrue(updated);

        LeaveRequest afterApprove = leaveRequestDao.findById(id).orElseThrow();
        assertEquals(LeaveStatus.APPROVED, afterApprove.getStatus());
        assertEquals("Onaylandı", afterApprove.getStaffNote());
        assertEquals(staffId, afterApprove.getDecidedBy());
        assertEquals("Ayşe Yılmaz", afterApprove.getDecidedByName());
        assertEquals(decidedAt, afterApprove.getDecidedAt());

        // İkinci kez updateDecision artık PENDING olmadığı için false dönmeli
        boolean secondUpdate = database.inTransaction(conn -> leaveRequestDao.updateDecision(conn, afterApprove));
        assertFalse(secondUpdate);
    }

    @Test
    void supportsCancelledStatusAndIgnoresItInOverlapCheck() {
        long id = database.inTransaction(conn -> leaveRequestDao.insert(conn, new LeaveRequest(
                studentId, LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 22), "Kişisel iş")));

        Optional<LeaveRequest> overlapWhilePending = database.inTransaction(conn ->
                leaveRequestDao.findOverlappingActiveRequest(
                        conn, studentId, LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 25)));
        assertTrue(overlapWhilePending.isPresent());

        LeaveRequest loaded = leaveRequestDao.findById(id).orElseThrow();
        loaded.cancel(LocalDateTime.of(2026, 12, 13, 15, 0, 0));
        boolean updated = database.inTransaction(conn -> leaveRequestDao.updateDecision(conn, loaded));
        assertTrue(updated);

        LeaveRequest cancelled = leaveRequestDao.findById(id).orElseThrow();
        assertEquals(LeaveStatus.CANCELLED, cancelled.getStatus());
        assertEquals("İptal Edildi", cancelled.getStatusDisplayName());
        assertNull(cancelled.getDecidedBy());
        assertNotNull(cancelled.getDecidedAt());

        Optional<LeaveRequest> overlapAfterCancel = database.inTransaction(conn ->
                leaveRequestDao.findOverlappingActiveRequest(
                        conn, studentId, LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 25)));
        assertTrue(overlapAfterCancel.isEmpty());
    }

    @Test
    void findsOnlyApprovedRequestsOverlappingDateRange() {
        long approvedId = database.inTransaction(conn -> leaveRequestDao.insert(conn, new LeaveRequest(
                studentId, LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 24), "Onaylı izin")));
        database.inTransaction(conn -> leaveRequestDao.insert(conn, new LeaveRequest(
                studentId, LocalDate.of(2026, 12, 26), LocalDate.of(2026, 12, 28), "Bekleyen izin")));

        LeaveRequest toApprove = leaveRequestDao.findById(approvedId).orElseThrow();
        toApprove.approve(staffId, null, LocalDateTime.of(2026, 12, 13, 16, 0, 0));
        database.inTransaction(conn -> leaveRequestDao.updateDecision(conn, toApprove));

        List<LeaveRequest> overlapping = leaveRequestDao.findApprovedOverlapping(
                LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 30));
        assertEquals(1, overlapping.size());
        assertEquals(approvedId, overlapping.get(0).getId());

        List<LeaveRequest> outside = leaveRequestDao.findApprovedOverlapping(
                LocalDate.of(2026, 12, 25), LocalDate.of(2026, 12, 30));
        assertTrue(outside.isEmpty());
        assertEquals(1L, leaveRequestDao.countByStatus(LeaveStatus.PENDING));
        assertEquals(1L, leaveRequestDao.countByStatus(LeaveStatus.APPROVED));
    }
}
