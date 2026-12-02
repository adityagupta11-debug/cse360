package database;

import entityClasses.SearchTermList;
import entityClasses.SearchTermProposal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

/*******
 * <p> Title: SearchTermServices Class. </p>
 *
 * <p> Description: KAN-30 persistence.  AI suggestions are stored as pending reviews in
 * lessonSearchTermReviewDB; only an explicit save writes lessonCuratorDB.searchTerms, which the
 * Viewer search reads.  Every operation rechecks the Curator role, and a save is refused if the
 * terms changed since the page was loaded.  Reached only through Database.</p>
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
final class SearchTermServices {

	/** Returns the signed-in Curator's id or throws SecurityException. */
	interface CuratorGate {
		/**
		 * Returns the active Curator's id.
		 * @return the Curator's user id
		 * @throws SQLException when the role cannot be read
		 */
		int curator() throws SQLException;
	}

	private final Connection connection;
	private final CuratorGate gate;


	/*******
	 * <p> Method: SearchTermServices(Connection connection, CuratorGate gate) </p>
	 *
	 * <p> Description: Creates the review table if it does not exist.</p>
	 *
	 * @param connection the application's database connection
	 * @param gate the Curator role check
	 *
	 * @throws SQLException when the table cannot be created
	 */
	SearchTermServices(Connection connection, CuratorGate gate) throws SQLException {
		this.connection = connection;
		this.gate = gate;
		try (Statement s = connection.createStatement()) {
			// No foreign key: the review record must outlive a deleted lesson, as in KAN-31.
			s.execute("CREATE TABLE IF NOT EXISTS lessonSearchTermReviewDB ("
					+ "id VARCHAR(36) PRIMARY KEY, lessonId INT NOT NULL, actorId INT NOT NULL, "
					+ "originalTerms VARCHAR(2000), suggestedTerms VARCHAR(2000), "
					+ "savedTerms VARCHAR(2000), source VARCHAR(200), "
					+ "status VARCHAR(12) DEFAULT 'PENDING', "
					+ "createdAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP, reviewedAt TIMESTAMP)");
		}
	}


	/*******
	 * <p> Method: List&lt;String&gt; terms(int lessonId) </p>
	 *
	 * <p> Description: Reads a lesson's saved search terms.</p>
	 *
	 * @param lessonId the lesson
	 *
	 * @return the saved terms, or an empty list
	 *
	 * @throws SQLException on a database failure
	 */
	List<String> terms(int lessonId) throws SQLException {
		gate.curator();
		requireLesson(lessonId, false);
		return readTerms(lessonId);
	}


	/*******
	 * <p> Method: SearchTermProposal propose(int lessonId, int requester,
	 * List&lt;String&gt; expectedCurrent, List&lt;String&gt; suggested, String source) </p>
	 *
	 * <p> Description: Stores the valid, new suggestions as a pending review.</p>
	 *
	 * @param lessonId the lesson
	 * @param requester the Curator id captured when the page was loaded
	 * @param expectedCurrent the saved terms the page showed
	 * @param suggested the raw AI terms
	 * @param source the AI tool (1 to 200 characters)
	 *
	 * @return the PENDING proposal
	 *
	 * @throws SQLException on a database failure
	 */
	SearchTermProposal propose(int lessonId, int requester, List<String> expectedCurrent,
			List<String> suggested, String source) throws SQLException {
		int actor = gate.curator();
		if (actor != requester)
			throw new SecurityException(
					"The signed-in account changed. Reload this lesson before requesting suggestions.");
		requireLesson(lessonId, false);
		List<String> current = readTerms(lessonId);
		if (!current.equals(SearchTermList.fromStored(SearchTermList.toStored(expectedCurrent))))
			throw new IllegalStateException(
					"The saved search terms changed. Reload this lesson and request suggestions again.");
		List<String> fresh = SearchTermList.keepValid(suggested).stream()
				.filter(term -> !current.contains(term)).toList();
		if (fresh.isEmpty())
			throw new IllegalArgumentException("The AI response had no new, valid search terms."
					+ " Nothing was changed.");
		if (source == null || source.isBlank() || source.strip().length() > 200)
			throw new IllegalArgumentException("Name the AI source (up to 200 characters).");
		String id = UUID.randomUUID().toString();
		try (PreparedStatement p = connection.prepareStatement(
				"INSERT INTO lessonSearchTermReviewDB "
						+ "(id, lessonId, actorId, originalTerms, suggestedTerms, savedTerms, source) "
						+ "VALUES (?, ?, ?, ?, ?, '', ?)")) {
			p.setString(1, id);
			p.setInt(2, lessonId);
			p.setInt(3, actor);
			p.setString(4, SearchTermList.toStored(current));
			p.setString(5, SearchTermList.toStored(fresh));
			p.setString(6, source.strip());
			p.executeUpdate();
		}
		return proposal(id);
	}


	/*******
	 * <p> Method: SearchTermProposal proposal(String id) </p>
	 *
	 * <p> Description: Reads a review owned by the signed-in Curator.</p>
	 *
	 * @param id the review's UUID
	 *
	 * @return the proposal
	 *
	 * @throws SQLException on a database failure
	 */
	SearchTermProposal proposal(String id) throws SQLException {
		return readProposal(gate.curator(), id, false);
	}


	/*******
	 * <p> Method: void save(int lessonId, List&lt;String&gt; expectedCurrent,
	 * List&lt;String&gt; finalTerms, String proposalId) </p>
	 *
	 * <p> Description: Saves the final list and, when given, marks the review SAVED, in one
	 * transaction.</p>
	 *
	 * @param lessonId the lesson
	 * @param expectedCurrent the saved terms the page showed
	 * @param finalTerms the complete list to save
	 * @param proposalId the pending review, or null for a manual edit
	 *
	 * @throws SQLException on a database failure
	 */
	void save(int lessonId, List<String> expectedCurrent, List<String> finalTerms,
			String proposalId) throws SQLException {
		int actor = gate.curator();
		List<String> clean = SearchTermList.normalizeAll(finalTerms);
		inTransaction(() -> {
			requireLesson(lessonId, true);
			if (proposalId != null) {
				SearchTermProposal pending = readProposal(actor, proposalId, true);
				if (pending.lessonId() != lessonId)
					throw new IllegalArgumentException("This review is for a different lesson.");
				requirePending(pending);
			}
			List<String> current = readTerms(lessonId);
			if (!current.equals(SearchTermList.fromStored(SearchTermList.toStored(expectedCurrent))))
				throw new IllegalStateException("Another Curator changed these search terms. Reload"
						+ " the lesson to see them, then review again.");
			if (clean.equals(current))
				throw new IllegalArgumentException("No search terms changed. Choose Discard to reject"
						+ " every suggestion.");
			// Not setCuratorData: it also overwrites the Curator's notes in the same row.
			try (PreparedStatement p = connection.prepareStatement(
					"MERGE INTO lessonCuratorDB (lessonId, searchTerms) KEY (lessonId) VALUES (?, ?)")) {
				p.setInt(1, lessonId);
				p.setString(2, SearchTermList.toStored(clean));
				p.executeUpdate();
			}
			if (proposalId != null) decide(actor, proposalId, SearchTermProposal.SAVED, clean);
		});
	}


	/*******
	 * <p> Method: void discard(String proposalId) </p>
	 *
	 * <p> Description: Marks a pending review DISCARDED without changing any terms.</p>
	 *
	 * @param proposalId the pending review
	 *
	 * @throws SQLException on a database failure
	 */
	void discard(String proposalId) throws SQLException {
		int actor = gate.curator();
		inTransaction(() -> {
			requirePending(readProposal(actor, proposalId, true));
			decide(actor, proposalId, SearchTermProposal.DISCARDED, List.of());
		});
	}

	private List<String> readTerms(int lessonId) throws SQLException {
		try (PreparedStatement p = connection.prepareStatement(
				"SELECT searchTerms FROM lessonCuratorDB WHERE lessonId = ?")) {
			p.setInt(1, lessonId);
			try (ResultSet r = p.executeQuery()) {
				return r.next() ? SearchTermList.fromStored(r.getString(1)) : List.of();
			}
		}
	}

	private void requireLesson(int lessonId, boolean lock) throws SQLException {
		try (PreparedStatement p = connection.prepareStatement(
				"SELECT id FROM lessonDB WHERE id = ?" + (lock ? " FOR UPDATE" : ""))) {
			p.setInt(1, lessonId);
			try (ResultSet r = p.executeQuery()) {
				if (!r.next())
					throw new IllegalArgumentException(
							"This lesson no longer exists. Return to all lessons.");
			}
		}
	}

	private SearchTermProposal readProposal(int actor, String id, boolean lock)
			throws SQLException {
		try (PreparedStatement p = connection.prepareStatement(
				"SELECT * FROM lessonSearchTermReviewDB WHERE id = ? AND actorId = ?"
						+ (lock ? " FOR UPDATE" : ""))) {
			p.setString(1, id);
			p.setInt(2, actor);
			try (ResultSet r = p.executeQuery()) {
				if (!r.next())
					throw new SecurityException("This review is not available to this account.");
				return new SearchTermProposal(
						r.getString("id"),
						r.getInt("lessonId"),
						SearchTermList.fromStored(r.getString("originalTerms")),
						SearchTermList.fromStored(r.getString("suggestedTerms")),
						r.getString("source"),
						r.getString("status"),
						SearchTermList.fromStored(r.getString("savedTerms")));
			}
		}
	}

	private static void requirePending(SearchTermProposal proposal) {
		if (!SearchTermProposal.PENDING.equals(proposal.status()))
			throw new IllegalStateException("These suggestions have already been reviewed.");
	}

	private void decide(int actor, String id, String status, List<String> saved)
			throws SQLException {
		try (PreparedStatement p = connection.prepareStatement(
				"UPDATE lessonSearchTermReviewDB SET status = ?, savedTerms = ?, "
						+ "reviewedAt = CURRENT_TIMESTAMP WHERE id = ? AND actorId = ?")) {
			p.setString(1, status);
			p.setString(2, SearchTermList.toStored(saved));
			p.setString(3, id);
			p.setInt(4, actor);
			p.executeUpdate();
		}
	}

	private interface Work {
		void run() throws SQLException;
	}

	private void inTransaction(Work work) throws SQLException {
		// The connection is shared; joining another caller's open transaction could commit its work.
		if (!connection.getAutoCommit())
			throw new SQLException("Search-term changes need their own transaction.");
		connection.setAutoCommit(false);
		try {
			work.run();
			connection.commit();
		} catch (SQLException | RuntimeException failure) {
			try {
				connection.rollback();
			} catch (SQLException rollback) {
				failure.addSuppressed(rollback);
			}
			throw failure;
		} finally {
			connection.setAutoCommit(true);
		}
	}
}
