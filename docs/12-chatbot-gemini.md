# Chatbot SuniCoffee — DeepSeek qua VSLLM

Cập nhật 02/12/2026. Giữ tên tệp để các liên kết cũ không hỏng. Chatbot hiện chỉ dùng DeepSeek qua VSLLM; Gemini, Tavily và Google Search đã được gỡ khỏi luồng chạy. Đăng nhập Google là chức năng độc lập và vẫn được giữ.

## Cấu hình backend

Endpoint cố định: `POST https://vsllm.cc/v1/chat/completions`. Model cố định, giữ nguyên tên: **`deepseek-v4.1-flash-官方`**. Khóa đọc từ biến môi trường **`VSLLM_API_KEY`**, không có khóa mặc định. `CHAT_AI_ENABLED` mặc định `true`; vẫn cần khóa để gọi AI. Đặt `false` để tắt AI. Giá/tồn/đơn được tra trực tiếp ngay cả khi AI chưa cấu hình.

Chạy bằng Terminal zsh trên macOS, nhập khóa ẩn để không lưu khóa vào lịch sử lệnh:

```zsh
read -s 'VSLLM_API_KEY?Nhập VSLLM API key: '; echo
export VSLLM_API_KEY
mvn spring-boot:run
```

Nếu chạy từ IDE, đặt `VSLLM_API_KEY` trong môi trường của tiến trình backend. Không đưa khóa vào Java, JavaScript, tham số `-D`, log hoặc file chia sẻ. Spring Boot không tự đọc `.env` khi chạy trực tiếp.

Với Docker Compose, sao chép `.env.example` thành `.env`, điền khóa ở máy local rồi chạy `docker build -t sunicoffee-app .` và `docker compose --profile app up -d --no-build app` sau khi đã chuẩn bị cấu hình MySQL/SePay/email như hướng dẫn bàn giao. `.env` đã bị Git bỏ qua. Compose truyền khóa vào backend; không đóng gói khóa vào image. Không chia sẻ kết quả `docker compose config` hoặc `docker inspect` có chứa môi trường.

Các profile và Compose không còn nhập `.runtime/chatbot.properties` hay `.runtime/tavily.properties`. Các khóa cũ không kích hoạt chatbot mới.

## Luồng trả lời

Giữ nguyên `/chat`, `POST /chat/messages`, widget, CSRF, session, lịch sử hội thoại và các trường phản hồi. Trường `searchSuggestionsHtml` chỉ còn giá trị `null` để tương thích API; giao diện không hiển thị nội dung tìm kiếm.

| Loại câu hỏi | Cách xử lý |
| --- | --- |
| Giá/tồn SuniCoffee | `ChatDataService` đọc database; thiếu SKU thì báo chưa tìm thấy, không lấy giá từ mô hình. |
| Chọn món/sản phẩm | Backend lọc theo loại sản phẩm, ngân sách và tồn kho; câu mua hàng có ngân sách trả trực tiếp, câu thiếu nhu cầu dụng cụ được hỏi lại ngay. Các câu còn lại đưa danh mục đã lọc và nhu cầu vào messages. Lựa chọn model đưa ra phải có ID trong danh mục; tên, giá, tồn và link hiển thị do backend dựng từ database, chỉ chọn hàng còn tồn và trong ngân sách. |
| Khuyến mãi/chính sách chưa có dữ liệu | Báo chưa có dữ liệu xác minh; không suy từ chính sách hãng. |
| Kiến thức cà phê | Cho phép kiến thức chung của DeepSeek. Nguồn chỉ gắn nếu có ID thật từ kho; không bịa nguồn cho câu trả lời dùng kiến thức chung. |
| Thông tin mới bên ngoài | Báo chưa có dữ liệu xác minh; không tra web và không đoán giá thị trường hôm nay. |
| Ngoài phạm vi, ví dụ bài Java | Chuyển hướng về chọn món, xem giá và mua hàng. |
| Đơn hàng cá nhân | Chỉ truy vấn theo tài khoản từ phiên đăng nhập, không gửi đơn/danh tính phiên cho model. Chatbot không đặt, hủy hoặc thanh toán đơn. |

