#!/usr/bin/env python3
"""Run all planned audits sequentially. Requires Lighthouse 13.8.0 and Chrome.
Set NODE_BIN, LIGHTHOUSE_CLI, CHROME_PATH, AUDIT_BASE_URL, AUDIT_OUTPUT_DIR.
Do not run browser journeys or load tests concurrently.
"""
import datetime, json, os, pathlib, statistics, subprocess
base=os.environ.get("AUDIT_BASE_URL","http://127.0.0.1:18091")
out=pathlib.Path(os.environ.get("AUDIT_OUTPUT_DIR",".runtime/lighthouse-results"));out.mkdir(parents=True,exist_ok=True)
node=os.environ.get("NODE_BIN","node")
cli=os.environ["LIGHTHOUSE_CLI"]
summary={"started_at":datetime.datetime.now(datetime.timezone.utc).isoformat(),"base_url":base,"runs":[],"groups":[]}
def save(): (out/"summary.json").write_text(json.dumps(summary,ensure_ascii=False,indent=2)+"\n")
for page,url in [("home","/"),("catalogue","/products")]:
 for mode in ["mobile","desktop"]:
  group=[]
  for repeat in range(1,4):
   stem=f"{page}-{mode}-{repeat}"
   cmd=[node,cli,base+url,"--output=json","--output=html","--output-path="+str(out/stem),"--chrome-flags=--headless","--only-categories=performance,accessibility,best-practices,seo","--no-enable-error-reporting","--quiet"]
   if mode=="desktop": cmd.append("--preset=desktop")
   with (out/(stem+".stderr.txt")).open("w") as log: result=subprocess.run(cmd,stdout=log,stderr=subprocess.STDOUT)
   entry={"page":page,"mode":mode,"repeat":repeat,"exit_code":result.returncode}
   report=out/(stem+".report.json")
   if report.exists():
    d=json.loads(report.read_text())
    entry.update({"lighthouse_version":d.get("lighthouseVersion"),"fetch_time":d.get("fetchTime"),"runtime_error":d.get("runtimeError"),"warnings":d.get("runWarnings"),"scores":{k:v.get("score") for k,v in d.get("categories",{}).items()},"metrics":{k:d.get("audits",{}).get(k,{}).get("numericValue") for k in ["first-contentful-paint","largest-contentful-paint","speed-index","total-blocking-time","cumulative-layout-shift"]}})
   summary["runs"].append(entry);group.append(entry);save()
   print(json.dumps(entry,ensure_ascii=False),flush=True)
  aggregate={"page":page,"mode":mode,"completed_runs":len(group),"scores":{},"metrics":{}}
  for field in ["scores","metrics"]:
   for key in group[0].get(field,{}):
    values=[g.get(field,{}).get(key) for g in group];values=[v for v in values if v is not None]
    aggregate[field][key]={"n":len(values),"median":statistics.median(values),"min":min(values),"max":max(values)} if values else None
  summary["groups"].append(aggregate);save()
summary["finished_at"]=datetime.datetime.now(datetime.timezone.utc).isoformat();save()
if any(r["exit_code"] or r.get("runtime_error") for r in summary["runs"]): raise SystemExit(1)
