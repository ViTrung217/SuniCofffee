#!/usr/bin/env python3
"""Single final run, requiring committed clean code and a preselected plan."""
import datetime,hashlib,json,os,platform,re,shutil,subprocess,sys,time
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def git(*a):return subprocess.check_output(['git',*a],cwd=ROOT,text=True).strip()
def main():
 os.chdir(ROOT)
 if git('status','--porcelain','--untracked-files=normal'):raise SystemExit('Commit all code/plan changes first; source must be clean.')
 plan=ROOT/'evaluation/performance/p95-plan.json';definition=json.loads(plan.read_text())
 assert definition['decision_status']=='STUDENT_SELECTED_BEFORE_RUN'
 assert definition['login_rate_limit_per_minute_per_ip']==20
 out=ROOT/(sys.argv[1] if len(sys.argv)>1 else '.runtime/p95-acceptance-20261204')
 if out.exists():raise SystemExit('Run directory already exists. Never overwrite or silently rerun the final measurement.')
 secret=(ROOT/'.runtime/docker/mysql-password').read_text().strip();assert secret
 subprocess.run(['docker','compose','--profile','test','up','-d','mysql-test'],check=True)
 def sql(q):return subprocess.run(['docker','exec','-i','sunicoffee-mysql-test-1','mysql','--defaults-extra-file=/run/secrets/mysql_root_client','-N','-B'],input=q,text=True,capture_output=True)
 for _ in range(45):
  if sql('SELECT 1;').returncode==0:break
  time.sleep(1)
 else:raise SystemExit('MySQL test not ready')
 db='sunicoffee_p95_'+datetime.datetime.now().strftime('%Y%m%d%H%M%S')
 assert re.fullmatch('sunicoffee_p95_[0-9]+',db)
 assert sql(f"CREATE DATABASE `{db}` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs; GRANT ALL ON `{db}`.* TO 'sunicoffee'@'%';").returncode==0
 out.mkdir(parents=True)
 names=git('ls-files').splitlines()
 # Source subset plus policy is enough for integrity during the run; complete tree is identified by commit.
 names=[n for n in names if n.startswith(('src/','scripts/','data/knowledge/','evaluation/performance/')) or n in ('pom.xml','compose.yaml')]
 manifest=dict(commit=git('rev-parse','HEAD'),tree=git('rev-parse','HEAD^{tree}'),clean_before=True,
  captured_at=datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=7))).isoformat(),
  plan_sha256=sha(plan),sha256={n:sha(ROOT/n) for n in names})
 (out/'source.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n');shutil.copyfile(plan,out/'plan.json')
 host=dict(platform=platform.platform(),cpu_count=os.cpu_count())
 if platform.system()=='Darwin':
  for label,key in [('cpu','machdep.cpu.brand_string'),('memory_bytes','hw.memsize')]:
   host[label]=subprocess.check_output(['sysctl','-n',key],text=True).strip()
 host['docker_resources']=subprocess.check_output(['docker','info','--format','cpus={{.NCPU}},memory_bytes={{.MemTotal}},server={{.ServerVersion}}'],text=True).strip()
 (out/'host.json').write_text(json.dumps(host,indent=2)+'\n')
 env=os.environ.copy()
 for k in list(env):
  if k.startswith(('SPRING_','APP_','VSLLM_','SEPAY_','GOOGLE_','MAIL_','ADMIN_')):env.pop(k)
 env.update(DEBUG='false',CHAT_AI_ENABLED='false',SPRING_PROFILES_ACTIVE='test',SPRING_DATASOURCE_USERNAME='sunicoffee',SPRING_DATASOURCE_PASSWORD=secret)
 env['SPRING_DATASOURCE_URL']='jdbc:mysql://127.0.0.1:13306/'+db+'?connectionTimeZone=Asia/Ho_Chi_Minh&forceConnectionTimeZoneToSession=true&characterEncoding=UTF-8&sslMode=DISABLED&allowPublicKeyRetrieval=true'
 mvn=shutil.which('mvn') or str(Path.home()/'tools/apache-maven-3.9.9/bin/mvn')
 print('Final run started at committed revision '+manifest['commit']+'; login phase takes about six minutes.',flush=True)
 with (out/'maven.txt').open('w') as log:
  p=subprocess.run([mvn,'-B','-Ddebug=false','-Dtest=P95AcceptanceIT','-Dp95.acceptance=true','-Dp95.output='+str(out),'test'],env=env,stdout=log,stderr=subprocess.STDOUT)
 changed=[n for n,h in manifest['sha256'].items() if not (ROOT/n).is_file() or sha(ROOT/n)!=h]
 result=dict(exit_code=p.returncode,changed_source_files=changed,commit_unchanged=git('rev-parse','HEAD')==manifest['commit'],tracked_tree_clean=not git('diff','HEAD','--name-only'))
 (out/'execution.json').write_text(json.dumps(result,indent=2)+'\n')
 for f in out.rglob('*'):
  if f.is_file():assert secret.encode() not in f.read_bytes(),'Configured database secret in evidence'
 if p.returncode or changed or not result['commit_unchanged']:raise SystemExit('Run incomplete/invalid; retain all logs, do not silently retry.')
 subprocess.run([sys.executable,'scripts/report-p95-acceptance.py',str(out)],check=True)
 print('Collection complete; see RESULTS.md. Test completion does not itself mean thresholds passed.')
if __name__=='__main__':main()
