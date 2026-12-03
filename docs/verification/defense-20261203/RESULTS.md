# Log hai khách tranh sản phẩm cuối và p95 năm luồng

Lượt đo: 2026-12-03T01:31:54.136579+07:00 → 2026-12-03T01:32:03.003817+07:00. Thời gian máy khách HTTP, đơn vị ms; không phải thời gian render trình duyệt.

## Hai khách mua cùng sản phẩm cuối

Service test `ShopIntegrationTest.concurrentCheckoutsCannotOversellLastItem` chạy MySQL đạt. Hai transaction cùng nạp tồn 1 trước barrier; đúng một lần checkout thành công. Kiểm tra tồn 0, một đơn/một dòng hàng/một SALE -1, balance_after 0, giỏ khách thắng rỗng và giỏ khách thua còn 1. Xem [log Maven](service-race-maven.log) và [kết quả JUnit đã bỏ properties](checks.json).

Kiểm tra HTTP bổ sung có hai tài khoản, hai cookie jar, đăng nhập và CSRF thật. Cả hai đã thêm cùng sản phẩm tồn 1, mở form checkout trước khi cùng được giải phóng tại barrier. HTTP 302 tới đơn là thành công; HTTP 200 chỉ tính là từ chối nếu trang chứa lỗi thiếu hàng. Các snapshot dưới đây được đọc từ database sau khi cả hai request kết thúc.

| Lượt | Khách A | Khách B | Tồn cuối | Số đơn | Giỏ còn lại | SALE / delta | Khoảng HTTP chồng nhau |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Thiếu hàng (200) | Đặt được (302) | 0 | 1 | 1 hàng của khách thua | 1 / -1 | Có |
| 2 | Thiếu hàng (200) | Đặt được (302) | 0 | 1 | 1 hàng của khách thua | 1 / -1 | Có |
| 3 | Thiếu hàng (200) | Đặt được (302) | 0 | 1 | 1 hàng của khách thua | 1 / -1 | Có |
| 4 | Đặt được (302) | Thiếu hàng (200) | 0 | 1 | 1 hàng của khách thua | 1 / -1 | Có |
| 5 | Thiếu hàng (200) | Đặt được (302) | 0 | 1 | 1 hàng của khách thua | 1 / -1 | Có |
| 6 | Đặt được (302) | Thiếu hàng (200) | 0 | 1 | 1 hàng của khách thua | 1 / -1 | Có |
| 7 | Thiếu hàng (200) | Đặt được (302) | 0 | 1 | 1 hàng của khách thua | 1 / -1 | Có |
| 8 | Thiếu hàng (200) | Đặt được (302) | 0 | 1 | 1 hàng của khách thua | 1 / -1 | Có |
| 9 | Đặt được (302) | Thiếu hàng (200) | 0 | 1 | 1 hàng của khách thua | 1 / -1 | Có |
| 10 | Thiếu hàng (200) | Đặt được (302) | 0 | 1 | 1 hàng của khách thua | 1 / -1 | Có |

HTTP đồng thời không tự chứng minh hai transaction giữ khóa cùng lúc; test service với barrier sau khi đọc tồn là kiểm tra bổ sung cho tình huống dữ liệu đã nạp bị cũ. Không suy ra độ an toàn với mọi tải từ 10 lượt này. [Log HTTP và snapshot DB](http-races.json).

## p95 năm luồng

| Luồng | Phạm vi tính thời gian | Mẫu | Thành công | Lỗi | p50 ms | p95 ms | Max ms |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Đăng nhập | GET /login → POST /login → GET /cart để kiểm tra phiên đã đăng nhập | 100 | 100 | 0 | 83.43 | 94.60 | 104.72 |
| Tìm sản phẩm | GET /products?q=PERF | 100 | 100 | 0 | 9.53 | 17.18 | 23.61 |
| Xem chi tiết | GET /products/{id} | 100 | 100 | 0 | 24.14 | 35.54 | 37.16 |
| Thêm vào giỏ | POST /cart/add → GET /cart | 100 | 100 | 0 | 16.69 | 25.36 | 36.68 |
| Đặt hàng COD | GET /checkout → POST /checkout → GET /orders/{id} | 100 | 100 | 0 | 39.24 | 53.00 | 61.76 |

