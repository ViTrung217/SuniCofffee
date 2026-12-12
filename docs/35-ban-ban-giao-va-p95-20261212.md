# Sửa phân trang và kiểm chứng bản bàn giao — 12/12/2026

## 1. Sửa lỗi phân trang

Khi `page * 12 > Integer.MAX_VALUE`, JPA không thể chuyển offset sang kiểu `int`. Trước sửa, `/products?page=2147483647` và API danh mục có thể lỗi HTTP 500. `ProductSearchService` nay từ chối yêu cầu vượt giới hạn bằng HTTP 400 trước khi truy vấn, áp dụng nhất quán cả khi có từ khóa hoặc bộ lọc danh mục.

Giới hạn trang được hỗ trợ là `178956970` (đánh số từ 0, kích thước trang 12). Trang hợp lệ nhưng vượt số trang thực vẫn trả kết quả rỗng; số trang âm tiếp tục được chuẩn hóa về 0. Không thay đổi truy vấn của các trang thông thường.

Kiểm thử hồi quy bao phủ trang đầu/âm/trang rỗng, biên offset lớn nhất hợp lệ, biên vượt giới hạn và `Integer.MAX_VALUE`; kiểm tra trang chủ, danh sách và API với/không có từ khóa, danh mục. Log trước sửa chứng minh 2 ca lỗi do offset; log sau sửa và kiểm thử đầy đủ được lưu riêng trong [bằng chứng phân trang](verification/pagination-20261212/).

Kết quả: `mvn -B -Ddebug=false clean verify` đạt **255/255 ca trên H2**; 6 ca hồi quy phân trang chạy lại trên MySQL 8.4.13 riêng đều đạt. Lượt đầy đủ đầu tiên có một ca cũ mong đợi trang cực lớn có từ khóa trả rỗng; ca đó được cập nhật theo quy tắc 400 thống nhất, đồng thời vẫn kiểm tra trang lớn nhất hợp lệ trả rỗng. Giữ cả log lỗi đầu tiên và lượt đạt, xem [checks.json](verification/pagination-20261212/checks.json). Không tuyên bố đã chạy toàn bộ 255 ca trên MySQL trong đợt này.

## 2. Quyết định trước lượt đo p95

Theo yêu cầu tiếp tục của sinh viên, sửa lỗi và kiểm thử trước, commit mã nguồn cùng tài liệu này, sau đó đo đúng commit đó khi checkout sạch. Commit chứa kết quả được tạo sau lượt đo chỉ bổ sung bằng chứng; không thay đổi mã ứng dụng đã đo.

Giữ nguyên byte [kế hoạch đã chọn ngày 04/12](../evaluation/performance/p95-plan.json), collector, test HTTP và reporter. Không điều chỉnh ngưỡng dựa trên kết quả mới:

| Luồng | p95 tối đa | Số mẫu đo | Tỷ lệ lỗi tối đa |
| --- | --- | --- | --- |
| Đăng nhập | 500 ms | 100 | 1% |
| Tìm sản phẩm | 200 ms | 100 | 1% |
| Chi tiết sản phẩm | 200 ms | 100 | 1% |
| Thêm giỏ | 300 ms | 100 | 1% |
| Đặt COD | 500 ms | 100 | 1% |

Mỗi luồng thêm 10 warmup lưu riêng. p95 nearest-rank tính trên toàn bộ mẫu đo gồm mẫu lỗi, không trung bình theo worker. Không retry request, không chạy lại riêng luồng sai. Login giữ 20/phút/IP, giãn nhịp 3250 ms; bốn luồng mua hàng tối đa 5 worker. Dữ liệu tổng hợp 50 sản phẩm, 5 khách trong MySQL kiểm thử riêng cổng 13306; không dùng database vận hành.

Chạy với `caffeinate -disu python3 scripts/run-p95-acceptance.py .runtime/p95-acceptance-20261212`. Giữ máy mở; kiểm tra log và khoảng thời gian để phát hiện gián đoạn do ngủ máy. Thư mục phải chưa tồn tại; nếu lượt không hợp lệ, giữ nguyên toàn bộ bằng chứng và giải trình trước khi quyết định lượt thay thế.

Kết quả ngày 05/12 giữ nguyên để tham chiếu. Phép đo mới vẫn là HTTP local, không gồm render/ảnh/JS/CSS, Internet hoặc dịch vụ ngoài; không thay thế Lighthouse hay cam kết vận hành production. Các ngưỡng là lựa chọn của sinh viên theo gợi ý đã nhận, không ghi là GVHD đã phê duyệt.

