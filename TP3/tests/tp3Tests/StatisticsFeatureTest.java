package tp3Tests;

import static org.junit.jupiter.api.Assertions.*;

import database.Database;
import entityClasses.LessonExperience;
import entityClasses.LessonExperience.Effort;
import entityClasses.LessonStatistics;
import entityClasses.LessonsLearned;
import entityClasses.SharedStatistics;
import entityClasses.ViewerLesson;
import guiLessonSupport.CurrentRepoGateway;
import guiStatistics.ModelStatistics;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*******
 * <p> Title: StatisticsFeatureTest Class. </p>
 *
 * <p> Description: JUnit acceptance tests of the Curator statistics feature (TP3 backlog item
 * 6) against an isolated, file-backed H2 database (FeatureFixture), through the same Database
 * methods the GUI uses.  Every test reads its outcome back from storage instead of trusting a
 * return value alone.</p>
 *
 * <p> Data: the fixture's lessons are alice's "JavaFX launch configuration" (Tools and Setup)
 * and bob's "Resolve merge conflicts early" (Teamwork).  setUpStatistics adds bob's
 * "Install the H2 driver", also Tools and Setup, and the TEAM-M04 experiences: alice's lesson
 * has attempts of 2 and 4 hours, bob's Tools lesson one of 6 hours, and members A and B record
 * 1, 2 and 3 hours on them respectively.</p>
 *
 * <p> Validates: Database.computeLessonStatistics, saveLessonStatistics,
 * setLessonStatisticsVisible, getSavedLessonStatistics and getSharedLessonStatistics (and the
 * StatisticsServices methods behind them), ModelStatistics, and CurrentRepoGateway.statistics.
 * Statistics user stories ST1-ST4; TEAM-M04 and TEAM-M05 in Manual Tests.pdf.</p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt545)
 *
 * @version 1.00	2026-12-02	Initial version for TP3 Statistics (backlog item 6)
 *
 */
class StatisticsFeatureTest extends FeatureFixture {

	private int bobToolsLesson;

	/** Adds the second Tools and Setup lesson and the TEAM-M04 experiences; ends as carol. */
	@BeforeEach
	void setUpStatistics() throws Exception {
		login("bob");
		LessonsLearned tools = new LessonsLearned("bob", "Install the H2 driver",
				"Tools and Setup", "The application stopped because the H2 driver was missing.",
				"Run the dependency setup script before the first build on a new computer.");
		assertEquals(Database.LessonResult.SUCCESS, db.addLesson(tools));
		bobToolsLesson = tools.getLessonId();
		experience(bobToolsLesson, "6", "3", "3");
		login("alice");
		experience(aliceLesson, "2", "1", "1");
		experience(aliceLesson, "4", "2", "2");
		login("carol");
	}

	// Adds one attempt for the signed-in owner with member A and B hours.
	private void experience(int lesson, String duration, String a, String b) throws Exception {
		db.addExperience(lesson, new LessonExperience(lesson, "Applied the lesson in a sprint",
				"Followed the lesson's steps and recorded the time", new BigDecimal(duration),
				List.of(new Effort("A", new BigDecimal(a)), new Effort("B", new BigDecimal(b)))));
	}

	private static void same(String expected, BigDecimal actual) {
		assertEquals(0, new BigDecimal(expected).compareTo(actual), expected + " vs " + actual);
	}

	/** <p> Validates computeLessonStatistics on stored rows: TEAM-M04 expected values. </p> */
	@Test
	void teamM04MergedStatistics() throws Exception {
		LessonStatistics s = db.computeLessonStatistics(List.of(aliceLesson, bobToolsLesson));
		assertEquals(3, s.attempts());
		same("4", s.meanDuration());
		same("2", s.minDuration());
		same("6", s.maxDuration());
		// A three-member JOIN would have tripled durations; two members would double them.
		same("12", s.totalDuration());
		same("12", s.totalEffort());
		for (var m : s.members()) {
			same("6", m.totalHours());
			same("2", m.meanHours());
		}
	}

