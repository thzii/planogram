# Train YOLO11m trên SKU-110K

Mã train nằm cùng AI worker tại `backend/ai-worker/training`. Đây là môi trường
riêng cho Linux + NVIDIA CUDA; không cần Kafka, frontend hoặc backend để train.
Model đang dùng và báo cáo đã tải về nằm tại `../models/`.

## Chuẩn bị trên máy GPU

Từ gốc repo:

```bash
cd backend/ai-worker/training
python3 -m venv --system-site-packages .venv
source .venv/bin/activate
python -m pip install -r requirements.txt
python -m pip check
python -c 'import torch; print(torch.__version__, torch.version.cuda, torch.cuda.is_available())'
```

Dùng Python 3.12 và PyTorch CUDA tương thích. Xác nhận CUDA hoạt động trước khi
train. Khuyến nghị một RTX 4090 24 GB, RAM ít nhất 32 GB và ổ trống ít nhất 150 GB.
Đặt repo/dataset trên volume bền vững của máy thuê.

## Chạy từng bước

Chạy trong thư mục `training/`, với venv đã kích hoạt:

```bash
python train.py prepare
python train.py smoke
python train.py train
python train.py test
```

`prepare` tải SKU-110K và dùng recipe chuyển nhãn của Ultralytics đã ghim phiên
bản. Dataset giữ nguyên ba tập train/validation/test, một lớp `object`.
Nếu có dataset tải dở, script dừng để người dùng kiểm tra; không tự xóa dữ liệu.

`smoke` dùng 2% train, một epoch và validation đầy đủ. Kiểm tra ảnh batch trước
full train. Mặc định train: YOLO11m pretrained COCO, imgsz960, batch4, seed42,
max_det1000, tối đa100 epoch, patience20, checkpoint định kỳ10 epoch. Nếu OOM,
dùng tên run mới và batch nhỏ hơn cho cả smoke và train:

```bash
python train.py smoke --name sku110k_yolo11m_b2 --batch 2
python train.py train --name sku110k_yolo11m_b2 --batch 2
```

Không ghi đè run đang có. Không đổi package hoặc di chuyển mount trong lúc train.
Xem `python train.py --help` cho các tham số. Đánh giá dùng conf0.001 và IoU0.7
để tính đường cong benchmark; worker dùng conf0.5 và cần kiểm tra ảnh kệ thực tế.
Không dùng điểm test để chọn epoch hoặc hiệu chỉnh tham số.

## Chạy pipeline trong tmux

```bash
tmux new -s shelf-train
bash run_gpu.sh
```

Pipeline chạy prepare → smoke → train → test và dừng khi có bước lỗi.
Xem `artifacts/pipeline-status.txt` và `artifacts/pipeline-v1.log`.
Chỉ chạy pipeline mới một lần; nếu bị gián đoạn, kiểm tra trạng thái và resume.
`Ctrl+B`, rồi `D` để rời tmux mà không dừng job.

## Outputs và resume

Tất cả đường dẫn dưới đây tương đối với thư mục `training/`:

- `datasets/SKU-110K/`: dữ liệu, ảnh và nhãn.
- `runs/sku110k_yolo11m_v1/weights/best.pt`: model được chọn bằng validation.
- `runs/sku110k_yolo11m_v1/weights/last.pt`: checkpoint để tiếp tục train.
- `runs/sku110k_yolo11m_v1/`: args.yaml, results.csv, biểu đồ và ảnh batch.
- `artifacts/sku110k_yolo11m_v1/`: lệnh chạy, Git SHA, môi trường và hash YAML.
- `artifacts/evaluation/`: báo cáo validation/test.

```bash
python train.py resume --checkpoint runs/sku110k_yolo11m_v1/weights/last.pt
python train.py val
python train.py test
```

Nếu tên run, batch hoặc imgsz khác mặc định, truyền lại các tham số tương ứng
khi đánh giá. Resume phục hồi cấu hình/optimizer từ checkpoint, không nhận các
tham số mới để thay cấu hình job cũ.

## Đưa checkpoint vào worker

Giữ weights và bằng chứng trước khi dừng/xóa máy thuê. Tải `best.pt`, args.yaml,
results.csv, results.png và báo cáo đánh giá về Mac; log/environment cũng hữu ích.
Kiểm tra SHA-256 bản trên GPU và bản tải về.

Từ thư mục `training/`, khi chuẩn bị một phiên bản mới:

```bash
cp runs/sku110k_yolo11m_v1/weights/best.pt ../models/sku110k_yolo11m_v1.pt
```

Chỉ thay checkpoint khi đã xem kết quả. Cập nhật báo cáo và SHA-256 tại
`../models/sku110k_yolo11m_v1/manifest.json`, đồng bộ `DETECTOR_MODEL_PATH`,
`DETECTOR_MODEL_VERSION`, `DETECTOR_IMAGE_SIZE` và `DETECTOR_MAX_DETECTIONS`
trong cấu hình worker, rồi khởi động lại worker. Với một phiên bản khác, dùng
tên mới để giữ rõ nguồn gốc weights và kết quả.

Bộ báo cáo hiện tại giữ nguyên log và args.yaml gốc của lần train ngày 26/11/2026.
Những đường dẫn `/workspace/planogram/detector/...` trong bằng chứng đó là vị trí
trên máy GPU lúc train, trước khi gom source; không phải đường dẫn runtime mới.
Dữ liệu, weights khởi tạo, runs và artifacts phát sinh trong training bị Git bỏ qua.
SKU-110K có điều kiện sử dụng học thuật/phi thương mại; xem nguồn dataset.

## Nguồn

- https://docs.ultralytics.com/models/yolo11/
- https://docs.ultralytics.com/datasets/detect/sku-110k/
- https://github.com/eg4000/SKU110K_CVPR19
