# Tái lập bản bàn giao — 04/12/2026

Repository canonical: https://github.com/ViTrung217/SuniCofffee. Lấy **SHA commit bàn giao được gửi kèm**, không dùng mặc định tag 29/11. Không cần chuyển `.env`, API key hoặc database của sinh viên để chạy kiểm thử tự động và tái lập phép đo mua hàng.

## 1. Lấy đúng mã và môi trường

```bash
git clone https://github.com/ViTrung217/SuniCofffee.git
cd SuniCofffee
git checkout <SHA_COMMIT_BAN_GIAO>
git rev-parse HEAD
```

Thay `<SHA_COMMIT_BAN_GIAO>` bằng SHA trong tin nhắn bàn giao. SHA xác định nội dung mã, kiểm thử và tài liệu; `main` có thể thay đổi về sau. Cần Git, JDK 21 trở lên (pom đặt release 21), Maven 3.9.x, Python 3.9 trở lên, Node.js 20 trở lên và Docker Compose v2. Lượt gốc dùng macOS Apple Silicon, JDK 25.0.1, Maven 3.9.9; CI cấu hình JDK 21. Cần mạng để tải dependency/image ở lần chạy đầu.

## 2. Kiểm tra bộ câu và chức năng bằng H2

Chạy tại thư mục gốc bằng Terminal mới, không đặt biến kết nối database vận hành:

```bash
python3 scripts/verify-chatbot-history.py
python3 scripts/verify-chatbot-v4.py
python3 scripts/verify-chatbot-v5.py
python3 scripts/test-configure-sepay.py
python3 scripts/test-configure-google.py
node scripts/test-payment-lifecycle.mjs
node scripts/test-storefront-lifecycle.mjs
mvn -B -Ddebug=false clean verify
```

Test tự sử dụng profile `test`, H2 bộ nhớ, dữ liệu tổng hợp và mock dịch vụ ngoài khi cần; không dùng API trả phí. Các runner `*IT` gọi thật chỉ chạy khi chỉ định, không nằm trong lượt Maven thường. Báo cáo JUnit ở `target/surefire-reports`; `BUILD SUCCESS` là kết quả test phần mềm, không đồng nghĩa tất cả câu chatbot đều trả lời đúng.

## 3. Tái lập hai khách tranh hàng và p95 bằng MySQL

Mở Docker trước. Trên máy mới, tạo bí mật riêng bằng helper; không sao chép mật khẩu của sinh viên:

```bash
python3 scripts/setup-mysql.py
python3 scripts/collect-defense-evidence.py docs/verification/defense-new-run
python3 scripts/report-defense-evidence.py docs/verification/defense-new-run
```

Tên thư mục kết quả phải chưa tồn tại. Collector khởi động `mysql-test` trên cổng 13306, tạo hai schema mới có tiền tố `sunicoffee_defense_`, rồi chạy test service tranh tồn và test HTTP thật. Nó không tạo đơn vào database vận hành ở cổng 3307. Mật khẩu đọc từ `.runtime/docker/mysql-password` và chỉ truyền vào môi trường tiến trình con. Maven được tìm trong PATH; đường dẫn fallback chỉ dành cho máy của sinh viên.

Kết quả gồm `RESULTS.md`, `http-races.json`, `latency-samples.json`, metadata, log Maven và dấu vết mã đã chạy. Với checkout sạch, `source.patch` có thể rỗng: chỉ checkout `base_commit` là đủ. Nếu có thay đổi nguồn, áp dụng patch lên commit nền trong một bản sao riêng để phục dựng. Các test cố ý tạo dữ liệu; không sửa URL datasource sang database cần giữ.

Phép đo: 10 lượt hai khách; 5 worker × 20 hành trình, 100 mẫu/luồng; mỗi worker làm nóng 2 hành trình trước đó. Các luồng: đăng nhập, tìm sản phẩm, xem chi tiết, thêm giỏ, đặt COD. p95 tính nearest-rank trên toàn bộ mẫu đo. Giới hạn đăng nhập được nâng chỉ trong lớp test để tránh chặn localhost, vẫn giữ CSRF/BCrypt/phiên thật. Xem phạm vi chi tiết trong RESULTS; không coi là p95 production.

Sau khi lấy kết quả có thể dừng database test:

```bash
docker compose --profile test stop mysql-test
```

Dữ liệu MySQL test dùng tmpfs, có thể mất khi dừng; giữ thư mục kết quả để đối chiếu. Số mili giây thay đổi theo máy và tải; tái lập nghĩa là chạy lại được quy trình và kiểm tra nghiệp vụ, không bảo đảm số p95 giống từng chữ số.

## 4. Đối chiếu hoặc chạy lại chatbot v5

