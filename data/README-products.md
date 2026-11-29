# Danh mục sản phẩm phục vụ đồ án

**Chủ dự án đã chốt sử dụng bộ dữ liệu triển khai ngày 28/10/2026.** Nguồn gốc biên soạn bên dưới được giữ để truy xuất; lượt tối ưu giao diện không thay tên, giá, tồn hoặc lịch sử.

Bản dữ liệu hiện tại: **29/11/2026**, tệp [products.json](products.json). Gồm **50 sản phẩm / 4 nhóm**, giữ nội dung danh mục chốt ngày 28/10 và chuẩn hóa mã ngày 29/11.

SKU dùng dạng `CF-001`, `MC-001`, `BR-001`, `OD-001`. Flyway V13 bỏ chuỗi `demo` không phân biệt hoa/thường trong SKU sản phẩm và chi tiết đơn hàng, đồng thời kiểm tra mã trùng hoặc rỗng trước khi ghi. ID số và các khóa ngoại giữ nguyên. Ảnh dùng tên tương ứng như `cf-001.png`. Việc đổi mã không thay đổi nguồn gốc mô phỏng của dữ liệu.

| Nhóm | Số lượng | Nội dung bổ sung |
| --- | ---: | --- |
| Cà phê | 14 | Hạt, xay sẵn, các mức rang, Arabica/Robusta/phối trộn, túi lọc treo, bộ quy cách nhỏ |
| Máy pha | 8 | Cầm tay, để bàn, nhỏ giọt, viên nén, bán tự động |
| Dụng cụ pha | 17 | Phin, phễu, cối xay, French press, cold brew, ấm rót, cân, giấy lọc, ca sữa, chổi, hũ |
| Phụ kiện cà phê phượt | 11 | Cốc, túi, bộ phụ kiện, bình mang đồ uống, cốc gấp, hộp chia hạt, thảm, khăn |

<a id="nguon-va-pham-vi"></a>

## Nguồn và phạm vi

Đây là **dữ liệu do dự án biên soạn để mô phỏng danh mục**, không phải kết quả khảo sát cửa hàng hoặc catalogue của nhà sản xuất. `source_ref` trỏ về tài liệu này; `source_url` để `null` vì chưa có nguồn sản phẩm thực tế. Không coi đường dẫn này là chứng cứ xác minh thông số hãng.

Tên, giá, tồn ban đầu và thuộc tính của các SKU trong danh mục này là giả lập. Quy cách mới (khối lượng, dung tích, số món) được ghi rõ là giả lập; các thông số chưa biết như công suất, áp suất, khả năng giữ nhiệt, tính tương thích, xuất xứ và bảo hành được ghi là chưa xác minh. Không gán các SKU này cho Wacaco, HARIO hoặc thương hiệu thật.

Mỗi mô tả có phần giới thiệu, quy cách/thông tin, gợi ý sử dụng và bảo quản/lưu ý. Nguồn được lưu trong `source_ref`. Gợi ý chung không thay thế tài liệu đúng model. Toàn bộ 50 sản phẩm có ảnh AI riêng; SVG theo nhóm chỉ còn là tài nguyên dự phòng. Mô tả luôn được xuất bằng `th:text`, không chạy HTML nhập vào.

Kho tri thức và bộ đánh giá chatbot v1 vẫn giữ nguyên. Chatbot nhận mô tả/giá/tồn qua danh mục công khai; thông tin giả lập không biến thành thông số đã được hãng xác nhận. Khi có hàng thật, dùng [cấu trúc thu thập dữ liệu xác minh](catalog/README.md).

## Bổ sung danh mục đã chốt lên 50 sản phẩm

Theo yêu cầu ngày 28/10/2026, thêm 14 SKU có ảnh riêng; 36 bản ghi gốc trong JSON được giữ nguyên. [Danh sách và bằng chứng](../docs/22-danh-muc-50-san-pham.md), [prompt/manifest ảnh mới](../output/product-images/catalog-50/manifest.json).

Với database đang dùng, dừng ứng dụng và sao lưu H2 trước khi chạy một lần:

```bash
mvn -B verify
bash scripts/run-local.sh --app.catalog.add-missing=true
```

`add-missing` chỉ thêm SKU còn thiếu và nhật ký tồn đầu; không cập nhật bất kỳ trường nào của sản phẩm đã tồn tại. Chạy lặp không tạo trùng hoặc cộng thêm tồn. Sau khi kiểm tra xong, dừng và chạy lại `bash scripts/run-local.sh` không kèm cờ nhập. Profile local vẫn không tự seed danh mục hoặc hoạt động.

## Nạp hoặc làm mới mô tả theo tệp dữ liệu (chủ động riêng)

Mặc định khởi động **không tự nạp** dữ liệu. Với DB trống, profile `demo` có thể tạo toàn bộ danh mục theo cơ chế seed hiện có.

Với DB đang dùng, dừng phiên ứng dụng hiện tại bằng Ctrl+C, sao lưu DB khi đã dừng, rồi chạy một lần:

```bash
mvn -B verify
bash scripts/run-local.sh --app.catalog.refresh-sample=true
```

Sau khi kiểm tra xong, Ctrl+C và chạy lại bình thường:

```bash
mvn spring-boot:run
```

Không lưu cờ `app.catalog.refresh-sample=true` vào cấu hình thường trực. Lần chủ động nhập lại sẽ cập nhật mô tả SKU mẫu theo tệp dữ liệu, nên có thể thay phần mô tả mẫu đã chỉnh tay.

Quy tắc nhập:

- SKU mẫu đã có: chỉ cập nhật mô tả; giữ ID, tên, giá, tồn, danh mục, ảnh và trạng thái bán. Liên kết đơn hàng giữ nguyên.
- SKU mẫu chưa có: thêm sản phẩm và ghi nhật ký tồn đầu tương ứng; chạy lại không cộng tồn hoặc tạo thêm SKU trùng.
- Sản phẩm ngoài danh mục mẫu: giữ nguyên dữ liệu.
- Không xóa tài khoản, giỏ hàng, đơn hàng hoặc nhật ký cũ; toàn bộ lần nhập nằm trong một giao dịch.

Nếu thay giá/tồn trong JSON rồi nhập lại, giá/tồn của SKU đã có **không** đổi. Dùng quản trị sản phẩm và nghiệp vụ nhập/xuất kho để thay đổi số liệu hiện hành.

## Xác nhận sử dụng ngày 15/10/2026

Chủ dự án đã xác nhận và đồng ý sử dụng toàn bộ danh mục mặc định cho đồ án. Đây là phê duyệt dữ liệu dự án, không thay đổi nguồn gốc biên soạn thành khảo sát hàng thực tế. Đã bổ sung 24 ảnh AI riêng, đủ ảnh cho 36 SKU. Xem [manifest ảnh mới](../output/product-images/cream-v2/manifest.json).
