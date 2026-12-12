package tr.edu.klu.yurt.model;

import java.util.Objects;

/**
 * Yurt binası / bloğu modeli ({@code buildings} tablosunun karşılığı).
 *
 * <p>Diğer model sınıfları ({@link User}, {@link Student}, {@link Staff}) gibi değiştirilemez
 * (immutable) tasarlanmıştır; veritabanına henüz kaydedilmemiş yeni kayıtlarda {@code id} 0'dır.
 */

public class Building {

    private final long id;
    private final String name;
    private final String address;

    public Building(long id, String name, String address) {
        this.id = id;
        this.name = Objects.requireNonNull(name, "name");
        this.address = address;
    }

    /** Veritabanı kimliği; henüz kaydedilmemişse 0'dır. */
    public long getId() {
        return id;
    }

    /** Bina veya blok adı (ör. "A Blok"). */
    public String getName() {
        return name;
    }

    /** Bina adresi; girilmemişse {@code null}. */
    public String getAddress() {
        return address;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Building other)) {
            return false;
        }
        // Veritabanına kaydedilmiş binalar kimlik (id) üzerinden aynı sayılır.
        return id != 0 && id == other.id;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(id);
    }

    @Override
    public String toString() {
        return "Building{id=" + id + ", name='" + name + "'}";
    }
}