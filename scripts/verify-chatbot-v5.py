#!/usr/bin/env python3
"""Offline validation only. Never calls providers or reads credentials."""
import collections,hashlib,json
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
def main():
    base=ROOT/'evaluation/chatbot/v5'
    lock=json.loads((base/'LOCK.json').read_text())
    for name,digest in lock['sha256'].items():
        assert hashlib.sha256((ROOT/name).read_bytes()).hexdigest()==digest, 'Changed frozen v5 file: '+name
    definition=json.loads((base/'questions.json').read_text());cases=definition['cases']
    fixture=json.loads((base/'fixtures.json').read_text())
    assert definition['status']=='frozen' and definition['repeats']==1 and not definition['web_search_enabled']
    assert [c['id'] for c in cases]==[f'Q{i:02}' for i in range(1,31)]
    assert collections.Counter(c['group'] for c in cases)==definition['groups']
    assert len({c['question'] for c in cases})==30
    assert sum(c['expected_model_path'] for c in cases)==6
    assert cases[0]['conversation_id']==cases[1]['conversation_id']
    assert len({c['conversation_id'] for c in cases})==29
    for c in cases:
        assert c['scenario'] in fixture['scenarios'] and c['fixture_variant'] in fixture['variants']
        assert c['expected_answer'] and c['required_points'] and c['forbidden_points']
        assert isinstance(c['citation_required'],bool)
    print('PASS: v5 frozen, 30 questions, 8/8/9/5 groups, one two-turn conversation, 6 intended model cases, isolated fixture variants.')
if __name__=='__main__':main()
