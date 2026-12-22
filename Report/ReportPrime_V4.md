# PrimeShop — Báo cáo bàn giao dự án

> **Cập nhật lần cuối:** 04/12/2026, 10:05 (giờ Việt Nam, UTC+07:00)
> **Repository:** `pht1412/PrimeShop-Fullstack`
> **Thư mục local:** `C:\Users\lhp14\Prime`
> **Mục đích:** Tài liệu bàn giao để người/AI ở phiên sau có thể nắm bối cảnh hệ thống, nghiệp vụ, trạng thái kiểm thử và các việc còn lại chỉ từ báo cáo này.
> **Nguồn sự thật:** Mã nguồn, cấu hình và kết quả kiểm thử hiện tại. Nếu tài liệu cũ khác với code, ưu tiên code mới nhất. Báo cáo không chứa secrets, token, mật khẩu, URL kết nối có credentials hoặc dữ liệu cá nhân.

## 1. Hướng dẫn sử dụng báo cáo

- Báo cáo này kế thừa bối cảnh dự án từ [ReportPrime_V3.md](./ReportPrime_V3.md), vốn tổng hợp lịch sử của V1/V2.
- Trước khi sửa code, xem `git status --short`, đọc diff liên quan và kiểm tra trạng thái thực tế; không mặc định mọi mô tả lịch sử còn đúng.
- Không tự động revert/ghi đè thay đổi chưa commit.
- Phân biệt unit test/mock với integration/runtime test: build hoặc test pass không chứng minh ứng dụng đã restart, schema đã cập nhật trên database thật, hay endpoint đã hoạt động trên production.
- Khi kiểm thử database, ưu tiên môi trường test, không ghi dữ liệu production/Supabase nếu chưa được người dùng xác nhận.

## 2. Tổng quan hệ thống

PrimeShop là monorepo thương mại điện tử gồm:

- `Backend-PrimeShop/`: REST API Java/Spring Boot.
- `Frontend-PrimeShop/`: React/TypeScript/JavaScript dùng Vite.
- `Report/`: tài liệu bàn giao dự án.

Hai mô hình bán hàng:

- **B2C / PrimeShop Official:** Admin tạo và quản lý sản phẩm của gian hàng chính thức.
- **C2C:** Người dùng đăng ký seller, chờ duyệt seller, sau đó đăng sản phẩm; sản phẩm tiếp tục chờ admin duyệt.

Các miền nghiệp vụ chính: xác thực/role, sản phẩm/danh mục, seller, giỏ hàng/voucher, checkout/order, payment, giao nhận/tracking, nhập kho/tồn kho/giá vốn, doanh thu, tin tức, ví, minigame và chat.

## 3. Stack và cấu trúc kỹ thuật

### Backend

- Spring Boot 3.4.4, Java release 17, Maven Wrapper.
- Spring Security/JWT, Spring Data JPA/Hibernate.
- JaCoCo 0.8.11; Maven Surefire 3.5.2.
- Package chính: `user`, `product`, `category`, `seller`, `cart`, `order`, `delivery`, `shipping`, `voucher`, `stock`, `payment`, `wallet`, `news`, `minigame`, `chatc2c` và các package hỗ trợ.
- PostgreSQL/Supabase là cấu hình production được ghi nhận trong báo cáo trước; cấu hình nền có thể còn sót cấu hình SQL Server lịch sử.
- Profile `prod` dùng Hibernate `ddl-auto: update`; Flyway hiện tắt theo thông tin từ V3. Không suy ra schema production đã được cập nhật nếu chưa kiểm tra runtime.

### Frontend

- React 18, TypeScript/JSX, Vite 6, Axios, React Router, MUI, SweetAlert2, Zustand và TanStack Query.
- Các lệnh thông thường tại `Frontend-PrimeShop/`: `npm run dev`, `npm run build`, `npm run lint`.
- Các cổng frontend/backend trong lịch sử là cấu hình từng dùng, không xác nhận server đang chạy tại thời điểm đọc báo cáo.

### Quy tắc môi trường

