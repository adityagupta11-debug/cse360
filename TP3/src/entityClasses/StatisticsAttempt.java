package entityClasses;

import java.math.BigDecimal;
import java.util.List;

/*******
 * <p> Title: StatisticsAttempt Record. </p>
 *
 * <p> Description: One saved experience (one attempt to apply a lesson), read for the Curator
 * statistics feature.  It carries only what the statistics need: which lesson the attempt
 * belongs to, its elapsed duration, and each member's effort.  The what/how text and the
 * experience author are deliberately left out, so nothing descriptive about another
 * contributor's attempt can travel into a statistics result.</p>
 *
 * <p> Duration and effort are kept separate because the experience story records them
 * separately: three people working in parallel for two hours is 2 hours elapsed but 6 hours of
 * effort.  Adding the effort rows into the duration (or the reverse) would double count.</p>
 *
 * <p> Statistics user stories ST1 and ST3 (see STATISTICS.md).  Built by
 * StatisticsServices.attempts and consumed by LessonStatistics.compute.  Tested by
 * LessonStatisticsTest and StatisticsFeatureTest.</p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @param experienceId the stored experience's identity
 * @param lessonId the lesson the experience belongs to
 * @param lessonTitle the lesson's current title, so a Curator can tell attempts apart
 * @param durationHours the positive elapsed hours of the attempt
 * @param efforts each member's effort in hours for this attempt (names unique per attempt)
 *
 * @author Aditya Gupta (agupt545)
 *
 * @version 1.00	2026-12-02	Initial version for TP3 Statistics (backlog item 6)
 *
 */
public record StatisticsAttempt(
		long experienceId,
		int lessonId,
		String lessonTitle,
		BigDecimal durationHours,
		List<LessonExperience.Effort> efforts) {

	/**********
	 * <p> Method: StatisticsAttempt (compact constructor) </p>
	 *
	 * <p> Description: Copies the effort list so a caller cannot change an attempt after the
	 * statistics have been computed from it.</p>
	 */
	public StatisticsAttempt {
		efforts = efforts == null ? List.of() : List.copyOf(efforts);
	}
}
