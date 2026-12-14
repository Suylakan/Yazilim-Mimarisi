package tr.edu.klu.yurt.ui.common;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.Map;

/** Kodla oluşturulan ekranlar için ortak yapı taşları. */
public final class Views {

    private static final String EMPTY_VALUE = "—";

    /*
     * Türkçe diyalog düğmeleri. JavaFX'in hazır ButtonType.OK / CANCEL / CLOSE düğmelerinin Türkçe
     * çevirisi yoktur ("OK", "Cancel", "Close" görünür); tüm diyaloglar bunları kullanmalıdır.
     */
    public static final ButtonType YES = new ButtonType("Evet", ButtonBar.ButtonData.OK_DONE);
    public static final ButtonType OK = new ButtonType("Tamam", ButtonBar.ButtonData.OK_DONE);
    public static final ButtonType CANCEL = new ButtonType("İptal", ButtonBar.ButtonData.CANCEL_CLOSE);
    public static final ButtonType CLOSE = new ButtonType("Kapat", ButtonBar.ButtonData.CANCEL_CLOSE);

    private Views() {
    }

    /**
     * Türkçe "Evet / İptal" düğmeli onay penceresi gösterir.
     *
     * @return kullanıcı "Evet"i seçtiyse {@code true}
     */
    public static boolean confirm(String title, String header, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, YES, CANCEL);
        alert.setTitle(title);
        alert.setHeaderText(header);
        return alert.showAndWait().filter(YES::equals).isPresent();
    }

    /** Başlık, alt başlık ve içerikten oluşan standart sayfa. */
    public static VBox page(String title, String subtitle, Node... content) {
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("page-title");
        Label subtitleLabel = new Label(subtitle);
        subtitleLabel.getStyleClass().add("page-subtitle");

        VBox page = new VBox(14, titleLabel, subtitleLabel);
        page.getChildren().addAll(content);
        page.getStyleClass().add("page");
        return page;
    }

    /** "Etiket: değer" satırlarından oluşan bilgi kartı; boş değerler "—" gösterilir. */
    public static GridPane infoGrid(Map<String, String> rows) {
        GridPane grid = new GridPane();
        grid.getStyleClass().add("info-card");
        grid.setHgap(16);
        grid.setVgap(8);
        ColumnConstraints keyColumn = new ColumnConstraints();
        keyColumn.setMinWidth(130);
        ColumnConstraints valueColumn = new ColumnConstraints();
        valueColumn.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(keyColumn, valueColumn);

        int row = 0;
        for (Map.Entry<String, String> entry : rows.entrySet()) {
            Label key = new Label(entry.getKey() + ":");
            key.getStyleClass().add("info-key");
            Label value = new Label(orDash(entry.getValue()));
            value.setWrapText(true);
            grid.addRow(row++, key, value);
        }
        return grid;
    }

    /** Sayfanın altında gösterilen bilgilendirme notu. */
    public static Label note(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("note");
        label.setWrapText(true);
        return label;
    }

    /** Ana sayfa düzeni: üstte karşılama bandı, altında içerik kartları. */
    public static VBox homePage(String title, String subtitle, String icon, Node... content) {
        VBox page = new VBox(18, welcomeBanner(title, subtitle, icon));
        page.getChildren().addAll(content);
        page.getStyleClass().add("page");
        return page;
    }

    /** Kart veya bölüm başlığı. */
    public static Label sectionTitle(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("section-title");
        return label;
    }

    /**
     * Sayfanın üstünde gösterilen degrade karşılama bandı (ana sayfalar için).
     *
     * @param icon bandın solundaki simgenin stil sınıfı (ör. {@link Icons#HOME}); {@code null} ise simgesiz
     */
    public static HBox welcomeBanner(String title, String subtitle, String icon) {
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("banner-title");
        titleLabel.setWrapText(true);
        Label subtitleLabel = new Label(subtitle);
        subtitleLabel.getStyleClass().add("banner-subtitle");
        subtitleLabel.setWrapText(true);
        VBox texts = new VBox(4, titleLabel, subtitleLabel);
        HBox.setHgrow(texts, Priority.ALWAYS);

        HBox banner = new HBox(16);
        banner.getStyleClass().add("welcome-banner");
        banner.setAlignment(Pos.CENTER_LEFT);
        if (icon != null) {
            StackPane badge = new StackPane(Icons.create(icon, "banner-icon"));
            badge.getStyleClass().add("banner-icon-box");
            banner.getChildren().add(badge);
        }
        banner.getChildren().add(texts);
        return banner;
    }

    // ------------------------------------------------------------------
    // Mesaj ve metin tonları (satır içi stil yerine tema sınıfları)
    // ------------------------------------------------------------------

    private static final String[] MESSAGE_TONES = {"alert-error", "alert-success"};
    private static final String[] TEXT_TONES = {"text-muted", "text-danger", "text-strong", "text-success"};

    /** Etiketi kırmızı hata kutusu olarak biçimlendirir. */
    public static void styleAsError(Label label) {
        applyTone(label, "status-box", MESSAGE_TONES, "alert-error");
    }

    /** Etiketi yeşil başarı/bilgi kutusu olarak biçimlendirir. */
    public static void styleAsSuccess(Label label) {
        applyTone(label, "status-box", MESSAGE_TONES, "alert-success");
    }

    /** Etiketin metin tonunu değiştirir: {@code text-muted}, {@code text-danger}, {@code text-strong} veya {@code text-success}. */
    public static void setTone(Label label, String tone) {
        applyTone(label, null, TEXT_TONES, tone);
    }

    private static void applyTone(Label label, String baseClass, String[] tones, String tone) {
        label.setStyle(null);
        label.getStyleClass().removeAll(tones);
        if (baseClass != null && !label.getStyleClass().contains(baseClass)) {
            label.getStyleClass().add(baseClass);
        }
        label.getStyleClass().add(tone);
    }

    /** Henüz geliştirilmemiş ekranlar için yer tutucu. */
    public static VBox placeholder(String title, String message) {
        Label label = new Label(message);
        label.getStyleClass().add("placeholder-text");
        label.setWrapText(true);
        return page(title, "Bu ekran henüz hazır değil.", label);
    }

    public static String orDash(String value) {
        return value == null || value.isBlank() ? EMPTY_VALUE : value;
    }
}