- Không mặc định process đang chạy là source mới nhất; restart backend có chủ đích khi kiểm tra runtime.
- Không đưa `.env`, password, JWT, payment keys, DB URL có credentials hoặc dữ liệu người dùng vào tài liệu.
- Không thao tác Supabase/production hay nâng cấp gói dịch vụ nếu chưa được người dùng cho phép.

## 4. Seller và sản phẩm

- `Product` gắn `SellerProfile` và `Category`; sản phẩm cần active và được duyệt mới xuất hiện trong catalog tương ứng.
- Shop chính thức được xác định bằng `SellerProfile.OFFICIAL_SHOP_NAME` (`PrimeShop Official`).
- Seller C2C mới có trạng thái `PENDING_REVIEW`; listing của seller cần bước duyệt riêng và khởi tạo ở trạng thái `PENDING`.
- Các trạng thái seller gồm `PENDING_REVIEW`, `VERIFIED_SELLER`, `BANNED_SELLER`; product gồm `PENDING`, `APPROVED`, `REJECTED`, `DISABLED`.
- Role seller có spelling lịch sử `ROLE_BUSSINESS`; không tự ý đổi nếu chưa kiểm tra toàn bộ nơi sử dụng.

Luồng C2C:

1. Người dùng đăng nhập và đăng ký Business.
2. `POST /api/seller/apply` tạo seller profile chờ duyệt.
3. Admin duyệt seller ở khu vực Business Manager.
4. Seller tạo listing C2C ở trạng thái chờ duyệt.
5. Admin duyệt/từ chối listing tại khu vực quản lý C2C.

Đây là hai bước duyệt độc lập: duyệt seller không đồng nghĩa duyệt sản phẩm. Backend checkout cũng phải chặn seller tự mua sản phẩm của chính mình; không chỉ dựa vào UI.

Catalog B2C và C2C có luồng/API riêng. Các API C2C được ghi nhận gồm `GET /api/product/c2c` và `GET /api/product/c2c/{productId}`. Khi sửa phân loại catalog, cần giữ đúng ranh giới giữa sản phẩm Official và listing C2C đã duyệt.

## 5. Cart, checkout, order và giao nhận

### Cart và checkout

- Cart chứa items và vouchers; tổng tiền/discount được tính từ cart items và voucher đủ điều kiện.
- `GET /api/cart/count` theo thay đổi trước đây trả tổng quantity, không phải số dòng sản phẩm; frontend dùng `CartContext` để đồng bộ badge sau thao tác cart/checkout.
- Checkout kiểm tra thông tin giao hàng, trạng thái/stock sản phẩm, quyền mua và giá vốn đối với sản phẩm Official.
- Items được nhóm theo seller; một lần checkout có thể tạo nhiều Order, mỗi seller một Order.
- Voucher discount được phân bổ giữa các seller orders; xử lý phần chênh làm tròn theo logic cuối nhóm.
- OrderItem giữ snapshot thông tin sản phẩm/giá/số lượng và giá vốn để lịch sử không phụ thuộc thay đổi sản phẩm sau checkout.
- Sau checkout thành công, cart dọn vouchers, discount và các tổng tiền đã tính theo logic hiện có.

### OrderStatus và PaymentStatus

Hai enum có ý nghĩa riêng:

- `OrderStatus`: tiến trình xử lý/giao đơn.
- `PaymentStatus`: trạng thái thu tiền/thất bại/hoàn tiền.

Các nguyên tắc nghiệp vụ được ghi nhận:

- Luồng phổ biến: `PENDING` → xác nhận/thanh toán → xử lý → kiểm kho → `READY_TO_SHIP` → `SHIPPED` → `DELIVERED`.
- Với COD, delivery phải xác nhận đã thu tiền trước khi hoàn tất trạng thái `DELIVERED`; backend cập nhật payment thành `PAID`.
- Khách xác nhận đã nhận hàng chuyển `DELIVERED` → `COMPLETED`; đây không phải điều kiện ghi nhận số lượng bán/doanh thu theo luồng hiện tại.
- Giao thất bại cần lý do và có thể chuyển tiếp theo transition hợp lệ.
- `SHIPPING` và `DELIVERED_FAILED` được giữ để đọc dữ liệu cũ; không xóa/đổi enum nếu chưa có kế hoạch migration.
- API delivery delegate quy tắc trạng thái về `OrderService`; không nhân đôi state machine trong controller.

