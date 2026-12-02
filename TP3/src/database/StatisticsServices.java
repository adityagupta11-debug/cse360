package database;

import entityClasses.LessonExperience;
import entityClasses.LessonStatistics;
import entityClasses.SharedStatistics;
import entityClasses.StatisticsAttempt;
import java.sql.*;
import java.util.*;
import java.util.function.Supplier;

/*******
 * <p> Title: StatisticsServices Class. </p>
 *
 * <p> Description: The persistence boundary for the Curator statistics feature (TP3 backlog
 * item 6; Statistics user stories ST1-ST4 in STATISTICS.md).  It reads experiences and member
 * efforts for the lessons a Curator selects, computes the statistics with
 * LessonStatistics.compute, saves an aggregate snapshot against a lesson, and controls whether
 * that lesson's contributor can see it.  It is used only through the synchronized Database
 * facade, on the application's one connection, like Tp3LessonServices and LessonStore.</p>
 *
 * <p> Authorization rules, each rechecked against the stored roles on every call rather than
 * trusted from a cached User object or the widgets that are showing:</p>
 * <ul>
 *   <li> computing, saving, sharing, hiding and reading member hours require an active Curator
 *        (the same check KAN-31 uses, passed in as curatorCheck); </li>
 *   <li> a contributor may read the saved statistics of a lesson they own, and only while the
 *        Curator has made them visible; anyone else receives nothing, with no difference between
 *        "not yours", "hidden" and "missing", so the reply reveals nothing about other lessons;
 *        </li>
 *   <li> Viewers have no statistics operation at all, so the KAN-29 public projection
 *        (ViewerLesson) is unchanged. </li>
 * </ul>
 *
 * <p> Storage: the numbers go in a new table, lessonStatisticsDB, one row per lesson.  The
 * visibility flag and a readable summary use the summaryVisible and aggregateSummary columns of
 * lessonCuratorDB that VG09 reserved for this feature in TP2, so no existing column changes
 * meaning and summaryVisible's FALSE default gives "hidden until the Curator shares it".</p>
 *
 * <p> Tested by StatisticsFeatureTest; the arithmetic itself by LessonStatisticsTest.</p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt545)
 *
 * @version 1.00	2026-12-02	Initial version for TP3 Statistics (backlog item 6)
 *
 */
final class StatisticsServices {

	/** The most lessons a Curator may combine at once.  Each becomes one SQL parameter. */
	static final int MAX_LESSONS = 100;

	/** Supplies the authenticated Curator's id or throws SecurityException. */
	interface CuratorCheck {
		/**
		 * @return the signed-in Curator's user id
		 * @throws SQLException if the role cannot be checked
		 */
		int require() throws SQLException;
	}

	private final Connection connection;
	private final CuratorCheck curator;
	private final Supplier<Integer> session;

	/**********
	 * <p> Method: StatisticsServices(Connection connection, CuratorCheck curator,
	 * Supplier&lt;Integer&gt; session) </p>
	 *
	 * <p> Description: Creates the statistics table if it does not exist.  The table references
	 * lessonDB with ON DELETE CASCADE, so deleting a lesson removes its saved statistics in the
	 * same statement, exactly as experiences and curator data are removed (VG04).</p>
	 *
	 * @param connection the application's existing connection
	 * @param curator the shared Curator role check
	 * @param session supplies the authenticated user id, or null when signed out
	 *
	 * @throws SQLException if the table cannot be created
	 */
	StatisticsServices(Connection connection, CuratorCheck curator, Supplier<Integer> session)
			throws SQLException {
		this.connection = connection;
		this.curator = curator;
		this.session = session;
		try (Statement s = connection.createStatement()) {
			s.execute("CREATE TABLE IF NOT EXISTS lessonStatisticsDB ("
					+ "lessonId INT PRIMARY KEY REFERENCES lessonDB(id) ON DELETE CASCADE, "
					+ "includedLessons VARCHAR(1200) NOT NULL, lessonCount INT NOT NULL, "
					+ "attempts INT NOT NULL, totalDuration DECIMAL(16,3) NOT NULL, "
					+ "meanDuration DECIMAL(14,2), medianDuration DECIMAL(14,2), "
					+ "minDuration DECIMAL(12,3), maxDuration DECIMAL(12,3), "
					+ "totalEffort DECIMAL(16,3) NOT NULL, meanEffort DECIMAL(14,2), "
					+ "savedBy INT NOT NULL, savedAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL)");
		}
	}

