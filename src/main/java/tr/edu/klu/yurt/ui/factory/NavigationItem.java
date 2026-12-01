package tr.edu.klu.yurt.ui.factory;

import javafx.scene.Node;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Sol menüdeki bir öğe: başlık ve tıklandığında içerik alanına konacak görünümü üreten fonksiyon.
 * Görünüm her tıklamada yeniden üretilir; böylece ekran her açılışta güncel veriyi gösterir.
 */
public record NavigationItem(String title, Supplier<Node> viewSupplier) {

    public NavigationItem {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(viewSupplier, "viewSupplier");
    }
}
