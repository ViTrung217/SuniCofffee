# Cấu trúc toàn bộ dự án SuniCoffee

Kiểm kê ngày 30/11/2026, nền commit `62b9419`. Dự án là một ứng dụng Spring Boot theo MVC, render Thymeleaf phía máy chủ, dùng CSS/JavaScript trực tiếp; không có ứng dụng React/Vue hoặc backend thứ hai. Java release 21, Spring Boot 3.5.16, Maven; cơ sở dữ liệu vận hành MySQL 8.4, migration Flyway V1–V13. [Kết quả rà soát và lỗi còn lại](28-ra-soat-du-an-20261130.md).

## Vai trò các thư mục

| Đường dẫn | Vai trò |
| --- | --- |
| `src/main/java/vn/sunicoffee/SuniCoffeeApplication.java` | Điểm khởi động Spring Boot |
| `src/main/java/vn/sunicoffee/config/` | Spring Security, principal, kiểm tra trạng thái tài khoản, giới hạn đăng nhập, cấu hình Google, nạp dữ liệu có điều kiện |
| `src/main/java/vn/sunicoffee/domain/` | Entity và enum: tài khoản, danh mục, sản phẩm, giỏ hàng, đơn/chi tiết đơn, tồn kho và trạng thái thanh toán |
| `src/main/java/vn/sunicoffee/repository/` | Spring Data JPA, truy vấn và khóa bản ghi |
| `src/main/java/vn/sunicoffee/service/` | Nghiệp vụ cửa hàng, tài khoản, tìm kiếm, kho, vận chuyển, doanh thu, ảnh, yêu thích/đánh giá và dữ liệu mẫu |
| `src/main/java/vn/sunicoffee/web/` | Controller web/API và xử lý yêu cầu HTTP |
| `src/main/java/vn/sunicoffee/web/form/` | Form dữ liệu đầu vào và ràng buộc validation |
| `src/main/java/vn/sunicoffee/chat/` | Phân luồng chatbot, tri thức, dữ liệu cửa hàng, lịch sử hội thoại, Gemini, Tavily, nguồn và giới hạn lượt gọi |
| `src/main/java/vn/sunicoffee/payment/` | SePay: cấu hình, gọi API, kiểm tra và ghi nhận giao dịch |
| `src/main/java/vn/sunicoffee/support/` | Chat khách hàng–nhân viên, hội thoại, đọc/gửi tin và hộp thư |
| `src/main/java/db/migration/` | 3 migration Java: V3, V12, V13 |
| `src/main/resources/db/migration/` | 10 migration SQL còn lại, phối hợp với migration Java thành V1–V13 |
| `src/main/resources/templates/` | 31 template HTML Thymeleaf |
| `src/main/resources/static/` | CSS, JavaScript, ảnh sản phẩm/banner/icon |
| `src/main/resources/chat/system-prompt.txt` | Hướng dẫn hệ thống cho chatbot |
| `src/main/resources/application*.yml` | Cấu hình chung và profile mysql/local/demo |
| `src/test/` | 34 tệp Java kiểm thử/thu thập và cấu hình test; 30 lớp tên `*Test`, 4 công cụ `*IT` chạy chủ động |
| `data/` | Danh mục 50 sản phẩm, nguồn ảnh, mẫu thu thập danh mục và kho tri thức đã khóa |
| `evaluation/chatbot/` | Câu hỏi, đáp án, fixture, quy trình và hash khóa của v1/v2/v3 |
| `evaluation/results/` | Kết quả thực tế, log, metadata, phiếu chấm và bảng đánh giá |
| `outputs/` | Bảng Excel bàn giao |
| `scripts/` | Chạy ứng dụng, cấu hình dịch vụ, kiểm tra, báo cáo, sao lưu/khôi phục và chuyển database |
| `config/` | Mẫu cấu hình SePay, không chứa khóa vận hành |
| `docs/` | Thiết kế, nghiệp vụ, hướng dẫn, báo cáo và bằng chứng kiểm chứng |
| `.github/workflows/verify.yml` | CI: Java 21, kiểm thử H2/MySQL và các script kiểm tra |
| `pom.xml` | Dependency, Java release, đóng gói tài nguyên và JAR |
| `Dockerfile`, `compose.yaml` | Container ứng dụng, MySQL vận hành và MySQL kiểm thử |