API order/delivery trọng điểm được ghi nhận:

- `POST /api/order/create`
- `GET /api/order/get`, `GET /api/order/all-orders`
- `PUT /api/order/{orderId}/confirm-received`
- Các API admin cập nhật order status.
- Các API delivery cho danh sách đơn, cập nhật trạng thái, lịch sử tracking và thống kê.

## 6. Tồn kho, giá vốn và doanh thu

### Quyết định giá vốn

- Giá vốn tồn kho tính theo **bình quân gia quyền**.
- Phạm vi tính lợi nhuận là **PrimeShop Official**; C2C không bị chặn checkout vì thiếu giá vốn và không được tính vào lợi nhuận PrimeShop.
- Checkout sản phẩm Official bị từ chối nếu chưa có giá vốn hợp lệ.
- Không suy đoán giá vốn lịch sử khi không có dữ liệu chi phí.

Công thức sau khi nhập hàng:

```text
giá vốn bình quân mới =
  (tồn cũ × giá vốn bình quân cũ + số lượng nhập × giá vốn lô mới)
  / (tồn cũ + số lượng nhập)
```

Kết quả làm tròn 2 chữ số thập phân. Nếu giá vốn phần tồn cũ chưa biết thì nhập thêm hàng không làm giá vốn toàn bộ tồn cũ trở nên xác định.

- `Product.unitCost` lưu giá vốn hiện tại; chỉ hiển thị trong DTO admin phù hợp.
- `OrderItem.unitCost` là snapshot giá vốn mỗi đơn vị tại checkout.
- Lợi nhuận đơn Official = doanh thu thực nhận trừ snapshot giá vốn × quantity.
- Với order cũ thiếu snapshot, nếu dùng giá vốn hiện tại để bổ sung thì không thể đảm bảo phản ánh đúng giá vốn lịch sử.
- Nhập kho Official cập nhật ImportTransaction, stock và weighted average trong transaction; backend khóa sản phẩm để hạn chế race với checkout/nhập đồng thời.

### Báo cáo doanh thu

- Trang admin doanh thu được ghi nhận tại `/admin/revenues`.
- Header dùng aggregate `Revenue` hiện có (`totalRevenue`, `totalProfit`, `orderCount`); tổng có thể bao gồm cả export transactions.
- Bảng chi tiết liệt kê từng đơn Official giao thành công, thời gian giao, items, revenue, cost và profit; không liệt kê phiếu xuất kho.
- API từng đơn được ghi nhận: `GET /api/admin/revenue/orders?year=YYYY&month=M`; bỏ `month` để xem cả năm.
- Truy vấn dùng Order Official có status `DELIVERED`/`COMPLETED` và DeliveryTracking `DELIVERED` trong kỳ. Timestamp tracking là nguồn thời điểm giao.
- Đơn cũ thiếu snapshot giá vốn có thể để trống cost/profit thay vì hiển thị số ước tính.
- Aggregate header và tổng bảng chi tiết không nhất thiết bằng nhau nếu aggregate gồm export revenue/profit.
- Cần xem xét nghiệp vụ đảo doanh thu khi order đã giao sau đó bị trả/hủy; không mặc định logic hiện tại tự bút toán đảo.

## 7. Các tính năng khác đã ghi nhận từ V3

- **Delivery dashboard:** `/delivery-dashboard/` là trang tổng quan; `/delivery-dashboard/orders` là danh sách và thao tác vận chuyển. Thay đổi trước đây dùng API delivery hiện có.
- **Minigame:** giới hạn hai lượt mỗi user/game theo ghi nhận cũ; lượt hợp lệ được lưu ở `minigame_play_attempts`; API dùng user đăng nhập thay vì tin userId client gửi. Schema production chưa được xác minh.
- **Voucher:** được xử lý trong checkout hiện có; voucher minigame lấy theo user xác thực theo bối cảnh V3.
- **Supabase:** V3 ghi nhận đã có thông báo dự án `primeshop-db` bị pause; trong phiên trước không thao tác resume/nâng cấp hay dữ liệu. Trạng thái hiện thời cần kiểm tra trực tiếp nếu phát sinh yêu cầu vận hành.

