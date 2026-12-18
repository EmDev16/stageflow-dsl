module org.example.stageflowdsl {
    requires javafx.controls;
    requires javafx.fxml;
    requires org.antlr.antlr4.runtime;
    requires java.sql;
    requires com.h2database;

    // Old IntelliJ template (HelloApplication) - can be removed together with its files.
    opens org.example.stageflowdsl to javafx.fxml;
    exports org.example.stageflowdsl;

    // JavaFX must be able to start StageFlowApp.
    exports org.example.stageflowdsl.ui;
}
