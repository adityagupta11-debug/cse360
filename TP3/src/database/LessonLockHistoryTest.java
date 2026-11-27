package database;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import database.Database.LessonResult;
import entityClasses.LessonsLearned;
import entityClasses.LockEvent;
import java.sql.Statement;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/*******
 * <p> Title: LessonLockHistoryTest Class. </p>
 *
 * <p> Description: The JUnit 5 tests for the HW3 Task 5 risk-reduction prototype: the lock
 * history for the TP3 aspect "Curator locks an entire lesson or individual fields after
 * assessment so the contributor cannot change or delete the graded content."  These tests were
 * written first, run against an empty version of the code (all failed), and then used to
 * drive the implementation of LessonLockManager until every test passed.</p>
 *
 * <p> The tests check the requirements selected in Which Aspect and Why.pdf, which come from
 * TP3 Testing Requirements:</p>
 * <ul>
 * <li> TR-12: every real lock and unlock records who made it, what was locked, and when, and
 *      refused requests record nothing (LH-01, LH-02, LH-08, LH-09, LH-10) </li>
 * <li> TR-10 and TR-11: only a signed-in Curator can lock or unlock, checked on every
 *      request; an Admin is refused, as the Initial ConOps requires (LH-03, LH-07) </li>
 * <li> TR-3 and TR-13: invalid field names, lesson IDs at and past the valid range, and
 *      repeated requests (LH-04, LH-05, LH-06) </li>
 * <li> TR-4: a lock set through the new path is enforced by the existing TP2 code (LH-11) </li>
 * </ul>
 *
 * <p> The tests reuse the fixture from the Task 2 security tests: alice (Contributor) owns a
 * lesson, carol is a Curator, dave is an Admin, and vera is a Viewer, all in a private
 * temporary database.  The fixture's oracle connection reads the database directly, so the
 * tests check what was really stored instead of trusting the code under test.</p>
 *
 * <p> How to read the results: every test's display name starts with its ID and the
 * requirement it covers.  All tests pass (green) on the finished prototype.</p>
 *
 * <p> Copyright: Joshua Luther © 2026 </p>
 *
 * @author Joshua Luther
 *
 * @version 1.00	2026-11-13	Initial version for the HW3 Task 5 prototype
 *
 */
@DisplayName("Lock history prototype (TP3 aspect: Curator locking)")
class LessonLockHistoryTest extends LessonStoreTestFixture {

	/**
	 * Default constructor; JUnit creates a new instance for every test.
	 */
	LessonLockHistoryTest() {
	}


	/**********
	 * <p> Test LH-01 (TR-12, positive): locking the whole lesson or any one field records one
	 * history entry with who, what, and when.</p>
	 *
	 * <p> How: runs once for each of the five lock targets.  carol locks the target on
	 * alice's lesson; the test reads the lock column through the oracle and the history
	 * through getLockHistory.</p>
	 *
	 * <p> Expected: SUCCESS; the lock is stored; the history holds exactly one entry naming the
	 * target, marked as a lock, with carol as the actor and a time.</p>
	 *
	 * @param target the whole lesson or the field to lock
	 * @throws Exception if the oracle cannot be read
	 */
	@ParameterizedTest(name = "LH-01 (TR-12) Locking [{0}] records who, what, and when")
	@ValueSource(strings = {"Entire lesson", "Title", "Category", "Situation", "Lesson"})
	void lockRecordsOneEntry(String target) throws Exception {
		login("carol");
		LessonResult result = target.equals("Entire lesson")
				? db.lockLesson(aliceId, true) : db.lockField(aliceId, target, true);
		assertEquals(LessonResult.SUCCESS, result, "carol locks " + target);

		// The column is read through the oracle, not through the class under test
		String column = switch (target) {
			case "Entire lesson" -> "lessonLocked";
			case "Title" -> "titleLocked";
			case "Category" -> "categoryLocked";
			case "Situation" -> "situationLocked";
			default -> "lessonTextLocked";
		};
		assertEquals(1, count("SELECT COUNT(*) FROM lessonDB WHERE id = ? AND " + column, aliceId),
				"The lock is stored");

		List<LockEvent> history = db.getLockHistory(aliceId);
		assertEquals(1, history.size(), "Exactly one history entry");
		LockEvent entry = history.get(0);
		assertAll(
			() -> assertEquals(target, entry.target(), "What was locked"),
			() -> assertTrue(entry.locked(), "Recorded as a lock"),
			() -> assertEquals("carol", entry.actor(), "Who locked it"),
			() -> assertNotNull(entry.changedAt(), "When it was locked"));
	}


