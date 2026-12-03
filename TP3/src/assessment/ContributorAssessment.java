package assessment;

import java.math.BigDecimal;

/**
 * Contributor projection for an owned lesson. Assessor metadata and Curator notes are excluded.
 * Authorization and the statistics toggle are applied by AssessmentStore. Tested by
 * {@code AssessmentFeatureTest}.
 *
 * @param score saved score, or null until assessed
 * @param feedback saved written feedback, or null until assessed
 * @param statistics permitted totals, or null when hidden
 */
public record ContributorAssessment(Integer score, String feedback, Statistics statistics) {
  /**
   * Aggregated experience values. An experience has one elapsed duration and may have several
   * members contributing effort.
   *
   * @param experiences number of recorded attempts
   * @param durationHours sum of elapsed hours
   * @param effortHours sum of each member's effort
   */
  public record Statistics(long experiences, BigDecimal durationHours, BigDecimal effortHours) {}
}
