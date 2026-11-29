package tp3Tests;

import database.Database;
import entityClasses.*;
import java.nio.file.Path;
import java.sql.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** Isolated file-backed H2 fixture. Never opens Team53 or another student's data. */
abstract class FeatureFixture {
  @TempDir Path folder;
  Database db;
  String url;
  int aliceLesson, bobLesson;
  static final String PASS = "DemoPass1!";

  @BeforeEach
  void setUp() throws Exception {
    url = "jdbc:h2:" + folder.resolve("features").toString().replace('\\', '/');
    db = new Database(url);
    db.connectToDatabase();
    db.register(user("alice", false, true, false, false));
    db.register(user("bob", false, true, false, false));
    db.register(user("vera", false, false, true, false));
    db.register(user("carol", false, false, false, true));
    db.register(user("secondCurator", false, false, false, true));
    db.register(user("admin", true, false, false, false));
    login("alice");
    LessonsLearned a =
        new LessonsLearned(
            "alice",
            "JavaFX launch configuration",
            "Tools and Setup",
            "The team could not start the JavaFX application in Eclipse.",
            "Configure the module path before running the JavaFX application.");
    db.addLesson(a);
    aliceLesson = a.getLessonId();
    login("bob");
    LessonsLearned b =
        new LessonsLearned(
            "bob",
            "Resolve merge conflicts early",
            "Teamwork",
            "Two members changed the same file before the deadline.",
            "Review shared changes and merge them before the final recording.");
    db.addLesson(b);
    bobLesson = b.getLessonId();
    login("carol");
  }

  static User user(String name, boolean a, boolean c, boolean v, boolean r) {
    return new User(name, PASS, name, "", "User", "", name + "@example.test", a, c, v, r);
  }

  void login(String name) {
    Assertions.assertTrue(db.authenticateSession(name, PASS));
  }

  RefinementContent original() throws Exception {
    return db.getRefinementContent(aliceLesson);
  }

  RefinementContent improved() throws Exception {
    var o = original();
    return new RefinementContent(
        "Configure JavaFX before launch",
        o.category(),
        o.situation(),
        "Set the JavaFX module path before launching the application in Eclipse.");
  }

  RefinementProposal proposal() throws Exception {
    return db.createRefinementProposal(
        aliceLesson,
        db.getAuthenticatedCuratorId(),
        original(),
        improved(),
        "JUnit fixture (not a live AI model)");
  }

  void sql(String sql) throws Exception {
    try (Connection c = DriverManager.getConnection(url, "sa", "");
        Statement s = c.createStatement()) {
      s.execute(sql);
    }
  }

  @AfterEach
  void close() {
    if (db != null) db.closeConnection();
  }
}
