package org.example.stageflowdsl.ui;

import javafx.animation.AnimationTimer;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Separator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.example.stageflowdsl.db.SavedScene;
import org.example.stageflowdsl.db.SceneDao;
import org.example.stageflowdsl.model.ScriptError;
import org.example.stageflowdsl.model.Timeline;
import org.example.stageflowdsl.parser.ScriptAnalyzer;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * The StageFlow window: script editor on the left, live stage on the right,
 * playback and save/load at the top, errors at the bottom.
 * <p>
 * Threads: parsing and database work run on a small thread pool, never on the JavaFX
 * Application Thread, so the window never freezes. Results come back through
 * {@link Task#setOnSucceeded}, which JavaFX always runs on the UI thread.
 */
public class StageFlowApp extends Application {

    private static final String EXAMPLES = "/org/example/stageflowdsl/examples/";

    /** 2 worker threads. Daemon threads, so they never keep the app alive after the window closes. */
    private final ExecutorService pool = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "stageflow-worker");
        thread.setDaemon(true);
        return thread;
    });
    /** Every parse gets a number; only the result of the newest parse is shown. */
    private final AtomicLong parseGeneration = new AtomicLong();

    private final TextArea editor = new TextArea();
    private final StageCanvas canvas = new StageCanvas();
    private final ListView<ScriptError> errorList = new ListView<>();
    private final Label status = new Label("Ready");
    private final Label timeLabel = new Label("0.0 / 0.0 s");
    private final Button playButton = new Button("Play");
    private final Button pauseButton = new Button("Pause");
    private final Button resetButton = new Button("Reset");
    private final MenuButton examplesButton = new MenuButton("Examples");
    private final TextField nameField = new TextField();
    private final Button saveButton = new Button("Save");
    private final ComboBox<SavedScene> sceneBox = new ComboBox<>();
    private final Button loadButton = new Button("Load");

    private SceneDao dao;
    private boolean scriptValid;
    private double time;
    private long lastFrame;

    /** Called by JavaFX about 60 times per second while playing. */
    private final AnimationTimer timer = new AnimationTimer() {
        @Override
        public void handle(long now) {
            if (lastFrame > 0) {
                time += (now - lastFrame) / 1_000_000_000.0;   // real elapsed time, independent of frame rate
            }
            lastFrame = now;
            double end = canvas.timeline().duration();
            if (time >= end) {
                time = end;
                stopPlayback();
            }
            canvas.draw(time);
            updateTimeLabel();
        }
    };

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage window) {
        // --- editor + live parsing (debounced: parse 300 ms after the last key press) ---
        editor.setFont(Font.font("Monospaced", 14));
        editor.setPromptText("ACTOR Sam enters stage_left;\nSam moves to center in 2s;");
        PauseTransition debounce = new PauseTransition(Duration.millis(300));
        debounce.setOnFinished(e -> parseInBackground());
        editor.textProperty().addListener((obs, oldText, newText) -> debounce.playFromStart());

        // --- stage canvas, resized with its pane ---
        Pane canvasHolder = new Pane(canvas);
        canvasHolder.setMinSize(300, 200);
        canvas.widthProperty().bind(canvasHolder.widthProperty());
        canvas.heightProperty().bind(canvasHolder.heightProperty());

        SplitPane center = new SplitPane(editor, canvasHolder);
        center.setDividerPositions(0.36);

        // --- toolbar ---
        playButton.setOnAction(e -> play());
        pauseButton.setOnAction(e -> stopPlayback());
        resetButton.setOnAction(e -> reset());
        examplesButton.getItems().addAll(
                example("Short", "short.stage"),
                example("Normal", "normal.stage"),
                example("Romeo and Juliet (balcony)", "balcony.stage"),
                example("Broken (error demo)", "broken.stage"));
        nameField.setPromptText("Scene name");
        nameField.setPrefColumnCount(14);
        saveButton.setOnAction(e -> save());
        sceneBox.setPromptText("Saved scenes");
        sceneBox.setPrefWidth(180);
        loadButton.setOnAction(e -> load());
        timeLabel.setMinWidth(90);

        HBox toolbar = new HBox(8, playButton, pauseButton, resetButton, timeLabel,
                new Separator(Orientation.VERTICAL), examplesButton,
                new Separator(Orientation.VERTICAL), nameField, saveButton, sceneBox, loadButton);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(8));

        // --- errors + status ---
        errorList.setPrefHeight(120);
        errorList.setPlaceholder(new Label("No errors"));
        errorList.setOnMouseClicked(e -> {
            ScriptError error = errorList.getSelectionModel().getSelectedItem();
            if (error != null) {
                jumpToLine(error.line());
            }
        });
        status.setPadding(new Insets(4, 8, 4, 8));
        VBox bottom = new VBox(status, errorList);

        BorderPane root = new BorderPane(center, toolbar, null, bottom, null);
        Scene scene = new Scene(root, 1250, 760);
        scene.getStylesheets().add(StageFlowApp.class.getResource("stageflow.css").toExternalForm());

        window.setTitle("StageFlow - stage blocking DSL");
        window.setScene(scene);
        window.show();

        initDatabase();
        loadExample("balcony.stage");
    }

    @Override
    public void stop() {
        timer.stop();
        pool.shutdownNow();   // stop the worker threads when the window closes
    }

    // ===== parsing on a background thread =====

    private void parseInBackground() {
        long generation = parseGeneration.incrementAndGet();
        String script = editor.getText();        // read UI state on the UI thread

        Task<ScriptAnalyzer.Analysis> task = new Task<>() {
            @Override
            protected ScriptAnalyzer.Analysis call() {
                return ScriptAnalyzer.analyze(script);   // runs on a worker thread
            }
        };
        task.setOnSucceeded(e -> {                       // back on the UI thread
            if (generation == parseGeneration.get()) {   // ignore results of older, slower parses
                showAnalysis(task.getValue());
            }
        });
        task.setOnFailed(e -> showStatus("Unexpected problem while parsing: " + task.getException(), true));
        pool.submit(task);
    }

    private void showAnalysis(ScriptAnalyzer.Analysis analysis) {
        errorList.getItems().setAll(analysis.errors());
        scriptValid = analysis.ok();
        if (scriptValid) {
            Timeline timeline = analysis.timeline();
            time = Math.min(time, timeline.duration());
            canvas.setTimeline(timeline);
            canvas.draw(time);
            showStatus("OK  |  " + summary(timeline), false);
        } else {
            stopPlayback();
            int n = analysis.errors().size();
            showStatus(n + (n == 1 ? " error" : " errors")
                    + "  |  the stage shows the last valid version  |  click an error to jump to its line", true);
        }
        playButton.setDisable(!scriptValid);
        updateTimeLabel();
    }

    private static String summary(Timeline timeline) {
        if (timeline.actorNames().isEmpty()) {
            return "no actors yet";
        }
        String actors = timeline.movesPerActor().entrySet().stream()
                .map(entry -> entry.getKey() + " (" + entry.getValue() + (entry.getValue() == 1 ? " move)" : " moves)"))
                .collect(Collectors.joining(", "));
        return actors + "  |  " + String.format("%.1f s", timeline.duration());
    }

    // ===== playback =====

    private void play() {
        if (!scriptValid) {
            return;
        }
        if (time >= canvas.timeline().duration()) {
            time = 0;   // play again after the end
        }
        lastFrame = 0;
        timer.start();
    }

    private void stopPlayback() {
        timer.stop();
        lastFrame = 0;
    }

    private void reset() {
        stopPlayback();
        time = 0;
        canvas.draw(0);
        updateTimeLabel();
    }

    private void updateTimeLabel() {
        timeLabel.setText(String.format("%.1f / %.1f s", time, canvas.timeline().duration()));
    }

    // ===== database (also on the thread pool) =====

    private void initDatabase() {
        setDatabaseControlsDisabled(true);
        Task<SceneDao> task = new Task<>() {
            @Override
            protected SceneDao call() throws Exception {
                return new SceneDao(SceneDao.DEFAULT_URL);
            }
        };
        task.setOnSucceeded(e -> {
            dao = task.getValue();
            setDatabaseControlsDisabled(false);
            refreshScenes();
        });
        task.setOnFailed(e -> showStatus("Database not available, saving is disabled: "
                + task.getException().getMessage(), true));
        pool.submit(task);
    }

    private void save() {
        String name = nameField.getText().trim();
        if (name.isEmpty()) {
            showStatus("Give the scene a name before saving", true);
            return;
        }
        String script = editor.getText();
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                dao.save(name, script);
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            showStatus("Saved '" + name + "'", false);
            refreshScenes();
        });
        task.setOnFailed(e -> showStatus("Could not save: " + task.getException().getMessage(), true));
        pool.submit(task);
    }

    private void refreshScenes() {
        Task<List<SavedScene>> task = new Task<>() {
            @Override
            protected List<SavedScene> call() throws Exception {
                // Stream: most recently saved first
                return dao.findAll().stream()
                        .sorted(Comparator.comparing(SavedScene::updatedAt).reversed())
                        .toList();
            }
        };
        task.setOnSucceeded(e -> sceneBox.getItems().setAll(task.getValue()));
        task.setOnFailed(e -> showStatus("Could not load saved scenes: " + task.getException().getMessage(), true));
        pool.submit(task);
    }

    private void load() {
        SavedScene scene = sceneBox.getValue();
        if (scene == null) {
            showStatus("Choose a saved scene first", true);
            return;
        }
        editor.setText(scene.script());
        nameField.setText(scene.name());
        reset();
    }

    private void setDatabaseControlsDisabled(boolean disabled) {
        saveButton.setDisable(disabled);
        loadButton.setDisable(disabled);
        sceneBox.setDisable(disabled);
    }

    // ===== small helpers =====

    private MenuItem example(String label, String file) {
        MenuItem item = new MenuItem(label);
        item.setOnAction(e -> loadExample(file));
        return item;
    }

    private void loadExample(String file) {
        try (InputStream in = StageFlowApp.class.getResourceAsStream(EXAMPLES + file)) {
            if (in == null) {
                showStatus("Example not found: " + file, true);
                return;
            }
            editor.setText(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            nameField.clear();
            reset();
        } catch (IOException ex) {
            showStatus("Could not read example: " + ex.getMessage(), true);
        }
    }

    /** Selects the given line in the editor (used when an error is clicked). */
    private void jumpToLine(int line) {
        String text = editor.getText();
        int start = 0;
        for (int i = 1; i < line; i++) {
            int newline = text.indexOf('\n', start);
            if (newline < 0) {
                start = text.length();
                break;
            }
            start = newline + 1;
        }
        int end = text.indexOf('\n', start);
        if (end < 0) {
            end = text.length();
        }
        editor.requestFocus();
        editor.selectRange(start, end);
    }

    private void showStatus(String message, boolean problem) {
        status.setText(message);
        status.setStyle(problem ? "-fx-text-fill: #b03a2e;" : "-fx-text-fill: #1e8449;");
    }
}