	/**********
	 * <p> Method: LessonStatistics compute(Collection&lt;Integer&gt; lessonIds) </p>
	 *
	 * <p> Description: ST1/ST3.  Reads every experience and effort row of the selected lessons
	 * and computes the statistics, including per-member hours.  Nothing is written.</p>
	 *
	 * <p> Tested by StatisticsFeatureTest.teamM04MergedStatistics,
	 * deselectingALessonRecomputes, memberHoursMatchSavedRows, onlyCuratorsMayUseStatistics and
	 * invalidSelectionsAreRejected.</p>
	 *
	 * @param lessonIds the lessons to combine
	 *
	 * @return the statistics
	 *
	 * @throws SQLException on a database failure
	 */
	LessonStatistics compute(Collection<Integer> lessonIds) throws SQLException {
		curator.require();
		List<Integer> ids = validate(lessonIds);
		return LessonStatistics.compute(ids, attempts(ids));
	}

	/**********
	 * <p> Method: SharedStatistics save(int lessonId, Collection&lt;Integer&gt; lessonIds) </p>
	 *
	 * <p> Description: ST1/ST2.  Recomputes the statistics from storage (the numbers shown in
	 * the GUI are never trusted) and saves the aggregate snapshot against lessonId.  The first
	 * save leaves the statistics hidden; a later save keeps whatever visibility the Curator chose,
	 * and the Statistics page states that visibility next to the Save button.  The snapshot row
	 * and the readable summary are written in one transaction so they always agree.</p>
	 *
	 * <p> Tested by StatisticsFeatureTest.savedStatisticsStartHidden,
	 * resavingKeepsVisibilityAndReplacesNumbers, saveMustIncludeTheLesson and
	 * curatorNotesAndSearchTermsSurviveSaving.</p>
	 *
	 * @param lessonId the lesson the statistics describe; it must be one of lessonIds
	 * @param lessonIds the lessons to combine
	 *
	 * @return the saved snapshot, as the Curator sees it
	 *
	 * @throws SQLException on a database failure; nothing is saved
	 */
	SharedStatistics save(int lessonId, Collection<Integer> lessonIds) throws SQLException {
		int actor = curator.require();
		List<Integer> ids = validate(lessonIds);
		if (!ids.contains(lessonId))
			throw new IllegalArgumentException(
					"Include this lesson in the selection before saving its statistics.");
		LessonStatistics stats = LessonStatistics.compute(ids, attempts(ids));
		if (stats.attempts() == 0)
			throw new IllegalArgumentException(
					"The selected lessons have no experiences yet, so there is nothing to save.");
		transaction(() -> {
			try (PreparedStatement p = connection.prepareStatement("MERGE INTO lessonStatisticsDB("
					+ "lessonId,includedLessons,lessonCount,attempts,totalDuration,meanDuration,"
					+ "medianDuration,minDuration,maxDuration,totalEffort,meanEffort,savedBy,savedAt)"
					+ " KEY(lessonId) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)")) {
				p.setInt(1, lessonId);
				p.setString(2, join(ids));
				p.setInt(3, ids.size());
				p.setInt(4, stats.attempts());
				p.setBigDecimal(5, stats.totalDuration());
				p.setBigDecimal(6, stats.meanDuration());
				p.setBigDecimal(7, stats.medianDuration());
				p.setBigDecimal(8, stats.minDuration());
				p.setBigDecimal(9, stats.maxDuration());
				p.setBigDecimal(10, stats.totalEffort());
				p.setBigDecimal(11, stats.meanEffortPerAttempt());
				p.setInt(12, actor);
				p.executeUpdate();
			}
			// MERGE lists only aggregateSummary, so an existing row keeps its notes, search
			// terms and summaryVisible; a new row gets summaryVisible's FALSE default (hidden).
			writeSummary(lessonId);
			return null;
		});
		return saved(lessonId);
	}

	/**********
	 * <p> Method: SharedStatistics setVisible(int lessonId, boolean visible) </p>
	 *
	 * <p> Description: ST2.  Shares the saved statistics with the lesson's contributor, or hides
	 * them again.  Statistics must have been saved first, so a contributor can never be shown an
	 * empty or unreviewed result.</p>
	 *
	 * <p> Tested by StatisticsFeatureTest.visibilityFollowsCurator and
	 * cannotShareBeforeSaving.</p>
	 *
	 * @param lessonId the lesson
	 * @param visible true to share, false to hide
	 *
	 * @return the snapshot with its new visibility
	 *
	 * @throws SQLException on a database failure
	 */
	SharedStatistics setVisible(int lessonId, boolean visible) throws SQLException {
		curator.require();
		if (saved(lessonId) == null)
			throw new IllegalStateException("Save statistics for this lesson before sharing them.");
		try (PreparedStatement p = connection.prepareStatement(
				"UPDATE lessonCuratorDB SET summaryVisible=? WHERE lessonId=?")) {
			p.setBoolean(1, visible);
			p.setInt(2, lessonId);
			p.executeUpdate();
		}
		return saved(lessonId);
	}

