# Báo cáo cập nhật tiến độ SuniCoffee — hạn 05/12/2026

| Thông tin | Nội dung |
| --- | --- |
| Sinh viên | Vi Hoàng Trung — MSSV 2251162192 — lớp 64HTTT4 (theo mô tả repository) |
| Đề tài | Website kinh doanh cà phê và dụng cụ pha chế SuniCoffee |
| Ngày cập nhật | **29/11/2026**, múi giờ Việt Nam (`Asia/Ho_Chi_Minh`) |
| Hạn nộp báo cáo | **05/12/2026** |
| Repository canonical | **https://github.com/ViTrung217/SuniCofffee** |
| URL clone | `https://github.com/ViTrung217/SuniCofffee.git` |
| Nhánh | `main` |
| Commit nền ngày 28/10 | `74c27bb1a102e18d635c2612adf7b500454bce29` |
| Mốc bản cập nhật này | Tag **`progress-2026-11-29`** → commit **`8edef4adf27b817297780141479ff2df4490e99a`** |
| Bản tài liệu sau dọn dẹp 29/11 | Commit **`308dbe2b24c0412d84a4d426b5be7651c3834214`**; khác mốc kiểm chứng chức năng ở trên |
| Phiên bản ứng dụng / schema | SuniCoffee `1.0.0`, Flyway đến **V13** |
| Trạng thái bàn giao | Mốc kiểm chứng chức năng: tag `progress-2026-11-29`; bản tài liệu sau dọn dẹp theo nhánh `main` của repo canonical. Báo cáo chưa được gửi lên hệ thống nộp bài. |

## 1. Tiến độ sau 28/10 và phần tham gia thực tế

Theo xác nhận của sinh viên ngày 29/11/2026, **từ sau 28/10 đến trước đợt làm việc hôm nay chưa có công việc bổ sung**. Khi bắt đầu đợt cập nhật, commit gần nhất ở local và `origin/main` là `74c27bb` ngày 28/10. Hai báo cáo 24 và 25 đã tồn tại trong thư mục làm việc nhưng chưa nằm trong commit; chúng là tài liệu tổng hợp hiện trạng cũ, không chứng minh đã phát triển thêm chức năng sau 28/10.

Đợt 29/11 thực hiện theo yêu cầu của sinh viên: bỏ chuỗi `demo/DEMO` khỏi mã dữ liệu sản phẩm, thống nhất địa chỉ repository và lập báo cáo tiến độ có ngày, mốc mã nguồn, môi trường và bằng chứng.

| Người tham gia | Phần thực hiện trong đợt 29/11 |
| --- | --- |
| Sinh viên | Nêu yêu cầu chỉnh sửa, xác định ba đầu việc cần hoàn tất và xác nhận trung thực tình trạng chưa làm thêm sau 28/10. |
| Công cụ AI Codex hỗ trợ | Rà mã và dữ liệu; viết migration, cập nhật danh mục/ảnh/mã sử dụng SKU; bổ sung kiểm thử; chạy kiểm chứng; đối chiếu URL GitHub và soạn báo cáo. |

Các chỉnh sửa kỹ thuật trong đợt này được khai báo là **có hỗ trợ AI**. Báo cáo không ghi các phần do công cụ thực hiện thành phần sinh viên tự lập trình độc lập. Những chức năng bán hàng, thanh toán, chat và chuyển MySQL đã có từ trước tiếp tục được dẫn chiếu ở báo cáo mốc 28/10, không tính lại thành tiến độ mới.

## 2. Kết quả cập nhật mã dữ liệu

ID chính của sản phẩm là số, ví dụ `products.id = 1`; phần có chữ `DEMO` là mã nghiệp vụ `sku`. Đợt này đổi SKU tại chỗ, ví dụ:

| Mã trước | Mã hiện tại |
| --- | --- |
| `DEMO-CF-001` | `CF-001` |
| `DEMO-MC-001` | `MC-001` |
| `DEMO-BR-001` | `BR-001` |
| `DEMO-OD-001` | `OD-001` |

