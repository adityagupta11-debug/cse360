package tp3Tests;

import static org.junit.jupiter.api.Assertions.*;

import database.Database;
import entityClasses.LessonExperience;
import guiAssessment.ModelAssessment;
import guiLessonSupport.CurrentRepoGateway;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/** KAN-27 exercises Curator writes and Contributor reads on the real TP3 H2 database. */
class AssessmentFeatureTest extends FeatureFixture {
  private static final String FEEDBACK = "Include the exact module path in the setup notes.";

  @Test
  void savesAndReopensAcrossConnections() throws Exception {
    var model = new ModelAssessment(db);
    assertNull(model.open(aliceLesson).assessment());
    var saved = model.save("90", FEEDBACK).assessment();
    assertEquals(90, saved.score());
    assertEquals("carol", saved.assessorName());
    assertEquals(1, saved.version());
    assertNotNull(saved.savedAt());

    var reopened = new Database(url);
    try {
      reopened.connectToDatabase();
      assertTrue(reopened.authenticateSession("carol", PASS));
      assertEquals(saved, reopened.loadAssessment(aliceLesson).assessment());
    } finally {
      reopened.closeConnection();
    }
  }

  @Test
  void rejectsInvalidScoreFeedbackAndStaleSaves() throws Exception {
    var first = db.loadAssessment(aliceLesson);
    var second = db.loadAssessment(aliceLesson);
    assertThrows(IllegalArgumentException.class, () -> db.saveAssessment(first, 101, FEEDBACK));
    assertThrows(IllegalArgumentException.class, () -> db.saveAssessment(first, 90, " "));
    assertNull(db.loadAssessment(aliceLesson).assessment());
    db.saveAssessment(first, 90, FEEDBACK);
    assertThrows(IllegalStateException.class, () -> db.saveAssessment(second, 65, "Outdated"));
    assertEquals(FEEDBACK, db.loadAssessment(aliceLesson).assessment().feedback());

    var beforeLogout = db.loadAssessment(aliceLesson);
    login("carol");
    assertThrows(SecurityException.class, () -> db.saveAssessment(beforeLogout, 95, "Old session"));
  }

  @Test
  void locksPreserveAValidGradeAndTextChangesRequireReview() throws Exception {
    var saved = db.saveAssessment(db.loadAssessment(aliceLesson), 90, FEEDBACK);
    assertEquals(Database.LessonResult.SUCCESS, db.lockField(aliceLesson, "Title", true));
    assertEquals(Database.LessonResult.SUCCESS, db.lockLesson(aliceLesson, true));
    var locked = db.loadAssessment(aliceLesson);
    assertTrue(locked.assessment().isCurrent(locked.lesson()));
    assertEquals(Database.LessonResult.SUCCESS, db.lockLesson(aliceLesson, false));

    var contributor = new Database(url);
    try {
      contributor.connectToDatabase();
      assertTrue(contributor.authenticateSession("alice", PASS));
      var own = contributor.getLesson(aliceLesson);
      own.setLessonText("Always check the JavaFX and H2 module paths before running the application.");
      assertEquals(Database.LessonResult.SUCCESS, contributor.updateLesson(own, "alice"));
    } finally {
      contributor.closeConnection();
    }
    assertThrows(IllegalStateException.class, () -> db.saveAssessment(saved, 95, "Old lesson"));
    var changed = db.loadAssessment(aliceLesson);
    assertFalse(changed.assessment().isCurrent(changed.lesson()));
  }

  @Test
  void onlyTheOwnerCanReadTheContributorProjection() throws Exception {
    var pending = db.loadAssessment(aliceLesson);
    db.saveAssessment(pending, 90, FEEDBACK);
    login("alice");
    var display = new CurrentRepoGateway(db).readAssessment(aliceLesson);
    assertEquals(90, display.score());
    assertEquals(FEEDBACK, display.feedback());
    assertThrows(SecurityException.class, () -> db.loadAssessment(aliceLesson));
    assertThrows(SecurityException.class, () -> db.saveAssessment(pending, 60, "Not permitted"));
    assertThrows(SecurityException.class, () -> db.getContributorAssessment(bobLesson));

    login("vera");
    assertThrows(SecurityException.class, () -> db.getContributorAssessment(aliceLesson));
    assertThrows(SecurityException.class, () -> db.loadAssessment(aliceLesson));
    assertFalse(db.getViewerLesson(aliceLesson).toString().contains(FEEDBACK));
    assertTrue(db.searchViewerLessons(FEEDBACK).isEmpty());
    db.clearAuthenticatedSession();
    assertThrows(SecurityException.class, () -> db.getContributorAssessment(aliceLesson));
  }

  @Test
  void accountRenamePreservesOwnershipAndNameReuseCannotRevealFeedback() throws Exception {
    db.saveAssessment(db.loadAssessment(aliceLesson), 90, FEEDBACK);
    assertTrue(db.updateUserName("alice", "aliceRenamed"));
    login("aliceRenamed");
    assertEquals(FEEDBACK, db.getContributorAssessment(aliceLesson).feedback());

    db.register(user("alice", false, true, false, false));
    login("alice");
    assertThrows(SecurityException.class, () -> db.getContributorAssessment(aliceLesson));
    login("admin");
    int originalId = db.getDeletionCandidates().stream().filter(c -> c.username().equals("aliceRenamed"))
        .findFirst().orElseThrow().id();
    assertEquals(Database.DeletionResult.DELETED, db.deleteUserAccount(originalId, true));
    db.register(user("aliceRenamed", false, true, false, false));
    login("aliceRenamed");
    assertThrows(SecurityException.class, () -> db.getContributorAssessment(aliceLesson));
  }

  @Test
  void statisticsUseTheExistingVisibilityFlagWithoutCountingDurationTwice() throws Exception {
    db.saveAssessment(db.loadAssessment(aliceLesson), 90, FEEDBACK);
    login("alice");
    db.addExperience(aliceLesson, new LessonExperience(aliceLesson,
        "Configured the JavaFX module path.", "Used the team launch notes.", new BigDecimal("2"),
        List.of(new LessonExperience.Effort("Alex", new BigDecimal("3")),
            new LessonExperience.Effort("Sam", new BigDecimal("4")))));
    assertNull(db.getContributorAssessment(aliceLesson).statistics());
    login("carol");
    db.setCuratorData(aliceLesson, "Curator-only note", "javafx modules");
    sql("UPDATE lessonCuratorDB SET summaryVisible=TRUE WHERE lessonId=" + aliceLesson);
    login("alice");
    var shown = db.getContributorAssessment(aliceLesson);
    assertEquals(FEEDBACK, shown.feedback());
    assertFalse(shown.toString().contains("Curator-only note"));
    assertEquals(1, shown.statistics().experiences());
    assertEquals(0, shown.statistics().durationHours().compareTo(new BigDecimal("2")));
    assertEquals(0, shown.statistics().effortHours().compareTo(new BigDecimal("7")));
    sql("UPDATE lessonCuratorDB SET summaryVisible=FALSE WHERE lessonId=" + aliceLesson);
    assertNull(db.getContributorAssessment(aliceLesson).statistics());
    assertEquals(FEEDBACK, db.getContributorAssessment(aliceLesson).feedback());
  }
}
