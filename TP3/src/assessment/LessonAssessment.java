package assessment;

import java.time.LocalDateTime;

/**
 * Curator assessment record including author and version metadata. Only the score and feedback
 * are shared with the lesson owner through ContributorAssessment. Tested by AssessmentFeatureTest.
 *
 * @param lessonId stable assessed lesson identity
 * @param score integer score out of 100
 * @param feedback written feedback shared with the lesson owner
 * @param assessorId stable assessor identity, or null after account deletion
 * @param assessorName assessor name at save time, retained for attribution
 * @param savedAt database-assigned save timestamp
 * @param version optimistic version, starting at one
 * @param lessonRevision revision actually assessed
 */
public record LessonAssessment(int lessonId, int score, String feedback, Integer assessorId,
    String assessorName, LocalDateTime savedAt, int version, String lessonRevision) {
  /**
   * @param lesson current authorized lesson snapshot
   * @return whether this assessment still describes the current lesson revision
   */
  public boolean isCurrent(AssessmentLesson lesson) {
    return lesson != null && lesson.id() == lessonId && lessonRevision.equals(lesson.revision());
  }
}