Đã hoàn thành:

- Thêm [migration V13](../src/main/java/db/migration/V13__remove_demo_from_product_skus.java) xử lý `demo` không phân biệt hoa/thường, kiểm tra mã trùng hoặc không hợp lệ trước khi cập nhật. Các thay đổi dữ liệu nằm trong giao dịch.
- Chuyển **50 SKU sản phẩm** và **75 SKU chụp trong chi tiết đơn hàng** trên MySQL đang dùng. Mã trong đơn được chuẩn hóa từ chính giá trị lịch sử của dòng đơn, không thay bằng SKU hiện tại nếu sản phẩm từng đổi mã.
- Giữ nguyên ID số, khóa ngoại, tài khoản, giỏ hàng, tên/mô tả, giá, tồn kho, ảnh tải lên, đánh giá, yêu thích và lịch sử giao dịch. Trường `products.version` tăng một lần cho mỗi SKU đổi để bảo vệ việc sửa đồng thời.
- Đổi tệp danh mục thành [data/products.json](../data/products.json); cập nhật 50 đường dẫn/tên ảnh tĩnh như `demo-cf-001.png` → `cf-001.png`. Nội dung byte của cả 50 ảnh giữ nguyên.
- Cập nhật bộ nhập danh mục, bộ nạp hoạt động mẫu, nhận diện danh mục trong giao diện và chatbot để dùng SKU mới. Tập 50 SKU vẫn được nhận diện là dữ liệu dự án biên soạn, không coi việc đổi mã là xác minh hàng hóa thực tế.
- Thêm [kiểm thử nâng cấp SKU](../src/test/java/vn/sunicoffee/SkuMigrationUpgradeTest.java) và [công cụ đối chiếu dữ liệu](../scripts/verify-sku-migration.py).

Sau nâng cấp và khởi động lại, quét **12 cột định danh dạng chuỗi** trong database vận hành (SKU, mã danh mục, mã thanh toán/vận đơn, token và khóa dữ liệu) không còn bản ghi có `demo/DEMO`. ID số không cần đánh lại.

Các migration cũ, ca kiểm thử dữ liệu cũ, profile `demo` và tài liệu lịch sử vẫn có thể chứa từ này để mô tả cách chuyển đổi hoặc chế độ chạy. Bản sao lưu trước nâng cấp được giữ nguyên để khôi phục khi cần. Nguồn gốc mô phỏng của danh mục tiếp tục được ghi tại [tài liệu dữ liệu](../data/README-products.md).

## 3. Thống nhất repository canonical

GitHub API trả về `full_name = ViTrung217/SuniCofffee` và repository ID **1415398305**. Các URL dùng `SunniCofffee`, `SuniCofffee` hoặc `sunicofffee` đều được kiểm tra và trả cùng ID. URL cũ của Git remote có thêm chữ `n` trong `SunniCofffee`; đây còn là khác biệt tên cũ được chuyển hướng, không chỉ là chữ hoa/thường.

Canonical được chọn theo `html_url` GitHub trả về: **https://github.com/ViTrung217/SuniCofffee**. Đã cập nhật `origin`, công bố trong README và dùng cùng địa chỉ trong báo cáo. Cách viết chính xác là **`SuniCofffee`** (một `n`, ba `f`, chữ `S` và `C` viết hoa).

Bằng chứng: [repository.json](verification/progress-20261129/repository.json). Những URL cũ còn trong kết quả kiểm chứng lịch sử là dấu vết của thời điểm thu thập; canonical cho mọi liên kết bàn giao mới là địa chỉ ở trên.

## 4. Môi trường thực hiện và kết quả kiểm chứng

