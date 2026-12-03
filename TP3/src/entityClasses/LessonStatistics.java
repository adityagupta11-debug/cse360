package entityClasses;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/*******
 * <p> Title: LessonStatistics Record. </p>
 *
 * <p> Description: The statistics a Curator computes by combining the experiences of one or
 * more lessons (Statistics user story ST1), together with the per-member hours only a Curator
 * may review (ST3).  The record is immutable and is produced only by {@link #compute}, which is
 * pure arithmetic with no database access, so every number can be checked by a unit test.</p>
 *
 * <p> Definitions (agreed for TEAM-M04, and repeated on the Statistics page so the reader knows
 * the denominators):</p>
 * <ul>
 *   <li> attempts: the number of saved experiences in the selected lessons. </li>
 *   <li> duration mean, median, minimum and maximum: taken over the attempts' elapsed hours.
 *        Each attempt's duration is counted exactly once, however many members took part. </li>
 *   <li> total effort: the sum of every member's hours over every attempt. </li>
 *   <li> mean effort per attempt: total effort divided by attempts (team hours per attempt). </li>
 *   <li> a member's mean: the member's total divided by the attempts that list that member,
 *        not by all attempts, so a member who joined one of three attempts is not shown a
 *        misleadingly small average. </li>
 * </ul>
 *
 * <p> Member names are free text typed by contributors, so "Joshua Luther" and "joshua luther "
 * are grouped together (trimmed, case-insensitive).  The spelling seen first is displayed.
 * Grouping is by name, not by account, because experience members are not required to have
 * accounts (see LessonExperience).</p>
 *
 * <p> Means and the median are rounded half-up to two decimal places; totals, minimum and
 * maximum are exact, because they are sums or copies of stored three-decimal values.</p>
 *
 * <p> Tested by LessonStatisticsTest (arithmetic, rounding, grouping, empty input) and
 * StatisticsFeatureTest (the same arithmetic on data read back from H2).</p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @param lessonIds the distinct lessons that were combined, in ascending order
 * @param attempts the number of experiences found in those lessons
 * @param totalDuration the sum of the attempts' elapsed hours
 * @param meanDuration the mean elapsed hours per attempt, or null when there are no attempts
 * @param medianDuration the median elapsed hours, or null when there are no attempts
 * @param minDuration the shortest attempt, or null when there are no attempts
 * @param maxDuration the longest attempt, or null when there are no attempts
 * @param totalEffort the sum of all member hours
 * @param meanEffortPerAttempt total effort divided by attempts, or null when there are none
 * @param members each member's hours, largest total first (Curator-only data)
 *
 * @author Aditya Gupta (agupt545)
 *
 * @version 1.00	2026-12-02	Initial version for TP3 Statistics (backlog item 6)
 *
 */
