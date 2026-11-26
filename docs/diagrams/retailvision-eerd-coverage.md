# EERD — kiểm kê và đối chiếu đầy đủ

Đối chiếu schema.sql với toàn bộ JPA entity (gồm mapped superclass và EmbeddedId), rồi đối chiếu từng oval trong XML với thuộc tính nguồn.

Kết quả: **PASS** — không thiếu bảng, collection, embedded type, thuộc tính hoặc khóa ngoại SQL.

| Chỉ tiêu | Số lượng |
| --- | --- |
| sql_entities | 14 |
| sql_attributes | 152 |
| sql_foreign_keys | 35 |
| mongo_collections | 4 |
| mongo_collection_attributes | 50 |
| embedded_types | 18 |
| embedded_attributes | 151 |
| embedded_ownerships | 18 |
| pages | 12 |

## Vị trí từng định nghĩa đầy đủ

| Entity / object | Thuộc tính | Trang |
| --- | ---: | --- |
| `sql.organization` | 11 | 01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM |
| `sql.store` | 15 | 01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM |
| `sql.user` | 14 | 01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM |
| `sql.user_store` | 7 | 01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM |
| `sql.brand` | 8 | 01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM |
| `sql.category` | 8 | 01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM |
| `sql.product` | 15 | 01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM |
| `sql.product_image` | 12 | 01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM |
| `sql.product_image_embedding` | 12 | 01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM |
| `sql.planogram` | 14 | 01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM |
| `sql.planogram_product` | 11 | 01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM |
| `sql.user_session` | 7 | 01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM |
| `sql.password_reset_token` | 6 | 01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM |
| `sql.organization_registration` | 12 | 01 · RETAILVISION — ENHANCED ENTITY–RELATIONSHIP DIAGRAM |
| `mongo.SystemAuditLog` | 7 | 04 · MONGODB — ALL COLLECTION ATTRIBUTES |
| `mongo.AnalysisSession` | 23 | 04 · MONGODB — ALL COLLECTION ATTRIBUTES |
| `mongo.UserAnnotation` | 13 | 04 · MONGODB — ALL COLLECTION ATTRIBUTES |
| `mongo.PlanogramConfig` | 7 | 04 · MONGODB — ALL COLLECTION ATTRIBUTES |
| `mongo.BrandSummary` | 3 | 05 · MONGODB — COMPLETE EMBEDDED OBJECTS |
| `mongo.CategoryFacing` | 2 | 05 · MONGODB — COMPLETE EMBEDDED OBJECTS |
| `mongo.ComplianceResult` | 31 | 06 · MONGODB — COMPLETE COMPLIANCE RESULT |
| `mongo.ProductResult` | 13 | 06 · MONGODB — COMPLETE COMPLIANCE RESULT |
| `mongo.ExpectedBlockResult` | 12 | 06 · MONGODB — COMPLETE COMPLIANCE RESULT |
| `mongo.ObservedBlockResult` | 11 | 06 · MONGODB — COMPLETE COMPLIANCE RESULT |
| `mongo.BoundingBoxSnapshot` | 4 | 06 · MONGODB — COMPLETE COMPLIANCE RESULT |
| `mongo.MatchedBlockResult` | 9 | 06 · MONGODB — COMPLETE COMPLIANCE RESULT |
| `mongo.DetectedObject` | 12 | 05 · MONGODB — COMPLETE EMBEDDED OBJECTS |
| `mongo.InspectionSnapshot` | 19 | 05 · MONGODB — COMPLETE EMBEDDED OBJECTS |
| `mongo.LayoutSnapshot` | 2 | 05 · MONGODB — COMPLETE EMBEDDED OBJECTS |
| `mongo.ProductBlockSnapshot` | 8 | 05 · MONGODB — COMPLETE EMBEDDED OBJECTS |
| `mongo.MediaAsset` | 6 | 05 · MONGODB — COMPLETE EMBEDDED OBJECTS |
| `mongo.MetricLog` | 6 | 05 · MONGODB — COMPLETE EMBEDDED OBJECTS |
| `mongo.SessionContext` | 4 | 05 · MONGODB — COMPLETE EMBEDDED OBJECTS |
| `mongo.SessionKpiResult` | 4 | 05 · MONGODB — COMPLETE EMBEDDED OBJECTS |
| `mongo.ViolationDetail` | 3 | 05 · MONGODB — COMPLETE EMBEDDED OBJECTS |
| `mongo.PlanogramLayout` | 2 | 05 · MONGODB — COMPLETE EMBEDDED OBJECTS |

