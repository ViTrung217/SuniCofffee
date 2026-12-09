# SuniCoffee 1.0.0

**Repository canonical:** https://github.com/ViTrung217/SuniCofffee (nhánh `main`). URL clone: `https://github.com/ViTrung217/SuniCofffee.git`. Dùng đúng cách viết này trong báo cáo và liên kết bàn giao; tên cũ `SunniCofffee` hiện chuyển hướng về cùng repository.

**Cập nhật 29/11/2026, hạn báo cáo 05/12/2026:** [Báo cáo cập nhật tiến độ](docs/26-cap-nhat-tien-do-20261129.md). SKU đã bỏ chuỗi `DEMO`, ví dụ `DEMO-CF-001` → `CF-001`; Flyway V13 chuyển cả sản phẩm và mã chụp trong chi tiết đơn hàng, giữ nguyên ID số, giá, tồn kho và liên kết dữ liệu.

Ứng dụng bán cà phê và dụng cụ pha chế, bản chạy local để bàn giao và bảo vệ đồ án. Bao gồm cửa hàng, quản trị, kho, vận chuyển COD và chatbot DeepSeek qua VSLLM, có dữ liệu nội bộ và nguồn tham chiếu, cửa sổ chat ở góc dưới bên phải.

**Dữ liệu đã được chủ dự án chốt triển khai ngày 28/10/2026.** Các thay đổi giao diện giữ nguyên danh mục, giá, tồn kho và lịch sử hiện có; profile MySQL không tự nạp thêm hoạt động mẫu. Xem [đánh giá cuối cùng](docs/21-danh-gia-cuoi-cung-20261028.md) và [tình trạng dự án](docs/16-tinh-trang-du-an.md).

## Chạy bản bàn giao

**Đã chuyển toàn bộ dữ liệu sang MySQL Docker.** Xem [hướng dẫn chạy và kết nối MySQL Workbench](docs/23-mysql-docker.md). Mở Docker Desktop trước khi chạy; MySQL dùng cổng 3307, ứng dụng dùng 8080.

Yêu cầu Java 21–25, Maven 3.6.3 trở lên. Dùng Spring Boot 3.5.16, Thymeleaf, Spring Security, JPA, Flyway. Nếu ứng dụng đang chạy ở 8080, dừng phiên cũ trước khi khởi động bản mới.

```bash
python3 scripts/setup-mysql.py
python3 scripts/verify-chatbot-baseline.py
mvn -B verify
bash scripts/run-local.sh
```