public record LessonStatistics(
		List<Integer> lessonIds,
		int attempts,
		BigDecimal totalDuration,
		BigDecimal meanDuration,
		BigDecimal medianDuration,
		BigDecimal minDuration,
		BigDecimal maxDuration,
		BigDecimal totalEffort,
		BigDecimal meanEffortPerAttempt,
		List<MemberHours> members) {

	/** Decimal places used for every mean, median and percentage. */
	public static final int SCALE = 2;

	/*******
	 * <p> Title: MemberHours Record. </p>
	 *
	 * <p> Description: One member's hours across the combined lessons, for the Curator's review
	 * (ST3).  The entries list every saved effort row that contributed to the totals, so a
	 * Curator can check the totals against the individual experiences.</p>
	 *
	 * @param name the member's name as first recorded
	 * @param attempts how many attempts list this member
	 * @param totalHours the member's hours summed over those attempts
	 * @param meanHours totalHours divided by attempts
	 * @param sharePercent the member's share of the total effort, 0-100
	 * @param entries the individual effort rows, in experience order
	 */
	public record MemberHours(String name, int attempts, BigDecimal totalHours,
			BigDecimal meanHours, BigDecimal sharePercent, List<Entry> entries) {

		/** Copies the entry list so the review cannot be altered after it is computed. */
		public MemberHours {
			entries = List.copyOf(entries);
		}
	}

	/*******
	 * <p> Title: Entry Record. </p>
	 *
	 * <p> Description: One saved effort row: the hours one member recorded for one attempt.</p>
	 *
	 * @param lessonId the lesson the attempt belongs to
	 * @param lessonTitle the lesson's title
	 * @param experienceId the attempt
	 * @param hours the member's effort on that attempt
	 */
	public record Entry(int lessonId, String lessonTitle, long experienceId, BigDecimal hours) {

		/** @return a one-line description used by the member-hours list on the Statistics page */
		@Override
		public String toString() {
			return lessonTitle + " (lesson #" + lessonId + ", experience #" + experienceId + "): "
					+ format(hours) + " h";
		}
	}

	/**********
	 * <p> Method: LessonStatistics (compact constructor) </p>
	 *
	 * <p> Description: Copies both lists so a result handed to the GUI cannot be changed.</p>
	 */
	public LessonStatistics {
		lessonIds = List.copyOf(lessonIds);
		members = List.copyOf(members);
	}

	/**********
	 * <p> Method: LessonStatistics compute(Collection&lt;Integer&gt; lessonIds,
	 * List&lt;StatisticsAttempt&gt; attempts) </p>
	 *
	 * <p> Description: Computes every statistic from the attempts read for the given lessons.
	 * Attempts whose lesson is not in lessonIds are ignored, so a caller cannot widen the result
	 * by passing extra rows.</p>
	 *
	 * <p> Tested by LessonStatisticsTest.teamM04Arithmetic, medianOfEvenCount,
	 * membersGroupedIgnoringCaseAndSpaces, memberMeanUsesTheirOwnAttempts, emptySelection and
	 * attemptsOutsideTheSelectionAreIgnored.</p>
	 *
	 * @param lessonIds the lessons being combined
	 * @param attempts the experiences read from storage
	 *
	 * @return the computed statistics
	 */
	public static LessonStatistics compute(Collection<Integer> lessonIds,
			List<StatisticsAttempt> attempts) {
		TreeSet<Integer> selected = new TreeSet<>(lessonIds);
		List<BigDecimal> durations = new ArrayList<>();
		BigDecimal totalDuration = BigDecimal.ZERO;
		BigDecimal totalEffort = BigDecimal.ZERO;
		// LinkedHashMap keeps first-seen order, which decides the displayed spelling of a name
		// and breaks ties between members with equal totals in a stable, explainable way.
		Map<String, List<Entry>> byMember = new LinkedHashMap<>();
		Map<String, String> displayName = new LinkedHashMap<>();

		for (StatisticsAttempt attempt : attempts) {
			if (!selected.contains(attempt.lessonId())) continue;
			durations.add(attempt.durationHours());
			totalDuration = totalDuration.add(attempt.durationHours());
			for (LessonExperience.Effort effort : attempt.efforts()) {
				String name = effort.member().trim();
				String key = name.toLowerCase(Locale.ROOT);
				displayName.putIfAbsent(key, name);
				byMember.computeIfAbsent(key, k -> new ArrayList<>()).add(new Entry(
						attempt.lessonId(), attempt.lessonTitle(), attempt.experienceId(),
						effort.hours()));
				totalEffort = totalEffort.add(effort.hours());
			}
		}

		List<MemberHours> members = new ArrayList<>();
		for (Map.Entry<String, List<Entry>> member : byMember.entrySet()) {
			BigDecimal total = BigDecimal.ZERO;
			for (Entry e : member.getValue()) total = total.add(e.hours());
			int count = member.getValue().size();
			members.add(new MemberHours(displayName.get(member.getKey()), count, total,
					divide(total, count),
					// Effort rows may all be zero hours only if validation is bypassed; guard
					// the division instead of trusting ExperienceRecognizer's positive-total rule.
					totalEffort.signum() == 0 ? BigDecimal.ZERO.setScale(SCALE)
							: divide(total.multiply(BigDecimal.valueOf(100)), totalEffort),
					member.getValue()));
		}
		// Stable sort: equal totals keep first-seen order.
		members.sort((a, b) -> b.totalHours().compareTo(a.totalHours()));

		int n = durations.size();
		durations.sort(null);
		return new LessonStatistics(List.copyOf(selected), n, totalDuration,
				n == 0 ? null : divide(totalDuration, n),
				n == 0 ? null : median(durations),
				n == 0 ? null : durations.get(0),
				n == 0 ? null : durations.get(n - 1),
				totalEffort,
				n == 0 ? null : divide(totalEffort, n),
				members);
	}

	/**********
	 * <p> Method: SharedStatistics toShared(int lessonId, boolean visible, String savedBy,
	 * LocalDateTime savedAt) </p>
	 *
	 * <p> Description: The aggregate part of these statistics, as saved against one lesson.
	 * The per-member hours are not copied: they are for the Curator's review only (ST3/ST4).</p>
	 *
	 * @param lessonId the lesson the statistics are saved against
	 * @param visible whether the lesson's contributor may see them
	 * @param savedBy the Curator who saved them
	 * @param savedAt when they were saved
	 *
	 * @return the aggregate snapshot
	 */
	public SharedStatistics toShared(int lessonId, boolean visible, String savedBy,
			java.time.LocalDateTime savedAt) {
		return new SharedStatistics(lessonId, lessonIds, lessonIds.size(), attempts, totalDuration,
				meanDuration, medianDuration, minDuration, maxDuration, totalEffort,
				meanEffortPerAttempt, visible, savedBy, savedAt);
	}

	/**********
	 * <p> Method: String format(BigDecimal hours) </p>
	 *
	 * <p> Description: Formats hours for display without trailing zeros ("4", "2.5"), and an
	 * em dash when a value does not exist (for example the mean of no attempts).  Shared by the
	 * Curator page, the contributor's lesson page, and the saved text summary so all three show
	 * identical numbers.</p>
	 *
	 * @param hours the value, or null
	 *
	 * @return the display text
	 */
	public static String format(BigDecimal hours) {
		if (hours == null) return "—";
		// stripTrailingZeros turns 0.000 into 0E-3 on some JDKs; signum avoids that case.
		return hours.signum() == 0 ? "0" : hours.stripTrailingZeros().toPlainString();
	}

	// Median of an already sorted, non-empty list: the middle value, or the mean of the two
	// middle values for an even count.
	private static BigDecimal median(List<BigDecimal> sorted) {
		int n = sorted.size();
		if (n % 2 == 1) return sorted.get(n / 2).setScale(SCALE, RoundingMode.HALF_UP);
		return divide(sorted.get(n / 2 - 1).add(sorted.get(n / 2)), 2);
	}

	// One rounding rule for every average, so the page, the saved summary and the tests agree.
	private static BigDecimal divide(BigDecimal value, int count) {
		return value.divide(BigDecimal.valueOf(count), SCALE, RoundingMode.HALF_UP);
	}

	private static BigDecimal divide(BigDecimal value, BigDecimal by) {
		return value.divide(by, SCALE, RoundingMode.HALF_UP);
	}
}
