package tr.edu.klu.yurt.ui.factory;

import java.util.List;

/** Abstract Factory'nin soyut ürünü: rolün sol menüsündeki ekranlar (ana sayfa hariç). */
public interface RoleMenu {

    List<NavigationItem> getItems();
}
