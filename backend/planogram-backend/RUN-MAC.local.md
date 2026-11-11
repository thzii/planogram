# Chạy dự án trên macOS bằng Docker

Hướng dẫn dành cho bản dự án đã được thiết lập trên máy hiện tại. Docker chạy
backend, frontend, AI worker, MariaDB, MongoDB, Kafka và MinIO; không cần cài
Java, Node.js hoặc Python riêng trên máy Mac.

Thiết lập máy mới: xem [hướng dẫn Docker](../../docs/development/macos.md).
Thay `/path/to/planogram` bằng thư mục repo trên máy của bạn.

## Mỗi lần muốn chạy

1. Mở **Docker Desktop**, đợi Docker báo đang chạy.
2. Mở Terminal trong VS Code hoặc ứng dụng Terminal, chạy:

```sh
cd /path/to/planogram/backend/planogram-backend
docker compose -f docker-compose.yml -f docker-compose.local.yml up -d
```

3. Đợi các ứng dụng khởi động rồi mở **http://127.0.0.1:5173/login**.

Lần đầu có thể lâu do tải image, thư viện và model. Lệnh trả về chưa có nghĩa
backend đã sẵn sàng. Xem tiến trình bằng:

```sh
docker compose -f docker-compose.yml -f docker-compose.local.yml logs -f --tail 50 backend frontend worker
```

Backend sẵn sàng khi có `Started PlanogrambackendApplication`. Worker sẵn sàng
khi có `Worker is ready. Waiting for messages...`. Nhấn `Ctrl+C` để thoát xem log;
các dịch vụ vẫn chạy nền.

## Đăng nhập

- Tài khoản: `dev.admin`.
- Mật khẩu: giá trị `DEV_SEED_ADMIN_PASSWORD` trong file `.env` cùng thư mục
  với hướng dẫn này. Không lấy tên biến làm mật khẩu.
- Giữ kín `.env`, không commit hoặc chia sẻ mật khẩu.

## Sửa code xong chạy tiếp như thế nào?

Tất cả lệnh dưới đây chạy trong thư mục `backend/planogram-backend`.
Nếu dự án đang tắt, chạy lệnh `up -d` ở đầu hướng dẫn trước.
Code trên máy được gắn trực tiếp vào container nên sửa code thông thường
không cần build lại image Docker.

### Sửa UI (React, CSS, TypeScript)

Lưu file rồi xem trình duyệt: Vite tự cập nhật giao diện. Nếu chưa thấy thay
đổi thì tải lại trang. Không cần tắt Docker hoặc chạy lại frontend.

Nếu thêm/đổi thư viện frontend, cập nhật cả `package.json` và
`package-lock.json`, rồi chạy:

```sh
docker compose -f docker-compose.yml -f docker-compose.local.yml restart frontend
```

Frontend sẽ chạy lại `npm ci` trước khi mở Vite. Có thể xem log để chờ cài xong.

### Sửa backend (Java, cấu hình trong source, pom.xml)

Lưu file rồi khởi động lại riêng backend để Maven biên dịch và chạy code mới:

```sh
docker compose -f docker-compose.yml -f docker-compose.local.yml restart backend
docker compose -f docker-compose.yml -f docker-compose.local.yml logs -f --tail 50 backend
```

Đợi `Started PlanogrambackendApplication`, rồi thử lại trên giao diện.
Nhấn `Ctrl+C` để thoát xem log; backend vẫn chạy.

### Sửa AI worker (code Python hoặc thay model)

Lưu file rồi chạy lại riêng worker để nạp code/model mới:

```sh
docker compose -f docker-compose.yml -f docker-compose.local.yml restart worker
docker compose -f docker-compose.yml -f docker-compose.local.yml logs -f --tail 50 worker
```

Đợi `Worker is ready. Waiting for messages...`. Nhấn `Ctrl+C` để thoát xem log.
Worker cần thời gian nạp model mỗi lần khởi động lại; nên đợi job đang xử lý
xong trước khi restart.

### Khi nào cần --build?

Khi sửa `backend/ai-worker/requirements.txt` hoặc `Dockerfile.local`, cần dựng
lại image worker để cài thư viện mới:

