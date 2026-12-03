# Bằng chứng bổ sung bảo vệ — 03/12/2026

Đã chuẩn bị log hai khách tranh sản phẩm cuối, p95 năm luồng được sinh viên xác nhận và giải trình mốc Git. Chưa gửi hồ sơ tới giảng viên. Công cụ kiểm thử, chạy đo và soạn báo cáo có hỗ trợ AI Codex.

## 1. Hai khách mua cùng sản phẩm cuối

**Đạt:** test service MySQL cho hai transaction cùng đọc tồn 1 trước barrier; đúng một khách checkout thành công. Test HTTP bổ sung **10/10 lượt đạt** với hai tài khoản và hai phiên đăng nhập riêng. Mỗi lượt: một đơn được tạo, khách còn lại nhận lỗi thiếu hàng, tồn cuối 0; giỏ người thắng được xóa, giỏ người thua giữ 1; chỉ một bút toán SALE có delta -1 và balance_after 0.

Các yêu cầu HTTP dùng CSRF thật. Thông báo thiếu hàng trả HTTP 200 vì trang checkout hiển thị lỗi; không được tính là giao dịch thành công chỉ dựa vào mã 200.

- [Bảng kết quả và phương pháp](verification/defense-20261203/RESULTS.md)
- [Log test service](verification/defense-20261203/service-race-maven.log)
- [Log 10 lượt HTTP, thời điểm gửi/nhận và snapshot DB](verification/defense-20261203/http-races.json)
- [Log test HTTP](verification/defense-20261203/http-maven.log), [kết quả JUnit](verification/defense-20261203/checks.json)

## 2. p95 năm luồng chính

| Luồng | Mẫu đo | Thành công | p95 |
| --- | --- | --- | --- |
| Đăng nhập | 100 | 100 | **94,60 ms** |
| Tìm sản phẩm | 100 | 100 | **17,18 ms** |
| Xem chi tiết sản phẩm | 100 | 100 | **35,54 ms** |
| Thêm vào giỏ | 100 | 100 | **25,36 ms** |
| Đặt hàng COD | 100 | 100 | **53,00 ms** |

p95 là thời gian mà ít nhất 95% mẫu đo của luồng không vượt quá, lấy theo nearest-rank. Với 100 mẫu, sắp tăng rồi lấy mẫu thứ 95. Không trung bình p95 của các worker. Có 10 mẫu làm nóng mỗi luồng trước lượt đo; log giữ cả warmup và mẫu tính điểm. Không loại lỗi để làm đẹp thời gian; lượt này không có lỗi.

Đo HTTP local với 5 worker chạy hành trình tuần tự, mỗi worker 20 hành trình; không phải 5 RPS cố định. Thời gian bao gồm các request và trang kết quả của từng luồng như mô tả trong RESULTS. Không đo tải ảnh/CSS/JS, mạng Internet, render trình duyệt hoặc dịch vụ ngoài.

Backend test dùng Java 25.0.1, Spring Boot 3.5.16 trên macOS 26.0.1 Apple Silicon; MySQL 8.4.13 Docker ở cổng 13306, schema mới riêng, isolation REPEATABLE-READ. Đây là môi trường test, khác ứng dụng Docker vận hành dùng Java 21. Dữ liệu tổng hợp; không tạo đơn trong database vận hành. Giới hạn đăng nhập được tăng **chỉ trong lớp test** từ 20 lên 10.000 yêu cầu/phút/IP để đo xử lý hợp lệ từ cùng localhost; không thay cấu hình bảo mật của ứng dụng đang chạy.

Đây là phép thử ngắn trên máy đã làm nóng, không phải cam kết hiệu năng production hoặc thử tải bền. Chưa có ngưỡng nghiệm thu p95 được cung cấp; bảng chỉ báo số đo.

[500 mẫu đo và 50 mẫu warmup](verification/defense-20261203/latency-samples.json) · [Metadata](verification/defense-20261203/http-metadata.json) · [Công thức, kết quả và SHA-256](verification/defense-20261203/summary.json).

## 3. Giải thích tag ngày 29/11 và commit báo cáo

Tên chính xác trong Git là **`progress-2026-11-29`**, không phải `progress-29-11-2026`.

