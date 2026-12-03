package guiAssessment;

import guiTp3Support.PageLayout;

/**
 * Connects the selected Curator lesson to the assessment model and view. Tested by
 * {@code Tp3WindowTests.viewerAndRefinementWorkflow}.
 */
final class ControllerAssessment {
  private final ModelAssessment model;
  private final ViewAssessment view;

  ControllerAssessment(ModelAssessment model, ViewAssessment view) {
    this.model = model;
    this.view = view;
  }

  /** Reload the lesson and committed assessment, abandoning the current form draft. */
  void load(int lessonId) {
    model.clear();
    view.clear();
    try {
      view.populate(model.open(lessonId));
      view.status.setText("Review the lesson, then enter a score and feedback.");
    } catch (Exception failure) {
      PageLayout.error(view.status, failure);
    }
  }

  /** Keep the draft on validation or storage errors and clear it when access ends. */
  void save() {
    try {
      view.populate(model.save(view.score.getText(), view.feedback.getText()));
      PageLayout.success(view.status, "Assessment saved. The lesson owner can see the feedback.");
    } catch (SecurityException failure) {
      model.clear();
      view.clear();
      PageLayout.error(view.status, failure);
    } catch (Exception failure) {
      PageLayout.error(view.status, failure);
    }
  }
}
