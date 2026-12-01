"""Portable TP3 build/test/run commands. Requires a JDK 21+ and setup_dependencies.py."""
from pathlib import Path
import argparse
import sys
if hasattr(sys.stdout, "reconfigure"): sys.stdout.reconfigure(encoding="utf-8")
import os
import shutil
import subprocess
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent
LIB = ROOT / 'lib'
CLASSES = ROOT / 'build/classes'
TESTS = ROOT / 'build/test-classes'
REPORTS = ROOT / 'build/reports'
SUITES = [
    'backendTests.BackendTests',
    'kanishTests.ModelTests',
    'kanishTests.CurrentRepoIntegrationTests',
    'kanishTests.CurrentRepoWindowTests',
    'testingAutomation.LessonTestingAutomation',
    'testingAutomation.LessonListTestingAutomation',
    'database.DeletionTests',
    'guiDeleteUser.DeletionViewTests',
    'guiUserLogin.LoginInputTests',
    'passwordPopUpWindow.DynamicPasswordViewTests',
    'guiUserUpdate.FirstUserReloginTests',
    'testingAutomation.TP1RegressionSuite',
]

def command(args):
    subprocess.run(args, cwd=ROOT, check=True)

def build():
    for jar in ['javafx-base.jar','javafx-graphics.jar','javafx-controls.jar','h2.jar']:
        if not (LIB / jar).exists():
            raise SystemExit('Run python3 setup_dependencies.py first.')
    # Avoid stale class files hiding a renamed or removed source class.
    if CLASSES.exists(): shutil.rmtree(CLASSES)
    CLASSES.mkdir(parents=True)
    command(['javac','-encoding','UTF-8','--release','21','--module-path',str(LIB),'-d',str(CLASSES)] + [str(p) for p in (ROOT/'src').rglob('*.java')])
    for p in (ROOT/'src').rglob('*.css'):
        dest=CLASSES/p.relative_to(ROOT/'src'); dest.parent.mkdir(parents=True,exist_ok=True); shutil.copy2(p,dest)
    print('Application compiled successfully.', flush=True)

def compile_tests():
    if TESTS.exists(): shutil.rmtree(TESTS)
    TESTS.mkdir(parents=True)
    command(['javac','-encoding','UTF-8','--release','21','--module-path',str(LIB),'--add-modules','javafx.controls,org.junit.jupiter.api,org.junit.jupiter.params,com.google.gson,jdk.httpserver','-cp',os.pathsep.join([str(CLASSES),str(LIB/'h2.jar')]),'-d',str(TESTS)] + [str(p) for p in (ROOT/'tests').rglob('*.java')])

def java(suite):
    return ['java','--enable-native-access=javafx.graphics','--module-path',str(LIB),'--add-modules','javafx.controls','-cp',os.pathsep.join([str(TESTS),str(CLASSES),str(LIB/'h2.jar')]),suite]

def test(suites):
    compile_tests(); REPORTS.mkdir(parents=True,exist_ok=True)
    for suite in suites:
        result=subprocess.run(java(suite),cwd=ROOT,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,timeout=150)
        (REPORTS/(suite+'.txt')).write_text(result.stdout)
        print(result.stdout,flush=True)
        if result.returncode: raise SystemExit(f'Failed: {suite} (exit {result.returncode})')
        # Inherited testbeds originally printed failures but still returned zero.
        import re
        if re.search(r'(?:Number of tests failed:|Failed:)\s*[1-9]|\| FAIL|\*\*\*Failure',result.stdout):
            raise SystemExit('Failed assertions in '+suite)
    print(f'All {len(suites)} suites passed.',flush=True)

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('action',choices=['build','test','test-junit','run','demo'])
    parser.add_argument('suites',nargs='*')
    args=parser.parse_args()
    build()
    if args.action=='test': test(args.suites or SUITES)
    elif args.action=='test-junit':
        compile_tests(); REPORTS.mkdir(parents=True,exist_ok=True)
        cp=os.pathsep.join([str(TESTS),str(CLASSES),str(LIB/'h2.jar'),str(LIB/'gson.jar')])
        selectors=sum((['--select-class',name] for name in args.suites),[]) if args.suites else ['--scan-class-path']
        junit_reports=REPORTS/'junit'
        if junit_reports.exists(): shutil.rmtree(junit_reports)
        result=subprocess.run(['java','--enable-native-access=javafx.graphics','--module-path',str(LIB),'--add-modules','javafx.controls,jdk.httpserver','-jar',str(ROOT/'tools/junit-console.jar'),'execute','--class-path',cp,'--disable-ansi-colors','--fail-if-no-tests','--reports-dir',str(REPORTS/'junit')]+selectors,cwd=ROOT,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,encoding='utf-8',errors='replace',timeout=180)
        suites=[ET.parse(p).getroot() for p in junit_reports.glob('TEST-*.xml')]
        counts={key:sum(int(s.get(key,'0')) for s in suites) for key in ['tests','failures','errors','skipped']}
        summary='JUnit XML summary: '+', '.join(f'{key}={value}' for key,value in counts.items())
        report=result.stdout+'\n'+summary+'\n'
        (REPORTS/'tp3-junit.txt').write_text(report,encoding='utf-8');print(report)
        if result.returncode:raise SystemExit(result.returncode)
        if not counts['tests'] or counts['failures'] or counts['errors']:
            raise SystemExit('JUnit did not produce a successful fresh execution report.')
    elif args.action=='demo':
        (ROOT/'data').mkdir(exist_ok=True)
        if not (ROOT/'data/TP3Demo.mv.db').exists():command(java('testingAutomation.Tp3DemoData'))
        command(['java','--enable-native-access=javafx.graphics','-Dcse360.db.url=jdbc:h2:./data/TP3Demo','--module-path',os.pathsep.join([str(LIB),str(CLASSES)]),'-m','FoundationsF26/applicationMain.FoundationsMain'])
    elif args.action=='run':
        command(['java','--enable-native-access=javafx.graphics','-Dcse360.db.url=jdbc:h2:./data/Team53','--module-path',os.pathsep.join([str(LIB),str(CLASSES)]),'-m','FoundationsF26/applicationMain.FoundationsMain'])
