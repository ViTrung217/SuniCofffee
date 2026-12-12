# Bằng chứng kiểm chứng

Thư mục hiện tại giữ các mốc dùng cho bàn giao:

- [Cập nhật 29/11/2026](progress-20261129/): kiểm thử H2/MySQL, đổi SKU, bảo toàn dữ liệu, HTTP và repository canonical; xem [báo cáo tiến độ](../26-cap-nhat-tien-do-20261129.md).
- [Chuyển MySQL 28/10/2026](mysql-migration-20261028/): kết quả tổng hợp, nhập chính thức, khôi phục backup, khởi động lại và kiểm thử; xem [báo cáo tổng kết](../24-bao-cao-tong-ket-du-an.md).
- [Bộ 30 câu chatbot](../../evaluation/chatbot/v1/QUESTIONS.md) và [các lần đánh giá đã lưu](../../evaluation/results/): giữ cả lần đầu và lần cuối, gồm phản hồi, cấu hình, phiếu chấm và điểm tổng hợp.

Các kiểm tra trung gian về giao diện, hội thoại, thanh toán, chat nhân viên và bản phát hành cũ được tra tại [commit trước khi dọn](https://github.com/ViTrung217/SuniCofffee/tree/8edef4adf27b817297780141479ff2df4490e99a/docs/verification). Những liên kết trong tài liệu lịch sử đã trỏ đến đúng commit đó. Khi kiểm chứng lại, tạo thư mục theo ngày; không ghi đè số liệu của mốc cũ.

- [Bổ sung bảo vệ 03/12/2026](defense-20261203/RESULTS.md): hai khách tranh sản phẩm cuối trên MySQL/HTTP, p95 năm luồng và [giải trình tag](../30-bang-chung-bao-ve-20261203.md).

- [p95 hợp lệ 05/12/2026](../34-ket-qua-p95-20261205.md): nguồn đã commit, limiter 20/phút/IP, 100 mẫu/luồng, 0% lỗi; kèm các lượt bị loại và kiểm tra tính ổn định của đồng hồ.

- [Bản sửa phân trang và lượt p95 mới 12–13/12/2026](../35-ban-ban-giao-va-p95-20261212.md): mã chạy `c751a0f`, 255 kiểm thử H2 và 6 ca phân trang MySQL; 5 luồng × 100 mẫu p95 đạt ngưỡng, lỗi 0%, kế hoạch/công cụ giữ nguyên. Log mới nằm trong [p95-20261212/accepted](p95-20261212/accepted/); log và HTTP chứng minh sửa lỗi nằm trong [pagination-20261212](pagination-20261212/).
