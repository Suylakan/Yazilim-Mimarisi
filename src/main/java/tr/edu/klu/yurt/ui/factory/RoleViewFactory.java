package tr.edu.klu.yurt.ui.factory;

import tr.edu.klu.yurt.model.User;

/**
 * Rol bazlı ekran ailesi üreten <b>Abstract Factory</b>.
 *
 * <p><b>Problem:</b> Öğrenci ve personelin ana sayfası da menüsü de farklıdır ve ikisi birbiriyle
 * uyumlu olmalıdır: öğrenci menüsünün yanında personel ana sayfası (veya tersi) asla görünmemelidir.
 * Ana ekran her ürün için ayrı ayrı {@code if (rol == ÖĞRENCİ) ... else ...} yazsaydı rol kontrolü
 * her ürüne dağılır; birinde unutulması yetkisiz bir ekranın açılmasına ya da karışık bir ekran
 * ailesine yol açardı.
 *
 * <p><b>Yapı:</b>
 * <ul>
 *   <li>Soyut fabrika: {@code RoleViewFactory}</li>
 *   <li>Somut fabrikalar: {@link StudentViewFactory}, {@link StaffViewFactory}</li>
 *   <li>Soyut ürünler: {@link HomePage}, {@link RoleMenu}</li>
 *   <li>Somut ürünler: {@code StudentHomePage} / {@code StaffHomePage}, {@code StudentMenu} / {@code StaffMenu}</li>
 *   <li>İstemci: {@code MainShellController} — yalnızca soyut fabrikayı ve soyut ürünleri bilir.</li>
 * </ul>
 *
 * <p>Fabrika, ana ekran açılırken oturumdaki kullanıcının rolüne göre {@link RoleViewFactories}
 * ile bir kez seçilir. İki ürün de aynı fabrikadan geldiği için ekran ailesi her zaman tutarlıdır.
 */
public interface RoleViewFactory {

    /** Rolün ana sayfası. */
    HomePage createHomePage(User user);

    /** Rolün sol menüsü (ana sayfa dışındaki ekranlar). */
    RoleMenu createMenu(User user);
}
