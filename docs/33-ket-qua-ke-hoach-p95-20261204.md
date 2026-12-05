# Kết quả thực hiện kế hoạch p95 — 04/12/2026

**Cập nhật 05/12:** đã có [lượt thay thế hợp lệ](34-ket-qua-p95-20261205.md). Báo cáo này vẫn giữ kết luận không hợp lệ đối với riêng hai lượt ngày 04/12.

**Chưa có lượt nghiệm thu hợp lệ.** Ngưỡng được chọn và commit trước khi đo; không thay đổi sau khi xem kết quả. Có hai lần thu thập, cả hai đều được giữ nguyên. Lần thứ hai được quyết định thay thế do gián đoạn thời gian của lần đầu, không phải để chọn lại điểm thấp hơn.

Commit mã và kế hoạch trước cả hai lượt: `e2f376d03b8084a42767a2a1c0985f14e8adbaa6`. Đây là ngưỡng sinh viên lựa chọn theo gợi ý GVHD; không ghi là GVHD đã phê duyệt.

| Luồng | Ngưỡng ms | Lượt 1 p95 ms | Lượt 1 lỗi/100 | Lượt 2 p95 ms | Lượt 2 lỗi/100 |
| --- | --- | --- | --- | --- | --- |
| Đăng nhập | ≤ 500 | 132.76 | 0 | 132.71 | 0 |
| Tìm sản phẩm | ≤ 200 | 60.59 | 0 | 15.15 | 0 |
| Xem chi tiết | ≤ 200 | 129.97 | 0 | 31.17 | 40 |
| Thêm giỏ | ≤ 300 | 95.22 | 0 | 19.39 | 40 |
| Đặt COD | ≤ 500 | 221.34 | 0 | 50.17 | 40 |

## Vì sao chưa dùng làm nghiệm thu

Cả hai lượt giữ mặc định 20 lần đăng nhập/phút/IP; đúng 100 mẫu đo và 10 warmup mỗi luồng, nearest-rank, không loại lỗi. Nhưng khoảng bắt đầu giữa các mẫu đăng nhập có những gián đoạn lớn so với lịch 3,25 giây. Hikari có cảnh báo thread starvation/clock leap. Chưa xác định chắc là máy ngủ, điều chỉnh giờ hay hạ tầng khác; không khẳng định nguyên nhân khi chưa có bằng chứng.

Lượt 1 kéo dài 261.4 phút theo đồng hồ; lượt 2 kéo dài 82.8 phút. Lượt 2 đã dùng `caffeinate -disu` để giữ máy thức nhưng vẫn ghi nhận gián đoạn. Dấu thời gian từng mẫu và cảnh báo nằm trong log gốc.

Lượt 1 vượt kiểm tra ngưỡng tự động nhưng không bảo đảm điều kiện tải đã khai báo. Lượt 2 còn thất bại ở điều kiện lỗi: xem chi tiết, thêm giỏ và COD đều 40%. Không coi lỗi trả nhanh là hiệu năng tốt.

Ở lượt 2, log lỗi ghi GET chi tiết HTTP 200 nhưng helper không lấy được trường CSRF cần cho bước kế tiếp, POST thêm giỏ 403 và GET checkout 302. Vì vậy 40% lỗi “xem chi tiết” là lỗi tiêu chí của hành trình có phiên/CSRF, không phải 40% trang sản phẩm trả HTTP lỗi. Các dấu hiệu phù hợp với phiên không còn dùng được, nhưng chưa chứng minh chắc nguyên nhân hết phiên. Không dùng lượt này để khẳng định ứng dụng sản xuất bị lỗi ở các tỷ lệ trên.

Mỗi thư mục giữ summary.json và AUTO-RESULTS.md do công thức sinh ra, kèm measurement-review.json đánh giá tính hợp lệ. RESULTS.md có cảnh báo ở đầu để tránh đọc nhầm PASS tự động thành nghiệm thu đạt. Không sửa log, mẫu đo hoặc ngưỡng để làm đẹp kết quả.

## Bằng chứng và bước tiếp theo

- [Lượt 1](verification/p95-20261204/attempt-01/RESULTS.md), [log mẫu](verification/p95-20261204/attempt-01/samples.json).
- [Lượt 2](verification/p95-20261204/attempt-02/RESULTS.md), [log mẫu](verification/p95-20261204/attempt-02/samples.json).
- [Quyết định thay thế lưu trước lượt 2](verification/p95-20261204/replacement-decision.json), [tổng hợp đánh giá](verification/p95-20261204/review-summary.json).
- [Bảng đối chiếu và phương pháp](32-doi-chieu-de-cuong-va-p95.md), [ngưỡng trước đo](../evaluation/performance/p95-plan.json).

Không tự chạy thêm lần thứ ba. Cần xác định và khắc phục việc đồng hồ/máy bị gián đoạn, giữ máy hoạt động liên tục trong khoảng 7–10 phút và thống nhất một lượt thay thế được ghi rõ lý do. Giữ nguyên ngưỡng; nếu sửa công cụ hoặc tiêu chí lỗi của hành trình thì commit thay đổi trước lượt đó. Các số đo 03/12 tiếp tục chỉ là tham chiếu.

Phần chuẩn bị, chạy và kiểm tra bằng chứng có hỗ trợ AI Codex. Báo cáo này ghi nhận vấn đề của phép đo, không phải giấy xác nhận nghiệm thu của GVHD.

## Bổ sung xác nhận của sinh viên — 05/12/2026

Sinh viên xác nhận máy có ngủ hoặc gập màn hình trong lúc chạy. Thông tin này phù hợp với các khoảng gián đoạn đã ghi nhận; không còn coi điều kiện máy liên tục hoạt động là được bảo đảm. Đây là xác nhận vận hành của sinh viên, không phải bằng chứng độc lập về nguyên nhân từng phản hồi lỗi hoặc từng cảnh báo đồng hồ.

Hai lượt cũ tiếp tục không dùng làm nghiệm thu; giữ nguyên log, số đo và ngưỡng. Chỉ thực hiện lượt thay thế sau khi sinh viên xác nhận có thể giữ máy mở và hoạt động liên tục khoảng 10 phút. Công cụ, rate limit 20/phút/IP và số mẫu giữ nguyên; mọi lượt mới vẫn phải ghi commit trước đo.

[Xác nhận được lưu](verification/p95-20261204/operator-confirmation-20261205.json).