	/**********
	 * <p> Test LH-02 (TR-12, positive): a lock followed by an unlock records two entries, in
	 * order.</p>
	 *
	 * <p> How: carol locks Title and then unlocks it, the core of the regrade scenario in the
	 * Initial ConOps.</p>
	 *
	 * <p> Expected: two entries, oldest first: "carol locked Title" then "carol unlocked
	 * Title", the second no earlier than the first.</p>
	 */
	@Test
	@DisplayName("LH-02 (TR-12) Lock then unlock records two entries in order")
	void lockThenUnlockRecordsBothInOrder() {
		login("carol");
		assertEquals(LessonResult.SUCCESS, db.lockField(aliceId, "Title", true), "Lock");
		assertEquals(LessonResult.SUCCESS, db.lockField(aliceId, "Title", false), "Unlock");

		List<LockEvent> history = db.getLockHistory(aliceId);
		assertEquals(2, history.size(), "Two history entries");
		assertAll(
			() -> assertEquals("carol locked Title", history.get(0).describe(), "First entry"),
			() -> assertEquals("carol unlocked Title", history.get(1).describe(), "Second entry"),
			() -> assertFalse(history.get(1).changedAt().isBefore(history.get(0).changedAt()),
					"The unlock is not recorded as happening before the lock"));
	}


	/**********
	 * <p> Test LH-03 (TR-10 and TR-12, negative): anyone who is not a Curator is refused, and
	 * nothing is recorded.</p>
	 *
	 * <p> How: runs once each for alice (Contributor), vera (Viewer), dave (Admin), and no
	 * session.  Each tries to lock the whole lesson, lock a field, and unlock a field.  Admin is
	 * included because the Initial ConOps gives locking only to Curators, unlike TP2.</p>
	 *
	 * <p> Expected: UNAUTHORIZED every time; no lock is stored and the history table is
	 * empty.</p>
	 *
	 * @param who the user to sign in as, or "no session"
	 * @throws Exception if the oracle cannot be read
	 */
	@ParameterizedTest(name = "LH-03 (TR-10, TR-12) {0} is refused and nothing is recorded")
	@ValueSource(strings = {"alice", "vera", "dave", "no session"})
	void nonCuratorsAreRefused(String who) throws Exception {
		// "no session" is tested by simply not signing in, which is how the fixture starts
		if (!who.equals("no session")) login(who);
		// Both a lock and an unlock are tried: if only locking were guarded, a non-Curator
		// could still undo a Curator's lock and reopen graded content
		assertAll(
			() -> assertEquals(LessonResult.UNAUTHORIZED, db.lockLesson(aliceId, true), "Lock lesson"),
			() -> assertEquals(LessonResult.UNAUTHORIZED, db.lockField(aliceId, "Title", true),
					"Lock field"),
			() -> assertEquals(LessonResult.UNAUTHORIZED, db.lockField(aliceId, "Title", false),
					"Unlock field"),
			() -> assertTrue(noLocksOrFlags(aliceId), "No lock was stored"),
			() -> assertEquals(0, count("SELECT COUNT(*) FROM lessonLockHistoryDB"),
					"Nothing was recorded"));
	}


	/**********
	 * <p> Test LH-04 (TR-3 and TR-12, negative): a field name that is not one of the four is
	 * refused, and nothing is recorded.</p>
	 *
	 * <p> How: carol locks fields named with a real column name, wrong case, a non-field, an
	 * empty string, and null.  It also tries "Entire lesson", which is a valid lock target but
	 * not a field name, so it must go through lockLesson instead.</p>
	 *
	 * <p> Expected: INVALID_INPUT; no lock stored; history empty.</p>
	 *
	 * @param field the field name to try
	 * @throws Exception if the oracle cannot be read
	 */
	@ParameterizedTest(name = "LH-04 (TR-3, TR-12) field name [{0}] is refused")
	@NullAndEmptySource
	@ValueSource(strings = {"Owner", "title", "TITLE", "lessonLocked", "Entire lesson"})
	void invalidFieldsAreRefused(String field) throws Exception {
		login("carol");
		assertEquals(LessonResult.INVALID_INPUT, db.lockField(aliceId, field, true), "Lock " + field);
		assertAll(
			() -> assertTrue(noLocksOrFlags(aliceId), "No lock was stored"),
			() -> assertEquals(0, count("SELECT COUNT(*) FROM lessonLockHistoryDB"),
					"Nothing was recorded"));
	}


