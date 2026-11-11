# Cấu trúc mã nguồn RetailVision

## Quy tắc cho các đợt refactor

- Page sở hữu route và ghép giao diện; hook của feature sở hữu tương tác bất đồng
  bộ, trạng thái và thao tác nghiệp vụ. Tách theo trách nhiệm, không theo số dòng.
- Component UI dùng chung không gọi API nghiệp vụ. Hàm chuyển đổi và validation
  thuần nằm trong feature để có thể kiểm tra độc lập.
- Giữ API client tập trung trong `api/` ở giai đoạn này. Feature có thể dùng UI,
  hook và API chung; phần dùng chung không import ngược từ feature hoặc page.
- Backend giữ cấu trúc module nghiệp vụ hiện tại. Service điều phối quyền truy
  cập, nghiệp vụ và transaction; tách validator, policy và assembler trong chính
  module khi có trách nhiệm độc lập.
- `common` chỉ chứa thành phần thực sự dùng chung; kiểm tra dependency trước khi
  đưa một thành phần nghiệp vụ vào đó.
- Giữ hành vi API, snapshot, Kafka commit/callback và phạm vi dữ liệu theo tổ chức
  khi tách code. Theo dõi kiểm tra thực tế tại [REFACTORING_PLAN.md](REFACTORING_PLAN.md).

Các page `RegisterProduct`, `CreatePlanogram`, `Results` gắn route vào view của
feature. Sản phẩm tách `useProductEditor` và `useProductImages`; planogram tách
`usePlanogramEditor` và `editor/model.ts`; kết quả tách `useInspectionResult` và
`resultPresentation.ts`. Các file CSS entry giữ thứ tự import ban đầu, còn rule
của từng feature nằm cạnh mã của feature đó. TypeScript bật `strict` cho app và
cấu hình Node; Prettier thống nhất format.

`PlanogramServiceImpl` giữ transaction và thứ tự ghi SQL/MongoDB. Các thành phần
`PlanogramValidator`, `PlanogramLifecyclePolicy`, `PlanogramConfigMapper` và
`PlanogramResponseAssembler` sở hữu validation, trạng thái, chuyển đổi cấu hình
và dựng response. Assembler truy vấn dữ liệu trong transaction do service mở.

Backend tổ chức theo module nghiệp vụ; frontend tổ chức theo tính năng. Mục
tiêu là có thể đọc, kiểm thử và thay đổi một chức năng ở một nhóm file rõ ràng.

## Backend: module sở hữu nghiệp vụ

Mã Java nằm tại `backend/planogram-backend/src/main/java/com/planogram/planogrambackend`.

```text
product/                    # Tương tự cho store, planogram, auth, organization
  controller/               # HTTP, binding request, phân quyền ở endpoint
  dto/request/              # Dữ liệu đầu vào riêng của module
  dto/response/             # Hợp đồng dữ liệu trả cho frontend
  service/                  # Nghiệp vụ, transaction, phạm vi dữ liệu được phép xem
  repository/               # Truy vấn và Specification của module
  mapper/                   # Chuyển entity thành DTO
  entity/                   # Mô hình lưu trữ quan hệ
common/
  paging/                   # Hợp đồng phân trang và tiện ích truy vấn dùng chung
  error/                    # Hợp đồng lỗi HTTP và bản dịch
  security/                 # Xác thực, JWT và cấu hình quyền truy cập
  multitenancy/             # Ngữ cảnh tổ chức của request
```

Luồng đọc danh sách sản phẩm:

```text
ProductController.getProductsPage
  → ProductServiceImpl.getProductsPage
  → ProductRepository.findAll(ProductSpecifications.matching(...), pageable)
  → mapper của module
  → PageResponse<ProductResponse>
```

`common.paging` không phụ thuộc vào entity, service hay controller của các
module. Trách nhiệm của các thành phần dùng chung:

| Thành phần | Trách nhiệm |
| --- | --- |
| `PageQuery` | Chuẩn hóa tìm kiếm, kiểm tra page/size/sort, tạo Pageable |
| `StatusPageQuery` | Đọc cú pháp bộ lọc trạng thái; module cung cấp enum được chấp nhận |
| `PageResponse<T>` | Trả content và metadata từ Spring Data Page |
| `SearchPredicates` | Tìm kiếm không phân biệt hoa/thường, escape ký tự LIKE |

