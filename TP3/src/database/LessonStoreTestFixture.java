package database;

import static org.junit.jupiter.api.Assertions.assertTrue;

import entityClasses.LessonExperience;
import entityClasses.LessonsLearned;
import entityClasses.User;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

/*******
 * <p> Title: LessonStoreTestFixture Class. </p>
 *
 * <p> Description: The shared setup for the HW3 Task 2.4 security tests of the LessonStore
 * class (TP2 Test Designs.pdf, tests JT-01 to JT-22).  It is not a test itself; the four test
 * classes extend it, and JUnit runs its @BeforeEach and @AfterEach methods around every test.</p>
 *
 * <p> Before each test, it creates a private H2 database file in a new temporary folder, so no
 * test can affect another and the production database is never touched.  It registers one
 * account for each role state the tests need, and adds three lessons in a fixed order so the
 * ID boundary tests have known neighbors:</p>
 * <ul>
 * <li> alice and bob: Contributor only </li>
 * <li> carol: Curator only (privileged, but not a Contributor) </li>
 * <li> dave: Admin only (privileged, but not a Contributor) </li>
 * <li> vera: Viewer only (neither privileged nor a Contributor) </li>
 * <li> Lessons, in this order: bob's first lesson, alice's lesson, bob's second lesson </li>
 * </ul>
 *
 * <p> It also opens a second, independent JDBC connection to the same database file, called
 * the oracle.  The tests use it to check what was actually stored, whether tables still exist,
 * and how many rows there are, without going through the class under test.  This matters
 * because a defect in LessonStore could otherwise hide itself by reporting what the test
 * expects to see.</p>
 *
 * <p> LessonStore is package-private, so the tests live in the database package and call it
 * through the public Database methods, which pass each call straight to LessonStore.</p>
 *
 * <p> Copyright: Joshua Luther © 2026 </p>
 *
 * @author Joshua Luther
 *
 * @version 1.00	2026-11-13	Initial version for HW3 Task 2.4
 *
 */
abstract class LessonStoreTestFixture {

	/** The password given to every fixture account (it satisfies the 64-character session limit). */
	protected static final String PASSWORD = "FixturePass1!";

	/** A valid situation (20 to 2,000 characters) shared by lessons whose situation is not under test. */
	protected static final String SITUATION =
			"Our team merged two branches an hour before the deadline and lost most of that hour.";

	/** A valid lesson text (20 to 2,000 characters) shared by lessons whose text is not under test. */
	protected static final String LESSON_TEXT =
			"Merge shared files at least once a day so conflicts stay small and easy to fix.";

	/** The Database whose public lesson methods pass each call to LessonStore. */
	protected Database db;

	/** An independent connection to the same file, used only to check what was really stored. */
	protected Connection oracle;

	/** ID of bob's first lesson, the lowest ID in the fixture. */
	protected int bobFirstId;

	/** ID of alice's lesson, between bob's two lessons. */
	protected int aliceId;

	/** ID of bob's second lesson, the highest ID in the fixture. */
	protected int bobSecondId;

	/** The temporary folder holding this test's database file. */
	private Path folder;


	/**
	 * Default constructor; JUnit creates a new instance for every test.
	 */
	protected LessonStoreTestFixture() {
	}


	/**********
	 * <p> Method: void openFixture() </p>
	 *
	 * <p> Description: Runs before every test.  Creates the private database, the five
	 * accounts, and the three lessons, then signs out so each test starts with no session and
	 * signs in as whichever user it needs.</p>
	 *
	 * @throws Exception if the temporary database cannot be created
	 */
	@BeforeEach
	void openFixture() throws Exception {
		folder = Files.createTempDirectory("lessonStoreSecurity");
		String url = "jdbc:h2:" + folder.resolve("store").toAbsolutePath();
		db = new Database(url);
		db.connectToDatabase();

		//                name      admin  contributor  viewer  curator
		register("alice", false, true,  false, false);
		register("bob",   false, true,  false, false);
		register("carol", false, false, false, true);
		register("dave",  true,  false, false, false);
		register("vera",  false, false, true,  false);

		// The order is deliberate: bob, alice, bob.  It puts another contributor's lesson on
		// both sides of alice's, so the ID boundary tests (JT-16, JT-19) probe real neighbors.
		bobFirstId = addAs("bob", "Bob's first lesson about testing");
		aliceId = addAs("alice", "Alice's lesson about merging");
		bobSecondId = addAs("bob", "Bob's second lesson about design");
		logout();

		oracle = DriverManager.getConnection(url, "sa", "");
	}


