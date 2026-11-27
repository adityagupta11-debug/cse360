package entityClasses;

import java.time.LocalDateTime;

/*******
 * <p> Title: LockEvent Record. </p>
 *
 * <p> Description: One entry in a lesson's lock history: a Curator locked or unlocked a whole
 * lesson or one of its fields at a certain time.  The TP3 aspect "Curator locks an entire
 * lesson or individual fields after assessment" requires every lock and unlock to record who
 * made it and when (TP3 Testing Requirements, TR-12), so that the instructional team can
 * explain any change to graded content, for example during a regrade.</p>
 *
 * <p> A LockEvent is created only by the database layer, from a change that actually
 * happened.  It is a record (immutable), so no screen or caller can alter a history entry
 * after it has been read.</p>
 *
 * <p> Copyright: Joshua Luther © 2026 </p>
 *
 * @param lessonId the lesson that was locked or unlocked
 * @param target what was locked or unlocked: "Entire lesson", or one of the field names
 * 		"Title", "Category", "Situation", or "Lesson"
 * @param locked true if this entry records a lock, false if it records an unlock
 * @param actor the username of the Curator who made the change, taken from the signed-in
 * 		session, never from caller input
 * @param changedAt when the change was saved
 *
 * @author Joshua Luther
 *
 * @version 1.00	2026-11-13	Initial version for the HW3 Task 5 prototype
 *
 */
public record LockEvent(int lessonId, String target, boolean locked, String actor,
		LocalDateTime changedAt) {

	/**********
	 * <p> Method: String describe() </p>
	 *
	 * <p> Description: A one-line, human-readable form of this entry for a history list,
	 * for example "carol locked Title".</p>
	 *
	 * @return the description, without the time
	 */
	public String describe() {
		return actor + (locked ? " locked " : " unlocked ") + target;
	}
}
