# Train YOLO11m trên SKU-110K

Workflow riêng cho máy Linux + NVIDIA: YOLO11m pretrained COCO, một lớp sản phẩm,
SKU-110K giữ nguyên train/validation/test. Không cần dataset bổ sung cho lần train này.
Không cần chạy frontend, backend, Kafka hoặc cài requirements của AI worker.

## 1. Chuẩn bị trên Mac và push code

Chạy từ gốc repo planogram. Workflow nằm trên branch riêng
`feat/sku110k-detector-training`; không push trực tiếp vào main.
Branch đã được tạo trong workspace hiện tại. Nếu thiết lập từ checkout mới,
tạo bằng `git switch -c feat/sku110k-detector-training` trước.
Chỉ stage các file của workflow này:

```bash
git switch feat/sku110k-detector-training
git add .gitignore detector/requirements.txt detector/train.py detector/run_gpu.sh detector/README.md
git diff --cached --stat
git diff --cached
git commit -m "Add standalone SKU-110K detector training workflow"
git push -u origin feat/sku110k-detector-training
```

Nếu đã có file khác trong staging area, kiểm tra và bỏ chúng khỏi staging trước
khi commit. Không xóa hoặc reset thay đổi của công việc khác.
Dataset, weights, runs và artifacts dưới detector/ bị .gitignore bỏ qua.
Không cần xóa model cũ hoặc sửa worker để train. Chưa thay detector đang chạy.

## 2. Máy thuê

- Một RTX 4090 24GB; Linux và image PyTorch CUDA có sẵn.
- Đề xuất RAM >=32GB, ổ lưu trữ >=150GB.
- Dùng volume tồn tại sau khi dừng instance cho repo, dataset và runs.
- Xác nhận cơ chế tính phí GPU/volume với nhà cung cấp; tmux không bảo vệ khỏi
  việc máy bị thu hồi hoặc xóa volume.

Ví dụ dưới đây giả định /workspace là volume bền vững và user có quyền ghi.
Thay đường dẫn nếu nhà cung cấp dùng mount khác. Không thuê nhiều GPU.

## 3. Clone và môi trường

Mở terminal máy GPU, không chạy trên Mac:

```bash
cd /workspace
git clone --branch feat/sku110k-detector-training --single-branch https://github.com/thzii/planogram.git
cd planogram
git rev-parse HEAD
nvidia-smi
python3 --version
python3 -m venv --system-site-packages detector/.venv
source detector/.venv/bin/activate
python -m pip install -r detector/requirements.txt
python -m pip check
python -c 'import torch; print(torch.__version__, torch.version.cuda, torch.cuda.is_available())'
```

Repo private: dùng SSH key hoặc đăng nhập GitHub trên máy thuê; không đặt token
trong URL hoặc commit token vào repo. Nếu clone đã có, dùng checkout của mình và
kiểm tra git status trước; không cập nhật source khi job đang chạy.

Ưu tiên image Python 3.12/PyTorch CUDA. Nếu CUDA=False hoặc pip check báo lỗi,
sửa môi trường trước, không chạy train bằng CPU. Venv dùng các gói PyTorch CUDA
của image nếu tương thích; pip có thể bổ sung/thay dependencies trong venv.

## 4. Tải và kiểm tra dataset

```bash
python detector/train.py prepare
```

Script lấy cấu hình SKU-110K của phiên bản Ultralytics đã ghim, tải dữ liệu và
chuyển annotation bằng recipe chính thức. Lần đầu cần mạng và dung lượng trống;
download/conversion có thể lâu. Script kiểm tra các đường dẫn ảnh/label ở cả ba
split và in số ảnh thực tế; đây chưa phải kiểm tra chất lượng annotation.
Không cần tự gán nhãn. Không tải Cars hoặc dữ liệu của CRiSH cho bước này.

Nếu có dataset tải dở tại detector/datasets/SKU-110K, script dừng để tránh ghi đè.
Kiểm tra hoặc chuyển thư mục dở sang tên khác rồi mới chạy lại; không tự xóa dữ liệu.
Sau khi chuẩn bị, YAML dùng đường dẫn tuyệt đối trên máy đó; chạy prepare lại nếu
di chuyển repo/mount. Tránh nâng cấp package giữa một run và lúc resume.

## 5. Smoke trước full train

```bash
python detector/train.py smoke
```

CUDA forward/backward được kiểm tra trước khi load model. Smoke dùng 2% train,
một epoch; validation vẫn dùng tập validation đầy đủ. Mở ảnh train_batch*.jpg và
val_batch*_labels.jpg/val_batch*_pred.jpg trong detector/runs/sku110k_yolo11m_v1_smoke
để kiểm tra nhãn và đầu ra. Smoke không phải benchmark cuối.

Nếu CUDA OOM, chạy lại với tên mới và batch nhỏ hơn:

```bash
python detector/train.py smoke --name sku110k_yolo11m_b2 --batch 2
```

## 6. Train trong tmux

Để tự chạy toàn bộ prepare → smoke → train → test (dừng ngay khi một bước lỗi),
trên máy đã cài môi trường và chưa chạy smoke/train trước đó:

```bash
tmux new -s shelf-train
bash detector/run_gpu.sh
```

