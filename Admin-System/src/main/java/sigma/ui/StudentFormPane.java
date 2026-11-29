package sigma.ui;

import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import sigma.model.*;
import sigma.service.AccountService;
import sigma.service.SubjectState;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Student form. REGULAR: subjects are shown checked and locked (automatic). IRREGULAR: subjects from First Year/First
 * Semester up to the chosen standing, with locked / selectable / enrolled / completed states.
 * The authoritative checks happen in AccountService (EnrollmentService); this pane only mirrors them.
 */
final class StudentFormPane extends VBox {
    private final AccountService svc;
    private final boolean create;
    private final Runnable onDirty;
    private boolean loading;
    private boolean dirty;

    private final TextField name = Ui.field("e.g. Juan Dela Cruz");
    private final TextField studentId = Ui.field("e.g. 26-1234");
    private final TextField email = Ui.field("name@example.com");
    private final PasswordInput password = new PasswordInput("Set an initial password");
    private final ComboBox<String> campus = Ui.combo();
    private final ComboBox<String> dept = Ui.combo();
    private final ComboBox<Classification> classification = Ui.combo();
    private final ComboBox<Item<String>> program = Ui.combo();
    private final ComboBox<YearLevel> year = Ui.combo();
    private final ComboBox<String> block = Ui.combo();
    private final ComboBox<Semester> semester = Ui.combo();
    private final Label banner = Ui.label("", "muted");
    private final VBox bannerBox = new VBox(banner);
    private final VBox subjectArea = new VBox(10);
    private final Label notice = Ui.label("", "hint");
    private final Label error = Ui.label("", "error-text");
    private final Set<String> chosen = new LinkedHashSet<>();   // IRREGULAR manual selections

    StudentFormPane(AccountService svc, boolean create, Runnable onDirty) {
        this.svc = svc; this.create = create; this.onDirty = onDirty;
        setSpacing(12);
        error.setWrapText(true);
        notice.setWrapText(true);
        banner.setWrapText(true);
        bannerBox.getStyleClass().add("banner");

        campus.getItems().addAll(svc.institution().campuses());
        classification.getItems().addAll(Classification.values());
        year.getItems().addAll(YearLevel.values());
        block.getItems().addAll(AccountService.BLOCKS);
        semester.getItems().addAll(Semester.values());

        campus.valueProperty().addListener((o, a, b) -> {
            if (loading) return;
            dept.getItems().setAll(b == null ? List.<String>of() : svc.institution().departmentsOf(b));
            dept.setValue(null);
            program.getItems().clear();
            program.setValue(null);
            changed();
            refreshSubjects();
        });
        dept.valueProperty().addListener((o, a, b) -> {
            if (loading) return;
            program.getItems().clear();
            program.setValue(null);
            if (b != null) for (var p : svc.institution().programsOf(b)) program.getItems().add(new Item<>(p.id(), p.label()));
            changed();
            refreshSubjects();
        });
        program.valueProperty().addListener((o, a, b) -> { if (!loading) { changed(); academicChanged(); } });
        classification.valueProperty().addListener((o, a, b) -> { if (!loading) { changed(); if (b == Classification.REGULAR) chosen.clear(); academicChanged(); } });
        year.valueProperty().addListener((o, a, b) -> { if (!loading) { changed(); academicChanged(); } });
        semester.valueProperty().addListener((o, a, b) -> { if (!loading) { changed(); academicChanged(); } });
        block.valueProperty().addListener((o, a, b) -> changed());
        name.textProperty().addListener((o, a, b) -> changed());
        studentId.textProperty().addListener((o, a, b) -> changed());
        email.textProperty().addListener((o, a, b) -> changed());
        password.textProperty().addListener((o, a, b) -> changed());

        HBox semRow = new HBox(10, Ui.label("Subjects", "section-title"), Ui.grow(), Ui.label("Semester", "subtitle"), semester);
        semester.setPrefWidth(200);
        Region noPassword = new Region();
        getChildren().addAll(
                Ui.row(Ui.labeled("Full Name", name), Ui.labeled("Student ID", studentId)),
                Ui.row(Ui.labeled("Email Address", email), create ? Ui.labeled("Initial Password", password) : noPassword),
                new Separator(),
                Ui.label("Student's Enrollment", "section-title"),
                Ui.label("Select a Student's Campus, Department, Program, Year Level and Section", "subtitle"),
                Ui.row(Ui.labeled("Campus", campus), Ui.labeled("Department", dept), Ui.labeled("Classification", classification)),
                Ui.labeled("Program", program),
                Ui.row(Ui.labeled("Year Level", year), Ui.labeled("Block", block)),
                new Separator(),
                bannerBox, semRow, notice, subjectArea, error);
        refreshSubjects();
    }

