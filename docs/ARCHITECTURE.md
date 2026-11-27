# Kiến trúc source

## Các thành phần

```text
frontend/src/
  pages/                    Route và ghép màn hình
  features/                 UI, hook, model theo nghiệp vụ
  components/ui/            UI dùng chung, không gọi API nghiệp vụ
  api/                      HTTP client và kiểu dữ liệu
  i18n/                     Ngôn ngữ

backend/planogram-backend/
  src/main/java/.../
    auth/, product/, store/, planogram/, inspection/, dashboard/
    common/                 Security, lỗi, phân trang, compatibility
  database/                 Schema, migration, seed

backend/ai-worker/
  worker.py                 Kafka, callback, commit
  handlers/                 Xử lý job inspection và embedding
  detector/, recognizer/, matcher/
  core/comparison/          Geometry, ghép khối, số lượng
  core/compliance.py        Tổng hợp so sánh
  core/audit.py             Chính sách và kết luận audit
  training/                 Công cụ train detector, tách khỏi runtime
```

## Frontend

- `pages` nối route với feature; API và state bất đồng bộ nằm trong hook.
- Kết quả: `useInspectionResult` tải dữ liệu; `useInspectionPresentation` quản lý
  lựa chọn và dữ liệu hiển thị. Ảnh, điểm, bảng detection và chi tiết là component riêng.
- Sửa kệ: `usePlanogramEditor` quản lý thao tác; thông tin, chính sách, hàng kệ
  và preview có component riêng. `editor/model.ts` chứa chuyển đổi và validation.
- Feature được dùng UI/API chung; phần dùng chung không import ngược feature.

## Java backend

- Service công khai giữ transaction và hợp đồng API.
- `PlanogramServiceImpl` điều phối `PlanogramQueries`, `PlanogramCommands`,
  `PlanogramDuplicator`; `PlanogramResources` kiểm tra tham chiếu và ghi block.
- `InspectionServiceImpl` điều phối `InspectionQueries`, `InspectionCreator`,
  `InspectionResultWriter`; quyền và snapshot thuộc `InspectionAccess`,
  `InspectionSnapshotFactory`.
- Các collaborator trong service package là lớp nội bộ nghiệp vụ, chạy trong
  transaction của service; không gọi vòng giữa các service.
- `RetiredCatalogController` giữ HTTP 410 cho API catalog cũ. Không còn model,
  repository hoặc service giả cho subcategory/competitor. Metadata competitor
  của planogram vẫn được giữ.
- SQL/Mongo, tenant scope, snapshot và thứ tự ghi giữ nguyên.

## AI worker

- `worker.py` chỉ điều phối delivery; commit sau callback được backend chấp nhận.
- `PROCESSING` được gửi trước inference. Callback lỗi không commit job.
- Model RPC dùng contract trong `models/simgcd_rpc/manifest.json`.
- Geometry không dùng vị trí kỳ vọng để ép kết quả. Ghép block, số lượng và audit
  có trách nhiệm riêng; không đổi công thức khi refactor.

## Quy tắc thay đổi

- Giữ DTO/JSON, auth, tenant và callback tương thích trừ khi có migration rõ ràng.
- Model, dữ liệu local và secret không phải file rác. Chỉ version template cấu hình.
- Kiểm tra tại [TESTING.md](TESTING.md); kết quả gần nhất tại [FINAL_REVIEW.md](FINAL_REVIEW.md).