| Thành phần | Môi trường đợt 29/11 |
| --- | --- |
| Máy thực hiện | macOS 26.0.1, Apple Silicon (`aarch64`) |
| Build và kiểm thử | OpenJDK 25.0.1, Maven 3.9.9; `pom.xml` đặt Java release 21 |
| Ứng dụng đang chạy | Docker, Eclipse Temurin JRE 21.0.13, Spring Boot 3.5.16, profile `mysql` |
| CSDL vận hành | MySQL 8.4.13, `sunicoffee`, cổng máy chủ `3307` |
| CSDL kiểm thử riêng | H2 bộ nhớ; MySQL `sunicoffee_test`, cổng `13306`; bản sao nâng cấp `sunicoffee_sku_20261129_restore_check` |
| Địa chỉ ứng dụng | http://127.0.0.1:8080 |
| Schema | Flyway V1–V13; giữ nguyên migration V1–V12 |

| Kiểm chứng thực hiện ngày 29/11 | Kết quả | Bằng chứng |
| --- | --- | --- |
| Maven `clean verify`, cấu hình H2 | 178 kiểm thử, 0 lỗi, 0 thất bại, 0 bỏ qua | [h2-tests.json](verification/progress-20261129/h2-tests.json) |
| Maven `verify`, cấu hình MySQL kiểm thử | 178 kiểm thử, 0 lỗi, 0 thất bại, 0 bỏ qua | [mysql-tests.json](verification/progress-20261129/mysql-tests.json) |
| Nâng cấp trên bản sao MySQL từ backup | 50 sản phẩm + 75 chi tiết đơn; đối chiếu đạt | [mysql-dry-run.json](verification/progress-20261129/mysql-dry-run.json) |
| Nâng cấp MySQL vận hành | Đạt; bảo toàn 19 bảng nghiệp vụ và 11 bộ đếm ID theo phạm vi trường được giữ | [mysql-applied.json](verification/progress-20261129/mysql-applied.json) |
| Sau khởi động lại ứng dụng | Dữ liệu tiếp tục khớp; V13 chỉ áp dụng một lần | [mysql-after-restart.json](verification/progress-20261129/mysql-after-restart.json) |
| Danh mục/ảnh nguồn | 50 SKU duy nhất; nội dung danh mục giữ nguyên ngoài mã, đường dẫn và metadata; 50 ảnh giữ nguyên byte | [catalog.json](verification/progress-20261129/catalog.json) |
| HTTP trên ứng dụng thực | Readiness `UP`; 50 trang sản phẩm và 50 ảnh trả HTTP 200; tìm `CF-001` đúng | [http.json](verification/progress-20261129/http.json) |
| Bộ tri thức/đánh giá đã khóa | Script kiểm tra đạt: 55 mục, 14 nguồn, 30 câu, 10 khóa SHA-256 | [environment.json](verification/progress-20261129/environment.json) |

Các lớp kiểm thử nâng cấp chỉ định H2 trong mã vẫn chạy H2 ở cả hai lượt Maven. Khả năng nâng cấp dữ liệu có sẵn trên MySQL được kiểm chứng riêng bằng bản sao và database vận hành như các dòng trên. Các kết quả trên được chạy trong đợt này, không lấy lại số liệu 28/10 để gắn ngày mới.

Trước khi ghi dữ liệu đã tạo bản sao SQL tại `.backups/before-sku-normalization-20261129.sql`. Công cụ đối chiếu so sánh số dòng và SHA-256 toàn bộ trường được giữ ở 19 bảng; SKU và phiên bản bản ghi được kiểm tra riêng theo quy tắc chuyển đổi. File chứa bí mật, dữ liệu tài khoản và bản sao SQL không được đưa vào Git. Thông tin build và SHA-256 của JAR nằm trong [environment.json](verification/progress-20261129/environment.json).

Flyway vẫn có cảnh báo về mức phiên bản MySQL đã được nhà phát triển thư viện kiểm chứng; migration và kiểm thử thực tế ở môi trường nêu trên đều đạt. Đợt này không thực hiện nghiệm thu giao dịch SePay thật, gửi email SMTP, đăng nhập Google thật hoặc đánh giá Gemini có tính phí.

