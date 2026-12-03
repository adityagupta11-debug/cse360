package database;

import assessment.*;
import java.sql.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Assessment persistence on the shared TP3 H2 connection. Database serializes
 * calls on this connection. The instructional assessment workflow requires the stored Curator role;
 * Admin alone does not grant access. Every public-facing operation rechecks the real identity.
 * Save locks the actor then lesson, checks the reviewed revision and grade version, and commits
 * score/feedback/attribution together. Separate sessions therefore cannot silently overwrite work.
 */
final class AssessmentStore {
  private final Connection connection;
  private final Supplier<Integer> actor;
  private final Supplier<String> session;

  /** Bind to the owning Database's connection and trusted login state. */
  AssessmentStore(Connection connection, Supplier<Integer> actor, Supplier<String> session) {
    this.connection = connection;
    this.actor = actor;
    this.session = session;
  }

  /** Add only the prototype's private table; retain all existing TP2 data and constraints. */
  static void initialize(Connection connection) throws SQLException {
    try (Statement statement = connection.createStatement()) {
      statement.execute("CREATE TABLE IF NOT EXISTS lessonAssessmentDB ("
          + "lessonId INT PRIMARY KEY REFERENCES lessonDB(id) ON DELETE CASCADE,"
          + "score INT NOT NULL CHECK(score BETWEEN 0 AND 100),"
          + "feedback VARCHAR(2000) NOT NULL,"
          + "assessorId INT REFERENCES userDB(id) ON DELETE SET NULL,"
          + "assessorName VARCHAR(255) NOT NULL,"
          + "savedAt TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
          + "version INT NOT NULL CHECK(version > 0),"
          + "lessonRevision VARCHAR(64) NOT NULL)");
    }
  }

  /** Require a current persisted Curator, optionally locking the role against concurrent removal. */
  private String requireActor(boolean lock) throws SQLException {
    Integer id = actor.get();
    if (id != null) {
      try (PreparedStatement query = connection.prepareStatement(
          "SELECT userName FROM userDB WHERE id=? AND curatorRole=TRUE" + (lock ? " FOR UPDATE" : ""))) {
        query.setInt(1, id);
        try (ResultSet rows = query.executeQuery()) {
          if (rows.next()) return rows.getString(1);
        }
      }
    }
    throw new SecurityException("Sign in with an active Curator account to assess lessons.");
  }

  /** Load private data only for the current authorized login, with optimistic-save information. */
  AssessmentReview load(int id) throws SQLException {
    requireActor(false);
    return new AssessmentReview(readLesson(id, false), readAssessment(id), session.get());
  }

  /** Read the actual persisted lesson, locking its row during assessment writes. */
  private AssessmentLesson readLesson(int id, boolean lock) throws SQLException {
    if (id <= 0) throw new IllegalArgumentException("Select an available lesson.");
    try (PreparedStatement query = connection.prepareStatement(
        "SELECT * FROM lessonDB WHERE id=?" + (lock ? " FOR UPDATE" : ""))) {
      query.setInt(1, id);
      try (ResultSet rows = query.executeQuery()) {
        if (rows.next()) return lesson(rows);
      }
    }
    throw new IllegalArgumentException("The selected lesson is no longer available. Reload the list.");
  }

