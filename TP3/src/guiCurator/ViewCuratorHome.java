package guiCurator;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import database.Database;
import entityClasses.LessonsLearned;
import entityClasses.User;


/*******
 * <p> Title: ViewCuratorHome Class. </p>
 *
 * <p> Description: The Java/FX-based Curator Home Page.  It lists every lesson learned in the
 * system, each with its title, the contributor who added it, its category, and "Locked" and
 * "Edited by curator" tags.  The curator selects a lesson and opens it on the Curator Lesson
 * page, which is where every Curator feature works on one lesson: locking, search terms, AI
 * editing, statistics, and assessment.</p>
 *
 * <p> In the Foundations code this page was a stub with no widgets in GUI Area 2.  For TP3 it
 * uses the same layout and colors as the My Lessons page, from the team's User Experience
 * document.</p>
 *
 * <p> How it is tested: the widgets are tested by the Curator lock screen tests in Manual
 * Tests.pdf; the list it shows comes from ModelCuratorHome, tested by CuratorModelTest.</p>
 *
 * <p> Copyright: Lynn Robert Carter © 2025 </p>
 *
 * @author Lynn Robert Carter
 * @author Joshua Luther (J.L.) - the all-lessons list for TP3
 *
 * @version 1.00		2025-04-20 Initial version
 * @version 2.00		2026-11-27 GUI Area 2 filled in with the list of all lessons and the Open
 * 							lesson button for TP3 (Joshua Luther)
 *
 */
public class ViewCuratorHome {

	/*-*******************************************************************************************

	Attributes

	 */

	// These are the application values required by the user interface
	private static double width = applicationMain.FoundationsMain.WINDOW_WIDTH;
	private static double height = applicationMain.FoundationsMain.WINDOW_HEIGHT;

	// The User Experience document colors, the same values the My Lessons page uses
	private static final String COLOR_BACKGROUND = "#f6f8fa";	// Light page background
	private static final String COLOR_CARD = "white";			// Card background
	private static final String COLOR_BORDER = "#d0d7de";		// Card and field borders
	private static final String COLOR_TEXT = "#1f2328";			// Main text
	private static final String COLOR_MUTED = "#59636e";		// Breadcrumb and helper text
	private static final String COLOR_PRIMARY = "#0969da";		// Blue: the main action
	private static final String COLOR_SUCCESS = "#1a7f37";		// Green: an action worked
	private static final String COLOR_ERROR = "#cf222e";		// Red: something went wrong

	// GUI Area 1: The breadcrumb, the page title, whose account is being used, and account update

	/** Breadcrumb showing where this page sits in the application. */
	protected static Label label_Breadcrumb = new Label("TEAM 53 / CURATOR");
	/** The page title. */
	protected static Label label_PageTitle = new Label("All lessons");
	/** Shows which account is signed in. */
	protected static Label label_UserDetails = new Label();
	/** Goes to the Foundations account update page. */
	protected static Button button_UpdateThisUser = new Button("Account update");

	// GUI Area 2: A card holding the list of every lesson

	/** The bordered card behind the list. */
	protected static Region region_Card = new Region();
	/** How many lessons are in the system. */
	protected static Label label_Count = new Label();
	/** A message carried over from another page, such as "This lesson no longer exists." */
	protected static Label label_Status = new Label();
	/** Every lesson in the system, with its owner, category, and tags. */
	protected static ListView<LessonsLearned> listView_Lessons = new ListView<LessonsLearned>();
	/** Tells the curator how to open a lesson. */
	protected static Label label_Help = new Label(
			"Select a lesson and choose Open lesson, or double-click it, to assess, lock, or refine it.");
	/** Opens the selected lesson.  Blue, as this page's main action; disabled until a lesson is selected. */
	protected static Button button_OpenLesson = new Button("Open lesson");

	// GUI Area 3: Leaving the page

	/** Logs out and returns to the login page. */
	protected static Button button_Logout = new Button("Logout");
	/** Ends the application. */
	protected static Button button_Quit = new Button("Quit");

	// These attributes are used to configure the page and populate it with this user's information
	private static ViewCuratorHome theView;		// Used to determine if instantiation is needed

	// Reference for the in-memory database so this package has access
	private static Database theDatabase = applicationMain.FoundationsMain.database;

	/** The Stage that JavaFX has established for us. */
	protected static Stage theStage;
	/** The Pane that holds all the GUI widgets. */
	protected static Pane theRootPane;
	/** The signed-in curator. */
	protected static User theUser;