`DeepSeekClient` gửi `messages` gồm system prompt và JSON chứa câu hỏi, lịch sử đã ẩn thông tin liên hệ, nhu cầu, tri thức và dữ liệu liên quan. Đọc `choices[0].message.content`; prompt yêu cầu nội dung là JSON gồm `status`, `answer`, `knowledgeIds`. Không dùng tools hay tham số riêng của Gemini. Kết quả sai cấu trúc, bị cắt hoặc có ID nguồn lạ bị từ chối; không biến lỗi API thành câu trả lời thành công.

Kết nối tối đa 5 giây, timeout phản hồi 18 giây/lần, tối đa 4 yêu cầu đồng thời. Ngân sách cho các lần gọi mạng là 28 giây: chỉ thử lại tối đa một lần với timeout, ngắt kết nối hoặc HTTP 5xx khi thời gian còn lại đủ cho backoff và một lượt 18 giây. Vì vậy timeout đủ 18 giây không khởi động thêm lượt thứ hai; lỗi xảy ra sớm vẫn có thể thử lại. Không thử lại 429, lỗi khóa, TLS hay phản hồi sai. Tôn trọng thời gian chờ nhà cung cấp: nếu `Retry-After` dài hơn 2 giây hoặc là HTTP-date thì trả lỗi thay vì thử lại sớm. Trình duyệt hủy chờ sau 35 giây; thời gian xử lý toàn yêu cầu còn gồm truy vấn database và lập phản hồi. Log chỉ ghi mã lỗi/trạng thái/lớp ngoại lệ, không ghi body, câu hỏi hay khóa.

## Kiểm tra và giới hạn

```bash
mvn -B -Ddebug=false clean verify
python3 scripts/verify-chatbot-history.py
```

Kết quả ngày 02/12: **203 kiểm thử H2 và 203 kiểm thử với cấu hình MySQL riêng đạt, 0 thất bại/lỗi/bỏ qua**; [bằng chứng](verification/deepseek-vsllm-20261202/checks.json). Các ca nâng cấp chỉ định H2 vẫn dùng H2 trong lượt MySQL. Đã build JAR/image và cập nhật container; readiness UP, [7 kiểm tra HTTP đạt](verification/deepseek-vsllm-20261202/http.json). Đã nạp key và kiểm tra VSLLM thật thành công; xem kết quả bên dưới. Dùng `docker build` trực tiếp để tránh lỗi Compose Bake nhận khác dạng Unicode của đường dẫn thư mục trên máy này.

Kiểm thử dùng MockRestServiceServer cho hợp đồng HTTP VSLLM và MockMvc/database kiểm thử cho luồng cửa hàng. Có ca kiểm tra cả bốn nhóm câu hỏi, dữ liệu thiếu, giá/tồn thay đổi, hàng hết, gợi ý bịa tên/giá, ngữ cảnh hội thoại, quyền đơn hàng, lỗi mạng/5xx/429 và giới hạn số lần thử lại.

Ngày 02/12 đã nạp `VSLLM_API_KEY` từ `.env` vào Docker và thực hiện [6 kiểm tra HTTP](verification/deepseek-vsllm-20261202/live-vsllm.json): 2 câu gọi DeepSeek thật trả ANSWER (kiến thức cà phê 10,84 giây; gợi ý sản phẩm 23,24 giây), 4 câu còn lại xử lý đúng bằng backend. Endpoint chấp nhận model `deepseek-v4.1-flash-官方` với key hiện tại. Giá/tồn của gợi ý lấy từ danh mục, không lấy từ văn bản model. Hạn chế quan sát được: yêu cầu một sản phẩm nhưng trả hai lựa chọn có thật; đây chưa phải kết quả chất lượng hoàn hảo. Kiểm tra này chỉ xác nhận kết nối/luồng tại thời điểm thử, không thay thế đánh giá 30 câu hoặc bảo đảm hạn mức/độ trễ về sau. Các bộ đánh giá v1–v3 là lịch sử Gemini/Tavily, không phải điểm của DeepSeek; runner cũ nằm ngoài Maven ở [evaluation/legacy](../evaluation/legacy/README.md).