## Danh sách đầy đủ thuộc tính

### sql.organization

`OrgID`, `OrgName`, `ContactName`, `ContactEmail`, `ContactPhone`, `SubscriptionPlan`, `Status`, `CreatedAt`, `CreatedBy`, `UpdatedAt`, `UpdatedBy`.

### sql.store

`StoreID`, `OrgID`, `StoreCode`, `StoreName`, `Address`, `Region`, `GPS_Lat`, `GPS_Long`, `OwnerName`, `OwnerPhone`, `IsActive`, `CreatedAt`, `CreatedBy`, `UpdatedAt`, `UpdatedBy`.

### sql.user

`UserID`, `OrgID`, `Role`, `Username`, `PasswordHash`, `FullName`, `Email`, `Phone`, `LastLoginAt`, `IsActive`, `CreatedAt`, `CreatedBy`, `UpdatedAt`, `UpdatedBy`.

### sql.user_store

`UserID`, `StoreID`, `AssignedAt`, `AssignedBy`, `IsActive`, `CreatedAt`, `UpdatedAt`.

### sql.brand

`BrandID`, `BrandName`, `Description`, `IsActive`, `CreatedAt`, `CreatedBy`, `UpdatedAt`, `UpdatedBy`.

### sql.category

`CategoryID`, `CategoryName`, `Description`, `IsActive`, `CreatedAt`, `CreatedBy`, `UpdatedAt`, `UpdatedBy`.

### sql.product

`ProductID`, `OrgID`, `SKU_Code`, `ProductName`, `BrandID`, `CategoryID`, `Barcode`, `Description`, `ThumbnailURL`, `ThumbnailObjectKey`, `IsActive`, `CreatedAt`, `CreatedBy`, `UpdatedAt`, `UpdatedBy`.

### sql.product_image

`ProductImageID`, `ProductID`, `ImageURL`, `ObjectKey`, `OriginalFileName`, `MimeType`, `FileSizeBytes`, `Status`, `CreatedAt`, `CreatedBy`, `UpdatedAt`, `UpdatedBy`.

### sql.product_image_embedding

`EmbeddingID`, `ProductImageID`, `ModelName`, `ModelVersion`, `EmbeddingType`, `VectorDimension`, `EmbeddingData`, `VectorRef`, `PreprocessingVersion`, `Status`, `CreatedAt`, `CreatedBy`.

### sql.planogram

`PlanogramID`, `StoreID`, `Code`, `Name`, `Description`, `ZoneCode`, `ZoneName`, `ValidFrom`, `ValidTo`, `Status`, `CreatedAt`, `CreatedBy`, `UpdatedAt`, `UpdatedBy`.

### sql.planogram_product

`PlanogramProductID`, `PlanogramID`, `ProductID`, `ExpectedQuantity`, `ExpectedRow`, `ExpectedOrder`, `ExpectedPosition`, `CreatedAt`, `CreatedBy`, `UpdatedAt`, `UpdatedBy`.

### sql.user_session

`SessionID`, `UserID`, `RefreshTokenHash`, `ExpiresAt`, `RevokedAt`, `DeviceInfo`, `CreatedAt`.

### sql.password_reset_token

`ResetTokenID`, `UserID`, `TokenHash`, `ExpiresAt`, `UsedAt`, `RequestedAt`.

### sql.organization_registration

`RegistrationID`, `OrgName`, `ContactName`, `ContactEmail`, `ContactPhone`, `RequestedPlan`, `Status`, `ReviewedBy`, `ReviewedAt`, `RejectionReason`, `CreatedAt`, `UpdatedAt`.

### mongo.SystemAuditLog

`_id`, `ActionType`, `PerformedBy`, `TargetEntity`, `PreviousState`, `NewState`, `Timestamp`.

### mongo.AnalysisSession

`_id`, `SessionID`, `Status`, `AiModelVersion`, `TotalComplianceScore`, `recognitionScore`, `complianceResult`, `failureReason`, `ComplianceGrade`, `ProcessingTimeMs`, `CreatedAt`, `CompletedAt`, `Zone_X1`, `Zone_Y1`, `Zone_X2`, `Zone_Y2`, `Context`, `MediaAsset`, `InspectionSnapshot`, `DetectedObject`, `SessionKpiResult`, `MetricLog`, `BrandSummaryReport`.

### mongo.UserAnnotation

