# Yurt Yönetim Sistemi (PRJ-2)

Kırklareli Üniversitesi Mühendislik Fakültesi, Yazılım Mühendisliği Bölümü —
**Yazılım Mimarisi ve Tasarımı** dersi dönem projesi.

Yurt öğrencilerinin profil, oda ve izin işlemlerini; yurt personelinin ise öğrenci, oda,
yerleştirme ve izin taleplerini yönetebildiği bir Java masaüstü uygulaması.

> **Durum:** Geliştirme sürüyor — Faz 0–2 tamamlandı (altyapı, veritabanı, giriş, rol bazlı
> ana ekran). Bu README, Faz 8'de mimari açıklaması, UML diyagramları ve tasarım deseni
> belgeleriyle tamamlanacak.

## Ekip

| Üye | GitHub |
|---|---|
| Harun Berke Öztürk | [@Suylakan](https://github.com/Suylakan) |
| Enes Karaküp | [@AgileFaith07](https://github.com/AgileFaith07) |
| Muhammed İsmail Darı | [@muhammed-ismail-dari](https://github.com/muhammed-ismail-dari) |

## Görev dağılımı

| Üye | Fazlar (kod + o fazın testleri) | Sahiplendiği desenler / puan maddeleri | Faz 8 dokümanı |
|---|---|---|---|
| **Suylakan** | Faz 0–2 ✅ (altyapı, veritabanı, giriş, rol bazlı ana ekran) + Faz 7 (test koordinasyonu, son entegrasyon) | Singleton, Factory / Abstract Factory, Template Method, Abstract class (`User`, `AbstractDao`) | Class diagram, README |
| **Enes Karaküp** | Faz 3 (bina/oda + öğrenci CRUD, arama) + Faz 4 (yerleştirme, oda değişikliği, kapasite ve tek aktif yerleşim kuralları, doluluk) | Strategy, CRUD, veritabanı işlemleri, iş kuralları | ER diagram, Use-Case diagram |
| **Muhammed İsmail Darı** | Faz 5 (izin talepleri: öğrenci talebi, personel onay/red, izinli öğrenciler) + Faz 6 (öğrenci profil ve oda arkadaşı ekranları, yetki sınırları) | State, Observer, abstract `LeaveRequestState` | Sequence diagram, tasarım deseni dokümanı |

Suylakan'ın Faz 0–2'si tamamlandığı için kalan işte en hafif pay ona düşer; kalan dört kod
fazı Enes ve Muhammed arasında ikişer ikişer paylaşılır. Arayüz ve UML herkesin ortak işidir.

### Yol haritası

| Faz | İçerik | Sorumlu | Durum |
|---|---|---|---|
| 0 | Yönerge analizi, proje planı | Suylakan | ✅ |
| 1 | Maven/JavaFX iskeleti, SQLite şeması, veritabanı bağlantısı (Singleton) | Suylakan | ✅ |
| 2 | Kullanıcı modeli, giriş, oturum, rol bazlı ana ekran (Factory, Abstract Factory, Template Method) | Suylakan | ✅ |
| 3 | Bina/oda ve öğrenci CRUD, arama (Strategy) | Enes Karaküp | ⏳ Faz 5 ile paralel başlayabilir |
| 4 | Yerleştirme, oda değişikliği, kapasite kuralları, doluluk | Enes Karaküp | ⏳ Faz 3'ten sonra |
| 5 | İzin talepleri (State + Observer) | Muhammed İsmail Darı | ⏳ Faz 3 ile paralel başlayabilir |
| 6 | Öğrenci profil ve oda arkadaşı ekranları, yetki sınırları | Muhammed İsmail Darı | ⏳ Oda ekranı Faz 4'ten sonra |
| 7 | Eksik testlerin tamamlanması, son entegrasyon | Suylakan | ⏳ |
| 8 | UML diyagramları, desen dokümanı, README, sunum provası | Üçü | ⏳ |

### Çalışma kuralları

- Herkes **kendi GitHub hesabından** commit atar (katkılar GitHub'da takip edilebilir olmalı).
- Her faz ayrı bir dalda geliştirilir (ör. `faz-3-oda-ogrenci`) ve PR ile `main`'e alınır;
  PR'ı başka bir ekip üyesi inceler.
- Yeni ekranlar ilgili rol menüsündeki yer tutucu değiştirilerek eklenir
  (`ui/staff/StaffMenu`, `ui/student/StudentMenu`).
- Ayrıntılı kurallar, gereksinim listesi ve desen planı: [CLAUDE.md](CLAUDE.md).

## Kullanılan teknolojiler

| Konu | Teknoloji |
|---|---|
| Dil | Java 21 |
| Arayüz | JavaFX 21 (FXML) — masaüstü uygulaması |
| Build | Maven |
| Veritabanı | SQLite (ilişkisel, `sqlite-jdbc` ile saf JDBC) |
| Test | JUnit 5 |

Mimari katmanlıdır: `arayüz (JavaFX controller) → servis (iş kuralları) → DAO (JDBC) → SQLite`.

## Kurulum ve çalıştırma

**Gereksinimler:** JDK 21 veya üzeri, Maven 3.9 veya üzeri. Veritabanı için ayrıca kurulum
gerekmez.

```bash
git clone https://github.com/Suylakan/Yazilim-Mimarisi.git
cd Yazilim-Mimarisi
mvn javafx:run      # uygulamayı başlatır
mvn test            # testleri çalıştırır
```

- **IDE'den çalıştırma:** `tr.edu.klu.yurt.Launcher` sınıfını çalıştırın (`App` değil).
- **Veritabanı:** İlk açılışta `~/.yurt-yonetim/yurt.db` dosyası otomatik oluşturulur; şema
  (`src/main/resources/db/schema.sql`) ve örnek veriler yüklenir. Sıfırlamak için bu dosyayı
  silip uygulamayı yeniden açın. Konum `src/main/resources/app.properties` içindeki `db.path`
  ayarıyla değiştirilebilir.

### Demo hesaplar

| Rol | Kullanıcı adı | Öğrenci no | Şifre |
|---|---|---|---|
| Personel | `personel` | — | `Personel123` |
| Öğrenci | `ogrenci1` … `ogrenci4` | 2024010001 … 2024010004 | `Ogrenci123` |

Giriş; kullanıcı adı, e-posta veya öğrenci numarasıyla yapılabilir.

## Tasarım desenleri (özet)

| Desen | Durum | Projedeki yeri |
|---|---|---|
| Singleton | ✅ | `DatabaseManager`, `SessionManager` |
| Factory / Abstract Factory | ✅ | `UserFactory`; rol bazlı ekranlar için `RoleViewFactory` |
| Template Method (ekip seçimi) | ✅ | `AbstractDao` |
| Strategy (ekip seçimi) | Faz 3 | Öğrenci / oda arama kriterleri |
| State | Faz 5 | İzin talebi durumları (Beklemede, Onaylandı, Reddedildi) |
| Observer | Faz 5 | İzin talebi olaylarında ekranların bilgilendirilmesi |

Her desenin amacı, kullanıldığı sınıflar ve çözdüğü problem Faz 8'de ayrı bir dokümanda
açıklanacak.
