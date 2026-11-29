package sigma.ui;

import javafx.beans.property.StringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;

/** Password box with the eye / eye-slash toggle (icons from the design). One shared text value, two views. */
final class PasswordInput extends StackPane {
    private static final Image EYE = load("/icons/eye.png");
    private static final Image EYE_OFF = load("/icons/eye-off.png");

    private final PasswordField hidden = new PasswordField();
    private final TextField shown = new TextField();
    private final ImageView icon = new ImageView(EYE);
    private final Button toggle = new Button();
    private boolean revealed;

    PasswordInput(String prompt) {
        hidden.setPromptText(prompt);
        shown.setPromptText(prompt);
        shown.textProperty().bindBidirectional(hidden.textProperty());
        // leave room on the right so text never runs under the eye button
        hidden.setStyle("-fx-padding: 9 44 9 12;");
        shown.setStyle("-fx-padding: 9 44 9 12;");
        shown.setVisible(false);
        shown.setManaged(false);

        icon.setFitHeight(18);
        icon.setPreserveRatio(true);
        toggle.setGraphic(icon);
        toggle.getStyleClass().add("eye-btn");
        toggle.setFocusTraversable(false);
        toggle.setTooltip(new Tooltip("Show password"));
        toggle.setOnAction(e -> flip());
        StackPane.setAlignment(toggle, Pos.CENTER_RIGHT);
        StackPane.setMargin(toggle, new Insets(0, 6, 0, 0));

        getChildren().addAll(hidden, shown, toggle);
        setMaxWidth(Double.MAX_VALUE);
    }

    private static Image load(String path) { return new Image(PasswordInput.class.getResourceAsStream(path)); }

    private void flip() {
        revealed = !revealed;
        hidden.setVisible(!revealed);
        hidden.setManaged(!revealed);
        shown.setVisible(revealed);
        shown.setManaged(revealed);
        icon.setImage(revealed ? EYE_OFF : EYE);          // eye-slash = "click to hide"
        toggle.getTooltip().setText(revealed ? "Hide password" : "Show password");
        (revealed ? shown : hidden).requestFocus();
    }

    String getText() { return hidden.getText(); }
    StringProperty textProperty() { return hidden.textProperty(); }
}