  /**
   * Fingerprint the assessed content and stable owner. Lock changes and experience tracking update
   * lesson metadata without changing the graded text, so a Curator can save, lock, and reopen.
   */
  private static AssessmentLesson lesson(ResultSet row) throws SQLException {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      for (String column : new String[] {"id", "ownerUserId", "title", "category", "situation", "lessonText"}) {
        String value = row.getString(column);
        byte[] bytes = value == null ? new byte[0] : value.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(4).putInt(value == null ? -1 : bytes.length).array());
        digest.update(bytes);
      }
      return new AssessmentLesson(row.getInt("id"), row.getString("owner"), row.getString("title"),
          row.getString("category"), row.getString("situation"), row.getString("lessonText"),
          HexFormat.of().formatHex(digest.digest()));
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException("The Java runtime must provide SHA-256.", impossible);
    }
  }

  /** Map the dedicated private table without broadening any existing TP2 read projection. */
  private LessonAssessment readAssessment(int id) throws SQLException {
    try (PreparedStatement query = connection.prepareStatement(
        "SELECT * FROM lessonAssessmentDB WHERE lessonId=?")) {
      query.setInt(1, id);
      try (ResultSet rows = query.executeQuery()) {
        if (!rows.next()) return null;
        return new LessonAssessment(id, rows.getInt("score"), rows.getString("feedback"),
            rows.getObject("assessorId", Integer.class), rows.getString("assessorName"),
            rows.getTimestamp("savedAt").toLocalDateTime(), rows.getInt("version"),
            rows.getString("lessonRevision"));
      }
    }
  }

  /**
   * Select only the information visible to the stable authenticated owner. Score and feedback do
   * not require the statistics toggle. Keep duration and effort in separate subqueries so an
   * experience's duration is counted once even when several members logged effort.
   */
  ContributorAssessment contributorView(int lessonId) throws SQLException {
    Integer userId = actor.get();
    if (userId == null) throw contributorUnavailable();
    String sql = """
        SELECT a.score, a.feedback, c.summaryVisible,
          CASE WHEN c.summaryVisible THEN
            (SELECT COUNT(*) FROM lessonExperienceDB e WHERE e.lessonId = l.id) END attempts,
          CASE WHEN c.summaryVisible THEN
            (SELECT COALESCE(SUM(e.durationHours), 0) FROM lessonExperienceDB e
             WHERE e.lessonId = l.id) END duration,
          CASE WHEN c.summaryVisible THEN
            (SELECT COALESCE(SUM(f.effortHours), 0) FROM lessonEffortDB f
             JOIN lessonExperienceDB e ON f.experienceId = e.id
             WHERE e.lessonId = l.id) END effort
        FROM lessonDB l
        JOIN userDB u ON u.id = l.ownerUserId AND u.contributorRole = TRUE
        LEFT JOIN lessonAssessmentDB a ON a.lessonId = l.id
        LEFT JOIN lessonCuratorDB c ON c.lessonId = l.id
        WHERE l.id = ? AND u.id = ?
        """;
    try (PreparedStatement query = connection.prepareStatement(sql)) {
      query.setInt(1, lessonId);
      query.setInt(2, userId);
      try (ResultSet row = query.executeQuery()) {
        if (!row.next()) throw contributorUnavailable();
        ContributorAssessment.Statistics statistics = row.getBoolean("summaryVisible")
            ? new ContributorAssessment.Statistics(row.getLong("attempts"),
                row.getBigDecimal("duration"), row.getBigDecimal("effort"))
            : null;
        return new ContributorAssessment(row.getObject("score", Integer.class),
            row.getString("feedback"), statistics);
      }
    }
  }

  private static SecurityException contributorUnavailable() {
    return new SecurityException("Assessment is unavailable. Reopen the lesson from My Lessons.");
  }

  /**
   * Validate and commit one complete assessment. Parent-row locking also serializes two first
   * assessments, where no assessment row yet exists to lock. Failed checks and SQL failures roll
   * back; restoring autocommit lets the surrounding application safely continue using its DB.
   */
  AssessmentReview save(AssessmentReview review, Integer score, String feedback) throws SQLException {
    requireActor(false);
    if (review == null || review.lesson() == null)
      throw new IllegalArgumentException("Open a lesson review before saving.");
    if (!Objects.equals(review.sessionToken(), session.get()))
      throw new SecurityException("This review belongs to an earlier login. Reopen the assessment.");
    String normalized = AssessmentRules.validate(score, feedback);
    if (!connection.getAutoCommit())
      throw new IllegalStateException("Finish the current transaction before saving an assessment.");
    connection.setAutoCommit(false);
    try {
      String name = requireActor(true);
      AssessmentLesson current = readLesson(review.lesson().id(), true);
      LessonAssessment previous = readAssessment(current.id());
      int version = previous == null ? 0 : previous.version();
      if (!current.revision().equals(review.lesson().revision()) || review.expectedVersion() != version)
        throw new IllegalStateException("The lesson or assessment changed. Reload before saving.");
      if (version == Integer.MAX_VALUE)
        throw new IllegalStateException("Assessment version limit reached. Contact the maintainer.");
      // Parameter binding treats quote marks and SQL-looking feedback as ordinary text.
      String sql = previous == null
          ? "INSERT INTO lessonAssessmentDB(score,feedback,assessorId,assessorName,version,lessonRevision,lessonId) VALUES(?,?,?,?,?,?,?)"
          : "UPDATE lessonAssessmentDB SET score=?,feedback=?,assessorId=?,assessorName=?,version=?,lessonRevision=?,savedAt=CURRENT_TIMESTAMP WHERE lessonId=?";
      try (PreparedStatement write = connection.prepareStatement(sql)) {
        write.setInt(1, score);
        write.setString(2, normalized);
        write.setInt(3, actor.get());
        write.setString(4, name);
        write.setInt(5, version + 1);
        write.setString(6, current.revision());
        write.setInt(7, current.id());
        if (write.executeUpdate() != 1) throw new SQLException("Assessment write did not update one row.");
      }
      AssessmentReview saved = new AssessmentReview(current, readAssessment(current.id()), session.get());
      connection.commit();
      return saved;
    } catch (SQLException | RuntimeException failure) {
      try { connection.rollback(); } catch (SQLException rollback) { failure.addSuppressed(rollback); }
      throw failure;
    } finally {
      connection.setAutoCommit(true);
    }
  }
}
