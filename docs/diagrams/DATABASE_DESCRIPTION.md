# Đặc tả database RetailVision — bản final

Tài liệu mô tả model database hiện hành trong source và đi kèm [bản final draw.io](retailvision-eerd.drawio). Không trộn schema legacy vào model đang dùng. Chưa thực hiện kiểm kê dữ liệu của database đang chạy.

## 1. Kiến trúc và phạm vi

- **MariaDB:** 14 bảng, 152 cột và 35 khóa ngoại; lưu tài khoản, tổ chức, cửa hàng, danh mục, planogram và dữ liệu tham chiếu ảnh/vector.
- **MongoDB:** 4 collection với 50 field cấp gốc; 18 kiểu object nhúng với 151 field khai báo, lưu layout và kết quả phân tích linh hoạt.
- **Object storage:** URL/object key trỏ tới tệp ảnh; không có entity MinIO độc lập trong schema.
- SQL dùng kiểu, nullability, mặc định, PK, FK, unique/index theo `database/schema.sql`. Mongo dùng tên `@Field`, hoặc tên Java nếu không có annotation.

## 2. Định danh, thực thể yếu và ký pháp EER

**Mô hình khái niệm và PK kỹ thuật của SQL được phân biệt rõ.** FK bắt buộc không tự làm một thực thể yếu; ID kỹ thuật cũng không ngăn mô hình khái niệm chọn định danh theo khóa nghiệp vụ của chủ. Bản EERD này chọn PRODUCT theo `(OrgID, SKU_Code)` và PLANOGRAM theo `(StoreID, Code)`, có cơ sở từ unique constraint và NOT NULL hiện có. Không thay đổi schema.

| Khái niệm | Điều kiện / ký pháp | Áp dụng cho source này |
| --- | --- | --- |
| Khóa chính | Gạch chân liền thuộc tính định danh | Các ID riêng; cả UserID và StoreID của user_store. |
| Khóa ghép | Nhiều thuộc tính cùng tạo một khóa đầy đủ | user_store: (UserID, StoreID). |
| Thực thể kết hợp | Biểu diễn một mối liên hệ có dữ liệu riêng | user_store; planogram_product còn giữ ID block riêng. |
| Thực thể yếu cổ điển | Chữ nhật đôi; định danh cần khóa chủ + khóa bộ phận | PRODUCT dưới ORGANIZATION; PLANOGRAM dưới STORE theo lựa chọn khóa nghiệp vụ của mô hình khái niệm. |
| Quan hệ định danh | Hình thoi đôi nối chủ với thực thể yếu | ORGANIZATION–Owns–PRODUCT và STORE–Uses–PLANOGRAM. Phía yếu nối đôi do tham gia toàn phần. |
| Khóa bộ phận (partial key) | Gạch chân đứt; chỉ phân biệt các thực thể yếu trong cùng một chủ | PRODUCT.SKU_Code và PLANOGRAM.Code. Cả hai ghép với khóa chủ tạo định danh unique, NOT NULL trong SQL. |
| Tham gia bộ phận / toàn phần | Đường đơn / đôi giữa entity và diamond | Bên con bắt buộc khi FK NOT NULL; bên cha không bị FK buộc phải có con. |

**user_store** không có số thứ tự hay discriminator riêng chỉ duy nhất trong một chủ: khóa là hai FK cùng định danh một cặp phân công. Bản final biểu diễn nó là thực thể kết hợp có khóa ghép. Một mô hình khái niệm khác có thể diễn tả sự phụ thuộc định danh với nhiều chủ, nhưng phải tuyên bố quy ước đó; ở đây không sáng tạo thêm một partial key để có gạch đứt.

**planogram_product**, **product_image**, **product_image_embedding**, **user_session** và **password_reset_token** đều có ID riêng. ExpectedRow/ExpectedOrder không phải khóa bộ phận của block: unique constraint trên cặp này không có trong schema. Các object MongoDB nhúng là thuộc tính phức hợp/list, không được biến thành weak entity độc lập.