    private void changed() { if (!loading) { dirty = true; if (onDirty != null) onDirty.run(); } }
    boolean isDirty() { return dirty; }
    private String programId() { Item<String> p = program.getValue(); return p == null ? "" : p.value; }

    /** Year/semester/program changed: keep still-valid manual selections, drop ones now outside the academic range. */
    private void academicChanged() {
        notice.setText("");
        AcademicTerm standing = (year.getValue() == null || semester.getValue() == null) ? null : new AcademicTerm(year.getValue(), semester.getValue());
        if (standing != null && !chosen.isEmpty()) {
            Set<String> inRange = new HashSet<>();
            for (Subject s : svc.catalog().upTo(programId(), standing)) inRange.add(s.code());
            int before = chosen.size();
            chosen.retainAll(inRange);
            if (chosen.size() < before) notice.setText("Some selected subjects were removed because they are outside the new academic range.");
        }
        refreshSubjects();
    }

    private void refreshSubjects() {
        subjectArea.getChildren().clear();
        Classification c = classification.getValue();
        bannerBox.setVisible(c != null);
        bannerBox.setManaged(c != null);
        if (c == Classification.REGULAR) banner.setText("AUTOMATIC: Regular students are enrolled in the predefined subjects for their selected program and year");
        else if (c == Classification.IRREGULAR) banner.setText("MANUAL: Irregular Student are enrolled in the selected subject");

        if (c == null || programId().isEmpty() || year.getValue() == null || semester.getValue() == null) {
            subjectArea.getChildren().add(Ui.label("Select Classification, Program, Year Level and Semester to load subjects.", "hint"));
            return;
        }
        if (!svc.catalog().isProgramSupported(programId())) {
            subjectArea.getChildren().add(Ui.label("No subject catalog is available for this program. Subjects are limited to CCMS \u2013 BSIT.", "hint"));
            return;
        }
        AcademicTerm standing = new AcademicTerm(year.getValue(), semester.getValue());
        if (c == Classification.REGULAR) {
            List<Subject> auto = svc.enrollment().regularSubjects(programId(), standing);
            if (auto.isEmpty()) { subjectArea.getChildren().add(Ui.label("No subjects in the catalog for " + standing + ".", "hint")); return; }
            FlowPane box = new FlowPane(10, 10);
            box.setPrefWrapLength(700);
            for (Subject s : auto) box.getChildren().add(card(s, true, false, null));
            subjectArea.getChildren().add(box);
            return;
        }
        String studentNo = studentId.getText().trim();
        Map<AcademicTerm, List<SubjectState>> groups = svc.enrollment().evaluateGrouped(programId(), standing, svc.recordsFor(studentNo), chosen);
        for (Map.Entry<AcademicTerm, List<SubjectState>> g : groups.entrySet()) {
            subjectArea.getChildren().add(Ui.label("BSIT " + g.getKey(), "term-head"));
            FlowPane box = new FlowPane(10, 10);
            box.setPrefWrapLength(700);
            for (SubjectState st : g.getValue()) box.getChildren().add(irregularCard(st));
            subjectArea.getChildren().add(box);
        }
    }