	/** <p> Validates that computeLessonStatistics follows the selection (TEAM-M04 step 3). </p> */
	@Test
	void deselectingALessonRecomputes() throws Exception {
		LessonStatistics s = db.computeLessonStatistics(List.of(aliceLesson));
		assertEquals(2, s.attempts());
		same("3", s.meanDuration());	// (2 + 4) / 2
		same("4", s.maxDuration());
		same("3", s.members().get(0).totalHours());
		same("1.5", s.members().get(0).meanHours());
		// Duplicates in the request are the same lesson, not double weight.
		assertEquals(2, db.computeLessonStatistics(List.of(aliceLesson, aliceLesson)).attempts());
	}

	/**
	 * <p> Validates the member review (ST3, TEAM-M05): each member's entries are exactly the
	 * saved effort rows, read back through the owner's own experience list. </p>
	 */
	@Test
	void memberHoursMatchSavedRows() throws Exception {
		LessonStatistics s = db.computeLessonStatistics(List.of(aliceLesson, bobToolsLesson));
		var a = s.members().stream().filter(m -> m.name().equals("A")).findFirst().orElseThrow();
		assertEquals(List.of("1", "2", "3"), a.entries().stream()
				.map(e -> LessonStatistics.format(e.hours())).toList());
		login("alice");
		var saved = db.getExperiences(aliceLesson);
		assertEquals(saved.stream().map(LessonExperience::id).toList(), a.entries().stream()
				.filter(e -> e.lessonId() == aliceLesson).map(e -> e.experienceId()).toList());
		assertTrue(a.entries().get(2).toString().contains("Install the H2 driver"));
	}

	/** <p> Validates that every statistics operation requires a Curator. </p> */
	@ParameterizedTest
	@ValueSource(strings = {"alice", "vera", "admin"})
	void onlyCuratorsMayUseStatistics(String user) throws Exception {
		db.saveLessonStatistics(aliceLesson, List.of(aliceLesson));
		login(user);
		List<Integer> ids = List.of(aliceLesson);
		assertThrows(SecurityException.class, () -> db.computeLessonStatistics(ids));
		assertThrows(SecurityException.class, () -> db.saveLessonStatistics(aliceLesson, ids));
		assertThrows(SecurityException.class,
				() -> db.setLessonStatisticsVisible(aliceLesson, true));
		assertThrows(SecurityException.class, () -> db.getSavedLessonStatistics(aliceLesson));
		assertThrows(SecurityException.class, () -> new ModelStatistics(db).load(aliceLesson));
		db.clearAuthenticatedSession();
		assertThrows(SecurityException.class, () -> db.computeLessonStatistics(ids));
		assertNull(db.getSharedLessonStatistics(aliceLesson));
	}

	/** <p> Validates that a Curator whose role is removed is refused at once. </p> */
	@Test
	void revokedCuratorIsRefused() throws Exception {
		assertNotNull(db.computeLessonStatistics(List.of(aliceLesson)));
		sql("UPDATE userDB SET curatorRole=FALSE WHERE userName='carol'");
		assertThrows(SecurityException.class,
				() -> db.computeLessonStatistics(List.of(aliceLesson)));
	}

	/** <p> Validates the selection checks in computeLessonStatistics. </p> */
	@Test
	void invalidSelectionsAreRejected() {
		assertThrows(IllegalArgumentException.class, () -> db.computeLessonStatistics(List.of()));
		assertThrows(IllegalArgumentException.class, () -> db.computeLessonStatistics(null));
		assertThrows(IllegalArgumentException.class,
				() -> db.computeLessonStatistics(Arrays.asList(aliceLesson, null)));
		assertThrows(IllegalArgumentException.class,
				() -> db.computeLessonStatistics(List.of(-1)));
		var missing = assertThrows(IllegalArgumentException.class,
				() -> db.computeLessonStatistics(List.of(aliceLesson, 999_999)));
		assertTrue(missing.getMessage().contains("999999"));
		List<Integer> tooMany = new java.util.ArrayList<>();
		for (int i = 1; i <= 101; i++) tooMany.add(i);
		assertThrows(IllegalArgumentException.class, () -> db.computeLessonStatistics(tooMany));
	}

	/** <p> Validates that saved statistics start hidden (TEAM-M05) and record their origin. </p> */
	@Test
	void savedStatisticsStartHidden() throws Exception {
		assertNull(db.getSavedLessonStatistics(aliceLesson));
		SharedStatistics saved = db.saveLessonStatistics(aliceLesson,
				List.of(aliceLesson, bobToolsLesson));
		assertFalse(saved.visible());
		assertEquals(3, saved.attempts());
		assertEquals(List.of(aliceLesson, bobToolsLesson), saved.includedLessonIds());
		assertEquals("carol", saved.savedBy());
		assertNotNull(saved.savedAt());
		login("alice");
		assertNull(db.getSharedLessonStatistics(aliceLesson));
	}

