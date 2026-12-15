# Tích hợp thật — cập nhật 15/12/2026

Đọc [báo cáo tổng hợp](../../36-nghiem-thu-trinh-duyet-lighthouse-20261214.md), mục 9.

- `google-oauth.json`: luồng Google thật đã hoàn tất, 6 bước quan sát UI.
- `google-ui-excerpts.txt`: trích đoạn UI đã loại thông tin cá nhân và query chứa token.
- `smtp-latest-status.json`: lỗi 535 của lượt thử trước; ngày 15 không thử lại khi file chưa thay đổi.
- `sepay-prepared.json`: bản chuẩn bị đơn cũ 1.000 VND, đã được thay thế.
- `sepay-2000-prepared.json`: trạng thái chuẩn bị SUNI-2 trước chuyển tiền; SUNI-1 đã hủy.
- `sepay-paid.json`: SUNI-2 đã nhận đủ 2.000 VND qua SePay live; kiểm tra lại không tăng trùng.
- `sepay-ui-excerpts.txt`: trích đoạn trang Thanh toán thành công trên Safari.

Đã có luồng thật Google OAuth và một giao dịch SePay; SMTP chưa hoàn tất. Không có bí mật hoặc thông tin tài khoản ngân hàng trong thư mục này.
