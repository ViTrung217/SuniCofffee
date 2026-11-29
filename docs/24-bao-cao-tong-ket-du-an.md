# BÁO CÁO TỔNG KẾT DỰ ÁN SUNICOFFEE

**Đề tài:** Xây dựng website kinh doanh cà phê và dụng cụ pha chế phục vụ nhu cầu cà phê phượt.  
**Phiên bản phần mềm:** 1.0.0.  
**Ngày tổng kết:** 28/10/2026.  
**Phạm vi bàn giao:** Chạy trên máy cá nhân để trình diễn, bàn giao và bảo vệ đồ án.  
**Mã nguồn đã bàn giao:** [GitHub SuniCoffee, commit `74c27bb`](https://github.com/ViTrung217/SuniCofffee/commit/74c27bb1a102e18d635c2612adf7b500454bce29).

Báo cáo tổng hợp hiện trạng sau khi hoàn thiện giao diện, mở rộng danh mục lên 50 sản phẩm, chuyển dữ liệu chính sang MySQL Docker và dọn dẹp repository. Các số liệu dữ liệu nghiệp vụ là ảnh chụp tại thời điểm nghiệm thu chuyển database; không phải số liệu khách hàng hoặc doanh thu kinh doanh thực tế. Nội dung được đối chiếu với mã nguồn, tài liệu vận hành và bằng chứng kiểm thử của dự án.

## 1. Tổng quan và mục tiêu

SuniCoffee là ứng dụng web hỗ trợ giới thiệu, bán cà phê và dụng cụ pha chế, đồng thời quản lý đơn hàng, tồn kho và quá trình giao nhận. Hệ thống kết hợp cửa hàng trực tuyến, trang quản trị, trợ lý AI có nguồn tham chiếu và kênh trao đổi trực tiếp giữa khách hàng với quản trị viên.

Các mục tiêu chính của dự án gồm:

1. Xây dựng danh mục sản phẩm có thông tin, hình ảnh, giá và tình trạng tồn kho rõ ràng; hỗ trợ tìm kiếm và đặt hàng.
2. Quản lý thống nhất tài khoản, đơn hàng, kho, vận chuyển, thanh toán và báo cáo doanh thu trong phạm vi một cửa hàng, một kho.
3. Giữ tính nhất quán khi đặt hàng đồng thời, hủy đơn hoặc nhận hàng hoàn; lưu lịch sử để truy xuất các thay đổi.
4. Bổ sung chatbot tư vấn và tra cứu có giới hạn quyền, cùng kênh chat nhân viên độc lập với dịch vụ AI.
5. Hoàn thiện giao diện, chuẩn bị dữ liệu trình diễn và quy trình chạy, kiểm thử, sao lưu, phục hồi để bàn giao.

## 2. Phạm vi và đối tượng sử dụng

| Đối tượng | Khả năng sử dụng |
|---|---|
| Người chưa đăng nhập | Xem và tìm sản phẩm, xem chi tiết, dùng các chức năng tư vấn công khai của chatbot, đăng ký và đăng nhập |
| Khách hàng `CUSTOMER` | Quản lý hồ sơ, giỏ hàng, đặt và theo dõi đơn của mình, yêu thích, đánh giá theo điều kiện mua hàng, trao đổi với quản trị |
| Quản trị viên `ADMIN` | Quản lý danh mục, sản phẩm, tài khoản, tồn kho, đơn hàng, vận chuyển, đối soát COD, báo cáo và hộp thư khách hàng |

Phạm vi hiện tại là một ứng dụng chạy trên máy cá nhân, có một tiến trình phục vụ web. Việc giao hàng được quản trị cập nhật thủ công; phí giao hàng là giá trị cố định có thể cấu hình và được lưu cùng đơn. Đa chi nhánh, đa kho, giá vốn, lợi nhuận, voucher và tích điểm chưa thuộc chức năng đã triển khai.

## 3. Công nghệ và kiến trúc hệ thống

### 3.1. Công nghệ sử dụng

| Thành phần | Công nghệ và vai trò |
|---|---|
| Ngôn ngữ và nền tảng | Java 21; Spring Boot 3.5.16; Maven |
| Xử lý web | Spring MVC, Thymeleaf; kết xuất HTML phía máy chủ |
| Giao diện | HTML, CSS, JavaScript; hiệu ứng CSS và Web Animations API |
| Xác thực và phân quyền | Spring Security, BCrypt, OAuth2/OpenID Connect cho Google |
| Truy cập dữ liệu | Spring Data JPA kết hợp JDBC; giao dịch và khóa dữ liệu cho nghiệp vụ cần nhất quán |
| Cơ sở dữ liệu chính | MySQL 8.4.13 chạy bằng Docker Compose |
| Quản lý schema | Flyway, các migration V1–V12 |
| Môi trường kiểm thử | H2 bộ nhớ và MySQL riêng; JUnit, Spring Boot Test, Spring Security Test |
| Tích hợp | Gemini, Google đăng nhập, SePay, SMTP; mỗi dịch vụ có cấu hình riêng |
| Vận hành và kiểm tra | Spring Boot Actuator, Docker, Git, GitHub Actions |

H2 được giữ cho kiểm thử và đối chiếu dữ liệu trước chuyển. Profile mặc định là `mysql`; ứng dụng không tự chuyển sang H2 khi MySQL chưa sẵn sàng.

### 3.2. Tổ chức mã nguồn

Ứng dụng được tổ chức theo các lớp: controller nhận yêu cầu và trả giao diện; service thực hiện quy tắc nghiệp vụ; repository/JDBC truy cập cơ sở dữ liệu; domain biểu diễn các thực thể. Các mô-đun `chat`, `payment`, `support` và `config` phụ trách tư vấn AI, thanh toán, hỗ trợ khách hàng và cấu hình hệ thống.

```mermaid
flowchart TD
    U[Trình duyệt khách hàng / quản trị] --> W[Spring MVC + Thymeleaf]
    S[Spring Security] --- W
    W --> B[Service nghiệp vụ]
    B --> D[JPA / JDBC]
    D --> M[(MySQL Docker)]
    F[Flyway V1–V12] --> M
    B --> C[Chatbot và kho tri thức]
    C --> G[Gemini / Google Search]
    B --> P[SePay]
    B --> E[SMTP]
    S --> O[Google OpenID Connect]
```

Các lời gọi dịch vụ ngoài đi qua phía máy chủ. Khóa tích hợp nằm trong cấu hình riêng, không đóng gói vào tài nguyên giao diện hoặc đưa lên GitHub.

## 4. Kết quả triển khai chức năng

| Nhóm chức năng | Kết quả đã thực hiện | Điều kiện hoặc giới hạn |
|---|---|---|
| Tài khoản | Đăng ký, đăng nhập bằng mật khẩu/Google, đăng xuất, sửa hồ sơ, đổi mật khẩu, khôi phục mật khẩu qua email | Google và SMTP cần cấu hình riêng và nghiệm thu dịch vụ thật |
| Quản trị tài khoản | Tạo, sửa, phân quyền, khóa/mở tài khoản; thu hồi phiên khi thông tin bảo mật thay đổi; bảo vệ quản trị viên hoạt động cuối cùng | Hai vai trò chính: khách hàng và quản trị |
| Danh mục và tìm kiếm | Phân nhóm, tìm theo tên/SKU/nhóm, tìm tiếng Việt không dấu, phân trang | So khớp metadata trong Java, chưa có công cụ tìm kiếm chuyên dụng |
| Sản phẩm và ảnh | Thêm, sửa, ngừng bán, quản lý mô tả/giá/đơn vị; thư viện tối đa 6 ảnh tải lên | Kiểm tra nội dung JPG/PNG, tối đa 5 MB mỗi ảnh |
| Giỏ hàng và checkout | Giỏ riêng theo tài khoản, cập nhật số lượng, tính tổng phía máy chủ, lưu thông tin nhận hàng, chống tạo đơn lặp | Giỏ hàng chưa giữ tồn; tồn được kiểm tra lại khi đặt |
| Đơn hàng và vận chuyển | Xác nhận, bàn giao, hoàn thành, hủy, giao thất bại, giao lại, chuyển hoàn và nhận hàng hoàn; lưu nhật ký | Chưa kết nối API hãng vận chuyển; chưa chia kiện/giao từng phần |
| Kho | Ghi tồn đầu, nhập/xuất, trừ khi đặt, hoàn khi hủy hoặc nhận hàng hoàn hợp lệ | Nhật ký và khóa giao dịch; không thay nghiệp vụ kho bằng sửa tồn tùy ý |
| Thanh toán | COD, ghi nhận nhận đủ tiền COD riêng; mã QR SePay và đối chiếu giao dịch theo đơn | SePay dùng polling; chưa có webhook hoặc tác vụ đối soát nền |
| Doanh thu | Thống kê tiền hàng theo ngày hoàn thành, lọc thời gian, xếp hạng sản phẩm | Không gồm phí giao hàng; chưa tính giá vốn/lợi nhuận; không đồng nghĩa tiền COD đã thu |
| Tương tác sản phẩm | Yêu thích, đánh giá 1–5 sao sau điều kiện mua hàng, sửa/xóa đánh giá của mình | Ràng buộc người dùng và sản phẩm, kiểm tra quyền tại máy chủ |
| Chat nhân viên | Gửi/nhận tin, hộp thư quản trị, số chưa đọc, đóng/mở hội thoại, lưu lịch sử trong DB | Cập nhật định kỳ; chưa hỗ trợ tệp đính kèm hoặc phân công nhân viên |
| Chatbot AI | Tư vấn theo ngữ cảnh, nguồn tham chiếu, đọc giá/tồn, tra đơn của tài khoản đã xác thực | Chỉ tra cứu; không đặt, hủy hoặc thanh toán thay người dùng; phụ thuộc dịch vụ ngoài |

### 4.1. Quy trình đặt hàng và quản lý tồn

Khi khách xác nhận checkout, hệ thống kiểm tra danh tính, thông tin nhận hàng và token chống gửi lặp. Service đọc lại và khóa dữ liệu liên quan, kiểm tra sản phẩm còn bán và đủ tồn, tạo đơn cùng bản chụp thông tin sản phẩm, trừ tồn, ghi lịch sử rồi xóa giỏ trong giao dịch.

Nếu thiếu hàng hoặc dữ liệu không hợp lệ, giao dịch được hoàn tác. Khi hai khách cùng đặt sản phẩm cuối, giao dịch lấy khóa sau phải đọc lại tồn đã cập nhật; hệ thống không chỉ dựa vào số tồn khách đã nhìn thấy trước đó. Gửi lại checkout với token đã dùng được xử lý theo cơ chế chống tạo thêm đơn.

### 4.2. Quy trình giao hàng, hoàn hàng và tiền thu hộ

Luồng chính là **Chờ xác nhận → Đã xác nhận → Đang giao → Hoàn thành**. Giao thất bại có thể được xử lý bằng giao lại hoặc chuyển hoàn. Việc giao thất bại không tự cộng lại tồn; khi nhận kiện hoàn, quản trị nhập số lượng thực tế còn bán được và ghi lý do.

Hệ thống tách trạng thái giao hàng khỏi trạng thái tiền. Đơn COD hoàn thành không tự được xem là đã nhận tiền thu hộ. Đơn QR chỉ được xác nhận/giao khi đủ điều kiện thanh toán. Tiền thiếu, thừa hoặc đến sau khi đơn hủy được đưa vào trạng thái cần đối chiếu hoặc cần xử lý hoàn tiền; chưa có quy trình quản trị hoàn tiền khép kín.

## 5. Dữ liệu và chuyển đổi sang MySQL

### 5.1. Danh mục sản phẩm

Danh mục đã được chủ dự án chốt sử dụng ngày 28/10/2026, gồm **50 sản phẩm thuộc 4 nhóm**:

| Nhóm | Số lượng |
|---|---:|
| Cà phê | 14 |
| Máy pha | 8 |
| Dụng cụ pha chế | 17 |
| Phụ kiện cà phê phượt | 11 |
| **Tổng** | **50** |

Đợt mở rộng bổ sung 14 SKU từ danh mục 36 SKU trước đó. Chế độ nhập bổ sung chỉ thêm SKU còn thiếu và nhật ký tồn đầu, bỏ qua bản ghi đã tồn tại; chạy lại không cộng tồn hoặc tạo trùng.

Toàn bộ 50 sản phẩm có ảnh riêng. Riêng 14 ảnh mới được tạo bằng công cụ tạo ảnh AI, lưu JPEG 1200 × 1200 px, tổng dung lượng 2.445.316 byte. Prompt, đường dẫn và SHA-256 được lưu trong [manifest ảnh](../output/product-images/catalog-50/manifest.json).

Dữ liệu tên, giá, quy cách và tồn đầu do dự án biên soạn phục vụ đồ án; ảnh là minh họa. Việc chủ dự án chấp thuận sử dụng không thay thế xác nhận của cửa hàng hoặc nhà sản xuất. Nguồn và quy tắc nhập được ghi tại [tài liệu danh mục](../data/README-products.md).

### 5.2. Quy mô dữ liệu được bảo toàn

| Loại dữ liệu | Số bản ghi tại thời điểm nghiệm thu chuyển |
|---|---:|
| Nhóm sản phẩm | 4 |
| Sản phẩm | 50 |
| Tài khoản | 28 |
| Đơn hàng | 75 |
| Chi tiết đơn hàng | 75 |
| Đánh giá | 60 |
| Yêu thích | 120 |
| Biến động kho | 172 |
| Sự kiện đơn hàng | 279 |
| Liên kết tài khoản Google | 1 |
| Ảnh tải lên trong bảng `product_images` | 1 |

Ảnh sản phẩm trong thư mục static được lưu cùng mã nguồn; ảnh do quản trị tải lên được lưu trong database. Vì vậy số bản ghi ảnh tải lên không phải tổng số ảnh của danh mục. Các số lượng trên phản ánh bộ dữ liệu đồ án tại thời điểm chuyển, không biểu thị số khách hoặc số giao dịch mua hàng thực tế.

### 5.3. Kết quả chuyển cơ sở dữ liệu

Dữ liệu chính đã chuyển từ H2 sang MySQL 8.4.13 trong Docker. Công cụ chuyển tạo snapshot H2, chỉ nhập vào database đích rỗng, giữ khóa ngoại hoạt động và xử lý các bảng theo thứ tự phụ thuộc.

Kết quả đối chiếu xác nhận **19 bảng nghiệp vụ và 11 bộ đếm ID** khớp nguồn. Dữ liệu được so sánh toàn bộ hàng bằng biểu diễn chuẩn hóa và SHA-256, bao gồm giá trị NULL, Unicode, số tiền, thời gian và nội dung nhị phân. Lịch sử Flyway được quản lý riêng cho MySQL; không sao chép lịch sử migration H2 sang hệ quản trị mới.

Migration V12 chuyển các cột thời gian nghiệp vụ MySQL sang `TIMESTAMP(6)` để giữ độ chính xác microsecond. Nguồn H2 gốc không bị thay đổi. MySQL được khởi động lại để xác minh dữ liệu tồn tại trong volume; bản SQL sau chuyển đã được khôi phục vào môi trường riêng và đối chiếu dữ liệu, ảnh cùng bộ đếm ID.

Bằng chứng: [nhập chính thức](verification/mysql-migration-20261028/production-import.json), [kiểm tra sau khởi động lại](verification/mysql-migration-20261028/after-restart.json), [khôi phục backup](verification/mysql-migration-20261028/backup-restored.json).

## 6. Hoàn thiện giao diện và trải nghiệm sử dụng

Giao diện được thống nhất theo màu xanh rừng, kem và đồng, với ảnh sản phẩm cùng phong cách. Trang chủ có carousel, chuyển động ảnh, nội dung xuất hiện theo nhịp và thanh tiến trình. Thẻ sản phẩm có phản hồi khi hover/focus; trang chi tiết có thư viện ảnh và tương tác phóng to.

Giỏ hàng được trình bày theo thẻ có ảnh, giá và thành tiền; checkout thể hiện tiến trình mua hàng cùng khung tổng đơn. Các trang đăng nhập, đăng ký, khôi phục mật khẩu và thanh toán thành công được đồng bộ bố cục. Trang quản trị bổ sung trạng thái tab rõ ràng, bảng cuộn và phản hồi tương tác.

Các hiệu ứng có cơ chế giảm chuyển động theo hệ điều hành và lựa chọn ở footer. Carousel hỗ trợ bàn phím, vuốt ngang, dừng khi hover/focus, ra ngoài vùng nhìn hoặc tab bị ẩn; có kiểm tra khôi phục trang để tránh tạo nhiều bộ đếm. Nội dung chính vẫn hiển thị khi JavaScript không chạy; ảnh được tải trì hoãn theo vị trí phù hợp.

Đã có kiểm tra trực tiếp một số luồng trên Safari và kiểm tra HTTP tài nguyên. Chưa nghiệm thu đầy đủ mọi trình duyệt, điện thoại thực và tất cả thao tác hỗ trợ truy cập; thiết kế responsive chưa phải bằng chứng đã đạt trên toàn bộ thiết bị.

## 7. Bảo vệ tài khoản và tính toàn vẹn dữ liệu

Các biện pháp đã triển khai gồm:

- Băm mật khẩu bằng BCrypt; phân quyền và kiểm tra quyền sở hữu đơn ở máy chủ; giữ CSRF và cơ chế bảo vệ phiên của Spring Security.
- Giới hạn đăng nhập và các yêu cầu có nguy cơ bị gửi dồn; vô hiệu hóa phiên khi trạng thái bảo mật tài khoản thay đổi.
- Yêu cầu xác nhận mật khẩu nội bộ khi liên kết Google với email đã có, không tự hợp nhất tài khoản chỉ dựa vào email.
- Mã khôi phục mật khẩu dùng một lần, có hạn 15 phút, chỉ lưu mã băm trong DB; luồng gửi email cần SMTP được cấu hình.
- Kiểm tra dữ liệu biểu mẫu và ảnh tải lên; kết xuất mô tả bằng văn bản, không chạy HTML nhập vào.
- Khóa và giao dịch cho các thao tác đặt hàng, kho, hủy và nhận hoàn; lưu nhật ký thao tác nghiệp vụ.
- Giữ cấu hình riêng ngoài Git, giới hạn quyền file; image Docker không chứa thư mục bí mật hoặc bản database H2.
- Chỉ công khai trạng thái health/readiness cần thiết; ứng dụng bàn giao và cổng MySQL được bind trên địa chỉ loopback.

Các biện pháp này được kiểm tra trong phạm vi mã nguồn và kiểm thử của dự án, chưa thay thế một đợt đánh giá bảo mật độc lập.

## 8. Kiểm thử và bằng chứng nghiệm thu

| Hạng mục | Kết quả đã ghi nhận | Phạm vi diễn giải |
|---|---|---|
| Bộ kiểm thử Maven trên H2 | 175 đạt, 0 thất bại, 0 lỗi, 0 bỏ qua | Database H2 kiểm thử riêng |
| Bộ kiểm thử Maven trên MySQL | 175 đạt, 0 thất bại, 0 lỗi, 0 bỏ qua | MySQL 8.4.13 kiểm thử riêng, không trỏ vào dữ liệu chính |
| Công cụ cấu hình | 6 kiểm thử đạt | 2 Google, 4 SePay |
| Hồi quy JavaScript | Đạt | Vòng đời trang thanh toán và carousel, giảm chuyển động, tab ẩn, thao tác người dùng và khôi phục trang |
| Baseline chatbot | Hợp lệ | 55 mục tri thức, 14 nguồn, 30 câu đánh giá, 10 khóa SHA-256 |
| Kiểm tra danh mục sau chuyển | 50 trang chi tiết và 50 ảnh truy cập được trên ứng dụng Docker | HTTP và kiểm tra tài nguyên, không phải nghiệm thu trực quan toàn bộ 50 trang |
| Bảo toàn dữ liệu | 19 bảng nghiệp vụ và 11 bộ đếm ID khớp | Chuyển thử, nhập chính thức, kiểm tra lại, khởi động lại và khôi phục bản sao |
| GitHub Actions | Cả nhánh H2 và MySQL thành công cho commit `74c27bb` | Kiểm tra trên môi trường CI sau khi đẩy mã nguồn |

Hai lượt 175 kiểm thử là cùng bộ kiểm thử chạy trên hai hệ cơ sở dữ liệu, không phải 350 tình huống khác nhau. Bộ kiểm thử bao phủ tài khoản, quyền truy cập, danh mục, kho, checkout, vận chuyển, thanh toán mô phỏng, hỗ trợ khách hàng, tương tác sản phẩm, migration và khôi phục mật khẩu.

Kết quả kiểm thử chức năng chatbot không được dùng thay điểm chất lượng AI. Bộ đánh giá 30 câu có quy trình riêng; các điểm AI từ những bản cũ không được coi là kết quả của bản hiện tại. Trong đợt chuyển MySQL không gọi thanh toán, OAuth, SMTP hoặc Gemini thật để nghiệm thu tích hợp.

Nguồn kiểm chứng: [H2](verification/mysql-migration-20261028/h2-tests.json), [MySQL](verification/mysql-migration-20261028/mysql-tests.json), [HTTP](verification/mysql-migration-20261028/http.json), [tổng hợp chuyển dữ liệu](verification/mysql-migration-20261028/results.json), [CI GitHub](https://github.com/ViTrung217/SuniCofffee/actions/runs/40659432707).

## 9. Vận hành và bàn giao

### 9.1. Cách chạy chính

Máy chạy cần Java 21, Maven và Docker Desktop. Trong thư mục gốc dự án, mở Docker Desktop rồi thực hiện:

```bash
python3 scripts/setup-mysql.py
mvn -B verify
bash scripts/run-local.sh
```

Setup giữ nguyên bí mật đã có; script chạy tự khởi động và đợi MySQL sẵn sàng. Truy cập `http://localhost:8080`. Dừng ứng dụng bằng Ctrl+C không xóa database. Khi chạy trực tiếp từ IDE hoặc Maven, cần khởi động MySQL trước theo [hướng dẫn vận hành](23-mysql-docker.md).

MySQL Workbench kết nối qua `127.0.0.1:3307`, tài khoản và schema `sunicoffee`; mật khẩu đọc từ file cấu hình riêng trên máy. Trong mạng Docker, ứng dụng kết nối `mysql:3306`. Dữ liệu lưu tại volume `sunicoffee_mysql_data`, không phụ thuộc vòng đời container.

### 9.2. Sao lưu và chuyển máy

Đã có script sao lưu SQL và khôi phục thử vào container riêng. Bản sao lưu giữ ảnh BLOB; script từ chối ghi đè tệp đã có. Công cụ phục hồi thử chỉ chấp nhận database mới có hậu tố `_restore_check`, không phục hồi đè database chính.

GitHub lưu mã nguồn, dữ liệu danh mục JSON, ảnh static, công cụ và bằng chứng kiểm thử. GitHub không chứa database đang vận hành, mật khẩu hoặc backup dữ liệu riêng. Chuyển máy cần bàn giao backup và cấu hình bí mật qua kênh riêng; chỉ clone repository không khôi phục 28 tài khoản và 75 đơn hiện có. Không dùng `docker compose down -v` khi cần giữ dữ liệu.

### 9.3. Sản phẩm bàn giao

| Thành phần | Vị trí |
|---|---|
| Mã nguồn ứng dụng và kiểm thử | `src/main/`, `src/test/` |
| Danh mục và nguồn dữ liệu | `data/products.json`, `data/README-products.md` |
| Ảnh sản phẩm và banner | `src/main/resources/static/images/` |
| Cấu hình Docker | `compose.yaml`, `Dockerfile`, `.dockerignore` |
| Công cụ vận hành | `scripts/`: chạy ứng dụng, cấu hình tích hợp, sao lưu, khôi phục thử và chuyển dữ liệu |
| Tài liệu và bằng chứng | `docs/`, `docs/verification/` |
| Hồ sơ tạo ảnh | `output/product-images/` |
| Kho tri thức và bộ đánh giá AI | `data/knowledge/`, `evaluation/` |
| Kiểm tra liên tục | `.github/workflows/verify.yml` |

Đợt dọn dẹp cuối loại bỏ 20 file cũ hoặc không còn dùng, gồm báo cáo thô v03, script sao lưu MySQL ngoài Docker bị trùng, hướng dẫn tạo ảnh lỗi thời và một ảnh trang trí không được tham chiếu. Bản sao lưu, dữ liệu chính, hồ sơ nguồn ảnh và bằng chứng nghiệm thu cần thiết được giữ lại. README và hướng dẫn bàn giao đã thống nhất với MySQL Docker.

## 10. Hạn chế và hướng phát triển

| Mức ưu tiên | Hạn chế hiện tại | Hướng xử lý |
|---|---|---|
| Cao trước khi nhận tiền thật liên tục | SePay kiểm tra khi mở trang; chưa có webhook hoặc đối soát nền | Bổ sung cơ chế đồng bộ chủ động, xử lý tiền đến muộn và diễn tập giao dịch thực tế |
| Cao trước khi xử lý hoàn tiền thực tế | Chưa có quy trình quản trị hoàn tất tiền thừa/hoàn tiền | Ghi nhận số tiền, tham chiếu, người xử lý và nhật ký; bổ sung kiểm thử nghiệp vụ |
| Cao về nghiệm thu tích hợp | Chưa xác nhận đầy đủ SePay Live, Google, SMTP và Gemini/Search thật cho bản bàn giao | Nghiệm thu riêng từng dịch vụ với cấu hình hợp lệ và sự chủ động của chủ tài khoản |
| Vừa | Chưa kiểm tra đủ thiết bị thực, trình duyệt và điều hướng bàn phím | Lập ma trận kiểm tra desktop/mobile, đo và sửa các vấn đề thực tế |
| Vừa khi mở rộng vận hành | Session, giới hạn một số yêu cầu và ngữ cảnh chatbot ở bộ nhớ | Thiết kế lưu trữ/chia sẻ trạng thái khi cần nhiều tiến trình; kiểm thử tải phù hợp |
| Theo quy mô dữ liệu | Tìm kiếm metadata trong Java; chưa có đánh giá tải kéo dài | Đo hiệu năng với dữ liệu lớn trước khi chọn chỉ mục hoặc công cụ tìm kiếm khác |
| Theo kế hoạch bảo trì | Flyway 11.7.2 cảnh báo MySQL 8.4 mới hơn phiên bản thư viện đã xác minh | Theo dõi tương thích và nâng dependency kèm kiểm thử migration; không tắt xác minh |
| Ngoài phạm vi hiện tại | API vận chuyển, đa kho, voucher, tích điểm, nhà cung cấp, giá vốn/lợi nhuận | Xác định yêu cầu nghiệp vụ rồi phát triển theo từng giai đoạn |

Việc triển khai Internet chưa nằm trong phạm vi bàn giao. Nếu mở rộng, cần thiết kế môi trường vận hành, HTTPS, cấu hình callback, cookie, giám sát và quy trình phục hồi tương ứng; kết quả chạy local không tự chứng minh khả năng vận hành thương mại liên tục.

## 11. Đánh giá kết quả và bài học kỹ thuật

Dự án đã hình thành được chuỗi nghiệp vụ từ giới thiệu sản phẩm, xác thực, giỏ hàng, đặt hàng đến xử lý kho, giao nhận và báo cáo. Hai điểm cần chú ý trong thiết kế là tách trạng thái giao hàng khỏi việc nhận tiền và bảo đảm thay đổi đơn/tồn kho được thực hiện nhất quán trong giao dịch.

Việc chạy cùng bộ kiểm thử trên H2 và MySQL giúp phát hiện khác biệt giữa môi trường thử và môi trường chạy chính. Đợt chuyển dữ liệu cho thấy cần đối chiếu cả nội dung bản ghi, ảnh nhị phân, độ chính xác thời gian và bộ đếm ID; chỉ so số lượng bảng hoặc số dòng chưa đủ để xác nhận chuyển đổi an toàn.

Về giao diện, hiệu ứng được bổ sung cùng cơ chế giảm chuyển động và tạm dừng công việc nền để cân bằng hình thức với khả năng sử dụng. Về AI, việc giữ bộ đánh giá cố định và phân biệt kiểm thử phần mềm với nghiệm thu chất lượng trả lời giúp tránh kết luận vượt quá bằng chứng.

**Kết quả tổng kết:** SuniCoffee có đủ cơ sở kỹ thuật để bàn giao và trình diễn theo phạm vi đồ án chạy trên máy cá nhân: 50 sản phẩm có ảnh, dữ liệu chính trên MySQL Docker, các nghiệp vụ cốt lõi có kiểm thử, công cụ sao lưu/khôi phục và mã nguồn đã được kiểm tra trên CI. Phần cần ưu tiên tiếp theo là nghiệm thu dịch vụ thật, hoàn thiện vòng đời đối soát/hoàn tiền và kiểm tra thiết bị thực. Chưa có căn cứ tuyên bố hệ thống đã được nghiệm thu vận hành thương mại liên tục hoặc đạt toàn bộ yêu cầu báo cáo theo mẫu riêng của nhà trường.

## 12. Tài liệu tham chiếu của dự án

1. [README và hướng dẫn bắt đầu](../README.md).
2. [Hướng dẫn phát hành và bàn giao](13-phat-hanh-va-ban-giao.md).
3. [Đánh giá giao diện và các điểm còn thiếu](21-danh-gia-cuoi-cung-20261028.md).
4. [Mở rộng danh mục lên 50 sản phẩm](22-danh-muc-50-san-pham.md).
5. [MySQL Docker, Workbench và bảo toàn dữ liệu](23-mysql-docker.md).
6. [Nguồn gốc và quy tắc nhập danh mục](../data/README-products.md).
7. [Thanh toán SePay](18-thanh-toan-sepay.md), [đăng nhập Google](17-dang-nhap-google.md), [khôi phục mật khẩu](20-khoi-phuc-mat-khau.md).
8. [Bộ đánh giá chatbot đã khóa](../evaluation/chatbot/v1/PROTOCOL.md).
9. [Bằng chứng nghiệm thu chuyển MySQL](verification/mysql-migration-20261028/).

Các báo cáo cũ được đọc theo thời điểm lập. Những số liệu 36 sản phẩm, 172 hoặc 173 kiểm thử trong tài liệu lịch sử không thay thế số liệu 50 sản phẩm và 175 kiểm thử trên mỗi database của bản tổng kết này.
