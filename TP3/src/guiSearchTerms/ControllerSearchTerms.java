package guiSearchTerms;

import aiSearchTerms.OllamaSearchTermProvider;
import aiSearchTerms.SearchTermProvider;
import entityClasses.SearchTermList;
import entityClasses.SearchTermProposal;
import guiTp3Support.PageLayout;
import javafx.concurrent.Task;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;

/*******
 * <p> Title: ControllerSearchTerms Class. </p>
 *
 * <p> Description: KAN-30 Controller for the Search terms page.  Each method handles one button
 * and shows any refusal in the status line without losing the Curator's input.</p>
 *
 * <p> Tested by SearchTermWindowTest. </p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt515)
 *
 * @version 1.00	2026-12-01	Initial version for TP3 KAN-30
 *
 */
public final class ControllerSearchTerms {

	private final ModelSearchTerms model;
	private final ViewSearchTerms view;
	private ModelSearchTerms.Request request;
	private SearchTermProposal pending;

	ControllerSearchTerms(ModelSearchTerms model, ViewSearchTerms view) {
		this.model = model;
		this.view = view;
	}

	/** Loads the lesson and its saved terms, dropping any unsaved review. */
	void load() {
		try {
			request = model.load(view.lessonId);
			pending = null;
			view.showLoaded(request);
		} catch (Exception e) {
			view.busy(true);
			PageLayout.error(view.status, e);
		}
	}

	/** Adds the typed term to the page's list after checking it. */
	void addTerm() {
		String problem = SearchTermList.checkTerm(view.typedTerm());
		if (!problem.isEmpty()) {
			PageLayout.error(view.status, new IllegalArgumentException(problem));
			return;
		}
		String term = SearchTermList.normalize(view.typedTerm());
		if (view.savedTerms().contains(term)) {
			PageLayout.error(view.status,
					new IllegalArgumentException("\"" + term + "\" is already in the list."));
			return;
		}
		view.addSaved(term);
		PageLayout.success(view.status, "Added \"" + term + "\". Choose Save search terms to keep it.");
	}

	/** Removes the selected term from the page's list. */
	void removeTerm() {
		try {
			view.removeSelected();
			PageLayout.success(view.status, "Removed. Choose Save search terms to keep the change.");
		} catch (Exception e) {
			PageLayout.error(view.status, e);
		}
	}

	/** Copies the AI prompt to the clipboard. */
	void copyPrompt() {
		try {
			ClipboardContent content = new ClipboardContent();
			content.putString(model.prompt(request));
			Clipboard.getSystemClipboard().setContent(content);
			PageLayout.success(view.status, "Prompt copied. Paste it into your AI tool, then paste"
					+ " the answer below and name the tool.");
		} catch (Exception e) {
			PageLayout.error(view.status, e);
		}
	}

	/** Turns the pasted AI answer into suggestions to review. */
	void preparePasted() {
		try {
			showPending(model.prepare(request, view.pastedAnswer(), view.toolName()));
		} catch (Exception e) {
			PageLayout.error(view.status, e);
		}
	}

	/** Asks the local Ollama model for suggestions. */
	void generate() {
		try {
			SearchTermProvider provider = new OllamaSearchTermProvider(
					System.getenv(OllamaSearchTermProvider.MODEL_VARIABLE));
			ModelSearchTerms.Request asked = request;
			// Runs off the JavaFX thread so a slow model does not freeze the window.
			Task<SearchTermProposal> task = new Task<>() {
				@Override
				protected SearchTermProposal call() throws Exception {
					return model.generate(asked, provider);
				}
			};
			task.setOnSucceeded(e -> {
				if (!view.isCurrent()) return;
				view.busy(false);
				showPending(task.getValue());
			});
			task.setOnFailed(e -> {
				if (!view.isCurrent()) return;
				view.busy(false);
				PageLayout.error(view.status, task.getException() instanceof Exception x
						? x
						: new IllegalStateException("The AI request failed."));
			});
			view.busy(true);
			Thread worker = new Thread(task, "search-term-suggestions");
			worker.setDaemon(true);
			worker.start();
			PageLayout.success(view.status, "Asking the local model for search terms...");
		} catch (Exception e) {
			PageLayout.error(view.status, e);
		}
	}

	/** Saves the page's list plus the checked suggestions, then reloads. */
	void save() {
		try {
			model.save(request, view.savedTerms(), view.acceptedSuggestions(),
					pending == null ? null : pending.id());
			load();
			PageLayout.success(view.status,
					"Search terms saved. Viewers can now find this lesson with them.");
		} catch (Exception e) {
			PageLayout.error(view.status, e);
		}
	}

	/** Rejects every suggestion; saved terms and hand edits stay. */
	void discard() {
		try {
			if (pending == null) throw new IllegalStateException("There are no suggestions to discard.");
			model.discard(pending.id());
			pending = null;
			view.clearReview();
			PageLayout.success(view.status, "Suggestions discarded. The saved search terms did not"
					+ " change.");
		} catch (Exception e) {
			PageLayout.error(view.status, e);
		}
	}

	private void showPending(SearchTermProposal proposal) {
		pending = proposal;
		view.showReview(proposal, model.suggestions(request, proposal));
		PageLayout.success(view.status, proposal.suggestedTerms().size()
				+ " new terms suggested. Review them, then Save or Discard.");
	}
}
