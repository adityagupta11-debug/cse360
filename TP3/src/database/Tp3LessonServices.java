package database;

import entityClasses.*;
import java.sql.*;
import java.util.*;
import java.util.function.Supplier;
import lessonRecognizer.LessonRecognizer;

/**
 * KAN-29/KAN-31 persistence boundary on the existing connection. Every public-facing operation
 * rechecks persisted roles; widgets and mutable account caches are not authorities. Narrow SELECT
 * lists prevent private fields from becoming public. Tested by ViewerFeatureTest and
 * RefinementFeatureTest.
 *
 * @author Kanish Garg
 */
final class Tp3LessonServices {
  private final Connection connection;
  private final Supplier<Integer> session;

  Tp3LessonServices(Connection connection, Supplier<Integer> session) throws SQLException {
    this.connection = connection;
    this.session = session;
    try (Statement s = connection.createStatement()) {
      // No FK: an audit of a rejected/deleted lesson must remain attributable to its reviewer.
      s.execute(
          "CREATE TABLE IF NOT EXISTS lessonRefinementReviewDB (id VARCHAR(36) PRIMARY KEY,"
              + " lessonId INT NOT NULL, actorId INT NOT NULL, originalTitle VARCHAR(100),"
              + " originalCategory VARCHAR(100), originalSituation VARCHAR(2000), originalText"
              + " VARCHAR(2000), suggestedTitle VARCHAR(100), suggestedSituation VARCHAR(2000),"
              + " suggestedText VARCHAR(2000), source VARCHAR(200), status VARCHAR(12) DEFAULT"
              + " 'PENDING', createdAt TIMESTAMP DEFAULT CURRENT_TIMESTAMP, reviewedAt TIMESTAMP)");
    }
  }

  private int requireRole(String column) throws SQLException {
    // column comes only from the two literals below, never user input.
    Integer id = session.get();
    if (id != null)
      try (PreparedStatement p =
          connection.prepareStatement("SELECT id FROM userDB WHERE id=? AND " + column + "=TRUE")) {
        p.setInt(1, id);
        try (ResultSet r = p.executeQuery()) {
          if (r.next()) return id;
        }
      }
    throw new SecurityException(
        "Sign in with an active "
            + (column.equals("viewerRole") ? "Viewer" : "Curator")
            + " account.");
  }

  int curator() throws SQLException {
    return requireRole("curatorRole");
  }

