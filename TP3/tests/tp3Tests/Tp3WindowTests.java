package tp3Tests;

import static org.junit.jupiter.api.Assertions.*;

import applicationMain.FoundationsMain;
import entityClasses.*;
import guiViewer.ViewViewerHome;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.*;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;

/**
 * Actual JavaFX tests of KAN-29 and KAN-31 against isolated persistent H2. Manual AI text is an
 * explicitly labeled test fixture; no live model result is claimed.
 *
 * @author Kanish Garg
 */
class Tp3WindowTests extends FeatureFixture {
  private Stage stage;

  @BeforeAll
  static void toolkit() throws Exception {
    var ready = new CompletableFuture<Void>();
    Platform.startup(
        () -> {
          Platform.setImplicitExit(false);
          ready.complete(null);
        });
    ready.get(15, TimeUnit.SECONDS);
  }

  @AfterAll
  static void stopToolkit() {
    Platform.exit();
  }

  private void fx(Checked action) throws Exception {
    var done = new CompletableFuture<Void>();
    Platform.runLater(
        () -> {
          try {
            action.run();
            done.complete(null);
          } catch (Throwable e) {
            done.completeExceptionally(e);
          }
        });
    done.get(45, TimeUnit.SECONDS);
  }

  private interface Checked {
    void run() throws Exception;
  }

  private Parent root() {
    Parent r = stage.getScene().getRoot();
    r.applyCss();
    r.layout();
    return r;
  }

  private Button button(String id) {
    return (Button) root().lookup("#" + id);
  }

  private TextInputControl text(String id) {
    return (TextInputControl) root().lookup("#" + id);
  }

  private String status() {
    return ((Label) root().lookup("#tp3-status")).getText();
  }

  @SuppressWarnings("unchecked")
  private ListView<ViewerLesson> list() {
    return (ListView<ViewerLesson>) root().lookup("#viewer-list");
  }

  @Test
  void viewerAndRefinementWorkflow() throws Exception {
    fx(
        () -> {
          stage = new Stage();
          FoundationsMain.database = db;
          db.setCuratorData(aliceLesson, "SECRET_ONLY_CURATOR", "hiddenwordalias");
          login("vera");
          ViewViewerHome.displayViewerHome(stage, user("vera", false, false, true, false));
          assertEquals(2, list().getItems().size());
          assertTrue(button("viewer-open").isDisabled());
          text("viewer-search").setText("HIDDENWORDALIAS");
          button("viewer-find").fire();
          assertEquals(1, list().getItems().size());
          capture("Viewer_search.png");
          list().getSelectionModel().select(0);
          button("viewer-open").fire();
          assertEquals("JavaFX launch configuration", text("viewer-title").getText());
          assertFalse(text("viewer-text").isEditable());
          assertNotNull(root().lookup("#viewer-statistics"));
          assertNull(root().lookup("#refine-apply"));
          capture("Viewer_detail.png");
          button("tp3-back").fire();
          assertEquals("HIDDENWORDALIAS", text("viewer-search").getText());
          button("viewer-clear").fire();
          assertEquals(2, list().getItems().size());
          button("tp3-logout").fire();
          assertThrows(SecurityException.class, () -> db.searchViewerLessons(""));
          login("carol");
          var curator = user("carol", false, false, false, true);
          guiCuratorLesson.ViewCuratorLesson.displayCuratorLesson(stage, curator, aliceLesson);
          assertNotNull(button("curator-refine"));
          button("curator-refine").fire();
          assertTrue(button("refine-apply").isDisabled());
          assertFalse(text("refine-original-text").isEditable());
          String original = db.getRefinementContent(aliceLesson).title();
          text("refine-title").setText("bad");
          text("refine-source").setText("Manual AI fixture for UI test");
          button("refine-prepare").fire();
          assertTrue(status().contains("Title"));
          assertEquals("bad", text("refine-title").getText());
          text("refine-title").setText("Review JavaFX configuration before launch");
          button("refine-prepare").fire();
          assertFalse(button("refine-apply").isDisabled());
          assertFalse(text("refine-title").isEditable());
          assertEquals(original, db.getRefinementContent(aliceLesson).title());
          capture("Curator_refinement_review.png");
          ((ScrollPane) root().lookup("#tp3-scroll")).setVvalue(1);
          capture("Curator_refinement_actions.png");
          button("refine-discard").fire();
          assertEquals(original, db.getRefinementContent(aliceLesson).title());
          assertTrue(status().contains("discarded"));
          text("refine-title").setText("Review JavaFX configuration before launch");
          button("refine-prepare").fire();
          button("refine-apply").fire();
          assertEquals(
              "Review JavaFX configuration before launch",
              db.getRefinementContent(aliceLesson).title());
          assertTrue(status().contains("applied"));
          assertEquals("SECRET_ONLY_CURATOR", db.getCuratorNotes(aliceLesson));
          capture("Curator_refinement_applied.png");
          text("refine-title").setText("An intentionally stale wording proposal");
          button("refine-prepare").fire();
          login("alice");
          var changed = db.getLesson(aliceLesson);
          changed.setLessonText(
              "A later contributor revision must survive an outdated AI proposal.");
          db.updateLesson(changed, "alice");
          login("carol");
          button("refine-apply").fire();
          assertTrue(status().contains("changed"));
          assertEquals(changed.getLessonText(), db.getRefinementContent(aliceLesson).lessonText());
          button("refine-discard").fire();
          button("tp3-back").fire();
          assertNotNull(button("curator-refine"));
          assessmentWorkflow();
          stage.close();
        });
  }

