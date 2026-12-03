package guiCuratorLesson;

import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import entityClasses.User;


/*******
 * <p> Title: ViewCuratorLesson Class. </p>
 *
 * <p> Description: The Java/FX-based Curator Lesson page, opened from the Curator Home page.
 * The left card shows the lesson's situation and lesson text, read-only.  The right card is
 * the Locks section, which covers the TP3 locking stories in Instructional Team User
 * Stories.pdf: a check box to lock the entire lesson, a check box for each of the four fields,
 * a Save locks button, and the lesson's lock history (who locked or unlocked what, and when).
 * </p>
 *
 * <p> This page is the shared place where a curator works on one lesson.  The team's other
 * Curator features (search terms, AI editing, statistics, and assessment) add their own
 * buttons to the row reserved for them in GUI Area 3, so every Curator feature starts from the
 * same lesson.</p>
 *
 * <p> The layout follows the team's User Experience document, using the same colors and
 * helper methods as the My Lessons page: a light background, a breadcrumb above a bold title,
 * bordered cards, a blue button for the main action, and a bottom row of plain buttons for
 * leaving the page.</p>
 *
 * <p> How it is tested: the widgets are tested by the Curator lock screen tests in Manual
 * Tests.pdf; the logic behind them is tested automatically by CuratorModelTest.</p>
 *
 * <p> Copyright: Joshua Luther © 2026 </p>
 *
 * @author Joshua Luther
 *
 * @version 1.00	2026-11-27	Initial version for TP3, structured like the Foundations views
 *
 */
public class ViewCuratorLesson {

	/*-*******************************************************************************************

	Attributes

	 */

	// These are the application values required by the user interface
	private static double width = applicationMain.FoundationsMain.WINDOW_WIDTH;
	private static double height = applicationMain.FoundationsMain.WINDOW_HEIGHT;

	// The User Experience document colors, the same values the My Lessons page uses
	static final String COLOR_BACKGROUND = "#f6f8fa";		// Light page background
	static final String COLOR_CARD = "white";				// Card background
	static final String COLOR_BORDER = "#d0d7de";			// Card and field borders
	static final String COLOR_TEXT = "#1f2328";				// Main text
	static final String COLOR_MUTED = "#59636e";			// Breadcrumb and helper text
	static final String COLOR_PRIMARY = "#0969da";			// Blue: the main action
	static final String COLOR_SUCCESS = "#1a7f37";			// Green: an action worked
	static final String COLOR_ERROR = "#cf222e";			// Red: something went wrong


	// GUI Area 1: The breadcrumb, the lesson's title, and who added it

	/** Breadcrumb showing where this page sits in the application. */
	protected static Label label_Breadcrumb = new Label("TEAM 53 / CURATOR / LESSON");
	/** The lesson's title, used as the page title. */
	protected static Label label_PageTitle = new Label();
	/** Who added the lesson, its category, and whether a curator has edited it. */
	protected static Label label_Details = new Label();

	// GUI Area 2, left card: the lesson's content, read-only so the curator can assess it

	/** The card behind the lesson's content. */
	protected static Region region_LessonCard = new Region();
	/** Label above the situation. */
	protected static Label label_Situation = new Label("Situation");
	/** The lesson's situation, read-only. */
	protected static TextArea text_Situation = new TextArea();
	/** Label above the lesson text. */
	protected static Label label_LessonText = new Label("Lesson");
	/** The lesson text, read-only. */
	protected static TextArea text_LessonText = new TextArea();

	// GUI Area 2, right card: the Locks section

