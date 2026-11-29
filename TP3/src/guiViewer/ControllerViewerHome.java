package guiViewer;

import guiTp3Support.PageLayout;

/**
 * KAN-29 controller refreshes search results and never retains a lesson after a failed read.
 * Exercised by Tp3WindowTests.viewerAndRefinementWorkflow and ViewerFeatureTest.
 *
 * @author Kanish Garg
 */
public final class ControllerViewerHome {
  private final ModelViewerHome model;
  private final ViewViewerHome view;

  public ControllerViewerHome(ModelViewerHome model, ViewViewerHome view) {
    this.model = model;
    this.view = view;
  }

  public void search() {
    try {
      view.lessons.getItems().setAll(model.search(view.search.getText()));
      view.open.setDisable(true);
      PageLayout.success(view.status, view.lessons.getItems().size() + " lesson(s) found.");
    } catch (Exception e) {
      view.lessons.getItems().clear();
      view.open.setDisable(true);
      PageLayout.error(view.status, e);
    }
  }

  public void open() {
    var selected = view.lessons.getSelectionModel().getSelectedItem();
    if (selected != null)
      guiViewerLesson.ViewViewerLesson.display(
          view.stage, view.user, selected.id(), view.search.getText());
  }
}
