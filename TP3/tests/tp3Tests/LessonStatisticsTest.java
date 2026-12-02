package tp3Tests;

import static org.junit.jupiter.api.Assertions.*;

import entityClasses.LessonExperience.Effort;
import entityClasses.LessonStatistics;
import entityClasses.SharedStatistics;
import entityClasses.StatisticsAttempt;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/*******
 * <p> Title: LessonStatisticsTest Class. </p>
 *
 * <p> Description: JUnit tests of the statistics arithmetic in LessonStatistics.compute and
 * of the text a contributor reads (SharedStatistics.summary).  These need no database, so each
 * expected value is worked out by hand in a comment beside the assertion; the same numbers are
 * checked again on stored data by StatisticsFeatureTest.</p>
 *
 * <p> Validates: LessonStatistics.compute, LessonStatistics.format and
 * SharedStatistics.summary (Statistics user stories ST1, ST3 and ST4).</p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt545)
 *
 * @version 1.00	2026-12-02	Initial version for TP3 Statistics (backlog item 6)
 *
 */
class LessonStatisticsTest {

	private static BigDecimal h(String value) {
		return new BigDecimal(value);
	}

	private static StatisticsAttempt attempt(long id, int lesson, String duration,
			Object... memberHours) {
		List<Effort> efforts = new java.util.ArrayList<>();
		for (int i = 0; i < memberHours.length; i += 2)
			efforts.add(new Effort((String) memberHours[i], h((String) memberHours[i + 1])));
		return new StatisticsAttempt(id, lesson, "Lesson " + lesson, h(duration), efforts);
	}

	// Compares numerically, so 4 and 4.00 are equal; a null expected value means "no value".
	private static void same(String expected, BigDecimal actual) {
		if (expected == null) assertNull(actual);
		else assertEquals(0, h(expected).compareTo(actual), expected + " vs " + actual);
	}

	/**
	 * <p> Validates LessonStatistics.compute with the TEAM-M04 data: durations 2, 4 and 6 hours;
	 * members A and B each recorded 1, 2 and 3 hours. </p>
	 */
	@Test
	void teamM04Arithmetic() {
		var stats = LessonStatistics.compute(Set.of(1, 2), List.of(
				attempt(10, 1, "2", "A", "1", "B", "1"),
				attempt(11, 1, "4", "A", "2", "B", "2"),
				attempt(12, 2, "6", "A", "3", "B", "3")));
		assertEquals(List.of(1, 2), stats.lessonIds());
		assertEquals(3, stats.attempts());
		same("12", stats.totalDuration());			// 2 + 4 + 6, each attempt once
		same("4", stats.meanDuration());			// 12 / 3
		same("4", stats.medianDuration());			// middle of 2, 4, 6
		same("2", stats.minDuration());
		same("6", stats.maxDuration());
		same("12", stats.totalEffort());			// (1+2+3) + (1+2+3)
		same("4", stats.meanEffortPerAttempt());	// 12 / 3
		assertEquals(2, stats.members().size());
		for (var member : stats.members()) {
			assertEquals(3, member.attempts());
			same("6", member.totalHours());
			same("2", member.meanHours());			// 6 / 3 attempts
			same("50", member.sharePercent());		// 6 of 12
		}
	}

	/** <p> Validates the even-count median in LessonStatistics.compute: (2 + 4) / 2. </p> */
	@Test
	void medianOfEvenCount() {
		var stats = LessonStatistics.compute(Set.of(1), List.of(
				attempt(1, 1, "4", "A", "1"), attempt(2, 1, "2", "A", "1")));
		same("3", stats.medianDuration());
		same("2", stats.minDuration());				// minimum is the shortest, not the first
		same("4", stats.maxDuration());
	}

	/**
	 * <p> Validates member grouping in LessonStatistics.compute: names typed with different
	 * case or spaces are one member, shown with the first spelling. </p>
	 */
	@Test
	void membersGroupedIgnoringCaseAndSpaces() {
		var stats = LessonStatistics.compute(Set.of(1), List.of(
				attempt(1, 1, "1", "Joshua Luther", "1"),
				attempt(2, 1, "1", " joshua LUTHER ", "2")));
		assertEquals(1, stats.members().size());
		assertEquals("Joshua Luther", stats.members().get(0).name());
		same("3", stats.members().get(0).totalHours());
		assertEquals(2, stats.members().get(0).entries().size());
	}

