#!/usr/bin/env python3
"""Offline integrity and comparability check; never reads keys or calls providers."""
import collections
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def main():
    base = ROOT / 'evaluation/chatbot/v4'
    lock = json.loads((base / 'LOCK.json').read_text())
    assert lock['status'] == 'frozen'
    for name, digest in lock['sha256'].items():
        assert hashlib.sha256((ROOT / name).read_bytes()).hexdigest() == digest, 'Changed frozen file: ' + name
    v3 = json.loads((ROOT / 'evaluation/chatbot/v3/questions.json').read_text())
    v4 = json.loads((base / 'questions.json').read_text())
    assert len(v4['cases']) == 30 and v4['model'] == 'deepseek-v4.1-flash-官方'
    assert v4['web_search_enabled'] is False and v4['repeats'] == 1
    assert collections.Counter(c['group'] for c in v4['cases']) == v4['groups'] == v3['groups']
    assert (base / 'fixtures.json').read_bytes() == (ROOT / 'evaluation/chatbot/v3/fixtures.json').read_bytes()
    for old, new in zip(v3['cases'], v4['cases']):
        for field in ('id', 'question', 'group', 'scenario', 'critical', 'forbidden_points', 'knowledge_refs'):
            assert old[field] == new[field], (new['id'], field)
        if new['id'] not in ('Q11','Q12','Q14','Q15'):
            assert old['required_points'] == new['required_points']
            assert old['citation_required'] == new['citation_required']
        assert new['requires_web'] is False
    print('PASS: v4 locked; exact v3 questions/fixtures; 26 unchanged rubrics and 4 declared no-web adaptations.')


if __name__ == '__main__':
    main()
