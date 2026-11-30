# Điều tra kết nối chatbot — 30/11/2026

Các tệp ở đây ghi từng giai đoạn trước tích hợp Tavily: `verification.json` là mốc 196 kiểm thử của bản retry; `service-probe.json`, `http-probe.json`, `search-quota.json` ghi lỗi Gemini/Google Search lúc đó; `model-options.json` ghi các thử nghiệm chọn mô hình. Hash mã nguồn trong các bằng chứng thuộc thời điểm thu thập, không phải toàn bộ mã ở HEAD hiện tại.

Sau tích hợp Tavily, Maven `verify` đạt **209 kiểm thử, 0 lỗi, 0 thất bại, 0 bỏ qua** ngày 30/11/2026. Bằng chứng tự động và HTTP mới được lưu riêng, không thay số liệu cũ. Kết quả chất lượng API mới thuộc [bộ v3](../../../evaluation/chatbot/v3/PROTOCOL.md); kiểm thử phần mềm không thay thế đánh giá AI.
