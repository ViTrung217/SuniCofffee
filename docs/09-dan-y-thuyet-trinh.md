# Dàn ý thuyết trình SuniCoffee 1.0.0 — chạy local

Bản nội dung nháp khoảng 10 phút, chưa theo mẫu khoa. Chưa có tệp PPTX. Không điền tên giảng viên, khoa, người thực hiện hoặc số liệu khảo sát khi chưa có thông tin xác nhận. Cập nhật 29/11/2026. Nguồn: [thiết kế](06-thiet-ke-va-nghiep-vu-v03.md), [chatbot](12-chatbot-gemini.md), [tình trạng hiện tại](16-tinh-trang-du-an.md), [chat nhân viên](17-chat-khach-hang.md) và bằng chứng trong `docs/verification`.

## 1. SuniCoffee: bán hàng và quản lý vận chuyển

Nội dung: ứng dụng quản lý bán cà phê và dụng cụ cà phê phượt; phiên bản 1.0.0; 50 sản phẩm minh họa, chatbot có nguồn và kênh chat trực tiếp với admin. Dữ liệu trình diễn mô phỏng, chưa phải khảo sát cửa hàng.

Lời dẫn: “Phần trình diễn tập trung vào đặt hàng, bảo đảm tồn kho và xử lý vận chuyển. Các sản phẩm và giao dịch sử dụng dữ liệu mẫu.”

## 2. Phạm vi và tác nhân

Nội dung: một cửa hàng, một kho; khách hàng và quản trị; đặt COD hoặc chuyển khoản QR SePay, đăng nhập email/Google, đánh giá sau mua, yêu thích và thư viện ảnh; phí cố định có thể cấu hình; vận chuyển được admin cập nhật thủ công.

Lời dẫn: “Khách xem sản phẩm, đặt và theo dõi đơn của mình. Quản trị xử lý đơn, kho, tài khoản và báo cáo. Phiên bản này chưa kết nối hãng vận chuyển thật.”

## 3. Kiến trúc và dữ liệu

Nội dung: Spring Boot MVC + Thymeleaf; Spring Security; service giao dịch; JPA/JDBC; MySQL Docker, H2 dự phòng/kiểm thử; Flyway V1–V13. Sơ đồ nền ở docs/06 và docs/02 cần được đọc cùng các migration hiện tại: chat, thanh toán, tương tác sản phẩm, lịch sử tổng hợp, liên kết Google và mã khôi phục mật khẩu.

Lời dẫn: “Quy tắc nghiệp vụ nằm ở service. Các thay đổi liên quan đơn và tồn kho cùng nằm trong giao dịch; migration cập nhật cấu trúc và giữ dữ liệu cũ.”

## 4. Hai khách tranh sản phẩm cuối

Nội dung: giỏ chưa giữ hàng; khóa và đọc lại tồn khi checkout; chỉ một đơn thành công; thiếu hàng rollback toàn bộ và giữ giỏ. Chèn sơ đồ tuần tự đã có trong docs/06.

Lời dẫn: “Thứ tự lấy khóa cơ sở dữ liệu quyết định giao dịch xử lý trước. Đơn thứ hai phải đọc tồn mới sau khi giao dịch đầu kết thúc, không dùng số tồn cũ đã hiển thị.”

## 5. Giao hàng thất bại và nhận hoàn

Nội dung: chờ → xác nhận → đang giao → hoàn thành; thất bại → giao lại hoặc chuyển hoàn → nhận hoàn. Chỉ cộng lại số còn bán được khi cửa hàng nhận kiện.

Lời dẫn: “Giao thất bại không có nghĩa hàng đã về kho. Ví dụ gửi hai túi, nhận về chỉ một túi còn bán được thì chỉ cộng lại một túi, còn lại ghi kết quả kiểm tra.”

## 6. COD, QR SePay, nhật ký và doanh thu

Nội dung: tổng thanh toán gồm phí; nhận tiền COD tách khỏi giao thành công; nhật ký người/thời điểm/lý do; doanh thu tiền hàng không gồm phí; top theo product_id dù đổi tên/SKU.