  /**
   * A.G. (545) TP3 Statistics: the real Curator Statistics page and the contributor's lesson
   * page, against isolated H2. Validates ViewStatistics/ControllerStatistics wiring for stories
   * ST1-ST4: Save is disabled until Compute, a selection change invalidates results, statistics
   * start hidden, and Share/Hide control the contributor's lesson page.
   */
  @Test
  void curatorStatisticsWorkflow() throws Exception {
    fx(
        () -> {
          stage = new Stage();
          FoundationsMain.database = db;
          login("alice");
          db.addExperience(
              aliceLesson,
              new LessonExperience(
                  aliceLesson,
                  "Rebuilt the run configuration",
                  "Added the JavaFX module path and reran the application",
                  new java.math.BigDecimal("2"),
                  java.util.List.of(
                      new LessonExperience.Effort("Kanish Garg", new java.math.BigDecimal("1.5")),
                      new LessonExperience.Effort("Aditya Gupta", new java.math.BigDecimal("1")))));
          login("bob");
          db.addLesson(
              new LessonsLearned(
                  "bob",
                  "Install the H2 driver",
                  "Tools and Setup",
                  "The application stopped because the H2 driver was missing.",
                  "Run the dependency setup script before the first build on a new computer."));
          login("carol");
          var curator = user("carol", false, false, false, true);
          // Opened directly: ControllerCuratorLesson keeps the Database from its first use in
          // this JVM, so after another test the Curator Lesson page would read a closed
          // database. Its Statistics button is checked by manual test AG-M01.
          guiStatistics.ViewStatistics.display(stage, curator, aliceLesson);
          assertTrue(button("stats-save").isDisabled());
          assertTrue(button("stats-share").isDisabled());
          button("stats-compute").fire();
          assertEquals("1", ((Label) root().lookup("#stats-attempts")).getText());
          assertEquals("2 h", ((Label) root().lookup("#stats-mean")).getText());
          assertEquals("2.5 h", ((Label) root().lookup("#stats-total-effort")).getText());
          @SuppressWarnings("unchecked")
          var members =
              (TableView<LessonStatistics.MemberHours>) root().lookup("#stats-members");
          assertEquals("Kanish Garg", members.getItems().get(0).name());
          assertFalse(button("stats-save").isDisabled());
          capture("Statistics_computed.png");
          button("stats-same-category").fire();
          assertTrue(button("stats-save").isDisabled());
          button("stats-compute").fire();
          assertEquals("2", ((Label) root().lookup("#stats-lessons")).getText());
          assertEquals("1", ((Label) root().lookup("#stats-attempts")).getText());
          button("stats-only-this").fire();
          button("stats-compute").fire();
          button("stats-save").fire();
          assertTrue(status().contains("hidden"));
          assertFalse(db.getSavedLessonStatistics(aliceLesson).visible());
          button("stats-share").fire();
          assertTrue(db.getSavedLessonStatistics(aliceLesson).visible());
          assertTrue(button("stats-share").isDisabled());
          capture("Statistics_shared.png");
          login("alice");
          assertEquals(1, db.getSharedLessonStatistics(aliceLesson).attempts());
          login("carol");
          guiStatistics.ViewStatistics.display(stage, curator, aliceLesson);
          assertTrue(
              ((Label) root().lookup("#stats-saved-state")).getText().contains("SHARED"));
          button("stats-hide").fire();
          login("alice");
          assertNull(db.getSharedLessonStatistics(aliceLesson));
          login("vera");
          button("stats-compute").fire();
          assertTrue(status().contains("Curator"));
          stage.close();
        });
  }

  private void assessmentWorkflow() throws Exception {
    button("curator-assess").fire();
    assertFalse(text("assessment-content").isEditable());
    text("assessment-score").setText("101");
    text("assessment-feedback").setText("Include the tested launch configuration.");
    button("assessment-save").fire();
    assertTrue(status().contains("0 to 100"));
    assertEquals("Include the tested launch configuration.", text("assessment-feedback").getText());
    text("assessment-score").setText("90");
    button("assessment-save").fire();
    assertTrue(status().contains("Assessment saved"));
    button("tp3-back").fire();
    assertNotNull(button("curator-assess"));

    login("alice");
    guiMyLessons.ViewMyLessons.displayMyLessons(stage, user("alice", false, true, false, false));
    ((ListView<?>) root().lookup("#my-lessons-list")).getSelectionModel().select(0);
    button("my-lessons-open").fire();
    Label assessment = (Label) root().lookup("#contributor-assessment");
    assertTrue(assessment.isVisible());
    assertTrue(assessment.getText().contains("90/100"));
    assertTrue(assessment.getText().contains("Include the tested launch configuration."));
    assertFalse(root().lookup("#contributor-assessment-statistics").isVisible());
  }

  private void capture(String name) throws Exception {
    var png = root().snapshot(null, null);
    BufferedImage image =
        new BufferedImage((int) png.getWidth(), (int) png.getHeight(), BufferedImage.TYPE_INT_ARGB);
    for (int y = 0; y < image.getHeight(); y++)
      for (int x = 0; x < image.getWidth(); x++)
        image.setRGB(x, y, png.getPixelReader().getArgb(x, y));
    Path target = Path.of("Kanish Sprint 1 Evidence/ui", name);
    Files.createDirectories(target.getParent());
    ImageIO.write(image, "png", target.toFile());
  }
}