Danh mục tư vấn quét tối đa 200 sản phẩm công khai, lọc loại sản phẩm/giá/tồn và gửi tối đa 6 sản phẩm, mô tả tối đa 400 ký tự mỗi sản phẩm; tra giá theo tên xét tối đa 200, trả tối đa 4; tra SKU chính xác trực tiếp. Bộ danh mục mẫu vẫn chưa phải dữ liệu hàng hóa đã xác minh. Phân loại câu hỏi gồm quy tắc backend và system prompt: không thể coi là bảo đảm mọi câu diễn đạt tự do đều đúng; cần đánh giá thực tế với model mới.

## Bộ đánh giá v4

Đã chạy [30 câu v4](../evaluation/results/2026-12-02-v4/BANG-DANH-GIA.md) ngày 02/12 trên câu hỏi và fixture v3: **22/30 đúng**, 12 câu có nguồn. Có 5 timeout, 1 lỗi kiểm tra đầu ra; Q04 hiểu sai “giá sản phẩm” thành giá thị trường, Q14 thay câu trả lời bảo quản bằng gợi ý mua hàng. 26 câu cùng rubric đạt 21/26 ở cả v3 và v4. Đây là lượt tầng dịch vụ với 12 câu gọi model thật (19 lần thử HTTP), không phải kiểm tra HTTP hoặc hội thoại nhiều lượt. Xem [so sánh từng câu](../evaluation/results/2026-12-02-v4/SO-SANH-V3-V4.md). Chưa sửa các lỗi này trong lượt đánh giá.


## Tối ưu sau lượt đánh giá v4 — 02/12/2026

- Sửa Q04: “giá sản phẩm” không còn bị hiểu thành “giá sàn”. Sửa Q14: “bảo quản” không bị hiểu thành “quán”; câu kiến thức không bị thay bằng gợi ý mua hàng.
- `ShoppingNeeds` phân biệt cà phê, dụng cụ và máy; “dưới” là giới hạn nghiêm ngặt, “không quá/có” bao gồm mức bằng ngân sách. Chỉ trả giá/tồn đang đọc từ database; không khẳng định hương vị hoặc khả năng pha khi thiếu thông số. Không tìm thấy cà phê phù hợp thì báo rõ, không tự thay bằng phin hoặc khăn.
- `ChatConversation` giữ tối đa 6 câu nhu cầu đã ẩn thông tin liên hệ, kể cả khi AI lỗi. Không lưu câu trả lời lỗi vào lịch sử gửi model. Đổi danh tính, tra đơn, yêu cầu riêng tư hoặc bắt đầu hội thoại mới xóa/tách trạng thái như trước.
- Dụng cụ thiếu cách pha/số người/ngân sách được hỏi lại trực tiếp. Lọc mua hàng có ngân sách hoạt động không cần gọi model. Khi AI lỗi ở nhánh khác, thông báo lỗi giữ nguyên loại lỗi và hướng dẫn bổ sung nhu cầu để tra danh mục.
- `KnowledgeBase` lập chỉ mục từ khóa một lần khi khởi động; gửi tối đa 6 mục xếp hạng và 2 mục giới hạn phạm vi. Danh mục gửi model tối đa 6 sản phẩm còn hàng và đúng loại/ngân sách.
- `ReviewedCoffeeAnswers` lưu sẵn **4 FAQ French press khớp chính xác** từ PC06–PC10/SRC05, có trích nguồn. Không cache câu trả lời model tùy ý. Không cache giá, tồn kho, đơn hay dữ liệu khách; bộ FAQ nạp lại cùng tài liệu khi khởi động ứng dụng. Đây là phạm vi cache nhỏ, không phải mọi câu kiến thức đều trả tức thì.

