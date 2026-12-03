# Phát hành SuniCoffee 1.0.0 và bàn giao đồ án

**Database chính và profile mặc định là MySQL Docker.** Cách chạy, kết nối Workbench, sao lưu và chuyển máy được hướng dẫn trong [MySQL Docker](23-mysql-docker.md).

Cập nhật hướng dẫn: 28/10/2026. Mục tiêu được xác nhận: bản hoàn chỉnh để bàn giao và bảo vệ đồ án, chưa mở cửa hàng cho khách mua thật. Số phiên bản chỉ phiên bản phần mềm; không chứng nhận giá, tồn kho hay chính sách đã được cửa hàng xác minh.

**Phạm vi cuối: chỉ chạy local, không deploy, không yêu cầu tên miền, HTTPS, Nginx hay máy chủ.** Các mẫu deploy và profile prod thử trong lúc rà soát đã được loại khỏi bản bàn giao.

## Các chế độ chạy

| Profile | Mục đích | Cơ sở dữ liệu | Nạp mẫu / tài khoản công khai |
| --- | --- | --- | --- |
| `local` | H2 dự phòng trước chuyển | H2 tại `.runtime/sunicoffee` | Không tự nạp; giữ dữ liệu cũ |
| `mysql` (mặc định) | Chạy chính với MySQL Docker | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Mặc định không nạp; chỉ bật `SEED_DEMO` khi chủ động dựng dữ liệu minh họa |
| `demo` | Dựng lại dữ liệu minh họa trên máy riêng | Cùng tệp H2 cục bộ | Tự nạp khi bảng trống; không dùng trên máy công khai |
| `test` | Kiểm thử tự động | H2 bộ nhớ, hoặc MySQL kiểm thử riêng | Không dùng dữ liệu cần giữ |

MySQL đọc cấu hình kết nối tại `.runtime/mysql.properties`; các cấu hình Google, SePay và email tiếp tục được đọc từ `.runtime/`; chatbot đọc `VSLLM_API_KEY` từ môi trường backend, xem [cấu hình hiện tại](12-chatbot-gemini.md). Dừng phiên 8080 cũ trước khi chạy JAR mới. Bỏ biến `SPRING_PROFILES_ACTIVE=local` hoặc `demo` cũ trong Terminal/IDE để dùng profile mặc định `mysql`.

Profile `local` chỉ mở bản H2 trước chuyển, không đồng bộ giao dịch mới từ MySQL. Không dùng để chạy bản bàn giao hiện tại hoặc mở hai phiên cùng trỏ tệp H2.

## Chạy bản bàn giao

```bash
python3 scripts/setup-mysql.py
python3 scripts/verify-chatbot-history.py
python3 scripts/verify-chatbot-v4.py
python3 scripts/verify-chatbot-v5.py
mvn -B verify
bash scripts/run-local.sh
```

Mở Docker Desktop trước khi chạy. Setup giữ nguyên mật khẩu hiện có; script chạy tự khởi động MySQL tại `127.0.0.1:3307` rồi mở ứng dụng ở cổng 8080. Với máy mới cần giữ dữ liệu đã chốt, chuyển bản sao lưu và cấu hình riêng theo [hướng dẫn MySQL Docker](23-mysql-docker.md), thay vì tạo lại dữ liệu minh họa.

Truy cập `http://localhost:8080`. Máy hiện tại đã có tài khoản và dữ liệu, không cần nạp lại. Trên máy mới, tạo quản trị bằng `ADMIN_EMAIL` và `ADMIN_PASSWORD` trong môi trường trước khi chạy; mật khẩu tối thiểu 8 ký tự, tối đa 72 byte UTF-8. Không điền mật khẩu vào lệnh có thể lưu trong shell history. Có thể dùng một phiên Bash để nhập kín:

```bash
bash
read -r -p 'Email quản trị: ' ADMIN_EMAIL
read -r -s -p 'Mật khẩu quản trị: ' ADMIN_PASSWORD
export ADMIN_EMAIL ADMIN_PASSWORD
bash scripts/run-local.sh
```

Khởi tạo quản trị không đặt lại mật khẩu của tài khoản đã tồn tại. Sau lần tạo đầu, bỏ hai biến bootstrap. Tài khoản công khai từ phiên demo cũ vẫn tồn tại nếu dùng dữ liệu cũ: tạo quản trị riêng, đăng nhập tài khoản mới rồi khóa tài khoản demo trong Quản trị → Tài khoản. Không tự xóa tài khoản để tránh mất lịch sử.

