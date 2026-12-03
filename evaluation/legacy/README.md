# Các bộ chạy đánh giá lịch sử

Mã Java được giữ nguyên byte từ trước khi chuyển chatbot sang DeepSeek/VSLLM, nằm ngoài `src/test` để không gọi lại Gemini/Tavily khi build hiện tại. Các LOCK và kết quả v1–v3 không bị sửa, không phải kết quả đánh giá DeepSeek.

Kiểm tra cả hàm băm và quy tắc của ba bộ bằng `python3 scripts/verify-chatbot-history.py`. Công cụ dựng lại đường dẫn gốc trong thư mục tạm rồi chạy các verifier đã khóa; không dùng key, không gọi mạng.

Muốn tái hiện bộ chạy cũ, dùng checkout riêng tại tag lịch sử tương ứng (v3: `chatbot-eval-v3`). Không chép các runner này vào chatbot hiện tại. `ChatFixtureBackend` trong bộ test hiện tại chỉ tái sử dụng dữ liệu giả lập, không gọi nhà cung cấp cũ.
