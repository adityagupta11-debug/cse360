package tp3Tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entityClasses.SearchTermList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*******
 * <p> Title: SearchTermListTest Class. </p>
 *
 * <p> Description: KAN-30 JUnit tests for every method of entityClasses.SearchTermList.</p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt515)
 *
 * @version 1.00	2026-12-01	Initial version for TP3 KAN-30
 *
 */
class SearchTermListTest {

	/** Validates normalize. */
	@Test
	void normalizeTrimsCollapsesAndLowers() {
		assertEquals("module path", SearchTermList.normalize("  Module \t  PATH \n"));
		assertEquals("", SearchTermList.normalize(null));
	}

	/** Validates checkTerm accepts realistic terms, including symbols. */
	@ParameterizedTest
	@ValueSource(strings = {"build path", "c++", "c#", "ci/cd", "node.js", "r&d", "o'reilly",
			"module_path", "2fa", "JavaFX"})
	void validTermsAreAccepted(String term) {
		assertEquals("", SearchTermList.checkTerm(term));
	}

	/** Validates checkTerm refuses separators, leading symbols and other characters. */
	@ParameterizedTest
	@ValueSource(strings = {"a,b", "a;b", "-flag", ".hidden", "100%", "<script>", "what?",
			"why:", "\"quoted\""})
	void invalidTermsAreRefused(String term) {
		assertFalse(SearchTermList.checkTerm(term).isEmpty(), term);
	}

	/** Validates checkTerm at lengths 1, 2, 50 and 51. */
	@Test
	void lengthBoundaries() {
		assertFalse(SearchTermList.checkTerm("a").isEmpty());
		assertEquals("", SearchTermList.checkTerm("ab"));
		assertEquals("", SearchTermList.checkTerm("a".repeat(50)));
		assertFalse(SearchTermList.checkTerm("a".repeat(51)).isEmpty());
		assertFalse(SearchTermList.checkTerm("   a   ").isEmpty());
	}

	/** Validates normalizeAll removes duplicates and keeps order. */
	@Test
	void normalizeAllRemovesDuplicatesInOrder() {
		assertEquals(List.of("eclipse", "module path", "jdk"),
				SearchTermList.normalizeAll(List.of("Eclipse", "module  path", "ECLIPSE", "jdk")));
		assertEquals(List.of(), SearchTermList.normalizeAll(null));
	}

	/** Validates normalizeAll refuses a list with an invalid term and names it. */
	@Test
	void normalizeAllRefusesAndNamesInvalidTerm() {
		var e = assertThrows(IllegalArgumentException.class,
				() -> SearchTermList.normalizeAll(List.of("eclipse", "100%")));
		assertTrue(e.getMessage().contains("100%"));
	}

	/** Validates normalizeAll accepts 25 terms and refuses 26. */
	@Test
	void tooManyTermsAreRefused() {
		List<String> terms = new ArrayList<>();
		for (int i = 0; i < 25; i++) terms.add("term" + i);
		assertEquals(25, SearchTermList.normalizeAll(terms).size());
		terms.add("term25");
		assertThrows(IllegalArgumentException.class, () -> SearchTermList.normalizeAll(terms));
	}

	/** Validates normalizeAll and toStored: the largest allowed list fits the column. */
	@Test
	void largestListFitsTheColumn() {
		List<String> terms = new ArrayList<>();
		for (int i = 0; i < 25; i++) terms.add(String.format("%02d", i) + "x".repeat(48));
		String stored = SearchTermList.toStored(SearchTermList.normalizeAll(terms));
		assertTrue(stored.length() <= SearchTermList.MAX_STORED_LENGTH, "" + stored.length());
	}

	/** Validates keepValid drops invalid terms and caps the list at 25. */
	@Test
	void keepValidDropsBadAiTerms() {
		assertEquals(List.of("eclipse", "jdk"),
				SearchTermList.keepValid(Arrays.asList("Eclipse", "x", null, "100%", "eclipse", "JDK")));
		List<String> many = new ArrayList<>();
		for (int i = 0; i < 40; i++) many.add("term" + i);
		assertEquals(25, SearchTermList.keepValid(many).size());
	}

	/** Validates toStored and fromStored round-trip. */
	@Test
	void storedFormRoundTrips() {
		List<String> terms = List.of("build path", "c++", "ci/cd");
		assertEquals("build path; c++; ci/cd", SearchTermList.toStored(terms));
		assertEquals(terms, SearchTermList.fromStored(SearchTermList.toStored(terms)));
		assertEquals(List.of(), SearchTermList.fromStored(null));
		assertEquals("", SearchTermList.toStored(List.of()));
	}

	/** Validates fromStored reads pre-KAN-30 text separated by commas or line breaks. */
	@Test
	void legacyTextStillLoads() {
		assertEquals(List.of("search synonym"), SearchTermList.fromStored("search synonym"));
		assertEquals(List.of("eclipse", "jdk", "module path"),
				SearchTermList.fromStored("Eclipse, JDK\nmodule path;;eclipse"));
	}

	/** Validates appearsIn ignores case and spacing. */
	@Test
	void appearsInIgnoresCaseAndSpacing() {
		String lesson = "Configure the Module  Path before running JavaFX.";
		assertTrue(SearchTermList.appearsIn("module path", lesson));
		assertTrue(SearchTermList.appearsIn("JAVAFX", lesson));
		assertFalse(SearchTermList.appearsIn("build path", lesson));
		assertFalse(SearchTermList.appearsIn("  ", lesson));
	}

	/** Validates combine keeps current terms first without duplicates. */
	@Test
	void combineKeepsCurrentTermsFirst() {
		assertEquals(List.of("eclipse", "jdk", "build path"),
				SearchTermList.combine(List.of("Eclipse", "jdk"), List.of("build path", "ECLIPSE")));
		assertEquals(List.of("jdk"), SearchTermList.combine(null, List.of("jdk")));
	}
}
