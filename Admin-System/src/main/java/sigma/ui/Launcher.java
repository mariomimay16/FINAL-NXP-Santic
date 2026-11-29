package sigma.ui;

import javafx.application.Application;

/** Plain main class (does not extend Application) so the app also starts from IDE Run buttons with JavaFX on the classpath. */
public final class Launcher {
    private Launcher() {}
    public static void main(String[] args) { Application.launch(SigmaApp.class, args); }
}