## 8. Công việc trong phiên 04/12/2026 — kiểm thử Service

### Phạm vi

Mục tiêu là kiểm thử unit tầng Service bằng JUnit/Mockito sau refactor. Phạm vi JaCoCo Service được trao đổi không tính các phần chat/Gemini và payment-specific. Không thay đổi production code hoặc `pom.xml` trong phần công việc kiểm thử này.

Đã mở rộng/cập nhật test cho:

- `ProductService`: tạo sản phẩm seller/admin, slug duy nhất, ảnh, cập nhật, catalog/read, xóa ảnh và rating.
- `VoucherService`: truy vấn/CRUD, trạng thái/expiry, áp dụng và xóa khỏi cart, validation, xử lý nhiều voucher, voucher minigame.
- `CartService`: thêm item, trạng thái sản phẩm, cập nhật quantity/tổng tiền, cart rỗng và gán voucher.
- `DeliveryService`: lọc trạng thái delivery, delegate cập nhật trạng thái, thống kê, ngày giao dự kiến và tracking history.
- `OrderService`: checkout chia seller, voucher cleanup, COD/state transitions, sold/revenue idempotency, xác nhận nhận hàng và báo cáo doanh thu Official theo tháng/năm, gồm validate tháng.
- `SellerService`: duyệt seller, duyệt/từ chối sản phẩm, ban seller, danh sách seller/product.
- `RevenueService`: monthly calculation, cập nhật revenue order/export, đọc period/year và fallback aggregate null.

### Kết quả kiểm thử

Lệnh chạy cuối:

```powershell
cd Backend-PrimeShop
.\mvnw.cmd "-Dtest=*ServiceTest,*ServiceImplTest" test
```

- **84 tests, 0 failures, 0 errors, 0 skipped.**
- JaCoCo hoàn thành report tại `Backend-PrimeShop/target/site/jacoco/index.html`.
- JaCoCo phân tích **159 production classes** trong bundle; tổng của bundle không phải coverage riêng của Service vì còn class ngoài phạm vi.
- `git diff --check` pass.
- Có cảnh báo Mockito inline mock-maker self-attach sẽ thay đổi ở JDK tương lai; test hiện tại vẫn pass. Maven compile cũng còn warning Lombok/deprecated/unchecked đã tồn tại; không xử lý ngoài phạm vi.

### JaCoCo line coverage theo service trong phạm vi

| Service | Coverage dòng |
|---|---:|
| AuthService | 25,0% |
| CartService | 58,6% |
| CategoryService | 45,5% |
| CustomUserDetailsService | 100,0% |
| DeliveryService | 59,6% |
| ExportTransactionService | 44,2% |
| ImportTransactionService | 56,5% |
| MinigamePlayAttemptService | 81,0% |
| NewsServiceImpl | 58,2% |
| OrderService | 71,6% |
| ProductService | 59,8% |
| RevenueService | 86,5% |
| ReviewService | 63,2% |
| SellerService | 54,0% |
| ShippingService | 75,9% |
| UserService | 37,0% |
| VoucherService | 95,5% |
| WalletServiceImpl | 46,2% |

Coverage trên là **line coverage** các class Service cụ thể, không phải tổng coverage của HTML report. Module `GeminiService` và các payment services không thuộc phạm vi số liệu trên theo phạm vi đã thống nhất.

### Ghi chú xử lý test

- Khi mở rộng `ProductServiceTest`, stubbing `findById` được điều chỉnh để trả đúng product đã được lưu. Assertion seller status được sửa cho đúng kiểu dữ liệu.
- Repository production lưu product images bằng `saveAll`; test xác minh đúng phương thức đó. Trước khi sửa, verify nhầm `save` khiến Mockito báo lỗi và Lombok `toString` đệ quy vì entity Product ↔ ProductImage có quan hệ vòng.
- Các test vẫn là unit tests dùng mock; chúng không chứng minh database/HTTP/frontend integration hoạt động ngoài runtime.

## 9. Test inventory Service hiện tại

Thư mục `Backend-PrimeShop/src/test/java/com/primeshop/service/` hiện có các test class:

