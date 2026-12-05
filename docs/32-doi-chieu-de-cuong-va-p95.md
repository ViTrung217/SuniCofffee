# Đối chiếu phạm vi đề cương và tiêu chí p95 — 04/12/2026

Căn cứ phạm vi: [tài liệu đã trích đề cương](01-pham-vi-va-du-lieu-ban-dau.md), mã và bằng chứng trong repository, cùng nội dung GVHD do sinh viên cung cấp ngày 04/12. Bản Word gốc không có trong repository hiện tại; bảng này không tự tạo số hiệu yêu cầu cho phần chưa xác nhận. Mã “NFR08” bên dưới được dẫn theo tin nhắn GVHD, chưa đối chiếu trực tiếp bản đề cương Word.

## 1. Bảng đối chiếu

| Nội dung yêu cầu/phạm vi | Cách thực hiện và bằng chứng | Trạng thái có thể khẳng định |
| --- | --- | --- |
| Java Spring Boot, Thymeleaf, Maven, Security, MySQL | pom.xml, src/main, compose.yaml; [kiểm chứng bàn giao](verification/handoff-20261204/checks.json) | Đã triển khai, test H2/MySQL; không đồng nghĩa nghiệm thu toàn bộ đề cương |
| Tài khoản, đăng ký/đăng nhập | SecurityConfig, AccountService; ShopIntegrationTest, PasswordResetIntegrationTest | Có kiểm thử; p95 đăng nhập dùng tiêu chí mục 2 |
| Xem/tìm sản phẩm | StoreController, ProductSearchService; test chức năng | Có kiểm thử; p95 đọc dùng tiêu chí mục 2 |
| Giỏ và đặt hàng | CartService, OrderService; [test hai khách tranh sản phẩm cuối](verification/defense-20261203/RESULTS.md) | Đã có kiểm chứng tồn kho; p95 giỏ/COD chờ lượt chốt mới |
| Theo dõi đơn/lịch sử, quản trị sản phẩm/danh mục/tài khoản/quyền/đơn | Controller/service tương ứng; ShopIntegrationTest, ManagementIntegrationTest, ShippingIntegrationTest | Đã có kiểm thử; không đo thêm p95 quản trị trong phạm vi năm luồng này |
| Ít nhất 50 mục tri thức có nguồn | data/knowledge và bộ khóa kiểm tra | Bộ nền 55 mục, 14 nguồn; tài liệu bổ sung giữ riêng |
| Bộ 30 câu, đáp án mong đợi, mục tiêu đề cương ít nhất 80% | [Bảng v5](../evaluation/results/2026-12-02-v5/BANG-DANH-GIA.md), log và rubric đã khóa | 26/30 = 86,7% trên v5, chấm có hỗ trợ AI, chưa có chấm độc lập; không suy ra tỷ lệ đúng mọi câu |
| Chatbot giới hạn phạm vi và dữ liệu được phép | DeepSeek/VSLLM, tra catalogue/đơn cục bộ; test privacy và kết quả v5 | Có kiểm thử; API ngoài vẫn có timeout, không bảo đảm sẵn sàng tuyệt đối |
| Kiểm thử, đo hiệu năng và bản trình diễn tái lập | [Hướng dẫn commit bàn giao](31-tai-lap-ban-ban-giao-20261204.md), nguồn/log/hash | Đã kiểm tra clone sạch; số đo lịch sử là tham chiếu |
| NFR08 — hiệu năng giao dịch theo tin nhắn GVHD; bổ sung phân nhóm năm luồng | [Kế hoạch cố định trước đo](../evaluation/performance/p95-plan.json), collector và reporter riêng | Ngưỡng sinh viên chọn trước lượt chốt, không ghi là GVHD đã phê duyệt |

## 2. Ngưỡng lựa chọn trước lượt đo mới

Sau khi nhận câu trả lời GVHD giao sinh viên tự đo và chọn, sinh viên sử dụng các mức GVHD đã gợi ý. Quyết định được lưu trong Git **trước khi chạy lượt chốt**. Đây là quyết định lựa chọn của sinh viên dựa trên gợi ý đã nhận, không phải một yêu cầu được xác nhận là trích nguyên văn từ đề cương hoặc xác nhận GVHD đã phê duyệt.

| Nhóm | Luồng | Ngưỡng p95 | Cơ sở lựa chọn |
| --- | --- | --- | --- |
| Đọc | Tìm sản phẩm | ≤ 200 ms | Mức đề xuất của GVHD cho truy vấn đọc; để dư thời gian cho các thao tác khác của trang |
| Đọc | Xem chi tiết | ≤ 200 ms | Cùng nhóm đọc; không suy ra tổng thời gian trang chỉ bằng cộng p95 |
| Ghi ngắn | Thêm giỏ | ≤ 300 ms | Có kiểm tra quyền/tồn và ghi giao dịch ngắn; không giả định hoàn toàn không có khóa |
| Giao dịch | Đặt COD | ≤ 500 ms | Mức GVHD liên hệ NFR08; có khóa tồn, ghi đơn và bút toán kho |
| Xác thực | Đăng nhập | ≤ 500 ms | BCrypt cố ý tốn chi phí; tách khỏi ngưỡng đọc |

Giá trị cũ 94,60/17,18/35,54/25,36/53,00 ms không được dùng để gán Đạt cho lượt 03/12. Lượt đó và lượt clone đầu 04/12 dùng giới hạn 10.000/phút/IP; giữ nguyên làm tham chiếu. Việc đã biết số liệu tham chiếu được công bố, không gọi lượt mới là thử mù.

