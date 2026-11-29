# SIGMA

## Run the GUI (JDK 17+ and Maven)
    mvn compile org.openjfx:javafx-maven-plugin:0.0.8:run
or double-click `SIGMA.bat`.

Desktop icon: run once  `powershell -ExecutionPolicy Bypass -File create-desktop-shortcut.ps1`
(creates a Desktop shortcut using `sigma.ico`, the NXP SANTIC logo). The same logo is the window / taskbar icon.

In VS Code: open this folder, let the Java extension import the Maven project, open
`src/main/java/sigma/ui/Launcher.java` and click Run.
Data is stored in `~/.sigma/` (accounts.tsv, subjects-added.csv). Delete that folder to reset.

## Headless checks (no JavaFX needed)
    sh run-tests.sh

Layout: src/main/java/sigma/{model,catalog,institution,service,security} = rules (tested);
sigma/ui = JavaFX screens; src/main/resources = data + sigma.css + icons; db/schema.sql = relational target design.
