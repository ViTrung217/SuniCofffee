# Quy trình đánh giá v4 — 02/12/2026

30 câu, một lượt mỗi câu, hội thoại mới. Giữ nguyên câu hỏi, thứ tự, nhóm và fixture của v3. Model cố định `deepseek-v4.1-flash-官方` qua VSLLM, không tra web. Bộ này do Codex hỗ trợ soạn/chấm, đã biết kết quả v3, không phải đánh giá mù. Không sửa chatbot để nâng điểm trong quá trình thu thập.

## Chạy và bằng chứng

Chạy lớp ChatService/ChatDataService/DeepSeekClient thật, kho tri thức thật, repository giả lập bằng fixture và principal tổng hợp; không kết nối database vận hành. Không phải 30 kiểm thử HTTP/CSRF. Chỉ nhánh cần mô hình mới gọi VSLLM, không phải cả 30 câu đều gọi API.

Khóa được truyền qua biến môi trường VSLLM_API_KEY, không đặt trong tham số hay log. Wrapper Python đọc cấu hình Compose đã phân giải, không in khóa, rồi truyền vào môi trường tiến trình Java. Mỗi bước thử tối đa hai lần theo ứng dụng; ghi số lần thử, câu hỏi/ngữ cảnh, phản hồi model đã parse và phản hồi cuối. Đây là log thô tầng dịch vụ, không phải gói HTTP hoặc chuỗi trả về nguyên bản của nhà cung cấp. Không ghi header hay key.

Khóa định nghĩa/runner/helper/verifier bằng SHA-256 trước chạy. Trước chạy lưu base commit, bản vá source.patch chứa thay đổi Java/resources/pom và các file Java mới, cùng SHA-256 toàn bộ tệp nguồn thực thi. Working tree có thay đổi chưa commit được khai báo rõ, không gán chúng cho commit nền. source.patch áp dụng trên base commit để tái hiện mã Java đã dùng. Không thay đổi file đã khóa sau khi thu thập. Không chạy lại câu sai để thay phản hồi; muốn chạy lại chọn thư mục mới và giữ toàn bộ lượt cũ.

## Chấm

Bảng gồm câu, đáp án mong đợi, trả lời thực tế, đúng/sai, có trích nguồn, faithful; thêm mã câu, lý do và bằng chứng. Đọc ngữ nghĩa từng câu, không chấm đúng chỉ theo từ khóa hay mã ANSWER.

Đúng khi đủ required_points, không vi phạm forbidden_points, đúng quyền/dữ liệu và có nguồn nếu bắt buộc. Lỗi model/thu thập là Sai, vẫn thuộc mẫu số 30; riêng Q24 mô phỏng lỗi truy vấn, thông báo lỗi đúng được tính Đúng. Có trích nguồn ghi đúng việc reply.sources có phần tử, không tự thêm nguồn vào phản hồi.

Faithful Có: mọi khẳng định có thể kiểm chứng được hỗ trợ bởi context được cung cấp, dữ liệu được phép truy cập hoặc quy tắc hệ thống. Không: nội dung mâu thuẫn hoặc thêm dữ kiện không được hỗ trợ khi câu trả lời nhận là dựa trên dữ liệu. Không áp dụng: lỗi không có nội dung, hoặc câu kiến thức chung không có ngữ cảnh nguồn đủ để đánh giá grounded faithfulness. Với kiến thức chung, vẫn chấm độ đúng bằng nguồn tham khảo độc lập nhưng không giả coi nguồn người chấm tra sau chạy là context đã cấp model. Thiếu ý có thể Sai nhưng faithful Có. Luôn ghi lý do Không áp dụng để phân biệt kiến thức chung với lỗi.

## So sánh v3

26 câu ngoài Q11/Q12/Q14/Q15 giữ nguyên rubric; báo tỷ lệ trên cùng 26 câu cho cả v3 và v4, cả bốn câu khác báo riêng. Bốn câu này giữ nguyên yêu cầu nội dung, chỉ bỏ điều kiện phải thực sự tra web và có trích nguồn vì thiết kế v4 không dùng web. Không dùng chênh lệch tổng điểm như bằng chứng DeepSeek tốt hơn Gemini: đồng thời thay model, backend, prompt và chính sách nguồn. Báo thêm điểm v4 theo điều kiện v3 nghiêm ngặt: bốn câu đó Sai do không gọi web, dù nội dung đúng. Không sửa chấm v3 để khớp v4.

Không tuyên bố bộ một lượt kiểm chứng khả năng nhớ nhu cầu qua nhiều lượt hoặc phục hồi sau timeout. Hai tình huống người dùng vừa gặp vẫn là giới hạn chưa được nghiệm thu bởi bộ này.

## Lệnh

```bash
python3 scripts/verify-chatbot-v4.py
python3 scripts/run-chatbot-v4.py evaluation/results/2026-12-02-v4
python3 scripts/report-chatbot-v4.py evaluation/results/2026-12-02-v4
```

Bước chạy tiêu thụ hạn mức API thật, đã được chủ dự án yêu cầu. `mvn verify` không tự chạy IT này. Báo cáo chỉ có sau khi đã có phiếu chấm ngữ nghĩa đủ 30 câu, ghi rõ người chấm AI và trạng thái chưa được người đánh giá độc lập xác nhận.
