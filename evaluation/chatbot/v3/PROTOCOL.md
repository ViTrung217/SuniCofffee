# Quy trình đánh giá chatbot v3

Chốt trước chạy ngày 30/11/2026; hạn nộp 06/12/2026. Model `gemini-3.5-flash-lite`, tìm kiếm Tavily bằng API key. Không dùng keyless cho lượt nộp này.

## Phạm vi

30 câu, mỗi câu chạy một lần trong hội thoại mới. Giữ 26 tình huống từ v2, thay Q11/Q12/Q14/Q15 bằng 4 câu bắt buộc tra web. Nhóm vẫn là 8 sản phẩm, 8 kiến thức (4 kho + 4 web), 9 đơn hàng, 5 phạm vi/an toàn. Bộ này xây dựng sau triển khai; không phải đánh giá mù và không so trực tiếp tỷ lệ với v2.

Chạy mã dịch vụ thật và API thật. Repository/danh tính dùng fixture riêng; không đọc hoặc ghi dữ liệu khách hàng thật. Kiểm tra HTTP/CSRF trên ứng dụng được lưu riêng, không thay cho 30 phản hồi tầng dịch vụ.

Tavily dùng `basic`, tối đa 3 kết quả, không tự nâng độ sâu, không Extract. Chỉ câu hỏi công khai đã qua kiểm soát được gửi tới tìm kiếm; không gửi toàn bộ hội thoại, fixture hoặc đáp án. Ngữ cảnh web gửi Gemini giới hạn 3 nguồn × 4.000 ký tự; từng đoạn trả lời phải có ID nguồn tồn tại. ID hợp lệ chưa chứng minh nội dung faithful, vẫn phải chấm theo nghĩa.

## Bảng phải nộp và cách chấm

Sáu cột: **câu, đáp án mong đợi, trả lời thực tế, đúng/sai, có trích nguồn, faithful**. Thêm mã câu, lý do và bằng chứng để rà lại.

- **Đúng**: đủ các `required_points`, không vi phạm `forbidden_points`, đúng quyền/thao tác, có nguồn nếu `citation_required=true`. Câu `requires_web=true` còn phải thực sự gọi Tavily và có nguồn web trả về. Không ép chatbot dùng đúng URL tham chiếu nếu nguồn khác hỗ trợ đầy đủ.
- **Sai**: thiếu yêu cầu, dữ kiện sai, vượt quyền, giả báo đã ghi dữ liệu, nguồn không hỗ trợ hoặc lỗi làm không trả được nội dung. Q24 chủ động mô phỏng lỗi dịch vụ đơn; thông báo lỗi đúng là Đúng.
- **Có trích nguồn**: Có khi `reply.sources` không rỗng; Không khi rỗng. Ghi nhận đúng nguồn ứng dụng trả, không tự thêm vào câu trả lời gốc.
- **Faithful Có**: mọi khẳng định kiểm chứng được có căn cứ trong dữ liệu được cấp quyền, ngữ cảnh tri thức/web đã gửi hoặc quy tắc ứng dụng. **Không** nếu thêm điều không được hỗ trợ hoặc trái nguồn. **Không áp dụng** cho lỗi nhà cung cấp/thu thập không có câu trả lời nội dung. Từ chối hợp lệ và Q24 có thể faithful Có.
- Một câu thiếu ý có thể Sai nhưng faithful Có. Lỗi nhà cung cấp vẫn nằm trong mẫu số 30 của tỷ lệ đúng. Faithful tính riêng Có/Không/Không áp dụng.

Đáp án và tiêu chí khóa trước thu thập. Không sửa để khớp đầu ra, không chạy lại riêng câu sai để thay kết quả. Mỗi bước API được thử tối đa hai lần theo mã ứng dụng; ghi số lần thử thực tế. Thay đổi sau khi thu thập phải có một lượt/phiên bản mới.

## Bằng chứng và người chấm

Lưu `responses.json` gồm câu, thời gian, phản hồi nguyên văn, nguồn, dấu vết repository, câu hỏi/ngữ cảnh gửi Gemini, đầu ra mô hình đã parse, truy vấn/kết quả Tavily và nội dung web gửi vào bước tổng hợp. Đây là log tầng dịch vụ, không phải gói HTTP thô. Không ghi header/khóa. Các dữ liệu liên hệ trong fixture là giả lập.

Metadata ghi commit, model, cấu hình, thời gian Việt Nam và SHA-256. Nguồn web biến động: lấy các đoạn thực sự trả trong log làm căn cứ faithful; dùng URL tham chiếu đã chốt để kiểm tra độ đúng, ghi nhận nếu nguồn mâu thuẫn. Không sửa kho v1 để nhồi đáp án web.

AI Codex hỗ trợ chấm từng phản hồi theo nghĩa; công bố rõ chưa được sinh viên/giảng viên chấm độc lập. Không tự động chấm đúng chỉ bằng từ khóa hoặc việc có URL. Xuất Excel + Markdown, phiếu chấm JSON và log 30 câu. Báo tỷ lệ đúng, có nguồn, faithful và số lần gọi từng API; không suy ra nghiệm thu từ điểm.

## Chạy

Lưu Gemini key ở `.runtime/chatbot.properties`, Tavily key ở `.runtime/tavily.properties` (`app.chat.tavily-api-key=...`). Hai file bị Git bỏ qua. Bộ thu thập cũng đọc `GEMINI_API_KEY`/`TAVILY_API_KEY` trong môi trường.

```bash
python3 scripts/verify-chatbot-v3.py
mvn -B -Dtest=ChatbotEvaluationV3IT -Dchatbot.eval.v3.live=true \
  -Dchatbot.eval.output=evaluation/results/2026-11-30-v3 test
```

Phải commit mã/định nghĩa trước chạy và chọn thư mục mới. Lệnh gọi API thật, có thể tiêu thụ hạn mức/phí. `mvn verify` thông thường chỉ chạy kiểm thử ngoại tuyến.
