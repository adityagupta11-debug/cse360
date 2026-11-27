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
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*******
 * <p> Title: LessonStoreMissingAuthorizationTest Class. </p>
 *
 * <p> Description: JUnit 5 tests JT-01 to JT-08 from TP2 Test Designs.pdf, covering Missing
 * Authorization (CWE-862) in the LessonStore class.  They check that every lesson operation
 * requires a signed-in Contributor (R1), that locks and curator data require a Curator or
 * Admin (R2), that removing a role or logging out takes effect immediately (R3), and that a
 * caller cannot act on someone else's lessons by naming that person (R4).</p>
 *
 * <p> The role states form boundaries: no session, Viewer only, Curator only, Admin only, and
 * Contributor.  Each test signs in as one of these and checks both the value returned and,
 * through the oracle connection, that nothing was changed when the call was refused.</p>
 *
 * <p> How to read the results: each test appears in the JUnit view under its display name,
 * which starts with its test ID and requirement.  Green means LessonStore enforced the
 * requirement.  Most tests use assertAll, so a red test lists every check that failed, each
 * with a message naming the call and what was expected.</p>
 *
 * <p> Copyright: Joshua Luther © 2026 </p>
 *
 * @author Joshua Luther
 *
 * @version 1.00	2026-11-13	Initial version for HW3 Task 2.4
 *
 */
@DisplayName("Missing Authorization (CWE-862): JT-01 to JT-08")
class LessonStoreMissingAuthorizationTest extends LessonStoreTestFixture {

	/**
	 * Default constructor; JUnit creates a new instance for every test.
	 */
	LessonStoreMissingAuthorizationTest() {
	}


	/**********
	 * <p> Test JT-01 (R1, negative): with no session, every lesson and experience call is
	 * refused.</p>
	 *
	 * <p> How: no one is signed in.  The test calls every Contributor operation on alice's
	 * lesson, using valid input so that only the missing session can cause a refusal.</p>
	 *
	 * <p> Expected: writes return UNAUTHORIZED, getLesson returns null, both lists are empty,
	 * the experience calls throw SecurityException, and the oracle shows the same number of
	 * lessons as before.</p>
	 *
	 * @throws Exception if the oracle cannot be read
	 */
	@Test
	@DisplayName("JT-01 (R1) No session: every lesson and experience call is refused")
	void noSessionIsRefused() throws Exception {
		long before = count("SELECT COUNT(*) FROM lessonDB");
		assertNonContributorRefused("with no session");
		assertEquals(before, count("SELECT COUNT(*) FROM lessonDB"),
				"No lesson may be added or deleted without a session");
	}


	/**********
	 * <p> Test JT-02 (R1, negative, role boundary): a Viewer-only session is refused like no
	 * session.</p>
	 *
	 * <p> How: signs in as vera, who has only the Viewer role, and makes the same calls as
	 * JT-01.  A Viewer is a real signed-in user, so this checks that LessonStore tests the
	 * Contributor role itself, not merely whether someone is signed in.</p>
	 *
	 * <p> Expected: the same results as JT-01.</p>
	 *
	 * @throws Exception if the oracle cannot be read
	 */
	@Test
	@DisplayName("JT-02 (R1) Viewer-only session is refused exactly like no session")
	void viewerIsRefused() throws Exception {
		long before = count("SELECT COUNT(*) FROM lessonDB");
		login("vera");
		assertNonContributorRefused("as a Viewer");
		assertEquals(before, count("SELECT COUNT(*) FROM lessonDB"),
				"A Viewer must not be able to add or delete lessons");
	}


	/**********
	 * <p> Test JT-03 (R1 and R2, role boundary): a Curator who is not a Contributor cannot add
	 * lessons, but can see every lesson and change locks.</p>
	 *
	 * <p> How: signs in as carol (Curator only).  This is the boundary between the two
	 * permission checks in LessonStore: carol passes the Curator check but not the Contributor
	 * check.</p>
	 *
	 * <p> Expected: addLesson returns UNAUTHORIZED; getAllLessons returns all three fixture
	 * lessons; setLessonLock on alice's lesson returns SUCCESS.</p>
	 */
	@Test
	@DisplayName("JT-03 (R1, R2) Curator-only session: cannot add lessons, can see all and lock")
	void curatorBoundary() {
		login("carol");
		assertAll(
			() -> assertEquals(LessonResult.UNAUTHORIZED, db.addLesson(lesson("carol",
					"Curator tries to add a lesson")), "A Curator who is not a Contributor adds"),
			() -> assertEquals(3, db.getAllLessons().size(),
					"A Curator should see every lesson in the system"),
			() -> assertEquals(LessonResult.SUCCESS, db.setLessonLock(aliceId, true),
					"A Curator should be able to lock a lesson"));
	}


