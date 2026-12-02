# PrimeShop — Báo cáo bàn giao dự án

> **Cập nhật lần cuối:** 02/12/2026 (giờ Việt Nam, UTC+07:00)
> **Repository:** `pht1412/PrimeShop-Fullstack`
> **Thư mục local:** `C:\Users\lhp14\Prime`
> **Mục tiêu:** Cung cấp ngữ cảnh đủ để AI/thành viên mới hiểu kiến trúc, nghiệp vụ, các quyết định đã thống nhất và trạng thái triển khai trước khi tiếp tục làm việc.
> **Nguồn sự thật:** Mã nguồn hiện tại và kết quả kiểm chứng được ghi trong báo cáo này. Nếu báo cáo cũ khác với mã nguồn mới nhất, ưu tiên mã nguồn. Không chứa secrets, token, thông tin đăng nhập hoặc dữ liệu cá nhân.

## 1. Hướng dẫn đọc và bối cảnh

- Đây là báo cáo hiện trạng mới nhất, tổng hợp nền tảng từ [ReportPrime_v2.md](./ReportPrime_v2.md) và lịch sử từ [ReportPrime_v1.md](./ReportPrime_v1.md).
- V1/V2 hữu ích cho lịch sử triển khai; không mặc định mọi mô tả trong đó còn đúng ở hiện tại.
- Đọc báo cáo này trước khi thay đổi code, sau đó kiểm tra `git status --short` và đọc diff ở các file liên quan. Worktree hiện có nhiều thay đổi chưa commit.
- Không tự động revert/ghi đè các thay đổi chưa commit.
- Build/compile/test không đồng nghĩa backend đã restart hoặc thay đổi đã chạy trên database thật.

## 2. Tóm tắt hệ thống

PrimeShop là monorepo thương mại điện tử gồm React/TypeScript frontend và Spring Boot REST backend. Hệ thống có hai mô hình bán hàng:

- **B2C / PrimeShop Official:** Admin tạo và quản lý sản phẩm của shop chính thức.
- **C2C:** Người dùng đăng ký làm seller, được duyệt, đăng sản phẩm; sản phẩm tiếp tục chờ admin duyệt.

Các luồng nghiệp vụ lớn:

1. Đăng ký/đăng nhập và phân quyền bằng JWT.
2. Duyệt danh mục, sản phẩm, seller và nội dung quản trị.
3. Giỏ hàng, voucher, checkout, chia đơn theo seller.
4. Thanh toán COD, thẻ/cổng điện tử, ví và các luồng tích hợp khác trong codebase.
5. Xử lý đơn, giao nhận, tracking, xác nhận COD, giao thất bại/hoàn hàng.
6. Quản lý tồn kho, nhập kho, giá vốn và báo cáo doanh thu/lợi nhuận.
7. Các tính năng bổ sung như chat/WebSocket, tin tức, ví, minigame.

## 3. Cấu trúc và công nghệ

```text
Prime/
├── Backend-PrimeShop/       # Spring Boot REST API
├── Frontend-PrimeShop/      # React / TypeScript / Vite
├── Report/                  # Các báo cáo bàn giao
│   ├── ReportPrime_v1.md
│   ├── ReportPrime_v2.md
│   └── ReportPrime_V3.md    # Báo cáo bàn giao mới nhất
└── README.md
```

### Backend

- Spring Boot 3.4.4, Maven Wrapper, Java release 17.
- Spring Security/JWT, Spring Data JPA/Hibernate, REST API.
- PostgreSQL/Supabase là cấu hình production hiện có; cấu hình nền còn có thể giữ thông tin SQL Server cũ.
- Các domain gồm auth/user, product/category, seller, cart/order, delivery/tracking, stock/revenue, payment, voucher, news, chat/WebSocket và admin.
- Profile `prod` trong `Backend-PrimeShop/src/main/resources/application-prod.yml` có `ddl-auto: update`; Flyway đang tắt.
- Cấu hình thật lấy từ môi trường/secret. Không đọc hoặc ghi DB URL, password, `.env`, JWT hay payment keys vào report/chat/commit.

### Frontend

