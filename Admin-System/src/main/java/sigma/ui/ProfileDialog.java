package sigma.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import sigma.model.*;
import sigma.service.AccountService;
import sigma.service.AddedSubjectsStore;

import java.util.ArrayList;
import java.util.List;

/** Teacher/Student Profile pop-up: view (loaded from saved data only), Edit, Change Password, Delete. */
final class ProfileDialog {
    private final Window owner;
    private final AccountService svc;
    private final AddedSubjectsStore store;
    private final Runnable onChanged;
    private final Stage stage;
    private final StackPane host = new StackPane();
    private Account account;
    private TeacherFormPane teacherForm;
    private StudentFormPane studentForm;

    private ProfileDialog(Window owner, AccountService svc, AddedSubjectsStore store, Account a, Runnable onChanged) {
        this.owner = owner; this.svc = svc; this.store = store; this.account = a; this.onChanged = onChanged;
        this.stage = Ui.dialogStage(owner);
    }

    static void show(Window owner, AccountService svc, AddedSubjectsStore store, Account a, Runnable onChanged) {
        ProfileDialog d = new ProfileDialog(owner, svc, store, a, onChanged);
        d.showView();
        host(d);
    }
    private static void host(ProfileDialog d) {
        d.host.getStyleClass().add("dialog");
        d.host.setPadding(new Insets(22));
        d.host.setPrefWidth(620);
        d.host.setMaxHeight(740);
        Ui.show(d.stage, d.host);
    }

    private boolean teacher() { return account.getRole() == Account.Role.TEACHER; }

    // ---------------- view mode ----------------
    private VBox valueBox(String caption, String value) {
        Label v = Ui.label(value, "white");
        v.setWrapText(true);
        HBox box = new HBox(v);
        box.getStyleClass().add("value-box");
        VBox out = new VBox(4, Ui.label(caption, "field-label"), box);
        HBox.setHgrow(out, Priority.ALWAYS);
        return out;
    }
    private HBox titleBar() {
        Button close = Ui.button("\u2715", "close-btn");
        close.setOnAction(e -> requestClose());
        return new HBox(10, Ui.label(teacher() ? "Teacher Profile" : "Student Profile", "dialog-title"), Ui.grow(), close);
    }
    private void requestClose() {
        boolean editing = (teacherForm != null && teacherForm.isDirty()) || (studentForm != null && studentForm.isDirty());
        if (!editing || Ui.confirm(stage, "Unsaved Changes",
                "You have unsaved profile changes. Are you sure you want to leave this page and discard your changes?",
                "Stay", "Discard Changes", false)) stage.close();
    }

    private String programLabel(String id) { return svc.institution().program(id).map(p -> p.label()).orElse(id); }

    private void showView() {
        teacherForm = null; studentForm = null;
        VBox body = new VBox(12);
        body.getChildren().add(titleBar());
        Account a = account;
        if (teacher()) {
            List<String> major = new ArrayList<>(), minor = new ArrayList<>();
            a.getTeacherSubjects().forEach((c, f) -> (f == Field.MAJOR ? major : minor).add(c));
            body.getChildren().addAll(
                    valueBox("Teacher's Name", a.getName()), valueBox("Teacher's ID number", a.getLoginId()),
                    valueBox("Teacher's Email", a.getEmail()), valueBox("Faculty Ranks", a.getRank()),
                    valueBox("Campus", a.getCampus()),
                    valueBox("Department", svc.institution().departmentFullName(a.getDepartment()).orElse(a.getDepartment())),
                    valueBox("Program", programLabel(a.getProgramId())),
                    valueBox("Major Subjects", Ui.joinOrNone(major, "No Assigned Subjects")),
                    valueBox("Minor Subjects", Ui.joinOrNone(minor, "No Assigned Subjects")),
                    valueBox("Subjects Handled", Ui.joinOrNone(new ArrayList<>(a.getTeacherSubjects().keySet()), "No Assigned Subjects")));
        } else {
            String yb = a.getYear() == null ? "" : a.getYear().label.replace("First Year", "1st Year").replace("Second Year", "2nd Year")
                    .replace("Third Year", "3rd Year").replace("Fourth Year", "4th Year") + " - Block " + a.getBlock();
            body.getChildren().addAll(
                    valueBox("Student's Name", a.getName()), valueBox("Student's ID number", a.getLoginId()),
                    valueBox("Student's Email", a.getEmail()),
                    valueBox("Department", svc.institution().departmentFullName(a.getDepartment()).orElse(a.getDepartment())),
                    valueBox("Program", programLabel(a.getProgramId())),
                    valueBox("Year & Block", yb),
                    valueBox("Classification", a.getClassification() == null ? "" : a.getClassification().name().charAt(0) + a.getClassification().name().substring(1).toLowerCase()),
                    valueBox("Current Semester", a.getSemester() == null ? "" : a.getSemester().label),
                    valueBox("Subjects", Ui.joinOrNone(a.getEnrolled(), "No Enrolled Subjects")));
        }
        Button edit = Ui.button("Edit", "btn-ghost"), pw = Ui.button("Change Password", "btn-ghost"), del = Ui.button("Delete", "btn-danger");
        edit.setOnAction(e -> showEdit());
        pw.setOnAction(e -> changePassword());
        del.setOnAction(e -> delete());
        body.getChildren().add(new HBox(10, Ui.grow(), pw, edit, del));

        ScrollPane sp = new ScrollPane(body);
        sp.setFitToWidth(true);
        sp.setPrefViewportHeight(660);
        host.getChildren().setAll(sp);
    }

