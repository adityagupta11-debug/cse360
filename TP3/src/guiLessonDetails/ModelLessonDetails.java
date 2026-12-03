package guiLessonDetails;

import guiLessonSupport.*;

/**
 * KG02 authorized reads expose no curator-only data. @author Kanish Garg *
 *
 * <p>Attribute and rationale: gateway is the session-bound interface supplied by the data owner. It
 * lets GUI validation and lock checks be exercised separately while keeping
 * persistence/authorization in Vishwam's methods, as required by TP2 Work Split.
 */
public final class ModelLessonDetails {
  private final LessonGateway gateway;

  public ModelLessonDetails(LessonGateway gateway) {
    this.gateway = gateway;
  }

  /**
   * Load the owner's assessment independently of the TP2 edit data.
   * @param id selected lesson identity
   * @return assessment view data
   * @throws Exception when the service denies access or cannot read storage
   */
  public assessment.ContributorAssessment loadAssessment(long id) throws Exception {
    return gateway.readAssessment(id);
  }

  /** Refresh the stored state rather than trusting list snapshots. */
  public LessonGateway.Lesson load(long id) throws Exception {
    return gateway.read(id);
  }

  /**
   * A.G. (545) TP3 Statistics ST4: the statistics a Curator shared for this lesson, or null.
   * Tested by StatisticsFeatureTest.visibilityFollowsCurator.
   *
   * @param id the contributor's lesson
   * @return the shared statistics, or null
   * @throws Exception if the backend cannot be read
   */
  public entityClasses.SharedStatistics statistics(long id) throws Exception {
    return gateway.statistics(id);
  }
}