  /**
   * Literal, case-insensitive AND-token search over core text and saved search terms only. SQL
   * wildcard characters are escaped so %, _ and backslash retain their ordinary meaning.
   */
  List<ViewerLesson> viewerLessons(String input) throws SQLException {
    requireRole("viewerRole");
    String query = input == null ? "" : input.trim();
    if (query.length() > 2000)
      throw new IllegalArgumentException("Search allows up to 2,000 characters.");
    StringBuilder sql =
        new StringBuilder(
            "SELECT l.id,l.title,l.category,l.situation,l.lessonText,l.owner, (SELECT COUNT(*) FROM"
                + " lessonExperienceDB e WHERE e.lessonId=l.id) AS experienceCount, (SELECT"
                + " COALESCE(SUM(e.durationHours),0) FROM lessonExperienceDB e WHERE"
                + " e.lessonId=l.id) AS totalDuration, (SELECT COALESCE(SUM(f.effortHours),0) FROM"
                + " lessonEffortDB f JOIN lessonExperienceDB e ON f.experienceId=e.id WHERE"
                + " e.lessonId=l.id) AS totalEffort FROM lessonDB l LEFT JOIN lessonCuratorDB c ON"
                + " c.lessonId=l.id WHERE 1=1");
    if (query.length() > 2000)
      throw new IllegalArgumentException("Search text allows up to 2,000 characters.");
    List<String> terms =
        query.isEmpty() ? List.of() : Arrays.asList(query.toLowerCase(Locale.ROOT).split("\\s+"));
    for (String term : terms)
      sql.append(
          " AND LOWER(CONCAT(l.title,' ',l.category,' ',l.situation,' ',l.lessonText,'"
              + " ',COALESCE(c.searchTerms,''))) LIKE ? ESCAPE '\\'");
    sql.append(" ORDER BY LOWER(l.title),l.id");
    List<ViewerLesson> results = new ArrayList<>();
    try (PreparedStatement p = connection.prepareStatement(sql.toString())) {
      for (int i = 0; i < terms.size(); i++)
        p.setString(
            i + 1,
            "%" + terms.get(i).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
      try (ResultSet r = p.executeQuery()) {
        while (r.next())
          results.add(
              new ViewerLesson(
                  r.getInt("id"),
                  r.getString("title"),
                  r.getString("category"),
                  r.getString("situation"),
                  r.getString("lessonText"),
                  r.getString("owner"),
                  r.getLong("experienceCount"),
                  r.getBigDecimal("totalDuration"),
                  r.getBigDecimal("totalEffort")));
      }
    }
    return List.copyOf(results);
  }

  ViewerLesson viewerLesson(int id) throws SQLException {
    // Read through the same projection and role guard as the list, never Contributor.getLesson.
    return viewerLessons("").stream().filter(x -> x.id() == id).findFirst().orElse(null);
  }

  RefinementContent core(int id) throws SQLException {
    curator();
    return readCore(id, false);
  }

  private RefinementContent readCore(int id, boolean lock) throws SQLException {
    try (PreparedStatement p =
        connection.prepareStatement(
            "SELECT title,category,situation,lessonText FROM lessonDB WHERE id=?"
                + (lock ? " FOR UPDATE" : ""))) {
      p.setInt(1, id);
      try (ResultSet r = p.executeQuery()) {
        if (!r.next())
          throw new IllegalArgumentException(
              "This lesson no longer exists. Return to all lessons.");
        return new RefinementContent(
            r.getString(1), r.getString(2), r.getString(3), r.getString(4));
      }
    }
  }

  RefinementProposal propose(
      int id, int requester, RefinementContent expected, RefinementContent suggested, String source)
      throws SQLException {
    int actor = curator();
    if (actor != requester)
      throw new SecurityException(
          "The signed-in account changed. Reload before requesting a suggestion.");
    if (expected == null || suggested == null)
      throw new IllegalArgumentException("Enter all proposed wording before review.");
    if (!Objects.equals(expected, readCore(id, false)))
      throw new IllegalStateException("The lesson changed. Reload and request a new suggestion.");
    if (!Objects.equals(expected.category(), suggested.category()))
      throw new IllegalArgumentException("AI refinement cannot change the category.");
    var clean =
        new RefinementContent(
            trim(suggested.title()),
            expected.category(),
            trim(suggested.situation()),
            trim(suggested.lessonText()));
    String invalid =
        LessonRecognizer.checkForValidLesson(
            new LessonsLearned(
                null, clean.title(), clean.category(), clean.situation(), clean.lessonText()));
    if (!invalid.isEmpty()) throw new IllegalArgumentException(invalid);
    if (clean.equals(expected))
      throw new IllegalArgumentException("No wording changed. Edit the suggestion or discard it.");
    if (source == null || source.isBlank() || source.trim().length() > 200)
      throw new IllegalArgumentException("Name the AI source (up to 200 characters).");
    String key = UUID.randomUUID().toString();
    try (PreparedStatement p =
        connection.prepareStatement(
            "INSERT INTO"
                + " lessonRefinementReviewDB(id,lessonId,actorId,originalTitle,originalCategory,originalSituation,originalText,suggestedTitle,suggestedSituation,suggestedText,source)"
                + " VALUES(?,?,?,?,?,?,?,?,?,?,?)")) {
      p.setString(1, key);
      p.setInt(2, id);
      p.setInt(3, actor);
      p.setString(4, expected.title());
      p.setString(5, expected.category());
      p.setString(6, expected.situation());
      p.setString(7, expected.lessonText());
      p.setString(8, clean.title());
      p.setString(9, clean.situation());
      p.setString(10, clean.lessonText());
      p.setString(11, source.trim());
      p.executeUpdate();
    }
    return proposal(key);
  }

  private static String trim(String s) {
    return s == null ? "" : s.trim();
  }

  RefinementProposal proposal(String key) throws SQLException {
    int actor = curator();
    try (PreparedStatement p =
        connection.prepareStatement(
            "SELECT * FROM lessonRefinementReviewDB WHERE id=? AND actorId=?")) {
      p.setString(1, key);
      p.setInt(2, actor);
      try (ResultSet r = p.executeQuery()) {
        if (!r.next()) throw new SecurityException("This review is unavailable to this account.");
        return new RefinementProposal(
            r.getString("id"),
            r.getInt("lessonId"),
            new RefinementContent(
                r.getString("originalTitle"),
                r.getString("originalCategory"),
                r.getString("originalSituation"),
                r.getString("originalText")),
            new RefinementContent(
                r.getString("suggestedTitle"),
                r.getString("originalCategory"),
                r.getString("suggestedSituation"),
                r.getString("suggestedText")),
            r.getString("source"),
            r.getString("status"));
      }
    }
  }

  /**
   * Apply and the APPLIED audit transition commit together. Curators may refine locked lessons:
   * locks constrain contributors, not the instructional team's review work.
   */
  void review(String key, boolean apply) throws SQLException {
    int actor = curator();
    if (!connection.getAutoCommit()) throw new SQLException("Review needs its own transaction.");
    connection.setAutoCommit(false);
    try {
      try (PreparedStatement p =
          connection.prepareStatement(
              "SELECT id FROM lessonRefinementReviewDB WHERE id=? AND actorId=? FOR UPDATE")) {
        p.setString(1, key);
        p.setInt(2, actor);
        try (ResultSet r = p.executeQuery()) {
          if (!r.next()) throw new SecurityException("This review is unavailable to this account.");
        }
      }
      RefinementProposal proposal = proposal(key);
      if (!proposal.status().equals("PENDING"))
        throw new IllegalStateException("This suggestion has already been reviewed.");
      if (apply) {
        RefinementContent current = readCore(proposal.lessonId(), true);
        if (!current.equals(proposal.original()))
          throw new IllegalStateException(
              "The lesson changed. Discard this suggestion and request another.");
        try (PreparedStatement p =
            connection.prepareStatement(
                "UPDATE lessonDB SET"
                    + " title=?,situation=?,lessonText=?,curatorEdited=TRUE,updatedAt=CURRENT_TIMESTAMP"
                    + " WHERE id=?")) {
          p.setString(1, proposal.suggested().title());
          p.setString(2, proposal.suggested().situation());
          p.setString(3, proposal.suggested().lessonText());
          p.setInt(4, proposal.lessonId());
          p.executeUpdate();
        }
      }
      try (PreparedStatement p =
          connection.prepareStatement(
              "UPDATE lessonRefinementReviewDB SET status=?,reviewedAt=CURRENT_TIMESTAMP WHERE id=?"
                  + " AND actorId=?")) {
        p.setString(1, apply ? "APPLIED" : "DISCARDED");
        p.setString(2, key);
        p.setInt(3, actor);
        p.executeUpdate();
      }
      connection.commit();
    } catch (SQLException | RuntimeException e) {
      connection.rollback();
      throw e;
    } finally {
      connection.setAutoCommit(true);
    }
  }
}