Xem `detector/artifacts/pipeline-status.txt` và `pipeline-v1.log` để biết bước
hiện tại. Chạy một lần; nếu bị gián đoạn, xem lỗi và dùng resume cho run đang dở.
Các lệnh bên dưới dùng khi muốn chạy từng bước thủ công.

Máy cần có tmux (trên Ubuntu, có thể cài bằng apt nếu được cấp quyền).

```bash
tmux new -s shelf-train
```

Bên trong tmux:

```bash
cd /workspace/planogram
source detector/.venv/bin/activate
mkdir -p detector/artifacts
set -o pipefail
python -u detector/train.py train 2>&1 | tee detector/artifacts/train-v1.log
```

Nếu smoke phải giảm batch, truyền cùng --batch và --name đã chọn vào train.
Mặc định 100 epoch tối đa, early stopping patience20, imgsz960, batch4, seed42,
max_det1000, checkpoint định kỳ10 epoch. Không tự giới hạn số giờ; nếu bị gián
đoạn có thể resume từ last.pt. Đo thời gian vài epoch để ước lượng chi phí còn lại.
Model khởi tạo là yolo11m.pt chính thức, không phải checkpoint cũ của đồ án.

Nhấn Ctrl+B rồi D để rời tmux, không dừng train. Vào lại:

```bash
tmux attach -t shelf-train
```

Xem từ terminal khác:

```bash
tail -n 40 detector/artifacts/train-v1.log
nvidia-smi
```

Outputs chính:

```text
detector/runs/sku110k_yolo11m_v1/
  weights/best.pt      # Chọn theo validation
  weights/last.pt      # Tiếp tục job đang dở
  args.yaml
  results.csv
  results.png
detector/artifacts/sku110k_yolo11m_v1/
  launch.json          # Git SHA, command, tùy chọn và hash dataset YAML
  environment.txt
```

Không dùng điểm test để chọn epoch hoặc tuning. Lưu log và environment cùng weights.

## 7. Resume khi bị gián đoạn

Giữ nguyên repo, environment, dataset và mount paths:

```bash
python -u detector/train.py resume \
  --checkpoint detector/runs/sku110k_yolo11m_v1/weights/last.pt
```

Resume phục hồi config/optimizer từ checkpoint; không nhận --batch/--imgsz như
override cho job cũ. Đổi cấu hình sau OOM bằng một run mới nếu cần, không ghi đè
run đã có. Nếu chưa lưu được last.pt thì phải chạy lại với --name mới.

## 8. Validation và test cuối

```bash
python detector/train.py val
python detector/train.py test
```

Nếu dùng tên run khác, thêm --name tương ứng. Hai lệnh dùng best.pt, imgsz960,
max_det1000, confidence0.001 cho tính đường cong precision/recall/mAP. Output ở
detector/artifacts/evaluation/. Ngưỡng này dùng đánh giá, không phải ngưỡng chạy app.
Nếu dùng cấu hình img/batch khác khi train, truyền lại --imgsz/--batch khi evaluate.

Quan sát cả ảnh dự đoán: bỏ sót sản phẩm, box trùng, box chỉ bao nhãn chai.
Đánh giá SKU-110K không bảo đảm đúng trên mọi ảnh kệ ngoài dataset.

## 9. Lấy kết quả về Mac trước khi kết thúc thuê

Trên GPU, từ gốc repo, đóng gói weights và bằng chứng, không gói dataset:

```bash
tar -czf detector/artifacts/shelf-detector-v1.tar.gz \
  detector/runs/sku110k_yolo11m_v1 \
  detector/artifacts/sku110k_yolo11m_v1 \
  detector/artifacts/evaluation \
  detector/artifacts/train-v1.log
```

Trên Mac, chạy từ repo planogram (thay USER/GPU_HOST/PORT theo SSH nhà cung cấp):

```bash
mkdir -p detector/artifacts
scp -P PORT USER@GPU_HOST:/workspace/planogram/detector/artifacts/shelf-detector-v1.tar.gz detector/artifacts/
tar -xzf detector/artifacts/shelf-detector-v1.tar.gz
```

Có thể dùng nút download file của nhà cung cấp nếu không có SSH trực tiếp.
Kiểm tra file tải về mở được và có best.pt/last.pt trước khi xóa máy/volume.
Train xong, dừng GPU để tránh tiếp tục tính tiền; volume có thể vẫn tính phí riêng.

## 10. Tích hợp sau khi xem kết quả

Chỉ sau khi đánh giá, copy best.pt dưới tên mới vào backend/ai-worker/models/
và cấu hình local DETECTOR_MODEL_PATH, DETECTOR_IMAGE_SIZE=960.
Worker còn cần truyền max_det=1000 vào predict và chọn confidence/IoU bằng
validation. Workflow này chưa sửa worker hoặc bật model mới trên ứng dụng.

## Nguồn

- https://docs.ultralytics.com/models/yolo11/
- https://docs.ultralytics.com/datasets/detect/sku-110k/
- https://github.com/ultralytics/ultralytics/blob/main/ultralytics/cfg/datasets/SKU-110K.yaml
- https://docs.ultralytics.com/modes/train/
- https://docs.ultralytics.com/modes/val/
- https://github.com/eg4000/SKU110K_CVPR19 (SKU-110K dành cho học thuật/phi thương mại)