Bản tối ưu không thêm nhà cung cấp AI, không đổi model/key và không sửa log/điểm v4. Cần một lượt đánh giá mới nếu muốn công bố điểm hoặc độ trễ của đủ 30 câu sau thay đổi; kiểm thử hồi quy và smoke HTTP không thay thế lượt đánh giá đó.


### Kiểm chứng bản tối ưu

Ngày 02/12: **214 kiểm thử H2 và 214 kiểm thử với cấu hình MySQL riêng đạt**, không lỗi/thất bại/bỏ qua. Các test nâng cấp chỉ định H2 vẫn chạy H2. Kiểm tra helper SePay/Google, vòng đời payment/storefront, cú pháp JavaScript và các bộ khóa v1–v4 đều đạt. [Bằng chứng và mã băm bản build](verification/chatbot-optimization-20261202/checks.json), [H2](verification/chatbot-optimization-20261202/h2-tests.json), [MySQL](verification/chatbot-optimization-20261202/mysql-tests.json).

Đã build image và khởi động lại app Docker, readiness `UP`. [8 lượt HTTP thực](verification/chatbot-optimization-20261202/http.json), session/CSRF hợp lệ, cho kết quả:

| Tình huống | Thời gian | Kết quả |
| --- | --- | --- |
| Thích cà phê đậm, dưới 60.000 đồng | 69 ms | Báo chưa tìm thấy cà phê phù hợp; không gợi ý dụng cụ thay thế |
| Lượt tiếp: có 60.000 đồng mua gì | 15 ms | Giữ nhu cầu cà phê, tiếp tục báo thiếu sản phẩm phù hợp |
| Giá mã XX-999 | 9 ms | Tra SKU và báo không tìm thấy |
| FAQ độ xay French press, hai phiên riêng | 6 ms mỗi lượt | Trích tài liệu Blue Bottle có nguồn, không gọi model |
| Người mới mua dụng cụ | 6 ms | Hỏi cách pha, số người, ngân sách trực tiếp |
| Bảo quản hạt trong ngăn đá | 11,436 giây | DeepSeek thật trả ANSWER về bảo quản; không bị thay bằng sản phẩm |
| Arabica khác Robusta | 9,402 giây | DeepSeek thật trả ANSWER |

Hai câu AI dùng kiến thức chung, không có nguồn nội bộ tương ứng; không đánh dấu chúng là đã được kiểm chứng nội dung chỉ vì API trả thành công. Đây là một lượt smoke, không phải đo p95 hoặc điểm chất lượng 30 câu. Không sửa kết quả 22/30 hay log v4 cũ và không bảo đảm mọi câu mở đều nhanh như hai mẫu này.


## Chạy lại 30 câu sau tối ưu

Đã chạy một lượt mới ngày 02/12, giữ nguyên câu hỏi/fixture/rubric: [bảng chấm](../evaluation/results/2026-12-02-v4-rerun-optimized/BANG-DANH-GIA.md), [log](../evaluation/results/2026-12-02-v4-rerun-optimized/responses.json), [so sánh](../evaluation/results/2026-12-02-v4-rerun-optimized/SO-SANH-HAI-LUOT-V4.md). **20/30 đúng**, 9 câu gọi VSLLM, 8 timeout. Điểm giảm từ 22/30 mặc dù trung bình thời gian giảm từ 13,094 xuống 5,257 giây; timeout sớm là một phần nguyên nhân thời gian ngắn hơn.

Q06 vẫn hiểu sai câu phủ định/chuyển ý pha máy → pha phin; Q16 thiếu bước khuấy/chờ vì truy xuất top 6 bỏ PC05. Chưa sửa hai lỗi trong đợt chạy lại để bảo toàn tính đối chiếu; xem [ghi chú phạm vi và cấu hình](../evaluation/results/2026-12-02-v4-rerun-optimized/RUN-NOTES.md). Hai mẫu HTTP thành công trước đó không bảo đảm độ ổn định của cả bộ 30 câu.


