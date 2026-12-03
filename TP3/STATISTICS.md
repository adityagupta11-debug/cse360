# TP3 Curator Statistics (backlog item 6)

Owner: Aditya Gupta (agupt545). Branch: `aditya545-statistics`, based on `main` 8e60953.

## User stories

These stories are written in the same style as the received stories. They expand the
instructional team epic about combining time and effort across lessons. ST1-ST4 are local
traceability IDs, not official course story numbers. Every class, method and test that implements
a story names it in its Javadoc.

- **ST1 (derived from the Curator statistics epic).** As a Curator, I can choose a lesson and
  combine the time and effort recorded for it with similar lessons. I see the number of attempts,
  the average, median, shortest and longest time per attempt, the total elapsed time, the total
  member effort and the average effort per attempt. This lets me judge how much work applying a
  lesson really takes. Similar lessons are listed first: these are lessons in the same category.
  I decide which lessons to include.
- **ST2 (derived).** As a Curator, I control whether a lesson's contributor sees the statistics
  saved for that lesson. Saved statistics start hidden. They stay hidden until I choose Share, and
  I can hide them again at any time. Contributors never see numbers I have not reviewed.
- **ST3 (derived).** As a Curator, I can review each member's hours across the combined lessons.
  For each member I see how many attempts they took part in, their total hours, their average per
  attempt and their share of the effort. I can also see every recorded hour behind those totals,
  so I can check them against the saved experiences.
