#!/usr/bin/env python3
"""Desktop SQL and static registry contract checks; not Android instrumentation."""
import pathlib,re,sqlite3
p=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/yagay/ydouyin'
def source_file(name):
 matches=list(p.rglob(name))
 assert len(matches)==1, (name,matches)
 return matches[0]
source=source_file('LocalDataStore.java').read_text()
count=0
def check(value,message):
 global count
 assert value,message
 count+=1
# Execute the production schema strings for both clean installation and upgrade.
watch=re.search(r'String WATCH="([^"]+)"',source)[1]
index=re.search(r'String INDEX="([^"]+)"',source)[1]
migration=re.search(r'd\.execSQL\("(CREATE TABLE migration[^\"]+)"\)',source)[1]
new=re.findall(r'd\.execSQL\("(CREATE TABLE (?:download_record|bookmark|progress)[^\"]+)"\)',source)
check(len(new)==3,'v2 tables')
for upgrade in (False,True):
 db=sqlite3.connect(':memory:')
 for ddl in (watch,index,migration): db.execute(ddl)
 if upgrade:
  db.execute('INSERT INTO watch VALUES (?,?,?,?,?)',('100','existing',10,5,20))
  db.execute('INSERT INTO migration VALUES (?)',('watch-v1',))
 for ddl in new:db.execute(ddl)
 if upgrade:
  check(db.execute('SELECT title FROM watch WHERE id=?',('100',)).fetchone()==('existing',),'keep watch record')
  check(db.execute('SELECT name FROM migration').fetchone()==('watch-v1',),'keep migration marker')
 db.commit()
 # Mimic migration from newest-first legacy order: insert in reverse, dedup preserving first occurrence.
 old=[12,9,12,8,7]; unique=list(dict.fromkeys(old))
 for n in reversed(unique):db.execute('INSERT OR REPLACE INTO download_record(id) VALUES (?)',(n,))
 db.execute('INSERT INTO migration VALUES (?)',('download-v2',));db.commit()
 def ids():return [x[0] for x in db.execute('SELECT id FROM download_record ORDER BY seq DESC')]
 check(ids()==[12,9,8,7],'migration order and dedup')
 db.execute('INSERT OR REPLACE INTO download_record(id) VALUES (?)',(8,))
 check(ids()==[8,12,9,7],'re-record moves to front')
 db.execute('DELETE FROM download_record WHERE id=?',(12,));db.commit()
 check(ids()==[8,9,7],'delete one only')
 check(db.execute('SELECT 1 FROM migration WHERE name=?',('download-v2',)).fetchone()==(1,),'no deleted record resurrection')
 for n in range(100,405):db.execute('INSERT OR REPLACE INTO download_record(id) VALUES (?)',(n,))
 db.execute('DELETE FROM download_record WHERE seq IN (SELECT seq FROM download_record ORDER BY seq DESC LIMIT -1 OFFSET 300)')
 check(len(ids())==300 and ids()[0]==404 and ids()[-1]==105,'download limit')
 db.execute('INSERT OR REPLACE INTO bookmark(id,title) VALUES (?,?)',('1','first'))
 db.execute('INSERT OR REPLACE INTO bookmark(id,title) VALUES (?,?)',('2','second'))
 db.execute('INSERT OR REPLACE INTO bookmark(id,title) VALUES (?,?)',('1','updated'))
 check(db.execute('SELECT id,title FROM bookmark ORDER BY seq DESC').fetchall()==[('1','updated'),('2','second')],'bookmark recency and update')
 db.execute('DELETE FROM bookmark WHERE id=?',('2',));check(db.execute('SELECT id FROM bookmark').fetchall()==[('1',)],'atomic bookmark delete')
 for n in range(3,110):db.execute('INSERT OR REPLACE INTO bookmark(id,title) VALUES (?,?)',(str(n),'x'))
 db.execute('DELETE FROM bookmark WHERE seq IN (SELECT seq FROM bookmark ORDER BY seq DESC LIMIT -1 OFFSET 100)')
 check(db.execute('SELECT count(*) FROM bookmark').fetchone()==(100,),'bookmark limit')
 db.executemany('INSERT OR REPLACE INTO progress VALUES (?,?,?)',((str(n),n,1000) for n in range(500)))
 check(db.execute('SELECT count(*) FROM progress').fetchone()==(500,),'progress max')
 db.execute('INSERT OR REPLACE INTO progress VALUES (?,?,?)',('1',99,1000));check(db.execute('SELECT position FROM progress WHERE id=?',('1',)).fetchone()==(99,),'update at cap')
 check(db.execute('SELECT count(*) FROM progress').fetchone()==(500,),'update not new row')
 db.commit()
 db.execute('BEGIN');db.execute('INSERT INTO migration VALUES (?)',('progress-v2',));db.execute('DELETE FROM progress');db.rollback()
 check(db.execute('SELECT count(*) FROM progress').fetchone()==(500,) and db.execute('SELECT 1 FROM migration WHERE name=?',('progress-v2',)).fetchone() is None,'rollback marker and rows together')
 db.close()
