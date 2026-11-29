# Kanish - TP3 Sprint 1

Tasks: KAN-29 (Viewer) and KAN-31 (AI refinement). Base: main 9145011.

## Run

From TP3, use a JDK 21+ and Python 3:

```
python setup_dependencies.py
python dev.py run
```

For an isolated demonstration:

```
python dev.py demo
```

Demo-only accounts: `viewer` (Viewer), `curator` (Curator), `alice` and `bob`
(Contributors). Password: `DemoPass1!`. Demo data uses `data/TP3Demo`; normal launches
use `data/Team53`. Restarting the demo does not reseed or restore deleted examples.

## Viewer (KAN-29)

The Viewer home lists every lesson, supports keyword search and opens read-only details.
Search is case-insensitive; multiple whitespace-separated terms must all match. Saved
`lessonCuratorDB.searchTerms` are included. Percent, underscore, quote and backslash are
literal input. Blank search lists everything. Search text is limited to 2,000 characters.

Details expose only core fields, contributor name, experience count, total elapsed hours
and total member effort. Private notes, assessments and feedback are absent from the
projection, SQL result and scene. Statistics are computed from existing experience/effort
rows without duplicating duration per participant. Aditya's statistics feature can replace
or extend these numeric totals through `ViewerLesson` while keeping private fields out.

## AI wording review (KAN-31)

From Curator Home, open a lesson and choose **Refine wording**.

1. Choose **Copy AI prompt** and use the team's chosen AI tool. The prompt contains only
   title, situation and lesson text. Copying reloads the current lesson into the form.
2. Paste the returned title, situation and lesson wording into the proposed column.
3. Name the actual tool/model in the source field and choose **Review pasted wording**.
4. Compare original and proposed wording. Choose **Apply reviewed wording** or **Discard suggestion**.

Preparing a review does not change the lesson. Apply is explicit and transactional; it
preserves author, category and locks, marks the lesson curator-edited, and rejects a stale
snapshot or an already-reviewed proposal. Discard leaves lesson text unchanged. Reviews
are private to the originating Curator account and survive restart. Role changes and logout
are checked by persistence. A Curator may refine a locked lesson: locks restrict Contributor
writes, consistent with the existing lock feature.

The team has not selected an AI service. Manual input is the default. For optional local
generation, install/run Ollama separately, install a model of your choice, set
`TP3_OLLAMA_MODEL` to that installed model, and launch the app from the same environment.
No model is downloaded by the project and no API key is stored. The local adapter posts to
`http://127.0.0.1:11434/api/generate` with `stream=false` and structured JSON output.
[Ollama API reference](https://docs.ollama.com/api/generate).

No live model output or semantic-quality evaluation is claimed. HTTP tests use an explicit
local stub; GUI tests use labeled manual text fixtures. Use actual tool output and identify
its source for the final AI demonstration. A team-selected remote provider can implement
`RefinementProvider`; private notes and assessments must remain outside its input.

## Tests

```
python dev.py test-junit tp3Tests.ViewerFeatureTest tp3Tests.RefinementFeatureTest tp3Tests.OllamaProviderTest tp3Tests.Tp3WindowTests
python dev.py test
python dev.py test-junit
```

The feature command passes 49 JUnit cases, including a real JavaFX workflow. Assertions
cover search terms, public-only projections, totals, ownership/role checks, persistence,
Apply/Discard, stale changes, session switches, atomic rollback and HTTP failure handling.
The selected fixture tests are not an AI model-quality evaluation.

The full JUnit audit has 140 cases: 136 pass and four inherited tests fail. A clean checkout
of main 9145011 has the same four failures among its 91 cases (87 pass). No tests are disabled
or weakened. The inherited failures are:

- `LessonStoreSecurityLoggingTest.deletionIsRecorded` (legacy deletion audit).
- `LessonStoreSecurityLoggingTest.lockIsRecorded` (legacy `setLessonLock` audit).
- `LessonStoreSensitiveInfoExposureTest.othersIdsLookMissing` for Bob (NOT_OWNER vs NOT_FOUND).
- `LessonStoreSensitiveInfoExposureTest.noSessionLearnsNothingAboutValidation` (validation before authorization).

These shared legacy-store issues need team ownership; this branch does not mark the full
TP3 project ready. Joshua's Curator model/lock-history tests pass. JavaFX on JDK 25 prints
its existing deprecation warning.

## Integration

- `Database.searchViewerLessons` / `getViewerLesson`: the Viewer boundary.
- `Database.getRefinementContent` / `createRefinementProposal` / `reviewRefinement`: Curator review boundary.
- `Tp3LessonServices`: uses the existing connection and stable authenticated session ID.
- New storage: `lessonRefinementReviewDB` only. Existing public APIs remain available.
- The Curator screen change is one button, `curator-refine`, in the space reserved for other features.
- Aditya's search-term work should save terms in the existing `lessonCuratorDB.searchTerms` field.
- Application/test Javadoc is generated by `python document-sprint1.py` into the evidence folder.
- Source and tests belong in Git. Generated evidence, dependency jars and databases are excluded.

The submitted TP2 ZIP was compared with repository TP2; its final additions are preserved in
that ZIP. The team's TP3 branch is an HW3-derived scaffold with Joshua's newer lock GUI, so
this contribution builds on that scaffold instead of replacing teammates' code with TP2.

## Sprint 2 and personal deliverables

Consolidate each member's manual procedures into `Manual Tests.pdf`; add your UML to the
team design; prepare the Code and Execution screencasts with Aditya (545). Your November 27
status summary must come from the real meeting recording. No historical meeting evidence,
signatures or recordings are supplied by the code.

The shared Team Norms still say six standups at 24-hour spacing. The TP3 Canvas instructions
require at least four at 48-hour spacing, with two per week. Joshua owns the norms PDF and
should reconcile that wording. Do not treat the older TP2 wording as the TP3 minimum.
