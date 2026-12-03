package guiLessonDetails;

import guiLessonSupport.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/**
 * KG02/KG03/KG06 four-field read view with current lock capabilities and navigation. No timestamps
 * or lock states are fabricated when the current data model lacks them.
 *
 * @author Kanish Garg
 */
public final class ViewLessonDetails {
  final WindowContext context;
  final long id;
  final Label status = new Label();
  private final LessonFields fields = new LessonFields();
  private final Label meta = WindowLayout.note(""), locks = WindowLayout.note("");
  private final Label assessment = WindowLayout.note("");
  private final Label assessmentStatistics = WindowLayout.note("");
  // A.G. (545) TP3 Statistics ST4: empty and unmanaged until a Curator shares statistics.
  private final Label statistics = WindowLayout.note("");
  private final Button edit, delete, experience;
  private boolean loaded;

  private ViewLessonDetails(WindowContext c, long id, String message) {
    context = c;
    this.id = id;
    fields.disableEditing();
    assessment.setId("contributor-assessment");
    assessmentStatistics.setId("contributor-assessment-statistics");
    assessment.setVisible(false);
    assessment.setManaged(false);
    locks.setId("lock-explanation");
    locks.getStyleClass().add("lock-note");
    edit = WindowLayout.button("Edit lesson", "details-edit", () -> ContributorWindows.edit(c, id));
    delete =
        WindowLayout.button(
            "Delete lesson", "details-delete", () -> ContributorWindows.delete(c, id));
    experience =
        WindowLayout.button(
            "Add experience", "details-experience", () -> ContributorWindows.experience(c, id));
    WindowLayout.primary(edit);
    WindowLayout.danger(delete);
    edit.setDisable(true);
    delete.setDisable(true);
    experience.setDisable(true);
    statistics.setId("details-statistics");
    statistics.setWrapText(true);
    showStatistics(null);
    WindowLayout.show(
        c,
        "View Lesson",
        new VBox(12, meta, fields, locks, assessment, statistics, assessmentStatistics,
            new HBox(10, edit, experience, delete)),
        status,
        c.listHome());
    new ControllerLessonDetails(new ModelLessonDetails(c.gateway()), this).load();
    if (loaded && !message.isEmpty()) WindowLayout.success(status, message);
  }

  public static void display(WindowContext c, long id, String message) {
    new ViewLessonDetails(c, id, message);
  }

  /**
   * A.G. (545) TP3 Statistics, story ST4: shows the statistics a Curator shared for this lesson,
   * or nothing. The label is unmanaged while empty so the page layout is unchanged for lessons
   * without shared statistics. Tested by StatisticsFeatureTest.visibilityFollowsCurator (data)
   * and manual test AG-M04 (display).
   *
   * @param shared the shared statistics, or null
   */
  void showStatistics(entityClasses.SharedStatistics shared) {
    statistics.setText(shared == null ? "" : "Curator statistics\n" + shared.summary());
    statistics.setVisible(shared != null);
    statistics.setManaged(shared != null);
    // Keep older per-lesson summaries available when no shared snapshot exists.
    boolean showAssessmentStatistics = shared == null && !assessmentStatistics.getText().isEmpty();
    assessmentStatistics.setVisible(showAssessmentStatistics);
    assessmentStatistics.setManaged(showAssessmentStatistics);
  }

  void populate(LessonGateway.Lesson s) {
    loaded = true;
    fields.populate(s, false);
    meta.setText(
        "Lesson #"
            + s.id()
            + " | Author: "
            + s.author()
            + (s.curatorEdited() ? " | Edited by curator" : "")
            + (s.createdAt() == null
                ? ""
                : "\nCreated: " + s.createdAt() + " | Updated: " + s.updatedAt()));
    String note =
        !context.gateway().supportsLocks()
            ? "Lock metadata is not implemented in this repository yet."
            : s.lessonLocked()
                ? "Lesson locked. Editing and deletion are unavailable."
                : s.deletionLocked()
                    ? "Locked fields are read-only. Delete is unavailable while any field is"
                          + " locked."
                    : "No locks. You may edit or delete this lesson.";
    if (!context.gateway().supportsExperiences())
      note += " Experience storage is not included yet.";
    locks.setText(note);
    edit.setDisable(s.lessonLocked() || s.allFieldsLocked());
    delete.setDisable(s.deletionLocked());
    experience.setDisable(s.lessonLocked() || !context.gateway().supportsExperiences());
  }

  /** Render only fields returned by the authorized Contributor projection. */
  void populateAssessment(assessment.ContributorAssessment overview) {
    if (overview == null) return;
    assessment.setText(overview.score() == null
        ? "This lesson has not been assessed yet."
        : "Assessment: " + overview.score() + "/100\nFeedback: " + overview.feedback());
    assessment.setVisible(true);
    assessment.setManaged(true);
    var totals = overview.statistics();
    if (totals != null) {
      assessmentStatistics.setText("Experience summary: " + totals.experiences() + " attempts, "
          + totals.durationHours().stripTrailingZeros().toPlainString() + " elapsed hours, "
          + totals.effortHours().stripTrailingZeros().toPlainString() + " effort hours");
    }
  }
}