	/**
	 * <p> Validates the member-mean denominator in LessonStatistics.compute: a member is
	 * averaged over the attempts that list them, and members are ordered by total hours. </p>
	 */
	@Test
	void memberMeanUsesTheirOwnAttempts() {
		var stats = LessonStatistics.compute(Set.of(1), List.of(
				attempt(1, 1, "2", "A", "1"),
				attempt(2, 1, "2", "A", "1"),
				attempt(3, 1, "2", "A", "1", "B", "5")));
		var b = stats.members().get(0);			// B has the larger total, so is listed first
		assertEquals("B", b.name());
		assertEquals(1, b.attempts());
		same("5", b.meanHours());				// 5 / 1, not 5 / 3
		same("62.5", b.sharePercent());			// 5 of 8 hours
		var a = stats.members().get(1);
		same("1", a.meanHours());				// 3 / 3
	}

	/** <p> Validates LessonStatistics.compute when the lessons have no experiences. </p> */
	@Test
	void emptySelection() {
		var stats = LessonStatistics.compute(Set.of(5), List.of());
		assertEquals(0, stats.attempts());
		same("0", stats.totalDuration());
		same(null, stats.meanDuration());
		same(null, stats.minDuration());
		same(null, stats.meanEffortPerAttempt());
		assertTrue(stats.members().isEmpty());
		assertEquals("—", LessonStatistics.format(stats.meanDuration()));
	}

	/** <p> Validates that LessonStatistics.compute ignores rows of unselected lessons. </p> */
	@Test
	void attemptsOutsideTheSelectionAreIgnored() {
		var stats = LessonStatistics.compute(Set.of(1), List.of(
				attempt(1, 1, "2", "A", "1"), attempt(2, 9, "100", "Z", "100")));
		assertEquals(1, stats.attempts());
		same("2", stats.totalDuration());
		assertEquals(List.of("A"), stats.members().stream().map(m -> m.name()).toList());
	}

	/** <p> Validates half-up rounding to two places in LessonStatistics.compute: 1/3 and 2/3. </p> */
	@Test
	void roundingIsHalfUp() {
		var stats = LessonStatistics.compute(Set.of(1), List.of(
				attempt(1, 1, "1", "A", "1"), attempt(2, 1, "1", "A", "0"),
				attempt(3, 1, "0.005", "A", "1")));
		same("0.67", stats.meanDuration());				// 2.005 / 3 = 0.668...
		same("0.67", stats.meanEffortPerAttempt());		// 2 / 3 = 0.666...
		same("0.005", stats.minDuration());				// stored values are not rounded
	}

	/** <p> Validates LessonStatistics.format: no trailing zeros, dash for a missing value. </p> */
	@Test
	void formatHours() {
		assertEquals("4", LessonStatistics.format(h("4.00")));
		assertEquals("2.5", LessonStatistics.format(h("2.500")));
		assertEquals("0", LessonStatistics.format(h("0.000")));
		assertEquals("—", LessonStatistics.format(null));
	}

	/**
	 * <p> Validates SharedStatistics.summary: the contributor's text names every denominator
	 * and contains no member names. </p>
	 */
	@Test
	void summaryText() {
		var stats = LessonStatistics.compute(Set.of(1, 2), List.of(
				attempt(10, 1, "2", "Alice Member", "1"), attempt(11, 2, "6", "Alice Member", "3")));
		SharedStatistics shared = stats.toShared(1, true, "carol",
				LocalDateTime.of(2026, 12, 2, 9, 30));
		String text = shared.summary();
		assertTrue(text.contains("Based on 2 attempts across 2 similar lessons."), text);
		assertTrue(text.contains("average 4 h, median 4 h, shortest 2 h, longest 6 h"), text);
		assertTrue(text.contains("4 h in total, 2 h per attempt on average"), text);
		assertTrue(text.contains("Calculated 2026-12-02 09:30."), text);
		assertFalse(text.contains("Alice Member"));
		assertTrue(LessonStatistics.compute(Set.of(1), List.of()).toShared(1, false, "c", null)
				.summary().startsWith("No experiences have been recorded for the 1 lesson"));
	}
}
