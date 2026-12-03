package entityClasses;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/*******
 * <p> Title: SearchTermList Class. </p>
 *
 * <p> Description: KAN-30 rules for curator search terms: 2 to 50 characters, starting with a
 * letter or digit, lower case, unique, at most 25 per lesson, stored as one string in
 * lessonCuratorDB.searchTerms.</p>
 *
 * <p> Tested by SearchTermListTest. </p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt515)
 *
 * @version 1.00	2026-12-01	Initial version for TP3 KAN-30
 *
 */
public final class SearchTermList {

	/** The shortest allowed search term, in characters. */
	public static final int MIN_TERM_LENGTH = 2;

	/** The longest allowed search term, in characters. */
	public static final int MAX_TERM_LENGTH = 50;

	/** The largest number of search terms one lesson may have. */
	public static final int MAX_TERMS = 25;

	/** The size of the lessonCuratorDB.searchTerms column. */
	public static final int MAX_STORED_LENGTH = 2000;

	/** The text placed between stored terms. */
	public static final String SEPARATOR = "; ";

	// Comma, semicolon and line breaks are excluded because they separate stored terms.
	private static final Pattern VALID_TERM =
			Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N} .+#/&'_-]*");

	private SearchTermList() {
	}


	/*******
	 * <p> Method: String normalize(String term) </p>
	 *
	 * <p> Description: Trims the term, collapses white space and converts it to lower case.</p>
	 *
	 * @param term the term; may be null
	 *
	 * @return the normalized term, or "" for null
	 *
	 * <p> Tested by SearchTermListTest.normalizeTrimsCollapsesAndLowers. </p>
	 */
	public static String normalize(String term) {
		if (term == null) return "";
		// Locale.ROOT so the same term is stored identically on every computer (e.g. Turkish "I").
		return term.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
	}


	/*******
	 * <p> Method: String checkTerm(String term) </p>
	 *
	 * <p> Description: Checks one term against the rules.</p>
	 *
	 * @param term the term to check
	 *
	 * @return "" when valid; otherwise an error message naming the term
	 *
	 * <p> Tested by SearchTermListTest.validTermsAreAccepted, invalidTermsAreRefused and
	 * lengthBoundaries. </p>
	 */
	public static String checkTerm(String term) {
		String value = normalize(term);
		if (value.length() < MIN_TERM_LENGTH)
			return "A search term needs at least " + MIN_TERM_LENGTH + " characters: \"" + value
					+ "\".";
		if (value.length() > MAX_TERM_LENGTH)
			return "A search term allows at most " + MAX_TERM_LENGTH + " characters: \""
					+ value.substring(0, 20) + "...\".";
		if (!VALID_TERM.matcher(value).matches())
			return "A search term must start with a letter or digit and use only letters, digits,"
					+ " spaces and . + # / & ' _ -: \"" + value + "\".";
		return "";
	}


	/*******
	 * <p> Method: List&lt;String&gt; normalizeAll(List&lt;String&gt; terms) </p>
	 *
	 * <p> Description: Produces the list to save: normalized, validated, duplicates removed in
	 * order, within the term and length limits.</p>
	 *
	 * @param terms the Curator's final list; null is treated as empty
	 *
	 * @return an unmodifiable list of valid, unique terms
	 *
	 * @throws IllegalArgumentException for an invalid term or an exceeded limit
	 *
	 * <p> Tested by SearchTermListTest.normalizeAllRemovesDuplicatesInOrder,
	 * normalizeAllRefusesAndNamesInvalidTerm and tooManyTermsAreRefused. </p>
	 */
	public static List<String> normalizeAll(List<String> terms) {
		LinkedHashSet<String> unique = new LinkedHashSet<>();
		if (terms != null)
			for (String term : terms) {
				String problem = checkTerm(term);
				if (!problem.isEmpty()) throw new IllegalArgumentException(problem);
				unique.add(normalize(term));
			}
		if (unique.size() > MAX_TERMS)
			throw new IllegalArgumentException("A lesson can have at most " + MAX_TERMS
					+ " search terms. Remove " + (unique.size() - MAX_TERMS) + " before saving.");
		List<String> result = List.copyOf(unique);
		if (toStored(result).length() > MAX_STORED_LENGTH)
			throw new IllegalArgumentException("The search terms are too long to store. Remove"
					+ " some terms before saving.");
		return result;
	}


	/*******
	 * <p> Method: List&lt;String&gt; keepValid(List&lt;String&gt; candidates) </p>
	 *
	 * <p> Description: Filters AI output to at most MAX_TERMS valid, unique terms.</p>
	 *
	 * @param candidates raw AI terms; null is treated as empty
	 *
	 * @return an unmodifiable list of the valid terms, in order
	 *
	 * <p> Tested by SearchTermListTest.keepValidDropsBadAiTerms. </p>
	 */
	public static List<String> keepValid(List<String> candidates) {
		// AI output is untrusted, so bad terms are dropped instead of rejecting the whole answer.
		LinkedHashSet<String> unique = new LinkedHashSet<>();
		if (candidates != null)
			for (String candidate : candidates)
				if (unique.size() < MAX_TERMS && checkTerm(candidate).isEmpty())
					unique.add(normalize(candidate));
		return List.copyOf(unique);
	}


	/*******
	 * <p> Method: String toStored(List&lt;String&gt; terms) </p>
	 *
	 * <p> Description: Joins normalized terms into the stored column value.</p>
	 *
	 * @param terms normalized terms
	 *
	 * @return the terms joined by "; ", or ""
	 *
	 * <p> Tested by SearchTermListTest.storedFormRoundTrips. </p>
	 */
	public static String toStored(List<String> terms) {
		return terms == null ? "" : String.join(SEPARATOR, terms);
	}


	/*******
	 * <p> Method: List&lt;String&gt; fromStored(String stored) </p>
	 *
	 * <p> Description: Splits the stored column value into normalized, unique terms.</p>
	 *
	 * @param stored the column value; may be null
	 *
	 * @return an unmodifiable list of terms
	 *
	 * <p> Tested by SearchTermListTest.storedFormRoundTrips and legacyTextStillLoads. </p>
	 */
	public static List<String> fromStored(String stored) {
		// Commas and line breaks are accepted so text saved before KAN-30 still loads.
		LinkedHashSet<String> unique = new LinkedHashSet<>();
		if (stored != null)
			for (String piece : stored.split("[;,\\r\\n]+")) {
				String term = normalize(piece);
				if (!term.isEmpty()) unique.add(term);
			}
		return List.copyOf(unique);
	}


	/*******
	 * <p> Method: boolean appearsIn(String term, String text) </p>
	 *
	 * <p> Description: Tells whether a term already occurs in the lesson's text.</p>
	 *
	 * @param term the term
	 * @param text the lesson's title, category, situation and lesson text
	 *
	 * @return true when the normalized term occurs in the normalized text
	 *
	 * <p> Tested by SearchTermListTest.appearsInIgnoresCaseAndSpacing. </p>
	 */
	public static boolean appearsIn(String term, String text) {
		String value = normalize(term);
		return !value.isEmpty() && normalize(text).contains(value);
	}


	/*******
	 * <p> Method: List&lt;String&gt; combine(List&lt;String&gt; first, List&lt;String&gt; second) </p>
	 *
	 * <p> Description: Joins two lists of terms, first list first, without duplicates.</p>
	 *
	 * @param first the kept terms
	 * @param second the accepted suggestions
	 *
	 * @return a new list of normalized terms (not validated)
	 *
	 * <p> Tested by SearchTermListTest.combineKeepsCurrentTermsFirst. </p>
	 */
	public static List<String> combine(List<String> first, List<String> second) {
		LinkedHashSet<String> all = new LinkedHashSet<>();
		for (List<String> list : List.of(
				first == null ? List.<String>of() : first, second == null ? List.<String>of() : second))
			for (String term : list) {
				String value = normalize(term);
				if (!value.isEmpty()) all.add(value);
			}
		return new ArrayList<>(all);
	}
}
