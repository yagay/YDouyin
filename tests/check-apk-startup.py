#!/usr/bin/env python3
"""Validate class definitions in the actual built APK, not just Gradle compilation."""
import pathlib, struct, sys, zipfile
apk=pathlib.Path(sys.argv[1])
defined=set()
with zipfile.ZipFile(apk) as z:
 for name in z.namelist():
  if not (name.startswith('classes') and name.endswith('.dex')): continue
  data=z.read(name)
  assert data[:4]==b'dex\n', name
  u32=lambda pos:struct.unpack_from('<I',data,pos)[0]
  strings=u32(60); types=u32(68); size=u32(96); classes=u32(100)
  def descriptor(idx):
   pos=u32(strings+4*u32(types+4*idx))
   while data[pos]&128:pos+=1
   pos+=1
   return data[pos:data.index(b'\0',pos)].decode('ascii')
  for i in range(size):defined.add(descriptor(u32(classes+32*i)))
required=['Lcom/yagay/ydouyin/'+n+';' for n in ('SettingsActivity','YDouyinApp','SettingsConnection','ServiceBridge','StartupComponentFactory','StartupRecoveryActivity','StartupDiagnostics','YDouyinHook')]
required+=['Lio/github/libxposed/service/XposedService;','Lio/github/libxposed/service/XposedServiceHelper;']
missing=set(required)-defined
assert not missing, 'Missing packaged classes: '+str(sorted(missing))
assert 'Lio/github/libxposed/api/XposedInterface;' not in defined, 'Framework API must remain compileOnly'
print('APK class definition check passed: '+str(len(required))+' required classes')
