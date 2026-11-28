package guiCurator;

import database.Database;
import entityClasses.LessonsLearned;
import entityClasses.LessonsLearnedList;

/*******
 * <p> Title: ControllerCuratorHome Class. </p>
 *
 * <p> Description: The Controller for the Curator Home page.  It loads the list of every
 * lesson through ModelCuratorHome and opens the selected lesson on the Curator Lesson page.
 * Like the Foundations Controllers, it is a collection of static methods called by the View
 * and is never instantiated.</p>
 *
 * <p> How it is tested: the Curator lock screen tests in Manual Tests.pdf, because these
 * methods only move values between widgets and the Model; the Model is tested by
 * CuratorModelTest.</p>
 *
 * <p> Copyright: Lynn Robert Carter © 2025 </p>
 *
 * @author Lynn Robert Carter
 * @author Joshua Luther (J.L.) - the all-lessons list and Open lesson for TP3
 *
 * @version 1.00		2025-08-17 Initial version
 * @version 1.01		2025-09-16 Update Javadoc documentation
 * @version 2.00		2026-11-27 Loads the all-lessons list and opens the Curator Lesson page
 * 							(Joshua Luther)
 *
 */
public class ControllerCuratorHome {

	// The application's shared Database
	private static Database theDatabase = applicationMain.FoundationsMain.database;


	/**
	 * Default constructor is not used.
	 */
	public ControllerCuratorHome() {
	}


	/**********
	 * <p> Method: void refreshList() </p>
	 *
	 * <p> Description: Reloads every lesson into the list and updates the count.</p>
	 */
	protected static void refreshList() {
		LessonsLearnedList all = ModelCuratorHome.loadAllLessons(theDatabase);
		ViewCuratorHome.listView_Lessons.getItems().setAll(all.getLessons());
		ViewCuratorHome.label_Count.setText(all.size() == 1 ? "1 lesson" : all.size() + " lessons");
	}


	/**********
	 * <p> Method: void performOpenLesson() </p>
	 *
	 * <p> Description: Opens the selected lesson on the Curator Lesson page.</p>
	 */
	protected static void performOpenLesson() {
		LessonsLearned selected = ViewCuratorHome.listView_Lessons.getSelectionModel().getSelectedItem();
		// Double-clicking empty space in the list also calls this, with nothing selected
		if (selected == null) return;
		// Only the ID is passed: the lesson page reads the lesson again, so it shows the current
		// locks even if another curator changed them after this list was loaded
		guiCuratorLesson.ViewCuratorLesson.displayCuratorLesson(ViewCuratorHome.theStage,
				ViewCuratorHome.theUser, selected.getLessonId());
	}


	/**********
	 * <p> Method: void performUpdate() </p>
	 *
	 * <p> Description: Goes to the Foundations account update page.</p>
	 */
	protected static void performUpdate() {
		guiUserUpdate.ViewUserUpdate.displayUserUpdate(ViewCuratorHome.theStage, ViewCuratorHome.theUser);
	}


	/**********
	 * <p> Method: void performLogout() </p>
	 *
	 * <p> Description: Ends the session and returns to the login page.</p>
	 */
	protected static void performLogout() {
		// Clearing the session here, as the other pages do, means nothing done on the login page
		// can still act with this curator's permissions
		theDatabase.clearAuthenticatedSession();
		guiUserLogin.ViewUserLogin.displayUserLogin(ViewCuratorHome.theStage);
	}


	/**********
	 * <p> Method: void performQuit() </p>
	 *
	 * <p> Description: Ends the application.</p>
	 */
	protected static void performQuit() {
		System.exit(0);
	}
}