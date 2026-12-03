package guiStatistics;

import applicationMain.FoundationsMain;
import entityClasses.LessonStatistics;
import entityClasses.SharedStatistics;
import entityClasses.User;
import guiTp3Support.PageLayout;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.control.*;
import javafx.scene.control.cell.CheckBoxListCell;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/*******
 * <p> Title: ViewStatistics Class. </p>
 *
 * <p> Description: The Curator Statistics page (TP3 backlog item 6), opened with the
 * Statistics button on the Curator Lesson page.  From top to bottom it lets a Curator:</p>
 * <ol>
 *   <li> choose the lessons to combine (ST1), with the reviewed lesson's category listed first
 *        and a button that selects that whole category; </li>
 *   <li> compute and read the combined time and effort statistics (ST1); </li>
 *   <li> review each member's hours, and every saved row behind a member's total (ST3); </li>
 *   <li> save the statistics against this lesson, then share them with the lesson's
 *        contributor or hide them again (ST2). </li>
 * </ol>
 *
 * <p> Two rules keep what a contributor sees equal to what the Curator reviewed.  Changing a
 * check box clears the results and disables Save until Compute is pressed again, so a Curator
 * cannot save numbers for a selection they have not looked at.  And the member table is
 * labelled Curators only, because those hours are never saved or shared.</p>
 *
 * <p> The page uses the team's shared TP3 layout (guiTp3Support.PageLayout): Arial, a light
 * background, a white card, blue primary actions, a status line, and Back, Logout and Quit.
 * Every control has a stable ID (stats-...) so it can be found by tests and is named by a
 * label for keyboard and screen-reader use.</p>
 *
 * <p> How it is tested: the Model and Database behind every button by StatisticsFeatureTest;
 * the page itself by manual tests AG-M01 to AG-M05 in Manual Tests.pdf, because whether the
 * labels and numbers are understandable needs a person.</p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt545)
 *
 * @version 1.00	2026-12-02	Initial version for TP3 Statistics (backlog item 6)
 *
 */
public final class ViewStatistics {

	private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	/** The lesson whose statistics are being prepared. */
	final int lessonId;
	/** The status line under the card: green after success, red with the reason on failure. */
	final Label status = new Label();

	// Area 1: choosing lessons
	private final Label lessonHeading = new Label();
	private final ListView<ModelStatistics.Choice> lessons = new ListView<>();
	private final Map<Integer, BooleanProperty> checked = new LinkedHashMap<>();
	private final Button sameCategory, onlyThis, compute;

	// Area 2: results.  Values are filled in by showResults and cleared by clearResults.
	private final Label resultHeading = new Label();
	private final Map<String, Label> values = new LinkedHashMap<>();

	// Area 3: member hours (Curators only)
	private final TableView<LessonStatistics.MemberHours> members = new TableView<>();
	private final ListView<LessonStatistics.Entry> entries = new ListView<>();

	// Area 4: saving and sharing
	private final Label savedState = new Label();
	private final Button save, share, hide;

	/**********
	 * <p> Method: display(Stage stage, User user, int lessonId) </p>
	 *
	 * <p> Description: The single entry point: builds and shows the Statistics page for one
	 * lesson.  A new page is built every time, so nothing from another lesson or another
	 * Curator's session can remain on it.</p>
	 *
	 * @param stage the application's Stage
	 * @param user the signed-in Curator, shown in the page header
	 * @param lessonId the lesson to prepare statistics for
	 */
	public static void display(Stage stage, User user, int lessonId) {
		new ViewStatistics(stage, user, lessonId);
	}