## 3. Kết quả

**Kết quả: cả 5 luồng đạt ngưỡng đã chọn, lỗi 0/100 ở từng luồng.** Đây là kết luận cho điều kiện đo local, không phải xác nhận nghiệm thu của GVHD.

Commit mã được đo: **`c751a0fae82fa7b3893627c2e16734aa8009be07`**. Commit này đã chứa bản sửa phân trang và kế hoạch trước khi thu mẫu. Thời gian Việt Nam: **12/12/2026 23:56:30 → 13/12/2026 00:02:27**, khoảng 357,49 giây. Tên thư mục giữ ngày bắt đầu đợt làm việc. Không lấy số đo 05/12 gắn cho bản mới.

| Luồng | Mẫu đo | Lỗi | p95 thực tế | Ngưỡng | Đối chiếu |
| --- | --- | --- | --- | --- | --- |
| Đăng nhập | 100 | 0/100 (0%) | 128,73 ms | ≤500 ms | Đạt |
| Tìm sản phẩm | 100 | 0/100 (0%) | 17,90 ms | ≤200 ms | Đạt |
| Chi tiết sản phẩm | 100 | 0/100 (0%) | 34,65 ms | ≤200 ms | Đạt |
| Thêm giỏ | 100 | 0/100 (0%) | 24,64 ms | ≤300 ms | Đạt |
| Đặt COD | 100 | 0/100 (0%) | 55,22 ms | ≤500 ms | Đạt |

Đủ **500 mẫu đo + 50 warmup**, không loại mẫu lỗi, không retry hoặc chạy lại riêng luồng. Không có HTTP 429. Hai tệp JSON/JSONL khớp; đã tính lại nearest-rank và đối chiếu 298 hash tệp nguồn không đổi. Kế hoạch giữ nguyên byte so với lượt 05/12. Khoảng bắt đầu các lần login là 3,245–3,255 giây; không có cảnh báo Hikari clock leap/thread starvation; `caffeinate` hoạt động trong suốt tiến trình đo.

Môi trường: Apple M3 Pro, RAM 18 GiB, macOS 26.0.1, Java 25.0.1, Spring Boot 3.5.16, MySQL 8.4.13 (REPEATABLE-READ). Backend đo chạy trên host, MySQL kiểm thử trong Docker cổng 13306. Sau lượt đo có 110 đơn (gồm warmup), tồn từ 500 xuống 390, SALE -110, giỏ rỗng. Không tạo đơn trên database vận hành.

Ứng dụng Docker tại cổng 8080 cũng đã được cập nhật từ JAR qua kiểm thử: readiness UP và 8/8 kiểm tra GET thực tế đạt; trang quá lớn trả 400. Đây là kiểm chứng HTTP chức năng riêng, không phải môi trường dùng đo p95 trên host.

Bằng chứng: [bảng kết quả và cách đo](verification/p95-20261212/accepted/RESULTS.md), [550 bản ghi](verification/p95-20261212/accepted/samples.jsonl), [môi trường](verification/p95-20261212/accepted/environment.json), [máy/Docker](verification/p95-20261212/accepted/host.json), [log Maven](verification/p95-20261212/accepted/maven.txt), [commit/hash nguồn](verification/p95-20261212/accepted/source.json), [kiểm tra tính toàn vẹn và thời gian](verification/p95-20261212/accepted/measurement-review.json), [HTTP ứng dụng local](verification/pagination-20261212/http.json).

Commit bổ sung bộ kết quả này chỉ thay tài liệu/bằng chứng, không sửa mã ứng dụng, kiểm thử, công cụ đo hoặc kế hoạch của `c751a0f`. Khi trích số đo, dùng commit mã chạy này thay vì nhầm với commit lưu báo cáo sau đo. Có thể kiểm tra bằng `git diff c751a0f HEAD -- src scripts pom.xml compose.yaml evaluation/performance`.

Tái lập trên checkout của commit mã chạy, sau khi chuẩn bị MySQL theo hướng dẫn dự án và giữ máy mở:

```bash
caffeinate -disu python3 scripts/run-p95-acceptance.py .runtime/p95-new-run
```

Mỗi lần chạy phải dùng thư mục mới. Không bảo đảm số mili giây giống hệt khi đổi máy hoặc tải nền. Các log lịch sử và lượt kiểm thử lỗi trước sửa vẫn được giữ nguyên.

Mã sửa, kiểm thử và tài liệu có hỗ trợ AI Codex.
