from pathlib import Path
import subprocess,json,os,time,urllib.request,sys,hashlib
ROOT=Path(__file__).resolve().parents[1];OUT=ROOT/'.validation/prompt09'
OUT.mkdir(parents=True,exist_ok=True)
ENV=dict(l.split('=',1) for l in (ROOT/'.env').read_text().splitlines() if l and not l.startswith('#') and '=' in l)
SECRETS=[v for k,v in ENV.items() if 'PASSWORD' in k and v]
def safe(s):
 for v in SECRETS:s=s.replace(v,'[REDACTED]')
 return s

def save(name,obj):
 s=obj if isinstance(obj,str) else json.dumps(obj,indent=2,ensure_ascii=False)
 (OUT/name).write_text(safe(s),encoding='utf-8')
def cmd(args,timeout=30,input=None,log=None):
 r=subprocess.run(args,cwd=ROOT,capture_output=True,text=True,encoding='utf-8',errors='replace',timeout=timeout,input=input)
 if log:save(log,{'command':args,'exit_code':r.returncode,'stdout':r.stdout,'stderr':r.stderr})
 return r

def compose(args,**kwargs):return cmd(['docker','compose',*args],**kwargs)
def snapshot():
 r=compose(['ps','--format','json']);assert r.returncode==0
 rows=[]
 for l in r.stdout.splitlines():
  o=json.loads(l);rows.extend(o if isinstance(o,list) else [o])
 result={}
 for d in rows:
  info=json.loads(cmd(['docker','inspect',d['ID']]).stdout)[0]
  result[d['Service']]={'id':info['Id'],'state':info['State']['Status'],'started_at':info['State']['StartedAt'],'health':info['State'].get('Health',{}).get('Status')}
 return result

def http(query,variables=None):
 body=json.dumps({'query':query,'variables':variables or {}}).encode()
 with urllib.request.urlopen(urllib.request.Request('http://127.0.0.1:28080/graphql',data=body,headers={'Content-Type':'application/json'}),timeout=12) as r:return json.loads(r.read())
if __name__=='__main__':
 before=snapshot();save('services-before.json',before)
 envhash=hashlib.sha256((ROOT/'.env').read_bytes()).hexdigest()
 print('Building only application; database/cache/monitoring remain running.',flush=True)
 r=compose(['build','--progress=plain','app'],timeout=600,log='docker-build.json');assert r.returncode==0,'Build failed'
 r=compose(['up','-d','--no-deps','app'],timeout=90,log='app-update.json');assert r.returncode==0,'App update failed'
 end=time.monotonic()+180
 while True:
  try:
   d=http('{ almacenes(page:0,size:1){ contenido{idSede nombre direccion} totalElementos } }')
   assert not d.get('errors');break
  except Exception:
   if time.monotonic()>end:raise
   time.sleep(3)
 save('live-catalog.json',d)
 after=snapshot();save('services-after.json',after)
 assert len(after)==5 and all(d['state']=='running' for d in after.values())
 for service in ['mysql','redis','prometheus','grafana']:
  assert before[service]['id']==after[service]['id'] and before[service]['started_at']==after[service]['started_at'],service+' unexpectedly restarted'
 assert envhash==hashlib.sha256((ROOT/'.env').read_bytes()).hexdigest()
 print('Application updated; other four containers unchanged; .env unchanged.',flush=True)
