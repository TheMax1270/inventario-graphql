from deploy_validate import *
import copy,math,datetime
REPORT={'checks':{},'errors':[]}
def check(name,condition):
 REPORT['checks'][name]=bool(condition);print(name+': '+('OK' if condition else 'FAIL'),flush=True)
 if not condition:REPORT['errors'].append(name)
def gql(name,query,variables=None,component='graphql'):
 payload={'query':query}
 if variables is not None:payload['variables']=variables
 status,b=http('http://127.0.0.1:28080/graphql',payload)
 data=json.loads(b);save(component+'/'+name+'.json',{'request':payload,'http_status':status,'response':data});return data
MUT='mutation($input:RegistroInventarioInput!){registrarProductoInventario(input:$input){id cantidad producto{id nombre descripcion precioUnitario categoria} almacen{idSede nombre direccion}}}'
QUERY='query($id:ID!,$page:Int,$size:Int){inventarioPorSede(idSede:$id,page:$page,size:$size){contenido{id cantidad producto{id nombre precioUnitario} almacen{idSede nombre direccion}} pagina tamanio totalElementos totalPaginas}}'
runid=int(time.time());a=6400000000+runid;b=a+1
save('graphql/test-data-identifiers.json',{'marker':'E4_VALIDACION_'+str(runid),'sede_a':a,'sede_b':b,'retained_for_manual_screenshots':True})
def inputfor(sede,index=1):return {'producto':{'nombre':'E4_VALIDACION_'+str(runid)+'_P'+str(index),'descripcion':'Dato de prueba Prompt 06','precioUnitario':'12.50','categoria':'E4_PRUEBA'},'almacen':{'idSede':str(sede),'nombre':'E4_VALIDACION_SEDE_'+str(sede),'direccion':'Direccion temporal de validacion'},'cantidadInicial':index*5}
def page(name,sede,p=0,size=10):return gql(name,QUERY,{'id':str(sede),'page':p,'size':size},'paginacion')
try:
 for sede,index,name in [(a,1,'registro-sede-a'),(a,2,'reutilizacion-sede-a'),(a,3,'tercer-producto-a'),(b,1,'registro-sede-b')]:
  d=gql(name,MUT,{'input':inputfor(sede,index)});check(name,'errors' not in d and d.get('data',{}).get('registrarProductoInventario',{}).get('almacen',{}).get('idSede')==str(sede))
 pa=page('sede-a',a);pb=page('sede-b',b)
 check('independencia-sedes',pa['data']['inventarioPorSede']['totalElementos']=='3' and pb['data']['inventarioPorSede']['totalElementos']=='1' and all(x['almacen']['idSede']==str(a) for x in pa['data']['inventarioPorSede']['contenido']))
 p0=page('pagina-0-size-2',a,0,2)['data']['inventarioPorSede'];p1=page('pagina-1-size-2',a,1,2)['data']['inventarioPorSede'];p2=page('pagina-0-size-1',a,0,1)['data']['inventarioPorSede']
 check('paginacion',len(p0['contenido'])==2 and len(p1['contenido'])==1 and len(p2['contenido'])==1 and p0['totalPaginas']==2 and not ({x['id'] for x in p0['contenido']}&{x['id'] for x in p1['contenido']}))
 for name,change in [('cantidad-negativa',lambda x:x.update(cantidadInicial=-1)),('precio-negativo',lambda x:x['producto'].update(precioUnitario='-1.00')),('sede-incoherente',lambda x:x['almacen'].update(nombre='Nombre distinto'))]:
  v=inputfor(a);change(v);d=gql(name,MUT,{'input':v});check(name,bool(d.get('errors')) and d['errors'][0].get('extensions',{}).get('classification')=='BAD_REQUEST')
 for name,variables in [('page-negativo',{'id':str(a),'page':-1,'size':10}),('size-101',{'id':str(a),'page':0,'size':101}),('size-cero',{'id':str(a),'page':0,'size':0}),('sede-cero',{'id':'0','page':0,'size':10}),('id-no-numerico',{'id':'abc','page':0,'size':10})]:
  d=gql(name,QUERY,variables);check(name,bool(d.get('errors')) and d['errors'][0].get('extensions',{}).get('classification')=='BAD_REQUEST')
 # Real cache metrics and keys.
 def metrics():return http('http://127.0.0.1:28080/actuator/prometheus')[1]
 def hits(text):
  return sum(float(l.rsplit(' ',1)[1]) for l in text.splitlines() if l.startswith('cache_gets_total{') and 'cache="inventario"' in l and 'result="hit"' in l)
 before=metrics();page('cache-repeat-1',a,0,2);after=metrics()
 check('cache-reutilizada-hit',hits(after)>hits(before))
 keys=[f'inventario::{a}:0:2',f'inventario::{a}:1:2',f'inventario::{a}:0:1',f'inventario::{b}:0:10']
 exists={key:redis('EXISTS',key).stdout.strip() for key in keys};ttl={key:redis('TTL',key).stdout.strip() for key in keys}
 save('redis/keys-ttl-hit.json',{'keys_exist':exists,'ttl_seconds':ttl,'hit_count_before':hits(before),'hit_count_after':hits(after)})
 check('cache-claves-diferenciadas',all(v=='1' for v in exists.values()));check('cache-ttl-5-minutos',all(0<int(v)<=300 for v in ttl.values()))
 d=gql('registro-invalida-cache',MUT,{'input':inputfor(a,4)});check('registro-adicional',not d.get('errors'))
 invalid={key:redis('EXISTS',key).stdout.strip() for key in keys};save('redis/after-mutation-keys.json',invalid);check('cache-invalidada-tras-commit',all(v=='0' for v in invalid.values()))
 refreshed=page('resultado-actualizado',a,0,10);check('resultado-actualizado',refreshed['data']['inventarioPorSede']['totalElementos']=='4')
 # Warm all relevant series again, producing HTTP/cache statistics.
 for i in range(12):page('trafico-'+str(i),a,i%2,2)
 save('redis/info-stats.log',redis('INFO','stats').stdout)
 r=sql("SHOW TABLES; SHOW CREATE TABLE producto; SHOW CREATE TABLE almacen; SHOW CREATE TABLE inventario; SELECT a.id_sede,a.nombre,COUNT(i.id) AS registros,SUM(i.cantidad) AS stock FROM almacen a LEFT JOIN inventario i ON i.almacen_id_sede=a.id_sede WHERE a.id_sede IN ("+str(a)+","+str(b)+") GROUP BY a.id_sede,a.nombre; SELECT i.id,p.nombre,p.precio_unitario,i.almacen_id_sede,i.cantidad FROM inventario i JOIN producto p ON p.id=i.producto_id WHERE i.almacen_id_sede IN ("+str(a)+","+str(b)+") ORDER BY i.id;",log='mysql/schema-and-records.json');check('mysql-tablas-registros',r.returncode==0 and 'uk_inventario_producto_almacen' in r.stdout and 'fk_inventario_producto' in r.stdout and 'fk_inventario_almacen' in r.stdout)
 status,health=http('http://127.0.0.1:28080/actuator/health');save('prometheus/health.json',json.loads(health));check('actuator-health',json.loads(health).get('status')=='UP')
 text=metrics();save('prometheus/actuator-metrics.txt',text)
 for category,metric in [('http','http_server_requests_seconds_count'),('jvm','jvm_memory_used_bytes'),('mysql','hikaricp_connections_active'),('cache','cache_gets_total')]:check('metricas-'+category,metric in text)
 status,html=http('http://127.0.0.1:28080/graphiql');save('graphql/graphiql.html',html);check('graphiql',status==200 and 'GraphiQL' in html)
 def target():
  _,raw=http('http://127.0.0.1:29090/api/v1/targets');d=json.loads(raw)
  if not any(t['health']=='up' and t['labels'].get('job')=='graphql-template' for t in d['data']['activeTargets']):raise RuntimeError('Target not UP')
  return d
 save('prometheus/targets.json',wait(target));check('prometheus-target',True)
 def promquery(expr):return json.loads(http('http://127.0.0.1:29090/api/v1/query?'+urllib.parse.urlencode({'query':expr}))[1])
 dashboard=json.loads((ROOT/'grafana/dashboards/inventario.json').read_text())
 # Wait for at least two scrapes to validate rates, while generating real traffic.
 for cycle in range(7):
  page('scrape-traffic-'+str(cycle),a,0,10);time.sleep(5)
 panel_results=[]
 for panel in dashboard['panels']:
  expr=panel['targets'][0]['expr'];data=promquery(expr);save('prometheus/panel-'+str(panel['id'])+'.json',{'expression':expr,'response':data})
  good=data.get('status')=='success' and bool(data.get('data',{}).get('result'))
  panel_results.append({'panel':panel['title'],'has_real_series':good});check('panel-'+str(panel['id']),good)
 save('grafana/panel-series.json',panel_results)
 _,raw=http('http://127.0.0.1:23000/api/health');save('grafana/health.json',json.loads(raw));check('grafana',json.loads(raw).get('database')=='ok')
 _,raw=http('http://127.0.0.1:23000/api/datasources/uid/prometheus',auth=True);save('grafana/datasource.json',json.loads(raw))
 _,raw=http('http://127.0.0.1:23000/api/datasources/uid/prometheus/health',auth=True);dh=json.loads(raw);save('grafana/datasource-health.json',dh);check('grafana-fuente-prometheus',dh.get('status')=='OK')
 _,raw=http('http://127.0.0.1:23000/api/dashboards/uid/inventario-equipo4',auth=True);gd=json.loads(raw);save('grafana/dashboard.json',gd);check('grafana-dashboard-aprovisionado',len(gd.get('dashboard',{}).get('panels',[]))==8)
 _,raw=http('http://127.0.0.1:23000/api/datasources/proxy/uid/prometheus/api/v1/query?query=up',auth=True);save('grafana/proxy-query-up.json',json.loads(raw))
except Exception as e:
 REPORT['errors'].append(safe(str(e)));print('Validation error: '+safe(str(e)),flush=True)
finally:
 REPORT['sede_a']=a;REPORT['sede_b']=b;save('functional-results.json',REPORT)
 print(json.dumps(REPORT,ensure_ascii=False),flush=True)