	private ViewStatistics(Stage stage, User user, int lessonId) {
		this.lessonId = lessonId;
		ControllerStatistics controller =
				new ControllerStatistics(new ModelStatistics(FoundationsMain.database), this);

		// Area 1
		Label intro = new Label("Combine the time and effort recorded for this lesson and "
				+ "similar lessons. Nothing is saved until you choose Save statistics, and the "
				+ "lesson's contributor sees saved statistics only after you choose Share. "
				+ "Member hours are for Curators only and are never shared.");
		intro.setWrapText(true);
		lessonHeading.setId("stats-lesson");
		lessonHeading.setWrapText(true);
		lessons.setId("stats-lesson-list");
		lessons.setPrefHeight(150);
		lessons.setCellFactory(CheckBoxListCell.forListView(choice -> checked.get(choice.id())));
		sameCategory = PageLayout.button("Select same category", "stats-same-category",
				controller::selectSameCategory);
		onlyThis = PageLayout.button("Only this lesson", "stats-only-this",
				controller::selectOnlyThis);
		compute = PageLayout.button("Compute statistics", "stats-compute", controller::compute);
		compute.getStyleClass().add("primary");

		// Area 2
		resultHeading.setId("stats-result-heading");
		resultHeading.setWrapText(true);
		GridPane grid = new GridPane();
		grid.setHgap(18);
		grid.setVgap(6);
		String[][] rows = {
				{"attempts", "Attempts (experiences)"}, {"lessons", "Lessons combined"},
				{"mean", "Average time per attempt"}, {"median", "Median time per attempt"},
				{"min", "Shortest attempt"}, {"max", "Longest attempt"},
				{"total-time", "Total elapsed time"}, {"total-effort", "Total member effort"},
				{"effort-per-attempt", "Average effort per attempt"}};
		for (int i = 0; i < rows.length; i++) {
			Label value = new Label();
			value.setId("stats-" + rows[i][0]);
			value.setStyle("-fx-font-weight:bold;");
			Label name = new Label(rows[i][1]);
			name.setLabelFor(value);
			values.put(rows[i][0], value);
			// Two columns of name/value pairs keep all nine numbers visible at 740 pixels wide.
			grid.add(name, (i % 2) * 2, i / 2);
			grid.add(value, (i % 2) * 2 + 1, i / 2);
		}
		Label definitions = new Label("Each attempt's elapsed time is counted once, however many "
				+ "members took part. Effort is the members' hours added together, so it can be "
				+ "larger than elapsed time. Averages are rounded to two decimal places.");
		definitions.setWrapText(true);
		definitions.setStyle("-fx-text-fill:#59636e;");

		// Area 3
		members.setId("stats-members");
		members.setPrefHeight(150);
		members.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
		members.getColumns().add(column("Member", m -> m.name()));
		members.getColumns().add(column("Attempts", m -> String.valueOf(m.attempts())));
		members.getColumns().add(column("Total hours",
				m -> LessonStatistics.format(m.totalHours())));
		members.getColumns().add(column("Average per attempt they joined",
				m -> LessonStatistics.format(m.meanHours())));
		members.getColumns().add(column("Share of effort",
				m -> LessonStatistics.format(m.sharePercent()) + "%"));
		members.setPlaceholder(new Label("Compute statistics to see each member's hours."));
		members.getSelectionModel().selectedItemProperty().addListener((o, was, now) ->
				entries.getItems().setAll(now == null ? List.of() : now.entries()));
		entries.setId("stats-member-entries");
		entries.setPrefHeight(100);
		entries.setPlaceholder(new Label("Select a member to see every hour they recorded."));

		// Area 4
		savedState.setId("stats-saved-state");
		savedState.setWrapText(true);
		save = PageLayout.button("Save statistics", "stats-save", controller::save);
		save.getStyleClass().add("primary");
		share = PageLayout.button("Share with contributor", "stats-share",
				() -> controller.share(true));
		hide = PageLayout.button("Hide from contributor", "stats-hide",
				() -> controller.share(false));

		PageLayout.show(stage, user, FoundationsMain.database, "Curator", "Lesson statistics",
				new VBox(12, intro, lessonHeading,
						PageLayout.field("Lessons to combine", lessons),
						new FlowPane(10, 10, sameCategory, onlyThis, compute),
						new Separator(), heading("Results"), resultHeading, grid, definitions,
						new Separator(), heading("Member hours (Curators only)"),
						PageLayout.field("Members", members),
						PageLayout.field("Recorded hours of the selected member", entries),
						new Separator(), heading("Save and share"), savedState,
						new FlowPane(10, 10, save, share, hide)),
				status,
				() -> guiCuratorLesson.ViewCuratorLesson.displayCuratorLesson(stage, user,
						lessonId));
		controller.load();
	}

	private static Label heading(String text) {
		Label l = new Label(text);
		l.setStyle("-fx-font-size:16;-fx-font-weight:bold;");
		return l;
	}

	private static TableColumn<LessonStatistics.MemberHours, String> column(String title,
			java.util.function.Function<LessonStatistics.MemberHours, String> value) {
		TableColumn<LessonStatistics.MemberHours, String> c = new TableColumn<>(title);
		c.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
		c.setSortable(false);	// The model's order (largest total first) is the meaningful one
		return c;
	}