`AuthServiceTest`, `CartServiceTest`, `CategoryServiceTest`, `CustomUserDetailsServiceTest`, `DeliveryServiceTest`, `ExportTransactionServiceTest`, `ImportTransactionServiceTest`, `MinigamePlayAttemptServiceTest`, `NewsServiceImplTest`, `OrderServiceTest`, `ProductServiceTest`, `RevenueServiceTest`, `ReviewServiceTest`, `SellerServiceTest`, `ShippingServiceTest`, `UserServiceTest`, `VoucherServiceTest`, `WalletServiceImplTest`.

Đây là 18 test class được đưa vào lệnh chạy Service. Việc một class có test không đồng nghĩa mọi method/branch của service đã được kiểm tra; dùng JaCoCo class/method detail để chọn ca tiếp theo.

## 10. Các đường dẫn nguồn quan trọng

### Backend nghiệp vụ

- Product: `Backend-PrimeShop/src/main/java/com/primeshop/product/Product.java`, `ProductService.java`, `ProductRepo.java`.
- Seller: `Backend-PrimeShop/src/main/java/com/primeshop/seller/SellerProfile.java`, `SellerService.java`, `SellerRepo.java`.
- Cart: `Backend-PrimeShop/src/main/java/com/primeshop/cart/Cart.java`, `CartItem.java`, `CartService.java`.
- Order: `Backend-PrimeShop/src/main/java/com/primeshop/order/Order.java`, `OrderItem.java`, `OrderService.java`, `OrderStatus.java`, `OrderRepo.java`.
- Delivery: `Backend-PrimeShop/src/main/java/com/primeshop/delivery/DeliveryService.java`, `DeliveryTracking.java`, `DeliveryTrackingRepository.java`.
- Stock/revenue: `Backend-PrimeShop/src/main/java/com/primeshop/stock/ImportTransactionService.java`, `Revenue.java`, `RevenueService.java`.
- Voucher: `Backend-PrimeShop/src/main/java/com/primeshop/voucher/VoucherService.java`.
- Backend test folder: `Backend-PrimeShop/src/test/java/com/primeshop/service/`.

### Frontend

- Cart state/header: `Frontend-PrimeShop/src/context/CartContext.tsx`, `Frontend-PrimeShop/src/components/header.tsx`.
- Checkout: `Frontend-PrimeShop/src/pages/checkout/CheckoutPage.tsx`.
- Admin revenue/import: `Frontend-PrimeShop/src/pages/admin/RevenueManager.tsx`, `ImportTransactionManager.tsx`.
- Delivery: `Frontend-PrimeShop/src/pages/delivery/DeliveryOverview.tsx`, `DeliveryDashboard.tsx`.
- C2C: `Frontend-PrimeShop/src/pages/productC2C/C2CProductPage.tsx`, `C2CProductDetailPage.tsx`.

### Báo cáo coverage

- JaCoCo HTML: `Backend-PrimeShop/target/site/jacoco/index.html`.
- JaCoCo XML: `Backend-PrimeShop/target/site/jacoco/jacoco.xml`.
- Surefire text/XML reports: `Backend-PrimeShop/target/surefire-reports/`.

Các file trong `target/` là generated output; không coi đó là source code chuẩn để chỉnh sửa.

## 11. Trạng thái Git và giới hạn xác nhận

- Tại lúc tạo V4, thay đổi chưa commit trong `git status --short` tập trung ở test Service: `CartServiceTest.java` và `OrderServiceTest.java` là tracked modifications; các test class mới trong inventory phía trên hiện ở trạng thái untracked.
- Không có production source hoặc dependency manifest thay đổi trong phần công việc Service của phiên này.
- Không tạo commit.
- Chưa xác nhận endpoint mới trên database thật, schema trên Supabase, cổng thanh toán thật, backend đã restart, hoặc frontend browser/E2E trong phiên này.
- Chưa chạy toàn bộ integration tests hoặc frontend build trong phiên này.
- Coverage JaCoCo tại report bundle không lọc class theo package/service; số liệu trong bảng được đọc từ counter của từng Service class.

## 12. Việc nên làm tiếp theo