`_id`, `SessionID`, `OrgID`, `AnnotatedBy`, `BBox_X`, `BBox_Y`, `BBox_W`, `BBox_H`, `UserSuggested_ProductID`, `Status`, `ReviewedBy`, `CreatedAt`, `UpdatedAt`.

### mongo.PlanogramConfig

`_id`, `OrgID`, `PlanogramID`, `Layout`, `CompetitorProducts`, `KPIRules`, `TargetMetrics`.

### mongo.BrandSummary

`BrandName`, `TotalFacing`, `ByCategory`.

### mongo.CategoryFacing

`CategoryName`, `FacingCount`.

### mongo.ComplianceResult

`modelVersion`, `comparatorVersion`, `scoreScope`, `blockComplianceStatus`, `blockComplianceScore`, `totalExpectedBlocks`, `totalObservedBlocks`, `totalEvaluatableExpectedBlocks`, `correctBlocks`, `missingBlocks`, `misplacedBlocks`, `extraBlocks`, `unknownObjects`, `ambiguousBlocks`, `unevaluableBlocks`, `quantityScore`, `expectedUnits`, `matchedUnits`, `missingUnits`, `extraUnits`, `unknownCount`, `missingProductCount`, `misplacedCount`, `rowInferenceMethod`, `orderInferenceMethod`, `limitations`, `evaluationLimitations`, `products`, `expectedBlocks`, `observedBlocks`, `matchedBlocks`.

### mongo.ProductResult

`productId`, `productName`, `expectedQuantity`, `actualQuantity`, `expectedRow`, `expectedOrder`, `expectedPosition`, `observedRows`, `observedOrders`, `missingQuantity`, `extraQuantity`, `status`, `placementStatus`.

### mongo.ExpectedBlockResult

`expectedBlockId`, `planogramProductId`, `productId`, `productName`, `expectedRow`, `expectedOrder`, `expectedQuantity`, `expectedPosition`, `status`, `matchedObservedBlockId`, `reason`, `evaluable`.

### mongo.ObservedBlockResult

`observedBlockId`, `productId`, `observedRow`, `inferredGroupIndex`, `observedOrder`, `actualQuantity`, `objectIds`, `boundingBoxes`, `status`, `matchedExpectedBlockId`, `reason`.

### mongo.BoundingBoxSnapshot

`x`, `y`, `w`, `h`.

### mongo.MatchedBlockResult

`expectedBlockId`, `observedBlockId`, `productId`, `expectedRow`, `expectedOrder`, `observedRow`, `observedOrder`, `status`, `reason`.

### mongo.DetectedObject

`ObjectID`, `ProductID`, `ObjectType`, `DetectedRowIndex`, `detectedOrderIndex`, `recognitionSimilarity`, `complianceStatus`, `BBox_X`, `BBox_Y`, `BBox_W`, `BBox_H`, `ConfidenceScore`.

### mongo.InspectionSnapshot

`snapshotVersion`, `capturedAt`, `storeId`, `storeCode`, `storeName`, `planogramId`, `planogramCode`, `planogramName`, `planogramDescription`, `zoneCode`, `zoneName`, `validFrom`, `validTo`, `planogramStatus`, `layout`, `products`, `competitorProductIds`, `kpiRules`, `targetMetrics`.

### mongo.LayoutSnapshot

`rows`, `columns`.

### mongo.ProductBlockSnapshot

`planogramProductId`, `productId`, `skuCode`, `productName`, `expectedQuantity`, `expectedRow`, `expectedOrder`, `expectedPosition`.

### mongo.MediaAsset

`OriginalImageUrl`, `ResultImageUrl`, `FileSize`, `ImageWidth`, `ImageHeight`, `QualityWarnings`.

### mongo.MetricLog

`MetricType`, `Brand`, `Category`, `ActualValue`, `ExpectedValue`, `GapValue`.

### mongo.SessionContext

`OrgID`, `UserID`, `StoreID`, `PlanogramID`.

### mongo.SessionKpiResult

`KpiType`, `Score`, `ViolationCount`, `ViolationDetail`.

### mongo.ViolationDetail

`IssueType`, `IssueDescription`, `CausedBy_ObjectID`.

### mongo.PlanogramLayout

`rows`, `columns`.

## Ký pháp Chen — cardinality và participation đã kiểm tra

Bố cục: mỗi phía thuộc tính dùng đúng một điểm nối; các nhánh thuộc tính là đoạn thẳng. Đã kiểm tra toàn bộ 12 trang: không đoạn dây nào chạy dưới một shape không phải đầu nối của nó. Poster và ba hình báo cáo dùng đường quan hệ gấp khúc tránh vật cản.

