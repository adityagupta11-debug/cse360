package entityClasses;

/**
 * KAN-31: persisted review state, separate from the live lesson until explicit Apply. The server
 * creates the UUID; status is PENDING, APPLIED or DISCARDED. Tested by RefinementFeatureTest.
 *
 * @author Kanish Garg
 */
public record RefinementProposal(
    String id,
    int lessonId,
    RefinementContent original,
    RefinementContent suggested,
    String source,
    String status) {}
