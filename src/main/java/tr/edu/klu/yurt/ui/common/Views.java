package tr.edu.klu.yurt.ui.common;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.Map;

/** Kodla oluşturulan ekranlar için ortak yapı taşları. */
public final class Views {

    private static final String EMPTY_VALUE = "—";

    private Views() {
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