- React 18, TypeScript/JSX, Vite 6, Axios, React Router, MUI, SweetAlert2, Zustand, TanStack Query.
- Các lệnh thường dùng tại `Frontend-PrimeShop/`: `npm run dev`, `npm run build`, `npm run lint`.
- Các báo cáo trước quan sát frontend local trên cổng 5174, backend HTTP cổng 8080; đây là cấu hình/môi trường từng dùng, không xác nhận server đang chạy lúc đọc báo cáo.
- Router gốc và route admin/customer/delivery nằm trong `Frontend-PrimeShop/src`.

### Quy tắc môi trường và dữ liệu

- Không mặc định process đang chạy cổng 8080 là source mới nhất; xác nhận backend đã restart nếu cần kiểm thử runtime.
- Không ghi dữ liệu production/Supabase để thử nghiệm nếu chưa có xác nhận rõ ràng.
- Không gửi thông tin nhạy cảm trong log hoặc yêu cầu hỗ trợ.
- Khi kiểm thử database, ưu tiên truy vấn chỉ đọc và tránh xuất dữ liệu cá nhân.

## 4. Mô hình sản phẩm và seller

- Entity `Product` gắn seller và category; sản phẩm public cần `active = true`, trạng thái được duyệt.
- Shop chính thức được xác định qua `SellerProfile.OFFICIAL_SHOP_NAME`, giá trị `PrimeShop Official`.
- Admin tạo sản phẩm Official bằng API admin; backend gắn shop chính thức, tạo trạng thái `APPROVED`.
- Seller C2C tạo sản phẩm ở trạng thái `PENDING`, admin duyệt ở màn C2C.
- Seller profile có các trạng thái như `PENDING_REVIEW`, `VERIFIED_SELLER`, `BANNED_SELLER`.
- Role seller có spelling lịch sử `ROLE_BUSSINESS`; không tự đổi nếu chưa kiểm tra mọi nơi sử dụng.

### Luồng seller/C2C

1. User đăng nhập và đăng ký Business tại account.
2. `POST /api/seller/apply` tạo seller profile chờ duyệt.
3. Admin duyệt seller tại `/admin/business-manager`.
4. Seller đăng sản phẩm C2C; sản phẩm mới cần được duyệt riêng.
5. Admin duyệt listing tại `/admin/c2c-management`.

`business-manager` duyệt seller; `c2c-management` duyệt sản phẩm. Đây là hai bước khác nhau.

### Tách catalog

- B2C: `/all-products`, chi tiết `/product-detail/:slug`; catalog lọc sản phẩm Official.
- C2C: `/c2c`, chi tiết `/c2c-product-detail/:id`; chỉ hiện sản phẩm C2C đã được duyệt.
- API C2C gồm `GET /api/product/c2c` và `GET /api/product/c2c/{productId}`.
- Không chỉ dựa vào UI để ngăn chủ shop tự mua: backend checkout cũng phải từ chối seller tự đặt sản phẩm của mình.

## 5. Đơn hàng, thanh toán và giao nhận

### Tạo đơn

- Checkout kiểm tra thông tin giao hàng, trạng thái sản phẩm, tồn kho và quyền mua.
- Sản phẩm giỏ hàng được nhóm theo seller; mỗi seller nhận một Order riêng.
- Giá trị voucher được phân bổ giữa các đơn seller; phần chênh làm tròn được xử lý ở nhóm cuối.
- `OrderItem` lưu snapshot tên/ảnh/giá/số lượng; hiện bổ sung snapshot giá vốn cho Official.
- Khi checkout, sản phẩm được khóa pessimistic để tránh hai đơn cùng bán vượt tồn kho.

### OrderStatus và PaymentStatus

Hai trạng thái biểu diễn hai vấn đề độc lập:

- `OrderStatus`: tiến trình xử lý/giao đơn.
- `PaymentStatus`: đã thu, thất bại hoặc hoàn tiền.

Luồng trạng thái hiện có được kiểm tra tập trung trong `OrderService`/`OrderStatus`:

- Đơn mới → xác nhận → xử lý → kiểm kho → sẵn sàng giao → đã bàn giao → giao thành công.
- COD phải xác nhận đã thu tiền khi giao thành công; backend đặt payment status thành `PAID`.
- Sau trạng thái `DELIVERED`, khách hàng có thể xác nhận nhận hàng để chuyển sang `COMPLETED`; xác nhận này không phải điều kiện tăng số lượng đã bán/doanh thu.
- Giao thất bại cần lý do; có thể giao lại hoặc trả hàng/hoàn tiền theo trạng thái hợp lệ.
- `SHIPPING` và `DELIVERED_FAILED` được giữ để đọc dữ liệu lịch sử; không xóa/đổi enum cũ nếu chưa có kế hoạch migrate.

