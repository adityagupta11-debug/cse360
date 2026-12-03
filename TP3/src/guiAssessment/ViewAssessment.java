package guiAssessment;

import applicationMain.FoundationsMain;
import assessment.AssessmentReview;
import entityClasses.User;
import guiCuratorLesson.ViewCuratorLesson;
import guiTp3Support.PageLayout;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Assessment form for the lesson selected on the Curator Lesson page. Uses fresh controls per
 * visit. The form displays the selected lesson with editable score and feedback. Tested by
 * {@code Tp3WindowTests.viewerAndRefinementWorkflow}.
 */
public final class ViewAssessment {
  final TextField score = new TextField();
  final TextArea feedback = PageLayout.area("assessment-feedback", true);
  final Label status = new Label();
  private final TextArea content = PageLayout.area("assessment-content", false);
  private final Label saved = new Label();
  private final Button save;

  private ViewAssessment(Stage stage, User curator, int lessonId) {
    var database = FoundationsMain.database;
    var controller = new ControllerAssessment(new ModelAssessment(database), this);
    score.setId("assessment-score");
    score.setPromptText("Integer from 0 to 100");
    score.setMaxWidth(220);
    feedback.setPromptText("Feedback for the Contributor, up to 2,000 characters");
    content.setPrefRowCount(8);
    saved.setId("assessment-saved");
    saved.setWrapText(true);
    save = PageLayout.button("Save assessment", "assessment-save", controller::save);
    save.getStyleClass().add("primary");
    Button reload = PageLayout.button("Reload lesson", "assessment-reload", () -> controller.load(lessonId));
    VBox form = new VBox(12, PageLayout.field("Lesson", content), saved,
        PageLayout.field("Score out of 100", score), PageLayout.field("Feedback", feedback),
        new HBox(10, save, reload));
    PageLayout.show(stage, curator, database, "Curator", "Lesson assessment", form, status,
        () -> ViewCuratorLesson.displayCuratorLesson(stage, curator, lessonId));
    controller.load(lessonId);
  }

  /**
   * Open assessment for the selected lesson.
   * @param stage existing application stage
   * @param curator current displayed user; authorization comes from the database session
   * @param lessonId selected lesson identity
   */
  public static void display(Stage stage, User curator, int lessonId) {
    new ViewAssessment(stage, curator, lessonId);
  }

  void clear() {
    content.clear();
    saved.setText("");
    score.clear();
    feedback.clear();
    score.setDisable(true);
    feedback.setDisable(true);
    save.setDisable(true);
  }

  void populate(AssessmentReview review) {
    var lesson = review.lesson();
    content.setText(lesson.title() + "\nCategory: " + lesson.category() + "\n\nSituation\n"
        + lesson.situation() + "\n\nLesson learned\n" + lesson.lessonText());
    var assessment = review.assessment();
    if (assessment == null) {
      saved.setText("Not assessed yet");
    } else {
      saved.setText((assessment.isCurrent(lesson) ? "Saved assessment" : "Lesson changed. Reassessment required.")
          + " | " + assessment.assessorName() + " | " + assessment.savedAt());
      score.setText(Integer.toString(assessment.score()));
      feedback.setText(assessment.feedback());
    }
    score.setDisable(false);
    feedback.setDisable(false);
    save.setDisable(false);
  }
}