	/**********
	 * <p> Method: SharedStatistics saved(int lessonId) </p>
	 *
	 * <p> Description: ST2.  The Curator's view of the saved snapshot, including which lessons
	 * were combined, who saved it, and whether it is visible.</p>
	 *
	 * <p> Tested by StatisticsFeatureTest.savedStatisticsStartHidden.</p>
	 *
	 * @param lessonId the lesson
	 *
	 * @return the snapshot, or null if none has been saved
	 *
	 * @throws SQLException on a database failure
	 */
	SharedStatistics saved(int lessonId) throws SQLException {
		curator.require();
		return read(lessonId);
	}

	/**********
	 * <p> Method: SharedStatistics shared(int lessonId) </p>
	 *
	 * <p> Description: ST4.  What the signed-in contributor may see for their own lesson: the
	 * contributor projection of the snapshot while it is visible, otherwise null.  Missing,
	 * hidden and not-owned all return null, so a contributor cannot probe other lessons.</p>
	 *
	 * <p> Tested by StatisticsFeatureTest.visibilityFollowsCurator,
	 * otherContributorsNeverSeeStatistics and contributorProjectionHidesCuratorData.</p>
	 *
	 * @param lessonId the contributor's lesson
	 *
	 * @return the visible statistics, or null
	 *
	 * @throws SQLException on a database failure
	 */
	SharedStatistics shared(int lessonId) throws SQLException {
		Integer id = session.get();
		if (id == null) return null;
		try (PreparedStatement p = connection.prepareStatement("SELECT l.id FROM lessonDB l"
				+ " JOIN userDB u ON u.userName=l.owner AND u.id=? AND u.contributorRole=TRUE"
				+ " WHERE l.id=?")) {
			p.setInt(1, id);
			p.setInt(2, lessonId);
			try (ResultSet r = p.executeQuery()) {
				if (!r.next()) return null;
			}
		}
		SharedStatistics stats = read(lessonId);
		return stats == null || !stats.visible() ? null : stats.forContributor();
	}

	// Reads the snapshot without an authorization check; every caller checks first.
	private SharedStatistics read(int lessonId) throws SQLException {
		try (PreparedStatement p = connection.prepareStatement("SELECT s.*, u.userName,"
				+ " COALESCE(c.summaryVisible,FALSE) AS visible FROM lessonStatisticsDB s"
				+ " LEFT JOIN lessonCuratorDB c ON c.lessonId=s.lessonId"
				+ " LEFT JOIN userDB u ON u.id=s.savedBy WHERE s.lessonId=?")) {
			p.setInt(1, lessonId);
			try (ResultSet r = p.executeQuery()) {
				if (!r.next()) return null;
				return new SharedStatistics(lessonId, split(r.getString("includedLessons")),
						r.getInt("lessonCount"), r.getInt("attempts"),
						r.getBigDecimal("totalDuration"), r.getBigDecimal("meanDuration"),
						r.getBigDecimal("medianDuration"), r.getBigDecimal("minDuration"),
						r.getBigDecimal("maxDuration"), r.getBigDecimal("totalEffort"),
						r.getBigDecimal("meanEffort"), r.getBoolean("visible"),
						// The saving Curator's account may since have been deleted.
						r.getString("userName") == null ? "a former Curator" : r.getString("userName"),
						r.getTimestamp("savedAt").toLocalDateTime());
			}
		}
	}

	private void writeSummary(int lessonId) throws SQLException {
		String summary = read(lessonId).summary();
		try (PreparedStatement p = connection.prepareStatement(
				"MERGE INTO lessonCuratorDB(lessonId,aggregateSummary) KEY(lessonId) VALUES(?,?)")) {
			p.setInt(1, lessonId);
			p.setString(2, summary);
			p.executeUpdate();
		}
	}

