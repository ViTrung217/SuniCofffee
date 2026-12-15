# Nghiệm thu trình duyệt, Lighthouse và tích hợp ngoài — 14/12/2026

Cập nhật tích hợp gần nhất: **15/12/2026**. Giữ nguyên số đo ngày 14/12; không gắn ngày mới cho kết quả cũ.

## 1. Kết luận và phần còn thiếu

| Hạng mục | Trạng thái có bằng chứng |
| --- | --- |
| p95 năm luồng | Đã đo trên mã ứng dụng `c751a0fae82fa7b3893627c2e16734aa8009be07`; 5/5 luồng đạt ngưỡng đã chọn trong điều kiện local. Xem [báo cáo p95](35-ban-ban-giao-va-p95-20261212.md). |
| Chrome và Firefox | Hoàn tất 54 lượt kiểm tra, 0 lỗi kiểm tra, 0 ngoại lệ JavaScript chưa xử lý; hai kích thước màn hình. Firefox là bản Playwright, không phải bản retail. |
| Safari | Đã kiểm tra sơ bộ 4 thao tác công khai trên Safari thật bằng điều khiển UI macOS; chưa kiểm thử mua hàng/quản trị hoặc mobile. SafariDriver chưa được chạy lại; WebKit Playwright trước đó lỗi khởi động. |
| Lighthouse | Đã chạy đủ 12 lượt, có JSON/HTML gốc. Có các hạn chế hiệu năng và accessibility cần công bố bên dưới. Không có ngưỡng điểm nghiệm thu được khai trước nên không tự kết luận đạt. |
| SePay thật | **Đã kiểm chứng một giao dịch thật 2.000 VND:** SUNI-2 chuyển từ UNPAID sang PAID, nhận đủ tiền, đúng 1 biên nhận. Kiểm tra lại sau 37,92 giây không tăng tiền/biên nhận/lịch sử; Safari hiển thị thành công. [Bằng chứng](verification/integrations-20261215/sepay-paid.json). |
| SMTP thật | Đã thử Gmail với thông tin người dùng lưu local; SMTP LOGIN trả 535 (không chấp nhận xác thực). Chưa gửi thư, chưa nghiệm thu. |
| Google OAuth thật | **Đã hoàn tất luồng thật ngày 15/12:** Google → phiên khách hàng SuniCoffee → trang cá nhân → đăng xuất → trang cá nhân chuyển về login. Phạm vi: một tài khoản khách hàng đã liên kết; [bằng chứng](verification/integrations-20261215/google-oauth.json). |

**Đã có bằng chứng luồng thật cho Google OAuth và SePay trong phạm vi thử nêu trên; SMTP chưa nghiệm thu.** Không suy rộng một giao dịch thành mọi tình huống ngân hàng đều được kiểm chứng. Bảng mục 1 là trạng thái mới nhất; các mục 7–10 giữ lịch sử chuẩn bị/thất bại trước đó, kết quả thanh toán cuối cùng ở mục 11.

## 2. Mốc mã nguồn và môi trường

Đầu đợt làm việc, Git HEAD là `fb49d37e3eec4b95d065389195731e2d120068e6`; phần ứng dụng không khác commit đã đo p95 `c751a0fae82fa7b3893627c2e16734aa8009be07` trong `src`, `pom.xml` và Dockerfile. Đợt này chỉ thêm công cụ và bằng chứng kiểm thử, chưa sửa mã ứng dụng.

JAR dùng kiểm thử và JAR đang chạy trong Docker có cùng SHA-256:

`8e71c10df7bd7eb4173408e0ad64e64f3528669ee4f0c29bb6cb79e4d4b80e93`

Môi trường kiểm thử riêng: `http://127.0.0.1:18091`, MySQL 8.4.13 trên cổng 13306, schema riêng, 50 sản phẩm và 4 danh mục do dự án biên soạn. Tài khoản/đơn COD được tạo bằng dữ liệu giả; không sao chép dữ liệu khách hàng vận hành. AI, SePay, Google và SMTP tắt trong môi trường trình duyệt. Vì vậy kết quả COD không phải bằng chứng thanh toán SePay.

Máy, RAM, CPU, dấu vết artifact và cấu hình dữ liệu: [environment.json](verification/browser-lighthouse-20261214/environment.json). Cấu hình đo khai trước: [plan.json](verification/browser-lighthouse-20261214/plan.json).

## 3. Kiểm thử đa trình duyệt

