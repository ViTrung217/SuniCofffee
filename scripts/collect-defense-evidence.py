#!/usr/bin/env python3
"""Opt-in MySQL/HTTP evidence. Dedicated fresh schemas on test port 13306 only."""
import datetime,hashlib,json,os,re,shutil,subprocess,sys,time,xml.etree.ElementTree as ET
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1];os.chdir(ROOT)
def now():return datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=7))).isoformat()
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def git(*args):return subprocess.check_output(['git',*args],text=True).strip()
def main():
 out=ROOT/(sys.argv[1] if len(sys.argv)>1 else 'docs/verification/defense-20261203')
 if out.exists():raise SystemExit('Choose a new output directory; existing runs are immutable.')
 secret=(ROOT/'.runtime/docker/mysql-password').read_text().strip()
 assert secret
 suffix=datetime.datetime.now().strftime('%Y%m%d%H%M%S');schema='sunicoffee_defense_'+suffix
 assert re.fullmatch(r'sunicoffee_defense_[0-9]+',schema)
 subprocess.run(['docker','compose','--profile','test','up','-d','mysql-test'],check=True)
 def sql(statement):
  return subprocess.run(['docker','exec','-i','sunicoffee-mysql-test-1','mysql','--defaults-extra-file=/run/secrets/mysql_root_client','-N','-B'],input=statement,text=True,capture_output=True)
 for _ in range(45):
  if sql('SELECT 1;').returncode==0:break
  time.sleep(1)
 else:raise SystemExit('Test MySQL not ready')
 for name in (schema,schema+'_race'):
  p=sql(f"CREATE DATABASE `{name}` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs; GRANT ALL ON `{name}`.* TO 'sunicoffee'@'%';")
  if p.returncode:raise SystemExit('Cannot create fresh isolated schema; not proceeding')
 out.mkdir(parents=True)
 paths=['src/main','src/test','pom.xml','scripts/collect-defense-evidence.py']
 patch=subprocess.check_output(['git','diff','--binary','HEAD','--',*paths])
 for name in subprocess.check_output(['git','ls-files','--others','--exclude-standard','-z','--',*paths]).split(b'\0'):
  if name:
   p=subprocess.run(['git','diff','--no-index','--binary','--','/dev/null',name.decode()],capture_output=True)
   assert p.returncode in (0,1);patch+=p.stdout
 assert secret.encode() not in patch
 (out/'source.patch').write_bytes(patch)
 files=[p for d in ('src/main','src/test','data/knowledge') for p in (ROOT/d).rglob('*') if p.is_file()]+[ROOT/'pom.xml',ROOT/'scripts/collect-defense-evidence.py']
 manifest=dict(captured_at=now(),base_commit=git('rev-parse','HEAD'),dirty_worktree=bool(patch),source_patch_sha256=sha(out/'source.patch'),sha256={str(p.relative_to(ROOT)):sha(p) for p in sorted(files)})
 (out/'source-manifest.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n')
 tag='progress-2026-11-29'
 audit=dict(captured_at=now(),canonical_repository='https://github.com/ViTrung217/SuniCofffee',tag=tag,tag_object_type=git('cat-file','-t',tag),tag_object_sha=git('rev-parse',tag),tag_target_commit=git('rev-parse',tag+'^{commit}'),baseline_commit=git('rev-parse','74c27bb'),report_cleanup_commit=git('rev-parse','308dbe2'),local_head=git('rev-parse','HEAD'),remote_refs=git('ls-remote','origin','refs/heads/main','refs/tags/progress*'),report_changes_after_tag=git('log','--format=%H %aI %s',tag+'..HEAD','--','docs/26-cap-nhat-tien-do-20261129.md'),application_diff_tag_to_cleanup=git('diff','--stat',tag,'308dbe2','--','src/main','pom.xml'))
 (out/'git-audit.json').write_text(json.dumps(audit,ensure_ascii=False,indent=2)+'\n')
 env=os.environ.copy();env.update(DEBUG='false',SPRING_DATASOURCE_USERNAME='sunicoffee',SPRING_DATASOURCE_PASSWORD=secret,CHAT_AI_ENABLED='false',SPRING_PROFILES_ACTIVE='test')
 # Do not pass the live external-service environment into this isolated process.
 for name in ('VSLLM_API_KEY','SEPAY_API_TOKEN','SPRING_CONFIG_IMPORT','ADMIN_EMAIL','ADMIN_PASSWORD'):env.pop(name,None)
 mvn=shutil.which('mvn') or str(Path.home()/'tools/apache-maven-3.9.9/bin/mvn')
 cases=[('service-race',schema+'_race','ShopIntegrationTest#concurrentCheckoutsCannotOversellLastItem',[]),('http',schema,'DefenseEvidenceIT',['-Ddefense.evidence=true','-Ddefense.output='+str(out)])]
 checks={}
 for label,db,test,extra in cases:
  env['SPRING_DATASOURCE_URL']='jdbc:mysql://127.0.0.1:13306/'+db+'?connectionTimeZone=Asia/Ho_Chi_Minh&forceConnectionTimeZoneToSession=true&characterEncoding=UTF-8&sslMode=DISABLED&allowPublicKeyRetrieval=true'
  with (out/(label+'-maven.log')).open('w') as log:
   p=subprocess.run([mvn,'-B','-Ddebug=false','-Dtest='+test,*extra,'test'],env=env,stdout=log,stderr=subprocess.STDOUT)
  checks[label]=dict(exit_code=p.returncode,started_or_finished_at=now(),database=db)
  if p.returncode:
   (out/'checks.json').write_text(json.dumps(checks,indent=2)+'\n');raise SystemExit(label+' failed; see sanitized Maven log')
  name=test.split('#')[0];xml=ET.parse(ROOT/('target/surefire-reports/TEST-vn.sunicoffee.'+name+'.xml')).getroot()
  checks[label]['junit']={k:xml.attrib[k] for k in ('tests','failures','errors','skipped','time')}
  checks[label]['testcases']=[dict(name=e.attrib['name'],classname=e.attrib['classname'],time=e.attrib['time']) for e in xml.findall('testcase')]
 for name,h in manifest['sha256'].items():assert sha(ROOT/name)==h,'Source changed during evidence collection: '+name
 for p in out.rglob('*'):
  if p.is_file():assert secret.encode() not in p.read_bytes(),'Secret in evidence'
 checks['source_unchanged']=True;checks['database_password_absent']=True
 (out/'checks.json').write_text(json.dumps(checks,ensure_ascii=False,indent=2)+'\n')
 print('PASS: collected service race, 10 HTTP races and five flows at '+str(out.relative_to(ROOT)))
if __name__=='__main__':main()
