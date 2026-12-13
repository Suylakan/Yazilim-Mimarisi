-- Yurt Yönetim Sistemi - veritabanı şeması (SQLite)
-- Uygulama ilk açılışta bu dosyayı çalıştırır (bkz. SchemaInitializer).
-- Kurallar: ifadeler ';' ile biter; yorum satırları '--' ile başlar ve ';' içermez.
-- Tarihler ISO-8601 metin olarak tutulur: tarih 'yyyy-MM-dd', zaman 'yyyy-MM-dd HH:mm:ss'.

-- Tüm kullanıcıların ortak bilgileri. role sütunu Öğrenci / Personel ayrımını yapar.
CREATE TABLE IF NOT EXISTS users (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    username      TEXT    NOT NULL UNIQUE COLLATE NOCASE,
    email         TEXT    NOT NULL UNIQUE COLLATE NOCASE,
    password_hash TEXT    NOT NULL,
    salt          TEXT    NOT NULL,
    role          TEXT    NOT NULL CHECK (role IN ('STUDENT', 'STAFF')),
    first_name    TEXT    NOT NULL,
    last_name     TEXT    NOT NULL,
    phone         TEXT,
    created_at    TEXT    NOT NULL DEFAULT (datetime('now', 'localtime'))
);

-- Öğrenciye özel bilgiler (users ile 1-1).
CREATE TABLE IF NOT EXISTS students (
    user_id    INTEGER PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    student_no TEXT    NOT NULL UNIQUE,
    address    TEXT
);

-- Personele özel bilgiler (users ile 1-1).
CREATE TABLE IF NOT EXISTS staff (
    user_id INTEGER PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    title   TEXT
);

-- Yurt binaları / blokları.
CREATE TABLE IF NOT EXISTS buildings (
    id      INTEGER PRIMARY KEY AUTOINCREMENT,
    name    TEXT    NOT NULL UNIQUE COLLATE NOCASE,
    address TEXT
);

-- Odalar. Aynı binada aynı oda numarası iki kez olamaz.
CREATE TABLE IF NOT EXISTS rooms (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    building_id INTEGER NOT NULL REFERENCES buildings (id) ON DELETE RESTRICT,
    room_no     TEXT    NOT NULL,
    capacity    INTEGER NOT NULL CHECK (capacity > 0),
    features    TEXT,
    UNIQUE (building_id, room_no)
);

-- Öğrenci-oda yerleştirmeleri. end_date boşsa yerleştirme aktiftir.
-- Kapasite kontrolü servis katmanında transaction içinde yapılır.
CREATE TABLE IF NOT EXISTS placements (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    student_id INTEGER NOT NULL REFERENCES students (user_id) ON DELETE CASCADE,
    room_id    INTEGER NOT NULL REFERENCES rooms (id) ON DELETE RESTRICT,
    start_date TEXT    NOT NULL,
    end_date   TEXT,
    CHECK (end_date IS NULL OR end_date >= start_date)
);

-- Bir öğrencinin aynı anda yalnızca bir aktif yerleştirmesi olabilir.
CREATE UNIQUE INDEX IF NOT EXISTS ux_placements_one_active
    ON placements (student_id) WHERE end_date IS NULL;

CREATE INDEX IF NOT EXISTS ix_placements_room ON placements (room_id);

-- İzin talepleri. Durumlar: PENDING (Beklemede), APPROVED (Onaylandı), REJECTED (Reddedildi), CANCELLED (İptal Edildi).
CREATE TABLE IF NOT EXISTS leave_requests (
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

CREATE INDEX IF NOT EXISTS ix_leave_requests_student ON leave_requests (student_id);
CREATE INDEX IF NOT EXISTS ix_leave_requests_status ON leave_requests (status);