```sh
docker compose -f docker-compose.yml -f docker-compose.local.yml up -d --build worker
```

Không cần dùng `--build` mỗi lần sửa Java, Python hoặc UI. Nếu chưa có image
worker ở lần thiết lập đầu tiên, có thể dùng `up -d --build` cho toàn bộ dự án.

### Sửa .env hoặc docker-compose*.yml

`restart` không nạp lại biến môi trường của container. Sau khi sửa `.env`
backend, tạo lại backend bằng:

```sh
docker compose -f docker-compose.yml -f docker-compose.local.yml up -d --force-recreate backend
```

Nếu sửa `.env` của AI worker, thay `backend` bằng `worker` trong lệnh trên.
Nếu sửa cấu hình Compose hoặc biến `.env` của các dịch vụ hạ tầng, chạy
`docker compose -f docker-compose.yml -f docker-compose.local.yml up -d`
để Compose áp dụng cấu hình mới cho các dịch vụ liên quan.

Sửa file SQL schema không tự thay đổi database đã có dữ liệu; cần áp dụng
migration phù hợp, không xóa volume để ép khởi tạo lại.

## Tạm dừng hoặc chạy tiếp từng phần

Ví dụ chỉ dừng AI worker, các phần khác vẫn chạy:

```sh
docker compose -f docker-compose.yml -f docker-compose.local.yml stop worker
```

Chạy lại worker:

```sh
docker compose -f docker-compose.yml -f docker-compose.local.yml up -d worker
```

Thay `worker` bằng `backend` hoặc `frontend` để thao tác với phần tương ứng.
Nếu dừng backend, giao diện vẫn mở nhưng các chức năng gọi API sẽ không dùng
được. Nếu dừng worker, các job AI chưa được xử lý cho đến khi worker chạy lại.

## Khi chạy không được

Các lệnh dưới đây đều chạy tại `backend/planogram-backend`.

Kiểm tra trạng thái:

```sh
docker compose -f docker-compose.yml -f docker-compose.local.yml ps -a
```

Xem lỗi gần nhất:

```sh
docker compose -f docker-compose.yml -f docker-compose.local.yml logs --tail 100 backend frontend worker
```

- Báo không kết nối được Docker: mở Docker Desktop và chờ khởi động xong.
- Trang web chưa mở được: xem log `frontend` và đợi Vite sẵn sàng.
- Trang đăng nhập mở được nhưng gọi API lỗi: xem log `backend`.
- Chức năng phân tích ảnh chưa hoạt động: xem log `worker`.
- Báo cổng đang được sử dụng: tắt phiên backend/frontend chạy riêng đang dùng
  cổng 8080/5173 rồi chạy lại lệnh khởi động.

## Tắt sau khi dùng, giữ dữ liệu

```sh
cd /path/to/planogram/backend/planogram-backend
docker compose -f docker-compose.yml -f docker-compose.local.yml stop
```

Lần sau mở Docker Desktop rồi chạy lại lệnh `up -d` ở đầu hướng dẫn.
Đóng Terminal không tắt các dịch vụ vì chúng chạy nền.

**Không chạy `docker compose down -v` hoặc xóa volume trong Docker Desktop**,
vì sẽ mất dữ liệu lưu trong volume.

## Các file cần giữ khi thiết lập lại hoặc chuyển máy

- `backend/planogram-backend/.env`: cấu hình backend và dịch vụ Docker.
- `backend/ai-worker/.env`: cấu hình AI worker.
- `backend/planogram-backend/docker-compose.local.yml`: cấu hình chạy trên Mac.
- `backend/planogram-backend/database/schema.local.sql`: schema khởi tạo MariaDB.
- `backend/ai-worker/Dockerfile.dev`: image worker được quản lý trong Git.
- `backend/ai-worker/models/sku110k-yolo11-n640.pt`: model nhận diện.

Một số file local được Git bỏ qua nên clone repo mới có thể chưa có đủ.
Schema chỉ được import tự động khi volume MariaDB còn trống; lệnh khởi động
không import lại database đã có dữ liệu. Thư viện và model cache được giữ trong
Docker volumes. Dữ liệu database hiện tại cũng nằm trong volume: chỉ chép mã
nguồn sang máy khác sẽ không mang theo dữ liệu đó.
