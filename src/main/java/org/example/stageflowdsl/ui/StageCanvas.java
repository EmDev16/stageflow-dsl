package org.example.stageflowdsl.ui;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import org.example.stageflowdsl.model.ActorState;
import org.example.stageflowdsl.model.Point;
import org.example.stageflowdsl.model.Stage;
import org.example.stageflowdsl.model.Timeline;

import java.util.List;

/**
 * Draws the stage from above (back at the top, audience at the bottom) and the actors at time t.
 * Everything is drawn from one method, {@link #draw(double)}, so playback just calls it every frame.
 */
public class StageCanvas extends Canvas {

    private static final Color[] ACTOR_COLORS = {
            Color.web("#c0392b"), Color.web("#2471a3"), Color.web("#229954"),
            Color.web("#b9770e"), Color.web("#7d3c98"), Color.web("#17a589"),
            Color.web("#cb4335"), Color.web("#2e4053")
    };

    private Timeline timeline = Timeline.empty(Stage.DEFAULT);
    private double time;

    // Mapping from metres to pixels, recomputed on every draw (so resizing just works).
    private double scale;
    private double originX;
    private double originY;

    public StageCanvas() {
        widthProperty().addListener(o -> draw(time));
        heightProperty().addListener(o -> draw(time));
    }

    public void setTimeline(Timeline timeline) {
        this.timeline = timeline;
        draw(Math.min(time, timeline.duration()));
    }

    public Timeline timeline() {
        return timeline;
    }

    /** Draws one frame for time {@code t} (seconds). */
    public void draw(double t) {
        this.time = t;
        GraphicsContext g = getGraphicsContext2D();
        double w = getWidth();
        double h = getHeight();
        Stage stage = timeline.stage();

        // Fit the stage plus 1 m of wing on each side and some room for the labels.
        double labelSpace = 28;
        scale = Math.min((w - 20) / (stage.width() + 2), (h - 2 * labelSpace - 10) / stage.depth());
        scale = Math.max(scale, 1);
        originX = (w - stage.width() * scale) / 2;
        originY = labelSpace + 5;

        // Background (wings) and stage floor
        g.setFill(Color.web("#2b2b2b"));
        g.fillRect(0, 0, w, h);
        g.setFill(Color.web("#efe6d5"));
        g.fillRect(originX, originY, stage.width() * scale, stage.depth() * scale);

        // Curtain line at the back
        g.setStroke(Color.web("#8e1b1b"));
        g.setLineWidth(6);
        g.strokeLine(originX, originY, originX + stage.width() * scale, originY);

        // 3 x 3 acting areas
        g.setStroke(Color.web("#c9bca5"));
        g.setLineWidth(1);
        g.setLineDashes(6, 6);
        for (int i = 1; i <= 2; i++) {
            double x = originX + stage.width() * scale * i / 3;
            double y = originY + stage.depth() * scale * i / 3;
            g.strokeLine(x, originY, x, originY + stage.depth() * scale);
            g.strokeLine(originX, y, originX + stage.width() * scale, y);
        }
        g.setLineDashes();

        // Area names
        g.setFill(Color.web("#a8997e"));
        g.setFont(Font.font("System", 10));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        for (String name : Stage.positionNames()) {
            Point p = stage.position(name).orElseThrow();
            g.fillText(name, px(p.x()), py(p.y()) + 0.45 * scale);
        }

        // Back / audience labels
        g.setFill(Color.web("#e0e0e0"));
        g.setFont(Font.font("System", FontWeight.BOLD, 12));
        g.fillText("BACK (curtains)  -  UPSTAGE", w / 2, labelSpace / 2);
        g.fillText("AUDIENCE  -  DOWNSTAGE", w / 2, originY + stage.depth() * scale + labelSpace / 2 + 5);

        // Actors
        List<String> names = timeline.actorNames();
        for (ActorState actor : timeline.statesAt(t)) {
            Color color = ACTOR_COLORS[Math.max(0, names.indexOf(actor.name())) % ACTOR_COLORS.length];
            drawActor(g, actor, color);
        }
    }

    private void drawActor(GraphicsContext g, ActorState a, Color color) {
        double x = px(a.position().x());
        double y = py(a.position().y());
        double r = Math.max(8, 0.3 * scale);

        if (a.sitting()) {
            // Sitting: a square (chair) instead of a circle
            g.setFill(color.deriveColor(0, 1, 1, 0.85));
            g.fillRect(x - r, y - r, 2 * r, 2 * r);
            g.setStroke(Color.BLACK);
            g.setLineWidth(1.5);
            g.strokeRect(x - r, y - r, 2 * r, 2 * r);
        } else {
            g.setFill(color);
            g.fillOval(x - r, y - r, 2 * r, 2 * r);
            g.setStroke(Color.BLACK);
            g.setLineWidth(1.5);
            g.strokeOval(x - r, y - r, 2 * r, 2 * r);
        }

        // Facing: a line from the centre in the direction the actor looks
        g.setStroke(Color.BLACK);
        g.setLineWidth(2.5);
        g.strokeLine(x, y, x + Math.cos(a.facing()) * r * 1.7, y + Math.sin(a.facing()) * r * 1.7);

        // Name below, emotion above
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.TOP);
        g.setFill(Color.BLACK);
        g.setFont(Font.font("System", FontWeight.BOLD, 12));
        g.fillText(a.name(), x, y + r + 3);
        if (a.emotion() != null) {
            g.setTextBaseline(VPos.BOTTOM);
            g.setFont(Font.font("System", FontPosture.ITALIC, 12));
            g.setFill(Color.web("#5b2c6f"));
            g.fillText("(" + a.emotion() + ")", x, y - r - 3);
        }
    }

    private double px(double metres) {
        return originX + metres * scale;
    }

    private double py(double metres) {
        return originY + metres * scale;
    }
}