	private static Scene theCuratorHomeScene;		// The shared Scene each invocation populates
	/** This page's role number (Admin: 1; Contributor: 2; Viewer: 3; Curator: 4). */
	protected static final int theRole = 4;


	/*-*******************************************************************************************

	Constructors

	 */

	/**********
	 * <p> Method: displayCuratorHome(Stage ps, User user) </p>
	 *
	 * <p> Description: The single entry point from outside this package to display the
	 * Curator Home page, with no message.</p>
	 *
	 * @param ps the JavaFX Stage to be used for this GUI
	 * @param user the signed-in curator
	 */
	public static void displayCuratorHome(Stage ps, User user) {
		displayCuratorHome(ps, user, "", false);
	}


	/**********
	 * <p> Method: displayCuratorHome(Stage ps, User user, String message, boolean isError) </p>
	 *
	 * <p> Description: Displays the Curator Home page with a message, used when another page
	 * has to explain why it returned here (for example, a lesson that was deleted while the
	 * curator was away).  The list is reloaded every time, because lessons may have been added,
	 * changed, or deleted since the page was last shown.</p>
	 *
	 * @param ps the JavaFX Stage to be used for this GUI
	 * @param user the signed-in curator
	 * @param message the message to show; empty for none
	 * @param isError true to show the message in red, false for green
	 */
	public static void displayCuratorHome(Stage ps, User user, String message, boolean isError) {
		theStage = ps;
		theUser = user;
		if (theView == null) theView = new ViewCuratorHome();	// Instantiate singleton if needed

		theDatabase.getUserAccountDetails(user.getUserName());
		applicationMain.FoundationsMain.activeHomePage = theRole;
		label_UserDetails.setText("Signed in as " + theUser.getUserName());
		ControllerCuratorHome.refreshList();
		label_Status.setTextFill(Color.web(isError ? COLOR_ERROR : COLOR_SUCCESS));
		label_Status.setText(message == null ? "" : message);

		theStage.setTitle("CSE 360 Foundations: Curator Home Page");
		theStage.setScene(theCuratorHomeScene);
		theStage.show();
	}


	/**********
	 * <p> Method: ViewCuratorHome() </p>
	 *
	 * <p> Description: Initializes every widget's location, size, font, color, and action.
	 * This is a singleton and is only performed once; displayCuratorHome fills in the parts
	 * that change.</p>
	 */
	private ViewCuratorHome() {
		theRootPane = new Pane();
		theRootPane.setStyle("-fx-background-color: " + COLOR_BACKGROUND + ";");
		theCuratorHomeScene = new Scene(theRootPane, width, height);

		// GUI Area 1
		setupLabelUI(label_Breadcrumb, 11, FontWeight.BOLD, COLOR_MUTED, 30, 16);
		setupLabelUI(label_PageTitle, 26, FontWeight.BOLD, COLOR_TEXT, 30, 32);
		setupLabelUI(label_UserDetails, 13, FontWeight.NORMAL, COLOR_MUTED, 30, 70);
		setupButtonUI(button_UpdateThisUser, 140, width - 170, 36, false);
		button_UpdateThisUser.setOnAction((ignoredEvent) -> {ControllerCuratorHome.performUpdate(); });

		// GUI Area 2: the card and its contents
		double cardX = 30;
		double cardY = 98;
		double cardWidth = width - 60;
		double cardHeight = 420;
		double innerX = cardX + 20;
		double innerWidth = cardWidth - 40;
		region_Card.setLayoutX(cardX);
		region_Card.setLayoutY(cardY);
		region_Card.setPrefSize(cardWidth, cardHeight);
		region_Card.setStyle("-fx-background-color: " + COLOR_CARD + "; -fx-border-color: "
				+ COLOR_BORDER + "; -fx-border-radius: 6; -fx-background-radius: 6;");

		setupLabelUI(label_Count, 13, FontWeight.BOLD, COLOR_TEXT, innerX, cardY + 16);
		label_Status.setFont(Font.font("Arial", FontWeight.BOLD, 13));
		label_Status.setLayoutX(innerX);
		label_Status.setLayoutY(cardY + 16);
		label_Status.setMinWidth(innerWidth);
		label_Status.setAlignment(Pos.CENTER_RIGHT);

		setupInputUI(listView_Lessons, innerWidth, 290, innerX, cardY + 40);
		listView_Lessons.setStyle("-fx-border-color: " + COLOR_BORDER + "; -fx-border-radius: 6;"
				+ " -fx-background-radius: 6;");
		listView_Lessons.setCellFactory((list) -> new LessonCell());
		Label placeholder = new Label(ModelCuratorHome.NO_LESSONS_MESSAGE);
		placeholder.setStyle("-fx-text-fill: " + COLOR_MUTED + "; -fx-font-size: 13;");
		listView_Lessons.setPlaceholder(placeholder);
		listView_Lessons.setOnMouseClicked((event) -> {
			if (event.getClickCount() == 2) ControllerCuratorHome.performOpenLesson(); });

		setupLabelUI(label_Help, 12, FontWeight.NORMAL, COLOR_MUTED, innerX, cardY + 340);

		// Open lesson is disabled until a lesson is selected, which prevents an "open nothing"
		// error instead of reporting it afterward
		setupButtonUI(button_OpenLesson, 140, innerX, cardY + 368, true);
		button_OpenLesson.setOnAction((ignoredEvent) -> {ControllerCuratorHome.performOpenLesson(); });
		button_OpenLesson.disableProperty().bind(
				listView_Lessons.getSelectionModel().selectedItemProperty().isNull());

		// GUI Area 3
		double bottomY = cardY + cardHeight + 22;
		setupButtonUI(button_Logout, 90, 30, bottomY, false);
		button_Logout.setOnAction((ignoredEvent) -> {ControllerCuratorHome.performLogout(); });
		setupButtonUI(button_Quit, 90, 130, bottomY, false);
		button_Quit.setOnAction((ignoredEvent) -> {ControllerCuratorHome.performQuit(); });

		// The card is added first so that it is drawn behind everything placed on it
		theRootPane.getChildren().addAll(
			label_Breadcrumb, label_PageTitle, label_UserDetails, button_UpdateThisUser,
			region_Card, label_Count, label_Status, listView_Lessons, label_Help, button_OpenLesson,
			button_Logout, button_Quit);
	}


