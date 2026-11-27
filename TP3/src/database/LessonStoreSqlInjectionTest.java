package database;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/*******
 * <p> Title: LessonStoreSqlInjectionTest Class. </p>
 *
 * <p> Description: JUnit 5 tests JT-09 to JT-14 from TP2 Test Designs.pdf, covering SQL
 * Injection (CWE-89, OWASP A05) in the LessonStore class.  They check that every user-typed
 * value is stored and returned exactly as typed and never runs as SQL (R5), and that only the
 * four allowed field names can reach the one SQL statement LessonStore builds by joining
 * strings (R6).</p>
 *
 * <p> The hostile values are classic injection payloads: ones that try to end the statement
 * and drop a table, ones that try to make a condition always true, and ones that try to
 * comment out the rest of the statement.  The boundary tests (JT-10 to JT-12) put these
 * payloads in each field at exactly its maximum length and at one character past it.  A
 * payload at the maximum proves the value is handled safely when the field is full; one past
 * the maximum proves the limit is enforced before any SQL runs.</p>
 *
 * <p> The oracle connection is the real proof in these tests: if a payload had run as SQL, a
 * table would be missing or rows would have changed, which the oracle checks directly.</p>
 *
 * <p> How to read the results: each test, and each boundary value of a parameterized test,
 * appears in the JUnit view under its own display name.  Green means the payload was stored
 * as plain text and every table is intact.</p>
 *
 * <p> Copyright: Joshua Luther © 2026 </p>
 *
 * @author Joshua Luther
 *
 * @version 1.00	2026-11-13	Initial version for HW3 Task 2.4
 *
 */
@DisplayName("SQL Injection (CWE-89, A05): JT-09 to JT-14")
class LessonStoreSqlInjectionTest extends LessonStoreTestFixture {

	/** Tries to close the INSERT and drop the lesson table. */
	private static final String DROP_LESSONS = "Bob'); DROP TABLE lessonDB;--";

	/** Tries to end the statement and delete every lesson. */
	private static final String DELETE_LESSONS = "'; DELETE FROM lessonDB;-- ";

	/** Tries to make a WHERE condition always true. */
	private static final String ALWAYS_TRUE = "' OR '1'='1";

	/** Tries to close an experience INSERT and drop the experience table. */
	private static final String DROP_EXPERIENCES = "x'); DROP TABLE lessonExperienceDB;-- ";

	/** Tries to close the effort INSERT and drop the effort table. */
	private static final String DROP_EFFORTS = "x'); DROP TABLE lessonEffortDB;--";

	/** Tries to close the curator MERGE and drop the curator table. */
	private static final String DROP_CURATOR = "'); DROP TABLE lessonCuratorDB;-- ";


	/**
	 * Default constructor; JUnit creates a new instance for every test.
	 */
	LessonStoreSqlInjectionTest() {
	}


	/**********
	 * <p> Test JT-09 (R5, hostile input): injection payloads in every lesson text field are
	 * stored as plain text.</p>
	 *
	 * <p> How: alice adds a lesson whose title tries to drop the lesson table and whose
	 * situation and lesson text try to delete every row and to make a condition always true.
	 * Each is padded to a valid length, so the lesson passes validation and really reaches
	 * the SQL.</p>
	 *
	 * <p> Expected: SUCCESS; each value reads back character for character; the oracle shows the
	 * lesson table still exists, has exactly one more row, and bob's lessons are untouched.</p>
	 *
	 * @throws Exception if the oracle cannot be read
	 */
	@Test
	@DisplayName("JT-09 (R5) Injection payloads in title, situation, and lesson text are stored as text")
	void lessonFieldsStoreInjectionAsText() throws Exception {
		login("alice");
		long before = count("SELECT COUNT(*) FROM lessonDB");
		String situation = "We typed " + ALWAYS_TRUE + " into the search box to see what happens.";
		String lessonText = DELETE_LESSONS.trim() + " was typed on purpose and must stay text.";
		LessonsLearned hostile = new LessonsLearned("alice", DROP_LESSONS, "Testing", situation, lessonText);

		assertEquals(LessonResult.SUCCESS, db.addLesson(hostile), "The hostile lesson is valid input");
		LessonsLearned stored = db.getLesson(hostile.getLessonId());
		assertNotNull(stored, "The hostile lesson can be read back");
		assertAll(
			() -> assertEquals(DROP_LESSONS, stored.getTitle(), "Title stored exactly"),
			() -> assertEquals(situation, stored.getSituation(), "Situation stored exactly"),
			() -> assertEquals(lessonText, stored.getLessonText(), "Lesson text stored exactly"),
			() -> assertTrue(tableExists("lessonDB"), "lessonDB must still exist"),
			() -> assertEquals(before + 1, count("SELECT COUNT(*) FROM lessonDB"),
					"Exactly one row was added and none deleted"),
			() -> assertEquals(2, count("SELECT COUNT(*) FROM lessonDB WHERE owner = 'bob'"),
					"Bob's two lessons are untouched"));
	}