	/** The card behind the Locks section. */
	protected static Region region_LocksCard = new Region();
	/** Heading of the Locks section. */
	protected static Label label_Locks = new Label("Locks");
	/** Explains what a lock does to the contributor. */
	protected static Label label_LocksHelp = new Label("Locked parts cannot be changed by the "
			+ "contributor, and a lesson with any lock cannot be deleted.");
	/** Locks or unlocks the whole lesson (locking story, entire lesson). */
	protected static CheckBox check_EntireLesson = new CheckBox("Lock the entire lesson");
	/** Introduces the field check boxes. */
	protected static Label label_Fields = new Label("Or lock single fields:");
	/** Locks or unlocks the title (locking story, specific fields). */
	protected static CheckBox check_Title = new CheckBox("Title");
	/** Locks or unlocks the category. */
	protected static CheckBox check_Category = new CheckBox("Category");
	/** Locks or unlocks the situation. */
	protected static CheckBox check_Situation = new CheckBox("Situation");
	/** Locks or unlocks the lesson text. */
	protected static CheckBox check_Lesson = new CheckBox("Lesson");
	/** Saves the lock changes.  Blue, as this page's main action; disabled until something changes. */
	protected static Button button_SaveLocks = new Button("Save locks");
	/** "Locks saved." in green, or why a change was refused in red. */
	protected static Label label_Message = new Label();
	/** Heading of the lock history. */
	protected static Label label_History = new Label("Lock history");
	/** Who locked or unlocked what, and when, newest first (lock history story). */
	protected static ListView<String> listView_History = new ListView<String>();

	// GUI Area 3: Leaving the page

	/** Returns to the Curator Home page. */
	protected static Button button_BackToHome = new Button("Back to all lessons");
	/** Logs out and returns to the login page. */
	protected static Button button_Logout = new Button("Logout");
	/** Ends the application. */
	protected static Button button_Quit = new Button("Quit");

	// These attributes are used to configure the page and populate it

	private static ViewCuratorLesson theView;	// Used to determine if instantiation is needed

	/** The Stage that JavaFX has established for us. */
	protected static Stage theStage;
	/** The Pane that holds all the GUI widgets. */
	protected static Pane theRootPane;
	/** The signed-in curator. */
	protected static User theUser;
	/** The ID of the lesson this page shows. */
	protected static int theLessonId;

	private static Scene theCuratorLessonScene;	// The shared Scene each invocation populates


	/*-*******************************************************************************************

	Constructors

	 */

	/**********
	 * <p> Method: displayCuratorLesson(Stage ps, User user, int lessonId) </p>
	 *
	 * <p> Description: The single entry point from outside this package to display the
	 * Curator Lesson page for one lesson.  It sets up the page once, then loads the lesson's
	 * current content, locks, and history every time it is displayed, because another curator
	 * may have changed them since this page was last open.  If the lesson no longer exists, the
	 * Curator Home page is shown instead, with a message saying so.</p>
	 *
	 * @param ps the JavaFX Stage to be used for this GUI
	 * @param user the signed-in curator
	 * @param lessonId the lesson to show
	 */
	public static void displayCuratorLesson(Stage ps, User user, int lessonId) {
		theStage = ps;
		theUser = user;
		theLessonId = lessonId;
		if (theView == null) theView = new ViewCuratorLesson();	// Instantiate singleton if needed

		label_Message.setText("");				// A message from an earlier lesson no longer applies
		if (!ControllerCuratorLesson.refreshPage()) return;	// The lesson is gone; Home was shown

		theStage.setTitle("CSE 360 Foundations: Curator Lesson");
		theStage.setScene(theCuratorLessonScene);
		theStage.show();
	}


