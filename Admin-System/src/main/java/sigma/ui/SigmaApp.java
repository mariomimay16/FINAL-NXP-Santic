package sigma.ui;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;
import sigma.catalog.SubjectCatalog;
import sigma.institution.Institution;
import sigma.service.AccountRepository;
import sigma.service.AccountService;
import sigma.service.AddedSubjectsStore;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/** SIGMA admin shell: sidebar (Dashboard, Create New Account, Logout) + content area. Data lives in ~/.sigma. */
public class SigmaApp extends Application {
    private AccountService svc;
    private AddedSubjectsStore store;
    private final ScrollPane content = new ScrollPane();
    private Button navDashboard, navCreate;
    private Stage stage;

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        Path base = Paths.get(System.getProperty("user.home"), ".sigma");
        SubjectCatalog catalog = SubjectCatalog.loadDefault();
        store = new AddedSubjectsStore(base.resolve("subjects-added.csv"));
        store.loadInto(catalog);
        svc = new AccountService(catalog, Institution.loadDefault(), new AccountRepository(base.resolve("accounts.tsv")), id -> List.of());

        content.setFitToWidth(true);
        content.getStyleClass().add("main-bg");
        BorderPane root = new BorderPane();
        root.getStyleClass().add("main-bg");
        root.setLeft(sidebar());
        root.setCenter(content);
        showDashboard();

        Scene scene = new Scene(root, 1280, 800);
        scene.getStylesheets().add(Ui.css());
        for (int size : new int[]{16, 24, 32, 48, 64, 128, 256})
            stage.getIcons().add(new Image(SigmaApp.class.getResourceAsStream("/icons/app-" + size + ".png")));
        stage.setTitle("SIGMA \u2013 Student Information and Grade Management Application");
        stage.setScene(scene);
        stage.show();
    }

    private Node sidebar() {
        Circle avatar = new Circle(18);
        avatar.setStyle("-fx-fill: #e8f1fa;");
        Label badge = Ui.label("Admin Portal", "badge");
        HBox hello = new HBox(10, avatar, new VBox(2, Ui.label("Hello, Admin", "section-title"), badge));
        hello.setAlignment(Pos.CENTER_LEFT);

        navDashboard = Ui.button("Dashboard", "nav-btn");
        navCreate = Ui.button("+  Create New Account", "nav-btn");
        for (Button b : List.of(navDashboard, navCreate)) b.setMaxWidth(Double.MAX_VALUE);
        navDashboard.setOnAction(e -> showDashboard());
        navCreate.setOnAction(e -> showCreate());

        Button logout = Ui.button("\u21A9  Logout", "nav-btn");
        logout.setOnAction(e -> {
            if (Ui.confirm(stage, "Log Out", "Close SIGMA? All saved changes are already stored.", "Cancel", "Log Out", false)) stage.close();
        });

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        VBox side = new VBox(24, hello, new VBox(8, navDashboard, navCreate), spacer, logout);
        side.getStyleClass().add("sidebar");
        side.setPadding(new Insets(24, 16, 24, 16));
        side.setPrefWidth(250);
        return side;
    }

    private void setActive(Button active) {
        for (Button b : List.of(navDashboard, navCreate)) b.getStyleClass().remove("nav-active");
        active.getStyleClass().add("nav-active");
    }
    private void showDashboard() { setActive(navDashboard); content.setContent(new DashboardView(svc, store, this::showCreate)); }
    private void showCreate() { setActive(navCreate); content.setContent(new CreateAccountView(svc, store, this::showDashboard)); }
}