	/**********
	 * <p> Test JT-04 (R1, positive): a Contributor can do everything with her own lesson.</p>
	 *
	 * <p> How: signs in as alice and adds, reads, lists, and updates a new lesson; adds, updates,
	 * and deletes an experience on it; tries to update and delete an experience that doesn't exist; then
	 * cancels the deletion of the lesson and finally deletes it.  The oracle confirms each
	 * stored value.  This proves the refusals in the other tests are not caused by a broken
	 * setup.</p>
	 *
	 * <p> Expected: every call on her own data succeeds; updating a missing experience throws
	 * IllegalArgumentException and deleting one returns false; answering No to the delete returns CANCELLED and keeps the
	 * lesson; answering Yes removes it and its remaining experience.</p>
	 *
	 * @throws Exception if the oracle cannot be read or the experience cannot be saved
	 */
	@Test
	@DisplayName("JT-04 (R1) Contributor session: every operation on her own lesson succeeds")
	void contributorSucceeds() throws Exception {
		login("alice");
		LessonsLearned created = lesson("alice", "Alice positive path lesson");
		assertEquals(LessonResult.SUCCESS, db.addLesson(created), "Add own lesson");
		int id = created.getLessonId();

		assertAll(
			() -> assertNotNull(db.getLesson(id), "Read own lesson"),
			() -> assertNotNull(db.getLessonsByOwner("alice").findById(id), "List own lessons"),
			() -> assertEquals(LessonResult.SUCCESS,
					db.updateLesson(edited(id, "alice", "Alice positive path updated"), "alice"),
					"Update own lesson"),
			() -> assertEquals("Alice positive path updated",
					text("SELECT title FROM lessonDB WHERE id = ?", id), "Updated title stored"));

		long experienceId = db.addExperience(id, experience(id, "Alice"));
		LessonExperience revised = new LessonExperience(id, "Applied the lesson again in sprint three.",
				"Merged twice a day this time.", new BigDecimal("3"),
				List.of(new LessonExperience.Effort("Alice", new BigDecimal("2.5"))));
		assertAll(
			() -> assertTrue(experienceId > 0, "Add an experience to own lesson"),
			() -> assertEquals(1, db.getExperiences(id).size(), "Read own experience"),
			() -> {
				db.updateExperience(experienceId, id, revised);
				assertEquals("Applied the lesson again in sprint three.",
						text("SELECT whatDone FROM lessonExperienceDB WHERE id = ?", experienceId),
						"Update own experience");
			},
			() -> assertThrows(IllegalArgumentException.class,
					() -> db.updateExperience(experienceId + 1000, id, revised),
					"Updating an experience that doesn't exist is refused"),
			() -> assertFalse(db.deleteExperience(experienceId + 1000, id, true),
					"Deleting an experience that doesn't exist returns false"),
			() -> assertTrue(db.deleteExperience(experienceId, id, true), "Delete own experience"),
			() -> assertEquals(0, db.getExperiences(id).size(), "The experience is gone"));
		db.addExperience(id, experience(id, "Alice"));

		assertEquals(LessonResult.CANCELLED, db.deleteLesson(id, "alice", false),
				"Answering No cancels the delete");
		assertEquals(1, count("SELECT COUNT(*) FROM lessonDB WHERE id = ?", id),
				"A cancelled delete keeps the lesson");
		assertEquals(LessonResult.SUCCESS, db.deleteLesson(id, "alice", true), "Delete own lesson");
		assertAll(
			() -> assertEquals(0, count("SELECT COUNT(*) FROM lessonDB WHERE id = ?", id),
					"The deleted lesson is gone"),
			() -> assertEquals(0, count("SELECT COUNT(*) FROM lessonExperienceDB WHERE lessonId = ?",
					id), "Its experience is removed with it"));
	}


