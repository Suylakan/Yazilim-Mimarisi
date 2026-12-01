package tr.edu.klu.yurt.ui.factory;

import javafx.scene.Node;

/** Abstract Factory'nin soyut ürünü: rolün ana sayfası. */
public interface HomePage {

    /** Ana sayfa görünümünü oluşturur; her çağrıda güncel veriyle yeni bir görünüm döner. */
    Node createView();
}
