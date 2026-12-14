package tr.edu.klu.yurt.ui.factory;

import javafx.scene.Node;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Sol menüdeki bir öğe: başlık, tıklandığında içerik alanına konacak görünümü üreten fonksiyon,
 * isteğe bağlı bir sayaç rozeti ve isteğe bağlı bir simge. Görünüm her tıklamada yeniden üretilir;
 * böylece ekran her açılışta güncel veriyi gösterir.
 *
 * @param badge düğmenin yanında gösterilecek rozet; yoksa {@code null}
 * @param icon  düğmenin solundaki simgenin stil sınıfı (bkz. {@code ui.common.Icons}); yoksa {@code null}
 */
public record NavigationItem(String title, Supplier<Node> viewSupplier, MenuBadge badge, String icon) {

    public NavigationItem {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(viewSupplier, "viewSupplier");
    }

    /** Rozetsiz, simgesiz menü öğesi. */
    public NavigationItem(String title, Supplier<Node> viewSupplier) {
        this(title, viewSupplier, null, null);
    }

    /** Rozetli, simgesiz menü öğesi. */
    public NavigationItem(String title, Supplier<Node> viewSupplier, MenuBadge badge) {
        this(title, viewSupplier, badge, null);
    }

    /** Aynı öğenin verilen simgeyle bir kopyası. */
    public NavigationItem withIcon(String iconStyleClass) {
        return new NavigationItem(title, viewSupplier, badge, iconStyleClass);
    }
}
