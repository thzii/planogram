"""Single-GPU YOLO11m / SKU-110K workflow. Run --help without ML dependencies."""

import argparse
import hashlib
import json
import os
import subprocess
import sys
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent
DATA = ROOT / "datasets" / "SKU-110K"
YAML = ROOT / "artifacts" / "sku110k.yaml"


def prepare():
    import ultralytics
    import yaml
    from ultralytics.data.utils import check_det_dataset

    ready = all((DATA / name).is_file() for name in ("train.txt", "val.txt", "test.txt"))
    if DATA.exists() and not ready:
        raise RuntimeError(
            f"Partial dataset at {DATA}. Inspect/move it aside before retrying; nothing was deleted."
        )
    source = Path(ultralytics.__file__).parent / "cfg/datasets/SKU-110K.yaml"
    cfg = yaml.safe_load(source.read_text())
    cfg["path"] = str(DATA)
    if "download" in cfg:
        cfg["download"] = cfg["download"].replace(
            "http://trax-geometry.s3.amazonaws.com/", "https://trax-geometry.s3.amazonaws.com/"
        )
    YAML.parent.mkdir(parents=True, exist_ok=True)
    # Preserve the package's download/conversion recipe only for initial setup.
    if ready:
        cfg.pop("download", None)
    YAML.write_text(yaml.safe_dump(cfg, sort_keys=False))
    check_det_dataset(str(YAML), autodownload=not ready)
    cfg.pop("download", None)
    YAML.write_text(yaml.safe_dump(cfg, sort_keys=False))
    for split in ("train", "val", "test"):
        entries = (DATA / f"{split}.txt").read_text().splitlines()
        if not entries:
            raise RuntimeError(f"Empty split: {split}")
        for entry in entries:
            image = Path(entry)
            if not image.is_absolute():
                image = DATA / image
            label = DATA / "labels" / (image.stem + ".txt")
            if not image.is_file() or not label.is_file():
                raise RuntimeError(f"Missing image/label: {image}")
        print(f"{split}: {len(entries)} images, image/label paths checked")
    print(f"Dataset ready: {YAML}")


def record_environment(directory, args):
    directory.mkdir(parents=True, exist_ok=True)
    metadata = dict(
        command=sys.argv, options=vars(args), utc=datetime.now(timezone.utc).isoformat()
    )
    result = subprocess.run(["git", "rev-parse", "HEAD"], cwd=ROOT, capture_output=True, text=True)
    metadata["git_sha"] = result.stdout.strip()
    if YAML.exists():
        metadata["dataset_yaml_sha256"] = hashlib.sha256(YAML.read_bytes()).hexdigest()
    (directory / "launch.json").write_text(json.dumps(metadata, indent=2))
    result = subprocess.run(
        [sys.executable, "-m", "pip", "freeze"], capture_output=True, text=True, check=True
    )
    (directory / "environment.txt").write_text(result.stdout)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mode", choices=["prepare", "smoke", "train", "resume", "val", "test"])
    parser.add_argument("--name", default="sku110k_yolo11m_v1")
    parser.add_argument("--batch", type=int, default=4)
    parser.add_argument("--workers", type=int, default=4)
    parser.add_argument("--imgsz", type=int, default=960)
    parser.add_argument("--checkpoint", type=Path)
    args = parser.parse_args()
    if args.mode == "prepare":
        prepare()
        return

    import torch
    from ultralytics import YOLO

    if not torch.cuda.is_available():
        raise RuntimeError("NVIDIA CUDA is required for this training workflow")
    # Exercise CUDA rather than relying only on driver detection.
    x = torch.ones(8, device="cuda", requires_grad=True)
    x.square().sum().backward()
    torch.cuda.synchronize()
    print(f"CUDA forward/backward OK: {torch.cuda.get_device_name(0)}", flush=True)
    if not YAML.is_file():
        raise RuntimeError("Run prepare first")
    checkpoint = args.checkpoint.resolve() if args.checkpoint else None
    if checkpoint and not checkpoint.is_file():
        raise FileNotFoundError(checkpoint)
    if args.mode == "resume":
        if not checkpoint:
            parser.error("resume requires --checkpoint /absolute/path/to/last.pt")
        YOLO(str(checkpoint)).train(resume=True)
        return

    name = args.name + ("_smoke" if args.mode == "smoke" else "")
    run_dir = ROOT / "runs" / name
    if args.mode in ("val", "test"):
        checkpoint = checkpoint or run_dir / "weights/best.pt"
        if not checkpoint.is_file():
            raise FileNotFoundError(checkpoint)
        YOLO(str(checkpoint)).val(
            data=str(YAML),
            split=args.mode,
            imgsz=args.imgsz,
            batch=args.batch,
            device=0,
            workers=args.workers,
            max_det=1000,
            conf=0.001,
            iou=0.7,
            project=str(ROOT / "artifacts/evaluation"),
            name=f"{args.name}_{args.mode}",
        )
        return
    if run_dir.exists():
        raise FileExistsError(f"Run exists: {run_dir}. Use a new --name or resume last.pt")
    record_environment(ROOT / "artifacts" / name, args)
    weights = ROOT / "weights"
    weights.mkdir(parents=True, exist_ok=True)
    os.chdir(weights)  # Keep automatically downloaded weights out of the repository root.
    model = YOLO(str(checkpoint) if checkpoint else "yolo11m.pt")
    model.train(
        data=str(YAML),
        epochs=1 if args.mode == "smoke" else 100,
        fraction=0.02 if args.mode == "smoke" else 1.0,
        imgsz=args.imgsz,
        batch=args.batch,
        device=0,
        workers=args.workers,
        max_det=1000,
        seed=42,
        patience=20,
        save_period=10,
        project=str(ROOT / "runs"),
        name=name,
        exist_ok=False,
    )


if __name__ == "__main__":
    main()