| Trình duyệt thực thi | Viewport | Số kiểm tra đạt | Ngoại lệ JS |
| --- | --- | --- | --- |
| Google Chrome 158.0.8127.108 | 1440 × 900 | 13/13 | 0 |
| Google Chrome 158.0.8127.108 | 390 × 844 | 14/14 | 0 |
| Firefox Playwright 153.0 | 1440 × 900 | 13/13 | 0 |
| Firefox Playwright 153.0 | 390 × 844 | 14/14 | 0 |

Phạm vi: trang chủ, tìm kiếm/câu không có kết quả, phân trang quá lớn trả 400, ảnh/phóng to sản phẩm, đăng ký, đăng nhập, thêm/sửa/xóa giỏ, đặt COD và lịch sử đơn, chặn khách truy cập quản trị, điều hướng admin vào phân tích, các trang quản trị, tách vai trò và thao tác Escape của menu màn hình hẹp. Thao tác logout trong runner gửi form của trang bằng JavaScript; không đánh giá đầy đủ khả năng tìm nút logout bằng mắt. Ảnh toàn trang được chụp tự động, chưa cuộn để kích hoạt tất cả ảnh lazy-load/hiệu ứng reveal; một số nội dung ngoài viewport còn mờ hoặc chưa tải trong ảnh. Kiểm tra ảnh tải thành công chỉ áp dụng ảnh chính trang sản phẩm. Màn hình hẹp là viewport desktop thu nhỏ, không phải điện thoại thật hay Safari iOS.

[Log kiểm tra và ảnh](verification/browser-lighthouse-20261214/browser/) · [Trạng thái runner](verification/browser-lighthouse-20261214/browser/runner-status.json) · [Script](../scripts/browser-acceptance.cjs).

Runner kết thúc mã 1 do WebKit crash lúc khởi tạo trang, **sau khi hoàn tất 54 kiểm tra Chrome/Firefox**. Không che lỗi này và không ghi WebKit/Safari là đạt. Dữ liệu JSON gốc được giữ nguyên; các trường hợp chưa chạy không được tính vào 54 lượt đạt. Các bước kiểm thử quản trị không bao gồm sửa/xóa hàng hóa hoặc chuyển trạng thái giao hàng.

## 4. Lighthouse

Lighthouse **13.8.0**, Chrome headless, trang chủ và danh mục; mỗi trang chạy mobile/desktop, mỗi cấu hình 3 lượt, chạy tuần tự sau khi kết thúc kiểm thử trình duyệt. Mobile dùng preset mặc định với mạng/CPU mô phỏng; desktop dùng `--preset=desktop`. Cấu hình thực tế, user agent và cảnh báo nằm trong từng JSON. Không chạy tải song song, không loại lượt điểm thấp, không chặn tài nguyên để cải thiện điểm.

Điểm dưới đây là **trung vị của 3 lượt**, khoảng trong ngoặc là min–max của Performance; LCP và TBT cũng là trung vị riêng từng metric.

| Trang | Cấu hình | Performance | Accessibility | Best practices | SEO | LCP | TBT |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Trang chủ | mobile | 75 (45–75) | 96 | 100 | 92 | 10.431 s | 34.0 ms |
| Trang chủ | desktop | 93 (93–93) | 96 | 100 | 92 | 1.784 s | 0.0 ms |
| Danh mục | mobile | 100 (100–100) | 95 | 100 | 92 | 1.504 s | 0.0 ms |
| Danh mục | desktop | 75 (69–75) | 95 | 100 | 92 | 11.086 s | 0.0 ms |

[Toàn bộ số đo và khoảng dao động](verification/browser-lighthouse-20261214/lighthouse/summary.json) · [12 bộ JSON/HTML gốc](verification/browser-lighthouse-20261214/lighthouse/).

Các vấn đề phát hiện:

- Trang chủ mobile có LCP khoảng 10,43 giây. Audit cảnh báo ảnh tải nặng; lượt đầu Performance 45, hai lượt sau 75. TBT lượt đầu khoảng 2.177 ms được giữ trong số liệu, không loại bỏ.
- Danh mục desktop chưa có điểm hiệu năng cao bằng mobile; kết quả khác nhau theo viewport, nội dung nhìn thấy và cơ chế tải ảnh. Điểm mobile 100 không chứng minh cuộn toàn bộ danh mục mượt trên điện thoại thật.
- Cả hai trang có cảnh báo độ tương phản màu và nội dung `robots.txt` không hợp lệ trong môi trường local.
- Các điểm số là phép đo phòng thí nghiệm trên localhost, không phải Core Web Vitals của người dùng thật hoặc SLA production. Không sửa ảnh/CSS trong đợt này; nếu sửa cần chốt lại commit ứng dụng và cân nhắc đo lại bản bàn giao.

