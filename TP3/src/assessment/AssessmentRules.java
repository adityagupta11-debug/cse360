package assessment;

/** Pure input rules shared by assessment UI and persistence. See LessonAssessment for policies. */
public final class AssessmentRules {
  /** Maximum raw feedback length, measured in Java UTF-16 code units. */
  public static final int FEEDBACK_MAX = 2000;
  private AssessmentRules() { }

  /**
   * @param score integer score, inclusive range 0-100
   * @param feedback required private feedback
   * @return trimmed feedback suitable for persistence
   * @throws IllegalArgumentException for invalid score or feedback
   */
  public static String validate(Integer score, String feedback) {
    if (score == null || score < 0 || score > 100)
      throw new IllegalArgumentException("Score must be an integer from 0 to 100.");
    if (feedback == null || feedback.isBlank())
      throw new IllegalArgumentException("Private feedback is required.");
    // Bound the raw request, so padding cannot turn an oversized request into a permitted one.
    if (feedback.length() > FEEDBACK_MAX)
      throw new IllegalArgumentException("Private feedback must contain no more than 2000 characters.");
    for (int i = 0; i < feedback.length(); i++) {
      char c = feedback.charAt(i);
      if (Character.isHighSurrogate(c)) {
        if (++i >= feedback.length() || !Character.isLowSurrogate(feedback.charAt(i)))
          throw new IllegalArgumentException("Private feedback contains an incomplete Unicode character.");
      } else if (Character.isLowSurrogate(c)
          || (Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t')) {
        throw new IllegalArgumentException("Private feedback contains an unsupported character.");
      }
    }
    return feedback.strip();
  }

  /**
   * @param input score entered in a text field
   * @return an integer score in the permitted range
   * @throws IllegalArgumentException for missing, fractional, or out-of-range input
   */
  public static int parseScore(String input) {
    // Restrict the grammar/length before parsing: decimal rounding and integer overflow are invalid.
    if (input == null || !input.strip().matches("[0-9]{1,3}"))
      throw new IllegalArgumentException("Score must be an integer from 0 to 100.");
    int score = Integer.parseInt(input.strip());
    if (score > 100) throw new IllegalArgumentException("Score must be an integer from 0 to 100.");
    return score;
  }
}
