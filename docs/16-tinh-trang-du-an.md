# Tình trạng SuniCoffee — 29/11/2026

Phạm vi: ứng dụng bán cà phê và dụng cụ pha chế, chạy local để bàn giao và bảo vệ đồ án. [Báo cáo cập nhật](26-cap-nhat-tien-do-20261129.md) ghi phần thực hiện ngày 29/11, mốc Git và bằng chứng kiểm chứng.

## Chức năng và giới hạn

| Nhóm | Đã có | Giới hạn còn lại |
| --- | --- | --- |
| Tài khoản | Đăng ký, đăng nhập mật khẩu/Google, hồ sơ, đổi/khôi phục mật khẩu, quản lý quyền và khóa tài khoản | Google OAuth và SMTP cần cấu hình, nghiệm thu dịch vụ thật |
| Sản phẩm | 50 sản phẩm, 4 nhóm, SKU đã bỏ tiền tố cũ; tìm kiếm, lọc, quản trị và thư viện ảnh | Danh mục do dự án biên soạn; chưa có biến thể hoặc nhập hàng loạt qua giao diện |
| Giỏ và đơn | Giỏ riêng, checkout chống trùng, chụp giá/phí vào đơn, kiểm tra và khóa tồn | Giỏ chưa giữ hàng; chưa gửi thông báo đơn qua email/SMS |
| Kho và vận chuyển | Nhật ký nhập/xuất, trừ/hoàn tồn, trạng thái giao hàng và nhận hoàn | Một kho; vận chuyển được cập nhật thủ công, chưa có API hãng |
| Thanh toán | COD, đối soát; QR SePay và chống ghi tiền trùng | Chưa nghiệm thu SePay thật; chưa có webhook, đối soát nền hoặc luồng hoàn tiền hoàn chỉnh |
| Báo cáo | Doanh thu tiền hàng theo ngày hoàn thành và bộ lọc đơn | Chưa tính giá vốn/lợi nhuận; doanh thu khác với tiền COD đã nhận |
| Tương tác | Yêu thích, đánh giá sau mua, chat khách–admin và lưu lịch sử DB | Chat chưa hỗ trợ tệp, phân công hoặc thông báo đẩy |
| Chatbot | 55 mục/14 nguồn, ngữ cảnh hội thoại, giá/tồn hiện hành, chỉ tra đơn thuộc tài khoản | Phụ thuộc quota Gemini/Search; chưa chạy lại đánh giá chất lượng sau đợt 13/10 |
| Vận hành | MySQL Docker, Flyway V1–V13, health/readiness, sao lưu và khôi phục thử | Phạm vi local; H2 cũ là bản dự phòng trước chuyển |

## Kiểm chứng gần nhất

- Ngày 29/11: **178 kiểm thử đạt ở mỗi lượt cấu hình H2/MySQL**, không lỗi hoặc bỏ qua. Các lớp nâng cấp chỉ định H2 vẫn chạy H2 trong cả hai lượt.
- Migration V13 đã thử trên bản sao và áp dụng MySQL vận hành: 50 SKU sản phẩm, 75 SKU chi tiết đơn; đối chiếu 19 bảng và 11 bộ đếm ID đạt.
- HTTP: readiness UP, 50 trang sản phẩm và 50 ảnh trả 200, tìm kiếm SKU mới đúng.
- Bộ 30 câu chatbot v1 giữ nguyên khóa; điểm **177/180 thuộc đợt 13/10**, có AI hỗ trợ chấm, chưa phải đánh giá độc lập hoặc điểm của phiên bản hiện tại.
- [Bằng chứng 29/11](verification/progress-20261129/), [kết quả chatbot](../evaluation/results/2026-10-13-release-1.0.0-final/summary.json).

## Việc còn lại trước bảo vệ

1. Nộp báo cáo theo mẫu và kênh giảng viên yêu cầu; ghi đúng phần có AI hỗ trợ.
2. Diễn tập luồng mua hàng, giao nhận, kho, đối soát và khôi phục trên máy bảo vệ.
3. Rà giao diện desktop/mobile; nghiệm thu Google, SMTP và SePay bằng cấu hình thật nếu thuộc yêu cầu bàn giao.
4. Khi có quota, chạy lại 90 lượt chatbot và nhờ người đánh giá độc lập rà kết quả.

Các ghi chép kiểm tra trung gian đã chuyển sang [lịch sử Git](https://github.com/ViTrung217/SuniCofffee/blob/8edef4adf27b817297780141479ff2df4490e99a/docs/16-tinh-trang-du-an.md). Xem [hướng dẫn vận hành](13-phat-hanh-va-ban-giao.md), [MySQL Docker](23-mysql-docker.md) và [báo cáo tổng kết 28/10](24-bao-cao-tong-ket-du-an.md) khi cần chi tiết.
