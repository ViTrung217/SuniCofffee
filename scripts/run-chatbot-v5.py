#!/usr/bin/env python3
"""Explicit live run. Records the source snapshot; key stays in child environment only."""
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
os.chdir(ROOT)


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main():
    subprocess.run([sys.executable, 'scripts/verify-chatbot-v5.py'], check=True)
    output = ROOT / (sys.argv[1] if len(sys.argv) > 1 else 'evaluation/results/2026-12-02-v5')
    if output.exists():
        raise SystemExit('Choose a new output directory; never overwrite a run.')
    key = os.environ.get('VSLLM_API_KEY', '').strip()
    if not key:
        p = subprocess.run(['docker','compose','--profile','app','config','--format','json'],capture_output=True,text=True)
        if p.returncode:
            raise SystemExit('Compose config unavailable; provide VSLLM_API_KEY in environment.')
        key = str(json.loads(p.stdout)['services']['app']['environment'].get('VSLLM_API_KEY','') or '').strip()
    if not key:
        raise SystemExit('Missing VSLLM_API_KEY; no run created.')
    mvn = shutil.which('mvn') or str(Path.home() / 'tools/apache-maven-3.9.9/bin/mvn')
    if not Path(mvn).is_file():
        raise SystemExit('Maven not found.')
    output.mkdir(parents=True)
    paths = ['src/main','src/test','pom.xml']
    patch = subprocess.check_output(['git','diff','--binary','HEAD','--',*paths])
    new = subprocess.check_output(['git','ls-files','--others','--exclude-standard','-z','--',*paths]).split(b'\0')
    for name in new:
        if name:
            p = subprocess.run(['git','diff','--no-index','--binary','--','/dev/null',name.decode()],capture_output=True)
            if p.returncode not in (0,1):
                raise SystemExit('Could not snapshot new source.')
            patch += p.stdout
    assert key.encode() not in patch, 'Secret detected; source snapshot not written'
    (output / 'source.patch').write_bytes(patch)
    source_files = [p for folder in ('src/main','src/test','data/knowledge') for p in (ROOT / folder).rglob('*') if p.is_file()]
    source_files += [ROOT / 'pom.xml', ROOT / 'evaluation/chatbot/v5/LOCK.json']
    manifest = {'base_commit':subprocess.check_output(['git','rev-parse','HEAD'],text=True).strip(),
        'working_tree_dirty':bool(patch),'source_patch_sha256':sha(output/'source.patch'),
        'sha256':{str(p.relative_to(ROOT)):sha(p) for p in sorted(source_files)}}
    (output/'source-manifest.json').write_text(json.dumps(manifest,indent=2)+'\n')
    env = os.environ.copy(); env['VSLLM_API_KEY'] = key
    command = [mvn,'-B','-Ddebug=false','-Dtest=ChatbotEvaluationV5IT','-Dchatbot.eval.v5.live=true',
        '-Dchatbot.eval.output='+str(output),'test']
    with (output/'collector.txt').open('w') as log:
        code = subprocess.run(command,env=env,stdout=log,stderr=subprocess.STDOUT).returncode
    for name, expected in manifest['sha256'].items():
        assert sha(ROOT/name) == expected, 'Source changed during run: '+name
    if (output/'responses.json').exists():
        meta = json.loads((output/'metadata.json').read_text())
        meta.update(responses_sha256=sha(output/'responses.json'),collector_sha256=sha(output/'collector.txt'),
                    source_manifest_sha256=sha(output/'source-manifest.json'),collector_exit_code=code)
        (output/'metadata.json').write_text(json.dumps(meta,ensure_ascii=False,indent=2)+'\n')
    for p in output.rglob('*'):
        if p.is_file():
            assert key.encode() not in p.read_bytes(), 'Secret detected in evidence; do not publish'
    print('Collector exit:',code,'Output:',output.relative_to(ROOT))
    raise SystemExit(code)


if __name__ == '__main__':
    main()
