# RetailVision — EER/Chen đầy đủ theo source

- [File final chỉnh sửa bằng draw.io](retailvision-eerd-final.drawio) — cùng nội dung với [file đang mở trong IDE](retailvision-eerd.drawio).
- [Mô tả đầy đủ database, khóa và phân loại thực thể](DATABASE_DESCRIPTION.md).
- [Xem toàn bộ 12 trang bằng trình duyệt](retailvision-eerd-preview.html), có chọn trang, phóng to, thu nhỏ và cuộn.
- [SVG toàn bộ SQL](retailvision-eerd-preview.svg).
- [Bảng kiểm kê và kết quả đối chiếu](retailvision-eerd-coverage.md).
- [Inventory JSON](retailvision-eerd-inventory.json), gồm toàn bộ trường, kiểu, source, khóa, constraints, index và vị trí trong sơ đồ.

Đã kiểm kê **14 bảng SQL / 152 thuộc tính / 35 FK; 4 collection MongoDB / 50 trường; 18 kiểu object nhúng / 151 trường**. Mỗi cột/trường có một oval riêng. Không lược bỏ PasswordHash, GPS, audit fields, timestamps, FK, dữ liệu embedding hoặc trường kết quả AI. Các tên được giữ nguyên theo tên cột SQL hoặc tên lưu MongoDB (`@Field` / tên Java).

## Các trang

| Trang | Nội dung |
| --- | --- |
| 01 | Poster EER hoàn chỉnh: 14 entity SQL với đủ 152 thuộc tính; tên quan hệ nghiệp vụ, nhãn 1/N, đường đơn/đôi, PK gạch chân và cây ISA. |
| 02 | 14 quan hệ FK nghiệp vụ, từng quan hệ có diamond và tên constraint, bội số, ON UPDATE / ON DELETE. |
| 03 | 21 quan hệ FK audit, người phân công, người duyệt, cả các FK tự tham chiếu của user. |
| 04 | Cả 4 collection MongoDB, đủ 50 trường, không gộp các trường bbox hoặc zone. |
| 05 | Đủ mọi thuộc tính của 12 kiểu embedded: layout, context, media, snapshot, detected object, KPI, metric, brand và các kiểu con. |
| 06 | Đủ mọi thuộc tính của ComplianceResult và 5 kiểu con, kể cả ProductResult, block và bounding box. |
| 07 | Các tham chiếu ID MongoDB–SQL, giữa document và trong snapshot phân tích. |
| 08 | Tất cả 18 liên kết sở hữu object/list nhúng, nối từ đúng field đến đúng kiểu embedded. |
| 09 | ISA của UserRole với toàn bộ thuộc tính user, total/disjoint theo Role ENUM. |
| 10 | Sơ đồ tổ chức và quyền cửa hàng, đủ thuộc tính, quan hệ 1/N và đường đơn/đôi, dành cho báo cáo. |
| 11 | Sơ đồ danh mục sản phẩm, ảnh tham chiếu và embedding, đủ thuộc tính, cùng ký pháp EER. |
| 12 | Sơ đồ planogram và block sản phẩm, đủ thuộc tính, cùng ký pháp EER. |

Các rectangle ghi `[reference]` ở trang quan hệ là cùng thực thể đã có định nghĩa đầy đủ. Bấm vào chúng để tới trang định nghĩa. Trang 01 và 04–06 là nơi đối chiếu toàn bộ thuộc tính; reference không thay thế hay cắt bớt các định nghĩa đó.

## Ký pháp