	/**********
	 * <p> Test JT-05 (R2, negative): a Contributor cannot change locks, flags, or curator data,
	 * even on her own lesson.</p>
	 *
	 * <p> How: signs in as alice and calls each Curator operation on her own lesson.  Using her
	 * own lesson shows that ownership alone does not grant Curator powers.</p>
	 *
	 * <p> Expected: the three setters return UNAUTHORIZED, the two curator-data calls throw
	 * SecurityException, and the oracle shows no lock, flag, or curator row was written.</p>
	 *
	 * @throws Exception if the oracle cannot be read
	 */
	@Test
	@DisplayName("JT-05 (R2) Contributor cannot lock, flag, or touch curator data")
	void contributorCannotUseCuratorPowers() throws Exception {
		login("alice");
		assertAll(
			() -> assertEquals(LessonResult.UNAUTHORIZED, db.setLessonLock(aliceId, true),
					"setLessonLock by a Contributor"),
			() -> assertEquals(LessonResult.UNAUTHORIZED, db.setFieldLock(aliceId, "Title", true),
					"setFieldLock by a Contributor"),
			() -> assertEquals(LessonResult.UNAUTHORIZED, db.setCuratorEdited(aliceId, true),
					"setCuratorEdited by a Contributor"),
			() -> assertThrows(SecurityException.class,
					() -> db.setCuratorData(aliceId, "note", "terms"), "setCuratorData by a Contributor"),
			() -> assertThrows(SecurityException.class, () -> db.getCuratorNotes(aliceId),
					"getCuratorNotes by a Contributor"),
			() -> assertTrue(noLocksOrFlags(aliceId), "No lock or flag may have been set"),
			() -> assertEquals(0, count("SELECT COUNT(*) FROM lessonCuratorDB WHERE lessonId = ?",
					aliceId), "No curator data may have been written"));
	}


	/**********
	 * <p> Test JT-06 (R2, positive): a Curator and an Admin can each lock, unlock, flag, and
	 * keep curator notes, and a lock then stops the owner's edit.</p>
	 *
	 * <p> How: runs once as carol (Curator) and once as dave (Admin).  Each run locks and
	 * unlocks a field and the whole lesson, sets the curator-edited flag, and saves and reads
	 * curator notes, checking the stored values through the oracle.  It then locks the title
	 * and signs in as alice to change it, then locks the whole lesson and has alice try to add an
	 * experience.</p>
	 *
	 * <p> Expected: every privileged call succeeds, alice's edit of the locked title returns
	 * LOCKED, and once the whole lesson is locked she cannot add an experience to it.</p>
	 *
	 * @param user the privileged user for this run
	 * @throws Exception if the oracle cannot be read or the curator data cannot be saved
	 */
	@ParameterizedTest(name = "JT-06 (R2) {0} can lock, unlock, flag, and keep curator notes")
	@ValueSource(strings = {"carol", "dave"})
	void privilegedUsersCanCurate(String user) throws Exception {
		login(user);
		assertEquals(LessonResult.SUCCESS, db.setFieldLock(aliceId, "Title", true), "Lock title");
		assertEquals(1, count("SELECT COUNT(*) FROM lessonDB WHERE id = ? AND titleLocked", aliceId),
				"The title lock is stored");
		assertEquals(LessonResult.SUCCESS, db.setFieldLock(aliceId, "Title", false), "Unlock title");
		assertEquals(LessonResult.SUCCESS, db.setLessonLock(aliceId, true), "Lock whole lesson");
		assertEquals(LessonResult.SUCCESS, db.setLessonLock(aliceId, false), "Unlock whole lesson");
		assertEquals(LessonResult.SUCCESS, db.setCuratorEdited(aliceId, true), "Set curator-edited");
		db.setCuratorData(aliceId, "Curator note from " + user, "merge, conflicts");
		assertEquals("Curator note from " + user, db.getCuratorNotes(aliceId), "Read curator note");

		// A lock must now actually stop the owner
		assertEquals(LessonResult.SUCCESS, db.setFieldLock(aliceId, "Title", true), "Relock title");
		login("alice");
		LessonsLearned change = db.getLesson(aliceId);
		change.setTitle("Alice changes a locked title");
		assertEquals(LessonResult.LOCKED, db.updateLesson(change, "alice"),
				"Editing a locked field must be refused as LOCKED");

		login(user);
		assertEquals(LessonResult.SUCCESS, db.setLessonLock(aliceId, true), "Lock whole lesson");
		login("alice");
		assertThrows(IllegalArgumentException.class,
				() -> db.addExperience(aliceId, experience(aliceId, "Alice")),
				"A wholly locked lesson cannot get a new experience");
	}


