#!/usr/bin/env python3
"""Summarize every measured sample (including failures) with nearest-rank p95."""
import hashlib,json,math,statistics,sys
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
def main():
 run=ROOT/(sys.argv[1] if len(sys.argv)>1 else 'docs/verification/defense-20261203')
 def read(name):return json.loads((run/name).read_text())
 rows=read('latency-samples.json');races=read('http-races.json');meta=read('http-metadata.json');checks=read('checks.json')
 assert meta['passed'] and checks['service-race']['exit_code']==checks['http']['exit_code']==0
 flows={'login':('Đăng nhập',
'GET /login → POST /login → GET /cart để kiểm tra phiên đã đăng nhập'), 'search':('Tìm sản phẩm',
'GET /products?q=PERF'), 'product_detail':('Xem chi tiết',
'GET /products/{id}'), 'add_to_cart':('Thêm vào giỏ',
'POST /cart/add → GET /cart'), 'checkout_cod':('Đặt hàng COD',
'GET /checkout → POST /checkout → GET /orders/{id}')}
 summaries={}
 assert len(rows)==550 and len(races)==10
 for key,(label,scope) in flows.items():
  samples=[r for r in rows if r['flow']==key and not r['warmup']];values=sorted(r['elapsed_ms'] for r in samples)
  assert len(values)==100 and len({(r['worker'],r['iteration']) for r in samples})==100
  assert sum(r['flow']==key and r['warmup'] for r in rows)==10
  summaries[key]=dict(label=label,scope=scope,n=len(values),success=sum(r['success'] for r in samples),errors=sum(not r['success'] for r in samples),p50_ms=statistics.median(values),p95_ms=values[math.ceil(.95*len(values))-1],max_ms=max(values))
 assert set(r['flow'] for r in rows)==set(flows)
 for r in races:
  assert r['passed'] and r['final_stock']==0 and len(r['orders'])==len(r['remaining_carts'])==len(r['stock_movements'])==1
  assert sum(a['order_created'] for a in r['attempts'])==sum(a['stock_error'] for a in r['attempts'])==1
  assert r['stock_movements'][0]['quantity_delta']==-1 and r['stock_movements'][0]['balance_after']==0
  r['http_intervals_overlap']=max(a['start_offset_ms'] for a in r['attempts'])<min(a['end_offset_ms'] for a in r['attempts'])
 summary=dict(quantile_method='nearest rank: sorted(all measured samples)[ceil(0.95*n)-1]',warmup_samples_excluded=50,measured_samples=500,failed_samples_excluded=0,flows=summaries,http_races_passed=10,http_races_with_overlapping_client_intervals=sum(r['http_intervals_overlap'] for r in races),raw_sha256={name:hashlib.sha256((run/name).read_bytes()).hexdigest() for name in ['latency-samples.json',
'http-races.json',
'http-metadata.json',
'service-race-maven.log',
'http-maven.log',
'checks.json',
'source-manifest.json',
'source.patch',
'git-audit.json']})
 (run/'summary.json').write_text(json.dumps(summary,ensure_ascii=False,indent=2)+'\n')
 lines=['# Log hai khách tranh sản phẩm cuối và p95 năm luồng',
'',f"Lượt đo: {meta['started_at']} → {meta['finished_at']}. Thời gian máy khách HTTP, đơn vị ms; không phải thời gian render trình duyệt.",'',
'## Hai khách mua cùng sản phẩm cuối',
'',
'Service test `ShopIntegrationTest.concurrentCheckoutsCannotOversellLastItem` chạy MySQL đạt. Hai transaction cùng nạp tồn 1 trước barrier; đúng một lần checkout thành công. Kiểm tra tồn 0, một đơn/một dòng hàng/một SALE -1, balance_after 0, giỏ khách thắng rỗng và giỏ khách thua còn 1. Xem [log Maven](service-race-maven.log) và [kết quả JUnit đã bỏ properties](checks.json).',
'',
'Kiểm tra HTTP bổ sung có hai tài khoản, hai cookie jar, đăng nhập và CSRF thật. Cả hai đã thêm cùng sản phẩm tồn 1, mở form checkout trước khi cùng được giải phóng tại barrier. HTTP 302 tới đơn là thành công; HTTP 200 chỉ tính là từ chối nếu trang chứa lỗi thiếu hàng. Các snapshot dưới đây được đọc từ database sau khi cả hai request kết thúc.',
'',
'| Lượt | Khách A | Khách B | Tồn cuối | Số đơn | Giỏ còn lại | SALE / delta | Khoảng HTTP chồng nhau |',
'| --- | --- | --- | --- | --- | --- | --- | --- |']
 for r in races:
  a,b=r['attempts'];label=lambda v: 'Đặt được (302)' if v['order_created'] else 'Thiếu hàng (200)'
  lines.append(f"| {r['round']} | {label(a)} | {label(b)} | {r['final_stock']} | {len(r['orders'])} | 1 hàng của khách thua | 1 / -1 | {'Có' if r['http_intervals_overlap'] else 'Không'} |")
 lines+=['',
'HTTP đồng thời không tự chứng minh hai transaction giữ khóa cùng lúc; test service với barrier sau khi đọc tồn là kiểm tra bổ sung cho tình huống dữ liệu đã nạp bị cũ. Không suy ra độ an toàn với mọi tải từ 10 lượt này. [Log HTTP và snapshot DB](http-races.json).',
'',
'## p95 năm luồng',
'',
'| Luồng | Phạm vi tính thời gian | Mẫu | Thành công | Lỗi | p50 ms | p95 ms | Max ms |',
'| --- | --- | --- | --- | --- | --- | --- | --- |']
 for s in summaries.values():lines.append(f"| {s['label']} | {s['scope']} | {s['n']} | {s['success']} | {s['errors']} | {s['p50_ms']:.2f} | {s['p95_ms']:.2f} | {s['max_ms']:.2f} |")
 lines+=['',
'5 worker, mỗi worker 20 hành trình đo; trước đó 2 hành trình làm nóng/worker. Tổng 100 mẫu mỗi luồng (500 mẫu), 10 mẫu làm nóng mỗi luồng (50 mẫu) được lưu nhưng không tính. p95 lấy giá trị thứ 95 sau khi sắp tăng 100 mẫu, không trung bình p95 từng worker. Nếu có lỗi vẫn giữ trong tập tính thời gian và cột lỗi; lượt này không có lỗi.',
'',
'Mỗi worker đi tuần tự qua 5 luồng, không có think time; tối đa 5 hành trình đồng thời, không phải 5 request/giây cố định. Client mới mỗi hành trình; cookie và kết nối dùng lại giữa các luồng trong hành trình. Thời gian bao gồm chờ HTTP và kiểm tra phản hồi/form ở client; tạo tài khoản/fixture, tạo client và truy vấn SQL kiểm chứng nằm ngoài thời gian luồng. Redirect và trang kết quả được tính đúng như cột phạm vi; không tải ảnh/CSS/JS, không đo DNS/TLS/Internet hay tương tác trình duyệt.',
'',
'**Điều kiện đo:** backend test Spring Boot 3.5.16 trên JVM '+meta['java']+', '+meta['os']+'; MySQL '+meta['mysql']+' Docker, isolation '+meta['isolation']+', test port 13306, schema mới riêng. 60 sản phẩm tổng hợp (10 sản phẩm race hết hàng và 50 sản phẩm tìm kiếm), 5 tài khoản dùng đo hiệu năng. Các worker cùng mua PERF-001: tồn đầu 500, 110 đơn gồm warmup, tồn cuối 390. Đơn COD không phát sinh thanh toán thật, không gọi dịch vụ AI/SMTP/Google/SePay.',
'',
'**Cấu hình riêng của benchmark:** giới hạn đăng nhập nâng từ mặc định 20 lên 10.000 yêu cầu/phút/IP chỉ trong lớp test để 5 worker localhost không bị throttle. CSRF, mật khẩu BCrypt và kiểm tra phiên vẫn chạy thật. Vì vậy p95 đăng nhập này là độ trễ xử lý hợp lệ trong cấu hình test, không phải kết quả tải dưới rate limit mặc định. Không đổi cấu hình ứng dụng vận hành.',
'',
'Đây là lượt tải ngắn trên máy local đã làm nóng, không phải cam kết p95 production/SLA hoặc sức chịu tải tối đa. Chưa có ngưỡng p95 do giảng viên quy định nên báo số đo, không tự kết luận đạt ngưỡng.',
'',
'[Toàn bộ mẫu và HTTP step](latency-samples.json) · [Metadata](http-metadata.json) · [Summary và SHA-256](summary.json) · [Log HTTP test](http-maven.log) · [Mã nguồn lúc đo](source-manifest.json)',
'',
'## Mốc mã nguồn',
'',
'Mã chạy: commit nền `'+read('source-manifest.json')['base_commit']+'`; có bản vá nguồn: '+str(read('source-manifest.json')['dirty_worktree'])+'. `source.patch` và `source-manifest.json` lưu bản mã đã đo. Khi bản vá rỗng, checkout commit nền là đủ; không cần git apply.',
'',
'Chạy lại trên Docker test với schema mới và thư mục mới:',
'',
'```bash',
'python3 scripts/collect-defense-evidence.py docs/verification/defense-new-run',
'python3 scripts/report-defense-evidence.py docs/verification/defense-new-run',
'```',
'',
'Script đọc mật khẩu database test từ tệp local bị Git bỏ qua; không đưa mật khẩu vào tham số dòng lệnh hoặc bộ nộp. Database test là tmpfs và có thể mất khi container dừng; snapshot/log trong hồ sơ là bằng chứng lưu lại.']
 (run/'RESULTS.md').write_text('\n'.join(lines)+'\n')
 print(json.dumps({k:round(v['p95_ms'],2) for k,v in summaries.items()}))
if __name__=='__main__':main()