Nhãn `1` / `N` là bội số tối đa. Đường đơn là tham gia bộ phận; hai đường song song là tham gia toàn phần. Hai đường được tạo thành hai connector thực trong draw.io, không phải crow’s foot.

| FK | Phía cha | Phía con | Đường nối phía cha | Đường nối phía con |
| --- | --- | --- | --- | --- |
| `fk_store_organization` | 1 | N | Đơn | Đôi |
| `fk_user_organization` | 1 | N | Đơn | Đơn |
| `fk_user_store_user` | 1 | N | Đơn | Đôi |
| `fk_user_store_store` | 1 | N | Đơn | Đôi |
| `fk_user_store_assigned_by` | 1 | N | Đơn | Đơn |
| `fk_product_organization` | 1 | N | Đơn | Đôi |
| `fk_product_brand` | 1 | N | Đơn | Đơn |
| `fk_product_category` | 1 | N | Đơn | Đơn |
| `fk_product_image_product` | 1 | N | Đơn | Đôi |
| `fk_embedding_product_image` | 1 | N | Đơn | Đôi |
| `fk_planogram_store` | 1 | N | Đơn | Đôi |
| `fk_planogram_product_planogram` | 1 | N | Đơn | Đôi |
| `fk_planogram_product_product` | 1 | N | Đơn | Đôi |
| `fk_user_session_user` | 1 | N | Đơn | Đôi |
| `fk_password_reset_token_user` | 1 | N | Đơn | Đôi |
| `fk_registration_reviewed_by` | 1 | N | Đơn | Đơn |
| `fk_organization_created_by` | 1 | N | Đơn | Đơn |
| `fk_organization_updated_by` | 1 | N | Đơn | Đơn |
| `fk_store_created_by` | 1 | N | Đơn | Đơn |
| `fk_store_updated_by` | 1 | N | Đơn | Đơn |
| `fk_user_created_by` | 1 | N | Đơn | Đơn |
| `fk_user_updated_by` | 1 | N | Đơn | Đơn |
| `fk_brand_created_by` | 1 | N | Đơn | Đơn |
| `fk_brand_updated_by` | 1 | N | Đơn | Đơn |
| `fk_category_created_by` | 1 | N | Đơn | Đơn |
| `fk_category_updated_by` | 1 | N | Đơn | Đơn |
| `fk_product_created_by` | 1 | N | Đơn | Đơn |
| `fk_product_updated_by` | 1 | N | Đơn | Đơn |
| `fk_product_image_created_by` | 1 | N | Đơn | Đơn |
| `fk_product_image_updated_by` | 1 | N | Đơn | Đơn |
| `fk_embedding_created_by` | 1 | N | Đơn | Đơn |
| `fk_planogram_created_by` | 1 | N | Đơn | Đôi |
| `fk_planogram_updated_by` | 1 | N | Đơn | Đơn |
| `fk_planogram_product_created_by` | 1 | N | Đơn | Đơn |
| `fk_planogram_product_updated_by` | 1 | N | Đơn | Đơn |
## Ràng buộc và giới hạn nguồn

- Cả schema chuẩn và schema.local.sql có cùng định nghĩa bảng; chỉ khác tên database.
- Các bảng trong database/legacy là mô hình cũ, được database/README.md và SchemaContractTest xác nhận đã thay thế; không trộn với database hiện hành.
- Tất cả 35 FK, kể cả audit và tự tham chiếu, được vẽ riêng theo tên cột và ghi đủ ON UPDATE / ON DELETE.
- SQL ENUM có đầy đủ tập giá trị trong tooltip oval và inventory JSON. JSON cũng giữ column definition, mặc định, unique constraint và index.
- Các object lồng nhau không phải collection mới. Mọi field object/list có liên kết đến trang định nghĩa và quan hệ sở hữu tại trang 08.
- Map<String, Object> cho phép khóa động. Source không khai báo schema cố định cho mọi khóa nên không tự tạo thuộc tính con.
- Mongo nullability/cardinality/uniqueness không được tự suy diễn từ tên ID. Snapshot tham chiếu dữ liệu lịch sử; không có FK xuyên database.
- Sơ đồ phản ánh model lưu trữ trong source; chưa truy vấn database đang chạy. Metadata framework MongoDB như _class không phải field khai báo nghiệp vụ.

Tái tạo và kiểm tra: `python3 scripts/diagrams/build_eerd.py`.
