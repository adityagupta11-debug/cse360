# Aditya (545) screencast segments: Statistics

These are speaking notes for the two screencasts shared with Kanish (backlog items 18 and 20).
They are notes, not recordings. Record with Zoom to the cloud and use the shared-screen
download.

Before recording:

1. Delete `data/TP3Demo.mv.db` if it exists.
2. Run `python dev.py demo`. Sign in as `curator`, `alice`, `bob` or `viewer`; the password is
   `DemoPass1!`.
3. Set the editor font to at least 16 pt, so code is readable at the compressed size.

Time budget:

- **Code screencast (7.3):** must be 5-10 minutes in total. Aim for about 4 minutes from
  Aditya; Kanish covers Viewer/Refinement.
- **Execution screencast (7.5):** must be 8-15 minutes in total. Aim for about 5 minutes from
  Aditya.

## Code screencast (7.3): about 4 minutes

The rubric gives priority to the epic, then new functionality, then changes to TP1/TP2. Keep that
order.

1. **(0:00-0:30) The story first.** Show `STATISTICS.md`, User stories. "The Curator statistics
   epic became four stories. ST1 combines time and effort across lessons. ST2 lets the Curator
   control whether the contributor sees them. ST3 is the Curator's review of each member's
   hours. ST4 is what the contributor sees."
2. **(0:30-1:30) `LessonStatistics.compute`.**
   - Show the class Javadoc's Definitions list, then the method. "Every number is defined on the
     page and here, so the denominators are clear."
   - Point at the comment on the `LinkedHashMap`. "It explains why first-seen order matters: it
     decides how a name is displayed and keeps ties stable."
   - Show the Javadoc line "Tested by LessonStatisticsTest.teamM04Arithmetic...". Say it aloud,
     because the rubric checks that the documentation names its tests.
3. **(1:30-2:30) `StatisticsServices`.**
   - Open the class Javadoc's authorization rules.
   - Then show the `attempts()` Javadoc. "The obvious way is one JOIN. It returns each experience
     once per member, so a three-member attempt's duration would be counted three times. That's
     why there are two queries, and the comment says so."
   - Show `save()`. "It recomputes from storage and never trusts the screen's numbers. The
     snapshot and the summary are written in one transaction. The MERGE lists only
     aggregateSummary, so Curator notes and search terms are kept."
4. **(2:30-3:15) GUI MVC.**
   - Show `ControllerStatistics` Javadoc on `lastComputed`. "Save sends exactly the lessons that
     were computed. Changing a check box disables Save. A Curator can't save numbers they never
     saw."
   - Show the one Statistics button added to `ViewCuratorLesson` in the reserved row.
5. **(3:15-4:00) Changes to TP1/TP2 code.**
   - Show the `LessonGateway.statistics` default method and `ControllerLessonDetails.load`. "The
     contributor page loads statistics separately, so a statistics failure can never hide the
     lesson."
   - Finally, open `New Code Javadoc/guiStatistics/ViewStatistics.html` in the browser. This
     shows the generated Javadoc.

## Execution screencast (7.5): about 5 minutes

Speak to a non-technical manager. Say what each number means, not how it is computed.

1. **(0:00-0:30) Why it matters.** "Curators want to know how much work applying a lesson really
   takes. Contributors record each attempt's elapsed time and each member's hours. This feature
   turns those records into statistics, and the Curator decides what contributors see."
2. **(0:30-2:00) ST1.**
   - Sign in as `curator`. Open *JavaFX launch configuration* and press **Statistics**.
   - Press **Select same category**, then **Compute statistics**.
   - Read the results: "five attempts across three Tools and Setup lessons. On average an attempt
     took 1.8 hours. Half took 1.5 hours or less. The shortest was 45 minutes and the longest
     3 hours. The team spent 10 hours of effort in total, 2 hours per attempt. Effort can exceed
     elapsed time because people work in parallel."
3. **(2:00-2:45) ST3.**
   - Point at the Member hours table (Curators only). Select **Aditya Gupta**.
   - "2.75 hours over two attempts: 1.5 hours on the H2 lesson and 1.25 on the JavaFX lesson. The
     Curator can check every total against the original records."
4. **(2:45-4:15) ST2 and ST4.**
   - Press **Save statistics**. Read: "Saved, HIDDEN."
   - Log out and sign in as `alice`. Open My Lessons, then the JavaFX lesson: no statistics.
   - Sign back in as `curator`. Open Statistics and press **Share with contributor**.
   - Sign in as `alice` again. Show the *Curator statistics* section. "Alice sees the totals and
     averages with the date they were calculated. She does not see anyone's individual hours or
     which Curator saved them."
   - Show `bob`'s *Install the H2 driver* lesson. "Bob's lesson was combined but has no shared
     statistics of its own, so he sees none."
5. **(4:15-4:45) Control is reversible.** As `curator`, press **Hide from contributor**. Show that
   Alice's section is gone.
6. **(4:45-5:00) Close.** "Curators get evidence-based effort numbers. Contributors get feedback
   only when a Curator decides it is ready. Member-level hours stay with the instructional team."

## Status-summary reminder

Your own stand-up recordings must come from the real meetings. Nothing here substitutes for
them.
