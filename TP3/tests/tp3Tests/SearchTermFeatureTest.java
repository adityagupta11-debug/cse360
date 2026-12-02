package tp3Tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import aiSearchTerms.SearchTermProvider;
import database.Database;
import entityClasses.RefinementContent;
import entityClasses.SearchTermProposal;
import entityClasses.ViewerLesson;
import guiSearchTerms.ModelSearchTerms;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*******
 * <p> Title: SearchTermFeatureTest Class. </p>
 *
 * <p> Description: KAN-30 acceptance tests for Database.getSearchTerms,
 * createSearchTermProposal, getSearchTermProposal, saveSearchTerms and
 * discardSearchTermProposal (and so SearchTermServices), and every method of ModelSearchTerms.
 * Each test uses its own FeatureFixture database with carol (Curator) signed in.  AI tools are
 * replaced by labeled fixture providers.</p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt515)
 *
 * @version 1.00	2026-12-01	Initial version for TP3 KAN-30
 *
 */
class SearchTermFeatureTest extends FeatureFixture {

	private static final String FIXTURE = "JUnit fixture (not a live AI model)";

	// Not in Alice's lesson text, so only a saved search term can make it match.
	private static final String NEW_WORD = "classpath";

	private ModelSearchTerms model() {
		return new ModelSearchTerms(db);
	}

	private SearchTermProposal propose(List<String> terms) throws Exception {
		return db.createSearchTermProposal(aliceLesson, db.getAuthenticatedCuratorId(),
				db.getSearchTerms(aliceLesson), terms, FIXTURE);
	}

	private List<Integer> viewerSearch(String query) throws Exception {
		login("vera");
		List<Integer> ids = db.searchViewerLessons(query).stream().map(ViewerLesson::id).toList();
		login("carol");
		return ids;
	}

	private int reviewRows() throws Exception {
		try (Connection c = DriverManager.getConnection(url, "sa", "");
				Statement s = c.createStatement();
				ResultSet r = s.executeQuery("SELECT COUNT(*) FROM lessonSearchTermReviewDB")) {
			r.next();
			return r.getInt(1);
		}
	}

	/** Validates createSearchTermProposal stores a PENDING review without changing terms. */
	@Test
	void proposalDoesNotChangeSavedTerms() throws Exception {
		var p = propose(List.of(NEW_WORD, "Build Path"));
		assertEquals(SearchTermProposal.PENDING, p.status());
		assertEquals(List.of(NEW_WORD, "build path"), p.suggestedTerms());
		assertEquals(List.of(), db.getSearchTerms(aliceLesson));
		assertEquals(List.of(), viewerSearch(NEW_WORD));
	}

	/** Validates ModelSearchTerms.prepare and getSearchTermProposal. */
	@Test
	void pastedAnswerBecomesPendingReview() throws Exception {
		var request = model().load(aliceLesson);
		var p = model().prepare(request, "{\"terms\": [\"classpath\", \"openjfx\"]}", "ChatGPT");
		assertEquals(List.of(NEW_WORD, "openjfx"), p.suggestedTerms());
		assertEquals("Pasted from: ChatGPT", p.source());
		assertEquals(p, db.getSearchTermProposal(p.id()));
	}

	/** Validates ModelSearchTerms.prepare requires the AI tool's name. */
	@Test
	void toolNameIsRequired() throws Exception {
		var request = model().load(aliceLesson);
		assertThrows(IllegalArgumentException.class,
				() -> model().prepare(request, "classpath", "  "));
		assertEquals(0, reviewRows());
	}

	/** Validates ModelSearchTerms.save and saveSearchTerms make a Viewer search find the lesson. */
	@Test
	void savedTermsAreSearchableByViewers() throws Exception {
		assertEquals(List.of(), viewerSearch(NEW_WORD));
		var request = model().load(aliceLesson);
		var p = model().prepare(request, "classpath\nopenjfx\nweather", "ChatGPT");
		model().save(request, request.savedTerms(), List.of(NEW_WORD, "openjfx"), p.id());
		assertEquals(List.of(NEW_WORD, "openjfx"), db.getSearchTerms(aliceLesson));
		assertEquals(List.of(aliceLesson), viewerSearch(NEW_WORD));
		assertEquals(List.of(), viewerSearch("weather"));
		var done = db.getSearchTermProposal(p.id());
		assertEquals(SearchTermProposal.SAVED, done.status());
		assertEquals(List.of(NEW_WORD, "openjfx"), done.savedTerms());
	}

