package guiCuratorLesson;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import database.Database;
import database.Database.LessonResult;
import entityClasses.LessonsLearned;
import entityClasses.LockEvent;
import entityClasses.User;
import guiCurator.ModelCuratorHome;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*******
 * <p> Title: CuratorModelTest Class. </p>
 *
 * <p> Description: JUnit 5 tests for the logic behind the TP3 Curator pages:
 * ModelCuratorLesson (the Locks section of the Curator Lesson page) and ModelCuratorHome (the
 * list of all lessons on the Curator Home page).  They validate the locking stories in
 * Instructional Team User Stories.pdf as the pages use them: a curator locks an entire lesson
 * or specific fields, unlocks them for a regrade, sees who changed each lock and when, and
 * nobody else can change locks.</p>
 *
 * <p> The lower-level lock path these Models call (LessonLockManager, through Database) has
 * its own tests in LessonLockHistoryTest.  These tests check what the pages add on top: saving
 * only the locks that changed, the messages the curator sees, the history lines and their
 * order, and the cases where the lesson or the curator's permission disappears while the page
 * is open.</p>
 *
 * <p> Each test gets its own temporary H2 database file, created through the
 * Database(String dbUrl) constructor, so the production database is never touched and no test
 * can affect another.  The accounts are alice and bob (Contributors who each own one lesson),
 * carol (Curator), dave (Admin only), and vera (Viewer only).</p>
 *
 * <p> How to read the results: each test's display name says what it checks.  Green means the
 * Model behaved as the page needs; a red result's message names the value that differed.</p>
 *
 * <p> Copyright: Joshua Luther © 2026 </p>
 *
 * @author Joshua Luther
 *
 * @version 1.00	2026-11-27	Initial version for TP3
 *
 */
@DisplayName("Curator pages: lock section and all-lessons list")
class CuratorModelTest {

	/** The password given to every test account. */
	private static final String PASSWORD = "TestPass1!";

	/** The test database. */
	private Database db;

	/** The temporary folder holding this test's database file. */
	private Path folder;

	/** The ID of alice's lesson, the lesson every lock test works on. */
	private int aliceLesson;

	/** The ID of bob's lesson. */
	private int bobLesson;


	/**
	 * Default constructor; JUnit creates a new instance for every test.
	 */
	CuratorModelTest() {
	}


	/**********
	 * <p> Method: void openDatabase() </p>
	 *
	 * <p> Description: Runs before every test: creates the private database, the five
	 * accounts, and one lesson each for alice and bob, then signs in as carol, the Curator,
	 * because most tests act as her.</p>
	 *
	 * @throws Exception if the temporary database cannot be created
	 */
	@BeforeEach
	void openDatabase() throws Exception {
		folder = Files.createTempDirectory("curatorModel");
		db = new Database("jdbc:h2:" + folder.resolve("store").toAbsolutePath());
		db.connectToDatabase();
		//                name      admin  contributor  viewer  curator
		register("alice", false, true,  false, false);
		register("bob",   false, true,  false, false);
		register("carol", false, false, false, true);
		register("dave",  true,  false, false, false);
		register("vera",  false, false, true,  false);
		aliceLesson = addLessonAs("alice", "Merge shared files every day");
		bobLesson = addLessonAs("bob", "Write the tests before the code");
		login("carol");
	}


