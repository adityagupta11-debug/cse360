package assessment;

/**
 * Immutable lesson projection for an authorized assessor. The revision identifies the exact
 * lesson content reviewed, so a grade cannot silently attach to a later edit.
 *
 * @param id stable TP2 lesson identity
 * @param owner display name of the original contributor
 * @param title lesson title
 * @param category existing TP2 category
 * @param situation existing situation text
 * @param lessonText existing lesson text
 * @param revision opaque storage-generated revision
 */
public record AssessmentLesson(int id, String owner, String title, String category,
    String situation, String lessonText, String revision) {
  /** @return a useful lesson selection label without disclosing assessment feedback */
  @Override public String toString() { return "#" + id + " - " + title + " (" + owner + ")"; }
}