5 worker, mỗi worker 20 hành trình đo; trước đó 2 hành trình làm nóng/worker. Tổng 100 mẫu mỗi luồng (500 mẫu), 10 mẫu làm nóng mỗi luồng (50 mẫu) được lưu nhưng không tính. p95 lấy giá trị thứ 95 sau khi sắp tăng 100 mẫu, không trung bình p95 từng worker. Nếu có lỗi vẫn giữ trong tập tính thời gian và cột lỗi; lượt này không có lỗi.

Mỗi worker đi tuần tự qua 5 luồng, không có think time; tối đa 5 hành trình đồng thời, không phải 5 request/giây cố định. Client mới mỗi hành trình; cookie và kết nối dùng lại giữa các luồng trong hành trình. Thời gian bao gồm chờ HTTP và kiểm tra phản hồi/form ở client; tạo tài khoản/fixture, tạo client và truy vấn SQL kiểm chứng nằm ngoài thời gian luồng. Redirect và trang kết quả được tính đúng như cột phạm vi; không tải ảnh/CSS/JS, không đo DNS/TLS/Internet hay tương tác trình duyệt.

**Điều kiện đo:** backend test Spring Boot 3.5.16 trên JVM 25.0.1, Mac OS X 26.0.1 aarch64; MySQL 8.4.13 Docker, isolation REPEATABLE-READ, test port 13306, schema mới riêng. 60 sản phẩm tổng hợp (10 sản phẩm race hết hàng và 50 sản phẩm tìm kiếm), 5 tài khoản dùng đo hiệu năng. Các worker cùng mua PERF-001: tồn đầu 500, 110 đơn gồm warmup, tồn cuối 390. Đơn COD không phát sinh thanh toán thật, không gọi dịch vụ AI/SMTP/Google/SePay.

**Cấu hình riêng của benchmark:** giới hạn đăng nhập nâng từ mặc định 20 lên 10.000 yêu cầu/phút/IP chỉ trong lớp test để 5 worker localhost không bị throttle. CSRF, mật khẩu BCrypt và kiểm tra phiên vẫn chạy thật. Vì vậy p95 đăng nhập này là độ trễ xử lý hợp lệ trong cấu hình test, không phải kết quả tải dưới rate limit mặc định. Không đổi cấu hình ứng dụng vận hành.

Đây là lượt tải ngắn trên máy local đã làm nóng, không phải cam kết p95 production/SLA hoặc sức chịu tải tối đa. Chưa có ngưỡng p95 do giảng viên quy định nên báo số đo, không tự kết luận đạt ngưỡng.

[Toàn bộ mẫu và HTTP step](latency-samples.json) · [Metadata](http-metadata.json) · [Summary và SHA-256](summary.json) · [Log HTTP test](http-maven.log) · [Mã nguồn lúc đo](source-manifest.json)

## Mốc mã nguồn

Lượt 03/12 chạy working tree có thay đổi trên commit nền `62b941970c75c03713130aa109c69c9daa09502c`, không phải tag 29/11. `source.patch` và `source-manifest.json` lưu bản mã chính xác đã đo; không gán kết quả mới cho mã lịch sử. Không sửa mã ứng dụng trong đợt thu thập, chỉ bổ sung công cụ kiểm thử/báo cáo.

Chạy lại trên Docker test với schema mới và thư mục mới:

```bash
python3 scripts/collect-defense-evidence.py docs/verification/defense-new-run
python3 scripts/report-defense-evidence.py docs/verification/defense-new-run
```

Script đọc mật khẩu database test từ tệp local bị Git bỏ qua; không đưa mật khẩu vào tham số dòng lệnh hoặc bộ nộp. Database test là tmpfs và có thể mất khi container dừng; snapshot/log trong hồ sơ là bằng chứng lưu lại.