Mã nghiệp vụ có 91 tệp Java. Một số chức năng dùng `JdbcTemplate` trực tiếp trong service, nên không phải mọi bảng đều có entity/repository riêng. Kho tri thức `data/knowledge` được đóng gói vào JAR; thư mục `evaluation` và đáp án không được đưa vào prompt hoặc tài nguyên ứng dụng.

## Luồng chính

```text
Trình duyệt → Security/filter → Controller → Service → Repository/JdbcTemplate → MySQL
                                       ↘ Model → Thymeleaf → HTML/CSS/JS

ChatController → ChatService
                 ├─ Giá/tồn/đơn → ChatDataService → database theo quyền phiên
                 ├─ Kiến thức → KnowledgeBase → GeminiClient
                 └─ Thiếu kiến thức công khai → TavilyClient → Gemini tổng hợp + nguồn

PaymentController → PaymentService → PaymentStore / SepayClient
SupportController → SupportService → bảng hội thoại và tin nhắn
```

Profile mặc định là `mysql`; `scripts/run-local.sh` hiện gọi `run-mysql.sh`. Profile `local` dùng H2 trong `.runtime`, chạy qua `run-h2.sh`; profile `demo` còn có nạp dữ liệu/tài khoản mẫu. Không nhầm profile `local` với tên script `run-local.sh`.

## Cây tệp đầy đủ

Cây dưới đây liệt kê toàn bộ tệp được Git quản lý tại mốc rà soát, cộng các tài liệu/bằng chứng mới của đợt rà soát. Các tệp sinh tự động và tệp bí mật bị Git bỏ qua được mô tả riêng ở cuối; không liệt kê nội dung của chúng.

