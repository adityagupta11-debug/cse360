package guiViewerLesson;

import guiTp3Support.PageLayout;

/**
 * KAN-29 maps a public detail projection into read-only controls; no edit actions exist. Tested by
 * Tp3WindowTests.viewerAndRefinementWorkflow.
 *
 * @author Kanish Garg
 */
public final class ControllerViewerLesson {
  private final ModelViewerLesson model;
  private final ViewViewerLesson view;

  public ControllerViewerLesson(ModelViewerLesson model, ViewViewerLesson view) {
    this.model = model;
    this.view = view;
  }

  public void load(int id) {
    try {
      view.populate(model.load(id));
    } catch (Exception e) {
      view.clear();
      PageLayout.error(view.status, e);
    }
  }
}
