# Bằng chứng ngày 14/12/2026

Đọc [báo cáo tổng hợp](../../36-nghiem-thu-trinh-duyet-lighthouse-20261214.md) trước. Không cần mở lần lượt tất cả tệp.

- `plan.json`: kế hoạch được ghi trước lượt Lighthouse.
- `environment.json`: máy, phiên bản, dữ liệu giả, mã nguồn và dấu vết JAR.
- `browser/results.json`: 54 kiểm tra đã chạy trên Chrome/Firefox; `runner-status.json` ghi WebKit khởi động lỗi và Safari chưa chạy.
- `browser/*.png`: ảnh dữ liệu giả để đối chiếu, không phải ảnh của khách thật.
- `lighthouse/summary.json`: trung vị, min–max và kết quả cả 12 lượt.
- `lighthouse/*.report.html`: mở bằng trình duyệt để xem báo cáo dễ đọc.
- `lighthouse/*.report.json`: kết quả gốc cho máy xử lý; `*.stderr.txt` là log CLI của mỗi lượt.
- `sepay-connectivity.json`: kết nối API live chỉ đọc thành công, chưa nghiệm thu thanh toán.
- `google-readiness.json`: redirect Google đúng, chưa hoàn tất đăng nhập.
- `SHA256SUMS.txt`: dấu vết các tệp bằng chứng; không chứng minh nội dung tự nó đúng.

Không có bằng chứng SMTP thật trong thư mục này. Cấu hình bí mật giữ ở `.runtime` bị Git ignore. Bằng chứng kết nối không được tính là nghiệm thu cả luồng tích hợp.
