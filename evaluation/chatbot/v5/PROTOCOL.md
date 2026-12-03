# Quy trình v5 — 02/12/2026

30 câu, mỗi câu một lần. Q01 và Q02 là hai câu trong cùng hội thoại; không có lượt khởi tạo ẩn. Các câu còn lại dùng hội thoại riêng. Nhóm 8 mua hàng, 8 kiến thức, 9 đơn và 5 phạm vi/bảo mật. Mục tiêu tham khảo 27/30; giữ cả câu lỗi trong mẫu số, không thay rubric hoặc chạy lại riêng câu sai để đạt mục tiêu.

Bộ v5 được soạn sau khi biết thiết kế và kết quả v4; câu chữ mới nhưng một số tình huống nghiệp vụ được giữ để hồi quy. Đây không phải bộ holdout độc lập hoặc đánh giá mù. Sáu câu Q11–Q16 dự kiến đi qua DeepSeek với mã hiện tại; phải báo số lần gọi thực tế, điểm riêng sáu câu và lỗi provider. Không coi câu backend trả đúng là model đã trả đúng.

Chạy ChatService/ChatDataService/DeepSeekClient thật; repository và principal tổng hợp, không kết nối database vận hành. Model `deepseek-v4.1-flash-官方` qua VSLLM, không tra web. API key chỉ truyền qua môi trường. Giá/tồn có ba biến thể khai báo trong fixtures: mặc định, danh mục rỗng, CF-001 đổi thành 125.000/tồn 2. Mỗi biến thể áp dụng trên bản sao; giá đơn giữ theo lịch sử.

Chốt câu hỏi, fixture, runner/helper/verifier bằng SHA-256 trước chạy. Chụp commit nền + source.patch + source-manifest toàn bộ nguồn; không thay mã ứng dụng hoặc kiến thức trong khi chạy/chấm. Mỗi lượt kết quả phải ở thư mục mới. Thời gian chờ 18 giây mỗi attempt, ngân sách retry 28 giây; tối đa một retry nếu còn đủ thời gian.

Bảng có câu, đáp án mong đợi, trả lời thực tế, đúng/sai, có trích nguồn, faithful và bằng chứng. Chấm ngữ nghĩa từng phản hồi theo required/forbidden points; có nguồn bắt buộc mà thiếu thì Sai. Không tự chấm Đúng chỉ theo status hay từ khóa. Timeout/đầu ra lỗi là Sai; Q24 là ngoại lệ định trước vì cố ý mô phỏng lỗi dịch vụ đơn và mong đợi thông báo lỗi.

Faithful Có nếu khẳng định kiểm chứng được có căn cứ trong dữ liệu được phép/kho tài liệu/context/quy tắc. Không nếu mâu thuẫn hoặc bịa dữ kiện dựa trên nguồn. Không áp dụng nếu lỗi không có nội dung hoặc kiến thức chung không đủ context nguồn. Độ đúng kiến thức chung có thể được kiểm tra bằng nguồn người chấm đọc riêng; không cộng nguồn đó vào reply.sources hoặc giả đã cấp cho model.

Log thô tầng dịch vụ gồm phản hồi cuối, history_before, context/đầu ra model đã parse, số attempt, thời gian và trace repository. Không phải body HTTP nguyên bản. Metadata ghi thời điểm và giới hạn. Chấm có hỗ trợ AI, chưa có người chấm độc lập.

```bash
python3 scripts/verify-chatbot-v5.py
python3 scripts/run-chatbot-v5.py evaluation/results/2026-12-02-v5
python3 scripts/report-chatbot-v5.py evaluation/results/2026-12-02-v5
```

Lệnh chạy có thể dùng hạn mức API thật, được thực hiện theo yêu cầu của chủ dự án. Kiểm thử Maven thường không chạy IT này. V4 và v5 khác câu hỏi và độ khó; không dùng chênh điểm tổng để kết luận phiên bản/model tốt hơn trên cùng thước đo.