# Verify the catalog covers all existing keys and the launcher remains isolated.
ui=source_file('SettingsActivity.java').read_text()
schema=source_file('SettingsRegistry.java').read_text()
catalog=source_file('SettingsCatalog.java').read_text()
surface=source_file('SettingsSurface.java').read_text()
flags=set(re.findall(r'add\(items,"([A-Za-z0-9]+)"[^\n]+Kind\.FLAG',catalog))
registered=set(re.findall(r'"([A-Za-z0-9]+)"',schema.split('for(String key:List.of(')[1].split('))m.put')[0]))
registered.add('moduleEnabled')
check(flags==registered,'all explicit flag keys match')
for family in ('FeedRules.EXTRA_KEYS','SettingsMetadata.MENU_KEYS','SettingsMetadata.PROMOTION_KEYS','SettingsMetadata.CLEANUP_OPTIONS','HomeTabRules.TOP','HomeTabRules.BOTTOM'):
 check(family in catalog and family in schema,'shared flag family '+family)
choices=set(re.findall(r'add\(items,"([A-Za-z0-9]+)"[^\n]+Kind\.CHOICE',catalog))
base=set(re.findall(r'm.put\("([A-Za-z0-9]+)",',schema)) - {'moduleEnabled','double','long'}
zones=['TopLeft','TopRight','BottomLeft','BottomRight']
choice_meta=source_file('SettingsMetadata.java').read_text()
for name in ('CONTROL_KEYS','BAR_KEYS'):
 base.update(re.findall(r'"([A-Za-z0-9]+)"',re.search(r'\b'+name+r'\s*=\s*\{([^}]+)\}',choice_meta)[1]))
base.update(k+z for k in ('double','long') for z in zones)
check(choices==base,'all explicit choices match')
field_keys=set(re.findall(r'add\(items,"([A-Za-z0-9]+)"[^\n]+Kind\.FIELD',catalog))
check(field_keys==set(re.findall(r'(?:number|words|new Spec)\("([A-Za-z0-9]+)"',source_file('SettingsFields.java').read_text())),'all input keys match')
check('SettingsRegistry.assertBindings(flags,choices)' in catalog,'runtime binding guard')
check('ydouyin_progress_bookmarks' not in source_file('PlaybackTools.java').read_text(),'no legacy progress writer')
check('ydouyin_download_history' not in source_file('DownloadHistory.java').read_text(),'no legacy download writer')
for file in ('SettingsActivity.java','SettingsRegistry.java','SettingsFields.java','SettingsMetadata.java','SettingsCatalog.java','SettingsStore.java','SettingsSurface.java','UiTheme.java','YDouyinApp.java','StartupDiagnostics.java'):
 code=source_file(file).read_text()
 check(not re.search(r'\b(?:HostLongPress|FeedAppearance|MenuCleanup|PromotionHooks|WatchTimer|MediaSaver|YDouyinHook|HookRegistry)\.',code),'no host-only dependency '+file)
 check('io.github.libxposed.api' not in code,'no compile-only API '+file)
check('startupFailure(failure)' in ui and 'safeConnect()' in ui,'launcher failure reporting')
for file in ('SettingsActivity.java','YDouyinApp.java','SettingsConnection.java','StartupComponentFactory.java','StartupRecoveryActivity.java','PanelSettingsActivity.java'):
 code=source_file(file).read_text()
 check('import io.github.libxposed.' not in code,'launcher has no framework service/API dependency '+file)
 check(not re.search(r'\bXposedService(?:Helper)?\b',code),'launcher has no typed service dependency '+file)