## 3. Điều kiện được cố định cùng ngưỡng

- 100 mẫu đo mỗi luồng, 10 warmup mỗi luồng lưu riêng; tổng 550 bản ghi. Đúng 500 mẫu dùng đối chiếu.
- p95 nearest-rank: phần tử thứ ceil(0,95 × n) sau khi sắp tăng. Không trung bình theo worker; giữ mẫu timeout/429/lỗi nghiệp vụ trong mẫu số và tập latency.
- Tỷ lệ lỗi ≤1% **riêng từng luồng**; với 100 mẫu, tối đa một mẫu lỗi. Phải đồng thời thỏa p95 và tỷ lệ lỗi. Thiếu mẫu, trùng mẫu, thay nguồn hoặc sai cấu hình: Không hợp lệ, không kết luận Đạt.
- Một tiến trình ứng dụng và một IP localhost. Giữ nguyên cấu hình mặc định **20 yêu cầu/phút/IP**, không override limiter, không dùng header/IP giả.
- Pha đăng nhập: giãn bắt đầu toàn cục 3250ms, khoảng 18,46 lần/phút. Chờ lịch gửi không thuộc thời gian phục vụ nhưng được log riêng; không coi đây là kiểm thử login burst hoặc tải cực đại.
- Sau 10 warmup và 100 mẫu đăng nhập, tái sử dụng năm phiên để chạy bốn luồng mua hàng bằng tối đa 5 worker; 10 warmup rồi 100 mẫu mỗi luồng. Đây là thay đổi tải so với lượt cũ, phải ghi rõ khi so sánh.
- Tính tổng thời gian HTTP và kiểm tra phản hồi tại client cho từng luồng, bao gồm trang kết quả. Không chỉ tính một API call. Tạo fixture/client, chờ lịch, kiểm tra SQL cuối lượt nằm ngoài latency.
- Dữ liệu cố định: 50 sản phẩm tổng hợp, 5 khách; cùng mua P95-001 giá 95.000, tồn đầu 500. Nếu mọi thao tác thành công: 110 đơn gồm warmup, tồn cuối 390. DB MySQL riêng cổng 13306, không dùng database vận hành.
- Ghi commit/tree SHA, hash plan/nguồn, CPU/RAM máy và Docker, Java, MySQL, isolation, timeout 30 giây, số worker và rate limit. Không đưa key hoặc mật khẩu vào log.
- Chỉ chạy một lượt chốt sau commit. Không retry request và không chọn lại riêng luồng sai. Nếu hạ tầng khiến lượt không hợp lệ, giữ nguyên log và giải trình trước khi quyết định lượt mới; không xóa lượt lỗi.

Phạm vi thời gian: đăng nhập GET /login → POST /login → GET /cart; tìm GET /products?q=P95; chi tiết GET /products/{id}; thêm giỏ POST /cart/add → GET /cart; COD GET /checkout → POST /checkout → GET /orders/{id}.

Cấu hình limiter bằng vận hành không làm môi trường test trở thành production: vẫn là HTTP local, fixture riêng, không TLS/Internet/render/ảnh/JS hoặc dịch vụ ngoài. Không kết luận SLA toàn hệ thống từ phép thử này.

## 4. Quy trình commit trước, đo sau

1. Kiểm tra công cụ và công thức bằng test offline; chưa thu mẫu nghiệm thu.
2. Commit mã test, collector, reporter, bảng đối chiếu và plan. Checkout phải sạch trước chạy; ghi SHA của commit này.
3. Chạy một lần `python3 scripts/run-p95-acceptance.py`. Thư mục kết quả mới ở `.runtime/p95-acceptance-20261204`; script từ chối overwrite và từ chối working tree chưa commit.
4. Đọc bảng Đạt/Không đạt/Không hợp lệ và giữ toàn bộ log. Chép nguyên bộ kết quả vào thư mục bằng chứng, commit kết quả bằng commit tiếp theo; không sửa nguồn của lượt đã đo.

Collector: [run-p95-acceptance.py](../scripts/run-p95-acceptance.py). Test HTTP: [P95AcceptanceIT.java](../src/test/java/vn/sunicoffee/P95AcceptanceIT.java). Công thức và đối chiếu: [report-p95-acceptance.py](../scripts/report-p95-acceptance.py). Phần lập kế hoạch, công cụ và tài liệu có hỗ trợ AI Codex.

## 5. Kết quả thực hiện

Đã commit kế hoạch trước đo tại `e2f376d03b8084a42767a2a1c0985f14e8adbaa6`. Hai lần thu thập đều giữ lại; hiện **chưa có kết quả nghiệm thu hợp lệ** do gián đoạn thời gian, lượt thay thế còn vượt tỷ lệ lỗi. Xem [báo cáo và log](33-ket-qua-ke-hoach-p95-20261204.md). Không áp ngược ngưỡng vào số đo cũ và không tiếp tục chạy lại đến khi được điểm đẹp.

## 6. Cập nhật lượt hợp lệ ngày 05/12/2026

Đã có [lượt thay thế hợp lệ](34-ket-qua-p95-20261205.md), chạy từ commit `98b258bbc0026a1a376f94d561ed6c156066d948` sau xác nhận máy hoạt động liên tục. Cả năm luồng đạt ngưỡng đã chọn và lỗi 0/100 mỗi luồng; giữ limiter 20/phút/IP. Các lượt gián đoạn ngày 04/12 và lỗi khởi động ngày 05/12 tiếp tục được giữ trong hồ sơ, không thay log hoặc áp ngược ngưỡng.