`ProductID` và `PlanogramID` vẫn được giữ như thuộc tính kỹ thuật, tooltip ghi rõ surrogate PK. Các bảng/từ điển bên dưới và trang tham chiếu FK giữ PK vật lý; không coi những ID kỹ thuật này là khóa khái niệm độc lập trong hai entity yếu. Tham khảo ký pháp: [Database System Concepts](https://www.db-book.com/Previous-editions/db4/slide-dir/ch2-2.pdf). Shape/weak-key dùng kiểu native của [draw.io Entity Relation library](https://github.com/jgraph/drawio/blob/dev/src/main/webapp/js/diagramly/sidebar/Sidebar-ER.js).

Trong bản final, mọi thuộc tính cùng phía dùng đúng một điểm chung ở giữa cạnh entity. Mỗi nhánh thuộc tính là một đoạn thẳng tới oval riêng; các điểm fan chung không mang ý nghĩa quan hệ dữ liệu mới. Các đường quan hệ gấp khúc để né mọi entity và thuộc tính; bố cục theo nhánh nghiệp vụ, không theo lưới đều.

## 3. Tổ chức, sở hữu và toàn vẹn

- store và product thuộc organization qua OrgID bắt buộc. user.OrgID nullable; source hỗ trợ SYSTEM_ADMIN không gắn tổ chức.
- brand và category là danh mục chung, không chứa OrgID. planogram thuộc tổ chức gián tiếp qua store. product_image và embedding gián tiếp qua product.
- user_store và planogram_product nối nhiều bảng. FK đơn không tự bảo đảm các phía thuộc cùng tổ chức; phạm vi truy cập/nghiệp vụ cần được kiểm tra tại service.
- Các cột audit CreatedBy/UpdatedBy là vai trò người thao tác, khác quan hệ sở hữu tổ chức. CreatedAt/UpdatedAt kế thừa được trải ra trên từng bảng có các cột đó.
- Source dùng các cờ/trạng thái hoạt động để vô hiệu hóa bản ghi. FK ON DELETE RESTRICT/SET NULL không đồng nghĩa xóa cascade hoặc tự xóa dữ liệu lịch sử.

## 4. Từ điển toàn bộ 14 bảng MariaDB

### organization

Tổ chức/khách hàng sử dụng hệ thống; là phạm vi phân tách dữ liệu nghiệp vụ. Lưu thông tin liên hệ, gói TRIAL/PREMIUM và trạng thái tổ chức.

**PK:** `OrgID`.

| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |
| --- | --- | --- | --- | --- | --- |
| `OrgID` | `VARCHAR(64)` | Không | PK | — | Định danh duy nhất của bản ghi. |
| `OrgName` | `VARCHAR(255)` | Không | — | — | Tên tổ chức. |
| `ContactName` | `VARCHAR(150)` | Có | — | — | Tên người liên hệ. |
| `ContactEmail` | `VARCHAR(255)` | Có | — | — | Email liên hệ. |
| `ContactPhone` | `VARCHAR(30)` | Có | — | — | Điện thoại liên hệ. |
| `SubscriptionPlan` | `ENUM('TRIAL', 'PREMIUM')` | Không | — | `'TRIAL'` | Gói thuê bao của tổ chức. |
| `Status` | `ENUM('ACTIVE', 'INACTIVE', 'SUSPENDED')` | Không | — | `'ACTIVE'` | Trạng thái theo tập ENUM của bảng. |
| `CreatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm tạo. |
| `CreatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản tạo bản ghi. Tham chiếu `user.UserID`. |
| `UpdatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` | Thời điểm cập nhật gần nhất. |
| `UpdatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản sửa bản ghi gần nhất. Tham chiếu `user.UserID`. |

**Index không unique:**
- `idx_organization_status`: (`Status`).
- `idx_organization_plan`: (`SubscriptionPlan`).

### store

Cửa hàng thuộc đúng một tổ chức. Lưu mã, địa chỉ, vùng, tọa độ và thông tin chủ cửa hàng. StoreCode chỉ duy nhất trong cùng OrgID.

**PK:** `StoreID`.

| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |
| --- | --- | --- | --- | --- | --- |
| `StoreID` | `VARCHAR(64)` | Không | PK | — | Định danh duy nhất của bản ghi. |
| `OrgID` | `VARCHAR(64)` | Không | FK; UQ: uq_store_org_code | — | Tham chiếu `organization.OrgID`. |
| `StoreCode` | `VARCHAR(100)` | Có | UQ: uq_store_org_code | — | Mã cửa hàng trong tổ chức. |
| `StoreName` | `VARCHAR(255)` | Không | — | — | Tên cửa hàng. |
| `Address` | `VARCHAR(500)` | Có | — | — | Địa chỉ cửa hàng. |
| `Region` | `VARCHAR(150)` | Có | — | — | Vùng/khu vực. |
| `GPS_Lat` | `DECIMAL(10, 7)` | Có | — | — | Vĩ độ. |
| `GPS_Long` | `DECIMAL(10, 7)` | Có | — | — | Kinh độ. |
| `OwnerName` | `VARCHAR(150)` | Có | — | — | Tên chủ cửa hàng. |
| `OwnerPhone` | `VARCHAR(30)` | Có | — | — | Số điện thoại chủ cửa hàng. |
| `IsActive` | `BOOLEAN` | Không | — | `TRUE` | Cờ đang hoạt động; hỗ trợ vô hiệu hóa bản ghi. |
| `CreatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm tạo. |
| `CreatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản tạo bản ghi. Tham chiếu `user.UserID`. |
| `UpdatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` | Thời điểm cập nhật gần nhất. |
| `UpdatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản sửa bản ghi gần nhất. Tham chiếu `user.UserID`. |

**Unique constraints:**
- `uq_store_org_code`: (`OrgID`, `StoreCode`).

**Index không unique:**
- `idx_store_org`: (`OrgID`).
- `idx_store_active`: (`IsActive`).
- `idx_store_region`: (`Region`).

### user

Tài khoản truy cập, danh tính và vai trò. Username duy nhất toàn hệ thống; mật khẩu lưu dạng hash. OrgID cho phép NULL để hỗ trợ SYSTEM_ADMIN. Role khác với gói subscription của tổ chức.

**PK:** `UserID`.

| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |
| --- | --- | --- | --- | --- | --- |
| `UserID` | `VARCHAR(64)` | Không | PK | — | Định danh duy nhất của bản ghi. |
| `OrgID` | `VARCHAR(64)` | Có | FK | — | Tham chiếu `organization.OrgID`. |
| `Role` | `ENUM('SYSTEM_ADMIN', 'ADMIN', 'SALES_MANAGER', 'FIELD_AGENT')` | Không | — | — | Vai trò phân quyền. |
| `Username` | `VARCHAR(100)` | Không | UQ: uq_user_username | — | Tên đăng nhập. |
| `PasswordHash` | `VARCHAR(255)` | Không | — | — | Hash mật khẩu. |
| `FullName` | `VARCHAR(200)` | Không | — | — | Họ tên tài khoản. |
| `Email` | `VARCHAR(255)` | Có | — | — | Email tài khoản. |
| `Phone` | `VARCHAR(30)` | Có | — | — | Điện thoại tài khoản. |
| `LastLoginAt` | `DATETIME` | Có | — | — | Lần đăng nhập gần nhất. |
| `IsActive` | `BOOLEAN` | Không | — | `TRUE` | Cờ đang hoạt động; hỗ trợ vô hiệu hóa bản ghi. |
| `CreatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm tạo. |
| `CreatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản tạo bản ghi. Tham chiếu `user.UserID`. |
| `UpdatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` | Thời điểm cập nhật gần nhất. |
| `UpdatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản sửa bản ghi gần nhất. Tham chiếu `user.UserID`. |

**Unique constraints:**
- `uq_user_username`: (`Username`).

**Index không unique:**
- `idx_user_org`: (`OrgID`).
- `idx_user_role`: (`Role`).
- `idx_user_active`: (`IsActive`).
- `idx_user_email`: (`Email`).

### user_store

Thực thể kết hợp biểu diễn phân công tài khoản vào cửa hàng. Một người dùng có thể được gán nhiều cửa hàng và một cửa hàng có thể có nhiều người dùng. Khóa ghép (UserID, StoreID) không cho lặp một cặp phân công; AssignedBy là người thực hiện việc gán, khác UserID là người được gán.

**PK:** `UserID`, `StoreID`.

| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |
| --- | --- | --- | --- | --- | --- |
| `UserID` | `VARCHAR(64)` | Không | PK; FK | — | Thành phần định danh cặp phân công. Tham chiếu `user.UserID`. |
| `StoreID` | `VARCHAR(64)` | Không | PK; FK | — | Thành phần định danh cặp phân công. Tham chiếu `store.StoreID`. |
| `AssignedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm phân công. |
| `AssignedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản thực hiện việc phân công. Tham chiếu `user.UserID`. |
| `IsActive` | `BOOLEAN` | Không | — | `TRUE` | Cờ đang hoạt động; hỗ trợ vô hiệu hóa bản ghi. |
| `CreatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm tạo. |
| `UpdatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` | Thời điểm cập nhật gần nhất. |

**Index không unique:**
- `idx_user_store_store`: (`StoreID`).
- `idx_user_store_active`: (`IsActive`).
- `idx_user_store_assigned_by`: (`AssignedBy`).

### brand

Danh mục thương hiệu dùng chung, không sở hữu OrgID. BrandName duy nhất. Sản phẩm có thể chưa được gán thương hiệu.

**PK:** `BrandID`.

| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |
| --- | --- | --- | --- | --- | --- |
| `BrandID` | `VARCHAR(64)` | Không | PK | — | Định danh duy nhất của bản ghi. |
| `BrandName` | `VARCHAR(255)` | Không | UQ: uq_brand_name | — | Tên thương hiệu. |
| `Description` | `TEXT` | Có | — | — | Nội dung mô tả. |
| `IsActive` | `BOOLEAN` | Không | — | `TRUE` | Cờ đang hoạt động; hỗ trợ vô hiệu hóa bản ghi. |
| `CreatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm tạo. |
| `CreatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản tạo bản ghi. Tham chiếu `user.UserID`. |
| `UpdatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` | Thời điểm cập nhật gần nhất. |
| `UpdatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản sửa bản ghi gần nhất. Tham chiếu `user.UserID`. |

**Unique constraints:**
- `uq_brand_name`: (`BrandName`).

**Index không unique:**
- `idx_brand_active`: (`IsActive`).

### category

Danh mục loại sản phẩm dùng chung, không sở hữu OrgID. CategoryName duy nhất. Sản phẩm có thể chưa được gán danh mục.

**PK:** `CategoryID`.

| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |
| --- | --- | --- | --- | --- | --- |
| `CategoryID` | `VARCHAR(64)` | Không | PK | — | Định danh duy nhất của bản ghi. |
| `CategoryName` | `VARCHAR(255)` | Không | UQ: uq_category_name | — | Tên danh mục. |
| `Description` | `TEXT` | Có | — | — | Nội dung mô tả. |
| `IsActive` | `BOOLEAN` | Không | — | `TRUE` | Cờ đang hoạt động; hỗ trợ vô hiệu hóa bản ghi. |
| `CreatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm tạo. |
| `CreatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản tạo bản ghi. Tham chiếu `user.UserID`. |
| `UpdatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` | Thời điểm cập nhật gần nhất. |
| `UpdatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản sửa bản ghi gần nhất. Tham chiếu `user.UserID`. |

**Unique constraints:**
- `uq_category_name`: (`CategoryName`).

**Index không unique:**
- `idx_category_active`: (`IsActive`).

### product

Danh mục SKU của một tổ chức. SKU_Code duy nhất trong tổ chức; Barcode không được khai báo unique. Lưu thumbnail và các thông tin mô tả; các ảnh tham chiếu được chuẩn hóa ở product_image.

**PK:** `ProductID`.

| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |
| --- | --- | --- | --- | --- | --- |
| `ProductID` | `VARCHAR(64)` | Không | PK | — | Định danh duy nhất của bản ghi. |
| `OrgID` | `VARCHAR(64)` | Không | FK; UQ: uq_product_org_sku | — | Tham chiếu `organization.OrgID`. |
| `SKU_Code` | `VARCHAR(150)` | Không | UQ: uq_product_org_sku | — | Mã SKU trong tổ chức. |
| `ProductName` | `VARCHAR(255)` | Không | — | — | Tên sản phẩm. |
| `BrandID` | `VARCHAR(64)` | Có | FK | — | Tham chiếu `brand.BrandID`. |
| `CategoryID` | `VARCHAR(64)` | Có | FK | — | Tham chiếu `category.CategoryID`. |
| `Barcode` | `VARCHAR(100)` | Có | — | — | Mã vạch, chưa có unique constraint. |
| `Description` | `TEXT` | Có | — | — | Nội dung mô tả. |
| `ThumbnailURL` | `VARCHAR(2048)` | Có | — | — | URL ảnh đại diện. |
| `ThumbnailObjectKey` | `VARCHAR(1024)` | Có | — | — | Object key của ảnh đại diện. |
| `IsActive` | `BOOLEAN` | Không | — | `TRUE` | Cờ đang hoạt động; hỗ trợ vô hiệu hóa bản ghi. |
| `CreatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm tạo. |
| `CreatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản tạo bản ghi. Tham chiếu `user.UserID`. |
| `UpdatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` | Thời điểm cập nhật gần nhất. |
| `UpdatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản sửa bản ghi gần nhất. Tham chiếu `user.UserID`. |

**Unique constraints:**
- `uq_product_org_sku`: (`OrgID`, `SKU_Code`).

**Index không unique:**
- `idx_product_org`: (`OrgID`).
- `idx_product_brand`: (`BrandID`).
- `idx_product_category`: (`CategoryID`).
- `idx_product_name`: (`ProductName`).
- `idx_product_barcode`: (`Barcode`).
- `idx_product_active`: (`IsActive`).

### product_image

Ảnh tham chiếu của một sản phẩm, gồm URL và object key lưu trữ, loại tệp, kích thước và trạng thái xử lý. Một sản phẩm có thể có nhiều ảnh. Không có OrgID riêng: phạm vi tổ chức đi qua ProductID.

**PK:** `ProductImageID`.

| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |
| --- | --- | --- | --- | --- | --- |
| `ProductImageID` | `VARCHAR(64)` | Không | PK | — | Định danh duy nhất của bản ghi. |
| `ProductID` | `VARCHAR(64)` | Không | FK | — | Tham chiếu `product.ProductID`. |
| `ImageURL` | `VARCHAR(2048)` | Không | — | — | URL ảnh tham chiếu. |
| `ObjectKey` | `VARCHAR(1024)` | Không | — | — | Khóa tệp trong object storage. |
| `OriginalFileName` | `VARCHAR(255)` | Có | — | — | Tên tệp gốc. |
| `MimeType` | `VARCHAR(100)` | Có | — | — | Kiểu MIME. |
| `FileSizeBytes` | `BIGINT UNSIGNED` | Có | — | — | Kích thước tệp tính bằng byte. |
| `Status` | `ENUM('ACTIVE', 'INACTIVE', 'PROCESSING', 'FAILED')` | Không | — | `'ACTIVE'` | Trạng thái theo tập ENUM của bảng. |
| `CreatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm tạo. |
| `CreatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản tạo bản ghi. Tham chiếu `user.UserID`. |
| `UpdatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` | Thời điểm cập nhật gần nhất. |
| `UpdatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản sửa bản ghi gần nhất. Tham chiếu `user.UserID`. |

**Index không unique:**
- `idx_product_image_product`: (`ProductID`).
- `idx_product_image_status`: (`Status`).
- `idx_product_image_created_by`: (`CreatedBy`).

### product_image_embedding

Vector đặc trưng của một ảnh theo một hợp đồng mô hình cụ thể. Unique ghép gồm ProductImageID, ModelName, ModelVersion, EmbeddingType và PreprocessingVersion. Lưu dữ liệu vector trực tiếp hoặc tham chiếu; có CreatedAt/CreatedBy, không có UpdatedAt/UpdatedBy trong schema.

**PK:** `EmbeddingID`.

| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |
| --- | --- | --- | --- | --- | --- |
| `EmbeddingID` | `VARCHAR(64)` | Không | PK | — | Định danh duy nhất của bản ghi. |
| `ProductImageID` | `VARCHAR(64)` | Không | FK; UQ: uq_image_model_embedding | — | Tham chiếu `product_image.ProductImageID`. |
| `ModelName` | `VARCHAR(150)` | Không | UQ: uq_image_model_embedding | — | Tên kiến trúc/model trích đặc trưng. |
| `ModelVersion` | `VARCHAR(100)` | Không | UQ: uq_image_model_embedding | — | Phiên bản/ref của model. |
| `EmbeddingType` | `VARCHAR(100)` | Không | UQ: uq_image_model_embedding | `'IMAGE_FEATURE'` | Loại vector đặc trưng. |
| `VectorDimension` | `INT UNSIGNED` | Không | — | — | Số chiều vector. |
| `EmbeddingData` | `LONGTEXT` | Có | — | — | Dữ liệu vector được lưu. |
| `VectorRef` | `VARCHAR(1024)` | Có | — | — | Tham chiếu vector ngoài nếu sử dụng. |
| `PreprocessingVersion` | `VARCHAR(100)` | Không | UQ: uq_image_model_embedding | `'v1'` | Phiên bản tiền xử lý ảnh. |
| `Status` | `ENUM('READY', 'PROCESSING', 'FAILED', 'INACTIVE')` | Không | — | `'PROCESSING'` | Trạng thái theo tập ENUM của bảng. |
| `CreatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm tạo. |
| `CreatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản tạo bản ghi. Tham chiếu `user.UserID`. |

**Unique constraints:**
- `uq_image_model_embedding`: (`ProductImageID`, `ModelName`, `ModelVersion`, `EmbeddingType`, `PreprocessingVersion`).

**Index không unique:**
- `idx_embedding_image`: (`ProductImageID`).
- `idx_embedding_model`: (`ModelName`, `ModelVersion`).
- `idx_embedding_status`: (`Status`).

### planogram

Mẫu bố trí trưng bày của một cửa hàng, có mã, khu vực, thời hạn và trạng thái. Code duy nhất trong cửa hàng. CreatedBy bắt buộc; UpdatedBy tùy chọn. OrgID được suy qua StoreID, không tồn tại như cột riêng.

**PK:** `PlanogramID`.

| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |
| --- | --- | --- | --- | --- | --- |
| `PlanogramID` | `VARCHAR(64)` | Không | PK | — | Định danh duy nhất của bản ghi. |
| `StoreID` | `VARCHAR(64)` | Không | FK; UQ: uq_planogram_store_code | — | Tham chiếu `store.StoreID`. |
| `Code` | `VARCHAR(100)` | Không | UQ: uq_planogram_store_code | — | Mã planogram trong cửa hàng. |
| `Name` | `VARCHAR(255)` | Không | — | — | Tên planogram. |
| `Description` | `TEXT` | Có | — | — | Nội dung mô tả. |
| `ZoneCode` | `VARCHAR(100)` | Có | — | — | Mã khu vực trưng bày. |
| `ZoneName` | `VARCHAR(150)` | Có | — | — | Tên khu vực trưng bày. |
| `ValidFrom` | `DATE` | Không | — | — | Ngày bắt đầu hiệu lực. |
| `ValidTo` | `DATE` | Có | — | — | Ngày kết thúc hiệu lực, có thể không giới hạn. |
| `Status` | `ENUM('DRAFT', 'ACTIVE', 'INACTIVE', 'EXPIRED')` | Không | — | `'DRAFT'` | Trạng thái theo tập ENUM của bảng. |
| `CreatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm tạo. |
| `CreatedBy` | `VARCHAR(64)` | Không | FK | — | Tài khoản tạo bản ghi. Tham chiếu `user.UserID`. |
| `UpdatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` | Thời điểm cập nhật gần nhất. |
| `UpdatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản sửa bản ghi gần nhất. Tham chiếu `user.UserID`. |

**Unique constraints:**
- `uq_planogram_store_code`: (`StoreID`, `Code`).

**Index không unique:**
- `idx_planogram_store`: (`StoreID`).
- `idx_planogram_status`: (`Status`).
- `idx_planogram_validity`: (`ValidFrom`, `ValidTo`).
- `idx_planogram_created_by`: (`CreatedBy`).

### planogram_product

Block sản phẩm trong planogram: giữ số lượng kỳ vọng và vị trí hàng/thứ tự. Có PlanogramProductID riêng. Cặp (PlanogramID, ProductID) chỉ có index, không unique: cùng một sản phẩm có thể xuất hiện ở nhiều block trong một planogram.

**PK:** `PlanogramProductID`.

| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |
| --- | --- | --- | --- | --- | --- |
| `PlanogramProductID` | `VARCHAR(64)` | Không | PK | — | Định danh duy nhất của bản ghi. |
| `PlanogramID` | `VARCHAR(64)` | Không | FK | — | Tham chiếu `planogram.PlanogramID`. |
| `ProductID` | `VARCHAR(64)` | Không | FK | — | Tham chiếu `product.ProductID`. |
| `ExpectedQuantity` | `INT UNSIGNED` | Không | — | `1` | Số lượng sản phẩm kỳ vọng tại block. |
| `ExpectedRow` | `INT UNSIGNED` | Có | — | — | Hàng kỳ vọng, đánh số từ 1 theo quy ước ứng dụng. |
| `ExpectedOrder` | `INT UNSIGNED` | Có | — | — | Thứ tự block trên hàng, đánh số từ 1 theo quy ước ứng dụng. |
| `ExpectedPosition` | `VARCHAR(150)` | Có | — | — | Mô tả vị trí bổ sung. |
| `CreatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm tạo. |
| `CreatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản tạo bản ghi. Tham chiếu `user.UserID`. |
| `UpdatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` | Thời điểm cập nhật gần nhất. |
| `UpdatedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản sửa bản ghi gần nhất. Tham chiếu `user.UserID`. |

**Index không unique:**
- `idx_planogram_product_planogram`: (`PlanogramID`).
- `idx_planogram_product_product`: (`ProductID`).
- `idx_planogram_product_lookup`: (`PlanogramID`, `ProductID`).

### user_session

Phiên đăng nhập và refresh token. Lưu hash của token, ngày hết hạn, thời điểm thu hồi và thông tin thiết bị. Đây không phải phiên kiểm tra ảnh ANALYSIS_SESSION.

**PK:** `SessionID`.

| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |
| --- | --- | --- | --- | --- | --- |
| `SessionID` | `VARCHAR(64)` | Không | PK | — | Định danh duy nhất của bản ghi. |
| `UserID` | `VARCHAR(64)` | Không | FK | — | Tham chiếu `user.UserID`. |
| `RefreshTokenHash` | `VARCHAR(255)` | Không | UQ: uq_user_session_token | — | Hash refresh token. |
| `ExpiresAt` | `DATETIME` | Không | — | — | Thời điểm hết hạn. |
| `RevokedAt` | `DATETIME` | Có | — | — | Thời điểm thu hồi phiên. |
| `DeviceInfo` | `VARCHAR(500)` | Có | — | — | Thông tin thiết bị/phiên. |
| `CreatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm tạo. |

**Unique constraints:**
- `uq_user_session_token`: (`RefreshTokenHash`).

**Index không unique:**
- `idx_user_session_user`: (`UserID`).
- `idx_user_session_expiry`: (`ExpiresAt`).
- `idx_user_session_revoked`: (`RevokedAt`).

### password_reset_token

Yêu cầu đặt lại mật khẩu của tài khoản, lưu TokenHash duy nhất, hạn sử dụng, thời điểm dùng và thời điểm yêu cầu. Không lưu token thô.

**PK:** `ResetTokenID`.

| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |
| --- | --- | --- | --- | --- | --- |
| `ResetTokenID` | `VARCHAR(64)` | Không | PK | — | Định danh duy nhất của bản ghi. |
| `UserID` | `VARCHAR(64)` | Không | FK | — | Tham chiếu `user.UserID`. |
| `TokenHash` | `CHAR(64)` | Không | UQ: uq_password_reset_token_hash | — | Hash token đặt lại mật khẩu. |
| `ExpiresAt` | `DATETIME` | Không | — | — | Thời điểm hết hạn. |
| `UsedAt` | `DATETIME` | Có | — | — | Thời điểm token đã được dùng. |
| `RequestedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm yêu cầu. |

**Unique constraints:**
- `uq_password_reset_token_hash`: (`TokenHash`).

**Index không unique:**
- `idx_password_reset_token_user`: (`UserID`).
- `idx_password_reset_token_expiry`: (`ExpiresAt`).

### organization_registration

Yêu cầu đăng ký tổ chức trước khi được xét duyệt. Lưu thông tin người liên hệ, gói yêu cầu, trạng thái và kết quả duyệt. Không có OrgID nên không vẽ quan hệ trực tiếp đến organization từ việc trùng tên tổ chức.

**PK:** `RegistrationID`.

| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |
| --- | --- | --- | --- | --- | --- |
| `RegistrationID` | `VARCHAR(64)` | Không | PK | — | Định danh duy nhất của bản ghi. |
| `OrgName` | `VARCHAR(255)` | Không | — | — | Tên tổ chức. |
| `ContactName` | `VARCHAR(150)` | Không | — | — | Tên người liên hệ. |
| `ContactEmail` | `VARCHAR(255)` | Không | — | — | Email liên hệ. |
| `ContactPhone` | `VARCHAR(30)` | Có | — | — | Điện thoại liên hệ. |
| `RequestedPlan` | `ENUM('TRIAL', 'PREMIUM')` | Không | — | `'TRIAL'` | Gói thuê bao được yêu cầu. |
| `Status` | `ENUM('PENDING', 'APPROVED', 'REJECTED')` | Không | — | `'PENDING'` | Trạng thái theo tập ENUM của bảng. |
| `ReviewedBy` | `VARCHAR(64)` | Có | FK | — | Tài khoản duyệt. Tham chiếu `user.UserID`. |
| `ReviewedAt` | `DATETIME` | Có | — | — | Thời điểm duyệt. |
| `RejectionReason` | `TEXT` | Có | — | — | Lý do từ chối. |
| `CreatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP` | Thời điểm tạo. |
| `UpdatedAt` | `DATETIME` | Không | — | `CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP` | Thời điểm cập nhật gần nhất. |

**Index không unique:**
- `idx_registration_status`: (`Status`).
- `idx_registration_email`: (`ContactEmail`).
- `idx_registration_reviewed_by`: (`ReviewedBy`).

## 5. Toàn bộ 35 quan hệ SQL

Mỗi dòng là một FK thực. Bội số tối đa là 1 ở cha và N ở con. Bên cha tham gia bộ phận vì FK không yêu cầu tồn tại ít nhất một con; bên con tham gia toàn phần khi cột FK không nullable.

| Constraint | Cột con → khóa cha | Cha : con | Con bắt buộc? | ON UPDATE | ON DELETE |
| --- | --- | --- | --- | --- | --- |
| `fk_store_organization` | `store.OrgID` → `organization.OrgID` | 1 : N | Có — đường đôi | CASCADE | RESTRICT |
| `fk_user_organization` | `user.OrgID` → `organization.OrgID` | 1 : N | Không — đường đơn | CASCADE | RESTRICT |
| `fk_user_store_user` | `user_store.UserID` → `user.UserID` | 1 : N | Có — đường đôi | CASCADE | RESTRICT |
| `fk_user_store_store` | `user_store.StoreID` → `store.StoreID` | 1 : N | Có — đường đôi | CASCADE | RESTRICT |
| `fk_user_store_assigned_by` | `user_store.AssignedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_product_organization` | `product.OrgID` → `organization.OrgID` | 1 : N | Có — đường đôi | CASCADE | RESTRICT |
| `fk_product_brand` | `product.BrandID` → `brand.BrandID` | 1 : N | Không — đường đơn | CASCADE | RESTRICT |
| `fk_product_category` | `product.CategoryID` → `category.CategoryID` | 1 : N | Không — đường đơn | CASCADE | RESTRICT |
| `fk_product_image_product` | `product_image.ProductID` → `product.ProductID` | 1 : N | Có — đường đôi | CASCADE | RESTRICT |
| `fk_embedding_product_image` | `product_image_embedding.ProductImageID` → `product_image.ProductImageID` | 1 : N | Có — đường đôi | CASCADE | RESTRICT |
| `fk_planogram_store` | `planogram.StoreID` → `store.StoreID` | 1 : N | Có — đường đôi | CASCADE | RESTRICT |
| `fk_planogram_product_planogram` | `planogram_product.PlanogramID` → `planogram.PlanogramID` | 1 : N | Có — đường đôi | CASCADE | RESTRICT |
| `fk_planogram_product_product` | `planogram_product.ProductID` → `product.ProductID` | 1 : N | Có — đường đôi | CASCADE | RESTRICT |
| `fk_user_session_user` | `user_session.UserID` → `user.UserID` | 1 : N | Có — đường đôi | CASCADE | RESTRICT |
| `fk_password_reset_token_user` | `password_reset_token.UserID` → `user.UserID` | 1 : N | Có — đường đôi | CASCADE | RESTRICT |
| `fk_registration_reviewed_by` | `organization_registration.ReviewedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_organization_created_by` | `organization.CreatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_organization_updated_by` | `organization.UpdatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_store_created_by` | `store.CreatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_store_updated_by` | `store.UpdatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_user_created_by` | `user.CreatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_user_updated_by` | `user.UpdatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_brand_created_by` | `brand.CreatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_brand_updated_by` | `brand.UpdatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_category_created_by` | `category.CreatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_category_updated_by` | `category.UpdatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_product_created_by` | `product.CreatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_product_updated_by` | `product.UpdatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_product_image_created_by` | `product_image.CreatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_product_image_updated_by` | `product_image.UpdatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_embedding_created_by` | `product_image_embedding.CreatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_planogram_created_by` | `planogram.CreatedBy` → `user.UserID` | 1 : N | Có — đường đôi | CASCADE | RESTRICT |
| `fk_planogram_updated_by` | `planogram.UpdatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_planogram_product_created_by` | `planogram_product.CreatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |
| `fk_planogram_product_updated_by` | `planogram_product.UpdatedBy` → `user.UserID` | 1 : N | Không — đường đơn | CASCADE | SET NULL |

## 6. Toàn bộ 4 collection MongoDB và 18 kiểu embedded

Nullability của các field MongoDB không được khai báo như SQL NOT NULL trong các class này. `_id` là document key; các field mang hậu tố ID khác không tự có unique index. Kiểu list là thuộc tính đa trị, kiểu class là thuộc tính phức hợp. Map<String, Object> có khóa động.

### Collection: SYSTEM_AUDIT_LOG

Collection SYSTEM_AUDIT_LOG lưu hành động, người thực hiện, đối tượng tác động, trạng thái trước/sau và thời gian. TargetEntity là mô tả động; không suy diễn một FK cố định đến bảng cụ thể.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/audit/document/SystemAuditLog.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `_id` | `String` | Khóa định danh document MongoDB. |
| `ActionType` | `String` |  |
| `PerformedBy` | `String` |  |
| `TargetEntity` | `String` |  |
| `PreviousState` | `Map<String, Object>` | Map khóa động; source không khai báo tập field con cố định. |
| `NewState` | `Map<String, Object>` | Map khóa động; source không khai báo tập field con cố định. |
| `Timestamp` | `Date` |  |

### Collection: ANALYSIS_SESSION

Collection ANALYSIS_SESSION lưu một lần kiểm tra ảnh, trạng thái xử lý, kết quả nhận diện và tuân thủ, hình học vùng kiểm tra cùng các snapshot. _id là khóa document; SessionID là mã nghiệp vụ UUID của phiên kiểm tra, không phải user_session.SessionID.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/AnalysisSession.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `_id` | `String` | Khóa định danh document MongoDB. |
| `SessionID` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `Status` | `String` |  |
| `AiModelVersion` | `String` |  |
| `TotalComplianceScore` | `Double` |  |
| `recognitionScore` | `Double` |  |
| `complianceResult` | `ComplianceResult` | Object `ComplianceResult`; xem định nghĩa embedded bên dưới. |
| `failureReason` | `String` |  |
| `ComplianceGrade` | `String` |  |
| `ProcessingTimeMs` | `Long` |  |
| `CreatedAt` | `Instant` | Thời điểm tạo. |
| `CompletedAt` | `Instant` |  |
| `Zone_X1` | `Integer` |  |
| `Zone_Y1` | `Integer` |  |
| `Zone_X2` | `Integer` |  |
| `Zone_Y2` | `Integer` |  |
| `Context` | `SessionContext` | Object `SessionContext`; xem định nghĩa embedded bên dưới. |
| `MediaAsset` | `MediaAsset` | Object `MediaAsset`; xem định nghĩa embedded bên dưới. |
| `InspectionSnapshot` | `InspectionSnapshot` | Object `InspectionSnapshot`; xem định nghĩa embedded bên dưới. |
| `DetectedObject` | `List<DetectedObject>` | Danh sách `DetectedObject`; xem định nghĩa embedded bên dưới. |
| `SessionKpiResult` | `List<SessionKpiResult>` | Danh sách `SessionKpiResult`; xem định nghĩa embedded bên dưới. |
| `MetricLog` | `List<MetricLog>` | Danh sách `MetricLog`; xem định nghĩa embedded bên dưới. |
| `BrandSummaryReport` | `List<BrandSummary>` | Danh sách `BrandSummary`; xem định nghĩa embedded bên dưới. |

### Collection: USER_ANNOTATION

Collection USER_ANNOTATION lưu chú thích/chỉnh sửa người dùng cho phiên kiểm tra: bbox, SKU gợi ý, người chú thích, người duyệt và trạng thái. Các ID là tham chiếu logic, không có FK xuyên MariaDB–MongoDB.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/UserAnnotation.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `_id` | `String` | Khóa định danh document MongoDB. |
| `SessionID` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `OrgID` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `AnnotatedBy` | `String` |  |
| `BBox_X` | `Integer` |  |
| `BBox_Y` | `Integer` |  |
| `BBox_W` | `Integer` |  |
| `BBox_H` | `Integer` |  |
| `UserSuggested_ProductID` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `Status` | `String` |  |
| `ReviewedBy` | `String` | Tài khoản duyệt. |
| `CreatedAt` | `Date` | Thời điểm tạo. |
| `UpdatedAt` | `Date` | Thời điểm cập nhật gần nhất. |

### Collection: PLANOGRAM_CONFIG

Collection PLANOGRAM_CONFIG lưu cấu hình linh hoạt bổ sung cho planogram SQL: layout, sản phẩm đối thủ, KPI và mục tiêu. Tra cứu theo PlanogramID và OrgID; source có ý định một config cho một planogram nhưng chưa khai báo unique index MongoDB cho cặp này.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/planogram/document/PlanogramConfig.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `_id` | `String` | Khóa định danh document MongoDB. |
| `OrgID` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `PlanogramID` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `Layout` | `PlanogramLayout` | Object `PlanogramLayout`; xem định nghĩa embedded bên dưới. |
| `CompetitorProducts` | `List<String>` | Danh sách giá trị `String`. |
| `KPIRules` | `Map<String, Object>` | Map khóa động; source không khai báo tập field con cố định. |
| `TargetMetrics` | `Map<String, Object>` | Map khóa động; source không khai báo tập field con cố định. |

### Embedded object: BrandSummary

Tổng hợp facing theo tên thương hiệu và danh sách thống kê theo danh mục. Tên thương hiệu được lưu như dữ liệu báo cáo; không phải FK BrandID.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/BrandSummary.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `BrandName` | `String` | Tên thương hiệu. |
| `TotalFacing` | `Integer` |  |
| `ByCategory` | `List<CategoryFacing>` | Danh sách `CategoryFacing`; xem định nghĩa embedded bên dưới. |

### Embedded object: CategoryFacing

Một mục thống kê facing theo tên danh mục trong BrandSummary.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/BrandSummary.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `CategoryName` | `String` | Tên danh mục. |
| `FacingCount` | `Integer` |  |

### Embedded object: ComplianceResult

Snapshot đầy đủ của bộ so sánh planogram: phiên bản, phạm vi điểm, trạng thái, tổng số block, điểm số lượng, số lượng thiếu/thừa/không biết, giới hạn đánh giá và các danh sách chi tiết. Là object nhúng, không phải collection độc lập.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/ComplianceResult.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `modelVersion` | `String` |  |
| `comparatorVersion` | `String` |  |
| `scoreScope` | `String` |  |
| `blockComplianceStatus` | `String` |  |
| `blockComplianceScore` | `Double` |  |
| `totalExpectedBlocks` | `Integer` |  |
| `totalObservedBlocks` | `Integer` |  |
| `totalEvaluatableExpectedBlocks` | `Integer` |  |
| `correctBlocks` | `Integer` |  |
| `missingBlocks` | `Integer` |  |
| `misplacedBlocks` | `Integer` |  |
| `extraBlocks` | `Integer` |  |
| `unknownObjects` | `Integer` |  |
| `ambiguousBlocks` | `Integer` |  |
| `unevaluableBlocks` | `Integer` |  |
| `quantityScore` | `Double` |  |
| `expectedUnits` | `Integer` |  |
| `matchedUnits` | `Integer` |  |
| `missingUnits` | `Integer` |  |
| `extraUnits` | `Integer` |  |
| `unknownCount` | `Integer` |  |
| `missingProductCount` | `Integer` |  |
| `misplacedCount` | `Integer` |  |
| `rowInferenceMethod` | `String` |  |
| `orderInferenceMethod` | `String` |  |
| `limitations` | `List<String>` | Danh sách giá trị `String`. |
| `evaluationLimitations` | `List<String>` | Danh sách giá trị `String`. |
| `products` | `List<ProductResult>` | Danh sách `ProductResult`; xem định nghĩa embedded bên dưới. |
| `expectedBlocks` | `List<ExpectedBlockResult>` | Danh sách `ExpectedBlockResult`; xem định nghĩa embedded bên dưới. |
| `observedBlocks` | `List<ObservedBlockResult>` | Danh sách `ObservedBlockResult`; xem định nghĩa embedded bên dưới. |
| `matchedBlocks` | `List<MatchedBlockResult>` | Danh sách `MatchedBlockResult`; xem định nghĩa embedded bên dưới. |

### Embedded object: ProductResult

Kết quả tổng hợp của một SKU: kỳ vọng, quan sát, vị trí, số lượng thiếu/thừa và trạng thái bố trí.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/ComplianceResult.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `productId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `productName` | `String` |  |
| `expectedQuantity` | `Integer` |  |
| `actualQuantity` | `Integer` |  |
| `expectedRow` | `Integer` |  |
| `expectedOrder` | `Integer` |  |
| `expectedPosition` | `String` |  |
| `observedRows` | `List<Integer>` | Danh sách giá trị `Integer`. |
| `observedOrders` | `List<Integer>` | Danh sách giá trị `Integer`. |
| `missingQuantity` | `Integer` |  |
| `extraQuantity` | `Integer` |  |
| `status` | `String` |  |
| `placementStatus` | `String` |  |

### Embedded object: ExpectedBlockResult

Trạng thái của một block kỳ vọng: ID block, dữ liệu sản phẩm, vị trí, số lượng, khả năng đánh giá và block quan sát được ghép.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/ComplianceResult.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `expectedBlockId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `planogramProductId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `productId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `productName` | `String` |  |
| `expectedRow` | `Integer` |  |
| `expectedOrder` | `Integer` |  |
| `expectedQuantity` | `Integer` |  |
| `expectedPosition` | `String` |  |
| `status` | `String` |  |
| `matchedObservedBlockId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `reason` | `String` |  |
| `evaluable` | `Boolean` |  |

### Embedded object: ObservedBlockResult

Một block quan sát: SKU, hàng/nhóm/thứ tự suy ra, số lượng, các ObjectID, bbox và block kỳ vọng được ghép.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/ComplianceResult.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `observedBlockId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `productId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `observedRow` | `Integer` |  |
| `inferredGroupIndex` | `Integer` |  |
| `observedOrder` | `Integer` |  |
| `actualQuantity` | `Integer` |  |
| `objectIds` | `List<String>` | Danh sách giá trị `String`. |
| `boundingBoxes` | `List<BoundingBoxSnapshot>` | Danh sách `BoundingBoxSnapshot`; xem định nghĩa embedded bên dưới. |
| `status` | `String` |  |
| `matchedExpectedBlockId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `reason` | `String` |  |

### Embedded object: BoundingBoxSnapshot

Bản sao tọa độ x, y, w, h trong kết quả block; không có ID riêng và không là thực thể yếu độc lập.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/ComplianceResult.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `x` | `Double` |  |
| `y` | `Double` |  |
| `w` | `Double` |  |
| `h` | `Double` |  |

### Embedded object: MatchedBlockResult

Kết quả ghép một block kỳ vọng với một block quan sát: SKU, vị trí hai phía, trạng thái và lý do.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/ComplianceResult.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `expectedBlockId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `observedBlockId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `productId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `expectedRow` | `Integer` |  |
| `expectedOrder` | `Integer` |  |
| `observedRow` | `Integer` |  |
| `observedOrder` | `Integer` |  |
| `status` | `String` |  |
| `reason` | `String` |  |

### Embedded object: DetectedObject

Một đối tượng YOLO đã phát hiện, có ObjectID, kết quả nhận diện ProductID, vị trí, độ tương tự/độ tin cậy và trạng thái tuân thủ. ObjectID là mã đối tượng trong kết quả, không phải khóa của collection riêng.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/DetectedObject.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `ObjectID` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `ProductID` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `ObjectType` | `String` |  |
| `DetectedRowIndex` | `Integer` |  |
| `detectedOrderIndex` | `Integer` |  |
| `recognitionSimilarity` | `Double` |  |
| `complianceStatus` | `String` |  |
| `BBox_X` | `Integer` |  |
| `BBox_Y` | `Integer` |  |
| `BBox_W` | `Integer` |  |
| `BBox_H` | `Integer` |  |
| `ConfidenceScore` | `Double` |  |

### Embedded object: InspectionSnapshot

Snapshot đầu vào được chụp trước khi enqueue kiểm tra. Giữ dữ liệu cửa hàng, planogram, layout, các block sản phẩm, đối thủ và KPI tại thời điểm tạo phiên; kết quả lịch sử không phụ thuộc việc danh mục bị sửa sau đó.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/InspectionSnapshot.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `snapshotVersion` | `String` |  |
| `capturedAt` | `Instant` |  |
| `storeId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `storeCode` | `String` |  |
| `storeName` | `String` |  |
| `planogramId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `planogramCode` | `String` |  |
| `planogramName` | `String` |  |
| `planogramDescription` | `String` |  |
| `zoneCode` | `String` |  |
| `zoneName` | `String` |  |
| `validFrom` | `LocalDate` |  |
| `validTo` | `LocalDate` |  |
| `planogramStatus` | `String` |  |
| `layout` | `LayoutSnapshot` | Object `LayoutSnapshot`; xem định nghĩa embedded bên dưới. |
| `products` | `List<ProductBlockSnapshot>` | Danh sách `ProductBlockSnapshot`; xem định nghĩa embedded bên dưới. |
| `competitorProductIds` | `List<String>` | Danh sách giá trị `String`. |
| `kpiRules` | `Map<String, Object>` | Map khóa động; source không khai báo tập field con cố định. |
| `targetMetrics` | `Map<String, Object>` | Map khóa động; source không khai báo tập field con cố định. |

### Embedded object: LayoutSnapshot

Bản sao số hàng và số cột trong snapshot đầu vào, khác kiểu PlanogramLayout dù có cùng tên trường.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/InspectionSnapshot.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `rows` | `Integer` |  |
| `columns` | `Integer` |  |

### Embedded object: ProductBlockSnapshot

Bản sao một block planogram, gồm ID block, ID/mã/tên SKU, số lượng và vị trí kỳ vọng.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/InspectionSnapshot.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `planogramProductId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `productId` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `skuCode` | `String` |  |
| `productName` | `String` |  |
| `expectedQuantity` | `Integer` |  |
| `expectedRow` | `Integer` |  |
| `expectedOrder` | `Integer` |  |
| `expectedPosition` | `String` |  |

### Embedded object: MediaAsset

Các URL ảnh gốc/ảnh kết quả cùng kích thước tệp, kích thước ảnh và cảnh báo chất lượng.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/MediaAsset.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `OriginalImageUrl` | `String` |  |
| `ResultImageUrl` | `String` |  |
| `FileSize` | `Long` |  |
| `ImageWidth` | `Integer` |  |
| `ImageHeight` | `Integer` |  |
| `QualityWarnings` | `List<String>` | Danh sách giá trị `String`. |

### Embedded object: MetricLog

Một chỉ số theo thương hiệu/danh mục: giá trị thực tế, kỳ vọng và chênh lệch.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/MetricLog.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `MetricType` | `String` |  |
| `Brand` | `String` |  |
| `Category` | `String` |  |
| `ActualValue` | `Double` |  |
| `ExpectedValue` | `Double` |  |
| `GapValue` | `Double` |  |

### Embedded object: SessionContext

Ngữ cảnh của phiên phân tích: tổ chức, người thực hiện, cửa hàng và planogram. AnalysisSession.getOrgId() đọc từ Context.OrgID; không có một field OrgID cấp gốc độc lập.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/SessionContext.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `OrgID` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `UserID` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `StoreID` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |
| `PlanogramID` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |

### Embedded object: SessionKpiResult

Kết quả một loại KPI, gồm điểm, số vi phạm và danh sách chi tiết vi phạm.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/SessionKpiResult.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `KpiType` | `String` |  |
| `Score` | `Double` |  |
| `ViolationCount` | `Integer` |  |
| `ViolationDetail` | `List<ViolationDetail>` | Danh sách `ViolationDetail`; xem định nghĩa embedded bên dưới. |

### Embedded object: ViolationDetail

Một vi phạm: loại, mô tả và ObjectID gây ra vi phạm trong cùng kết quả phân tích.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/ViolationDetail.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `IssueType` | `String` |  |
| `IssueDescription` | `String` |  |
| `CausedBy_ObjectID` | `String` | Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic. |

### Embedded object: PlanogramLayout

Thuộc tính phức hợp Layout trong PLANOGRAM_CONFIG, gồm số hàng và số cột.

Source: `backend/planogram-backend/src/main/java/com/planogram/planogrambackend/planogram/document/PlanogramLayout.java`.

| Field lưu trữ | Kiểu model | Ghi chú |
| --- | --- | --- |
| `rows` | `Integer` |  |
| `columns` | `Integer` |  |

## 7. Liên kết ID logic và snapshot

Các liên kết dưới đây không có FK cưỡng chế xuyên database. Việc một field chứa ID không chứng minh tính tồn tại, duy nhất hoặc participation bắt buộc. ID trong snapshot là giá trị lịch sử; không tự cập nhật khi bản ghi gốc đổi.

| Nơi giữ ID | Đối tượng được tham chiếu |
| --- | --- |
| `PlanogramConfig.OrgID` | `organization.OrgID` |
| `PlanogramConfig.PlanogramID` | `planogram.PlanogramID` |
| `PlanogramConfig.CompetitorProducts[]` | `product.ProductID` |
| `SessionContext.OrgID` | `organization.OrgID` |
| `SessionContext.UserID` | `user.UserID` |
| `SessionContext.StoreID` | `store.StoreID` |
| `SessionContext.PlanogramID` | `planogram.PlanogramID` |
| `UserAnnotation.SessionID` | `AnalysisSession.SessionID` |
| `UserAnnotation.OrgID` | `organization.OrgID` |
| `UserAnnotation.AnnotatedBy` | `user.UserID` |
| `UserAnnotation.ReviewedBy` | `user.UserID` |
| `UserAnnotation.UserSuggested_ProductID` | `product.ProductID` |
| `SystemAuditLog.PerformedBy` | `user.UserID` |
| `DetectedObject.ProductID` | `product.ProductID` |
| `ViolationDetail.CausedBy_ObjectID` | `DetectedObject.ObjectID` |
| `InspectionSnapshot.storeId` | `store.StoreID` |
| `InspectionSnapshot.planogramId` | `planogram.PlanogramID` |
| `InspectionSnapshot.competitorProductIds[]` | `product.ProductID` |
| `ProductBlockSnapshot.planogramProductId` | `planogram_product.PlanogramProductID` |
| `ProductBlockSnapshot.productId` | `product.ProductID` |
| `ProductResult.productId` | `product.ProductID` |
| `ExpectedBlockResult.planogramProductId` | `planogram_product.PlanogramProductID` |
| `ExpectedBlockResult.productId` | `product.ProductID` |
| `ExpectedBlockResult.matchedObservedBlockId` | `ObservedBlockResult.observedBlockId` |
| `ObservedBlockResult.productId` | `product.ProductID` |
| `ObservedBlockResult.objectIds[]` | `DetectedObject.ObjectID` |
| `ObservedBlockResult.matchedExpectedBlockId` | `ExpectedBlockResult.expectedBlockId` |
| `MatchedBlockResult.expectedBlockId` | `ExpectedBlockResult.expectedBlockId` |
| `MatchedBlockResult.observedBlockId` | `ObservedBlockResult.observedBlockId` |
| `MatchedBlockResult.productId` | `product.ProductID` |

## 8. Kế thừa và các điểm cần phân biệt

- ISA USER là mô hình khái niệm total/disjoint suy từ Role NOT NULL: SYSTEM_ADMIN, ADMIN, SALES_MANAGER, FIELD_AGENT. Chỉ có một bảng user; các subtype không phải bốn bảng mới.
- BaseEntity và OrganizationOwnedEntity là mapped superclass, không phải bảng. UserStoreId là EmbeddedId được trải ra UserID và StoreID.
- Unique constraint ở SQL được nêu rõ trong từng bảng. PlanogramConfig chưa có unique index MongoDB dù service tra theo PlanogramID/OrgID.
- Nhận diện đối thủ/custom KPI có thể được lưu dưới dạng cấu hình hoặc snapshot; có field lưu không chứng minh toàn bộ quy tắc đã được thuật toán thực thi.
- Không có bảng subcategory, competitor_product, organization_store, organization_usage trong schema hiện hành. Các tên này xuất hiện trong dump legacy không được thêm lại vào final.

## 9. Kiểm tra bản final

Generator đối chiếu JPA và schema, khai báo Java, từng thuộc tính trên XML, toàn bộ 35 FK, bội số 1/N, một/hai đường participation, gạch chân PK, vị trí shape và đúng một điểm thuộc tính trên mỗi cạnh entity. Kiểm tra cả 12 trang để không có đoạn dây bị một entity, oval thuộc tính hoặc diamond khác che. [Bảng kiểm kê chi tiết](retailvision-eerd-coverage.md) và [inventory JSON](retailvision-eerd-inventory.json) được tạo cùng bản draw.io.

Tái tạo: chạy `python3 scripts/diagrams/build_eerd.py`, `python3 scripts/diagrams/export_eerd_preview.py` và `python3 scripts/diagrams/describe_database.py` từ thư mục project.
