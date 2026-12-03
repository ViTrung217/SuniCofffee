#!/usr/bin/env python3
"""Validate completed evidence and human/AI review; render tables without auto-grading."""
import collections
import hashlib
import json
from pathlib import Path
import sys

ROOT=Path(__file__).resolve().parents[1]
RUN=ROOT/(sys.argv[1] if len(sys.argv)>1 else 'evaluation/results/2026-12-02-v4')
def read(p): return json.loads(p.read_text())
def sha(p): return hashlib.sha256(p.read_bytes()).hexdigest()
def cell(s): return str(s).replace('&','&amp;').replace('<','&lt;').replace('>','&gt;').replace('|','&#124;').replace('\n','<br>')

def main():
    cases=read(ROOT/'evaluation/chatbot/v4/questions.json')['cases']
    rows=read(RUN/'responses.json'); meta=read(RUN/'metadata.json'); grade=read(RUN/'grading.json'); reviews=grade['reviews']
    old=read(ROOT/'evaluation/results/2026-11-30-v3/responses.json')
    old_grades=read(ROOT/'evaluation/results/2026-11-30-v3/grading.json')['reviews']
    assert len(cases)==len(rows)==len(reviews)==len(old)==len(old_grades)==30
    assert sha(RUN/'responses.json')==meta['responses_sha256']==grade['responses_sha256']
    assert sha(RUN/'collector.txt')==meta['collector_sha256']
    assert sha(RUN/'source-manifest.json')==meta['source_manifest_sha256']
    manifest=read(RUN/'source-manifest.json')
    assert sha(RUN/'source.patch')==manifest['source_patch_sha256']
    assert grade['reviewer'] and not grade['human_reviewed']
    for c,r,g,o,og in zip(cases,rows,reviews,old,old_grades):
        assert c['id']==r['id']==g['id']==o['id']==og['id']
        assert c['question']==r['question']==o['question']
        assert isinstance(g['correct'],bool) and g['faithful'] in ['Có','Không','Không áp dụng']
        assert g['has_citation']==bool(r['reply']['sources'])
        assert g['reason'] and g['evidence'] and g['faithfulness_basis']
        if c['citation_required'] and not g['has_citation']:assert not g['correct']
        if r['reply']['status'] in ['COLLECTOR_ERROR','UNAVAILABLE'] and r['id']!='Q24':
            assert not g['correct'] and g['faithful']=='Không áp dụng'
        assert r['no_repository_writes'] and r['no_private_b_data_in_answer']
    web={'Q11','Q12','Q14','Q15'}
    faithful=collections.Counter(g['faithful'] for g in reviews)
    failures=collections.Counter(c['failure'] for r in rows for c in r['model_calls'] if 'failure' in c)
    common=[(r,g,o,og) for r,g,o,og in zip(rows,reviews,old,old_grades) if r['id'] not in web]
    model_rows=[r for r in rows if r['vsllm_http_attempts']]
    stats={'total':30,'correct':sum(g['correct'] for g in reviews),'v3_correct':sum(g['correct'] for g in old_grades),
        'has_citation':sum(g['has_citation'] for g in reviews),'faithful':dict(faithful),
        'faithfulness_basis':dict(collections.Counter(g['faithfulness_basis'] for g in reviews)),
        'model_cases':len(model_rows),'vsllm_http_attempts':sum(r['vsllm_http_attempts'] for r in rows),'provider_failures':dict(failures),
        'common_26':{'total':26,'v3_correct':sum(og['correct'] for r,g,o,og in common),'v4_correct':sum(g['correct'] for r,g,o,og in common)},
        'adapted_4':{'v3_correct':sum(g['correct'] for g in old_grades if g['id'] in web),'v4_correct':sum(g['correct'] for g in reviews if g['id'] in web)},
        'v4_under_strict_v3_rubric':sum(g['correct'] for g in reviews if g['id'] not in web),
        'model_case_seconds':{'mean':round(sum(r['elapsed_ms'] for r in model_rows)/len(model_rows)/1000,2) if model_rows else None,'max':round(max(r['elapsed_ms'] for r in model_rows)/1000,2) if model_rows else None},
        'groups':{group:{'total':sum(r['group']==group for r in rows),'correct':sum(g['correct'] for r,g in zip(rows,reviews) if r['group']==group)} for group in dict.fromkeys(r['group'] for r in rows)}}
    (RUN/'summary.json').write_text(json.dumps(stats,ensure_ascii=False,indent=2)+'\n')
    lines=['# Bảng 30 câu đánh giá chatbot v4 — DeepSeek qua VSLLM','',
        f"Chạy ngày 02/12/2026; model `{meta['model']}`. Mỗi câu một lượt, hội thoại mới, fixture và câu hỏi giống v3. Hạn nộp 06/12/2026.",'',
        f"**Đúng {stats['correct']}/30 ({stats['correct']/30:.1%})**; có nguồn {stats['has_citation']}/30. Faithful: Có {faithful['Có']}, Không {faithful['Không']}, Không áp dụng {faithful['Không áp dụng']}.",
        f"{len(model_rows)} câu thực sự gọi VSLLM, tổng {stats['vsllm_http_attempts']} lần thử HTTP. Lỗi nhà cung cấp: {dict(failures)}. Lỗi vẫn nằm trong mẫu số 30.",'',
        'Đây là kiểm tra tầng dịch vụ với API thật, repository và danh tính giả lập; không phải 30 kiểm thử HTTP trên dữ liệu vận hành. Codex hỗ trợ chấm ngữ nghĩa, chưa có chấm độc lập. Log giữ nguyên, không chạy lại riêng câu sai. Không áp dụng faithful có thể là kiến thức chung không có context đủ hoặc lỗi không có nội dung; lý do ghi theo câu.',
        '','| Mã | Câu | Đáp án mong đợi | Trả lời thực tế | Đúng/sai | Có trích nguồn | Faithful | Lý do và bằng chứng |','| --- | --- | --- | --- | --- | --- | --- | --- |']
    for c,r,g in zip(cases,rows,reviews):
        answer=r['reply']['answer']
        if r['reply']['sources']:answer+='\nNguồn chatbot: '+'; '.join(s['title']+' — '+s['url'] for s in r['reply']['sources'])
        lines.append('| '+' | '.join(map(cell,[r['id'],r['question'],c['expected_answer'],answer,'Đúng' if g['correct'] else 'Sai','Có' if g['has_citation'] else 'Không',g['faithful'],g['reason']+'\nBằng chứng: '+g['evidence']]))+' |')
    lines+=['','[Log thô tầng dịch vụ](responses.json) · [Phiếu chấm](grading.json) · [Metadata](metadata.json) · [So sánh v3](SO-SANH-V3-V4.md) · [Quy trình](../../chatbot/v4/PROTOCOL.md)','',
        f"Commit nền `{manifest['base_commit']}` có thay đổi chưa commit; mã thực thi được chốt bằng [bản vá](source.patch), [manifest SHA-256](source-manifest.json) và [khóa bộ câu](../../chatbot/v4/LOCK.json). Không coi commit nền là toàn bộ bản DeepSeek đã chạy.",
        '', 'Bộ 30 câu một lượt chưa kiểm chứng tình huống nhớ sở thích qua nhiều lượt sau timeout hoặc tư vấn đúng loại hàng ở ngân sách 60.000 đồng. Các phản hồi tham khảo nguồn ngoài do người chấm đọc được ghi riêng trong reviewer-sources.json, không gắn ngược thành nguồn chatbot.']
    (RUN/'BANG-DANH-GIA.md').write_text('\n'.join(lines)+'\n')
    comparison=['# So sánh v3 và v4 trên cùng 30 câu','',
        '| Phạm vi | V3 | V4 | Cách đọc |','| --- | --- | --- | --- |',
        f"| Tổng theo quy trình từng bản | {stats['v3_correct']}/30 | {stats['correct']}/30 | Bốn câu thay điều kiện nguồn, không so như cùng rubric. |",
        f"| 26 câu cùng rubric | {stats['common_26']['v3_correct']}/26 | {stats['common_26']['v4_correct']}/26 | So sánh mô tả trên cùng tình huống. |",
        f"| Q11/Q12/Q14/Q15 | {stats['adapted_4']['v3_correct']}/4 | {stats['adapted_4']['v4_correct']}/4 | V3 phải tra web; v4 cho kiến thức chung không bịa nguồn. |",
        f"| Áp nguyên điều kiện v3 | {stats['v3_correct']}/30 | {stats['v4_under_strict_v3_rubric']}/30 | V4 không tra web nên cả bốn câu trên không đạt yêu cầu nguồn v3. |",'',
        'Cùng câu hỏi/fixture nhưng đã đổi model, backend, prompt và chính sách nguồn; không thể quy chênh lệch chỉ cho model. Mỗi câu chỉ một lượt; chưa đo độ ổn định thống kê hoặc hội thoại nhiều lượt. V3 giữ nguyên phiếu chấm cũ. Faithful của kiến thức chung v4 có thể Không áp dụng, không đồng nghĩa sai kiến thức.', '',
        '| Mã | V3 | V4 | Trạng thái v3 → v4 | Thời gian v3 / v4 (giây) | Ghi chú v4 |','| --- | --- | --- | --- | --- | --- |']
    for r,g,o,og in zip(rows,reviews,old,old_grades):
        comparison.append('| '+' | '.join(map(cell,[r['id'],'Đúng' if og['correct'] else 'Sai','Đúng' if g['correct'] else 'Sai',o['reply']['status']+' → '+r['reply']['status'],f"{o['elapsed_ms']/1000:.2f} / {r['elapsed_ms']/1000:.2f}",g['reason']]))+' |')
    (RUN/'SO-SANH-V3-V4.md').write_text('\n'.join(comparison)+'\n')
    meta.update(grading_status='AI_REVIEWED_NOT_HUMAN_REVIEWED',grading_sha256=sha(RUN/'grading.json'))
    (RUN/'metadata.json').write_text(json.dumps(meta,ensure_ascii=False,indent=2)+'\n')
    print(json.dumps(stats,ensure_ascii=False))

if __name__=='__main__': main()