	/**********
	 * <p> Test LH-05 (TR-13 and TR-12, boundary): lesson IDs just outside the valid range are
	 * refused without a record, and the last valid ID works.</p>
	 *
	 * <p> How: carol locks the whole lesson at IDs 0, -1, the last ID plus one, and the last
	 * ID.</p>
	 *
	 * <p> Expected: NOT_FOUND and no record for the first three; SUCCESS and one record for the
	 * last ID.</p>
	 *
	 * @param target which ID to try
	 * @param exists whether that ID belongs to a stored lesson
	 * @throws Exception if the oracle cannot be read
	 */
	@ParameterizedTest(name = "LH-05 (TR-13, TR-12) lesson ID {0}: exists = {1}")
	@CsvSource({"0, false", "-1, false", "last ID + 1, false", "last ID, true"})
	void lessonIdBoundaries(String target, boolean exists) throws Exception {
		int id = switch (target) {
			case "0" -> 0;
			case "-1" -> -1;
			case "last ID + 1" -> lastLessonId() + 1;
			default -> lastLessonId();
		};
		login("carol");
		assertEquals(exists ? LessonResult.SUCCESS : LessonResult.NOT_FOUND, db.lockLesson(id, true),
				"Lock lesson ID " + id);
		assertEquals(exists ? 1 : 0, count("SELECT COUNT(*) FROM lessonLockHistoryDB"),
				"Records only for a lesson that exists");
	}


	/**********
	 * <p> Test LH-06 (TR-13, boundary): repeating a lock or unlock that is already in place is
	 * harmless and adds no history entry.</p>
	 *
	 * <p> How: carol locks Title twice in a row, then unlocks it twice in a row.</p>
	 *
	 * <p> Expected: SUCCESS all four times, but only two entries: one lock and one unlock.</p>
	 */
	@Test
	@DisplayName("LH-06 (TR-13) Repeated lock and unlock record only the real changes")
	void repeatsRecordNothingNew() {
		login("carol");
		// A Curator who double-clicks Lock must not get an error, but the history must still
		// show one lock, not two, or it would describe changes that never happened
		assertAll(
			() -> assertEquals(LessonResult.SUCCESS, db.lockField(aliceId, "Title", true), "Lock 1"),
			() -> assertEquals(LessonResult.SUCCESS, db.lockField(aliceId, "Title", true), "Lock 2"),
			() -> assertEquals(LessonResult.SUCCESS, db.lockField(aliceId, "Title", false), "Unlock 1"),
			() -> assertEquals(LessonResult.SUCCESS, db.lockField(aliceId, "Title", false), "Unlock 2"));
		List<LockEvent> history = db.getLockHistory(aliceId);
		assertEquals(2, history.size(), "Only the two real changes are recorded");
		assertAll(
			() -> assertTrue(history.get(0).locked(), "First is the lock"),
			() -> assertFalse(history.get(1).locked(), "Second is the unlock"));
	}


	/**********
	 * <p> Test LH-07 (TR-11, negative then positive): removing the Curator role stops the next
	 * lock, and restoring it allows locking again.</p>
	 *
	 * <p> How: carol signs in; her Curator role is removed while her session stays open; she
	 * locks.  The role is restored and she locks again.</p>
	 *
	 * <p> Expected: UNAUTHORIZED with no record, then SUCCESS with one record.</p>
	 *
	 * @throws Exception if the oracle cannot be read
	 */
	@Test
	@DisplayName("LH-07 (TR-11) Removing the Curator role stops the very next lock")
	void roleIsCheckedEveryTime() throws Exception {
		login("carol");
		assertTrue(db.updateUserRole("carol", "Curator", "false"), "Remove the role");
		assertEquals(LessonResult.UNAUTHORIZED, db.lockLesson(aliceId, true), "Lock without the role");
		assertEquals(0, count("SELECT COUNT(*) FROM lessonLockHistoryDB"), "Nothing recorded");

		assertTrue(db.updateUserRole("carol", "Curator", "true"), "Restore the role");
		assertEquals(LessonResult.SUCCESS, db.lockLesson(aliceId, true), "Lock with the role");
		assertEquals(1, count("SELECT COUNT(*) FROM lessonLockHistoryDB"), "One entry recorded");
	}


