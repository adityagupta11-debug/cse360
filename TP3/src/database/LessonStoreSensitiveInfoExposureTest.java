package database;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import database.Database.LessonResult;
import entityClasses.LessonExperience;
import entityClasses.LessonsLearned;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*******
 * <p> Title: LessonStoreSensitiveInfoExposureTest Class. </p>
 *
 * <p> Description: JUnit 5 tests JT-15 to JT-19 from TP2 Test Designs.pdf, covering Exposure
 * of Sensitive Information to an Unauthorized Actor (CWE-200) in the LessonStore class.  They
 * check that a Contributor can never read another contributor's data or any curator-only data
 * (R7), that responses do not reveal which lesson IDs exist or how input is validated to
 * someone not entitled to know (R8), and that the objects a Contributor receives carry no
 * curator-only data (R9).</p>
 *
 * <p> JT-16 and JT-19 use boundary values for lesson IDs: the smallest and largest integers,
 * -1, 0, 1, a real lesson owned by someone else, the caller's own lesson, the last stored ID,
 * and one past it.  IDs are the key a caller controls, so they are where an authorization
 * bypass or an information leak would show.</p>
 *
 * <p> How to read the results: green means no information leaked.  JT-16 and JT-17 are
 * expected to fail (red), because reading the code showed LessonStore answers differently in
 * cases that should look the same.  A red result there is the evidence for an entry on the
 * defect list; its message explains which answers differed.</p>
 *
 * <p> Copyright: Joshua Luther © 2026 </p>
 *
 * @author Joshua Luther
 *
 * @version 1.00	2026-11-13	Initial version for HW3 Task 2.4
 *
 */
@DisplayName("Exposure of Sensitive Information (CWE-200): JT-15 to JT-19")
class LessonStoreSensitiveInfoExposureTest extends LessonStoreTestFixture {

	/**
	 * Default constructor; JUnit creates a new instance for every test.
	 */
	LessonStoreSensitiveInfoExposureTest() {
	}


	/**********
	 * <p> Test JT-15 (R7, negative): bob cannot read anything of alice's through any read
	 * method.</p>
	 *
	 * <p> How: signed in as bob, the test reads alice's lesson, lists alice's lessons, lists all
	 * lessons, reads the experiences on alice's lesson, and reads its curator notes.</p>
	 *
	 * <p> Expected: null for the lesson, an empty list for alice's lessons, only bob's own two
	 * lessons for "all", and a refusal for both the experiences and the curator notes.</p>
	 */
	@Test
	@DisplayName("JT-15 (R7) A Contributor cannot read another contributor's data by any method")
	void cannotReadOthersData() {
		login("bob");
		assertAll(
			() -> assertNull(db.getLesson(aliceId), "getLesson on alice's lesson"),
			() -> assertTrue(db.getLessonsByOwner("alice").isEmpty(), "getLessonsByOwner(alice)"),
			() -> assertEquals(2, db.getAllLessons().size(), "getAllLessons returns only bob's two"),
			() -> assertTrue(db.getAllLessons().getLessons().stream()
					.allMatch(l -> l.getOwner().equals("bob")), "Every lesson returned is bob's"),
			() -> assertThrows(IllegalArgumentException.class, () -> db.getExperiences(aliceId),
					"getExperiences on alice's lesson"),
			() -> assertThrows(SecurityException.class, () -> db.getCuratorNotes(aliceId),
					"getCuratorNotes"));
	}


	/**********
	 * <p> Test JT-16 (R8, negative, ID boundaries): bob cannot tell whether a lesson ID belongs
	 * to someone else or does not exist.</p>
	 *
	 * <p> How: signed in as bob, the test tries to update and delete five IDs: alice's real
	 * lesson, one past the last ID, 0, -1, and the largest int.  None of them is bob's, so bob
	 * should get the same answer for all five, the same one he gets for a lesson that doesn't
	 * exist (NOT_FOUND).  If alice's ID gets a different answer, bob can find every lesson ID
	 * in the system by trying numbers.</p>
	 *
	 * <p> Expected: NOT_FOUND for both calls on every ID, and alice's lesson unchanged.  Reading
	 * the code predicts that alice's ID returns NOT_OWNER instead, so that run is expected to
	 * fail and become a defect-list entry.</p>
	 *
	 * @param target which ID to try
	 * @throws Exception if the oracle cannot be read
	 */
	@ParameterizedTest(name = "JT-16 (R8) bob updates and deletes {0}: must look like a missing lesson")
	@ValueSource(strings = {"alice's lesson", "last ID + 1", "0", "-1", "Integer.MAX_VALUE"})
	void othersIdsLookMissing(String target) throws Exception {
		int id = switch (target) {
			case "alice's lesson" -> aliceId;
			case "last ID + 1" -> lastLessonId() + 1;
			case "0" -> 0;
			case "-1" -> -1;
			default -> Integer.MAX_VALUE;
		};
		String aliceTitle = text("SELECT title FROM lessonDB WHERE id = ?", aliceId);
		login("bob");
		LessonResult update = db.updateLesson(edited(id, "bob", "Bob probes this lesson ID"), "bob");
		LessonResult delete = db.deleteLesson(id, "bob", true);
		assertAll(
			() -> assertEquals(LessonResult.NOT_FOUND, update,
					"Update of " + target + " must give the same answer as a missing lesson"),
			() -> assertEquals(LessonResult.NOT_FOUND, delete,
					"Delete of " + target + " must give the same answer as a missing lesson"),
			() -> assertEquals(aliceTitle, text("SELECT title FROM lessonDB WHERE id = ?", aliceId),
					"Alice's lesson must be unchanged"));
	}


