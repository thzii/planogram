import { useEffect, useRef, useState } from "react";
import type { PointerEvent as ReactPointerEvent } from "react";
import { t } from "../../../i18n/core";
import { clamp, fullImageZone, gap, validGeometry } from "./geometry";
import type { ShelfGeometry, ShelfZone } from "./geometry";

type Props = {
  imageUrl: string;
  disabled: boolean;
  onChange: (g: ShelfGeometry | null) => void;
};
export default function ShelfReview({ imageUrl, disabled, onChange }: Props) {
  const image = useRef<HTMLImageElement>(null);
  const svg = useRef<SVGSVGElement>(null);
  const worker = useRef<Worker | null>(null);
  const timer = useRef<number | undefined>(undefined);
  const drag = useRef<{ index: number; end: "leftY" | "rightY" } | null>(null);
  const [geometry, setGeometry] = useState<ShelfGeometry | null>(null);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  const [selectedLine, setSelectedLine] = useState<number | null>(null);
  const [loaded, setLoaded] = useState(false);
  const callback = useRef(onChange);
  useEffect(() => {
    callback.current = onChange;
  }, [onChange]);

  const update = (next: ShelfGeometry | null) => {
    setGeometry(next);
    callback.current(validGeometry(next) ? next : null);
  };
  useEffect(
    () => () => {
      worker.current?.terminate();
      worker.current = null;
      window.clearTimeout(timer.current);
    },
    [],
  );

  const propose = (zone = geometry?.zone ?? fullImageZone) => {
    const img = image.current;
    if (!img?.naturalWidth) return;
    worker.current?.terminate();
    window.clearTimeout(timer.current);
    const initial: ShelfGeometry = {
      version: "confirmed-shelves-v1",
      imageWidth: img.naturalWidth,
      imageHeight: img.naturalHeight,
      zone,
      dividers: [],
      confirmed: false,
    };
    update(null);
    setBusy(true);
    setNotice("");
    setSelectedLine(null);
    const canvas = document.createElement("canvas");
    const scale = Math.min(
      1,
      1200 / Math.max(img.naturalWidth, img.naturalHeight),
    );
    canvas.width = Math.max(1, Math.round(img.naturalWidth * scale));
    canvas.height = Math.max(1, Math.round(img.naturalHeight * scale));
    const ctx = canvas.getContext("2d");
    if (!ctx) {
      update(initial);
      setBusy(false);
      setNotice(
        t("Automatic shelf detection is unavailable. Add dividers manually."),
      );
      return;
    }
    ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
    const data = ctx.getImageData(0, 0, canvas.width, canvas.height);
    const w = new Worker(
      new URL("./shelfProposal.worker.ts", import.meta.url),
      { type: "module" },
    );
    worker.current = w;
    const finish = (
      failed = false,
      dividers: ShelfGeometry["dividers"] = [],
    ) => {
      if (worker.current !== w) return;
      const next = { ...initial, dividers };
      update(validGeometry(next) ? next : initial);
      setBusy(false);
      setNotice(
        failed
          ? t(
              "Automatic shelf detection is unavailable. Add dividers manually.",
            )
          : dividers.length
            ? t(
                "Suggested dividers: check every shelf, then confirm to analyze.",
              )
            : t(
                "No reliable dividers found. Add dividers or confirm a single shelf.",
              ),
      );
      w.terminate();
      worker.current = null;
    };
    const timeout = window.setTimeout(() => finish(true), 30000);
    timer.current = timeout;
    w.onmessage = (
      e: MessageEvent<{
        error?: boolean;
        dividers?: ShelfGeometry["dividers"];
      }>,
    ) => {
      clearTimeout(timeout);
      finish(Boolean(e.data.error), e.data.dividers);
    };
    w.onerror = () => {
      clearTimeout(timeout);
      finish(true);
    };
    w.postMessage(
      { pixels: data.data, width: data.width, height: data.height, zone },
      [data.data.buffer],
    );
  };

  const changeLine = (
    index: number,
    end: "leftY" | "rightY",
    value: number,
  ) => {
    if (!geometry || disabled || busy) return;
    const low =
      index === 0 ? geometry.zone.y1 : geometry.dividers[index - 1][end];
    const high =
      index === geometry.dividers.length - 1
        ? geometry.zone.y2
        : geometry.dividers[index + 1][end];
    update({
      ...geometry,
      dividers: geometry.dividers.map((d, i) =>
        i === index ? { ...d, [end]: clamp(value, low + gap, high - gap) } : d,
      ),
    });
  };
  const move = (event: ReactPointerEvent<SVGSVGElement>) => {
    if (!drag.current || !svg.current) return;
    const rect = svg.current.getBoundingClientRect();
    changeLine(
      drag.current.index,
      drag.current.end,
      (event.clientY - rect.top) / rect.height,
    );
  };
  const addLine = () => {
    if (!geometry || geometry.dividers.length >= 30) return;
    const bounds = [
      { leftY: geometry.zone.y1, rightY: geometry.zone.y1 },
      ...geometry.dividers,
      { leftY: geometry.zone.y2, rightY: geometry.zone.y2 },
    ];
    let index = 0;
    for (let i = 1; i < bounds.length - 1; i++) {
      if (
        Math.min(
          bounds[i + 1].leftY - bounds[i].leftY,
          bounds[i + 1].rightY - bounds[i].rightY,
        ) >
        Math.min(
          bounds[index + 1].leftY - bounds[index].leftY,
          bounds[index + 1].rightY - bounds[index].rightY,
        )
      )
        index = i;
    }
    if (
      Math.min(
        bounds[index + 1].leftY - bounds[index].leftY,
        bounds[index + 1].rightY - bounds[index].rightY,
      ) <
      gap * 2
    )
      return;
    const dividers = [...geometry.dividers];
    dividers.splice(index, 0, {
      leftY: (bounds[index].leftY + bounds[index + 1].leftY) / 2,
      rightY: (bounds[index].rightY + bounds[index + 1].rightY) / 2,
    });
    update({ ...geometry, dividers });
    setSelectedLine(index);
  };
  const changeZone = (field: keyof ShelfZone, value: number) => {
    if (!geometry || !Number.isFinite(value)) return;
    const zone = { ...geometry.zone, [field]: clamp(value, 0, 1) };
    if (zone.x2 - zone.x1 < 0.02 || zone.y2 - zone.y1 < 0.02) return;
    update({
      ...geometry,
      zone,
      dividers: geometry.dividers.filter(
        (d) =>
          Math.min(d.leftY, d.rightY) > zone.y1 + gap &&
          Math.max(d.leftY, d.rightY) < zone.y2 - gap,
      ),
    });
    setSelectedLine(null);
    setNotice(t("Zone changed. Review the dividers or detect again."));
  };
  const W = geometry?.imageWidth ?? 1000,
    H = geometry?.imageHeight ?? 1000;
  const z = geometry?.zone;
  const button =
    "border border-lt-border rounded-lg px-3 py-2 text-xs disabled:opacity-50 hover:bg-lt-elevated";
  return (
    <section className="space-y-3" aria-label={t("Review shelf boundaries")}>
      <div className="relative bg-lt-elevated rounded-xl overflow-hidden">
        <img
          ref={image}
          src={imageUrl}
          alt={t("Selected shelf preview")}
          className="block w-full h-auto"
          onLoad={() => {
            setLoaded(true);
            propose(fullImageZone);
          }}
          onError={() => {
            setNotice(
              t("This image could not be decoded. Choose another image."),
            );
            update(null);
          }}
        />
        {geometry && z && (
          <svg
            ref={svg}
            className="absolute inset-0 w-full h-full touch-none"
            viewBox={`0 0 ${W} ${H}`}
            aria-label={t("Shelf divider editor")}
            onPointerMove={move}
            onPointerUp={() => {
              drag.current = null;
            }}
            onPointerCancel={() => {
              drag.current = null;
            }}
          >
            <rect
              x={z.x1 * W}
              y={z.y1 * H}
              width={(z.x2 - z.x1) * W}
              height={(z.y2 - z.y1) * H}
              fill="none"
              stroke="#38bdf8"
              strokeWidth={3}
              vectorEffect="non-scaling-stroke"
            />
            {Array.from({ length: geometry.dividers.length + 1 }, (_, i) => {
              const top = i === 0 ? z.y1 : geometry.dividers[i - 1].leftY;
              const bottom =
                i === geometry.dividers.length
                  ? z.y2
                  : geometry.dividers[i].leftY;
              return (
                <text
                  key={`row-${i}`}
                  x={z.x1 * W + W * 0.02}
                  y={((top + bottom) / 2) * H}
                  fill="white"
                  stroke="#111827"
                  strokeWidth={W * 0.0012}
                  paintOrder="stroke"
                  fontWeight="bold"
                  fontSize={W * 0.027}
                  pointerEvents="none"
                >
                  {t("Shelf {value0}", { value0: i + 1 })}
                </text>
              );
            })}
            {geometry.dividers.map((d, i) => (
              <g key={i}>
                <line
                  x1={z.x1 * W}
                  y1={d.leftY * H}
                  x2={z.x2 * W}
                  y2={d.rightY * H}
                  stroke={selectedLine === i ? "#fbbf24" : "#34d399"}
                  strokeWidth={3}
                  vectorEffect="non-scaling-stroke"
                  pointerEvents="none"
                />
                {(["leftY", "rightY"] as const).map((end) => (
                  <circle
                    key={end}
                    cx={(end === "leftY" ? z.x1 : z.x2) * W}
                    cy={d[end] * H}
                    r={W * 0.017}
                    fill={selectedLine === i ? "#fbbf24" : "#34d399"}
                    stroke="#111827"
                    strokeWidth={2}
                    vectorEffect="non-scaling-stroke"
                    role="slider"
                    tabIndex={disabled ? -1 : 0}
                    aria-label={t(
                      end === "leftY"
                        ? "Divider {value0} left endpoint"
                        : "Divider {value0} right endpoint",
                      { value0: i + 1 },
                    )}
                    aria-valuemin={0}
                    aria-valuemax={100}
                    aria-valuenow={Math.round(d[end] * 100)}
                    onFocus={() => setSelectedLine(i)}
                    onKeyDown={(e) => {
                      if (e.key === "ArrowUp" || e.key === "ArrowDown") {
                        e.preventDefault();
                        changeLine(
                          i,
                          end,
                          d[end] + (e.key === "ArrowUp" ? -1 : 1) * 0.005,
                        );
                      }
                    }}
                    onPointerDown={(e) => {
                      if (disabled || busy) return;
                      e.preventDefault();
                      setSelectedLine(i);
                      drag.current = { index: i, end };
                      svg.current?.setPointerCapture(e.pointerId);
                    }}
                  />
                ))}
              </g>
            ))}
          </svg>
        )}
      </div>
      <div className="flex flex-wrap items-center gap-2">
        <button
          type="button"
          className={button}
          disabled={disabled || busy || !loaded}
          onClick={() => propose()}
        >
          {t("Detect shelf dividers again")}
        </button>
        <button
          type="button"
          className={button}
          disabled={
            disabled || busy || !geometry || geometry.dividers.length >= 30
          }
          onClick={addLine}
        >
          {t("Add divider")}
        </button>
        <button
          type="button"
          className={button}
          disabled={disabled || busy || selectedLine === null}
          onClick={() => {
            if (!geometry) return;
            update({
              ...geometry,
              dividers: geometry.dividers.filter((_, i) => i !== selectedLine),
            });
            setSelectedLine(null);
          }}
        >
          {t("Delete selected divider")}
        </button>
      </div>
      <p className="text-sm text-lt-muted" role="status">
        {busy ? t("Finding shelf dividers...") : notice}
      </p>
      {geometry && (
        <>
          <p className="text-sm font-medium">
            {t("{value0} shelves in the selected zone", {
              value0: geometry.dividers.length + 1,
            })}
          </p>
          <p className="text-xs text-lt-muted">
            {t(
              "Drag either endpoint to follow the shelf edge. Stacked products inside one region belong to the same shelf.",
            )}
          </p>
          <details className="text-sm">
            <summary className="cursor-pointer">
              {t("Adjust zone and divider positions")}
            </summary>
            <fieldset
              disabled={disabled || busy}
              className="grid grid-cols-2 sm:grid-cols-4 gap-2 mt-3"
            >
              {(
                [
                  ["x1", "Zone left (%)"],
                  ["x2", "Zone right (%)"],
                  ["y1", "Zone top (%)"],
                  ["y2", "Zone bottom (%)"],
                ] as const
              ).map(([field, label]) => (
                <label key={field} className="text-xs">
                  {t(label)}
                  <input
                    type="number"
                    min={0}
                    max={100}
                    step={0.1}
                    className="block w-full border border-lt-border rounded p-2 bg-lt-elevated"
                    value={Math.round(geometry.zone[field] * 1000) / 10}
                    onChange={(e) =>
                      changeZone(field, e.target.valueAsNumber / 100)
                    }
                  />
                </label>
              ))}
            </fieldset>
            {geometry.dividers.map((d, i) => (
              <fieldset
                key={i}
                disabled={disabled || busy}
                className="flex flex-wrap items-end gap-2 mt-3"
              >
                <button
                  type="button"
                  className={button}
                  onClick={() => setSelectedLine(i)}
                >
                  {t("Divider {value0}", { value0: i + 1 })}
                </button>
                {(["leftY", "rightY"] as const).map((end) => (
                  <label key={end} className="text-xs">
                    {t(
                      end === "leftY" ? "Left height (%)" : "Right height (%)",
                    )}
                    <input
                      type="number"
                      min={0}
                      max={100}
                      step={0.1}
                      value={Math.round(d[end] * 1000) / 10}
                      className="block w-24 border border-lt-border rounded p-2 bg-lt-elevated"
                      onChange={(e) => {
                        if (Number.isFinite(e.target.valueAsNumber))
                          changeLine(i, end, e.target.valueAsNumber / 100);
                      }}
                    />
                  </label>
                ))}
              </fieldset>
            ))}
          </details>
        </>
      )}
    </section>
  );
}