    // ---------------- edit mode ----------------
    private void showEdit() {
        VBox body = new VBox(14);
        body.getChildren().add(titleBar());
        Label err = Ui.label("", "error-text");
        String original = account.getLoginId();
        Runnable save;
        if (teacher()) {
            teacherForm = new TeacherFormPane(svc, store, false, null);
            teacherForm.load(account);
            body.getChildren().add(teacherForm);
            save = () -> { if (teacherForm.submit(original).ok()) done(); };
        } else {
            studentForm = new StudentFormPane(svc, false, null);
            studentForm.load(account);
            body.getChildren().add(studentForm);
            save = () -> { if (studentForm.submit(original).ok()) done(); };
        }
        Button cancel = Ui.button("Cancel", "btn-danger"), saveBtn = Ui.button("Save", "btn-primary");
        cancel.setOnAction(e -> requestCancelEdit());
        saveBtn.setOnAction(e -> save.run());
        body.getChildren().addAll(err, new HBox(10, Ui.grow(), cancel, saveBtn));
        ScrollPane sp = new ScrollPane(body);
        sp.setFitToWidth(true);
        sp.setPrefViewportHeight(660);
        host.getChildren().setAll(sp);
    }
    private void requestCancelEdit() {
        boolean dirty = (teacherForm != null && teacherForm.isDirty()) || (studentForm != null && studentForm.isDirty());
        if (!dirty || Ui.confirm(stage, "Unsaved Changes",
                "You have unsaved profile changes. Are you sure you want to leave this page and discard your changes?",
                "Stay", "Discard Changes", false)) showView();
    }
    private void done() { onChanged.run(); stage.close(); }

    // ---------------- change password / delete ----------------
    private void changePassword() {
        Stage st = Ui.dialogStage(stage);
        PasswordInput p1 = new PasswordInput("New password"), p2 = new PasswordInput("Confirm new password");
        Label err = Ui.label("", "error-text");
        err.setWrapText(true);
        Button cancel = Ui.button("Cancel", "btn-ghost"), save = Ui.button("Save Password", "btn-primary");
        cancel.setOnAction(e -> st.close());
        save.setOnAction(e -> {
            Result r = svc.changePassword(account.getLoginId(), p1.getText(), p2.getText());
            if (r.ok()) { st.close(); Ui.info(stage, "Password Updated", "The password for " + account.getName() + " was changed."); }
            else err.setText(r.message());
        });
        VBox box = new VBox(12, Ui.label("Change Password", "section-title"), Ui.labeled("New Password", p1),
                Ui.labeled("Confirm Password", p2), err, new HBox(10, Ui.grow(), cancel, save));
        box.getStyleClass().add("dialog");
        box.setPadding(new Insets(22));
        box.setPrefWidth(420);
        Ui.show(st, box);
    }

    private void delete() {
        String extra = teacher() ? "Student grade records are not affected." : "Historical academic records are kept.";
        if (Ui.confirm(stage, "Delete Account", "Delete the account of " + account.getName() + " (" + account.getLoginId() + ")? "
                + "This cannot be undone. " + extra, "Cancel", "Delete", true)) {
            svc.delete(account.getLoginId());
            done();
        }
    }
}
