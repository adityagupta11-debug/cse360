package guiSearchTerms;

import applicationMain.FoundationsMain;
import entityClasses.SearchTermProposal;
import entityClasses.User;
import guiTp3Support.PageLayout;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/*******
 * <p> Title: ViewSearchTerms Class. </p>
 *
 * <p> Description: KAN-30 View for the Curator's Search terms page: saved terms with hand
 * edits, AI suggestions (copied prompt and pasted answer, or local model), and a check box
 * review with Save and Discard.  Built per lesson, not as a singleton, so a review can never
 * appear on another lesson's page.</p>
 *
 * <p> Tested by SearchTermWindowTest and the KAN-30 manual tests. </p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt515)
 *
 * @version 1.00	2026-12-01	Initial version for TP3 KAN-30
 *
 */
public final class ViewSearchTerms {

	final int lessonId;
	final Stage stage;
	final Label status = new Label();

	private final Label lessonLabel = new Label();
	private final ListView<String> savedList = new ListView<>();
	private final TextField addField = new TextField();
	private final Button addButton;
	private final Button removeButton;
	private final Button copyButton;
	private final Button generateButton;
	private final TextArea pastedAnswer = PageLayout.area("terms-paste", true);
	private final TextField toolName = new TextField();
	private final Button prepareButton;
	private final Label reviewLabel = new Label();
	private final VBox suggestionBox = new VBox(6);
	private final List<CheckBox> suggestionChecks = new ArrayList<>();
	private final Button saveButton;
	private final Button discardButton;
	private final Scene scene;


	/*******
	 * <p> Method: void display(Stage stage, User user, int lessonId) </p>
	 *
	 * <p> Description: Shows the page for one lesson.</p>
	 *
	 * @param stage the application window
	 * @param user the signed-in user
	 * @param lessonId the lesson
	 */
	public static void display(Stage stage, User user, int lessonId) {
		new ViewSearchTerms(stage, user, lessonId);
	}

	private ViewSearchTerms(Stage stage, User user, int lessonId) {
		this.stage = stage;
		this.lessonId = lessonId;
		ControllerSearchTerms controller =
				new ControllerSearchTerms(new ModelSearchTerms(FoundationsMain.database), this);

		lessonLabel.setId("terms-lesson");
		lessonLabel.setWrapText(true);
		lessonLabel.setStyle("-fx-font-weight:bold;");

		savedList.setId("terms-saved");
		savedList.setPrefHeight(150);
		savedList.setPlaceholder(new Label("No search terms are saved for this lesson yet."));
		addField.setId("terms-add");
		addField.setPromptText("Type a term, for example: build path");
		HBox.setHgrow(addField, Priority.ALWAYS);
		addButton = PageLayout.button("Add term", "terms-add-button", controller::addTerm);
		addField.setOnAction(e -> controller.addTerm());
		removeButton = PageLayout.button("Remove selected", "terms-remove", controller::removeTerm);

		copyButton = PageLayout.button("Copy AI prompt", "terms-copy", controller::copyPrompt);
		generateButton =
				PageLayout.button("Generate with local AI", "terms-generate", controller::generate);
		pastedAnswer.setPromptText("Paste the AI tool's answer here. A JSON list, one term per"
				+ " line, or terms separated by commas all work.");
		toolName.setId("terms-source");
		toolName.setPromptText("AI tool and model, for example: ChatGPT (GPT-4o)");
		prepareButton =
				PageLayout.button("Review pasted terms", "terms-prepare", controller::preparePasted);

		reviewLabel.setId("terms-review-source");
		reviewLabel.setWrapText(true);
		suggestionBox.setId("terms-suggestions");
		saveButton = PageLayout.button("Save search terms", "terms-save", controller::save);
		saveButton.getStyleClass().add("primary");
		discardButton =
				PageLayout.button("Discard suggestions", "terms-discard", controller::discard);

		Label note = new Label("Search terms help Viewers find this lesson when they use words"
				+ " that are not in it. AI suggestions can be wrong: keep only terms someone looking"
				+ " for this lesson would really type. Nothing is saved until you choose Save.");
		note.setWrapText(true);

		VBox content = new VBox(12,
				note,
				lessonLabel,
				PageLayout.field("Saved search terms", savedList),
				new HBox(10, addField, addButton, removeButton),
				section("Get AI suggestions"),
				new FlowPane(10, 10, copyButton, generateButton),
				PageLayout.field("AI answer", pastedAnswer),
				PageLayout.field("AI tool used for the pasted answer", toolName),
				prepareButton,
				section("Review suggestions"),
				reviewLabel,
				suggestionBox,
				new FlowPane(10, 10, saveButton, discardButton));

		PageLayout.show(stage, user, FoundationsMain.database, "Curator", "Search terms", content,
				status,
				() -> guiCuratorLesson.ViewCuratorLesson.displayCuratorLesson(stage, user, lessonId));
		scene = stage.getScene();
		controller.load();
	}

