package tr.edu.klu.yurt.ui.factory;

import javafx.beans.property.ReadOnlyStringProperty;

/**
 * Sol menüdeki bir düğmenin yanında gösterilen küçük sayaç (ör. bekleyen izin talebi sayısı).
 *
 * <p>Rozetler rol menüsüyle birlikte {@link RoleViewFactory} tarafından üretilir; ana ekran
 * ({@code MainShellController}) yalnızca bu arayüzü bilir: rozeti gösterir, oturum başlarken
 * {@link #activate()}, çıkışta {@link #dispose()} çağırır. Hangi verinin sayıldığını bilmez.
 */
public interface MenuBadge {

    /** Rozette gösterilecek metin; boş metin rozetin gizlenmesi anlamına gelir. */
    ReadOnlyStringProperty textProperty();

    /** Ana ekran açılınca çağrılır: güncel değeri yükler ve değişiklikleri dinlemeye başlar. */
    void activate();

    /**
     * Değeri yeniden okur. Rozet olaylarla güncellenir; ana ekran ayrıca her menü geçişinde bunu
     * çağırır, böylece olay yayınlamayan bir değişiklik (ör. öğrenci silinince talebinin de silinmesi)
     * sayacı kalıcı olarak eskitmez.
     */
    void refresh();

    /** Oturum kapanırken çağrılır: dinlemeyi bırakır (bellek sızıntısı önlenir). */
    void dispose();
}