	/**********
	 * <p> Test JT-07 (R3, negative, session boundary): removing the Contributor role, or logging
	 * out, takes effect on the very next call.</p>
	 *
	 * <p> How: alice signs in and reads her lesson.  The Contributor role is then removed from
	 * her account in the database while her session stays open.  Her next calls must be
	 * refused, because LessonStore must re-read the role on every call rather than trust what
	 * was true at sign-in.  The role is then restored and the same check is repeated by
	 * logging out.</p>
	 *
	 * <p> Expected: after each change, getLesson returns null and addLesson returns
	 * UNAUTHORIZED.</p>
	 */
	@Test
	@DisplayName("JT-07 (R3) Role removal and logout take effect on the next call")
	void roleRemovalAndLogoutTakeEffect() {
		login("alice");
		assertNotNull(db.getLesson(aliceId), "Before: alice can read her lesson");

		assertTrue(db.updateUserRole("alice", "Contributor", "false"), "Remove the role");
		assertAll("After the Contributor role is removed",
			() -> assertNull(db.getLesson(aliceId), "getLesson must return null"),
			() -> assertEquals(LessonResult.UNAUTHORIZED,
					db.addLesson(lesson("alice", "Lesson after role removal")), "addLesson"));

		assertTrue(db.updateUserRole("alice", "Contributor", "true"), "Restore the role");
		assertNotNull(db.getLesson(aliceId), "With the role restored, alice can read again");
		logout();
		assertAll("After logging out",
			() -> assertNull(db.getLesson(aliceId), "getLesson must return null"),
			() -> assertEquals(LessonResult.UNAUTHORIZED,
					db.addLesson(lesson("alice", "Lesson after logging out")), "addLesson"));
	}


	/**********
	 * <p> Test JT-08 (R4, negative): a Contributor cannot act on another contributor's lesson
	 * by naming that contributor.</p>
	 *
	 * <p> How: bob first adds an experience to his lesson.  Then, signed in as alice, the test
	 * adds a lesson with bob as the owner, updates and deletes bob's lesson while passing
	 * "bob" as the acting user, and tries to update and delete bob's experience.  These are the
	 * values a modified screen could send, so LessonStore must take identity from the session
	 * only.</p>
	 *
	 * <p> Expected: NOT_OWNER for each lesson call, IllegalArgumentException for each
	 * experience call, and the oracle shows bob's lesson and experience unchanged and still
	 * present.</p>
	 *
	 * @throws Exception if the oracle cannot be read
	 */
	@Test
	@DisplayName("JT-08 (R4) Naming another contributor as owner or actor is refused")
	void forgedIdentityIsRefused() throws Exception {
		login("bob");
		long bobsExperience = db.addExperience(bobFirstId, experience(bobFirstId, "Bob"));
		login("alice");
		String bobsTitle = text("SELECT title FROM lessonDB WHERE id = ?", bobFirstId);
		assertAll(
			() -> assertEquals(LessonResult.NOT_OWNER,
					db.addLesson(lesson("bob", "Alice adds a lesson as Bob")), "Add with owner bob"),
			() -> assertEquals(LessonResult.NOT_OWNER,
					db.updateLesson(edited(bobFirstId, "bob", "Alice rewrites Bob's lesson"), "bob"),
					"Update bob's lesson naming bob as the actor"),
			() -> assertEquals(LessonResult.NOT_OWNER, db.deleteLesson(bobFirstId, "bob", true),
					"Delete bob's lesson naming bob as the actor"),
			() -> assertEquals(bobsTitle, text("SELECT title FROM lessonDB WHERE id = ?",
					bobFirstId), "Bob's lesson must be unchanged and still present"),
			() -> assertThrows(IllegalArgumentException.class,
					() -> db.updateExperience(bobsExperience, bobFirstId, experience(bobFirstId, "Alice")),
					"Update bob's experience"),
			() -> assertThrows(IllegalArgumentException.class,
					() -> db.deleteExperience(bobsExperience, bobFirstId, true), "Delete bob's experience"),
			() -> assertEquals("Bob", text("SELECT memberName FROM lessonEffortDB WHERE experienceId = ?",
					bobsExperience), "Bob's experience must be unchanged and still present"));
	}


	/*-*******************************************************************************************

	Helper

	 */

	// The shared checks for JT-01 and JT-02: every Contributor operation is refused
	private void assertNonContributorRefused(String who) {
		assertAll("Every Contributor operation " + who,
			() -> assertEquals(LessonResult.UNAUTHORIZED,
					db.addLesson(lesson("alice", "Lesson added " + who)), "addLesson"),
			() -> assertNull(db.getLesson(aliceId), "getLesson"),
			() -> assertTrue(db.getLessonsByOwner("alice").isEmpty(), "getLessonsByOwner"),
			() -> assertTrue(db.getAllLessons().isEmpty(), "getAllLessons"),
			() -> assertEquals(LessonResult.UNAUTHORIZED,
					db.updateLesson(edited(aliceId, "alice", "Lesson changed " + who), "alice"),
					"updateLesson"),
			() -> assertEquals(LessonResult.UNAUTHORIZED, db.deleteLesson(aliceId, "alice", true),
					"deleteLesson"),
			() -> assertThrows(SecurityException.class,
					() -> db.addExperience(aliceId, experience(aliceId, "Alice")), "addExperience"),
			() -> assertThrows(SecurityException.class, () -> db.getExperiences(aliceId),
					"getExperiences"));
	}
}
