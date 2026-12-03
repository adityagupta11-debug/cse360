package guiSearchTerms;

import aiSearchTerms.SearchTermPrompt;
import aiSearchTerms.SearchTermProvider;
import database.Database;
import entityClasses.RefinementContent;
import entityClasses.SearchTermList;
import entityClasses.SearchTermProposal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/*******
 * <p> Title: ModelSearchTerms Class. </p>
 *
 * <p> Description: KAN-30 Model for the Curator's Search terms page: loads the lesson, turns
 * AI answers into pending reviews, and saves or discards them.  The Database is passed in so
 * tests can use a private database.</p>
 *
 * <p> Tested by SearchTermFeatureTest. </p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt515)
 *
 * @version 1.00	2026-12-01	Initial version for TP3 KAN-30
 *
 */
public final class ModelSearchTerms {

	/**
	 * What the page loaded; sent back with every later step so stale or switched sessions are
	 * refused.
	 *
	 * @param lessonId the lesson
	 * @param curatorId the Curator who loaded the page
	 * @param lesson the lesson's public fields
	 * @param savedTerms the saved terms when loaded
	 */
	public record Request(int lessonId, int curatorId, RefinementContent lesson,
			List<String> savedTerms) {
		/** Copies the list. */
		public Request {
			savedTerms = List.copyOf(savedTerms);
		}
	}

	/**
	 * A suggested term as shown on the page.
	 *
	 * @param term the normalized term
	 * @param alreadyInLesson true when the lesson text already contains it
	 */
	public record Suggestion(String term, boolean alreadyInLesson) {
	}

	private final Database database;


	/*******
	 * <p> Method: ModelSearchTerms(Database database) </p>
	 *
	 * <p> Description: Creates the Model.</p>
	 *
	 * @param database the application or test database
	 */
	public ModelSearchTerms(Database database) {
		this.database = Objects.requireNonNull(database);
	}


	/*******
	 * <p> Method: Request load(int lessonId) </p>
	 *
	 * <p> Description: Reads the lesson and its saved terms for the signed-in Curator.</p>
	 *
	 * @param lessonId the lesson
	 *
	 * @return the loaded request
	 *
	 * @throws Exception when the session is not a Curator or the lesson is gone
	 *
	 * <p> Tested by SearchTermFeatureTest.onlyCuratorsMayUseSearchTerms. </p>
	 */
	public Request load(int lessonId) throws Exception {
		int curator = database.getAuthenticatedCuratorId();
		return new Request(lessonId, curator, database.getRefinementContent(lessonId),
				database.getSearchTerms(lessonId));
	}


	/*******
	 * <p> Method: String prompt(Request request) </p>
	 *
	 * <p> Description: Returns the AI prompt for the loaded lesson.</p>
	 *
	 * @param request what the page loaded
	 *
	 * @return the prompt text
	 *
	 * <p> Tested by SearchTermFeatureTest.modelPromptUsesLoadedLesson. </p>
	 */
	public String prompt(Request request) {
		return SearchTermPrompt.build(request.lesson(), request.savedTerms());
	}


	/*******
	 * <p> Method: SearchTermProposal prepare(Request request, String pastedAnswer,
	 * String toolName) </p>
	 *
	 * <p> Description: Turns a pasted AI answer into a pending review.</p>
	 *
	 * @param request what the page loaded
	 * @param pastedAnswer the AI answer
	 * @param toolName the AI tool used (required)
	 *
	 * @return the PENDING proposal
	 *
	 * @throws Exception when the answer or tool name is unusable, or the session or terms changed
	 *
	 * <p> Tested by SearchTermFeatureTest.pastedAnswerBecomesPendingReview and
	 * toolNameIsRequired. </p>
	 */
	public SearchTermProposal prepare(Request request, String pastedAnswer, String toolName)
			throws Exception {
		if (toolName == null || toolName.isBlank())
			throw new IllegalArgumentException("Name the AI tool that produced the pasted answer.");
		List<String> raw = SearchTermPrompt.parse(pastedAnswer);
		return database.createSearchTermProposal(request.lessonId(), request.curatorId(),
				request.savedTerms(), raw, "Pasted from: " + toolName.strip());
	}


	/*******
	 * <p> Method: SearchTermProposal generate(Request request, SearchTermProvider provider) </p>
	 *
	 * <p> Description: Asks an AI provider for terms and stores them as a pending review.</p>
	 *
	 * @param request what the page loaded
	 * @param provider the AI tool
	 *
	 * @return the PENDING proposal
	 *
	 * @throws Exception when the session changed, the provider failed, or no usable term returned
	 *
	 * <p> Tested by SearchTermFeatureTest.providerSuggestionsBecomePendingReview,
	 * changedSessionStopsGeneration and providerFailureChangesNothing. </p>
	 */
	public SearchTermProposal generate(Request request, SearchTermProvider provider)
			throws Exception {
		// Checked before calling the tool so a switched session never sends the lesson out.
		if (database.getAuthenticatedCuratorId() != request.curatorId())
			throw new SecurityException("Reload this lesson with the current account.");
		List<String> raw = provider.suggest(request.lesson(), request.savedTerms());
		return database.createSearchTermProposal(request.lessonId(), request.curatorId(),
				request.savedTerms(), raw, provider.source());
	}


	/*******
	 * <p> Method: List&lt;Suggestion&gt; suggestions(Request request,
	 * SearchTermProposal proposal) </p>
	 *
	 * <p> Description: Lists the suggestions, marking those already in the lesson text.</p>
	 *
	 * @param request what the page loaded
	 * @param proposal the pending review
	 *
	 * @return one Suggestion per suggested term
	 *
	 * <p> Tested by SearchTermFeatureTest.termsAlreadyInLessonAreMarked. </p>
	 */
	public List<Suggestion> suggestions(Request request, SearchTermProposal proposal) {
		RefinementContent l = request.lesson();
		String text = String.join(" ", l.title(), l.category(), l.situation(), l.lessonText());
		List<Suggestion> result = new ArrayList<>();
		for (String term : proposal.suggestedTerms())
			result.add(new Suggestion(term, SearchTermList.appearsIn(term, text)));
		return result;
	}


	/*******
	 * <p> Method: void save(Request request, List&lt;String&gt; keptTerms,
	 * List&lt;String&gt; acceptedSuggestions, String proposalId) </p>
	 *
	 * <p> Description: Saves the kept terms followed by the accepted suggestions.</p>
	 *
	 * @param request what the page loaded
	 * @param keptTerms the terms in the page's list
	 * @param acceptedSuggestions the checked suggestions
	 * @param proposalId the pending review, or null
	 *
	 * @throws Exception when a term is invalid, nothing changed, or the review or terms are stale
	 *
	 * <p> Tested by SearchTermFeatureTest.savedTermsAreSearchableByViewers and
	 * manualEditWithoutAiIsSaved. </p>
	 */
	public void save(Request request, List<String> keptTerms, List<String> acceptedSuggestions,
			String proposalId) throws Exception {
		database.saveSearchTerms(request.lessonId(), request.savedTerms(),
				SearchTermList.combine(keptTerms, acceptedSuggestions), proposalId);
	}


	/*******
	 * <p> Method: void discard(String proposalId) </p>
	 *
	 * <p> Description: Rejects every suggestion in a pending review.</p>
	 *
	 * @param proposalId the pending review
	 *
	 * @throws Exception when the review is not this Curator's or was already decided
	 *
	 * <p> Tested by SearchTermFeatureTest.discardLeavesTermsUntouched. </p>
	 */
	public void discard(String proposalId) throws Exception {
		database.discardSearchTermProposal(proposalId);
	}
}