	/** <p> Validates that the contributor's view follows Share and Hide (ST2/ST4, TEAM-M05). </p> */
	@Test
	void visibilityFollowsCurator() throws Exception {
		db.saveLessonStatistics(aliceLesson, List.of(aliceLesson, bobToolsLesson));
		assertTrue(db.setLessonStatisticsVisible(aliceLesson, true).visible());
		login("alice");
		SharedStatistics seen = db.getSharedLessonStatistics(aliceLesson);
		assertNotNull(seen);
		same("4", seen.meanDuration());
		assertEquals(seen.summary(), new CurrentRepoGateway(db).statistics(aliceLesson).summary());
		login("carol");
		assertFalse(db.setLessonStatisticsVisible(aliceLesson, false).visible());
		login("alice");
		assertNull(db.getSharedLessonStatistics(aliceLesson));
		assertNull(new CurrentRepoGateway(db).statistics(aliceLesson));
	}

	/** <p> Validates that setLessonStatisticsVisible refuses to share unsaved statistics. </p> */
	@Test
	void cannotShareBeforeSaving() {
		assertThrows(IllegalStateException.class,
				() -> db.setLessonStatisticsVisible(aliceLesson, true));
	}

	/**
	 * <p> Validates saveLessonStatistics on resave: numbers are replaced from storage, the
	 * chosen visibility is kept, and the saved snapshot ignores later experiences until the
	 * Curator saves again. </p>
	 */
	@Test
	void resavingKeepsVisibilityAndReplacesNumbers() throws Exception {
		db.saveLessonStatistics(aliceLesson, List.of(aliceLesson));
		db.setLessonStatisticsVisible(aliceLesson, true);
		login("alice");
		experience(aliceLesson, "9", "1", "1");
		login("carol");
		assertEquals(2, db.getSavedLessonStatistics(aliceLesson).attempts());	// snapshot
		SharedStatistics again = db.saveLessonStatistics(aliceLesson,
				List.of(aliceLesson, bobToolsLesson));
		assertEquals(4, again.attempts());
		assertTrue(again.visible());
		same("9", again.maxDuration());
	}

	/** <p> Validates the save rules: the lesson must be selected and must have experiences. </p> */
	@Test
	void saveMustIncludeTheLesson() {
		assertThrows(IllegalArgumentException.class,
				() -> db.saveLessonStatistics(aliceLesson, List.of(bobToolsLesson)));
		var empty = assertThrows(IllegalArgumentException.class,
				() -> db.saveLessonStatistics(bobLesson, List.of(bobLesson)));
		assertTrue(empty.getMessage().contains("no experiences"));
	}

	/**
	 * <p> Validates getSharedLessonStatistics for another contributor: bob cannot read alice's
	 * shared statistics, and receives the same null as for a missing lesson. </p>
	 */
	@Test
	void otherContributorsNeverSeeStatistics() throws Exception {
		db.saveLessonStatistics(aliceLesson, List.of(aliceLesson, bobToolsLesson));
		db.setLessonStatisticsVisible(aliceLesson, true);
		login("bob");
		assertNull(db.getSharedLessonStatistics(aliceLesson));
		assertNull(db.getSharedLessonStatistics(999_999));
		// bob's own lesson was included in the combination but has no statistics of its own.
		assertNull(db.getSharedLessonStatistics(bobToolsLesson));
	}

	/**
	 * <p> Validates SharedStatistics.forContributor through getSharedLessonStatistics: no
	 * Curator name, no combined lesson IDs, and the record type has no member-hours field. </p>
	 */
	@Test
	void contributorProjectionHidesCuratorData() throws Exception {
		db.saveLessonStatistics(aliceLesson, List.of(aliceLesson, bobToolsLesson));
		db.setLessonStatisticsVisible(aliceLesson, true);
		login("alice");
		SharedStatistics seen = db.getSharedLessonStatistics(aliceLesson);
		assertNull(seen.savedBy());
		assertTrue(seen.includedLessonIds().isEmpty());
		assertEquals(2, seen.lessonCount());
		assertTrue(Arrays.stream(SharedStatistics.class.getRecordComponents())
				.noneMatch(c -> c.getName().toLowerCase().contains("member")));
		assertFalse(seen.summary().contains("carol"));
	}