Lời dẫn: “Đơn hoàn thành có thể chưa được hãng trả tiền COD. Báo cáo doanh thu và việc nhận tiền vì vậy được diễn giải riêng, chưa phải báo cáo lợi nhuận.”

QR SePay: tạo mã riêng cho đơn, đối chiếu tài khoản nhận, nội dung và tổng tiền; chống ghi nhận lặp. Trang thanh toán chủ động kiểm tra qua server, chưa dùng webhook hoặc đối soát nền. Chuyển thiếu/thừa hoặc cần hoàn tiền chưa có luồng quản trị kết thúc xử lý.

## 7. Chatbot AI và chat nhân viên

Nội dung: 55 mục tri thức/14 nguồn; 30 câu đánh giá khóa trước khi code. Chatbot tư vấn theo ngữ cảnh, đọc giá/tồn và chỉ tra đơn của tài khoản đã xác thực. Google Search có mã nhưng chưa nghiệm thu đầu-cuối do quota/lỗi dịch vụ. Chat nhân viên độc lập Gemini, lưu lịch sử DB và tự cập nhật khi cửa sổ hiển thị.

Trình diễn một hội thoại nhiều lượt, mở nguồn dẫn; sau đó dùng hai phiên khách/admin để gửi nhận tin, xem số chưa đọc và đóng/mở hội thoại. Không đưa API key hoặc thông tin khách thật lên màn hình.

## 8. Kiểm thử và phục hồi

Nội dung: đợt 29/11 có [178 kiểm thử ở mỗi lượt H2/MySQL đạt](26-cap-nhat-tien-do-20261129.md), 50 trang sản phẩm và 50 ảnh trả HTTP 200. Migration đổi SKU giữ nguyên ID và dữ liệu nghiệp vụ; đối chiếu 19 bảng và 11 bộ đếm ID đạt. SMTP và các dịch vụ bên ngoài được giả lập trong kiểm thử; vẫn cần nghiệm thu dịch vụ thật và giao diện trên thiết bị.

Bằng chứng [nghiệm thu trước đây](14-nghiem-thu-1.0.0.md) gồm 99 ca H2/MySQL, backup/restore và điểm AI sơ bộ 177/180 do Codex hỗ trợ chấm. Các số cũ gắn với phiên bản được ghi trong bằng chứng, không dùng làm điểm chất lượng của mã mới. Cần chấm AI độc lập và diễn tập khôi phục trước buổi bảo vệ.

## 9. Demo và giới hạn

Nội dung: đặt → bàn giao → thất bại → nhận hoàn; kiểm tra tồn/nhật ký; COD/QR SePay và báo cáo; Google login, đánh giá/yêu thích, chatbot và chat admin. Chạy theo [hướng dẫn bàn giao](13-phat-hanh-va-ban-giao.md). Chỉ chạy local theo phạm vi đã chốt.

Đã có QR SePay và luồng khôi phục mật khẩu qua email; cần cấu hình SMTP và nghiệm thu email thật. Chưa có API vận chuyển, đối soát SePay nền và quy trình kết thúc hoàn tiền. Cần kiểm tra giao diện trên thiết bị và hoàn thiện báo cáo/slide theo mẫu khoa. Không trình bày dữ liệu mẫu thành doanh thu hay khảo sát thật.

## Câu hỏi dự kiến

- Vì sao không giữ tồn ngay khi thêm giỏ? Giỏ bỏ quên không nên giữ hàng vô thời hạn; tồn được kiểm tra lại khi đặt.
- Vì sao không hoàn tồn khi giao thất bại? Hàng còn nằm ngoài cửa hàng; chỉ nhận hoàn khi kiểm đếm thực tế.
- Vì sao cần token checkout ngoài CSRF? CSRF bảo vệ nguồn yêu cầu; token checkout chống tạo trùng do gửi lại.
- Vì sao dữ liệu đơn không lấy tên/giá sản phẩm hiện tại? Để lịch sử mua không thay đổi khi quản trị sửa sản phẩm.
- Vì sao không tự hủy đơn quá 48 giờ? Đây là bộ lọc nhắc xử lý đã chốt cho COD, admin cần liên hệ trước khi quyết định.
