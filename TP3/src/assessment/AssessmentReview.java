package assessment;

/**
 * One loaded review, bound to the login that opened it. It is data, not authorization:
 * persistence independently checks the authenticated account's current stored Curator role.
 *
 * @param lesson authorized lesson snapshot
 * @param assessment current saved assessment, or null when not yet assessed
 * @param sessionToken identifier of the login that loaded this review
 */
public record AssessmentReview(AssessmentLesson lesson, LessonAssessment assessment,
    String sessionToken) {
  /** @return the version to compare on save; zero means create only if still unassessed */
  public int expectedVersion() { return assessment == null ? 0 : assessment.version(); }
}
