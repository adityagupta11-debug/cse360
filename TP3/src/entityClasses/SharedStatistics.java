package entityClasses;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/*******
 * <p> Title: SharedStatistics Record. </p>
 *
 * <p> Description: The statistics a Curator has saved against one lesson, and whether that
 * lesson's contributor may see them (Statistics user stories ST2 and ST4).  This is a snapshot:
 * the numbers are what the Curator reviewed when saving, not a live query, so a contributor is
 * never shown figures the Curator has not checked.  The saved time is displayed with the
 * numbers so a reader can tell how current they are.</p>
 *
 * <p> The snapshot holds only aggregates.  Per-member hours stay in LessonStatistics and are
 * never stored here, because they describe people on other contributors' lessons.</p>
 *
 * <p> Two views of the same snapshot exist.  The Curator receives it as stored, including
 * which lessons were combined and who saved it.  {@link #forContributor()} removes both before
 * the snapshot leaves the database layer for a contributor: the IDs of other people's lessons
 * and the reviewing Curator's username are instructional-team information.</p>
 *
 * <p> Tested by StatisticsFeatureTest (savedStatisticsStartHidden, visibilityFollowsCurator,
 * contributorProjectionHidesCuratorData) and LessonStatisticsTest.summaryText.</p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @param lessonId the lesson the statistics are saved against
 * @param includedLessonIds the lessons combined (empty in the contributor projection)
 * @param lessonCount how many lessons were combined
 * @param attempts how many experiences were found
 * @param totalDuration the sum of elapsed hours
 * @param meanDuration mean elapsed hours per attempt, or null
 * @param medianDuration median elapsed hours, or null
 * @param minDuration shortest attempt, or null
 * @param maxDuration longest attempt, or null
 * @param totalEffort the sum of all member hours
 * @param meanEffortPerAttempt team hours per attempt, or null
 * @param visible true when the lesson's contributor may see the statistics
 * @param savedBy the Curator who saved them (null in the contributor projection)
 * @param savedAt when they were saved
 *
 * @author Aditya Gupta (agupt545)
 *
 * @version 1.00	2026-12-02	Initial version for TP3 Statistics (backlog item 6)
 *
 */
public record SharedStatistics(
		int lessonId,
		List<Integer> includedLessonIds,
		int lessonCount,
		int attempts,
		BigDecimal totalDuration,
		BigDecimal meanDuration,
		BigDecimal medianDuration,
		BigDecimal minDuration,
		BigDecimal maxDuration,
		BigDecimal totalEffort,
		BigDecimal meanEffortPerAttempt,
		boolean visible,
		String savedBy,
		LocalDateTime savedAt) {

	private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	/** Copies the lesson list so the snapshot cannot change after it is read. */
	public SharedStatistics {
		includedLessonIds = List.copyOf(includedLessonIds);
	}

	/**********
	 * <p> Method: SharedStatistics forContributor() </p>
	 *
	 * <p> Description: The same numbers without the combined lesson IDs or the Curator's
	 * username.  Used by StatisticsServices.shared before anything reaches a contributor.</p>
	 *
	 * <p> Tested by StatisticsFeatureTest.contributorProjectionHidesCuratorData.</p>
	 *
	 * @return the contributor-safe projection
	 */
	public SharedStatistics forContributor() {
		return new SharedStatistics(lessonId, List.of(), lessonCount, attempts, totalDuration,
				meanDuration, medianDuration, minDuration, maxDuration, totalEffort,
				meanEffortPerAttempt, visible, null, savedAt);
	}

	/**********
	 * <p> Method: String summary() </p>
	 *
	 * <p> Description: The plain-text summary shown on the contributor's lesson page and stored
	 * in lessonCuratorDB.aggregateSummary (the column VG09 reserved for this feature).  The
	 * wording names each denominator so a non-technical reader knows what an average is of.</p>
	 *
	 * <p> Tested by LessonStatisticsTest.summaryText.</p>
	 *
	 * @return a few lines of text
	 */
	public String summary() {
		if (attempts == 0)
			return "No experiences have been recorded for the " + lessons() + " yet.";
		return "Based on " + attempts + (attempts == 1 ? " attempt" : " attempts") + " across "
				+ lessons() + ".\n"
				+ "Time per attempt: average " + LessonStatistics.format(meanDuration)
				+ " h, median " + LessonStatistics.format(medianDuration)
				+ " h, shortest " + LessonStatistics.format(minDuration)
				+ " h, longest " + LessonStatistics.format(maxDuration) + " h.\n"
				+ "Team effort: " + LessonStatistics.format(totalEffort) + " h in total, "
				+ LessonStatistics.format(meanEffortPerAttempt) + " h per attempt on average.\n"
				+ "Calculated " + (savedAt == null ? "" : savedAt.format(WHEN)) + ".";
	}

	private String lessons() {
		return lessonCount == 1 ? "1 lesson" : lessonCount + " similar lessons";
	}
}
