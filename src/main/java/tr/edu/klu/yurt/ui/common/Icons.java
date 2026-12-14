package tr.edu.klu.yurt.ui.common;

import javafx.scene.layout.Region;

/**
 * Arayüz simgeleri. Her simge bir CSS stil sınıfıdır; şekli {@code css/app.css} içinde
 * {@code -fx-shape} (SVG yolu, Material Icons — Apache 2.0) olarak tanımlanır, rengi temadan gelir.
 * Böylece Java kodu yalnızca simgenin adını bilir; görünüm tamamen temadadır.
 */
public final class Icons {

    public static final String HOME = "icon-home";
    public static final String STUDENTS = "icon-students";
    public static final String ROOMS = "icon-rooms";
    public static final String PLACEMENTS = "icon-placements";
    public static final String LEAVE_REQUESTS = "icon-leave-requests";
    public static final String ON_LEAVE = "icon-calendar";
    public static final String PROFILE = "icon-profile";
    public static final String MY_ROOM = "icon-bed";
    public static final String BUILDING = "icon-building";
    public static final String LOGOUT = "icon-logout";
    public static final String CHECK = "icon-check";

    private Icons() {
    }

    /** Verilen simgeyi çizen bir bölge oluşturur; {@code extraClass} boyut/renk sınıfıdır (ör. "nav-icon"). */
    public static Region create(String icon, String extraClass) {
        Region region = new Region();
        region.getStyleClass().addAll("icon", extraClass, icon);
        return region;
    }
}