	/** Validates saveSearchTerms keeps the Curator's private notes. */
	@Test
	void saveKeepsPrivateNotes() throws Exception {
		db.setCuratorData(aliceLesson, "PRIVATE_NOTE for the instructional team", "eclipse");
		db.saveSearchTerms(aliceLesson, List.of("eclipse"), List.of("eclipse", NEW_WORD), null);
		assertEquals("PRIVATE_NOTE for the instructional team", db.getCuratorNotes(aliceLesson));
		assertEquals(List.of("eclipse", NEW_WORD), db.getSearchTerms(aliceLesson));
	}

	/** Validates ModelSearchTerms.save without an AI review. */
	@Test
	void manualEditWithoutAiIsSaved() throws Exception {
		var request = model().load(aliceLesson);
		model().save(request, List.of("Run Configuration"), List.of(), null);
		assertEquals(List.of("run configuration"), db.getSearchTerms(aliceLesson));
		assertEquals(0, reviewRows());
	}

	/** Validates ModelSearchTerms.discard and discardSearchTermProposal. */
	@Test
	void discardLeavesTermsUntouched() throws Exception {
		db.saveSearchTerms(aliceLesson, List.of(), List.of("eclipse"), null);
		var p = propose(List.of(NEW_WORD));
		model().discard(p.id());
		assertEquals(List.of("eclipse"), db.getSearchTerms(aliceLesson));
		var done = db.getSearchTermProposal(p.id());
		assertEquals(SearchTermProposal.DISCARDED, done.status());
		assertEquals(List.of(), done.savedTerms());
	}

	/** Validates saveSearchTerms and discardSearchTermProposal refuse a decided review. */
	@Test
	void alreadyReviewedCannotBeUsedAgain() throws Exception {
		var p = propose(List.of(NEW_WORD));
		db.discardSearchTermProposal(p.id());
		assertThrows(IllegalStateException.class,
				() -> db.saveSearchTerms(aliceLesson, List.of(), List.of(NEW_WORD), p.id()));
		assertThrows(IllegalStateException.class, () -> db.discardSearchTermProposal(p.id()));
		assertEquals(List.of(), db.getSearchTerms(aliceLesson));
	}

	/** Validates saveSearchTerms refuses an unchanged list. */
	@Test
	void unchangedListIsRefused() throws Exception {
		db.saveSearchTerms(aliceLesson, List.of(), List.of("eclipse"), null);
		assertThrows(IllegalArgumentException.class,
				() -> db.saveSearchTerms(aliceLesson, List.of("eclipse"), List.of("Eclipse"), null));
	}

	/** Validates saved terms and the review survive a database restart. */
	@Test
	void savedTermsSurviveRestart() throws Exception {
		var p = propose(List.of(NEW_WORD));
		db.saveSearchTerms(aliceLesson, List.of(), List.of(NEW_WORD), p.id());
		db.closeConnection();
		db = new Database(url);
		db.connectToDatabase();
		assertEquals(List.of(aliceLesson), viewerSearch(NEW_WORD));
		assertEquals(SearchTermProposal.SAVED, db.getSearchTermProposal(p.id()).status());
	}

	/** Validates every KAN-30 operation and ModelSearchTerms.load refuse non-Curators. */
	@ParameterizedTest
	@ValueSource(strings = {"alice", "vera", "admin"})
	void onlyCuratorsMayUseSearchTerms(String name) throws Exception {
		int carol = db.getAuthenticatedCuratorId();
		login(name);
		assertThrows(SecurityException.class, () -> db.getSearchTerms(aliceLesson));
		assertThrows(SecurityException.class, () -> db.createSearchTermProposal(aliceLesson, carol,
				List.of(), List.of(NEW_WORD), FIXTURE));
		assertThrows(SecurityException.class,
				() -> db.saveSearchTerms(aliceLesson, List.of(), List.of(NEW_WORD), null));
		assertThrows(SecurityException.class, () -> model().load(aliceLesson));
	}

