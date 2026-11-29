package sigma.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import sigma.catalog.SubjectCatalog;
import sigma.catalog.ValidationException;
import sigma.model.*;
import sigma.service.AddedSubjectsStore;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** "Add Subject" pop-up from the design: Year Level, Semester, Subject Code (prefix), Code Number, Subject Name. */
final class AddSubjectDialog {
    private AddSubjectDialog() {}

    static void show(Window owner, SubjectCatalog catalog, AddedSubjectsStore store, Field field, Consumer<Subject> onAdded) {
        Stage st = Ui.dialogStage(owner);
        ComboBox<YearLevel> year = Ui.combo();
        year.getItems().addAll(YearLevel.values());
        ComboBox<Semester> sem = Ui.combo();
        sem.getItems().addAll(Semester.values());
        ComboBox<String> prefix = Ui.combo();
        List<String> prefixes = new ArrayList<>();
        for (SubjectCategory c : SubjectCategory.values()) if (c.field == field) prefixes.add(c.prefix);
        prefix.getItems().addAll(prefixes);
        prefix.getSelectionModel().selectFirst();
        TextField number = Ui.field("e.g. 1234");
        TextField name = new TextField();
        Label error = Ui.label("", "error-text");
        error.setWrapText(true);

        Button cancel = Ui.button("Cancel", "btn-danger");
        Button save = Ui.button("Save", "btn-primary");
        cancel.setOnAction(e -> st.close());
        save.setOnAction(e -> {
            try {
                if (year.getValue() == null || sem.getValue() == null) throw new ValidationException("Year Level and Semester are required.");
                if (number.getText().isBlank()) throw new ValidationException("Subject Code Number is required.");
                Subject s = catalog.addSubject(prefix.getValue() + " " + number.getText().trim(), name.getText(),
                        SubjectCatalog.BSIT, new AcademicTerm(year.getValue(), sem.getValue()), false);
                store.append(s);
                onAdded.accept(s);
                st.close();
            } catch (ValidationException ex) {
                error.setText(ex.getMessage());
            }
        });

        VBox box = new VBox(12,
                Ui.label("Add Subject", "section-title"),
                Ui.row(Ui.labeled("Year Level", year), Ui.labeled("Semester", sem)),
                Ui.row(Ui.labeled("Subject Code", prefix), Ui.labeled("Subject Code Number", number)),
                Ui.labeled("Subject Name", name),
                error,
                new HBox(10, Ui.grow(), cancel, save));
        box.getStyleClass().add("dialog");
        box.setPadding(new Insets(22));
        box.setPrefWidth(480);
        Ui.show(st, box);
    }
}
