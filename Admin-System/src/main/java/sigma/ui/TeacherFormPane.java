package sigma.ui;

import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import sigma.model.*;
import sigma.service.AccountService;
import sigma.service.AddedSubjectsStore;
import sigma.service.TeacherAssignmentDraft;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Teacher form used by Create New Account and by the profile's Edit mode.
 * Flow: info -> Campus -> Department -> Program -> Fields (Major/Minor) -> subjects -> Save.
 */
final class TeacherFormPane extends VBox {
    private final AccountService svc;
    private final AddedSubjectsStore store;
    private final boolean create;
    private final Runnable onDirty;
    private boolean loading;
    private boolean dirty;

    private final TextField name = Ui.field("e.g. Juan Dela Cruz");
    private final TextField facultyId = Ui.field("e.g. 12345");
    private final TextField email = Ui.field("name@example.com");
    private final PasswordInput password = new PasswordInput("Set an initial password");
    private final ComboBox<String> campus = Ui.combo();
    private final ComboBox<String> dept = Ui.combo();
    private final ComboBox<String> rank = Ui.combo();
    private final ComboBox<Item<String>> program = Ui.combo();
    private final ComboBox<String> fieldSel = Ui.combo();
    private final ComboBox<String> yearSel = Ui.combo();
    private final ComboBox<String> semSel = Ui.combo();
    private final ComboBox<String> codeSel = Ui.combo();
    private final TextField search = Ui.field("Search name, or subject code");
    private final FlowPane subjectBox = new FlowPane(10, 10);
    private final FlowPane chipBox = new FlowPane(8, 8);
    private final Label hint = Ui.label("", "hint");
    private final Label error = Ui.label("", "error-text");
    private final Button addSubject = Ui.button("+ Add Subject", "btn-ghost");
    private final Map<String, Field> assigned = new LinkedHashMap<>();

    TeacherFormPane(AccountService svc, AddedSubjectsStore store, boolean create, Runnable onDirty) {
        this.svc = svc; this.store = store; this.create = create; this.onDirty = onDirty;
        setSpacing(12);
        error.setWrapText(true);
        hint.setWrapText(true);
        subjectBox.setPrefWrapLength(700);
        chipBox.setPrefWrapLength(700);

        campus.getItems().addAll(svc.institution().campuses());
        rank.getItems().addAll(AccountService.RANKS);
        fieldSel.getItems().addAll("None", "MAJOR", "MINOR");
        fieldSel.setValue("None");
        yearSel.getItems().addAll("All", "First Year", "Second Year", "Third Year", "Fourth Year");
        yearSel.setValue("All");
        semSel.getItems().addAll("All", "First Semester", "Second Semester");
        semSel.setValue("All");
        updateCodeItems();

        campus.valueProperty().addListener((o, a, b) -> {
            if (loading) return;
            dept.getItems().setAll(b == null ? List.<String>of() : svc.institution().departmentsOf(b));
            dept.setValue(null);
            program.getItems().clear();
            program.setValue(null);
            if (b != null && dept.getItems().isEmpty())
                hint.setText("No departments are configured for " + b + ".");
            changed();
            renderSubjects();
        });
        dept.valueProperty().addListener((o, a, b) -> {
            if (loading) return;
            program.getItems().clear();
            program.setValue(null);
            if (b != null) for (var p : svc.institution().programsOf(b)) program.getItems().add(new Item<>(p.id(), p.label()));
            changed();
            renderSubjects();
        });
        program.valueProperty().addListener((o, a, b) -> {
            if (loading) return;
            if (!programSupported()) assigned.clear();
            changed();
            renderSubjects();
        });
        rank.valueProperty().addListener((o, a, b) -> changed());
        name.textProperty().addListener((o, a, b) -> changed());
        facultyId.textProperty().addListener((o, a, b) -> changed());
        email.textProperty().addListener((o, a, b) -> changed());
        password.textProperty().addListener((o, a, b) -> changed());
        fieldSel.valueProperty().addListener((o, a, b) -> { updateCodeItems(); renderSubjects(); });
        yearSel.valueProperty().addListener((o, a, b) -> renderSubjects());
        semSel.valueProperty().addListener((o, a, b) -> renderSubjects());
        codeSel.valueProperty().addListener((o, a, b) -> renderSubjects());
        search.textProperty().addListener((o, a, b) -> renderSubjects());
        addSubject.setOnAction(e -> {
            Field f = selectedField();
            if (f == null) { error.setText("Choose Major or Minor in Fields first."); return; }
            Window w = getScene() == null ? null : getScene().getWindow();
            AddSubjectDialog.show(w, svc.catalog(), store, f, s -> renderSubjects());
        });

        HBox fieldRow = new HBox(10, Ui.label("Assigned Subject", "section-title"), Ui.grow(),
                Ui.label("Fields:", "field-label"), fieldSel);
        fieldSel.setPrefWidth(180);
        HBox filterRow = Ui.row(Ui.labeled("Year Level", yearSel), Ui.labeled("Semester", semSel), Ui.labeled("Subject Code", codeSel));
        HBox searchRow = new HBox(10, search, addSubject);
        HBox.setHgrow(search, javafx.scene.layout.Priority.ALWAYS);

        Region noPassword = new Region();
        getChildren().addAll(
                Ui.row(Ui.labeled("Full Name", name), Ui.labeled("Faculty ID", facultyId)),
                Ui.row(Ui.labeled("Email Address", email), create ? Ui.labeled("Initial Password", password) : noPassword),
                new Separator(),
                Ui.label("Faculty Department", "section-title"),
                Ui.label("Select a Instructor Faculty", "subtitle"),
                Ui.row(Ui.labeled("Campus", campus), Ui.labeled("Department", dept), Ui.labeled("Faculty Rank", rank)),
                Ui.labeled("Program", program),
                new Separator(),
                fieldRow,
                Ui.label("Assign one or more subjects", "subtitle"),
                filterRow,
                Ui.label("Subject Lists", "section-title"),
                searchRow,
                subjectBox,
                Ui.label("Assigned list", "field-label"),
                chipBox,
                hint,
                error);
        renderSubjects();
    }