Máy mới không có danh mục: nhập danh mục/sản phẩm ở Quản trị; mẫu và công cụ kiểm tra ở [data/catalog](../data/catalog/README.md). Nếu dùng dữ liệu mẫu khi bảo vệ, phải công bố đó là dữ liệu mô phỏng. Từ 29/11/2026, việc nhận diện dữ liệu mẫu dựa trên profile `demo` hoặc tập 50 SKU danh mục (`CF-*`, `MC-*`, `BR-*`, `OD-*`); không phải cơ chế chứng nhận mọi SKU khác đều là hàng thật. Flyway V13 đổi mã cũ tại chỗ, nên cần dùng cả bản mã nguồn mới và tài nguyên ảnh mới khi nâng cấp.

## Kiểm tra ứng dụng đang chạy

```bash
curl --fail http://127.0.0.1:8080/actuator/health
curl --fail http://127.0.0.1:8080/actuator/health/readiness
```

Health chỉ trả trạng thái, không lộ kết nối DB hoặc khóa. Readiness có kiểm tra DB; liveness tách khỏi DB. Health UP không có nghĩa DeepSeek qua VSLLM còn hạn mức hay đã đạt điểm đánh giá chất lượng. Khi DeepSeek qua VSLLM lỗi, các chức năng bán hàng/tra cứu đơn vẫn độc lập với AI.

## Nghiệm thu trước bảo vệ

1. Build và kiểm thử H2, MySQL riêng; kiểm tra khóa bộ 30 câu. Lưu kết quả theo ngày tại `docs/verification/`; xem [bằng chứng hiện có](verification/README.md).
2. Đăng ký/đăng nhập, tìm sản phẩm, thêm giỏ, đặt COD; xác nhận → giao → hoàn thành → đối soát; thử hủy và kiểm tra tồn hoàn một lần.
3. Quản trị sửa sản phẩm/ảnh, nhập xuất kho, lọc đơn, xem doanh thu và khóa tài khoản. Không dùng tiền/địa chỉ thật trong buổi diễn tập.
4. Thử cửa sổ chat ở góc phải: mở/thu nhỏ, gửi nhiều lượt, xóa cuộc trò chuyện, người khác không xem được đơn. Chạy bộ đánh giá AI theo hướng dẫn dưới, phân biệt kiểm thử chức năng và điểm chất lượng.
5. Sao lưu rồi khôi phục vào cơ sở dữ liệu thử riêng; ghi thời điểm và kết quả. Không coi một tệp backup chưa thử khôi phục là đủ bằng chứng.
6. Chốt báo cáo theo mẫu khoa, ảnh màn hình, sơ đồ và kịch bản [thuyết trình](09-dan-y-thuyet-trinh.md). Không tự điền khảo sát, doanh thu thật hay chữ ký nghiệm thu.

## Sử dụng và trình diễn

Khách tìm sản phẩm → thêm giỏ → nhập thông tin nhận hàng → đặt COD → xem **Đơn của tôi**. Giỏ chưa giữ tồn; chỉ hủy đơn còn chờ xác nhận. Giá và thông tin nhận hàng được chụp vào đơn.

Admin vào **Đơn hàng**, xác nhận đơn rồi nhập hãng/mã vận đơn để bàn giao. Giao thành công và **Đã nhận đủ tiền COD** là hai thao tác riêng. Nếu giao thất bại, nhập lý do rồi chọn giao lại hoặc chuyển hoàn; chỉ hoàn kho sau khi nhận kiện và xác nhận số còn bán được của từng dòng.

Nhập/xuất ở **Kho**, không sửa trực tiếp tồn trên biểu mẫu sản phẩm. Phiếu sai được bù bằng phiếu ngược chiều có lý do. Báo cáo doanh thu dùng ngày hoàn thành, loại phí giao và chưa trừ giá vốn; không đồng nghĩa tiền COD đã thu.

Cấu hình tùy chọn: `SHIPPING_FEE=0`, `PENDING_REMINDER_HOURS=48`; khởi động lại sau khi đổi. Phí mới không thay phí trên đơn đã đặt. Xem [chat với khách của admin](17-chat-khach-hang.md), [chatbot DeepSeek/VSLLM](12-chatbot-gemini.md) và [cách nạp danh mục 50 sản phẩm](../data/README-products.md).

