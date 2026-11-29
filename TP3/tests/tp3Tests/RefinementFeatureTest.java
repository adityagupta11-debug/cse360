package tp3Tests;

import static org.junit.jupiter.api.Assertions.*;

import aiRefinement.*;
import entityClasses.*;
import guiRefinement.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * KAN-31 acceptance tests: explicit review, privacy, optimistic concurrency and rollback. Provider
 * doubles are labeled as fixtures and are never claimed as model-quality evidence.
 *
 * @author Kanish Garg
 */
class RefinementFeatureTest extends FeatureFixture {
  @Test
  void proposalDoesNotMutateLesson() throws Exception {
    var before = original();
    var p = proposal();
    assertEquals(before, original());
    assertEquals("PENDING", p.status());
    assertFalse(db.getAllLessons().findById(aliceLesson).isCuratorEdited());
  }

  @Test
  void applyPreservesOwnershipAndLocks() throws Exception {
    db.setLessonLock(aliceLesson, true);
    db.setFieldLock(aliceLesson, "Title", true);
    var p = proposal();
    db.reviewRefinement(p.id(), true);
    var lesson = db.getAllLessons().findById(aliceLesson);
    assertEquals("alice", lesson.getOwner());
    assertTrue(lesson.isLessonLocked());
    assertTrue(lesson.isTitleLocked());
    assertTrue(lesson.isCuratorEdited());
    assertEquals(p.suggested().title(), lesson.getTitle());
    assertEquals("APPLIED", db.getRefinementProposal(p.id()).status());
  }

  @Test
  void discardLeavesLessonUntouched() throws Exception {
    var before = original();
    var p = proposal();
    new ModelRefinement(db).discard(p.id());
    assertEquals(before, original());
    assertEquals("DISCARDED", db.getRefinementProposal(p.id()).status());
  }

  @Test
  void alreadyReviewedCannotBeAppliedAgain() throws Exception {
    var p = proposal();
    db.reviewRefinement(p.id(), false);
    assertThrows(IllegalStateException.class, () -> db.reviewRefinement(p.id(), true));
  }

  @Test
  void otherCuratorCannotApply() throws Exception {
    var p = proposal();
    login("secondCurator");
    assertThrows(SecurityException.class, () -> db.reviewRefinement(p.id(), true));
    assertThrows(SecurityException.class, () -> db.getRefinementProposal(p.id()));
  }

  @ParameterizedTest
  @ValueSource(strings = {"alice", "vera", "admin"})
  void onlyCuratorsMayRefine(String role) throws Exception {
    var original = original();
    var suggested = improved();
    int id = db.getAuthenticatedCuratorId();
    login(role);
    assertThrows(SecurityException.class, () -> db.getRefinementContent(aliceLesson));
    assertThrows(
        SecurityException.class,
        () -> db.createRefinementProposal(aliceLesson, id, original, suggested, "fixture"));
  }

  @Test
  void logoutAndRoleRevocationAreRechecked() throws Exception {
    var p = proposal();
    db.clearAuthenticatedSession();
    assertThrows(SecurityException.class, () -> db.reviewRefinement(p.id(), true));
    login("carol");
    sql("UPDATE userDB SET curatorRole=FALSE WHERE userName='carol'");
    assertThrows(SecurityException.class, () -> db.reviewRefinement(p.id(), true));
  }

  @Test
  void staleProposalCannotOverwriteNewContributorText() throws Exception {
    var p = proposal();
    login("alice");
    var l = db.getLesson(aliceLesson);
    l.setSituation("The contributor supplied a later and more accurate situation.");
    assertEquals(database.Database.LessonResult.SUCCESS, db.updateLesson(l, "alice"));
    login("carol");
    assertThrows(IllegalStateException.class, () -> db.reviewRefinement(p.id(), true));
    assertEquals(l.getSituation(), original().situation());
    assertEquals("PENDING", db.getRefinementProposal(p.id()).status());
  }

  @Test
  void changedSessionWhileToolRunsIsRejected() throws Exception {
    var request = new ModelRefinement(db).load(aliceLesson);
    RefinementProvider provider =
        new RefinementProvider() {
          public String source() {
            return "session-switch fixture";
          }

          public RefinementContent suggest(RefinementContent o) {
            login("secondCurator");
            return new RefinementContent(
                "New proposed lesson title", o.category(), o.situation(), o.lessonText());
          }
        };
    assertThrows(
        SecurityException.class, () -> new ModelRefinement(db).generate(request, provider));
  }