    // ---------------- state helpers ----------------
    private void changed() { if (!loading) { dirty = true; if (onDirty != null) onDirty.run(); } }
    boolean isDirty() { return dirty; }

    private String programId() { Item<String> p = program.getValue(); return p == null ? "" : p.value; }
    private boolean programSupported() { return !programId().isEmpty() && svc.catalog().isProgramSupported(programId()); }
    private Field selectedField() {
        String v = fieldSel.getValue();
        return "MAJOR".equals(v) ? Field.MAJOR : "MINOR".equals(v) ? Field.MINOR : null;
    }
    private void updateCodeItems() {
        Field f = selectedField();
        codeSel.getItems().clear();
        codeSel.getItems().add("All");
        if (f != null) for (SubjectCategory c : SubjectCategory.values()) if (c.field == f) codeSel.getItems().add(c.prefix);
        codeSel.setValue("All");
    }
    private SubjectCategory selectedCategory() {
        String v = codeSel.getValue();
        if (v == null || v.equals("All")) return null;
        for (SubjectCategory c : SubjectCategory.values()) if (c.prefix.equals(v)) return c;
        return null;
    }

    // ---------------- subject list ----------------
    private void renderSubjects() {
        subjectBox.getChildren().clear();
        hint.setText("");
        Field f = selectedField();
        if (programId().isEmpty()) {
            hint.setText("Select Campus, Department and Program, then choose Major or Minor to see subjects.");
        } else if (!programSupported()) {
            hint.setText("No subject catalog is available for this program. Subject assignment is limited to CCMS \u2013 BSIT.");
        } else if (f == null) {
            hint.setText("Choose Major or Minor in Fields to list subjects.");
        } else {
            YearLevel y = yearSel.getSelectionModel().getSelectedIndex() <= 0 ? null : YearLevel.values()[yearSel.getSelectionModel().getSelectedIndex() - 1];
            Semester s = semSel.getSelectionModel().getSelectedIndex() <= 0 ? null : Semester.values()[semSel.getSelectionModel().getSelectedIndex() - 1];
            String q = search.getText() == null ? "" : search.getText().trim().toLowerCase();
            List<Subject> list = svc.catalog().forAssignment(programId(), f, y, s, selectedCategory());
            for (Subject sub : list) {
                if (!q.isEmpty() && !(sub.code().toLowerCase().contains(q) || sub.description().toLowerCase().contains(q))) continue;
                CheckBox cb = new CheckBox(sub.display());
                cb.setSelected(assigned.get(sub.code()) == f);
                cb.setOnAction(e -> toggle(cb, sub, f));
                HBox card = new HBox(cb);
                card.getStyleClass().add("subject-card");
                card.setPrefWidth(340);
                subjectBox.getChildren().add(card);
            }
            if (subjectBox.getChildren().isEmpty()) hint.setText("No subjects match the current filters.");
        }
        addSubject.setDisable(!programSupported());
        renderChips();
    }

