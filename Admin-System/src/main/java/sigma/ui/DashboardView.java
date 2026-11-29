package sigma.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import sigma.model.Account;
import sigma.model.Classification;
import sigma.model.Subject;
import sigma.model.YearLevel;
import sigma.service.AccountService;
import sigma.service.AddedSubjectsStore;

import java.util.List;

/** Admin Dashboard: stats, search, role-dependent filters, results with View actions. */
final class DashboardView extends VBox {
    private final AccountService svc;
    private final AddedSubjectsStore store;
    private final Runnable goCreate;

    private final TextField search = Ui.field("Search name, ID, or email");
    private final ComboBox<Item<Account.Role>> role = Ui.itemCombo("All Roles");
    // teacher filters
    private final ComboBox<Item<String>> tCampus = Ui.itemCombo("All Campus");
    private final ComboBox<Item<String>> tDept = Ui.itemCombo("All Depts.");
    private final ComboBox<Item<String>> tSubject = Ui.itemCombo("All Subjects");
    // student filters
    private final ComboBox<Item<String>> sDept = Ui.itemCombo("All Depart...");
    private final ComboBox<Item<String>> sProgram = Ui.itemCombo("All Program");
    private final ComboBox<Item<YearLevel>> sYear = Ui.itemCombo("All");
    private final ComboBox<Item<String>> sBlock = Ui.itemCombo("All");
    private final ComboBox<Item<Classification>> sClass = Ui.itemCombo("All");
    private final ComboBox<Item<String>> sSubject = Ui.itemCombo("All Subjects");
    private final VBox teacherFilters = new VBox(10);
    private final VBox studentFilters = new VBox(10);
    private final VBox rows = new VBox();
    private final Label studentsCount = Ui.label("0", "big-number");
    private final Label teachersCount = Ui.label("0", "big-number");
    private final Label totalCount = Ui.label("0", "big-number");
    private boolean updating;

    DashboardView(AccountService svc, AddedSubjectsStore store, Runnable goCreate) {
        this.svc = svc; this.store = store; this.goCreate = goCreate;
        setSpacing(20);
        setPadding(new Insets(28, 34, 28, 34));

        for (Account.Role r : new Account.Role[]{Account.Role.TEACHER, Account.Role.STUDENT})
            role.getItems().add(new Item<>(r, r == Account.Role.TEACHER ? "Teacher" : "Student"));
        for (String c : svc.institution().campuses()) tCampus.getItems().add(new Item<>(c, c));
        for (String d : svc.institution().allDepartments()) { tDept.getItems().add(new Item<>(d, d)); sDept.getItems().add(new Item<>(d, d)); }
        for (YearLevel y : YearLevel.values()) sYear.getItems().add(new Item<>(y, y.label));
        for (String b : AccountService.BLOCKS) sBlock.getItems().add(new Item<>(b, b));
        for (Classification c : Classification.values()) sClass.getItems().add(new Item<>(c, c.name().charAt(0) + c.name().substring(1).toLowerCase()));
        for (Subject s : svc.catalog().all()) { tSubject.getItems().add(new Item<>(s.code(), s.code())); sSubject.getItems().add(new Item<>(s.code(), s.code())); }
        loadPrograms(null);

        // dependent filter: campus -> departments
        tCampus.valueProperty().addListener((o, a, b) -> {
            if (updating) return;
            updating = true;
            tDept.getItems().clear();
            tDept.getItems().add(new Item<>(null, "All Depts."));
            List<String> depts = (b == null || b.value == null) ? svc.institution().allDepartments() : svc.institution().departmentsOf(b.value);
            for (String d : depts) tDept.getItems().add(new Item<>(d, d));
            tDept.getSelectionModel().selectFirst();
            updating = false;
            refresh();
        });
        sDept.valueProperty().addListener((o, a, b) -> {
            if (updating) return;
            updating = true;
            loadPrograms(b == null ? null : b.value);
            updating = false;
            refresh();
        });
        role.valueProperty().addListener((o, a, b) -> { showFilters(); refresh(); });
        search.textProperty().addListener((o, a, b) -> refresh());
        watch(tDept); watch(tSubject); watch(sProgram); watch(sYear); watch(sBlock); watch(sClass); watch(sSubject);

        teacherFilters.getChildren().addAll(
                Ui.row(Ui.labeled("Campus", tCampus), Ui.labeled("Department", tDept)),
                Ui.labeled("Assigned Subjects", tSubject));
        studentFilters.getChildren().addAll(
                Ui.row(Ui.labeled("Department", sDept), Ui.labeled("Program", sProgram), Ui.labeled("Year Level", sYear), Ui.labeled("Block", sBlock)),
                Ui.row(Ui.labeled("Classifications", sClass), Ui.labeled("Enrolled Subjects", sSubject)));
        for (VBox f : List.of(teacherFilters, studentFilters)) { f.getStyleClass().add("inner-card"); f.setPadding(new Insets(14)); }

        // header
        HBox admin = new HBox(10, Ui.label("\u25CF", "icon-box"), Ui.label("Administrator", "section-title"));
        admin.getStyleClass().add("card");
        admin.setPadding(new Insets(10, 24, 10, 16));
        admin.setAlignment(Pos.CENTER_LEFT);
        VBox titles = new VBox(4, Ui.label("Admin Dashboard", "title"), Ui.label("Manage Student and Teacher Accounts", "subtitle"));
        HBox header = new HBox(titles, Ui.grow(), admin);
        header.setAlignment(Pos.CENTER_LEFT);

        HBox stats = new HBox(20, stat("Total Students", studentsCount, "Matching Student accounts"),
                stat("Total Teacher", teachersCount, "Matching Teacher accounts"),
                stat("Total Accounts", totalCount, "Matching accounts in view"));

        Button create = Ui.button("+ Create Account", "btn-primary");
        create.setOnAction(e -> goCreate.run());
        HBox mgmtHead = new HBox(new VBox(4, Ui.label("Account Management", "section-title"),
                Ui.label("Search, filter, and manage registered accounts", "subtitle")), Ui.grow(), create);
        HBox searchRow = new HBox(12, search, role);
        HBox.setHgrow(search, Priority.ALWAYS);
        role.setPrefWidth(180);

        VBox mgmt = new VBox(14, mgmtHead, searchRow, teacherFilters, studentFilters, tableHead(), rows);
        mgmt.getStyleClass().add("card");
        mgmt.setPadding(new Insets(22));
        getChildren().addAll(header, stats, mgmt);
        showFilters();
        refresh();
    }