Tên trường tìm kiếm, trạng thái hợp lệ và điều kiện thuộc tổ chức nằm trong
`ProductSpecifications`, `StoreSpecifications`, `UserSpecifications`,
`PlanogramSpecifications` và các Specification thuộc `organization`.
`PlanogramPageQuery` nằm trong module planogram vì bộ lọc `storeId` thuộc
nghiệp vụ của module này.

### Phân trang và phạm vi truy cập

- Page bắt đầu từ `0`; size mặc định `20`, tối đa `100`.
- Sort chỉ nhận `newest`, `oldest`, `name`, `name-desc`. Tên thuộc tính SQL/JPA
  được module chỉ định trong source, không lấy trực tiếp từ request.
- ID là tiêu chí sắp xếp phụ để thứ tự ổn định khi nhiều bản ghi cùng tên hoặc
  thời gian tạo.
- Phạm vi tổ chức và cửa hàng được đưa vào Specification trước khi phân trang
  và đếm tổng. Không lấy một trang rồi mới lọc quyền trong bộ nhớ.
- Service của store/planogram sử dụng `StoreAccessService` để xác định quyền
  toàn tổ chức hoặc danh sách cửa hàng được truy cập. Bộ lọc cửa hàng chỉ định
  phải qua kiểm tra quyền xem.
- Endpoint quản trị tổ chức chỉ dành cho `SYSTEM_ADMIN`; endpoint quản trị
  người dùng chỉ dành cho `ADMIN` của tổ chức.

Các URL `/api/products/page`, `/api/stores/page`, `/api/planograms/page`,
`/api/users/page` và hai URL `/api/system/.../page` được xử lý tại controller
của module tương ứng. Các API danh sách hiện có vẫn phục vụ những nơi chọn
dữ liệu đang sử dụng chúng.

Khi thêm bộ lọc mới, thêm tại DTO/Specification của module sở hữu dữ liệu.
Chỉ đưa vào `common` khi thành phần thực sự dùng chung và không cần biết một
module cụ thể.

### Lỗi nghiệp vụ

Controller trả DTO; service dùng `ApiException` hoặc `ResponseStatusException`
để biểu diễn lỗi có ý nghĩa HTTP. `GlobalExceptionHandler` chịu trách nhiệm
định dạng và bản dịch. Ví dụ quản lý người dùng trả `409` khi trùng tài khoản,
`404` khi không tìm thấy người dùng trong tổ chức và `400` khi vai trò không
hợp lệ. Lỗi hệ thống ngoài dự kiến vẫn được ghi log và trả thông báo chung.

## Frontend: trang điều phối, tính năng xử lý tương tác

```text
frontend/src/
  app/                      # Provider, router, hiệu ứng điều hướng
  pages/                    # Ghép giao diện và điều phối thao tác của từng trang
  features/
    users/
      components/           # UserForm, StoreAssignments
      hooks/                # useStoreAssignments
    products/               # Form, thẻ sản phẩm, trạng thái nhận diện
    stores/                 # Form và thông tin cửa hàng
    planograms/             # Thành phần liên quan sơ đồ trưng bày
  components/ui/            # Checkbox, Switch, Field, Modal, Pagination…
  hooks/                    # Hook dùng chung cho nhiều tính năng
  api/                      # Kiểu dữ liệu và lời gọi HTTP
  config/                   # Điều hướng và kiểm tra đường dẫn quay lại
  i18n/                     # Ngôn ngữ và bản dịch
  styles/                   # Token, thành phần và bố cục
```

Các trang được tải qua `React.lazy` và `Suspense`. Một trang quản trị không
phải tải cùng mã của trang đăng nhập hoặc trang chủ khi chưa cần sử dụng.

### Dữ liệu bất đồng bộ

`usePagedCollection` gắn kết quả với đường dẫn, bộ lọc, ngôn ngữ và lần tải
hiện tại. Khi đổi request, trạng thái loading được suy ra từ định danh đó;
kết quả request cũ không được hiển thị thành dữ liệu của bộ lọc mới. Request
đọc được hủy bằng `AbortController` khi không còn cần thiết.

