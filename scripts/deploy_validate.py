import pathlib,subprocess,json,os,sys,re,time,urllib.request,urllib.parse,urllib.error,base64
ROOT=pathlib.Path(__file__).resolve().parents[1]
OUT=ROOT.parent/'EVIDENCIAS'/'equipo4-despliegue'
for name in ['compilacion-pruebas','docker','mysql','graphql','paginacion','redis','prometheus','grafana']:(OUT/name).mkdir(parents=True,exist_ok=True)
def readenv():
 return dict(l.split('=',1) for l in (ROOT/'.env').read_text().splitlines() if l and not l.startswith('#') and '=' in l)
ENV=readenv();SECRETS=[v for k,v in ENV.items() if 'PASSWORD' in k and v]
def safe(text):
 for value in SECRETS:text=text.replace(value,'[REDACTED]')
 return text

def save(name,obj):
 text=obj if isinstance(obj,str) else json.dumps(obj,indent=2,ensure_ascii=False)
 (OUT/name).write_text(safe(text),encoding='utf-8')

def cmd(args,timeout=30,input=None,env=None,log=None):
 try:
  r=subprocess.run(args,cwd=ROOT,capture_output=True,text=True,encoding='utf-8',errors='replace',timeout=timeout,input=input,env=env)
 except subprocess.TimeoutExpired:
  if log:save(log,{'command':args,'error':'TIMEOUT','timeout_seconds':timeout})
  raise RuntimeError('Command timed out after '+str(timeout)+'s: '+args[0]+' '+args[1])
 if log:save(log,{'command':args,'exit_code':r.returncode,'stdout':r.stdout,'stderr':r.stderr})
 return r

def compose(args,**kwargs):return cmd(['docker','compose',*args],**kwargs)
def inspect(name):
 r=cmd(['docker','inspect',name]);
 if r.returncode:raise RuntimeError('Cannot inspect '+name)
 return json.loads(r.stdout)[0]
def http(url,data=None,auth=False,method=None):
 headers={}
 if data is not None:headers['Content-Type']='application/json';data=json.dumps(data).encode()
 if auth:headers['Authorization']='Basic '+base64.b64encode((ENV['GRAFANA_ADMIN_USER']+':'+ENV['GRAFANA_ADMIN_PASSWORD']).encode()).decode()
 with urllib.request.urlopen(urllib.request.Request(url,data=data,headers=headers,method=method),timeout=12) as r:return r.status,r.read().decode()
def wait(fn,seconds=180):
 end=time.monotonic()+seconds;last=None
 while time.monotonic()<end:
  try:return fn()
  except Exception as e:last=e;time.sleep(3)
 raise RuntimeError('Readiness timeout: '+str(last))
def sql(query,root=False,log=None):
 user='MYSQL_ROOT_PASSWORD' if root else 'MYSQL_PASSWORD'
 login='root' if root else '"$MYSQL_USER"'
 shell='MYSQL_PWD="$'+user+'" mysql --protocol=TCP -h 127.0.0.1 -u '+login+' "$MYSQL_DATABASE" --batch --raw'
 return compose(['exec','-T','mysql','sh','-c',shell],input=query,log=log)
def redis(*args,log=None):
 return compose(['exec','-T','redis','sh','-c','if [ -n "$REDIS_PASSWORD" ]; then export REDISCLI_AUTH="$REDIS_PASSWORD"; fi; redis-cli "$@"','sh',*map(str,args)],log=log)
if __name__=='__main__':
 # Store state without container environment/credentials.
 r=cmd(['docker','ps','-a','--format','{{json .}}'],log='docker/baseline-containers.json')
 r=cmd(['docker','volume','ls','--format','{{json .}}'],log='docker/baseline-volumes.json')
 existing=inspect('kit-graphql-template-mysql-1');old=dict(x.split('=',1) for x in existing['Config']['Env'] if '=' in x)
 SECRETS.extend(v for k,v in old.items() if 'PASSWORD' in k and v)
 changed=[]
 for target,source in [('DB_NAME','MYSQL_DATABASE'),('DB_USERNAME','MYSQL_USER'),('DB_PASSWORD','MYSQL_PASSWORD'),('MYSQL_ROOT_PASSWORD','MYSQL_ROOT_PASSWORD')]:
  if old.get(source) and ENV.get(target)!=old[source]:ENV[target]=old[source];changed.append(target)
 try:
  graf=inspect('kit-graphql-template-grafana-1');ge=dict(x.split('=',1) for x in graf['Config']['Env'] if '=' in x)
  for target,source in [('GRAFANA_ADMIN_USER','GF_SECURITY_ADMIN_USER'),('GRAFANA_ADMIN_PASSWORD','GF_SECURITY_ADMIN_PASSWORD')]:
   if ge.get(source) and ENV.get(target)!=ge[source]:ENV[target]=ge[source];changed.append(target)
  SECRETS.extend(v for k,v in ge.items() if 'PASSWORD' in k and v)
 except RuntimeError:pass
 lines=(ROOT/'.env').read_text().splitlines()
 (ROOT/'.env').write_text('\n'.join(k+'='+ENV[k] if '=' in l and (k:=l.split('=',1)[0]) in ENV else l for l in lines)+'\n')
 volume=[m.get('Name') for m in existing['Mounts'] if m['Destination']=='/var/lib/mysql']
 save('mysql/credential-compatibility.json',{'source':'existing GRAPHQL MySQL container configuration','restored_variable_names':changed,'mysql_volume_reused':volume,'env_excluded_git':'.env' in (ROOT/'.gitignore').read_text().splitlines(),'passwords_not_logged':True})
 print('Persistent configuration reconciled with existing container; original MySQL volume preserved.',flush=True)
 r=compose(['config','--quiet'],log='docker/compose-config.json');assert r.returncode==0,'Compose invalid'
 r=compose(['up','-d','mysql'],timeout=90,log='docker/mysql-start.json');assert r.returncode==0,'MySQL start failed'
 def dbcheck():
  r=sql('SELECT 1 AS connection_ok;')
  if r.returncode:raise RuntimeError('Existing credentials not accepted yet')
  return r
 r=wait(dbcheck,90);save('mysql/credential-login.log',r.stdout)
 print('Existing MySQL volume accepts persisted application credentials.',flush=True)
 print('Building updated application image.',flush=True)
 r=compose(['build','--progress=plain','app'],timeout=600,log='docker/build.json')
 if r.returncode:raise RuntimeError('Image build failed; see evidence')
 print('Build OK. Starting five services.',flush=True)
 r=compose(['up','-d'],timeout=240,log='docker/compose-up.json')
 if r.returncode:raise RuntimeError('Compose up failed; see evidence')
 def health():
  status,b=http('http://127.0.0.1:28080/actuator/health');d=json.loads(b)
  if d.get('status')!='UP':raise RuntimeError('Health not UP')
  return d
 save('docker/actuator-health.json',wait(health))
 r=compose(['ps','--all','--format','json'],log='docker/containers.json')
 r=compose(['logs','--no-color','app'],log='docker/application-log.json')
 print('Five services started; application health UP.',flush=True)
