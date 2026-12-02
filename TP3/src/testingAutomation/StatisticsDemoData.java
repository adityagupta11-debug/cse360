package testingAutomation;

import database.Database;
import entityClasses.LessonExperience;
import entityClasses.LessonExperience.Effort;
import entityClasses.LessonsLearned;
import java.math.BigDecimal;
import java.util.List;

/*******
 * <p> Title: StatisticsDemoData Class. </p>
 *
 * <p> Description: Adds realistic demonstration data for the Curator statistics feature (TP3
 * backlog item 6) to the isolated TP3 demo database that Tp3DemoData creates.  It is called by
 * Tp3DemoData after the shared demo accounts and lessons exist, and is never run against the
 * team's real database.  Every step checks what is already there, so running it twice adds
 * nothing.</p>
 *
 * <p> After seeding, the three "Tools and Setup" lessons hold five attempts.  The expected
 * results, used in the execution screencast script and manual test AG-M02, are: 5 attempts in
 * 3 lessons; time per attempt average 1.8 h, median 1.5 h, shortest 0.75 h, longest 3 h;
 * total elapsed time 9 h; total member effort 10 h, 2 h per attempt.  Member totals: Aditya
 * Gupta 2.75 h, Vishwam 2.75 h, Joshua Luther 2.5 h, Kanish Garg 2 h.</p>
 *
 * <p> The text is demonstration data written for this purpose, not a record of real work.</p>
 *
 * <p> Copyright: Aditya Gupta © 2026 </p>
 *
 * @author Aditya Gupta (agupt545)
 *
 * @version 1.00	2026-12-02	Initial version for TP3 Statistics (backlog item 6)
 *
 */
public final class StatisticsDemoData {

	private StatisticsDemoData() {}

	/**********
	 * <p> Method: void seed(Database db, int javaFxLesson) </p>
	 *
	 * <p> Description: Adds two Tools and Setup lessons and their experiences, plus a second
	 * attempt on the existing JavaFX lesson.  Sign-ins use the demo-only accounts alice and bob
	 * that Tp3DemoData creates.</p>
	 *
	 * @param db the open demo database
	 * @param javaFxLesson the ID of the seeded "JavaFX launch configuration" lesson
	 *
	 * @throws Exception if the demo accounts are missing or a save fails
	 */
	public static void seed(Database db, int javaFxLesson) throws Exception {
		login(db, "bob");
		int h2 = lesson(db, "bob", "Install the H2 driver before the first build",
				"A new laptop could not start the application because the H2 database driver"
						+ " was missing from the lib folder.",
				"Run the dependency setup script on every new computer before the first build,"
						+ " then refresh the project.");
		if (db.getExperiences(h2).isEmpty()) {
			attempt(db, h2, "Set up the project on a new team laptop",
					"Ran setup_dependencies.py, refreshed Eclipse and rebuilt", "3",
					"Vishwam", "2", "Aditya Gupta", "1.5");
			attempt(db, h2, "Repeated the setup on a lab computer",
					"Followed the README steps in order", "0.75", "Vishwam", "0.75");
		}
		login(db, "alice");
		int jdk = lesson(db, "alice", "Pin the JDK version in Eclipse",
				"Two members compiled with different Java versions and the build broke on one"
						+ " of the laptops.",
				"Select the same JDK in Installed JREs on every computer before the sprint starts.");
		if (db.getExperiences(jdk).isEmpty())
			attempt(db, jdk, "Aligned the JDK on two laptops",
					"Compared Installed JREs and set compliance to 21", "1.5",
					"Joshua Luther", "1.5", "Kanish Garg", "0.5");
		if (db.getExperiences(javaFxLesson).size() == 1)
			attempt(db, javaFxLesson, "Applied the launch fix on a second laptop",
					"Copied the module path settings from the shared notes", "1.25",
					"Aditya Gupta", "1.25");
	}

	private static int lesson(Database db, String owner, String title, String situation,
			String text) {
		for (LessonsLearned old : db.getLessonsByOwner(owner).getLessons())
			if (old.getTitle().equals(title)) return old.getLessonId();
		LessonsLearned l = new LessonsLearned(owner, title, "Tools and Setup", situation, text);
		if (db.addLesson(l) != Database.LessonResult.SUCCESS)
			throw new IllegalStateException("Unable to seed the statistics demo lesson: " + title);
		return l.getLessonId();
	}

	private static void attempt(Database db, int lesson, String what, String how,
			String duration, String... memberHours) throws Exception {
		List<Effort> efforts = new java.util.ArrayList<>();
		for (int i = 0; i < memberHours.length; i += 2)
			efforts.add(new Effort(memberHours[i], new BigDecimal(memberHours[i + 1])));
		db.addExperience(lesson,
				new LessonExperience(lesson, what, how, new BigDecimal(duration), efforts));
	}

	private static void login(Database db, String name) {
		if (!db.authenticateSession(name, "DemoPass1!"))
			throw new IllegalStateException("Demo account " + name + " is missing.");
	}
}