	/**********
	 * <p> Test JT-17 (R8, negative): a caller with no session learns nothing about input
	 * validation.</p>
	 *
	 * <p> How: with no one signed in, the test adds and updates lessons with an invalid
	 * three-character title.  A caller who isn't signed in should be turned away before the
	 * input is examined, so the answer must be the same as for valid input.</p>
	 *
	 * <p> Expected: UNAUTHORIZED for both.  Reading the code predicts INVALID_INPUT instead,
	 * because LessonStore checks the input before the session, so this test is expected to fail
	 * and become a defect-list entry.</p>
	 */
	@Test
	@DisplayName("JT-17 (R8) No session: invalid input must still get UNAUTHORIZED")
	void noSessionLearnsNothingAboutValidation() {
		assertAll(
			() -> assertEquals(LessonResult.UNAUTHORIZED, db.addLesson(lesson("alice", "Bug")),
					"addLesson with an invalid title and no session"),
			() -> assertEquals(LessonResult.UNAUTHORIZED,
					db.updateLesson(edited(aliceId, "alice", "Bug"), "alice"),
					"updateLesson with an invalid title and no session"));
	}


	/**********
	 * <p> Test JT-18 (R9, negative): curator-only notes and search terms never appear in
	 * anything a Contributor receives.</p>
	 *
	 * <p> How: carol first confirms alice's lesson has no curator notes yet, then saves a note
	 * and search terms containing unique marker words.  alice adds an experience, then the test
	 * collects every String from everything alice can read (her lesson, her list, the all-lessons
	 * list, and her experiences) and searches it for the markers.</p>
	 *
	 * <p> Expected: neither marker appears anywhere.</p>
	 *
	 * @throws Exception if the curator data or experience cannot be saved
	 */
	@Test
	@DisplayName("JT-18 (R9) Curator-only notes never appear in a Contributor's results")
	void curatorDataNeverReachesContributor() throws Exception {
		login("carol");
		assertNull(db.getCuratorNotes(aliceId), "No curator notes saved yet");
		db.setCuratorData(aliceId, "SECRET-NOTE-7731", "SECRET-TERMS-7731");

		login("alice");
		db.addExperience(aliceId, experience(aliceId, "Alice"));
		List<String> seen = new ArrayList<>();
		LessonsLearned own = db.getLesson(aliceId);
		assertNotNull(own, "alice can read her lesson");
		addStrings(seen, own);
		db.getLessonsByOwner("alice").getLessons().forEach(l -> addStrings(seen, l));
		db.getAllLessons().getLessons().forEach(l -> addStrings(seen, l));
		for (LessonExperience e : db.getExperiences(aliceId)) seen.add(e.toString());

		String everything = String.join("\n", seen);
		assertAll(
			() -> assertFalse(everything.contains("SECRET-NOTE-7731"), "The curator note leaked"),
			() -> assertFalse(everything.contains("SECRET-TERMS-7731"), "The search terms leaked"));
	}


	/**********
	 * <p> Test JT-19 (R7, ID boundaries): alice can read her own lesson and no other ID,
	 * without errors.</p>
	 *
	 * <p> How: signed in as alice, the test reads eight IDs: the smallest int, -1, 0, 1 (bob's
	 * first lesson), her own, the last ID (bob's second lesson), one past the last, and the
	 * largest int.  The fixture places bob's lessons directly on both sides of hers.</p>
	 *
	 * <p> Expected: a lesson only for her own ID; null for every other, with no exception.</p>
	 *
	 * @param target which ID to read
	 * @throws Exception if the oracle cannot be read
	 */
	@ParameterizedTest(name = "JT-19 (R7) alice reads ID {0}")
	@ValueSource(strings = {"Integer.MIN_VALUE", "-1", "0", "1", "her own", "last ID",
			"last ID + 1", "Integer.MAX_VALUE"})
	void onlyOwnIdIsReadable(String target) throws Exception {
		int id = switch (target) {
			case "Integer.MIN_VALUE" -> Integer.MIN_VALUE;
			case "-1" -> -1;
			case "0" -> 0;
			case "1" -> 1;
			case "her own" -> aliceId;
			case "last ID" -> lastLessonId();
			case "last ID + 1" -> lastLessonId() + 1;
			default -> Integer.MAX_VALUE;
		};
		login("alice");
		LessonsLearned result = db.getLesson(id);
		if (id == aliceId)
			assertNotNull(result, "alice must be able to read her own lesson");
		else
			assertNull(result, "ID " + id + " is not alice's, so nothing may be returned");
	}


	// Collects every String a Contributor can get from one lesson
	private static void addStrings(List<String> seen, LessonsLearned l) {
		seen.add(l.getOwner());
		seen.add(l.getTitle());
		seen.add(l.getCategory());
		seen.add(l.getSituation());
		seen.add(l.getLessonText());
		seen.add(l.toString());
	}
}
