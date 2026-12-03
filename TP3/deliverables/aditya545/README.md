# Aditya Gupta (agupt545): TP3 deliverables

| Backlog item | Status | Where |
|---|---|---|
| 6: Statistics, with JUnit tests, Javadoc and comments | Implemented on branch `aditya545-statistics` | `STATISTICS.md`; code in `src/guiStatistics`, `src/database/StatisticsServices.java`, `src/entityClasses/{LessonStatistics,SharedStatistics,StatisticsAttempt}.java`; tests in `tests/tp3Tests/{StatisticsFeatureTest,LessonStatisticsTest}.java` and `Tp3WindowTests.curatorStatisticsWorkflow` |
| 14: New Code Javadoc folder and TP3 Source.zip | Script ready | Run `python package_tp3.py "<path to TP3 submission folder>"` after the final merge. It also builds `Test Code Javadoc`. |
| 18: Code screencast, with Kanish | Script ready; still to record | `recording/SCREENCAST_SCRIPTS.md` |
| 20: Execution screencast, with Kanish | Demo data and script ready; still to record | `python dev.py demo` (seeds `StatisticsDemoData`), then `recording/SCREENCAST_SCRIPTS.md` |
| 22: Canvas verification and peer evaluation | Personal; still to do | Must be done by Aditya himself in Canvas and the Google Form |

Other files in this folder:

- `manual-tests/cases.json`: the manual tests AG-M01 to AG-M05, plus the owner confirmation of
  TEAM-M04 and TEAM-M05. It uses the same fields as Kanish's file.
- `Manual Tests - Statistics.pdf`: the same tests as a multilevel outline. Rebuild it with
  `python deliverables/aditya545/build_manual_tests.py`.
- `design/Statistics.asta` and `design/Statistics Class Diagram.png`: the Astah class diagram,
  ready to be added to the team's `Detailed Design.pdf`. The use cases and the CRC information are in
  `STATISTICS.md` (Design).
