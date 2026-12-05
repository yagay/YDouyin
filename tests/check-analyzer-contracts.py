from pathlib import Path
import re, xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[1]
p=root/'app/src/main/java/com/yagay/ydouyin'
def source_file(name):
 matches=list(p.rglob(name))
 assert len(matches)==1, (name,matches)
 return matches[0]

rows=re.findall(r'new Spec\((\d+),"([^"]+)","([^"]+)",',source_file('AnalyzerProbes.java').read_text())
evidence=[tuple(l.split('\t')[:3]) for l in (root/'tests/evidence/analyzer-apk-contracts.txt').read_text().splitlines() if l and not l.startswith('#')]
assert len(rows)==110 and rows==evidence
assert len(set(rows))==len(rows)
assert set(int(g) for g,_,_ in rows)==set(range(10))
assert 'RuntimeAnalyzer.initialize' in source_file('YDouyinHook.java').read_text()
assert 'RuntimeAnalyzer.show' in source_file('HostLongPress.java').read_text()
assert 'Analyzer/' in source_file('HookRegistry.java').read_text()
assert 'chain.proceed()' in source_file('RuntimeAnalyzer.java').read_text()
assert 'HookRegistry.external' in source_file('RuntimeAnalyzer.java').read_text()
assert 'ACTION_CREATE_DOCUMENT' in source_file('AnalyzerExportActivity.java').read_text()
xml=ET.parse(root/'app/src/main/AndroidManifest.xml');ns='{http://schemas.android.com/apk/res/android}'
assert any(a.get(ns+'name')=='.AnalyzerExportActivity' for a in xml.findall('.//activity'))
print('110 APK signature rows and 9 analyzer integration checks passed')
