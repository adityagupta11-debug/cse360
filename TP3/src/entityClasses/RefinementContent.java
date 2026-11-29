package entityClasses;

/**
 * KAN-31: an immutable core snapshot shared by prompt generation and optimistic concurrency.
 * Private curator data is deliberately absent. Tested by RefinementFeatureTest.
 *
 * @author Kanish Garg
 */
public record RefinementContent(
    String title, String category, String situation, String lessonText) {}
