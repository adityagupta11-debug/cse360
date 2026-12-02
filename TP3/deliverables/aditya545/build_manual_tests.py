"""Build 'Manual Tests - Statistics.pdf' from manual-tests/cases.json (Aditya Gupta, agupt545).

Usage, from TP3:  python deliverables/aditya545/build_manual_tests.py
Uses the same fields as Kanish's cases.json so the sections can be merged into the team's
Manual Tests.pdf. Requires reportlab (pip install reportlab).
"""
from pathlib import Path
import html
import json

from reportlab.lib import colors
from reportlab.lib.pagesizes import letter
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.platypus import KeepTogether, Paragraph, SimpleDocTemplate, Spacer

HERE = Path(__file__).resolve().parent
styles = getSampleStyleSheet()
body = ParagraphStyle('Body', parent=styles['Normal'], fontName='Helvetica', fontSize=10.5,
                      leading=14, spaceAfter=4)
level2 = ParagraphStyle('Level2', parent=body, leftIndent=18)
level3 = ParagraphStyle('Level3', parent=body, leftIndent=36)
for name, size in [('Title', 18), ('Heading2', 13)]:
    styles[name].fontName = 'Helvetica-Bold'
    styles[name].fontSize = size
    styles[name].textColor = colors.black
    styles[name].alignment = 0


def para(text, style=body):
    return Paragraph(html.escape(text).replace('\n', '<br/>'), style)


def main():
    cases = json.loads((HERE / 'manual-tests' / 'cases.json').read_text(encoding='utf-8'))
    story = [Paragraph('Manual Tests - Curator Statistics', styles['Title']),
             para('TP3 - Team 53 - Aditya Gupta (agupt545). Backlog item 6. Prepared December 2, '
                  '2026, for merging into the team\'s Manual Tests.pdf.'),
             Paragraph('1. Scope and setup', styles['Heading2']),
             para('1.1 These procedures cover what JUnit cannot judge: whether labels, '
                  'denominators and the visibility state are understandable, keyboard and '
                  'small-window use, and what each role sees. Stored outcomes are automated in '
                  'StatisticsFeatureTest, LessonStatisticsTest and '
                  'Tp3WindowTests.curatorStatisticsWorkflow.', level2),
             para('1.2 Setup: from TP3 run python setup_dependencies.py; delete '
                  'data/TP3Demo.mv.db if present; run python dev.py demo. Accounts curator, '
                  'alice, bob and viewer use the demo-only password DemoPass1!. Never use '
                  'Team53 data.', level2),
             para('1.3 Pass or fail: a test passes only when every expected statement is '
                  'observed. Record tester, date, commit, actual result and status; leave a test '
                  'Not run rather than inferring a result from JUnit.', level2)]
    for number, case in enumerate(cases, start=2):
        block = [Paragraph(f"{number}. {case['id']} - {case['name']}", styles['Heading2']),
                 para(f"{number}.1 Requirement: {case['requirement']} (owner {case['owner']})",
                      level2),
                 para(f"{number}.2 Why manual: {case['why_manual']}", level2),
                 para(f"{number}.3 How to run", level2),
                 para(f"{number}.3.1 Input and preconditions: {case['preconditions']}", level3),
                 para(f"{number}.3.2 Steps: {case['steps']}", level3),
                 para(f"{number}.4 Expected output and success: {case['expected']} The test "
                      'fails if any statement differs.', level2),
                 para(f"{number}.5 Related automated evidence: "
                      f"{case['automated_or_dependency']}", level2)]
        story.append(KeepTogether(block))
        story.append(Spacer(1, 6))
    out = HERE / 'Manual Tests - Statistics.pdf'
    SimpleDocTemplate(str(out), pagesize=letter, leftMargin=48, rightMargin=48, topMargin=42,
                      bottomMargin=42, title='Manual Tests - Curator Statistics',
                      author='Aditya Gupta').build(story)
    print('Wrote', out)


if __name__ == '__main__':
    main()
