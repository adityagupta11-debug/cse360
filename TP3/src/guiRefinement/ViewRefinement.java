package guiRefinement;

import applicationMain.FoundationsMain;
import entityClasses.*;
import guiTp3Support.PageLayout;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

/**
 * KAN-31 side-by-side review. Original and proposed text are separate; preparing a suggestion does
 * not save it into lessonDB. Entry is frozen during review to prevent applying unseen edits. Tested
 * by Tp3WindowTests.viewerAndRefinementWorkflow and RefinementFeatureTest.
 *
 * @author Kanish Garg
 */
public final class ViewRefinement {
  final int lessonId;
  final Stage stage;
  final Label status = new Label();
  private final TextArea originalTitle = PageLayout.area("refine-original-title", false),
      originalSituation = PageLayout.area("refine-original-situation", false),
      originalText = PageLayout.area("refine-original-text", false);
  private final TextArea title = PageLayout.area("refine-title", true),
      situation = PageLayout.area("refine-situation", true),
      text = PageLayout.area("refine-text", true);
  private final TextField source = new TextField();
  private final Label sourceLabel = new Label();
  private final Button prepare, generate, copy, apply, discard;
  private RefinementContent original;
  private javafx.scene.Scene scene;

  public static void display(Stage stage, User user, int id) {
    new ViewRefinement(stage, user, id);
  }

  private ViewRefinement(Stage stage, User user, int id) {
    this.stage = stage;
    lessonId = id;
    source.setId("refine-source");
    source.setPromptText("AI tool and model, if known");
    sourceLabel.setId("refine-review-source");
    sourceLabel.setWrapText(true);
    originalTitle.setPrefRowCount(2);
    title.setPrefRowCount(2);
    ControllerRefinement controller =
        new ControllerRefinement(new ModelRefinement(FoundationsMain.database), this);
    copy = PageLayout.button("Copy AI prompt", "refine-copy", controller::prompt);
    generate = PageLayout.button("Generate with local AI", "refine-generate", controller::generate);
    prepare = PageLayout.button("Review pasted wording", "refine-prepare", controller::prepare);
    prepare.getStyleClass().add("primary");
    apply =
        PageLayout.button("Apply reviewed wording", "refine-apply", () -> controller.decide(true));
    apply.getStyleClass().add("primary");
    discard =
        PageLayout.button("Discard suggestion", "refine-discard", () -> controller.decide(false));
    VBox left =
        new VBox(
            8,
            new Label("Original lesson"),
            PageLayout.field("Title", originalTitle),
            PageLayout.field("Situation", originalSituation),
            PageLayout.field("Lesson", originalText));
    VBox right =
        new VBox(
            8,
            new Label("Proposed wording"),
            PageLayout.field("Title (5-100 characters)", title),
            PageLayout.field("Situation (20-2,000 characters)", situation),
            PageLayout.field("Lesson (20-2,000 characters)", text));
    HBox columns = new HBox(18, left, right);
    left.setMinWidth(0);
    right.setMinWidth(0);
    left.setMaxWidth(Double.MAX_VALUE);
    right.setMaxWidth(Double.MAX_VALUE);
    HBox.setHgrow(left, Priority.ALWAYS);
    HBox.setHgrow(right, Priority.ALWAYS);
    Label note =
        new Label(
            "AI suggestions can be wrong. Preserve the author's meaning and reject unsupported"
                + " facts. Nothing changes until you choose Apply.");
    note.setWrapText(true);
    PageLayout.show(
        stage,
        user,
        FoundationsMain.database,
        "Curator",
        "Refine lesson wording",
        new VBox(
            12,
            note,
            new FlowPane(10, 10, copy, generate),
            columns,
            PageLayout.field("AI source for pasted wording", source),
            prepare,
            sourceLabel,
            new FlowPane(10, 10, apply, discard)),
        status,
        () -> guiCuratorLesson.ViewCuratorLesson.displayCuratorLesson(stage, user, id));
    scene = stage.getScene();
    controller.load();
    javafx.application.Platform.runLater(title::requestFocus);
  }

  boolean isCurrent() {
    return stage.getScene() == scene;
  }

  RefinementContent candidate() {
    return new RefinementContent(
        title.getText(), original.category(), situation.getText(), text.getText());
  }

  String sourceName() {
    if (source.getText().isBlank())
      throw new IllegalArgumentException("Name the AI tool that produced the pasted wording.");
    return source.getText().trim();
  }

  void populate(RefinementContent c) {
    original = c;
    originalTitle.setText(c.title());
    originalSituation.setText(c.situation());
    originalText.setText(c.lessonText());
    title.setText(c.title());
    situation.setText(c.situation());
    text.setText(c.lessonText());
  }

  void disableEntry() {
    for (Control control :
        new Control[] {title, situation, text, source, prepare, generate, copy, apply, discard})
      control.setDisable(true);
  }

  void enableEntry() {
    title.setEditable(true);
    situation.setEditable(true);
    text.setEditable(true);
    source.setEditable(true);
    for (Control control : new Control[] {title, situation, text, source, prepare, copy})
      control.setDisable(false);
    generate.setDisable(
        System.getenv("TP3_OLLAMA_MODEL") == null || System.getenv("TP3_OLLAMA_MODEL").isBlank());
    apply.setDisable(true);
    discard.setDisable(true);
    sourceLabel.setText(
        generate.isDisabled()
            ? "Manual AI input is available. Local generation requires an installed Ollama model"
                + " and TP3_OLLAMA_MODEL."
            : "Local AI is configured. You can also paste output from your team's chosen tool.");
  }

  void review(RefinementProposal p) {
    title.setText(p.suggested().title());
    situation.setText(p.suggested().situation());
    text.setText(p.suggested().lessonText());
    disableEntry();
    for (TextInputControl field : new TextInputControl[] {title, situation, text, source}) {
      field.setDisable(false);
      field.setEditable(false);
    }
    apply.setDisable(false);
    discard.setDisable(false);
    discard.setDefaultButton(true);
    sourceLabel.setText("Source: " + p.source() + " | Review: " + p.id() + " | " + p.status());
  }
}