- Hình chữ nhật: entity/bảng SQL hoặc Mongo collection.
- Oval: thuộc tính; oval ở giữa một cụm embedded biểu diễn object phức hợp, không phải collection độc lập.
- Oval kép: thuộc tính danh sách. Field có kiểu object/list bấm được để mở định nghĩa đầy đủ; trang 08 thể hiện rõ cây sở hữu.
- Khóa định danh độc lập gạch chân liền; khóa bộ phận gạch chân đứt. `user_store` giữ cả hai cột PK `UserID` và `StoreID`. `_id` là khóa document MongoDB. `ProductID` và `PlanogramID` vẫn hiện như ID kỹ thuật của SQL, nhưng không gạch chân trong mô hình khái niệm phụ thuộc khóa nghiệp vụ.
- Poster và ba sơ đồ báo cáo bố trí theo từng nhánh nghiệp vụ, không căn mọi entity thành một lưới. Đường quan hệ đi ngang–dọc, gấp khúc vuông để né entity, oval thuộc tính và các diamond khác. Giữ nguyên cỡ chữ, ký pháp và toàn bộ dữ liệu. Diện tích poster giảm từ 6000 × 5250 xuống 5800 × 4100 (khoảng 24,5%); các hình báo cáo cũng được thu gọn.
- Mọi thuộc tính cùng một phía nối vào **đúng một điểm giữa cạnh entity**; mỗi thuộc tính vẫn có một oval và một nhánh thẳng riêng. Không dùng đường cong. Bố cục và điểm nối không mang thêm ý nghĩa quan hệ hoặc bội số. Preview SVG/HTML hiển thị cùng cách nối như bản draw.io.
- Mô hình khái niệm chọn PRODUCT yếu theo ORGANIZATION với khóa bộ phận `SKU_Code`, và PLANOGRAM yếu theo STORE với khóa bộ phận `Code`. Hai định danh `(OrgID, SKU_Code)` và `(StoreID, Code)` đã có unique constraint và các cột NOT NULL. Entity dùng chữ nhật đôi, quan hệ định danh dùng hình thoi đôi và phía yếu tham gia toàn phần. Đây là lựa chọn định danh khái niệm; không đổi PK SQL hoặc database. `user_store` vẫn là thực thể kết hợp có khóa ghép. Xem mục 2 của [mô tả database](DATABASE_DESCRIPTION.md).
- Hình thoi: quan hệ. Trang FK dùng tên cột để phân biệt chính xác nhiều quan hệ đến cùng bảng.
- `1` và `N` đặt sát hình thoi quan hệ, trên đúng nhánh nối về entity tương ứng, biểu diễn bội số tối đa theo ký pháp Chen. Không dùng nhãn `0..N` thay cho participation.
- Một đường nối entity–diamond: **tham gia bộ phận** (có thể không có quan hệ). Hai đường song song: **tham gia toàn phần** (bắt buộc có quan hệ). Phía con dùng hai đường khi FK `NOT NULL`, một đường khi FK nullable. Phía cha dùng một đường vì FK không buộc cha có con.
- Ví dụ ORGANIZATION — Owns — STORE: `1` ở ORGANIZATION, `N` ở STORE; đường đơn phía ORGANIZATION, đường đôi phía STORE. USER — Has member — ORGANIZATION có phía USER tham gia bộ phận vì OrgID cho phép NULL.
- Đường nét đứt ở trang 07 là tham chiếu ID logic, không phải FK cưỡng chế hoặc cam kết tồn tại/unique. Snapshot giữ dữ liệu lịch sử.
- Poster và sơ đồ báo cáo hiện tên thuộc tính để đúng ký pháp EER; không gắn bảng datatype vào hình. Tooltip và inventory JSON giữ đầy đủ type, NULL/NOT NULL, ENUM, unique constraint, index và mặc định.
- Cây chuyên biệt hóa dùng vòng tròn `d` (disjoint) và đường đôi từ USER (total). Bốn subtype kế thừa UserID cùng các thuộc tính USER.

Ba hình vector riêng để chèn vào báo cáo: [tổ chức & cửa hàng](retailvision-eerd-access.svg), [sản phẩm & media](retailvision-eerd-catalog.svg), [planogram](retailvision-eerd-planogram.svg). Các hình này giữ đủ thuộc tính của từng entity, không phải bản tóm tắt.

## Nguồn và kiểm tra

Nguồn chính: [schema.sql](../../backend/planogram-backend/database/schema.sql), toàn bộ JPA entity, mapped superclass, EmbeddedId, Mongo document và tất cả nested class của backend. Kiểm tra độc lập rằng danh sách cột của từng JPA entity khớp SQL, từng khai báo field Java được đọc đủ, từng thuộc tính nguồn có oval tương ứng trong XML, đủ 35 FK diamond, không có shape chồng lên nhau hoặc vượt trang. Kiểm tra riêng mỗi quan hệ có nhãn 1/N, đúng một/hai connector theo nullability và khóa chính được gạch chân. Kiểm tra hình học trên cả 12 trang bảo đảm mỗi phía thuộc tính chỉ dùng một điểm nối và không đoạn dây nào chạy dưới một entity, thuộc tính hoặc diamond không phải đầu nối của nó.

Schema local chỉ khác tên database. Các bảng `subcategory`, `competitor_product`, `organization_store`, `organization_usage` thuộc bản legacy đã được thay thế, như mô tả trong [database README](../../backend/planogram-backend/database/README.md) và `SchemaContractTest`; không trộn schema cũ vào mô hình hiện hành. Đây là đối chiếu source, chưa truy vấn database đang chạy.

`Map<String, Object>` có khóa động; source không định nghĩa tập khóa cố định cho mọi giá trị. Không tự thêm field con cho map. Metadata tự động của Mongo framework như `_class` không phải field nghiệp vụ được khai báo trong các document.

ISA là mô hình khái niệm suy từ discriminator `User.Role`; bốn vai trò vẫn nằm chung bảng user, không có bảng con hay Java subclass. Planogram–config chưa có unique index MongoDB; `ANALYSIS_SESSION.SessionID` không liên quan đến session đăng nhập.

Tái tạo và kiểm tra từ thư mục project:

```sh
python3 scripts/diagrams/build_eerd.py
python3 scripts/diagrams/export_eerd_preview.py
python3 scripts/diagrams/describe_database.py
```

[Bản ERD vật lý cũ](retailvision-physical-erd.drawio) được giữ để tham khảo. File `retailvision-eerd.drawio` và các preview hiện là bản Chen đầy đủ ở trên.
