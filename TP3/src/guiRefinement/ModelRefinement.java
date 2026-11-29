package guiRefinement;

import aiRefinement.*;
import database.Database;
import entityClasses.*;

/**
 * KAN-31 model: authenticates before sending core text to an AI tool, persists a proposal rather
 * than auto-editing, and exposes explicit Apply/Discard. Tested by RefinementFeatureTest.
 *
 * @author Kanish Garg
 */
public final class ModelRefinement {
  private final Database database;

  public ModelRefinement(Database database) {
    this.database = java.util.Objects.requireNonNull(database);
  }

  public record Request(int lessonId, int curatorId, RefinementContent original) {}

  /** Capture current core text and the authenticated reviewer. Tested by onlyCuratorsMayRefine. */
  public Request load(int id) throws Exception {
    return new Request(id, database.getAuthenticatedCuratorId(), database.getRefinementContent(id));
  }

  /** Persist a pending proposal without editing the lesson. Tested by proposalDoesNotMutateLesson. */
  public RefinementProposal prepare(Request request, RefinementContent candidate, String source)
      throws Exception {
    return database.createRefinementProposal(
        request.lessonId(), request.curatorId(), request.original(), candidate, source);
  }

  /** Obtain provider wording and reject session changes before persistence. Tested by changedSessionWhileToolRunsIsRejected and providerFailureDoesNotChangeLesson. */
  public RefinementProposal generate(Request request, RefinementProvider provider)
      throws Exception {
    // Do not call even a local tool after this session has been revoked or switched.
    if (database.getAuthenticatedCuratorId() != request.curatorId())
      throw new SecurityException("Reload this lesson with the current account.");
    return prepare(request, provider.suggest(request.original()), provider.source());
  }

  /** Apply the stored proposal once, with stale-content checks. Tested by applyPreservesOwnershipAndLocks and staleProposalCannotOverwriteNewContributorText. */
  public void apply(String id) throws Exception {
    database.reviewRefinement(id, true);
  }

  /** Record rejection without changing the lesson. Tested by discardLeavesLessonUntouched. */
  public void discard(String id) throws Exception {
    database.reviewRefinement(id, false);
  }
}
