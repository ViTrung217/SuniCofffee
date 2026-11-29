# Dữ liệu SuniCoffee

Danh mục hiện có **50 sản phẩm thuộc 4 nhóm**, dùng SKU đã chuẩn hóa ngày 29/11/2026. Tên, giá, tồn và quy cách phục vụ đồ án, chưa được cửa hàng xác nhận.

- [Danh mục mẫu, nguồn mô tả và cách nạp](README-products.md): giải thích `products.json`, ảnh minh họa và quy tắc giữ dữ liệu cũ khi nhập bổ sung.
- [Mẫu thu thập dữ liệu thật](catalog/README.md): cấu trúc, validator, nguồn xác minh và chính sách cần bổ sung; nhập qua quản trị sau khi kiểm tra.
- [Hồ sơ tạo ảnh AI](image-manifest.json): gộp prompt và metadata của các đợt tạo ảnh sản phẩm/banner; ảnh sử dụng nằm trong `src/main/resources/static/images/`.
- [Kho tri thức chatbot đã khóa](knowledge/README.md): tách khỏi danh mục mẫu và bộ câu hỏi đánh giá; không sửa dữ liệu v1 để khớp câu trả lời mới.

Không đưa database local, khóa API hoặc dữ liệu khách hàng vào Git.
