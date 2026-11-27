# Source review — 2026-11-27

Cleanup, tích hợp RPC/audit và refactor đã hoàn tất. Các chỉnh sửa có sẵn được giữ.

| Kiểm tra | Kết quả |
| --- | --- |
| Frontend build, lint, format | Đạt |
| Playwright desktop/mobile | 124 đạt |
| Safari/WebKit: căn ảnh reveal, hover/zoom/resize | 1 đạt |
| Backend Maven | 362 đạt, 7 integration test bỏ qua, 0 lỗi |
| AI worker unit/contract | 97 đạt |
| Local setup generator | 3 đạt |
| Ruff lint và format toàn worker | Đạt |
| API local: products, planogram, kết quả cũ | HTTP 200 |
| API competitor đã ngừng dùng | HTTP 410 |

Các test UI được cập nhật theo tiêu đề ngắn đã dùng trong app và trang chủ
hiện tại; giữ kiểm tra form, accessibility, responsive và pointer reveal.
Kiểm tra local chỉ đọc dữ liệu sau đăng nhập, không tạo lượt analyze mới.
Không chạy migration, đổi model hoặc tính lại điểm của kết quả cũ.

- [Kiến trúc](ARCHITECTURE.md)
- [Inventory](CLEANUP_INVENTORY.md)
- [Cách chạy kiểm tra](TESTING.md)
- [Review trước](archive/FINAL_REVIEW_20261111.md)

Log và bản phục hồi local nằm ở `/tmp/planogram-cleanup-20261127/`.
Thư mục tạm này không phải backup lâu dài. Các kết quả trên xác nhận refactor;
không thay thế đánh giá độ chính xác nhận diện trên ảnh kệ thực tế.

Đã khôi phục bố cục Home, bỏ Research khỏi menu/footer, căn hai lớp ảnh reveal
trong cùng khung và giữ thứ tự import CSS gốc. Model RPC 328 MiB được phân phối
riêng theo README; secret và dữ liệu local được ignore khi commit.