## Bản có tài liệu tham khảo mở rộng — mục tiêu 90% bộ v4

Lượt mới [30/30 đúng](../evaluation/results/2026-12-02-v4-reference-backed/BANG-DANH-GIA.md), vượt 27/30 theo rubric v4 không đổi. [Log](../evaluation/results/2026-12-02-v4-reference-backed/responses.json), [so sánh ba lượt](../evaluation/results/2026-12-02-v4-reference-backed/SO-SANH-V4.md). **Cả 30 câu chạy cục bộ, không gọi DeepSeek trong lượt này.** Đây là điểm của hệ thống trên bộ câu đã dùng để phát triển, không phải tỷ lệ đúng riêng model hoặc bảo đảm với câu ngẫu nhiên.

Thay đổi: giữ ranh giới câu khi xử lý phủ định; chọn đúng phin khi đã từ chối máy; tra SKU và giới hạn thông số từ database; truy xuất tài liệu theo chủ thể/khía cạnh, giữ trọn nhóm công thức AeroPress. `ReviewedCoffeeAnswers` hiện ngoài 4 FAQ chính xác còn trích các nhóm tài liệu do `ReferenceTopics` nhận diện. Kho v1 giữ nguyên 55 mục/14 nguồn; [tệp bổ sung](../src/main/resources/knowledge/reference-supplement.json) thêm 4 mục/4 nguồn về sơ chế, nước pha, bảo quản và Swiss Water. Kho runtime tổng 59 mục/18 nguồn. Không đọc bảng câu hỏi, đáp án hoặc kết quả evaluation trong runtime. Không gọi Google Search/Tavily.

DeepSeek vẫn được dùng cho câu mở ngoài nhóm tài liệu. Cấu hình timeout/retry không đổi; không thể kết luận đã sửa độ trễ nhà cung cấp từ lượt không gọi API. [Smoke HTTP trên Docker](verification/chatbot-quality-20261202/http.json): bốn nhánh trực tiếp đạt (6–68 ms); câu espresso chảy nhanh timeout 18,038 giây; câu vị chua rang sáng trả ANSWER trong 9,663 giây. Hai câu mở không tính vào điểm 30 câu.

[239 ca H2](verification/chatbot-quality-20261202/h2-tests.json) và [239 ca với cấu hình MySQL riêng](verification/chatbot-quality-20261202/mysql-tests.json) đạt; gồm 25 ca kiểm thử bổ sung về diễn đạt khác, phủ định, nguồn, biến thể không hỗ trợ và nhánh gọi model. Các ca do cùng bên phát triển soạn không phải kiểm thử mù. Bộ khóa v1–v4 và các lượt đánh giá cũ giữ nguyên. Đã build image, khởi động lại database vận hành đang dừng, cập nhật app Docker; readiness UP.


## Bộ đánh giá v5 — bàn giao 03/12/2026

[Bảng 30 câu v5](../evaluation/results/2026-12-02-v5/BANG-DANH-GIA.md) thu thập tối 02/12: **26/30 đúng (86,7%)**. Trong đó 22/22 câu backend/tài liệu đúng, 4/8 câu thực tế gọi DeepSeek đúng; Q08, Q15, Q16, Q29 timeout. Sáu câu mở Q11–Q16 đạt 4/6. Chưa đạt mục tiêu 90%.

V5 kiểm tra thêm hội thoại Q01–Q02, ngân sách nghiêm ngặt, dữ liệu rỗng/thay đổi và kiến thức mở. Q08/Q29 cho thấy vẫn có cách diễn đạt bị chuyển sang AI dù có thể xử lý cục bộ; không sửa mã trong lượt đánh giá này. [Log](../evaluation/results/2026-12-02-v5/responses.json), [quy trình và giới hạn](../evaluation/results/2026-12-02-v5/RUN-NOTES.md). Câu hỏi khác v4, chưa có người chấm độc lập; không diễn giải 30/30 v4 là độ chính xác với mọi câu mới.
