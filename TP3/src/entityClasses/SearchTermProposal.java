package entityClasses;

import java.util.List;

/*******
 * <p> Title: SearchTermProposal Record. </p>
 *
 * <p> Description: KAN-30 AI-suggested search terms awaiting or after a Curator's review,
 * stored in lessonSearchTermReviewDB.</p>
 *
 * <p> Tested by SearchTermFeatureTest. </p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @param id the review's UUID
 * @param lessonId the lesson
 * @param originalTerms the saved terms when the suggestion was made
 * @param suggestedTerms the valid, new suggested terms
 * @param source the AI tool that suggested them
 * @param status PENDING, SAVED or DISCARDED
 * @param savedTerms the list saved by the Curator, or empty
 *
 * @author Aditya Gupta (agupt515)
 *
 * @version 1.00	2026-12-01	Initial version for TP3 KAN-30
 *
 */
public record SearchTermProposal(
		String id,
		int lessonId,
		List<String> originalTerms,
		List<String> suggestedTerms,
		String source,
		String status,
		List<String> savedTerms) {

	/** Not yet reviewed. */
	public static final String PENDING = "PENDING";

	/** The Curator saved a final list. */
	public static final String SAVED = "SAVED";

	/** The Curator rejected every suggestion. */
	public static final String DISCARDED = "DISCARDED";

	/** Copies the lists so a proposal cannot be changed after it is read. */
	public SearchTermProposal {
		originalTerms = List.copyOf(originalTerms);
		suggestedTerms = List.copyOf(suggestedTerms);
		savedTerms = List.copyOf(savedTerms);
	}
}
