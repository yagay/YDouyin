#!/usr/bin/env python3
"""Desktop SQL and static registry contract checks; not Android instrumentation."""
import pathlib,re,sqlite3
p=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/yagay/ydouyin'
source=(p/'LocalDataStore.java').read_text()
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
# Check production UI and registry explicit keys and loop families. Actual Android binding is also checked at runtime.
ui=(p/'SettingsActivity.java').read_text();schema=(p/'SettingsRegistry.java').read_text()
flags=set(re.findall(r'toggle\(panel,\s*"([A-Za-z0-9]+)"',ui))
registered=set(re.findall(r'"([A-Za-z0-9]+)"',schema.split('for(String key:List.of(')[1].split('))m.put')[0]))
check(flags==registered,'all explicit toggle keys match')
for family in ('FeedRules.EXTRA_KEYS','SettingsMetadata.MENU_KEYS','SettingsMetadata.PROMOTION_KEYS','HomeTabRules.TOP','HomeTabRules.BOTTOM'):
 check(family in ui and family in schema,'shared flag family '+family)
choices=set(re.findall(r'choice\(panel,\s*"([A-Za-z0-9]+)"\)',ui));base=set(re.findall(r'm.put\("([A-Za-z0-9]+)",',schema))
zones=['TopLeft','TopRight','BottomLeft','BottomRight'];base.discard('double');base.discard('long')
check(choices==base|{'double'+z for z in zones},'explicit choice keys match')
for family in ('SettingsMetadata.ZONES','SettingsMetadata.CONTROL_KEYS','SettingsMetadata.BAR_KEYS'):
 check(family in ui and family in schema,'shared choice family '+family)
check('SettingsRegistry.assertBindings(toggles.keySet(),choices.keySet())' in ui,'runtime binding guard')
check('ydouyin_progress_bookmarks' not in (p/'PlaybackTools.java').read_text(),'no legacy progress writer')
check('ydouyin_download_history' not in (p/'DownloadHistory.java').read_text(),'no legacy download writer')
# Standalone launcher and settings metadata must not load host-only classes.
for file in ('SettingsActivity.java','SettingsRegistry.java','SettingsFields.java','SettingsMetadata.java','YDouyinApp.java','StartupDiagnostics.java'):
 code=(p/file).read_text()
 check(not re.search(r'\b(?:HostLongPress|FeedAppearance|MenuCleanup|PromotionHooks|WatchTimer|MediaSaver|YDouyinHook|HookRegistry)\.',code),'no host-only dependency '+file)
 check('io.github.libxposed.api' not in code,'no compile-only API '+file)
check('startupFailure(failure)' in ui and 'safeConnect()' in ui,'launcher failure reporting')
for file in ('SettingsActivity.java','YDouyinApp.java','SettingsConnection.java','StartupComponentFactory.java','StartupRecoveryActivity.java'):
 code=(p/file).read_text()
 check('import io.github.libxposed.' not in code,'launcher has no framework service/API dependency '+file)
 check(not re.search(r'\bXposedService(?:Helper)?\b',code),'launcher has no typed service dependency '+file)
check('instantiateActivity' in (p/'StartupComponentFactory.java').read_text(),'pre-onCreate recovery')
check('Missing/failed type:' in (p/'StartupDiagnostics.java').read_text(),'class linkage diagnostic')
print(f'{count} desktop SQL / static settings contract checks passed')
