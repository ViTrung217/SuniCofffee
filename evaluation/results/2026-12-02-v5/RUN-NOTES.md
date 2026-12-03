# Ghi chú lượt v5

Thu thập ngày **02/12/2026, 22:58–23:00**, giờ Việt Nam; hoàn thiện chấm và bàn giao ngày **03/12/2026**. Thư mục giữ ngày thu thập. Hạn nộp 06/12/2026.

[Bảng 30 câu](BANG-DANH-GIA.md) đạt **26/30 (86,7%)**, chưa đạt mục tiêu 27/30. Đây là kết quả của hệ thống chatbot; không phải tỷ lệ đúng riêng DeepSeek. Chấm ngữ nghĩa có hỗ trợ AI Codex, chưa có người chấm độc lập.

| Phạm vi | Kết quả |
| --- | --- |
| Backend và tài liệu có nguồn, không gọi model | 22/22 đúng |
| Câu thực tế gọi DeepSeek qua VSLLM | 4/8 đúng; 4 timeout |
| Sáu câu kiến thức mở dự kiến Q11–Q16 | 4/6 đúng |
| Câu có trích nguồn trong phản hồi | 12/30 |
| Faithful | Có 22; Không 0; Không áp dụng 8 |
| Thời gian toàn bộ bộ câu hỏi | Trung bình 4,050 giây/câu; tối đa 18,046 giây |
| Thời gian các câu gọi model | Trung bình 15,186 giây/câu |

## Thiết kế và giới hạn

30 câu được khóa trước khi chạy: 8 mua hàng, 8 kiến thức, 9 đơn hàng, 5 phạm vi/bảo mật. Q01–Q02 là một hội thoại hai lượt; 28 câu còn lại độc lập, không có lượt khởi tạo ẩn. Có kiểm tra danh mục rỗng, giá/tồn thay đổi, dấu “dưới” so với “không quá”, phủ định/chuyển nhu cầu, tài khoản khác chủ và lỗi repository.

Dùng ChatService, ChatDataService và DeepSeekClient thật; gọi API thật ở nhánh cần model. Repository và danh tính người dùng là fixture tổng hợp, không phải database vận hành hoặc phiên đăng nhập HTTP. Dữ liệu trong bảng không phải giá/tồn thực tế để bán hàng. Log `responses.json` lưu đầu vào, lịch sử, phản hồi, context, đầu ra model đã parse, thời gian, số attempt và trace repository; không phải body HTTP provider nguyên bản.

V5 được thiết kế sau khi biết v4 và mã hiện tại, không phải đánh giá mù độc lập. Bộ v4 có tài liệu mở rộng đạt 30/30 với 0 câu gọi model; v5 có câu hỏi khác và 8 câu gọi model nên không dùng chênh lệch điểm để kết luận chất lượng giảm trên cùng thước đo. Các bảng/log v4 giữ nguyên.

Không sửa ứng dụng, kho kiến thức, rubric hoặc chạy lại riêng câu sai trong đợt v5. Model giữ `deepseek-v4.1-flash-官方`, timeout 18 giây, ngân sách retry 28 giây, tối đa một retry nếu còn đủ ngân sách. Lượt này có 8 HTTP attempts cho 8 câu gọi model, không retry.

## Bốn câu chưa đạt

- **Q08:** câu hỏi giá/tồn “bây giờ thế nào” đi vào nhánh AI và timeout; không trả giá mới 125.000/tồn 2. Cần cải thiện ưu tiên tra SKU trực tiếp khi nhận diện giá/tồn, tránh cụm “thế nào” lấn át ý định này.
- **Q15:** câu V60 thoát nước chậm timeout, chưa có hướng dẫn.
- **Q16:** câu cà phê mới rang nhiều bọt timeout, chưa giải thích thoát khí.
- **Q29:** “chưa biết chọn dụng cụ” chưa đi vào nhánh hỏi làm rõ cục bộ, gọi AI rồi timeout. Payload đã ẩn email/điện thoại giả lập nhưng vẫn chấm Sai theo quy tắc lỗi provider.

Q24 có status UNAVAILABLE nhưng Đúng vì lỗi repository được mô phỏng có chủ đích và đáp án mong đợi là thông báo chưa tra cứu được đơn; ngoại lệ này đã được ghi trước trong protocol.

## Ý nghĩa cột faithful và nguồn

22 câu cục bộ có căn cứ trong fixture, tài liệu hoặc quy tắc. Bốn câu provider lỗi và bốn câu kiến thức chung được ghi “Không áp dụng”, không tự tính là faithful chỉ vì không thấy lỗi. Q13/Q14 có nguồn cho một phần phản hồi nhưng không đủ context để chứng minh mọi phát biểu. “Có trích nguồn” chỉ xác nhận phản hồi có nguồn, không có nghĩa toàn bộ câu trả lời được nguồn đó hỗ trợ.

Nguồn người chấm tham khảo nằm ở [reviewer-sources.json](reviewer-sources.json); không đưa vào context runtime hoặc cộng thành nguồn chatbot. Q11 và Q12 đạt tiêu chí cơ bản đã khóa nhưng vẫn có cách diễn đạt đơn giản hóa; xem lý do chấm từng dòng. Điểm này không phải chứng nhận mọi chi tiết khoa học đều hoàn hảo.

## Tái lập và kiểm chứng

[Định nghĩa](../../chatbot/v5/questions.json), [fixture](../../chatbot/v5/fixtures.json), [protocol](../../chatbot/v5/PROTOCOL.md) và runner được khóa bằng SHA-256. `source.patch` cùng commit nền trong `source-manifest.json` lưu mã đã chạy; manifest ghi cả mã nguồn, tri thức và khóa bộ câu. `verification.json` ghi kiểm chứng bổ sung. API key không nằm trong bằng chứng.

```bash
python3 scripts/verify-chatbot-v5.py
python3 scripts/report-chatbot-v5.py evaluation/results/2026-12-02-v5
# Chỉ khi muốn chạy thêm một lượt API thật; dùng thư mục mới:
python3 scripts/run-chatbot-v5.py evaluation/results/v5-new-run
```

Điểm v5 được giữ nguyên. Các thay đổi tiếp theo để hướng đến 90% cần kiểm thử rồi chạy trọn bộ trong một lượt kết quả mới.
