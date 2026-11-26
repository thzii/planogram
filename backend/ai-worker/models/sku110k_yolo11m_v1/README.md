# SKU-110K YOLO11m v1

Checkpoint runtime: `../sku110k_yolo11m_v1.pt`. SHA-256:

```text
2826e0914aa76d46f965535e4a62e08c9bad61d134fdd1532a0163a56a306be2
```

`manifest.json` ghi nguồn model, cấu hình inference và kết quả test từ log gốc.
`args.yaml`, `results.csv` và `results.png` được tải nguyên bản từ run trên GPU.
`bootstrap-v1.log` là log gốc đầy đủ, chỉ giữ local và bị Git bỏ qua.
`local-smoke/` là ảnh xem thử local, cũng bị Git bỏ qua.

Test SKU-110K hoàn tất 26/11/2026 lúc 13:06:53 UTC: 2.935 ảnh, 431.419 sản phẩm;
precision0.918, recall0.898, mAP50=0.953, mAP50–95=0.611. Thời gian inference
8.3 ms/ảnh là số đo trên máy GPU của lần đánh giá, không phải tốc độ trên Mac.
Kết quả này không thay thế đánh giá độ chính xác trên ảnh kệ của ứng dụng.

Worker dùng imgsz960, max_det1000, confidence0.5. Model chỉ phát hiện một lớp
`object`; DINOv2 và bước so khớp của worker xác định SKU.

Các đường dẫn máy GPU trong args.yaml/log được giữ nguyên để lưu bằng chứng.
Mã tái train nằm tại `../../training/`; runtime detector tại `../../detector/`.