	/**********
	 * <p> Method: ViewCuratorLesson() </p>
	 *
	 * <p> Description: Initializes every widget's location, size, font, color, and action.
	 * This is a singleton and is only performed once; displayCuratorLesson fills in the parts
	 * that change from lesson to lesson.</p>
	 */
	private ViewCuratorLesson() {
		theRootPane = new Pane();
		theRootPane.setStyle("-fx-background-color: " + COLOR_BACKGROUND + ";");
		theCuratorLessonScene = new Scene(theRootPane, width, height);

		// GUI Area 1
		setupLabelUI(label_Breadcrumb, 11, FontWeight.BOLD, COLOR_MUTED, 30, 16);
		setupLabelUI(label_PageTitle, 22, FontWeight.BOLD, COLOR_TEXT, 30, 32);
		// A long title is cut off with "..." instead of running off the window
		label_PageTitle.setMaxWidth(width - 210);
		label_PageTitle.setTextOverrun(OverrunStyle.ELLIPSIS);
		setupLabelUI(label_Details, 13, FontWeight.NORMAL, COLOR_MUTED, 30, 64);
        label_Details.setMaxWidth(width - 210);
        Button assessLesson = new Button("Assess lesson");
        assessLesson.setId("curator-assess");
        setupButtonUI(assessLesson, 135, width - 165, 37, false);
        assessLesson.setOnAction(event -> guiAssessment.ViewAssessment.display(theStage, theUser, theLessonId));
        theRootPane.getChildren().add(assessLesson);

		// GUI Area 2, left card: the lesson's content
		double cardY = 94;
		double cardHeight = 426;
		setupCard(region_LessonCard, 30, cardY, 350, cardHeight);
		setupLabelUI(label_Situation, 13, FontWeight.BOLD, COLOR_TEXT, 50, cardY + 14);
		setupReadOnlyArea(text_Situation, 310, 160, 50, cardY + 36);
		setupLabelUI(label_LessonText, 13, FontWeight.BOLD, COLOR_TEXT, 50, cardY + 210);
		setupReadOnlyArea(text_LessonText, 310, 182, 50, cardY + 232);

		// GUI Area 2, right card: the Locks section
		double lx = 410;			// Left edge of the Locks card's contents
		setupCard(region_LocksCard, 390, cardY, 380, cardHeight);
		setupLabelUI(label_Locks, 15, FontWeight.BOLD, COLOR_TEXT, lx, cardY + 12);
		setupLabelUI(label_LocksHelp, 12, FontWeight.NORMAL, COLOR_MUTED, lx, cardY + 36);
		label_LocksHelp.setMaxWidth(340);
		label_LocksHelp.setWrapText(true);

		setupCheckBox(check_EntireLesson, lx, cardY + 78, true);
		setupLabelUI(label_Fields, 12, FontWeight.NORMAL, COLOR_MUTED, lx, cardY + 108);
		setupCheckBox(check_Title, lx, cardY + 130, false);
		setupCheckBox(check_Category, lx + 150, cardY + 130, false);
		setupCheckBox(check_Situation, lx, cardY + 156, false);
		setupCheckBox(check_Lesson, lx + 150, cardY + 156, false);

		setupButtonUI(button_SaveLocks, 120, lx, cardY + 190, true);
		button_SaveLocks.setOnAction((ignoredEvent) -> {ControllerCuratorLesson.performSaveLocks(); });
		label_Message.setFont(Font.font("Arial", FontWeight.BOLD, 12));
		label_Message.setLayoutX(lx + 132);
		label_Message.setLayoutY(cardY + 190);
		label_Message.setMaxWidth(208);
		label_Message.setWrapText(true);

		setupLabelUI(label_History, 13, FontWeight.BOLD, COLOR_TEXT, lx, cardY + 236);
		listView_History.setLayoutX(lx);
		listView_History.setLayoutY(cardY + 258);
		listView_History.setPrefSize(340, 152);
		listView_History.setStyle("-fx-border-color: " + COLOR_BORDER + "; -fx-border-radius: 6;"
				+ " -fx-background-radius: 6; -fx-font-family: Arial; -fx-font-size: 12;");
		Label noHistory = new Label("No locks have been set or removed yet.");
		noHistory.setStyle("-fx-text-fill: " + COLOR_MUTED + "; -fx-font-size: 12;");
		listView_History.setPlaceholder(noHistory);

		// Every check box re-checks whether Save locks has anything to save
		for (CheckBox box : new CheckBox[] {check_EntireLesson, check_Title, check_Category,
				check_Situation, check_Lesson})
			box.selectedProperty().addListener(
					(observable, was, now) -> {ControllerCuratorLesson.updateSaveButton(); });

		// GUI Area 3: leaving the page.  The space to the right of Quit is reserved for the
		// buttons the team's other Curator features add (search terms, AI editing, statistics,
		// and assessment), so each one opens from the lesson the curator is already viewing.
		double bottomY = cardY + cardHeight + 20;
		setupButtonUI(button_BackToHome, 160, 30, bottomY, false);
		button_BackToHome.setOnAction((ignoredEvent) -> {ControllerCuratorLesson.performBackToHome(); });
		setupButtonUI(button_Logout, 90, 200, bottomY, false);
		button_Logout.setOnAction((ignoredEvent) -> {ControllerCuratorLesson.performLogout(); });
		setupButtonUI(button_Quit, 90, 300, bottomY, false);
		button_Quit.setOnAction((ignoredEvent) -> {ControllerCuratorLesson.performQuit(); });

        Button refineWording = new Button("Refine wording");
        refineWording.setId("curator-refine");
        setupButtonUI(refineWording, 145, 400, bottomY, false);
        refineWording.setOnAction(event -> guiRefinement.ViewRefinement.display(theStage, theUser, theLessonId));
        theRootPane.getChildren().add(refineWording);

        Button searchTerms = new Button("Search terms");
        searchTerms.setId("curator-search-terms");
        setupButtonUI(searchTerms, 125, 555, bottomY, false);
        searchTerms.setOnAction(event -> guiSearchTerms.ViewSearchTerms.display(theStage, theUser, theLessonId));
        theRootPane.getChildren().add(searchTerms);

		// A.G. (545) TP3 Statistics (backlog item 6).  Placed at the right end of the reserved
		// row so the KAN-30 Search terms button (x 555-680) keeps its position when it merges.
		Button statistics = new Button("Statistics");
		statistics.setId("curator-statistics");
		setupButtonUI(statistics, 80, 690, bottomY, false);
		statistics.setOnAction(event ->
				guiStatistics.ViewStatistics.display(theStage, theUser, theLessonId));
		theRootPane.getChildren().add(statistics);

		// The cards are added first so they are drawn behind the widgets placed on them
		theRootPane.getChildren().addAll(
			label_Breadcrumb, label_PageTitle, label_Details,
			region_LessonCard, label_Situation, text_Situation, label_LessonText, text_LessonText,
			region_LocksCard, label_Locks, label_LocksHelp, check_EntireLesson, label_Fields,
			check_Title, check_Category, check_Situation, check_Lesson,
			button_SaveLocks, label_Message, label_History, listView_History,
			button_BackToHome, button_Logout, button_Quit);
	}