Khi diễn tập, dùng tài khoản và đơn giả lập: đặt → xác nhận → giao thành công → đối soát; thêm một đơn giao thất bại → nhận hoàn để kiểm tra tồn. Mở hai phiên khách/admin riêng để thử gửi/nhận chat. Kiểm tra desktop và chiều rộng 390 px, thao tác bàn phím, thông báo lỗi biểu mẫu và nút mở/thu nhỏ cửa sổ chat. Đây là checklist, không phải tuyên bố các bước đã được nghiệm thu trực quan.

## Đánh giá chatbot có thể chạy lại

Chatbot hiện dùng DeepSeek qua VSLLM; các kết quả [v3](../evaluation/results/2026-11-30-v3/BANG-DANH-GIA.md), [Excel](../outputs/chatbot-v3-20261130/bang-danh-gia-chatbot-v3.xlsx) và [log thô](../evaluation/results/2026-11-30-v3/responses.json) thuộc cấu hình Gemini/Tavily tại tag `chatbot-eval-v3`, không phải kết quả DeepSeek. Giữ nguyên cả các câu lỗi và điểm 23/30 lịch sử.

Kiểm tra các bộ đã khóa bằng `python3 scripts/verify-chatbot-history.py`. Runner cũ nằm ở [evaluation/legacy](../evaluation/legacy/README.md), ngoài Maven; muốn chạy lại dùng checkout riêng tại tag tương ứng và cấu hình cũ. Không dùng lệnh chạy Gemini trong bản DeepSeek hiện tại. Các kiểm thử tự động thông thường dùng phản hồi AI giả lập. Đã có [bộ 30 câu v4 chạy DeepSeek thật ở các nhánh AI](../evaluation/results/2026-12-02-v4/BANG-DANH-GIA.md), kết quả 22/30; [so sánh v3/v4](../evaluation/results/2026-12-02-v4/SO-SANH-V3-V4.md) tách 26 câu cùng rubric và 4 câu thay điều kiện nguồn. Chạy lại bằng `python3 scripts/run-chatbot-v4.py evaluation/results/ten-dot-moi`; không ghi đè kết quả đã lưu.

## Sao lưu và khôi phục thử

MySQL Docker là nguồn dữ liệu đang vận hành. Dùng bộ script Docker, không cần cài MySQL client trên máy:

```bash
bash scripts/backup-mysql-docker.sh .backups/ban-sao-moi.sql
bash scripts/restore-mysql-docker-check.sh .backups/ban-sao-moi.sql
```

Backup không ghi đè tệp có sẵn và giữ ảnh BLOB. Restore chỉ tạo database mới có hậu tố `_restore_check` trong container kiểm thử riêng ở cổng 13306. Không thay schema khi sao lưu; chỉ dùng dump đáng tin cậy. Đối chiếu đơn, tổng tiền, COD, tồn, ảnh và nhật ký sau khôi phục. Chi tiết và cách dừng container thử ở [hướng dẫn MySQL Docker](23-mysql-docker.md#sao-lưu-và-thử-khôi-phục).

Giữ backup và `.runtime/` ngoài Git. Bản H2 trước chuyển vẫn được giữ để đối chiếu; không ghi đè hoặc dùng thay MySQL khi đã phát sinh giao dịch mới.

## Giới hạn đã công bố

Bản này chạy trên một máy và một tiến trình. Session, giới hạn đăng nhập/AI và lịch sử chatbot AI ở bộ nhớ; restart kết thúc phiên và ngữ cảnh AI. Tin nhắn khách–admin và trạng thái hội thoại lưu trong DB, vẫn còn sau khi đăng nhập lại; giới hạn gửi tin nhân viên được tính từ tin đã lưu. DeepSeek qua VSLLM cần Internet và còn hạn mức; nếu không có AI, cửa hàng và tra cứu giá/tồn/đơn vẫn hoạt động. Không cần bật cổng ra Internet để bảo vệ đồ án.

Trạng thái DeepSeek qua VSLLM chỉ cho biết đã cấu hình, không bảo đảm dịch vụ luôn sẵn sàng. Xem phản hồi nguyên văn và kết quả chấm sơ bộ ở [biên bản nghiệm thu](14-nghiem-thu-1.0.0.md). Khi báo cáo điểm AI, nêu rõ Codex hỗ trợ chấm, không phải đánh giá mù bởi người độc lập.

Tham chiếu health/readiness: [Spring Boot Actuator endpoints](https://docs.spring.io/spring-boot/3.5/reference/actuator/endpoints.html).