	private static Label section(String title) {
		Label label = new Label(title);
		label.setStyle("-fx-font-size:16;-fx-font-weight:bold;-fx-padding:8 0 0 0;");
		return label;
	}

	// Lets a background AI task skip updating the page after the Curator has left it.
	boolean isCurrent() {
		return stage.getScene() == scene;
	}

	void showLoaded(ModelSearchTerms.Request request) {
		lessonLabel.setText("Lesson: " + request.lesson().title() + " (" + request.lesson().category()
				+ ")");
		savedList.getItems().setAll(request.savedTerms());
		addField.clear();
		clearReview();
		reviewLabel.setText(generateAvailable()
				? "Local AI is configured. You can also paste an answer from another AI tool."
				: "Copy the prompt into your team's AI tool and paste its answer above. Local"
						+ " generation needs an installed Ollama model named in TP3_OLLAMA_MODEL.");
	}

	String typedTerm() {
		return addField.getText();
	}

	List<String> savedTerms() {
		return new ArrayList<>(savedList.getItems());
	}

	void addSaved(String term) {
		savedList.getItems().add(term);
		addField.clear();
	}

	void removeSelected() {
		String selected = savedList.getSelectionModel().getSelectedItem();
		if (selected == null) throw new IllegalArgumentException("Select a term to remove.");
		savedList.getItems().remove(selected);
	}

	String pastedAnswer() {
		return pastedAnswer.getText();
	}

	String toolName() {
		return toolName.getText();
	}

	void showReview(SearchTermProposal proposal, List<ModelSearchTerms.Suggestion> suggestions) {
		suggestionBox.getChildren().clear();
		suggestionChecks.clear();
		int n = 0;
		for (ModelSearchTerms.Suggestion s : suggestions) {
			CheckBox box = new CheckBox(s.alreadyInLesson()
					? s.term() + "  (already in the lesson text)"
					: s.term());
			box.setId("terms-suggestion-" + n++);
			box.setUserData(s.term());
			// A term already in the lesson adds nothing to search results, so it starts unchecked.
			box.setSelected(!s.alreadyInLesson());
			suggestionChecks.add(box);
			suggestionBox.getChildren().add(box);
		}
		reviewLabel.setText("Source: " + proposal.source() + ". Uncheck every term that is wrong or"
				+ " unhelpful, then choose Save search terms.");
		for (Control c : new Control[] {copyButton, generateButton, pastedAnswer, toolName,
				prepareButton})
			c.setDisable(true);
		discardButton.setDisable(false);
	}

	List<String> acceptedSuggestions() {
		List<String> accepted = new ArrayList<>();
		for (CheckBox box : suggestionChecks)
			if (box.isSelected()) accepted.add((String) box.getUserData());
		return accepted;
	}

	void clearReview() {
		suggestionBox.getChildren().clear();
		suggestionChecks.clear();
		pastedAnswer.clear();
		for (Control c : new Control[] {copyButton, pastedAnswer, toolName, prepareButton})
			c.setDisable(false);
		generateButton.setDisable(!generateAvailable());
		discardButton.setDisable(true);
	}

	void busy(boolean working) {
		for (Control c : new Control[] {copyButton, generateButton, prepareButton, saveButton,
				addButton, removeButton})
			c.setDisable(working);
		if (!working) generateButton.setDisable(!generateAvailable());
	}

	static boolean generateAvailable() {
		String model = System.getenv(aiSearchTerms.OllamaSearchTermProvider.MODEL_VARIABLE);
		return model != null && !model.isBlank();
	}
}
