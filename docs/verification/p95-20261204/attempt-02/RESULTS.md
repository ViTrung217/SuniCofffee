# Đánh giá tính hợp lệ: KHÔNG DÙNG NGHIỆM THU

Lượt có gián đoạn thời gian/tải, xem [measurement-review.json](measurement-review.json). Bảng tự động bên dưới chỉ tính theo số mẫu và ngưỡng, chưa phát hiện vấn đề đồng hồ; không dùng chữ PASS trong bảng tự động để kết luận nghiệm thu.

# Lượt chốt p95 — ngưỡng sinh viên lựa chọn

Kết luận theo tiêu chí đã commit trước đo: **FAIL**. Đây không phải xác nhận phê duyệt của GVHD.

Commit chạy: `e2f376d03b8084a42767a2a1c0985f14e8adbaa6`. Thời gian: 2026-12-04T08:51:05.678754+07:00 → 2026-12-04T10:13:55.226719+07:00. Checkout sạch, không sửa nguồn trong lúc chạy.

| Luồng | Mẫu | Lỗi | Tỷ lệ lỗi | p95 ms | Ngưỡng ms | Đối chiếu |
| --- | --- | --- | --- | --- | --- | --- |
| Đăng nhập | 100 | 0 | 0.0% | 132.71 | ≤ 500 | Đạt |
| Tìm sản phẩm | 100 | 0 | 0.0% | 15.15 | ≤ 200 | Đạt |
| Xem chi tiết | 100 | 40 | 40.0% | 31.17 | ≤ 200 | Không đạt |
| Thêm giỏ | 100 | 40 | 40.0% | 19.39 | ≤ 300 | Không đạt |
| Đặt COD | 100 | 40 | 40.0% | 50.17 | ≤ 500 | Không đạt |

Ngưỡng lấy từ plan.json đã chốt bởi sinh viên trước lượt này, theo các mức GVHD từng gợi ý. Tỷ lệ lỗi yêu cầu ≤1% riêng từng luồng. p95 nearest-rank tính cả mẫu lỗi; không trung bình theo worker. 50 mẫu warmup lưu riêng, không tính vào 500 mẫu đo. Không retry, không chạy lại riêng câu/luồng sai.

## Rate limit và tải

Giữ đúng mặc định 20 lần/phút/IP, không override, không dùng IP/X-Forwarded-For giả để vượt giới hạn. Pha đăng nhập giãn bắt đầu toàn cục 3250ms, khoảng 18,46 lần/phút từ một IP; thời gian chờ lịch nằm ngoài latency và lưu ở scheduled_wait_ms. Đây là tốc độ gửi được khai báo trước, không phải bỏ qua thời gian xử lý của server. Không dùng pha này để suy ra khả năng chịu tải đăng nhập dồn dập.

Sau pha đăng nhập, tái sử dụng năm phiên xác thực, chạy bốn luồng mua hàng với tối đa 5 worker đồng thời, không think time. Không so trực tiếp độ trễ này với lượt cũ có cấu hình/tải khác. HTTP 429 và lỗi nghiệp vụ đều tính là lỗi; lượt này ghi nhận 0 phản hồi 429.

## Phạm vi thời gian

- Đăng nhập: GET /login → POST /login → GET /cart xác nhận phiên.
- Tìm: GET /products?q=P95; chi tiết: GET /products/{id}.
- Thêm giỏ: POST /cart/add → GET /cart xác nhận thông báo thành công.
- COD: GET /checkout → POST /checkout → GET /orders/{id}.

Đo tổng HTTP và kiểm tra phản hồi tại client, không chỉ một call. Không tải CSS/ảnh/JS, render trình duyệt, TLS/Internet hoặc dịch vụ ngoài. Đây là tiêu chí cho phép thử local đã mô tả, không phải SLA production toàn hệ thống.

## Môi trường và dữ liệu

Mac OS X 26.0.1 aarch64; Java 25.0.1; MySQL 8.4.13 Docker, isolation REPEATABLE-READ; schema riêng `sunicoffee_p95_20261204085054`. CPU/RAM máy và tài nguyên Docker trong [host.json](host.json). Spring Boot 3.5.16; Hikari theo mặc định ứng dụng.

50 sản phẩm tổng hợp, 5 khách; cùng mua P95-001 giá 95000, tồn đầu 500; các sản phẩm khác tồn 500; COD, phí giao theo cấu hình mặc định 0.

Sau lượt chạy: 66 đơn, số lượng bán 66, tồn 434; gồm cả warmup. Không tạo đơn trên database vận hành.

[Log từng mẫu JSON](samples.json) · [Log ghi từng dòng trong lúc chạy](samples.jsonl) · [Môi trường](environment.json) · [Log Maven](maven.txt) · [Nguồn](source.json) · [Tiêu chí trước đo](plan.json) · [Tổng hợp/hash](summary.json)

Kết quả 03/12 và lượt tái lập đầu 04/12 giữ nguyên như số liệu tham chiếu, không áp ngược ngưỡng này. Công cụ và báo cáo có hỗ trợ AI Codex.