	/**********
	 * <p> Test JT-10 (R5, boundary): injection payloads at the exact length limits of the title
	 * and lesson text.</p>
	 *
	 * <p> How: builds a payload of exactly the given length from repeated injection text and
	 * puts it in one field of an otherwise valid lesson.  It runs four times: lesson text at
	 * 2,000 and 2,001 characters, and title at 100 and 101.</p>
	 *
	 * <p> Expected: at the limit, SUCCESS and the full payload is stored unchanged.  One past
	 * the limit, INVALID_INPUT (a validation refusal, not an SQL error) and no row added.  The
	 * lesson table exists either way.</p>
	 *
	 * @param field which field carries the payload
	 * @param length the exact payload length
	 * @param accepted whether this length is within the limit
	 * @throws Exception if the oracle cannot be read
	 */
	@ParameterizedTest(name = "JT-10 (R5) {0} payload of {1} characters, accepted = {2}")
	@CsvSource({"Lesson text, 2000, true", "Lesson text, 2001, false",
				"Title, 100, true", "Title, 101, false"})
	void lessonPayloadAtLengthLimits(String field, int length, boolean accepted) throws Exception {
		login("alice");
		long before = count("SELECT COUNT(*) FROM lessonDB");
		boolean isTitle = field.equals("Title");
		String value = payload(isTitle ? DROP_LESSONS : DELETE_LESSONS, length);
		LessonsLearned l = new LessonsLearned("alice",
				isTitle ? value : "Boundary payload lesson", "Testing", SITUATION,
				isTitle ? LESSON_TEXT : value);

		LessonResult result = db.addLesson(l);
		if (accepted) {
			assertEquals(LessonResult.SUCCESS, result, field + " at its limit is accepted");
			String column = isTitle ? "title" : "lessonText";
			assertEquals(value, text("SELECT " + column + " FROM lessonDB WHERE id = ?",
					l.getLessonId()), field + " stored exactly, all " + length + " characters");
		} else {
			assertEquals(LessonResult.INVALID_INPUT, result, field + " past its limit is refused");
			assertEquals(before, count("SELECT COUNT(*) FROM lessonDB"), "No row was added");
		}
		assertTrue(tableExists("lessonDB"), "lessonDB must still exist");
	}