	/**********
	 * <p> Method: List&lt;StatisticsAttempt&gt; attempts(List&lt;Integer&gt; ids) </p>
	 *
	 * <p> Description: Reads experiences and efforts with two queries instead of one JOIN.  A
	 * single experience-JOIN-effort query returns each experience once per member, and summing
	 * durationHours over those rows would count a three-member attempt's duration three times;
	 * that is the "no duplicate counting" requirement of TEAM-M04.  Both queries run inside the
	 * synchronized Database facade on the application's only connection, so no write can occur
	 * between them.</p>
	 */
	private List<StatisticsAttempt> attempts(List<Integer> ids) throws SQLException {
		String in = String.join(",", Collections.nCopies(ids.size(), "?"));
		Map<Long, List<LessonExperience.Effort>> efforts = new HashMap<>();
		try (PreparedStatement p = connection.prepareStatement("SELECT f.experienceId,"
				+ " f.memberName, f.effortHours FROM lessonEffortDB f JOIN lessonExperienceDB e"
				+ " ON e.id=f.experienceId WHERE e.lessonId IN (" + in + ")"
				+ " ORDER BY f.experienceId, f.position")) {
			bind(p, ids);
			try (ResultSet r = p.executeQuery()) {
				while (r.next())
					efforts.computeIfAbsent(r.getLong(1), k -> new ArrayList<>())
							.add(new LessonExperience.Effort(r.getString(2), r.getBigDecimal(3)));
			}
		}
		List<StatisticsAttempt> attempts = new ArrayList<>();
		try (PreparedStatement p = connection.prepareStatement("SELECT e.id, e.lessonId, l.title,"
				+ " e.durationHours FROM lessonExperienceDB e JOIN lessonDB l ON l.id=e.lessonId"
				+ " WHERE e.lessonId IN (" + in + ") ORDER BY e.lessonId, e.id")) {
			bind(p, ids);
			try (ResultSet r = p.executeQuery()) {
				while (r.next())
					attempts.add(new StatisticsAttempt(r.getLong(1), r.getInt(2), r.getString(3),
							r.getBigDecimal(4), efforts.getOrDefault(r.getLong(1), List.of())));
			}
		}
		return attempts;
	}

	// Removes duplicates, rejects empty, oversized and nonexistent selections.  The IN list is
	// built from "?" placeholders only, so lesson ids never become SQL text.
	private List<Integer> validate(Collection<Integer> lessonIds) throws SQLException {
		if (lessonIds == null || lessonIds.isEmpty())
			throw new IllegalArgumentException("Select at least one lesson to combine.");
		TreeSet<Integer> ids = new TreeSet<>();
		for (Integer id : lessonIds) {
			if (id == null || id <= 0)
				throw new IllegalArgumentException("The selection contains an invalid lesson.");
			ids.add(id);
		}
		if (ids.size() > MAX_LESSONS)
			throw new IllegalArgumentException(
					"Select at most " + MAX_LESSONS + " lessons to combine.");
		List<Integer> list = List.copyOf(ids);
		Set<Integer> found = new HashSet<>();
		try (PreparedStatement p = connection.prepareStatement("SELECT id FROM lessonDB WHERE id IN ("
				+ String.join(",", Collections.nCopies(list.size(), "?")) + ")")) {
			bind(p, list);
			try (ResultSet r = p.executeQuery()) {
				while (r.next()) found.add(r.getInt(1));
			}
		}
		for (Integer id : list)
			if (!found.contains(id))
				throw new IllegalArgumentException(
						"Lesson #" + id + " no longer exists. Reload the lesson list.");
		return list;
	}

	private static void bind(PreparedStatement p, List<Integer> ids) throws SQLException {
		for (int i = 0; i < ids.size(); i++) p.setInt(i + 1, ids.get(i));
	}

	private static String join(List<Integer> ids) {
		StringBuilder s = new StringBuilder();
		for (Integer id : ids) s.append(s.length() == 0 ? "" : ",").append(id);
		return s.toString();
	}

	private static List<Integer> split(String ids) {
		List<Integer> list = new ArrayList<>();
		if (ids != null && !ids.isBlank())
			for (String id : ids.split(",")) list.add(Integer.parseInt(id.trim()));
		return list;
	}

	private interface Work<T> {
		T run() throws SQLException;
	}

	// The same commit-or-roll-back pattern as LessonStore.transaction.
	private <T> T transaction(Work<T> work) throws SQLException {
		if (!connection.getAutoCommit())
			throw new SQLException("Saving statistics requires its own transaction.");
		connection.setAutoCommit(false);
		try {
			T result = work.run();
			connection.commit();
			return result;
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