| Mốc | SHA đầy đủ | Ý nghĩa |
| --- | --- | --- |
| Commit nền 28/10 | `74c27bb1a102e18d635c2612adf7b500454bce29` | Mốc trước đợt cập nhật, dùng so sánh |
| Đối tượng tag có chú thích | `1289ff789f846a7e3bea224a0552da1e65189fec` | Metadata của tag, **không phải commit** |
| Commit đích của tag | `8edef4adf27b817297780141479ff2df4490e99a` | Mã và báo cáo kiểm chứng ngày 29/11 lúc 23:02 |
| Commit sửa báo cáo sau đó | `308dbe2b24c0412d84a4d426b5be7651c3834214` | Dọn tài liệu, cập nhật trạng thái báo cáo lúc 23:28 ngày 29/11 |
| `main` trên GitHub tại lúc đối chiếu 03/12 | `62b941970c75c03713130aa109c69c9daa09502c` | Nhánh tiếp tục có commit sau tag |

**Kết luận:** tại thời điểm kiểm tra, tag local và GitHub cùng trỏ tới `8edef4a`. Khác biệt trong báo cáo xuất phát từ việc dùng commit nền, SHA đối tượng tag và bản báo cáo mới trên nhánh `main` cho các mục đích khác nhau nhưng chưa phân biệt đủ rõ. Báo cáo hiện tại đã sửa bảng mốc và thêm đính chính; giữ nguyên tag lịch sử.

`git diff progress-2026-11-29 308dbe2 -- src/main pom.xml` không có khác biệt: lần dọn tài liệu không thay mã ứng dụng. Riêng báo cáo 26 có thay đổi trạng thái bàn giao và thêm giải thích dọn tệp. Điều này không có nghĩa toàn bộ mã trên `main` ngày 03/12 giống tag 29/11.

- [Báo cáo tại commit đích tag](https://github.com/ViTrung217/SuniCofffee/blob/8edef4adf27b817297780141479ff2df4490e99a/docs/26-cap-nhat-tien-do-20261129.md)
- [Báo cáo tại commit dọn tài liệu](https://github.com/ViTrung217/SuniCofffee/blob/308dbe2b24c0412d84a4d426b5be7651c3834214/docs/26-cap-nhat-tien-do-20261129.md)
- [Đối chiếu Git local/remote đã lưu](verification/defense-20261203/git-audit.json)

Các lệnh kiểm tra chỉ đọc:

```bash
git cat-file -t progress-2026-11-29
git rev-parse progress-2026-11-29
git rev-parse 'progress-2026-11-29^{commit}'
git ls-remote origin 'refs/tags/progress-2026-11-29*'
git log --oneline progress-2026-11-29..main -- docs/26-cap-nhat-tien-do-20261129.md
git diff progress-2026-11-29 308dbe2 -- src/main pom.xml
```

Có thể giải trình với giảng viên: “Em đã ghi chưa rõ giữa commit nền 28/10, đối tượng tag và commit của bản báo cáo cập nhật sau đó. Tag `progress-2026-11-29` trỏ đến commit `8edef4a`; `1289ff7` là SHA của đối tượng tag có chú thích. Báo cáo tiếp tục được chỉnh tài liệu ở commit `308dbe2`, nên bản trên nhánh main khác bản trong tag. Em đã bổ sung SHA đầy đủ và liên kết cố định để đối chiếu, giữ nguyên tag lịch sử.”

## 4. Mã thực sự được đo và bộ nộp

Các log 03/12 được chạy trên **working tree có thay đổi chưa commit**, nền `62b9419`; không phải mã nguyên trạng ở tag 29/11 hoặc HEAD. [source.patch](verification/defense-20261203/source.patch) và [source-manifest.json](verification/defense-20261203/source-manifest.json) lưu mã nguồn chính xác, SHA từng tệp và commit nền. Không gán bằng chứng mới cho commit cũ. Chưa commit/push các bổ sung của đợt này.

Công cụ mới: [DefenseEvidenceIT.java](../src/test/java/vn/sunicoffee/DefenseEvidenceIT.java), [collector](../scripts/collect-defense-evidence.py), [renderer](../scripts/report-defense-evidence.py). Test opt-in, không gọi AI hoặc tạo giao dịch ngân hàng. Bộ ZIP gồm báo cáo này, bản đính chính báo cáo tiến độ, log, snapshot và công cụ; không chứa `.env`, mật khẩu database hoặc key API.
