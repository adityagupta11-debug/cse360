package entityClasses;

import java.math.BigDecimal;

/**
 * KAN-29: immutable public projection. No notes, assessment, feedback or private metadata can
 * escape through this type. Tested by ViewerFeatureTest.publicProjectionContainsOnlyPublicData.
 *
 * @author Kanish Garg
 */
public record ViewerLesson(
    int id,
    String title,
    String category,
    String situation,
    String lessonText,
    String author,
    long experienceCount,
    BigDecimal durationHours,
    BigDecimal effortHours) {
  @Override
  public String toString() {
    return title + " | " + category + " | " + author;
  }
}