1. Ưu tiên mở rộng các Service có line coverage thấp (ghi chú chi tiết ở cuối báo cáo).
2. Sau khi thêm test, chạy lại toàn bộ `-Dtest=*ServiceTest,*ServiceImplTest test`, không đánh giá coverage từ lần chỉ chạy một class.
3. Tiếp tục bổ sung nhánh nghiệp vụ còn thiếu cho Product, Cart, Delivery, Seller, Order; cân nhắc tách JaCoCo report scope Service trong một thay đổi riêng nếu cần báo cáo tổng Service rõ ràng hơn, không dùng excludes để che code chưa test.
4. Với thay đổi yêu cầu runtime, xác nhận backend restart đúng source, môi trường test phù hợp và kết quả API/UI; không suy luận runtime từ compile/unit test.
5. Kiểm tra `git status --short` và diff trước khi sửa tiếp; giữ nguyên các thay đổi chưa commit không thuộc task.

## Ưu tiên cho phiên làm việc tiếp theo

Các service còn thấp cần ưu tiên tăng coverage: **AuthService (25%), UserService (37%), CategoryService (45,5%), ExportTransactionService (44,2%) và WalletServiceImpl (46,2%)**.

## 13. Phiên làm việc ngày 22/12/2026 — cấu hình secrets và kết nối Supabase

### Thay đổi cấu hình

- Externalize JWT, VNPay, PayPal, MoMo, database và SSL credentials khỏi cấu hình được commit; bổ sung `Backend-PrimeShop/.env.example`.
- Chuyển VNPay config từ hằng số hard-code sang Spring configuration injection.
- Cập nhật bootstrap để đọc `.env`, hỗ trợ các biến `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`; profile `test` dùng H2 riêng và không nhận datasource từ cấu hình production.
- Khi thiếu `JWT_SECRET`, profile `prod` dừng với thông báo rõ ràng; dev/test có giá trị local/test-only. Sửa property SSL sang `server.ssl.enabled`.
- Cập nhật hướng dẫn thiết lập trong README và VNPay guide.

### Kiểm thử và chẩn đoán runtime

- Backend compile thành công.
- Service tests: **84 tests, 0 failures, 0 errors**.
- Đã khởi động backend với profile `test` trên H2; health endpoint trả HTTP 200. Có cảnh báo DDL của một số entity khi chạy H2, nên kết quả này chỉ xác nhận khởi động/context, không thay thế integration test với PostgreSQL.
- Lỗi `Could not resolve placeholder 'JWT_SECRET'` phát sinh do secret chưa được cung cấp sau khi chuyển sang externalized configuration; đây là lỗi cấu hình độc lập với database.
- Với lỗi PostgreSQL `The connection attempt failed`, DNS phân giải được nhưng TCP direct connection không tới được từ máy local. Supabase SQL Editor chạy `select now()` thành công. Dashboard Connect ghi Direct Connection mặc định dùng IPv6 và Session Pooler là đường thay thế cho mạng IPv4.
- Người dùng chọn Session Pooler và xác nhận ứng dụng đã chạy. Điều này hỗ trợ kết luận rằng lỗi DB nhiều khả năng nằm ở đường kết nối Direct IPv6/network; không đủ bằng chứng khẳng định Supabase paused là nguyên nhân của lần lỗi này. Việc pause trước đó vẫn có thể làm DB tạm thời không truy cập được cho đến khi resume hoàn tất.

### Lưu ý bảo mật và việc còn lại

- Không ghi credentials, database URL có credentials hoặc nội dung `.env` vào báo cáo/repository.
- Một screenshot trong phiên có hiển thị database password; nếu chưa làm, cần reset password và chỉ cập nhật giá trị mới trong `.env` local. Không chia sẻ connection string chứa password.
- Dùng đúng host, port, database và username từ Session Pooler dashboard; ưu tiên các biến `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, tránh giữ song song hai bộ biến datasource cũ/mới.
- `application-prod.yml` hiện dùng `spring.jpa.hibernate.ddl-auto: update`; khởi động production có thể cập nhật schema.
- Những thay đổi cấu hình/tài liệu trong phiên này chưa được commit. Chưa xác nhận runtime production trực tiếp từ phiên agent; việc ứng dụng chạy qua Session Pooler do người dùng xác nhận.
