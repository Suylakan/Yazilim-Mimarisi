-- Örnek veri: yalnızca veritabanı ilk kez oluşturulurken çalışır.
-- Demo kullanıcılar (öğrenci/personel) şifre hash'i gerektirdiği için
-- Faz 2'de Java tarafındaki şifreleme sınıfıyla eklenecek.

INSERT INTO buildings (name, address) VALUES
    ('A Blok', 'Kayalı Kampüsü, Kırklareli'),
    ('B Blok', 'Kayalı Kampüsü, Kırklareli');

INSERT INTO rooms (building_id, room_no, capacity, features) VALUES
    ((SELECT id FROM buildings WHERE name = 'A Blok'), '101', 2, 'Balkonlu'),
    ((SELECT id FROM buildings WHERE name = 'A Blok'), '102', 3, 'Çalışma masası, dolap'),
    ((SELECT id FROM buildings WHERE name = 'A Blok'), '201', 4, 'Banyolu'),
    ((SELECT id FROM buildings WHERE name = 'B Blok'), '101', 2, 'Engelli erişimine uygun'),
    ((SELECT id FROM buildings WHERE name = 'B Blok'), '102', 1, 'Tek kişilik');
