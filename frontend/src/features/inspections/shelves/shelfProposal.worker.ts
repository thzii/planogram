import type { ShelfDivider, ShelfZone } from "./geometry";

// OpenCV is loaded only for shelf review, outside the UI thread. No training,
// network inference, or expected Planogram row count is used for proposals.
self.onmessage = async (
  event: MessageEvent<{
    pixels: Uint8ClampedArray;
    width: number;
    height: number;
    zone: ShelfZone;
  }>,
) => {
  const mats: { delete: () => void }[] = [];
  try {
    const module = await import("@techstark/opencv-js");
    const runtime = module.default;
    const cv = await Promise.resolve(runtime);
    if (!cv.Mat)
      await new Promise<void>((resolve) => {
        cv.onRuntimeInitialized = resolve;
      });
    const { width, height, zone, pixels } = event.data;
    const src = cv.matFromImageData(
      new ImageData(new Uint8ClampedArray(pixels), width, height),
    );
    mats.push(src);
    const x = Math.floor(zone.x1 * width),
      y = Math.floor(zone.y1 * height);
    const rw = Math.max(1, Math.floor((zone.x2 - zone.x1) * width));
    const rh = Math.max(1, Math.floor((zone.y2 - zone.y1) * height));
    const roi = src.roi(new cv.Rect(x, y, rw, rh));
    mats.push(roi);
    const gray = new cv.Mat(),
      edges = new cv.Mat(),
      lines = new cv.Mat();
    mats.push(gray, edges, lines);
    cv.cvtColor(roi, gray, cv.COLOR_RGBA2GRAY);
    cv.Canny(gray, edges, 60, 160);
    cv.HoughLinesP(
      edges,
      lines,
      1,
      Math.PI / 720,
      Math.max(35, Math.round(rw * 0.16)),
      rw * 0.25,
      rw * 0.035,
    );
    const segments: {
      left: number;
      right: number;
      start: number;
      end: number;
      weight: number;
    }[] = [];
    // OpenCV can return either Nx1 or 1xN vectors of four coordinates.
    for (let offset = 0; offset + 3 < lines.data32S.length; offset += 4) {
      let [x1, y1, x2, y2] = Array.from(
        lines.data32S.slice(offset, offset + 4),
      );
      if (x1 > x2) {
        [x1, x2] = [x2, x1];
        [y1, y2] = [y2, y1];
      }
      const dx = x2 - x1;
      if (dx < rw * 0.25 || Math.abs((y2 - y1) / dx) > 0.22) continue;
      const slope = (y2 - y1) / dx;
      const left = y1 - slope * x1,
        right = left + slope * rw;
      if (
        Math.min(left, right) < rh * 0.05 ||
        Math.max(left, right) > rh * 0.95
      )
        continue;
      segments.push({ left, right, start: x1, end: x2, weight: dx });
    }
    const groups: (typeof segments)[] = [];
    for (const seg of segments.sort(
      (a, b) => a.left + a.right - b.left - b.right,
    )) {
      const group = groups.find(
        (g) =>
          Math.abs(g[0].left - seg.left) < Math.max(9, rh * 0.025) &&
          Math.abs(g[0].right - seg.right) < Math.max(9, rh * 0.025),
      );
      if (group) group.push(seg);
      else groups.push([seg]);
    }
    const candidates: { divider: ShelfDivider; strength: number }[] = [];
    for (const group of groups) {
      let covered = 0,
        end = -1;
      for (const s of [...group].sort((a, b) => a.start - b.start)) {
        covered += Math.max(0, s.end - Math.max(s.start, end));
        end = Math.max(end, s.end);
      }
      if (covered < rw * 0.55) continue;
      const sum = group.reduce((n, s) => n + s.weight, 0);
      const left = group.reduce((n, s) => n + s.left * s.weight, 0) / sum;
      const right = group.reduce((n, s) => n + s.right * s.weight, 0) / sum;
      // Averaging two edges of a thick rail can land in its smooth interior.
      // Score actual lines as well so a real rail is not rejected by that average.
      const support = (l: number, r: number) => {
        let supported = 0;
        for (let column = 0; column < rw; column++) {
          const row = Math.round(l + ((r - l) * column) / rw);
          for (let delta = -3; delta <= 3; delta++) {
            const sample = row + delta;
            if (
              sample >= 0 &&
              sample < rh &&
              edges.data[sample * rw + column]
            ) {
              supported++;
              break;
            }
          }
        }
        return supported / rw;
      };
      const averaged = { left, right, strength: support(left, right) };
      const strongest = [...group]
        .map((line) => ({ ...line, strength: support(line.left, line.right) }))
        .sort((a, b) => b.strength - a.strength)[0];
      // Aligned package tops have gaps; require actual, nearly full-width edges.
      // Searching many lines can match text or package texture by chance.
      // Only accept that fallback with stronger full-width evidence.
      const best = averaged.strength >= 0.8 ? averaged : strongest;
      if (best.strength < (best === averaged ? 0.8 : 0.9)) continue;
      candidates.push({
        divider: {
          leftY: (y + best.left) / height,
          rightY: (y + best.right) / height,
        },
        strength: best.strength,
      });
    }
    // Tray lips and price strips create several parallel edges for one rail.
    // Merge only nearby edges separated by a continuous neutral strip; distance
    // alone would also merge short shelves and adjacent package edges.
    const neutralStrip = (a: ShelfDivider, b: ShelfDivider) => {
      let neutralColumns = 0,
        columns = 0;
      for (let col = 0; col < rw; col += Math.max(1, Math.floor(rw / 200))) {
        const fraction = col / rw;
        const top = (a.leftY + (a.rightY - a.leftY) * fraction) * height - y;
        const bottom = (b.leftY + (b.rightY - b.leftY) * fraction) * height - y;
        let neutral = 0;
        const samples = 12;
        for (let i = 0; i < samples; i++) {
          const row = Math.max(
            0,
            Math.min(
              rh - 1,
              Math.round(top + ((bottom - top) * (i + 0.5)) / samples),
            ),
          );
          const offset = ((y + row) * width + x + col) * 4;
          const red = src.data[offset],
            green = src.data[offset + 1],
            blue = src.data[offset + 2];
          const max = Math.max(red, green, blue),
            min = Math.min(red, green, blue);
          if (max - min < 40 || (max - min) / Math.max(1, max) < 0.25)
            neutral++;
        }
        if (neutral / samples >= 0.65) neutralColumns++;
        columns++;
      }
      return neutralColumns / columns >= 0.8;
    };
    const sameRail = (a: ShelfDivider, b: ShelfDivider) => {
      const leftGap = b.leftY - a.leftY;
      const rightGap = b.rightY - a.rightY;
      if (
        Math.min(leftGap, rightGap) < 0 ||
        Math.max(leftGap, rightGap) > 0.07 * (zone.y2 - zone.y1)
      )
        return false;
      return neutralStrip(a, b);
    };
    const bands: { top: ShelfDivider; bottom: ShelfDivider }[] = [];
    for (const { divider } of candidates.sort(
      (a, b) =>
        a.divider.leftY + a.divider.rightY - b.divider.leftY - b.divider.rightY,
    )) {
      const band = bands.at(-1);
      if (band && sameRail(band.top, divider)) band.bottom = divider;
      else bands.push({ top: divider, bottom: divider });
      // A price strip can supply the missing neutral evidence that a shorter
      // pair lacks (e.g. a tray partially covered by package fronts). Revisit
      // the previous band after extending the current one, rather than making
      // an irreversible decision from the first two edges alone.
      while (bands.length > 1) {
        const current = bands[bands.length - 1];
        const previous = bands[bands.length - 2];
        if (!sameRail(previous.top, current.bottom)) break;
        previous.bottom = current.bottom;
        bands.pop();
      }
    }
    const kept: ShelfDivider[] = [];
    for (const { top, bottom: d } of bands) {
      const margin = 0.004 * (zone.y2 - zone.y1);
      // An isolated package edge can span the image after cropping. A thin
      // rail has a neutral strip below it; coloured material immediately below
      // a lone line is more likely the top of a package front.
      if (
        Math.max(d.leftY - top.leftY, d.rightY - top.rightY) < margin &&
        !neutralStrip(d, {
          leftY: d.leftY + margin,
          rightY: d.rightY + margin,
        })
      )
        continue;
      if (kept.length >= 30) break;
      // Intersecting hypotheses cannot both be shelf boundaries.
      if (kept.some((k) => (k.leftY - d.leftY) * (k.rightY - d.rightY) <= 0))
        continue;
      kept.push(d);
    }
    kept.sort((a, b) => a.leftY - b.leftY);
    self.postMessage({ dividers: kept });
  } catch {
    self.postMessage({ error: true });
  } finally {
    for (const mat of mats.reverse()) mat.delete();
  }
};
