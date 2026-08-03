# Copilot instructions for `gordion`

This repository contains small helper tools. Currently, the active Java project is `PolygonWallpaperCreator`.

## Project structure

- `PolygonWallpaperCreator/pom.xml`: Maven build config and dependency management.
- `PolygonWallpaperCreator/src/main/java/de/sbarth/gordion`: Java application code.
  - `PolygonApplication`: JavaFX `Application` entrypoint.
  - `PolygonApplicationStarter`: launcher class used to start the JavaFX app.
  - `PolygonController`: JavaFX controller for UI interactions.
  - `PolygonWallpaper`: wallpaper generation core logic.
- `PolygonWallpaperCreator/src/main/resources/de/sbarth/gordion`:
  - `polygon-view.fxml`: JavaFX UI layout.
  - `polygon-view.css`: JavaFX styling.
- Runtime artifacts are written to `PolygonWallpaperCreator/target`.

## Tech stack and versions

- Java 25 (`maven-compiler-plugin` source/target set to `25`)
- Maven
- JavaFX (`javafx-controls`, `javafx-fxml`, `javafx-swing`)
- FormsFX
- Spring Core (utility dependency)

## Coding conventions

When generating or modifying code in this repo:

- Follow package naming under `de.sbarth.gordion`.
- Keep classes focused and single-purpose (UI/controller vs generation logic).
- Use JavaFX patterns already present:
  - `@FXML` fields and handler methods in controller classes.
  - FXML controller mapping (`fx:controller`) must match Java package/class names.
- Match existing Java style:
  - 4-space indentation.
  - Opening brace on the same line.
  - Prefer `final` for parameters and local variables when not reassigned.
  - Use `var` for obvious local type inference, consistent with existing code.
- Prefer immutable defaults/constants for configuration values.
- Do not introduce new frameworks or build tools; stay with Maven + JavaFX.

## Testing framework

Testing is configured with Maven + JUnit 5:

- Unit test framework: JUnit Jupiter
- Assertions: AssertJ
- Mocking: Mockito (`mockito-core`, `mockito-junit-jupiter`)

Maven test conventions from `pom.xml`:

- Unit tests: `**/*Test.java` (run by Surefire)
- Integration tests: `**/*IntegrationTest.java` (run by Failsafe)

Current repository state: there is no `src/test` directory yet. Add tests under:

- `PolygonWallpaperCreator/src/test/java/...`

## Build and run

From repository root:

```bash
cd PolygonWallpaperCreator
```

Build and run checks:

```bash
mvn clean verify
```

Run unit tests only:

```bash
mvn test
```

Run integration tests (if present):

```bash
mvn verify
```

Run the JavaFX app:

```bash
mvn clean javafx:run
```

Windows helper script exists:

- `PolygonWallpaperCreator/START.bat`

It sets `JAVA_HOME` and runs `mvn clean javafx:run`.

## Agent guidance

- Prefer minimal, targeted changes in the relevant module (`PolygonWallpaperCreator`).
- Keep UI changes synchronized across FXML, controller fields/handlers, and CSS.
- For generation logic changes, preserve deterministic behavior when `seed` is fixed.
- If adding tests, follow existing naming patterns (`*Test`, `*IntegrationTest`) so Maven picks them up automatically.
