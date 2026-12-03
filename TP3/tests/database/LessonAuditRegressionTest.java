package database;

import static org.junit.jupiter.api.Assertions.*;
import database.Database.LessonResult;
import java.sql.Statement;
import org.junit.jupiter.api.Test;

class LessonAuditRegressionTest extends LessonStoreTestFixture {
  @Test
  void deletionFailureKeepsLesson() throws Exception {
    login("alice");
    try (Statement s = oracle.createStatement()) {
      s.execute("DROP TABLE lessonDeletionHistoryDB");
    }
    assertEquals(LessonResult.DATABASE_ERROR, db.deleteLesson(aliceId, "alice", true));
    assertNotNull(db.getLesson(aliceId));
    assertEquals(LessonResult.SUCCESS,
        db.updateLesson(edited(aliceId, "alice", "Lesson retained after rollback"), "alice"));
  }

  @Test
  void legacyLockFailureKeepsOriginalState() throws Exception {
    login("carol");
    try (Statement s = oracle.createStatement()) {
      s.execute("DROP TABLE lessonLockHistoryDB");
    }
    assertEquals(LessonResult.DATABASE_ERROR, db.setFieldLock(aliceId, "Title", true));
    login("alice");
    assertFalse(db.getLesson(aliceId).isTitleLocked());
  }

  @Test
  void legacyLocksShareHistoryAndIgnoreRepeats() {
    login("carol");
    assertEquals(LessonResult.SUCCESS, db.setLessonLock(aliceId, true));
    assertEquals(LessonResult.SUCCESS, db.setLessonLock(aliceId, true));
    assertEquals(1, db.getLockHistory(aliceId).size());
    assertEquals("carol", db.getLockHistory(aliceId).get(0).actor());
    assertEquals(LessonResult.SUCCESS, db.setLessonLock(aliceId, false));
    assertEquals(2, db.getLockHistory(aliceId).size());
  }

  @Test
  void deletionRecordsActorTitleAndTimeOnce() throws Exception {
    login("alice");
    assertEquals(LessonResult.SUCCESS, db.deleteLesson(aliceId, "alice", true));
    assertEquals(LessonResult.NOT_FOUND, db.deleteLesson(aliceId, "alice", true));
    try (var q = oracle.prepareStatement(
        "SELECT actor,title,deletedAt FROM lessonDeletionHistoryDB WHERE lessonId=?")) {
      q.setInt(1, aliceId);
      try (var rows = q.executeQuery()) {
        assertTrue(rows.next());
        assertEquals("alice", rows.getString(1));
        assertFalse(rows.getString(2).isBlank());
        assertNotNull(rows.getTimestamp(3));
        assertFalse(rows.next());
      }
    }
  }
}
