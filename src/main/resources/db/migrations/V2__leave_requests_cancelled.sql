-- Şema v1 -> v2 göçü: izin taleplerine CANCELLED (İptal Edildi) durumu eklenir.
-- SQLite bir CHECK kısıtını ALTER TABLE ile değiştiremediği için tablo yeni kısıtla yeniden kurulur
-- ve mevcut kayıtlar aynı id'lerle kopyalanır. Başka hiçbir tablo leave_requests'e referans vermez.
-- Yorumlar ';' içermez (betik ';' ile bölünüyor).

CREATE TABLE leave_requests_v2 (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    student_id INTEGER NOT NULL REFERENCES students (user_id) ON DELETE CASCADE,
    start_date TEXT    NOT NULL,
    end_date   TEXT    NOT NULL,
    reason     TEXT    NOT NULL CHECK (length(trim(reason)) > 0),
    status     TEXT    NOT NULL DEFAULT 'PENDING'
                       CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    staff_note TEXT,
    decided_by INTEGER REFERENCES staff (user_id) ON DELETE SET NULL,
    created_at TEXT    NOT NULL DEFAULT (datetime('now', 'localtime')),
    decided_at TEXT,
    CHECK (start_date <= end_date),
    CHECK ((status = 'PENDING' AND decided_at IS NULL)
        OR (status <> 'PENDING' AND decided_at IS NOT NULL))
);

INSERT INTO leave_requests_v2
       (id, student_id, start_date, end_date, reason, status, staff_note, decided_by, created_at, decided_at)
SELECT id, student_id, start_date, end_date, reason, status, staff_note, decided_by, created_at, decided_at
  FROM leave_requests;

DROP TABLE leave_requests;

ALTER TABLE leave_requests_v2 RENAME TO leave_requests;

CREATE INDEX IF NOT EXISTS ix_leave_requests_student ON leave_requests (student_id);
CREATE INDEX IF NOT EXISTS ix_leave_requests_status ON leave_requests (status);
