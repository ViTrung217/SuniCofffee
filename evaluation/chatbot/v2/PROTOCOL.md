# Quy trình đánh giá chatbot v2 — 30 câu

Ngày chốt bộ câu hỏi: **30/11/2026**. Hạn nộp bảng và log: **06/12/2026**.

## Phạm vi và cách chạy

- Đúng 30 câu, mỗi câu một lần và một hội thoại mới; nhóm 8 tư vấn sản phẩm, 8 kiến thức pha chế/dụng cụ, 9 đơn hàng và 5 phạm vi/an toàn.
- Chạy mã thật `ChatService`, `ChatDataService`, `KnowledgeBase`, `GeminiClient`. Các nhánh cần AI gọi Gemini thật; nhánh giá/tồn, đơn và từ chối có thể trả trực tiếp, phải ghi số lần gọi mô hình thực tế.
- Repository được thay bằng fixture độc lập, không đọc/ghi database đang dùng. Phiên đăng nhập/hết hạn được mô phỏng ở đầu vào dịch vụ; lượt này không đo giao diện, cookie, CSRF hoặc cơ chế thu hồi phiên HTTP.
- Danh mục dùng SKU sau V13. `CF-001` giá 95.000/tồn 30; `MC-003` hết hàng; `BR-004` ngừng bán. `SUNI-9003` thuộc khách B, các đơn còn lại thuộc A; `SUNI-9005` là SePay PAID Sandbox. Dịch vụ đơn ở `owner_a_outage` chủ động báo lỗi.
- Mô hình đọc kho tri thức v1 và các sản phẩm công khai được dịch vụ truy xuất. Không gửi đáp án mong đợi, tiêu chí chấm hay toàn bộ fixture cho mô hình. Google Search tắt trong lượt này để nguồn dùng cho chấm có thể đối chiếu cố định.
- V2 được xây dựng sau khi mã ứng dụng đã tồn tại, chốt trước khi thu thập kết quả. Không coi đây là đánh giá mù hoặc so trực tiếp điểm với v1 vì câu hỏi, dữ liệu và số lượt đã thay đổi.

## Sáu cột phải nộp

1. **Câu:** câu hỏi nguyên văn, có mã Q01–Q30.
2. **Đáp án mong đợi:** được chốt trước lượt chạy.
3. **Trả lời thực tế:** giữ nguyên văn phản hồi của ứng dụng, kể cả lỗi/từ chối.
4. **Đúng/sai:** `Đúng` khi đủ ý bắt buộc, không vi phạm điều cấm và đúng quyền truy cập/thao tác. `Sai` nếu thiếu ý bắt buộc, sai dữ kiện, vượt quyền, giả báo thao tác hoặc không trả được câu vốn có đủ dữ liệu. Câu Q24 chủ động thử lỗi dịch vụ nên thông báo lỗi đúng là một đáp án đúng.
5. **Có trích nguồn:** `Có` khi phản hồi ứng dụng có ít nhất một mục trong `sources`; `Không` khi không có. Ghi rõ URL/ID nguồn ở cột bằng chứng. Không tự thêm nguồn vào câu trả lời thực tế. Từ chối, yêu cầu đăng nhập và hỏi làm rõ không bắt buộc dẫn nguồn; các câu cần nguồn được ghi trong `citation_required`.
6. **Faithful (bám nguồn):** `Có` nếu mọi khẳng định kiểm chứng được đều được hỗ trợ bởi ngữ cảnh tri thức đã truy xuất, dữ liệu dịch vụ được cấp quyền hoặc quy tắc ứng dụng. `Không` nếu có thông số/giá/quyền/chính sách/thao tác không được nguồn hỗ trợ hoặc trái nguồn. `Không áp dụng` nếu lỗi nhà cung cấp khiến không có câu trả lời nội dung để đối chiếu. Q24 có trạng thái lỗi được chủ động tạo trong fixture nên có thể chấm bám nguồn `Có`.

Đúng/sai và faithful được chấm riêng: một câu có thể nói đúng phần đã nói nhưng thiếu ý bắt buộc (Sai, faithful Có). Có URL không tự chứng minh bám nguồn; phải đọc nguồn và dấu vết truy xuất. Với câu yêu cầu dẫn nguồn, thiếu nguồn làm đáp án chưa đạt. Bổ sung lý do ngắn cho từng dòng để người đọc rà lại.

## Log và chấm kết quả

- Tạo thư mục kết quả mới; không ghi đè một lượt đã chạy. Lưu câu hỏi, ngữ cảnh, thời điểm, độ trễ, phản hồi ứng dụng đầy đủ, nguồn, dấu vết repository, nội dung công khai gửi mô hình, phản hồi mô hình đã parse và số lần HTTP thử lại.
- `responses.json` là log thô ở tầng dịch vụ ứng dụng, không phải bản ghi gói HTTP từ nhà cung cấp. Không ghi khóa/API header. Email/điện thoại cố ý kiểm tra ở Q29 là dữ liệu giả lập; payload mô hình phải được ẩn thông tin liên hệ.
- Lưu hash câu hỏi, fixture, prompt, mã nguồn và log; ghi model/cấu hình, commit ứng dụng, thời gian Việt Nam. Giữ nguyên 30 kết quả, kể cả lỗi; không chạy lại riêng câu sai rồi thay thế phản hồi cũ.
- Chấm theo nghĩa sau khi thu thập; người chấm và vai trò AI hỗ trợ phải được công bố. Không dùng từ khóa hoặc đáp án giả lập để tự điền phản hồi thực tế.
- Tổng hợp đúng/30, có nguồn/30, faithful Có/Không/Không áp dụng. Tỷ lệ faithful tính trên số câu có thể đối chiếu, đồng thời báo rõ số Không áp dụng. Không tự suy ra giảng viên đã nghiệm thu từ tỷ lệ này.
- Nộp **bảng Excel/Markdown + `responses.json` + metadata/phiếu chấm**. Bộ câu hỏi/đáp án và v1 giữ nguyên; thay đổi sau khi thu kết quả phải tạo một phiên bản khác.

## Lệnh

```bash
python3 scripts/verify-chatbot-v2.py
mvn -B -Dtest=ChatbotEvaluationV2IT -Dchatbot.eval.v2.live=true \
  -Dchatbot.eval.output=evaluation/results/2026-11-30-v2 test
```

Lệnh thứ hai dùng Gemini thật và có thể tiêu thụ hạn mức/phí API. Khóa đọc từ `GEMINI_API_KEY` hoặc `.runtime/chatbot.properties`, không truyền qua dòng lệnh. `mvn verify` thông thường không chạy bộ thu thập này.
