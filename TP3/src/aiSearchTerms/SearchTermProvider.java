package aiSearchTerms;

import entityClasses.RefinementContent;
import java.util.List;

/*******
 * <p> Title: SearchTermProvider Interface. </p>
 *
 * <p> Description: KAN-30 boundary for any AI tool that suggests search terms.  Takes KAN-31's
 * RefinementContent, which holds only public lesson fields, so private data cannot be sent.</p>
 *
 * <p> Tested by OllamaSearchTermProviderTest and SearchTermFeatureTest. </p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt515)
 *
 * @version 1.00	2026-12-01	Initial version for TP3 KAN-30
 *
 */
public interface SearchTermProvider {

	/**
	 * Suggests search terms for a lesson.
	 *
	 * @param lesson the lesson's public fields
	 * @param currentTerms the lesson's saved terms
	 * @return the raw, unvalidated suggested terms
	 * @throws Exception when the tool fails or its answer cannot be read
	 */
	List<String> suggest(RefinementContent lesson, List<String> currentTerms) throws Exception;

	/**
	 * Names the tool, stored with the review.
	 *
	 * @return the tool and model name
	 */
	String source();
}