	/**********
	 * <p> Method: void closeFixture() </p>
	 *
	 * <p> Description: Runs after every test.  Closes both connections and deletes the
	 * temporary folder, so nothing is left behind.</p>
	 *
	 * @throws Exception if the folder cannot be deleted
	 */
	@AfterEach
	void closeFixture() throws Exception {
		if (oracle != null) oracle.close();
		if (db != null) db.closeConnection();
		try (Stream<Path> files = Files.walk(folder)) {
			// Delete the deepest paths first, so each folder is empty when it is deleted
			for (Path p : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
		}
	}


	/*-*******************************************************************************************

	Session helpers

	 */

	/**
	 * Signs in as a fixture user, replacing any current session.
	 *
	 * @param user the username to sign in as
	 */
	protected void login(String user) {
		assertTrue(db.authenticateSession(user, PASSWORD), "Fixture sign-in failed for " + user);
	}

	/**
	 * Ends the current session, as the login page does.
	 */
	protected void logout() {
		db.clearAuthenticatedSession();
	}


	/*-*******************************************************************************************

	Data helpers

	 */

	/**
	 * Builds a valid new lesson (no ID yet) with the given owner and title.
	 *
	 * @param owner the owner to put on the lesson
	 * @param title the title, which decides whether the lesson is valid
	 * @return the new lesson
	 */
	protected static LessonsLearned lesson(String owner, String title) {
		return new LessonsLearned(owner, title, "Coding", SITUATION, LESSON_TEXT);
	}

	/**
	 * Builds a lesson object carrying an existing ID, as an edit screen would send it.
	 *
	 * @param id the ID of the stored lesson to edit
	 * @param owner the owner to put on the edited copy
	 * @param title the new title
	 * @return the edited copy
	 */
	protected static LessonsLearned edited(int id, String owner, String title) {
		return new LessonsLearned(id, owner, title, "Coding", SITUATION, LESSON_TEXT);
	}

	/**
	 * Builds a valid experience for a lesson, with one member's effort.
	 *
	 * @param lessonId the parent lesson
	 * @param member the member name to record effort for
	 * @return the draft experience
	 */
	protected static LessonExperience experience(int lessonId, String member) {
		return new LessonExperience(lessonId, "Applied the lesson during sprint two.",
				"Merged shared files every morning and reviewed conflicts together.",
				new BigDecimal("2"), List.of(new LessonExperience.Effort(member, new BigDecimal("1.5"))));
	}

	/**
	 * Builds a string of exactly the given length by repeating an SQL injection payload.  The
	 * first and last characters are never spaces, because the class trims text before storing
	 * it, and a trimmed payload would no longer be at the boundary length.
	 *
	 * @param seed the hostile text to repeat
	 * @param length the exact length wanted
	 * @return the payload
	 */
	protected static String payload(String seed, int length) {
		StringBuilder text = new StringBuilder(length);
		while (text.length() < length) text.append(seed);
		text.setLength(length);
		if (Character.isWhitespace(text.charAt(0))) text.setCharAt(0, 'x');
		if (Character.isWhitespace(text.charAt(length - 1))) text.setCharAt(length - 1, 'x');
		return text.toString();
	}


	/*-*******************************************************************************************

	Oracle helpers: these read the database directly, never through LessonStore

	 */

	/**
	 * Runs a counting query through the oracle connection.
	 *
	 * @param sql a query whose first column is a number
	 * @param parameters values for the query's ? placeholders
	 * @return the number
	 * @throws SQLException if the query fails
	 */
	protected long count(String sql, Object... parameters) throws SQLException {
		try (PreparedStatement p = oracle.prepareStatement(sql)) {
			for (int i = 0; i < parameters.length; i++) p.setObject(i + 1, parameters[i]);
			try (ResultSet r = p.executeQuery()) {
				r.next();
				return r.getLong(1);
			}
		}
	}

	/**
	 * Reads one text value through the oracle connection.
	 *
	 * @param sql a query whose first column is text
	 * @param parameters values for the query's ? placeholders
	 * @return the text, or null when no row matches
	 * @throws SQLException if the query fails
	 */
	protected String text(String sql, Object... parameters) throws SQLException {
		try (PreparedStatement p = oracle.prepareStatement(sql)) {
			for (int i = 0; i < parameters.length; i++) p.setObject(i + 1, parameters[i]);
			try (ResultSet r = p.executeQuery()) {
				return r.next() ? r.getString(1) : null;
			}
		}
	}

	/**
	 * Reports whether a table still exists, which is how an executed DROP TABLE would show up.
	 *
	 * @param table the table name as written in the code (H2 stores it in upper case)
	 * @return true if the table exists
	 * @throws SQLException if the query fails
	 */
	protected boolean tableExists(String table) throws SQLException {
		return count("SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_NAME = ?",
				table.toUpperCase()) == 1;
	}

	/**
	 * Reports whether every lock and the curator-edited flag on a lesson are still false.
	 *
	 * @param id the lesson to check
	 * @return true if no lock or flag is set
	 * @throws SQLException if the query fails
	 */
	protected boolean noLocksOrFlags(int id) throws SQLException {
		return count("SELECT COUNT(*) FROM lessonDB WHERE id = ? AND lessonLocked = FALSE "
				+ "AND titleLocked = FALSE AND categoryLocked = FALSE AND situationLocked = FALSE "
				+ "AND lessonTextLocked = FALSE AND curatorEdited = FALSE", id) == 1;
	}

	/**
	 * Returns the highest lesson ID currently stored.
	 *
	 * @return the last ID
	 * @throws SQLException if the query fails
	 */
	protected int lastLessonId() throws SQLException {
		return (int) count("SELECT MAX(id) FROM lessonDB");
	}

	/**
	 * Searches every text column of every table for a value, skipping the tables named.  The
	 * logging tests use it to look for any stored record of who did something.
	 *
	 * @param value the text to look for
	 * @param skipTables tables to leave out (for example userDB, where every username lives)
	 * @return the "table.column" locations where the value was found; empty if none
	 * @throws SQLException if a query fails
	 */
	protected List<String> findAnywhere(String value, String... skipTables) throws SQLException {
		List<String> skip = new ArrayList<>();
		for (String t : skipTables) skip.add(t.toUpperCase());
		List<String> columns = new ArrayList<>();
		try (PreparedStatement p = oracle.prepareStatement(
				"SELECT TABLE_NAME, COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS "
				+ "WHERE TABLE_SCHEMA = 'PUBLIC' AND DATA_TYPE LIKE 'CHARACTER%'");
				ResultSet r = p.executeQuery()) {
			while (r.next())
				if (!skip.contains(r.getString(1))) columns.add(r.getString(1) + "." + r.getString(2));
		}
		List<String> found = new ArrayList<>();
		for (String column : columns) {
			String[] parts = column.split("\\.");
			// The names come from H2's own catalog, never from test input, so quoting them is safe
			if (count("SELECT COUNT(*) FROM \"" + parts[0] + "\" WHERE \"" + parts[1]
					+ "\" LIKE ?", "%" + value + "%") > 0) found.add(column);
		}
		return found;
	}


	/*-*******************************************************************************************

	Private setup helpers

	 */

	// Registers a fixture account with the given roles
	private void register(String name, boolean admin, boolean contributor, boolean viewer,
			boolean curator) throws SQLException {
		db.register(new User(name, PASSWORD, "Fixture", "", name, "", name + "@example.com",
				admin, contributor, viewer, curator));
	}

	// Adds a lesson as the given contributor and returns its new ID
	private int addAs(String owner, String title) {
		login(owner);
		LessonsLearned l = lesson(owner, title);
		assertTrue(db.addLesson(l) == Database.LessonResult.SUCCESS, "Fixture lesson not added");
		return l.getLessonId();
	}
}