	/*-********************************************************************************************

	The list cell

	 */

	/*
	 * Shows one lesson in the list: its title in bold, who added it and its category below, and
	 * the same "Locked" and "Edited by curator" tags the My Lessons page uses.  The owner is shown
	 * here, unlike on My Lessons, because a curator sees every contributor's lessons.
	 */
	private static class LessonCell extends ListCell<LessonsLearned> {
		@Override
		protected void updateItem(LessonsLearned lesson, boolean empty) {
			super.updateItem(lesson, empty);
			if (empty || lesson == null) {
				setText(null);
				setGraphic(null);
				return;
			}
			Label title = new Label(lesson.getTitle());
			title.setFont(Font.font("Arial", FontWeight.BOLD, 14));
			title.setStyle("-fx-text-fill: " + COLOR_TEXT + ";");
			Label details = new Label(lesson.getOwner() + "  ·  " + lesson.getCategory());
			details.setFont(Font.font("Arial", 12));
			details.setStyle("-fx-text-fill: " + COLOR_MUTED + ";");
			VBox text = new VBox(2, title, details);

			Region spacer = new Region();
			HBox.setHgrow(spacer, Priority.ALWAYS);
			HBox row = new HBox(8, text, spacer);
			row.setAlignment(Pos.CENTER_LEFT);
			row.setPadding(new Insets(4, 4, 4, 4));
			if (lesson.hasAnyLock()) row.getChildren().add(makeTag("Locked", "#fff1e5", "#bc4c00"));
			if (lesson.isCuratorEdited())
				row.getChildren().add(makeTag("Edited by curator", "#ddf4ff", COLOR_PRIMARY));
			setText(null);
			setGraphic(row);
		}

		// A small rounded label used for the list tags
		private static Label makeTag(String text, String background, String foreground) {
			Label tag = new Label(text);
			tag.setFont(Font.font("Arial", FontWeight.BOLD, 11));
			tag.setStyle("-fx-background-color: " + background + "; -fx-text-fill: " + foreground
					+ "; -fx-padding: 2 8 2 8; -fx-background-radius: 10;");
			return tag;
		}
	}


	/*-********************************************************************************************

	Helper methods to reduce code length (the same ones the My Lessons page uses)

	 */

	private static void setupLabelUI(Label l, double f, FontWeight weight, String color, double x,
			double y) {
		l.setFont(Font.font("Arial", weight, f));
		l.setStyle("-fx-text-fill: " + color + ";");
		l.setLayoutX(x);
		l.setLayoutY(y);
	}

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

	private static void setupInputUI(Control c, double w, double h, double x, double y) {
		c.setPrefWidth(w);
		c.setPrefHeight(h);
		c.setLayoutX(x);
		c.setLayoutY(y);
	}
}