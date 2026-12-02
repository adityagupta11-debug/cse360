package guiStatistics;

import entityClasses.LessonStatistics;
import entityClasses.SharedStatistics;
import guiTp3Support.PageLayout;
import java.util.List;
import java.util.Set;

/*******
 * <p> Title: ControllerStatistics Class. </p>
 *
 * <p> Description: The Controller of the Curator Statistics page (TP3 backlog item 6).  It
 * turns each button press into one ModelStatistics call and shows the outcome on the
 * ViewStatistics page.  Every failure is caught and shown in the status line with the
 * Model's message (for example "Sign in with an active Curator account."), and the Curator's
 * selection is kept, so a refused or failed request never loses work.</p>
 *
 * <p> The controller remembers which lessons were last computed (lastComputed).  Save sends
 * exactly that list, never the current check boxes, and any check-box change forgets it and
 * disables Save.  Without this, a Curator could compute one selection, tick another lesson,
 * and save numbers that were never on screen.</p>
 *
 * <p> How it is tested: each Model call it makes is tested by StatisticsFeatureTest; the
 * button-to-result behaviour by manual tests AG-M01 to AG-M05.</p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt545)
 *
 * @version 1.00	2026-12-02	Initial version for TP3 Statistics (backlog item 6)
 *
 */
public final class ControllerStatistics {

	private final ModelStatistics model;
	private final ViewStatistics view;
	private ModelStatistics.Page page;
	private List<Integer> lastComputed;	// The selection whose results are on screen, or null

	/**********
	 * <p> Method: ControllerStatistics(ModelStatistics model, ViewStatistics view) </p>
	 *
	 * @param model the page's model
	 * @param view the page this controller updates
	 */
	public ControllerStatistics(ModelStatistics model, ViewStatistics view) {
		this.model = model;
		this.view = view;
	}

	/**********
	 * <p> Method: void load() </p>
	 *
	 * <p> Description: Loads the lesson list and saved statistics.  If the caller is no longer
	 * a Curator or the lesson is gone, every action is disabled and the reason is shown.</p>
	 */
	public void load() {
		try {
			page = model.load(view.lessonId);
			view.populate(page, this::selectionChanged);
			view.clearResults("Choose the lessons to combine, then Compute statistics.");
			view.showSaved(page.saved());
		} catch (Exception e) {
			view.disableAll();
			view.clearResults("Statistics are unavailable.");
			PageLayout.error(view.status, e);
		}
	}

	/** <p> Method: void selectSameCategory() </p> <p> Description: Checks every lesson in the
	 * reviewed lesson's category (TEAM-M04 "same-kind lessons"). </p> */
	public void selectSameCategory() {
		if (page != null) view.select(page.sameCategory());
	}

	/** <p> Method: void selectOnlyThis() </p> <p> Description: Checks only the reviewed lesson.
	 * </p> */
	public void selectOnlyThis() {
		view.select(Set.of(view.lessonId));
	}

	/**********
	 * <p> Method: void selectionChanged() </p>
	 *
	 * <p> Description: Called on every check-box change.  Results on screen no longer match
	 * the selection, so they are cleared and Save is disabled until Compute is pressed.</p>
	 */
	void selectionChanged() {
		if (lastComputed != null && !lastComputed.equals(view.selected())) {
			lastComputed = null;
			view.clearResults("The selection changed. Compute statistics again before saving.");
		}
	}

	/**********
	 * <p> Method: void compute() </p>
	 *
	 * <p> Description: ST1/ST3.  Computes and shows the statistics of the checked lessons.</p>
	 */
	public void compute() {
		try {
			List<Integer> ids = view.selected();
			LessonStatistics result = model.compute(ids);
			lastComputed = ids;
			view.showResults(result);
			PageLayout.success(view.status, result.attempts() == 0
					? "Computed. These lessons have no experiences, so there is nothing to save."
					: "Statistics computed. Review them, then choose Save statistics to keep them.");
		} catch (Exception e) {
			PageLayout.error(view.status, e);
		}
	}

	/**********
	 * <p> Method: void save() </p>
	 *
	 * <p> Description: ST1/ST2.  Saves the statistics of the last computed selection.</p>
	 */
	public void save() {
		try {
			if (lastComputed == null)
				throw new IllegalStateException("Compute statistics before saving them.");
			SharedStatistics saved = model.save(view.lessonId, lastComputed);
			view.showSaved(saved);
			PageLayout.success(view.status, saved.visible()
					? "Statistics saved. The contributor can already see them; choose Hide to stop."
					: "Statistics saved. They are hidden until you choose Share with contributor.");
		} catch (Exception e) {
			PageLayout.error(view.status, e);
		}
	}

	/**********
	 * <p> Method: void share(boolean visible) </p>
	 *
	 * <p> Description: ST2.  Shares the saved statistics with the contributor, or hides them.
	 * </p>
	 *
	 * @param visible true to share, false to hide
	 */
	public void share(boolean visible) {
		try {
			view.showSaved(model.share(view.lessonId, visible));
			PageLayout.success(view.status, visible
					? "Shared. The contributor now sees these statistics on their lesson."
					: "Hidden. The contributor no longer sees these statistics.");
		} catch (Exception e) {
			PageLayout.error(view.status, e);
		}
	}
}