  @Test
  void invalidOrUnchangedWordingIsRejected() throws Exception {
    var o = original();
    int actor = db.getAuthenticatedCuratorId();
    assertThrows(
        IllegalArgumentException.class,
        () -> db.createRefinementProposal(aliceLesson, actor, o, o, "fixture"));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            db.createRefinementProposal(
                aliceLesson,
                actor,
                o,
                new RefinementContent("bad", o.category(), o.situation(), o.lessonText()),
                "fixture"));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            db.createRefinementProposal(
                aliceLesson,
                actor,
                o,
                new RefinementContent("Valid title", "Testing", o.situation(), o.lessonText()),
                "fixture"));
  }

  @Test
  void sourceAndOriginalAreValidated() throws Exception {
    var o = original();
    var s = improved();
    int actor = db.getAuthenticatedCuratorId();
    assertThrows(
        IllegalArgumentException.class,
        () -> db.createRefinementProposal(aliceLesson, actor, o, s, ""));
    assertThrows(
        IllegalArgumentException.class,
        () -> db.createRefinementProposal(aliceLesson, actor, o, s, "x".repeat(201)));
    assertThrows(
        IllegalArgumentException.class,
        () -> db.createRefinementProposal(aliceLesson, actor, null, s, "fixture"));
  }

  @Test
  void auditFailureRollsBackLessonUpdate() throws Exception {
    var p = proposal();
    var before = original();
    sql(
        "ALTER TABLE lessonRefinementReviewDB ADD CONSTRAINT reject_apply CHECK(status <>"
            + " 'APPLIED')");
    assertThrows(java.sql.SQLException.class, () -> db.reviewRefinement(p.id(), true));
    assertEquals(before, original());
    assertEquals("PENDING", db.getRefinementProposal(p.id()).status());
  }

  @Test
  void pendingReviewSurvivesReopen() throws Exception {
    var p = proposal();
    db.closeConnection();
    db = new database.Database(url);
    db.connectToDatabase();
    login("carol");
    assertEquals(p, db.getRefinementProposal(p.id()));
    db.reviewRefinement(p.id(), true);
    assertEquals(p.suggested(), original());
  }

  @Test
  void deletedLessonCannotBeResurrected() throws Exception {
    var p = proposal();
    login("alice");
    db.deleteLesson(aliceLesson, "alice", true);
    login("carol");
    assertThrows(IllegalArgumentException.class, () -> db.reviewRefinement(p.id(), true));
    db.reviewRefinement(p.id(), false);
    assertEquals("DISCARDED", db.getRefinementProposal(p.id()).status());
  }

  @Test
  void promptHasOnlyCoreText() throws Exception {
    db.setCuratorData(aliceLesson, "TOP_SECRET_NOTE", "privatealiases");
    String prompt = RefinementPrompt.build(original());
    assertTrue(prompt.contains("JavaFX"));
    assertFalse(prompt.contains("TOP_SECRET_NOTE"));
    assertFalse(prompt.contains("privatealiases"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"not json", "{}", "{\"title\":42}", "[]"})
  void malformedResponseIsRejected(String text) throws Exception {
    assertThrows(IllegalArgumentException.class, () -> RefinementPrompt.parse(text, original()));
  }

  @Test
  void structuredResponsePreservesCategory() throws Exception {
    String json =
        "{\"title\":\"A valid new title\",\"situation\":\"A clear situation for the"
            + " lesson.\",\"lessonText\":\"A clear reusable lesson for the team.\"}";
    assertEquals(
        original().category(),
        RefinementPrompt.parse("```json\n" + json + "\n```", original()).category());
  }

  @Test
  void providerFailureDoesNotChangeLesson() throws Exception {
    var before = original();
    var model = new ModelRefinement(db);
    var request = model.load(aliceLesson);
    assertThrows(
        IllegalStateException.class,
        () ->
            model.generate(
                request,
                new RefinementProvider() {
                  public String source() {
                    return "failure fixture";
                  }

                  public RefinementContent suggest(RefinementContent c) {
                    throw new IllegalStateException("Unavailable");
                  }
                }));
    assertEquals(before, original());
  }
}
