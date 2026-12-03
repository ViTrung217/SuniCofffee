# V4 với tài liệu tham khảo mở rộng — 02/12/2026

## Phạm vi kết quả

Đã chạy mới toàn bộ 30 câu và chấm theo required/forbidden points, điều kiện nguồn của v4 giữ nguyên: **30/30 đúng**, 18 câu có trích nguồn, faithful Có 30. Chấm sơ bộ bởi AI Codex, chưa có người đánh giá độc lập. Không sửa hoặc chạy lại riêng phản hồi sai.

**Có 0 lần gọi model trong bộ 30 câu này.** Cả bộ nằm trong phần dữ liệu nghiệp vụ hoặc tài liệu mà backend có thể trả trực tiếp. Model cấu hình vẫn là `deepseek-v4.1-flash-官方` qua VSLLM; câu mở chưa được thư viện đáp ứng vẫn gọi model. Kết quả không đo năng lực riêng DeepSeek hoặc chứng minh API hết timeout. Hai câu mở trên Docker được ghi riêng trong bằng chứng HTTP, không tính vào điểm này.

Bộ câu được biết trước và đã dùng để phát hiện lỗi khi phát triển. Đây là bộ hồi quy quen thuộc, không phải đánh giá mù/holdout. Các kiểm thử cách diễn đạt khác do cùng bên phát triển soạn cũng không thay thế một bộ câu mới do người độc lập chuẩn bị. 30/30 không bảo đảm 90% đối với mọi câu bất kỳ khi bảo vệ.

## Thay đổi hệ thống

1. `AdviceNeeds` giữ ranh giới mệnh đề để phủ định không lan sang câu chọn cách pha; `ShoppingNeeds` bỏ qua lựa chọn bị phủ định. Nhu cầu pha phin lọc sản phẩm phin thay vì máy.
2. Thông số SKU cửa hàng không tự ánh xạ sang thông số hãng. Tra SKU hiện hành, báo thiếu trường thông số đã xác minh và dẫn trang sản phẩm.
3. `ReferenceTopics` truy xuất theo chủ thể và khía cạnh (dung tích, giỏ, vệ sinh, gia nhiệt, công thức…), có kiểm tra biến thể không hỗ trợ. `ReviewedCoffeeAnswers` trích nội dung nguồn, không lưu câu trả lời model tùy ý. Không so khớp mã Qxx hoặc đọc file evaluation trong runtime.
4. Truy xuất nguyên nhóm công thức AeroPress medium để không mất PC05. Kho v1 55 mục/14 nguồn giữ nguyên; thêm riêng **4 mục/4 nguồn** ở `src/main/resources/knowledge/reference-supplement.json`, đối chiếu Counter Culture Coffee, SCA/BRITA, NCA và Swiss Water trước chạy.
5. Giữ nguyên cơ chế gọi VSLLM, bảo vệ dữ liệu, giới hạn retry và thời gian chờ. Không khẳng định timeout upstream đã được sửa; các nhánh tham khảo hiện có thể trả lời mà không phụ thuộc API.

## Cấu hình và bằng chứng

Bộ thu thập đã khóa vẫn ghi chuỗi mô tả cũ 25 giây. Metadata mới giữ chuỗi đó tại `collector_configuration_literal` và đính chính cấu hình thực tại `configuration`/`configuration_correction`: response timeout 18 giây, connect 5 giây, ngân sách retry 28 giây. Cấu hình model không được thực thi trong lượt 30 câu vì không phát sinh lời gọi.

- [Bảng đủ 30 câu](BANG-DANH-GIA.md), [log thô tầng dịch vụ](responses.json), [collector](collector.txt), [phiếu chấm](grading.json), [metadata](metadata.json).
- [So sánh ba lượt v4](SO-SANH-V4.md), [so sánh v3](SO-SANH-V3-V4.md). V3 đòi tra web cho 4 câu; nguồn cục bộ mới không đồng nghĩa đã tra web nên không nâng điểm strict-v3 cho bốn câu đó.
- [Source snapshot](source.patch), [manifest](source-manifest.json): mã và dữ liệu tài liệu đã có trước thu thập. Câu hỏi/fixture/rubric v4 và hai lượt kết quả cũ giữ nguyên.
- [Kiểm thử H2](../../../docs/verification/chatbot-quality-20261202/h2-tests.json), [MySQL riêng](../../../docs/verification/chatbot-quality-20261202/mysql-tests.json): 239 ca mỗi lượt, không lỗi/thất bại/bỏ qua. Các test migration chỉ định H2 vẫn chạy H2 trong lượt MySQL.
- [HTTP trên ứng dụng Docker và hai câu gọi DeepSeek thật](../../../docs/verification/chatbot-quality-20261202/http.json).

Log tầng dịch vụ chứa phản hồi cuối, trace truy vấn và (nếu có) đầu ra model đã parse; không phải gói HTTP nguyên bản. Không chứa API key. Các phản hồi tra đơn dùng fixture giả lập và không ghi database vận hành.
