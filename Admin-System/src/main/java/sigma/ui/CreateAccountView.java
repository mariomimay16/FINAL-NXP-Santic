package sigma.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import sigma.model.Result;
import sigma.service.AccountService;
import sigma.service.AddedSubjectsStore;

/** "Create New Account": Select Role -> role-specific form -> Save. */
final class CreateAccountView extends VBox {
    private final AccountService svc;
    private final AddedSubjectsStore store;
    private final Runnable onCreated;
    private final ComboBox<String> role = Ui.combo();
    private final VBox formHost = new VBox();
    private TeacherFormPane teacherForm;
    private StudentFormPane studentForm;

    CreateAccountView(AccountService svc, AddedSubjectsStore store, Runnable onCreated) {
        this.svc = svc; this.store = store; this.onCreated = onCreated;
        setSpacing(18);
        setPadding(new Insets(28, 34, 28, 34));
        role.getItems().addAll("None", "Teacher", "Student");
        role.setValue("None");
        role.valueProperty().addListener((o, a, b) -> buildForm());

        Button cancel = Ui.button("Cancel", "btn-danger"), save = Ui.button("Save", "btn-primary");
        cancel.setOnAction(e -> { role.setValue("None"); buildForm(); });
        save.setOnAction(e -> save());
        HBox buttons = new HBox(10, Ui.grow(), cancel, save);

        VBox card = new VBox(14,
                Ui.label("Account Information", "section-title"),
                Ui.label("Enter the account details and initial academic assignments", "subtitle"),
                Ui.labeled("Account Role", role),
                formHost, buttons);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(24));
        getChildren().addAll(Ui.label("Create New Account", "title"), Ui.label("Register a Student or Teacher Account", "subtitle"), card);
    }

    private void buildForm() {
        formHost.getChildren().clear();
        teacherForm = null; studentForm = null;
        if ("Teacher".equals(role.getValue())) { teacherForm = new TeacherFormPane(svc, store, true, null); formHost.getChildren().add(teacherForm); }
        else if ("Student".equals(role.getValue())) { studentForm = new StudentFormPane(svc, true, null); formHost.getChildren().add(studentForm); }
    }

    private void save() {
        Result r;
        if (teacherForm != null) r = teacherForm.submit(null);
        else if (studentForm != null) r = studentForm.submit(null);
        else { Ui.info(getScene().getWindow(), "Select a Role", "Choose Teacher or Student first."); return; }
        if (r.ok()) {
            Ui.info(getScene().getWindow(), "Account Created", "The account was saved.");
            role.setValue("None");
            buildForm();
            onCreated.run();
        }
    }
}