`useStoreAssignments` tách việc đọc/lưu quyền cửa hàng khỏi trang `Users`.
`StoreAssignments` được gắn `key={user.userId}` để trạng thái tương tác thuộc
đúng người được chọn. Kết quả ghi chỉ cập nhật giao diện sau khi server xác
nhận thành công; lỗi giữ nguyên lựa chọn cũ để người dùng có thể thử lại.

Bộ lọc danh sách sử dụng URL làm trạng thái đã áp dụng; nội dung đang nhập
được giữ riêng. Điều này hỗ trợ tải lại trang, quay lại/tiến tới và chia sẻ
đường dẫn có bộ lọc mà không cần đồng bộ state bằng chuỗi effect.

### Các control chọn dữ liệu

- `Checkbox`: chọn quyền cửa hàng, có trạng thái được chọn, disabled, focus
  bàn phím, nhãn và mô tả được liên kết bằng ARIA.
- `Switch`: bật/tắt trạng thái sản phẩm hoặc cửa hàng; dùng input thật với
  `role="switch"` để hỗ trợ bàn phím và trình đọc màn hình.
- Dropdown dùng cùng cách hiển thị mũi tên và trạng thái disabled.
- `StoreAssignments`: tìm theo tên/mã/địa chỉ, lọc đã gán/chưa gán, đếm số quyền,
  thông báo tải/lưu, lỗi tải và thao tác thử lại. Không cấp thêm quyền cho tài
  khoản hoặc cửa hàng đang ngừng hoạt động.

Giữ các control chung độc lập với API nghiệp vụ. Ví dụ `Checkbox` không biết
`storeId`; `StoreAssignments` và hook của tính năng chịu trách nhiệm xử lý ID.

## Kiểm tra khi thay đổi

Backend, trong `backend/planogram-backend`:

```sh
./mvnw clean test -Dspring.dotenv.enabled=false
```

Frontend, trong `frontend`:

```sh
npm run lint
npm run build
npm run test:ui
```

Khi chạy bằng Docker trên máy Mac, thêm tiền tố
`docker compose -f docker-compose.yml -f docker-compose.local.yml exec -T backend`
cho lệnh `mvn` hoặc `exec -T frontend` cho các lệnh `npm`, từ thư mục backend.

Kiểm thử truy vấn phân trang sử dụng H2 với dữ liệu nhiều tổ chức. Kiểm thử
HTTP kiểm tra vai trò và việc định tuyến về đúng module. Playwright kiểm tra
giao diện desktop/mobile, thao tác chọn quyền, lỗi mạng, đổi người dùng trong
khi lưu và bàn phím. Các bài kiểm tra UI dùng API giả lập để không ghi dữ liệu
thật.

Playwright cần browser và thư viện hệ thống. Trong container Linux ARM, browser
đi kèm Playwright có thể thiếu H.264 cho video trang chủ. Cấu hình đã hỗ trợ
`CHROMIUM_EXECUTABLE_PATH` để chọn Chromium có codec phù hợp; có thể dùng
`CHROMIUM_EXECUTABLE_PATH=/usr/bin/chromium npm run test:ui` khi đã cài browser đó.

## Quy ước Tailwind và CSS

Giữ Tailwind 3 để viết layout, spacing, responsive và trạng thái đơn giản. CSS
sở hữu token, giao diện thành phần dùng lại, animation và selector phức tạp.
Các feature dùng chung biến trong `tokens.css`; tránh đặt cùng một thuộc tính ở
cả utility và CSS không có layer trên cùng phần tử. Khi một mẫu control lặp lại,
đưa vào variant của component thay vì sao chép class/style nhiều nơi.

Các file CSS trong feature hiện vẫn được import toàn cục theo thứ tự cũ, chưa
phải CSS Modules. Cấu trúc này làm rõ nơi sở hữu và giữ giao diện ổn định; khi có
xung đột cụ thể có thể chuyển component đó sang CSS Modules trong đợt riêng.

## Vai trò người dùng hiện hành

Chỉ còn `SYSTEM_ADMIN`, `ADMIN`, `SALES_MANAGER`, `FIELD_AGENT`. Gói tổ chức
`TRIAL`/`PREMIUM` là metadata subscription, độc lập với vai trò người dùng.
Migration 004 phải được áp dụng trước khi triển khai code bốn vai trò lên database
cũ; tài khoản trial cũ được giữ ở trạng thái vô hiệu hóa và thu hồi session.
Chức năng organization usage không có entity/repository/bảng trong runtime hiện hành.