Truy cập [http://localhost:8080](http://localhost:8080). Khi phát triển có thể chạy `mvn spring-boot:run`. Profile mặc định là **mysql**, đọc kết nối riêng từ `.runtime/mysql.properties`, không tự nạp sản phẩm hoặc tạo tài khoản demo. Database nằm trong Docker volume `sunicoffee_mysql_data`; H2 trước chuyển được giữ làm bản dự phòng. Chatbot đọc biến môi trường `VSLLM_API_KEY`; cấu hình mẫu ở `.env.example`. Xem [cách chạy DeepSeek qua VSLLM](docs/12-chatbot-gemini.md).

Bản triển khai dùng dữ liệu đã chốt: chuyển database và thư mục ảnh theo hướng dẫn sao lưu; không dùng profile `demo` để thay thế dữ liệu đang vận hành. Máy mới cần tạo quản trị riêng bằng `ADMIN_EMAIL` và `ADMIN_PASSWORD` rồi thêm danh mục/sản phẩm. Xem cách nhập mật khẩu kín, cấu hình MySQL cục bộ và bàn giao trong [hướng dẫn phát hành](docs/13-phat-hanh-va-ban-giao.md). Profile `demo` chỉ dùng khi chủ động dựng dữ liệu minh họa; không phải chế độ mặc định.

## Chức năng

[Bảng đã làm / còn thiếu](docs/16-tinh-trang-du-an.md). Danh mục triển khai hiện có 50 sản phẩm với mô tả chi tiết; xem [nguồn dữ liệu và cách nạp bổ sung](data/README-products.md).

| Nhóm | Nội dung |
| --- | --- |
| Khách hàng | Đăng ký/đăng nhập Google hoặc mật khẩu, yêu thích, đánh giá, hồ sơ, đổi/khôi phục mật khẩu qua email (cần SMTP), tìm/lọc sản phẩm, giỏ riêng, đặt COD/QR SePay, xem và hủy đơn còn chờ xác nhận |
| Quản trị | Đăng nhập vào thẳng Phân tích (`/admin/revenue`), sidebar quản lý riêng trên máy tính/điện thoại; có hồ sơ và đổi mật khẩu, không dùng giỏ hàng/đặt hàng/chatbot của khách |
| Sản phẩm | Danh mục, thêm/sửa/ngừng bán, thư viện tối đa 6 ảnh JPG/PNG, mỗi ảnh tối đa 5 MB, kiểm tra nội dung ảnh |
| Tài khoản | Phân quyền, khóa/mở, vô hiệu hóa phiên khi đổi quyền/mật khẩu; giữ ít nhất một admin hoạt động |
| Kho | Nhật ký tồn đầu/nhập/xuất, trừ khi đặt, hoàn khi hủy/nhận hàng hoàn; giao dịch và khóa tồn |
| Đơn hàng | Trạng thái hợp lệ, hãng/mã vận đơn, giao thất bại/giao lại/hoàn, phí giao chụp vào đơn, chống đặt trùng |
| COD và báo cáo | Đối soát riêng với giao thành công, doanh thu tiền hàng theo ngày hoàn thành tại Việt Nam, bộ lọc đơn |
| Chat nhân viên | Khách đăng nhập trao đổi trực tiếp với admin; hộp thư, số chưa đọc, đóng/mở lại và lịch sử lưu DB |
| Chatbot | DeepSeek qua VSLLM (`deepseek-v4.1-flash-官方`), 55 mục tri thức có nguồn và kiến thức cà phê chung, ngữ cảnh hội thoại, giá/tồn hiện hành; không tra web, chỉ tra cứu đơn thuộc tài khoản đã xác thực |
| Vận hành | MySQL Docker, H2 dự phòng/kiểm thử, Flyway, health/readiness, graceful shutdown, backup/restore kiểm tra |

Vai trò quản trị lấy từ tài khoản trong database, không suy ra từ tên email. Cả đăng nhập mật khẩu và Google đều dùng cùng quy tắc: admin luôn vào Phân tích (bỏ qua trang đã lưu trước đăng nhập); khách tiếp tục trang đang cần truy cập. Với phiên admin, URL mua hàng chuyển về Phân tích, yêu cầu ghi dữ liệu mua hàng trả HTTP 403. Muốn kiểm tra trải nghiệm khách, đăng xuất và dùng tài khoản khách riêng.

QR SePay đã có mã tích hợp, cần cấu hình tài khoản và kiểm chứng với dịch vụ thật; xem [hướng dẫn SePay](docs/18-thanh-toan-sepay.md). Khôi phục mật khẩu qua email đã có luồng xử lý; cần cấu hình SMTP theo [hướng dẫn](docs/20-khoi-phuc-mat-khau.md). API hãng vận chuyển, khuyến mại, đa chi nhánh và giá vốn/lợi nhuận nằm ngoài phạm vi đồ án đã chốt. Không mô tả các mục này là chức năng đã triển khai.

## Kiểm thử và đánh giá

**p95 ngày 05/12/2026:** [bảng kết quả hợp lệ](docs/34-ket-qua-p95-20261205.md), 100 mẫu/luồng, 0% lỗi, giữ rate limit 20/phút/IP; cả năm luồng đạt ngưỡng sinh viên đã chọn trước đo. Phạm vi local và các lượt không hợp lệ trước đó được công bố trong báo cáo.

[Bảng đối chiếu đề cương và tiêu chí p95 trước lượt chốt](docs/32-doi-chieu-de-cuong-va-p95.md): ngưỡng sinh viên lựa chọn, limiter đăng nhập 20/phút/IP; không áp ngược vào kết quả tham chiếu 03/12.

**Bàn giao tái lập 04/12/2026:** xem [hướng dẫn lấy đúng commit và chạy lại](docs/31-tai-lap-ban-ban-giao-20261204.md). Có mã kiểm thử, dữ liệu tổng hợp, log gốc và lệnh tái lập; không cần bí mật của sinh viên cho kiểm thử offline/MySQL.


```bash
mvn -B verify
curl --fail http://127.0.0.1:8080/actuator/health/readiness
```

Kiểm thử mặc định dùng H2 bộ nhớ riêng. CI chạy lại với MySQL riêng. Không trỏ kiểm thử vào dữ liệu cần giữ: kiểm thử làm trống bảng nghiệp vụ. Bằng chứng gần nhất và các mốc cần giữ được tổng hợp tại [docs/verification](docs/verification/README.md).

**Bộ v5 — thu thập 02/12, hoàn thiện 03/12/2026:** [bảng 30 câu](evaluation/results/2026-12-02-v5/BANG-DANH-GIA.md), [log](evaluation/results/2026-12-02-v5/responses.json), [phạm vi và giới hạn](evaluation/results/2026-12-02-v5/RUN-NOTES.md). **26/30 đúng (86,7%)**, chưa đạt 90%; 22/22 câu cục bộ đúng, 4/8 câu gọi DeepSeek đúng và 4 timeout. V5 có câu hỏi mới, hội thoại hai lượt và biến thể dữ liệu; không so điểm trực tiếp với v4 như cùng độ khó. Chấm có hỗ trợ AI, chưa có người chấm độc lập.

**Lượt v4 mới nhất — tài liệu có nguồn (02/12/2026):** [bảng 30 câu](evaluation/results/2026-12-02-v4-reference-backed/BANG-DANH-GIA.md), [log](evaluation/results/2026-12-02-v4-reference-backed/responses.json), [so sánh ba lượt](evaluation/results/2026-12-02-v4-reference-backed/SO-SANH-V4.md). **30/30 đúng trên bộ đã biết, 0 lượt gọi model**: backend và kho kiến thức có nguồn xử lý toàn bộ bộ câu. Đây không phải điểm riêng DeepSeek hoặc bảo đảm 90% câu bất kỳ. Kiểm thử H2/MySQL 239 ca mỗi lượt đạt. Smoke hai câu mở trên Docker: một ANSWER, một timeout; [bằng chứng](docs/verification/chatbot-quality-20261202/http.json).

**Lượt chạy lại v4 sau tối ưu (02/12/2026):** [bảng 30 câu mới](evaluation/results/2026-12-02-v4-rerun-optimized/BANG-DANH-GIA.md), [log mới](evaluation/results/2026-12-02-v4-rerun-optimized/responses.json), [so sánh hai lượt](evaluation/results/2026-12-02-v4-rerun-optimized/SO-SANH-HAI-LUOT-V4.md). **20/30 đúng**, 8 timeout; còn lỗi hiểu phủ định Q06 và thiếu context Q16. Trung bình 5,257 giây, nhưng điểm giảm so với 22/30 cũ; không coi đây là cải thiện chất lượng. Giữ nguyên toàn bộ lượt trước.

**Đánh giá DeepSeek v4 ngày 02/12/2026:** [bảng 30 câu](evaluation/results/2026-12-02-v4/BANG-DANH-GIA.md), [Excel](outputs/chatbot-v4-20261202/bang-danh-gia-chatbot-v4.xlsx), [log thô](evaluation/results/2026-12-02-v4/responses.json), [so sánh v3/v4](evaluation/results/2026-12-02-v4/SO-SANH-V3-V4.md). Giữ đúng câu hỏi và fixture v3; kết quả **22/30 đúng**, có nguồn 12/30, 5 timeout và 1 lỗi kiểm tra đầu ra. Trên 26 câu cùng rubric, cả hai bản đạt **21/26**; bốn câu còn lại thay điều kiện nguồn vì v4 không tra web. Chấm sơ bộ bởi AI Codex, không phải nghiệm thu độ ổn định; lượt đo ghi nhận hai lỗi xử lý ý định Q04/Q14. Hai lỗi đã được sửa trong [bản tối ưu sau v4](docs/12-chatbot-gemini.md#tối-ưu-sau-lượt-đánh-giá-v4--02122026); điểm/log v4 giữ nguyên. [Quy trình và giới hạn](evaluation/chatbot/v4/PROTOCOL.md).

**Kết quả lịch sử, không phải đánh giá DeepSeek hiện tại.** Bản v3 cho hạn **06/12/2026**: [bảng 30 câu v3](evaluation/results/2026-11-30-v3/BANG-DANH-GIA.md), [Excel v3](outputs/chatbot-v3-20261130/bang-danh-gia-chatbot-v3.xlsx), [log thô v3](evaluation/results/2026-11-30-v3/responses.json). Gemini 3.5 Flash-Lite + Tavily bằng API key; mỗi câu một lượt. Kết quả **23/30 đúng**, 15 câu có nguồn; faithful Có 26, Không 0, Không áp dụng 4. Có 4 câu lỗi Gemini, 1 câu không tìm đủ nguồn và 2 câu thiếu ý. Bốn lượt Tavily đều trả kết quả nhưng nhóm bắt buộc tra web chỉ **2/4 đúng**. Dữ liệu sản phẩm/đơn là fixture; chấm bởi AI Codex, chưa có chấm độc lập. Xem [hướng dẫn demo](docs/27-demo-chatbot-v3.md).

Bộ [v2 ngày 30/11/2026](evaluation/results/2026-11-30-v2/BANG-DANH-GIA.md) giữ nguyên để đối chiếu: **22/30 đúng**, 5 lỗi nhà cung cấp, tắt tìm kiếm web. [Excel v2](outputs/chatbot-v2-20261130/bang-danh-gia-chatbot-v2.xlsx), [log v2](evaluation/results/2026-11-30-v2/responses.json). Không so trực tiếp tỷ lệ v2/v3 vì bốn câu đã thay đổi.

Bộ [30 câu v1](evaluation/chatbot/v1/QUESTIONS.md) được khóa trước khi code chatbot, gồm 8 tư vấn sản phẩm, 8 pha chế, 9 đơn hàng/xác thực và 5 ngoài phạm vi. V1 và kết quả cũ giữ nguyên; không so trực tiếp tỷ lệ với v2 vì câu hỏi và số lượt khác nhau. Các runner cũ được lưu tại `evaluation/legacy`, ngoài Maven; kiểm tra khóa bằng `python3 scripts/verify-chatbot-history.py`. Muốn tái hiện dùng checkout tag lịch sử riêng; xem [hướng dẫn chạy/chấm](docs/13-phat-hanh-va-ban-giao.md#đánh-giá-chatbot-có-thể-chạy-lại).

## Tài liệu bàn giao

- [Bảng và log 30 câu chatbot v3 — hạn 06/12/2026](evaluation/results/2026-11-30-v3/BANG-DANH-GIA.md)
- [Báo cáo cập nhật tiến độ — 29/11/2026, hạn 05/12](docs/26-cap-nhat-tien-do-20261129.md)
- [Báo cáo tổng kết dự án — 28/10/2026](docs/24-bao-cao-tong-ket-du-an.md)
- [Phát hành local, khởi động và tài khoản mới](docs/13-phat-hanh-va-ban-giao.md)
- [MySQL Docker, dữ liệu đã chuyển và MySQL Workbench](docs/23-mysql-docker.md)
- [Mở rộng danh mục lên 50 sản phẩm và ảnh mới](docs/22-danh-muc-50-san-pham.md)
- [Đánh giá cuối cùng và nâng cấp giao diện — 28/10/2026](docs/21-danh-gia-cuoi-cung-20261028.md)
- [Kết quả nghiệm thu và phần còn thiếu](docs/14-nghiem-thu-1.0.0.md)
- [Thanh toán QR SePay, cấu hình local và hạn mức Free](docs/18-thanh-toan-sepay.md)
- [Chat trực tiếp khách hàng – admin](docs/17-chat-khach-hang.md)
- [Đăng nhập Google và cấu hình localhost](docs/17-dang-nhap-google.md)
- [Chatbot DeepSeek/VSLLM và cấu hình khóa](docs/12-chatbot-gemini.md)
- [Mẫu thu thập danh mục thật và công cụ kiểm tra](data/catalog/README.md)
- [Thiết kế và nghiệp vụ](docs/06-thiet-ke-va-nghiep-vu-v03.md), [vận hành/sao lưu](docs/13-phat-hanh-va-ban-giao.md)
- [Kho tri thức 55 mục](docs/ai/kho-tri-thuc-v1.md), [quy trình đánh giá đã khóa](evaluation/chatbot/v1/PROTOCOL.md)
- [Đề cương thuyết trình](docs/09-dan-y-thuyet-trinh.md)

Tài liệu 13 hướng dẫn vận hành; tài liệu 16 tóm tắt hiện trạng; báo cáo 24 tổng kết mốc 28/10 và báo cáo 26 ghi cập nhật 29/11. Các kết quả kiểm tra trung gian được tra qua lịch sử Git để thư mục hiện tại gọn hơn. Bộ 30 câu, kho tri thức, kết quả chấm chatbot và nguồn thiết kế 06 được giữ nguyên. Hồ sơ tạo ảnh được gộp tại [data/image-manifest.json](data/image-manifest.json).