	/**********
	 * <p> Test JT-11 (R5, boundary): injection payloads in experience text and member names.</p>
	 *
	 * <p> How: alice adds an experience whose what and how are 2,000-character payloads that try
	 * to drop the experience table, and whose member name is a payload that tries to drop the
	 * effort table.  It runs twice: member name at exactly 100 characters, and at 101.</p>
	 *
	 * <p> Expected: at 100, the experience is saved and every value reads back exactly.  At 101,
	 * IllegalArgumentException and no experience saved.  Both experience tables exist either
	 * way.</p>
	 *
	 * @param memberLength the exact member-name length
	 * @param accepted whether this length is within the 100-character limit
	 * @throws Exception if the oracle cannot be read or a valid save fails
	 */
	@ParameterizedTest(name = "JT-11 (R5) experience payloads with a {0}-character member name, accepted = {1}")
	@CsvSource({"100, true", "101, false"})
	void experiencePayloadsAtLengthLimits(int memberLength, boolean accepted) throws Exception {
		login("alice");
		String what = payload(DROP_EXPERIENCES, 2000);
		String how = payload(DROP_EXPERIENCES, 2000);
		String member = payload(DROP_EFFORTS, memberLength);
		LessonExperience hostile = new LessonExperience(aliceId, what, how, new BigDecimal("2"),
				List.of(new LessonExperience.Effort(member, new BigDecimal("1.5"))));

		if (accepted) {
			long id = db.addExperience(aliceId, hostile);
			LessonExperience stored = db.getExperiences(aliceId).stream()
					.filter(e -> e.id() == id).findFirst().orElseThrow();
			assertAll(
				() -> assertEquals(what, stored.what(), "What stored exactly"),
				() -> assertEquals(how, stored.how(), "How stored exactly"),
				() -> assertEquals(member, stored.efforts().get(0).member(), "Member name stored exactly"));
		} else {
			assertThrows(IllegalArgumentException.class, () -> db.addExperience(aliceId, hostile),
					"A 101-character member name is refused");
			assertEquals(0, count("SELECT COUNT(*) FROM lessonExperienceDB"), "No experience saved");
		}
		assertAll(
			() -> assertTrue(tableExists("lessonExperienceDB"), "lessonExperienceDB must still exist"),
			() -> assertTrue(tableExists("lessonEffortDB"), "lessonEffortDB must still exist"));
	}


	/**********
	 * <p> Test JT-12 (R5, boundary): injection payloads at the length limits of curator notes
	 * and search terms.</p>
	 *
	 * <p> How: carol (Curator) saves curator data for alice's lesson with one field set to a
	 * payload of the given length and the other field short and valid.  It runs four times:
	 * notes at 8,000 and 8,001 characters, and search terms at 2,000 and 2,001.</p>
	 *
	 * <p> Expected: at the limit, both values are stored exactly (checked through the oracle,
	 * since there is no method that returns search terms).  One past the limit,
	 * IllegalArgumentException and no curator row created.  The curator table exists either
	 * way.</p>
	 *
	 * @param field which field carries the payload
	 * @param length the exact payload length
	 * @param accepted whether this length is within the limit
	 * @throws Exception if the oracle cannot be read or a valid save fails
	 */
	@ParameterizedTest(name = "JT-12 (R5) curator {0} payload of {1} characters, accepted = {2}")
	@CsvSource({"notes, 8000, true", "notes, 8001, false",
				"search terms, 2000, true", "search terms, 2001, false"})
	void curatorPayloadAtLengthLimits(String field, int length, boolean accepted) throws Exception {
		login("carol");
		boolean isNotes = field.equals("notes");
		String notes = isNotes ? payload(DROP_CURATOR, length) : "Short valid note";
		String terms = isNotes ? "merge, conflicts" : payload(DROP_CURATOR, length);

		if (accepted) {
			db.setCuratorData(aliceId, notes, terms);
			assertAll(
				() -> assertEquals(notes, text("SELECT notes FROM lessonCuratorDB WHERE lessonId = ?",
						aliceId), "Notes stored exactly"),
				() -> assertEquals(terms, text("SELECT searchTerms FROM lessonCuratorDB WHERE lessonId = ?",
						aliceId), "Search terms stored exactly"));
		} else {
			assertThrows(IllegalArgumentException.class, () -> db.setCuratorData(aliceId, notes, terms),
					"Curator " + field + " past the limit is refused");
			assertEquals(0, count("SELECT COUNT(*) FROM lessonCuratorDB"), "No curator row created");
		}
		assertTrue(tableExists("lessonCuratorDB"), "lessonCuratorDB must still exist");
	}