## 5. Hoàn tất tích hợp thật

1. **SMTP:** người dùng chỉ định nhà cung cấp và email nhận; điền cấu hình gửi vào `.runtime/mail.properties` (đã chuẩn bị mẫu tắt sẵn, bị Git ignore). Sau đó bật chức năng, gửi yêu cầu quên mật khẩu từ ứng dụng, xác nhận email đến, mở link để đặt lại mật khẩu, kiểm tra link dùng lần hai bị từ chối. Bằng chứng chỉ giữ kết quả và thời gian; che email, token, mật khẩu. Chưa gửi email trong đợt này.
2. **Google OAuth:** đã hoàn tất lượt đăng nhập/đăng xuất thật ngày 15/12 bằng điều khiển Safari native, sau khi người dùng tự xác nhận liên kết. Xem mục 9. Kết quả kiểm tra redirect và lỗi kết nối công cụ ban đầu được giữ làm lịch sử; không dùng chúng thay cho lượt đăng nhập thành công.
3. **SePay:** đã hoàn tất một lượt chuyển khoản thật 2.000 VND do người dùng thực hiện, đối soát backend và kiểm tra lặp không ghi nhận trùng. Xem mục 11; dữ liệu tài khoản/mã giao dịch riêng không đưa vào Git.

[Kiểm tra kết nối SePay](verification/browser-lighthouse-20261214/sepay-connectivity.json) là truy vấn trực tiếp read-only đến provider, không phải lượt gọi từ luồng thanh toán ứng dụng và không chứng minh đối soát thành công.

## 6. Tái chạy

Dùng mã ứng dụng tại commit nêu trên, build JAR với Java 21+ và Maven, chuẩn bị MySQL kiểm thử theo cấu hình dự án. Các lệnh dưới chạy ở thư mục gốc repo; dừng preview cũ nếu cổng 18091 đang bận. Công cụ Playwright 1.62.1 và Lighthouse 13.8.0 được cài ngoài mã ứng dụng.

```bash
APPLICATION_COMMIT=c751a0fae82fa7b3893627c2e16734aa8009be07 python3 scripts/start-browser-acceptance.py

# NODE_PATH trỏ tới thư mục node_modules chứa playwright.
# BROWSER_ADMIN_PASSWORD là mật khẩu fixture cục bộ trong script khởi tạo,
# tuyệt đối không dùng tài khoản admin vận hành.
BROWSER_RESULT_DIR=.runtime/browser-rerun node scripts/browser-acceptance.cjs

# LIGHTHOUSE_CLI trỏ tới lighthouse/cli/index.js đã cài; NODE_BIN trỏ Node.
# CHROME_PATH trỏ tới Chrome đã cài.
AUDIT_OUTPUT_DIR=.runtime/lighthouse-rerun python3 scripts/lighthouse-acceptance.py
```

Không chạy Lighthouse đồng thời với runner trình duyệt. Script khởi tạo tạo schema mới và lưu PID tại `.runtime/browser-acceptance-20261214/preview.pid`; dừng đúng tiến trình khi xong. Lưu tất cả lượt chạy, kể cả lỗi. Không đưa `.runtime`, khóa dịch vụ hay log chứa dữ liệu thật vào Git. Thư mục bằng chứng chỉ gồm trang công khai/dữ liệu giả và kết quả đã giới hạn thông tin.

## 7. Bổ sung kiểm tra Safari bằng UI macOS

Đã mở Safari thật 26.0.1 (21622.1.22.11.15), vào trang chủ cổng 8080, tìm `CF-001` bằng form, mở chi tiết và mở ảnh phóng to. Bốn thao tác hiển thị đúng theo quan sát cây accessibility. Đây là kiểm tra sơ bộ **chỉ đọc trên ứng dụng Docker**, không cùng môi trường database riêng và không cộng vào 54 kiểm tra Chrome/Firefox. Chưa kiểm thử mua hàng, quản trị, mobile, lỗi console hay hoàn tất Google OAuth. Khi người dùng mở Cài đặt Safari, công cụ dừng thao tác để tránh can thiệp.

[Bản ghi quan sát Safari](verification/browser-lighthouse-20261214/safari-native-smoke.json) do công cụ tổng hợp từ thao tác UI, không phải log assertion tự động hoặc ảnh gốc. Trạng thái Safari chưa chạy trong `runner-status.json` là của lượt Playwright trước; bản ghi bổ sung này không thay đổi dữ liệu lịch sử.

