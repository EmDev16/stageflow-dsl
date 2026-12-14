module org.example.stageflowdsl {
    requires javafx.controls;
    requires javafx.fxml;
    requires org.antlr.antlr4.runtime;


    opens org.example.stageflowdsl to javafx.fxml;
    exports org.example.stageflowdsl;
}