	/** Validates getSearchTermProposal, saveSearchTerms and discard refuse another Curator. */
	@Test
	void otherCuratorCannotSeeOrSaveReview() throws Exception {
		var p = propose(List.of(NEW_WORD));
		login("secondCurator");
		assertThrows(SecurityException.class, () -> db.getSearchTermProposal(p.id()));
		assertThrows(SecurityException.class,
				() -> db.saveSearchTerms(aliceLesson, List.of(), List.of(NEW_WORD), p.id()));
		assertThrows(SecurityException.class, () -> db.discardSearchTermProposal(p.id()));
		assertEquals(List.of(), db.getSearchTerms(aliceLesson));
	}

	/** Validates saveSearchTerms rechecks logout and a removed Curator role. */
	@Test
	void logoutAndRoleRevocationAreRechecked() throws Exception {
		var p = propose(List.of(NEW_WORD));
		db.clearAuthenticatedSession();
		assertThrows(SecurityException.class,
				() -> db.saveSearchTerms(aliceLesson, List.of(), List.of(NEW_WORD), p.id()));
		login("carol");
		sql("UPDATE userDB SET curatorRole=FALSE WHERE userName='carol'");
		assertThrows(SecurityException.class,
				() -> db.saveSearchTerms(aliceLesson, List.of(), List.of(NEW_WORD), p.id()));
	}

	/** Validates ModelSearchTerms.save and prepare refuse stale terms and roll back. */
	@Test
	void staleTermsAreNotOverwritten() throws Exception {
		var request = model().load(aliceLesson);
		var p = model().prepare(request, NEW_WORD, "ChatGPT");
		login("secondCurator");
		db.saveSearchTerms(aliceLesson, List.of(), List.of("eclipse"), null);
		login("carol");
		assertThrows(IllegalStateException.class,
				() -> model().save(request, List.of(), List.of(NEW_WORD), p.id()));
		assertEquals(List.of("eclipse"), db.getSearchTerms(aliceLesson));
		assertEquals(SearchTermProposal.PENDING, db.getSearchTermProposal(p.id()).status());
		assertThrows(IllegalStateException.class, () -> model().prepare(request, "openjfx", "ChatGPT"));
	}

	/** Validates saveSearchTerms saves nothing when one term is invalid. */
	@Test
	void invalidFinalTermSavesNothing() throws Exception {
		var p = propose(List.of(NEW_WORD));
		var e = assertThrows(IllegalArgumentException.class, () -> db.saveSearchTerms(aliceLesson,
				List.of(), List.of(NEW_WORD, "100%"), p.id()));
		assertTrue(e.getMessage().contains("100%"));
		assertEquals(List.of(), db.getSearchTerms(aliceLesson));
		assertEquals(SearchTermProposal.PENDING, db.getSearchTermProposal(p.id()).status());
	}

	/** Validates saveSearchTerms refuses a review from another lesson. */
	@Test
	void reviewForAnotherLessonIsRefused() throws Exception {
		var p = propose(List.of(NEW_WORD));
		assertThrows(IllegalArgumentException.class,
				() -> db.saveSearchTerms(bobLesson, List.of(), List.of(NEW_WORD), p.id()));
		assertEquals(List.of(), db.getSearchTerms(bobLesson));
	}

	/** Validates getSearchTerms reports a deleted lesson. */
	@Test
	void deletedLessonIsReported() throws Exception {
		sql("DELETE FROM lessonDB WHERE id=" + aliceLesson);
		var e = assertThrows(IllegalArgumentException.class, () -> db.getSearchTerms(aliceLesson));
		assertTrue(e.getMessage().contains("no longer exists"));
	}