## 5. Nội dung bàn giao và mốc mã nguồn

Tài liệu nộp cập nhật là **báo cáo này**, kèm liên kết repo canonical, tag `progress-2026-11-29` và [thư mục bằng chứng](verification/progress-20261129/). Tag đánh dấu bộ mã nguồn và báo cáo của đợt 29/11; commit nền để so sánh là `74c27bb1a102e18d635c2612adf7b500454bce29`.

Kiểm tra mốc ở máy local:

```bash
git remote get-url origin
git rev-parse progress-2026-11-29^{commit}
git log --oneline 74c27bb..progress-2026-11-29
git diff --stat 74c27bb..progress-2026-11-29
```

Tra cứu [mã nguồn tại tag kiểm chứng](https://github.com/ViTrung217/SuniCofffee/tree/progress-2026-11-29) và [báo cáo hiện tại trên nhánh main](https://github.com/ViTrung217/SuniCofffee/blob/main/docs/26-cap-nhat-tien-do-20261129.md). Các JSON bằng chứng giữ trạng thái tại lúc đo, trước khi đồng bộ GitHub. Việc gửi báo cáo qua kênh giảng viên quy định chưa được thực hiện.

Sau mốc kiểm chứng, theo yêu cầu chủ dự án, đã dọn các tệp kiểm tra trung gian, gộp hồ sơ ảnh vào `data/image-manifest.json`, rút gọn trang tình trạng và bỏ báo cáo 25 trùng nội dung. Bằng chứng cũ vẫn tra được tại commit `8edef4a`; báo cáo 25 chưa theo dõi trong Git được sao lưu riêng ở máy local trước khi bỏ. Bộ 30 câu, hai đợt chấm chatbot, mã ứng dụng và dữ liệu vận hành được giữ nguyên trong lần dọn dẹp.

## Đính chính cách đọc mốc Git — 03/12/2026

Tag có chú thích `progress-2026-11-29` có SHA đối tượng tag `1289ff789f846a7e3bea224a0552da1e65189fec`, trỏ tới **commit mã nguồn `8edef4adf27b817297780141479ff2df4490e99a`**. SHA tag không phải SHA commit. `74c27bb1a102e18d635c2612adf7b500454bce29` trong bảng là commit nền ngày 28/10 để so sánh, không phải đích tag.

Báo cáo tiếp tục được sửa tại commit `308dbe2b24c0412d84a4d426b5be7651c3834214` lúc 23:28 ngày 29/11, sau commit kiểm chứng lúc 23:02. Thay đổi cập nhật trạng thái bàn giao và giải thích việc dọn tài liệu; `src/main` và `pom.xml` không thay đổi giữa hai mốc đó. Bởi vậy báo cáo trên `main` và báo cáo bên trong tag có nội dung khác nhau. Cách ghi trước đây dùng liên kết `main` nhưng chưa ghi rõ SHA đích tag, dễ gây nhầm mốc.

Đối chiếu local/GitHub ngày 03/12 cho cùng tag object và commit đích. Đợt giải trình này không di chuyển hoặc tạo lại tag. Dùng [báo cáo cố định tại mốc kiểm chứng](https://github.com/ViTrung217/SuniCofffee/blob/8edef4adf27b817297780141479ff2df4490e99a/docs/26-cap-nhat-tien-do-20261129.md) và [báo cáo sau dọn tài liệu](https://github.com/ViTrung217/SuniCofffee/blob/308dbe2b24c0412d84a4d426b5be7651c3834214/docs/26-cap-nhat-tien-do-20261129.md) để phân biệt hai bản.

Xem [giải trình và bằng chứng mới](30-bang-chung-bao-ve-20261203.md), [kết quả Git chỉ đọc](verification/defense-20261203/git-audit.json). Số liệu kiểm thử 03/12 nằm ở báo cáo riêng, không gắn lại vào tag 29/11.