check('instantiateActivity' in source_file('StartupComponentFactory.java').read_text(),'pre-onCreate recovery')
check('Missing/failed type:' in source_file('StartupDiagnostics.java').read_text(),'class linkage diagnostic')
check('extends SettingsActivity' in source_file('PanelSettingsActivity.java').read_text(),'shared panel renderer')
check('PanelSettingsActivity' in source_file('HostLongPress.java').read_text(),'host panel entry')
check('moduleEnabled' in source_file('YDouyinHook.java').read_text(),'startup master switch')
check('SettingsWriter.submit' in source_file('SettingsStore.java').read_text(),'shared serialized writes')
check('SettingsTools.matches(query' in surface,'shared search catalog')
check('position.setGroup(page.name(),group)' in surface and 'expansion.show' in surface,'single group expansion')
check('settings_scroll_' in surface and 'search_history' in surface,'saved scroll and search history')
check('CommonDashboardCards' in ui and 'CommonSettingsRow' in surface,'shared UI components')
theme=source_file('UiTheme.java').read_text()
panel=source_file('PanelSettingsActivity.java').read_text()
# Resolve from project root rather than the Java package.
common=pathlib.Path(__file__).resolve().parents[1]/'common-ui/src/main/kotlin/com/yagay/xhongguo/ui'
shared_theme=(common/'UiTheme.kt').read_text()
check('decor.windowInsetsController' in shared_theme and '!decor.isAttachedToWindow' in shared_theme,'attached decor owns controller')
check(shared_theme.index('!decor.isAttachedToWindow')<shared_theme.index('decor.windowInsetsController'),'deferred system bars')
check('t.window(getWindow())' not in ui and 'getWindow().getInsetsController()' not in ui,'no early PhoneWindow controller call')
check('onViewAttachedToWindow' in ui and 'onWindowFocusChanged' in ui,'reapply after attach and focus')
check('!ready||panelMode()||shell==null||!shell.isAttachedToWindow()' in ui,'exclude floating or unattached windows')
check('host.useDashboardLayout("YDouyin")' in ui and 'setContentView(shell)' in ui,'common dashboard owns window fit')
check('catch(RuntimeException|LinkageError failure)' in panel,'floating sizing fails open')
nav=(common/'SharedNavigation.kt').read_text()
host=(common/'CommonCatalogHost.kt').read_text()
check('SharedNavigation.create' in host and 'SharedNavigation.render' in host and 'buildFeatureCatalog(host)' in ui and 'host.finishCatalog()' in ui,'common navigation and external feature route')
check('BottomNavigationView' in nav and 'LABEL_VISIBILITY_LABELED' in nav and 'isItemHorizontalTranslationEnabled=false' in nav,'Material equal navigation')
check('CommonUiComponents' in theme and 'shared.toggle()' in theme and 'frame.booleanControl' in surface,'shared theme rows and switches')
bars=(common/'CommonSystemBars.kt').read_text()
check('CommonSystemBars.bind(activity.window,shell,theme.page,theme.dark,nav,SharedNavigation.backgroundColor(theme))' in host and 'maxOf(bars.bottom,ime.bottom)' in bars and 'safeInsets' not in ui,'single shared inset owner')
check('dashboard.refreshSystemBars()' in ui and 'theme().applySystemBars(getWindow(),shell)' not in ui,'dashboard refresh uses shared window policy')
check('window.isNavigationBarContrastEnforced=false' in bars and 'paint.color=navigationColor' in bars and 'if(navigation?.visibility!=View.VISIBLE)return' in bars,'themed three-button backdrop')
check('controller.isAppearanceLightStatusBars=!dark' in bars and 'controller.isAppearanceLightNavigationBars=!dark' in bars,'both system bar icon contrasts')
check(bars.index('if(!decor.isAttachedToWindow')<bars.index('WindowCompat.getInsetsController('),'attached system bar controller only')
check('CommonDashboardPages.status' in ui and 'CommonDashboardPages.standardTools' in ui and 'host.detailedDashboardHome' in ui,'all three dashboard pages use shared templates')
check('SettingsStore.write(preferences,changes,callback)' in ui and 'SettingsStore.write(bound,delta,error->' in ui,'home master uses validated settings writer')
check('if(owner.panelMode()){var master=' in surface,'master belongs to dashboard; panel retains own master')
check('宿主运行证据未取得' in ui and '共享入口证据，不代表逐项生效' in ui,'configuration not presented as runtime evidence')
exporter=source_file('DiagnosticExportActivity.java').read_text()
diagnostic=source_file('DiagnosticFeatures.java').read_text()
guard=source_file('GuardedHook.java').read_text()
check('SettingsCatalog.all()' in diagnostic and 'TOTAL=' in diagnostic,'all settings covered')
check('[redacted]' in diagnostic and 'text configured=' in diagnostic,'redact user text')
check('HOOK first-call' in guard and 'HOOK error' in guard and 'HOOK fuse' in guard,'bounded hook evidence')
check('DiagnosticEvents.record' in source_file('SettingsStore.java').read_text(),'settings writes logged')
check('DiagnosticExportActivity.openHost' in source_file('HookDiagnostics.java').read_text(),'host runtime export')
check('ACTION_CREATE_DOCUMENT' in exporter and 'ReportZip.write' in exporter,'user selected diagnostic zip')
check('YDouyinEvidence:I' in exporter and " '*:S'" in exporter,'root log tag isolation')
check('HOST_FEATURES.txt' in exporter and 'HOST_RUNTIME.txt' in exporter and 'APP_EVENTS.txt' in exporter,'separate evidence sources')
check('DiagnosticExportActivity.open(this)' in ui,'standalone export')
check('CommonDetailDialogs.confirm' in ui and '配置已变化，请重新预览' in ui,'common configuration diff and stale-state protection')
check('evidenceExpansion.getExpanded()' in ui and 'evidenceExpansion.setExpanded(' in ui,'status expansion restored')
check('updateRows();' in surface and 'CommonSettingsRow' in surface,'in-place row bindings')
check('CommonGroupRenderer' in source_file('SettingsExpansionRenderer.java').read_text(),'shared expansion controller')
check('EvidenceLedger' in source_file('DiagnosticEvents.java').read_text(),'shared evidence ledger')
check('SettingsPosition' in surface and 'SettingsCollections.toggleFavorite' in surface,'shared route and favorites')
check('BackupTransport.read' in ui and 'BackupTransport.write' in ui,'shared bounded backup transport')
check('CommonGroupRenderer.header' in surface and 'SettingsCatalog.groupInfo' in surface,'shared group metadata and header')
check('CommonBulkSelection.plan' in surface and 'CommonBulkActions' in surface,'shared bulk')
check('CommonSettingsNavigation.back' in surface and 'CommonScrollAnchor.restore' in surface,'shared route and anchor')
check('CommonSettingsSurface.attachList' in surface and 'frame.bindState' in surface,'shared page scaffold and row binding')
check('CommonSearchResults.render' in surface and 'CommonSettingsBindings' in surface,'shared search and binding engine')
check('CommonViewNavigation.focus' in surface and 'CommonSubsections.render' in surface,'shared navigation and subsection engine')
files=list(p.rglob('*.java'))
check(len(files)==len({f.name for f in files}),'unique physical sources')
print(f'{count} desktop SQL / static settings contract checks passed')

check('host.managedValue(' in ui and 'host.draftChanges()' in ui,'native typed catalog and validated write')
check('CommonAppearance.rows' in ui,'shared appearance actions')

check('CommonRuntimeSnapshot.readRoot' in ui and 'runtimeEvidence.build()==targetBuild' in ui,'build-scoped runtime evidence')

# Native fixed rules must use the same scene validator as runtime-discovered rules.
cleanup=source_file('NativeCleanupDecision.java').read_text()
check('DynamicCleanupRules.key(scene,identity)' in cleanup and 'option.matches(key)' in cleanup,'fixed rules share protected native identity boundary')
check('NativeCleanupDecision.selected(prefs,scene,key)' in source_file('NativeOwnedViewCleanup.java').read_text(),'owned view fixed choices use common decision')