Ở bước chuẩn bị ban đầu, người dùng đã chỉ định Gmail và địa chỉ nhận thử. Cấu hình Gmail STARTTLS tại `.runtime/mail.properties` khi đó tắt chức năng gửi và để trống mật khẩu ứng dụng; trạng thái các lượt sau được ghi tại mục 8–9. Chưa gửi thư hoặc nghiệm thu SMTP. Địa chỉ cá nhân và mật khẩu không đưa vào bằng chứng Git.

## 8. Tiến độ nghiệm thu tích hợp — lượt tiếp theo

[Bản ghi tiếp tục](verification/browser-lighthouse-20261214/integration-followup.json): đã kiểm tra Gmail qua TLS, nhưng chưa xác thực thành công. Cổng 587 và phép thử xác thực mặc định trên 465 bị ngắt kết nối; phép thử LOGIN riêng trên 465 nhận SMTP 535. Đây là thất bại xác thực, không phải bằng chứng gửi email thành công. Không lưu phản hồi chứa địa chỉ cá nhân hoặc thông tin bí mật. Chưa bật tính năng quên mật khẩu trong môi trường vận hành.

Trên Safari thật, đã chọn tài khoản Google được người dùng chỉ định và tiếp tục đăng nhập lại vào SuniCoffee. Google callback về ứng dụng, ứng dụng xác minh danh tính và yêu cầu mật khẩu SuniCoffee để liên kết với tài khoản local đã có. Người dùng cần tự xác nhận bước này; chưa được tính là nghiệm thu đăng nhập end-to-end. Bản kiểm tra redirect trước đó vẫn được giữ nguyên.

Đã xác nhận thêm thao tác Escape đóng ảnh phóng to và trả focus về nút mở ảnh. Không thay số liệu 54 kiểm tra Chrome/Firefox hoặc 12 lượt Lighthouse.

## 9. Hoàn tất Google OAuth và chuẩn bị SePay — 15/12/2026

**Google OAuth:** người dùng đã hoàn tất liên kết với tài khoản local. Lượt kiểm tra mới bắt đầu từ trang login của ứng dụng, chọn Google rồi chọn đúng tài khoản được người dùng chỉ định. Google trả về SuniCoffee với menu Tài khoản; mở trang `/account` thành công. Bấm Đăng xuất trên giao diện đưa về `/?logout`; truy cập `/account` sau đó chuyển về `/login`. Như vậy đã có một luồng tích hợp Google thật hoàn chỉnh trên Safari 26.0.1, không sử dụng mock.

[Bản ghi sáu bước](verification/integrations-20261215/google-oauth.json) · [Trích đoạn UI đã lược thông tin riêng](verification/integrations-20261215/google-ui-excerpts.txt). Đây là bằng chứng quan sát UI do công cụ thực hiện, không phải HAR hay video; không lưu email, Google subject, cookie, token hoặc thông tin hồ sơ. Phạm vi kết luận chỉ gồm một tài khoản khách hàng đã liên kết, chưa bao phủ tài khoản Google mới, admin, thiết bị di động hoặc lỗi phía nhà cung cấp. JAR Docker vẫn khớp SHA-256 nêu tại mục 2.

**SMTP:** lượt thử lại trước đó vẫn nhận SMTP 535. Ngày 15/12 kiểm tra thấy file cấu hình chưa đổi kể từ lần thử này nên không tiếp tục gửi cùng thông tin xác thực. Chưa gửi email, chưa bật chức năng quên mật khẩu. [Trạng thái gần nhất](verification/integrations-20261215/smtp-latest-status.json).

**SePay:** chuẩn bị một schema MySQL kiểm thử riêng và chạy cùng JAR tại `http://127.0.0.1:18092`. Sản phẩm kiểm thử có giá 1.000 VND, phí giao hàng 0; tài khoản và thông tin nhận hàng giả, không giao hàng. Chỉ SePay live được bật; không sao chép dữ liệu khách vận hành. Đặt đơn qua API web hiện có và gọi `/orders/1/payment/check` thành công: UNPAID, nhận 0 VND, chưa có biên nhận. QR đã mở trên Safari; người dùng tự kiểm tra người nhận và quyết định chuyển đúng một lần. Chưa chuyển khoản thay người dùng, chưa có bằng chứng nhận tiền/đối soát trùng.

Đơn/schema/cookie kiểm thử và dữ liệu ngân hàng chỉ lưu private tại `.runtime/sepay-acceptance-20261215/`, không đưa vào Git. [Bằng chứng công khai](verification/integrations-20261215/sepay-prepared.json) chỉ giữ số tiền, trạng thái, dấu vết mã thanh toán và môi trường. Khi người dùng báo đã chuyển, tiếp tục kiểm tra backend nhận đủ tiền và kiểm tra lại sau khoảng chờ của provider để đối chiếu số biên nhận không tăng trùng.

