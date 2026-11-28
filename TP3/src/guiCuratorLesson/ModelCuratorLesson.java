package guiCuratorLesson;

import database.Database;
import database.Database.LessonResult;
import entityClasses.LessonsLearned;
import entityClasses.LockEvent;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/*******
 * <p> Title: ModelCuratorLesson Class. </p>
 *
 * <p> Description: The Model for the Curator Lesson page.  It holds the logic behind the
 * page's Locks section, which covers the TP3 locking stories in Instructional Team User
 * Stories.pdf:</p>
 * <ul>
 * <li> A curator can lock an entire lesson, or only specific fields, after it has been
 *      assessed. </li>
 * <li> A curator can unlock a lesson or field so it can be corrected and assessed again, and
 *      repeating a lock or unlock changes nothing. </li>
 * <li> A curator can see who locked or unlocked each part of a lesson, and when. </li>
 * </ul>
 *
 * <p> The Model does no locking itself.  It works out which locks the curator actually changed
 * and passes each one to Database.lockLesson or Database.lockField, the Curator lock path from
 * the HW3 prototype (LessonLockManager), which checks the Curator role, saves the lock, and
 * records the history entry in one transaction.</p>
 *
 * <p> Unlike most Foundations Models, every method here takes the Database as a parameter
 * instead of reading the application's shared Database.  The page passes the real one; the
 * JUnit tests pass a private test database.  This is what lets the page's logic be tested
 * automatically without opening a window.</p>
 *
 * <p> How it is tested: CuratorModelTest (JUnit) tests every method in this class.  The
 * page's use of these methods is tested by the Curator lock screen tests in Manual Tests.pdf.</p>
 *
 * <p> Copyright: Joshua Luther © 2026 </p>
 *
 * @author Joshua Luther
 *
 * @version 1.00	2026-11-27	Initial version for TP3
 *
 */
public class ModelCuratorLesson {

	/** The lock target that means the whole lesson rather than one field. */
	public static final String ENTIRE_LESSON = "Entire lesson";

	/** The four fields that can be locked, in the order the page shows them. */
	public static final String[] FIELDS = {"Title", "Category", "Situation", "Lesson"};

	/** Message shown after locks were saved. */
	public static final String SAVED_MESSAGE = "Locks saved.";

	/** Message shown when Save locks is used without changing anything. */
	public static final String NO_CHANGES_MESSAGE = "No changes to save.";

	/** Message shown when someone who is not a Curator tries to change a lock. */
	public static final String NOT_CURATOR_MESSAGE = "Only a signed-in curator can change locks.";

	/** Message shown when the lesson was deleted after the page opened. */
	public static final String NOT_FOUND_MESSAGE = "This lesson no longer exists.";

	/** Message shown when a lock could not be saved because of a database error. */
	public static final String DATABASE_ERROR_MESSAGE = "Some locks could not be saved. "
			+ "The page was reloaded to show what was saved; please try again.";

	// The date format used in the history list, for example "Nov 27, 2026, 1:52 PM".  The
	// locale is fixed so month names and AM/PM read the same on every computer the team uses.
	private static final DateTimeFormatter WHEN =
			DateTimeFormatter.ofPattern("MMM d, yyyy, h:mm a", Locale.US);


	/**
	 * <p> Record: LockChangeResult </p>
	 *
	 * <p> Description: What happened when the curator saved the Locks section: the overall
	 * result, how many locks actually changed, and the message the page shows.</p>
	 *
	 * @param result SUCCESS if every change was saved, or the first failure
	 * @param changes how many locks were actually changed and recorded
	 * @param message the message for the page to show
	 */
	public record LockChangeResult(LessonResult result, int changes, String message) {

		/** @return true if every requested change was saved */
		public boolean succeeded() { return result == LessonResult.SUCCESS; }
	}


	/**
	 * Default constructor is not used; every method is static.
	 */
	public ModelCuratorLesson() {
	}


	/**********
	 * <p> Method: LessonsLearned loadLesson(Database database, int lessonId) </p>
	 *
	 * <p> Description: Reads one lesson, with its current lock state, for a curator.</p>
	 *
	 * <p> Tested by: CuratorModelTest.loadLessonFindsCurrentState and
	 * CuratorModelTest.loadLessonMissingReturnsNull.</p>
	 *
	 * @param database the application's Database, with a Curator signed in
	 * @param lessonId the lesson to read
	 * @return the lesson, or null if it does not exist or the caller may not read it
	 */
	public static LessonsLearned loadLesson(Database database, int lessonId) {
		// Database.getLesson only returns a lesson to its owner, so a curator reads the lesson
		// from the all-lessons list instead, which LessonStore gives in full to Curators
		try {
			return database.getAllLessons().findById(lessonId);
		} catch (IllegalStateException storageFailure) {
			return null;
		}
	}


	/**********
	 * <p> Method: {@code Map<String, Boolean> currentLocks(LessonsLearned lesson)} </p>
	 *
	 * <p> Description: The lesson's current lock state as a map from each lock target
	 * ("Entire lesson" and the four field names) to whether it is locked.  The page sets its
	 * check boxes from this map, and saveLocks compares the check boxes against it.</p>
	 *
	 * <p> Tested by: CuratorModelTest.loadLessonFindsCurrentState.</p>
	 *
	 * @param lesson the lesson to describe
	 * @return the lock state, in the order the page shows it
	 */
	public static Map<String, Boolean> currentLocks(LessonsLearned lesson) {
		// LinkedHashMap keeps the page order, so changes are saved (and recorded in the history)
		// in the same order the curator sees them on screen
		Map<String, Boolean> locks = new LinkedHashMap<>();
		locks.put(ENTIRE_LESSON, lesson.isLessonLocked());
		locks.put("Title", lesson.isTitleLocked());
		locks.put("Category", lesson.isCategoryLocked());
		locks.put("Situation", lesson.isSituationLocked());
		locks.put("Lesson", lesson.isLessonTextLocked());
		return locks;
	}