### Ghi nhận “đã bán” và doanh thu

- Khi đơn chuyển sang `DELIVERED`, `OrderService` cập nhật số lượng sold, được bảo vệ để tránh cộng lặp khi cập nhật trạng thái trùng.
- COD chỉ được chuyển `DELIVERED` khi đã xác nhận thu tiền.
- Đơn Official ghi doanh thu/lợi nhuận vào Revenue; đơn C2C vẫn có sold nhưng không ghi vào sổ lợi nhuận PrimeShop.
- Doanh thu đơn dùng số tiền thanh toán thực tế (ưu tiên `finalAmount`, fallback `totalAmount`).
- Khách bấm “đã nhận hàng” không phải điều kiện để ghi nhận doanh thu ở luồng này.

### API order/delivery trọng điểm

- `POST /api/order/create`
- `GET /api/order/get`
- `GET /api/order/all-orders`
- `PUT /api/order/{orderId}/confirm-received`
- Admin cập nhật trạng thái qua API admin order.
- Delivery: `/api/delivery/orders`, cập nhật trạng thái, lịch sử tracking và thống kê.
- API delivery delegate về `OrderService`; không triển khai quy tắc trạng thái riêng trong controller.

## 6. Giá vốn, nhập kho và lợi nhuận

Đây là quyết định nghiệp vụ mới đã được người dùng xác nhận:

- Tính giá vốn theo **bình quân gia quyền**.
- Phạm vi là **PrimeShop Official**; không chặn checkout C2C và không tính C2C vào lợi nhuận PrimeShop.
- Không cho checkout sản phẩm Official khi giá vốn chưa được khai báo.
- Không suy đoán giá vốn tồn kho cũ nếu chi phí lịch sử không biết.

### Cách cập nhật bình quân

Khi nhập lô hàng:

```text
giá vốn bình quân mới =
  (tồn cũ × giá vốn bình quân cũ + số lượng nhập × giá vốn lô mới)
  / (tồn cũ + số lượng nhập)
```

Kết quả làm tròn 2 chữ số thập phân. Nếu hàng tồn cũ có giá vốn chưa biết, nhập thêm hàng không làm cho chi phí phần tồn cũ trở nên xác định; giá vốn bình quân tiếp tục `null` cho tới khi admin khai báo baseline hợp lệ.

### Snapshot và báo cáo

- `Product.unitCost` được lưu ở sản phẩm và chỉ đưa ra trong DTO admin.
- `OrderItem.unitCost` snapshot giá vốn từng đơn vị lúc checkout. Thay đổi giá vốn hàng sau này không thay đổi lợi nhuận lịch sử của đơn đã có snapshot.
- Lợi nhuận đơn Official = doanh thu thực nhận trừ tổng giá vốn snapshot × số lượng.
- Với đơn cũ đã tạo trước snapshot, logic chuyển `DELIVERED` có thể lấy giá vốn sản phẩm hiện tại để ghi snapshot nếu thiếu; nếu giá vốn hiện tại đã đổi thì đây không phải giá vốn lịch sử chính xác.
- Các sản phẩm Official cũ đang tồn kho cần admin nhập giá vốn ban đầu trong `/admin/products`.
- Cột `product.unit_cost` và `order_item.unit_cost` dự kiến được Hibernate `ddl-auto: update` tạo khi ứng dụng khởi động profile thích hợp. Chưa xác minh schema runtime/database thật trong phiên này.

### Nhập kho

- Màn `/admin/import-transactions` ghi nhận sản phẩm, số lượng, giá vốn lô nhập, nhà cung cấp, hóa đơn và ghi chú.
- API `POST /api/import-transactions` cập nhật ImportTransaction, tồn kho và bình quân giá trong transaction.
- UI và backend đều chỉ cho nhập kho hàng PrimeShop Official.
- Backend khóa sản phẩm khi nhập để tránh race với checkout/các lần nhập đồng thời.

## 7. Báo cáo doanh thu hiện tại

### Màn quản trị

