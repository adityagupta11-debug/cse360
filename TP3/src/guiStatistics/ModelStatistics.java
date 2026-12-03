package guiStatistics;

import database.Database;
import entityClasses.LessonStatistics;
import entityClasses.LessonsLearned;
import entityClasses.SharedStatistics;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/*******
 * <p> Title: ModelStatistics Class. </p>
 *
 * <p> Description: The Model of the Curator Statistics page (TP3 backlog item 6, Statistics
 * user stories ST1-ST3).  It prepares the list of lessons a Curator can combine, and passes
 * compute, save, share and hide requests to the Database.  It holds no connection and no
 * cached role: every call goes through Database methods that recheck the stored Curator role,
 * so a page left open after logout or role removal cannot read or change anything.</p>
 *
 * <p> "Same-kind" lessons (TEAM-M04) are lessons in the same category, because category is
 * the only classification every lesson is required to have.  They are listed first and can be
 * selected together; any other lesson can still be added by the Curator, who decides which
 * lessons are comparable.</p>
 *
 * <p> Tested by StatisticsFeatureTest.modelListsSameCategoryFirst,
 * modelPreselectsTheSavedSelection and modelRejectsNonCurators; the page that uses it by the
 * Statistics manual tests AG-M01 to AG-M05.</p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt545)
 *
 * @version 1.00	2026-12-02	Initial version for TP3 Statistics (backlog item 6)
 *
 */
public final class ModelStatistics {

	/*******
	 * <p> Title: Choice Record. </p>
	 *
	 * <p> Description: One lesson the Curator may include in the statistics.</p>
	 *
	 * @param id the lesson's identity
	 * @param title the lesson's title
	 * @param category the lesson's category
	 * @param author the contributor who added it
	 * @param sameCategory true when it has the same category as the lesson being reviewed
	 */
	public record Choice(int id, String title, String category, String author,
			boolean sameCategory) {

		/** @return the text shown beside the lesson's check box */
		@Override
		public String toString() {
			return title + "   |   " + category + "   |   " + author;
		}
	}

	/*******
	 * <p> Title: Page Record. </p>
	 *
	 * <p> Description: Everything the Statistics page shows when it opens.</p>
	 *
	 * @param lesson the lesson whose statistics are being prepared
	 * @param choices every lesson, same category first
	 * @param preselected the lessons checked when the page opens
	 * @param saved the statistics already saved for this lesson, or null
	 */
	public record Page(Choice lesson, List<Choice> choices, Set<Integer> preselected,
			SharedStatistics saved) {

		/** Copies the collections so the page state cannot be changed by a caller. */
		public Page {
			choices = List.copyOf(choices);
			preselected = Set.copyOf(preselected);
		}

		/**********
		 * <p> Method: Set&lt;Integer&gt; sameCategory() </p>
		 *
		 * <p> Description: The IDs selected by the "Select same category" button.</p>
		 *
		 * @return the IDs of every lesson in the reviewed lesson's category
		 */
		public Set<Integer> sameCategory() {
			Set<Integer> ids = new LinkedHashSet<>();
			for (Choice c : choices) if (c.sameCategory()) ids.add(c.id());
			return ids;
		}
	}

	private final Database database;

	/**********
	 * <p> Method: ModelStatistics(Database database) </p>
	 *
	 * <p> Description: Creates the model on the application's shared Database.</p>
	 *
	 * @param database the shared Database
	 */
	public ModelStatistics(Database database) {
		this.database = Objects.requireNonNull(database);
	}

	/**********
	 * <p> Method: Page load(int lessonId) </p>
	 *
	 * <p> Description: Checks the Curator role, then lists every lesson with the reviewed
	 * lesson's category first.  If statistics were saved before, the lessons they combined are
	 * preselected (minus any since deleted) so a Curator can recompute the same selection;
	 * otherwise only the reviewed lesson is preselected.</p>
	 *
	 * @param lessonId the lesson being reviewed
	 *
	 * @return the page contents
	 *
	 * @throws Exception if the caller is not a Curator, the lesson no longer exists, or the
	 *         database fails
	 */
	public Page load(int lessonId) throws Exception {
		// getAllLessons also serves Admins; statistics are a Curator feature, so check first.
		database.getAuthenticatedCuratorId();
		List<LessonsLearned> all = database.getAllLessons().getLessons();
		LessonsLearned target = null;
		for (LessonsLearned l : all) if (l.getLessonId() == lessonId) target = l;
		if (target == null)
			throw new IllegalArgumentException(
					"This lesson no longer exists. Return to all lessons and reload.");
		List<Choice> same = new ArrayList<>(), other = new ArrayList<>();
		for (LessonsLearned l : all) {
			boolean match = l.getCategory().equals(target.getCategory());
			(match ? same : other).add(new Choice(l.getLessonId(), l.getTitle(), l.getCategory(),
					l.getOwner(), match));
		}
		List<Choice> choices = new ArrayList<>(same);
		choices.addAll(other);
		Choice lesson = same.stream().filter(c -> c.id() == lessonId).findFirst().orElseThrow();

		SharedStatistics saved = database.getSavedLessonStatistics(lessonId);
		Set<Integer> preselected = new LinkedHashSet<>();
		preselected.add(lessonId);
		if (saved != null)
			for (Integer id : saved.includedLessonIds())
				if (choices.stream().anyMatch(c -> c.id() == id)) preselected.add(id);
		return new Page(lesson, choices, preselected, saved);
	}

	/**********
	 * <p> Method: LessonStatistics compute(Collection&lt;Integer&gt; lessonIds) </p>
	 *
	 * <p> Description: ST1/ST3.  Computes the statistics of the checked lessons.</p>
	 *
	 * @param lessonIds the checked lessons
	 *
	 * @return the statistics, including member hours
	 *
	 * @throws Exception if the caller is not a Curator, the selection is invalid, or the
	 *         database fails
	 */
	public LessonStatistics compute(Collection<Integer> lessonIds) throws Exception {
		return database.computeLessonStatistics(lessonIds);
	}

	/**********
	 * <p> Method: SharedStatistics save(int lessonId, Collection&lt;Integer&gt; lessonIds) </p>
	 *
	 * <p> Description: ST1/ST2.  Saves the statistics of exactly the lessons that were last
	 * computed against the reviewed lesson.</p>
	 *
	 * @param lessonId the reviewed lesson
	 * @param lessonIds the lessons that were computed
	 *
	 * @return the saved snapshot
	 *
	 * @throws Exception if the caller is not a Curator, the selection is invalid, or the
	 *         database fails
	 */
	public SharedStatistics save(int lessonId, Collection<Integer> lessonIds) throws Exception {
		return database.saveLessonStatistics(lessonId, lessonIds);
	}

	/**********
	 * <p> Method: SharedStatistics share(int lessonId, boolean visible) </p>
	 *
	 * <p> Description: ST2.  Shares the saved statistics with the contributor, or hides them.
	 * </p>
	 *
	 * @param lessonId the reviewed lesson
	 * @param visible true to share, false to hide
	 *
	 * @return the snapshot with its new visibility
	 *
	 * @throws Exception if the caller is not a Curator, nothing is saved, or the database fails
	 */
	public SharedStatistics share(int lessonId, boolean visible) throws Exception {
		return database.setLessonStatisticsVisible(lessonId, visible);
	}
}
