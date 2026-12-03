#!/usr/bin/env python3
"""Offline checks of nearest-rank, errors, and completeness; no measured app requests."""
import copy,importlib.util,json
from pathlib import Path
root=Path(__file__).resolve().parents[1]
spec=importlib.util.spec_from_file_location('report',root/'scripts/report-p95-acceptance.py')
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
plan=json.loads((root/'evaluation/performance/p95-plan.json').read_text())
rows=[]
for flow in module.FLOWS:
 for warm,count in [(False,100),(True,10)]:
  for i in range(count):rows.append(dict(flow=flow,worker=i%5,iteration=i//5,warmup=warm,elapsed_ms=i+1,success=True))
valid,s=module.summarize(rows,plan)
assert valid and all(v['p95_ms']==95 and v['passed'] for v in s.values())
changed=copy.deepcopy(rows);changed[99].update(elapsed_ms=30000,success=False)
valid,s=module.summarize(changed,plan)
assert valid and s['login']['errors']==1 and s['login']['error_rate']==.01 and s['login']['passed'] and s['login']['max_ms']==30000
changed[98]['success']=False
assert not module.summarize(changed,plan)[1]['login']['passed']
assert not module.summarize(rows[:-1],plan)[0]
changed=copy.deepcopy(rows);changed[1]['worker']=0;changed[1]['iteration']=0
assert not module.summarize(changed,plan)[0]
changed=copy.deepcopy(rows)
for r in changed:
 if r['flow']=='checkout_cod' and not r['warmup']:r['elapsed_ms']=501
assert not module.summarize(changed,plan)[1]['checkout_cod']['passed']
print('PASS: nearest-rank; include timeouts; 1% inclusive / 2% fail; missing/duplicate samples invalid; latency threshold fail.')