- **ST4 (derived; refines received Contributor story 1, "cannot see extra curator-added
  information").** As a Contributor, when a Curator shares statistics for one of my lessons, I see
  them on that lesson's page, with the date they were calculated. I never see individual members'
  hours, the other lessons that were combined, or which Curator saved the statistics. A Viewer's
  public lesson page is unchanged.

### Definitions agreed for TEAM-M04

- **Attempt:** one saved experience.
- **Duration statistics:** these use each attempt's elapsed hours once, however many members took
  part.
- **Total effort:** the sum of every member's hours.
- **Effort per attempt:** total effort divided by attempts.
- **A member's average:** their total hours divided by the attempts *they* took part in.
- **Rounding:** means and the median are rounded half-up to 2 decimal places. Totals, minimum and
  maximum are exact.
- **Member names:** names are free text, so they are grouped case-insensitively after trimming.
  The first spelling found is the one displayed.

## Design

| Layer | Class | Responsibility |
|---|---|---|
| Entity | `StatisticsAttempt` | One experience: lesson, duration and member efforts only. It carries no what/how text. |
| Entity | `LessonStatistics` | Immutable result. `compute()` is pure arithmetic with no database access. `MemberHours`/`Entry` are Curator-only. |
| Entity | `SharedStatistics` | Saved aggregate snapshot plus visibility. `forContributor()` strips curator data. `summary()` produces the contributor's text. |
| Storage | `StatisticsServices` | Authorization, validation, two-query read (no duplicate counting), transactional save, share/hide. |
| Facade | `Database` | Five synchronized methods: `computeLessonStatistics`, `saveLessonStatistics`, `setLessonStatisticsVisible`, `getSavedLessonStatistics`, `getSharedLessonStatistics`. |
| GUI | `guiStatistics` (MVC) | Curator Statistics page, opened with the **Statistics** button on the Curator Lesson page. |
| GUI | `guiLessonDetails`, `LessonGateway` | The contributor's lesson page shows shared statistics. A default gateway method keeps test gateways unchanged. |

Key decisions and why:

- **Snapshot, not live numbers.** A contributor sees what the Curator reviewed and saved, with its
  date. Live numbers would change without review. Saving always recomputes from storage. The GUI's
  numbers are never trusted.
- **Save only what was on screen.** Any check-box change clears the results and disables Save
  until the Curator computes again.
- **Two queries instead of a JOIN.** Joining experiences to effort rows repeats each experience
  once per member. Summing duration over that join would double or triple it.
- **Reuse reserved schema.** `lessonCuratorDB.summaryVisible` (default FALSE = hidden) and
  `aggregateSummary` were reserved in TP2 (VG09) for this feature. The numbers go in a new
  `lessonStatisticsDB` table, which cascades on lesson deletion. No existing column changes
  meaning. Saving uses a MERGE that lists only `aggregateSummary`, so Curator notes and search
  terms are untouched.
- **Same-kind = same category.** Category is the only classification every lesson must have. The
  Curator can still add any lesson.
- **Privacy.** Every operation rechecks the stored Curator role. Missing, hidden and not-owned
  statistics all return `null` to a contributor, so the reply reveals nothing about other lessons.
  Viewers have no statistics API. `ViewerLesson` is unchanged.

## Tests

```
python dev.py test-junit tp3Tests.LessonStatisticsTest tp3Tests.StatisticsFeatureTest
python dev.py test-junit tp3Tests.Tp3WindowTests
```

| Story | Positive tests | Rejection / edge tests |
|---|---|---|
| ST1 | `LessonStatisticsTest.teamM04Arithmetic`, `medianOfEvenCount`, `roundingIsHalfUp`; `StatisticsFeatureTest.teamM04MergedStatistics`, `deselectingALessonRecomputes` | `emptySelection`, `attemptsOutsideTheSelectionAreIgnored`, `invalidSelectionsAreRejected`, `saveMustIncludeTheLesson` |
| ST2 | `savedStatisticsStartHidden`, `visibilityFollowsCurator`, `resavingKeepsVisibilityAndReplacesNumbers`, `statisticsSurviveRestart` | `cannotShareBeforeSaving`, `onlyCuratorsMayUseStatistics`, `revokedCuratorIsRefused` |
| ST3 | `memberHoursMatchSavedRows`, `membersGroupedIgnoringCaseAndSpaces`, `memberMeanUsesTheirOwnAttempts` | `onlyCuratorsMayUseStatistics` |
| ST4 | `visibilityFollowsCurator`, `LessonStatisticsTest.summaryText` | `otherContributorsNeverSeeStatistics`, `contributorProjectionHidesCuratorData`, `viewerPrivacyUnchanged`, `curatorNotesAndSearchTermsSurviveSaving` |
| GUI | `Tp3WindowTests.curatorStatisticsWorkflow` | Same test: Save is disabled until Compute, and a selection change invalidates the results |
| Model | `modelListsSameCategoryFirst`, `modelPreselectsTheSavedSelection` | `modelRejectsMissingLesson`, `deletingLessonRemovesItsStatistics` |

Results on December 2, 2026:

- **New statistics tests:** 32 JUnit cases, all passing.
- **Full JUnit scan:** 172 cases. 168 pass. The 4 failures are the same inherited failures that
  clean `main` 8e60953 has (140 cases, 136 pass). They are in `LessonStoreSecurityLoggingTest`
  and `LessonStoreSensitiveInfoExposureTest`, listed in `KANISH_SPRINT1.md`.
- **The 12 `dev.py test` suites:** all pass.

The GUI tests were run on Linux with OpenJFX 11 under Xvfb. JavaFX 21 for Linux could not be
downloaded in the build environment, so the two JavaFX 20+ resize-policy constants were swapped
in a temporary copy for that run only. Run the same command on Windows with the project's
JavaFX 21.0.8 before recording.

Manual procedures AG-M01 to AG-M05 are in `deliverables/aditya545/manual-tests/cases.json`, along
with the owner's confirmation of TEAM-M04/M05. These cover what a person must judge: labels,
denominators, layout and the contributor's view.

## Demonstration data

`python dev.py demo` seeds `data/TP3Demo` (delete that file first if it already exists).
`StatisticsDemoData` adds two "Tools and Setup" lessons and three attempts, for five attempts
in three lessons in total. Expected results when all three Tools and Setup lessons are combined:

- 5 attempts in 3 lessons
- Average 1.8 h, median 1.5 h, shortest 0.75 h, longest 3 h
- Total elapsed time 9 h
- Total effort 10 h, 2 h per attempt
- Member totals: Aditya Gupta 2.75 h, Vishwam 2.75 h, Joshua Luther 2.5 h, Kanish Garg 2 h

## Known limits

- **Per-member grouping uses names, not accounts.** This is because experience members are not
  required to have accounts. Two people with the same name are combined.
- **A snapshot does not update by itself.** If experiences change, the Curator must save again.
  The contributor's text shows when the numbers were calculated.
- **Merging with KAN-30.** The KAN-30 branch puts its Search terms button at x 555-680, so the
  Statistics button sits at x 690. When both merge, `Database.java` needs both feature blocks
  kept.