    private void watch(ComboBox<?> c) {
        c.valueProperty().addListener(o -> { if (!updating) refresh(); });
    }

    private void loadPrograms(String dept) {
        sProgram.getItems().clear();
        sProgram.getItems().add(new Item<>(null, "All Program"));
        List<String> depts = dept == null ? svc.institution().allDepartments() : List.of(dept);
        for (String d : depts) for (var p : svc.institution().programsOf(d)) sProgram.getItems().add(new Item<>(p.id(), p.label()));
        sProgram.getSelectionModel().selectFirst();
    }

    private VBox stat(String title, Label number, String caption) {
        Label icon = Ui.label("\u263A", "icon-box");
        icon.setPrefSize(44, 44);
        HBox top = new HBox(12, icon, Ui.label(title, "section-title"));
        top.setAlignment(Pos.CENTER_LEFT);
        VBox v = new VBox(6, top, number, Ui.label(caption, "subtitle"));
        v.getStyleClass().add("card");
        v.setPadding(new Insets(18));
        HBox.setHgrow(v, Priority.ALWAYS);
        v.setMaxWidth(Double.MAX_VALUE);
        return v;
    }

    private GridPane grid() {
        GridPane g = new GridPane();
        double[] w = {14, 32, 12, 30, 12};
        for (double x : w) { ColumnConstraints c = new ColumnConstraints(); c.setPercentWidth(x); g.getColumnConstraints().add(c); }
        return g;
    }
    private HBox tableHead() {
        GridPane g = grid();
        String[] h = {"ID", "Name", "Role", "Details", "Action"};
        for (int i = 0; i < h.length; i++) g.add(Ui.label(h[i], "white"), i, 0);
        HBox box = new HBox(g);
        HBox.setHgrow(g, Priority.ALWAYS);
        box.getStyleClass().add("table-head");
        return box;
    }

    private void showFilters() {
        Account.Role r = role.getValue() == null ? null : role.getValue().value;
        teacherFilters.setVisible(r == Account.Role.TEACHER); teacherFilters.setManaged(r == Account.Role.TEACHER);
        studentFilters.setVisible(r == Account.Role.STUDENT); studentFilters.setManaged(r == Account.Role.STUDENT);
    }

    private static <T> T val(ComboBox<Item<T>> c) { return c.getValue() == null ? null : c.getValue().value; }

    private AccountService.Filter filter() {
        Account.Role r = val(role);
        if (r == Account.Role.TEACHER)
            return new AccountService.Filter(search.getText(), r, val(tCampus), val(tDept), null, null, null, null, val(tSubject));
        if (r == Account.Role.STUDENT)
            return new AccountService.Filter(search.getText(), r, null, val(sDept), val(sProgram), val(sYear), val(sBlock), val(sClass), val(sSubject));
        return new AccountService.Filter(search.getText(), null, null, null, null, null, null, null, null);
    }

    void refresh() {
        List<Account> found = svc.search(filter());
        long students = found.stream().filter(a -> a.getRole() == Account.Role.STUDENT).count();
        long teachers = found.stream().filter(a -> a.getRole() == Account.Role.TEACHER).count();
        studentsCount.setText("" + students);
        teachersCount.setText("" + teachers);
        totalCount.setText("" + found.size());
        rows.getChildren().clear();
        if (found.isEmpty()) {
            Label empty = Ui.label(svc.all().isEmpty() ? "No accounts yet. Use \u201C+ Create Account\u201D to add the first one." : "No accounts match the current search and filters.", "hint");
            empty.setPadding(new Insets(18));
            rows.getChildren().add(empty);
            return;
        }
        for (Account a : found) {
            GridPane g = grid();
            VBox nameCell = new VBox(2, Ui.label(a.getName(), "row-name"), Ui.label(a.getEmail(), "row-sub"));
            boolean t = a.getRole() == Account.Role.TEACHER;
            Label pill = Ui.label(t ? "Teacher" : "Student", t ? "pill-teacher" : "pill-student");
            Button view = Ui.button("View", "btn-view");
            view.setOnAction(e -> ProfileDialog.show(getScene().getWindow(), svc, store, a, this::refresh));
            g.add(Ui.label(a.getLoginId(), "row-text"), 0, 0);
            g.add(nameCell, 1, 0);
            g.add(pill, 2, 0);
            g.add(Ui.label(AccountService.details(a), "row-text"), 3, 0);
            g.add(view, 4, 0);
            GridPane.setValignment(pill, javafx.geometry.VPos.CENTER);
            HBox row = new HBox(g);
            HBox.setHgrow(g, Priority.ALWAYS);
            row.getStyleClass().add("table-row");
            rows.getChildren().add(row);
        }
    }
}