	/**********
	 * <p> Test JT-12, missing values (R5, negative): null curator notes or search terms are
	 * refused before any SQL runs.</p>
	 *
	 * <p> How: carol saves curator data with null notes, then with null search terms.</p>
	 *
	 * <p> Expected: IllegalArgumentException both times, and no curator row created.</p>
	 *
	 * @throws Exception if the oracle cannot be read
	 */
	@Test
	@DisplayName("JT-12 (R5) Null curator notes or search terms are refused")
	void curatorNullsAreRefused() throws Exception {
		login("carol");
		assertAll(
			() -> assertThrows(IllegalArgumentException.class,
					() -> db.setCuratorData(aliceId, null, "terms"), "Null notes"),
			() -> assertThrows(IllegalArgumentException.class,
					() -> db.setCuratorData(aliceId, "note", null), "Null search terms"),
			() -> assertEquals(0, count("SELECT COUNT(*) FROM lessonCuratorDB"), "No row created"));
	}


	/**********
	 * <p> Test JT-13 (R6, hostile input): field names that are not on the allowed list never
	 * reach the SQL that LessonStore builds by joining strings.</p>
	 *
	 * <p> How: LessonStore's flag() method inserts a column name into its SQL text, so it is the
	 * one place where a name, rather than a value, could carry an injection.  carol calls
	 * setFieldLock with names that try to set extra columns or drop the table, with a real
	 * column name, with the right word in the wrong case, and with null and empty names.</p>
	 *
	 * <p> Expected: INVALID_INPUT every time; the oracle shows no lock or flag was set on alice's
	 * lesson and the lesson table still exists.</p>
	 *
	 * @param fieldName the field name to try
	 * @throws Exception if the oracle cannot be read
	 */
	@ParameterizedTest(name = "JT-13 (R6) field name [{0}] is refused before any SQL")
	@NullAndEmptySource
	@ValueSource(strings = {"titleLocked=TRUE, lessonLocked", "Title; DROP TABLE lessonDB",
			"title", "TITLE", "lessonLocked", "Lesson Text"})
	void unlistedFieldNamesAreRefused(String fieldName) throws Exception {
		login("carol");
		assertEquals(LessonResult.INVALID_INPUT, db.setFieldLock(aliceId, fieldName, true),
				"Only Title, Category, Situation, and Lesson may be locked");
		assertAll(
			() -> assertTrue(noLocksOrFlags(aliceId), "No lock or flag may have been set"),
			() -> assertTrue(tableExists("lessonDB"), "lessonDB must still exist"));
	}


	/**********
	 * <p> Test JT-13, missing lesson (R6): a lock on a lesson ID that does not exist reports
	 * NOT_FOUND.</p>
	 *
	 * <p> How: carol locks the ID one past the last stored lesson.  This covers the branch of
	 * flag() where its UPDATE changes no rows.</p>
	 *
	 * <p> Expected: NOT_FOUND.</p>
	 *
	 * @throws Exception if the oracle cannot be read
	 */
	@Test
	@DisplayName("JT-13 (R6) Locking a lesson ID that does not exist reports NOT_FOUND")
	void lockOnMissingLesson() throws Exception {
		login("carol");
		assertEquals(LessonResult.NOT_FOUND, db.setLessonLock(lastLessonId() + 1, true),
				"Locking a missing lesson");
	}


	/**********
	 * <p> Test JT-14 (R5 and R4, hostile input): an owner name containing an injection payload
	 * cannot widen alice's list to every lesson.</p>
	 *
	 * <p> How: alice asks for the lessons of owners named with always-true payloads.</p>
	 *
	 * <p> Expected: an empty list each time, never the three fixture lessons.</p>
	 */
	@Test
	@DisplayName("JT-14 (R5, R4) An injected owner name cannot list every lesson")
	void injectedOwnerNameListsNothing() {
		login("alice");
		assertAll(
			() -> assertTrue(db.getLessonsByOwner("alice" + ALWAYS_TRUE).isEmpty(),
					"Owner: alice' OR '1'='1"),
			() -> assertTrue(db.getLessonsByOwner("' OR 1=1 --").isEmpty(), "Owner: ' OR 1=1 --"));
	}
}
