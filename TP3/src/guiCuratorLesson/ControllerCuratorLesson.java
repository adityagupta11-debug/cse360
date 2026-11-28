package guiCuratorLesson;

import java.util.LinkedHashMap;
import java.util.Map;
import database.Database;
import entityClasses.LessonsLearned;
import javafx.scene.paint.Color;

/*******
 * <p> Title: ControllerCuratorLesson Class. </p>
 *
 * <p> Description: The Controller for the Curator Lesson page.  It connects the page's
 * widgets to ModelCuratorLesson: it fills the page from the stored lesson, reads the Locks
 * check boxes when the curator saves, and shows the result.  Like the Foundations Controllers,
 * it is a collection of static methods called by the View and is never instantiated.</p>
 *
 * <p> How it is tested: the Curator lock screen tests in Manual Tests.pdf, because these
 * methods only move values between widgets and the Model; the Model's logic is tested by
 * CuratorModelTest.</p>
 *
 * <p> Copyright: Joshua Luther © 2026 </p>
 *
 * @author Joshua Luther
 *
 * @version 1.00	2026-11-27	Initial version for TP3
 *
 */
public class ControllerCuratorLesson {

	// The application's shared Database
	private static Database theDatabase = applicationMain.FoundationsMain.database;

	// The lock state as it was when the page was last loaded.  Save locks is enabled only while
	// the check boxes differ from it, so the curator cannot "save" nothing.
	private static Map<String, Boolean> loadedLocks = new LinkedHashMap<>();


	/**
	 * Default constructor is not used.
	 */
	public ControllerCuratorLesson() {
	}


	/**********
	 * <p> Method: boolean refreshPage() </p>
	 *
	 * <p> Description: Reloads the lesson and fills in the title, details, content, check
	 * boxes, and history.  If the lesson no longer exists, it shows the Curator Home page with
	 * a message instead.</p>
	 *
	 * @return true if the lesson was loaded; false if the Home page was shown instead
	 */
	protected static boolean refreshPage() {
		LessonsLearned lesson = ModelCuratorLesson.loadLesson(theDatabase, ViewCuratorLesson.theLessonId);
		if (lesson == null) {
			guiCurator.ViewCuratorHome.displayCuratorHome(ViewCuratorLesson.theStage,
					ViewCuratorLesson.theUser, ModelCuratorLesson.NOT_FOUND_MESSAGE, true);
			return false;
		}

		ViewCuratorLesson.label_PageTitle.setText(lesson.getTitle());
		ViewCuratorLesson.label_Details.setText("Added by " + lesson.getOwner() + "  ·  "
				+ lesson.getCategory() + (lesson.isCuratorEdited() ? "  ·  Edited by curator" : ""));
		ViewCuratorLesson.text_Situation.setText(lesson.getSituation());
		ViewCuratorLesson.text_LessonText.setText(lesson.getLessonText());

		// Set the check boxes from the stored state, then remember that state, so the listeners
		// these changes trigger compare against the new state and leave Save locks disabled
		loadedLocks = ModelCuratorLesson.currentLocks(lesson);
		ViewCuratorLesson.check_EntireLesson.setSelected(loadedLocks.get(ModelCuratorLesson.ENTIRE_LESSON));
		ViewCuratorLesson.check_Title.setSelected(loadedLocks.get("Title"));
		ViewCuratorLesson.check_Category.setSelected(loadedLocks.get("Category"));
		ViewCuratorLesson.check_Situation.setSelected(loadedLocks.get("Situation"));
		ViewCuratorLesson.check_Lesson.setSelected(loadedLocks.get("Lesson"));
		updateSaveButton();

		ViewCuratorLesson.listView_History.getItems().setAll(
				ModelCuratorLesson.historyLines(theDatabase, ViewCuratorLesson.theLessonId));
		return true;
	}


	/**********
	 * <p> Method: void updateSaveButton() </p>
	 *
	 * <p> Description: Enables Save locks only when at least one check box differs from the
	 * stored lock state.  Called whenever a check box changes.</p>
	 */
	protected static void updateSaveButton() {
		ViewCuratorLesson.button_SaveLocks.setDisable(wantedLocks().equals(loadedLocks));
	}


	/**********
	 * <p> Method: void performSaveLocks() </p>
	 *
	 * <p> Description: Saves the lock changes, reloads the page so it shows exactly what was
	 * stored, and then shows the result: "Locks saved." in green, or the reason in red.</p>
	 */
	protected static void performSaveLocks() {
		ModelCuratorLesson.LockChangeResult result = ModelCuratorLesson.saveLocks(
				theDatabase, ViewCuratorLesson.theLessonId, wantedLocks());

		// Reload even after a failure: if one of several changes failed, the earlier ones were
		// still saved, and the check boxes must show the stored state, not the curator's choice
		if (!refreshPage()) return;		// The lesson was deleted; the Home page now says so
		ViewCuratorLesson.label_Message.setTextFill(Color.web(result.succeeded()
				? ViewCuratorLesson.COLOR_SUCCESS : ViewCuratorLesson.COLOR_ERROR));
		ViewCuratorLesson.label_Message.setText(result.message());
	}


	/**********
	 * <p> Method: void performBackToHome() </p>
	 *
	 * <p> Description: Returns to the Curator Home page.</p>
	 */
	protected static void performBackToHome() {
		guiCurator.ViewCuratorHome.displayCuratorHome(ViewCuratorLesson.theStage, ViewCuratorLesson.theUser);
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
		guiUserLogin.ViewUserLogin.displayUserLogin(ViewCuratorLesson.theStage);
	}


	/**********
	 * <p> Method: void performQuit() </p>
	 *
	 * <p> Description: Ends the application.</p>
	 */
	protected static void performQuit() {
		System.exit(0);
	}


	// The lock state the check boxes currently show, keyed like ModelCuratorLesson.currentLocks
	private static Map<String, Boolean> wantedLocks() {
		Map<String, Boolean> wanted = new LinkedHashMap<>();
		wanted.put(ModelCuratorLesson.ENTIRE_LESSON, ViewCuratorLesson.check_EntireLesson.isSelected());
		wanted.put("Title", ViewCuratorLesson.check_Title.isSelected());
		wanted.put("Category", ViewCuratorLesson.check_Category.isSelected());
		wanted.put("Situation", ViewCuratorLesson.check_Situation.isSelected());
		wanted.put("Lesson", ViewCuratorLesson.check_Lesson.isSelected());
		return wanted;
	}
}