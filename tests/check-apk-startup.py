#!/usr/bin/env python3
"""Validate class definitions in the actual built APK, not just Gradle compilation."""
import pathlib, struct, sys, zipfile
apk=pathlib.Path(sys.argv[1])
defined=set()
referenced=set()
structural=set()
dex_count=0
with zipfile.ZipFile(apk) as z:
 for name in z.namelist():
  if not (name.startswith('classes') and name.endswith('.dex')): continue
  dex_count+=1
  data=z.read(name)
  assert data[:4]==b'dex\n', name
  u32=lambda pos:struct.unpack_from('<I',data,pos)[0]
  strings=u32(60); types=u32(68); size=u32(96); classes=u32(100)
  def descriptor(idx):
   pos=u32(strings+4*u32(types+4*idx))
   while data[pos]&128:pos+=1
   pos+=1
   return data[pos:data.index(b'\0',pos)].decode('utf-8',errors='replace')
  for i in range(size):
   pos=classes+32*i
   defined.add(descriptor(u32(pos)))
   parent=u32(pos+8)
   if parent!=0xffffffff:structural.add(descriptor(parent))
   interfaces=u32(pos+12)
   if interfaces:
    for j in range(u32(interfaces)):
     structural.add(descriptor(struct.unpack_from('<H',data,interfaces+4+2*j)[0]))
  # Field and method ID owners and declared types are runtime linkage, unlike
  # a compiler marker appearing only in the DEX type/annotation tables.
  for i in range(u32(80)):
   owner,typ=struct.unpack_from('<HH',data,u32(84)+8*i)
   structural.update((descriptor(owner),descriptor(typ)))
  for i in range(u32(88)):
   owner,proto=struct.unpack_from('<HH',data,u32(92)+8*i)
   structural.add(descriptor(owner))
   pos=u32(76)+12*proto
   structural.add(descriptor(u32(pos+4)))
   params=u32(pos+8)
   if params:
    for j in range(u32(params)):
     structural.add(descriptor(struct.unpack_from('<H',data,params+4+2*j)[0]))
  for i in range(u32(64)):referenced.add(descriptor(i))
required=['Lcom/yagay/ydouyin/'+n+';' for n in ('SettingsActivity','YDouyinApp','SettingsConnection','ServiceBridge','StartupComponentFactory','StartupRecoveryActivity','StartupDiagnostics','YDouyinHook','PanelSettingsActivity','SettingsSurface','SettingsCatalog','SettingsStore','UiTheme','UiComponents','SettingsExpansionRenderer','DiagnosticExportActivity','DiagnosticEvents','DiagnosticFeatures')]
required+=['Lio/github/libxposed/service/XposedService;','Lio/github/libxposed/service/XposedServiceHelper;']
required+=['Lcom/yagay/xhongguo/ui/'+n+';' for n in ('UiTheme','UiPalette','UiMetrics','UiIcon','CommonUiComponents','SharedNavigation','SettingsSwitchDrawable')]
required+=['Lcom/yagay/common/'+n+';' for n in ('SettingsTools','SettingsWriter','CommonExpansion','EvidenceLedger','EvidenceStage','EventJournal','ReportZip')]
required+=['Lcom/yagay/xhongguo/ui/'+n+';' for n in ('CommonSettingsRow','CommonDashboardCards','CommonCatalogHost','CommonDashboardPages','CommonSystemBars')]
missing=set(required)-defined
assert not missing, 'Missing packaged classes: '+str(sorted(missing))
assert 'Lio/github/libxposed/api/XposedInterface;' not in defined, 'Framework API must remain compileOnly'
print('APK class definition check passed: '+str(len(required))+' required classes')

assert dex_count, 'No DEX files found'
# AGP 9.2.0 issue 504996348: the RecordTag global synthetic may be
# referenced by records but absent from every packaged DEX.
synthetic = 'Lcom/android/tools/r8/RecordTag;'
if synthetic in referenced:
 assert synthetic in defined, 'Missing RecordTag definition (AGP issue 504996348)'
 print('RecordTag: referenced and defined in APK')
else:
 print('RecordTag: not referenced')
# R8's SyntheticMarker writes SynthesizedClassV2 as compiler metadata.
# https://r8.googlesource.com/r8.git/+/7e3c889fea0861ce1a5054a9bad1cb9ee49692f5/src/main/java/com/android/tools/r8/synthesis/SyntheticMarker.java
# Only this exact marker is exempt, and only when absent from structural linkage.
marker='Lcom/android/tools/r8/annotations/SynthesizedClassV2;'
metadata_only={marker} if marker not in structural else set()
missing_synthetics={x for x in referenced if x.startswith('Lcom/android/tools/r8/') and x not in defined}-metadata_only
if marker in referenced and marker not in defined and marker in metadata_only:
 print('SynthesizedClassV2: compiler metadata marker (not a runtime class requirement)')
assert not missing_synthetics, 'Missing R8 synthetic definitions: '+str(sorted(missing_synthetics))
print('R8 synthetic closure passed across '+str(dex_count)+' DEX files')
