package sigma.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

import java.util.List;

/** Small shared UI helpers so every screen uses the same design system. */
final class Ui {
    private Ui() {}

    static String css() { return Ui.class.getResource("/sigma.css").toExternalForm(); }

    static Label label(String text, String... styles) {
        Label l = new Label(text);
        l.getStyleClass().addAll(styles);
        return l;
    }
    static Button button(String text, String style) {
        Button b = new Button(text);
        b.getStyleClass().add(style);
        return b;
    }
    static TextField field(String prompt) {
        TextField t = new TextField();
        t.setPromptText(prompt);
        return t;
    }
    static <T> ComboBox<T> combo() {
        ComboBox<T> c = new ComboBox<>();
        c.setMaxWidth(Double.MAX_VALUE);
        return c;
    }
    /** A combo whose first entry is the "All"/"None" choice (value == null). */
    static <T> ComboBox<Item<T>> itemCombo(String firstLabel) {
        ComboBox<Item<T>> c = combo();
        c.getItems().add(new Item<T>(null, firstLabel));
        c.getSelectionModel().selectFirst();
        return c;
    }
    static VBox labeled(String caption, Region control) {
        VBox v = new VBox(4, label(caption, "field-label"), control);
        HBox.setHgrow(v, Priority.ALWAYS);
        v.setMaxWidth(Double.MAX_VALUE);
        return v;
    }
    static HBox row(Region... parts) {
        HBox h = new HBox(14, parts);
        for (Region r : parts) HBox.setHgrow(r, Priority.ALWAYS);
        h.setAlignment(Pos.BOTTOM_LEFT);
        return h;
    }
    static Region grow() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    // ---------- dialogs ----------
    static Stage dialogStage(Window owner) {
        Stage s = new Stage();
        if (owner != null) s.initOwner(owner);
        s.initModality(Modality.APPLICATION_MODAL);
        s.initStyle(StageStyle.TRANSPARENT);
        return s;
    }
    static void show(Stage s, Parent root) {
        Scene sc = new Scene(root);
        sc.setFill(javafx.scene.paint.Color.TRANSPARENT);
        sc.getStylesheets().add(css());
        s.setScene(sc);
        s.showAndWait();
    }
    /** Two-button confirmation. Returns true when the confirm button was pressed. */
    static boolean confirm(Window owner, String title, String message, String cancelText, String okText, boolean danger) {
        Stage st = dialogStage(owner);
        boolean[] result = {false};
        Label m = label(message, "muted");
        m.setWrapText(true);
        Button cancel = button(cancelText, "btn-ghost");
        Button ok = button(okText, danger ? "btn-danger" : "btn-primary");
        cancel.setOnAction(e -> st.close());
        ok.setOnAction(e -> { result[0] = true; st.close(); });
        HBox buttons = new HBox(10, grow(), cancel, ok);
        VBox box = new VBox(14, label(title, "section-title"), m, buttons);
        box.getStyleClass().add("dialog");
        box.setPadding(new Insets(22));
        box.setPrefWidth(440);
        show(st, box);
        return result[0];
    }
    static void info(Window owner, String title, String message) {
        Stage st = dialogStage(owner);
        Label m = label(message, "muted");
        m.setWrapText(true);
        Button ok = button("OK", "btn-primary");
        ok.setOnAction(e -> st.close());
        VBox box = new VBox(14, label(title, "section-title"), m, new HBox(10, grow(), ok));
        box.getStyleClass().add("dialog");
        box.setPadding(new Insets(22));
        box.setPrefWidth(440);
        show(st, box);
    }
    static String joinOrNone(List<String> items, String none) { return items.isEmpty() ? none : String.join(" \u2022 ", items); }
}