Bảng lịch sử: [26/30 đúng](../evaluation/results/2026-12-02-v5/BANG-DANH-GIA.md), [log](../evaluation/results/2026-12-02-v5/responses.json). Có 8 câu gọi VSLLM thật, 4 timeout; không thay log hay nâng điểm để bàn giao. Các khóa câu hỏi/fixture/rubric và runner nằm trong `evaluation/chatbot/v5/LOCK.json`.

Không cần key để xem log và kiểm tra khóa. Chạy lại AI thật cần **key riêng của người chạy** và có thể dùng hạn mức; cấu hình `VSLLM_API_KEY` ở môi trường hoặc `.env` local theo `.env.example`, không commit key. Nếu dùng `.env`, chạy `setup-mysql.py` trước để Compose có các file cấu hình local cần thiết.

```bash
python3 scripts/run-chatbot-v5.py evaluation/results/v5-new-run
```

Runner tạo log mới và không ghi đè lượt trước. Cần chấm ngữ nghĩa từng câu theo rubric đã khóa để tạo `grading.json`; collector không tự tạo điểm Đúng/Sai. Sau khi có phiếu chấm hợp lệ:

```bash
python3 scripts/report-chatbot-v5.py evaluation/results/v5-new-run
```

V5 chạy service và API thật với repository/principal tổng hợp, không phải HTTP/database vận hành. Kết quả AI không tất định và phụ thuộc dịch vụ/hạn mức. Những file ghi ngày 02/12, 03/12 là bằng chứng lịch sử, không phải kết quả mới ngày bàn giao.

## 5. Quan hệ với log cũ và tag 29/11

Mã ứng dụng bàn giao giữ nguyên mã đã đo v5 và kiểm thử bảo vệ; manifest của từng lượt cho phép so SHA từng file. Collector bảo vệ được sửa riêng phần ghi trạng thái có/không bản vá để không báo nhầm checkout sạch là có thay đổi; renderer bỏ ngày cố định và hướng dẫn không áp dụng patch rỗng. Không thay nghiệp vụ hoặc log cũ vì chỉnh sửa này.

Những báo cáo cũ ghi “chưa commit/push” mô tả trạng thái tại thời điểm đo. Commit bàn giao đưa mã và bằng chứng đó lên repository để người nhận lấy lại được. Snapshot cũ vẫn chỉ tới commit nền `62b9419` cộng patch; không sửa snapshot thành SHA mới hoặc giả đã đo ở một commit chưa tồn tại lúc đó.

Tag `progress-2026-11-29` giữ đích `8edef4adf27b817297780141479ff2df4490e99a`. Đọc [giải trình mốc Git](30-bang-chung-bao-ve-20261203.md). Các ZIP cũ vẫn là bản lưu tại ngày tạo; để lấy mã bàn giao đầy đủ, ưu tiên checkout SHA mới được gửi.

Phạm vi đóng góp được giữ đúng: thay đổi, kiểm thử và tài liệu có hỗ trợ AI Codex. Chưa gửi hồ sơ lên hệ thống của giảng viên thay cho sinh viên.

## 6. Kiểm chứng ngày bàn giao

Bản xuất chỉ chứa tệp chuẩn bị commit đã chạy **240 test H2 và 240 test với cấu hình MySQL riêng**, không lỗi/thất bại/bỏ qua. Những lớp migration chỉ định H2 trong mã vẫn chạy H2 ở cả hai lượt. Các kiểm tra khóa v1–v5, helper cấu hình và lifecycle JavaScript đều đạt. Không dùng API trả phí trong lượt kiểm tra này.

[Bảng kiểm tra](verification/handoff-20261204/checks.json), [log H2](verification/handoff-20261204/h2-maven.txt), [log MySQL](verification/handoff-20261204/mysql-maven.txt), [SHA mã được kiểm thử](verification/handoff-20261204/source-sha256.json). Dữ liệu cấu hình local và nội dung ZIP/XLSX được kiểm tra trước bàn giao; xem [phạm vi quét bí mật](verification/handoff-20261204/secret-scan.json).

Đã clone mới commit `bb7f1db42cf96493198d34b356cfafb6a2f2d232` và chạy lại collector/renderer bảo vệ. Checkout sạch trước/sau chạy, patch nguồn rỗng; 10 lượt tranh mua và cả 500 mẫu đo đều thành công. [Bằng chứng clone](verification/handoff-20261204/reproduced/clone-proof.json), [kết quả chạy lại](verification/handoff-20261204/reproduced/RESULTS.md). Lượt này chỉ bổ sung kết quả mới; giữ nguyên số đo 03/12. Commit ghi nhận kiểm chứng tiếp theo chỉ thêm tài liệu/log và quy tắc theo dõi log, không đổi mã ứng dụng/kiểm thử/công cụ đã xác nhận.
