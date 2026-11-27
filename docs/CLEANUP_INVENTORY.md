# Cleanup — 2026-11-27

| Phần | Thay đổi |
| --- | --- |
| DINOv2 recognizer và smoke cũ | Bỏ; runtime dùng model RPC |
| `_smoke_bus.jpg` | Bỏ cùng smoke đã ngừng dùng |
| `subcategory/`, `competitor/` Java | Bỏ model/CRUD giả; gom route HTTP 410 vào compatibility controller |
| Competitor response | Chuyển metadata sang DTO thuộc planogram; JSON giữ nguyên |
| Inspection UI, planogram editor | Tách component và hook theo chức năng |
| Java service lớn | Tách query, command, duplicate, callback, access và snapshot |
| Python comparator | Tách geometry, block matching, quantity; giữ entry point |
| Bản dịch cũ | Bỏ 83 key đã hết caller; giữ template động và thông báo backend |
| `.tmp/` | Chuyển bản local ra thư mục phục hồi ngoài repo |
| Cache và output test/build | Có thể tạo lại; ignore trong Git |

Giữ model đang chạy, ảnh/dataset, migration, schema, seed và regression test.
Các thay đổi có sẵn trong working tree được giữ.

Bản phục hồi local: `/tmp/planogram-cleanup-20261127/`.
Đây là nơi tạm, không thay thế backup lâu dài.

[Inventory trước](archive/CLEANUP_INVENTORY_20261111.md).
