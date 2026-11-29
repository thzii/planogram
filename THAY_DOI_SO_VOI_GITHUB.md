# Bàn giao thay đổi: kiểm tra tầng kệ và demo M&S

Ngày cập nhật: **29/11/2026**.

Mốc so sánh là `origin/main` tại commit
[`ae5e40b67b6fe82b4e0093b5c94428eb4b6c9bdd`](https://github.com/thzii/planogram/commit/ae5e40b67b6fe82b4e0093b5c94428eb4b6c9bdd)
(`Remove unused Research page and related UI assets`). Tài liệu mô tả phần bổ sung sau mốc này.

## 1. Thay đổi trong luồng Analyze

Trước đây, màn hình Analyze chỉ hiển thị ảnh xem trước. Worker tự gom sản phẩm thành các hàng dựa trên bounding box, nên có thể nhầm hàng sản phẩm xếp chồng với tầng kệ hoặc làm lệch số thứ tự khi một tầng không có hàng.

Hiện tại, sau khi chọn ảnh, người dùng được kiểm tra tầng kệ trước khi phân tích:

- Tự đề xuất các đường chia bằng OpenCV.js chạy trong Web Worker.
- Hiển thị vùng kệ, đường chia và số thứ tự tầng trên ảnh.
- Kéo riêng đầu trái/phải của đường chia để chỉnh theo thanh kệ nghiêng.
- Thêm, xóa đường chia, chỉnh vùng ảnh và chạy phát hiện lại.
- Hiển thị số tầng theo vùng ảnh đã chọn, không ép kết quả phát hiện thành số tầng trong planogram. Theo yêu cầu giao diện, không hiện dòng “Planogram has … shelves” trong phần kiểm tra tầng kệ.
- Nút **Confirm and analyze** gửi hình học tầng kệ đã xác nhận cùng yêu cầu phân tích.
- Đổi ảnh, vùng kệ, đường chia hoặc ngữ cảnh sẽ bỏ xác nhận ảnh cũ để người dùng kiểm tra lại.

Nếu OpenCV không khởi tạo được hoặc không tìm thấy đường đáng tin cậy, người dùng vẫn có thể thêm đường chia thủ công.

Các file chính: [Analyze.tsx](frontend/src/pages/Analyze.tsx) và thư mục [shelves](frontend/src/features/inspections/shelves/).

## 2. Sửa nhận nhầm thanh kệ dày và khác biệt trên Safari

Ảnh demo thực tế có **4 tầng hàng**, nhưng trước đó có thể hiện thành 5–6 tầng. Nguyên nhân là nhiều mép của một thanh kệ hoặc thanh giá bị tính thành các đường chia riêng; một số đường trên bao bì cũng có thể bị nhận nhầm.

Phần đề xuất đường chia đã được điều chỉnh để:

- Kiểm tra mép ảnh thực thay vì chỉ tin độ dài đoạn thẳng Hough.
- Tránh bỏ sót thanh kệ khi trung bình nhiều mép rơi vào phần phẳng ở giữa.
- Gom những mép gần nhau có dải màu trung tính liên tục ở giữa thành một thanh kệ.
- Xét lại việc gom khi có thêm mép dưới của thanh giá, thay vì giữ quyết định từ cặp mép đầu tiên.
- Lọc thêm đường đơn nằm trên phần bao bì có màu, đặc biệt khi thu hẹp vùng ảnh.

Đã tái hiện lỗi trên **Safari/WebKit**, dù Chromium cho kết quả khác trên cùng ảnh. Kiểm thử hiện bao phủ cả Chromium desktop/mobile và WebKit. Ảnh demo đầy đủ và vùng cắt ngang được kiểm tra ra **4 tầng, 3 đường chia**.

Đây vẫn là bước đề xuất bằng xử lý ảnh; người dùng cần kiểm tra đường chia trước khi xác nhận, nhất là ảnh bị che, nghiêng nhiều hoặc có thanh kệ khó phân biệt.

## 3. Backend và AI worker dùng tầng kệ đã xác nhận

Yêu cầu Analyze có thêm trường tùy chọn `shelfGeometry`, phiên bản `confirmed-shelves-v1`, gồm kích thước ảnh, vùng kệ, hai đầu của từng đường chia và trạng thái xác nhận.

Backend kiểm tra giới hạn ảnh, vùng tọa độ và các đường chia không giao nhau, sau đó lưu bản sao vào inspection snapshot. Worker kiểm tra lại kích thước với ảnh thực, chỉ chạy nhận diện trong vùng đã chọn và chuyển bounding box về tọa độ ảnh gốc để hiển thị kết quả.

Khi có hình học đã xác nhận, sản phẩm được gán vào vùng giữa hai đường chia bằng độ giao của bounding box với vùng đó. Cách này giữ được tầng trống và gom sản phẩm xếp chồng trong cùng một tầng. Trường hợp nằm giữa các tầng hoặc bằng chứng không rõ vẫn không được tự coi là đúng.

Phiên cũ không có `shelfGeometry` tiếp tục dùng cách suy luận hàng cũ. Không cần migration SQL cho thay đổi này.

Các file chính:

- [ShelfGeometry.java](backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/document/embedded/ShelfGeometry.java).
- [InspectionCreator.java](backend/planogram-backend/src/main/java/com/planogram/planogrambackend/inspection/service/InspectionCreator.java).
- [inspection.py](backend/ai-worker/handlers/inspection.py).
- [shelves.py](backend/ai-worker/core/comparison/shelves.py) và [compliance.py](backend/ai-worker/core/compliance.py).

## 4. Bỏ tùy chọn “kệ trống”, giữ xác nhận ảnh đầy đủ

Màn hình Analyze chỉ còn ô:

> Full shelf shown; all products are clear and unobstructed.

Ô này xác nhận ảnh bao quát kệ và hàng hóa đủ rõ để đánh giá. Ô **The complete shelf is visibly empty** đã được bỏ khỏi giao diện; frontend không còn gửi `emptyShelfConfirmed` trong yêu cầu mới. Backend vẫn đọc được trường này để tương thích với dữ liệu và client cũ.

Một phiên demo đã nhận đủ **24 mặt sản phẩm / 9 nhóm**, nhưng lưu đồng thời `fullShelfConfirmed=true` và `emptyShelfConfirmed=true`. Audit vì vậy trả `REVIEW_REQUIRED`, điểm không có giá trị (`null`), chứ không phải 0% hoặc bị trừ điểm nhận diện.

Thông báo kết quả hiện chỉ rõ xung đột này đối với phiên cũ, thay vì chỉ yêu cầu xác nhận ảnh đầy đủ. Chạy lại phép chấm trên dữ liệu 24 mặt đã lưu, với xác nhận kệ trống được bỏ, cho kết quả **100%, PASS**. Phép kiểm tra này không sửa lịch sử; người dùng cần tạo lượt phân tích mới để lưu kết quả mới.

Các file chính: [InspectionScores.tsx](frontend/src/features/inspections/components/InspectionScores.tsx), [inspections.ts](frontend/src/api/inspections.ts) và bản dịch tiếng Việt.

## 5. Bộ ảnh và bố trí demo

Thư mục [demo-images/ms-cereal-shelf](demo-images/ms-cereal-shelf/) có **37 ảnh PNG**, tổng khoảng 30 MB:

- `01-anh-ke/ms-cereal-shelf.png`: ảnh kệ gốc.
- `02-san-pham/`: 9 thư mục sản phẩm, mỗi sản phẩm 4 ảnh.
- Trong mỗi thư mục: ảnh `01`, `02` lấy từ ảnh kệ; ảnh `03`, `04` là ảnh tham chiếu sản phẩm.

Bố trí kệ mục tiêu, từ trên xuống dưới và trái sang phải:

| Tầng | Nhóm sản phẩm và số mặt trưng bày                                       |
| ---- | ----------------------------------------------------------------------- |
| 1    | M&S Toffee Nut Crunch ×3 → M&S Triple Chocolate Crunch ×3               |
| 2    | M&S High Protein Choco Crunch ×3 → M&S Milk & Choco Hazelnut Pillows ×3 |
| 3    | BEAR Cocoa Alphabites ×2 → M&S Choco Pops ×2 → M&S Rice Pops ×2         |
| 4    | M&S Blueberry Wheats ×3 → M&S Apricot Wheats ×3                         |

Ban đầu đã chuẩn bị 8 sản phẩm và chừa Apricot Wheats cho luồng tạo sản phẩm. Planogram demo được tạo ở trạng thái Draft với 4 tầng, điền 3 tầng trên và chừa tầng 4 để người demo tự thêm. Bảng trên là cấu hình hoàn chỉnh sau bước thêm tầng cuối.

## 6. Dữ liệu local không đi theo Git

Các thao tác sau đã thực hiện trên môi trường local của tổ chức Alpha: xóa 1 planogram và 3 sản phẩm cũ, dọn 17 inspection, tạo brand M&S/BEAR, danh mục Breakfast Cereals, đăng ký 8 sản phẩm với 32 ảnh và chuẩn bị planogram demo. Dữ liệu sản phẩm, planogram và inspection của tổ chức khác được kiểm tra giữ nguyên.

**Push repo không đồng bộ MariaDB, MongoDB, MinIO hoặc embedding đã tạo sang máy khác.** Người nhận cần chạy dịch vụ theo hướng dẫn của project, đăng ký sản phẩm bằng bộ ảnh rồi tạo planogram theo bảng trên. Thay đổi lần này không bổ sung script tự seed/reset database. Bản sao lưu dữ liệu và thông tin đăng nhập local không nằm trong commit.

## 7. Những phần đã có ở bản GitHub dùng làm mốc

Audit `planogram-audit-v4`, policy EXACT/MINIMUM và giới hạn upload **20 MiB** đã tồn tại ở commit so sánh. Lần này bổ sung bằng chứng tầng kệ và sửa luồng giao diện; không đổi công thức tổng thành một cách tính mới, không huấn luyện lại detector/recognizer.

Điểm tổng tiếp tục tính theo số mặt trưng bày đúng vị trí chia cho tổng số mặt yêu cầu. Quyết định PASS/FAIL/REVIEW_REQUIRED còn xét các quy tắc và độ đầy đủ của bằng chứng; nhận diện được sản phẩm không tự đồng nghĩa với đạt planogram.

## 8. Kiểm tra trước khi push

- Frontend: lint, format và production build.
- Kiểm thử trình duyệt: **144 tests đã qua**, gồm luồng Analyze, chấm điểm và chia tầng trên Safari/WebKit.
- AI worker: Ruff lint/format, **102 unit tests** và **3 bài kiểm tra công cụ local-dev** đã qua.
- Backend: Maven báo **371 tests, 0 failures, 0 errors, 7 skipped**; bỏ qua bài khởi động application context theo cấu hình kiểm tra của repo.
- CI đã bổ sung cài WebKit và chạy nhóm kiểm thử tầng kệ trên WebKit.

Hướng dẫn cài trình duyệt để chạy kiểm thử được cập nhật trong [frontend/README.md](frontend/README.md).
