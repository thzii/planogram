# Mô tả thay đổi: kiểm tra tầng kệ và bộ ảnh demo

Cập nhật ngày **29/11/2026**. Tài liệu mô tả chức năng hiện tại so với bản `main` trước đợt cập nhật, tại commit [`ae5e40b`](https://github.com/thzii/planogram/commit/ae5e40b67b6fe82b4e0093b5c94428eb4b6c9bdd).

## 1. Bổ sung bước kiểm tra tầng kệ trong Analyze

Sau khi tải ảnh, người dùng có thể kiểm tra và chỉnh vùng kệ trước khi gửi phân tích:

- Tự đề xuất đường chia tầng bằng OpenCV.js chạy trong Web Worker.
- Hiển thị vùng ảnh được chọn, các đường chia và số tầng trên ảnh.
- Kéo riêng đầu trái/phải của từng đường chia để chỉnh theo thanh kệ nghiêng.
- Thêm, xóa đường chia; chỉnh vùng kệ; chạy phát hiện lại.
- Chỉnh thủ công khi không tìm thấy đường đáng tin cậy hoặc bộ xử lý ảnh không khởi tạo được.
- Gửi vùng kệ và đường chia đã xác nhận bằng nút **Confirm and analyze**.

Số tầng hiển thị được tính từ vùng ảnh và các đường chia hiện tại. Giao diện không còn dòng cảnh báo **“Planogram has … shelves”**.

Khi thay ảnh, ngữ cảnh, vùng kệ hoặc đường chia, xác nhận ảnh được đặt lại để người dùng kiểm tra lại. Yêu cầu phân tích chỉ được gửi khi hình học vùng kệ hợp lệ.

File chính: [Analyze.tsx](frontend/src/pages/Analyze.tsx), [ShelfReview.tsx](frontend/src/features/inspections/shelves/ShelfReview.tsx), [geometry.ts](frontend/src/features/inspections/shelves/geometry.ts).

## 2. Cách đề xuất đường chia tầng

Bộ xử lý tìm các đoạn thẳng ngang, kiểm tra mức hỗ trợ của mép ảnh và gom các mép gần nhau thuộc cùng một dải thanh kệ. Những đường đơn giáp phần bao bì có màu được lọc thêm để giảm nhận nhầm mép hộp thành tầng kệ.

Phần xử lý hỗ trợ đường chia nghiêng và vùng ảnh được cắt. Kiểm thử trình duyệt bao phủ Chromium desktop/mobile và WebKit cho luồng kiểm tra tầng kệ.

Các đường tự phát hiện là đề xuất để người dùng kiểm tra, có thể cần chỉnh với ảnh bị che, nghiêng nhiều hoặc thanh kệ khó phân biệt.

File chính: [shelfProposal.worker.ts](frontend/src/features/inspections/shelves/shelfProposal.worker.ts). Dependency bổ sung: `@techstark/opencv-js` phiên bản `5.0.0-release.1`.

## 3. Gửi và lưu hình học tầng kệ

API Analyze hỗ trợ trường `shelfGeometry`, phiên bản `confirmed-shelves-v1`, gồm:

| Trường                      | Nội dung                                         |
| --------------------------- | ------------------------------------------------ |
| `imageWidth`, `imageHeight` | Kích thước ảnh dùng để xác định tọa độ           |
| `zone`                      | Vùng kệ với tọa độ chuẩn hóa từ 0 đến 1          |
| `dividers`                  | Độ cao đầu trái và đầu phải của từng đường chia  |
| `confirmed`                 | Trạng thái xác nhận đường chia khi gửi phân tích |

Backend kiểm tra kích thước, vùng tọa độ, số lượng và thứ tự đường chia; từ chối hình học không hợp lệ hoặc đường chia giao nhau. Hình học hợp lệ được sao chép vào inspection snapshot để giữ cấu hình tại thời điểm tạo phiên.

Worker kiểm tra kích thước hình học với ảnh thực, chạy nhận diện trong vùng đã chọn rồi chuyển bounding box về tọa độ ảnh gốc cho phần đối chiếu và hiển thị kết quả.

File chính: [ShelfGeometry.java](backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/ShelfGeometry.java), [InspectionCreator.java](backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/service/InspectionCreator.java), [inspection.py](backend/ai-worker/handlers/inspection.py).

## 4. Đối chiếu sản phẩm theo tầng đã xác nhận

Khi có `shelfGeometry`, worker gán sản phẩm vào vùng giữa các đường chia dựa trên độ giao của bounding box với từng vùng. Cách này hỗ trợ:

- Giữ số thứ tự tầng khi có tầng không có sản phẩm.
- Xếp các sản phẩm chồng theo chiều dọc vào cùng tầng vật lý.
- Đối chiếu vị trí sản phẩm với ranh giới kệ nghiêng.
- Giữ trạng thái chưa đủ bằng chứng khi sản phẩm giao ranh giới hoặc không thể xác định tầng rõ ràng.

Phiên không có `shelfGeometry` tiếp tục dùng cách suy luận hàng từ bounding box. Thay đổi này bổ sung dữ liệu vị trí cho audit hiện có; công thức điểm compliance được giữ nguyên. Không cần migration SQL.

File chính: [shelves.py](backend/ai-worker/core/comparison/shelves.py), [compliance.py](backend/ai-worker/core/compliance.py).

## 5. Đơn giản hóa phần xác nhận ảnh

Analyze giữ một ô xác nhận:

> Full shelf shown; all products are clear and unobstructed.

Ô này dùng để xác nhận ảnh bao quát kệ và sản phẩm đủ rõ để đánh giá. Ô xác nhận **“kệ hoàn toàn trống”** đã được bỏ khỏi giao diện; yêu cầu mới từ frontend không còn gửi `emptyShelfConfirmed`.

Thông báo trong phần tổng điểm cũng được cập nhật để mô tả rõ nguyên nhân chưa chấm được điểm khi dữ liệu xác nhận không phù hợp với kết quả phát hiện.

File chính: [Analyze.tsx](frontend/src/pages/Analyze.tsx), [inspections.ts](frontend/src/api/inspections.ts), [InspectionScores.tsx](frontend/src/features/inspections/components/InspectionScores.tsx). Các nhãn điều khiển và lỗi xác thực mới có bản dịch tiếng Việt.

## 6. Bộ ảnh demo trong repo

Thư mục [demo-images/ms-cereal-shelf](demo-images/ms-cereal-shelf/) chứa **37 ảnh PNG**:

- Một ảnh kệ gốc trong `01-anh-ke/`.
- Chín thư mục sản phẩm trong `02-san-pham/`, mỗi sản phẩm bốn ảnh.
- Ảnh `01`, `02` trong từng thư mục là ảnh cắt từ kệ; ảnh `03`, `04` là ảnh tham chiếu sản phẩm.

Bố trí tham khảo để tạo planogram theo ảnh, từ trên xuống dưới và trái sang phải:

| Tầng | Sản phẩm và số mặt trưng bày                                            |
| ---- | ----------------------------------------------------------------------- |
| 1    | M&S Toffee Nut Crunch ×3 → M&S Triple Chocolate Crunch ×3               |
| 2    | M&S High Protein Choco Crunch ×3 → M&S Milk & Choco Hazelnut Pillows ×3 |
| 3    | BEAR Cocoa Alphabites ×2 → M&S Choco Pops ×2 → M&S Rice Pops ×2         |
| 4    | M&S Blueberry Wheats ×3 → M&S Apricot Wheats ×3                         |

Bộ ảnh được lưu trong Git. Các bản ghi sản phẩm, brand, planogram, inspection, file trên MinIO và embedding trong môi trường local không tự được đồng bộ khi clone hoặc pull repo. Khi chuẩn bị môi trường demo mới, cần đăng ký sản phẩm và tạo planogram bằng dữ liệu tương ứng.

## 7. Kiểm thử và CI

Các kiểm tra đã thực hiện cho mã nguồn tại commit [`7ab537f`](https://github.com/thzii/planogram/commit/7ab537f688c76526c1c4cd5cdcc5b08708b96e25):

| Thành phần         | Kết quả                                                 |
| ------------------ | ------------------------------------------------------- |
| Frontend           | Lint, kiểm tra định dạng và production build thành công |
| Kiểm thử giao diện | 144 tests qua                                           |
| AI worker          | Ruff lint/format và 102 unit tests qua                  |
| Công cụ local-dev  | 3 tests qua                                             |
| Backend            | 371 tests được báo cáo, 0 failures, 0 errors, 7 skipped |

Các trường hợp được bổ sung gồm chỉnh đường chia, vùng cắt, thanh kệ dày, mép bao bì, tầng trống, sản phẩm xếp chồng, ranh giới nghiêng và kiểm tra dữ liệu hình học không hợp lệ.

CI bổ sung cài WebKit và chạy nhóm kiểm thử tầng kệ trên WebKit. Hướng dẫn cài trình duyệt kiểm thử nằm trong [frontend/README.md](frontend/README.md).