    private void toggle(CheckBox cb, Subject sub, Field f) {
        error.setText("");
        if (cb.isSelected()) {
            Optional<String> err = TeacherAssignmentDraft.checkCategory(f, sub);
            if (err.isPresent()) { cb.setSelected(false); error.setText(err.get()); return; }
            assigned.put(sub.code(), f);
        } else {
            assigned.remove(sub.code());
        }
        changed();
        renderChips();
    }

    private void renderChips() {
        chipBox.getChildren().clear();
        if (assigned.isEmpty()) { chipBox.getChildren().add(Ui.label("No Assigned Subjects", "hint")); return; }
        for (Map.Entry<String, Field> en : assigned.entrySet()) {
            Button x = new Button("\u00D7");
            x.getStyleClass().add("chip-x");
            String code = en.getKey();
            x.setOnAction(e -> { assigned.remove(code); changed(); renderSubjects(); });
            HBox chip = new HBox(4, Ui.label(code + " (" + en.getValue().label + ")"), x);
            chip.getStyleClass().add("chip");
            chipBox.getChildren().add(chip);
        }
    }

    // ---------------- load / submit ----------------
    void load(Account a) {
        loading = true;
        name.setText(a.getName()); facultyId.setText(a.getLoginId()); email.setText(a.getEmail());
        campus.setValue(a.getCampus());
        dept.getItems().setAll(svc.institution().departmentsOf(a.getCampus()));
        dept.setValue(a.getDepartment());
        program.getItems().clear();
        for (var p : svc.institution().programsOf(a.getDepartment())) program.getItems().add(new Item<>(p.id(), p.label()));
        for (Item<String> it : program.getItems()) if (it.value.equals(a.getProgramId())) program.setValue(it);
        rank.setValue(a.getRank());
        assigned.clear();
        assigned.putAll(a.getTeacherSubjects());
        Field first = assigned.isEmpty() ? null : assigned.values().iterator().next();
        fieldSel.setValue(first == Field.MINOR ? "MINOR" : "MAJOR");
        updateCodeItems();
        loading = false;
        dirty = false;
        renderSubjects();
    }

    private Account build() {
        Account t = new Account(Account.Role.TEACHER);
        t.setName(name.getText().trim()); t.setLoginId(facultyId.getText().trim()); t.setEmail(email.getText().trim());
        t.setCampus(campus.getValue() == null ? "" : campus.getValue());
        t.setDepartment(dept.getValue() == null ? "" : dept.getValue());
        t.setRank(rank.getValue() == null ? "" : rank.getValue());
        t.setProgramId(programId());
        t.getTeacherSubjects().putAll(assigned);
        return t;
    }

    /** Validates and saves through AccountService. On failure the form is left exactly as it is. */
    Result submit(String originalLoginId) {
        Result r = svc.saveTeacher(originalLoginId, build(), create ? password.getText() : null);
        error.setText(r.ok() ? "" : String.join("\n", r.errors()));
        return r;
    }
}