	/**********
	 * <p> Method: void populate(ModelStatistics.Page page, Runnable onChange) </p>
	 *
	 * <p> Description: Fills in the lesson list with one check box per lesson.  onChange runs
	 * whenever a box changes, so the controller can invalidate stale results.</p>
	 *
	 * @param page the page contents from ModelStatistics.load
	 * @param onChange called after any check box changes
	 */
	void populate(ModelStatistics.Page page, Runnable onChange) {
		lessonHeading.setText("Statistics for \"" + page.lesson().title() + "\" ("
				+ page.lesson().category() + ", by " + page.lesson().author() + "). "
				+ page.sameCategory().size() + " lesson(s) share this category.");
		checked.clear();
		for (ModelStatistics.Choice c : page.choices()) {
			BooleanProperty box = new SimpleBooleanProperty(page.preselected().contains(c.id()));
			box.addListener((o, was, now) -> onChange.run());
			checked.put(c.id(), box);
		}
		lessons.getItems().setAll(page.choices());
	}

	/**********
	 * <p> Method: void select(Set&lt;Integer&gt; ids) </p>
	 *
	 * <p> Description: Checks exactly the given lessons.</p>
	 *
	 * @param ids the lessons to check
	 */
	void select(Set<Integer> ids) {
		checked.forEach((id, box) -> box.set(ids.contains(id)));
	}

	/**********
	 * <p> Method: List&lt;Integer&gt; selected() </p>
	 *
	 * @return the checked lessons, in list order
	 */
	List<Integer> selected() {
		List<Integer> ids = new ArrayList<>();
		checked.forEach((id, box) -> { if (box.get()) ids.add(id); });
		return ids;
	}

	/**********
	 * <p> Method: void showResults(LessonStatistics s) </p>
	 *
	 * <p> Description: Shows computed statistics and member hours, and enables Save.</p>
	 *
	 * @param s the computed statistics
	 */
	void showResults(LessonStatistics s) {
		resultHeading.setText(s.attempts() == 0
				? "The selected lessons have no recorded experiences yet."
				: "Computed from " + s.attempts() + " attempt(s) in " + s.lessonIds().size()
						+ " lesson(s). Not saved yet.");
		values.get("attempts").setText(String.valueOf(s.attempts()));
		values.get("lessons").setText(String.valueOf(s.lessonIds().size()));
		values.get("mean").setText(hours(s.meanDuration()));
		values.get("median").setText(hours(s.medianDuration()));
		values.get("min").setText(hours(s.minDuration()));
		values.get("max").setText(hours(s.maxDuration()));
		values.get("total-time").setText(hours(s.totalDuration()));
		values.get("total-effort").setText(hours(s.totalEffort()));
		values.get("effort-per-attempt").setText(hours(s.meanEffortPerAttempt()));
		members.getItems().setAll(s.members());
		entries.getItems().clear();
		save.setDisable(s.attempts() == 0);
	}

	/**********
	 * <p> Method: void clearResults(String reason) </p>
	 *
	 * <p> Description: Removes any results and disables Save, explaining why.</p>
	 *
	 * @param reason the text shown where the results were
	 */
	void clearResults(String reason) {
		resultHeading.setText(reason);
		values.values().forEach(v -> v.setText("—"));
		members.getItems().clear();
		entries.getItems().clear();
		save.setDisable(true);
	}

	/**********
	 * <p> Method: void showSaved(SharedStatistics saved) </p>
	 *
	 * <p> Description: States what is saved for this lesson and whether its contributor can
	 * see it, and enables only the sharing action that would change that.</p>
	 *
	 * @param saved the saved statistics, or null
	 */
	void showSaved(SharedStatistics saved) {
		if (saved == null) {
			savedState.setText("No statistics are saved for this lesson. Its contributor sees none.");
		} else {
			savedState.setText("Saved " + saved.savedAt().format(WHEN) + " by " + saved.savedBy()
					+ ": " + saved.attempts() + " attempt(s) from " + saved.lessonCount()
					+ " lesson(s). Contributor access: "
					+ (saved.visible() ? "SHARED - the contributor can see these numbers."
							: "HIDDEN - the contributor cannot see them."));
		}
		share.setDisable(saved == null || saved.visible());
		hide.setDisable(saved == null || !saved.visible());
	}

	/**********
	 * <p> Method: void disableAll() </p>
	 *
	 * <p> Description: Disables every action, used when the page could not be loaded (for
	 * example after the Curator role was removed), so nothing can be attempted from it.</p>
	 */
	void disableAll() {
		for (Control c : new Control[] {lessons, sameCategory, onlyThis, compute, save, share,
				hide})
			c.setDisable(true);
	}

	private static String hours(java.math.BigDecimal value) {
		return value == null ? "—" : LessonStatistics.format(value) + " h";
	}
}