	/**********
	 * <p> Method: void closeDatabase() </p>
	 *
	 * <p> Description: Runs after every test: closes the database and deletes its folder.</p>
	 *
	 * @throws Exception if the folder cannot be deleted
	 */
	@AfterEach
	void closeDatabase() throws Exception {
		db.closeConnection();
		try (Stream<Path> files = Files.walk(folder)) {
			// Deepest paths first, so each folder is empty when it is deleted
			for (Path p : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
		}
	}


	/**********
	 * <p> Test: the Curator Home list shows every contributor's lessons to a curator.</p>
	 *
	 * <p> Validates ModelCuratorHome.loadAllLessons.  Signed in as carol, the list must hold
	 * both alice's and bob's lessons, because a curator assesses every team's work.</p>
	 */
	@Test
	@DisplayName("All-lessons list: a curator sees every contributor's lessons")
	void allLessonsForCurator() {
		var all = ModelCuratorHome.loadAllLessons(db);
		assertAll(
			() -> assertEquals(2, all.size(), "Both lessons are listed"),
			() -> assertNotNull(all.findById(aliceLesson), "alice's lesson is listed"),
			() -> assertNotNull(all.findById(bobLesson), "bob's lesson is listed"));
	}


	/**********
	 * <p> Test: the Curator Home list is empty when no one is signed in.</p>
	 *
	 * <p> Validates ModelCuratorHome.loadAllLessons.  After logging out, the list must be
	 * empty rather than showing lessons to someone who is not signed in.</p>
	 */
	@Test
	@DisplayName("All-lessons list: empty when no one is signed in")
	void allLessonsWithoutSessionIsEmpty() {
		db.clearAuthenticatedSession();
		assertTrue(ModelCuratorHome.loadAllLessons(db).isEmpty(), "No lessons without a session");
	}


	/**********
	 * <p> Test: opening a lesson shows its current lock state.</p>
	 *
	 * <p> Validates ModelCuratorLesson.loadLesson and currentLocks.  The Title is locked
	 * directly through the lock path, then the lesson is loaded the way the page loads it.  The
	 * check boxes are set from currentLocks, so only Title may report locked.</p>
	 */
	@Test
	@DisplayName("Open a lesson: the check boxes show its current locks")
	void loadLessonFindsCurrentState() {
		assertEquals(LessonResult.SUCCESS, db.lockField(aliceLesson, "Title", true), "Setup: lock Title");
		LessonsLearned lesson = ModelCuratorLesson.loadLesson(db, aliceLesson);
		assertNotNull(lesson, "The lesson loads");
		Map<String, Boolean> locks = ModelCuratorLesson.currentLocks(lesson);
		assertAll(
			() -> assertTrue(locks.get("Title"), "Title is locked"),
			() -> assertFalse(locks.get(ModelCuratorLesson.ENTIRE_LESSON), "Entire lesson is not"),
			() -> assertFalse(locks.get("Category"), "Category is not"),
			() -> assertFalse(locks.get("Situation"), "Situation is not"),
			() -> assertFalse(locks.get("Lesson"), "Lesson is not"));
	}


	/**********
	 * <p> Test: opening a lesson that does not exist returns nothing.</p>
	 *
	 * <p> Validates ModelCuratorLesson.loadLesson.  The page uses a null result to go back to
	 * the Curator Home page with "This lesson no longer exists."</p>
	 */
	@Test
	@DisplayName("Open a lesson: a missing lesson returns nothing")
	void loadLessonMissingReturnsNull() {
		assertNull(ModelCuratorLesson.loadLesson(db, Math.max(aliceLesson, bobLesson) + 1),
				"A lesson ID past the last one");
	}


	/**********
	 * <p> Test: Save locks changes only the locks the curator changed, and the history shows
	 * them newest first.</p>
	 *
	 * <p> Validates ModelCuratorLesson.saveLocks and historyLines.  carol checks Entire lesson
	 * and Title and leaves the rest unchecked.  Exactly two locks must change, both must be
	 * stored, and the history must hold two lines with the most recent change (Title, saved
	 * second because the page saves in screen order) at the top.</p>
	 */
	@Test
	@DisplayName("Save locks: only the changed locks are saved, newest history first")
	void saveLocksChangesOnlyWhatDiffers() {
		ModelCuratorLesson.LockChangeResult result = ModelCuratorLesson.saveLocks(db, aliceLesson,
				wanted(true, true, false, false, false));
		LessonsLearned stored = ModelCuratorLesson.loadLesson(db, aliceLesson);
		List<String> history = ModelCuratorLesson.historyLines(db, aliceLesson);
		assertAll(
			() -> assertTrue(result.succeeded(), "Saving succeeds"),
			() -> assertEquals(2, result.changes(), "Exactly two locks changed"),
			() -> assertEquals(ModelCuratorLesson.SAVED_MESSAGE, result.message(), "The message"),
			() -> assertTrue(stored.isLessonLocked() && stored.isTitleLocked(), "Both locks stored"),
			() -> assertFalse(stored.isCategoryLocked(), "Category untouched"),
			() -> assertEquals(2, history.size(), "Two history lines"),
			() -> assertTrue(history.get(0).startsWith("carol locked Title on "), "Newest first: "
					+ history.get(0)),
			() -> assertTrue(history.get(1).startsWith("carol locked Entire lesson on "), "Then: "
					+ history.get(1)));
	}


	/**********
	 * <p> Test: Save locks with nothing changed records nothing.</p>
	 *
	 * <p> Validates ModelCuratorLesson.saveLocks.  The check boxes match the stored state, so
	 * no lock may be sent, the message must say there was nothing to save, and the history
	 * must stay empty.  Otherwise the history would show changes that never happened.</p>
	 */
	@Test
	@DisplayName("Save locks: nothing changed means nothing saved or recorded")
	void saveLocksWithNoChangesRecordsNothing() {
		ModelCuratorLesson.LockChangeResult result = ModelCuratorLesson.saveLocks(db, aliceLesson,
				wanted(false, false, false, false, false));
		assertAll(
			() -> assertTrue(result.succeeded(), "Nothing to do is not an error"),
			() -> assertEquals(0, result.changes(), "No changes"),
			() -> assertEquals(ModelCuratorLesson.NO_CHANGES_MESSAGE, result.message(), "The message"),
			() -> assertTrue(ModelCuratorLesson.historyLines(db, aliceLesson).isEmpty(), "No history"));
	}


	/**********
	 * <p> Test: unlocking for a regrade is saved and recorded.</p>
	 *
	 * <p> Validates ModelCuratorLesson.saveLocks for the regrade scenario.  carol locks Title,
	 * then unchecks it.  The second save must make one change, leave Title unlocked, and add
	 * "carol unlocked Title" to the top of the history.</p>
	 */
	@Test
	@DisplayName("Save locks: unlocking for a regrade is saved and recorded")
	void saveLocksUnlocksForRegrade() {
		ModelCuratorLesson.saveLocks(db, aliceLesson, wanted(false, true, false, false, false));
		ModelCuratorLesson.LockChangeResult unlock = ModelCuratorLesson.saveLocks(db, aliceLesson,
				wanted(false, false, false, false, false));
		List<String> history = ModelCuratorLesson.historyLines(db, aliceLesson);
		assertAll(
			() -> assertEquals(1, unlock.changes(), "One change: the unlock"),
			() -> assertFalse(ModelCuratorLesson.loadLesson(db, aliceLesson).isTitleLocked(),
					"Title is unlocked"),
			() -> assertEquals(2, history.size(), "The lock and the unlock are both recorded"),
			() -> assertTrue(history.get(0).startsWith("carol unlocked Title on "), "Newest first: "
					+ history.get(0)));
	}


	/**********
	 * <p> Test: nobody but a curator can save locks, and they are told why.</p>
	 *
	 * <p> Validates ModelCuratorLesson.saveLocks.  Runs once each for alice (the lesson's own
	 * Contributor), vera (Viewer), dave (Admin), and no session.  alice and dave can read the
	 * lesson and are refused by the lock path; vera and no session cannot read it at all and
	 * are refused before any lock is tried.  Each must get the not-a-curator message, and the
	 * lesson must stay unlocked.</p>
	 *
	 * @param who the user to sign in as, or "no session"
	 */
	@ParameterizedTest(name = "Save locks: {0} is refused and told only a curator can")
	@ValueSource(strings = {"alice", "vera", "dave", "no session"})
	void saveLocksRefusesNonCurator(String who) {
		if (who.equals("no session")) db.clearAuthenticatedSession(); else login(who);
		ModelCuratorLesson.LockChangeResult result = ModelCuratorLesson.saveLocks(db, aliceLesson,
				wanted(false, true, false, false, false));
		login("carol");			// Only a curator can read the lock state back
		assertAll(
			() -> assertEquals(LessonResult.UNAUTHORIZED, result.result(), "The result"),
			() -> assertEquals(ModelCuratorLesson.NOT_CURATOR_MESSAGE, result.message(), "The message"),
			() -> assertFalse(ModelCuratorLesson.loadLesson(db, aliceLesson).isTitleLocked(),
					"Title is still unlocked"));
	}


	/**********
	 * <p> Test: saving locks on a lesson deleted while the page was open reports it.</p>
	 *
	 * <p> Validates ModelCuratorLesson.saveLocks.  carol has the lesson open; alice deletes
	 * it; carol saves.  The result must say the lesson no longer exists, which sends the
	 * curator back to the Curator Home page.</p>
	 */
	@Test
	@DisplayName("Save locks: a lesson deleted while open is reported as gone")
	void saveLocksOnDeletedLesson() {
		assertNotNull(ModelCuratorLesson.loadLesson(db, aliceLesson), "carol opens the lesson");
		login("alice");
		assertEquals(LessonResult.SUCCESS, db.deleteLesson(aliceLesson, "alice", true), "alice deletes it");
		login("carol");
		ModelCuratorLesson.LockChangeResult result = ModelCuratorLesson.saveLocks(db, aliceLesson,
				wanted(true, false, false, false, false));
		assertAll(
			() -> assertEquals(LessonResult.NOT_FOUND, result.result(), "The result"),
			() -> assertEquals(ModelCuratorLesson.NOT_FOUND_MESSAGE, result.message(), "The message"));
	}


	/**********
	 * <p> Test: the history list is empty, not an error, for someone who may not read it.</p>
	 *
	 * <p> Validates ModelCuratorLesson.historyLines.  After carol locks the lesson, alice asks
	 * for its history lines.  She must get an empty list, so the page still opens, rather than
	 * an exception that would close it.</p>
	 */
	@Test
	@DisplayName("History lines: empty for a non-curator instead of an error")
	void historyLinesRefusedForNonCurator() {
		ModelCuratorLesson.saveLocks(db, aliceLesson, wanted(true, false, false, false, false));
		login("alice");
		assertTrue(ModelCuratorLesson.historyLines(db, aliceLesson).isEmpty(), "No lines for alice");
	}


	/**********
	 * <p> Test: a history line says who, what, and when.</p>
	 *
	 * <p> Validates ModelCuratorLesson.describe with a fixed time, so the exact text the
	 * curator sees can be checked, including the date format and AM/PM.</p>
	 */
	@Test
	@DisplayName("History line: says who, what, and when")
	void describeIncludesWhoWhatWhen() {
		LockEvent unlock = new LockEvent(aliceLesson, "Title", false, "carol",
				LocalDateTime.of(2026, 11, 27, 13, 52));
		assertEquals("carol unlocked Title on Nov 27, 2026, 1:52 PM",
				ModelCuratorLesson.describe(unlock), "The history line");
	}


	/*-*******************************************************************************************

	Helpers

	 */

	// The lock state the curator chose, in the page's order: entire lesson, then the four fields
	private static Map<String, Boolean> wanted(boolean entire, boolean title, boolean category,
			boolean situation, boolean lesson) {
		return Map.of(ModelCuratorLesson.ENTIRE_LESSON, entire, "Title", title,
				"Category", category, "Situation", situation, "Lesson", lesson);
	}

	// Registers a test account with the given roles
	private void register(String name, boolean admin, boolean contributor, boolean viewer,
			boolean curator) throws Exception {
		db.register(new User(name, PASSWORD, "Test", "", name, "", name + "@example.com",
				admin, contributor, viewer, curator));
	}

	// Signs in as a test account, replacing any current session
	private void login(String name) {
		assertTrue(db.authenticateSession(name, PASSWORD), "Sign-in failed for " + name);
	}

	// Adds a lesson as the given contributor and returns its ID
	private int addLessonAs(String owner, String title) {
		login(owner);
		LessonsLearned lesson = new LessonsLearned(owner, title, "Process",
				"Two branches were merged an hour before the deadline and conflicts took the hour.",
				"Merging every day keeps conflicts small, so they take minutes instead of hours.");
		assertEquals(LessonResult.SUCCESS, db.addLesson(lesson), "Setup: add " + title);
		return lesson.getLessonId();
	}
}