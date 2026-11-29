package guiViewer;

import database.Database;
import entityClasses.ViewerLesson;
import java.util.List;

/**
 * KAN-29 Viewer list/search model. Uses the dedicated public projection, not the owner's API.
 * Tested by ViewerFeatureTest for cross-owner search, privacy, role revocation and wildcard input.
 *
 * @author Kanish Garg
 */
public final class ModelViewerHome {
  private final Database database;

  public ModelViewerHome(Database database) {
    this.database = java.util.Objects.requireNonNull(database);
  }

  /** Search public core text and saved aliases; blank input lists all. Tested by coreSearchIsCaseInsensitiveAndRequiresAllTokens and savedSearchTermsMatchWithoutExposingPrivateNotes. */
  public List<ViewerLesson> search(String query) throws Exception {
    return database.searchViewerLessons(query == null ? "" : query);
  }
}
