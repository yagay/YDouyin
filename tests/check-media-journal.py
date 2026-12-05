import sqlite3,re,pathlib
p=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/yagay/ydouyin/data/LocalDataStore.java'
s=p.read_text();ddl=re.search(r'String MEDIA_JOURNAL="([^"]+)"',s)[1];trim=re.search(r'd\.execSQL\("(DELETE FROM media_journal[^"]+)"\)',s)[1];checks=0
def check(value):
 global checks
 assert value
 checks+=1
for prior in (1,2):
 d=sqlite3.connect(':memory:');d.execute(re.search(r'String WATCH="([^"]+)"',s)[1]);d.execute('INSERT INTO watch VALUES (?,?,?,?,?)',('123','old',100,0,1000))
 if prior==2:
  for sql in re.findall(r'd\.execSQL\("(CREATE TABLE (?:download_record|bookmark|progress)[^"]+)"\)',s):d.execute(sql)
  d.execute('INSERT INTO download_record(id) VALUES (123)')
 d.execute(ddl);check(d.execute('SELECT title FROM watch').fetchone()==('old',))
 if prior==2:check(d.execute('SELECT id FROM download_record').fetchone()==(123,))
 d.executemany('INSERT INTO media_journal VALUES (?,?,?,?,?,?)',((str(i),'aac',1,0,'SUCCESS',i) for i in range(120)))
 d.execute('INSERT INTO media_journal VALUES (?,?,?,?,?,?)',('pending','motion',1,2,'QUEUED',0));d.execute('INSERT INTO media_journal VALUES (?,?,?,?,?,?)',('running','mp3',1,0,'RUNNING',0));d.execute(trim)
 check(d.execute('SELECT COUNT(*) FROM media_journal').fetchone()==(102,));check(d.execute('SELECT state FROM media_journal WHERE id=?',('pending',)).fetchone()==('QUEUED',));check(d.execute('SELECT state FROM media_journal WHERE id=?',('running',)).fetchone()==('RUNNING',));check(d.execute('SELECT id FROM media_journal WHERE id=?',('0',)).fetchone() is None)
 d.execute('UPDATE media_journal SET state=? WHERE id=?',('RESUBMITTED','pending'));check(d.execute('SELECT state FROM media_journal WHERE id=?',('pending',)).fetchone()==('RESUBMITTED',));d.close()
print(f'{checks} media journal SQL checks passed')