	/*-*******************************************************************************************

	Helper methods to reduce code length (the same ones the My Lessons page uses)

	 */

	// Places a label and sets its font and color
	private static void setupLabelUI(Label l, double f, FontWeight weight, String color, double x,
			double y) {
		l.setFont(Font.font("Arial", weight, f));
		l.setStyle("-fx-text-fill: " + color + ";");
		l.setLayoutX(x);
		l.setLayoutY(y);
	}

	// Places a button; the primary (blue) style is used only for the page's main action
	private static void setupButtonUI(Button b, double w, double x, double y, boolean primary) {
		b.setFont(Font.font("Arial", 13));
		b.setMinWidth(w);
		b.setPrefHeight(30);
		b.setLayoutX(x);
		b.setLayoutY(y);
		if (primary)
			b.setStyle("-fx-background-color: " + COLOR_PRIMARY + "; -fx-text-fill: white;"
					+ " -fx-background-radius: 6; -fx-font-weight: bold;");
		else
			b.setStyle("-fx-background-color: white; -fx-text-fill: " + COLOR_TEXT + ";"
					+ " -fx-border-color: " + COLOR_BORDER + "; -fx-border-radius: 6;"
					+ " -fx-background-radius: 6;");
	}

	// Places a bordered white card
	private static void setupCard(Region card, double x, double y, double w, double h) {
		card.setLayoutX(x);
		card.setLayoutY(y);
		card.setPrefSize(w, h);
		card.setStyle("-fx-background-color: " + COLOR_CARD + "; -fx-border-color: "
				+ COLOR_BORDER + "; -fx-border-radius: 6; -fx-background-radius: 6;");
	}

	// Places a check box; the whole-lesson box is bold because it overrides the field boxes
	private static void setupCheckBox(CheckBox box, double x, double y, boolean bold) {
		box.setFont(Font.font("Arial", bold ? FontWeight.BOLD : FontWeight.NORMAL, 13));
		box.setStyle("-fx-text-fill: " + COLOR_TEXT + ";");
		box.setLayoutX(x);
		box.setLayoutY(y);
	}

	// Places a text area that shows text the curator reads but does not edit on this page
	private static void setupReadOnlyArea(TextArea area, double w, double h, double x, double y) {
		setupInputUI(area, w, h, x, y);
		area.setEditable(false);
		area.setWrapText(true);
		area.setFont(Font.font("Arial", 13));
		area.setStyle("-fx-control-inner-background: " + COLOR_BACKGROUND + ";");
	}

	// Sets the size and location of an input widget
	private static void setupInputUI(Control c, double w, double h, double x, double y) {
		c.setPrefWidth(w);
		c.setPrefHeight(h);
		c.setLayoutX(x);
		c.setLayoutY(y);
	}
}