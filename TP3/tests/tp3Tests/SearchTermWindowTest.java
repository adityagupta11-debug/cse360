package tp3Tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import applicationMain.FoundationsMain;
import guiSearchTerms.ViewSearchTerms;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextInputControl;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/*******
 * <p> Title: SearchTermWindowTest Class. </p>
 *
 * <p> Description: KAN-30 JUnit tests that drive the real Search terms page
 * (ViewSearchTerms and ControllerSearchTerms) with pasted fixture answers.  The Curator Lesson
 * page's Search terms and Back buttons are covered by the manual tests, because
 * ControllerCuratorLesson keeps the first test database it sees in a static field.</p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt515)
 *
 * @version 1.00	2026-12-01	Initial version for TP3 KAN-30
 *
 */
class SearchTermWindowTest extends FeatureFixture {

	private Stage stage;

	@BeforeAll
	static void toolkit() throws Exception {
		FxToolkit.start();
	}

	private interface FxWork {
		void run() throws Exception;
	}

	private void onFxThread(FxWork work) throws Exception {
		CompletableFuture<Void> done = new CompletableFuture<>();
		Platform.runLater(() -> {
			try {
				work.run();
				done.complete(null);
			} catch (Throwable failure) {
				done.completeExceptionally(failure);
			} finally {
				if (stage != null) stage.close();
			}
		});
		done.get(45, TimeUnit.SECONDS);
	}

	private Parent root() {
		Parent root = stage.getScene().getRoot();
		root.applyCss();
		root.layout();
		return root;
	}

	private Button button(String id) {
		return (Button) root().lookup("#" + id);
	}

	private TextInputControl text(String id) {
		return (TextInputControl) root().lookup("#" + id);
	}

	private CheckBox suggestion(int n) {
		return (CheckBox) root().lookup("#terms-suggestion-" + n);
	}

	@SuppressWarnings("unchecked")
	private List<String> savedOnPage() {
		return List.copyOf(((ListView<String>) root().lookup("#terms-saved")).getItems());
	}

	private String status() {
		return ((Label) root().lookup("#tp3-status")).getText();
	}

	private void openAsCarol() {
		stage = new Stage();
		FoundationsMain.database = db;
		ViewSearchTerms.display(stage, user("carol", false, false, false, true), aliceLesson);
	}

	/** Validates add, paste, review, uncheck and save through the page's buttons. */
	@Test
	void curatorReviewsAndSavesSuggestedTerms() throws Exception {
		onFxThread(() -> {
			openAsCarol();
			assertTrue(((Label) root().lookup("#terms-lesson")).getText()
					.contains("JavaFX launch configuration"));
			assertEquals(List.of(), savedOnPage());
			assertTrue(button("terms-discard").isDisabled());

			text("terms-add").setText("  Run   Configuration ");
			button("terms-add-button").fire();
			assertEquals(List.of("run configuration"), savedOnPage());

			text("terms-paste").setText("```json\n{\"terms\": [\"classpath\", \"Module Path\","
					+ " \"weather\"]}\n```");
			text("terms-source").setText("JUnit fixture (not a live AI model)");
			button("terms-prepare").fire();
			assertTrue(status().contains("3 new terms"), status());
			assertTrue(suggestion(0).isSelected());
			assertFalse(suggestion(1).isSelected());
			assertTrue(suggestion(1).getText().contains("already in the lesson text"));
			assertTrue(suggestion(2).isSelected());
			assertTrue(button("terms-prepare").isDisabled());
			assertFalse(button("terms-discard").isDisabled());

			suggestion(2).setSelected(false);
			button("terms-save").fire();
			assertTrue(status().contains("saved"), status());
			assertEquals(List.of("run configuration", "classpath"), db.getSearchTerms(aliceLesson));
			assertEquals(List.of("run configuration", "classpath"), savedOnPage());
			assertNotNull(root().lookup("#terms-suggestions"));
			assertTrue(suggestion(0) == null, "the review is cleared after saving");

			login("vera");
			assertEquals(1, db.searchViewerLessons("classpath").size());
			assertEquals(0, db.searchViewerLessons("weather").size());
			login("carol");
		});
	}

	/** Validates Discard and an invalid typed term leave saved terms unchanged. */
	@Test
	void discardAndInvalidInputChangeNothing() throws Exception {
		db.saveSearchTerms(aliceLesson, List.of(), List.of("eclipse"), null);
		onFxThread(() -> {
			openAsCarol();
			assertEquals(List.of("eclipse"), savedOnPage());

			text("terms-add").setText("100%");
			button("terms-add-button").fire();
			assertTrue(status().contains("letter or digit"), status());
			assertEquals(List.of("eclipse"), savedOnPage());

			text("terms-paste").setText("openjfx\nclasspath");
			text("terms-source").setText("JUnit fixture (not a live AI model)");
			button("terms-prepare").fire();
			button("terms-discard").fire();
			assertTrue(status().contains("discarded"), status());
			assertTrue(suggestion(0) == null);
			assertFalse(button("terms-prepare").isDisabled());
			assertEquals(List.of("eclipse"), db.getSearchTerms(aliceLesson));
		});
	}

	/** Validates Save on a stale page shows the conflict and keeps the other Curator's terms. */
	@Test
	void stalePageShowsConflict() throws Exception {
		onFxThread(() -> {
			openAsCarol();
			login("secondCurator");
			db.saveSearchTerms(aliceLesson, List.of(), List.of("eclipse"), null);
			login("carol");
			text("terms-add").setText("classpath");
			button("terms-add-button").fire();
			button("terms-save").fire();
			assertTrue(status().contains("Another Curator changed"), status());
			assertEquals(List.of("eclipse"), db.getSearchTerms(aliceLesson));
		});
	}

	/** Validates a Viewer opening the page sees only the refusal. */
	@Test
	void nonCuratorSeesOnlyRefusal() throws Exception {
		login("vera");
		onFxThread(() -> {
			stage = new Stage();
			FoundationsMain.database = db;
			ViewSearchTerms.display(stage, user("vera", false, false, true, false), aliceLesson);
			assertTrue(status().contains("Curator"), status());
			assertEquals("", ((Label) root().lookup("#terms-lesson")).getText());
			assertTrue(button("terms-save").isDisabled());
		});
	}
}