	/** Validates createSearchTermProposal drops invalid and already-saved suggestions. */
	@Test
	void suggestionsAlreadySavedAreDropped() throws Exception {
		db.saveSearchTerms(aliceLesson, List.of(), List.of("eclipse"), null);
		var p = propose(List.of("ECLIPSE", "x", "100%", NEW_WORD));
		assertEquals(List.of(NEW_WORD), p.suggestedTerms());
	}

	/** Validates createSearchTermProposal refuses an answer with no new, valid term. */
	@Test
	void noNewValidSuggestionIsRefused() throws Exception {
		db.saveSearchTerms(aliceLesson, List.of(), List.of("eclipse"), null);
		assertThrows(IllegalArgumentException.class, () -> propose(List.of("eclipse", "x")));
		assertEquals(0, reviewRows());
	}

	/** Validates ModelSearchTerms.generate stores the provider's terms and source. */
	@Test
	void providerSuggestionsBecomePendingReview() throws Exception {
		SearchTermProvider fixture = new SearchTermProvider() {
			public List<String> suggest(RefinementContent lesson, List<String> current) {
				return List.of(NEW_WORD, "OpenJFX");
			}

			public String source() {
				return FIXTURE;
			}
		};
		var p = model().generate(model().load(aliceLesson), fixture);
		assertEquals(List.of(NEW_WORD, "openjfx"), p.suggestedTerms());
		assertEquals(FIXTURE, p.source());
	}

	/** Validates ModelSearchTerms.generate changes nothing when the provider fails. */
	@Test
	void providerFailureChangesNothing() throws Exception {
		SearchTermProvider broken = new SearchTermProvider() {
			public List<String> suggest(RefinementContent lesson, List<String> current) {
				throw new IllegalStateException("fixture: service unavailable");
			}

			public String source() {
				return FIXTURE;
			}
		};
		var request = model().load(aliceLesson);
		assertThrows(IllegalStateException.class, () -> model().generate(request, broken));
		assertEquals(0, reviewRows());
		assertEquals(List.of(), db.getSearchTerms(aliceLesson));
	}

	/** Validates ModelSearchTerms.generate refuses a session switched before or during the call. */
	@Test
	void changedSessionStopsGeneration() throws Exception {
		var request = model().load(aliceLesson);
		AtomicBoolean asked = new AtomicBoolean();
		SearchTermProvider recorder = new SearchTermProvider() {
			public List<String> suggest(RefinementContent lesson, List<String> current) {
				asked.set(true);
				return List.of(NEW_WORD);
			}

			public String source() {
				return FIXTURE;
			}
		};
		login("secondCurator");
		assertThrows(SecurityException.class, () -> model().generate(request, recorder));
		assertFalse(asked.get(), "the AI tool must not be called for a switched session");

		login("carol");
		SearchTermProvider switcher = new SearchTermProvider() {
			public List<String> suggest(RefinementContent lesson, List<String> current) {
				login("secondCurator");
				return List.of(NEW_WORD);
			}

			public String source() {
				return FIXTURE;
			}
		};
		assertThrows(SecurityException.class, () -> model().generate(request, switcher));
		assertEquals(0, reviewRows());
	}

	/** Validates ModelSearchTerms.suggestions marks terms already in the lesson. */
	@Test
	void termsAlreadyInLessonAreMarked() throws Exception {
		var request = model().load(aliceLesson);
		var p = model().prepare(request, "module path, classpath, ECLIPSE", "ChatGPT");
		var shown = model().suggestions(request, p);
		assertEquals(List.of(
				new ModelSearchTerms.Suggestion("module path", true),
				new ModelSearchTerms.Suggestion(NEW_WORD, false),
				new ModelSearchTerms.Suggestion("eclipse", true)), shown);
	}

	/** Validates ModelSearchTerms.prompt uses the loaded lesson and saved terms. */
	@Test
	void modelPromptUsesLoadedLesson() throws Exception {
		db.saveSearchTerms(aliceLesson, List.of(), List.of("openjfx"), null);
		var request = model().load(aliceLesson);
		String prompt = model().prompt(request);
		assertTrue(prompt.contains("JavaFX launch configuration"));
		assertTrue(prompt.contains("\"existingSearchTerms\":[\"openjfx\"]"));
	}
}
