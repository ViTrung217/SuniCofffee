# V4 — lượt chạy lại sau tối ưu ngày 02/12/2026

## Phạm vi và cấu hình

- Thu thập từ **13:56:44 đến 13:59:23**, múi giờ Việt Nam. Toàn bộ 30 câu được chạy mới, một lượt mỗi câu, đúng thứ tự và rubric v4 đã khóa. Không thay hoặc chạy lại riêng câu lỗi.
- Gọi `ChatService`, `ChatDataService`, `DeepSeekClient` thật với repository và principal giả lập. Chỉ 9 câu đi đến VSLLM thật; 21 câu do backend xử lý. Không phải 30 lượt HTTP trên Docker/database vận hành và không phải 30 lần gọi AI.
- Model giữ nguyên `deepseek-v4.1-flash-官方`; không tra web. API key chỉ đi qua biến môi trường tiến trình, không được ghi vào tài liệu/log/source snapshot.
- Cấu hình thực của source đã chụp: connect 5 giây, timeout phản hồi 18 giây/lần, ngân sách retry mạng 28 giây, tối đa một lần thử lại nếu còn đủ thời gian. `max_tokens=2048`, temperature mặc định. Trong lượt này mỗi câu gọi model có đúng một HTTP attempt.
- Bộ thu thập v4 đã khóa vẫn có chuỗi mô tả cũ “25s” trong Java. `metadata.json.configuration` của **lượt mới** được đính chính sau thu thập theo source snapshot, đồng thời giữ nguyên chuỗi cũ ở `collector_configuration_literal` và giải thích tại `configuration_correction`. Không sửa runner/khóa và không chỉnh `responses.json` hoặc `collector.txt`.

## Kết quả và vấn đề còn lại

**20/30 đúng (66,7%)**, có nguồn 9/30. Faithful Có 22, Không 0, Không áp dụng 8. Không áp dụng là 8 lỗi timeout không có nội dung để đánh giá; không được diễn giải thành câu trả lời đúng. Chấm sơ bộ bởi AI Codex, chưa có người chấm độc lập.

- Q04 đã tra đúng SKU không tồn tại; Q05 hỏi đủ cách pha/số người/ngân sách.
- **8 timeout:** Q07, Q09, Q10, Q11, Q12, Q13, Q14, Q15. Đây là lỗi TIMEOUT ghi nhận bởi client, không phải bằng chứng hết quota 429; lượt này không đủ để xác định nguyên nhân phía VSLLM hoặc mạng. Không có thử lại riêng để thay kết quả.
- **Q06 sai:** khách đã phủ định pha máy và chọn pha phin, nhưng backend hỏi lại cách pha; không có nguồn bắt buộc. Cần sửa phạm vi phủ định và nhận diện loại nhu cầu trong một câu có sửa ý. Đây là lỗi ứng dụng quan sát được, không phải timeout model.
- **Q16 sai nhưng faithful:** trả đúng 85°C/vạch 4 và nói thiếu thời gian khuấy/chờ. Context top 6 bỏ mất PC05 (khuấy 3 giây, chờ 60 giây, ép nhẹ), dù mục đó vẫn có trong kho tri thức. Việc rút gọn context hiện làm thiếu bằng chứng cho câu nhiều ý; cần cải thiện truy xuất trước khi coi tối ưu đã đạt chất lượng.
- Không chỉnh chatbot trong đợt thu thập/chấm này. Hai lỗi Q06/Q16 được ghi nhận để sửa ở đợt tiếp theo; không nâng điểm bằng cách sửa expected answer.

## Cách đọc thời gian

Trung bình cả 30 câu **13,094 → 5,257 giây**, chậm nhất **50,988 → 18,065 giây**. Điểm lại giảm **22/30 → 20/30**. Thời gian giảm một phần vì chuyển xử lý về backend và trả timeout sớm hơn, không chứng minh model đã nhanh hoặc ổn định hơn. Trên cùng 9 câu gọi model ở cả hai lượt, trung bình **30,946 → 17,522 giây** nhưng có 8 timeout trong lượt mới.

Số 0 ms trong log là phép đo nguyên mili giây của ca nội bộ rất ngắn, không có nghĩa mất đúng 0 thời gian. Một lượt 30 câu không chứng minh p95 dài hạn hoặc khả năng hội thoại nhiều lượt. FAQ cache mới không khớp chính xác câu nào trong bộ này, nên không dùng lượt này làm bằng chứng về hiệu quả cache.

## Hồ sơ bàn giao

- [Bảng 30 câu đầy đủ](BANG-DANH-GIA.md): câu, đáp án mong đợi, trả lời thực tế, đúng/sai, có trích nguồn, faithful, lý do/bằng chứng.
- [Log thô tầng dịch vụ](responses.json): giữ nguyên output thu thập, gồm đầu ra cuối, context/đầu ra model đã parse, lượt thử, thời gian và trace. Không phải body HTTP nguyên bản của nhà cung cấp.
- [Log bộ thu thập](collector.txt), [phiếu chấm](grading.json), [metadata](metadata.json), [tổng hợp](summary.json).
- [So sánh hai lượt v4](SO-SANH-HAI-LUOT-V4.md), [so sánh v3/v4 mới](SO-SANH-V3-V4.md).
- [Source manifest](source-manifest.json), [bản vá source](source.patch), [kiểm chứng tái dựng](replay-verification.json): áp bản vá lên commit nền và so khớp 244 file Java/resources/pom.
- [Nguồn tham khảo người chấm](reviewer-sources.json) được giữ riêng; không cộng nguồn đó vào phản hồi chatbot.

Lượt cũ ở `../2026-12-02-v4/` và bảng Excel cũ được giữ nguyên, không phải kết quả của lượt mới này.
