package guiCurator;

import database.Database;
import entityClasses.LessonsLearnedList;

/*******
 * <p> Title: ModelCuratorHome Class. </p>
 *
 * <p> Description: The Model for the Curator Home page.  It provides the list of every lesson
 * in the system that the page shows, so a curator can choose one to assess, lock, or refine.
 * </p>
 *
 * <p> Like ModelCuratorLesson, it takes the Database as a parameter instead of reading the
 * application's shared Database, so the JUnit tests can give it a private test database.</p>
 *
 * <p> How it is tested: CuratorModelTest.allLessonsForCurator and
 * CuratorModelTest.allLessonsWithoutSessionIsEmpty.</p>
 *
 * <p> Copyright: Lynn Robert Carter © 2025 </p>
 *
 * @author Lynn Robert Carter
 * @author Joshua Luther (J.L.) - the all-lessons list for TP3
 *
 * @version 1.00		2025-08-15 Initial version
 * @version 1.01		2025-09-13 Updated JavaDoc description
 * @version 2.00		2026-11-27 Provides the all-lessons list for the TP3 Curator Home page
 * 							(Joshua Luther)
 *
 */
public class ModelCuratorHome {

	/** Shown in the list when the system has no lessons yet. */
	public static final String NO_LESSONS_MESSAGE = "No lessons have been added yet.";


	/**
	 * Default constructor is not used; every method is static.
	 */
	public ModelCuratorHome() {
	}


	/**********
	 * <p> Method: LessonsLearnedList loadAllLessons(Database database) </p>
	 *
	 * <p> Description: Returns every lesson in the system, sorted by title, with each lesson's
	 * lock and curator-edited state, for a signed-in Curator.</p>
	 *
	 * <p> Tested by: CuratorModelTest.allLessonsForCurator and
	 * CuratorModelTest.allLessonsWithoutSessionIsEmpty.</p>
	 *
	 * @param database the application's Database, with a Curator signed in
	 * @return every lesson; empty if there are none, no one is signed in, or the lessons
	 * 		cannot be read
	 */
	public static LessonsLearnedList loadAllLessons(Database database) {
		// LessonStore decides who sees what: a Curator gets every lesson, a Contributor only
		// their own, and no session gets none.  This page relies on that rule rather than
		// filtering here, so the rule lives in one place.
		try {
			return database.getAllLessons();
		} catch (IllegalStateException storageFailure) {
			// The page shows an empty list instead of crashing; the curator can reopen it
			return new LessonsLearnedList();
		}
	}
}