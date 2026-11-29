package guiRefinement;

import aiRefinement.*;
import entityClasses.*;
import guiTp3Support.PageLayout;
import javafx.concurrent.Task;

/**
 * KAN-31 controller keeps AI generation off the FX thread and requires an explicit review. Tested
 * by Tp3WindowTests.viewerAndRefinementWorkflow; provider errors by OllamaProviderTest.
 *
 * @author Kanish Garg
 */
public final class ControllerRefinement {
  private final ModelRefinement model;
  private final ViewRefinement view;
  private ModelRefinement.Request request;
  private RefinementProposal pending;

  public ControllerRefinement(ModelRefinement model, ViewRefinement view) {
    this.model = model;
    this.view = view;
  }

  public void load() {
    try {
      request = model.load(view.lessonId);
      view.populate(request.original());
      view.enableEntry();
    } catch (Exception e) {
      view.disableEntry();
      PageLayout.error(view.status, e);
    }
  }

  public void prompt() {
    try {
      request = model.load(view.lessonId);
      view.populate(request.original());
      javafx.scene.input.ClipboardContent content = new javafx.scene.input.ClipboardContent();
      content.putString(RefinementPrompt.build(request.original()));
      javafx.scene.input.Clipboard.getSystemClipboard().setContent(content);
      PageLayout.success(
          view.status,
          "Prompt copied. Use your chosen AI tool, then paste the proposed wording and name the"
              + " source.");
    } catch (Exception e) {
      PageLayout.error(view.status, e);
    }
  }

  public void prepare() {
    try {
      if (request == null) throw new IllegalStateException("Reload an available lesson first.");
      pending = model.prepare(request, view.candidate(), "Manual AI input: " + view.sourceName());
      view.review(pending);
      PageLayout.success(
          view.status, "Suggestion ready. Compare the wording, then explicitly Apply or Discard.");
    } catch (Exception e) {
      PageLayout.error(view.status, e);
    }
  }

  public void generate() {
    try {
      var current = model.load(view.lessonId);
      String modelName = System.getenv("TP3_OLLAMA_MODEL");
      RefinementProvider provider = new OllamaRefinementProvider(modelName);
      view.disableEntry();
      Task<RefinementProposal> task =
          new Task<>() {
            protected RefinementProposal call() throws Exception {
              return model.generate(current, provider);
            }
          };
      task.setOnSucceeded(
          e -> {
            if (view.isCurrent()) {
              request = current;
              pending = task.getValue();
              view.populate(current.original());
              view.review(pending);
              PageLayout.success(
                  view.status, "Local AI suggestion ready. Review it before applying.");
            }
          });
      task.setOnFailed(
          e -> {
            if (view.isCurrent()) {
              view.enableEntry();
              PageLayout.error(
                  view.status,
                  task.getException() instanceof Exception x
                      ? x
                      : new IllegalStateException("AI generation failed."));
            }
          });
      Thread worker = new Thread(task, "lesson-refinement");
      worker.setDaemon(true);
      worker.start();
      PageLayout.success(view.status, "Generating with the configured local model...");
    } catch (Exception e) {
      PageLayout.error(view.status, e);
    }
  }

  public void decide(boolean apply) {
    try {
      if (pending == null) throw new IllegalStateException("Prepare a suggestion first.");
      if (apply) model.apply(pending.id());
      else model.discard(pending.id());
      pending = null;
      load();
      PageLayout.success(
          view.status,
          apply
              ? "Reviewed wording applied. Original ownership and locks were preserved."
              : "Suggestion discarded. Lesson wording was not changed.");
    } catch (Exception e) {
      PageLayout.error(view.status, e);
    }
  }
}
