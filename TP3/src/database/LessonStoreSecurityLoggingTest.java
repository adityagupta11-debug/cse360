package database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import database.Database.LessonResult;
import entityClasses.LessonsLearned;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/*******
 * <p> Title: LessonStoreSecurityLoggingTest Class. </p>
 *
 * <p> Description: JUnit 5 tests JT-20 to JT-22 from TP2 Test Designs.pdf, covering Security
 * Logging and Alerting Failures (OWASP A09) in the LessonStore class.  They check that
 * security-relevant changes leave a record of who made them and when (R10), and that every
 * change to a lesson updates its updatedAt time (R11).</p>
 *
 * <p> In this system one role changes another role's data: a Curator locks a contributor's
 * lesson, and once the instructional team assesses lessons, it matters who changed graded
 * content.  These tests look for that record with the oracle connection, by searching every
 * text column of every table, so they find a record wherever it might be kept.</p>
 *
 * <p> How to read the results: JT-22 should pass (green), because updatedAt is maintained.
 * JT-20 and JT-21 are expected to fail (red), because reading the code showed no table records
 * who did what.  Each red result is evidence for a defect-list entry, and its message says what
 * record was missing.  Boundary values do not apply here: a record either exists or it
 * doesn't.</p>
 *
 * <p> Copyright: Joshua Luther © 2026 </p>
 *
 * @author Joshua Luther
 *
 * @version 1.00	2026-11-13	Initial version for HW3 Task 2.4
 *
 */
@DisplayName("Security Logging and Alerting Failures (A09): JT-20 to JT-22")
class LessonStoreSecurityLoggingTest extends LessonStoreTestFixture {

	/**
	 * Default constructor; JUnit creates a new instance for every test.
	 */
	LessonStoreSecurityLoggingTest() {
	}


	/**********
	 * <p> Test JT-20 (R10, negative): locking a lesson leaves a record of who locked it.</p>
	 *
	 * <p> How: carol locks alice's lesson.  The test then searches every text column of every
	 * table except userDB (which always contains every username) for carol's username.</p>
	 *
	 * <p> Expected: the lock succeeds and carol's username is found in at least one record.
	 * Reading the code predicts no record exists, so this test is expected to fail.</p>
	 *
	 * @throws Exception if the oracle cannot be read
	 */
	@Test
	@DisplayName("JT-20 (R10) Locking a lesson records who locked it")
	void lockIsRecorded() throws Exception {
		login("carol");
		assertEquals(LessonResult.SUCCESS, db.setLessonLock(aliceId, true), "carol locks the lesson");
		assertFalse(findAnywhere("carol", "userDB").isEmpty(),
				"No table records that carol locked alice's lesson, or when");
	}


	/**********
	 * <p> Test JT-21 (R10, negative): deleting a lesson leaves a record that it happened.</p>
	 *
	 * <p> How: alice adds a lesson with a unique marker in its title, then deletes it.  The test
	 * searches every text column of every table for the marker, which would appear in any
	 * record of the deletion.</p>
	 *
	 * <p> Expected: the deletion succeeds and a record of it remains.  Reading the code predicts
	 * the lesson disappears without a trace, so this test is expected to fail.</p>
	 *
	 * @throws Exception if the oracle cannot be read
	 */
	@Test
	@DisplayName("JT-21 (R10) Deleting a lesson records that it happened, by whom, and when")
	void deletionIsRecorded() throws Exception {
		login("alice");
		LessonsLearned doomed = lesson("alice", "Lesson to delete, marker 4471");
		assertEquals(LessonResult.SUCCESS, db.addLesson(doomed), "Add the lesson");
		assertEquals(LessonResult.SUCCESS, db.deleteLesson(doomed.getLessonId(), "alice", true),
				"Delete the lesson");
		assertFalse(findAnywhere("marker 4471").isEmpty(),
				"No record remains that alice deleted the lesson, or when");
	}


	/**********
	 * <p> Test JT-22 (R11, positive): every kind of change to a lesson moves its updatedAt
	 * time forward.</p>
	 *
	 * <p> How: the test reads updatedAt, then makes three different changes, pausing briefly
	 * before each so the times can differ: alice updates the title, carol locks the category
	 * field, and alice adds an experience.  After each change, it reads updatedAt again.</p>
	 *
	 * <p> Expected: updatedAt is later after every change.  This is the record of when a lesson
	 * last changed, which the system does keep, in contrast with JT-20 and JT-21.</p>
	 *
	 * @throws Exception if the pause is interrupted or the experience cannot be saved
	 */
	@Test
	@DisplayName("JT-22 (R11) Every change moves the lesson's updatedAt time forward")
	void everyChangeUpdatesTimestamp() throws Exception {
		login("alice");
		LocalDateTime start = db.getLesson(aliceId).getUpdatedAt();

		pause();
		assertEquals(LessonResult.SUCCESS,
				db.updateLesson(edited(aliceId, "alice", "Alice's lesson, retitled"), "alice"),
				"Update the title");
		LocalDateTime afterUpdate = db.getLesson(aliceId).getUpdatedAt();
		assertTrue(afterUpdate.isAfter(start), "updatedAt moves forward after an update");

		pause();
		login("carol");
		assertEquals(LessonResult.SUCCESS, db.setFieldLock(aliceId, "Category", true),
				"carol locks the category");
		login("alice");
		LocalDateTime afterLock = db.getLesson(aliceId).getUpdatedAt();
		assertTrue(afterLock.isAfter(afterUpdate), "updatedAt moves forward after a lock change");

		pause();
		db.addExperience(aliceId, experience(aliceId, "Alice"));
		LocalDateTime afterExperience = db.getLesson(aliceId).getUpdatedAt();
		assertTrue(afterExperience.isAfter(afterLock),
				"updatedAt moves forward after an experience is added");
	}


	// Waits long enough that two database timestamps cannot be equal
	private static void pause() throws InterruptedException {
		Thread.sleep(50);
	}
}
