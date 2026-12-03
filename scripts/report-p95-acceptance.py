#!/usr/bin/env python3
"""Score the precommitted policy, including all failed samples in p95 and error rate."""
import hashlib,json,math,statistics,sys
from pathlib import Path
FLOWS={'login':'Đăng nhập','search':'Tìm sản phẩm','product_detail':'Xem chi tiết','add_to_cart':'Thêm giỏ','checkout_cod':'Đặt COD'}
def summarize(rows,plan):
 summary={};valid=True
 for flow in FLOWS:
  samples=[r for r in rows if r['flow']==flow and not r['warmup']]
  warm=[r for r in rows if r['flow']==flow and r['warmup']]
  identities={(r['worker'],r['iteration']) for r in samples}
  count=len(samples);valid=valid and count==plan['measured_per_flow'] and len(identities)==count and len(warm)==plan['warmup_per_flow']
  values=sorted(r['elapsed_ms'] for r in samples);errors=sum(not r['success'] for r in samples)
  p95=values[math.ceil(.95*count)-1] if count else None;rate=errors/count if count else 1
  summary[flow]=dict(samples=count,warmup=len(warm),errors=errors,error_rate=rate,p50_ms=statistics.median(values) if count else None,p95_ms=p95,max_ms=max(values) if count else None,threshold_ms=plan['threshold_ms'][flow],passed=count==plan['measured_per_flow'] and p95 is not None and p95<=plan['threshold_ms'][flow] and rate<=plan['max_error_rate'])
 valid=valid and len(rows)==sum(v['samples']+v['warmup'] for v in summary.values())
 return valid,summary

def main():
 run=Path(sys.argv[1]);read=lambda n:json.loads((run/n).read_text())
 plan=read('plan.json');source=read('source.json');env=read('environment.json');execution=read('execution.json');rows=read('samples.json')
 valid,flows=summarize(rows,plan)
 valid=valid and env.get('completed',False) and env['login_limit_per_minute_per_ip']==20 and not env['login_limiter_override']
 valid=valid and execution['exit_code']==0 and not execution['changed_source_files'] and execution['commit_unchanged'] and execution['tracked_tree_clean'] and source['clean_before']
 valid=valid and source['plan_sha256']==hashlib.sha256((run/'plan.json').read_bytes()).hexdigest()
 # Snapshot consistency is a separate integrity check; even failed flows stay in the denominator.
 valid=valid and env['final_stock']==500-env['sold_quantity'] and env['sale_delta']==-env['sold_quantity']
 outcome='PASS' if valid and all(v['passed'] for v in flows.values()) else 'FAIL' if valid else 'INVALID'
 result=dict(outcome=outcome,valid=valid,source_commit=source['commit'],decision_status=plan['decision_status'],flows=flows,
  http_429=sum(step.get('status')==429 for r in rows for step in r['http_steps']),
  raw_sha256={p.name:hashlib.sha256(p.read_bytes()).hexdigest() for p in run.iterdir() if p.is_file() and p.name not in ('summary.json','RESULTS.md')})
 (run/'summary.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n')
 lines=['# Lượt chốt p95 — ngưỡng sinh viên lựa chọn','',f"Kết luận theo tiêu chí đã commit trước đo: **{outcome}**. Đây không phải xác nhận phê duyệt của GVHD.",'',f"Commit chạy: `{source['commit']}`. Thời gian: {env['started_at']} → {env['finished_at']}. Checkout sạch, không sửa nguồn trong lúc chạy.",'', '| Luồng | Mẫu | Lỗi | Tỷ lệ lỗi | p95 ms | Ngưỡng ms | Đối chiếu |','| --- | --- | --- | --- | --- | --- | --- |']
 for flow,label in FLOWS.items():
  s=flows[flow];value=f"{s['p95_ms']:.2f}" if s['p95_ms'] is not None else 'N/A'
  verdict='Không hợp lệ' if not valid else 'Đạt' if s['passed'] else 'Không đạt'
  lines.append(f"| {label} | {s['samples']} | {s['errors']} | {s['error_rate']:.1%} | {value} | ≤ {s['threshold_ms']} | {verdict} |")
 lines+=['','Ngưỡng lấy từ plan.json đã chốt bởi sinh viên trước lượt này, theo các mức GVHD từng gợi ý. Tỷ lệ lỗi yêu cầu ≤1% riêng từng luồng. p95 nearest-rank tính cả mẫu lỗi; không trung bình theo worker. 50 mẫu warmup lưu riêng, không tính vào 500 mẫu đo. Không retry, không chạy lại riêng câu/luồng sai.',
 '', '## Rate limit và tải', '',
 'Giữ đúng mặc định 20 lần/phút/IP, không override, không dùng IP/X-Forwarded-For giả để vượt giới hạn. Pha đăng nhập giãn bắt đầu toàn cục 3250ms, khoảng 18,46 lần/phút từ một IP; thời gian chờ lịch nằm ngoài latency và lưu ở scheduled_wait_ms. Đây là tốc độ gửi được khai báo trước, không phải bỏ qua thời gian xử lý của server. Không dùng pha này để suy ra khả năng chịu tải đăng nhập dồn dập.',
 '', 'Sau pha đăng nhập, tái sử dụng năm phiên xác thực, chạy bốn luồng mua hàng với tối đa 5 worker đồng thời, không think time. Không so trực tiếp độ trễ này với lượt cũ có cấu hình/tải khác. HTTP 429 và lỗi nghiệp vụ đều tính là lỗi; lượt này ghi nhận '+str(result['http_429'])+' phản hồi 429.',
 '', '## Phạm vi thời gian', '',
 '- Đăng nhập: GET /login → POST /login → GET /cart xác nhận phiên.',
 '- Tìm: GET /products?q=P95; chi tiết: GET /products/{id}.',
 '- Thêm giỏ: POST /cart/add → GET /cart xác nhận thông báo thành công.',
 '- COD: GET /checkout → POST /checkout → GET /orders/{id}.',
 '', 'Đo tổng HTTP và kiểm tra phản hồi tại client, không chỉ một call. Không tải CSS/ảnh/JS, render trình duyệt, TLS/Internet hoặc dịch vụ ngoài. Đây là tiêu chí cho phép thử local đã mô tả, không phải SLA production toàn hệ thống.',
 '', '## Môi trường và dữ liệu', '',
 f"{env['os']}; Java {env['java']}; MySQL {env['mysql']} Docker, isolation {env['isolation']}; schema riêng `{env['database']}`. CPU/RAM máy và tài nguyên Docker trong [host.json](host.json). Spring Boot 3.5.16; Hikari theo mặc định ứng dụng.",
 '', plan['fixture'],
 '', f"Sau lượt chạy: {env['order_count']} đơn, số lượng bán {env['sold_quantity']}, tồn {env['final_stock']}; gồm cả warmup. Không tạo đơn trên database vận hành.",
 '', '[Log từng mẫu JSON](samples.json) · [Log ghi từng dòng trong lúc chạy](samples.jsonl) · [Môi trường](environment.json) · [Log Maven](maven.txt) · [Nguồn](source.json) · [Tiêu chí trước đo](plan.json) · [Tổng hợp/hash](summary.json)',
 '', 'Kết quả 03/12 và lượt tái lập đầu 04/12 giữ nguyên như số liệu tham chiếu, không áp ngược ngưỡng này. Công cụ và báo cáo có hỗ trợ AI Codex.' ]
 (run/'RESULTS.md').write_text('\n'.join(lines)+'\n');print(json.dumps({'outcome':outcome,'p95_ms':{k:v['p95_ms'] for k,v in flows.items()}}))
if __name__=='__main__':main()
