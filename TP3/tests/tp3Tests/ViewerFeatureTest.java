package tp3Tests;

import static org.junit.jupiter.api.Assertions.*;

import entityClasses.*;
import guiViewer.*;
import guiViewerLesson.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * KAN-29 executable acceptance tests. Each assertion checks a stored public/rejected outcome. Tests
 * cover Viewer stories 1-3 and privacy; no fixture replaces the actual Database.
 *
 * @author Kanish Garg
 */
class ViewerFeatureTest extends FeatureFixture {
  @Test
  void viewerListsAllOwners() throws Exception {
    login("vera");
    var all = new ModelViewerHome(db).search("");
    assertEquals(2, all.size());
    assertEquals(
        Set.of("alice", "bob"),
        all.stream().map(ViewerLesson::author).collect(java.util.stream.Collectors.toSet()));
  }

  @Test
  void coreSearchIsCaseInsensitiveAndRequiresAllTokens() throws Exception {
    login("vera");
    assertEquals(aliceLesson, db.searchViewerLessons("JAVAFX Eclipse").getFirst().id());
    assertTrue(db.searchViewerLessons("JavaFX conflicts").isEmpty());
  }

  @Test
  void savedSearchTermsMatchWithoutExposingPrivateNotes() throws Exception {
    db.setCuratorData(aliceLesson, "SECRET_NOTE: exam feedback 42", "launch aliases indexword");
    login("vera");
    assertEquals(1, db.searchViewerLessons("indexword").size());
    assertTrue(db.searchViewerLessons("SECRET_NOTE").isEmpty());
    assertTrue(db.searchViewerLessons("42").isEmpty());
  }

  @Test
  void publicProjectionContainsOnlyPublicData() {
    assertEquals(
        Set.of(
            "id",
            "title",
            "category",
            "situation",
            "lessonText",
            "author",
            "experienceCount",
            "durationHours",
            "effortHours"),
        Arrays.stream(ViewerLesson.class.getRecordComponents())
            .map(java.lang.reflect.RecordComponent::getName)
            .collect(java.util.stream.Collectors.toSet()));
  }

  @Test
  void detailAndMissingLesson() throws Exception {
    login("vera");
    assertEquals(
        "JavaFX launch configuration", new ModelViewerLesson(db).load(aliceLesson).title());
    assertThrows(
        IllegalArgumentException.class, () -> new ModelViewerLesson(db).load(Integer.MAX_VALUE));
  }

  @Test
  void statisticsUseIndependentDurationAndEffortSums() throws Exception {
    login("alice");
    db.addExperience(
        aliceLesson,
        new LessonExperience(
            aliceLesson,
            "Ran an isolated feature check",
            "Used the shared database",
            new BigDecimal("2.5"),
            List.of(
                new LessonExperience.Effort("Kanish", new BigDecimal("1.25")),
                new LessonExperience.Effort("Joshua", new BigDecimal("0.75")))));
    login("vera");
    var v = db.getViewerLesson(aliceLesson);
    assertEquals(1, v.experienceCount());
    assertEquals(0, new BigDecimal("2.5").compareTo(v.durationHours()));
    assertEquals(0, new BigDecimal("2").compareTo(v.effortHours()));
  }

  @Test
  void noExperiencesHaveZeroStatistics() throws Exception {
    login("vera");
    var v = db.getViewerLesson(bobLesson);
    assertEquals(0, v.experienceCount());
    assertEquals(0, v.durationHours().signum());
    assertEquals(0, v.effortHours().signum());
  }

  @ParameterizedTest
  @ValueSource(strings = {"alice", "carol", "admin"})
  void otherRolesCannotUseViewerApi(String role) throws Exception {
    login(role);
    assertThrows(SecurityException.class, () -> db.searchViewerLessons(""));
    assertThrows(SecurityException.class, () -> db.getViewerLesson(aliceLesson));
  }

  @Test
  void logoutDeniesFurtherReads() throws Exception {
    login("vera");
    db.clearAuthenticatedSession();
    assertThrows(SecurityException.class, () -> db.searchViewerLessons(""));
  }

  @Test
  void roleRevocationIsImmediate() throws Exception {
    login("vera");
    sql("UPDATE userDB SET viewerRole=FALSE WHERE userName='vera'");
    assertThrows(SecurityException.class, () -> db.getViewerLesson(aliceLesson));
  }

  @ParameterizedTest
  @ValueSource(strings = {"%", "_", "' OR 1=1 --", "\\"})
  void wildcardAndSqlInputAreLiteral(String q) throws Exception {
    login("vera");
    assertTrue(db.searchViewerLessons(q).isEmpty());
    assertEquals(2, db.searchViewerLessons("").size());
  }

  @Test
  void blankSearchRestoresAllAndLongInputIsRejected() throws Exception {
    login("vera");
    assertEquals(2, db.searchViewerLessons("   ").size());
    assertThrows(IllegalArgumentException.class, () -> db.searchViewerLessons("x".repeat(2001)));
  }

  @Test
  void searchTermsAndPublicReadsSurviveReopen() throws Exception {
    db.setCuratorData(aliceLesson, "private", "durablealias");
    db.closeConnection();
    db = new database.Database(url);
    db.connectToDatabase();
    assertThrows(SecurityException.class, () -> db.searchViewerLessons(""));
    login("vera");
    assertEquals(aliceLesson, db.searchViewerLessons("durablealias").getFirst().id());
  }

  @Test
  void viewerCannotUseContributorWriteOrCuratorNotes() throws Exception {
    login("vera");
    assertThrows(SecurityException.class, () -> db.getCuratorNotes(aliceLesson));
    assertNotEquals(
        database.Database.LessonResult.SUCCESS, db.deleteLesson(aliceLesson, "alice", true));
  }
}
