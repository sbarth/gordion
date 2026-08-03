package de.sbarth.gordion;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.Observable;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

public class PolygonController implements InvalidationListener {
    @FXML
    private ComboBox<PolygonWallpaper.GradientDirection> gradientDirectionComboBox;
    @FXML
    private ComboBox<PolygonWallpaper.StylePreset> stylePresetComboBox;
    @FXML
    private ImageView previewImageView;
    @FXML
    private ProgressIndicator generateImageProgressIndicator;
    @FXML
    private Spinner<Integer> colorBandsSpinner; // > 0
    @FXML
    private Spinner<Double> detailLevelSpinner; // > 0.0
    @FXML
    private Spinner<Double> faceColorVariantsSpinner; // 0.0 - 0.5
    @FXML
    private Spinner<Double> meshJitterSpinner; // 0.0 - 0.9
    @FXML
    private TextField heightTextField;
    @FXML
    private TextField seedTextField;
    @FXML
    private TextField widthTextField;
    @FXML
    private VBox colorPickersRoot;

    private final List<ColorPicker> colorPickers = new ArrayList<>();
    private final ScheduledExecutorService executorService = Executors.newScheduledThreadPool(1);
    private ScheduledFuture<?> currentTask = null;

    @FXML
    private void initialize() {
        // Registriere Shutdown-Hook, wenn die Stage geschlossen wird
        Platform.runLater(() -> {
            javafx.scene.Node node = colorPickersRoot;
            javafx.stage.Stage stage = (javafx.stage.Stage) node.getScene().getWindow();
            stage.setOnCloseRequest(event -> shutdown());
        });

        gradientDirectionComboBox.getItems().addAll(PolygonWallpaper.GradientDirection.values());
        gradientDirectionComboBox.getSelectionModel().select(PolygonWallpaper.GradientDirection.DIAGONAL);

        stylePresetComboBox.getItems().addAll(PolygonWallpaper.StylePreset.values());
        stylePresetComboBox.getSelectionModel().select(PolygonWallpaper.StylePreset.BALANCED);
        stylePresetComboBox.valueProperty().addListener((observable, oldValue, newValue) -> {
            colorBandsSpinner.getValueFactory().setValue(Integer.valueOf(newValue.colorBands));
            meshJitterSpinner.getValueFactory().setValue(Double.valueOf(newValue.meshJitter));
            faceColorVariantsSpinner.getValueFactory().setValue(Double.valueOf(newValue.faceColorVariance));

            generate();
        });

        colorBandsSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 20, 8, 1));
        detailLevelSpinner.setValueFactory(new SpinnerValueFactory.DoubleSpinnerValueFactory(0.1, Double.MAX_VALUE, 1.5, 0.1));
        faceColorVariantsSpinner.setValueFactory(new SpinnerValueFactory.DoubleSpinnerValueFactory(0.0, 0.9, 0.08, 0.01));
        meshJitterSpinner.setValueFactory(new SpinnerValueFactory.DoubleSpinnerValueFactory(0.0, 0.5, 0.48, 0.01));

        addColorPickers();
        addListeners();
        generate();
    }

    private void addColorPickers() {
        addSingleColorPicker(Color.web("#0F3D8A"), false);
        addSingleColorPicker(Color.web("#2A7FFF"), false);
    }

    private void addSingleColorPicker(final Color color, final boolean removable) {
        final var root = new HBox(5);
        colorPickersRoot.getChildren().add(root);

        final var colorPicker = new ColorPicker();
        colorPicker.setValue(color);
        colorPicker.valueProperty().addListener(this);
        root.getChildren().add(colorPicker);
        colorPickers.add(colorPicker);

        if (removable) {
            final var removeButton = new Button("-");
            root.getChildren().add(removeButton);
            removeButton.setOnAction((e) -> {
                colorPickersRoot.getChildren().remove(root);
                colorPickers.remove(colorPicker);
                generate();
            });
        }
    }

    private void addListeners() {
        colorBandsSpinner.valueProperty().addListener(this);
        detailLevelSpinner.valueProperty().addListener(this);
        faceColorVariantsSpinner.valueProperty().addListener(this);
        gradientDirectionComboBox.valueProperty().addListener(this);
        heightTextField.textProperty().addListener(this);
        meshJitterSpinner.valueProperty().addListener(this);
        seedTextField.textProperty().addListener(this);
        // stylePresetComboBox.valueProperty().addListener(this); // will be handled differently as it changes other values
        widthTextField.textProperty().addListener(this);
    }

    @Override
    public void invalidated(Observable observable) {
        generate();
    }

    @FXML
    public void onAddColorClicked(final ActionEvent event) {
        addSingleColorPicker(Color.web("#00A8E8"), true);
        generate();
    }

    @FXML
    public void onRandomizeSeedClicked(final ActionEvent event) {
        seedTextField.setText(String.valueOf((long) (Math.random() * Long.MAX_VALUE)));
        generate();
    }

    @FXML
    public void onSaveClicked(final ActionEvent event) {}

    @FXML
    public void onGenerateClicked(final ActionEvent event) {
        generate();
    }

    private void generate() {
        generateImageProgressIndicator.setVisible(true);

        if (currentTask != null && !currentTask.isDone()) {
            currentTask.cancel(true);
        }

        currentTask = executorService.schedule(() -> {
            generateImage();
            showImage();
        }, 200, TimeUnit.MILLISECONDS);
    }

    private void generateImage() {
        try {
            final Path outputPath = Path.of("target", "polygon-wallpaper-temp.png");
            final Path savedPath = PolygonWallpaper.builder()
                    .size(Integer.parseInt(widthTextField.getText()), Integer.parseInt(heightTextField.getText()))
                    .gradientColors(colorPickers.stream().map(ColorPicker::getValue).toList().toArray(new Color[colorPickers.size()]))
                    .gradientDirection(gradientDirectionComboBox.getValue())
                    .stylePreset(stylePresetComboBox.getValue())
                    .detailLevel(detailLevelSpinner.getValue().doubleValue())
                    .seed(Long.parseLong(seedTextField.getText()))
                    .meshJitter(meshJitterSpinner.getValue().doubleValue())
                    .colorBands(colorBandsSpinner.getValue().intValue())
                    .faceColorVariance(faceColorVariantsSpinner.getValue().doubleValue())
                    .build()
                    .savePng(outputPath);
            System.out.println("Wallpaper gespeichert unter: " + savedPath.toAbsolutePath());
        } catch (final Exception e) {
            System.err.println("Fehler bei der Generierung des Bildes: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void showImage() {
        try {
            Platform.runLater(() -> {
                final Path imagePath = Path.of("target", "polygon-wallpaper-temp.png");
                if (imagePath.toFile().exists()) {
                    final Image image = new Image(imagePath.toFile().toURI().toString());
                    previewImageView.setImage(image);
                } else {
                    System.err.println("Fehler: Generiertes Bild nicht gefunden unter " + imagePath.toAbsolutePath());
                }
                generateImageProgressIndicator.setVisible(false);
            });
        } catch (final Exception e) {
            System.err.println("Fehler beim Anzeigen des Bildes: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Shutdown-Methode zum ordnungsgemäßen Herunterfahren der Anwendung.
     * Bricht alle laufenden Tasks ab und fahrt den ExecutorService herunter.
     */
    private void shutdown() {
        // Aktuell laufende Task abbrechen
        if (currentTask != null && !currentTask.isDone()) {
            currentTask.cancel(true);
        }

        // ExecutorService herunterfahren
        try {
            executorService.shutdown();
            // Warte bis zu 5 Sekunden auf die Beendigung der Tasks
            if (!executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                // Falls Tasks noch laufen, erzwinge Beendigung
                executorService.shutdownNow();
                if (!executorService.awaitTermination(1, TimeUnit.SECONDS)) {
                    System.err.println("ExecutorService konnte nicht ordnungsgemäß beendet werden");
                }
            }
        } catch (final InterruptedException e) {
            // Erzwinge Beendigung bei Interruption
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
            System.err.println("ExecutorService wurde unterbrochen: " + e.getMessage());
        }
    }
}
