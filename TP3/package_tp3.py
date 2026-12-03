"""Build the TP3 submission's generated parts (backlog item 14).

Usage, from the TP3 folder, after python setup_dependencies.py:

    python package_tp3.py <TP3 submission folder>

Creates or replaces, inside the submission folder:
  New Code Javadoc/   Javadoc of the application (src), including package-private members
  Test Code Javadoc/  Javadoc of the test code (tests and src/testingAutomation)
  TP3 Source.zip      the application and test source, build scripts and Eclipse project files

Dependency jars, compiled classes, databases and generated evidence are not put in the zip.
The script stops on the first error, so a partial result is never mistaken for a complete one.
Author: Aditya Gupta (agupt545). Run it again after the final merge, before submission.
"""
from pathlib import Path
import os
import re
import shutil
import subprocess
import sys
import zipfile

import dev

ROOT = Path(__file__).resolve().parent
# Everything that belongs to the application or explains how to build, run and test it.
SOURCE_ITEMS = ['src', 'tests', 'dev.py', 'setup_dependencies.py', 'package_tp3.py',
                'build.ps1', 'run.ps1', 'test.ps1', '.classpath', '.project', '.settings',
                'DEPENDENCIES.md', 'STATISTICS.md', 'KANISH_SPRINT1.md', 'Backend_Requirements.md',
                'MANUAL_GUI_CHECKS_INTEGRATED.md', 'deliverables']
EXCLUDED_PARTS = {'__pycache__', 'bin', 'build', 'lib', 'data', 'tools'}
EXCLUDED_SUFFIXES = {'.class', '.jar', '.db', '.mv.db', '.trace.db', '.pdf', '.mp4', '.mov'}
JAVADOC_MODULES = 'javafx.controls,org.junit.jupiter.api,org.junit.jupiter.params,com.google.gson,jdk.httpserver'


def javadoc_tool():
    found = shutil.which('javadoc')
    if found:
        return found
    # Eclipse users often have java on PATH but not javadoc; use the running JDK's copy.
    settings = subprocess.run(['java', '-XshowSettings:properties', '-version'],
                              capture_output=True, text=True, check=True).stderr
    home = Path(re.search(r'java.home = (.+)', settings).group(1).strip())
    return str(home / 'bin' / ('javadoc.exe' if os.name == 'nt' else 'javadoc'))


def javadoc(name, sources, out):
    target = out / name
    if target.exists():
        shutil.rmtree(target)
    classpath = os.pathsep.join([str(dev.CLASSES), str(dev.TESTS), str(dev.LIB / 'h2.jar')])
    # -private documents package-private classes such as database.StatisticsServices, whose
    # Javadoc states the authorization rules; -Xdoclint:none matches the team's existing runs.
    result = subprocess.run([javadoc_tool(), '-quiet', '-Xdoclint:none', '-private',
                             '-notimestamp', '-encoding', 'UTF-8', '-charset', 'UTF-8',
                             '-docencoding', 'UTF-8', '-windowtitle', 'TP3 Team 53 - ' + name,
                             '--module-path', str(dev.LIB), '--add-modules', JAVADOC_MODULES,
                             '-classpath', classpath, '-d', str(target)]
                            + [str(p) for p in sources],
                            cwd=ROOT, capture_output=True, text=True)
    if result.returncode or not (target / 'index.html').exists():
        raise SystemExit(name + ' failed:\n' + result.stdout + result.stderr)
    print(name, 'generated:', sum(1 for _ in target.rglob('*.html')), 'pages')


def wanted(path):
    relative = path.relative_to(ROOT)
    if any(part in EXCLUDED_PARTS for part in relative.parts):
        return False
    return not any(path.name.endswith(suffix) for suffix in EXCLUDED_SUFFIXES)


def source_zip(out):
    target = out / 'TP3 Source.zip'
    count = 0
    with zipfile.ZipFile(target, 'w', zipfile.ZIP_DEFLATED) as archive:
        for item in SOURCE_ITEMS:
            path = ROOT / item
            if not path.exists():
                continue
            files = [path] if path.is_file() else sorted(p for p in path.rglob('*') if p.is_file())
            for file in files:
                if wanted(file):
                    archive.write(file, Path('TP3') / file.relative_to(ROOT))
                    count += 1
    print('TP3 Source.zip created:', count, 'files,', round(target.stat().st_size / 1024), 'KB')


def main():
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    out = Path(sys.argv[1]).resolve()
    out.mkdir(parents=True, exist_ok=True)
    dev.build()
    dev.compile_tests()
    source = [p for p in sorted((ROOT / 'src').rglob('*.java')) if p.name != 'module-info.java']
    # J.L.'s HW3 JUnit tests live in src/database and src/guiCuratorLesson, so test code is
    # recognized by its JUnit import rather than by folder.
    junit = [p for p in source if 'org.junit' in p.read_text(encoding='utf-8')]
    application = [p for p in source if p not in junit]
    tests = sorted((ROOT / 'tests').rglob('*.java'))
    tests += sorted((ROOT / 'src' / 'testingAutomation').glob('*.java')) + junit
    javadoc('New Code Javadoc', application, out)
    javadoc('Test Code Javadoc', tests, out)
    source_zip(out)


if __name__ == '__main__':
    main()