```text
SuniCoffee/
├── .github/
│   └── workflows/
│       └── verify.yml
├── config/
│   └── sepay.properties.example
├── data/
│   ├── catalog/
│   │   ├── catalog.template.json
│   │   └── README.md
│   ├── knowledge/
│   │   ├── knowledge.v1.json
│   │   ├── README.md
│   │   └── sources.v1.json
│   ├── image-manifest.json
│   ├── products.json
│   ├── README-products.md
│   └── README.md
├── docs/
│   ├── ai/
│   │   ├── kho-tri-thuc-v1.md
│   │   └── pham-vi-chatbot-v1.md
│   ├── verification/
│   │   ├── chatbot-reliability-20261130/
│   │   │   ├── diagnostics.txt
│   │   │   ├── gemini-after-v3.json
│   │   │   ├── http-probe.json
│   │   │   ├── model-options.json
│   │   │   ├── README.md
│   │   │   ├── search-quota.json
│   │   │   ├── service-probe.json
│   │   │   ├── tavily-http-probe.json
│   │   │   ├── tavily-tests.json
│   │   │   ├── v3-delivery-checks.json
│   │   │   └── verification.json
│   │   ├── mysql-migration-20261028/
│   │   │   ├── after-restart.json
│   │   │   ├── backup-restored.json
│   │   │   ├── h2-tests.json
│   │   │   ├── http.json
│   │   │   ├── mysql-tests.json
│   │   │   ├── production-import.json
│   │   │   └── results.json
│   │   ├── progress-20261129/
│   │   │   ├── catalog.json
│   │   │   ├── environment.json
│   │   │   ├── h2-tests.json
│   │   │   ├── http.json
│   │   │   ├── mysql-after-restart.json
│   │   │   ├── mysql-applied.json
│   │   │   ├── mysql-dry-run.json
│   │   │   ├── mysql-tests.json
│   │   │   └── repository.json
│   │   ├── project-audit-20261130/
│   │   │   ├── AccountResetAuditIT.java.txt
│   │   │   └── checks.json
│   │   └── README.md
│   ├── 01-pham-vi-va-du-lieu-ban-dau.md
│   ├── 02-thiet-ke-co-so-du-lieu.md
│   ├── 06-thiet-ke-va-nghiep-vu-v03.md
│   ├── 09-dan-y-thuyet-trinh.md
│   ├── 12-chatbot-gemini.md
│   ├── 13-phat-hanh-va-ban-giao.md
│   ├── 14-nghiem-thu-1.0.0.md
│   ├── 16-tinh-trang-du-an.md
│   ├── 17-chat-khach-hang.md
│   ├── 17-dang-nhap-google.md
│   ├── 18-thanh-toan-sepay.md
│   ├── 19-cau-hoi-bao-ve-project.md
│   ├── 20-khoi-phuc-mat-khau.md
│   ├── 21-danh-gia-cuoi-cung-20261028.md
│   ├── 22-danh-muc-50-san-pham.md
│   ├── 23-mysql-docker.md
│   ├── 24-bao-cao-tong-ket-du-an.md
│   ├── 26-cap-nhat-tien-do-20261129.md
│   ├── 27-demo-chatbot-v3.md
│   ├── 28-ra-soat-du-an-20261130.md
│   └── 29-cau-truc-du-an.md
├── evaluation/
│   ├── chatbot/
│   │   ├── v1/
│   │   │   ├── fixtures.json
│   │   │   ├── LOCK.json
│   │   │   ├── PROTOCOL.md
│   │   │   ├── questions.json
│   │   │   └── QUESTIONS.md
│   │   ├── v2/
│   │   │   ├── fixtures.json
│   │   │   ├── LOCK.json
│   │   │   ├── PROTOCOL.md
│   │   │   ├── questions.json
│   │   │   └── QUESTIONS.md
│   │   └── v3/
│   │       ├── fixtures.json
│   │       ├── LOCK.json
│   │       ├── PROTOCOL.md
│   │       ├── questions.json
│   │       └── QUESTIONS.md
│   └── results/
│       ├── 2026-10-13-release-1.0.0/
│       │   ├── grading.json
│       │   ├── metadata.json
│       │   ├── responses.json
│       │   └── summary.json
│       ├── 2026-10-13-release-1.0.0-final/
│       │   ├── grading.json
│       │   ├── metadata.json
│       │   ├── responses.json
│       │   └── summary.json
│       ├── 2026-11-30-v2/
│       │   ├── BANG-DANH-GIA.md
│       │   ├── grading.json
│       │   ├── metadata.json
│       │   ├── responses.json
│       │   └── summary.json
│       └── 2026-11-30-v3/
│           ├── BANG-DANH-GIA.md
│           ├── collector.txt
│           ├── grading.json
│           ├── metadata.json
│           ├── responses.json
│           └── summary.json
├── outputs/
│   ├── chatbot-v2-20261130/
│   │   └── bang-danh-gia-chatbot-v2.xlsx
│   └── chatbot-v3-20261130/
│       └── bang-danh-gia-chatbot-v3.xlsx
├── scripts/
│   ├── java/
│   │   └── H2ToMysql.java
│   ├── backup-mysql-docker.sh
│   ├── configure-google.py
│   ├── configure-sepay.py
│   ├── load-smoke.py
│   ├── migrate-h2-to-mysql.py
│   ├── report-chatbot-v2.py
│   ├── report-chatbot-v3.py
│   ├── restore-mysql-docker-check.sh
│   ├── run-h2.sh
│   ├── run-local.sh
│   ├── run-mysql.sh
│   ├── setup-mysql.py
│   ├── summarize-chatbot-evaluation.py
│   ├── test-configure-google.py
│   ├── test-configure-sepay.py
│   ├── test-payment-lifecycle.mjs
│   ├── test-storefront-lifecycle.mjs
│   ├── validate-catalog.py
│   ├── verify-chatbot-baseline.py
│   ├── verify-chatbot-v2.py
│   ├── verify-chatbot-v3.py
│   └── verify-sku-migration.py
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   ├── db/
│   │   │   │   └── migration/
│   │   │   │       ├── V12__preserve_timestamp_precision.java
│   │   │   │       ├── V13__remove_demo_from_product_skus.java
│   │   │   │       └── V3__shipping_and_order_history.java
│   │   │   └── vn/
│   │   │       └── sunicoffee/
│   │   │           ├── chat/
│   │   │           │   ├── AdviceNeeds.java
│   │   │           │   ├── ChatConversation.java
│   │   │           │   ├── ChatDataService.java
│   │   │           │   ├── ChatPrivacy.java
│   │   │           │   ├── ChatRateLimit.java
│   │   │           │   ├── ChatReply.java
│   │   │           │   ├── ChatService.java
│   │   │           │   ├── GeminiClient.java
│   │   │           │   ├── GroundedAnswer.java
│   │   │           │   ├── KnowledgeBase.java
│   │   │           │   ├── TavilyAnswer.java
│   │   │           │   └── TavilyClient.java
│   │   │           ├── config/
│   │   │           │   ├── AccountPrincipal.java
│   │   │           │   ├── AccountStateFilter.java
│   │   │           │   ├── DataInitializer.java
│   │   │           │   ├── GoogleLoginConfig.java
│   │   │           │   ├── GooglePrincipal.java
│   │   │           │   ├── LoginThrottleFilter.java
│   │   │           │   └── SecurityConfig.java
│   │   │           ├── domain/
│   │   │           │   ├── AppUser.java
│   │   │           │   ├── CartItem.java
│   │   │           │   ├── Category.java
│   │   │           │   ├── CustomerOrder.java
│   │   │           │   ├── OrderItem.java
│   │   │           │   ├── OrderStatus.java
│   │   │           │   ├── PaymentMethod.java
│   │   │           │   ├── PaymentStatus.java
│   │   │           │   ├── Product.java
│   │   │           │   ├── Role.java
│   │   │           │   ├── StockMovement.java
│   │   │           │   └── StockMovementType.java
│   │   │           ├── payment/
│   │   │           │   ├── PaymentService.java
│   │   │           │   ├── PaymentStore.java
│   │   │           │   ├── SepayClient.java
│   │   │           │   └── SepaySettings.java
│   │   │           ├── repository/
│   │   │           │   ├── CartRepository.java
│   │   │           │   ├── CategoryRepository.java
│   │   │           │   ├── OrderRepository.java
│   │   │           │   ├── ProductRepository.java
│   │   │           │   ├── StockMovementRepository.java
│   │   │           │   └── UserRepository.java
│   │   │           ├── service/
│   │   │           │   ├── AccountService.java
│   │   │           │   ├── BusinessException.java
│   │   │           │   ├── CartService.java
│   │   │           │   ├── CatalogService.java
│   │   │           │   ├── GoogleAccountService.java
│   │   │           │   ├── InventoryService.java
│   │   │           │   ├── OrderHistoryService.java
│   │   │           │   ├── OrderService.java
│   │   │           │   ├── PasswordResetService.java
│   │   │           │   ├── ProductEngagementService.java
│   │   │           │   ├── ProductImageService.java
│   │   │           │   ├── ProductSearchService.java
│   │   │           │   ├── RevenueService.java
│   │   │           │   ├── SampleActivityService.java
│   │   │           │   ├── SampleCatalogService.java
│   │   │           │   ├── ShippingPolicy.java
│   │   │           │   └── UserService.java
│   │   │           ├── support/
│   │   │           │   └── SupportService.java
│   │   │           ├── web/
│   │   │           │   ├── form/
│   │   │           │   │   ├── AdminUserCreateForm.java
│   │   │           │   │   ├── AdminUserForm.java
│   │   │           │   │   ├── CategoryForm.java
│   │   │           │   │   ├── CheckoutForm.java
│   │   │           │   │   ├── PasswordForm.java
│   │   │           │   │   ├── ProductForm.java
│   │   │           │   │   ├── ProfileForm.java
│   │   │           │   │   ├── RegistrationForm.java
│   │   │           │   │   └── StockForm.java
│   │   │           │   ├── AccountController.java
│   │   │           │   ├── AdminAccountController.java
│   │   │           │   ├── AdminController.java
│   │   │           │   ├── AuthController.java
│   │   │           │   ├── CartController.java
│   │   │           │   ├── ChatController.java
│   │   │           │   ├── CheckoutTokens.java
│   │   │           │   ├── InventoryController.java
│   │   │           │   ├── OrderController.java
│   │   │           │   ├── PasswordResetController.java
│   │   │           │   ├── PaymentController.java
│   │   │           │   ├── ProductApiController.java
│   │   │           │   ├── ProductEngagementController.java
│   │   │           │   ├── ProductImageController.java
│   │   │           │   ├── RevenueController.java
│   │   │           │   ├── StoreController.java
│   │   │           │   ├── SupportController.java
│   │   │           │   ├── UploadErrorAdvice.java
│   │   │           │   └── ViewAdvice.java
│   │   │           └── SuniCoffeeApplication.java
│   │   └── resources/
│   │       ├── chat/
│   │       │   └── system-prompt.txt
│   │       ├── db/
│   │       │   └── migration/
│   │       │       ├── V10__google_login.sql
│   │       │       ├── V11__password_reset.sql
│   │       │       ├── V1__initial_schema.sql
│   │       │       ├── V2__accounts_images_inventory_reports.sql
│   │       │       ├── V4__customer_support.sql
│   │       │       ├── V5__sepay_payments.sql
│   │       │       ├── V6__remove_catalog_approval_copy.sql
│   │       │       ├── V7__refresh_storefront_product_copy.sql
│   │       │       ├── V8__product_engagement_and_gallery.sql
│   │       │       └── V9__activity_seed_marker.sql
│   │       ├── static/
│   │       │   ├── css/
│   │       │   │   ├── chat-widget.css
│   │       │   │   ├── chat.css
│   │       │   │   ├── experience.css
│   │       │   │   ├── polish.css
│   │       │   │   ├── storefront.css
│   │       │   │   ├── style.css
│   │       │   │   └── support.css
│   │       │   ├── images/
│   │       │   │   ├── banners/
│   │       │   │   │   ├── espresso-v1.jpg
│   │       │   │   │   ├── lakeside-v1.jpg
│   │       │   │   │   ├── morning-v1.jpg
│   │       │   │   │   └── outdoor-v1.jpg
│   │       │   │   ├── products/
│   │       │   │   │   ├── br-001.png
│   │       │   │   │   ├── br-002.png
│   │       │   │   │   ├── br-003.png
│   │       │   │   │   ├── br-004.jpg
│   │       │   │   │   ├── br-005.jpg
│   │       │   │   │   ├── br-006.jpg
│   │       │   │   │   ├── br-007.jpg
│   │       │   │   │   ├── br-008.jpg
│   │       │   │   │   ├── br-009.jpg
│   │       │   │   │   ├── br-010.jpg
│   │       │   │   │   ├── br-011.jpg
│   │       │   │   │   ├── br-012.jpg
│   │       │   │   │   ├── br-013.jpg
│   │       │   │   │   ├── br-014.jpg
│   │       │   │   │   ├── br-015.jpg
│   │       │   │   │   ├── br-016.jpg
│   │       │   │   │   ├── br-017.jpg
│   │       │   │   │   ├── cf-001.png
│   │       │   │   │   ├── cf-002.png
│   │       │   │   │   ├── cf-003.png
│   │       │   │   │   ├── cf-004.jpg
│   │       │   │   │   ├── cf-005.jpg
│   │       │   │   │   ├── cf-006.jpg
│   │       │   │   │   ├── cf-007.jpg
│   │       │   │   │   ├── cf-008.jpg
│   │       │   │   │   ├── cf-009.jpg
│   │       │   │   │   ├── cf-010.jpg
│   │       │   │   │   ├── cf-011.jpg
│   │       │   │   │   ├── cf-012.jpg
│   │       │   │   │   ├── cf-013.jpg
│   │       │   │   │   ├── cf-014.jpg
│   │       │   │   │   ├── mc-001.png
│   │       │   │   │   ├── mc-002.png
│   │       │   │   │   ├── mc-003.png
│   │       │   │   │   ├── mc-004.jpg
│   │       │   │   │   ├── mc-005.jpg
│   │       │   │   │   ├── mc-006.jpg
│   │       │   │   │   ├── mc-007.jpg
│   │       │   │   │   ├── mc-008.jpg
│   │       │   │   │   ├── od-001.png
│   │       │   │   │   ├── od-002.png
│   │       │   │   │   ├── od-003.png
│   │       │   │   │   ├── od-004.jpg
│   │       │   │   │   ├── od-005.jpg
│   │       │   │   │   ├── od-006.jpg
│   │       │   │   │   ├── od-007.jpg
│   │       │   │   │   ├── od-008.jpg
│   │       │   │   │   ├── od-009.jpg
│   │       │   │   │   ├── od-010.jpg
│   │       │   │   │   ├── od-011.jpg
│   │       │   │   │   ├── sample-br.svg
│   │       │   │   │   ├── sample-cf.svg
│   │       │   │   │   ├── sample-mc.svg
│   │       │   │   │   └── sample-od.svg
│   │       │   │   ├── product-placeholder.svg
│   │       │   │   └── suni-mark.svg
│   │       │   └── js/
│   │       │       ├── chat-widget.js
│   │       │       ├── chat.js
│   │       │       ├── hero-carousel.js
│   │       │       ├── payment.js
│   │       │       ├── product-gallery.js
│   │       │       ├── storefront.js
│   │       │       ├── support-inbox.js
│   │       │       └── support.js
│   │       ├── templates/
│   │       │   ├── account/
│   │       │   │   ├── password.html
│   │       │   │   └── profile.html
│   │       │   ├── admin/
│   │       │   │   ├── categories.html
│   │       │   │   ├── category-form.html
│   │       │   │   ├── inventory.html
│   │       │   │   ├── product-form.html
│   │       │   │   ├── products.html
│   │       │   │   ├── revenue.html
│   │       │   │   ├── user-create.html
│   │       │   │   ├── user-edit.html
│   │       │   │   └── users.html
│   │       │   ├── auth/
│   │       │   │   ├── forgot-password.html
│   │       │   │   ├── login.html
│   │       │   │   ├── register.html
│   │       │   │   └── reset-password.html
│   │       │   ├── chat/
│   │       │   │   ├── index.html
│   │       │   │   └── source.html
│   │       │   ├── fragments/
│   │       │   │   ├── chat-widget.html
│   │       │   │   └── layout.html
│   │       │   ├── orders/
│   │       │   │   ├── detail.html
│   │       │   │   ├── list.html
│   │       │   │   ├── payment-success.html
│   │       │   │   └── payment.html
│   │       │   ├── store/
│   │       │   │   ├── cart.html
│   │       │   │   ├── catalog.html
│   │       │   │   ├── checkout.html
│   │       │   │   ├── favorites.html
│   │       │   │   └── product.html
│   │       │   ├── support/
│   │       │   │   ├── conversation.html
│   │       │   │   └── inbox.html
│   │       │   └── error.html
│   │       ├── application-demo.yml
│   │       ├── application-local.yml
│   │       ├── application-mysql.yml
│   │       ├── application.yml
│   │       └── ValidationMessages.properties
│   └── test/
│       ├── java/
│       │   └── vn/
│       │       └── sunicoffee/
│       │           ├── chat/
│       │           │   ├── AdviceNeedsTest.java
│       │           │   ├── ChatbotConnectivityIT.java
│       │           │   ├── ChatbotEvaluationIT.java
│       │           │   ├── ChatbotEvaluationV2FixtureTest.java
│       │           │   ├── ChatbotEvaluationV2IT.java
│       │           │   ├── ChatbotEvaluationV3IT.java
│       │           │   ├── ChatConversationTest.java
│       │           │   ├── ChatFlexibilityTest.java
│       │           │   ├── ChatRateLimitTest.java
│       │           │   ├── GeminiClientTest.java
│       │           │   ├── GroundedAnswerTest.java
│       │           │   ├── KnowledgeBaseTest.java
│       │           │   ├── TavilyAnswerTest.java
│       │           │   └── TavilyClientTest.java
│       │           ├── payment/
│       │           │   └── SepayClientTest.java
│       │           ├── ChatIntegrationTest.java
│       │           ├── GoogleLoginIntegrationTest.java
│       │           ├── LoginThrottleTest.java
│       │           ├── ManagementIntegrationTest.java
│       │           ├── MigrationUpgradeTest.java
│       │           ├── PasswordResetIntegrationTest.java
│       │           ├── ProductEngagementIntegrationTest.java
│       │           ├── ReleaseIntegrationTest.java
│       │           ├── SampleActivityIntegrationTest.java
│       │           ├── SampleCatalogIntegrationTest.java
│       │           ├── SepayPaymentConcurrencyTest.java
│       │           ├── SepayPaymentIntegrationTest.java
│       │           ├── ShippingIntegrationTest.java
│       │           ├── ShopIntegrationTest.java
│       │           ├── SkuMigrationUpgradeTest.java
│       │           ├── SupportConcurrencyTest.java
│       │           ├── SupportIntegrationTest.java
│       │           ├── TimestampPrecisionIntegrationTest.java
│       │           └── UploadHttpIntegrationTest.java
│       └── resources/
│           └── application-test.yml
├── .dockerignore
├── .gitignore
├── compose.yaml
├── Dockerfile
├── pom.xml
└── README.md
```

Tổng cộng 377 tệp: 373 tệp được Git quản lý tại commit rà soát và 4 tệp báo cáo/bằng chứng mới.

## Dữ liệu cục bộ không đưa lên Git

```text
.runtime/    cấu hình khóa, kết nối, log chạy, công cụ tạm và database H2 cục bộ
.backups/    bản sao lưu SQL/database
target/      JAR, class đã biên dịch, tài nguyên và báo cáo Maven
.env         biến môi trường cục bộ; ứng dụng không tự động đọc tệp này
.git/        lịch sử và metadata Git
.DS_Store    metadata Finder của macOS
```

Database MySQL vận hành nằm trong Docker volume `sunicoffee_mysql_data`, không phải một thư mục mã nguồn trong repository. Ảnh tải lên và dữ liệu giao dịch nằm trong database; ảnh minh họa tĩnh nằm ở `src/main/resources/static/images/`. Khóa API lưu trong `.runtime/*.properties`, được nhập bởi cấu hình profile hoặc mount vào container.
