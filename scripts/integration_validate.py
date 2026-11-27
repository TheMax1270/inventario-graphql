from deploy_validate import *
import secrets,xml.etree.ElementTree as ET
name='e4_it_'+secrets.token_hex(4)
# Dedicated DB and an unused Redis logical DB, preserving application records/cache.
selected=None
for index in range(15,0,-1):
 r=redis('-n',index,'DBSIZE')
 if r.returncode==0 and r.stdout.strip()=='0':selected=index;break
if selected is None:raise RuntimeError('No empty Redis logical DB available; integration not run')
user=ENV['DB_USERNAME']
if not re.fullmatch(r'[A-Za-z0-9_]+',user):raise RuntimeError('Unexpected DB username; no grant attempted')
r=sql('CREATE DATABASE `'+name+'`; GRANT ALL PRIVILEGES ON `'+name+'`.* TO \''+user+"'@'%';",root=True,log='mysql/integration-database-created.json')
if r.returncode:raise RuntimeError('Cannot create isolated integration database')
save('compilacion-pruebas/integration-isolation.json',{'database':name,'redis_logical_database':selected,'application_database_preserved':True,'existing_records_not_targeted':True,'database_retained_empty_after_tests':True})
print('Isolated integration database created; using empty Redis DB '+str(selected),flush=True)
# Mount the existing source and local Maven cache; no application port is published.
container='kit-graphql-integration-'+secrets.token_hex(4)
args=['docker','run','--rm','--name',container,'--network','kit-graphql-template_default','--env-file',str(ROOT/'.env'),'-e','DB_HOST=mysql','-e','DB_PORT=3306','-e','DB_NAME='+name,'-e','REDIS_HOST=redis','-e','REDIS_PORT=6379','-e','REDIS_DATABASE='+str(selected),'-v',str(ROOT)+':/workspace','-v',str(ROOT/'.m2/repository')+':/root/.m2/repository','-w','/workspace','maven:3.9.14-eclipse-temurin-21','mvn','-B','-ntp','-Pintegration','clean','verify']
try:
 r=cmd(args,timeout=600,log='compilacion-pruebas/maven-integration.json')
 print('Maven integration exit: '+str(r.returncode),flush=True)
 suites=[]
 for folder in ['surefire-reports','failsafe-reports']:
  for f in (ROOT/'target'/folder).glob('TEST-*.xml'):
   root=ET.parse(f).getroot();item={k:root.attrib.get(k) for k in ['name','tests','failures','errors','skipped']};item['suite']=folder;suites.append(item)
 save('compilacion-pruebas/test-summary.json',{'exit_code':r.returncode,'suites':suites})
 if r.returncode:
  print(safe(r.stdout[-4500:]),flush=True)
finally:
 # --rm removes only this transient Maven container on normal completion.
 r=cmd(['docker','ps','-a','--filter','name=^/'+container+'$','--format','{{.ID}}'])
 if r.stdout.strip():
  stop=cmd(['docker','stop','--time','10',container],timeout=25)
  save('docker/integration-runner-cleanup.json',{'container':container,'stop_exit':stop.returncode})
print('Integration execution finished; deployed services untouched.',flush=True)
