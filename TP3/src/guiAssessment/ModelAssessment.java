package guiAssessment;

import assessment.*;
import database.Database;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Assessment state independent of JavaFX. Uses the application's existing TP3 Database, with no
 * caller-supplied identity. Tested by AssessmentFeatureTest. A new view gets a new model; clearing it discards private review data.
 */
public final class ModelAssessment {
  private final Database database;
  private AssessmentReview review;

  /** @param database the shared session-bound TP3 database */
  public ModelAssessment(Database database) { this.database = Objects.requireNonNull(database); }

  /**
   * @param id selected stable lesson identity
   * @return newly loaded private review
   * @throws SQLException when persistence cannot be read
   */
  public AssessmentReview open(int id) throws SQLException {
    // Do not retain an earlier private review after a failed attempt to open another selection.
    review = null;
    review = database.loadAssessment(id);
    return review;
  }

  /**
   * @param scoreText user-entered integer score
   * @param feedback private assessment rationale
   * @return persisted review with fresh optimistic version
   * @throws SQLException if saving fails; the entered draft remains in the view
   */
  public AssessmentReview save(String scoreText, String feedback) throws SQLException {
    if (review == null) throw new IllegalArgumentException("Select a lesson before saving an assessment.");
    var saved = database.saveAssessment(review, AssessmentRules.parseScore(scoreText), feedback);
    review = saved;
    return saved;
  }

  /** Clear the private model state on navigation, refresh, or authorization failure. */
  public void clear() { review = null; }
}
