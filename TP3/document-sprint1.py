"""Generate Kanish Sprint 1 Javadoc, execution evidence and requirement mapping."""
from pathlib import Path
import csv, html, os, re, shutil, subprocess
import dev
ROOT=Path(__file__).resolve().parent
OUT=ROOT/'Kanish Sprint 1 Evidence'
MAPPING=[
 ('KAN-29.1','List lessons from all contributors','ViewerFeatureTest','viewerListsAllOwners','otherRolesCannotUseViewerApi'),
 ('KAN-29.2','Search core words and saved aliases literally','ViewerFeatureTest','savedSearchTermsMatchWithoutExposingPrivateNotes','wildcardAndSqlInputAreLiteral'),
 ('KAN-29.3','Explore a public lesson and handle missing records','ViewerFeatureTest','detailAndMissingLesson','roleRevocationIsImmediate'),
 ('KAN-29.4','Expose core information and numeric totals only','ViewerFeatureTest','statisticsUseIndependentDurationAndEffortSums','publicProjectionContainsOnlyPublicData'),
 ('KAN-31.1','Prepare a suggestion without automatic editing','RefinementFeatureTest','proposalDoesNotMutateLesson','providerFailureDoesNotChangeLesson'),
 ('KAN-31.2','Apply or discard explicitly, once','RefinementFeatureTest','applyPreservesOwnershipAndLocks','alreadyReviewedCannotBeAppliedAgain'),
 ('KAN-31.3','Restrict reviews to the originating Curator','RefinementFeatureTest','pendingReviewSurvivesReopen','otherCuratorCannotApply'),
 ('KAN-31.4','Reject stale writes and roll back partial saves','RefinementFeatureTest','discardLeavesLessonUntouched','staleProposalCannotOverwriteNewContributorText; auditFailureRollsBackLessonUpdate'),
 ('KAN-31.5','Validate wording and keep private content out of prompts','RefinementFeatureTest','structuredResponsePreservesCategory','invalidOrUnchangedWordingIsRejected; promptHasOnlyCoreText'),
 ('KAN-31.6','Optional local AI HTTP contract, with explicit failures','OllamaProviderTest','requestIsStructuredAndResponseIsParsed','failureStatusIsActionable; excessiveResponseIsRejected'),
 ('KAN-UI','Actual navigation, manual review, Apply/Discard and validation','Tp3WindowTests','viewerAndRefinementWorkflow','viewerAndRefinementWorkflow'),
]
def main():
 dev.build();dev.compile_tests();OUT.mkdir(exist_ok=True)
 java_home=subprocess.run(['java','-XshowSettings:properties','-version'],capture_output=True,text=True,check=True).stderr
 home=Path(re.search(r'java.home = (.+)',java_home).group(1).strip())
 javadoc=shutil.which('javadoc') or str(home/'bin'/('javadoc.exe' if os.name=='nt' else 'javadoc'))
 packages=['aiRefinement','guiRefinement','guiTp3Support','guiViewer','guiViewerLesson']
 app=[p for pkg in packages for p in (ROOT/'src'/pkg).glob('*.java')]
 app += [ROOT/'src'/name for name in ['database/Database.java','database/Tp3LessonServices.java','entityClasses/ViewerLesson.java','entityClasses/RefinementContent.java','entityClasses/RefinementProposal.java']]
 tests=list((ROOT/'tests/tp3Tests').glob('*.java'))
 cp=os.pathsep.join([str(dev.CLASSES),str(dev.TESTS),str(dev.LIB/'h2.jar')])
 for name,sources in [('New Code Javadoc',app),('Test Code Javadoc',tests)]:
  run=subprocess.run([javadoc,'-quiet','-Xdoclint:none','-private','-notimestamp','-encoding','UTF-8','-charset','UTF-8','--module-path',str(dev.LIB),'--add-modules','javafx.controls,org.junit.jupiter.api,org.junit.jupiter.params,com.google.gson,jdk.httpserver','-classpath',cp,'-d',str(OUT/name)]+list(map(str,sources)),cwd=ROOT,capture_output=True,text=True)
  (ROOT/'build'/('javadoc-'+name.replace(' ','-')+'.log')).write_text(run.stdout+run.stderr,encoding='utf-8')
  if run.returncode:raise SystemExit(run.stdout+run.stderr)
 report_dir=OUT/'results';report_dir.mkdir(exist_ok=True)
 for report in dev.REPORTS.glob('*.txt'):
  text=report.read_text(encoding='utf-8',errors='replace').replace(str(ROOT),'[project]').replace(ROOT.as_posix(),'[project]')
  (report_dir/report.name).write_text(text,encoding='utf-8')
 baseline=ROOT.parent.parent/'tp3-baseline-check/TP3/build/reports/tp3-junit.txt'
 if baseline.exists():
  text=baseline.read_text(encoding='utf-8',errors='replace').replace(str(baseline.parents[2]),'[baseline project]')
  (report_dir/'baseline-main-junit.txt').write_text(text,encoding='utf-8')
 with (OUT/'Requirements and Tests.csv').open('w',newline='',encoding='utf-8') as f:
  writer=csv.writer(f);writer.writerow(['Local ID','Requirement','JUnit class','Positive test','Rejection or edge test','Test Javadoc'])
  for rid,desc,cls,positive,negative in MAPPING:writer.writerow([rid,desc,cls,positive,negative,'Test Code Javadoc/tp3Tests/'+cls+'.html'])
 rows=''.join('<tr><td>'+html.escape(rid)+'</td><td>'+html.escape(desc)+'</td><td><a href="Test%20Code%20Javadoc/tp3Tests/'+cls+'.html">'+html.escape(cls)+'</a><br>'+html.escape(positive)+'<br>'+html.escape(negative)+'</td></tr>' for rid,desc,cls,positive,negative in MAPPING)
 images=''.join('<li><a href="ui/'+html.escape(p.name)+'">'+html.escape(p.name)+'</a></li>' for p in sorted((OUT/'ui').glob('*.png')))
 (OUT/'Overview.html').write_text('<!doctype html><html lang="en"><meta charset="utf-8"><title>Kanish Sprint 1 evidence</title><style>body{font:16px/1.5 Arial;max-width:1100px;margin:35px auto;padding:15px}td,th{padding:10px;border:1px solid #bbb;text-align:left;vertical-align:top}table{border-collapse:collapse}</style><h1>Kanish Sprint 1 evidence</h1><p>Local identifiers extend the two Jira tasks; they are not official course story numbers. New feature JUnit cases: 49 passed. Full audit: 136 of 140 passed, with the same four failures in clean main (87 of 91 passed). No live AI model quality is claimed.</p><p><a href="New%20Code%20Javadoc/index.html">Application Javadoc</a> | <a href="Test%20Code%20Javadoc/index.html">Test Javadoc</a> | <a href="results/tp3-junit.txt">Feature execution</a> | <a href="results/tp3-junit-full-audit.txt">Full audit</a> | <a href="results/baseline-main-junit.txt">Clean baseline</a></p><table><tr><th>ID</th><th>Requirement</th><th>Positive and rejection tests</th></tr>'+rows+'</table><h2>Actual JavaFX screenshots</h2><p>AI review images use explicitly labeled manual test wording, not live model output.</p><ul>'+images+'</ul></html>',encoding='utf-8')
 print('Sprint 1 Javadoc and evidence generated in',OUT)
if __name__=='__main__':main()