    private HBox card(Subject s, boolean checked, boolean disabled, String tip) {
        CheckBox cb = new CheckBox(s.display());
        cb.setSelected(checked);
        cb.setDisable(disabled);
        HBox card = new HBox(cb);
        card.getStyleClass().add("subject-card");
        card.setPrefWidth(340);
        if (tip != null) Tooltip.install(card, new Tooltip(tip));
        return card;
    }

    private HBox irregularCard(SubjectState st) {
        Subject s = st.subject();
        boolean isChosen = chosen.contains(s.code());
        HBox card;
        switch (st.state()) {
            case LOCKED -> {
                card = card(s, false, true, st.message());
                card.getStyleClass().add("subject-locked");
                card.getChildren().add(Ui.label("  \uD83D\uDD12 requires " + st.unmetPrerequisites().get(0).code()
                        + (st.unmetPrerequisites().size() > 1 ? " +" + (st.unmetPrerequisites().size() - 1) : ""), "hint"));
            }
            case COMPLETED -> {
                card = card(s, true, true, "Already completed (passed).");
                card.getStyleClass().add("subject-completed");
                card.getChildren().add(Ui.label("  \u2713 Completed", "ok-text"));
            }
            default -> {
                card = card(s, isChosen, false, st.state() == SubjectState.State.ENROLLED_NEEDS_REVIEW ? st.message() : null);
                if (st.state() == SubjectState.State.ENROLLED_NEEDS_REVIEW) {
                    card.getStyleClass().add("subject-review");
                    card.getChildren().add(Ui.label("  needs review", "error-text"));
                }
                CheckBox cb = (CheckBox) card.getChildren().get(0);
                cb.setOnAction(e -> {
                    if (cb.isSelected()) chosen.add(s.code()); else chosen.remove(s.code());
                    changed();
                    notice.setText("");
                    refreshSubjects();
                });
            }
        }
        return card;
    }

    // ---------------- load / submit ----------------
    void load(Account a) {
        loading = true;
        name.setText(a.getName()); studentId.setText(a.getLoginId()); email.setText(a.getEmail());
        campus.setValue(a.getCampus());
        dept.getItems().setAll(svc.institution().departmentsOf(a.getCampus()));
        dept.setValue(a.getDepartment());
        program.getItems().clear();
        for (var p : svc.institution().programsOf(a.getDepartment())) program.getItems().add(new Item<>(p.id(), p.label()));
        for (Item<String> it : program.getItems()) if (it.value.equals(a.getProgramId())) program.setValue(it);
        classification.setValue(a.getClassification());
        year.setValue(a.getYear());
        block.setValue(a.getBlock().isEmpty() ? null : a.getBlock());
        semester.setValue(a.getSemester());
        chosen.clear();
        if (a.getClassification() == Classification.IRREGULAR) chosen.addAll(a.getEnrolled());
        loading = false;
        dirty = false;
        refreshSubjects();
    }

    private Account build() {
        Account s = new Account(Account.Role.STUDENT);
        s.setName(name.getText().trim()); s.setLoginId(studentId.getText().trim()); s.setEmail(email.getText().trim());
        s.setCampus(campus.getValue() == null ? "" : campus.getValue());
        s.setDepartment(dept.getValue() == null ? "" : dept.getValue());
        s.setProgramId(programId());
        s.setClassification(classification.getValue());
        s.setYear(year.getValue());
        s.setBlock(block.getValue() == null ? "" : block.getValue());
        s.setSemester(semester.getValue());
        return s;
    }

    Result submit(String originalLoginId) {
        List<String> requested = classification.getValue() == Classification.IRREGULAR ? List.copyOf(chosen) : List.of();
        Result r = svc.saveStudent(originalLoginId, build(), create ? password.getText() : null, requested);
        error.setText(r.ok() ? "" : String.join("\n", r.errors()));
        return r;
    }
}