## 10. Đổi mức thanh toán thử thành 2.000 VND

Theo yêu cầu người dùng do ngân hàng yêu cầu số tiền chuyển tối thiểu 2.000 VND, đã kiểm tra đơn SUNI-1 chưa nhận tiền và hủy qua chức năng ứng dụng. Sau đó cập nhật giá sản phẩm fixture trong database kiểm thử riêng thành 2.000 VND và tạo đơn mới **SUNI-2** qua checkout; không sửa số tiền của đơn đã tạo.

Đơn mới: tổng 2.000 VND, phí vận chuyển 0, SePay live, UNPAID, đã nhận 0 VND, chưa có biên nhận. Đã kiểm tra trường amount của URL QR là 2000 và giao diện Safari hiển thị SUNI-2, 2.000 đồng, Chưa thanh toán. Dùng **QR mới tại `http://127.0.0.1:18092/orders/2/payment`**, không dùng QR đơn SUNI-1 đã hủy. Chưa thực hiện chuyển khoản hoặc xác nhận đối soát thành công.

[Bản ghi đổi đơn](verification/integrations-20261215/sepay-2000-prepared.json). Bản ghi chuẩn bị 1.000 VND ở mục 9 được giữ làm lịch sử; số tiền cần chuyển cho lượt nghiệm thu hiện tại là **2.000 VND**.

## 11. Đối soát SePay thật thành công — 15/12/2026

Người dùng xác nhận đã chuyển tiền cho đơn kiểm thử **SUNI-2, 2.000 VND**. Backend đang chạy đúng JAR nêu tại mục 2 trên schema kiểm thử riêng; SePay dùng chế độ live. Không tạo biên nhận thủ công hoặc cập nhật SQL để gán PAID. Các thao tác database trong bước đối soát chỉ đọc.

| Kiểm tra | Lần 1 | Lần 2 |
| --- | --- | --- |
| Thời gian kiểm tra của ứng dụng, giờ Việt Nam | 15/12/2026 22:24:13 | 15/12/2026 22:24:51 |
| API `/orders/2/payment/check` | HTTP 200 | HTTP 200 |
| Thanh toán | PAID | PAID |
| Tổng đơn / số tiền ghi nhận | 2.000 / 2.000 VND | 2.000 / 2.000 VND |
| Số biên nhận | 1 | 1 |
| Dấu vết biên nhận | Khớp | Không đổi |
| Trạng thái xử lý đơn | PENDING | PENDING |

Hai lần kiểm tra cách nhau **37,92 giây**, vượt khoảng chờ 15 giây của ứng dụng; timestamp kiểm tra phía ứng dụng đã thay đổi. Biên nhận và tổng tiền không tăng trùng. Truy vấn database trước/sau lần kiểm tra lại đều có 1 biên nhận, tổng 2.000 VND và 2 dòng lịch sử đơn. Đơn SUNI-1 cũ vẫn CANCELLED, nhận 0 VND. Lần truy vấn phụ đầu tiên dùng nhầm tên bảng lịch sử; đã sửa truy vấn đọc và xác minh lại, không sửa mã ứng dụng hay dữ liệu thanh toán.

Trên Safari thật, trang `/orders/2/payment/success` hiển thị **Thanh toán thành công**, SUNI-2, 2.000 đồng. PAID là trạng thái thanh toán; trạng thái xử lý đơn vẫn PENDING, chưa xác nhận giao hàng.

[Bằng chứng HTTP/database đã loại dữ liệu riêng](verification/integrations-20261215/sepay-paid.json) · [Trích đoạn UI](verification/integrations-20261215/sepay-ui-excerpts.txt). Bản SQL của database kiểm thử sau thanh toán được giữ private trong `.runtime/sepay-acceptance-20261215/acceptance-after-payment.sql`; không đưa số tài khoản, mã tham chiếu giao dịch, cookie hoặc khóa API lên Git. Dấu vết SHA-256 của bản sao nằm trong JSON.

Phạm vi nghiệm thu: **một giao dịch thật đúng số tiền và một lần kiểm tra lặp tuần tự**. Chưa kiểm chứng giao dịch thừa/thiếu, chuyển sai nội dung, hoàn tiền hoặc kiểm tra đồng thời bằng tiền thật. Người dùng không cần chuyển thêm tiền cho lượt thử này.
