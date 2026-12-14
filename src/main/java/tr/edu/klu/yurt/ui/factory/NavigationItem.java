package tr.edu.klu.yurt.ui.factory;

import javafx.scene.Node;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Sol menüdeki bir öğe: başlık, tıklandığında içerik alanına konacak görünümü üreten fonksiyon ve
 * isteğe bağlı bir sayaç rozeti. Görünüm her tıklamada yeniden üretilir; böylece ekran her
 * açılışta güncel veriyi gösterir.
 *
 * @param badge düğmenin yanında gösterilecek rozet; yoksa {@code null}
 */
public record NavigationItem(String title, Supplier<Node> viewSupplier, MenuBadge badge) {

    public NavigationItem {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(viewSupplier, "viewSupplier");
    }

    /** Rozetsiz menü öğesi. */
    public NavigationItem(String title, Supplier<Node> viewSupplier) {
        this(title, viewSupplier, null);
    }
}