	/**********
	 * <p> Method: LockChangeResult saveLocks(Database database, int lessonId,
	 * {@code Map<String, Boolean>} wanted) </p>
	 *
	 * <p> Description: Saves the lock state the curator chose.  It reloads the lesson, compares
	 * each target with what is stored now, and calls the Curator lock path only for the targets
	 * that differ.  It stops at the first failure and reports it.</p>
	 *
	 * <p> Tested by: CuratorModelTest.saveLocksChangesOnlyWhatDiffers,
	 * CuratorModelTest.saveLocksWithNoChangesRecordsNothing,
	 * CuratorModelTest.saveLocksUnlocksForRegrade,
	 * CuratorModelTest.saveLocksRefusesNonCurator, and
	 * CuratorModelTest.saveLocksOnDeletedLesson.</p>
	 *
	 * @param database the application's Database, with a Curator signed in
	 * @param lessonId the lesson whose locks to save
	 * @param wanted the lock state the curator chose, keyed like currentLocks
	 * @return the result, the number of changes, and the message to show
	 */
	public static LockChangeResult saveLocks(Database database, int lessonId,
			Map<String, Boolean> wanted) {
		// Compare against a fresh read, not against what the page showed when it opened: another
		// curator may have changed a lock since, and re-sending a lock that is already in place
		// would be harmless but would make this method report a change that did not happen
		LessonsLearned stored = loadLesson(database, lessonId);
		if (stored == null) {
			// A non-Curator also gets null here, so tell the two cases apart before choosing the
			// message.  Reading the history is the check because it is read-only: trying a lock
			// instead would actually change the lesson if it existed.
			try {
				database.getLockHistory(lessonId);
			} catch (SecurityException notCurator) {
				return new LockChangeResult(LessonResult.UNAUTHORIZED, 0, NOT_CURATOR_MESSAGE);
			} catch (IllegalStateException storageFailure) {
				return new LockChangeResult(LessonResult.DATABASE_ERROR, 0, DATABASE_ERROR_MESSAGE);
			}
			return new LockChangeResult(LessonResult.NOT_FOUND, 0, NOT_FOUND_MESSAGE);
		}

		Map<String, Boolean> now = currentLocks(stored);
		int changes = 0;
		for (Map.Entry<String, Boolean> target : now.entrySet()) {
			Boolean choice = wanted.get(target.getKey());
			if (choice == null || choice.equals(target.getValue())) continue;	// Unchanged
			LessonResult result = target.getKey().equals(ENTIRE_LESSON)
					? database.lockLesson(lessonId, choice)
					: database.lockField(lessonId, target.getKey(), choice);
			if (result != LessonResult.SUCCESS) return new LockChangeResult(result, changes, messageFor(result));
			changes++;
		}
		return new LockChangeResult(LessonResult.SUCCESS, changes,
				changes == 0 ? NO_CHANGES_MESSAGE : SAVED_MESSAGE);
	}


	/**********
	 * <p> Method: {@code List<String> historyLines(Database database, int lessonId)} </p>
	 *
	 * <p> Description: The lesson's lock history as lines for the page's history list, newest
	 * first, for example "carol locked Title on Nov 27, 2026, 1:52 PM".</p>
	 *
	 * <p> Tested by: CuratorModelTest.saveLocksChangesOnlyWhatDiffers and
	 * CuratorModelTest.historyLinesRefusedForNonCurator.</p>
	 *
	 * @param database the application's Database, with a Curator signed in
	 * @param lessonId the lesson whose history to show
	 * @return the lines, newest first; empty if there is no history or it cannot be read
	 */
	public static List<String> historyLines(Database database, int lessonId) {
		List<String> lines = new ArrayList<>();
		try {
			for (LockEvent event : database.getLockHistory(lessonId))
				lines.add(0, describe(event));	// Newest first: what a curator checks first
		} catch (SecurityException | IllegalStateException refused) {
			// The page still opens for a user who cannot read the history; it shows an empty
			// list, and any attempt to change a lock then explains why it was refused
		}
		return lines;
	}


	/**********
	 * <p> Method: String describe(LockEvent event) </p>
	 *
	 * <p> Description: One history entry as a readable line.</p>
	 *
	 * <p> Tested by: CuratorModelTest.describeIncludesWhoWhatWhen.</p>
	 *
	 * @param event the history entry
	 * @return for example "carol locked Title on Nov 27, 2026, 1:52 PM"
	 */
	public static String describe(LockEvent event) {
		return event.describe() + " on " + event.changedAt().format(WHEN);
	}


	// The page's message for each way a lock change can be refused
	private static String messageFor(LessonResult result) {
		return switch (result) {
			case UNAUTHORIZED -> NOT_CURATOR_MESSAGE;
			case NOT_FOUND -> NOT_FOUND_MESSAGE;
			default -> DATABASE_ERROR_MESSAGE;
		};
	}
}