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

Chưa thu mẫu tại thời điểm commit quyết định trước đo. Kết quả, commit chạy, cấu hình máy, tỷ lệ lỗi, log và kiểm tra tính toàn vẹn sẽ được bổ sung sau lượt đo, kể cả khi không đạt.

Mã sửa, kiểm thử và tài liệu có hỗ trợ AI Codex.
