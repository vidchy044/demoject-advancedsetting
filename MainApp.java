package se233.demoject.view;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.DragEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.stage.DirectoryChooser;
import se233.demoject.controller.ConversionTask;
import se233.demoject.model.AudioFile;
import se233.demoject.model.ConversionConfig;
import se233.demoject.model.FileItem;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainApp extends Application {

    private ListView<FileItem> fileList;
    private ChoiceBox<String> formatChoice;
    private ChoiceBox<Integer> sampleRateChoice;
    private ChoiceBox<Integer> channelChoice;
    private Slider qualitySlider;
    private Label qualityLabel;
    private Button advancedSettingsButton; //advance setting button
    private VBox advancedSettingsPanel;//advance setting panel
    private ChoiceBox<Integer> constantBitrateChoice; // Added for constant bitrate choices
    private ChoiceBox<Integer> variableBitrateChoice; // Added for variable bitrate choices

    private final ExecutorService executor = Executors.newFixedThreadPool(4);
    private File outputDir;

    @Override
    public void start(Stage stage) {
        BorderPane root = new BorderPane();

        // Drop zone
        VBox dropZone = new VBox(10);
        dropZone.setStyle("-fx-border-color: gray; -fx-border-style: dashed; -fx-padding: 40;");
        Label dropLabel = new Label("Drag and Drop Audio Files Here");
        fileList = new ListView<>();

        fileList.setCellFactory(param -> new ListCell<FileItem>() {
            @Override
            protected void updateItem(FileItem item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                } else {
                    HBox box = new HBox(10, new Label(new File(item.getFilePath()).getName()), item.getProgressBar());
                    setGraphic(box);
                }
            }
        });

        dropZone.getChildren().addAll(dropLabel, fileList);
        root.setCenter(dropZone);

        // Config panel
        VBox configPanel = new VBox(15);
        configPanel.setStyle("-fx-padding: 30;");

        // Format
        formatChoice = new ChoiceBox<>();
        formatChoice.getItems().addAll("mp3", "wav", "m4a", "flac");
        formatChoice.setValue("mp3"); //default

        // Quality slider (kbps)
        qualitySlider = new Slider(64, 320, 128);
        qualitySlider.setShowTickLabels(true);
        qualitySlider.setShowTickMarks(true);
        qualitySlider.setMajorTickUnit(64);
        qualitySlider.setMinorTickCount(0);
        qualitySlider.setBlockIncrement(64);

        qualityLabel = new Label("128 kbps (Standard)"); //default
        qualitySlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            int bitrate = (newVal.intValue() / 64) * 64;
            if (bitrate <= 64) {
                qualityLabel.setText("64 kbps (Economy)");
            } else if (bitrate <= 128) {
                qualityLabel.setText("128 kbps (Standard)");
            } else if (bitrate <= 192) {
                qualityLabel.setText("192 kbps (Good)");
            } else {
                qualityLabel.setText("320 kbps (Best)");
            }

            FileItem selected = fileList.getSelectionModel().getSelectedItem();
            if (selected != null) {
                selected.getConfig().setBitrate(bitrate * 1000);
            }
        });

        // Advanced Settings Button
        advancedSettingsButton = new Button("Advanced Settings");
        advancedSettingsButton.setOnAction(e -> toggleAdvancedSettings());

        // Advanced Settings Panel
        advancedSettingsPanel = new VBox(15);
        advancedSettingsPanel.setStyle("-fx-padding: 10;");
        advancedSettingsPanel.setVisible(false);
        advancedSettingsPanel.setStyle("-fx-border-color: #4c4c4c;");//กรอบสีเทา

        //ตัวเลือกในไบเรทว่าจะเอา constant or variable แบบติ้กเอา
        RadioButton constantBitrateRadio = new RadioButton("Constant Bitrate");
        RadioButton variableBitrateRadio = new RadioButton("Variable Bitrate");
        ToggleGroup bitrateGroup = new ToggleGroup();
        constantBitrateRadio.setToggleGroup(bitrateGroup);
        variableBitrateRadio.setToggleGroup(bitrateGroup);

        constantBitrateRadio.setSelected(true);  // Default to Constant Bitrate

        //Constant Bitrate options (32kbps, 40kbps, 48kbps, etc.)
        constantBitrateChoice = new ChoiceBox<>();
        constantBitrateChoice.getItems().addAll(32, 40, 48, 56, 64, 80, 128);
        constantBitrateChoice.setValue(128); // Default value
        constantBitrateChoice.setVisible(true); // Initially visible as Constant bitrate is selected by default

        // **Variable Bitrate options** - Added to the UI
        variableBitrateChoice = new ChoiceBox<>();
        variableBitrateChoice.getItems().addAll(0, 4, 5, 6, 7, 8, 9);
        variableBitrateChoice.setValue(0);// Default value
        variableBitrateChoice.setVisible(false); // Initially hidden, visible as Variable bitrate is selected

        //Listener for toggling(สลับ) between Constant and Variable Bitrate, to show/hide the appropriate controls
        bitrateGroup.selectedToggleProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue == constantBitrateRadio) {
                constantBitrateChoice.setVisible(true);  // Show constant bitrate dropdown
                variableBitrateChoice.setVisible(false); // Hide variable bitrate options
            } else {
                constantBitrateChoice.setVisible(false); // Hide constant bitrate dropdown
                variableBitrateChoice.setVisible(true);  // Show variable bitrate options
            }
        });

        // Sample Rate
        sampleRateChoice = new ChoiceBox<>();
        sampleRateChoice.getItems().addAll(22050, 44100, 48000);
        sampleRateChoice.setValue(44100);
        sampleRateChoice.valueProperty().addListener((obs, oldVal, newVal) -> {
            FileItem selected = fileList.getSelectionModel().getSelectedItem();
            if (selected != null) {
                selected.getConfig().setSampleRate(newVal);
            }
        });

        // Channels
        channelChoice = new ChoiceBox<>();
        channelChoice.getItems().addAll(1, 2);
        channelChoice.setValue(2);
        channelChoice.valueProperty().addListener((obs, oldVal, newVal) -> {
            FileItem selected = fileList.getSelectionModel().getSelectedItem();
            if (selected != null) {
                selected.getConfig().setChannels(newVal);
            }
        });

        // Output folder chooser
        Button chooseOutputButton = new Button("Choose Output Folder");
        Label outputDirLabel = new Label("Not selected");

        // Default output folder = AudioConverterOutput
        outputDir = new File(System.getProperty("user.home") + "/AudioConverterOutput");
        if (!outputDir.exists()) outputDir.mkdirs();
        outputDirLabel.setText(outputDir.getAbsolutePath());

        chooseOutputButton.setOnAction(e -> {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("Select Output Folder");
            File selectedDir = chooser.showDialog(stage);
            if (selectedDir != null) {
                outputDir = selectedDir;
                outputDirLabel.setText(outputDir.getAbsolutePath());
            }
        });

        Button convertButton = new Button("Convert");

        // Adding UI components to the config panel
        configPanel.getChildren().addAll(
                new Label("Output Format:"), formatChoice,
                new Label("Quality:"), qualitySlider, qualityLabel,
                advancedSettingsButton, // Advanced settings button
                advancedSettingsPanel, // Advanced settings panel
                new Label("Output Folder:"), chooseOutputButton, outputDirLabel,
                convertButton
        );

        // Adding advanced settings controls
        advancedSettingsPanel.getChildren().addAll(
                new Label("Bitrate Type:"), constantBitrateRadio, variableBitrateRadio,
                new Label("Constant Bitrate:"), constantBitrateChoice,
                new Label("Variable Bitrate:"), variableBitrateChoice,
                new Label("Sample Rate (kHz):"), sampleRateChoice,
                new Label("Channels:"), channelChoice
        );

        root.setRight(configPanel);

        // Drag and drop functionality
        fileList.setOnDragOver(event -> {
            if (event.getGestureSource() != fileList && event.getDragboard().hasFiles()) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });
        fileList.setOnDragDropped((DragEvent event) -> {
            List<File> files = event.getDragboard().getFiles();
            for (File f : files) {
                if (isSupportedFormat(f)) {
                    ConversionConfig config = new ConversionConfig(
                            formatChoice.getValue(),
                            (int) qualitySlider.getValue() * 1000,
                            sampleRateChoice.getValue(),
                            channelChoice.getValue()
                    );
                    fileList.getItems().add(new FileItem(f.getAbsolutePath(), config));

                    // reset panel = default
                    formatChoice.setValue("mp3");
                    qualitySlider.setValue(128);
                    sampleRateChoice.setValue(44100);
                    channelChoice.setValue(1);
                } else {
                    Alert alert = new Alert(Alert.AlertType.WARNING, "Unsupported file: " + f.getName());
                    alert.showAndWait();
                }
            }
            event.setDropCompleted(true);
            event.consume();
        });

        //Two-way sync: เวลาเลือกไฟล์ → โหลด config กลับมา
        fileList.getSelectionModel().selectedItemProperty().addListener((obs, oldItem, newItem) -> {
            if (newItem != null) {
                ConversionConfig cfg = newItem.getConfig();
                formatChoice.setValue(cfg.getFormat());
                qualitySlider.setValue(cfg.getBitrate() / 1000.0);
                sampleRateChoice.setValue(cfg.getSampleRate());
                channelChoice.setValue(cfg.getChannels());
            }
        });

        // Format sync
        formatChoice.valueProperty().addListener((obs, oldVal, newVal) -> {
            FileItem selected = fileList.getSelectionModel().getSelectedItem();
            if (selected != null) {
                selected.getConfig().setFormat(newVal);
            }
        });

        // Convert
        convertButton.setOnAction(e -> startConversion());

        Scene scene = new Scene(root, 800, 800);  // ขยายให้มันยาวพอสำหรับ advance panel

        stage.setTitle("Audio Converter");
        stage.setScene(scene);
        stage.show();
    }
    private void toggleAdvancedSettings() {
        advancedSettingsPanel.setVisible(!advancedSettingsPanel.isVisible());
    }

    private void startConversion() { //ถ้ากด convert โดยที่ยังไมได้ใส่ไฟล์จะขึ้้นงี้
        if (outputDir == null) {
            Alert alert = new Alert(Alert.AlertType.WARNING, "Please choose an output folder first");
            alert.showAndWait();
            return;
        }

        for (FileItem item : fileList.getItems()) {
            ConversionConfig config = item.getConfig();
            AudioFile af = new AudioFile(item.getFilePath());
            executor.submit(new ConversionTask(af, config, outputDir, item.getProgressBar()));
        }
    }

    private boolean isSupportedFormat(File f) {
        String name = f.getName().toLowerCase();
        return name.endsWith(".mp3") || name.endsWith(".wav") || name.endsWith(".m4a") || name.endsWith(".flac");
    }

    public static void main(String[] args) {
        launch();
    }
}
//play the audio file while converting , Volume control , speed x1.5 x1.75 x2
//ที่จะทำหลังพัดรันแปลงไฟล์และตรวจว่าไฟล์เปลี่ยนตามมั้ยถ้าปรับตรง advance setting คือ play the audio file while converting , Volume control
//เดี๋ยวถ้ารันไม่ได้แล้วพัดต้องแก้ ถ้าแก้เสร็จส่งกลับมาให้นี่ทำ feature play the audio file while converting , Volume control ต่อก็ได้