	/**
	 * <p> Validates that saving statistics changes only aggregateSummary in lessonCuratorDB:
	 * Curator notes and search terms are kept, and are not added to the contributor text. </p>
	 */
	@Test
	void curatorNotesAndSearchTermsSurviveSaving() throws Exception {
		db.setCuratorData(aliceLesson, "PRIVATE_NOTE_77", "launchalias");
		db.saveLessonStatistics(aliceLesson, List.of(aliceLesson));
		db.setLessonStatisticsVisible(aliceLesson, true);
		assertEquals("PRIVATE_NOTE_77", db.getCuratorNotes(aliceLesson));
		login("vera");
		assertEquals(1, db.searchViewerLessons("launchalias").size());
		login("alice");
		assertFalse(db.getSharedLessonStatistics(aliceLesson).summary().contains("PRIVATE"));
	}

	/**
	 * <p> Validates Viewer privacy (TEAM-M05): the KAN-29 projection is unchanged and a Viewer
	 * cannot reach the statistics operations. </p>
	 */
	@Test
	void viewerPrivacyUnchanged() throws Exception {
		db.saveLessonStatistics(aliceLesson, List.of(aliceLesson));
		db.setLessonStatisticsVisible(aliceLesson, true);
		assertEquals(9, ViewerLesson.class.getRecordComponents().length);
		login("vera");
		assertEquals(2, db.getViewerLesson(aliceLesson).experienceCount());
		assertNull(db.getSharedLessonStatistics(aliceLesson));
		assertThrows(SecurityException.class, () -> db.getSavedLessonStatistics(aliceLesson));
	}

	/** <p> Validates that saved statistics and their visibility survive a restart. </p> */
	@Test
	void statisticsSurviveRestart() throws Exception {
		db.saveLessonStatistics(aliceLesson, List.of(aliceLesson, bobToolsLesson));
		db.setLessonStatisticsVisible(aliceLesson, true);
		db.closeConnection();
		db = new Database(url);
		db.connectToDatabase();
		login("alice");
		assertEquals(3, db.getSharedLessonStatistics(aliceLesson).attempts());
	}

	/** <p> Validates that deleting a lesson removes its statistics (ON DELETE CASCADE). </p> */
	@Test
	void deletingLessonRemovesItsStatistics() throws Exception {
		db.saveLessonStatistics(bobToolsLesson, List.of(bobToolsLesson));
		login("bob");
		assertEquals(Database.LessonResult.SUCCESS,
				db.deleteLesson(bobToolsLesson, "bob", true));
		login("carol");
		assertNull(db.getSavedLessonStatistics(bobToolsLesson));
		// A combination that named the deleted lesson can no longer be recomputed.
		assertThrows(IllegalArgumentException.class,
				() -> db.computeLessonStatistics(List.of(aliceLesson, bobToolsLesson)));
	}

	/** <p> Validates ModelStatistics.load: same-category lessons first, and their IDs. </p> */
	@Test
	void modelListsSameCategoryFirst() throws Exception {
		var page = new ModelStatistics(db).load(aliceLesson);
		assertEquals(aliceLesson, page.lesson().id());
		assertEquals(3, page.choices().size());
		assertEquals("Teamwork", page.choices().get(2).category());
		assertEquals(Set.of(aliceLesson, bobToolsLesson), page.sameCategory());
		assertEquals(Set.of(aliceLesson), page.preselected());
		assertNull(page.saved());
	}

	/** <p> Validates ModelStatistics.load after a save: the saved selection is preselected. </p> */
	@Test
	void modelPreselectsTheSavedSelection() throws Exception {
		var model = new ModelStatistics(db);
		model.save(aliceLesson, List.of(aliceLesson, bobToolsLesson));
		var page = model.load(aliceLesson);
		assertEquals(Set.of(aliceLesson, bobToolsLesson), page.preselected());
		assertFalse(page.saved().visible());
		assertTrue(model.share(aliceLesson, true).visible());
	}

	/** <p> Validates ModelStatistics.load for a lesson that no longer exists. </p> */
	@Test
	void modelRejectsMissingLesson() {
		assertThrows(IllegalArgumentException.class,
				() -> new ModelStatistics(db).load(999_999));
	}
}
