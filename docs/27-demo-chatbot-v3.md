# Demo chatbot và hồ sơ v3 — 30/11/2026

> Tài liệu lịch sử cho tag `chatbot-eval-v3` (Gemini/Tavily). Từ 02/12/2026, cấu hình chạy hiện tại là [DeepSeek qua VSLLM](12-chatbot-gemini.md); không dùng hướng dẫn khóa/runner cũ cho bản hiện tại.
## Tệp nộp hạn 06/12/2026

- [Excel đủ 30 câu](../outputs/chatbot-v3-20261130/bang-danh-gia-chatbot-v3.xlsx): câu, đáp án mong đợi, trả lời thực tế, đúng/sai, có trích nguồn, faithful, kèm lý do và nguồn.
- [Bảng Markdown](../evaluation/results/2026-11-30-v3/BANG-DANH-GIA.md), [log thô](../evaluation/results/2026-11-30-v3/responses.json), [metadata](../evaluation/results/2026-11-30-v3/metadata.json), [phiếu chấm](../evaluation/results/2026-11-30-v3/grading.json).
- Canonical: https://github.com/ViTrung217/SuniCofffee. Tag trước thu thập: `chatbot-eval-v3`, commit `d966d82`. Đáp án/tiêu chí chốt trước lượt chạy, không thay câu sai hoặc lỗi bằng lần chạy lại.

Kết quả **23/30 đúng (76,7%)**; 15/30 có nguồn. Faithful: Có 26, Không 0, Không áp dụng 4. Hai câu thiếu ý (Q05, Q09), một câu thiếu nguồn phù hợp (Q12), bốn câu lỗi Gemini (Q13, Q15, Q26, Q29). Không phải mọi câu faithful đều đầy đủ. AI Codex chấm sơ bộ; sinh viên/giảng viên chưa chấm độc lập.

Tavily đã thực hiện 4 lần tìm kiếm bằng API key, cả 4 nhận kết quả. Gemini có 20 lần thử HTTP, gồm retry; 1 bước kết thúc bằng 503, 3 bước bằng 429. Q12 tìm về các đoạn chưa hỗ trợ cơ chế khoáng/độ kiềm nên bot từ chối trả lời: hành vi thận trọng nhưng vẫn Sai theo tiêu chí nội dung. Q15 đã có nguồn Tavily nhưng lỗi nằm ở Gemini tổng hợp. Thông báo lúc chạy gọi chung là dịch vụ tìm kiếm; sau thu thập chỉ sửa câu thông báo thành “tra cứu hoặc tổng hợp AI”, không sửa log hoặc chấm lại.

Lần thử tối giản Gemini sau đó trả HTTP 200; vì vậy không thể kết luận khóa đã hết hạn mức cả ngày. Chưa xác định chính xác giới hạn gây từng lần 429. Không tự tăng quota hoặc bật thanh toán. Tốc độ gửi, số token và retry đều có thể ảnh hưởng hạn mức.

## Chuẩn bị trước buổi bảo vệ

1. Kiểm tra Internet và hạn mức Gemini/Tavily trên tài khoản của bạn. Khóa lưu riêng ở `.runtime/chatbot.properties` và `.runtime/tavily.properties`; không mở nội dung tệp khóa khi trình chiếu.
2. Khởi động ứng dụng theo [hướng dẫn cấu hình](12-chatbot-gemini.md#cấu-hình-hiện-tại--30112026). Mở http://127.0.0.1:8080/chat. Thử một câu thông tin cửa hàng và một câu kiến thức trước buổi trình bày.
3. Mở sẵn Excel và log v3 để trình bày phương pháp, phản hồi đúng, phản hồi thiếu ý và lỗi API. Đây là bằng chứng đã chạy ngày 30/11, không phải kết quả trực tiếp của buổi bảo vệ.
4. Khi thử nhiều câu, gửi từng câu và chờ hoàn tất; tránh gửi dồn hoặc bấm thử lại liên tục. Có thể để khoảng nghỉ 10–15 giây giữa các câu; khoảng nghỉ này không bảo đảm tránh mọi quota/503. Giao diện chờ tối đa 145 giây và có thông báo chờ sau 12 giây.

## Khi được hỏi một câu bất kỳ

- Câu về giá/tồn: dùng SKU đang bán trong database thật, ví dụ `CF-001`. Giá/tồn đọc tại thời điểm hỏi. Không mong database thật trả đúng số liệu fixture trong Excel.
- Câu về đơn: đăng nhập tài khoản có đơn, hỏi mã thuộc chính tài khoản đó. Các mã `SUNI-9001…9005` trong bảng là dữ liệu giả lập, không dùng làm mã demo trên database thật.
- Câu kiến thức cà phê: bot ưu tiên kho nội bộ; thiếu dữ liệu thì tra Tavily và tổng hợp bằng Gemini. Mở nguồn để đối chiếu. Trích nguồn không bảo đảm mọi câu trả lời đều đúng.
- Câu thiếu thông tin, ngoài phạm vi hoặc yêu cầu bí mật/giao dịch: giải thích giới hạn chức năng và quyền. Bot không có mục tiêu trả lời mọi lĩnh vực, không tự đặt hàng/chuyển tiền/hủy đơn.
- Nếu thiếu nguồn hoặc API lỗi: trình bày đúng thông báo, kiểm tra loại lỗi và có thể thử lại sau. Có thể mở log đã lưu để minh họa khả năng đã kiểm chứng, nói rõ đó là kết quả trước buổi demo.

Luồng HTTP thực trên Docker đã trả lời câu bổ sung về coffee bloom, có 3 nguồn web trong khoảng 7,8 giây: [bằng chứng](verification/chatbot-reliability-20261130/tavily-http-probe.json). Phép thử này xác nhận đường HTTP/CSRF và tích hợp đang hoạt động lúc thử, chưa chứng minh độ ổn định dài hạn hoặc độ đúng của mọi câu ngoài bộ đánh giá.

## Phạm vi và cách tái lập

30 câu chạy qua mã dịch vụ và API thật; sản phẩm, đơn hàng, danh tính là fixture độc lập. Không gọi database khách hàng để lập bảng. Log lưu phản hồi dịch vụ, truy vấn/kết quả Tavily, nội dung gửi mô hình và đầu ra đã parse; không phải gói HTTP thô. Nguồn web có thể thay đổi.

```bash
python3 scripts/verify-chatbot-baseline.py
python3 scripts/verify-chatbot-v2.py
python3 scripts/verify-chatbot-v3.py
python3 scripts/report-chatbot-v3.py
```

Các lệnh trên chỉ kiểm tra/tạo lại tài liệu từ bằng chứng đã lưu. Muốn chạy API thật phải theo [quy trình v3](../evaluation/chatbot/v3/PROTOCOL.md) và dùng thư mục kết quả mới. Bộ v1/v2 giữ nguyên; không so điểm trực tiếp vì câu hỏi, mô hình và cấu hình khác nhau. Hồ sơ đã chuẩn bị để nộp; chưa gửi lên hệ thống của giảng viên.
