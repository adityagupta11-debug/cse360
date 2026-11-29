package guiViewerLesson;

import database.Database;
import entityClasses.ViewerLesson;

/**
 * KAN-29 detail model rechecks the real Viewer role and handles deleted lessons. Tested by
 * ViewerFeatureTest.detailAndMissingLesson and roleRevocationIsImmediate.
 *
 * @author Kanish Garg
 */
public final class ModelViewerLesson {
  private final Database database;

  public ModelViewerLesson(Database database) {
    this.database = database;
  }

  /** Load a fresh authorized public projection or explain deletion. Tested by detailAndMissingLesson and roleRevocationIsImmediate. */
  public ViewerLesson load(int id) throws Exception {
    ViewerLesson value = database.getViewerLesson(id);
    if (value == null)
      throw new IllegalArgumentException(
          "This lesson no longer exists. Return to the list and refresh.");
    return value;
  }
}
