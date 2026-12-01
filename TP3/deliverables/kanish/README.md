# Kanish - TP3 deliverables

- The native Astah project and nine editable diagrams are kept in the local handoff package and shared Drive folder.
- Diagram construction source is also retained locally; design artifacts are currently excluded from Git.
- `manual-tests/cases.json`: ten feature procedures and six team integration procedures.
- `recording/ai-wording-response.json`: AI-proposed wording for manual paste/review, not a claimed Ollama response.
- `recording/wording-review.txt`: comparison with the original meaning.
- `build_deliverables.py`: generates plain PDFs using ReportLab, Pillow and pypdf.

Generated PDFs and diagram exports are supplied in the handoff package. They have no footer or page-number strip. The images are exported by Astah from the editable project.

## Generate documents

From TP3, run `python deliverables/kanish/build_deliverables.py <output-folder>`.
First export the Astah diagrams to `<output-folder>/design/images/`. Use Astah's Export Image command or its supplied `astah-command.bat -image all -f <project.asta> -t png -o <output-folder>/design/images`.

## Verification and remaining work

The 49 feature JUnit cases pass. The full audit has 136 passing cases out of 140; the same four failures occur on unchanged main 9145011. The runner checks fresh JUnit XML and supports UTF-8 console output on Windows.

The manual results sheet starts as Not run. Execute keyboard, semantic-review and recording checks rather than substituting automated results for personal observations. These can be performed during screencast preparation.

Other feature owners must confirm and execute TEAM-M01 to TEAM-M06 on their final screens. Assessment, statistics and AI search-term features were absent from main when these documents were prepared. Their work and the final shared submission cannot be certified by this contribution.

Kanish's Code and Execution recording portions are paired with Aditya (545). The design contribution is for Aditya (515) to combine into the team's Detailed Design.pdf. Genuine standup recordings, final videos, personal peer evaluation and the Canvas receipt must come from their actual completion.
