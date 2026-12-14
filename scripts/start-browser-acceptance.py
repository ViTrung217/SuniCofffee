# Isolated browser acceptance fixture; never points at the operational database.
# Requires existing mysql-test container and .runtime/docker/mysql-password.
# APPLICATION_COMMIT must identify the code used to build target/sunicoffee-1.0.0.jar.
import os,subprocess,json,hashlib,time,urllib.request,socket,datetime
from pathlib import Path
root=Path.cwd();out=root/'.runtime/browser-acceptance-20261214';port=18091
out.mkdir(parents=True,exist_ok=True)
application_commit=os.environ['APPLICATION_COMMIT']
s=socket.socket();s.bind(('127.0.0.1',port));s.close()
def sql(q):
 r=subprocess.run(['docker','exec','-i','sunicoffee-mysql-test-1','mysql','--defaults-extra-file=/run/secrets/mysql_root_client','-N','-B'],input=q,text=True,capture_output=True)
 assert r.returncode==0,'MySQL setup failed'
 return r.stdout.strip()
db='sunicoffee_browser_'+datetime.datetime.now().strftime('%Y%m%d%H%M%S')
sql(f"CREATE DATABASE `{db}` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs; GRANT ALL ON `{db}`.* TO 'sunicoffee'@'%';")
env=os.environ.copy()
for k in list(env):
 if k.startswith(('SPRING_','APP_','VSLLM_','CHAT_','SEPAY_','GOOGLE_','MAIL_','ADMIN_','PASSWORD_RESET_')):env.pop(k)
env.update(SPRING_PROFILES_ACTIVE='browser-acceptance',SPRING_DATASOURCE_URL=f'jdbc:mysql://127.0.0.1:13306/{db}?connectionTimeZone=Asia/Ho_Chi_Minh&forceConnectionTimeZoneToSession=true&characterEncoding=UTF-8&sslMode=DISABLED&allowPublicKeyRetrieval=true',SPRING_DATASOURCE_USERNAME='sunicoffee',SPRING_DATASOURCE_PASSWORD=(root/'.runtime/docker/mysql-password').read_text().strip(),APP_SEED_DEMO='true',APP_SEED_ACTIVITY='false',CHAT_AI_ENABLED='false',SEPAY_ENABLED='false',APP_GOOGLE_ENABLED='false',PASSWORD_RESET_ENABLED='false',ADMIN_EMAIL='browser-admin@example.test',ADMIN_PASSWORD='Browser-Fixture!2026',PORT=str(port),SERVER_ADDRESS='127.0.0.1')
jar=root/'target/sunicoffee-1.0.0.jar'
with (out/'preview-maven-runtime.txt').open('w') as log:p=subprocess.Popen(['java','-jar',str(jar)],env=env,stdout=log,stderr=subprocess.STDOUT,start_new_session=True)
(out/'preview.pid').write_text(str(p.pid))
for i in range(60):
 assert p.poll() is None,'Preview failed to start'
 try:
  with urllib.request.urlopen(f'http://127.0.0.1:{port}/actuator/health/readiness',timeout=2) as r:
   if json.load(r)['status']=='UP':break
 except Exception:time.sleep(1)
else:raise SystemExit('Preview readiness timed out')
with urllib.request.urlopen(f'http://127.0.0.1:{port}/api/products?q=CF-001') as r:product=json.load(r)['items'][0]
manifest={'source_commit':subprocess.check_output(['git','rev-parse','HEAD'],text=True).strip(),'application_commit':application_commit,'jar_sha256':hashlib.sha256(jar.read_bytes()).hexdigest(),'base_url':f'http://127.0.0.1:{port}','database':db,'mysql':sql('SELECT VERSION();'),'seeded_products':int(sql(f'SELECT COUNT(*) FROM `{db}`.products;')),'seeded_categories':int(sql(f'SELECT COUNT(*) FROM `{db}`.categories;')),'product':product,'external_services_enabled':False,'test_data':'50 project-authored sample catalogue products and synthetic users. No operational customer data copied.','admin_fixture':'browser-admin@example.test','runtime_pid':p.pid}
(out/'preview.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n');print(json.dumps({k:manifest[k] for k in ['base_url','seeded_products','mysql','jar_sha256']}))
