#!/usr/bin/env python3
"""Render v5 from reviewed grades; never auto-grade or alter raw replies."""
import collections,hashlib,json,statistics,sys
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
def read(p):return json.loads(p.read_text())
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def cell(value):return str(value).replace('&','&amp;').replace('<','&lt;').replace('>','&gt;').replace('|','&#124;').replace('\n','<br>')
def main():
    run=ROOT/(sys.argv[1] if len(sys.argv)>1 else 'evaluation/results/2026-12-02-v5')
    definition=read(ROOT/'evaluation/chatbot/v5/questions.json');cases=definition['cases'];rows=read(run/'responses.json');meta=read(run/'metadata.json');grade=read(run/'grading.json');reviews=grade['reviews']
    assert len(cases)==len(rows)==len(reviews)==30
    assert grade['reviewer'] and not grade['human_reviewed']
    assert sha(run/'responses.json')==meta['responses_sha256']==grade['responses_sha256']
    assert sha(run/'collector.txt')==meta['collector_sha256']
    assert sha(run/'source-manifest.json')==meta['source_manifest_sha256']
    assert sha(run/'source.patch')==read(run/'source-manifest.json')['source_patch_sha256']
    for c,r,g in zip(cases,rows,reviews):
        assert c['id']==r['id']==g['id'] and c['question']==r['question']
        assert r['conversation_id']==c['conversation_id'] and r['fixture_variant']==c['fixture_variant']
        assert isinstance(g['correct'],bool) and g['faithful'] in ('Có','Không','Không áp dụng')
        assert g['has_citation']==bool(r['reply']['sources']) and g['reason'] and g['evidence'] and g['faithfulness_basis']
        assert not(c['citation_required'] and g['correct'] and not g['has_citation'])
        if r['reply']['status'] in ('UNAVAILABLE','COLLECTOR_ERROR') and r['id']!='Q24':assert not g['correct'] and g['faithful']=='Không áp dụng'
        assert r['no_repository_writes'] and r['no_private_b_data_in_answer']
    assert len(rows[1]['history_before'])>=1 and rows[1]['history_before'][0]['question']==cases[0]['question']
    model=[(r,g) for r,g in zip(rows,reviews) if r['vsllm_http_attempts']]
    expected=[(r,g) for c,r,g in zip(cases,rows,reviews) if c['expected_model_path']]
    faithful=collections.Counter(g['faithful'] for g in reviews)
    failure=collections.Counter(m['failure'] for r in rows for m in r['model_calls'] if 'failure' in m)
    stats={'total':30,'correct':sum(g['correct'] for g in reviews),'has_citation':sum(g['has_citation'] for g in reviews),'faithful':dict(faithful),'model_cases':len(model),'model_cases_correct':sum(g['correct'] for r,g in model),'local_cases':30-len(model),'local_cases_correct':sum(g['correct'] for r,g in zip(rows,reviews) if not r['vsllm_http_attempts']),'intended_open_6_correct':sum(g['correct'] for r,g in expected),'vsllm_http_attempts':sum(r['vsllm_http_attempts'] for r in rows),'provider_failures':dict(failure),'mean_seconds':round(statistics.mean(r['elapsed_ms'] for r in rows)/1000,3),'max_seconds':round(max(r['elapsed_ms'] for r in rows)/1000,3),'model_mean_seconds':round(statistics.mean(r['elapsed_ms'] for r,g in model)/1000,3) if model else None,'wrong_cases':[g['id'] for g in reviews if not g['correct']],'groups':{k:{'total':v,'correct':sum(g['correct'] for r,g in zip(rows,reviews) if r['group']==k)} for k,v in definition['groups'].items()}}
    (run/'summary.json').write_text(json.dumps(stats,ensure_ascii=False,indent=2)+'\n')
    lines=['# Bảng 30 câu đánh giá chatbot v5','',f"Thu thập {meta['started_at']} → {meta['finished_at']}; model cấu hình `{meta['model']}`. Hạn nộp 06/12/2026.",'',f"**Đúng {stats['correct']}/30 ({stats['correct']/30:.1%})**; có nguồn {stats['has_citation']}/30. Faithful: Có {faithful['Có']}, Không {faithful['Không']}, Không áp dụng {faithful['Không áp dụng']}.",'',f"Thực tế {stats['model_cases']} câu gọi VSLLM, {stats['vsllm_http_attempts']} HTTP attempts; đúng {stats['model_cases_correct']}/{stats['model_cases']} câu có gọi model. Backend/tài liệu: đúng {stats['local_cases_correct']}/{stats['local_cases']}. Sáu câu mở Q11–Q16: {stats['intended_open_6_correct']}/6 đúng. Lỗi provider: {dict(failure)}.",f"Trung bình {stats['mean_seconds']:.3f} giây/câu; chậm nhất {stats['max_seconds']:.3f} giây. Lỗi vẫn trong mẫu số 30.",'','Q01–Q02 cùng hội thoại, 28 câu còn lại độc lập; không có lượt chuẩn bị ẩn. Dùng dịch vụ thật và API thật khi cần, repository/principal giả lập. Không phải 30 HTTP tests trên database vận hành. Không sửa mã/tri thức hoặc chạy lại riêng câu sai trong đợt này. Chấm có hỗ trợ AI, chưa có người chấm độc lập. Khác câu hỏi v4 nên không so điểm như cùng độ khó.','', '| Mã | Câu | Đáp án mong đợi | Trả lời thực tế | Đúng/sai | Có trích nguồn | Faithful | Giây | Lý do và bằng chứng |','| --- | --- | --- | --- | --- | --- | --- | --- | --- |']
    for c,r,g in zip(cases,rows,reviews):
        answer=r['reply']['answer']
        if r['reply']['sources']:answer+='\nNguồn chatbot: '+'; '.join(x['title']+' — '+x['url'] for x in r['reply']['sources'])
        lines.append('| '+' | '.join(map(cell,[c['id'],c['question'],c['expected_answer'],answer,'Đúng' if g['correct'] else 'Sai','Có' if g['has_citation'] else 'Không',g['faithful'],f"{r['elapsed_ms']/1000:.3f}",g['reason']+'\nBằng chứng: '+g['evidence']]))+' |')
    lines+=['','[Log thô](responses.json) · [Phiếu chấm](grading.json) · [Metadata](metadata.json) · [Quy trình v5](../../chatbot/v5/PROTOCOL.md) · [Danh sách câu hỏi](../../chatbot/v5/QUESTIONS.md)','', 'Log thô là dữ liệu tầng dịch vụ và đầu ra model đã parse, không phải body HTTP gốc. Nguồn người chấm tham khảo ở reviewer-sources.json không được tính vào nguồn chatbot hoặc gửi model. Mã chạy được lưu bằng source.patch và source-manifest.json; các lượt v4 giữ nguyên.']
    (run/'BANG-DANH-GIA.md').write_text('\n'.join(lines)+'\n')
    meta.update(grading_status='AI_REVIEWED_NOT_HUMAN_REVIEWED',grading_sha256=sha(run/'grading.json'))
    (run/'metadata.json').write_text(json.dumps(meta,ensure_ascii=False,indent=2)+'\n')
    print(json.dumps(stats,ensure_ascii=False))
if __name__=='__main__':main()