	/**********
	 * <p> Test LH-08 (TR-12, failure): if the history entry cannot be saved, the lock is not
	 * saved either.</p>
	 *
	 * <p> How: the oracle drops the history table, simulating a storage failure.  carol then
	 * locks Title.  A lock without its record would be an unexplained change to graded content,
	 * which is exactly what the history exists to prevent.</p>
	 *
	 * <p> Expected: DATABASE_ERROR, and the oracle shows Title is still unlocked.  Reading the
	 * history then fails with an error rather than returning an empty list, because an empty
	 * list would wrongly say that no one ever changed the lesson.</p>
	 *
	 * @throws Exception if the oracle cannot change or read the database
	 */
	@Test
	@DisplayName("LH-08 (TR-12) If the record cannot be saved, the lock is not saved either")
	void lockAndRecordSaveTogether() throws Exception {
		// Dropping the table through the oracle is the simplest reliable way to make the
		// record's INSERT fail after the lock's UPDATE has already run inside the transaction
		try (Statement s = oracle.createStatement()) {
			s.execute("DROP TABLE lessonLockHistoryDB");
		}
		login("carol");
		assertEquals(LessonResult.DATABASE_ERROR, db.lockField(aliceId, "Title", true),
				"The lock fails when its record cannot be saved");
		assertEquals(0, count("SELECT COUNT(*) FROM lessonDB WHERE id = ? AND titleLocked", aliceId),
				"Title must still be unlocked");
		assertThrows(IllegalStateException.class, () -> db.getLockHistory(aliceId),
				"A history that cannot be read is an error, not an empty list");
	}


	/**********
	 * <p> Test LH-09 (TR-12, negative): only a Curator can read the lock history.</p>
	 *
	 * <p> How: after carol locks the lesson, alice (its owner) and vera (a Viewer) each ask for
	 * its history.</p>
	 *
	 * <p> Expected: SecurityException for both, while carol can read the one entry.</p>
	 */
	@Test
	@DisplayName("LH-09 (TR-12) Only a Curator can read the lock history")
	void onlyCuratorsReadHistory() {
		login("carol");
		db.lockLesson(aliceId, true);
		assertEquals(1, db.getLockHistory(aliceId).size(), "carol reads the history");
		login("alice");
		assertThrows(SecurityException.class, () -> db.getLockHistory(aliceId), "alice is refused");
		login("vera");
		assertThrows(SecurityException.class, () -> db.getLockHistory(aliceId), "vera is refused");
	}


	/**********
	 * <p> Test LH-10 (TR-12, positive): the history survives the lesson being deleted.</p>
	 *
	 * <p> How: carol locks and then unlocks the lesson; alice deletes it; carol reads the
	 * history for the deleted lesson's ID.</p>
	 *
	 * <p> Expected: both entries are still there.  A record of who changed graded content must
	 * outlive the content, or deleting a lesson would also erase the evidence.</p>
	 */
	@Test
	@DisplayName("LH-10 (TR-12) The history survives the lesson being deleted")
	void historySurvivesDeletion() {
		login("carol");
		db.lockLesson(aliceId, true);
		// The lesson must be unlocked first, because the TP2 code refuses to delete a locked
		// lesson; this is the real sequence a regrade followed by a deletion would take
		db.lockLesson(aliceId, false);
		login("alice");
		assertEquals(LessonResult.SUCCESS, db.deleteLesson(aliceId, "alice", true), "alice deletes");
		login("carol");
		assertEquals(2, db.getLockHistory(aliceId).size(), "Both entries remain");
	}


	/**********
	 * <p> Test LH-11 (TR-4, integration): a lock set through the new path is enforced by the
	 * existing TP2 code.</p>
	 *
	 * <p> How: carol locks Title through lockField.  alice then edits the Title, and separately
	 * edits only the Situation.</p>
	 *
	 * <p> Expected: the Title edit returns LOCKED; the Situation edit returns SUCCESS.  This
	 * shows the prototype uses the same lock columns TP2 already checks, so it fits the existing
	 * system without changing it.</p>
	 */
	@Test
	@DisplayName("LH-11 (TR-4) Locks set by the prototype are enforced by the TP2 code")
	void prototypeLocksAreEnforced() {
		login("carol");
		assertEquals(LessonResult.SUCCESS, db.lockField(aliceId, "Title", true), "Lock Title");
		login("alice");
		// Two separate copies, so each save starts from the stored lesson and changes only the
		// one field the case is about
		LessonsLearned titleChange = db.getLesson(aliceId);
		titleChange.setTitle("Alice changes a locked title");
		LessonsLearned situationChange = db.getLesson(aliceId);
		situationChange.setSituation("Alice clarifies the situation after the Title was locked.");
		assertAll(
			() -> assertEquals(LessonResult.LOCKED, db.updateLesson(titleChange, "alice"),
					"Editing the locked Title"),
			() -> assertEquals(LessonResult.SUCCESS, db.updateLesson(situationChange, "alice"),
					"Editing the unlocked Situation"));
	}
}
