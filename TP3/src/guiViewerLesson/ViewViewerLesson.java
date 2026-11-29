package guiViewerLesson;

import applicationMain.FoundationsMain;
import entityClasses.*;
import guiTp3Support.PageLayout;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

/**
 * KAN-29 Viewer detail has core text and numeric time/effort totals only. No assessment controls,
 * hidden curator values or editable lesson widgets are placed in its scene. Tested by
 * Tp3WindowTests.viewerAndRefinementWorkflow and
 * ViewerFeatureTest.publicProjectionContainsOnlyPublicData.
 *
 * @author Kanish Garg
 */
public final class ViewViewerLesson {
  final Label status = new Label();
  private final Label identity = new Label(), statistics = new Label();
  private final TextArea title = PageLayout.area("viewer-title", false),
      category = PageLayout.area("viewer-category", false),
      situation = PageLayout.area("viewer-situation", false),
      text = PageLayout.area("viewer-text", false);

  public static void display(Stage stage, User user, int id, String query) {
    new ViewViewerLesson(stage, user, id, query);
  }

  private ViewViewerLesson(Stage stage, User user, int id, String query) {
    title.setPrefRowCount(1);
    category.setPrefRowCount(1);
    identity.setWrapText(true);
    statistics.setId("viewer-statistics");
    statistics.setWrapText(true);
    PageLayout.show(
        stage,
        user,
        FoundationsMain.database,
        "Viewer",
        "Explore lesson",
        new VBox(
            12,
            identity,
            PageLayout.field("Title", title),
            PageLayout.field("Category", category),
            PageLayout.field("Situation", situation),
            PageLayout.field("Lesson", text),
            statistics),
        status,
        () -> guiViewer.ViewViewerHome.display(stage, user, query));
    new ControllerViewerLesson(new ModelViewerLesson(FoundationsMain.database), this).load(id);
  }

  void populate(ViewerLesson value) {
    identity.setText("Lesson #" + value.id() + " | Contributor: " + value.author());
    title.setText(value.title());
    category.setText(value.category());
    situation.setText(value.situation());
    text.setText(value.lessonText());
    statistics.setText(
        "Experiences: "
            + value.experienceCount()
            + " | Total duration: "
            + value.durationHours().stripTrailingZeros().toPlainString()
            + " hours | Total effort: "
            + value.effortHours().stripTrailingZeros().toPlainString()
            + " hours");
  }

  void clear() {
    identity.setText("");
    statistics.setText("");
    title.clear();
    category.clear();
    situation.clear();
    text.clear();
  }
}