- Trang: `/admin/revenues` (được khai báo trong `Frontend-PrimeShop/src/routes/AdminRoutes.jsx`).
- Chọn năm/tháng; header giữ 3 chỉ số tổng quan: tổng doanh thu, lợi nhuận, số đơn giao thành công.
- Bảng mới hiển thị từng đơn Official giao thành công, gồm mã đơn, thời điểm giao thành công, sản phẩm/số lượng, doanh thu, giá vốn và lợi nhuận.
- Bảng chi tiết không liệt kê phiếu xuất kho và không gom thành một dòng theo kỳ.
- Lọc danh sách đơn dựa trên timestamp của DeliveryTracking trạng thái `DELIVERED`; trạng thái hiện tại có thể là `DELIVERED` hoặc `COMPLETED`.
- Đơn cũ không có snapshot giá vốn có thể hiển thị `—` ở giá vốn/lợi nhuận thay vì dùng số ước tính.

### Header và lưu ý diễn giải

- Header vẫn dùng bảng `Revenue` hiện có (`totalRevenue`, `totalProfit`, `orderCount`) để giữ nguyên các số liệu đã có.
- Entity `Revenue` tính `totalRevenue = orderRevenue + exportRevenue` và `totalProfit = orderProfit + exportProfit`. Nếu hệ thống có giao dịch xuất kho, hai chỉ số tổng này bao gồm cả phần xuất kho, dù bảng chi tiết hiện chỉ liệt kê đơn hàng.
- Vì vậy không cộng lại các dòng đơn trong bảng để so với header nếu có xuất kho. Người dùng yêu cầu giữ nguyên các tổng header; không thay đổi định nghĩa đó trong lần cập nhật UI này.

### API cho bảng đơn

- `GET /api/admin/revenue/orders?year=YYYY&month=M`
- Bỏ `month` để lấy cả năm.
- Endpoint thuộc `/api/admin/**`, được bảo vệ bằng `ROLE_ADMIN`.
- Truy vấn lấy đơn Official trạng thái `DELIVERED`/`COMPLETED` có tracking giao thành công nằm trong khoảng kỳ được chọn; DTO gồm order ID, delivered time, revenue, cost, profit và danh sách sản phẩm.
- Endpoint báo cáo tổng hiện có: `GET /api/revenue/all`, `GET /api/revenue/period/{period}`, API theo năm và các endpoint calculate. Không xóa các endpoint đó chỉ vì bảng UI đổi cách trình bày.

## 8. Tóm tắt công việc trong phiên 02/12/2026

### Delivery dashboard

- Trước phiên, `/delivery-dashboard` và `/delivery-dashboard/orders` cùng render danh sách đơn.
- Route gốc và `/dashboard` hiện render trang tổng quan riêng với số liệu đơn chờ bàn giao, đang vận chuyển, đã giao và giao thất bại.
- `/delivery-dashboard/orders` giữ nguyên bảng, các thao tác cập nhật trạng thái và xem tracking. Dữ liệu tổng quan lấy từ API delivery hiện có; không thêm endpoint backend.

### Số lượng giỏ hàng

- Nguyên nhân badge luôn bằng 0: header dùng state cục bộ không lấy dữ liệu giỏ hàng; endpoint cũ đếm số dòng sản phẩm thay vì cộng quantity.
- `GET /api/cart/count` nay trả tổng quantity của các dòng giỏ hàng.
- Header dùng `CartContext`; số lượng được tải sau khi đăng nhập và đồng bộ sau khi thêm/cập nhật/xóa sản phẩm, mở/tải trang giỏ và đặt hàng thành công.

### Giới hạn minigame và voucher checkout

- Mỗi tài khoản được 2 lượt cho mỗi game. Backend ghi lượt vào bảng `minigame_play_attempts`; lượt submit đáp án hợp lệ bị tính kể cả khi trả lời sai. Request sai định dạng/game không hợp lệ bị từ chối trước khi ghi lượt.
- Backend khóa bản ghi user khi cấp lượt để hạn chế request đồng thời vượt giới hạn. API play và xem lượt yêu cầu xác thực; userId để tạo voucher lấy từ phiên đăng nhập, không tin userId do client gửi.
- Frontend hiển thị số lượt còn lại, khóa thao tác khi hết lượt; game câu hỏi khởi tạo đáp án cho cả Quiz và Ai là triệu phú. Các trò chơi có xử lý thua tự động vẫn trừ lượt trên server.
- Sau khi tạo order thành công, backend xóa danh sách voucher, discount và các tổng tiền đã tính khỏi cart. Lượt sử dụng voucher vẫn được xử lý trong luồng tạo đơn hiện có; dọn cart chỉ diễn ra sau khi đơn đã tạo.

