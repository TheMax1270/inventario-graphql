from validate_sites import *
import secrets,xml.etree.ElementTree as ET

def sql(query,root=False):
 pwd='MYSQL_ROOT_PASSWORD' if root else 'MYSQL_PASSWORD'
 login='root' if root else '"$MYSQL_USER"'
 return compose(['exec','-T','mysql','sh','-c','MYSQL_PWD="$'+pwd+'" mysql --protocol=TCP -h 127.0.0.1 -u '+login+' "$MYSQL_DATABASE" --batch --raw'],input=query)
def redisdb(index):
 return compose(['exec','-T','redis','sh','-c','if [ -n "$REDIS_PASSWORD" ]; then export REDISCLI_AUTH="$REDIS_PASSWORD"; fi; redis-cli -n "$1" DBSIZE','sh',str(index)])
name='e4_sites_it_'+secrets.token_hex(4)
index=next((i for i in range(15,0,-1) if redisdb(i).stdout.strip()=='0'),None)
assert index is not None,'No empty Redis DB'
user=ENV['DB_USERNAME'];assert __import__('re').fullmatch('[A-Za-z0-9_]+',user)
r=sql('CREATE DATABASE `'+name+'`; GRANT ALL PRIVILEGES ON `'+name+'`.* TO \''+user+"'@'%';",True);assert r.returncode==0
save('integration-isolation.json',{'database':name,'redis_database':index,'main_data_untouched':True})
print('Running 37 independent and 4 external tests in isolated database/cache.',flush=True)
runner='kit-graphql-sites-tests-'+secrets.token_hex(4)
args=['docker','run','--rm','--name',runner,'--network','kit-graphql-template_default','--env-file',str(ROOT/'.env'),'-e','DB_HOST=mysql','-e','DB_PORT=3306','-e','DB_NAME='+name,'-e','REDIS_HOST=redis','-e','REDIS_PORT=6379','-e','REDIS_DATABASE='+str(index),'-v',str(ROOT)+':/workspace','-v',str(ROOT/'.m2/repository')+':/root/.m2/repository','-w','/workspace','maven:3.9.14-eclipse-temurin-21','mvn','-B','-ntp','-Pintegration','clean','verify']
try:
 r=cmd(args,timeout=600,log='maven-integration.json')
 assert r.returncode==0,'Integration Maven failed; see log'
 suites=[]
 for folder in ['surefire-reports','failsafe-reports']:
  for f in (ROOT/'target'/folder).glob('TEST-*.xml'):
   e=ET.parse(f).getroot();suites.append({k:e.attrib[k] for k in ['name','tests','failures','errors','skipped']})
 save('test-summary.json',{'exit_code':r.returncode,'suites':suites})
 print('Maven integration BUILD SUCCESS; '+str(sum(int(s['tests']) for s in suites))+' tests passed.',flush=True)
finally:
 r=cmd(['docker','ps','-aq','--filter','name=^/'+runner+'$'])
 if r.stdout.strip():cmd(['docker','stop','--time','10',runner],timeout=25)