### Supabase và bối cảnh vận hành

- Người dùng nhận thông báo project `primeshop-db` đang paused. Theo [tài liệu Availability của Supabase](https://supabase.com/docs/guides/deployment/going-into-prod#availability), project Free có thể bị pause khi ít hoạt động trong 7 ngày; resume project trong Dashboard. Nâng Pro để tránh pause do inactivity. Thông báo cho biết project có thể resume đến 06/01/2028.
- Đây là trao đổi hướng dẫn vận hành; trong phiên không truy cập Dashboard, không resume/nâng cấp project, và không thao tác dữ liệu Supabase.
- Các thay đổi mới cần schema `minigame_play_attempts`; chưa xác nhận bảng được tạo trên database production/Supabase. Chỉ kiểm chứng trên môi trường test.

### Các thay đổi nền từ trước phiên

- Worktree vốn đã có các thay đổi product, stock, giá vốn, order và revenue được tổng hợp ở các báo cáo V1/V2 và phần nghiệp vụ phía trên. Không quy các thay đổi đó thành công việc mới của ngày 02/12; không revert thay đổi chưa commit.

## 9. Các route và file nguồn quan trọng

### Routes frontend

- Khách hàng: `/`, `/all-products`, `/product-detail/:slug`, `/cart`, `/checkout`, `/account`, `/order-tracking`, `/c2c`, `/c2c-product-detail/:id`, `/payment-result`.
- Admin: `/admin/orders`, `/admin/products`, `/admin/business-manager`, `/admin/c2c-management`, `/admin/revenues` và các trang user/category/news/voucher/wallet.
- Delivery: `/delivery-dashboard/` là trang tổng quan; `/delivery-dashboard/orders` giữ danh sách và thao tác vận chuyển; có các route con dashboard/history.

### Product/stock

- `Backend-PrimeShop/src/main/java/com/primeshop/product/Product.java` — entity Product, stock và unit cost.
- `Backend-PrimeShop/src/main/java/com/primeshop/product/ProductService.java` — tạo/sửa/duyệt sản phẩm.
- `Backend-PrimeShop/src/main/java/com/primeshop/product/ProductAdminResponse.java` — DTO admin.
- `Backend-PrimeShop/src/main/java/com/primeshop/admin/AdminProductController.java` — API admin product.
- `Backend-PrimeShop/src/main/java/com/primeshop/stock/ImportTransactionService.java` — nhập kho và bình quân giá.
- `Backend-PrimeShop/src/main/java/com/primeshop/stock/ImportTransactionRequest.java` — hợp đồng request nhập kho.
- `Frontend-PrimeShop/src/pages/admin/ProductManager.tsx` — form và bảng sản phẩm admin.
- `Frontend-PrimeShop/src/pages/admin/ImportTransactionManager.tsx` — giao dịch nhập kho.
- `Frontend-PrimeShop/src/types/product.ts`, `import-transaction.ts` — kiểu dữ liệu frontend.

### Order/delivery/revenue

- `Backend-PrimeShop/src/main/java/com/primeshop/order/Order.java`, `OrderItem.java` — entity đơn và dòng đơn.
- `Backend-PrimeShop/src/main/java/com/primeshop/order/OrderService.java` — checkout, trạng thái, sold, doanh thu và lợi nhuận.
- `Backend-PrimeShop/src/main/java/com/primeshop/order/OrderRepo.java` — truy vấn đơn và đơn doanh thu.
- `Backend-PrimeShop/src/main/java/com/primeshop/order/RevenueOrderResponse.java` — DTO đơn cho bảng doanh thu.
- `Backend-PrimeShop/src/main/java/com/primeshop/admin/AdminRevenueController.java` — API admin cho danh sách đơn doanh thu.
- `Backend-PrimeShop/src/main/java/com/primeshop/delivery/DeliveryTracking.java`, `DeliveryTrackingRepository.java` — tracking và thời điểm giao.
- `Backend-PrimeShop/src/main/java/com/primeshop/stock/Revenue.java`, `RevenueService.java`, `RevenueController.java` — aggregate doanh thu theo kỳ.
- `Backend-PrimeShop/src/main/java/com/primeshop/config/SecurityConfig.java` — authorization endpoint.
- `Frontend-PrimeShop/src/pages/admin/RevenueManager.tsx` — header KPI, filter, bảng doanh thu chi tiết.
- `Frontend-PrimeShop/src/types/revenue.ts` — kiểu doanh thu và chi tiết đơn.

### Các file luồng chính khác

- `Backend-PrimeShop/src/main/java/com/primeshop/order/OrderStatus.java`, `PaymentStatus.java`, `OrderResponse.java`, `OrderController.java`.
- `Backend-PrimeShop/src/main/java/com/primeshop/delivery/DeliveryService.java`, `DeliveryController.java`.
- `Backend-PrimeShop/src/main/java/com/primeshop/product/ProductController.java`, `C2CProductResponse.java`.
- `Backend-PrimeShop/src/main/java/com/primeshop/cart/CartService.java`, `CartItemRepo.java`.
- `Backend-PrimeShop/src/main/java/com/primeshop/minigame/MinigameController.java`, `MinigamePlayAttempt.java`, `MinigamePlayAttemptService.java`.
- `Frontend-PrimeShop/src/context/CartContext.tsx`, `Frontend-PrimeShop/src/components/header.tsx`.
- `Frontend-PrimeShop/src/pages/games/MinigamePage.tsx`.
- `Backend-PrimeShop/src/main/java/com/primeshop/seller/SellerProfile.java`.
- `Frontend-PrimeShop/src/pages/checkout/CheckoutPage.tsx`.
- `Frontend-PrimeShop/src/pages/admin/OrderManager.tsx`, `types/order.ts`.
- `Frontend-PrimeShop/src/pages/delivery/DeliveryDashboard.tsx`, `UpdateStatusModal.tsx`, `TrackingHistoryModal.tsx`.
- `Frontend-PrimeShop/src/pages/productC2C/C2CProductPage.tsx`, `C2CProductDetailPage.tsx`.
- `Frontend-PrimeShop/src/pages/delivery/DeliveryOverview.tsx` — tổng quan delivery mới.

## 10. Kiểm chứng gần nhất (02/12/2026)

### Đã xác nhận

- Sau thay đổi giá vốn: `OrderServiceTest` + `ImportTransactionServiceTest`: **11/11 pass**.
- Sau thay đổi doanh thu theo từng đơn: backend compile toàn bộ module thành công và `OrderServiceTest`: **8/8 pass**.
- Frontend `npm run build`: thành công sau thay đổi doanh thu cuối cùng.
- Delivery dashboard, cart, checkout và minigame: frontend `npm run build` thành công sau các thay đổi; build hiện vẫn có cảnh báo CSS cũ và bundle lớn.
- Test backend tập trung `CartServiceTest`, `MinigamePlayAttemptServiceTest`, `OrderServiceTest`: **12/12 pass**.
- Integration test được chạy riêng: API đếm tổng quantity giỏ **1/1**, hai lần trả lời Quiz sai bị tính lượt và lần thứ ba bị từ chối **1/1**, voucher được gán theo tài khoản xác thực thay vì userId gửi lên **1/1**. Tổng **3/3 pass**.
- `git diff --check`: thành công.

### Cảnh báo và giới hạn

- Frontend build còn cảnh báo CSS cũ `height: 3px;s` và bundle JS minified lớn hơn ngưỡng 500 kB; build vẫn thành công, chưa xử lý vì ngoài phạm vi.
- Chưa chạy toàn bộ backend test suite.
- Chưa xác nhận bảng `minigame_play_attempts` được tạo trên Supabase/production; API minigame và cart mới được kiểm thử trên môi trường test.
- Chưa xác nhận project Supabase đã được resume hoặc thay đổi gói; không có thao tác trên project thật trong phiên này.
- Chưa chạy browser E2E hoặc gọi API bằng admin token cho endpoint doanh thu mới.
- Chưa kiểm tra truy vấn doanh thu trên database thật/production; compile không xác nhận JPQL hoạt động runtime trên DB đang dùng.
- Chưa xác nhận Hibernate đã cập nhật schema `unit_cost` trên database đang chạy.
- Chưa chạy end-to-end thanh toán/cổng payment thật, tracking COD thật hoặc workflow giao/hoàn hàng với account production.
- Revenue order API dùng đơn có trạng thái hiện tại `DELIVERED` hoặc `COMPLETED` cùng tracking `DELIVERED` trong kỳ. Cần kiểm tra nghiệp vụ khi một đơn đã giao sau đó bị trả/hủy: aggregate cũ có thể không tự đảo bút toán.
- Giá vốn đơn lịch sử thiếu snapshot không thể khôi phục chính xác nếu không có dữ liệu chi phí tại thời điểm bán.

## 11. Trạng thái Git và thay đổi chưa commit

- Tại lần cập nhật báo cáo 02/12/2026, các thay đổi dưới đây hiện trong worktree và **chưa commit**. Worktree đã có sửa đổi từ các lượt trước; chỉ phần cart/minigame/voucher và delivery overview được bổ sung trong phiên hôm nay.
- Backend mới/sửa trong các yêu cầu hôm nay: `CartItemRepo`, `CartService`, `SecurityConfig`, `MinigameController`, `MinigamePlayAttempt`, `MinigamePlayAttemptRepository`, `MinigamePlayAttemptService`, `UserRepo`, `OrderService`; test `CartApiTest`, `MinigameApiTest`, `CartServiceTest`, `MinigamePlayAttemptServiceTest`, `OrderServiceTest`.
- Frontend mới/sửa trong các yêu cầu hôm nay: `DeliveryRoutes.jsx`, `DeliveryOverview.tsx`, `delivery.css`, `CartContext.tsx`, `AuthContext.tsx`, `header.tsx`, `LoginPage.tsx`, `CartPage.tsx`, `CheckoutPage.tsx`, `ProductDetail.tsx`, `C2CProductDetailPage.tsx`, `MinigamePage.tsx`, `games.css`.
- Các thay đổi product/stock/order/revenue khác đã tồn tại trong worktree trước phiên này, bao gồm backend/frontend và test liên quan; phải xem `git status --short` và diff mới nhất trước khi tiếp tục, không coi danh sách phía trên là toàn bộ worktree.
- `ReportPrime_V3.md` được cập nhật tiếp thành bản bàn giao ngày 02/12; không tạo `ReportPrime_V4.md`.
- Không tạo commit nếu người dùng chưa yêu cầu.

## 12. Việc nên làm tiếp theo

1. Khi bắt đầu tác vụ mới, đọc báo cáo này, chạy `git status --short`, xem diff liên quan.
2. Restart backend source mới có chủ đích để xác nhận endpoint `/api/cart/count`, API attempts và Hibernate tạo bảng `minigame_play_attempts` trên đúng môi trường; chưa thử ghi dữ liệu production khi chưa được xác nhận.
3. Kiểm thử UI thực tế: badge sau thêm nhiều sản phẩm/số lượng và sau checkout; trang tổng quan delivery so với `/orders`; minigame còn/hết lượt và mọi loại trò chơi.
4. Xác nhận với người dùng trước khi resume/đổi gói hoặc thực hiện bất kỳ thao tác dữ liệu nào trên Supabase.
5. Đăng nhập admin và kiểm thử `GET /api/admin/revenue/orders?year=2026&month=11`; kiểm tra lọc theo delivered timestamp, sản phẩm, doanh thu, cost/profit snapshot và quyền truy cập.
6. Admin cần khai báo baseline giá vốn cho từng sản phẩm Official cũ còn tồn và chưa có cost.
7. Cân nhắc test thêm truy vấn API doanh thu: tháng/năm hợp lệ, đơn Official vs C2C, thời điểm tracking, trạng thái `DELIVERED`/`COMPLETED`, snapshot cost thiếu và authorization.
8. Nếu muốn KPI header chỉ phản ánh đơn hàng mà không bao gồm xuất kho, cần thay đổi rõ định nghĩa tổng `Revenue` hiện tại.

## 13. Quy tắc an toàn và tương thích

- Không tiết lộ `.env`, DB credentials/URL, JWT, payment/API keys hoặc dữ liệu cá nhân.
- Không chạy SQL ghi/xóa hoặc thao tác production nếu chưa được xác nhận.
- Không tự ý đổi tên enum/trạng thái lịch sử hay xóa cột/bảng.
- Không tuyên bố runtime/production đã hoạt động chỉ từ build/test.
- Giữ nguyên phân quyền backend; route guard frontend không phải ranh giới bảo mật.
- Không commit khi chưa được yêu cầu.
